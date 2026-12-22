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

## 控制器主界面

<p align="center">
  <img src="../images/controller.png" width="600" alt="控制器主界面预览。左侧为触控板，右侧为圆形方向键，两种模式上方都有播放时间轴">
</p>

<p align="center"><sub>主界面预览 · 左侧为触控板，右侧为圆形方向键</sub></p>

在触控板上轻扫选片、轻点确认，或用圆环控制方向、按中心确认。点右上角的图标切换模式，下次打开会沿用上次的选择。

触控板下方的快退和快进按钮可自定义跳转时长。电视返回播放位置和总时长后，控制器上方会显示时间轴。拖动可预览时间，松手后跳转到指定位置，实际进度以播放器返回的信息为准。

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
