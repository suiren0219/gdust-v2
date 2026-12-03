# 广科课程表：功能、待完善项与接口清单

候选构建的测试、签名与运行验证状态见第 6 节；本轮本地构建与限定模拟器验证已完成，工作区改动尚未合并到 `main`，也未创建 GitHub Release。

维护记录（2026-12-03，本轮未提交修复）：源码基线为分支 `feat/settings-20261130-113000` 的 `HEAD 05fd076846ba1609a0843c7aaa648ab59863ed54`；据当前工作区相关源码核对 F03/F05/F06/F13/F15/F20/F21。仓库版本配置仍为 `20261203-010553`（versionCode `20261203`），既有同标识 GitHub Release 不含本轮工作区修复；本轮新构建是本地验证产物，未据此创建或更新 Release。本轮改动含主题三态与 Monet 偏好、今日助手压缩及仅已结束课程默认折叠、A23 周用电数据整理、AI 透明宿主与独立壁纸采样、兄弟层转场快照，以及 WorkManager 只读诊断和显式补排资格。新增本地偏好键 `theme_mode`，Monet 偏好 `monet_enabled` 默认 `false`，材质继续使用 `ui_style`；generation tag 是本机任务标识，非凭据。A23 端点、鉴权与请求参数未改；日期整理可处理完整日期/缺年份月日标签，但当前 API 解析器仍取 `weekday`，没有读取独立日期字段。双变体编译、测试、Release 签名及限定模拟器结果见第 6 节；无账号真实课程/宿舍数据、无壁纸材质差异、实际后台执行、四档壁纸视觉及性能仍未覆盖。未据此声称后台常驻保证或 WorkManager 竞态已证实。

## 1. 核查范围与状态口径

| 项目 | 本次依据 |
| --- | --- |
| 仓库 | 唯一主仓 `suiren0219/gdust-v2`；本轮核对根 `:app` 中 F03/F05/F06/F13/F15/F20/F21 对应源码与功能接口清单，并运行双变体测试、productionRelease 及指定模拟器无账号验收；完整范围见第 6 节 |
| 已提交基线 | 分支 `feat/settings-20261130-113000`，`HEAD 05fd076846ba1609a0843c7aaa648ab59863ed54`；以下功能依据当前工作区源码核对，工作区修改未提交；不把其他分支能力计入该基线 |
| 当前分支 | `feat/settings-20261130-113000`；双变体 Debug、定向测试、productionRelease 及指定模拟器限定验收结果见第 6 节 |
| 版本候选 | 既有 Release `20261203-010553` 不含本轮未提交修复；本轮由当前仓库版本配置构建本地 productionRelease，包名 `cn.edu.gdust.suiren`、versionCode `20261203`、版本名 `20261203-010553`；R8/Release lint、v2 签名、证书一致性及 16 KiB ZIP 对齐均已核验；已覆盖安装至指定模拟器并启动，未推送或发布 GitHub Release |
| 构建配置 | 最低 API 33、目标 API 35、SDK 37；JDK 21、Gradle 9.7.1 |
| 模块边界 | 根工程含 `:app`、`:nexio-ui`、`:chaoxing-core`；`:app` 已彻底移除 vendored `top.yukonga.miuix` / `com.kyant.backdrop` 及旧 Miuix / capsule / shapes 依赖；`nexio/` 保留 Nexio 最新跨端独立子工程，`legacy/kedian/` 保留旧合体 App/CLI 形态；两者尚未统一数据，不能据此宣称所有功能已迁入主 App；独立学习与电量应用由 `independent-apps/` 分别构建 |
| 验证方法 | 使用 Gradle 9.7.1 离线执行 `:app:compileProductionDebugKotlin :app:compilePreviewDebugKotlin :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assemblePreviewDebug :app:assembleProductionRelease`；Release 另以 `aapt`、`apksigner verify --verbose --print-certs`、`zipalign -c -P 16` 及 SHA-256 校验；仅使用指定 Android 模拟器 `emulator-5554` 覆盖安装并做无账号页面检查。具体通过项及未覆盖真实数据见第 6 节 |

### 已提交内容与工程映射

| 来源/范围 | 主仓对应位置 | 覆盖结论与限制 |
| --- | --- | --- |
| 广科主线与快照：`81523b6`、`831b60b`、`01ab860`、`92f2380`、`3e60e09` | 根 Android、`chaoxing-core/`、`power-core/`、`independent-apps/` | 已由 `4049f02` 的祖先包含；旧分支的未提交脏树没有整仓回灌。祖先包含不单独证明每个冲突解决都保留全部行为 |
| 旧私有 Nexio 广科实现 `68a638da6dc69f06be3782c0835b116a69a87832` | 登录/课表：`app/.../data/`；电量：主 App 与 `power-core/`、独立电量应用；公告/AI/待办：主 App 页面与数据层 | 依据已提交树作功能对应，未以旧仓提交的祖先关系证明完整迁移；KMP 数据库、WebDAV、排班、平台宿主与旧 UI 不等同于根 App 的实现 |
| 旧独立 Android 实现 `c5e2a226b4e8bda3bf7dccd2fbe4da34d56049d2` | 主 App CAS/门户、电量、课表和公告链路 | 存在对应实现；未复制旧 APK、构建产物或本机配置，不能将旧仓计划项计为已迁入功能 |
| Nexio 跨端工程 | `nexio/`（来源及固定版本由子工程保留记录） | 保留 Nexio 最新跨端独立子工程；与根 `:nexio-ui` 控件库是不同工程。跨端能力不自动成为根 Android 功能 |
| 旧合体 App/CLI | `legacy/kedian/`（来源记录随子工程保留） | 保留旧形态，尚未与主 App/Nexio 统一数据与执行入口 |

状态口径：**已实现**表示有实现与可达调用；**部分实现**表示存在明确功能缺口；**待验证**表示仍需运行时/真实服务证据；**建议计划**不代表用户承诺的排期。源码实现、测试通过、设备验证和 APK 发布分别陈述。

源码链接指向当前候选树的相应文件。历史维护记录见第 7 节。

## 2. 已实现与部分实现功能

