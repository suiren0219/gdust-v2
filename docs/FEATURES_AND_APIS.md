# 广科课程表：功能、待完善项与接口清单

## 当前维护记录（2026-12-12）

### 7 套卡片外观方案、Nexio 光学渲染引擎与可视化画廊（2026-12-12）

源码基线为 `main`（`5dcc9d88a19f635a7e5f443b8cc1933948566efd`，已包含下方全面 Nexio UI 重构与两轮深度打磨）加本次 6 路并发整合改动。借鉴 `NexioSchedule`（`AppearanceConfig` / `SoftGlassSurface` / `CustomizeScheduleScreen`）与 `SoftGlass 0.1.4` 原生着色器能力，将全站卡片外观升级为 7 套高辨识度方案及可调光学微调系统：
- **7 套卡片外观方案（`UiStyle.kt` / `AppSurfaces.kt` / `Wallpaper.kt` / `WallpaperContrast.kt`）**：在兼容既有 `ui_style` 键（`SOFT` 柔光玻璃 / `LIQUID` 液态玻璃 / `FROSTED` 清透磨砂 / `NONE` 纯色无材质）基础上，新增 `TINTED_GLASS`（水彩彩玻：莫奈/课程主题色低饱和斜向水彩晕染）、`CRYSTAL_RIM`（极光棱边：高通透薄底衬 + 双层斜向高光棱边）与 `PAPER_FLAT`（暖纸轻卡：温润低眩光实底 + 左侧 3dp 圆头强调色条，无惧复杂壁纸）。`appCardSurface` 接入 `SOFT_GLASS_LIVE_SHADER` + `applySoftGlass` 实时折射与倒角方向光，`LIQUID`/`CRYSTAL_RIM` 启用 `liquidRefraction = true` 与 `.liquidClear()`；所有玻璃底衬继续受 `WallpaperContrast` WCAG ≥ 4.6:1 安全下限保护。
- **Nexio 同款光学微调与可视化画廊（`CardAppearanceEditor.kt` / `SettingsScreen.kt` / `Repository.kt` / `Themes.kt`）**：新增 5 个本机外观偏好键（`card_refraction` 5 档折射倍率、`card_edge_rim` 倒角边光开关、`card_blur_px` 0–24px 模糊半径、`card_surface_alpha` 0.12–0.92 基准底衬不透明度、`card_text_color` 课表彩色/纯色文字）并接入 `exportBackup` / `importBackup` 与 `App.widgetKeys` 自动刷新；设置 → 外观与数据 →「卡片外观与玻璃材质」提供今日卡/课表卡实时双态壁纸预览窗、7 套可视化样卡画廊、可展开光学微调面板与一键恢复默认。
- **全业务页与桌面小部件呼应**：移除 `TodayScreen.kt` 壁纸下强制锁死 `LocalMaterialNoneEnabled` 的旧覆盖，今日页、课表网格/议程卡（含课表显示设置内快捷换肤与文字配色切换）、电费、待办、AI 及 14 款桌面小部件均呼应 7 套卡片外观风格；`CZeroPreviewActivity.kt` 扩展支持 7 套外观、`card_*` 光学参数与 `appearance_editor` 路由。
- **范围边界**：本轮仅扩展卡片外观渲染、本地外观偏好键、预览矩阵与单测，并准备提升发版候选至 `20261212-161500`（`versionCode = 20261217`）以供日期 tag 云端打包；不改变业务网络接口（A01–A29）、鉴权、权限声明、后台调度或模块边界。

