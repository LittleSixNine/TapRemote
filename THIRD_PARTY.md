# TapRemote 第三方依赖及版权声明

TapRemote 项目代码采用 [GNU General Public License v3.0](LICENSE)（GPL-3.0-only）。保留各组件原有的版权、许可及免责声明。第三方数据和图片不在这份软件许可清单的授权范围内。

## 手机与手表共用的运行时组件

| 组件 | 版本与用途 | 许可全文 |
| --- | --- | --- |
| [jrs8205/Apple-tv-remote](https://github.com/jrs8205/Apple-tv-remote/tree/e0cd61255a368c6bd3c85012c381530c9484aa60) | `e0cd61255a368c6bd3c85012c381530c9484aa60` 的 Companion 协议代码，用于配对和遥控 | [GPL-3.0](licenses/Companion-GPL-3.0.txt) |
| [Bouncy Castle](https://www.bouncycastle.org/licence.html) | bcprov-jdk18on 1.86，密码算法 | [发行包许可原文](licenses/BouncyCastle-MIT.txt) |
| [dd-plist](https://github.com/3breadt/dd-plist) | 1.30，二进制属性列表解析 | [MIT 与源文件版权声明](licenses/dd-plist-MIT.txt) |
| [Kotlin 标准库](https://github.com/JetBrains/kotlin/tree/v2.0.21/libraries/stdlib) | kotlin-stdlib 2.0.21 | [Apache-2.0](licenses/Apache-2.0.txt) 及下列声明 |
| [Kotlin 协程](https://github.com/Kotlin/kotlinx.coroutines/tree/1.8.0) | kotlinx-coroutines-core-jvm 1.8.0 | [Apache-2.0 及上游版权声明](licenses/Kotlinx-Coroutines-Apache-2.0.txt) |

### Companion 修改记录

2026-12-19，TapRemote 在构建副本中将 `CompanionClient.kt` 的 `connected()` 从 private 改为 public，以复用已建立的连接加载和启动电视应用。修改由源码中的 `protocol.sh` 执行。上游的 FakeAccessory、FakeAppleTv、TestSrpServer 仅用于测试。

### Kotlin 标准库

Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.

根据 [Kotlin 2.0.21 第三方声明](https://github.com/JetBrains/kotlin/blob/v2.0.21/license/README.md)，JVM 标准库包含以下来源。

- 集合实现部分源自 GWT，Copyright 2007-08 Google Inc.，使用 Apache-2.0。
- UnsignedJVM 部分源自 Guava，Copyright 2011 The Guava Authors，使用 Apache-2.0。
- MathJVM 反双曲函数部分源自 Boost，Copyright Eric Ford & Hubert Holin 2001，使用 [Boost Software License 1.0](licenses/BSL-1.0.txt)。

## 构建环境

以下工具由构建机使用，构建脚本不会将它们作为运行时依赖传给 D8。

- [Kotlin 编译器](https://github.com/JetBrains/kotlin/tree/v2.1.21/license)、kotlin-script-runtime、编译器用 kotlin-stdlib 均为 2.1.21，另有 kotlin-reflect 1.6.10 和 JetBrains annotations 13.0。各制品声明 [Apache-2.0](licenses/Apache-2.0.txt)。另见[编译器 NOTICE](licenses/Kotlin-Compiler-NOTICE.txt)及上游随附的第三方组件说明。
- [trove4j 1.0.20200330](https://repo.maven.apache.org/maven2/org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.pom) 使用 [LGPL-2.1](licenses/LGPL-2.1.txt)。

运行时和编译期共用同一份协程库。JDK、Android SDK 与构建工具由开发者自行安装。

播放信息通道参考 [pyatv](https://github.com/postlund/pyatv) 的 AirPlay 2 会话、数据帧和 MediaRemote 消息定义，用 Kotlin 实现，不依赖 Python 运行时。[MIT 声明](licenses/pyatv-MIT.txt)。本地协议构建为 PairVerify 添加通道标签参数，保留 Companion 默认值。

<!-- end-shared-notices -->

[依赖清单](dependencies.lock)列出构建时下载的文件及校验值。项目代码的许可不改变第三方数据、图形和商标的权利归属。下列来源说明中尚未确认的再分发许可，在公开仓库或发布安装包前仍需处理。

## 手机端系统应用图标

可通过本地环境变量 `REMOTE_TV_ART` 指定独立的横版图标目录，构建时校验该目录的 `WEBP-SHA256SUMS`。本地覆盖素材不随源码提供，分发前需要单独核实授权。

默认构建使用 Apple 官方图片。音乐、Apple TV、照片、播客、FaceTime 和健身采用 App Store 方形原图，Arcade 和设置采用 [Apple 应用目录](https://www.apple.com/apps/) 图片，App Store 使用[官网图标](https://www.apple.com/app-store/)。其余四项来自 Apple TV 使用手册。直接来源与 SHA-256 校验值见 [dependencies.lock](dependencies.lock)。原图不随本源码包分发。构建准备阶段由 prepare.sh 根据 dependencies.lock 获取并校验，打包后无需运行时下载。图片权利归原权利人，未核实公开再分发许可。对外发布前应单独检查[苹果使用指南](https://www.apple.com/legal/intellectual-property/guidelinesfor3rdparties.html)。

| 资源 | 官方手册 |
| --- | --- |
| Sing | [Apple TV 4K](https://support.apple.com/guide/tv/sing-atvbd965bc0d/tvos) |
| 电脑（家庭共享） | [Apple TV 4K](https://support.apple.com/guide/tv/send-your-mac-library-media-to-apple-tv-4k-atvbc876df1e/tvos) |
| 搜索 | [Apple TV 4K](https://support.apple.com/guide/tv/search-atvb8f84a271/tvos) |
| Campo | [Apple 图源](https://ipcdn-web.apple.com/assets/v2/web/84d895af-2113-45ce-ac10-6ceec9eab9f7) |
| Siri（com.apple.campo） | [iPhone 的 Siri 应用方图](https://support.apple.com/en-us/guide/iphone/iphv6zwrg8jvfgr/ios)，居中显示 |

手机端构建仅使用 dependencies.lock 中经校验的 Apple 官方手册图和商店图。HBO Max 使用 [Apple 商店条目 1666653815](https://apps.apple.com/us/app/id1666653815) 的 800×480 tvOS 横图，地址和校验值见 dependencies.lock。上述图像的公开再分发许可未确认。

## 红外码表

码库、索引、协议参考及各自的许可见[红外码表来源与许可](IR_LICENSES.md)。

## 品牌标志

- 品牌标志按[逐个来源](ir/brands/sources.tsv)取自厂商网站、[Worldvectorlogo](https://worldvectorlogo.com/)、[Logo.wine](https://www.logo.wine/)、[Home Assistant Brands](https://brands.home-assistant.io/)、Wikimedia Commons、英文 Wikipedia 和 [Simple Icons 14.15.0](https://github.com/simple-icons/simple-icons/tree/14.15.0)，将 SVG 等比例栅格化用于本地识别。保留 [Simple Icons CC0 文本](licenses/IR-SimpleIcons.txt)。标志的商标及单个文件授权需另行核对，未认定全部可公开分发。图标与码表独立，公开版本可仅保留空的 sources.tsv，自动使用文字。


### 品牌名称与图标显示

[品牌对照表](docs/IR-brands.csv) 中 existing 表示沿用已有名称，IRext 为[数据库](https://github.com/irext/database/tree/fb3b471d73e118463cf609e096188f837fa8d684/db)中 TV、音频分类的品牌名称，ZOL 参考[电视](https://detail.zol.com.cn/digital_tv/)、[音箱](https://detail.zol.com.cn/speaker/)、[投影机](https://detail.zol.com.cn/projector/)等产品分类，manual 和 reviewed 为人工整理的中文常用名或检索别名。数据库许可见 IR-Database.txt。中文名不是商标注册名称的认证。品牌原名保留，可用于检索，名称映射不改变设备绑定。

应用离线读取 ir/brands/ 中的 PNG。sources.tsv 按文件名记录来源，bounds.tsv 仅记录部分图标在原画布上的可见区域，列顺序为标识、左、上、宽、高，单位为像素。来源网站不代表品牌方授权。单个标志的版权与商标范围需在公开发布前另行核对。

### 电视品牌补充

本地预览新增的图标来源包括[中关村在线品牌大全](https://www.zol.com.cn/brand.html)、[厂商产品索引](https://product.zol.com.cn/products/word_index.html)及[牡丹](https://www.peony.cn/)、[数源](https://www.soyea.com.cn/)、[歌林](https://kolin.com.tw/)、[奇美](https://www.chimei.com.tw/)等品牌官网。原始图片地址见 [sources.tsv](ir/brands/sources.tsv)。不推定品牌标志可随开源项目公开再分发。
[品牌明细](docs/IR-brands.csv)中的「遥控器对照」表示参考[万能遥控器代码表](https://developer.aliyun.com/article/527604)中的中英文对应关系。「别名核对」包含对码库拼写变体的人工核对，译法如有差异以品牌原名为检索依据。高路华与 CONROWA 的关系另见[通海高科公司资料](https://emweb.securities.eastmoney.com/PC_HSF10/CompanySurvey/Index?code=SZ000991&type=web)。品牌标识不等于独立厂商数，同一品牌不同拼写有时分别指向不同遥控方案。

### 海外电视与国内旧品牌增补

图标已按原始来源分别登记在 [sources.tsv](ir/brands/sources.tsv)，包括 [Manua.ls 电视说明书](https://www.manua.ls/television-and-multimedia/televisions)、[Mandis 品牌目录](https://mandisremotes.com/en/brands/)、[Emerson Radio](https://www.emersonradio.com/)、[禾联标志文件](https://commons.wikimedia.org/wiki/File:Heran_Logo.png)及厂商资料。朝野使用 [ASANO 电视说明书第 2 页](https://www.technopark.ru/photos/312847/instruction/instrukciya-televizor-asano-43lu8010t.pdf#page=2)中的独立标志，Olevia 与 Syntax-Brillian 使用[厂商演示文档首页](https://media.corporate-ir.net/media_files/irol/14/146224/BRLC_041607_General.pdf#page=1)中的标志。部分历史标志分辨率较低。公开再分发前仍需核实各标志的授权。

品牌对照表的「名称核对」包括厂商名称、惯用中文译法和遥控表别名。参考 [LG 品牌史](https://www.lg.com/cn/about-lg/brand-story)、[美齐显示器资料](https://news.zol.com.cn/2003/1210/78522.shtml)、[中新科技资料](https://money.finance.sina.com.cn/corp/go.php/vCI_CorpInfo/stockid/603996.phtml)、[电视遥控代码表](https://jingyan.baidu.com/article/0eb457e5dcbd7f03f0a9057c.html)等。GoldStar 使用金星社，与 Jinxing 金星保留各自标识。「中文检索音译」由本项目整理，便于按读音搜索，保留原文及原有红外分组。
