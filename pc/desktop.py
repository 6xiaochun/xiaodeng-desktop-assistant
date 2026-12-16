import ctypes as ct, os, pathlib, subprocess, time

PF=pathlib.Path(os.environ["ProgramFiles"])
X86=pathlib.Path(os.environ["ProgramFiles(x86)"])
LOCAL=pathlib.Path(os.environ["LOCALAPPDATA"])
SYS=pathlib.Path(os.environ["SystemRoot"])/"System32"
APPS={
    "qqmusic":X86/"Tencent/QQMusic/QQMusic.exe",
    "wechat":X86/"Tencent/Weixin/Weixin.exe",
    "photoshop":PF/"Adobe/Adobe Photoshop 2026/Photoshop.exe",
    "lightroom":PF/"Adobe/Adobe Lightroom Classic/Lightroom.exe",
    "jianying":LOCAL/"JianyingPro/Apps/JianyingPro.exe",
    "steam":X86/"Steam/steam.exe",
    "browser":PF/"Google/Chrome/Application/chrome.exe",
    "notepad":SYS/"notepad.exe",
    "calc":SYS/"calc.exe",
    "biliapp":PF/"bilibili/哔哩哔哩.exe",
}
SITES={
    "bili":"https://www.bilibili.com/",
    "baidu":"https://www.baidu.com/",
    "youtube":"https://www.youtube.com/",
    "bing":"https://www.bing.com/",
    "google":"https://www.google.com/",
    "gpt":"https://chatgpt.com/",
    "deepseek":"https://chat.deepseek.com/",
    "mail":"https://outlook.live.com/",
    "douyin":"https://www.douyin.com/",
    "xhs":"https://www.xiaohongshu.com/",
    "github":"https://github.com/",
}
MEDIA={"play","pause","next","prev"}
ACTIONS=set(APPS)|set(SITES)|MEDIA

def session(mode):
    ps=SYS/"WindowsPowerShell/v1.0/powershell.exe"
    script=pathlib.Path(__file__).with_name("media.ps1")
    try:
        p=subprocess.run([str(ps),"-NoProfile","-NonInteractive","-File",str(script),mode],
            creationflags=subprocess.CREATE_NO_WINDOW,capture_output=True,timeout=5)
        if not p.returncode:return p.stdout.decode("ascii","ignore").strip()
    except (OSError,subprocess.TimeoutExpired):pass
    return "unsupported"

def launch(cmd):
    if cmd in APPS:
        if not APPS[cmd].is_file():return "missing"
        os.startfile(str(APPS[cmd]))
    elif cmd in SITES:os.startfile(SITES[cmd])
    else:return "failed"
    return "ok"

def media(mode):
    if mode not in MEDIA:return "failed"
    result=session(mode)
    if result=="ok":return "ok"
    if result=="none" and mode=="play":
        if launch("qqmusic")!="ok":return "missing"
        for _ in range(3):
            time.sleep(1.15)
            result=session("play")
            if result=="ok":
                time.sleep(0.75)
                if session("probe")=="Playing":return "ok"
        return "opened"
    if mode in ("next","prev"):
        key=0xB0 if mode=="next" else 0xB1
        ct.windll.user32.keybd_event(key,0,0,0)
        ct.windll.user32.keybd_event(key,0,2,0)
        return "key"
    return "nomedia"
