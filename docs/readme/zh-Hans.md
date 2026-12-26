<p align="center">
  <img src="../images/tapremote.png" width="100" alt="TapRemote 圆盘图标">
</p>
<h1 align="center">TapRemote</h1>
<p align="center"><strong>用 Android 手机和 Wear OS 手表遥控 Apple TV</strong></p>

<p align="center" dir="ltr">
  <a href="https://github.com/LittleSixNine/TapRemote/releases/latest/download/TapRemote.apk"><img src="../images/download/zh-Hans-phone.png" width="204" alt="下载手机端 · Android APK"></a>
  &nbsp;
  <a href="https://github.com/LittleSixNine/TapRemote/releases/latest/download/TapRemote-Wear.apk"><img src="../images/download/zh-Hans-watch.png" width="204" alt="下载手表端 · Wear OS APK"></a>
</p>

**简体中文** · [繁體中文](zh-Hant.md) · [English](../../README.md) · [日本語](ja.md) · [한국어](ko.md) · [Deutsch](de.md) · [Français](fr.md) · [Español](es.md) · [Italiano](it.md) · [Português](pt.md) · [Русский](ru.md) · [العربية](ar.md) · [ไทย](th.md) · [Tiếng Việt](vi.md) · [Bahasa Indonesia](id.md)

## 手机播放控制

<p align="center">
  <a href="../images/playback-details.png"><img src="../images/playback-details.png" width="32%" alt="播放详情"></a>
  <a href="../images/ring-seek.gif"><picture><source media="(prefers-reduced-motion: reduce)" srcset="../images/ring-seek.png"><img src="../images/ring-seek.gif" width="32%" alt="圆盘调节进度"></picture></a>
  <a href="../images/sleep-timer.png"><img src="../images/sleep-timer.png" width="32%" alt="定时关机"></a>
</p>

<p align="center"><sub>图中为虚构节目。配对隔空播放后可查看详情，能否显示封面、调节进度取决于播放器。</sub></p>

- **播放详情**　点封面或片名，查看进度、输入时间或添加本次播放书签。
- **圆盘调节进度**　沿外圈顺时针转动，预览从 17:12 变为 17:30，松手就能快进 18 秒。逆时针转动可后退。
- **定时关机**　上滑打开应用列表，点「定时」，选择 30 分钟后让 Apple TV 休眠，也可以只暂停播放。

## 控制器主界面

<p align="center">
  <img src="../images/controller.png" width="600" alt="控制器主界面预览。左侧为触控板，右侧为圆形方向键，两种模式上方都有播放时间轴">
</p>

<p align="center"><sub>主界面预览 · 左侧为触控板，右侧为圆形方向键</sub></p>

在触控板上轻扫选片、轻点确认，或用圆环控制方向、按中心确认。点右上角的图标切换模式，下次打开会沿用上次的选择。

<details>
<summary>播放配对、手势、定时权限与自定义设置</summary>

手机主界面的时间轴可拖动时，手指沿外圈画圈就能预览进度。顺时针快进，逆时针快退，默认一圈 60 秒。慢转时每秒一小格，每 5 秒一大格。松手跳转，滑入圆心取消。原地按住外圈仍可持续控制方向。

触控板下方的快退和快进按钮可自定义跳转时长。电视返回播放位置和总时长后，控制器上方会显示时间轴。拖动可预览时间，播放器允许时松手提交跳转，实际进度以播放器返回的信息为准。

在设置里配对「播放详情」后，点节目摘要或左侧已播时间进入详情。标题、封面和控制项按当前播放状态显示。点右侧时间切换剩余时间、预计结束时间和总时长，暂停或未知倍速时略过预计结束时间。设置 → 播放 → 播放能力诊断可查看当前电视回报。

按住时间轴，手指向上移得越远，左右拖动调节得越细。电视没有声明定位能力时，可先试着拖动进度条或转动主圆盘。跳转得到确认后，详情页会开放精调。点「精确定位」，沿圆周转动，默认一圈 60 秒，确认后跳转。「输入时间」接受秒数、如 12:30 或 1:12:30 的时间码。识别出节目后可保存本次播放书签，换片、断开或离开遥控页后清除。一次已确认的跳转达到 30 秒时，可在 6 秒内撤销。上一项、下一项由播放器能力决定，和快进快退分开。

上滑打开应用列表，顶部默认有「定时」「夜间」「防误触」。长按任意胶囊即可排序或更换，最多固定三个。「…」收纳未固定的操作、编辑和设置。夜间降低遥控页亮度并减少振动，防误触锁定后按住锁形按钮 1 秒解锁。

**定时关机**　可设置 1 到 180 分钟，到点让所选 Apple TV 休眠或暂停播放。点击倒计时可修改、延长 15 分钟或取消。允许「闹钟和提醒」可提高准时性，允许通知可在锁屏管理。保持手机与电视在同一局域网，避免强行停止应用。换电视、手动断开或重启手机后取消，延迟超过 1 分钟或到点无法连接时不补发。电视屏幕能否随 Apple TV 一起关闭取决于 HDMI‑CEC 联动。

**定时权限检查**　首次打开定时时，若有需要处理或手动核对的项目，会先显示检查页。点「去开启」可申请权限或进入系统设置，返回自动刷新。通知可选，未授权也能点「继续」。设置时或倒计时中，可从底部「定时权限检查」再次进入。

后台活动显示「已限制」时，在应用信息中检查耗电管理。电池优化显示「系统管理」是正常状态，只有遇到锁屏定时失效时才建议尝试调整。OPPO 等机型还会提示手动检查自启动。若没有对应入口，在系统设置里搜索「自启动」。系统不支持直达时，会尝试打开应用信息或设置首页。

