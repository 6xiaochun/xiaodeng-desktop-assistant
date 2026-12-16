"""Outbound only. No inbound Windows listener and no shell interpreter."""
import base64, ctypes as ct, ctypes.wintypes as wt, hmac, ipaddress, os, pathlib, secrets, socket, subprocess, time, shutil
import desktop, tasks, video
root=pathlib.Path(os.environ["LOCALAPPDATA"])/"XiaoDengDesktop"

class Blob(ct.Structure):
    _fields_=[("n",wt.DWORD),("ptr",ct.POINTER(ct.c_ubyte))]
def readkey():
    data=(root/"pc.key").read_bytes()
    buf=(ct.c_ubyte*len(data)).from_buffer_copy(data)
    raw=Blob(len(data),buf)
    out=Blob()
    if not ct.windll.crypt32.CryptUnprotectData(ct.byref(raw),None,None,None,None,1,ct.byref(out)):
        raise OSError("Pairing is bound to the current Windows user")
    try: return ct.string_at(out.ptr,out.n)
    finally: ct.windll.kernel32.LocalFree(out.ptr)

def mac(k,s):
    return base64.b64encode(hmac.digest(k,s.encode("ascii"),"sha256")).decode()
class MemoryStatus(ct.Structure):
    _fields_=[("length",wt.DWORD),("load",wt.DWORD)]+[(field,ct.c_uint64) for field in
        ("total","free","page","available","virtual","remaining","ext")]

def health():
    state=MemoryStatus()
    state.length=ct.sizeof(state)
    if not ct.windll.kernel32.GlobalMemoryStatusEx(ct.byref(state)):return "failed"
    ticks=ct.windll.kernel32.GetTickCount64
    ticks.restype=ct.c_uint64
    try:
        free=[shutil.disk_usage(drive).free//(1024**3) for drive in ("C:\\","D:\\")]
    except OSError:return "failed"
    return f"stats,{ticks()//60000},{state.load},{free[0]},{free[1]}"

ALLOWED=frozenset({"ping","lock","off","status","louder","softer","jobstate","tencent"}|desktop.ACTIONS)
def execute(cmd):
    if cmd=="tencent":return video.open_app()
    if cmd=="jobstate":return tasks.state
    if cmd in desktop.MEDIA:return desktop.media(cmd)
    if cmd in desktop.ACTIONS:return desktop.launch(cmd)
    if cmd=="ping":return "ok"
    if cmd=="status":return health()
    if cmd in {"louder","softer"}:
        key=0xAF if cmd=="louder" else 0xAE
        ct.windll.user32.keybd_event(key,0,0,0)
        ct.windll.user32.keybd_event(key,0,2,0)
        return "ok"
    if cmd=="lock":return "ok" if ct.windll.user32.LockWorkStation() else "failed"
    if cmd=="off":
        exe=os.path.join(os.environ["SystemRoot"],"System32","shutdown.exe")
        r=subprocess.run([exe,"/s","/t","0"],creationflags=subprocess.CREATE_NO_WINDOW,capture_output=True,timeout=6)
        return "ok" if r.returncode==0 else "failed"
    return "failed"

def poll(ip,key):
    with socket.create_connection((ip,38746),timeout=1.3) as conn:
        conn.settimeout(1.5)
        f=conn.makefile("rb")
        challenge=f.readline(120).decode('ascii').strip()
        if len(base64.b64decode(challenge,validate=True))!=24:return
        nonce=secrets.token_hex(20)
        data=challenge+" "+nonce
        conn.sendall((nonce+" "+mac(key,"pc "+data)+"\n").encode())
        cmd,tag=f.readline(1600).decode("ascii").strip().split(" ")
        body=data+" "+cmd
        if not hmac.compare_digest(tag,mac(key,"phone "+body)):return
        if cmd.startswith("tv."):
            try:result=video.request(tasks.decrypt(cmd[3:],key,data+" tv"))
            except (ValueError,UnicodeError):return
            except (OSError,subprocess.SubprocessError):result="failed"
            cmd="video"
        elif cmd.startswith("doc."):
            try:result=tasks.submit(tasks.decrypt(cmd[4:],key,data))
            except (ValueError,UnicodeError):return
            cmd="document"
        elif cmd in ALLOWED:
            try:result=execute(cmd)
            except (OSError,subprocess.SubprocessError):result="failed"
        else:return
        conn.sendall((result+" "+mac(key,"result "+body+" "+result)+"\n").encode())
        (root/"last-action.txt").write_text(time.strftime("%Y-%m-%d %H:%M:%S")+" "+cmd+" "+("ok" if result.startswith("stats,") else result),encoding="ascii")
if __name__=="__main__":
    handle=ct.windll.kernel32.CreateMutexW(None,False,"Local\\XiaoDengPC")
    if ct.windll.kernel32.GetLastError()==183:raise SystemExit
    key=readkey()
    while True:
        try:
            ip=ipaddress.IPv4Address((root/"phone.txt").read_text().strip())
            if ip in ipaddress.ip_network("192.168.0.0/16"):poll(str(ip),key)
        except (OSError,ValueError,UnicodeError):pass
        time.sleep(0.75)
