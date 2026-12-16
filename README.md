# 桌面小灯

把一台闲置的 Android 手机放在桌上，就能用中文语音唤醒或关闭同一局域网里的 Windows 电脑。手机上显示的应用名是「小灯家用助手」。核心电源指令在本地识别，不需要云端账号或 API 密钥。

| 已实现的功能 | 怎么用 | 执行条件 |
| --- | --- | --- |
| 语音唤醒 Windows | “小灯，打开电脑” | 手机广播 Wake-on-LAN 唤醒包。网卡必须支持从当前电源状态唤醒。 |
| 局域网关机 | “小灯，关闭电脑” → “确认关机” | Windows 用户已登录并运行助手。确认后手机倒计时 60 秒，期间可以说“小灯，取消关机”。 |
| 检查配对 | “小灯，检查电脑” | 只进行连接和身份验证，不改变电源状态。 |

指令按固定词句匹配。当前不支持任意自然语言控制、跨网段或外网控制。语音确认不能识别说话人的身份，请只在可信的家庭网络和环境中启用常听。

## 开始前

- 手机需要 Android 8.0 或更高版本、64 位 ARM 系统（`arm64-v8a`）、麦克风和足够的可用空间。建议安装中文系统语音合成引擎。
- 电脑使用 Windows 10/11、PowerShell 7.2+、64 位 Python 3.10、JDK 17 和 Gradle 8.14.3。安装 Android SDK Platform 36、Build Tools 35.0.0 和 Platform Tools。设置 `JAVA_HOME`、`ANDROID_HOME`，将 JDK 的 bin、Gradle 的 bin 和 SDK 的 platform-tools 加入 PATH。
- 电脑用有线网卡，手机连同一台路由器的 Wi-Fi。当前配对脚本需要两端同属 `192.168.x.0/24`，即前三段相同，子网掩码为 24 位。访客网络或客户端隔离会阻断通信。建议在路由器中为两端保留地址。
- 按主板和网卡说明启用 Wake-on-LAN、Magic Packet 唤醒，并确认所需电源状态下网卡仍有供电。能从睡眠唤醒不代表能从完全关机唤醒。

> 已有可用版本时，请用独立测试设备。包名为 `home.xiaodeng`，不同签名不能覆盖安装。请勿为了测试卸载原应用、覆盖原配对或同时运行两份电脑助手。

## 1. 构建并安装 Android 应用

在仓库根目录打开 PowerShell 7。首次准备依赖和构建需要联网。本仓库没有附带 Gradle Wrapper，请使用已安装的 Gradle。

```powershell
java -version
gradle --version
adb version
.\prepare.ps1
gradle :app:assembleDebug
```

`prepare.ps1` 从上游下载两份 AAR 和中文模型，逐个核对 SHA-256。校验失败时脚本会停止，请先检查文件来源，勿跳过校验。构建机本地生成的调试签名仅供测试。需要自行签名时运行 `gradle :app:assembleRelease`，产物是 `app/build/outputs/apk/release/app-release-unsigned.apk`，签名前不能安装。

在手机启用 USB 调试，只接入这一台设备并在手机上核对授权提示。

```powershell
adb devices
adb -d install .\app\build\outputs\apk\debug\app-debug.apk
```

打开「小灯家用助手」，点语音圆钮，授予麦克风权限并等待离线模型加载完成。按需允许通知。电源控制无需日历权限。需要免手操作时，在「设置」开启「锁屏本地唤醒」。如系统限制后台录音，可先保持应用在前台点按说话。

## 2. 配对并启动 Windows 助手

使用同一个普通 Windows 用户完成配对和运行。以下命令均在仓库根目录执行。先建立虚拟环境，查出连到家庭网络的有线网卡名称。

```powershell
py -3.10 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r .\pc\requirements.txt
Get-NetAdapter | Select-Object Name, Status
```

保持手机连接 USB 和 Wi-Fi。把示例里的 `Ethernet` 换成上一步显示的网卡名称，例如 `以太网`。

```powershell
.\pair.ps1 -InterfaceAlias 'Ethernet'
.\.venv\Scripts\python.exe .\pc\agent.py
```

脚本会核对手机安装包与本地 APK 的 SHA-256、检查网段并自动获取地址。显示 `pc paired` 后可拔掉 USB 并关闭 USB 调试。手机无线接口默认是 `wlan0`，不同机型可用 `-WifiInterface` 指定。自签名单 APK 可通过 `-Apk` 指向实际安装的已签名文件。

第一次建议保留前台终端。按 Ctrl+C 可结束这个前台进程。确认能连接后，如需登录时自动启动，先结束前台进程，再运行 `.\pc\start.ps1 -AutoStart`。它会立即后台启动，并在当前用户的启动文件夹添加 `XiaoDeng Desktop LAN.lnk`。要取消自启，在 `shell:startup` 中删除该快捷方式，下次登录生效。

