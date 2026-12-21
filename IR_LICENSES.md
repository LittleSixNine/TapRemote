# TapRemote 红外码表来源与许可

适用于手机端的 `ir/catalog.gz` 和增补数据 `ir/additions.tsv.gz`。TapRemote 提取音量加减、静音和电源键，转换波形，排除冲突记录，再按品类和品牌去重。各来源保留各自的许可及版权声明。

## 直接使用的码库

| 来源与固定版本 | 使用范围 | 上游许可及说明 |
| --- | --- | --- |
| [Flipper Devices IRDB](https://github.com/flipperdevices/IRDB/tree/f7b15366521cc81ba11b341538f0097bddbb748b) | 电视、功放，3,482 份文件 | 仓库声明 [MIT](licenses/Flipper-0.txt)，部分文件另有 [AGPL-3.0](licenses/IR-AGPL-3.0.txt) 声明，© 2021–2023 Ysard。 |
| [Flipper-IRDB 社区库](https://github.com/Lucaslhm/Flipper-IRDB/tree/677dcea60a8bcfb4071062bbb6bf518768505628) | 电视、通用电视遥控器、功放、回音壁和音箱，711 份文件 | [CC0-1.0](licenses/Flipper-1.txt) 不覆盖 [2319685](https://github.com/Lucaslhm/Flipper-IRDB/commit/2319685f2cbf0cd3f809609622cade14d24fb819) 之前的提交。 |
| [IRext database](https://github.com/irext/database/tree/fb3b471d73e118463cf609e096188f837fa8d684) | `irext-binaries_20260929.zip` 中的电视和音频数据，2,181 条记录 | [MIT](licenses/IR-Database.txt) |
| [SmartIR](https://github.com/smartHomeHub/SmartIR/tree/3dca407e3c475b57c02c08b97ae521a4ef0bbf43/codes/media_player) | 48 份媒体播放器配置 | [MIT](licenses/IR-SmartIR.txt) |
| [NOXCIS infrared-codec-db](https://github.com/NOXCIS/infrared-codec-db/tree/7d5801af6b29e381ec027323864f370cc4d896aa) | 电视和功放，3,287 份文件 | 导出文件标注 [AGPL-3.0](licenses/IR-AGPL-3.0.txt)。[上游声明及改动记录](licenses/IR-NOXCIS.txt)说明其数据来自 Mi Remote，原始数据的再分发许可尚未确认。 |

表中数量为合并前的输入数。仓库级许可不替代单个文件的声明，以上引用不代表已取得整库的公开再分发授权。

## 索引和协议参考

- [SimpleRemote 的 IRext 索引](https://github.com/CoriumCake/SimpleRemote/blob/4c6b37bf6744083068374a3169f227eb899c5784/app/src/main/assets/ir/irext_index.json) 提供设备类别、品牌和有效键，见[索引 MIT 许可](licenses/IR-Index.txt)。
- [IRext core](https://github.com/irext/core/tree/471f9688a6639dab16b74c7be26e02a3dbd359b2) 用于核对键序和解码规则，见[核心 MIT 许可](licenses/IR-Core.txt)。客户端不加载其原生库。
- [Mi TV 4S 协议讨论](https://www.hifi-remote.com/forums/viewtopic.php?t=102671) 提供技术参数。TapRemote 自行生成一组波形，未收录帖子或论坛文件。
- Flipper 文件解析参考[文件格式](https://developer.flipper.net/flipperzero/doxygen/infrared_file_format.html)与[协议参数](https://github.com/flipperdevices/flipperzero-firmware/tree/dev/lib/infrared/encoder_decoder)。

手机端构建时将相关许可文本复制到 `assets/ir/`。码表生成步骤及覆盖统计见[红外遥控说明](docs/Infrared.md)。
