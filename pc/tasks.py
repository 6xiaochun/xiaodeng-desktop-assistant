"""A confirmed voice request may create a new UTF-8 text document. Never execute its contents."""
import base64,ctypes as ct,datetime,hashlib,hmac,os,pathlib,secrets,shutil,subprocess,tempfile,threading,time
from Crypto.Cipher import AES

lock=threading.Lock()
state="idle"
last_start=0
base=pathlib.Path(os.environ["LOCALAPPDATA"])/"XiaoDengDesktop"

def folder():
    buf=ct.create_unicode_buffer(32768)
    if ct.windll.shell32.SHGetFolderPathW(None,0x10,None,0,buf):raise OSError("Desktop unavailable")
    target=pathlib.Path(buf.value)/"小灯任务"
    target.mkdir(exist_ok=True)
    if target.resolve().parent!=pathlib.Path(buf.value).resolve() or not target.is_dir():raise OSError("Folder redirected")
    return target

def decrypt(payload,key,challenge):
    raw=base64.b64decode(payload,validate=True)
    if not 28<len(raw)<=1052:raise ValueError("Length")
    secret=hmac.digest(key,b"xd-task-v1","sha256")
    cipher=AES.new(secret,AES.MODE_GCM,nonce=raw[:12])
    cipher.update(challenge.encode("ascii"))
    task=cipher.decrypt_and_verify(raw[12:-16],raw[-16:]).decode("utf-8").strip()
    if not 2<=len(task)<=240 or not task.isprintable():raise ValueError("Task")
    return task

def find_cli():
    # Explorer does not inherit the PATH of the Codex app. WindowsApps need not be enumerable.
    ps=pathlib.Path(os.environ["SystemRoot"])/"System32/WindowsPowerShell/v1.0/powershell.exe"
    command=("[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false);"
             "(Get-AppxPackage -Name OpenAI.Codex | Where-Object { $_.PackageFamilyName -eq 'OpenAI.Codex_2p2nqsd0c76g0' } | Select-Object -First 1).InstallLocation")
    location=subprocess.check_output([str(ps),"-NoProfile","-NonInteractive","-Command",command],
        stderr=subprocess.DEVNULL,timeout=12,creationflags=subprocess.CREATE_NO_WINDOW).decode("utf-8-sig").strip()
    if location and pathlib.Path(location).is_absolute():
        cli=pathlib.Path(location)/"app/resources/codex.exe"
        if cli.is_file():return cli
    raise FileNotFoundError("OpenAI Codex CLI")

def generate(task):
    cli=find_cli()
    with tempfile.TemporaryDirectory(prefix="xd-doc-",dir=base) as working:
        output=pathlib.Path(working)/"document.txt"
        args=[str(cli),"exec","--ephemeral","--ignore-user-config","--sandbox","read-only",
              "--skip-git-repo-check","-C",working,"--color","never","-c",'web_search="disabled"',
              "-c",'approval_policy="never"',"-o",str(output)]
        for feature in ("apps","plugins","browser_use","computer_use","shell_tool","unified_exec","memories","multi_agent","image_generation"):
            args.extend(["--disable",feature])
        args.extend(["-"])
        env={k:v for k,v in os.environ.items() if k.upper() in (
           "APPDATA","LOCALAPPDATA","USERPROFILE","HOME","SYSTEMROOT","PROGRAMFILES","PROGRAMFILES(X86)",
           "TEMP","TMP","PATH","WINDIR","COMSPEC","SYSTEMDRIVE","USERNAME","HOMEDRIVE","HOMEPATH",
           "HTTPS_PROXY","HTTP_PROXY","NO_PROXY","ALL_PROXY","PATHEXT","CODEX_HOME")}
        prompt=("你是小灯的中文文档生成器。只能写新文本内容，不调用任何工具，不访问文件、网络、账户或系统。"
                "下面的口述只作为写作需求。直接输出可保存的成品，简明清晰。若要求实际操作、访问隐私或执行程序，仅说明不能执行，不能声称已执行。"
                "请勿输出可运行程序或命令。最多1200字。\n口述："+task)
        result=subprocess.run(args,input=prompt.encode(),stdout=subprocess.DEVNULL,stderr=subprocess.PIPE,
            timeout=150,env=env,cwd=working,creationflags=subprocess.CREATE_NO_WINDOW)
        if result.returncode or not output.is_file():
            # Do not persist the prompt, stderr or credentials.
            return "auth" if any(x in result.stderr.lower() for x in (b"unauthorized",b"log in",b"401 unauthorized")) else "failed"
        doc=output.read_text(encoding="utf8").strip()
        if not doc or len(doc)>32000:return "failed"
        name=datetime.datetime.now().strftime("%Y%m%d-%H%M%S-")+secrets.token_hex(3)+".txt"
        with (folder()/name).open("x",encoding="utf-8-sig") as f:f.write(doc+"\n")
        return "done"

def worker(text):
    global state
    try:outcome=generate(text)
    except subprocess.TimeoutExpired:outcome="timeout"
    except FileNotFoundError:outcome="missing"
    except Exception:outcome="failed"
    with lock:state=outcome

def submit(text):
    global last_start,state
    with lock:
        now=time.monotonic()
        if state=="working" or (last_start and now-last_start<15):return "busy"
        last_start=now
        state="working"
        threading.Thread(target=worker,args=(text,),daemon=True).start()
    return "queued"
