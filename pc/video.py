"""Only Tencent Video catalog queries and app activations. Never pass dictation to a command line."""
import json,os,pathlib,re,subprocess,urllib.parse

def open_app():
    try:
        os.startfile(r"shell:AppsFolder\903DB504.56054E940A214_a99ra4d2cbcxa!QQLive")
        return "ok"
    except OSError:
        os.startfile("https://v.qq.com/")
        return "webhome"

def resolve(title,episode):
    node=pathlib.Path(os.environ["ProgramFiles"])/"nodejs/node.exe"
    script=pathlib.Path(__file__).with_name("resolve-video.cjs")
    data=json.dumps({"title":title,"episode":episode}).encode("ascii")
    try:
        result=subprocess.run([str(node),str(script)],input=data,stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,timeout=24,creationflags=subprocess.CREATE_NO_WINDOW)
        if result.returncode==0 and re.fullmatch(rb"[a-z0-9]{8,24} [a-z0-9]{8,24}",result.stdout):
            return result.stdout.decode("ascii").split()
    except (OSError,subprocess.TimeoutExpired):pass

def parse_player(caption):
    match=re.fullmatch(r"(.{1,64}?)\s+第\s*(\d{1,4})\s*[集话]",caption.strip())
    if not match or not int(match[2]):return None
    name=match[1].translate(str.maketrans("[]【】","（）（）"))
    if not re.fullmatch(r"[\w \u00b7《》：:（）()\-，、.！!？?]{1,64}",name):return None
    return name,int(match[2])

def player():
    # Only inspect windows owned by this machine's Store edition of Tencent Video.
    ps=pathlib.Path(os.environ["SystemRoot"])/"System32/WindowsPowerShell/v1.0/powershell.exe"
    program=r"""[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false)
    Get-Process -Name QQLive -ErrorAction SilentlyContinue | Where-Object {
        $_.Path -like "$env:ProgramFiles\WindowsApps\903DB504.56054E940A214_*__a99ra4d2cbcxa\QQLive.exe" -and $_.MainWindowTitle
    } | ForEach-Object {$_.MainWindowTitle}"""
    data=subprocess.run([str(ps),"-NoProfile","-NonInteractive","-Command",program],
        capture_output=True,timeout=3,creationflags=subprocess.CREATE_NO_WINDOW)
    candidates={parse_player(s) for s in data.stdout.decode("utf-8-sig","replace").splitlines()}-{None}
    if len(candidates)==1:return candidates.pop()

def change_episode(number,action):
    if action not in ("next","prev","jump","current","again") or not number.isascii() or not number.isdigit() or len(number)>4:return "failed"
    position=player()
    if not position:return "noplay"
    name,at=position
    if action=="current":return "episode,"+str(at)
    target=int(number) if action=="jump" else at+{"next":1,"prev":-1,"again":0}[action]
    if not 1<=target<=9999:return "limit"
    match=resolve(name,target)
    if not match:return "notfound"
    if player()!=position:return "changed"
    result=activate(*match)
    return result+","+str(target)

def activate(cid,vid):
    try:
        os.startfile("qqlive://sso/start=0&stag=Playpage.web&videoid="+vid)
        return 'sentvideo'
    except OSError:
        os.startfile("https://v.qq.com/x/cover/"+cid+"/"+vid+".html")
        return 'webepisode'

def request(payload):
    mode,number,title=payload.split('|',2)
    if mode=="step":return change_episode(number,title)
    if mode not in ('search','play') or not re.fullmatch(r'[0-9]{1,4}',number):return 'failed'
    if not re.fullmatch(r"[\w \u00b7《》：:（）()\-，、.！!？?]{1,64}",title) or not title.strip():return "failed"
    if mode=='play':
        if not 1<=int(number)<=9999:return 'failed'
        match=resolve(title,int(number))
        if match:return activate(*match)
    os.startfile("https://v.qq.com/x/search/?q="+urllib.parse.quote(title,safe=''))
    return "searched" if mode=='search' else "searchonly"