| 编号 | 功能 | 状态 | 当前实现与入口 | 边界与条件 | 代码依据 |
| --- | --- | --- | --- | --- | --- |
| F01 | 学校登录与服务状态 | 已实现；登录页同步失败弹窗门控双变体回归通过，扫码页真二维码载荷未请求 | 统一网页登录、兼容账号验证码、钉钉扫码、免登录预览；门户、教务、学习通分别显示连接状态，支持逐项验证和补连。根层同步错误/加载弹层在未登录页隐藏，启动学校服务认证前清除旧同步错误状态，避免压暗登录和二维码区域 | 预览或本机缓存不代表认证成功；设置状态卡仅在“账号与服务”或非空相关搜索中显示；无搜索的目录及其他分类不显示；未操作二维码生成或输入凭据，真实认证流程未运行。门控按全局 `loggedIn` 状态处理；单独 Activity 中的网页认证/二维码内容不变 | [LoginScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/LoginScreen.kt)；[SchoolLoginActivity.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SchoolLoginActivity.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[SchoolServiceNavigationTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/SchoolServiceNavigationTest.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt) |
| F02 | 整学期课表与校历 | 已实现 | 主导航课表；整学期导入、切周/选周、回本周、切学期、课程详情，保留实际周次、单双周和调课信息；设置 → 课表切换可选择学校课表或独立课表；独立课表支持本地新建（名称/备注）、编辑、选择、确认删除，支持复用个人云导入/分享预览 | 学校同步课表始终独立保存且只允许选择；不可改名、编辑、删除或作为普通独立课表分享；个人云导入与空白本地课表分辨来源；空白本地课表不能导入或分享至个人云；本地删除不会远程删除云端数据；门户快照与正方整学期课表分开处理 | [ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)；[SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt)；[ScheduleLibraryScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ScheduleLibraryScreen.kt)；[ScheduleLibrary.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleLibrary.kt)；[ScheduleShareCodec.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleShareCodec.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F03 | 本机课表自动同步 | 代码已实现；后台状态 UI 受认证门禁阻挡，未作任务执行端到端验证 | 设置开启后，以四小时为目标周期维护学校会话并同步；有绑定且非 `MANUAL` 的电量链共享唤醒，否则由符合资格的独立课表 Worker 续接。设置提供按当前 generation tag 匹配 WorkManager 记录的只读诊断，以及显式“重新检查并补排”入口，详见 F20 | 成功同步目标四小时，普通失败退避十五分钟；`scheduled_at` 是本机计划镜像，更早期限可用 `REPLACE` 更新，当前 Worker 续接保留 generation。课表资格 gates 为自动同步开启、无退出登录待清理、未标记认证需重登、有学校账号及可用学校会话；电量补排仍要求有效绑定且非手动预设，不绕过既有期限、网络约束或认证条件。状态读取不联网、不排任务；镜像或匹配状态不证明已执行、准点或常驻，generation tag 非凭据；WorkManager race 尚未证实。明确认证失效暂停自动教务同步并提示重登，保留本地课表 | [ScheduleSyncWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ScheduleSyncWorker.kt)；[PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt)；[BackgroundSchedulePolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/work/BackgroundSchedulePolicy.kt)；[ScheduleSyncPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleSyncPolicy.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F04 | 成绩与生日资料读取 | 已实现 | 成绩页按学年学期查询成绩、学分、绩点及课程详情；支持从教务个人资料读取生日月日并用于生日展示 | 需要有效教务会话；生日资料只读，不提交修改；真实数据未在本轮验证 | [GradesScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/GradesScreen.kt)；[TeachingBirthdayApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingBirthdayApi.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt) |
| F05 | 今日概览 | 实现及纯逻辑双变体回归通过；有真实课程数据的视觉/折叠尚未验收 | 今日课程、当前/下一课、时间线、待办/逾期数量与公告未读；今日助手压缩为状态/剩余时间及单行课程名，优先提示进行中课程，其次为未开始课程；未知时间不充当下一课。仅明确 `Ended` 的课程进入默认收起的“已结束课程”组，未开始、进行中及时间未知课程始终显示；全部明确结束时只显示小状态文字。服务紧凑行只为明确以“已连接”结尾的状态使用语义绿 `ds.success`，宿舍电量“已绑定”同色；未绑定、待验证、连接中保持中性。保留前后日期、一次横滑一天、轻微横移淡入淡出及教师显示沿用 `showTeacherOnCard` | 已结束组展开状态新增本机偏好键 `today_ended_courses_expanded_{学年}_{学期}_{学期起始日}_{日期epochDay}`，默认 `false`；不复用或迁移旧整组折叠偏好。日期周次采用学期起始日或缓存周次锚点，状态比较完整日期和有效课程时间；未知时间和空列表不能推断全部结束。“已绑定”只表示本机绑定存在，不证明接口连接成功。窄屏、大字号、系统减少动画及真实课程交互验证进行中 | [TodayScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayScreen.kt)；[DateNavigation.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/DateNavigation.kt)；[DateSwipe.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/DateSwipe.kt)；教师设置见 [ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt) 与 [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F06 | 宿舍电量查询与历史 | 周图实现及纯逻辑双变体回归通过；真实接口数据/已绑定设备视觉未验证 | 绑定房间、查看当前电量、今日用电、可用天数估算及历史；保留读数、更新时间、采样间隔和最近 30 天留存说明；周用电图仅整理并展示学校 `weekUse` 有效记录，不以余额变化或本机采样推导用电 | 日期标签齐全且可定位时，取最新有效返回日起的七日窗口并按日期排序；缺年份月日仅借查询日定位、不改原标签。裸星期不能推断具体日期，保留有效返回顺序，最多显示末尾七条。无效/负数、无效日期和晚于查询日的数据丢弃；同一日期/星期去重并保留最后一条有效值；缺失日不补零。当前 A23 JSON 解析仍只从 `weekuselist[].weekday` 提取标签，没有读取单独的日期字段，因此完整日期/月日整理只在上游实际把这些值放入 `weekday` 字段时适用。无符合条件记录时不显示图表。余额差与本机采样历史语义不变，按宿舍分别保留历史仍未实现（G04） | [PowerScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PowerScreen.kt)；[PowerWeekUsage.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PowerWeekUsage.kt)；[GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F07 | 电量后台采集与预警 | 已实现 | 后台查询、缓存复用、低电量及异常掉电预警；同类预警冷却 12 小时 | 依赖绑定、配置和系统调度；查询预设缺省回退为 `BALANCED`，实际调度仍受绑定等条件约束 | [PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt)；[PowerQueryPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PowerQueryPolicy.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F08 | 手动待办管理 | 部分实现 | 新增文本、自动分类、完成/恢复、删除和清理；考试优先，按课程及截止时间整理 | 手动添加入口未传截止时间，见 G03 | [TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt)；[TodoModel.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TodoModel.kt) |
| F09 | 学习通课程、进度及作业同步 | 已实现；真实服务端恢复待验证 | 设置 → 学习通 → 课程与作业，复用已有学习通入口及课程/作业回调；同一账号版本、学习通版本及身份下的并发同步合并为一次进行中的读取；未交作业详情页绝对截止结果在进程内短期缓存，标题或列表剩余时间变化超出对应显示精度时重新读取；请求闸门识别 9010/验证码和 HTTP 429；暂停后阻止排队请求并保留旧结果，用户在官方网页人工验证后重试原受阻业务 | 仅缓存解析出的截止时间和用于校验的标题/列表剩余时间，不持久化详情 URL、签名、Cookie 或原始页面；缓存绑定账号/学习通版本、身份、课程与作业标识，登录态/身份失效时清空；已完成或无详情链接的作业清除缓存且不请求详情；状态结果提交时复核会话版本、实时身份和探测代次；同账号取消或迟到响应保留暂停及原目标；身份变更（含同 UID 重绑）隔离旧 owner/epoch 的响应、恢复与写入，但保留 429 冷却截止时间；验证码暂停不随时间自动清除，恢复须同时满足冷却条件、当前身份校验及原业务成功解析；Cookie 写入失败不算成功；真实恢复见 G07 | [ChxRequestGate.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxRequestGate.kt)；[ChxRequestControl.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxRequestControl.kt)；[ChxWorkSync.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxWorkSync.kt)；[ChxWebActivity.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ChxWebActivity.kt) |
| F10 | 学习通通知转待办 | 已实现 | 设置 → 学习通 → 学习通通知待办；通知监听、符合条件的消息提取及去重，配有说明和开关页 | 需要通知使用权和应用内开关，不获取全部历史通知 | [ChxNotificationScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ChxNotificationScreen.kt)；[ChxNotificationListener.kt](../app/src/main/java/com/menglimi/gdust/v2/service/ChxNotificationListener.kt) |
| F11 | 课程/待办提醒与勿扰 | 部分实现 | 课前、课中、次日课程、待办到期提醒，上课勿扰及超级岛设置 | 需要对应权限；超级岛兼容性未实测；待办目标绑定和统一落库重排见 G01/G02 | [ReminderScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ReminderScreen.kt)；[LessonReminderAlarms.kt](../app/src/main/java/com/menglimi/gdust/v2/work/LessonReminderAlarms.kt)；[ClassQuietMode.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ClassQuietMode.kt) |
| F12 | 桌面小部件 | 已实现 | 14 款：课表 5、电量 5、待办 4；App 预览按课表/电量/待办分层选择；支持添加、跳转业务页与待办一键完成；新增黑底 4×1 横条 | 课表/电量各含 4×2、2×2、1×2、1×4、4×1；待办含 4×2、2×2、1×2、4×1；电量横条环仅用红/绿表示余额是否低于预警阈值，中心仍显示真实度数，不代表百分比。数据全部来自本机缓存 | [WidgetPinner.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetPinner.kt)；[GdustWidgets.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/GdustWidgets.kt)；[WidgetPresentation.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetPresentation.kt)；[WidgetActions.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetActions.kt)；[WidgetRefresh.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetRefresh.kt) |
| F13 | 外观与桌面快捷方式 | 代码已实现；双变体测试及 Release 签名通过，模拟器仅启动/运行检查通过、设置直达与外观交互未完成 | 纯 NexioUI + SoftGlass 壳层（根 `Scaffold`、`CollapsibleTopAppBar` + `ProgressiveBlurTopBar`、可拖拽液态玻璃 `BottomBar`、`OverlayDialog` / `BlurBottomSheet`、`SegmentedControl`、弹簧越界回弹），四档材质（柔光玻璃 / 液态玻璃 / 清透磨砂 / 纯色无材质）；主题新增 `SYSTEM` / `LIGHT` / `DARK` 选择及独立 Monet 开关，系统 seed 在 Monet 开启时用于动态配色。保留课表显示参数、桌面快捷方式名称/图片及本地自定义壁纸（模糊/压暗）。壁纸卡片使用不含卡片本身的独立兄弟采样层；仅当壁纸有效、材质不是纯色、玻璃效果与模糊有效且平台支持 RenderEffect 时才应用壁纸采样/模糊和主题半透明底衬，否则退回主题实色；无壁纸仍使用正常主题背景。顶栏保留向下淡出材质，不再叠加整块高不透明度壁纸底色 | 本机外观偏好新增键 `theme_mode`（字符串 `SYSTEM` / `LIGHT` / `DARK`，缺省 `SYSTEM`）和 `monet_enabled`（布尔，缺省 `false`）；四档材质对壁纸的具体行为采用 [AppMaterialStyle](../app/src/main/java/com/menglimi/gdust/v2/ui/UiStyle.kt)；无壁纸时均按常态降级为主题实色。Monet 关闭时主题 seed 不参与颜色生成，系统强调色不可用时取色回退固定 seed。快捷方式不改变安装包图标；壁纸仍保存在应用私有目录并排除云备份/设备迁移。指定模拟器已进入正式包登录页与无壁纸 AI 页面；AI 卡面文字可读，背景为主题实色；未设置壁纸，故未验证壁纸采样、磨砂强度、壁纸可读性及四材质视觉差异。外观设置交互尚未设备验证，四档设置展示不等于实际壁纸效果验收。界面规范见 [CZERO_UI.md](CZERO_UI.md)：`LocalDs` 含卡内次级底面 `inset`，深色 `breakBar` 与卡面区分；`AppUiTokens` 定义字号层级与卡外文字缩进；共用页面组件提供标题、说明、脚注及图标底板；底栏选中页签使用强调色，AI 学习助手入口归入待办 | [Themes.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Themes.kt)；[Design.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Design.kt)；[AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)；[Components.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/Components.kt)；[NexioBottomBar.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/nexio/NexioBottomBar.kt)；[BottomBar.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/bottombar/BottomBar.kt)；[ButtonDefaults.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/button/ButtonDefaults.kt)；[UiStyle.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/UiStyle.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt)；[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt) |
| F14 | JSON 备份与恢复 | 已实现 | 设置中导入/导出课表、校历、待办、电量采样、部分偏好及宿舍绑定 | 非全量偏好备份；不含学校登录凭证或 AI 配置，分享前需检查个人数据 | [AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| F15 | AI 学习助手与对话历史 | 代码已实现；production/preview Debug 测试通过，模拟器 AI 页启动与文字可读检查通过，历史回读未验证 | 待办页提供当前 AI 对话及历史入口；主 tab 转场宿主与 AI 页面保持透明，卡片只从独立壁纸兄弟层采样，不回读包含玻璃控件的主 tab 宿主；有壁纸时按 `NexioMaterial` 档位应用效果，正文卡底衬 alpha 至少为 `0.84`，无壁纸、纯色档或采样条件不满足时回退主题实色。保留键盘收起时 72dp 底部避让和系统导航栏 padding。旧会话按时间排序并只读回看；确认新建后才原子归档并清空当前会话，失败保留原内容；账号隔离加密本机存储，退出账号时清理；历史消息不加入 AI 请求 | 用户自配兼容接口；当前消息及显式选择的上下文仍会发往该接口，A24/A25 不变；preview 禁止联网。历史最多 50 会话/512 KiB，损坏历史拒绝覆盖。指定模拟器正式包及隔离 preview 均进入 AI 页面；截图显示无壁纸主题底色和可读卡片文字，未设置壁纸故不能验证材质差异或壁纸对比度；未触发 AI 请求、未登录/绑定，历史回读和快速切换转场未覆盖 | [AiChatScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatScreen.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)；[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)；[AiChatHistory.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatHistory.kt)；[AiChatHistoryTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/screens/AiChatHistoryTest.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt) |
| F16 | 公告与 AI 总结 | 已实现 | 门户、教务处、官网切源与刷新，本机已读、浏览器原文及 AI 总结 | 总结需用户配置 AI；不同公告来源的认证条件见 A08–A10；标已读不证明浏览器加载成功 | [NoticeScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/NoticeScreen.kt)；[GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| F17 | 本机/云端 MCP 与课表分享 | 已实现；本轮课表边界测试通过 | 用户显式启停本机只读 MCP；个人云仅对选中的非空独立课表提供预览上传，下载需预览确认后新建本地独立课表；管理页允许新建、备注、切换、编辑与确认本地删除 | 本机服务绑定 loopback；云端功能需单独配置；学校课表不能作为普通独立课表分享或删除，空白本地课表不允许上传；本地删除不调用远端删除；preview 路由与服务 helper 仍需候选隔离核验 | [LocalMcpService.kt](../app/src/main/java/com/menglimi/gdust/v2/service/LocalMcpService.kt)；[CloudMcpRepository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CloudMcpRepository.kt)；[McpScreens.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/McpScreens.kt)；[ScheduleLibraryScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/ScheduleLibraryScreen.kt)；[ScheduleLibraryTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ScheduleLibraryTest.kt) |
| F18 | 独立宿舍电量更新提示节奏 | 已实现 | 手动/均衡/低电量/自定间隔只标记缓存新鲜度；开机单次查询为独立默认关闭开关 | 提示本身不联网；开机任务为一次性任务 | [PowerQueryPolicy.kt](../power-core/src/main/kotlin/com/menglimi/power/PowerQueryPolicy.kt)；[PowerSettingsScreen.kt](../independent-apps/power-app/src/main/java/com/menglimi/dormpower/ui/PowerSettingsScreen.kt) |
| F19 | 独立宿舍电量查询、历史与预警 | 已实现 | 绑定已有房间、读取余额/趋势/历史、本机账本、低电量及掉电预警 | 余额上升可能是充值；估算仅依据本机样本；换绑时清旧数据，不支持按多宿舍分别保留 | [PowerScreen.kt](../independent-apps/power-app/src/main/java/com/menglimi/dormpower/ui/PowerScreen.kt)；[PowerLedger.kt](../independent-apps/power-app/src/main/java/com/menglimi/dormpower/power/PowerLedger.kt) |
| F20 | 设置目录、关于与后台引导入口 | 后台诊断代码及分类入口已构建；因当前登录门禁拦截设置路由，诊断详情/补排未设备验收 | 保留账号与服务、学习通、课表与同步、提醒、宿舍电量、外观与数据、AI 与 MCP、关于八类设置，以及首次同意说明后可稍后完成的后台运行引导；持久化完成标记 `background_guide_completed`，打开设置或系统页面不等于授权。课表/同步设置新增只读本机任务诊断，展示 generation 匹配后的电量任务、独立课表任务状态和计划/同步时间；仅用户显式点击“重新检查并补排”后，在现有资格允许且当前任务缺失/不活跃时尝试修复 | `automaticMaintenanceStatus()` 在 IO 上只读本机调度镜像与 WorkManager Flow，不 enqueue、不访问学校服务；以真实 WorkManager tag 中的 generation 匹配当前镜像并忽略过期 work。课表补排需自动同步开启、无待清理登出及认证需重登标记、具备学校账号和会话；电量链需有效房间绑定且预设非 `MANUAL`，并沿用原期限及网络条件。运行时通知权限和应用通知开关、电池优化与后台限制依系统 API 判断；厂商自启动无可靠通用检测，仍提示手动确认。状态快照不证明任务已执行，不保证精确唤醒或进程常驻；WorkManager race 未证实。generation tag 是本机任务诊断标识，非凭据；未新增权限、业务网络端点或认证流程。本轮未连学校账号、未触发补排；正式包启动后“课表与同步”被教务认证对话拦截，未在设备中验证诊断详情 | [SettingsNavigation.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsNavigation.kt)；[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt)；[SettingSubPages.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingSubPages.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[ScheduleSyncPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ScheduleSyncPolicy.kt)；[ScheduleSyncWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/ScheduleSyncWorker.kt)；[PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt)；[BackgroundAccessScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/BackgroundAccessScreen.kt)；[BackgroundAccessSettings.kt](../app/src/main/java/com/menglimi/gdust/v2/system/BackgroundAccessSettings.kt)；[BackgroundAccessPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/system/BackgroundAccessPolicy.kt) |
| F21 | 连续页面转场与页面状态保留 | 代码已实现；Release 已构建，AI 页面可启动，快照转场与快速连切观感未专项验证 | 根导航及今日、课表、电量、待办和 AI 主 tab 使用 `ContinuousPageHost`，保留已访问页面组合状态；宿主和主 tab 背景透明以显示根壁纸层。仅切页时按需录制旧页快照，新页保持完整尺寸/不透明度；约 220ms 淡出旧快照，不再添加退出缩放、位移或模糊。退出快照作为页面录制容器之外的兄弟绘制层，快速连切时不会再次录入旧快照 | 平时直接绘制；无可用快照、采集超时或失败则直接显示目标。隐藏页不测量/放置，生命周期降至 `CREATED`，由 `LocalPageActive` 门控订阅、焦点、输入和根弹层；转场期间宿主消费系统返回。快照不是壁纸玻璃采样源；AI 卡片从独立壁纸兄弟层采样见 F15。课程详情仍为原有底部抽屉，不是共享元素过场。模拟器已可启动正式包并进入 AI 对话；未逐帧检查切页淡出、快速连切残影、帧耗时或黑帧，真实课程详情未覆盖，不声称所有设备绝对流畅 | [ContinuousPageHost.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageHost.kt)；[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt)；[ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)；[AiChatScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatScreen.kt)；[TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt) |
| F22 | 课表显示设置面板滚动与下拉关闭 | 已实现；610 项测试及限定设备回归通过（`PASS_WITH_LIMITS`） | 课程详情与显示设置各复用真实 `ScrollState`，通过 `contentCanScrollBackward` 保证已滚动正文下拉优先回顶；到顶剩余量由 nested 接管，收起态空下拉由 `Initial` 接管。每手势创建独立代次，移动和异步收尾显式携带 token，隐藏与离场取消输入及动画；正文 observer 松手时捕获自身 token，取消把手禁止关闭。把手及 observer 累积同事件 `position - previousPosition` 计算位移/速度，phone `Initial` 累积位移，首次 slop 仅扣一次。`SegmentedControl` 方向未决不消费移动并检查 `Final` pass，纵向让行且撤销预览，保留横拖与点击；保留面板可视高度修正 | 候选 `20261201-125755` 已实测通过真实把手上拉展开/下拉关闭、正文短拉回弹与长拖关闭、分段点按及横拖、纵向不误选、横屏真实溢出正文连续回滚及回顶交接，控件和旋转已恢复。快速关闭重开未获验证，低速临界、多指、取消注入、其他设备及登录课表/课程详情滚动未覆盖。610 项含 8 项 detent 状态机专项，不代表全部真实指针仲裁覆盖；前候选失败历史见第 6 节 | [SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt)；[BlurBottomSheet.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BlurBottomSheet.kt)；[BlurBottomSheetTablet.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BlurBottomSheetTablet.kt)；[BottomSheetContentLayout.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BottomSheetContentLayout.kt)；[BlurBottomSheetDetent.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/blurbottomsheet/BlurBottomSheetDetent.kt)；[SegmentedControl.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/segmentedcontrol/SegmentedControl.kt)；[BlurBottomSheetDetentStateTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/BlurBottomSheetDetentStateTest.kt) |

### 文档与实现差异

| 现有描述 | 核对结果 | 后续维护要求 |
| --- | --- | --- |
| README：小部件数量 | 当前为 4＋4＋3，共 11 款；本次已同步 README | 后续按注册清单核对数量 |
| README：手动待办设置到期提醒 | 提醒机制存在，手动添加入口仍缺截止时间输入 | 补齐 G03 后再更新为完整设时能力 |
| README：电量后台默认值 | 本次已改为说明绑定、查询预设和系统调度的共同条件；缺省预设为 `BALANCED` | 默认值说明需与配置及调度条件同时核对 |
| README：电量小部件刷新按钮主动查询 | 本轮未核实该入口；通用刷新主要读取缓存 | 核实具体 action 的发送链后再声称主动联网 |

## 3. 未实现、未完善与待核实项目

| 编号 | 功能/问题 | 状态 | 当前边界与影响 | 代码依据 | 建议优先级 |
| --- | --- | --- | --- | --- | --- |
| G01 | 待办闹钟绑定具体条目 ID | 未实现的子能力 | 广播只携带 action，触发时重新选择最早截止的未完成项，存在在 B 的时点再次提醒 A 的风险 | [LessonReminderAlarms.kt](../app/src/main/java/com/menglimi/gdust/v2/work/LessonReminderAlarms.kt)；[TodoReminder.kt](../app/src/main/java/com/menglimi/gdust/v2/work/TodoReminder.kt) | P1 |
| G02 | 待办统一落库后即时重排 | 未实现的子能力 | `updateTodos` 只写 JSON，作业同步也经此入口；已有启动、小部件操作、提醒设置、广播和兜底重排，但未覆盖统一落库后的即时重排 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[MainActivity.kt](../app/src/main/java/com/menglimi/gdust/v2/MainActivity.kt)；[WidgetActions.kt](../app/src/main/java/com/menglimi/gdust/v2/widget/WidgetActions.kt) | P1 |
| G03 | 手动待办截止日期/时间输入与编辑 | 部分实现 | 模型有 `dueAt`，添加入口未传入，使用默认值 `0`；提醒说明超过该入口能力 | [TodoScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoScreen.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[TodoReminderScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodoReminderScreen.kt) | P2 |
| G04 | 按宿舍分别保留电量历史 | 可选增强，尚未实现 | account/code/verify 变化会清除样本、Worker 缓存及预警状态，避免直接沿用旧历史；尚无按宿舍分别保存与切换历史的能力 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)；[换绑入口](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) | P3 |
| G05 | 门户失效后完整恢复/重登回归 | 待运行验证 | 已识别业务码 `116/117` 与 HTTP 401，且在普通 HTTP 错误处理前执行；已有 `500 + code=117` 测试用例，本轮未运行完整流程 | [SessionPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SessionPolicy.kt)；[GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[SessionPolicyTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/SessionPolicyTest.kt) | P2 |
| G06 | 整合候选与最终发布范围核对 | 发布前核对 | 已纳入独立课表、MCP 和电量增量；尚需验证预览隔离、正式产物版本及上游实际合并范围 | 第 1 节源码基线；合并时核对对应提交差异 | 发布前核对 |
| G07 | 真实学习通风控与恢复端到端验证 | 待验证 | 9010/429由脱敏合成测试覆盖；人工验证码后服务端是否允许原请求恢复尚未实测 | [ChxRequestPauseRegressionTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ChxRequestPauseRegressionTest.kt) | P1：取得授权后验证 |
| G08 | APK 签名兼容和安装升级验证 | 当前候选同签名覆盖安装通过；真机兼容与完整迁移待验证 | 候选 `20261201-125755` 的正式包名、版本和 v2 签名核验通过，证书与原正式包一致；指定模拟器 `install -r` 成功，首次安装时间 `2026-11-22 14:48:25` 保留，未卸载或清数据。限定 UI 回归为 `PASS_WITH_LIMITS`，不代表全部设备或已登录业务数据迁移通过。前候选的安装成功与手势失败分别保留在第 6 节；本轮未触碰真机，未发布 GitHub Release | 第 6 节本轮实际结果与历史记录分别列出 | 发布前：按目标设备及真实数据另行验证兼容与迁移 |

### 旧问题核对结论

| 旧记录 | 候选树中的处理 | 代码依据 |
| --- | --- | --- |
| 单门学习通课程失败取消整批 | 已按课程隔离普通异常，成功结果继续合并，取消异常传播；失败区分认证和读取问题 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)、[逐课读取](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 任务点全完成后跳过作业 | 没有该预过滤，遍历全部课程读取作业并合并远端完成态 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 作业绝对截止时间未解析 | 已读取未交作业详情；绝对时间优先，相对时间兜底，均未知为 `0`；普通详情错误可回退，认证异常作为该课程失败处理 | [详情读取](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)、[时间选择](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 换绑宿舍未清除旧历史 | 当前在绑定标识变化时清理历史及后台状态，不再列为直接串用缺陷 | [Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| 风控响应后其它课程继续读取 | 共享请求闸门与合成用例阻止排队传输 | [ChxRequestControlTest.kt](../app/src/test/java/com/menglimi/gdust/v2/data/ChxRequestControlTest.kt) |
| Cookie 写回失败被当部分成功 | 固定类型异常保留暂停原因，避免缓存被误更新 | [ChxCookieWriteException.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCookieWriteException.kt) |
| 取消/迟到回调导致暂停恢复目标丢失 | 合成用例检查 owner 绑定、generation 与旧请求收尾 | [LearningControllerTest.kt](../independent-apps/learning-app/src/test/java/com/menglimi/study/learning/LearningControllerTest.kt) |

## 4. 计划及建议推进顺序

[项目进度](../PROGRESS.md)和[开发指南](EXTENDING.md)规定，排期以 GitHub Issues/PR 为准。此次未读取在线排期，不据此编造负责人或完成时间。独立学习、电量应用及 Xposed 模块不列为计划接回主 App。

| 顺序 | 建议事项 | 对应条目 | 验收方向 | 状态 |
| --- | --- | --- | --- | --- |
| 1 | 提醒携带待办 ID，并处理完成、删除、改时与过期 | G01 | 相邻截止事项各自提醒对应条目，完成或删除后不再提醒 | 建议计划 |
| 2 | 新增、编辑、完成、删除及同步落库后统一重排提醒 | G02 | 无需等待兜底任务即可更新下一条提醒 | 建议计划 |
| 3 | 增加手动截止时间输入、编辑和清除 | G03 | 时间能正确保存并进入提醒链 | 建议计划 |
| 4 | 运行门户失效后的集成与设备回归 | G05 | 已识别错误后的恢复或重登提示明确 | 建议计划 |
| 5 | 如需保留多宿舍历史，设计分宿舍存储与迁移 | G04 | 换绑清理策略和历史保留策略明确，无法确认归属的旧样本不乱归类 | 可选建议 |
| 6 | 最终主 App 发布前核对与验证 | G06/G08 | 按最终范围运行回归和发布构建，复核版本/签名，并在授权隔离设备验证升级 | 建议计划 |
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
| A05 | `GET 门户 /smart-admin-api/app/userInfo/addition` | 身份信息与会话验证，JSON | `TOKEN` 头；登录验证、启动或状态探活 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A06 | `GET 门户 /smart-admin-api/app/zf/get_school_calendar?jobNumber={学号}` | 校历 JSON | `TOKEN`；同步或本机缺少校历时 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A07 | `GET 门户 /smart-admin-api/app/zf/get_student_course?jobNumber={学号}&week={周次}&year={学年}&semester={学期}` | 门户课程快照 JSON | `TOKEN`；当前允许周次/学年/学期为空；已有正方整学期课表时不以快照覆盖 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| A08 | `GET 门户 /smart-admin-api/app/ding/get_announcement_items?jobNumber={学号}` | 门户公告列表 JSON | `TOKEN`；有门户会话时加载或刷新 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A09 | `GET 门户 /smart-admin-api/app/news/list?source=jiaowu` | 教务处公告列表 | 独立客户端不附 TOKEN/Cookie；切源或刷新 | [SchoolNoticeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SchoolNoticeApi.kt)；[PortalNews.kt](../app/src/main/java/com/menglimi/gdust/v2/data/PortalNews.kt) |
| A10 | `GET 门户 /smart-admin-api/app/news/list?source=home` | 官网新闻列表 | 当前实现附 TOKEN；切源或刷新 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |

### 5.3 正方教务

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A11 | `POST 教务 /kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151` | 学期课表 JSON，包含 `kbList` | 教务 Cookie；导入、同步、会话验证及启用后的四小时维护 | [TeachingSession.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingSession.kt) |
| A12 | `GET 教务 /cjcx/cjcx_cxDgXscj.html?gnmkdm=N305005&layout=default` | 成绩表单 HTML，读取 pkey 和学期选项 | 教务 Cookie；成绩查询 | [TeachingGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingGradeApi.kt) |
| A13 | `POST 教务 /cjcx/cjcx_cxXsgrcj.html?doType=query&gnmkdm=N305005` | 成绩分页 JSON；每页 15 条，最多 100 页 | 教务 Cookie 与 pkey；成绩查询 | [TeachingGradeApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingGradeApi.kt) |
| A14 | `GET 教务 {已认证落地页path}` | 从 HTML 发现只读个人信息菜单，清除落地页 query/fragment | 教务 Cookie；条件性自动或手动读取生日 | [TeachingBirthdayApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingBirthdayApi.kt) |
| A15 | `GET 教务 /xsxxxggl/xsgrxxwh_cxXsgrxx.html?gnmkdm={菜单代码}` | 个人资料 HTML，提取生日月日 | 教务 Cookie；只读，不提交资料修改 | [TeachingBirthdayApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/TeachingBirthdayApi.kt) |

### 5.4 学习通

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A16 | `GET M2 /mooc2-ans/visit/interaction` | 首页探活及课程发现前置 HTML | 超星 Cookie；验证连接、加载课程或同步作业 | [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) |
| A17 | `POST M2 /mooc2-ans/visit/courselistdata` | 课程列表 HTML | 超星 Cookie；加载课程或同步作业 | [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) |
| A18 | `GET M2 /mooc2-ans/mycourse/stu-job-info?clazzPersonStr={班级ID_个人ID列表}` | 任务点统计 JSON | 超星 Cookie；课程概览 | [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) |
| A19 | `GET M1 /visit/stucoursemiddle?courseid={courseId}&clazzid={classId}&cpi={cpi}&ismooc2=1&v=2` 或课程提供的 `M2 /mooc2-ans/mycourse/stu?...` | 课程 HTML，读取签名字段，允许经校验的重定向 | 超星 Cookie；逐课同步 | [ChxApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt) |
| A20 | `GET M1 {前缀}/mooc2/work/list?courseId={courseId}&classId={classId}&cpi={cpi}&ut=s&t={t}&stuenc={enc}&enc={workEnc}` | 作业列表 HTML；前缀为空或 `/mooc-ans`；由 `moocDomain` 拼接，不接受 `.html` 后缀 | 超星 Cookie 与页面签名；手动作业同步 | [允许路径](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt)、[地址构造](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt) |
| A21 | `GET M1 {前缀}/mooc2/work/task?workId={workId}&answerId={answerId}&enc={enc}&{页面其余参数}` | 未交作业详情 HTML，提取绝对截止时间；前缀同上 | 超星 Cookie 与经校验的签名链接；仅未交且有详情链接时读取；同一身份下 10 分钟内标题相同、截止仍未来且列表剩余时间差未超出该单位精度时可复用；完成状态或无详情链接时不请求详情 | [ChxApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt)；[ChxWorkSync.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxWorkSync.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |

### 5.5 完美校园电量、AI 与 MCP

| 编号 | 方法、主机与路径 | 用途/形式 | 鉴权与触发条件 | 代码依据 |
| --- | --- | --- | --- | --- |
| A22 | `POST 电量 /smartWaterAndElectricityService/SWAEServlet`，表单 `method=getbindroom` | 绑定房间；另含 `command=JBSWaterElecService`、`customercode` 和 JSON 字符串 `param` | account、customercode；绑定查询，无需门户登录 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt) |
| A23 | 同一 Servlet `POST`，表单 `method=h5_getstuindexpage` | 余量及用量详情；余额无单独 endpoint | account、customercode、roomverify；前台刷新及满足条件的后台采集 | [GdustApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/GdustApi.kt)；[PowerWorker.kt](../app/src/main/java/com/menglimi/gdust/v2/work/PowerWorker.kt) |
| A24 | `POST {用户配置的 API 根路径}/chat/completions` | AI 对话、公告总结与合成连通测试，JSON | `Authorization: Bearer {key}`；用户主动发送、请求总结或测试；预览不发送 | [LlmApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/LlmApi.kt)；[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt) |
| A25 | `GET {用户配置的 API 根路径}/models` | 读取可用模型 | 同 A24；设置中由用户显式查询；失败仍可手填 | [LlmApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/LlmApi.kt) |
| A26 | 本机回环 MCP 的 `POST /mcp` | MCP JSON-RPC，提供只读课表工具 | 用户显式开启；仅本机回环，预览不得启动 | [LocalMcpServer.kt](../app/src/main/java/com/menglimi/gdust/v2/service/LocalMcpServer.kt) |
| A27 | `POST {用户配置的 MCP URL}` | 用户选择的远程 MCP 操作 | 可选凭据发往用户配置服务；仅在设置/操作入口触发 | [CloudMcpRepository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CloudMcpRepository.kt)；[CloudMcpClient.kt](../app/src/main/java/com/menglimi/gdust/v2/data/CloudMcpClient.kt) |

AI 地址会清理末尾斜杠并规范化根路径；无路径时默认 `/v1`，已包含 `/chat/completions` 或 `/models` 时先去掉该资源后缀。该行为不代表已验证所有服务商。

### 5.6 网页入口与外部跳转

| 方法/入口 | 用途与条件 | 代码依据 |
| --- | --- | --- |
| `GET CAS /cas/?service={urlencode(门户回调)}` | 学校统一登录；回调为门户 `/smart-admin-api/user/ssoLogin/?appId=portalRemote`，学校另附认证参数 | [SchoolLoginFlow.kt](../app/src/main/java/com/menglimi/gdust/v2/data/SchoolLoginFlow.kt) |
| `GET CAS /lyuapServer/login?service={urlencode(目标服务)}` | 教务/学习通 SSO；目标为教务 `/sso/lyiotlogin` 或 `http://gdkjxy.fysso.chaoxing.com/sso/gdkjxy` | [ChxSso.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxSso.kt) |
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
| Debug 探测 | WebView 探测 Activity 可加载调试 URL，不计正常发布业务 | [WebViewProbeActivity.kt](../app/src/debug/java/com/menglimi/gdust/v2/debug/WebViewProbeActivity.kt) |
| 主 App 其他网络能力 | 本次没有访问校园壁纸或任何真实学校/第三方业务服务；静态清单不覆盖 WebView 全部子请求 | 以第 1 节基线及上述调用范围为限 |

接口编号用于清单定位，不代表唯一 URL 数量；同一 Servlet 可承载多个业务 method，学习通还有受校验的路径变体。

## 6. 验证范围

- 本轮认证弹层遮罩修复（2026-12-03；在上方同日反馈修复完成后追加，基线仍为 `05fd076846ba1609a0843c7aaa648ab59863ed54`）：根级课表同步错误和同步中 OverlayDialog 增加未登录页门控，主动打开学校/服务认证入口先清除陈旧同步错误与失败分类状态，其他已登录页面提示条件保持不变。`SchoolServiceNavigationTest` 新增 4 项（登录页不展示、正常页仍展示、加载弹窗不覆盖登录、已有加载弹窗优先级保持）覆盖；production/preview 两变体完整单测各 76 个测试集、673 项，失败/错误/跳过均为 0；双变体 Debug Kotlin 编译成功，productionDebug 与 previewDebug APK 均构建成功。指定 `emulator-5554` 上安装本轮 `productionDebug` 后进入兼容登录表单，截图/UI 树确认下方“钉钉扫码登录”区及“生成登录二维码”按钮存在，未见根级全屏同步错误/加载遮罩；未点击生成按钮，因此二维码真内容、学校认证请求和扫码流程没有运行，也未声称已扫描二维码验证。`git diff --check` 通过。工作区仍有前序本轮未提交改动，未提交、推送或发布 Release。

- 本轮今日概览、AI 历史、宿舍电量页面及多课表管理验证（2026-12-02，基线 `d3d50bd` 加本次整合中的未提交改动）：执行 `:app:compileProductionDebugKotlin :app:compilePreviewDebugKotlin :app:testProductionDebugUnitTest`，双变体 Kotlin 编译成功；定向筛选 `AiChatHistoryTest`、`DateNavigationTest`、`DateWheelSelectionTest`、`SettingsNavigationTest`、`TodoModelTest`、`ScheduleLibraryTest`、`ScheduleShareCodecTest`、`PowerQueryPolicyTest`、`LlmRequestTest`，共 89 项，失败/错误/跳过均为 0。构建过程中先后出现并修复 AI history reset 回调作用域、SettingsScreen 缺少 `DisposableEffect` 导入、TodayScreen 残留 `using` 导入以及日期动画方向断言失败；相应失败日志保留，不覆盖为通过。`git diff --check` 通过。该结果不等于完整测试套件或设备验收。随后新的 productionRelease 构建成功（R8、资源压缩与 Release lint 通过）：包名 `cn.edu.gdust.suiren`、版本沿用仓库配置 `20261201-125755` / versionCode `20261130`，大小 `6,626,953` bytes、SHA-256 `a560778571ef0308d1f29cca0a61b150dd2f78477a9fc734bbe6dc23dc176af6`；`apksigner verify` v2 签名通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与既有正式版一致，`zipalign -c -P 16` 通过。已用 `install -r` 覆盖安装到 `farm_api36`，首次安装时间 `2026-11-22 14:48:25` 保留；设备实际安装的 base.apk 与上述构建产物逐字节 SHA-256 一致，应用进程稳定。截图确认：无课表时今日页为紧凑服务状态行、待办/电量并排卡与空课表导入卡；未绑定电量卡可进入绑定表单；“后一天”切换后标题变为 12月3日/周四；设置分类页可进入课表库，学校课表标记为当前且只读，页面提供新建独立课表与个人云导入入口（未实际新建、删除或访问云端）。因无真实课表与登录数据，课程进行中/已结束状态配色、课程列表折叠、教师开关联动、AI 历史回读及真实服务刷新未在设备上验证；旧 `20261202-125930` 不含本轮功能改动；未提交、推送或发布。

- 美术收尾复核（2026-12-02，基线 `d3d50bd` 加本次整合中的未提交改动）：仅补齐 `PowerScreen` 剩余电量及两张半宽指标卡的读数自动缩字，单位独立占位，数字在剩余宽度内保持单行；`AiChatScreen` 已有键盘收起时 72dp 留白及系统导航栏 padding，本次核实后未重复修改。定向执行 `:app:compileProductionDebugKotlin :app:compilePreviewDebugKotlin :app:testProductionDebugUnitTest`，仅筛选 `PowerQueryPolicyTest`、`LlmRequestTest`、`WidgetPresentationTest`、`CZeroContrastTest`，Gradle 输出 `BUILD SUCCESSFUL in 16s`，62 项通过，失败/错误/跳过均为 0；未重跑全量测试、未组装 APK 或执行 Release 构建。根工程无 Gradle wrapper；独立 `nexio/` wrapper 指向 9.5.1，本次使用已安装的 Gradle 9.7.1 离线验证，未改构建配置。设备农场报告模拟器未运行，`adb devices -l` 无设备，故未安装或截图；窄屏长读数、大字体及键盘/手势导航/三键导航的实际排版仍待设备验收，现有 JVM 回归不能替代布局验证。无业务接口、鉴权、权限、数据存储或后台调度变化；未提交、推送或发布。

- 收尾验证包（2026-12-02，仍为 `d3d50bd` 加当前未提交美术改动）：按用户要求单独执行 `:app:assembleProductionDebug`，输出 `BUILD SUCCESSFUL in 1m 44s`。交付 `gdust-ui-validation-productionDebug-20261202-124122.apk`，包名 `cn.edu.gdust.suiren.mcptest`，版本 `20261202-124122-mcp-debug` / versionCode `20261130`，大小 `51,989,313` bytes，SHA-256 `0157ef4d7c9c586f28d552ccbab557d2d6e0d681415888b2b7531f16d69d8550`。时间戳版本仅通过本地 Gradle init script 在构建时覆盖，仓库版本配置及业务/美术源码未改；独立 Debug 包可与正式版并存，不是正式版同包升级包。`aapt` 包信息、`apksigner verify` v2 签名及 `zipalign -c -P 16 -v 4` 均通过，交付副本与构建 APK 摘要一致。未重复运行上一条的 62 项定向单测，未安装、截图、设备验证或发布；不将打包成功视为窄屏/键盘实际布局验收。

- 收尾 Release 验证包（2026-12-02，`d3d50bd` 加当前未提交美术改动）：用户明确要求 Release 后单独执行 `:app:assembleProductionRelease`，启用 R8 混淆、资源压缩与 Release 签名，输出 `BUILD SUCCESSFUL in 4m 52s`。交付 `gdust-ui-production-release-20261202-125930.apk`，正式包名 `cn.edu.gdust.suiren`，版本 `20261202-125930` / versionCode `20261130`，大小 `6,545,029` bytes，SHA-256 `3492ea63c799cc767f17cb9959f3c68ce9ad3689f16a967d8cee6ad3d885723d`。`aapt` 确认版本与包名且非 Debug；`apksigner verify` v2 签名通过，证书 SHA-256 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d` 与既有正式版一致；`zipalign -c -P 16 -v 4` 及交付副本摘要核验通过。时间戳版本仅在构建时由本地 init script 覆盖，仓库版本配置和业务/美术源码未改。未重复运行此前 62 项定向单测，未覆盖安装、截图或作 Release 运行验收，不能据此声称升级数据保留或新布局设备验证通过；未提交、推送或发布 GitHub Release。

- 本轮（2026-12-03，独立 worktree，源码基线 `05fd076846ba1609a0843c7aaa648ab59863ed54` 加本次未提交改动）：学习通作业同步新增同账号/学习通版本/身份 single-flight 与 10 分钟进程内详情绝对截止时间缓存；缓存仅保存解析后的时间和用于失效校验的标题、剩余时间，不保存 URL、签名、Cookie 或原始页面。缓存只在会话/身份/当前 Job 检查通过后提交；待办变更在同一锁定提交中原子落库，取消或身份/版本切换不能留下旧待办或缓存；同步服务状态更新绑定实时身份和探测代次，无 UID 时记为未连接。新增 12 项 `ChxWorkSyncTest` 覆盖并发合并、缓存 TTL、独立标题变化与剩余时间变化、完成状态、身份隔离、取消重试、迟到提交及风控检查；production 与 preview Kotlin 编译成功；productionDebug 定向运行 `ChxWorkSyncTest`、`ChxWorkApiTest`、`ChxWorkParserTest`、`ChxRequestControlTest`、`ChxRequestPauseRegressionTest`，共 75 项通过、失败/错误/跳过为 0。此前一次 74 项结果使用旧测试集合，不作为最终结果；最终运行结果和清单结构核验见当前记录。未运行全量测试、未连接真实学习通、未作设备验证、未提交/推送或发布。未变更接口协议、鉴权类型、权限、后台调度及持久化格式。 |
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

| 日期 | 源码基线/变更范围 | 核对及维护结果 |
| --- | --- | --- |
| 2026-12-03 | `05fd076846ba1609a0843c7aaa648ab59863ed54` 加当前 UI/后台/学习通同步等整合中的改动 | 核对并同步 F01/F03/F05/F06/F09/F13/F15/F20/F21、A21 与验证记录。productionDebug/previewDebug 双变体 Kotlin 编译、各 673 项完整单测、previewDebug 与 productionRelease 构建通过。productionRelease `cn.edu.gdust.suiren` / `20261203-010553` / versionCode `20261203`，最终整合 APK 6,741,637 bytes，SHA-256 `1811e4bad875f2862e4ca44946bf8a3b0ac3ede94af47aee527c115b1a5574fb`；v2 签名通过且证书与既有正式版一致，16 KiB ZIP 对齐通过。指定 `emulator-5554` 已安装最终 Debug 和 Release 构建；认证遮罩修复用例随双变体测试通过，模拟器兼容登录表单及钉钉扫码区入口可见且未见根同步弹窗，未生成真实二维码/访问认证服务。其余本地 UI/主题/后台诊断与学习通缓存改动均纳入本 PR 待提交范围；学习通优化另有 worktree 双变体编译及 75 项专项测试通过，合并后完整测试再次运行。诊断设置因无教务登录被门禁阻挡，真实课程/电量数据、壁纸材质与后台任务未测。未推送或发布 GitHub Release。 |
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
