# 广科课程表

面向广东科技学院学生的开源 Android 应用，本地直连教务系统、学习通与宿舍电费服务，提供课表、校园服务、宿舍电量、待办与桌面小部件。

> **免责声明**：项目由个人维护，与学校官方无关。学校信息与通知请以[广东科技学院官网](https://www.gdust.edu.cn/)为准。

本仓库是 `gdust-v2` 的唯一主仓：
- **最新正式版本**：`20261222-082824`（`versionCode` `20261225`）
- **当前 PR 候选版本**：`20261224-192101`（`versionCode` `20261226`），tag、云端构建、签名与发布待 PR 合并后执行
- **附属子工程**：`nexio/` 保留 Nexio 最新跨端独立子工程，`legacy/kedian/` 保留旧合体 App/CLI 形态；两者尚未统一数据，也不代表所有功能已迁入主 App

## 下载

- [直接下载最新正式 APK · 20261222-082824](https://github.com/suiren0219/gdust-v2/releases/download/20261222-082824/gdust-v2-20261222-082824-release.apk)
- [更新日志](CHANGELOG.md) · [全部版本与附件](https://github.com/suiren0219/gdust-v2/releases)

正式版适用于 **Android 13（API 33）及以上**；开发中的功能以各 PR 为准。

日期版本 tag 通过 GitHub Actions 编译并执行双变体单元测试；正式安装附件由该云端 unsigned APK 在维护者本机使用原正式证书完成签名后上传。Actions 中的 unsigned artifact 仅供构建核对，不是正式安装包，详见[开发指南 · GitHub tag 打包](docs/EXTENDING.md#github-tag-打包)。

## 功能

完整的功能状态、待完善项、建议计划和调用接口见[功能与接口清单](docs/FEATURES_AND_APIS.md)（随每次更新同步维护）。

| 功能 | 说明 |
| --- | --- |
| 课表与教务 | 导入整学期课表，保留实际周次、单双周和独立调课；支持学校门户／教务双来源成绩、学校原始平均绩点、课程提醒及课表自动同步。 |
| 校园服务 | 查看校历与公告，通过学校认证或网页入口连接教务和学习通。 |
| 宿舍电量 | 查询余量和近期用电，查看本机趋势与历史。实际查询由绑定、更新提示策略和 Android 后台调度共同决定；预设不是“后台采集总开关”。查询可发送低电量、异常掉电预警。 |
| 待办 | 手动记录、分类和完成事项。学习通同步项可带截止时间并参与到期提醒，手动截止时间编辑仍待完善。获得通知使用权并开启功能后，可从学习通推送提取待办。另有默认关闭的夜间分批同步：22–06 点、最多三课／至少 30 分钟，仅读列表；真实空作业页可能阻塞轮转，详见功能清单。 |
| 桌面小部件 | 课表 5 款、电量 5 款、待办 4 款，共 14 款；应用内按三类入口选择尺寸，统一 Nexio 实底卡、日夜主题与 4×1 横条。课表展示时间、课程与地点，电量展示真实余额及状态胶囊，待办支持查看和一键完成。本机缓存为数据来源；更新由对应操作与后台调度策略决定。 |
| 外观与材质 | **设置 → 外观与数据 → 卡片外观与玻璃材质**提供柔光玻璃、液态玻璃、清透磨砂、水彩彩玻、极光棱边、暖纸轻卡、纯色无材质七套风格，内置今日卡／课表卡实时预览窗与折射强度、倒角边光、模糊半径、底衬通透度、课表文字配色五项光学微调，所有玻璃底衬均受 WCAG ≥ 4.6:1 安全对比度底线保护。 |
| AI 学习助手 | 可选功能，使用你配置的 OpenAI 兼容服务对话，并内置高校学习建议；默认会随请求附加本机已导入的课表与未完成待办摘要，可在页面关闭。发送前可查看并编辑消息；不附加登录凭据。 |
| 公告总结 | 可选功能，使用你配置的 OpenAI 兼容服务处理公告。 |

> 以下截图来自历史版本，实际页面随版本调整。

<p align="center">
  <img src="docs/screenshot-schedule.png" width="230" alt="课表"/>
  <img src="docs/screenshot-power.png" width="230" alt="宿舍电量"/>
  <img src="docs/screenshot-login.png" width="230" alt="扫码登录"/>
</p>

## 当前维护记录

### 2026-12-24 · gdust / Nexio 普通课表 JSON 互通（本次 PR）

以 `origin/main @ 748742695013d4dcaf6f16c54051692eefba291d` 为基线，只在广科侧对齐 Nexio 普通分享文件；不要求修改 Nexio。

- **双向导入导出**：广科导出路径为「设置 → 外观与数据 → 备份与日志 → 导出通用课表 JSON（Nexio）」，Nexio 选择「JSON 文件导入」；反向导入会在广科新建独立课表，不覆盖学校课表。
- **交换边界**：仅支持非空课表、周一开学、1–30 周及广科 4+4+2 标准作息；不支持的教学周重组、有效假期例外、多套作息、自定义时间、单日调课、跨时段连堂或自定义节次名称会明确拒绝。应用备份和个人云分享是不同操作。
- **验证状态**：`ProductionDebug` 与 `PreviewDebug` 各 107 套／1059 项测试通过，失败／错误／跳过均为 0。原版 Nexio 内存 SQLite 实际落库、重新读取和双向文件往返通过；Android Nexio 界面／SAF 与真机未测。候选版本 `20261224-192101`／`versionCode 20261226`，待 tag 云端构建和发布流程完成。

### 2026-12-22 / 2026-12-21 · 历史维护记录

- **`20261222-082824`（已公开发布）**：tag 合并提交 `00555ac510b0653f8c1df07ac21d4260c43d7b9c`，在 PR #39 中将 AI JSON 存储契约、外观备份键归一化和课表时间计算移到 data 层；独立课表目录现在只解析当前选中的文档，其他课表在切换时按需解析。正式 APK 来自该 tag 的云端 unsigned 产物，本机以原正式证书完成 v3 签名与 16 KiB 对齐后发布。
- **`20261221-220611`（已公开发布）**：tag 合并提交 `fb32fae3c84791122fbace61f85ca2a064b634c2`，在 PR #37 中优化了课表同步写入、待办 JSON 快照和宿舍采样读取：同步写盘迁移到 IO 并保留会话代数保护，重复 JSON 解析和过期采样回写得到抑制；本地与 Actions 使用四个 Gradle worker。正式 APK 来自该 tag 的云端 unsigned 产物，本机以原正式证书完成 v3 签名与 16 KiB 对齐后发布。此前的宿舍闪退修复与兼容登录记住凭据仍保留，验证码仍需每次手动输入。
- 更早的 PR #34／#35／#33／#32／#31 与审计加固详细记录见[功能与接口清单](docs/FEATURES_AND_APIS.md)与[更新日志](CHANGELOG.md)。

## 数据、隐私与课表互通

### 本地直连与凭据存储

- 应用直连学校门户、正方教务、学习通和完美校园。项目没有自建账号系统或遥测服务。
- 原生登录流程将会话凭证存入本机加密存储，密码不写入应用存储（兼容登录主动勾选“记住账号和密码”后才写入加密存储，验证码仍需每次手动输入）。应用内网页登录使用 Android WebView 管理网页会话。
- 活动日志默认关闭，确认后仅保存在本机 noBackup 私有目录，普通日志 2×128 KiB、最近崩溃至多 8 KiB；不自动上传，导出由系统文件选择器交给用户决定位置。日志不进入应用 JSON 备份。
- 使用 AI 功能时，对话会发往你配置的服务；AI 学习助手默认附加本地学期、课表和未完成待办摘要，可在页面关闭。完整课表／待办记录不写入对话历史，但会随请求发送。

### 通用课表 JSON 与应用备份

- **广科 → Nexio**：**设置 → 外观与数据 → 备份与日志 → 导出通用课表 JSON（Nexio）**，然后在 Nexio 选择「JSON 文件导入」，直接打开 `gdust-schedule-日期.json`，无需转换。新导出使用 Nexio 可保存的版本化空教学周规则；若旧文件因 `teaching_week_reorganizations` 为空数组而报规则错误，请从广科当前课表重新导出。其他导入错误仍应按具体原因检查。
- **Nexio → 广科**：用普通课表分享文件，在广科选择「导入文件」→「导入独立课表」，不会覆盖学校课表。直接交换限周一开学、1–30 周、广科 4+4+2 标准作息的非空课表；门户周快照、有效教学周重组、多套作息、单日例外、自定义时间或跨时段连堂不能直接交换。
- **应用备份**：点击「导出应用备份」生成 `gdust-backup-日期.json`，仅用于广科恢复，包含学校课表与校历、待办、用电采样和部分外观／查询偏好；若已绑定宿舍，还会包含宿舍绑定字段。它不含独立课表、学校登录凭据或会话，但仍含个人数据，不要当作通用课表分享。

## 本地开发

准备 **JDK 21**、**Gradle 9.7.1** 和 **Android SDK 37**（最低运行版本 Android 13 / API 33，目标版本 API 35）。根 Android 工程未附带 Gradle Wrapper，请使用本机 Gradle，通过 `ANDROID_HOME` 或 `local.properties` 配置 SDK 路径：

```bash
gradle --max-workers=4 --no-parallel \
  :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest \
  :app:assembleProductionDebug :app:assemblePreviewDebug
```

Debug APK 位于 `app/build/outputs/apk/production/debug/app-production-debug.apk`。更多构建环境、签名发布、源码入口与验收方法见[开发指南](docs/EXTENDING.md)。

## 工程入口

根目录 `settings.gradle.kts` 仅包含 `:app`、`:chaoxing-core` 与 `:nexio-ui`；其余子工程各自维护独立构建入口。

| 路径 | 职责与入口 |
| --- | --- |
| `app/` | 主 Android 应用，使用根目录 `settings.gradle.kts` |
| `chaoxing-core/`、`power-core/` | 学习通与宿舍电量共享核心库，由各宿主按需引用（说明见[chaoxing-core](chaoxing-core/README.md) / [power-core](power-core/README.md)） |
| `nexio-ui/` | 主 Android 应用使用的固定版本控件库，来源见 [NOTICE.md](NOTICE.md) |
| `independent-apps/` | 独立学习助手与宿舍电量应用，见[工程说明](independent-apps/README.md) |
| `nexio/` | 保留跨端实现的独立 Gradle 工程，见[集成说明](nexio/INTEGRATION_README.md) |
| `legacy/kedian/` | 旧合体 App 和 CLI 示例，复用根目录核心库，见[工程说明](legacy/kedian/README.md) |

主应用、独立应用、Nexio 和 legacy 各有构建入口；在根目录运行 Gradle 不会聚合构建全部子工程。共享核心库的构建应顺序执行。来源快照的 `refs/source/*` 和 `source/*` 引用只保存在本地，不使用镜像或全分支推送发布。

## 许可

项目采用 **GNU AGPL-3.0**。第三方代码的来源、版本与许可见出处说明：[LICENSE](LICENSE) · [NOTICE.md](NOTICE.md)。
