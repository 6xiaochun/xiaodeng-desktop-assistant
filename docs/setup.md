# 桌面小灯 1.0.15 安装与配置

[返回首页](../README.md) · [安卓端](#安装安卓端) · [Windows 端](#配对并运行-windows-助手) · [检查连接](#检查连接) · [关机演练](#关机演练) · [唤醒](#设置与验证唤醒) · [排错](#常见问题)

初次安装需要联网准备构建工具和依赖，并通过 USB 配对一次。配对后，手机通过局域网检查和控制电脑。基本电源操作无需配置 DeepSeek，也无需打开公网端口。

> **已有正常使用的版本？** 请在独立测试设备上尝试。包名为 `home.xiaodeng`，不同签名不能覆盖安装。请保留原应用和配对，避免在同一台电脑同时运行两份助手。

## 开始前

| 项目 | 要求 |
| --- | --- |
| 安卓手机 | Android 8.0 及以上，64 位 ARM 系统（`arm64-v8a`），有麦克风和足够空间解压中文模型。建议配置中文语音合成。 |
| Windows 电脑 | Windows 10/11、PowerShell 7.2 或更高版本、64 位 Python 3.10 和 Python 启动器 `py`。 |
| 构建环境 | JDK 17、Gradle 8.14.3、Android SDK Platform 36、Build Tools 35.0.0 和 Platform Tools。仓库未附带 Gradle Wrapper。 |
| 网络与连接 | 电脑接有线网卡，手机连同一局域网的 Wi-Fi，另备一根支持传输数据的 USB 线。 |

当前脚本要求两端 IPv4 同属 `192.168.x.0/24`，即前三段相同，前缀长度都是 24。访客 Wi-Fi 或客户端隔离可能阻断通信。建议在路由器中为两端保留地址。

从 [GitHub 仓库](https://github.com/6xiaochun/xiaodeng-desktop-assistant) 获取源码并解压，或使用 Git 克隆。下面的命令都在仓库根目录的 **PowerShell 7** 中运行。当前目录应能看到 `prepare.ps1` 和 `pair.ps1`。

## 安装安卓端

### 构建 APK

将 `JAVA_HOME` 指向 JDK 17，`ANDROID_HOME` 指向 Android SDK。把 JDK 和 Gradle 的 `bin` 目录以及 SDK 的 `platform-tools` 目录加入 `PATH`。重新打开终端，检查版本并构建。

```powershell
java -version
gradle --version
adb version
.\prepare.ps1
gradle :app:assembleDebug
```

[prepare.ps1](../prepare.ps1) 从上游下载 JNA、Vosk 和中文语音模型，逐个核对 SHA-256。看到三行 `Verified` 后再继续。校验不一致时，请检查文件来源和下载是否完整，勿跳过校验。

| 构建命令 | 输出文件 | 用途 |
| --- | --- | --- |
| `gradle :app:assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` | 本机调试签名，以下步骤使用这个文件。 |
| `gradle :app:assembleRelease` | `app/build/outputs/apk/release/app-release-unsigned.apk` | 供自行签名，未签名时不能安装。 |

### 通过 USB 安装

1. 在手机开发者选项中启用 USB 调试。仅连接这一台手机，解锁并核对电脑授权提示。
2. 运行下列第一条命令，确认设备状态为 `device`，再运行安装命令。不要公开包含设备序列号的输出。

   ```powershell
   adb devices
   adb -d install .\app\build\outputs\apk\debug\app-debug.apk
   ```

3. 打开「小灯家用助手」，点语音圆钮，授予麦克风权限，等待离线模型加载。按需允许通知，电源控制无需日历权限。先保持手机在前台、USB 和 Wi-Fi 都已连接。

## 配对并运行 Windows 助手

### 准备 Python 环境

用同一个普通 Windows 用户配对和运行助手。在仓库根目录建立虚拟环境，安装依赖，再查看处于 `Up` 状态的有线网卡名称。

```powershell
py -3.10 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r .\pc\requirements.txt
Get-NetAdapter | Select-Object Name, Status
```

### 写入配对信息

把 `Ethernet` 换成上一步的实际网卡名，例如 `以太网`。

```powershell
.\pair.ps1 -InterfaceAlias 'Ethernet'
```

[pair.ps1](../pair.ps1) 会比对手机安装包与本地 APK 的 SHA-256，核对网段，读取电脑有线网卡地址并加密传递配对信息。看到 **`pc paired`** 说明手机已接受配对数据。此时可以拔掉 USB 并关闭 USB 调试，手机仍要连接 Wi-Fi。

- 手机无线接口默认为 `wlan0`。如有不同，使用 `-WifiInterface` 指定实际接口名。
- 使用自行签名的单个 APK 时，用 `-Apk` 指向当初装到手机上的已签名文件。相同版本号的重新构建包也可能有不同的哈希值。

### 运行助手

```powershell
.\.venv\Scripts\python.exe .\pc\agent.py
```

首次运行请保留这个终端窗口。助手会定期尝试连接手机，终端通常没有输出。按 Ctrl+C 可结束前台进程。

验证连接后，如需在登录 Windows 时自动启动，先结束前台进程，再运行 `.\pc\start.ps1 -AutoStart`。脚本会立即在后台启动助手，并在当前用户的启动文件夹中添加 `XiaoDeng Desktop LAN.lnk`。要取消自启，按 Win+R 输入 `shell:startup`，删除该快捷方式，下次登录生效。

## 检查连接

保持电脑开机、用户已登录、助手正在运行。下面两种方式都只检查连接，不改变电脑电源状态。

1. **先点按钮。** 在手机底部点「我的电脑 → 检查电脑」。这一步能将局域网问题和语音识别问题分开。
2. **再试语音。** 点语音圆钮，等屏幕显示「在听，请说…」，说「小灯，检查电脑」。如果首次加载模型耗时较长，可等加载完成后再点一次。

出现 **「电脑已连接，配对验证通过」** 才表示两端已完成本次通信和双向身份验证。若想免手操作，在「设置」点「开启锁屏本地唤醒」，说「小灯」，等它应答，再说「检查电脑」。请只在可信环境中启用常听，语音确认无法识别说话人的身份。

![检查电脑成功后，右侧显示配对验证通过](images/connected.png)

*连接成功后，提示会出现在语音圆钮下方。图为 1.0.15 模拟器截图。*

## 关机演练

演练只验证手机上的确认和倒计时流程。无需关闭电脑，也无法用它证明 Windows 能实际关机。

1. 建议先断开手机 Wi-Fi 和移动数据，保持离线。点「我的电脑 → 电源与锁定 → 关机演练」。选最后一项，避开「关闭电脑」。
2. **核对屏幕上「你说」后面是「关机演练」。** 真实关机与演练使用相同的语音提示。看不清或文字不符就点「取消」，不要确认。
3. 只想拍照时请停在待确认页，拍完点「取消」。如需看完整演练，核对无误后再点「确认」。屏幕会显示以「演练 · 」开头的 60 秒倒计时。可以随时点「取消」，或等到「演练结束，没有发送关机请求」后恢复网络。

![演练倒计时和可以随时点击的取消按钮](images/rehearsal.png)

*看倒计时开头的「演练」字样，点下方「取消」可立即结束。图为 1.0.15 模拟器截图。*

日常真实关机时，请先保存工作并确认无人正在使用电脑。说「小灯，关闭电脑」，等提示后再说「确认关机」。**只有手机倒计时结束前可以取消**，可点「取消」或说「小灯，取消关机」。Windows 收到普通关机请求后，仍可能因锁屏、其他应用或系统策略而无法执行。未收到明确回复时，先查看电脑状态，避免重复操作。

## 设置与验证唤醒

1. 按主板和有线网卡说明，在固件及网卡驱动中启用 Wake-on-LAN 和 Magic Packet 唤醒，确认目标电源状态下网卡仍有供电。
2. 等电脑下次自然进入支持唤醒的睡眠状态。手机保持连接原来的 Wi-Fi，点语音圆钮说「小灯，打开电脑」。
3. 手机提示「已发出开机唤醒包，尚未确认开机」后，观察电脑是否醒来。能从睡眠唤醒不代表能从完全关机唤醒。无需专门关机测试。

唤醒时，手机向本地子网广播 UDP 9 数据包，电脑助手无需运行。检查连接和关机时，手机短暂监听 TCP 38746，Windows 助手主动连接手机。两端用随机挑战和 HMAC-SHA256 验证消息。无需开放 Windows 入站端口，也不要配置公网转发。

## 常见问题

| 现象 | 先检查什么 |
| --- | --- |
| 找不到 `gradle`、`adb` 或 `java` | 检查工具版本、环境变量和 `PATH`，重开 PowerShell 7 后再试。 |
| `adb devices` 显示 `unauthorized` 或没有设备 | 解锁手机，核对 USB 调试授权，检查数据线，并确保只连接一台 USB 设备。 |
| `Installed APK differs from local APK` | 指定实际安装的 APK，检查是否重新构建过。不要为了匹配哈希而卸载正在使用的版本。 |
| 找不到网卡或提示网段不符 | 核对有线网卡名称、手机 Wi-Fi 接口名、两端前缀长度和前三段地址。 |
| 显示「未配对或局域网不可用」 | 确认手机仍连接配对时的 Wi-Fi。地址变化、换网卡或重装应用后，重新用 USB 配对。 |
| 已显示 `pc paired`，手机仍提示「电脑未响应」 | 确认 Windows 已登录，助手在配对时的用户下运行。排查访客网络、客户端隔离及 Windows 出站限制。 |
| 按钮能用，语音没反应 | 回到前台点按说话，检查麦克风权限、离线模型、录音占用和后台限制。能看到文字但没有播报时，检查「语音播报」、媒体音量及中文语音合成引擎。 |
| 检查电脑成功，只有唤醒失败 | 检查主板、网卡待机供电、目标电源状态和路由器是否阻断广播。 |

## 数据与可选功能

- 配对密钥在 Windows 端由当前用户的 DPAPI 保护，手机通过 Android Keystore 解密配对信息。Windows 本地目录为 `%LOCALAPPDATA%\XiaoDengDesktop`，其中有加密密钥、手机地址和最近一次操作的状态。请勿分享这些文件。局域网认证不对所有命令内容加密。
- 语音识别使用本地 Vosk，不保存麦克风录音。应用另有新闻、天气、聊天、视频和文档入口。新闻默认安排北京时间每日 08:00 和周日 20:00 联网获取并尝试播报，可在「热点新闻 → 播报设置」关闭。天气站默认留空，如需天气，请在本地设置 [Brief.java](../app/src/main/java/home/xiaodeng/Brief.java) 的 `CITY` 与 `STATION`，不要提交个人配置。
- 仅在主动给配对脚本加上 `-DeepSeek` 并在本机隐藏输入框提供自己的密钥后，未匹配的对话才可能发送到 DeepSeek。可在设置中删除密钥。云端对话不用于决定电源操作。
- 文档任务经确认可能把口述文本交给已登录的本机 Codex 客户端。视频检索可能把片名发送到腾讯视频，选集解析还依赖 Node.js、Chrome 和 `playwright-core`。这些扩展依赖外部服务或指定应用，未纳入本版电源功能验证，不影响基本配对。

## 第三方组件与许可

仓库不附带以下依赖的二进制文件或模型。各组件沿用上游许可。分发 APK 前请核对各组件的许可声明和需要随附的文件。

| 外部组件 | 用途与上游许可 |
| --- | --- |
| Vosk Android 0.3.47、中文小模型 0.22 | 离线语音识别，[Vosk](https://github.com/alphacep/vosk-api/blob/master/COPYING) 和 [vosk-model-small-cn-0.22](https://alphacephei.com/vosk/models) 均标注 Apache-2.0 |
| JNA 5.13.0 | 原生接口，[Apache-2.0 或 LGPL-2.1 及后续版本](https://github.com/java-native-access/jna/blob/5.13.0/LICENSE) |
| PyCryptodome 3.23.0 | 电脑端加密模块，[各文件许可说明](https://github.com/Legrandin/pycryptodome/blob/master/LICENSE.rst) |
| Playwright Core（可选） | 视频检索，[Apache-2.0](https://github.com/microsoft/playwright/blob/main/LICENSE) |

[返回首页](../README.md) · [截图与测试说明](images/README.md)