## 3. 在同一局域网验证

1. **先测连接。** 保持电脑开机并登录。手机点「我的电脑 → 检查电脑」，或点语音圆钮说“检查电脑”。看到“电脑已连接，配对验证通过”就说明双向验证成功。
2. **再测语音。** 开启本地唤醒后，说“小灯”，等它应答，再说“检查电脑”。若按钮可用而语音无响应，检查麦克风权限、离线模型、系统后台限制和其他录音应用。
3. **只演练关机。** 点「我的电脑 → 电源与锁定 → 关机演练」，确认选择的是演练项，再点确认。倒计时显示“演练”时可点取消，也可以等待“演练结束，没有发送关机请求”。此步骤验证手机交互，不检验 Windows 实际关机。不要用相邻的「关闭电脑」做连通性测试。
4. **按需验证唤醒。** 下次电脑自然进入支持唤醒的睡眠状态后，说“小灯，打开电脑”。手机提示“已发出开机唤醒包”只表示已发送，请观察电脑是否醒来。无需为测试关机。

真实关机会结束 Windows 会话。先保存工作，确认周围没有其他人在使用电脑。只有在手机倒计时结束前才能取消。电脑收到的是普通关机请求，可能因锁屏、应用阻止或系统策略而失败。未收到确认时先检查电脑状态，避免重复操作。

### 连接失败时

- 如果地址变化、切换网卡或重装手机应用，请重新通过 USB 配对。核对本地 APK 是否与手机安装版本一致。
- 手机在执行指令时短暂监听 TCP 38746，Windows 助手主动连接手机，双方用随机挑战和 HMAC-SHA256 验证。唤醒走 UDP 9 子网广播，不依赖电脑助手。检查局域网隔离和出站限制，无需开放 Windows 入站端口或配置公网转发。
- Windows 助手在用户登录后才可用。若只有唤醒失败，检查有线网卡的唤醒能力、供电和广播是否被拦截。

## 数据与可选功能

- 配对密钥在 Windows 端由当前用户的 DPAPI 保护，手机通过 Android Keystore 解密配对信息。Windows 本地目录为 `%LOCALAPPDATA%\XiaoDengDesktop`，其中有加密密钥、手机地址和最近一次操作的状态。请勿分享这些文件。局域网认证不对所有命令内容加密。
- 语音识别使用本地 Vosk，不保存麦克风录音。应用另有新闻、天气、聊天、视频和文档入口。新闻默认安排北京时间每日 08:00 和周日 20:00 联网获取并尝试播报，可在「热点新闻 → 播报设置」关闭。天气站默认留空，如需天气，请在本地设置 `Brief.java` 的 `CITY` 与 `STATION`，不要提交个人配置。
- 仅在主动给配对脚本加上 `-DeepSeek` 并在本机隐藏输入框提供自己的密钥后，未匹配的对话才可能发送到 DeepSeek。可在设置中删除密钥。云端对话不用于决定电源操作。
- 文档任务经确认可能把口述文本交给已登录的本机 Codex 客户端。视频检索可能把片名发送到腾讯视频，选集解析还依赖 Node.js、Chrome 和 `playwright-core`。这些扩展依赖外部服务或指定应用，未纳入本版电源功能验证，不影响基本配对。

## 源码和许可

Android 入口在 [Main.java](app/src/main/java/home/xiaodeng/Main.java)，[Ear.java](app/src/main/java/home/xiaodeng/Ear.java) 处理语音与确认，[Lan.java](app/src/main/java/home/xiaodeng/Lan.java) 处理唤醒与局域网通信。Windows 入口为 [pc/agent.py](pc/agent.py)，配对入口为 [pair.ps1](pair.ps1)。

本项目自有源码和绘制的图标按 [MIT 许可证](LICENSE) 发布。仓库不附带第三方二进制、模型或媒体内容。构建及运行时使用的外部组件保留各自许可，分发 APK 前请另行核对依赖声明及所需文件。

| 外部组件 | 用途与上游许可 |
| --- | --- |
| Vosk Android 0.3.47、中文小模型 0.22 | 离线语音识别，[Vosk](https://github.com/alphacep/vosk-api/blob/master/COPYING) 和 [vosk-model-small-cn-0.22](https://alphacephei.com/vosk/models) 均标注 Apache-2.0 |
| JNA 5.13.0 | 原生接口，[Apache-2.0 或 LGPL-2.1 及后续版本](https://github.com/java-native-access/jna/blob/5.13.0/LICENSE) |
| PyCryptodome 3.23.0 | 电脑端加密模块，[各文件许可说明](https://github.com/Legrandin/pycryptodome/blob/master/LICENSE.rst) |
| Playwright Core（可选） | 视频检索，[Apache-2.0](https://github.com/microsoft/playwright/blob/main/LICENSE) |