本次发布验证（正式版 `20261212-161500` / code `20261217`）：精确 tag 提交 `164077313e2900b32a40f1056b300577c922a8c2` 的 [Actions 构建 #48951292748](https://github.com/suiren0219/gdust-v2/actions/runs/48951292748) 成功，云端 `:app:testProductionDebugUnitTest`、`:app:testPreviewDebugUnitTest` 各 **93 套／968 项**（含新增 `CardAppearancePresetTest` 15 项），`:chaoxing-core:test` **12 套／120 项**，失败／错误／跳过均为 0；代码改动阶段亦在本地完成双变体单测、Debug/Release 构建及 API 36 模拟器 `emulator-5554` 7 套卡片外观与可视化画廊实拍肉眼验收（0 崩溃）。正式发布包基于云端 `unsigned.apk`（SHA-256 `76362134e7314c1bcc9a4cfa9757f43fbe45364f7b3d330fca0a3a1231a02491`）在本机以原正式证书完成 16 KiB 页／4 字节对齐与 APK v3 签名（签名前后 991 个载荷文件一致）；`emulator-5554` 实测从 `20261210-164000` 覆盖升级成功（首次安装时间保留，COLD 启动 1899 ms），设备实际 APK、本机签名包与 GitHub 回下载 APK 的 SHA-256 完全一致（`39fcfa904368b87c3839884be7ba8304ca686d204e55239a1fecaa24b438a674`，13,553,467 bytes）；[正式 Release 与六个验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261212-161500) 已发布。真机／Launcher 桌面小部件实际放置交互与真实联网业务仍未验证。

### 全面 Nexio UI 重构与冗余清理（2026-12-12，已合并推送至 `main @ 5dcc9d8`）

全面 Nexio UI 重构与冗余清理：整合分支 `refactor/nexio-ui-20261212`，源码基线为远端 `origin/main`（`fd7f32b056505a7b938ab222773fd9ddf1906a28`，已含 PR #29 卡片统一/公告降噪与 PR #30 文件导入/AI 附件/系统日历）加本次整合中的未提交改动。本轮按零文件重叠拆分为 11 个表现层与小部件分片并合体，覆盖 80 个修改文件与 1 个新增单测（`WidgetLayoutBudgetTest.kt`），净减 724 行冗余代码：
- **主题与对比度（`Design.kt` / `Themes.kt` / `UiStyle.kt`）**：`nexioColors()` 统一出口校准组件库与 `Ds` 深浅色及 Monet 动态色板，深色底回归 `#101010`、`surfaceContainerHigh/Highest` 抬升至 `#363636/#404040`、`primaryAction` 统一按白字对比度解析，`accentText`/`successText`/`danger` 保持 HCT tone 对比度护栏。
- **核心表面与壁纸可读性引擎（`AppSurfaces.kt` / `Wallpaper.kt` / `WallpaperContrast.kt`）**：无壁纸时外卡直接使用 Nexio 实底，避免纯底叠伪玻璃灰膜；有壁纸时启用带下限保护的壁纸遮罩（深色 0.60 起、浅色 0.50 起，保留 `dim` 滑杆全程变化至 0.85），宿主一次性通过 `wallpaperReadableDs()` 校准前景字色（≥ 4.6:1），`appCardSurface` 默认 `protectWallpaperText = true` 在独立背景采样上按黑白包络计算受保护底衬透明度，短字共用同一模型，顶栏标题与图标按未遮罩黑白包络分别保护（图标 ≥ 3.1:1）。
- **全页面统一与去冗余**：重构壳层/底栏/转场、公共组件及今日、课表、电量、待办、AI、公告、成绩、学习通、校园服务、设置、登录、MCP、日志、预览全部业务页面；业务页 `GlassCard` 调用、硬编码 `Color(0x...)` 及混用 `MaterialTheme.colorScheme` 均已清零。
- **桌面小部件（14 款）**：统一课表/电量/待办三类小部件的排版层级与日夜色资源，新增 `WidgetLayoutBudgetTest.kt`，并在合体回归中调整 `WidgetStyle.Space.row`（40f）与 `WidgetPresentation` 行高余量（+8f）以兼顾 1.3× 与 2.0× 大字号行数阶梯。
- **范围边界**：本轮仅重构 UI/主题/壁纸材质/小部件表现层及对应测试，不改变业务网络接口（A01–A29）、鉴权、权限声明、持久化键、后台调度或模块边界，未提升版本号。

本次整合验证：主工程 `testProductionDebugUnitTest`、`testPreviewDebugUnitTest` 各 **92 套／953 项**，失败／错误／跳过均为 0；`assembleProductionRelease`（含 R8 与 `lintVitalProductionRelease`）及 `assemblePreviewDebug` 均构建成功。在第一轮 30 张基础矩阵与 4 处细节修复后，追加完成第二轮 6 路并发全子页交互回归与 1.3× 大字号／深色壁纸深度打磨（覆盖 35 个页面、小部件与单测文件，含课表周选择器首行滚动修复、全子页 1.3× 大字号自适应排版与小部件多尺寸预算加固）；在本地 API 36 模拟器复验课表周选择器 1–20 周完整呈现及 1.3× 大字号深色壁纸关键页面，空闲宿主机冷启动期间零崩溃、零新增 ANR，验收后已将 `font_scale` 恢复为 `1.0`。尚未验证：真机／Launcher 实际桌面放置交互、正式签名与覆盖升级、以及真实联网业务数据；合并与推送状态以 Git 历史与远端为准，尚未发布新版本。

### 文件导入、AI 附件与系统日历（2026-12-11，已并入主干基线 `fd7f32b`）

文件导入、AI 附件与系统日历：分支 `feat/file-import-calendar-20261211`，源码基线 `7fe40b5d594b391fc0dd18f80cc23a17058465b8` 加本次 PR 的整合差异。新增 Android `VIEW`／`SEND` 文件入口和设置内文件选择，先在本机读取并预览，再选择导入或带入 AI 新对话。支持兼容课表 JSON 新增独立课表、本应用备份二次确认覆盖恢复、ICS 日历转个人待办；新增文件来源 `FILE_IMPORT`，保留已有课表。AI 支持文本、PDF、DOCX 提取及 PNG／JPEG／GIF／WebP 图片草稿，点击发送才发送至用户配置的模型；新对话先安全归档原会话，失败保留原内容。新增读写日历权限，仅显式同步时申请，将当前课表和未完成且有日期的待办写入本应用专用本地日历，每次原子替换该日历事件；无新增后台任务。

本次整合验证已完成：主工程双变体测试与打包通过，限定模拟器已验证文件打开方式、文本/PDF/DOCX/ICS 读取、课表 JSON 独立课表导入、ICS 去重、AI 附件草稿、日历权限拒绝与授权后重复替换。真实模型调用、全部文件提供方、完整视觉和系统日历提醒送达仍未验证。提交、推送和合并状态以本次 PR 与 Git 历史为准，尚未发布新版本；下列正式版本记录属于上一发布批次，不代替本次改动验证。

### 上一正式版本（2026-12-10）

正式版 `20261210-164000` / versionCode `20261216` 已按精确 tag 正式发布，tag 对应 commit `3be7fa5b83f60e1a5792d53c90a0e43742a6a0c6`，PR #29 已合并；tag 对应 GitHub Actions run `48517909440` 成功。六个发布附件已正式发布。本节只同步当前发布状态与验包事实，历史维护段落仍保留各自采集批次和当时边界。

本轮功能范围仍为默认关闭的本机活动／崩溃日志、默认关闭并要求旧开启值重新同意的门户／教务自动维护、自动操作不弹加载／认证失败窗及手动接管、session 账号错配／学习通 429 冷却／generation 和迟到回调保护、首页文字静态底衬、全页面外卡统一与公告标题降噪；未改变功能定义。

当前验证：精确 tag 的 ProductionDebug、PreviewDebug 各 87 套／866 项，核心库 12 套／120 项，失败／错误／跳过均为 0；tag 云端构建成功。正式包已核对原正式证书 v3 签名、16 KiB 页／4 字节 ZIP 对齐及签名前后 950 个文件内容一致；从 `20261210-002354 / 20261212` 正式升级成功，首次安装时间保持，COLD 启动总耗时 567ms。设备实际 APK、发布包及 GitHub 回下载 APK 一致，六附件已发布。

本次文档维护基于 `7fe40b5d594b391fc0dd18f80cc23a17058465b8` 与本次 PR 整合差异；已核对 F14/F15/F20/F25/F26 和 A24，补充文件接收入口、依赖、权限、存储来源、事件转换与手动同步条件，并记录双变体测试、打包和模拟器验收边界。当前 PR 提交与合并状态以 Git 历史为准，未发布新版本。详见文首本轮记录及第 6 节。

## 历史维护记录

### 活动日志与可选学校维护检查点（2026-12-10）

以下为本地检查点 `d922e1476be0ce12f44ff89dd7f31b811feb3780` 所属候选的历史记录，保留当时分支、未提交状态和验证边界，不替代当前整合结论。

活动日志与可选学校维护：分支 `fix/session-readability-20261210`，基线仍为 `ac4ba68d802b6a59319be1ce3f690300f6ace567` 加本轮未提交差异，当前本机候选 `20261210-140500` / versionCode `20261215`。新增默认关闭的本机活动日志，设置 → 外观与数据 → 活动日志提供查看、刷新、手动导出 TXT 和确认清空；开启前说明记录与隐私边界。记录应用生命周期、会话检查／续租、同步、后台任务及通知提交／权限阻止等固定事件，异常不保存 message 或业务正文；日志不自动上传。学校门户／教务自动维护与课表同步改为默认关闭，旧版本开启值还须确认新说明才生效；每次开启先说明流量、耗电、系统调度和人工认证限制，取消不写入。关闭后跳过门户／教务前台探活及续租，登录返回不自动读取课表；自动同步不弹加载或认证失败对话框，错误保留在状态与设置页，手动同步／导入／连接独立可用。学习通、电量与通知沿用各自开关及暂停约束。同步 F01/F03/F20/F24 与 A05/A11 的触发条件。最终复核补充日志显式开关／读取／清空的 IO 失败反馈，关闭持久化失败时本进程立即停止记录且允许重试；普通事件及崩溃写仍尽力记录。手动同步可以接管自动任务，备份恢复前取消并失效旧同步，旧任务不能更新新页面状态。最终 productionDebug、previewDebug 和 productionRelease 重建成功（5m15s）；App 两变体各 87 套／859 项，失败／错误／跳过均为 0，包含日志专项各 23 项、前台维护各 21 项。核心库 12 套／120 项报告保持零失败／错误／跳过，本次任务为 UP-TO-DATE 增量复核。本机 Release 已用原正式证书签名，v3 和 16KiB 页 ZIP 对齐检查通过，签名前后 950 个文件内容完全一致。唯一允许操作的模拟器仍由 CourseBridge 使用，本轮未覆盖安装；日志页面开关／导出／清空、真实崩溃捕获、通知送达、开启确认及真实 CAS 恢复仍待设备验收。以下 831 项及旧签名包仅属于前一候选。

### 前一会话与首页候选（2026-12-10）

当前分支 `fix/session-readability-20261210`，源码基线 `ac4ba68d802b6a59319be1ce3f690300f6ace567`；本轮未提交、未推送、未发布。候选版本为本机 `20261210-125000` / `versionCode 20261214`，不是云端正式 tag。上一正式发布为 PR #28 合并后的 `20261210-002354` / `versionCode 20261212`；App 各 804 项、`chaoxing-core` 120 项回归，云端构建、原正式证书签名、覆盖升级与回下载已核实，以下不再把它写作当前待发布状态。

本轮同步核对 F01、F03、F05、F13、G05、G07、G08 及相关接口条件。前台会话维护独立于 `autoSync`／`needsLogin` 门槛，门户、教务、学习通分别 probe；仅明确失效且存在 CAS 网页会话候选时才 renew，网络不确定不误续，账号版本 5 分钟限频，取消后可立即重试；离开前台与可见登录互斥，仅教务成功才解除自动同步暂停。后台四小时规则不变且不保证永久保活；学习通验证码、429、持久 `blocked` 保留，真实过期 CAS 成功尚未验证。首页 Text 大小硬贴片改为 Row/Column 静态底衬，横向 12dp、纵向 6dp 内边距、14dp 圆角，整体保护已结束切换、日期导航、分组和底部状态，卡内玻璃与字体不改，无壁纸不增加留白。实现依据为 [ForegroundSessionMaintenance.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ForegroundSessionMaintenance.kt)、[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)、[SchoolSessionRenewal.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SchoolSessionRenewal.kt)、[TodayScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayScreen.kt) 与 [Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)。最终 productionDebug、previewDebug 和 productionRelease 构建成功（9m41s）；App 双变体各 86 套／831 项，核心库 12 套／120 项，失败／错误／跳过均为 0（核心库结果由构建缓存恢复）。前台维护专项各 18 项、续租调度各 6 项、续租地址边界各 5 项、共享闸门各 29 项。首次最终回归 831 项中 6 项失败：两项未将合成时钟同步传给请求闸门，四项直接比较了协程调试恢复后的异常副本；修正测试夹具并沿 cause 链核对原始异常后完整重跑通过（1m2s），生产代码未因此改变。本机 Release 使用原正式证书签名，v3 与 16KiB ZIP 对齐检查通过，签名前后全部 950 个文件内容一致。唯一允许操作的模拟器被并行项目占用，本轮未覆盖安装；首页有／无壁纸、深浅色、大字号、前后台往返及可见登录互斥的最终设备验收仍待完成，真实 CAS 跨天恢复未验证。

### 前期整合与发布准备记录

整合与新 tag 准备（2026-12-10）：整合分支 `chore/integrate-20261210`，远端主线基线 `c270ace610766da764e5118bfef77d80e83567e6`，纳入门户成绩提交 `0c802d08fdd6cc27c338acacd6a8a7686cacd394`。候选版本提升为 `20261210-002354` / versionCode `20261212`，同步 README 与开发指南；全部历史工作树已核对：旧 UI 的独立有效增量为 0，已被主线吸收或后续实现替代，源树原样保留。本次融合后的学习通核心库完整回归 12 套／120 项零失败／错误／跳过；App 两变体各 84 套／804 项、核心库 12 套／120 项，失败／错误／跳过均为 0；双 Debug 与 productionRelease 构建成功（3m43s，包含锁顺序修复）。新出现且仍在变动的 `fix/unify-cards-20261210` 未冻结，不纳入此候选。候选同时纳入学习通 0910 验证页识别和默认关闭的夜间分批同步：共享 1.5 秒串行闸门、22–06 点、最多三课／至少 30 分钟、只读列表、持久暂停与按账号隔离的原子提交；真实空页解析与后台执行仍待验证。同步 F09/F23、G02/G07、A16–A21 以及脱敏流程文档。沿用日期 tag 的 GitHub Actions productionRelease 构建，并加入 `chaoxing-core:test`，与 App 双变体测试一同执行、汇总到产物元数据及上传测试报告；正式安装附件从精确 tag 云端产物在本机以原证书签名。该版本号调整本身不改变业务接口、权限或后台调度，夜间调度功能变化已在 F23 及本次维护记录描述。以下维护记录保留各自采集批次与验证边界。

门户成绩适配（2026-12-09—10）：门户成绩改动已于 2026-12-09 在 `feat/portal-grades` 提交，整合分支纳入其提交 `0c802d08fdd6cc27c338acacd6a8a7686cacd394`；基线 `c270ace610766da764e5118bfef77d80e83567e6`。F04 新增门户移动端成绩协议与“学校门户／教务系统”来源选择；有门户会话默认门户，否则默认教务。门户先读取只读订阅模式开关，开放查询时再按学号、学年范围、学期请求成绩；学期 `3/12` 转为 `1/2`。课程成绩、学分、绩点及学校返回的平均学分绩点按原文展示，不自行计算；学校仅开放订阅时明确提示，不发起订阅。门户和教务按来源、账号、学期分别加密缓存；认证返回保留来源，旧会话或取消请求不回填。本批同步 F01/F04 与 A28/A29；不新增权限、后台任务、第三方服务或凭据存储。双变体完整回归已通过，各 82 套／758 项（门户专项各 30 项），失败／错误／跳过均为 0；productionDebug／previewDebug 重建成功（2m6s）。限定模拟器已覆盖安装 productionDebug，核对安装版本与 APK 摘要，通过设置实际入口进入成绩页、切换两来源的未登录提示与登录按钮、门户单服务登录跳转及“稍后连接”返回后保留门户来源；登录页出现错误，未取得有效账号或真实成绩。截图已采集，但当前工具未向模型返回可见图片，完整视觉未确认；Web 操作台服务停止，浏览器投屏点按未验证。公开开关端点未登录实测为 HTTP 500 + code=116，仅证明认证失败结构；真实成绩及成功认证后的恢复尚未验证。当前未提交、推送、合入 main 或发布；下方旧维护记录保留各自历史范围。

PR 与 tag 发布准备（2026-12-09）：基线 `main@be61db9ea0e9d8fc15e8d06bcfa7553a9338b683`，分支 `fix/home-reference-20261208`；本次整合首页日期布局、课表文字局部保护、同源玻璃卡、登录失败停留及同页恢复、相关回归和文档。保持已验证候选 `20261208-171642` / versionCode `20261211`。新增 `.github/workflows/android.yml`：main PR／推送、日期版本 tag 及手动触发时运行双变体单测和 productionRelease 云端构建；tag 校验与源码 versionName 一致，artifact 包含 unsigned APK、摘要及 commit／run 元数据。首次 PR 云端运行因运行器缺少 sdkmanager 在环境阶段失败，已补充显式 Android SDK 初始化，并将初始化包清单限定为 platform-tools，避免请求已退役的 tools 包，平台包使用官方 API 37 标识 platforms;android-37.0；应用源码未变，后续以重跑结果为准。云端无签名密钥，正式 Release 附件使用该云端产物在本机以原证书签名；不新增 App 业务接口、权限、存储或后台调度。F01/F02/F05/F13 与接口表已核对；当前尚待 PR 检查、合并、tag 云端构建及正式发布，本机已验包与历史设备结果不替代云端产物验证。以下保留原批次记录。

首页与周课表玻璃卡统一（2026-12-08）：沿用 `fix/home-reference-20261208`，基线 `be61db9` 加已有首页／课表／登录修复与本次材质差异，候选 `20261208-171642` / versionCode `20261211`。首页取消强制 `LocalMaterialNoneEnabled`，与设置页共用 AppCard／SoftGlass；周课表网格及窄屏日程卡共用相同材质。新增可选 `glassOpacity`，两处正文卡采用浅色 0.82／深色 0.78 底衬，保留模糊、柔光／液态折射或磨砂降级；课程 tint 不再误用语义警告卡的额外实底保护，其他卡默认行为不变。纯色档及平台不支持时回退实底。首页边框、圆角、间距，课表色彩与几何和登录等待修复保留。F02/F05/F13 已同步，未新增接口、权限、鉴权、存储或调度。双变体各 81 套／728 项测试通过，失败／错误／跳过均为 0，隔离预览与正式 Release 构建成功（5m40s）。限定模拟器确认首页卡片进入课表、周课表卡片打开详情，深色 1.3 倍字号时间另起一行；磨砂与纯色档采样像素不同，纯色回退采样为主题实底。正式包覆盖升级和冷启动通过。完整主观视觉及全部壁纸对比度仍未确认；未提交、推送或合入 main，未发布 GitHub Release。

首页卡片对比度修复（2026-12-08）：基线 `be61db9` 加 `fix/home-reference-20261208` 的首页／课表／认证及本次实底卡未提交差异，候选 `20261208-145919` / versionCode `20261210`。首页下一课、每门课程及空状态共用 `TodayContentCard`，局部启用 `LocalMaterialNoneEnabled`，复用 AppCard 的 18dp 连续圆角和 16dp 内边距，卡底完全不透明，增加 0.5dp 细边框与 8dp 课程间距；卡内移除逐字壁纸底衬。日期置顶、左右排版、底部小状态与登录等待修复保留。F05/F13 和界面规范已同步；不改变业务接口、权限、鉴权、存储或调度。本候选两变体各 81 套／728 项测试通过，失败／错误／跳过均为 0，调试、隔离预览与正式 Release 构建成功（4m17s）。深浅色各 9 个卡内采样点在有／无壁纸切换后保持一致，卡外背景变化；深色 1.3 倍字号长课名及独立时间行存在。正式包从 `20261208-142557` 覆盖升级与冷启动通过，设备 APK 与交付副本摘要一致，字号和网络恢复原值。认证文件与前一已验候选完全一致，复用其 120 秒未扫码／85 秒断网停留设备记录，不声称本包重新跑过真实认证。完整主观视觉和真实扫码成功未确认；未提交、推送或合入 main，未发布 GitHub Release。

未扫码自动跳转修复（2026-12-08）：沿用 `fix/home-reference-20261208`，基线 `be61db9` 加首页／课表及本次登录未提交差异，候选 `20261208-142557` / versionCode `20261209`（相对上一交付包递增）。已删除登录失败后的 800ms 自动换入口、跳服务和自动结束路径；缺少会话或业务未验证时保留网页等待认证，取得新的会话指纹后恢复同页业务验证，旧探活继续失效；加载错误停留供手动重试、切入口或跳过。仅业务验证成功和用户明确跳过推进；完整与单服务采用相同等待口径。F01 已同步，未新增业务接口、权限或凭据持久化。修复已写入，最终双变体各 81 套／728 项通过，失败／错误／跳过为 0，productionDebug／productionRelease 构建成功（3m32s）。最终调试包在线未扫码观察 120 秒仍为门户 AUTH_REQUIRED，无自动推进或结束，用户点击跳过后才进入教务认证。正式候选从 `20261208-131153` 覆盖升级及冷启动通过；最终调试包断网失败后观察 85 秒仍停在门户，网络设置恢复原值。真实扫码成功和同页会话恢复仅有逻辑回归、尚无真实账号设备结果。下方 `20261208-131153` 及更早结果是历史，不能替代此登录补丁。尚未提交、推送、合入 main 或发布 GitHub Release。

首页参考布局与课表灰底修复（2026-12-08）：分支 `fix/home-reference-20261208`，源码基线 `be61db9ea0e9d8fc15e8d06bcfa7553a9338b683` 加本次未提交差异，候选版本 `20261208-131153` / versionCode `20261208`。首页按参考图改为顶部日期／周几、下一课摘要与上午／下午／晚上课程列表，课程左侧名称与地点、右侧时间和小状态；课程摘要、待办、电量和服务状态移至底部小字入口，公告／校园服务移至顶栏右侧。已结束课程在没有保存选择的新日期默认展开，继续复用学期与绝对日期隔离的偏好键。课表周次页头、日期行、节次整列及有壁纸的休息横条取消区域灰衬，仅文字局部保护。F02/F05/F13 与界面规范已同步；未新增业务接口、权限、鉴权或后台调度。源码已实施，双变体各 81 套／724 项测试通过，失败／错误／跳过均为 0；previewDebug 与 productionRelease 构建成功（6m24s）。模拟器已验证日期切换、右上菜单、深色 1.3 倍字号的内容节点及时间换行，完成课表灰底区域像素抽查；正式包从 `20261207-234434` 覆盖升级及冷启动通过。设备检查为限定路径，完整像素视觉、真实账号与全部壁纸矩阵未确认。当前为本机候选，未提交、推送或合入 main，未发布 GitHub Release。下方 12 月 7 日及更早记录均保留历史批次含义。

正式包准备核对（2026-12-07）：源码基线为已合并 PR #25 的 `main@21a3d6b871864cbdfbd43c7b642b0a99e1d60239`，本次整合分支 `chore/release-20261207` 仅提升版本为 `20261207-234434` / versionCode `20261207`，同步 README 与开发指南的旧版本说明。全部本地分支、远端跟踪分支、backup 引用及旧工作树补丁已核对：独立有效功能增量为 0，相关改动已被 main 吸收或被后续实现替代，旧快照及历史说明保留在原位置。本次对功能和接口清单无行为影响，因为不改变功能、接口、鉴权、默认值、权限、后台调度、存储或模块边界；开发指南的小部件源码入口随已合并拆分结果纠正。本版本双变体单元回归已完成，各 81 套／724 项，失败、错误、跳过均为 0，命令 `BUILD SUCCESSFUL in 6m 31s`；最终 main 的签名 Release 构建及升级验收待完成，不能以此前 Debug 或旧 Release 代替。未发布 GitHub Release。下列记录保留各历史批次的验证边界。

整合提交前核对（2026-12-07）：候选分支 `fix/consolidate-ui-20261205`，目标 `main`；远端目标基线仍为 `de167abef8c87d444627f3cf089cab541e975c49`，候选含本清单列出的 UI、小部件、连接流程、测试及文档差异。已核对冻结 Debug 产物、页面源码指纹、先前双变体各 81 套／722 项报告和三条连接设备补验。合并前审查发现业务探活明确拒绝认证时仍可能自动回退的问题，已修正为停留原服务、使旧 probe 失效；因源码新增修复，本次重新执行双变体构建和完整回归，最终结果见第 6 节“合并前业务认证拒绝保护”，未新增设备操作。根目录意外生成的空 `nul`、忽略的设备证据、APK、账号及本机配置均不纳入 Git。实际提交与合并状态以 Git 历史和对应 PR 为准；以下“未提交／未发布”等表述保留其采集批次含义，不视为后续合并状态。真实认证成功、完整像素视觉和历史 ANR 根因限制继续保留。

本次首页／待办增量（2026-12-07）：基于 `fix/consolidate-ui-20261205` 的 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加工作树已有差异，完成首页信息压缩、去除课程大卡底和待办添加入口修复。F05/F08 已同步；先前壁纸与小部件批次记录分别保留，不能替代本次最终产物和设备结果。构建、测试、安装及限定交互见第 6 节“首页紧凑布局与待办添加验证”。当前未提交、推送或发布。

连接设备补验（2026-12-07）：同仓会话在 5558 使用固定 productionDebug（SHA-256 `fe845c55bb4c6826e508b525f4a0efe035db2f79440e5983b3f3aeef13d0f51a`）完成断网全流程、单教务回退及在线认证等待三条设备路径，结果均通过；本次已核对结果、阶段日志、恢复记录及固定 APK 摘要，未新增构建或重跑单测。三服务尝试后的正常结束不代表认证成功；历史 ANR 的系统归档主线程栈已取得，根因仍未确认。详细依据见第 6 节“连接流程设备补验与 ANR 证据校正”。

此前壁纸／连接批次记录（2026-12-07）：分支 `fix/consolidate-ui-20261205`，HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本次透明度／连接修复与工作区已有小部件差异。普通卡保留材质请求 alpha，文字区域单独保护；教务优先校园网，失败回退公网；统一连接与设置重连发起完整三服务，认证等待与身份错配锁定保留。源码已实施，productionDebug、previewDebug 全量单测各 81 套、722 项通过，失败／错误／跳过均为 0；两份用于本次设备检查的 Debug 安装版本已构建、安装并保存固定副本；当时设备 APK 摘要与产物一致，后续共享构建输出不绑定本次设备证据。八组壁纸材质的参数与卡片节点已采集，实际视觉和真实认证未确认；限定断网回退设备检查另见第 6 节。先前 707 项、旧 APK 和设备记录不代替本次验收。首页参考图仅可部分 OCR，布局批注无法可靠识别，本次未据此重排首页。未提交、推送或发布。

本轮小部件核查（2026-12-07）：分支 `fix/consolidate-ui-20261205`，源码基线为 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加既有 UI 和本次小部件未提交差异。F12 的三类 renderer 与 14 款预览已按 Nexio Android 小部件布局整合；productionDebug、previewDebug 均构建成功，各 81 套、722 项测试通过。设备已完成隔离预览的限定尺寸渲染与本地 OCR 抽查，实际 Launcher 添加和交互未验证；详细结果见第 6 节“小部件 Nexio 适配验证”。未提交、推送或发布。

此前 UI 增量记录：本轮核查日期为 **2026-12-06**，分支为 `fix/consolidate-ui-20261205`，源码基线为 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 T1–T6、共享材质／今日页／Debug 预览／AI 底衬及本次语义文字色、壁纸护栏、菜单可访问性与关于入口修复的未提交差异。**双变体 Debug 构建成功，单测各 80 套、707 项通过，失败／错误／跳过均为 0。** 本次已覆盖安装隔离 previewDebug，设备 `base.apk` 摘要与构建包一致；生产 Debug 仅构建，未在本轮安装。设备回归确认今日单按钮节点与菜单指针操作、设置搜索进入关于后返回空目录、权限页旋转保留及系统设置往返刷新，另检查 1.3 倍字号的今日语义树。视觉、真实网页二维码、逐帧转场和真实业务未确认。原 701 项及 `device-20261206-141210/` 结果属于先前 T1–T6 基线，不能替代本轮结果；详见第 6 节与 [UI_OPTIMIZATION_PLAN.md](UI_OPTIMIZATION_PLAN.md)。当前改动未提交、未推送、未发布。

历史维护记录（2026-12-05，四源码整合，不覆盖 T1–T6）：本轮核查日期为 **2026-12-05**，源码基线为 `de167ab` 加本次整合中的未提交差异，分支为 `fix/consolidate-ui-20261205`。范围限于 `AppSurfaces.kt` 的共享卡片材质与顶栏圆钮、`TodayScreen.kt` 的信息布局及公告/服务快捷入口（含额外 72dp 底部避让与纵向可换行摘要）、`CZeroPreviewActivity.kt` 的离线外观参数与生产卡片预览（含主题参数兼容优先级）、`AiChatScreen.kt` 移除玻璃正文底衬的壁纸前提，以及本清单和 [CZERO_UI.md](CZERO_UI.md)。本轮状态为**源码已整合；production/preview 双 flavor 单测与 Debug 构建已通过；页面设备验收仍在进行，视觉结果待确认**。第 6 节保留的 12 月 5 日旧 UI 候选双 Debug 回归、APK 摘要及限定设备证据，以及 12 月 4 日构建、测试与导航结果，均为历史记录，不绑定当前整合树。此前 `LocalMcpServerTest` 的一次 `SocketException` 失败仍保留，根因未确定，不宣称已修复；未发布 GitHub Release。

历史维护记录（2026-12-04，提交前构建/测试及隔离预览必验导航链已核对，当时整合中的改动）：源码基线为 `main` 的 `f878588`，整合分支为 `feat/integrate-20261204-093440`；核对 F05/F20、A20 及 README、预览指引，范围限于上述今日摘要、权限页、导航恢复、相关文档与 Debug 预览入口修复。保留主干已有的已结束课程折叠、同步诊断与 14 款小部件实现，不将历史草稿或本机运行记录纳入本轮范围。今日摘要与日期空态共用数据可信度判定，未知数据不解释为无课；隔离预览先前导航问题已定位修复，最终包在限定模拟器上通过关于/权限页实际入口、横竖屏保留、系统返回及新 singleTop intent 重置目录三条完整必验链，结果为 `PASS_REQUIRED_PATHS`，详见第 6.1 节。A20 按源码更正为支持带或不带 `.html` 的列表路径，仅修正文档，不修改接口实现。未新增业务网络接口、鉴权、权限声明、持久化键或后台调度；正式应用权限入口可能按既有声明请求通知权限，未扩大授权范围，本次隔离预览复验未请求授权。仓库版本仍为 `20261203-010553` / versionCode `20261203`；`c6211ab`、`e9a8ed5` 及旧 Release、签名、覆盖安装结果均为历史，不能代表本次整合树。12 月 4 日首轮结果与最终源码核对分别记录于第 6 节；最终 JUnit XML 两变体各 78 套、693 项，失败/错误/跳过均为 0，双 Debug 构建此前修复后已成功；最后命令输出 `BUILD SUCCESSFUL in 21s`，双测试与 assemble 均为 `UP-TO-DATE`，属于增量复核，未重新执行全量测试。最终 APK 摘要与设备证据见第 6.1 节；本轮覆盖安装仅限隔离 previewDebug，正式 Release 兼容性仍未验证。未验证通知授权、系统通知设置往返、提醒送达、业务联网、真实数据及窄屏/大字号；后台执行仍需专项验证。

## 1. 核查范围与状态口径

| 项目 | 本次依据 |
| --- | --- |
| 核查日期 | 2026-12-12；正式版 `20261212-161500`（code `20261217`）已完成精确 tag 云端构建、本机正式证书签名验包、覆盖升级实测与 Release 发布 |
| 仓库 | `suiren0219/gdust-v2`；本轮未修改 vendor 控件库 |
| 核查源码基线 | 正式 tag `20261212-161500`（提交 `164077313e2900b32a40f1056b300577c922a8c2`）加本次发布文档同步改动 |
| 当前分支 | `main`；正式 Release `20261212-161500` 已发布，本次仅同步日志与文档，不改变应用代码与发版包体 |
| 版本状态 | 当前正式版 `20261212-161500` / versionCode `20261217`；上一正式版 `20261210-164000` / versionCode `20261216` |
| 构建配置 | 最低 API 33、目标 API 35、SDK 37；JDK 21、Gradle 9.7.1 |
| 模块边界 | 根工程含 `:app`、`:nexio-ui`、`:chaoxing-core`；`:app` 已彻底移除 vendored `top.yukonga.miuix` / `com.kyant.backdrop` 及旧 Miuix / capsule / shapes 依赖；`nexio/` 保留 Nexio 最新跨端独立子工程，`legacy/kedian/` 保留旧合体 App/CLI 形态；两者尚未统一数据，不能据此宣称所有功能已迁入主 App；独立学习与电量应用由 `independent-apps/` 分别构建 |
| 验证方法 | 本次整合树运行 `:app:testProductionDebugUnitTest`、`:app:testPreviewDebugUnitTest` 各 93 套／968 项（含新增 `CardAppearancePresetTest` 15 项），失败／错误／跳过均为 0；`:app:assembleProductionDebug`、`:app:assemblePreviewDebug` 与 `:app:assembleProductionRelease`（含 R8 与 `lintVitalProductionRelease`）均构建成功。已在本地 API 36 模拟器完成 7 套卡片外观矩阵截图与正式调试包壁纸下可视化画廊及光学微调逐张肉眼验收，0 崩溃。真机／Launcher 实际放置交互、正式签名覆盖升级与真实联网业务仍未验证；第 6 节区分本轮、前置重构与上一正式 tag 的历史验证记录。 |

### 已提交内容与工程映射

| 来源/范围 | 主仓对应位置 | 覆盖结论与限制 |
| --- | --- | --- |
| 广科主线与快照：`81523b6`、`831b60b`、`01ab860`、`92f2380`、`3e60e09` | 根 Android、`chaoxing-core/`、`power-core/`、`independent-apps/` | 已由 `4049f02` 的祖先包含；旧分支的未提交脏树没有整仓回灌。祖先包含不单独证明每个冲突解决都保留全部行为 |
| 旧私有 Nexio 广科实现 `68a638da6dc69f06be3782c0835b116a69a87832` | 登录/课表：`app/.../data/`；电量：主 App 与 `power-core/`、独立电量应用；公告/AI/待办：主 App 页面与数据层 | 依据已提交树作功能对应，未以旧仓提交的祖先关系证明完整迁移；KMP 数据库、WebDAV、排班、平台宿主与旧 UI 不等同于根 App 的实现 |
| 旧独立 Android 实现 `c5e2a226b4e8bda3bf7dccd2fbe4da34d56049d2` | 主 App CAS/门户、电量、课表和公告链路 | 存在对应实现；未复制旧 APK、构建产物或本机配置，不能将旧仓计划项计为已迁入功能 |
| Nexio 跨端工程 | `nexio/`（来源及固定版本由子工程保留记录） | 保留 Nexio 最新跨端独立子工程；与根 `:nexio-ui` 控件库是不同工程。跨端能力不自动成为根 Android 功能 |
| 旧合体 App/CLI | `legacy/kedian/`（来源记录随子工程保留） | 保留旧形态，尚未与主 App/Nexio 统一数据与执行入口 |

状态口径：**已实现**表示有实现与可达调用；**部分实现**表示存在明确功能缺口；**待验证**表示仍需运行时/真实服务证据；**建议计划**不代表用户承诺的排期。源码实现、测试通过、设备验证和 APK 发布分别陈述。

源码链接指向当前仓库中对应的实现文件，正式版本源码基线见上表。历史维护记录见第 7 节。

## 2. 已实现与部分实现功能

2026-12-12 全面 Nexio UI 重构同步核对 F01/F02/F04/F05/F06/F08/F09/F12/F13/F15/F16/F17/F20/F21/F24/F25/F26：统一主题语义色、壁纸遮罩与受保护卡片材质、全业务页组件与 14 款桌面小部件表现层并清理冗余（业务页 `GlassCard`/硬编码色值/混用 `MaterialTheme.colorScheme` 归零），不改变任何业务能力边界、网络接口、鉴权、权限或后台调度。双变体 947 项单测与 Release/Preview 构建通过，设备截图视觉与 Launcher 小部件实测待执行，详见文首及第 6 节。

此前 2026-12-11 文件增量（已并入基线 `fd7f32b`）同步 F14/F15/F20、F25/F26 与 A24：外部文件和应用内选择共用本机预览；课表、备份和 ICS 按格式导入，或建立 AI 附件草稿；手动系统日历同步新增按需权限与专用日历原子替换。下段为上一正式版的功能与验证范围。

本轮增量同步 F01/F02/F03/F05/F13/F15/F16/F20/F24、G05/G06/G07/G08 与 A05/A08–A11：默认关闭且需确认的日志和学校维护、会话及手动接管保护、首页静态底衬、全页面外卡默认材质与公告展示降噪。门户成绩双来源和学校原始平均绩点、学习通 0910 识别及默认关闭的夜间列表分批读取继续保留，既有状态与限制按对应条目及历史批次解释。本次精确 tag 测试、正式发布和验包通过；真实登录迁移、日志和学校维护开启提示的完整 GUI、真实 CAS、通知送达与完整视觉仍待验证，见第 6 节。

| 编号 | 功能 | 状态 | 当前实现与入口 | 边界与条件 | 代码依据 |
| --- | --- | --- | --- | --- | --- |
| F01 | 学校登录与服务状态 | 已实现；本轮前台恢复和并发保护验证见文首，历史认证等待记录保留 | 回到前台后仅在已确认开启学校自动维护时检查门户和教务，关闭时跳过这两项；学习通按独立暂停规则检查。认证暂停不阻止已开启的前台恢复；同账号版本五分钟限频，离开前台或打开可见登录页取消，取消后允许立即重试。普通单服务失败继续其余服务，门户确认账号错配则终止整批及后续教务读取；续租网页与业务验证共用服务代数，旧失败不能覆盖新成功。统一网页登录、兼容账号验证码、钉钉扫码、免登录预览；门户、教务、学习通分别显示连接状态；逐项“验证”仍只探测该服务，“连接／重新连接”从门户开始依次尝试三项服务。教务默认校园网，加载、缺会话、认证拒绝和探活失败均停留当前服务／入口，只有用户点击才重试、切公网或跳过；验证成功后才自动进入下一服务。显式教务导入／成绩／学习通专页保留单服务模式，成绩页的登录服务跟随所选门户／教务来源；失败停留供重试。认证页、缺少 TOKEN／Cookie 或业务未验证均保留可见网页等待，不自动跳服务；每秒仅在内存比较会话 SHA-256 指纹，取得新凭据后恢复当前页业务探活，仍以业务证据决定成功，旧探活无效。NOT_CONNECTED 不误标为学校明确拒绝。加载错误仅显示错误与恢复入口，不自动换页；身份错配禁用跳过、重试、切换和导航，旋转恢复该锁定。统一登录 Activity 头部默认折叠详情，保留单一跳过入口及分阶段重试／入口切换；整个可滚动头部在有界测量时不超过实际可用高度一半与 240dp 的较小值，WebView 使用余高；未改写网页 DOM。根层同步错误/加载弹层在未登录页隐藏，启动学校服务认证前清除旧同步错误状态，避免压暗登录和二维码区域 | 预览或本机缓存不代表认证成功；设置状态卡仅在“账号与服务”或非空相关搜索中显示；无搜索的目录及其他分类不显示；未操作二维码生成或输入凭据，未取得认证成功及认证后业务结果。门控按全局 `loggedIn` 状态处理；单独 Activity 中的网页认证／二维码内容不变，T1 仅调整原生头部与视口。真实二维码四边留白、短屏／横屏／大字号／键盘下可达性仍待验收。5558 的历史补验曾确认断网流程自动 PORTAL→TEACHING CAMPUS→PUBLIC→CHX→COMPLETE，这属于取消失败自动推进之前的版本，不再代表当前行为；当前应停留失败服务。历史单教务回退和在线 AUTH_REQUIRED 18 秒记录只绑定原包，真实认证及成功后的业务恢复仍待验证，证据边界见第 6 节 | [LoginScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/LoginScreen.kt)；[SchoolLoginActivity.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SchoolLoginActivity.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[SchoolServiceNavigationTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/SchoolServiceNavigationTest.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt) |
| F02 | 整学期课表与校历 | 实现与测试通过；本轮设备视觉待验 | 主导航课表；整学期导入、切周/选周、回本周、切学期、课程详情，保留实际周次、单双周和调课信息；设置 → 课表切换可选择学校课表或独立课表；独立课表支持本地新建（名称/备注）、编辑、选择、确认删除，支持复用个人云导入／分享预览；有壁纸时页头、日期行／紧凑日期条、节次轴及午休／晚休只对文字使用 `wrapContentSize().wallpaperTextSurface()`，取消整栏、整列和横条区域灰衬；无壁纸休息条仍用 `ds.breakBar`；周课表网格课程卡及窄屏日程课程卡与设置页统一使用 `ds.card` 和四档默认材质，取消课程整卡 tint 及浅色 0.82／深色 0.78 透明度特例；课程小色点与文字／图标分态保留，原网格几何和点击不变 | 节次轴宽、行高、日期高度、休息条高度／偏移及课程网格定位计算保持不变，实际合成可读性与网格对齐仍待设备验收。学校同步课表始终独立保存且只允许选择；不可改名、编辑、删除或作为普通独立课表分享；个人云导入与空白本地课表分辨来源；空白本地课表不能导入或分享至个人云；本地删除不会远程删除云端数据；门户快照与正方整学期课表分开处理 | [ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)；[SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt)；[ScheduleLibraryScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ScheduleLibraryScreen.kt)；[ScheduleLibrary.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleLibrary.kt)；[ScheduleShareCodec.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleShareCodec.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F03 | 学校会话维护与课表自动同步 | 代码已实现；本轮验证见文首 | 默认关闭；历史开关开启值须重新阅读说明并确认。每次开启前说明直连请求、流量耗电、四小时目标、系统延迟及仍可能需要人工认证；取消不生效。门户／教务前台维护及登录后的自动读取均受此开关控制，关闭仍可手动同步和导入。自动来源只保留状态／日志，不弹加载或认证错误对话框；手动同步可接管自动任务并保留反馈，备份恢复前取消并使旧 generation 失效，迟到任务不能更新新页面状态。仅教务业务验证成功解除自动同步认证暂停。设置开启后，以四小时为目标周期维护学校会话并同步；有绑定且非 `MANUAL` 的电量链共享唤醒，否则由符合资格的独立课表 Worker 续接。设置提供按当前 generation tag 匹配 WorkManager 记录的只读诊断，以及显式“重新检查并补排”入口，详见 F20 | 成功同步目标四小时，普通失败退避十五分钟；`scheduled_at` 是本机计划镜像，更早期限可用 `REPLACE` 更新，当前 Worker 续接保留 generation。课表资格 gates 为自动同步开启、无退出登录待清理、未标记认证需重登、有学校账号及可用学校会话；电量补排仍要求有效绑定且非手动预设，不绕过既有期限、网络约束或认证条件。状态读取不联网、不排任务；镜像或匹配状态不证明已执行、准点或常驻，generation tag 非凭据；WorkManager race 尚未证实。明确认证失效暂停自动教务同步并提示重登，保留本地课表 | [ScheduleSyncWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ScheduleSyncWorker.kt)；[PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt)；[BackgroundSchedulePolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/work/BackgroundSchedulePolicy.kt)；[ScheduleSyncPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleSyncPolicy.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F04 | 成绩与生日资料读取 | 已实现；双变体各 758 项回归、双 Debug 构建和限定设备入口／切源／未认证返回检查通过，真实成绩待验证 | 设置 → 账号与服务 → 学期成绩；按学年学期选择学校门户或教务系统，有门户会话默认门户，否则默认教务；门户先读取查询／订阅开关，查询开放才读取课程名、成绩、学分、绩点及学校原始平均学分绩点；旧教务分页与课程详情保留。登录入口跟随所选来源，认证返回仍保留来源；两来源按账号、学期分别加密缓存，刷新失败保留同源旧结果。另支持教务个人资料只读生日月日 | 门户需有效 TOKEN 与已确认学号，教务需对应 Cookie；门户仅开放订阅时提示并停止，不自动订阅或切源。字段错误与部分坏记录整批失败，明确 null／空列表为暂无成绩；平均绩点不自行计算。旧教务缓存兼容保留，不混用来源。生日仍需教务登录，且不提交修改 | [PortalGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PortalGradeApi.kt)；[GradesScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/GradesScreen.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[TeachingBirthdayApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingBirthdayApi.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt) |
| F05 | 今日概览 | 实现与测试通过；本轮设备视觉待验 | 日期与周几作为页面顶栏；课程区按“下一课／正在上课摘要 → 上午／下午／晚上课程”排列。课程行左侧名称与节次／地点／可选教师，右侧起止时间与小状态；宽度不足 300dp 或系统字号大于 1.2 倍时将时间另起一行。待办、电量、课程统计及服务连接移到列表底部，采用 11–12sp 小字入口；顶栏右侧菜单保留公告、未读提示及校园服务。日期切换默认收起，展开后可选前一天／今天／后一天，横滑保留；已结束课程在无偏好值的新日期默认展开，也可在底部收起，已有学期＋日期偏好保留。首页下一课、每门课程和空状态均采用设置页同源的 `ds.card` 外卡及四档默认材质（18dp 连续圆角、16dp 内边距），取消额外 0.5dp 边框和浅色 0.82／深色 0.78 特例；纯色档或采样能力不足回退实底。课程小色点及文字／图标分态保留。课程卡间距 8dp，卡内文字不再逐段叠加壁纸灰衬。卡外分组、日期导航、已结束切换及底部状态改为 Row／Column 级静态主题底衬，12dp 横向／6dp 纵向内留白和 14dp 圆角，无壁纸不增加布局留白。 | 摘要和空态仍区分未导入、日期待确认、缓存未覆盖与确认无课；正方整学期和完整独立课表允许确认空周，门户缓存须覆盖所选周。只有明确 Ended 课程可折叠；未知状态不充当下一课。日期展开与日切换状态保留于当前页面，已结束组继续使用原有本机偏好键。课程名允许换行，节次／地点／教师最多两行省略；首页卡内由同源默认材质表面承托，不再固定课程底衬强度或追加边框；玻璃折射及壁纸实际合成对比度不由静态模型保证。旧批次限定设备位置对比见第 6 节，本次完整视觉及首页交互矩阵仍未验证。“已绑定”不等于电量接口已连接 | [TodayScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayScreen.kt)；[DateNavigation.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/DateNavigation.kt)；[TodayAgendaSummary.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayAgendaSummary.kt)；[DateSwipe.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/DateSwipe.kt) |
| F06 | 宿舍电量查询与历史 | 已实现；T4/T6 脚注归卡源码已实施，双变体 Debug 构建与单测已通过；设备视觉仍待验收；既有周图纯逻辑回归属于历史，真实接口数据／已绑定设备视觉未验证 | 绑定房间、查看当前电量、今日用电、可用天数估算及历史；保留读数、更新时间、采样间隔和最近 30 天留存说明；估算说明移入“粗估可用”指标卡，同排两张指标卡等高；采样间隔／留存脚注移入始终存在的“查询预设”卡，不依赖趋势图显示，不再叠加卡外脚注底衬；既有底部 96dp 加系统 inset 留白不变，末卡可达性、大字号及实际合成仍待验收；周用电图仅整理并展示学校 `weekUse` 有效记录，不以余额变化或本机采样推导用电 | 日期标签齐全且可定位时，取最新有效返回日起的七日窗口并按日期排序；缺年份月日仅借查询日定位、不改原标签。裸星期不能推断具体日期，保留有效返回顺序，最多显示末尾七条。无效/负数、无效日期和晚于查询日的数据丢弃；同一日期/星期去重并保留最后一条有效值；缺失日不补零。当前 A23 JSON 解析仍只从 `weekuselist[].weekday` 提取标签，没有读取单独的日期字段，因此完整日期/月日整理只在上游实际把这些值放入 `weekday` 字段时适用。无符合条件记录时不显示图表。余额差与本机采样历史语义不变，按宿舍分别保留历史仍未实现（G04） | [PowerScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PowerScreen.kt)；[PowerWeekUsage.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PowerWeekUsage.kt)；[GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F07 | 电量后台采集与预警 | 已实现 | 后台查询、缓存复用、低电量及异常掉电预警；同类预警冷却 12 小时 | 依赖绑定、配置和系统调度；查询预设缺省回退为 `BALANCED`，实际调度仍受绑定等条件约束 | [PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt)；[PowerQueryPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PowerQueryPolicy.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F08 | 手动待办管理 | 部分实现；添加点击修复已实现，限定设备操作通过 | 点击整行“添加待办”（含标题）打开编辑器，自动聚焦“待办内容”；空内容显示提示，保存复用本机分类和存储，提示成功并按新增 ID 滚动高亮；取消／外部／返回关闭时清理草稿、焦点与键盘，页面失活时显式清理编辑状态。页头计数与 AI／历史改为紧凑行。保留自动分类、完成／恢复、删除和清理，考试优先、课程及截止排序 | 手动添加仍未传截止时间（G03）。设备已验证标题点击打开、空保存提示、输入保存后新增及定位、切页后数量保留、取消草稿；IME 保存、离页不复活、系统返回与外点关闭的完整矩阵尚未验收，见第 6 节 | [TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt)；[TodoModel.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TodoModel.kt) |
| F09 | 学习通课程、进度及手动作业同步 | 已实现；整合双变体各 802 项及核心库 120 项回归通过，真实服务端恢复待验证 | 设置 → 学习通 → 课程与作业；同一账号、学习通版本、身份及 scope 下合并同步，`manual` 与 `night` 分开管理；手动同步保留完整课程读取和未交详情截止时间缓存。同一 Repository 的请求共用串行闸门，前一请求结束后至少间隔 1.5 秒，识别明确 0910/9010、验证码及 HTTP 429，暂停队列并保留旧结果 | 详情缓存仅存解析后的截止时间和校验字段，不保存 URL、签名、Cookie 或原始页面；仅手动同步复用和发布。提交前检查会话、身份和请求代次；验证暂停不随时间消失，恢复须人工验证及原业务成功解析，429 冷却不能通过重启、切换开关或账号缩短。手动允许单课普通错误隔离，夜间整批提交见 F23。流程与原始实测边界见 [学习通作业流程](CHAOXING_ASSIGNMENT_FLOW.md) | [ChxRequestGate.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxRequestGate.kt)；[ChxRequestControl.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxRequestControl.kt)；[ChxWorkSync.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxWorkSync.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F10 | 学习通通知转待办 | 已实现 | 设置 → 学习通 → 学习通通知待办；通知监听、符合条件的消息提取及去重，配有说明和开关页 | 需要通知使用权和应用内开关，不获取全部历史通知 | [ChxNotificationScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ChxNotificationScreen.kt)；[ChxNotificationListener.kt](../app/src/main/java/com/menglimi/gdust/v2/service/ChxNotificationListener.kt) |
| F11 | 课程/待办提醒与勿扰 | 部分实现 | 课前、课中、次日课程、待办到期提醒，上课勿扰及超级岛设置 | 需要对应权限；超级岛兼容性未实测；待办目标绑定和统一落库重排见 G01/G02 | [ReminderScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ReminderScreen.kt)；[LessonReminderAlarms.kt](../app/src/main/java/com/menglimi/gdust/v2/work/LessonReminderAlarms.kt)；[ClassQuietMode.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ClassQuietMode.kt) |
| F12 | 桌面小部件 | 已实现；2026-12-12 Nexio 视觉与预算单测已更新，双变体单测与构建通过，设备 Launcher 验收待执行 | 14 款：课表 5、电量 5、待办 4；App 预览按三类选择尺寸。20dp 实底外壳、日夜主题；课表采用 Nexio 的起止时间、课程色条、等高内卡与下一课摘要；电量为真实余额、状态胶囊、宿舍及更新时间；待办为同风格卡片和最近事项，保留一键完成；统一 `WidgetStyle` 间距/字号预算与日夜色资源。横条跟随系统主题 | 课表/电量各含 4×2、2×2、1×2、1×4、4×1；待办含 4×2、2×2、1×2、4×1。电量取消可见走势图、范围切换和状态环；历史 callback 类保留兼容。数据来自本机缓存，预警阈值沿用用户设置；未移植 Nexio 壁纸/Monet。Nexio 未提供待办 widget，待办为同风格扩展；新增 `WidgetLayoutBudgetTest` 覆盖不同尺寸与 1.3×/2.0× 大字号预算；不新增业务网络、权限、存储或调度 | [WidgetPinner.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetPinner.kt)；[ScheduleWidget.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/ScheduleWidget.kt)；[PowerWidget.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/PowerWidget.kt)；[TodoWidget.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/TodoWidget.kt)；[WidgetComponents.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetComponents.kt)；[WidgetPresentation.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetPresentation.kt)；[WidgetStyle.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetStyle.kt)；[WidgetActions.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetActions.kt)；[WidgetLayoutBudgetTest.kt](../app/src/test/java/com/menglimi/gdust/v2/widget/WidgetLayoutBudgetTest.kt) |
| F13 | 外观与桌面快捷方式 | 已实现；双变体单测、Debug/Release 构建与模拟器 7 套外观及画廊实拍验收通过（2026-12-12） | 纯 NexioUI + SoftGlass 壳层与 **7 套卡片外观方案**（柔光玻璃 `SOFT` / 液态玻璃 `LIQUID` / 清透磨砂 `FROSTED` / 水彩彩玻 `TINTED_GLASS` / 极光棱边 `CRYSTAL_RIM` / 暖纸轻卡 `PAPER_FLAT` / 纯色无材质 `NONE`）；`appCardSurface` 接入 `SOFT_GLASS_LIVE_SHADER` 实时折射与方向边光，今日页解除壁纸下玻璃硬锁，课表、电费、待办、AI 及 14 款桌面小部件均同步呼应所选风格。设置 → 外观与数据 →「卡片外观与玻璃材质」内置今日卡/课表卡双态实时壁纸预览窗、7 套可视化样卡画廊、5 档折射强度、倒角边光开关、0–24px 卡片模糊滑杆、12%–92% 底衬通透度滑杆、课表文字彩色/纯色切换与一键恢复默认；课表显示设置亦提供 7 套外观与文字配色快捷切换。主题支持 `SYSTEM` / `LIGHT` / `DARK` 及独立 Monet 开关；无壁纸时玻璃方案自动退化为对应主题实底/轻晕染/双层微棱边，有壁纸时壁纸遮罩与 `wallpaperReadableDs()` / `appCardSurfaceAlpha()` 共同守住 WCAG ≥ 4.6:1 安全底线。保留桌面快捷方式名称/图片与本地自定义壁纸 | 本机外观持久化键：`theme_mode`（缺省 `SYSTEM`）、`monet_enabled`（缺省 `false`）、`ui_style`（7 套 `AppMaterialStyle`，缺省 `SOFT`）、`card_refraction`（缺省 `DEFAULT`）、`card_edge_rim`（缺省 `true`）、`card_blur_px`（0–24，缺省 `12f`）、`card_surface_alpha`（0.12–0.92，缺省 `0.34f`）、`card_text_color`（`COLORFUL`/`SOLID`，缺省 `COLORFUL`），均纳入备份导入导出与小部件自动刷新。本轮双变体各 93 套／968 项单测与 Debug/Release 构建通过，API 36 模拟器完成 7 套外观与可视化画廊实拍肉眼审查（0 崩溃）；真机／Launcher 放置交互与正式签名覆盖升级仍待验证。快捷方式不改变安装包图标；壁纸保存在应用私有目录并排除云备份/设备迁移 | [UiStyle.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/UiStyle.kt)；[Themes.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Themes.kt)；[Design.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Design.kt)；[AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)；[WallpaperContrast.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/WallpaperContrast.kt)；[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)；[CardAppearanceEditor.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/CardAppearanceEditor.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt)；[ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)；[SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt)；[WidgetStyle.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetStyle.kt) |
| F14 | JSON 备份与恢复 | 已实现；本次增加有界文件读取与覆盖前确认，验证见第 6 节 | 设置内导入／导出；外部文件打开和“导入文件”也可识别本应用备份，预览后再次确认恢复 | 恢复覆盖备份内包含的学校课表、校历、待办、电量采样、部分偏好和宿舍绑定；独立课表和 AI 历史不在备份中；不含学校登录凭证或 AI 配置，分享前需检查个人数据 | [AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[FileImportSupport.kt](../app/src/main/java/com/menglimi/gdust/v2/data/FileImportSupport.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F15 | AI 学习助手与对话历史 | 本次新增文件附件，文本/PDF/DOCX 草稿的限定设备验收通过；真实模型调用和图片服务商兼容性仍待验证；下列外观历史结论保留 | AI 页可选择／移除附件，外部文件可带入新对话；先原子归档旧会话，成功建立附件草稿后确认消费，点击发送才联网。文本提取内容随当前消息持久化，图片仅本次请求持有，历史只保存摘要；失败按原消息快照重试，不重复追加。待办页提供当前 AI 对话及历史入口；主 tab 转场宿主与 AI 页面保持透明，正文卡复用 F13 的共享表面，仅从独立背景兄弟层采样，无宿主时使用纯色 Canvas，不回读包含玻璃控件的主 tab 宿主。有／无壁纸均按材质条件启用效果，正文外卡统一使用设置页 `ds.card` 与四档默认材质，取消额外 `0.84` alpha 下限；纯色档、玻璃关闭、模糊无效或平台不支持 RenderEffect 时回退主题实色。保留键盘收起时 72dp 底部避让和系统导航栏 padding。旧会话按时间排序并只读回看；确认新建后才原子归档并清空当前会话，失败保留原内容；账号隔离加密本机存储，退出账号时清理；历史消息不加入 AI 请求 | 用户自配兼容接口；当前消息及显式选择的上下文仍会发往该接口，A24/A25 不变；preview 禁止联网。历史最多 50 会话/512 KiB，损坏历史拒绝覆盖。历史上指定模拟器正式包及隔离 preview 曾进入 AI 页面，确认当时无壁纸文字可读；不作为本轮材质验收。AI 页面有/无壁纸的材质观感、正文对比度及可读性、历史回读和快速切换转场均未被本轮设备证据覆盖；本轮未发送真实 AI 请求，surfaces 像素差异不能替代 AI 页面验收 | [AiChatScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatScreen.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)；[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)；[AiChatHistory.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatHistory.kt)；[AiChatHistoryTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/screens/AiChatHistoryTest.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt) |
| F16 | 公告与 AI 总结 | 既有能力保留；本轮展示降噪已实现，最终测试通过，真实服务与设备展示待验证 | 门户、教务处、官网切源与刷新，本机已读、浏览器原文及 AI 总结。`PORTAL`／`CAMPUS` 按标题过滤反诈和常规安全宣传；教务源保留旧过滤规则。办事通知和明确紧急风险（紧急、火灾、燃气泄漏、立即撤离等）优先保留；首次缓存读取与刷新共用同一展示投影 | 仅改变展示列表，不改原公告数据、已读状态、请求频率及 A08–A10 鉴权；标题规则不读取正文。总结需用户配置 AI；标已读不证明浏览器加载成功；过滤边界与缓存／刷新一致性回归通过，真实服务与设备展示尚未验收 | [NoticeScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/NoticeScreen.kt)；[NoticeFeed.kt](../app/src/main/java/com/menglimi/gdust/v2/data/NoticeFeed.kt)；[NoticeNoiseFilter.kt](../app/src/main/java/com/menglimi/gdust/v2/data/NoticeNoiseFilter.kt)；[NoticeNoiseFilterTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/NoticeNoiseFilterTest.kt)；[GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| F17 | 本机/云端 MCP 与课表分享 | 已实现；课表边界测试通过仅指 2026-12-05 历史批次，不覆盖当前 T1–T6 整合树 | 用户显式启停本机只读 MCP；个人云仅对选中的非空独立课表提供预览上传，下载需预览确认后新建本地独立课表；管理页允许新建、备注、切换、编辑与确认本地删除 | 本机服务绑定 loopback；云端功能需单独配置；学校课表不能作为普通独立课表分享或删除，空白本地课表不允许上传；本地删除不调用远端删除；preview 路由与服务 helper 仍需候选隔离核验 | [LocalMcpService.kt](../app/src/main/java/com/menglimi/gdust/v2/service/LocalMcpService.kt)；[CloudMcpRepository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CloudMcpRepository.kt)；[McpScreens.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/McpScreens.kt)；[ScheduleLibraryScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ScheduleLibraryScreen.kt)；[ScheduleLibraryTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ScheduleLibraryTest.kt) |
| F18 | 独立宿舍电量更新提示节奏 | 已实现 | 手动/均衡/低电量/自定间隔只标记缓存新鲜度；开机单次查询为独立默认关闭开关 | 提示本身不联网；开机任务为一次性任务 | [PowerQueryPolicy.kt](../power-core/src/main/kotlin/com/menglimi/power/PowerQueryPolicy.kt)；[PowerSettingsScreen.kt](../independent-apps/power-app/src/main/java/com/menglimi/dormpower/ui/PowerSettingsScreen.kt) |
| F19 | 独立宿舍电量查询、历史与预警 | 已实现 | 绑定已有房间、读取余额/趋势/历史、本机账本、低电量及掉电预警 | 余额上升可能是充值；估算仅依据本机样本；换绑时清旧数据，不支持按多宿舍分别保留 | [PowerScreen.kt](../independent-apps/power-app/src/main/java/com/menglimi/dormpower/ui/PowerScreen.kt)；[PowerLedger.kt](../independent-apps/power-app/src/main/java/com/menglimi/dormpower/power/PowerLedger.kt) |
| F20 | 设置目录、关于、权限与后台引导入口 | 本批新增文件选择与日历同步设置入口；限定模拟器已验证入口可达及同步授权拒绝反馈；既有后台诊断与提醒验证边界保留 | 设置保留八类，“外观与数据”新增活动日志子页（F24），离开设置不恢复该临时子页；学校自动维护开关每次开启先确认说明。仅设置启用 `NexioPageScaffold(isolateTopBarContent = true)`，在滚动区域外避让当前状态栏／顶栏高度并裁切；`key(subPage)` 同时包住正文滚动与 scaffold，同步重建折叠／材质状态，普通重组不重置，保留导航 ID 及“清搜索 → 设置目录 → 退出设置”返回顺序。关于目录入口直达内容页；搜索结果中的关于条目在打开前清空 query、category、展开编辑区并清除焦点，返回空搜索目录。本次已验证 `GitHub` 搜索进入关于再返回。提醒分类新增独立权限页，显示通知、学习通通知监听、精确闹钟、勿扰、电池优化与系统后台限制，并提供系统入口、失败重试及页内返回。关于页、权限页打开状态使用 `rememberSaveable`；权限页在生命周期恢复时重读系统状态。通知按既有声明请求运行时授权，本次访问已请求后再次点击转入系统设置；请求标记可跨 Activity 重建恢复，未扩大权限范围；打开系统设置不代表已授权，厂商自启动仍需手动确认。首次同意说明后可稍后完成的后台运行引导保持独立；持久化完成标记 `background_guide_completed`，打开设置或系统页面不等于授权。课表/同步设置新增只读本机任务诊断，展示 generation 匹配后的电量任务、独立课表任务状态和计划/同步时间；仅用户显式点击“重新检查并补排”后，在现有资格允许且当前任务缺失/不活跃时尝试修复 | T2 裁切开关默认关闭且当前仅设置启用。本次隔离 previewDebug 已走提醒分类实际权限入口、横屏重建保留、恢复竖屏、打开 Android 通知读取设置、Back 返回出现重新检查提示，再 Back 回提醒分类；未实际授予权限，不验证提醒送达或完整授权变更。先前设置滚动、搜索清除和关于返回记录按历史保留，见第 6 节。首帧与滚动合成、回弹、全部分类进返及键盘合成仍待设备验收，12 月 4 日结果不覆盖本轮顶栏补丁。`automaticMaintenanceStatus()` 在 IO 上只读本机调度镜像与 WorkManager Flow，不 enqueue、不访问学校服务；以真实 WorkManager tag 中的 generation 匹配当前镜像并忽略过期 work。课表补排需自动同步开启、无待清理登出及认证需重登标记、具备学校账号和会话；电量链需有效房间绑定且预设非 `MANUAL`，并沿用原期限及网络条件。运行时通知权限和应用通知开关、电池优化与后台限制依系统 API 判断；厂商自启动无可靠通用检测，仍提示手动确认。状态快照不证明任务已执行，不保证精确唤醒或进程常驻；WorkManager race 未证实。generation tag 是本机任务诊断标识，非凭据；未新增权限、业务网络端点或认证流程。本轮未连学校账号、未触发补排；前一候选曾被全局教务认证对话拦住；本轮自动来源已禁止弹出该对话框，设置入口保持可达，当前设备验收见文首 | [SettingsNavigation.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsNavigation.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt)；[PermissionSettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PermissionSettingsScreen.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[SettingSubPages.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingSubPages.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[ScheduleSyncPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleSyncPolicy.kt)；[ScheduleSyncWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ScheduleSyncWorker.kt)；[PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt)；[BackgroundAccessScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/BackgroundAccessScreen.kt)；[BackgroundAccessSettings.kt](../app/src/main/java/com/menglimi/gdust/v2/system/BackgroundAccessSettings.kt)；[BackgroundAccessPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/system/BackgroundAccessPolicy.kt) |
| F21 | 连续页面转场与页面状态保留 | T3 源码已实施；双变体 Debug 构建与单测已通过；设备视觉仍待验收；既有 Release／AI 启动仅作历史，当前逐帧与快速连切仍待验证 | 根导航及今日、课表、电量、待办和 AI 主 tab 使用 `ContinuousPageHost`，保留已访问页面组合状态；根 `AppRoot` 已向外层宿主显式传入 `wallpaperState`，嵌套宿主沿用继承状态并向父宿主回报，独立壁纸层承接页面透明度交接。旧快照存在时新页 alpha 为 0，快照以当前源码 110ms 退出至 0 后释放，等待两个帧边界再让新页以 110ms 入场；`continuousPageTransitionAlphas()` 令两者透明度互斥。快速改选优先保留已有旧快照，入场中再改选按当前可见度采集原始页；透明度施加在录制容器外，不录入兄弟旧快照或重复相乘。采集结束复核取消；新增纯策略测试定义覆盖透明度、改选来源和直接回退 | 平时直接绘制；父页面失活、动画比例无效／不大于 0、无背景，或当前页快照采集超时（250ms）／失败／内存不足时直接收敛到目标。隐藏页不测量／放置，生命周期降至 `CREATED`；转场期间页内交互停用并由宿主消费返回，离场释放快照。快照不是壁纸玻璃采样源；AI 采样边界见 F15。课程详情仍为原有底部抽屉。本轮双变体 `ContinuousPageTransitionPolicyTest` 各 6/6 通过，纯策略测试与静态互斥仍不能证明实际画面绝无重影／黑帧；需分别逐帧验证五个主 Tab、设置外层 Push/Pop、连续改选、系统返回／失活／取消、减少动画及帧耗时，历史 AI 启动结果不覆盖本轮 | [ContinuousPageHost.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageHost.kt)；[ContinuousPageTransitionPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageTransitionPolicy.kt)；[ContinuousPageTransitionPolicyTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/ContinuousPageTransitionPolicyTest.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)；[ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)；[AiChatScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatScreen.kt)；[TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt) |
| F22 | 课表显示设置面板滚动与下拉关闭 | 已实现；610 项测试及限定设备回归通过（`PASS_WITH_LIMITS`） | 课程详情与显示设置各复用真实 `ScrollState`，通过 `contentCanScrollBackward` 保证已滚动正文下拉优先回顶；到顶剩余量由 nested 接管，收起态空下拉由 `Initial` 接管。每手势创建独立代次，移动和异步收尾显式携带 token，隐藏与离场取消输入及动画；正文 observer 松手时捕获自身 token，取消把手禁止关闭。把手及 observer 累积同事件 `position - previousPosition` 计算位移/速度，phone `Initial` 累积位移，首次 slop 仅扣一次。`SegmentedControl` 方向未决不消费移动并检查 `Final` pass，纵向让行且撤销预览，保留横拖与点击；保留面板可视高度修正 | 候选 `20261201-125755` 已实测通过真实把手上拉展开/下拉关闭、正文短拉回弹与长拖关闭、分段点按及横拖、纵向不误选、横屏真实溢出正文连续回滚及回顶交接，控件和旋转已恢复。快速关闭重开未获验证，低速临界、多指、取消注入、其他设备及登录课表/课程详情滚动未覆盖。610 项含 8 项 detent 状态机专项，不代表全部真实指针仲裁覆盖；前候选失败历史见第 6 节 | [SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt)；[BlurBottomSheet.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BlurBottomSheet.kt)；[BlurBottomSheetTablet.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BlurBottomSheetTablet.kt)；[BottomSheetContentLayout.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BottomSheetContentLayout.kt)；[BlurBottomSheetDetent.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BlurBottomSheetDetent.kt)；[SegmentedControl.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/segmentedcontrol/SegmentedControl.kt)；[BlurBottomSheetDetentStateTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/BlurBottomSheetDetentStateTest.kt) |
| F23 | 学习通夜间分批同步作业 | 部分实现；真实空作业页及后台执行待验证 | 设置 → 学习通 →“夜间分批同步作业”，独立默认关闭；已有有效会话时按设备时区 22:00（含）至次日 06:00（不含）尽力执行，每次最多三门课，两次尝试至少间隔 30 分钟；只读取课程页和作业列表，按 workId 更新待办 | 不访问详情、题目、考试或学习记录；所选课程全部成功才原子提交待办、归属与游标，任一失败不推进。空作业未知结构继续报错，可能阻塞轮转；真实账号夜间执行、设备重启与人工恢复仍待验收。完整规则见下表 | [ChxNightBatch.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxNightBatch.kt)；[ChxNightSyncPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxNightSyncPolicy.kt)；[ChxNightSyncWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ChxNightSyncWorker.kt)；[ChxEntryScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ChxEntryScreen.kt) |
| F24 | 本机活动与崩溃日志 | 代码已实现；本轮验证见文首 | 设置 → 外观与数据 → 活动日志；默认关闭，确认说明后开始记录。查看、刷新、SAF 手动导出 UTF-8 TXT、确认清空；关闭停止新记录并保留历史可查看／导出 | 普通日志 2×128 KiB、独立最近崩溃至多 8 KiB，排队上限 256 条；关闭／清空令旧队列代数失效，历史不会由旧任务写回。仅固定事件及结果、异常类型和有界无 message 堆栈；不记录凭据、URL 参数、通知正文或业务数据，不自动上传；私有 noBackup 目录限量滚动并保留最近崩溃。仅尽力捕获 Java／Kotlin 未捕获异常，原生崩溃、ANR、系统杀进程不保证捕获；通知 SUCCESS 仅表示提交未抛错，不证明送达。preview 不读写主日志 | [AppActivityLog.kt](../app/src/main/java/com/menglimi/gdust/v2/data/AppActivityLog.kt)；[ActivityLogSupport.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ActivityLogSupport.kt)；[ActivityLogScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ActivityLogScreen.kt)；[App.kt](../app/src/main/java/com/menglimi/gdust/v2/App.kt) |

| F25 | 外部文件打开与导入 | 代码已实现；文本/PDF/DOCX/ICS/课表 JSON 的限定设备验收通过；图片、真实提供方和进程恢复后的真实授权续期仍待验证 | Android 文件“打开方式”／分享入口支持单个 `content://` 文件的 `VIEW`／`SEND`，兼容 `EXTRA_STREAM` 和 `ClipData`；设置 → 外观与数据 → 导入文件。统一预览后选择直接导入或带入 AI 新对话。兼容课表 JSON 新增并选中独立课表，来源保存为 `FILE_IMPORT`；备份须再次确认覆盖；ICS 以开始时间作为 `dueAt` 转待办，结束、地点与描述写入正文，以事件内容哈希去重 | 实际读取至多 8 MiB、提取文本至多 120000 字，超限整份拒绝；文本支持 UTF-8／BOM／GB18030，DOCX 有 ZIP 与 XML 安全上限，PDF 仅提取文本、扫描件须先 OCR 或改用图片；支持 PNG／JPEG／GIF／WebP。ICS 仅 VEVENT、IANA／UTC／floating／全日日期及有限 WEEKLY（INTERVAL、BYDAY、COUNT 或 UNTIL、EXDATE）；跨度至多 366 天、5000 条，复杂重复和损坏规则整份拒绝。暂不支持多文件；冷／热启动和旋转共用 ViewModel，进程恢复重新核对 URI 权限；草稿附件仅内存持有 | [AndroidManifest.xml](../app/src/main/AndroidManifest.xml)；[FileOpenViewModel.kt](../app/src/main/java/com/menglimi/gdust/v2/FileOpenViewModel.kt)；[IncomingFile.kt](../app/src/main/java/com/menglimi/gdust/v2/data/IncomingFile.kt)；[FileImportSupport.kt](../app/src/main/java/com/menglimi/gdust/v2/data/FileImportSupport.kt)；[IcsImportCodec.kt](../app/src/main/java/com/menglimi/gdust/v2/data/IcsImportCodec.kt) |
| F26 | 一键同步系统日历 | 代码已实现；限定模拟器已验证权限拒绝、专用日历创建、35 条待办写入、导入 2 节课程后 37 条事件及重复同步不累积；提醒实际送达仍待验证 | 设置 → 课表与同步 → 一键同步到系统日历；确认说明后按需申请 `READ_CALENDAR`／`WRITE_CALENDAR`。将当前课表与未完成且 `dueAt>0` 的待办写入专用本地日历；账号 `{applicationId}.local`、类型 `LOCAL`、内部名称 `{applicationId}.schedule` 三条件核验归属。单次无 yield `applyBatch` 事务包含归属断言、删除、新建事件和提醒，失败整批回滚；批次过大提前拒绝 | 每次替换专用日历旧事件，无有效内容时清空旧事件，其他日历不变。课程复用现有 10 节作息与实际日期；缺日期按学期周／日展开，未知节次／非法日期整批失败。待办以 `dueAt` 开始、默认 1 小时；提醒沿用课程提醒提前量，可能与 App 重复提醒。不新增后台同步、服务器或长期同步偏好；系统日历自身可能随用户系统账号配置同步 | [CalendarScheduleSync.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CalendarScheduleSync.kt)；[CalendarEventPlanner.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CalendarEventPlanner.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt) |

### 学习通夜间分批同步规则（F23）

| 规则 | 当前边界 |
| --- | --- |
| 默认与资格 | `chx_night_sync_enabled` 默认 false；退出清理、缺少已建会话、需重登或验证暂停时不具备资格，不在后台打开登录页或处理验证码。默认关闭的夜间路径短路，不额外读取加密凭据或初始化 WorkManager；不代表生产 App 的其他初始化也被禁用 |
| 时间与请求 | 设备当前时区 22–06 点，尝试间隔至少 30 分钟，成功、失败与崩溃都受持久尝试时间约束。最多三课仍可能产生多次课程发现和跳转请求；与手动同步共用 1.5 秒串行闸门，等待后再检查资格与暂停 |
| 游标和数据归属 | 数值三元组 `(courseId, classId, cpi)` 去重排序，从上次成功游标之后轮转；不按课程标题、数组顺序或签名定位。学校账号与学习通 UID 的本机摘要隔离 owner、游标和待办归属，换 owner 不继承旧学习通完成态，手动待办保留 |
| 读取和提交 | 夜间 `listsOnly` 对每跳检查阶段路径，不进详情、题目、考试或学习记录；不复用或发布手动详情缓存。仅按正数 workId upsert，完成态只前进，未知截止保留同 ID 旧值，新记录为 0；不按标题删除通知。全部选课成功后一次提交待办、owner 和游标，任何异常、取消、关开关、出窗口、会话或 Worker generation 变化均不提交、不推进 |
| 持久暂停与恢复 | 0910/9010、明确验证码、429 或认证需重登持久阻断夜间链；Retry-After 秒数或日期产生的最长冷却保留，重启、重新开关或换 owner 不缩短。仅人工入口重读原受阻业务成功，或当前身份完整手动同步且零认证/读取失败，才清 blocked；回 App、探活、部分成功或只等冷却不足以恢复。原恢复目标只在内存中，重启后仍须人工成功证据，不持久保存其 URL 或签名 |
| 调度与预览 | WorkManager 唯一 one-time 链要求网络，保存 generation/last_attempt/scheduled_at/running_id 镜像；启动或相关偏好变化按资格补排，不叠加短期 retry，不保证系统准点执行。preview 的 Worker schedule/cancel/doWork 提前返回；页面显示关闭且禁用的开关，不写偏好、不排任务，沿用无 INTERNET 权限和独立 PreviewApp |
| 未完成 | 真实空页只有纯文本证据，没有原始 DOM，解析器不把未知空容器判成“无作业”；遇到此类课程可能持续阻塞游标。后台实际执行、重启后的恢复、真实人工验证及全部设备矩阵尚未验证；限频不保证免风控 |

### 文档与实现差异

| 现有描述 | 核对结果 | 后续维护要求 |
| --- | --- | --- |
| README：小部件数量与外观 | 课表 5、电量 5、待办 4，共 14 款；本轮同步 Nexio 实底卡、日夜横条和电量状态胶囊，移除旧黑横条／状态环描述 | 后续按注册清单与生产 renderer 同步数量和预览 |
| README：手动待办设置到期提醒 | 提醒机制存在，手动添加入口仍缺截止时间输入 | 补齐 G03 后再更新为完整设时能力 |
| README：电量后台默认值 | 本次已改为说明绑定、查询预设和系统调度的共同条件；缺省预设为 `BALANCED` | 默认值说明需与配置及调度条件同时核对 |
| README：电量小部件刷新按钮主动查询 | 本轮未核实该入口；通用刷新主要读取缓存 | 核实具体 action 的发送链后再声称主动联网 |

## 3. 未实现、未完善与待核实项目

| 编号 | 功能/问题 | 状态 | 当前边界与影响 | 代码依据 | 建议优先级 |
| --- | --- | --- | --- | --- | --- |
| G01 | 待办闹钟绑定具体条目 ID | 未实现的子能力 | 广播只携带 action，触发时重新选择最早截止的未完成项，存在在 B 的时点再次提醒 A 的风险 | [LessonReminderAlarms.kt](../app/src/main/java/com/menglimi/gdust/v2/work/LessonReminderAlarms.kt)；[TodoReminder.kt](../app/src/main/java/com/menglimi/gdust/v2/work/TodoReminder.kt) | P1 |
| G02 | 待办落库后的提醒／小部件重排覆盖 | 待运行验证 | 手动同步经 `updateTodos`，夜间批次专用提交同时写待办与游标；`App` 已持有本机偏好监听，todos 变化触发提醒重排和小部件刷新。各入口及完成／删除／改时后的实际送达仍需回归；具体待办 ID 绑定缺口见 G01 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[App.kt](../app/src/main/java/com/menglimi/gdust/v2/App.kt)；[LessonReminderAlarms.kt](../app/src/main/java/com/menglimi/gdust/v2/work/LessonReminderAlarms.kt) | P1 |
| G03 | 手动待办截止日期/时间输入与编辑 | 部分实现 | 模型有 `dueAt`，添加入口未传入，使用默认值 `0`；提醒说明超过该入口能力 | [TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[TodoReminderScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoReminderScreen.kt) | P2 |
| G04 | 按宿舍分别保留电量历史 | 可选增强，尚未实现 | account/code/verify 变化会清除样本、Worker 缓存及预警状态，避免直接沿用旧历史；尚无按宿舍分别保存与切换历史的能力 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[换绑入口](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) | P3 |
| G05 | 门户失效后完整恢复/重登回归 | 真实 CAS 待验证 | 前台恢复须先确认开启学校维护，开启后不受认证暂停标记阻挡；网络不确定不误续，身份错配终止后续服务。离线回归及设备范围见文首，真实扫码、过期 Cookie 重定向链和跨天持续效果尚未验证 | [SessionPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SessionPolicy.kt)；[GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[SessionPolicyTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/SessionPolicyTest.kt) | P2 |
| G06 | 整合与最终发布范围核对 | 已完成本版范围核对、云端构建及正式发布验包 | `20261210-164000` / code `20261216` 由 PR #29 合并，tag 指向 `3be7fa5b83f60e1a5792d53c90a0e43742a6a0c6`；范围为日志、可选学校维护、会话与首页修复，加 12 份卡片统一与 3 份公告降噪源码／测试。精确 tag run `48517909440` 成功，双 App 各 866 项、核心库 120 项零失败／错误／跳过；正式附件已发布，签名和升级验收见 G08。真实服务、日志与开启提示 GUI、通知送达及完整视觉仍待验证 | 第 1 节源码基线与当前维护记录；第 6 节验证范围 | 本版发布范围核对已完成；后续按具体改动重新核验 |
| G07 | 真实学习通验证、夜间执行与恢复 | 待验证 | 脱敏离线测试覆盖 0910/9010、验证码、429、共享闸门、scope、时间窗口、游标和跨 owner 隔离；本轮补充静默续租网页 429 的 Retry-After／Date 锁存、导航前复查暂停及旧身份响应拒收。真实空页未知结构可能阻塞夜间轮转；真实后台执行、重启后暂停／冷却、人工验证恢复和失效时停止请求／提交尚未实测 | [ChxRequestControlTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ChxRequestControlTest.kt)；[ChxNightBatchTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ChxNightBatchTest.kt)；[CHAOXING_ASSIGNMENT_FLOW.md](CHAOXING_ASSIGNMENT_FLOW.md) | P1 |
| G08 | APK 签名兼容和安装升级验证 | 正式签名、覆盖升级与冷启动已验证；已登录业务数据迁移待验 | `20261210-164000` / `20261216` 正式包来自精确 tag 云端产物；包名与版本、原正式证书 v3 签名、16 KiB 页／4 字节 ZIP 对齐及签名前后 950 个文件内容一致均已核对。限定模拟器从 `20261210-002354 / 20261212` 覆盖升级成功，首次安装时间保持，COLD 总耗时 567ms；设备实际 APK、交付包与 GitHub 回下载 APK 的 SHA-256 一致。此前 productionDebug 的 11025ms 结果仅绑定调试包；本地检查点旧包结果仍按历史保留。已登录业务数据迁移尚未验证 | 文首当前维护记录；第 6 节当前验证与各历史批次 | 补验带真实登录数据的迁移 |

### 旧问题核对结论

| 旧记录 | 候选树中的处理 | 代码依据 |
| --- | --- | --- |
| 单门学习通课程失败取消整批 | 手动完整同步按课程隔离普通异常，取消及验证码／429 等暂停传播；F23 夜间批次任一所选课程失败即整批不提交、不推进游标 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)、[逐课读取](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 任务点全完成后跳过作业 | 没有该预过滤，遍历全部课程读取作业并合并远端完成态 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 作业绝对截止时间未解析 | 已读取未交作业详情；绝对时间优先，相对时间兜底，均未知为 `0`；普通详情错误可回退，认证异常作为该课程失败处理 | [详情读取](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)、[时间选择](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 换绑宿舍未清除旧历史 | 当前在绑定标识变化时清理历史及后台状态，不再列为直接串用缺陷 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 风控响应后其它课程继续读取 | 共享请求闸门与合成用例阻止排队传输 | [ChxRequestControlTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ChxRequestControlTest.kt) |
| Cookie 写回失败被当部分成功 | 固定类型异常保留暂停原因，避免缓存被误更新 | [ChxCookieWriteException.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCookieWriteException.kt) |
| 取消/迟到回调导致暂停恢复目标丢失 | 合成用例检查 owner 绑定、generation 与旧请求收尾 | [LearningControllerTest.kt](../independent-apps/learning-app/src/test/java/com/menglimi/study/learning/LearningControllerTest.kt) |

## 4. 计划及建议推进顺序

[项目进度](../PROGRESS.md)和[开发指南](EXTENDING.md)规定，排期以 GitHub Issues/PR 为准。此次未读取在线排期，不据此编造负责人或完成时间。独立学习、电量应用及 Xposed 模块不列为计划接回主 App。

UI 优化实施同步（2026-12-06）：依据 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加当前整合中的 T1–T6 及既有未提交差异，定点核对[UI 优化计划](UI_OPTIMIZATION_PLAN.md)和[界面规范](CZERO_UI.md)。T1–T6 已从建议计划更新为**源码已实施；双变体 Debug 构建与单测已通过；限定设备动作已验证，视觉与真实业务仍未确认**；真实网页二维码、逐帧转场与实际合成可读性等未验证边界保留。下表其他建议的状态与排期不因本轮 UI 实施而改变。

| 顺序 | 建议事项 | 对应条目 | 验收方向 | 状态 |
| --- | --- | --- | --- | --- |
| 1 | 提醒携带待办 ID，并处理完成、删除、改时与过期 | G01 | 相邻截止事项各自提醒对应条目，完成或删除后不再提醒 | 建议计划 |
| 2 | 验证待办各入口落库后的提醒与小部件即时重排 | G02 | 完成、删除、改时和后台批次成功后均正确更新下一条提醒 | 建议验证 |
| 3 | 增加手动截止时间输入、编辑和清除 | G03 | 时间能正确保存并进入提醒链 | 建议计划 |
| 4 | 运行门户失效后的集成与设备回归 | G05 | 已识别错误后的恢复或重登提示明确 | 建议计划 |
| 5 | 如需保留多宿舍历史，设计分宿舍存储与迁移 | G04 | 换绑清理策略和历史保留策略明确，无法确认归属的旧样本不乱归类 | 可选建议 |
| 6 | 最终主 App 发布前核对与验证 | G06/G08 | 按最终范围运行回归和发布构建，复核版本／签名，在授权隔离设备验证升级，再完成已授权的 PR／tag／云端发布流程 | 主对话执行，结果待补 |
| 7 | 用户人工验证后重读原受阻学习通业务 | G07 | 不重放其他课程、不自动处理验证码，记录真实服务端恢复结果 | 待授权与验证 |
| 8 | 核对新版证书及安装升级 | G08 | 校验包名、版本和证书一致；在隔离设备按条件验证覆盖 | 发布前核对 |

## 5. 当前调用的接口

以下“可达”指存在页面或后台任务到请求发送点的调用链，未进行真实接口验证。参数使用占位符。HTML、JSON、SSE 和网页入口分别注明。

### 5.1 主机

| 简称 | Base URL/主机 | 说明 |
| --- | --- | --- |
| CAS | `https://cas.gdust.edu.cn` | 学校统一认证 |
| 门户 | `https://portal.gdust.edu.cn` | 门户数据与公告 |
| 教务 | `http://172.16.254.1`、`http(s)://gkjx.gdust.edu.cn` 或保留转发前缀的 WebVPN base | 取决于当前教务会话，见 [TeachingEndpoints.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingEndpoints.kt) |
| M1 | `https://mooc1.chaoxing.com` | 学习通课程及作业页面 |
| M2 | `https://mooc2-ans.chaoxing.com` | 学习通首页、课程列表及任务点 |
| 电量 | `https://xqh5.17wanxiao.com` | 完美校园水电服务 |
| AI | 用户配置的 Base URL | 项目使用聊天补全兼容协议 |

### 5.2 学校认证与门户

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A01 | `GET CAS /cas-api/cas/loginCode` | 验证码 JSON | 展开兼容登录或刷新验证码 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A02 | `POST CAS /cas-api/cas/loginByAccount` | 账号、密码及验证码换 ticket，JSON | 用户主动提交表单 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A03 | `GET CAS /cas-api/sse/subscribe` | 扫码 SSE 事件流 | 用户进入扫码流程 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A04 | `GET 门户 /smart-admin-api/user/login?loginCode={ticket}&appId=portalRemote` | 一次性 ticket 换 TOKEN，JSON | 兼容登录成功后 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A05 | `GET 门户 /smart-admin-api/app/userInfo/addition` | 身份信息与会话验证，JSON | `TOKEN` 头；用户登录验证、显式状态探活或已确认开启的前台学校维护 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A06 | `GET 门户 /smart-admin-api/app/zf/get_school_calendar?jobNumber={学号}` | 校历 JSON | `TOKEN`；同步或本机缺少校历时 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A07 | `GET 门户 /smart-admin-api/app/zf/get_student_course?jobNumber={学号}&week={周次}&year={学年}&semester={学期}` | 门户课程快照 JSON | `TOKEN`；当前允许周次/学年/学期为空；已有正方整学期课表时不以快照覆盖 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| A08 | `GET 门户 /smart-admin-api/app/ding/get_announcement_items?jobNumber={学号}` | 门户公告列表 JSON | `TOKEN`；有门户会话时加载或刷新；返回后仅在展示投影应用 `PORTAL` 标题降噪，缓存同规则，不改请求频率 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A09 | `GET 门户 /smart-admin-api/app/news/list?source=jiaowu` | 教务处公告列表 | 独立客户端不附 TOKEN/Cookie；切源或刷新；保留教务源旧展示过滤规则 | [SchoolNoticeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SchoolNoticeApi.kt)；[PortalNews.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PortalNews.kt) |
| A10 | `GET 门户 /smart-admin-api/app/news/list?source=home` | 官网新闻列表 | 当前实现附 TOKEN；切源或刷新；返回后仅在展示投影应用 `CAMPUS` 标题降噪，缓存同规则，不改请求频率 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| A28 | `GET 门户 /smart-admin-api/app/zf/is_open_subscription_school_score` | 成绩查询／钉钉订阅模式 JSON，读取 `data.isOpen` | `TOKEN`；选择门户查询或刷新时首先调用，true 时停止查询并提示，不代用户订阅 | [PortalGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PortalGradeApi.kt) |
| A29 | `GET 门户 /smart-admin-api/app/zf/get_school_score?jobNumber={学号}&year={起始年-下一年}&semester={1或2}` | 成绩 JSON：`courseScoreListVOS[].name/finalScore/xf/jd` 及可选 `gpa` | `TOKEN`；A28 明确允许查询后调用，固定 HTTPS 主机及两条路径，参数经 HttpUrl 编码，禁止重定向，不附教务 Cookie | [PortalGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PortalGradeApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |

### 5.3 正方教务

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A11 | `POST 教务 /kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151` | 学期课表 JSON，包含 `kbList` | 教务 Cookie；手动导入／同步／验证，或已确认开启的前台学校维护与四小时自动同步 | [TeachingSession.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingSession.kt) |
| A12 | `GET 教务 /cjcx/cjcx_cxDgXscj.html?gnmkdm=N305005&layout=default` | 成绩表单 HTML，读取 pkey 和学期选项 | 教务 Cookie；成绩查询 | [TeachingGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingGradeApi.kt) |
| A13 | `POST 教务 /cjcx/cjcx_cxXsgrcj.html?doType=query&gnmkdm=N305005` | 成绩分页 JSON；每页 15 条，最多 100 页 | 教务 Cookie 与 pkey；成绩查询 | [TeachingGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingGradeApi.kt) |
| A14 | `GET 教务 {已认证落地页path}` | 从 HTML 发现只读个人信息菜单，清除落地页 query/fragment | 教务 Cookie；条件性自动或手动读取生日 | [TeachingBirthdayApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingBirthdayApi.kt) |
| A15 | `GET 教务 /xsxxxggl/xsgrxxwh_cxXsgrxx.html?gnmkdm={菜单代码}` | 个人资料 HTML，提取生日月日 | 教务 Cookie；只读，不提交资料修改 | [TeachingBirthdayApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingBirthdayApi.kt) |

### 5.4 学习通

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A16 | `GET M2 /mooc2-ans/visit/interaction` | 首页探活及课程发现前置 HTML | 超星 Cookie；验证连接、前台明确失效后的静默续租业务验真、加载课程、手动作业同步或符合 F23 资格的夜间课程发现；验证码／429／持久暂停时不自动续租 | [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) |
| A17 | `POST M2 /mooc2-ans/visit/courselistdata` | 课程列表 HTML | 超星 Cookie；加载课程或同步作业 | [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) |
| A18 | `GET M2 /mooc2-ans/mycourse/stu-job-info?clazzPersonStr={班级ID_个人ID列表}` | 任务点统计 JSON | 超星 Cookie；课程概览 | [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) |
| A19 | `GET M1 /visit/stucoursemiddle?courseid={courseId}&clazzid={classId}&cpi={cpi}&ismooc2=1&v=2` 或课程提供的 `M2 /mooc2-ans/mycourse/stu?...` | 课程 HTML，读取签名字段，允许经校验的重定向 | 超星 Cookie；手动逐课同步或夜间所选最多三门课 | [ChxApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt) |
| A20 | `GET M1 {前缀}/mooc2/work/list[.html]?courseId={courseId}&classId={classId}&cpi={cpi}&ut=s&t={t}&stuenc={enc}&enc={workEnc}` | 作业列表 HTML；路径支持 `/mooc2/work/list`、`/mooc-ans/mooc2/work/list` 及各自带 `.html` 后缀的形式；优先使用课程页面提供的签名入口，否则按 `moocDomain` 拼接 | 超星 Cookie 与页面签名；手动作业同步或 F23 夜间所选课程；签名现取，不写入游标 | [允许路径与地址构造](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt) |
| A21 | `GET M1 {前缀}/mooc2/work/task?workId={workId}&answerId={answerId}&enc={enc}&{页面其余参数}` | 未交作业详情 HTML，提取绝对截止时间；前缀同上 | 超星 Cookie 与经校验的签名链接；仅手动同步中未交且有详情链接时读取；同一身份下 10 分钟内标题相同、截止仍未来且列表剩余时间差未超出对应显示精度时可复用；完成或无链接时不请求。夜间同步不调用详情、不读取或发布手动详情缓存 | [ChxApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt)；[ChxWorkSync.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxWorkSync.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |

### 5.5 完美校园电量、AI 与 MCP

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A22 | `POST 电量 /smartWaterAndElectricityService/SWAEServlet`，表单 `method=getbindroom` | 绑定房间；另含 `command=JBSWaterElecService`、`customercode` 和 JSON 字符串 `param` | account、customercode；绑定查询，无需门户登录 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A23 | 同一 Servlet `POST`，表单 `method=h5_getstuindexpage` | 余量及用量详情；余额无单独 endpoint | account、customercode、roomverify；前台刷新及满足条件的后台采集 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt) |
| A24 | `POST {用户配置的 API 根路径}/chat/completions` | AI 对话、公告总结与合成连通测试，JSON；文件提取文本拼入用户消息，图片在最后一条 user 的 `content` 数组内使用 `text`／`image_url`（内嵌 data URL） | `Authorization: Bearer {key}`；仅用户点击发送、请求总结或测试；打开文件、预览和带入草稿不联网；图片需所选服务／模型支持，预览包不发送 | [LlmApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/LlmApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| A25 | `GET {用户配置的 API 根路径}/models` | 读取可用模型 | 同 A24；设置中由用户显式查询；失败仍可手填 | [LlmApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/LlmApi.kt) |
| A26 | 本机回环 MCP 的 `POST /mcp` | MCP JSON-RPC，提供只读课表工具 | 用户显式开启；仅本机回环，预览不得启动 | [LocalMcpServer.kt](../app/src/main/java/com/menglimi/gdust/v2/service/LocalMcpServer.kt) |
| A27 | `POST {用户配置的 MCP URL}` | 用户选择的远程 MCP 操作 | 可选凭据发往用户配置服务；仅在设置/操作入口触发 | [CloudMcpRepository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CloudMcpRepository.kt)；[CloudMcpClient.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CloudMcpClient.kt) |

AI 地址会清理末尾斜杠并规范化根路径；无路径时默认 `/v1`，已包含 `/chat/completions` 或 `/models` 时先去掉该资源后缀。该行为不代表已验证所有服务商。

### 5.6 网页入口与外部跳转

| 方法/入口 | 用途与条件 | 代码依据 |
| --- | --- | --- |
| `GET CAS /cas/?service={urlencode(门户回调)}` | 学校统一登录；回调为门户 `/smart-admin-api/user/ssoLogin/?appId=portalRemote`，学校另附认证参数 | [SchoolLoginFlow.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SchoolLoginFlow.kt) |
| `GET CAS /lyuapServer/login?service={urlencode(目标服务)}` | 教务默认目标 `http://172.16.254.1/sso/lyiotlogin`；非认证加载／探活失败后以 `http://gkjx.gdust.edu.cn/sso/lyiotlogin` 回退，每轮各入口至多一次自动尝试。每次从固定 CAS 入口重新签票，不保存或重放 ticket；学习通目标仍为 `http://gdkjxy.fysso.chaoxing.com/sso/gdkjxy` | [ChxSso.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxSso.kt)；[TeachingEntryPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingEntryPolicy.kt) |
| `GET https://webvpn.gdust.edu.cn/{VPN认证前缀}/cas/?service={WebVPN回调}` | 用户选择 VPN 或对应会话续租时的网页登录 | [ChxSso.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxSso.kt) |
| `GET https://passport2.chaoxing.com/login?fid=420&refer={学习通首页}` | 用户选择学习通账号登录 | [ChxSso.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxSso.kt) |
| `GET CAS /cas/logout` | 显式退出学校网页登录 | [ChxSso.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxSso.kt)；[ChxEntryScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ChxEntryScreen.kt) |
| `GET https://www.gdust.edu.cn/jwc/jiaowu/{日期}/{id}.html`、`/article/{目录编号}/{id}.html` 或公告 URL | 用户点击后外部浏览器打开原文；App 不显式转发门户 TOKEN | [PortalNews.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PortalNews.kt)；[NoticeScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/NoticeScreen.kt) |
| `GET http://172.16.1.232/index` | 五育服务 WebView 入口 | [AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt) |
| 项目 GitHub 页面、`https://www.gdust.edu.cn/` | 关于页外部链接 | [SettingSubPages.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingSubPages.kt) |

网页内部表单提交、动态重定向及子资源未逐项展开，不将上述网页入口等同于 JSON API。

### 5.7 独立应用与保留定义

| 范围 | 结论 | 代码依据 |
| --- | --- | --- |
| 独立学习应用 | 使用同组学习通接口及条件性正文导航；账号登录为 `https://passport2.chaoxing.com/login?refer={学习通HOME}` | [LearningSession.kt](../independent-apps/learning-app/src/main/java/com/menglimi/study/learning/LearningSession.kt)；[ChxCourseNavigation.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseNavigation.kt) |
| 独立电量应用 | `power-core.PowerApi` 使用同一 SWAEServlet 和两个业务 method；后台管理及账本不能直接算为主 App 能力 | [PowerApi.kt](../power-core/src/main/kotlin/com/menglimi/power/PowerApi.kt)；[独立应用说明](../independent-apps/README.md) |
| 独立应用检查更新 | 用户点击后 `GET https://api.github.com/repos/suiren0219/gdust-v2/releases?per_page=100`，无 Authorization | [AppRelease.kt](../independent-apps/ksu-ui/src/main/java/com/menglimi/ksu/ui/AppRelease.kt)；[AboutProjectCard.kt](../independent-apps/ksu-ui/src/main/java/com/menglimi/ksu/ui/AboutProjectCard.kt) |
| 旧教务原生流程 | 保留 `GET {base}/sso/lyiotlogin?ticket={ticket}&service={service}` 和旧 GET 课表探活；未找到 `openSession/loginAndFetch/probe` 当前业务调用点 | [TeachingSsoClient.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingSsoClient.kt) |
| 新版超星 SSO 定义 | `https://gdkj.mh.chaoxing.com/sso/login/3rd` 的 `mhUrl` 仅找到定义 | [ChxSso.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxSso.kt) |
| Debug 隔离预览 | 源码已整合；当前 T1–T6 整合树双变体 Debug 构建与单测已通过；设备视觉仍待验收，12 月 5 日四源码整合的双 flavor 单测与双 Debug 构建结果仅作历史；本轮设置搜索／关于页返回、今日日期折叠及菜单指针操作已有记录，其他交互与视觉待确认，见第 6 节。旧 UI 候选已绑定的 preview 包曾完成 16 组 surfaces、32 张截图及对应 UI 树采集，限定交互与 UI 树断言通过、视觉未确认，详见第 6 节；这些结果不绑定当前整合树。支持 `material=soft/liquid/frosted/none`、`theme=system/light/dark`、`wallpaper=none/demo`（`contrast` 为 `demo` 别名），缺省分别为 soft/system/none；主题参数优先级为 `theme` → `theme_mode` → boolean `dark`（true 为 DARK、false 为 LIGHT）→ `SYSTEM`，先取非 null 字符串解析，非法字符串回退 SYSTEM、不继续读取低优先级参数。`screen=surfaces`（`cards` 别名）复用生产 `AppCard` 展示宽/方/高卡及 28dp 圆角点击计数卡。`ui_style`、`theme_mode`、`monet_enabled` 仅保存在预览内存，旋转经 Bundle 恢复，其他 fixture 仍用 `czero_preview_` 隔离缓存；demo 棋盘及彩条只在内存生成。保留页面/tab/设置分类旋转恢复及新 singleTop intent 重载 fixture、外观参数和目录状态的逻辑；旧 UI 候选验证过 surfaces 计数 0→1→2、横竖屏保持 2、新 intent 归零、cards/contrast 别名，以及从服务页以新 intent 回到深色无壁纸今日并恢复今天。本次已复验搜索进入关于后的目录返回、提醒分类权限入口、权限页旋转保留及通知读取设置往返刷新，并检查 1.3 倍字体今日语义树；其他页面恢复、重载与完整主题参数矩阵未重新覆盖。12 月 4 日三条必验导航链的 `PASS_REQUIRED_PATHS` 仅作历史，见第 6.1 节；参数和示例见 [CZERO_UI.md](CZERO_UI.md) | [CZeroPreviewActivity.kt](../app/src/debug/java/com/menglimi/gdust/v2/debug/CZeroPreviewActivity.kt) |
| Debug 探测 | WebView 探测 Activity 可加载调试 URL，不计正常发布业务 | [WebViewProbeActivity.kt](../app/src/debug/java/com/menglimi/gdust/v2/debug/WebViewProbeActivity.kt) |
| 主 App 其他网络能力 | 本次没有访问校园壁纸或任何真实学校/第三方业务服务；静态清单不覆盖 WebView 全部子请求 | 以第 1 节基线及上述调用范围为限 |

接口编号用于清单定位，不代表唯一 URL 数量；同一 Servlet 可承载多个业务 method，学习通还有受校验的路径变体。

## 6. 验证范围

### 全面 Nexio UI 重构与冗余清理（2026-12-12，本次整合中的改动）

基线 `origin/main`（`fd7f32b`）加整合分支 `refactor/nexio-ui-20261212` 中 11 路零重叠分片合体的未提交改动（80 个修改文件 + 新增 `WidgetLayoutBudgetTest.kt`，净减 724 行）。
- **静态一致性复核**：全业务页面 `GlassCard` 调用 0 处（仅 `Design.kt` 兼容声明）、硬编码 `Color(0x...)` 0 处（仅 `Design.kt` 与 `Components.kt` 语义调色常量）、业务页混用 `MaterialTheme.colorScheme` 0 处（仅 `Wallpaper.kt` 桥接 1 处）。
- **单元测试与构建实测（两轮深度打磨合体后终版重跑）**：执行 `gradle :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assemblePreviewDebug :app:assembleProductionRelease --no-daemon`，结果 **BUILD SUCCESSFUL**（144 项任务）。
  - `:app:testProductionDebugUnitTest`：**92 套／953 项**，失败／错误／跳过均为 0；
  - `:app:testPreviewDebugUnitTest`：**92 套／953 项**，失败／错误／跳过均为 0；
  - `:app:assembleProductionRelease`（含 R8 压缩与 `lintVitalProductionRelease`）及 `:app:assemblePreviewDebug` 均成功生成 APK 产物。
- **模拟器全子页交互与 1.3× 大字号深色壁纸验收（API 36 `farm_api36`）**：
  - 第一轮：安装 `previewDebug` 采集 22 张全矩阵页面截图，修复 4 处视觉瑕疵（课表长课底部教师裁切、`SettingActionText` 壁纸禁用态对比度与 `SectionHeader` 底部间距、AI 顶栏紧凑度、小部件分类图标映射）并完成 8 张复验图（含 3 类 Glance 小部件宽卡实拍）。
  - 第二轮：追加全子页交互回归（今日切日与底部入口、课表详情/周选择器、待办增删改与草稿清理、设置 8 分类与中文搜索、公告/AI/校园服务/学习通/导入/14 款小部件预览）及 1.3× 大字号深色壁纸深度打磨（35 文件变更）；针对交互回归实锤的“周选择器打开时因 `scrollToItem(selectedWeek - 1)` 导致首行第 1–4 周被滚出半截”问题在 [SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt) 完成修复；重装终版包复验确认第 1–20 周完整呈现，空闲宿主机冷启动期间零崩溃、零新增 ANR（此前 6 路并发 Gradle 烤机阶段产生的历史 `am_anr` 事件未复现），验收结束已将 `font_scale` 恢复为 `1.0`。
- **尚未验证项**：真机实测、Launcher 14 款桌面小部件实际放置与交互、正式证书签名与覆盖升级、以及真实联网业务数据验收。合并与推送状态以 Git 历史与远端为准，尚未发布新版本。

### 文件导入、AI 附件与系统日历（2026-12-11，PR 整合差异）

基线 `7fe40b5` 加本次改动。主工程 `testProductionDebugUnitTest`、`testPreviewDebugUnitTest` 各 905 项，`chaoxing-core:test` 120 项，失败／错误／跳过均为 0；`productionDebug`、`previewDebug` 与 `productionRelease` 构建成功。限定模拟器已安装最终 `productionDebug`，通过系统“打开方式”验证文本、PDF、DOCX、ICS 与课表 JSON 的外部入口；文本、PDF、DOCX 成功建立 AI 附件草稿且未自动发送，ICS 首次导入 1 条待办、重复导入新增 0 条并跳过 1 条，课表 JSON 新增独立课表并保留原课表。设置页实际显示“一键同步到系统日历”，拒绝权限反馈正确；授权后专用日历创建成功，首次写入 35 条待办，再次同步保持 35 条，导入 2 节课程后总数为 37 条，未累积重复事件。合成设备测试只使用本地生成文件和限定模拟器。

本批未验证：真实 AI 网络发送和具体服务商图片兼容性、真实账号数据迁移、所有文件提供方、图片 OCR、完整视觉矩阵、系统日历提醒实际送达；模拟器测试产生的专用日历和合成待办属于验收数据，不代表正式用户数据。上一正式版结果保留如下，不代表本批新功能已发布。

### 当前正式版本（2026-12-10，`20261210-164000`）

基线、分支及范围见文首。本次整合验证与尚未覆盖的边界如下，不沿用本地检查点或历史包的通过结论：

- 最终 App 双变体各 87 套／866 项、核心库 12 套／120 项，失败／错误／跳过均为 0（核心库任务为 FROM-CACHE）；productionDebug／previewDebug／productionRelease 构建成功（9m59s）。回归覆盖卡片默认材质契约、公告标题优先保留及缓存／刷新一致性；审查未发现确定阻断。
- 限定模拟器已以 install-r 覆盖安装本次整合 productionDebug，COLD 启动成功（TotalTime 11025ms），设置目录可达，观察期间未出现自动认证弹窗。该结果仅覆盖此调试包及上述路径。
- 日志默认关闭、同意后记录、SAF 导出、清空、关闭保留历史及真实崩溃捕获，以及学校自动维护开启提示／新同意、手动接管、账号错配、429 和 generation 保护的其他设备路径尚未验证。Java／Kotlin 未捕获异常仍为尽力捕获，不保证原生崩溃、ANR 或系统杀进程。
- 全页面外卡与设置页四档默认材质、首页无额外边框、课程小色点与文字／图标分态、AI 默认底衬，以及首页卡外 12dp×6dp／14dp 静态保护已有源码与回归依据；深浅色、有／无壁纸、大字号及实际合成的完整视觉矩阵仍未验收。
- [PR #29](https://github.com/suiren0219/gdust-v2/pull/29) 已合并，正式 tag 指向 `3be7fa5b83f60e1a5792d53c90a0e43742a6a0c6`；精确 tag 的 [Actions run #48517909440](https://github.com/suiren0219/gdust-v2/actions/runs/48517909440) 成功，两个 App 变体各 87 套／866 项、核心库 12 套／120 项，失败／错误／跳过均为 0。
- 精确 tag 云端 unsigned APK 已核对包名 `cn.edu.gdust.suiren`、版本 `20261210-164000` / `20261216`、最低 API 33、目标 API 35 及无 debuggable 标记；以原正式证书签名，v3 和 16 KiB 页／4 字节 ZIP 对齐检查通过，签名前后 950 个文件内容一致。
- 限定模拟器从 `20261210-002354 / 20261212` 覆盖升级正式包成功，首次安装时间保持，COLD 启动总耗时 567ms。设备实际 APK、交付包与 GitHub 回下载 APK 的 SHA-256 一致：`1790824157c98e4f34240d83ab520addc59fa4cf4aa3b1e0d529d8cedd90a9d3`，APK 为 6,942,494 bytes。[正式 Release 与六个验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261210-164000) 已发布。
- 已登录业务数据迁移、真实 CAS 认证与续租、通知送达仍未验证。学校维护可能增加流量和耗电，四小时为目标周期，受系统调度和学校认证限制；通知提交成功不等于送达。

本地检查点 `d922e1476be0ce12f44ff89dd7f31b811feb3780` 所属候选的 App 各 87 套／859 项、核心库 12 套／120 项及签名记录见文首历史记录。以下继续保留更早候选的原始批次，不构成当前整合通过依据。

### 首页与周课表玻璃卡统一候选（2026-12-08）

候选 `20261208-171642` / versionCode `20261211`，基线为 `be61db9` 加 `fix/home-reference-20261208` 的未提交差异。本次仅在既有修复上修改共享卡片参数、首页与课表材质及版本；认证文件与 `20261208-142557` 已验候选指纹一致。

- 实际执行 `gradle --offline --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assemblePreviewDebug :app:assembleProductionRelease`，日志 `call_50a15590684146e5b6df61ba9e28ee0f-stdout.log` 为 **BUILD SUCCESSFUL in 5m40s**，145 项任务、51 executed／94 up-to-date。两变体各 **81 套／728 项，失败／错误／跳过均为 0**。未构建本版本 productionDebug 安装包。
- 首页柔光、周课表柔光、深色磨砂和 NONE 均已在隔离预览中运行。深色 demo 壁纸下五个卡内采样点，磨砂为 34–75 灰阶，NONE 均为 `#242424`，确认材质渲染有差异且纯色回退生效；像素差异不代表主观视觉或全部文字对比度达标。
- 点击首页课程卡进入周课表，点击周课表课程卡打开“课程详情”，可见课程名、节次、时间、教室和教师。原课表网格定位、课程色和高度没有改动；其全部手势与对齐矩阵未全面复验。
- 深色磨砂、1.3 倍字号下，同一可点击课程卡内长课程名位于 `[84,1463][996,1617]`，时间位于 `[84,1630][340,1683]`，验证时间另起一行；已恢复字号 1.0。干净背景首页、周课表及大字号截图位于 `build/glass-cards-verification-20261208-171642/`，测试壁纸仅作内部材质诊断。
- 正式签名包 6,799,670 bytes，SHA-256 `04bf3e034e5f7e6bcd37a8c83c2f59fa4cf7ea9af2a2c234f469e19519ec801c`；APK v2 签名与历史正式证书一致，无 debuggable 标记，最低 API 33、目标 API 35，ZIP 16 KiB 对齐通过。API 36 模拟器从 versionCode `20261210` 覆盖安装成功、首次安装时间保持，冷启动正常；设备 APK 摘要与固定交付副本一致。
- 验收前后源码指纹相同，字号 1.0、Wi-Fi 0、移动数据 0、飞行模式 1 与初值一致。未操作真机、未输入真实账号；前一认证候选的未扫码／断网停留记录仅绑定原包，本轮依赖相同认证源码及回归结果，不宣称重新跑过真实扫码。
- 图片 Read 返回占位，完整主观视觉及全部壁纸对比度仍未确认；液态档、窄屏日程卡的完整设备矩阵、真实扫码成功与同页恢复、16 KiB 页运行、Launcher 小部件与历史 ANR 根因未验证。当前为本机签名候选，未提交、未合入 main、未发布 GitHub Release。

### 首页实底卡与登录修复合并候选（2026-12-08）

基线 `be61db9` 加 `fix/home-reference-20261208` 未提交差异，版本 `20261208-145919` / versionCode `20261210`。本轮修改首页卡片与版本；SchoolLoginActivity、SchoolLoginFlow、TeachingEntryPolicy 和课表源码指纹与前一认证候选一致。

- 执行双变体单元测试及 `assembleProductionDebug`、`assemblePreviewDebug`、`assembleProductionRelease`，日志 `call_aa3cc7069e19480089a3f43b8dbf4769-stdout.log` 为 **BUILD SUCCESSFUL in 4m17s**；两变体各 **81 套／728 项，失败／错误／跳过均为 0**。
- 首页下一课、课程和空态在局部使用 `LocalMaterialNoneEnabled = true` 的 AppCard。深浅色 soft 档在有／无 demo 壁纸切换后，各 9 个卡内采样点均保持一致，浅色 `#FFFFFF`、深色 `#242424`；卡外背景发生变化。该证据确认采样位置卡底遮盖，不替代完整主观视觉。
- 深色 1.3 倍字号长课程名节点完整存在，时间节点位于其下方独立行；测试后字号恢复为 1.0。干净截图为 `build/solid-home-verification-20261208-145919/` 中的 `today-light-none.png`、`today-dark-none.png`、`today-dark-13.png`。
- 正式签名包 6,799,670 bytes，SHA-256 `9b45073fa807f3a8453f124338d426df173f7a2082f57eee80eb47d4c894a31a`；APK v2 签名与历史正式证书一致，无 debuggable，最低 API 33、目标 API 35，ZIP 16 KiB 对齐通过。API 36 模拟器从 `20261208-142557` 覆盖安装成功、首次安装时间保持、冷启动正常，设备 APK 摘要与交付副本一致。
- 认证等待修复完整保留；下节 120 秒未扫码、85 秒断网停留和手动跳过仅绑定前一认证候选，本包没有重复进行在线认证设备测试。Wi-Fi 0、移动数据 0、飞行模式 1 与字号均恢复初值；未输入真实凭据。
- 完整视觉、真实扫码成功及同页会话恢复、真机、16 KiB 页运行、Launcher 小部件及历史 ANR 根因仍未验证。本候选未提交、未合入 main、未发布 GitHub Release。

### 未扫码自动跳转与认证同页恢复修复（2026-12-08）

源码基线 `be61db9` 加 `fix/home-reference-20261208` 的首页、课表和认证未提交差异；当前未合入 main。删除 800ms 失败推进后，加载失败、缺会话及认证等待均不自动进入下一服务。官方教务／学习通登录文档取得新凭据时只恢复对应服务的只读业务验证，仍以业务证据决定成功；CAS 或伪装、跨服务页面不能借此直接推进。

- 最终实际执行 `gradle --offline --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionDebug :app:assembleProductionRelease`，日志 `call_cb9d9643407b4028a6141e37c9aff33b-stdout.log` 为 **BUILD SUCCESSFUL in 3m32s**，两变体各 **81 套／728 项，失败／错误／跳过均为 0**。新增及调整回归覆盖失败不推进、显式跳过、同页恢复、旧 probe 拒绝、官方认证页探活来源和跨服务／伪装来源拒绝。首轮 726 项结果不替代最终 728 项。
- 固定正式候选 `20261208-142557` / versionCode `20261209`，包名 `cn.edu.gdust.suiren`，6,799,670 bytes，SHA-256 `2f5c296ff039161f437788b9e8ceaf1578d45e69aa4eaf6eb7c11ae395e41a64`。APK v2 签名通过，证书与上一正式包一致；无 debuggable 标记，最低 API 33、目标 API 35，ZIP 16 KiB 对齐通过，不代表已在 16 KiB 页设备运行。
- 最终 productionDebug 在 API 36 模拟器显示学校扫码认证页面，未扫码／不操作观察 **120 秒**，流程日志仅为门户 `AUTH_REQUIRED`，没有自动进入教务、学习通或 finish。随后显式点击“跳过门户”，才进入教务，教务继续等待认证。
- 同一最终调试包断网加载失败后观察 **85 秒**，保持门户 `UNAVAILABLE`，无自动换入口、推进或 finish。网络恢复为测试前的 Wi-Fi 0、移动数据 0、飞行模式 1；未输入真实凭据。首轮调试包断网 8 分钟观察是较早补丁的辅助结果，不代替此最终复验。
- 正式候选从 `20261208-131153` / versionCode `20261208` 覆盖安装 Success，首次安装时间保持；冷启动正常，设备 base.apk 摘要与固定交付副本一致，近期崩溃缓冲区无包名匹配。最终相关源码与测试指纹在构建和设备验收后核对一致。
- 设备证据为 `build/auth-wait-verification-20261208-142557/`，包括在线／断网结果、阶段日志、UI 树、在线等待截图、源码指纹和安装校验。真实扫码成功、认证页仅改变会话后的恢复和三服务成功链尚无真实账号设备结果，同页恢复当前依据逻辑回归；完整像素视觉、真机和历史 ANR 根因仍未验证。首页与课表截图绑定下方已交付批次，最终包保留相同页面源码。

### 首页参考布局与课表灰底修复（2026-12-08）

本轮为 `fix/home-reference-20261208`，基线 `be61db9ea0e9d8fc15e8d06bcfa7553a9338b683` 加本次未提交源码差异；构建后四份相关源码的 SHA-256 已保存并确认未变化。尚未合入 main。

- 实际执行 `gradle --offline --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assemblePreviewDebug :app:assembleProductionRelease`，日志 `call_3d7b2e9aaed34ba6bddda4d9d8c52890-stdout.log` 为 `BUILD SUCCESSFUL in 6m 24s`。两变体 JUnit XML 各 **81 套、724 项，失败／错误／跳过均为 0**。
- 正式候选 `20261208-131153` / versionCode `20261208`，包名 `cn.edu.gdust.suiren`，6,799,670 bytes，SHA-256 `541dafde19aa21971d1525201871b52c72b6b724f2f5cd0fe72c7a006a50f2c5`。APK v2 签名通过，证书与上一正式包一致；无 debuggable 标记，最低 API 33、目标 API 35，ZIP 16 KiB 对齐检查通过，不代表已在 16 KiB 页设备运行。
- Android 16 / API 36 模拟器从 `20261207-234434` 覆盖安装成功，首次安装时间保持，暖启动与冷启动均正常；设备实际 APK 与固定交付副本 SHA-256 一致。未操作真机或输入账号。
- 隔离 previewDebug 为 52,619,915 bytes，SHA-256 `054b3c2901a6e1f3080021028ad08fb4d61596ba732fe383d2fceb6029267235`。限定页面操作确认展开日期后可切后一天，顶栏更新为“12月9日 周三”，再回今天；右上菜单能打开学校公告／全部校园服务，并用系统返回关闭。
- 浅色正常字号首页语义树可见顶部日期、下一课摘要与上午／下午／晚上课程，额外状态位于列表底部。深色 1.3 倍字号中长课程名与时间存在，课程时间已另起一行；已恢复系统字号 1.0。干净背景截图为 `build/home-reference-verification-20261208/today-light.png`、`today-dark-13.png`、`schedule-light.png`。
- 同为深色 soft／demo 的课表前后截图，在原日期整行与节次整列的空白位置抽样，灰色改回壁纸黑白像素；仅证明这些位置不再覆盖区域灰衬。课程卡与完整网格的全部对齐、触控及像素视觉未全面验收。棋盘壁纸仅用于内部诊断，交付预览使用干净背景。
- Read 图片仍返回占位，视觉识别供应商不可用；未声称主观视觉已完整通过。真实账号认证、天气数据、全部壁纸／材质／字号／窄屏、Launcher 小部件及历史 ANR 根因不在本轮验证内。参考图天气区域未新增网络或虚构天气。

### 合并前业务认证拒绝保护（2026-12-07）

最终源码提交为 `57494663c1f558419fd4522fd54ece56ba54dce8`，目标分支基线为 `main` 的 `de167abef8c87d444627f3cf089cab541e975c49`，后续文档提交不改变该源码。三路只读合并审查中，UI 与小部件未发现明确 P0／P1 阻塞；连接组发现并修复了业务认证拒绝未传给自动回退逻辑的问题，修复后复核未发现新增阻塞。

- `SchoolLoginActivity.failedProbe()` 统一接收仓库 `AUTH_REQUIRED` 与 `AuthFailed`，当前服务转为认证等待而非不可用；不自动换入口或推进服务。状态机使旧 probe 失效，保留当前页面匹配信息供认证页检测，显式重试可恢复验证。缺 Cookie 的 `NOT_CONNECTED` 与普通网络错误不误判为学校明确拒绝。新增两项回归涵盖三个服务的停止推进、禁止入口回退、旧 probe 拒绝及非认证失败分类。
- 实际执行 `gradle --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionDebug :app:assemblePreviewDebug`，最终日志 `call_b137ef7199de45b4bcad3c5e7f774456-stdout.log` 为 `BUILD SUCCESSFUL in 2m 55s`，101 个任务中 21 executed／80 up-to-date。两变体主源码 Kotlin、单测及 Debug 打包实际执行。最终 JUnit XML 两变体各 **81 套、724 项，失败／错误／跳过均为 0**，其中 `SchoolLoginFlowTest` 各 35 项。
- 新 productionDebug 为 56,330,413 bytes、SHA-256 `ab02968645139ebf0912401d21c6bccbb29c3bdd8ebbc643c7f501e69186a96b`；previewDebug 为 55,161,197 bytes、SHA-256 `bf0aeae7bcdb34d84879c8aca49bccfe1855fdf541212b91f2dc4b0fcc461da8`。本次未安装新包或新增设备操作；此前 5558 的三条设备路径、首页／待办交互和小部件抽查仅适用于各自记录的固定 APK，不能自动作为此补丁的设备验收。
- `git diff --check`、文档链接及候选文件核对通过；无新增网络端点、权限、凭据保存格式或后台调度。真实认证成功、完整视觉、Launcher 完整点击矩阵及旧 ANR 根因仍未验证。此次通过 PR 合并源码，不构建或发布 Release。

### 首页紧凑布局与待办添加验证（2026-12-07）

基线为分支 `fix/consolidate-ui-20261205`、HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加工作树既有差异和本次 `TodayScreen.kt`／`TodoScreen.kt` 修改，未提交。本批固定交付文件与页面源码摘要见 `build/compact-todo-verification-20261207/delivery/verification.json`。

- productionDebug、previewDebug 均构建成功，JUnit XML 各 81 套、722 项，失败／错误／跳过均为 0。最终列表版本的编译、两变体单测、Dex 与打包曾实际执行并成功；随后无源码变更的增量复核为 `BUILD SUCCESSFUL in 34s`，101 任务中 1 executed／100 up-to-date，日志 `build/compact-todo-verification-20261207/final-list-build.log`。最后复核复用了已通过结果，不能描述为再次执行全量单测。
- 固定 productionDebug：55,223,201 bytes，SHA-256 `fe845c55bb4c6826e508b525f4a0efe035db2f79440e5983b3f3aeef13d0f51a`；固定 previewDebug：55,160,729 bytes，SHA-256 `b4da64891c8b37895aba926f5a2fd61f94df76aa64138ad299eed1f2fc3ee845`。副本保存于上述 delivery 目录，摘要已复核。本批只安装 previewDebug，`install -r` 为 `Success`，设备 `base.apk` 与最终预览产物摘要一致；productionDebug 仅构建，未构建 Release。
- 首页同数据、相同浅色 soft／demo 壁纸与正常字号对比：`today-before.xml` 中首门课程列表的“高等数学”位于 y=1839，最终 `today-final-light.xml`／`today-finish.xml` 为 y=1040，前移 799px（420dpi 下约 304dp）；待办／电量点击区由 321px 高缩为 168px（约 122dp→64dp）。最终首屏语义树可见三门课程，首门课程名只出现一次。去掉整段概览与课程大卡底的结论依据本批源码；语义树位置不代替完整像素观感验收。
- 隔离预览使用真实页面和本机合成数据：标题区域点击“添加待办”能打开编辑器，空内容保存出现“请输入待办内容”；输入后点击保存能关闭编辑器、请求收起键盘并滚动到新增项；切换今日再返回待办计数为 6（fixture 初始 5）。取消未保存草稿后编辑器关闭，列表没有该草稿。最终包补验 `todo-final-input.xml` 与 `todo-final-saved.xml` 中实际编辑框文字和保存结果逐字相同。自动输入工具曾把首字符移到末尾，该变化在保存前已存在，未归因为保存逻辑；Toast 文本的像素显示未确认。
- 首页日期默认收起，设备实际点击展开后见前一天／今天／后一天；点击后一天后标题和摘要切为 12 月 8 日，再点击回到今天回到 12 月 7 日，证据为 `today-date-expanded.xml`、`today-tomorrow.xml` 与 `today-return-today.xml`。深色主题／1.3 倍字号的截图已采集，语义树确认课程名、时间与状态存在；截图视觉代理不支持当前供应商格式，不能据此宣称全部壁纸下对比度、裁切或视觉已验收。
- 审查发现的编辑器离页状态残留已通过 `LaunchedEffect(active)` 显式清理，双变体构建通过；实际生产宿主保留页面情况下的失活／深链往返、IME 保存、系统返回／外点关闭、冷启动持久化、TalkBack、其他尺寸与真机未在本批完整验证。未扩大截止时间能力，G03 保留。设备字号已恢复 1.0、夜间模式 no 并返回 Launcher；未提交、推送或发布。

### 连接流程设备补验与 ANR 证据校正（2026-12-07）

证据根目录为 `build/connection-verification-20261207/`，汇总见 `verification-summary.json`。同仓补验会话复用 `build/compact-todo-verification-20261207/final-build.log` 与 `final-list-build.log` 对应的 productionDebug，在 5558 安装 `cn.edu.gdust.suiren.mcptest`；设备 `base.apk` 与构建输出均为 SHA-256 `fe845c55bb4c6826e508b525f4a0efe035db2f79440e5983b3f3aeef13d0f51a`，本次另核对固定交付副本的摘要一致。补验会话未修改主树源码或共享文档、未启动主树构建、未操作 5560；本次接收交接只核对证据并同步文档，未再构建、重跑单测或操作设备。双变体各 81 套、722 项零失败／错误／跳过是已有 JUnit 报告结果，不计为本次重新执行。

| 设备路径 | 结果与实际观察 | 依据（相对证据根目录） |
| --- | --- | --- |
| 断网完整流程 | `pass=true`；PORTAL→TEACHING CAMPUS→TEACHING PUBLIC→CHX→COMPLETE，三项均 UNAVAILABLE；日志出现 finish，首次 service start 至 finish 约 5.096 秒，正常结束回到 Launcher | `full-1796618236692/result.json`、`flow.log` |
| 断网单教务 | `pass=true`；只尝试 TEACHING CAMPUS→PUBLIC，两入口失败后保持 SchoolLoginActivity，观察窗口内未进入门户／学习通、未自动结束 | `single-1796618653365/result.json`、`flow.log` |
| 在线认证等待 | `pass=true`；教务 CAMPUS 进入 AUTH_REQUIRED，启动后观察 18 秒仍在登录页，没有 finish、没有输入凭据 | `auth-1796618823923/result.json`、`flow.log`；观察时长见汇总 |

三组 `restored.json` 均为 `matches=true`。汇总记录最终直接回读 Wi-Fi 1、移动数据 1、飞行模式 0、字体 1.0、自动旋转 1、方向 0、物理 1080×2400／密度 420、boot 1，前台为 Launcher。三条流前后退出记录未见新增 ANR，仅限这三次检查窗口。

ANR 证据校正：`ApplicationExitInfo` 诊断入口没有返回主线程栈，但系统 DropBox 的 `data_app_anr` 归档中已取得原应用 PID 3940 边界内的主线程栈，见 `anr-dropbox-1796619725265/application-threads.json`。Subject 为 `No response to onStartJob`，main 为 Runnable，调用链包含 `GapComposer.updateComposerInvalidations→doCompose→recompose→CompositionImpl.recompose→Recomposer.performRecompose`。该栈快照不支持把 secure 初始化或 Binder 静态路径认定为本次 ANR 根因，也不能据单栈认定 Compose 死循环或库缺陷；`rootCauseConfirmed=false`、`fixed=false`。三条流无新增 ANR 不等于历史 ANR 已修复。

以上证据将此前“完整回退未获设备通过”的当前状态更新为“断网完整尝试与正常结束已通过设备补验”；此前采集中断、阶段缺失和 ANR 记录继续作为历史保留。未验证凭据认证成功、校园网／公网认证后业务成功、真实课程／电量、二维码、像素视觉或真机；未提交、推送、发布。

### 壁纸透明度与完整连接验证（2026-12-07，之前批次）

以下保留首次采集时的结果和缺口，不代表连接设备补验后的当前状态；完整阶段、单服务边界、认证等待与 ANR 主线程栈以本节上方补验记录为准。

基线为 `fix/consolidate-ui-20261205`、HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本次透明度／连接和已有小部件未提交差异；不是该提交的纯净树。首页结构本次未按参考图重排。

- 最终执行 `gradle --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionDebug :app:assemblePreviewDebug`。日志 `call_4e861a5fc4f04a4d8614fdf3f307b5b1-stdout.log` 为 `BUILD SUCCESSFUL in 27s`，101 任务中 7 executed／94 up-to-date。两变体 test 与测试 Kotlin 编译实际执行，主源码编译、package／assemble 复用此前专项构建；不能写成重新编译或重新打包。
- 两变体各 81 套、722 项，失败／错误／跳过均为 0；每变体 `SchoolLoginFlowTest` 33、`SchoolLoginWebTest` 7、`TeachingEntryPolicyTest` 5、`WallpaperContrastTest` 9、`CZeroContrastTest` 10、`WidgetPresentationTest` 21 项全部通过。此前六类专项各 74 项与双 Debug 构建在 `2m47s` 命令中通过。
- 保留失败历史：首轮遇到并行小部件 `TodoWidget` 的 `ColorProvider` 导入与参数类型问题；随后测试整合遗漏 `land` 声明，均作最小修复。此前全量 722 项中两项 `WidgetPresentationTest` 失败；Nexio 尺寸规则允许 1.3 倍字体仍显示相同行数，断言改为放大后不增加、2 倍字号继续减少，并保留实际高度预算与详情行数上限，未改生产预算；最终全量通过。
- 本次设备检查安装版本：productionDebug 55,207,513 bytes，SHA-256 `eee5f1381c53f63bfa4c905fba10052bf066324c04c90db1101d54b0cac9d064`；previewDebug 55,144,901 bytes，SHA-256 `300aae2271949f30a3beffb60344397d606a5228858c90688e6ea100386ebf8a`。两包安装 `Success`，设备 `base.apk` 与当时源产物摘要一致，已保存固定交付副本 `build/gdust-installed-production-20261207-closure.apk` 和 `build/gdust-installed-preview-20261207-closure.apk`。收尾时同名构建目录 APK 已发生变化；ZIP 比较涉及 `classes18.dex`、`res/layout/preview_power_wide.xml`、`resources.arsc`，本轮九个关键源码指纹不变。设备证据只绑定上述固定安装版本，不绑定持续更新的构建目录；未构建本轮 Release、未发布。
- `build/ui-followup-20261207/` 保存深浅主题 × 四档材质共八组 XML／PNG 及 `materials-actions.json`，确认参数与生产卡片节点存在；同主题卡面区域十二对比较均有像素差异，只证明实际渲染存在档位差别，不证明透明度观感或文字合成对比度合格。图片读取仍为占位，视觉未确认。
- 首次设备采集中 ADB 连接中断；断网脚本的飞行模式广播被 Android 拒绝，后移除该操作；另一次输出缓冲不足已修。最终 `connection-actions.json` 仅捕获登录 Activity 启动及返回桌面，未捕获完整服务阶段，不能视为完整连接通过。系统退出记录确认一次后台 Job ANR，原因 `No response to onStartJob`，归因未确定；崩溃缓冲为空不排除该 ANR。预热后教务单服务能显示学校认证页面与“切换公网教务入口”，支持默认校园网及认证等待的限定观察，未输入凭据。
- `materials-restored.json`、`connection-restored.json` 和 `warm-connection-restored.json` 的 before／after 匹配；最终直接回读飞行模式 0、Wi-Fi 1、移动数据 1、字体 1.0、自动旋转 1、旋转方向 0，物理 1080×2400／密度 420，boot 为 1，前台为 Launcher。预热补验仅见完整流程 Activity 启动及返回桌面，没有捕获各站阶段，仍不判为完整回退通过；较晚退出记录为脚本收尾 force-stop，未新增 ANR 也不证明先前 ANR 已修复。真实学校认证、两链路业务成功、真实课程／电量、TalkBack、首页图示重排均未验收；当前未提交、推送、发布。

### 小部件 Nexio 适配验证（2026-12-07）

基线为 `fix/consolidate-ui-20261205` 的 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加既有 UI 和本次小部件未提交差异。三类 renderer 从 `GdustWidgets.kt` 拆分，共享容器、生产布局、应用内预览与 14 份桌面选择器静态预览同步。电量未绑定或无读数占位采用中性色；状态、缓存时间和用户预警阈值语义保留。

- 最终执行双变体 `testProductionDebugUnitTest`、`testPreviewDebugUnitTest`、`assembleProductionDebug`、`assemblePreviewDebug`，日志 `build/widget-verification-20261207/final-build.log` 为 `BUILD SUCCESSFUL in 2m 31s`，101 任务中 27 executed、2 from cache、72 up-to-date。两变体主源码 Kotlin、test、Dex 和 package 实际执行；Java 编译复用。JUnit XML 各 81 套、722 项，失败／错误／跳过均为 0，其中小部件展示回归各 21 项通过。此前待办导入／参数错误及两项旧预算断言失败已修正，未将失败尝试记为通过。
- 最终 productionDebug 为 55,207,513 bytes，SHA-256 `1c66dec18e6d70e551aff0ce23d7de8cd28f1700f0fb369fea21421189f28b16`；previewDebug 为 55,144,901 bytes，SHA-256 `79dc3d903d7bbadb16b8c45ceeef5236b9e8e4db0970fc7e9dd1a31060befcd9`。交付副本位于 `build/widget-verification-20261207/delivery/`。本批仅安装最终隔离 previewDebug，安装为 `Success`，设备 `base.apk` 摘要与源包一致；productionDebug 本批仅构建，不沿用其他批次安装结论。
- 独立模拟器的隔离预览复用生产 Glance `compose()`。截图及本地 OCR 位于 `build/widget-verification-20261207/`：课表宽卡可识别长课程名、起止时间与教室教师；待办宽卡可识别两项事项、逾期及截止；电量 2×2 与深色横条可识别完整 `46.8 度`、状态和更新时间。57×110dp／1.3 倍字号下，电量读数完整，待办仅显示事项开头；空间不足时隐藏单位或辅助信息。这些抽查截图早于最终占位颜色和静态预览细节收尾，不代替最终 APK 的全矩阵验收。
- 26 份相关 XML（14 布局、10 drawable 与两份日夜资源）解析通过；14 个 provider 类名和添加入口保留，`git diff --check` 通过。字号恢复 1.0、系统夜间模式恢复 no，设备已返回 Launcher。截图直接读取仍返回占位，本地 OCR 只能证明可识别文字，不能据此宣称圆角、裁切、对比度及全部视觉合格。
- 实际 Launcher 固定添加、点击跳转、待办完成、后台刷新、2 倍字号、其他 Launcher／真机和真实业务数据未在本批验证。未构建 Release，未提交、推送或发布。

### 本次增量验证（2026-12-06，之前 UI 批次）

依据分支 `fix/consolidate-ui-20261205`、HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 T1–T6、既有 UI 差异和本次语义文字／壁纸／可访问性／关于入口修复。

- 实际执行 `gradle --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionDebug :app:assemblePreviewDebug`，最终日志 `call_M0n1PS6M4HFqbiV8MwM5oJGA-stdout.log` 为 `BUILD SUCCESSFUL in 1m 37s`，101 任务中 21 executed、80 up-to-date。两变体主源码 Kotlin、测试 Kotlin、test、Dex／package 实际执行，Java 复用。首轮 `Color` 不能作 vararg 的编译失败已修为 `List<Color>`。
- 两变体各 80 套、707 项，失败／错误／跳过均为 0。每个变体 `CZeroContrastTest` 10 项、`WallpaperContrastTest` 3 项、`ContinuousPageTransitionPolicyTest` 6 项、`SettingsNavigationTest` 5 项、`TodayAgendaSummaryTest` 4 项均通过。测试覆盖默认及多 Monet seed、深浅主题与静态合成，不证明所有动态色、语义 tint 或 shader 画面均达标。
- productionDebug：55,204,876 bytes，SHA-256 `9747b0fc1e93bc1d3593a503786767f550f8ecfcf98875c3f112a650bd9d9561`；previewDebug：55,142,408 bytes，SHA-256 `c546ac131753dbd0d46c7c783b4f3245bfa37ba7e1ef3ecb30272b0707b0faeb`。本次仅隔离 previewDebug 覆盖安装成功，设备 `base.apk` 实算摘要与源包一致；生产包未安装，Release 未构建或发布。
- 忽略目录 `build/ui-verification-20261206/` 的 `02-settings.xml` 至 `11-permissions-back.xml` 记录：设置搜索 `GitHub` → 关于与更新 → Back 回空搜索八分类；提醒 → 权限页 → 横屏重建保留 → 恢复竖屏 → Android 通知读取设置 → Back 后出现“已重新检查…” → Back 回提醒。未实际授予权限，不验证授权变化或提醒送达。
- 今日浅色 soft／demo 的 UI 树见单个 `Button`、`clickable=true` 的菜单入口及两个独立指标按钮；坐标点击展开后确认学校公告／全部校园服务，Back 后继续设置导航。未执行真实 TalkBack 或语义 ACTION_CLICK。`12-today-dark-large.xml` 为 1.3 倍字体、深色 soft／demo，服务摘要和长课程名进入多行文本节点，菜单仍为可点击按钮；不据此断言像素无裁切。`01-today-light-demo.png` 已采集，读图仍返回占位，实际视觉未确认。
- 设备收尾时实例已离线，重新启动同一测试 AVD 后读回字体 1.0、自动旋转 1、旋转方向 0、物理 1080×2400／密度 420 且无 override，boot 为 1；Home 后前台为 Launcher。本轮修改的字体与旋转已恢复；其他未保存系统值不作恢复声明，未重新执行导航矩阵。
- 崩溃缓冲区读取为空仅适用于该读取窗口。真实网页二维码、逐帧转场、实际壁纸／玻璃合成、真实学校／学习通／电量业务与完整设备矩阵未确认。当前未提交、推送或发布。

### 先前 T1–T6 基线验证（历史）

以下至“2026-12-05 四源码整合的历史记录”之前的 79 套／701 项、旧安装及 `device-20261206-141210/` 记录属于此前批次，其中“本轮”仅指该历史批次，不绑定本次增量。

- 本轮依据构建日志、JUnit XML、APK 实际摘要及 `device-20261206-141210/` 的安装／设备记录。收尾时 `source-before.json` 中 18/18 份源码摘要一致；排除 `.mimosa` 后仍为 18 份源码与 3 份文档共 21 项改动，暂存区为空，无合并冲突。源码快照采集晚于构建，仅证明与冻结快照一致，不能单凭时间建立严格可复现构建身份。
- 最终回归日志：`BUILD SUCCESSFUL in 2m32s`；共 101 个任务，34 executed / 10 from cache / 57 up-to-date。
- JUnit 最终统计：productionDebug、previewDebug 各 79 套、701 项，失败 0、错误 0、跳过 0。每个变体中 `LocalMcpServerTest` 为 4/4、`CZeroContrastTest` 为 7/7、`ContinuousPageTransitionPolicyTest` 为 6/6。
- 任务执行边界：两变体单测、单测 Kotlin 编译、Dex 与 package 实际执行；主源码 Kotlin／Java 编译为 `UP-TO-DATE`。不把复用任务写成重新编译，也不将本轮写成仅增量检查。
- APK 安装记录：`device-20261206-141210/binding-installed.json` 记录 production 包 `cn.edu.gdust.suiren.mcptest`、preview 包 `cn.edu.gdust.suiren.preview.mcptest` 安装结果均为 `Success`，两组 `source_sha256`／`installed_sha256` 的 `match` 字段均为 `true`。现有摘要记录与先前实算描述存在未解矛盾，APK 摘要的整体一致性仍待核实；本次未重算摘要，也不据此认定产物发生变化。
- 阶段设备记录：同一证据目录的 `initial-activities.stdout` 显示初始前台为 Launcher，焦点窗口为 `Application Not Responding: com.android.systemui`；`01-settings.xml` 显示“系统界面没有响应”对话框。这是初始 SystemUI ANR 记录，不据此归因于 App，也不作为设置页验收依据。
- 本轮 [LocalMcpServerTest.kt](../app/src/test/java/com/menglimi/gdust/v2/service/LocalMcpServerTest.kt) 的测试辅助函数已改为按 `Content-Length` 限长读取响应，头部上限 16 KiB、正文上限 1 MiB，收到完整响应后结束读取，避免继续等待 EOF。此前一次 `SocketException` 失败保留，根因仍未确定；本轮该类通过及辅助函数调整均不能证明故障根因已修复。
- 限定设备动作与恢复结果见下文；当前改动未提交、未推送，未据此发布 GitHub Release。
- 仍须确认真实网页二维码及完整留白、设置首帧／滚动／子页／键盘的实际合成、Tab 与设置外层路由逐帧及连续改选、危险文字与区域表面的实际合成、课表网格和末卡可达性。离线 fixture、静态色值和互斥策略断言不能替代这些验证。

本轮设备证据归档标识为 `device-20261206-141210/`，下列文件名相对此目录；详细分项见 [UI 优化计划](UI_OPTIMIZATION_PLAN.md#设备与视觉证据)。

- 设置动作：`closure/settings-actions.json` 记录滚动、输入 `AI`、两次 Back 清空搜索恢复八分类及进入关于。首轮脚本错误要求标题等于“关于”，实际为“关于与更新”，失败记录保留；`settings-return-actions.json` 补验确认 Back 返回空搜索的设置目录。限定动作通过，不证明顶栏视觉无重叠、所有分类导航或键盘合成通过。
- 今日动作：`closure/today-actions.json` 记录收起日期导航后摘要保留；菜单语义点击辅助函数因图标及祖先未暴露 `clickable=true` 在点击前失败。`menu-pointer-actions.json` 记录按图标坐标展开“学校公告／全部校园服务”、Back 后恢复折叠入口。指针操作通过，语义可操作性缺口保留，TalkBack 未验证；入口 bounds 与课程交叠也不能直接判定遮字或误触。
- 登录／生产宿主：竖屏与横屏 XML 的登录头部均为 265px、各仅一个跳过入口，未暴露 WebView bounds，仍有“查看错误”；真实登录／扫码及键盘未确认。生产课表／设置终态与约 14.73 秒转场录像已采集，但逐帧视觉未确认。今日／课表为离线 fixture，生产课表为空；危险操作文案与红壁纸合成、绑定／缓存下真实电费说明及末卡可达性未覆盖，preview 电量占位不替代 `PowerScreen`。
- 恢复与收尾：`closure/restored-state.json`、`restore-actions.json` 及 `final-home.xml` 确认 2026-12-06 16:01:25+08:00 九项已保存设置全部与初始一致，物理 1080×2400／密度 420 无 override，boot 为 1。服务查询为飞行模式开启、Wi-Fi 关闭；`svc data disable` 已执行且设置回读为 0，telephony 为 `mDataConnectionState=-1`，本镜像无独立只读移动数据开关查询。Home 后为竖屏 Launcher，设备操作结束、模拟器保持运行；未保存的主题、深浅模式及时钟不作恢复声明。
- 视觉边界：图片读取返回占位、视频输入不受支持、视觉代理不支持当前供应商格式，故本轮视觉未确认；静态令牌、语义树与录像存在不能替代合成画面认可。初始 SystemUI ANR 及两次辅助脚本失败记录保留，不将其归因为应用已复现缺陷或系统根因已修复。

以下保留 **2026-12-05 四源码整合的历史记录**，不覆盖当前 T1–T6 补丁；其中“本轮”仅指该批次。原依据为 `de167ab` 加 `AppSurfaces.kt`、`TodayScreen.kt`、`CZeroPreviewActivity.kt`、`AiChatScreen.kt` 四个源码文件的当时未提交差异，分支为 `fix/consolidate-ui-20261205`。当时状态为**源码已整合；双 flavor 单测与 Debug 构建已通过；页面设备验收仍在进行，视觉结果待确认**。

- 本轮单测：`:app:testProductionDebugUnitTest`、`:app:testPreviewDebugUnitTest` 已通过，两个 flavor 各 78 suites、693 tests，failures/errors/skipped 均为 0。
- 本轮 Debug 构建：`:app:assembleProductionDebug`、`:app:assemblePreviewDebug` 已成功；两个 APK 修改时间为 23:13、23:14，均晚于上述四个源码文件的最后修改时间。本条不沿用旧候选的 APK 摘要、安装绑定或设备通过结论。
- 本轮设备边界：页面设备验收仍在进行，交互与视觉尚无通过结论；窄屏/大字号、AI 有/无壁纸正文可读性及真实业务等仍待相应设备证据确认。未发布 GitHub Release。

以下为 **2026-12-05 旧 UI 候选的历史记录**，基线为 `de167ab` 加当时 `fix/card-surfaces-20261205-150000` 的三个源码文件未提交差异，不覆盖本次主题参数兼容、今日额外 72dp 避让/摘要纵向换行及 AI 移除壁纸前提的整合。下列“本轮”“最新”等仅指该历史候选；构建、测试及设备证据不绑定当前整合树，也不扩展到真实业务、其他页面或正式 Release。

- 最终回归日志：`call_941359825adf41178cf5145d9f07a0e3-stdout.log`，输出 `BUILD SUCCESSFUL in 3m25s`；共 101 个任务，42 executed / 25 from cache / 34 up-to-date。
- 测试与任务执行：productionDebug、previewDebug 各 78 套、693 项，失败 0、错误 0、跳过 0；`:app:testProductionDebugUnitTest`、`:app:testPreviewDebugUnitTest` 以及双变体 package/assemble 任务实际执行。Production 编译复用已有结果，Preview Kotlin 实际编译；不把缓存或 up-to-date 任务写成重新编译，也不将本轮结果表述为只有增量检查。
- 保留的失败与限制：此前 `LocalMcpServerTest` 曾出现一次 `SocketException` 导致该轮失败；最新 productionDebug、previewDebug 中该类各 4 项全部通过。前次失败不因本轮通过而删除，根因仍未确定，不能据此宣称 SocketException 根因已修复。
- 历史候选 Debug APK SHA-256：productionDebug 为 `da79426930218d725c369d413da229e39add33c2073f26fded0ef1d20d30a0fe`；previewDebug 为 `08ec7796ac7e3c8b300cad0249eecd7c1afc11609354f6685f9d2eb0c6f92025`。`binding-installed.json`、`binding-final.json` 记录当时源 preview APK 与安装后及结束时设备 `base.apk` 摘要一致。安装前后 diff 快照的三个源码分段与当时验收源码一致（Git 规范化内容，统一 LF）；当时整树 diff 摘要变化仅涉及两份文档，不据此声称磁盘原始 CRLF/LF 字节完全相同，也不绑定当前四源码整合树。
- 限定 previewDebug 设备证据：`matrix-all.json` 记录 soft/liquid/frosted/none × light/dark × demo/none 共 16 组 surfaces 参数矩阵，均确认参数投递、fixture 清零及 singleTop，保存 32 张截图及对应 UI 树。`material-pixel-comparison.json` 的 24 对同主题/同壁纸材质比较均有局部像素差异，只证明渲染存在差异。`surface-interaction-result.json` 记录计数 0→1→2、横竖屏保持 2、新 intent 重置为 0，以及 cards/contrast 别名映射通过。
- 今日页限定交互：`today-result.json` 覆盖仅 soft 材质的浅色 demo、深色 none 两组；确认合并指标父容器与独立点击区、待办/离线电量往返、日期前后切换及回今天、日期导航在课程前、单一悬浮入口、校园服务跳转、菜单外点/Back 收起和暗色日期展开收起。公告干净重测仅支持离线回调、菜单关闭并停留今日，Toast 生命周期有记录，具体文本/像素未确认；此前受外部 intent 干扰的一次尝试不作通过依据。
- 验证边界与恢复：截图读取返回占位文本，视觉代理调用亦失败，圆角叠层、实际裁切、透明度、文字遮挡及可读性均未确认；像素差异和 UI 树不能替代视觉验收。矩阵不等于 Today 全材质矩阵，离线 fixture/callback 不代表真实业务或联网。设备旋转设置已恢复并读回，验收结束已停止预览进程；保留日志窗口未检出目标 FATAL 或 Shader/AGSL 错误，不据此断言全程无崩溃。窄屏/大字号、真实业务、其他设备/系统、正式 Release 兼容性与升级迁移未验收，未发布 GitHub Release。

以下构建、测试、APK 摘要和导航结果均属于其注明的历史批次，不能替代本轮验证。

### 6.1 历史整合验证（2026-12-04）

本节原记录中的“本轮”“最终”等仅指 12 月 4 日对应批次；原始结果与限制保留如下。

- 首轮已执行：以 `f878588` 加当时本轮差异为依据，执行 `:app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionDebug :app:assemblePreviewDebug`；productionDebug 与 previewDebug 全量单测各 693 项，失败/错误/跳过均为 0，两个 Debug APK 构建成功。该结果仅属于 12 月 4 日首轮，不覆盖后续的 `CZeroPreviewActivity` 导航恢复修复。
- 最终源码构建与测试核对（2026-12-04）：在 `f878588` 加本轮差异上，预览壳保存页面/tab/分类、恢复请求 revision、补齐权限路由及两处设置回调，并在预览设置中仅放行 `permissions`/`about` 页面导航、保留其他设置禁用后，双变体测试与 Debug APK 构建此前已成功执行。最终 JUnit XML：productionDebug、previewDebug 各 78 套、693 项，失败/错误/跳过均为 0；最后命令输出 `BUILD SUCCESSFUL in 21s`，双测试与 assemble 均为 `UP-TO-DATE`，这是对修复后成功执行结果的增量复核，本次未重新执行全量测试或重新组装 APK。
- 最终 Debug APK SHA-256：productionDebug 为 `c3395d9a0cc6148ed53fda8f92bed631c40068f15fcad463109e8f7b94434018`；previewDebug 为 `664c75830e2b32becfa52e5a4465f0b753480e4c907214fbed09be71f5a2d802`。这两个摘要对应本轮最终源码产物，此前迭代产物不作为最终验收依据；APK 摘要和构建成功不证明设备导航通过。
- 最终限定设备复验（2026-12-04 12:43:52—12:49:37+08:00）：结果为 `PASS_REQUIRED_PATHS`，仅覆盖上述 SHA-256 绑定的隔离 previewDebug 包。`install -r` 覆盖安装成功；源 APK 安装前与结束时、设备 `base.apk` 安装后与结束时四份 SHA-256 均与最终 previewDebug 摘要一致。依据为本轮 `navigation-report.json` 和 `assertions-audit.json`，不沿用旧包设备结果。
- 三条完整必验链均通过：①从设置目录实际点击关于，横屏保留、转回竖屏仍保留，系统返回设置目录；②从提醒分类实际点击权限设置，进入独立权限页，横屏保留、转回竖屏仍保留，系统返回原提醒分类；③在提醒分类发送新的 singleTop `screen=settings` intent，确认送达现有 top Activity 并重置为设置目录。前两条使用真实页面点击，未以直接子页路由替代入口链。旧预览导航失败已定位修复，并由本轮最终包复验通过。
- 设备证据与恢复：保存 11 份 UI XML 树和 11 张截图，17 项审计全部为 `true`；原旋转值 `accelerometer_rotation=1`、`user_rotation=0` 已恢复并读回一致。
- 验证边界：未请求通知授权、未打开系统通知设置作往返、未验证提醒送达、未触发业务联网；真实数据、窄屏/大字号及后台实际执行未覆盖。本轮覆盖安装仅限隔离 previewDebug，不证明正式 Release 签名兼容、升级数据迁移或其他设备兼容性；本轮未验证正式 Release 兼容性，未据此发布 GitHub Release。下列旧候选的构建、签名、安装和设备结果，以及 `c6211ab`、`e9a8ed5` 对应记录，仅作为历史依据。

### 6.2 历史验证记录

以下保留各次验证时的源码基线、产物与限制；其中“本轮”“最终候选”等称谓仅指当时记录对应的批次，不是当前 T1–T6 整合树的验证结果。

- UI 迁入前的历史限定验证（2026-12-03，旧 worktree `e9a8ed5` 加当时 UI 改动）：双变体定向执行 `DateNavigationTest`、`TodayAgendaSummaryTest`、`SettingsNavigationTest`、`BackgroundAccessPolicyTest`，各 30 项通过，失败/错误/跳过为 0；两个 Debug APK 构建通过。指定模拟器已验证无课表摘要显示‘尚未导入课表’、关于目录直达内容页、提醒分类打开独立权限页、旋转后仍在权限页、系统返回提醒分类。关于页旋转恢复、所有未知课表分支的设备展示、真实课程、窄屏/大字号及通知实际授权往返未覆盖；旧包结果不作为整合后验收。旧工作树日期导航方向改动在主干已有，本次不重复回退主干。

- 本轮认证弹层遮罩修复（2026-12-03；在上方同日反馈修复完成后追加，基线仍为 `05fd076846ba1609a0843c7aaa648ab59863ed54`）：根级课表同步错误和同步中 OverlayDialog 增加未登录页门控，主动打开学校/服务认证入口先清除陈旧同步错误与失败分类状态，其他已登录页面提示条件保持不变。`SchoolServiceNavigationTest` 新增 4 项（登录页不展示、正常页仍展示、加载弹窗不覆盖登录、已有加载弹窗优先级保持）覆盖；production/preview 两变体完整单测各 76 个测试集、673 项，失败/错误/跳过均为 0；双变体 Debug Kotlin 编译成功，productionDebug 与 previewDebug APK 均构建成功。指定 `emulator-5554` 上安装本轮 `productionDebug` 后进入兼容登录表单，截图/UI 树确认下方“钉钉扫码登录”区及“生成登录二维码”按钮存在，未见根级全屏同步错误/加载遮罩；未点击生成按钮，因此二维码真内容、学校认证请求和扫码流程没有运行，也未声称已扫描二维码验证。`git diff --check` 通过。工作区仍有前序本轮未提交改动，未提交、推送或发布 Release。

- 本轮今日概览、AI 历史、宿舍电量页面及多课表管理验证（2026-12-02，基线 `d3d50bd` 加本次整合中的未提交改动）：执行 `:app:compileProductionDebugKotlin :app:compilePreviewDebugKotlin :app:testProductionDebugUnitTest`，双变体 Kotlin 编译成功；定向筛选 `AiChatHistoryTest`、`DateNavigationTest`、`DateWheelSelectionTest`、`SettingsNavigationTest`、`TodoModelTest`、`ScheduleLibraryTest`、`ScheduleShareCodecTest`、`PowerQueryPolicyTest`、`LlmRequestTest`，共 89 项，失败/错误/跳过均为 0。构建过程中先后出现并修复 AI history reset 回调作用域、SettingsScreen 缺少 `DisposableEffect` 导入、TodayScreen 残留 `using` 导入以及日期动画方向断言失败；相应失败日志保留，不覆盖为通过。`git diff --check` 通过。该结果不等于完整测试套件或设备验收。随后新的 productionRelease 构建成功（R8、资源压缩与 Release lint 通过）：包名 `cn.edu.gdust.suiren`、版本沿用仓库配置 `20261201-125755` / versionCode `20261130`，大小 `6,626,953` bytes、SHA-256 `a560778571ef0308d1f29cca0a61b150dd2f78477a9fc734bbe6dc23dc176af6`；`apksigner verify` v2 签名通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与既有正式版一致，`zipalign -c -P 16` 通过。已用 `install -r` 覆盖安装到 `farm_api36`，首次安装时间 `2026-11-22 14:48:25` 保留；设备实际安装的 base.apk 与上述构建产物逐字节 SHA-256 一致，应用进程稳定。截图确认：无课表时今日页为紧凑服务状态行、待办/电量并排卡与空课表导入卡；未绑定电量卡可进入绑定表单；“后一天”切换后标题变为 12月3日/周四；设置分类页可进入课表库，学校课表标记为当前且只读，页面提供新建独立课表与个人云导入入口（未实际新建、删除或访问云端）。因无真实课表与登录数据，课程进行中/已结束状态配色、课程列表折叠、教师开关联动、AI 历史回读及真实服务刷新未在设备上验证；旧 `20261202-125930` 不含本轮功能改动；未提交、推送或发布。

- 美术收尾复核（2026-12-02，基线 `d3d50bd` 加本次整合中的未提交改动）：仅补齐 `PowerScreen` 剩余电量及两张半宽指标卡的读数自动缩字，单位独立占位，数字在剩余宽度内保持单行；`AiChatScreen` 已有键盘收起时 72dp 留白及系统导航栏 padding，本次核实后未重复修改。定向执行 `:app:compileProductionDebugKotlin :app:compilePreviewDebugKotlin :app:testProductionDebugUnitTest`，仅筛选 `PowerQueryPolicyTest`、`LlmRequestTest`、`WidgetPresentationTest`、`CZeroContrastTest`，Gradle 输出 `BUILD SUCCESSFUL in 16s`，62 项通过，失败/错误/跳过均为 0；未重跑全量测试、未组装 APK 或执行 Release 构建。根工程无 Gradle wrapper；独立 `nexio/` wrapper 指向 9.5.1，本次使用已安装的 Gradle 9.7.1 离线验证，未改构建配置。设备农场报告模拟器未运行，`adb devices -l` 无设备，故未安装或截图；窄屏长读数、大字体及键盘/手势导航/三键导航的实际排版仍待设备验收，现有 JVM 回归不能替代布局验证。无业务接口、鉴权、权限、数据存储或后台调度变化；未提交、推送或发布。

- 收尾验证包（2026-12-02，仍为 `d3d50bd` 加当前未提交美术改动）：按用户要求单独执行 `:app:assembleProductionDebug`，输出 `BUILD SUCCESSFUL in 1m 44s`。交付 `gdust-ui-validation-productionDebug-20261202-124122.apk`，包名 `cn.edu.gdust.suiren.mcptest`，版本 `20261202-124122-mcp-debug` / versionCode `20261130`，大小 `51,989,313` bytes，SHA-256 `0157ef4d7c9c586f28d552ccbab557d2d6e0d681415888b2b7531f16d69d8550`。时间戳版本仅通过本地 Gradle init script 在构建时覆盖，仓库版本配置及业务/美术源码未改；独立 Debug 包可与正式版并存，不是正式版同包升级包。`aapt` 包信息、`apksigner verify` v2 签名及 `zipalign -c -P 16 -v 4` 均通过，交付副本与构建 APK 摘要一致。未重复运行上一条的 62 项定向单测，未安装、截图、设备验证或发布；不将打包成功视为窄屏/键盘实际布局验收。

- 收尾 Release 验证包（2026-12-02，`d3d50bd` 加当前未提交美术改动）：用户明确要求 Release 后单独执行 `:app:assembleProductionRelease`，启用 R8 混淆、资源压缩与 Release 签名，输出 `BUILD SUCCESSFUL in 4m 52s`。交付 `gdust-ui-production-release-20261202-125930.apk`，正式包名 `cn.edu.gdust.suiren`，版本 `20261202-125930` / versionCode `20261130`，大小 `6,545,029` bytes，SHA-256 `3492ea63c799cc767f17cb9959f3c68ce9ad3689f16a967d8cee6ad3d885723d`。`aapt` 确认版本与包名且非 Debug；`apksigner verify` v2 签名通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与既有正式版一致；`zipalign -c -P 16 -v 4` 及交付副本摘要核验通过。时间戳版本仅在构建时由本地 init script 覆盖，仓库版本配置和业务/美术源码未改。未重复运行此前 62 项定向单测，未覆盖安装、截图或作 Release 运行验收，不能据此声称升级数据保留或新布局设备验证通过；未提交、推送或发布 GitHub Release。

- 本轮（2026-12-03，独立 worktree，源码基线 `05fd076846ba1609a0843c7aaa648ab59863ed54` 加本次未提交改动）：学习通作业同步新增同账号/学习通版本/身份 single-flight 与 10 分钟进程内详情绝对截止时间缓存；缓存仅保存解析后的时间和用于失效校验的标题、剩余时间，不保存 URL、签名、Cookie 或原始页面。缓存只在会话/身份/当前 Job 检查通过后提交；待办变更在同一锁定提交中原子落库，取消或身份/版本切换不能留下旧待办或缓存；同步服务状态更新绑定实时身份和探测代次，无 UID 时记为未连接。新增 12 项 `ChxWorkSyncTest` 覆盖并发合并、缓存 TTL、独立标题变化与剩余时间变化、完成状态、身份隔离、取消重试、迟到提交及风控检查；production 与 preview Kotlin 编译成功；productionDebug 定向运行 `ChxWorkSyncTest`、`ChxWorkApiTest`、`ChxWorkParserTest`、`ChxRequestControlTest`、`ChxRequestPauseRegressionTest`，共 75 项通过、失败/错误/跳过为 0。此前一次 74 项结果使用旧测试集合，不作为最终结果；最终运行结果和清单结构核验见当前记录。未运行全量测试、未连接真实学习通、未作设备验证、未提交/推送或发布。未变更接口协议、鉴权类型、权限、后台调度及持久化格式。
- 本轮 UI 美术优化（基线 `d3d50bd` 加本次工作区改动；双变体 Debug 构建与单测于 2026-12-01 22:57（UTC+8）完成，离线截图采集与检查于 2026-12-02 完成）：范围为语义色与表面层级、字号及卡外文字缩进、共用页面组件、页面按钮/间距、底栏选中色、对比度测试与离线预览分组键；底栏扩展参数和次级按钮默认色另见 `NOTICE.md`。productionDebug 与 previewDebug 单测各 610 项、失败/错误/跳过均为 0（各有 71 个 XML 测试报告）；`:app:assembleProductionDebug` 与 `:app:assemblePreviewDebug` 成功，本轮未执行 Release 构建。23 个离线预览场景各采集深浅色截图，共 46 张，逐图检查与 10 张分组对照拼图已完成。widgets 截图仅覆盖首屏 3 款课表预览的可见正文；全部 11 款、电量/待办组件及全部尺寸、添加到桌面流程仍未覆盖。identity 与 schedule_loading 为状态夹具；service_status 前后页面内容不同，不能作为等价差异比较。白字主按钮和危险操作按钮对比度测试本轮已通过；壁纸上半透明卡片可读性及日期选择弹窗交互仍待专项验收。模拟器设备当前不可用，12-02 按钮色修正后的新配色尚未截图验收；既有截图和对照图不代表本次新颜色的设备观感。模拟器离线预览结果不代表真机/其他系统版本兼容，也不代表 GitHub Release 已发布。未改业务接口、鉴权、权限、持久化格式或后台调度。

- 补充视觉可读性复验（2026-12-02）：将白字主操作与危险操作按钮分别改用 `#0066CC` / `#B3261E` 底色，测试改为检查实际白字前景；productionDebug、previewDebug 各 610 项测试全部通过，双变体 Debug APK 构建成功。因模拟器设备当前不可用，未对新按钮颜色重拍；既有 46 张截图与 10 张对照拼图早于本次按钮色修正，不能作为新配色的设备观感验收证据。

- 最终候选构建（2026-12-01，验证时基线为 `ce74a77` 加当时工作区改动）：正式包 `cn.edu.gdust.suiren`、`20261201-125755` / versionCode `20261130`。保留真实正文滚动优先、每手势代次隔离、隐藏取消及分段控件方向仲裁；把手和正文 observer 以同事件原始位移累加后计算速度，phone `Initial` 同样累计位移，避免移动节点坐标反馈。`:app:testProductionDebugUnitTest :app:assembleProductionRelease` 最终轮成功，用时 4 分 18 秒；71 个测试集共 610 项，失败/错误/跳过均为 0，包含 8 项 `BlurBottomSheetDetentStateTest`。APK 大小 `6,545,033` bytes，SHA-256 `ce00972e888fb081a31c3ba4f5e6fde0672f290fdbe3de01d41ebfc116a7a40b`；v2 签名验证通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与原正式版一致。交付产物 `cn.edu.gdust.suiren-panel-production-release-20261201-130846-639206.apk` 与构建产物一致，8 个源码/配置/测试文件摘要亦已核对一致。指定模拟器覆盖安装成功，首次安装时间 `2026-11-22 14:48:25` 保留。构建、签名、JUnit XML 与源码摘要见该轮 `suiren-handle-final-20261201-125755/build-verification.json`。验证时尚未提交或推送；构建与设备结果不代表 GitHub Release 已发布。

- 最终候选限定设备回归：结果 `PASS_WITH_LIMITS`。真实把手 `(540,660)→(540,120)` / 180ms 上拉后标题 y711→156，把手 y655–665→100–110；从展开把手 `(540,105)→(540,1900)` / 400ms 下拉后关闭。正文短拉过程帧显示标题随拖动移动，松手返回 y711；正文长拉关闭通过。分段控件点按切换 48dp 并恢复 54dp，横向拖动切换 64dp 并恢复 54dp；从未选项纵向拖动保持 54dp，没有提交误选。“完成”关闭及正常重开通过。依据为该轮 `final-result.json` 关联的动作 JSON、原始截图和 OCR；把手展开/关闭截图分别为 `20261201-131240-700325-actual-handle-up.png`、`20261201-131311-113088-actual-handle-down-close.png`。

- 最终候选横屏真实溢出与交接：2400×1080 下正文“内容对齐”y811→362，标题始终 y156，确认实际滚动。首次下拉过程中正文 y388→494→595、标题仍 y156；后续从原失败触点继续下拉，正文先回顶，剩余量再带动面板，过程帧标题 y290、正文 y945，二者保持回顶时相对距离 655px；松手后标题/正文回到 y156/y811。依据为 `20261201-131731-096127-landscape-body-partial-down.json` 与 `20261201-131737-505261-landscape-cross-top.json` 及各自过程帧。测试全程 PID `2592`，保留日志窗口内 crash 缓冲记录为 0，目标应用未检出 FATAL/ANR；七项控件区域像素比较与原值匹配，原旋转 `accelerometer_rotation=1 / user_rotation=0` 已恢复，面板关闭并停在课表页。150 项归档证据的大小和 SHA-256 见该轮 `evidence-manifest.json`。

- 最终候选限制：快速关闭重开的自动序列未重新打开面板，记为未获验证；之后面板未打开时的控件动作均作无效尝试保留，另行正常打开后的有效动作单列。低速临界、多指、取消手势注入、其他设备/Android 版本、已登录课表及课程详情滚动未覆盖。8 项专项通过 app JUnit 执行，`nexio-ui` 的 commonTest 未接入 compilation，不计入测试覆盖；状态机测试不能证明全部指针仲裁正确。Web 操作台停止，本轮使用 SDK adb、截图和本地 OCR。初始另一个应用崩溃弹窗的关闭点击误展开兼容登录，随后已收起，未输入凭据或提交登录，但观察到验证码加载网络错误；不能声称本轮完全没有网络请求。日志结论限于实际保留窗口，未进行真实账号认证或业务同步。

- 前候选有限结果（`20261201-123222`）：最终构建用时 2 分 32 秒，610 项测试及同签名覆盖安装通过，产物为 `cn.edu.gdust.suiren-panel-verified-production-release-20261201-124523-473100.apk`，SHA-256 `90046749f22600878f3ac3a07da14bc984252168eb56bbdcf5dcdf87773156d8`，大小 `6,545,029` bytes。该版横屏连续滚动/回顶交接、竖屏短拉及分段控件纵向不误选、横拖和点按通过，但真实把手 `(540,660)→(540,120)` / 180ms 上拉后仍收起；其后 `(540,105)` 下拉位于面板外，不算把手通过。证据保留在该轮 `suiren-segment-final-20261201-123952-748507`，最终候选的通过结论采用上列新包证据。

- 历史候选构建（2026-12-01，`20261201-113108`，基线 `ce74a77` 加该轮工作区未提交改动）：两处真实 `ScrollState` 回调、正文到顶后的 nested 剩余量交接、每手势代次隔离及隐藏输入停用代码已实现。正文 observer 在松手时同步捕获自身 token 后启动吸附，不依赖 fling 队列配对；取消把手手势禁止触发关闭，phone/tablet 离场均取消 detent。`:app:testProductionDebugUnitTest :app:assembleProductionRelease` 最终轮退出码 0，4 分 14 秒；71 个测试集共 610 项通过，失败/错误/跳过均为 0，其中新增 detent 公开 API 回归为 8 项。APK 大小 `6,545,033` bytes，SHA-256 `d453ef6cbb72b74c0ec32070c372f0071d82ac65f3d6e8178e68d49de9d59786`；正式包 `cn.edu.gdust.suiren`、版本 `20261201-113108` / `20261130` 及 `apksigner verify` v2 签名核验通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与原正式版一致。产物为 `cn.edu.gdust.suiren-panel-recheck-production-release-20261201-115843-657383.apk`，构建日志、JUnit XML、源码摘要归档依据保留在该轮 `build-verification.json`。指定模拟器 `install -r` 成功，首次安装时间保留；设备最终失败待诊断，详见下文。

- 历史专项范围（旧候选 `20261201-113108`）：app JUnit [BlurBottomSheetDetentStateTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/BlurBottomSheetDetentStateTest.kt) 的 8 项公开 API 回归已实际执行并通过，涵盖新 token、旧 token 移动/收尾隔离、cancel/reset 后迟到事件、展开与关闭位移交接、短拉回弹、同 token 单次关闭及展开/收起吸附；这些状态机测试不等同于真实指针仲裁测试。该轮 71 个测试集合计 610 项，原 70 个测试集的 602 项为通用回归，不构成 detent 专项覆盖。`nexio-ui` 的 commonTest 未连接 compilation，该轮专项明确通过 app JUnit 执行，不将未接入的 sourceSet 计入覆盖；上述结果不能证明新增 `SegmentedControl` 修复已通过回归。

- 历史设备最终结果（2026-12-01，旧候选 `20261201-113108`）：`FAIL_PENDING_DIAGNOSIS`。横屏真实正文上滚 448px、标题 y156 固定通过；首次下拉正文回滚且各帧标题仍为 y156，通过，随后仍有 216px 回顶余量。从 y550/555 起的三次下拉中，标题与正文标签均零位移；到顶后剩余下拉交接为 `NOT_COMPLETED`。短拉回弹、正文长拉关闭、真实把手展开/收起/关闭及快速关闭重开均为 `NOT_RUN`；控件点按为 `PARTIAL_NOT_ACCEPTED`。恢复时发现内容对齐由原左对齐变为居中，已恢复原值，原因未确定，不能归因于某次手势或直接断言已定位设备根因。证据为 `suiren-panel-final-check-20261201-115843-657383` 中 `device-20261201-120156-506555/final-result.json`；610 项测试、构建、签名及安装通过不代表设备全部通过。新候选需重新验证真实溢出正文回顶与剩余量交接、分段控件纵向不误选及横向/点击、真实把手、短拉回弹和快速关闭重开；实际构建与设备结果待主线程补记。真实登录课表、其他设备/系统版本及低速临界条件仍需另行验证。未发布 GitHub Release。

- 历史面板修复轮（2026-12-01，旧版 `20261201-005529`，基线 `ce74a77` 加该轮工作区连续转场与面板改动）：`:app:testProductionDebugUnitTest :app:assembleProductionRelease` 最终轮退出码 0，构建用时 4 分 31 秒；70 个测试集共 602 项测试通过，失败/错误/跳过均为 0。正式 APK 为 `cn.edu.gdust.suiren`、`20261201-005529` / `20261130`，大小 `6,528,649` bytes，SHA-256 `28eed23d52c4f973c286372e37e8164e3e823a6ca8535181106c79564254a7ab`；`apksigner verify` 的 v2 签名通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与既有正式版一致。指定模拟器 `install -r` 成功，安装版本已核对，首次安装时间保留，未卸载或清数据。交付产物文件名为 `cn.edu.gdust.suiren-panel-final-production-release-20261201-011224-196036.apk`，构建及摘要依据为该轮 `rebuild2-result.json`、`rebuild2-production.log`、`release-verification.json` 与签名日志，不沿用动画版结果。

- 旧版 `20261201-005529` 的限定设备验收（历史，当时正文无真实溢出）：①正文下拉实时跟手，OCR 标题 y 从 711 移至 830，长拖后关闭；②正文顶部下拉关闭；④短拉回弹并保持面板打开；⑤“完成”关闭、紧凑/标准卡片高度切换及开关点按均通过，卡片高度已恢复 54dp、开关恢复原值。该轮 PID `3620` 不变，崩溃缓冲区新增 0 行，目标日志无 FATAL/ANR，依据为 `final-verification.json` 及相应截图。③真实把手下拉关闭与⑥把手上拉展开由同版补测确认，证据见下一条；旧坐标 `(540,515)` 位于收起面板顶部 y631 以上，不能证明真实把手行为，旧上拉失败推断不再作为缺陷结论。

- 历史真实把手补测（2026-12-01，旧版 `20261201-005529`）：屏幕 1080×2400，像素确认收起面板顶部 y631、把手 y655–665。从 `(540,660)` 上拉到 `(540,120)`，180ms，起止均在屏幕内；面板顶部移至 y76，标题 y711→156 且持续可见，展开通过。展开后把手 y100–110，从 `(540,105)` 下拉到 `(540,1900)`，400ms，面板关闭并回到课表页；排除状态栏后的课表区域 `[0,70,1080,2275]` 与打开前逐像素一致。PID 全程 `1990`，补测日志窗口内新增 crash 为 0，未发现 FATAL/ANR 或本轮进程退出。依据为 `20261201-103750-171399-final-result.json`、同前缀证据清单及日志，以及 `anim-suiren-scroll-20261201-102657-252582-collapsed-baseline.png`、`anim-suiren-scroll-20261201-103134-056118-actual-handle-up-inscreen.png`、`anim-suiren-scroll-20261201-103336-387581-actual-handle-down-close.png`。原始动作 JSON 的标题可见性存在 OCR 去空白匹配误报，最终 JSON 已核验修正，原文件保留。该轮正文无真实溢出，内部双向滚动及展开态正文滚动未验证；本轮源码复核已确认已滚动正文下拉抢占遗漏，旧版控件点按及把手通过不能证明正文滚动仲裁正确。旧版结果不覆盖新候选；低速/临界速度、其他设备/系统版本、登录课表和 Web 投屏未覆盖。UI Automator 在该面板持续 idle 超时，使用截图与 OCR 核验。未验证真实登录、同步、通知授权、完整业务数据迁移或真机兼容；未发布 GitHub Release。

- 连续转场轮（2026-11-30，基线 `ce74a77` 加本次工作区改动）：首轮构建退出码 0、602 项测试通过；该轮 `20261130-130658` 产物只归档，未安装。补齐转场期间系统返回拦截后，最终轮构建退出码 0（3 分 42 秒），70 个测试集共 602 项通过，失败/错误/跳过均为 0。最终 APK 已核验为 `cn.edu.gdust.suiren`、版本 `20261130-133303` / `20261130`，大小 `6,528,645` bytes，SHA-256 `1f3577ee1e9955aee712f7b87b1b9272c298ab2b08d909e7a9719bc6c04752d2`；签名验证通过，证书与既有正式版一致。指定模拟器 `install -r` 成功，PID 从 `2554` 到结束保持不变，崩溃缓冲区新增 0 行，目标日志无 FATAL/ANR。无录屏 gfxinfo 记录 3520 帧、53 个 janky frame（1.51%），P50/P90/P95/P99 为 22/28/32/48ms；原始 GPU P99 为 4950ms 异常值，保留日志，不据此断言绝对流畅。7.98 秒、360×800 录屏按实际时间戳解码 306 帧，黑帧 0、近乎纯色帧 0；此前 479 帧统计含解码器补帧，已更正。像素统计不单独证明缩放、模糊观感或所有快速切换中均无中间页泄露。四 tab、快速跨页、AI 返回、设置/学习通/关于进返及转场连续返回已覆盖；无课程数据，真实课程详情入口未覆盖。真实登录、课程/作业同步和通知授权不在本轮范围。

- 本轮（2026-11-30，基线 `e9d6d5b` 加当前设置调整）：`:app:testProductionDebugUnitTest :app:assembleProductionRelease` 构建成功（4 分 8 秒）；70 个测试集共 602 项测试全部通过（包含 4 项 `SettingsNavigationTest`），失败/错误/跳过均为 0。正式 APK 已核验为 `cn.edu.gdust.suiren`、版本 `20261130-104751` / `20261130`，大小 `6,512,265` bytes，文件 SHA-256 `bfb7cc97f2651295e1d5a2d971c3b0b721a670f968d780b7df55a805205f2057`；`apksigner verify` 通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与指定模拟器旧版一致。覆盖安装 `install -r` 成功，首次安装时间保留，未卸载或清数据。指定 `farm_api36` 上已验证 8 类设置目录、独立学习通的两个入口及进返、关于页版本号和无求 Star 文案；进入关于前后及返回目录后的可见元素与坐标完全一致，滚动位置保持。全程 PID `2596` 不变，崩溃缓冲区新增 0 行，目标日志无 FATAL/ANR；最新退出记录仅为覆盖安装产生的 `PACKAGE UPDATED`。另一工程 `com.haooz.chedule.gdust` 的结果不计入本轮。未运行真实校园登录、学习通作业同步、通知授权或采集，也未验证完整业务数据迁移、真机兼容及动画逐帧流畅性；浏览器操作台初始停止且未验证，设备操作与截图由 SDK adb 完成。

- 历史整合阶段记录（2026-11-29，基线 `3776e4a`）：移植 SoftGlass 安全采样修复，更新 `Themes.kt`、`AppSurfaces.kt`、`Components.kt`、`NexioBottomBar.kt`、`SchedulePanels.kt`，移除根级 `LocalPageBackdrop` 向子树下发，并让内联组件使用纯色 `CanvasBackdrop`。记录当时尚未运行构建、单测或设备验证；当前 `e9d6d5b` 加设置调整的验证结果单列于上文，不以此前 alpha.28 候选结果替代。
- 历史 alpha.27 候选记录：`:app:testProductionDebugUnitTest`、`:app:testPreviewDebugUnitTest` 各 600 项通过；`:app:assembleProductionRelease` 与 `:app:assemblePreviewDebug` 构建成功。
- alpha.26 基线的 339 项独立工程测试与签名 APK 结果是历史记录。alpha.27 独立应用：学习助手 60 项、宿舍电量 80 项测试通过，两个 Debug APK 均构建；Release APK 与签名复核待完成。
- alpha.27 候选 `:app:assembleProductionRelease` 已成功构建签名包：包 `cn.edu.gdust.suiren`、`2.0.0-alpha.27 / 27`、SDK 37/target 35；`apksigner verify` 的 v2 签名通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与本机既有 Release 密钥摘要一致。APK 大小 `6,810,617` bytes，SHA-256 `796a5385cf0f7c46b04fe65f922bfa8a3ac30d3bc81259641772afbe5d0540f6`；ZIP `zipalign -c -P 16 -v 4` 检查通过。APK 尚未发布，未进行签名覆盖安装。
- alpha.26 基线 G08 的三包 Release 核验属于旧版本历史结果；alpha.27 本轮仅构建/核验主应用 Release，两个独立 App 只构建 Debug 并跑单测，未构建其 Release APK 或核对签名。不得将 alpha.26 的证据视为 alpha.27 独立应用发布签名证据。APK ZIP 对齐不证明设备覆盖安装与数据保留；主应用也未在模拟器作签名覆盖安装。
- `previewDebug` 与 `productionRelease` 的合并清单和主应用编译已通过 Gradle 验证。预览使用专属 Application/launcher，已移除联网权限、正式组件与 WorkManager 自动初始化；预览网络隔离与 AI/MCP 页面保护的设备运行验证仍待执行。
- 指定 `farm_api36` 验收（未触碰真机）：冷启动后壁纸文件仍在且 SHA-256 与所选本机图片一致；课表截图确认壁纸可见。设置页清除后 `wallpaper_path` 为空、文件不存在，之后再次冷启动仍不复活，主题纯色底恢复。图片更换及滑杆调节未覆盖。未连接校园认证、门户、教务、学习通、电量或 AI 真实服务。主应用签名 Release APK 未在模拟器覆盖安装，故不构成升级数据保留验收。
- 合成测试不等于服务端风控阈值、人工验证码恢复或设备兼容端到端证据。
- 本地 keystore 与签名属性仅在被忽略的 `signing/` 下使用，不纳入提交。

## 7. 同步维护与记录

每次更新都要核对本清单，并在同一提交或 PR 中同步维护。功能、接口、鉴权、默认值、权限、后台调度、存储或模块边界有变化时，修改相应条目、状态、条件及源码依据。无内容影响时，在维护记录中说明已核对及原因；同一天同批修改可合并记录。不能仅改日期而跳过核对。

下表按批次分别记录 Nexio 小部件适配、壁纸透明度／校园网优先完整连接，以及此前 UI 增量。各条中的“本轮”“本 PR”“当前”等仅指对应日期和批次，既有验证或发布结论不自动延伸至后续差异。

| 日期 | 源码基线/变更范围 | 核对及维护结果 |
| --- | --- | --- |
| 2026-12-12（正式发布日志与卡片外观同步） | `main`；基于正式提交 `164077313e2900b32a40f1056b300577c922a8c2`，tag `20261212-161500` / code `20261217` | 同步 `CHANGELOG.md`、`README.md`、`docs/EXTENDING.md` 与本清单，记录全面 Nexio UI 重构、7 套卡片外观方案与光学微调、`Actions #48951292748` 云端验证结果（双变体各 93 套／968 项、核心库 12 套／120 项，0 失败）、本机 v3 签名与 16 KiB 对齐（991 个载荷文件一致）、`farm_api36` 覆盖升级（1899 ms COLD）及 `20261212-161500` 正式 Release 与六附件下载入口。本次仅更新四份文档，未改动源码，不重新构建或操作设备；保留真机／Launcher 小部件与真实联网业务待验证边界。 |
| 2026-12-10（正式发布日志同步） | `docs/release-changelog-20261210`；基于正式提交 `3be7fa5b83f60e1a5792d53c90a0e43742a6a0c6`，版本 `20261210-164000` / code `20261216` | 新增主应用 CHANGELOG，同步 README、开发指南及本清单的正式发布状态、APK 下载入口和验包记录；核对 F02/F05/F13/F15/F16、G06/G08 与第 6 节，保留历史候选记录及未验证边界。本次仅改四份文档，无业务功能、接口、鉴权、默认值、权限、后台调度、存储或模块边界变化；未重新构建或操作设备。 |
| 2026-12-10（发布整合文档交接） | `chore/release-20261210-164000`；已发布 `ac4ba68d802b6a59319be1ce3f690300f6ace567` 与本地检查点 `d922e1476be0ce12f44ff89dd7f31b811feb3780`，加本次整合中的改动；候选 `20261210-164000` / code `20261216` | 同步 README、开发指南、本清单及界面规范的当前版本、基线、状态和有效范围；更新 F01/F02/F03/F05/F13/F15/F16/F20/F24、G05/G06/G07/G08 及 A05/A08–A11 条件。纳入日志、可选学校维护、session 保护、首页静态底衬、12 份卡片统一与 3 份公告降噪源码／测试；旧 20 个工作树无有效独立增量回迁。移除现行规范中的 AppCard color／glassOpacity、课程及 AI 透明度和首页边框特例，保留局部语义与卡外文字保护；公告过滤只改展示投影。检查点 859／859、core 120 与旧验证按历史保留；本次文档交接未新增构建、测试或设备操作；整合验证结果见文首与第 6 节，云端构建、正式签名包覆盖升级与回下载待发布验包，状态以 Releases 及相应运行记录为准。 |
| 2026-12-07（合入 main 前核对） | `fix/consolidate-ui-20261205`，目标基线 `main` 的 `de167abef8c87d444627f3cf089cab541e975c49` 加本次整合差异 | 核对本清单 F01/F02/F05/F06/F08/F12/F13/F15/F20/F21、README、界面规范及原 UI 计划，后者增加当前候选与早期历史的明确边界。已有两变体各 722 项、冻结 Debug APK 和三条连接设备证据先行复核；审查新增业务认证拒绝保护修复后，重新运行双变体完整回归，各 81 套／724 项零失败／错误／跳过，双 Debug 构建 2m55s 成功，未新增设备操作。新增类、XML 和注册入口纳入审查，空 nul／APK／忽略证据不入库。未新增业务接口、鉴权、权限、持久化格式或后台调度；合并状态以 Git／PR 为准，未发布 Release。 |
| 2026-12-07（连接设备补验／ANR 证据校正） | 沿用 `fix/consolidate-ui-20261205`、HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加现有未提交差异；补验绑定固定 productionDebug SHA-256 `fe845c55bb4c6826e508b525f4a0efe035db2f79440e5983b3f3aeef13d0f51a` | 核对 `connection-verification-20261207/` 的汇总、三组结果／阶段日志／恢复记录及 PID 3940 的系统 ANR 归档，更新 F01 和第 6 节，界面规范同步。断网完整流程正常结束、单教务回退后停留、在线 AUTH_REQUIRED 等待均通过设备补验；三组恢复一致，退出记录窗口未见新增 ANR。已有两变体各 722 项仅复用，未构建／重跑测试／操作设备或修改源码。ANR 主线程快照位于 Runnable 的 Compose 重组链，根因未确认、未声称修复；真实认证成功和视觉边界保留。未提交、推送或发布。 |
| 2026-12-07（首页压缩／待办添加修复） | `fix/consolidate-ui-20261205`，HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加既有差异及本次 TodayScreen／TodoScreen 未提交修改 | 核对并同步 F05/F08/F13、界面规范与第 6 节：去掉课程区大灰底、无卡底课程列表、默认收起日期导航、合并重复下一课信息和紧凑指标；待办整行入口打开编辑器，空值校验、保存定位及离页状态清理。两 Debug 构建和各 81 套／722 项测试通过；固定副本及安装摘要一致。隔离设备实际添加／空值／保存／取消、日期后一天及回今天通过；同数据首门课程约提前 304dp。1.3 倍字号深色节点存在，完整视觉与生产宿主离页矩阵未验证。没有新增 API、权限、持久化格式或后台调度，手动截止时间缺口 G03 保留；未提交、推送或发布。 |
| 2026-12-07（Nexio 小部件适配） | `fix/consolidate-ui-20261205`，HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加既有 UI 和本次小部件未提交差异 | 同步 F12、README 与界面规范：三类 renderer 拆分，共享 20dp 实底外壳和日夜色；课表列表／下一课、电量读数／状态胶囊、待办列表／最近事项及 14 份选择器预览更新。电量缺失读数采用中性色。最终双变体各 81 套、722 项通过，双 Debug 构建成功，26 份相关 XML 解析及差异格式检查通过。隔离预览限定尺寸的实际 Glance 渲染与本地 OCR 抽查见第 6 节；最终 preview 安装摘要一致。桌面固定添加、点击完成、后台刷新、2 倍字号及真机未验证；本地 OCR 不证明完整视觉合格。设备字号与夜间模式已恢复并返回 Launcher。未新增业务接口、权限、生产存储或调度，未提交、推送或发布。 |
| 2026-12-07（壁纸透明度／校园网优先完整连接） | `fix/consolidate-ui-20261205`，HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本次透明度／连接及已有小部件未提交差异 | 同步 F01/F13、网页入口与验证范围：普通卡保留材质请求，区域文字显式保护；校园网优先、公网有界回退，设置重连发起完整三服务，认证等待与身份错配锁定。双变体各 81 套／722 项通过；两包安装版本固定副本及摘要见第 6 节。八组材质参数／节点及十二对像素差异已核对，视觉未确认。完整断网设备流程未捕获阶段且有一次后台 Job ANR，未判为通过；预热单教务认证页可见。网络、字体、旋转及 Launcher 终态已恢复回读。首页图示批注无法可靠识别，未据图重排。未新增网络端点、权限声明、生产持久化键或后台调度；仅 Activity Bundle 保存入口尝试与选择及身份错配状态，不含凭据或 ticket。未提交、推送、发布。 |
| 2026-12-06（语义文字／壁纸／可访问性增量） | `fix/consolidate-ui-20261205`，HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 T1–T6、既有 UI 与本次未提交差异 | 核对 F05/F13/F20、Debug 预览和三份文档：文字色与图形色解耦；HCT 多表面护栏及无解 best effort；主题黑／白遮罩与活跃壁纸静态 alpha 护栏；今日单按钮节点／长文换行；搜索关于前清理导航状态。双变体各 80 套、707 项通过，失败／错误／跳过均为 0，Debug 构建 1m37s 成功；preview 安装摘要一致，限定导航与 1.3 倍字号语义树检查见第 6 节。静态比值和节点不代替实际画面或 TalkBack，旧 701 项等按历史隔离。未新增业务 API、鉴权、权限声明、生产存储键或后台调度；未提交、推送、发布。 |
| 2026-12-06（T1–T6 实施与验收收尾；同日先前计划核查保留于本行） | HEAD `de167abef8c87d444627f3cf089cab541e975c49`，分支 `fix/consolidate-ui-20261205`，加 T1–T6 及既有共享材质／今日页／Debug 预览／AI 底衬未提交差异；分项依据见 [UI_OPTIMIZATION_PLAN.md](UI_OPTIMIZATION_PLAN.md) | 同日先前仅核查计划、尚未实施或运行验证的结论作为历史保留。五组补丁整合后核对 F01/F02/F05/F06/F13/F20/F21、Debug 预览及三份文档：登录头部默认折叠／单跳过／限高，设置专用外部裁切与同步重建，根宿主显式壁纸接线及互斥转场，区域保护／电费脚注归卡／课表几何保留，危险文字按卡底修正至静态目标 4.5:1。双变体 Debug 构建与单测通过，各 79 套、701 项且失败／错误／跳过均为 0；任务执行边界及 APK 摘要见第 6 节，两包安装成功，APK 摘要整体一致性待核实。限定设备动作已验证：设置滚动、搜索清除、关于页返回、今日日期折叠、菜单指针展开／Back 关闭；九项已保存设置及显示参数已恢复读回，最终为竖屏 Launcher。18/18 份源码与冻结快照一致，排除 `.mimosa` 后保持 18 源码＋3 文档共 21 项，无暂存或合并冲突。菜单语义可操作性缺口、两次辅助脚本失败、初始 SystemUI ANR 及此前 SocketException 的归因边界均保留；真实网页二维码、逐帧转场、实际合成可读性及真实电费业务未确认。`LocalMcpServerTest` 辅助函数按 Content-Length 限长读取，不能据此宣称生产故障根因已修复。12 月 4／5 日结果继续按历史隔离。未新增业务 API、鉴权、权限、生产持久化键或后台调度；当前改动未提交、未推送、未发布。 |
| 2026-12-05（当前整合） | `de167ab` 加 `AppSurfaces.kt`、`TodayScreen.kt`、`CZeroPreviewActivity.kt`、`AiChatScreen.kt` 四个源码文件及本清单、`CZERO_UI.md` 的本次未提交差异；分支 `fix/consolidate-ui-20261205` | 核对 F05/F13/F15、G08、Debug 隔离预览和验证范围：保留共享卡片/顶栏圆钮材质与今日页入口整合，补记主题参数 `theme` → `theme_mode` → boolean `dark` → `SYSTEM` 的兼容优先级、今日列表额外 72dp 底部避让与摘要纵向自然换行、AI 移除玻璃正文底衬的壁纸前提。本轮 `testProductionDebugUnitTest`、`testPreviewDebugUnitTest` 各 78 suites、693 tests，failures/errors/skipped 均为 0；`assembleProductionDebug`、`assemblePreviewDebug` 已成功，APK 修改时间分别为 23:13、23:14，均晚于四个源码文件的最后修改时间。页面设备验收仍在进行，交互与视觉尚无通过结论；旧候选日志、APK 摘要、限定设备结果及未确认项保留为历史，不绑定当前整合树。此前 `LocalMcpServerTest` 的一次 `SocketException` 失败及根因未确定的边界保留。本轮未提交、推送或发布 GitHub Release；未新增业务接口、鉴权、权限、生产持久化键或后台调度。 |
| 2026-12-05（旧 UI 候选历史） | `de167ab` 加 `AppSurfaces.kt`、`TodayScreen.kt`、`CZeroPreviewActivity.kt` 的当时未提交差异；分支 `fix/card-surfaces-20261205-150000` | 核对 F05/F13/F15 与 Debug 预览，并同步本清单和 `CZERO_UI.md`：共享卡片显式传入 `radiusPx`/`density`，使用单层底衬与独立背景采样/Canvas 回退，无壁纸也可进入材质路径，None 纯色，取消 vendor Sink；顶栏圆钮玻璃档使用 `ThemeFill`，`containerColor = ds.card` 仅用于 `NONE` 档；两条路径均由按钮内部表面随 `backdropAlpha` 淡出并参与整体按压形变，不外挂灰底。今日待办/电量合用一张卡的两个独立点击列，移除校园概览标题，日期入口移到课程前，右侧单按钮展开公告/服务。预览新增四材质、三主题、none/demo 壁纸（contrast 别名）及 surfaces（cards 别名），内存外观、生产 AppCard 宽/方/高与 28dp 点击卡，保留旋转恢复及新 intent 重载逻辑。状态为源码已实现；已同步本轮最终回归日志 `call_941359825adf41178cf5145d9f07a0e3-stdout.log`：`BUILD SUCCESSFUL in 3m25s`，101 个任务中 42 executed / 25 from cache / 34 up-to-date；双变体各 78 套、693 项，失败/错误/跳过均为 0，两个 test 和双变体 package/assemble 实际执行；Production 编译复用，Preview Kotlin 实际编译。此前 `LocalMcpServerTest` 一次 `SocketException` 失败保留，最新两变体该类各 4 项全过，根因未确定，不宣称已修复。本轮两份 APK 摘要见第 6 节；限定 previewDebug 16 组 surfaces 参数、计数/旋转/新 intent/别名以及 soft 材质下浅色 demo、深色 none 两组今日交互与 UI 树断言通过，32 张矩阵截图已采集，24 对材质像素比较均有差异。截图视觉、圆角/裁切/透明度及文字可读性未确认；公告仅离线回调，Toast 文本/像素未确认。三个源码的 Git 规范化内容与安装/验收快照一致，整树 diff 变化仅两份文档；旋转已恢复读回，预览进程已停止。12 月 4 日测试/构建/导航结果保留为历史；本轮未提交、推送或发布 GitHub Release，未新增业务接口、鉴权、权限、生产持久化键或后台调度。 |
| 2026-12-04（提交前验证状态） | `f878588` 加今日摘要、全天课程标题、关于直达、独立权限页、导航恢复、相关文档与 Debug 预览入口修复 | 核对 F05/F20、G08、A20 与验证范围；两份 `.github` 20261203 历史草稿留在工作区，不纳入本轮提交范围。A20 更正带/不带 `.html` 的列表路径及签名入口优先规则，仅修正文档。首轮与最终源码结果在第 6 节分列；最终预览导航与设置入口修复后，双变体测试和 Debug APK 构建此前已成功，最终 JUnit XML 各 78 套、693 项，失败/错误/跳过均为 0。最后命令 `BUILD SUCCESSFUL in 21s`，双测试与 assemble 均为 `UP-TO-DATE`，属于增量复核，未再次全量执行；两个最终 Debug APK 摘要见第 6.1 节。最终 previewDebug 于 12:43:52—12:49:37+08:00 完成限定设备复验，三条完整必验链均通过（`PASS_REQUIRED_PATHS`）：实际点击关于与权限设置后横竖屏保留并系统返回原目录/分类，以及新 singleTop settings intent 送达现有 top Activity 后重置目录。源 APK/设备 `base.apk` 四份摘要一致，11 树/11 图、17 项审计全部 `true`，原旋转值已恢复读回；旧导航失败已修复并由最终包复验通过。覆盖安装仅限隔离 Debug，正式 Release 兼容性仍未验证；未执行通知授权、系统通知设置往返、提醒送达或业务联网，真实数据和窄屏/大字号未验证。历史 Release、签名及正式包覆盖安装不沿用为本轮结果；未新增业务接口、鉴权、权限声明、持久化键或后台调度，本条仅记录提交前验证状态，未据此发布 GitHub Release。 |
| 2026-12-03 | `05fd076846ba1609a0843c7aaa648ab59863ed54` 加当前 UI/后台/学习通同步等整合中的改动 | 核对并同步 F01/F03/F05/F06/F09/F13/F15/F20/F21、A21 与验证记录。productionDebug/previewDebug 双变体 Kotlin 编译、各 673 项完整单测、previewDebug 与 productionRelease 构建通过。productionRelease `cn.edu.gdust.suiren` / `20261203-010553` / versionCode `20261203`，最终整合 APK 6,741,637 bytes，SHA-256 `1811e4bad875f2862e4ca44946bf8a3b0ac3ede94af47aee527c115b1a5574fb`；v2 签名通过且证书与既有正式版一致，16 KiB ZIP 对齐通过。指定 `emulator-5554` 已安装最终 Debug 和 Release 构建；认证遮罩修复用例随双变体测试通过，模拟器兼容登录表单及钉钉扫码区入口可见且未见根同步弹窗，未生成真实二维码/访问认证服务。其余本地 UI/主题/后台诊断与学习通缓存改动均纳入本 PR 待提交范围；学习通优化另有 worktree 双变体编译及 75 项专项测试通过，合并后完整测试再次运行。诊断设置因无教务登录被门禁阻挡，真实课程/电量数据、壁纸材质与后台任务未测。未推送或发布 GitHub Release。 |
| 2026-12-04（历史） | `c6211ab` 加当时文档修订与指定模拟器离线验收；不作为本轮基线或验证结果 | README 小部件数量更正为课表 5、电量 5、待办 4，共 14 款，并注明 4×1 横条及电量环语义；CZero UI 预览指引补充 `row` 和显式尺寸参数。仅用授权模拟器 `emulator-5554` 进入隔离 preview flavor：保存三类入口及课表/电量/待办真实 Glance 4×1 预览截图；电量显示合成读数 46.8 度、绿色状态环及“正常”，不代表百分比。productionDebug/previewDebug 全量单测强制重跑并各 687 项通过、失败/错误/跳过 0；productionRelease 与 previewDebug 构建成功。正式 APK SHA-256 `febaa674d0c623b4ca8aa821a0fd1bad8685d0062c4f2247800a63385e03dd6c`，v2 签名、既有正式证书及 16 KiB ZIP 对齐复核通过。未执行 Launcher 固定添加确认；未测真实宿舍接口、绑定数据、其他 Launcher/真机；未发布 GitHub Release；本轮仅改文档，不改业务接口、鉴权、权限、存储或后台调度。 |
| 2026-12-03 | `bb1e1b6` 加当前小部件美术改动 | 核对 F12：现有 11 款增至 14 款，增加课表/电量/待办各一款 4×1 provider，声明 72dp 高度、横向缩放、静态 picker 预览及统一刷新；ROW 形态固定黑底，App 内预览按三类入口再选择尺寸。电量环只编码是否低于预警阈值，中心数值为度数，不代表百分比；待办展示类型/截止优先级，课表采用 Nexio 信息层级。双变体 `WidgetPresentationTest` 各 21 项、失败/错误/跳过均为 0；productionDebug/previewDebug Kotlin 编译及 Preview Debug APK 构建通过。Preview flavor 模拟器三类入口已显示；真实 Glance 横条预览确认课表显示节次/课程/地点/倒计时、待办显示总数/最近事项/逾期、宿舍电量显示 46.8 度绿色状态环与正常状态；没有容量数据，因此环不表示百分比。仅在 previewDebug 导出 CZeroPreviewActivity 供离线验收；正式 flavor 不导出。未执行系统 Launcher 实际固定添加（保持系统确认对话未确认），未测绑定后真实接口数据、其它 Android Launcher 或生产 APK 的设备安装。 |
| 2026-12-02 | `d3d50bd` 加本次未提交改动 | 核对并同步 F02/F03/F05/F13/F15/F20/F21：补充日期导航和无底格周课表、独立壁纸采样与卡片回退条件、AI 入口迁移及 220ms 淡出、首次后台引导。记录 `background_guide_completed` 完成标记与调度偏好中的 `scheduled_at` 期限镜像、更早期限替换及 generation 续接。引导能检查系统提供的通知、电池优化和后台限制状态，但厂商自启动不可通用检测；设置页跳转不代表授权，四小时为目标而非准点保证。双变体 Debug 编译和 103 项定向回归、首轮导包失败及设备未运行均见第 6 节；本轮 productionRelease 待构建，旧 `20261202-125930` 不包含这些改动。未新增业务网络接口或认证方式；新增本地偏好/调度状态，设备视觉、权限往返和 WorkManager 实际运行未验证。 |
| 2026-12-02 | `d3d50bd` 加本次 UI 美术优化工作区改动（Debug 构建/单测于 12-01 22:57 UTC+8 完成，截图检查于 12-02 完成） | 核对 F13 及界面规范：补充语义色、字号与卡外缩进、共用组件、页面视觉、底栏选中色和按钮状态的实现说明；productionDebug 与 previewDebug 各 610 项单测通过（各 71 个测试集，失败/错误/跳过均为 0），双变体 Debug 构建成功，本轮未执行 Release 构建。23 个离线预览场景已采集深浅色截图共 46 张并完成逐图检查与 10 张分组对照拼图。widgets 仅覆盖首屏 3 款课表预览正文；白字主按钮和危险操作按钮对比度测试已通过，壁纸可读性及日期选择弹窗交互仍未覆盖。12-02 按钮底色修正后的截图未重拍（模拟器设备当前不可用），旧截图不作为新配色的设备观感验收证据。同日收尾核对 F06/F15：补齐电量三张读数卡的剩余宽度自动缩字；AI 的 72dp 留白和导航栏 padding 已在工作区实现，仅核实未重复修改。此次双变体 Kotlin 编译及 4 组定向单测通过（62 项，失败/错误/跳过均为 0），不沿用前轮全量结果作为本次布局验收；设备离线，未安装或截图。随后单独构建 `20261202-124122-mcp-debug` 的 productionDebug 验证包，包信息、v2 签名、ZIP 对齐及交付副本摘要核验通过；仅在构建时覆盖版本名，仓库版本配置不变，未重复跑单测，未作设备验收。用户随后明确要求 Release，追加 productionRelease `20261202-125930` 的构建及正式包名/版本、非 Debug 标记、既有正式证书一致性、v2 签名、ZIP 对齐与交付摘要核验，全部通过；此前“未执行 Release”仅指前序 Debug 阶段，当前 Release 仍未安装或作设备验收，详见第 6 节。无业务接口、鉴权、权限、持久化格式或后台调度变化；验证范围与发布边界见第 6 节。 |
| 2026-12-01 | 验证时为 `ce74a77` 加本次连续转场、面板及分段控件工作区改动，随本次 PR 提交 | 候选更新为 `20261201-125755` / versionCode `20261130`。同步正文滚动优先、代次隔离、隐藏取消、分段控件方向仲裁及移动节点坐标反馈修复；610 项测试（含 8 项 detent 专项）、Release 构建、签名核验、覆盖安装及限定设备回归通过，结果为 `PASS_WITH_LIMITS`。真实把手展开/关闭、正文短拉/长拖、横屏真实溢出回滚与回顶交接、分段点按/横拖/纵向让行均已记录；控件与旋转恢复，目标应用日志无新增 crash/FATAL/ANR。快速重开、低速临界、其他设备/系统版本、认证课表和课程详情滚动未覆盖。交付证据与限制见第 6 节；未发布 GitHub Release，未改业务接口、鉴权、权限或持久化格式。 |
| 2026-11-30 | `ce74a77` 加本次连续转场工作区改动 | 新增 F21：根导航与主 tab 使用按需快照缩放、位移、淡入和模糊；保留已访问 tab 及仍在导航链上的设置页状态。隐藏页生命周期降级并门控返回、焦点、订阅与根弹层，补齐转场期间宿主返回拦截。未改业务接口、鉴权、权限或持久化格式；候选版本 `20261130-133303`。最终轮 602 项测试与 Release 构建通过，同签名覆盖安装及限定导航验收完成；306 个原始录屏帧未检出黑帧，真实性能限制、课程详情未覆盖项及证据口径见第 6 节。 |
| 2026-11-30 | `e9d6d5b` 加本次设置入口整合中的改动 | 仅根 `:app`（正式包 `cn.edu.gdust.suiren`）新增学习通独立分类，课程与作业、通知待办唯一归属；删除求 Star 卡片并弱化项目主页文案。保留既有 UI、转场、回调与服务状态卡条件；候选版本改为 `20261130-104751 / 20261130`。同步核对 F01/F09/F10，新增 F20 并更新 G08；无新增接口、鉴权、权限、存储或后台调度。测试、正式构建及模拟器覆盖验收状态见第 6 节。 |
| 2026-11-26 | `3a7f60e`；本次清单及维护规则提交 | 将原开发分支盘点对齐主干；补记 NexioUI、独立服务状态和生日资料读取；更正换绑历史清理与学习通列表路径；保留提醒缺口及验证边界；新增每次更新同步维护规则、README 入口和 PR 检查项，未改业务行为 |
| 2026-11-28 | alpha.26 基线 `81523b6` 与 alpha.27 本次整合 | 将文档基线与发布候选校正为 `81523b6` / `alpha.27`，明确独立应用历史测试记录属于 alpha.26；新增 F13 壁纸功能与本机保存/Auto Backup 排除边界。修复壁纸主线程复制、图片校验后 AtomicFile 替换，以及并发选择/清除的互斥与请求代数、加载取消传播。补入遗漏的公告总结目录路由。最终主应用两 Debug 变体各 600 项单测通过，production Release 与 preview Debug 构建成功；主 Release 版本 `2.0.0-alpha.27 / 27`，v2 签名摘要匹配既有本机发布密钥，ZIP 16 KiB 对齐检查通过。指定 farm_api36 验收确认冷启动加载壁纸、课表显示、清除与冷启动不复活；图片更换和滑杆尚未覆盖。独立应用 Debug 测试/构建通过，其 Release 未构建。主 Release APK 尚未发布或在模拟器覆盖安装，保留上述边界；未把 alpha.26 的版本/证据计为 alpha.27 新结果。 |
| 2026-11-28 | `feat/nexio-ui-v28-rewrite`（基于 `831b60b`；本次 PR 整合中的改动） | 主应用升级至 `2.0.0-alpha.28 / 28`，将壳层、主题、底栏、折叠渐进模糊顶栏、弹窗/底部抽屉、5 个主页面及全量二级页面/独立 WebView 页彻底迁至纯 `:nexio-ui` + SoftGlass 体系；新增「外观与数据 → 玻璃材质效果」4 档实时切换（沿用 `Store.uiStyle`），删除 `app` 内 vendored `top.yukonga.miuix` 与 `com.kyant.backdrop` 源码及旧 Maven 依赖并更新 `NOTICE.md`。未改动业务接口与数据链路。`testProductionDebugUnitTest` / `testPreviewDebugUnitTest` 各 600/600 通过，Debug / Preview / Release APK 均构建成功（Release APK 6,512,261 bytes）；设备 UI 验收与发布签名安装待执行。 |
| 2026-11-29 | `3776e4a`；本次 PR 整合中的 SoftGlass 安全采样修复 | 以公开 `main` 当前整合提交为基线，保留 Nexio 跨端与 legacy 子工程；内联玻璃组件改用纯色 `CanvasBackdrop`，页面子树不再继承根 `LayerBackdrop`，避免 RenderNode 递归。功能清单已核对，未新增接口、鉴权或存储；本次修复尚未执行构建、单测或设备验证。 |
