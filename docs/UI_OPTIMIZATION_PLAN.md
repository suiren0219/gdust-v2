# 广科课程表（gdust-v2）UI 与体验优化计划

> **整合提交前核对（2026-12-07）**：本批准备合入 `main`，源码基线为 `de167abef8c87d444627f3cf089cab541e975c49` 加当前整合差异。首页已改为无大卡底的紧凑课程行、日期默认收起、下一课信息归行；待办添加编辑器已实现并完成限定设备操作；三类小部件和 14 款预览已按 Nexio 适配。双变体已有 JUnit 报告各 81 套／722 项零失败／错误／跳过，冻结 Debug APK 与页面指纹已核对。5558 连接补验确认断网全流程正常结束、单教务回退停留、在线 AUTH_REQUIRED 等待 18 秒，三组恢复一致。历史 ANR 的 DropBox 主线程栈已取得（PID 3940、Runnable、Compose 重组链），根因仍未确认、未宣称修复。完整像素视觉与真实认证成功仍未验证。以下 12 月 7 日壁纸／连接早期记录及 12 月 6 日分项均保留为对应批次历史；其中“首页未改”“完整回退未获验证”不再代表整合候选的当前结论。最终实现、证据和边界以 [功能清单](FEATURES_AND_APIS.md#6-验证范围) 与 [界面规范](CZERO_UI.md) 为准。合并前新增业务认证拒绝保护：Activity 将仓库 AUTH_REQUIRED 与 AuthFailed 传给认证等待转换，禁止自动回退／推进并作废旧 probe；NOT_CONNECTED 和网络错误仍保留原语义。因此重新执行双变体构建及完整回归，最终源码提交 `5749466` 的两变体各 81 套／724 项零失败／错误／跳过，双 Debug 构建 2m55s 成功，未重新操作设备；各历史 APK 设备结论不代替该补丁设备验收。

### 壁纸／连接早期记录（历史，2026-12-07）

> **当前状态（2026-12-07）**：壁纸卡片透明度与校园网／公网教务入口完整流程的源码契约已整合。基于 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本轮壁纸／连接及已有小部件未提交差异，productionDebug、previewDebug 单测各 81 套／722 项，失败／错误／跳过均为 0，双变体 Debug 构建通过。最终日志及六类专项统计见下方“本轮本地验证”。两包本次设备检查安装版本均安装成功；摘要、pull 路径及与当前 build output 的区别见验证记录。八组材质结果已收尾；连接设备证据仅支持限定观察，未证明各站完整流程或回退。首页结构本次未改；首页参考图读取为占位，视觉能力不支持该图，OCR 只覆盖部分文字与批注，不能写成已按图重排首页。当前差异未提交、未发布。
>
> **核查日期与基线**：2026-12-07，分支 `fix/consolidate-ui-20261205`，HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加当前未提交整合差异；非该提交的纯净树。当前源码改动及验证状态按本节记录。
>
> **反馈与证据边界**：本轮新增范围为普通壁纸卡片保留材质 alpha 请求、显式文字保护表面使用静态端点护栏，以及校园网／公网教务入口的有界回退和完整连接状态流程。双变体全量单测与 Debug 构建已通过；八组材质 XML／PNG 比较已完成，但像素差异只证明渲染不同，不代表主观透明度观感或可读性通过。设备连接记录未捕获各站阶段，完整回退未获设备验证。实际像素读取为占位、视觉能力不支持参考图，OCR 只覆盖部分文字与批注。shader、二维码、逐帧转场、TalkBack、真实账号认证及其他真实业务均未据此验收。
>
> **本次范围**：同步壁纸卡片 alpha 契约与校园网／公网教务入口完整连接流程，并记录本地测试、构建和产物安装结果。首页结构本次未修改；首页参考图读取为占位，视觉能力不支持，OCR 仅识别部分文字与批注，不将其描述为已实现。其他 12 月 6 日记录仍是历史结果，不替代本轮验证。未提交、未推送、未发布。

### 2026-12-07 本次源码增量

- **壁纸卡片透明度**：普通 `AppCard`／`appSurface` 不设置文字保护时保留 Nexio 材质请求 alpha；`wallpaperRegionSurface()` 显式启用 `protectWallpaperText`，独立短字仍使用静态底衬。AI 正文与语义着色卡保留 `>= 0.84` 请求并接受护栏；`NONE` 或采样不支持时用 alpha `1` 实色。静态护栏按黑白端点与文字角色求值，不包含 shader 视觉验证。依据：`WallpaperContrast.kt` 的 `appCardSurfaceAlpha()`、`AppSurfaces.kt`、`Wallpaper.kt`。
- **完整连接流程**：设置“连接／重连”进入门户、教务、学习通三服务完整流程；逐项“验证”仍只执行验证。教务阶段默认 `CAMPUS`（校园网），加载／健康检查失败后自动回退 `PUBLIC`（公网），每轮两入口各最多自动尝试一次。保存入口选择与尝试快照供旋转恢复，不保存 ticket。门户、教务、学习通依序验证；终止性失败保留已完成结果并自动推进，认证 URL 识别后标记 `AUTH_REQUIRED`、保持页面等待用户，内容检测 12 秒超时仅提示、不自动切换。身份错配时禁止重试、跳过、切换入口及导航，旋转仍保留锁定；仅关闭并退出账户后重来。教务导入专用、学习通和成绩 single-service 入口保持单项行为。本轮连接专项测试通过；设备记录仅捕获完整流程 Activity 启动后回到 Launcher，未捕获门户、教务、学习通各阶段，不能据此声称完整回退已在设备通过。预热后 `single-online-auth.xml` 看到“学校登录·教务”“切换公网教务入口”“学校统一身份认证”，仅支持默认校园入口及等待用户人工认证的限定观察。依据：`SchoolLoginFlow.kt`、`TeachingEntryPolicy.kt`、`SchoolLoginActivity.kt`、`AppRoot.kt`。
- **首页参考图**：本次首页结构未修改；参考图读取结果为占位，视觉能力不支持，OCR 仅能识别部分文字。不得记录为已按图完成。

## 一、优先级与实施边界

下列优先级保留原排查顺序，不代表所有问题均已复现或达到发布阻断程度。T1–T6 源码实施及原双变体测试记录属于先前基线；本轮新增语义／壁纸护栏及当前验证结果见第四节与后文本轮记录。

| 顺序 | 编号 | 目标 | 源码实施（先前基线） | 仍需确认 |
| --- | --- | --- | --- | --- |
| 优先排查 | T1 | 登录页二维码可见性与头部简化 | 默认折叠详情，单一跳过入口；整个可滚动头部上限为实际可用高度一半与 240dp 的较小值，WebView 使用余高 | 真实网页二维码四边留白、短屏／横屏／大字号及键盘下的可达性 |
| 优先排查 | T2 | 设置顶栏与正文绘制隔离 | 仅设置启用顶栏外部避让与裁切；正文滚动、顶栏折叠和材质状态同在 `key(subPage)` 内重建 | 首帧、慢滚／快滑、子页进返、搜索与键盘下的实际合成及操作 |
| P1 | T3 | 页面转场避免双页文字叠影 | 旧快照退出至零后新页入场，透明度互斥；保留连续改选、取消收敛及必要直接显示回退，新增策略测试定义 | Tab 与设置外层路由逐帧、连续改选、减少动画、黑帧及帧耗时 |
| P1 | T4 | 壁纸文字采用一致的区域保护 | 今日概览及课表页头／日期／节次轴／休息条共用区域保护；电费两段脚注移入对应卡片 | 最终合成对比度、形状、长文案和大字号是否裁切 |
| P1 | T5 | 危险文字与危险按钮分别保证对比度 | `ds.danger` 按卡底修正至静态目标 4.5:1，已足够可读的 error 保留；`dangerAction` 保持，默认／Monet 等对比度测试本轮双变体各 10/10 通过 | 红壁纸／玻璃卡片实际合成可读性 |
| P2 | T6 | 今日、课表、电费局部收口 | 今日保留日期折叠语义；课表只加区域表面、不改几何；电费指标卡等高且脚注归卡，沿用底部留白 | 区域材质、课表网格对齐及手势／三键导航下末卡可达性 |

### 已有实现：保留，不重复作为待修任务

以下能力存在于上述 **HEAD 加当前源码差异** 中，不能全部归为纯 `de167ab` 已提交能力：

- `AppCard` / `appSurface` 默认使用 18dp 连续圆角，shader 显式接收同一圆角的 `radiusPx` 与 `density`；内部 Nexio `Card` 透明，玻璃路径采用 `NoneFill` 和单层应用底衬。
- 采样使用独立壁纸兄弟层，缺失时回退纯色 `CanvasBackdrop`；不依赖含卡片自身的祖先采样层。无壁纸不再直接阻断卡片材质路径；`NONE` 及能力不足的实色回退保留。
- 顶栏圆钮玻璃档显式使用 `ThemeFill`，`containerColor = ds.card` 只用于 `NONE`；已移除独立常驻外底。不能仅因玻璃分支忽略 `containerColor` 就断言缺少填充。
- 今日页待办与电量已合并为单外卡内的两个独立点击区；右侧单悬浮入口和可聚焦 Popup 已接入，日期导航位于未导入／无课分支之前。
- Debug 预览已有 `material`、`theme`、`wallpaper`、`surfaces` 等离线参数及状态恢复能力；主题兼容、摘要换行与 AI 底衬等当前整合差异按现有功能清单记录，不在本文重复实施。

依据：[AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)、[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)、[TodayScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayScreen.kt)、[CZeroPreviewActivity.kt](../app/src/debug/java/com/menglimi/gdust/v2/debug/CZeroPreviewActivity.kt)、[AiChatScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/AiChatScreen.kt)。

## 二、分项计划

### T1：登录页先保证二维码视口，再简化重复入口

**实施前源码核查（历史依据）**

- `SchoolLoginActivity.createContent()` 在纵向 `LinearLayout` 中先放 `WRAP_CONTENT` 原生头部，再以 `height = 0`、`weight = 1` 的 WebView 使用余高。
- 进度卡内跳过和底部满宽跳过都调用 `skipService()`，存在重复入口。
- 入口是按阶段显示的：校园网入口仅教务阶段显示，WebVPN 还要求有错误，学习通入口仅学习通阶段显示；不能描述为所有按钮同时常驻。
- `SchoolLoginProgress` 已对短屏／普通屏提供 140dp／180dp 的进度卡高度上限，但这不限制整个原生头部。

**先前基线源码实施记录；原双变体 Debug 构建与单测已通过；设备记录与未覆盖范围见后文，视觉未确认**

- 头部改为紧凑状态行和操作行，`detailsExpanded` 按 `currentService` 记忆且默认关闭；错误以“查看错误”提示展开，服务状态详情使用 `CardExpand`。
- 唯一 `skipService()` 按钮独立于折叠详情和横向操作区；按教务导入、单服务／学习通和全流程显示返回／稍后连接／跳过语义。重试、关闭及按阶段出现的公网／校园网、WebVPN、学习通入口保留。
- 原生 `ScrollView` 限制整个头部：有界测量时高度不超过扣除系统栏、刘海和键盘后实际余高的二分之一，且不超过 240dp；WebView 仍以权重使用余高。本轮竖屏／横屏语义树的头部均实测为 265px，但 WebView 节点未暴露，无法确认其实际 bounds；未注入猜测选择器或改写真实网页 DOM。

**待确认**

- “头部 38%、WebView 62%”未经测量；不以该比例决定修复。
- `100vh` 目前只有代码注释线索；版权栏是否 `position: fixed`、是否压住二维码，需要实际 DOM、元素边界与截图确认。

**原定最小措施（保留范围）**

1. 合并重复跳过入口，保留一个始终可达且语义明确的操作；按当前阶段保留入口切换与错误恢复。
2. 压缩说明或提供可折叠头部，错误时可展开。不要把加载进度达到某个数值等同于二维码已经稳定显示，不预先规定必须给 WebView 80%–88% 的屏高。
3. 先调整原生容器和滚动空间。没有精确页面证据前，**不按 `footer`、`Copyright` 等猜测选择器隐藏或改写网页元素**。
4. 只有确认原生布局无法解决且取得确切 DOM 依据后，才单独评估限定认证主机、路径和已确认元素的最小样式修复；不得改动认证表单、二维码内容、验证码或人工校验流程。

**验收**

- 记录原生头部和 WebView 实测高度；覆盖短屏、横屏、大字号、键盘显示及门户／教务／学习通单服务和全流程入口。
- 二维码含四边留白可完整显示，或能够滚动至完整可见；不能仅验证二维码中心存在。
- 仅保留一个清晰跳过入口；切换公网／校园网／WebVPN、错误恢复及返回路径不退化。
- 扫码认证结果取决于真实服务与会话，不以“扫码成功率 100%”作为布局验收承诺。

依据：[SchoolLoginActivity.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SchoolLoginActivity.kt) 中 `createContent()`、`SchoolLoginProgress`、`skipService()`。

### T2：设置顶栏先区分状态问题与绘制问题

**实施前源码核查（历史依据）**

- 搜索框为正文首项；顶部 padding 在 `verticalScroll` 内，滚动后正文可以进入顶栏下面，并非固定禁绘安全区。
- 正文 `scrollState` 使用 `key(subPage)`，骨架内部折叠行为没有按同一子页键重建。
- `topBarHeight` 的 108dp 是初始兜底；顶栏已在测量阶段回报不含状态栏的实际高度，不能直接断言是“尺寸回调晚一帧”。
- `maskAlpha` 只影响对应渐变遮罩分支，不是所有模糊路径的统一透明度。

**先前基线源码实施记录；原双变体 Debug 构建与单测已通过；设备记录与未覆盖范围见后文，视觉未确认**

- `NexioPageScaffold` 新增默认 `false` 的 `isolateTopBarContent`，当前仅 `SettingsScreen` 传入 `true`；未更改 vendor 默认行为或推广至其他页面。
- 设置正文在滚动区域外先避让 `statusTop + topBarHeight`，再用 `clipToBounds()` 限制绘制；传入正文的顶部 padding 仅保留 8dp。该裁切位于正文进入采样层之前，实际回弹／合成隔离效果待设备检查。
- `key(subPage)` 同时包住 `rememberScrollState()` 和整个 scaffold，使目录／分类变化时同步重建顶栏折叠、材质与正文滚动状态；普通重组不重置。搜索、返回处理及导航 ID 保留。

**原定最小措施（保留范围）**

1. 记录展开、半折叠、全折叠时进入子页的滚动偏移、折叠状态及顶部布局边界。
2. 若证实子页继承了不合适的折叠状态，再同步管理正文滚动与顶栏状态；不要无条件在所有重组中重置滚动。
3. 若布局边界正确而搜索框文字仍穿透操作区，只调整该区域的裁切、渐隐或主题底色隔离。Offscreen 蒙版等方案先验证成本与实际效果，不直接推广到所有页面或修改 vendor 默认值。
4. 保留当前导航 ID 集合；现有 `SettingsNavigationTest` 列出 **33 个** ID，不是草稿中的 30 个。以后实现前以实际测试集合为准。

**验收**

覆盖静止首帧、慢滚、快滑、进出子分类、搜索与键盘。按钮和标题操作区没有可辨识的正文文字叠影，返回键可点击；保留“清搜索 → 设置目录 → 退出设置”的返回顺序和已有恢复行为。

依据：[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt)、[NexioPageScaffold](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)、[CollapsibleTopAppBar.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/topappbar/CollapsibleTopAppBar.kt)、[ProgressiveBlurTopBar.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/progressiveblurtopbar/ProgressiveBlurTopBar.kt)、[SettingsNavigationTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/screens/SettingsNavigationTest.kt)。

### T3：分别处理同级 Tab 与外层页面的转场合成

**实施前源码核查（历史依据）**

- `ContinuousPageHost` 中新页保持完整不透明度，旧页快照在 220ms 内以 `alpha = 1 - progress` 覆盖淡出；不是两个页面同时对称淡入淡出。
- 中间帧同时合成新页和旧快照，具备文字叠影机制；具体画面及严重程度仍需逐帧确认。
- 内层宿主虽传入 `Color.Transparent`，页面骨架仍绘制 `AppWallpaperLayer`；不能将“两张透明页面”定为必要根因。
- 内层五个主 Tab 为今日、课表、电费、待办、AI；**设置是外层 `settings` 路由，不是第五个 Tab**。
- 内层 Tab 快照不含兄弟底栏；外层从 `main` 进入设置的快照则可覆盖整个 `MainScaffold`，两者不能混为一谈。

**先前基线源码实施记录；原双变体 Debug 构建与单测已通过；设备记录与未覆盖范围见后文，视觉未确认**

- `ContinuousPageHost` 通过 `continuousPageTransitionAlphas()` 分别控制旧快照与新页：快照存在时新页 alpha 为 0，先用 110ms 退出至 0；释放旧快照并等待两个帧边界后，新页再用 110ms 入场。时长为当前源码参数，尚未按逐帧设备证据验收。
- 根 `AppRoot` 已向外层 `ContinuousPageHost` 显式传入 `wallpaperState`；嵌套宿主沿用继承状态并向父宿主回报。独立壁纸层承接透明度交接，不随页面 alpha 变化，也不录入页面快照。快速改选优先沿用现有旧快照；新页已入场时按当前可见度录制原始页，透明度在录制容器外施加，避免录入兄弟快照或重复相乘。迟到采集在换页前复核取消状态。
- 父页面失活、动画比例无效／不大于 0 或无可用背景时直接显示目标；当前页快照采集超时（250ms）、失败或内存不足也直接收敛。转场期间页面交互停用及宿主消费返回、隐藏页生命周期降级与快照释放保留；取消、连续改选和外层路由仍需设备回归。
- 已新增 [ContinuousPageTransitionPolicyTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/ContinuousPageTransitionPolicyTest.kt)，覆盖透明度互斥、连续改选来源、零可见度和直接回退等断言；2026-12-06 最终回归中 productionDebug、previewDebug 各 6/6 通过。纯策略测试通过不证明实际合成绝无重影或黑帧。

**原定最小措施（保留范围）**

1. 显式分别控制新页与旧快照的可见性；优先在同级 Tab 采用不重叠的先出后入曲线，避免只改旧页 alpha、却让新页始终完整可见。
2. 时长与轻微位移按实际录屏调整，不把 80ms／140ms 或某个位移值写成已验证结论；禁止用仍有同时可见区间的曲线宣称“绝不重影”。
3. 外层设置等页面单独验证 Push/Pop，明确底栏应参与哪个快照；保留页面状态、隐藏页生命周期降级、交互停用和快照释放机制。
4. 覆盖动画未结束前连续改选、系统返回、页面失活及取消，保证最后目标成为唯一可见、可交互页面。

**验收**

分别录制五个同级 Tab 切换、进入／返回设置、动画中连续改选。逐帧检查没有双页文字叠影、异常空白或黑帧、旧快照残留；动画结束后显示与交互目标一致，既有页面状态未丢失。

依据：[ContinuousPageHost.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageHost.kt)、[ContinuousPageTransitionPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageTransitionPolicy.kt)、[AppRoot.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppRoot.kt) 中外层宿主与 `MainScaffold`、[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)。

### T4：从零散文字底衬转向必要的区域保护

**实施前源码核查（历史依据）**

- `wallpaperTextSurface()` 使用主题 `ds.card`，暗色 alpha 0.78、浅色 0.84，普通 10dp 圆角；不是固定黑色。其自身没有模糊、描边或内边距。
- `SectionHeader`、`PageSubtitle`、`FootnoteText` 在壁纸模式已有主文字色保护，不能描述为完全没有处理。
- 电费估算说明和采样说明仍是卡外两个 `FootnoteText`；今日日期操作及摘要没有共同区域底衬，课表日期和节次时间也有直接叠在壁纸上的文字。
- 全局壁纸当前是模糊加均匀黑色压暗，默认 blur 为 16、dim 为 0.35，均可设为 0；**尚无主题化顶部／底部渐变**。

**先前基线源码实施记录；原双变体 Debug 构建与单测已通过；设备记录与未覆盖范围见后文，视觉未确认**

- 新增 `wallpaperRegionSurface()`：有壁纸时复用 `appSurface` 区域材质，无壁纸时保持原布局。今日“全天课程”的标题、展开按钮、日期导航和摘要共用一块区域；该处 `SectionHeader(protectFromWallpaper = false)` 关闭重复短文字底衬，不额外嵌套 `AppCard`。
- 课表页头、日期行／紧凑日期条、节次时间轴和午休／晚休条接入区域保护；无壁纸休息条仍使用 `ds.breakBar`。只增加表面绘制，不改时间轴宽度、行高、日期高度、占位或课程网格定位，详见 T6。
- 电费估算说明已移入“粗估可用”指标卡，左右指标卡采用同排等高；采样间隔和最近 30 天说明移入始终存在的“查询预设”卡，不依赖趋势图是否显示。两处使用卡内普通文字，不再额外套脚注底衬。
- `wallpaperTextSurface()` 继续保护确需独立显示的短文字；全局 blur/dim、主题色、四档材质、安全采样与实色回退保留，主题化顶部／底部 scrim 仍属未实施的可选方案。

**原定最小措施（保留范围）**

1. 先让说明归位：电费估算说明放进对应指标卡；采样说明放入始终存在的“查询预设”卡，不能只放进条件显示的趋势卡。卡内文字不再额外套独立底衬。
2. 今日概览和课表日期／节次按区域统一保护，避免逐个短字追加胶囊。先验证区域方案，再收敛公共短标签样式。
3. 只有确需浮在壁纸上的短标签才使用轻量局部保护。降低 alpha、细描边、文字阴影均为待比较方案，不能直接认定“更透明就更可读”。
4. 必要时再评估主题化 scrim；保留用户 blur/dim 设置的含义，不靠强制加深整张壁纸掩盖局部布局问题，也不全局改白字或 `ds.sub`。
5. 保留已有统一圆角、单底衬、语义卡／聊天遮盖下限、四档材质及安全采样，不重做这些已实现部分。

**验收**

覆盖关闭壁纸、暗图、亮图、高对比花图，深浅主题与四档材质；抽查低 blur/dim。点名检查日期切换、摘要空态、脚注和课表小字。普通文字最终合成对比度目标至少 4.5:1，大号文字至少 3:1；透明表面的令牌值测试不能替代合成画面检查。长文案／大字号不裁切，无不必要的嵌套贴片，滚动或展开后底衬不残留、不错位。

依据：[Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)、[Components.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/Components.kt)、[PowerScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PowerScreen.kt)、[TodayScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayScreen.kt)、[ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)、[Repository.kt](../app/src/main/java/com/menglimi/gdust/v2/data/Repository.kt)。

### T5：危险文字与危险按钮分别校验

**实施前源码及静态推算（历史依据）**

- `ds.danger = colors.error`；默认暗色为 `#F12522`、浅色为 `#E94634`。Monet 分支保留 `base.error`，不是动态色生成了另一种过暗 error。
- `ds.dangerAction = #B3261E` 是独立按钮底色；“退出登录”使用 `ds.danger`。
- 按现有对比度公式静态推算：暗色 danger 对默认 `#242424` 卡底约 3.72:1，浅色 danger 对白底约 3.90:1，均低于普通文字目标 4.5:1。此为色值推算，不是本次已运行单测或已复现截图。
- `CZeroContrastTest` 已覆盖白字对危险按钮底色、正文／次级文字及部分 Monet 映射，但未覆盖 danger 文字对卡底。其表面不透明断言只检查颜色令牌，不证明玻璃卡片实际合成不透明。

**先前基线源码实施记录；原双变体 Debug 构建与单测已通过；设备记录与未覆盖范围见后文，视觉未确认**

- `dsFor()` 改用 `readableSemanticText(colors.error, listOf(colors.surfaceContainer))`：从主题 error 派生，按多个目标表面检查 HCT tone 候选，原色达标时保持原色；未达标时按护栏调整。未修改 vendor error 或 Monet 生成逻辑，不再将 `ds.danger` 写成固定等于主题 error。
- `dangerAction = #B3261E` 及白字危险按钮逻辑保持；危险文字与按钮继续独立。静态对比度测试通过不证明玻璃／壁纸实际合成达标。
- `CZeroContrastTest` 新增默认／Monet 多 seed、深／浅主题下的 danger 对卡底与白字对 dangerAction 断言，以及原 error 已可读时保持不变的断言；既有测试保留，2026-12-06 最终回归中 productionDebug、previewDebug 该类各 7/7 通过。

**原定最小措施（保留范围）**

1. 在应用层调整危险文字映射，分别满足深浅主题；保留危险操作按钮底色及其白字断言，不为修文字误改按钮。
2. 补默认／Monet、深／浅主题下 `ds.danger` 对 `ds.card` 的断言，保留现有全部测试；不先修改 vendor 的 error 生成逻辑。
3. 不预定某个红色色号一定合格：先过静态对比度，再检查红壁纸和玻璃合成；必要时局部保护文字所在区域。

**验收**

新增危险文字测试及原有 `CZeroContrastTest` 全部通过；设置中的退出登录、错误提示和危险按钮均可辨识，不只凭颜色表达含义。另提供偏红／明暗混合壁纸下的实际截图，不能用纯色比值替代该验收。

依据：[Design.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Design.kt)、[NexioColorScheme.kt](../nexio-ui/src/commonMain/kotlin/com/haooz/nexioui/theme/NexioColorScheme.kt)、[SettingsScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SettingsScreen.kt)、[CZeroContrastTest.kt](../app/src/test/java/com/menglimi/gdust/v2/ui/CZeroContrastTest.kt)。

### T6：复用已有布局，按实际问题局部精修

**先前基线源码实施记录；原双变体 Debug 构建与单测已通过；设备记录与未覆盖范围见后文，视觉未确认**

- 今日概览采用 T4 的共同区域保护并移除重复标题底衬；日期操作仍为至少 48dp，`expandedDayList` 仍只折叠日期导航，摘要、课程及空态切日能力保留。
- 课表页头、日期、节次轴和休息条仅追加区域表面；`sectionWidth`、`rowHeight`、`dateHeight`、`gridHeight`、休息条高度／偏移及课程定位计算未改。几何源码未变不等于设备上网格对齐已验收。
- 电费说明归入对应卡片，指标卡等高；未扩大电费或全局底部 clearance。今日额外 72dp、课表 100dp 和电费既有留白继续保留，末卡实际可达性及底栏合成分别待验。

以下保留实施前页面核查及局部收口边界，不作为当前补丁仍未实施的清单。

**今日页（实施前核查）**

- 当前“全天课程”概览为 Column，不是整块 AppCard；标题的局部 `wallpaperTextSurface()` 与同一 Row 的展开按钮分开绘制，日期导航与摘要在其后。
- 三个日期操作已有最小 48dp 高度，无需再为达到 44dp 而重做。
- `expandedDayList` 只折叠日期导航，不折叠摘要或课程列表；保留这一语义及空态下切日能力。
- 若画面确认割裂，可把概览纳入一个统一保护面，并移除重复标题底衬；不要重复嵌套 AppCard，不改待办／电量独立点击、悬浮菜单、摘要可信度或已结束课程折叠。

**课表页**

- 日期副标题和非当前节的时间直接使用 `ds.sub`。默认暗色已是白色 alpha 0.7；Monet 使用 `onSurfaceVariant`，不能笼统认定所有路径都要提高透明度。
- 午休／晚休使用不透明 `ds.breakBar`，默认暗色是 `#363636`，不是硬编码纯黑，也尚非 SoftGlass。
- 先按截图局部保护日期与节次轴，必要时统一休息条材质；不改节次轴宽、定位、占位及课程网格对齐。

**电费页与底栏收口**

- 既有底部滚动留白：电费 96dp 加系统底部 inset；今日使用骨架 96dp 加 inset，当前整合列表另加 72dp，合计 168dp 加 inset；课表独立 100dp 加 inset。
- 底栏高 56dp，底部悬浮偏移为 `max(系统底部 inset + 8dp, 16dp)`。常规满屏且无键盘时，电费末项按该几何关系有机会滚到栏上；仅凭滚动中透出半行，不能认定留白不足。
- 区分“滚动中正文进入底栏背后”与“滚到底末卡仍不可达”。先测末卡与按钮边界；确有问题才调整局部留白或绘制渐隐，不盲目增大全局 clearance。

**验收**

今日日期折叠语义及摘要／课程常显行为不变；课表小字在明暗交界可读、网格仍对齐；手势／三键导航下电费末卡及操作可完整滚出并点击，无过大空白。底栏背景收口和列表末端可达性分别记录。

依据：[TodayScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/TodayScreen.kt)、[SchedulePanels.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/SchedulePanels.kt)、[ScheduleScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/schedule/ScheduleScreen.kt)、[PowerScreen.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/PowerScreen.kt)、[AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)、[NexioBottomBar.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/nexio/NexioBottomBar.kt)。

## 三、实施批次与验证要求

### 实施批次与当前验收安排

以下原 T1–T6 实施批次、设备动作及恢复情况均为**先前基线记录**；其中 79 套／701 项、2m32s 与 `device-20261206-141210/` 证据不可代替本轮结果。当前源码实施范围和本轮增量的边界见本次状态与第四节。

1. **Batch 1：证据与可达性（T1／T2）**。单跳过、可折叠限高头部及设置专用外部裁切／同步重建已落入源码；设备上记录了登录头部、设置滚动／搜索和子页返回。真实网页二维码与顶栏／正文视觉效果未确认。
2. **Batch 2：转场与语义色（T3／T5）**。互斥透明度策略、必要回退、危险文字映射与测试已落入源码；先前基线双变体策略测试各 6/6、对比度测试各 7/7 通过。录像容器及页面终态存在记录，但逐帧视觉、壁纸实际合成和危险操作页面未确认。
3. **Batch 3：区域材质与局部收口（T4／T6）**。区域保护、电费脚注归卡和课表几何保留已静态核对；设备上验证离线今日页日期折叠及菜单展开／关闭。课表材质视觉、电费真实数据及末卡可达性未确认。

### 基线与协作

- 实施前重新核对分支、HEAD、未提交差异与改动归属；当前主分支并非旧草稿所写的 `feat/settings-20261130-113000`。
- 后续若需以更新后的远端主干为基线，先对比并显式整合当前 T1–T6、既有共享材质／今日页／预览／AI 的源码和测试差异；不能只检出一个纯 `main` 就假定本文已有能力都在其中，更不能覆盖用户改动。
- 本轮在 `fix/consolidate-ui-20261205` 整合五组补丁，收尾期间保持源码冻结。对照 `source-before.json`，18/18 份源码 SHA-256 一致；排除 `.mimosa` 后恰为 18 份源码与 3 份文档共 21 项变更，无暂存或合并冲突。同一工作树的构建、设备操作与文件写入按阶段串行交接。
- 实际依赖以 [nexio-ui/build.gradle.kts](../nexio-ui/build.gradle.kts) 中 SoftGlass 0.1.4 及实际参与编译的库为准；未接入的 `nexio/third_party` 不能作为已生效实现依据。
- 保留独立壁纸／Canvas 安全采样；不要让玻璃组件采样包含自身的祖先 `LayerBackdrop`，防止渲染递归风险。

### 本轮本地验证（2026-12-07）

基于 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本轮壁纸／连接及已有小部件未提交差异，非纯净提交树。

- productionDebug、previewDebug 单测各 81 套、722 项，失败／错误／跳过均为 0。`SchoolLoginFlowTest` 33 项、`SchoolLoginWebTest` 7 项、`TeachingEntryPolicyTest` 5 项、`WallpaperContrastTest` 9 项、`CZeroContrastTest` 10 项、`WidgetPresentationTest` 21 项均通过。
- 最终日志 `call_4e861a5fc4f04a4d8614fdf3f307b5b1-stdout.log`：`BUILD SUCCESSFUL in 27s`，101 个任务中 7 executed / 94 up-to-date；两变体 test 与测试 Kotlin 编译实际执行，主源码 Kotlin 及 package／assemble 为 up-to-date。此前专项双 Debug 构建实际完成，用时 2m47s，六类专项测试各 74 项通过。
- production／preview 设备检查安装版本分别为 55,207,513 bytes、SHA-256 `eee5f1381c53f63bfa4c905fba10052bf066324c04c90db1101d54b0cac9d064` 与 55,144,901 bytes、SHA-256 `300aae2271949f30a3beffb60344397d606a5228858c90688e6ea100386ebf8a`，安装均 `Success`，`materials-restored` 的 `matches` 为 `true`；APK 已 pull 至 `build/gdust-installed-production-20261207-closure.apk`、`build/gdust-installed-preview-20261207-closure.apk`。这些摘要只标识本次设备检查安装版本；同名 build output 在并行更新中已变化，ZIP 比较涉及 `classes18.dex`、`res/layout/preview_power_wide.xml` 和 `resources.arsc`，后续摘要不绑定本次设备记录。交付使用上述固定副本；核对的 9 份关键源码文件 SHA-256 与前次一致。
- 保留失败历史：前两次编译遇到 `TodoWidget` ColorProvider/import 参数错误及 `SchoolLoginFlowTest` 漏声明 `land`，均已最小修复；此前全量 productionDebug 的两个 `WidgetPresentationTest` 断言曾失败。现调整为 1.3 倍字号不增加行数、2 倍字号减少行数并保留预算断言；detail 上限 2 允许 1.3 倍相等、2 倍下降，未改生产小部件预算。最终全量回归如上通过。
- `build/ui-followup-20261207` 中 LIGHT/DARK × soft/liquid/frosted/none 八组 XML、PNG 已完成；12 对同主题宽卡像素比较均有差异，仅证明渲染结果不同，不代表主观透明度观感或可读性通过；`materials-restored` 的 `matches` 为 `true`。
- `connection-actions`、`warm-connection-actions` 只记录完整流程 Activity 启动后返回 Launcher，未捕获各站阶段；不能认定设备完整回退通过。预热后的 `single-online-auth.xml` 显示“学校登录·教务”“切换公网教务入口”“学校统一身份认证”，支持默认校园入口与等待用户人工认证的有限观察。
- 一次设备进程退出为 reason 6，ANR 描述 `bg anr:No response to onStartJob`，归因未定；预热后无新增 ANR，不称为修复。首次 ADB 采集中断；脚本 AIRPLANE 广播被系统拒绝并遇到 ENOBUFS，修正脚本后继续采集。
- Wi-Fi／移动数据由 0 恢复为 1；飞行模式 0（未改变）、字体倍率 1、自动旋转 1、方向 0、1080×2400／420、boot 1 均已回读，Home 后前台为 Launcher。
- 首页图像 Read 为占位、OCR 仅覆盖部分文字与批注；未按图重排。TalkBack、真实账号认证、像素视觉及 shader 折射／色调／边缘光照未验证。

### 先前基线：最终构建与单测回归（2026-12-06）

以下 `BUILD SUCCESSFUL in 2m32s`、79 套／701 项及 `device-20261206-141210/` 均为**先前基线**，历史细节保留，不作为本轮结果。构建命令及历史测试说明只描述先前运行；本轮实际执行统计见上方“本轮本地验证”。上述历史数据未因本次构建而改写。

```bash
gradle --max-workers=1 --no-parallel :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest
gradle --max-workers=1 --no-parallel :app:assembleProductionDebug :app:assemblePreviewDebug
```

重点覆盖 `CZeroContrastTest`、`SettingsNavigationTest`、`SchoolLoginFlowTest`、`SchoolLoginWebTest` 及新增 `ContinuousPageTransitionPolicyTest`；后者已定义透明度互斥和改选／回退等纯策略断言，宿主取消、迟到采集及真实交互仍需运行回归。不要跳过失败项后宣称全量通过。

- 最终日志：`BUILD SUCCESSFUL in 2m32s`；共 101 个任务，34 executed / 10 from cache / 57 up-to-date。
- JUnit 最终统计：productionDebug、previewDebug 各 79 套、701 项，失败 0、错误 0、跳过 0。每个变体中 `LocalMcpServerTest` 为 4/4、`CZeroContrastTest` 为 7/7、`ContinuousPageTransitionPolicyTest` 为 6/6。
- 任务执行边界：两变体单测、单测 Kotlin 编译、Dex 与 package 实际执行；主源码 Kotlin／Java 编译为 `UP-TO-DATE`。不把复用任务写成重新编译，也不将本轮写成仅增量检查。
- APK 安装记录：`device-20261206-141210/binding-installed.json` 记录 production 包 `cn.edu.gdust.suiren.mcptest`、preview 包 `cn.edu.gdust.suiren.preview.mcptest` 安装结果均为 `Success`，两组 `source_sha256`／`installed_sha256` 的 `match` 字段均为 `true`。现有摘要记录与先前实算描述存在未解矛盾，APK 摘要的整体一致性仍待核实；本次未重算摘要，也不据此认定产物发生变化。
- 阶段设备记录：同一证据目录的 `initial-activities.stdout` 显示初始前台为 Launcher，焦点窗口为 `Application Not Responding: com.android.systemui`；`01-settings.xml` 显示“系统界面没有响应”对话框。这是初始 SystemUI ANR 记录，不据此归因于 App，也不作为设置页验收依据。

本轮 [LocalMcpServerTest.kt](../app/src/test/java/com/menglimi/gdust/v2/service/LocalMcpServerTest.kt) 的测试辅助函数按 `Content-Length` 限长读取响应，头部上限 16 KiB、正文上限 1 MiB，收到完整响应后结束读取，避免继续等待 EOF。此前一次 `SocketException` 失败仍保留，根因未确定；本轮该类通过及辅助函数调整均不能证明故障根因已修复。

需要正式交付时，再单独运行 `:app:assembleProductionRelease`，验证最终版本、包名、APK 摘要及证书；签名凭据只用被忽略的本地配置，不写入文档或 Git。构建成功不等于已安装、已升级验证或已发布。

### 设备与视觉证据

本轮预览产物 `previewDebug` 安装成功，摘要 `c546ac131753dbd0d46c7c783b4f3245bfa37ba7e1ef3ecb30272b0707b0faeb` 与 base 一致，大小 55,142,408 bytes。`productionDebug` 大小 55,204,876 bytes、摘要 `9747b0fc1e93bc1d3593a503786767f550f8ecfcf98875c3f112a650bd9d9561`，仅构建、未安装。证据位于 `build/ui-verification-20261206/`：02–11 XML 与 01 PNG。

- 今日按钮 `clickable=true`；按坐标展开“学校公告”“全部校园服务”，Back 后返回折叠入口。
- 搜索 `GitHub` → “关于与更新” → Back，返回空查询的目录。
- 提醒 → 权限页 → 旋转后状态保留 → 恢复竖屏 → 学习通通知读取系统设置 → 返回出现“已重新检查”提示 → Back，提醒分类回读通过。
- `12-today-dark-large.xml` 记录 1.3 倍字体、深色 soft／demo 今日页，服务摘要和长课程名进入多行文本节点，菜单仍是可点击按钮；仅属语义树与布局边界证据，不证明实际像素无裁切。
- 最终恢复时实例已离线；重新启动同一测试 AVD 后读回字体 1.0、自动旋转 1、旋转方向 0，物理 1080×2400／密度 420、无 override，boot 为 1，Home 后前台为 Launcher。本轮修改的字体和旋转已恢复；未重新执行导航矩阵，不声称未保存系统值已恢复。
- 图像 `Read` 仍为占位结果，实际像素视觉未确认；TalkBack 未验、未实际授权、业务未验。静态模型不包含 shader 折射、色调及边缘光照。

### 先前基线：设备与视觉证据（`device-20261206-141210/`）

以下整块均为先前设备基线记录，历史细节原样保留，不代表本轮新增设备验证。

| 项目 | 先前基线可证结果 | 未覆盖与限制 |
| --- | --- | --- |
| T1 登录头部 | `final-check/10-login-portrait.xml`、`11-login-before-window.xml` 与 `12-login-landscape.xml` 分别记录竖屏／横屏；头部均为 y=63–328、高 265px，导出节点中各仅有一个“跳过门户”入口 | 页面仍有“查看错误”；XML 未暴露 WebView bounds，不能将头部余高当作其实际边界。真实网页、二维码四边留白、登录／扫码、软键盘及大字号未确认 |
| T2 设置 | `closure/settings-actions.json` 记录启动设置、滚动、输入 `AI`、两次 Back 清空搜索并恢复八分类、点击关于；`settings-return-actions.json` 记录从“关于与更新”返回空搜索的设置目录 | 首轮脚本将关于标题精确匹配为“关于”，因此断言失败；原始日志及 actions 保留，实际页面标题和当前版本内容由补验确认。限定动作通过不证明顶栏无叠影、键盘合成或所有分类导航通过 |
| T3 生产宿主 | `final-check/08-production-schedule.xml` 与 `09-production-after-switch.xml` 为生产包课表／设置终态；`production-transition.mp4` 容器时长约 14.73 秒 | 当前工具未呈现录像画面，不能确认完整解码、逐帧互斥、黑帧、连续改选或帧耗时。预览 launcher 不经过生产宿主，不能替代该项 |
| T4／T6 今日与课表 | `closure/today-actions.json` 及 `t4-dates-collapsed.xml` 记录日期收起后摘要保留；`menu-pointer-actions.json` 记录按图标坐标点击后显示“学校公告”“全部校园服务”，Back 后恢复折叠入口。另有离线课表、长课名语义快照 | 今日与课表数据为离线 fixture；区域材质、文字裁切、网格对齐和末项命中未确认。菜单图标及祖先未暴露 `clickable=true`，语义点击辅助函数在发出点击前失败；后续指针操作通过不证明 TalkBack 可操作。浮动入口 bounds 与课程卡片交叠，尚不能判断实际遮字或误触 |
| T5 危险文字 | 两变体 `CZeroContrastTest` 各 7/7，支持默认／Monet 的静态令牌对比度目标 | 当前设备记录未覆盖实际危险操作文案与红壁纸／玻璃合成，不能据此给出危险操作页面视觉通过结论 |
| T4／T6 电费说明 | 源码已将估算与采样说明分别归入指标卡和“查询预设”卡 | 缺少绑定／缓存数据，真实 `PowerScreen` 说明、指标等高及末卡可达性未验；preview 的电量占位页不覆盖该实现 |

最终恢复见 `closure/restored-state.json`、`restore-actions.json` 与 `final-home.xml`。2026-12-06 16:01:25+08:00 回读的九项设置与 `initial-state.json` 全部相等：自动旋转 1、用户旋转 0、字体倍率 1.0、三项动画倍率 1.0、飞行模式 1、Wi-Fi 0、移动数据 0；分辨率为物理 1080×2400、密度 420，均无 override，`settings_match` 与 `display_match` 为 `true`，boot 为 1。服务查询确认飞行模式开启、Wi-Fi 关闭；`svc data disable` 退出 0，telephony 为 `mDataConnectionState=-1`。本镜像没有只读的 `cmd phone data get`，不将该断开状态冒充独立移动数据开关查询。Home 后前台为 Launcher，竖屏快照吻合；设备操作结束，模拟器保持运行。初始未保存深浅模式、应用主题或时钟，不声称恢复这些值。

图片读取返回“已移除图片”、视频输入不受支持，视觉代理亦因供应商格式不支持而失败，故本轮视觉未确认。初始 Launcher 已有 SystemUI ANR，相关失败记录保留，不能据此归因于 gdust，也不能宣布系统根因已修复。

后续验收仍需满足：

- 将源码基线、当前源码 diff、构建 APK 与实际安装 APK 摘要绑定；发现差异后先确认是哪份文件变更，不把修改时间当作源码身份的充分证明。
- 覆盖纯色浅／深、暗／亮／花壁纸、四档材质，另抽查低 dim/blur、窄屏、大字号、键盘及两类系统导航方式。按模块缩小组合，避免将局部预览冒充全页面矩阵。
- 登录页要有实际页面与二维码完整边界；设置页要有首帧、滚动及子页；转场要分别有 Tab、设置路由及连续切换中间帧；今日／课表／电费／待办要有文字与末项操作检查。
- 离线 fixture 可验布局与回调，不证明真实登录、扫码、校园数据、联网服务或后台送达。真实认证仅在明确授权及用户参与下验证，不绕过验证码或风控。
- 参数投递、语义树、像素差异、日志和人眼视觉是不同层面的证据。工具无法显示画面时明确记录“视觉未确认”，不写形状、裁切或可读性已通过。

### 交付与清单同步

按 [AGENTS.md](../AGENTS.md) 同步 [FEATURES_AND_APIS.md](FEATURES_AND_APIS.md) 的日期、基线、条目及维护记录。实际提交／PR 需在用户授权范围内执行，并按 [PR 模板](../.github/pull_request_template.md) 填写变更与验证范围。

本文记录 **12 月 6 日原 T1–T6 及双变体 80 套／707 项测试、Debug 构建、preview 安装和限定设备动作均为历史结果**；这些记录不替代 12 月 7 日当前整合树结果。当前源码契约、722 项双变体全量回归、专项统计和 APK 安装摘要见上方“本轮本地验证”。12 月 6 日记录仍是历史结果；当前连接观察有严格边界，八组材质结果与设备状态见本轮记录。首页结构未改，参考图视觉未确认。当前改动未提交、未推送、未发布。

---

## 四、2026-12-06 历史增量：语义文字与壁纸护栏

### 已实施

- `Ds.accentText`、`Ds.successText` 为 lazy 语义文字色；图形用途的原 `accent`／`success` 保持不变。`readableSemanticText(foreground, surfaces: List<Color>, ...)` 使用 HCT tone 候选，对多个目标表面检查 4.5:1：原色对全部目标表面达标时保留原色；需调整时先以 card 6 为目标，若无解再以 4.5 为目标。仍无可行解时返回 best effort，**不保证**全部表面达到 4.5:1。`danger` 使用同一护栏；图形色及按钮颜色／白字逻辑不变。
- 壁纸 scrim 按主题使用黑色或白色；活跃壁纸下加入静态合成底衬护栏。该模型不包含实际 shader 合成，不能当作最终像素对比度保证。
- `WallpaperContrastTest`（3 项）与 `CZeroContrastTest`（10 项）在 productionDebug、previewDebug 各自通过。
- 菜单入口与双指标单按钮节点语义、服务摘要及长课程换行、设置搜索／关于页返回时清除 query、category、openSection 与 focus 状态均已实施。

### 剩余与证据边界

- 全局 `disabledOnSurface` 对比度护栏、额外壁纸平均亮度采样尚未实施；不能宣称全矩阵均保持对比度合格。
- 静态模型未包含 shader；本轮图像读取仍为占位结果，实际像素视觉未确认。TalkBack 未验、未实际授权、真实业务未验。1.3 倍字号仅检查了今日语义树；本轮字体与旋转恢复、显示参数及 Launcher 终态已读回，详见设备证据段。
- 本轮验证：productionDebug 与 previewDebug 各 80 套／707 项全通过；Debug 构建 1m37s，101 个任务中 21 executed、80 up-to-date。两个变体的主 Kotlin 与测试实际执行，Java 编译任务复用。设备证据及本轮可证范围见上文。

### 先前基线（仅作历史记录）

原 T1–T6、79 套／701 项、2m32s 以及 `device-20261206-141210/` 整块均为先前基线；历史细节保留，不代表本轮结果。