**显示与布局**　在设置中选择节目与进度、仅进度或仅遥控，调节封面和环境色。底部按键可选标准、左手、自定义和三档大小。长按拖动或依次点两个按键交换，点「保存」生效。

**遥控操作**　在「圆盘灵敏度」中选择每圈 30、60 或 120 秒，试转并调节起手灵敏度。「振动强度」可以分别调整按键、圆盘刻度，轻柔触感会省略细格。试用不会控制电视。触感表示手机识别了手势，执行结果以电视回报为准。

</details>

## 功能截图

<p align="center">
  <img src="../images/app-order.png" width="30%" alt="应用排序与隐藏页面，右侧横纹可拖动">
  <img src="../images/ir-editor.png" width="30%" alt="手动添加红外遥控器，为各按键填写编码">
  <img src="../images/watch.png" width="30%" alt="Wear OS 手表上的触控板和播放控制">
</p>
<p align="center"><sub>应用排序与隐藏 · 自定义红外按键 · Wear OS 遥控器</sub></p>

- **切换应用**　从遥控区底部上滑，点图标打开应用。可以[手动排序或按使用频率排列](../AppSorting.md)，隐藏的应用在两种模式下都不显示。
- **输入文字**　用手机键盘在 Apple TV 上搜索片名、输入文字。
- **快捷控制**　在锁屏或通知栏控制播放，也可从快捷设置打开遥控器。
- **红外音量控制**　如果 Apple TV 无法调节电视或音响的音量，可用带红外发射器的手机直接控制。支持[自定义导入红外码](../Infrared.md)。
- **切换电视**　点顶部名称选择 Apple TV。每台电视分别保存应用顺序、隐藏列表和红外绑定。
- **手表遥控**　Wear OS 手表可独立配对和遥控 Apple TV，转动表冠调节音量。

## 桌面小组件

<p align="center">
  <img src="../images/widgets.gif" width="380" alt="桌面组件动态预览，从上到下为默认 4×2、展开 4×3 和精简 4×1">
</p>

<details>
<summary>常见问题</summary>

**切回遥控器时会重新连接吗？** 已有连接可用时直接复用。重连期间按键暂时停用，超过 1 秒会在电视名称旁显示转圈，超过 5 秒会显示唤醒提示。连接失败后可点提示重试。

**找不到电视或换路由器后连不上？** 确认 Apple TV 已唤醒，检查访客网络、设备隔离和 VPN 设置，再回到设备列表重新搜索。配对失效时，长按设备名称，选择忘记后重新配对。

**能选片却调不了音量？** 先检查 Apple TV 的「设置 → 遥控器与设备 → 音量控制」。如果手机支持红外，打开 TapRemote 设置中的「音量 → 音量键使用手机红外功能」，选择品牌并测试后绑定。音量按钮顶部的红点亮起表示手机已发出红外信号。

**如何调整应用顺序？** 在「电视应用 → 应用排序」中选择默认排序或按使用频率排序。默认顺序可以拖动编辑，隐藏的应用在两种模式下都会隐藏。

**如何切换语言？** 手机和手表默认跟随系统语言，支持 15 种语言。手机在「设置 → 语言」中切换，手表在选择电视页或遥控菜单中切换。

支持简体中文、繁体中文、英语、日语、韩语、德语、法语、西班牙语、意大利语、葡萄牙语、俄语、阿拉伯语、泰语、越南语和印度尼西亚语。系统语言没有对应翻译时使用英语。

</details>

## 网络与隐私

TapRemote 无需注册，通过局域网连接 Apple TV。配对凭据在本机加密保存，应用启动次数和红外配置也保存在本机。

手机默认开启「商店图标」。查询图标时会向 Apple 发送应用标识和商店地区。可在「设置 → 电视应用」中关闭，内置图标仍可使用。[查看隐私说明](../../PRIVACY.md)

## 本地构建

需要 Bash、JDK 21、Android SDK Platform 35、Build Tools 35.0.0、Python 3、curl、tar 和 shasum。设置好 `JAVA_HOME` 和 `ANDROID_HOME` 后，在本文件所在目录执行以下命令。

```bash
bash prepare.sh
bash build.sh
```

第一步按 [dependencies.lock](../../dependencies.lock) 下载并校验依赖。第二步运行控制器测试和本机回环测试，默认使用本地调试签名生成两个安装包。手机和手表共用包名 `com.tapremote.android`。自建签名与官方签名不同，不能直接覆盖安装。若需自定义签名，可将 `TAPREMOTE_SIGNER` 设为外部签名程序的绝对路径，程序依次接收已对齐的 APK 路径与签名输出路径。

| 设备 | 构建产物 |
| --- | --- |
| Android 8.0 及以上手机 | `build/TapRemote.apk` |
| Wear OS 手表（API 28 及以上） | `build/TapRemote-Wear.apk` |

只运行测试时可先执行 `bash prepare.sh --test`，再执行 `bash build.sh test`，无需下载应用图片。依赖缓存默认为 `.cache`，可通过 `REMOTE_CACHE` 指定。SDK 布局不同的环境可分别设置 `ANDROID_JAR` 和 `BUILD_TOOLS`。

## 项目与许可

TapRemote 是独立开发的第三方客户端，与 Apple 无隶属关系。项目代码采用 [GNU GPL 第 3 版](../../LICENSE)（`GPL-3.0-only`）。第三方代码和素材各自的许可及使用范围见[第三方说明](../../THIRD_PARTY.md)。

[隐私说明](../../PRIVACY.md) · [参与贡献](../../.github/CONTRIBUTING.md) · [报告安全问题](../../.github/SECURITY.md)
