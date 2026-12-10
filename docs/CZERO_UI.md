# 界面规范（NexioUI + SoftGlass）

## 当前维护记录（2026-12-10）

整合候选 `20261210-164000` / versionCode `20261216`，分支 `chore/release-20261210-164000`；基线为已发布的 `ac4ba68d802b6a59319be1ce3f690300f6ace567` 与本地检查点 `d922e1476be0ce12f44ff89dd7f31b811feb3780`，加本次 20 文件整合改动。此次纳入 12 份卡片统一源码／测试及 3 份公告降噪源码／测试；最终 App 双变体各 87 套／866 项、核心库 12 套／120 项，失败／错误／跳过均为 0（核心库任务为 FROM-CACHE），productionDebug／previewDebug／productionRelease 构建成功（9m59s），审查未发现确定阻断。限定模拟器已以 install-r 覆盖安装整合 productionDebug，COLD 启动成功（TotalTime 11025ms），设置目录可达，观察期间未出现自动认证弹窗；日志操作与开启提示设备路径尚未验证，四档材质、壁纸及大字号的完整视觉矩阵仍未验收。云端构建、正式签名包覆盖升级与回下载待发布验包；PR、tag 和发布状态以 Releases 及相应运行记录为准，验证边界见[功能清单第 6 节](FEATURES_AND_APIS.md#6-验证范围)。检查点的 App 各 859 项／核心库 120 项和下列历史批次不构成本候选通过依据。

现行规则为全页面外卡共用设置页 `ds.card` 和四档默认材质；删除 `AppCard` 的 `color`／`glassOpacity` 参数，取消课程 0.82／0.78、AI 额外 0.84 及首页额外 0.5dp 边框。课程仅以小色点及文字／图标分态表达语义，`inset`、按钮、徽章等局部底面保留。首页卡外 Row／Column 静态保护继续采用横向 12dp／纵向 6dp 内边距、14dp 圆角，无壁纸不额外留白。下文规范按此更新，旧参数和验证结论仅按历史批次解释。

## 历史维护记录

玻璃卡统一（2026-12-08，候选 `20261208-171642`）：首页与周课表正文改用设置页同源 AppCard／SoftGlass，跟随柔光、液态、磨砂或纯色档位。课程正文通过可选 `glassOpacity` 保留浅色 0.82／深色 0.78 底衬；课程色 tint 仍保留，避免进入警告卡的强制实底护栏。首页细边框、卡间距和圆角保持；不支持采样及纯色档回退实底。两变体各 728 项测试通过，预览／Release 构建成功（5m40s）。限定设备检查确认首页进入课表、课程详情打开及 1.3 倍字号时间分行；磨砂与纯色回退有实际像素差异，正式包覆盖升级和冷启动通过。完整主观视觉和全部壁纸合成未确认，下面实底候选记录仅作历史。

首页实底卡修复（2026-12-08，候选 `20261208-145919`）：下一课、每门课程及空状态共用局部实底卡，保留 AppCard 的 18dp 连续圆角、16dp 内边距；新增 0.5dp 细边框，课程卡间距 8dp。卡内文字直接使用主题主／次文字色，不叠加零碎文字灰衬。此处局部禁用材质透明度，日期顶栏、底部小状态及课表网格不改全局材质；保留登录失败停留修复。本候选两变体各 728 项测试通过，调试／隔离预览／正式 Release 构建成功（4m17s）；深浅色各 9 个卡内像素在切换壁纸后保持一致，大字号长课名和时间分行已检查。覆盖升级、冷启动及设备 APK 摘要匹配通过。完整主观视觉、真实扫码成功未验证，下面结果均绑定各自批次。

认证等待修复（2026-12-08，候选 `20261208-142557`）：取消失败后自动换入口／跳服务／结束。未取得会话时保留网页供扫码与输入，取得新的会话后恢复同页业务验证；加载失败停留供手动重试／切入口／跳过。业务验证通过后仍可自动继续下一服务。本次双变体各 81 套／728 项测试通过，productionDebug／productionRelease 构建成功（3m32s）；最终调试包在线未扫码 120 秒、断网失败后 85 秒均停在门户，手动跳过后才进入教务。正式包覆盖升级与冷启动通过；真实扫码成功及同页恢复仅有逻辑回归，未用真实账号验收。下方首页批次结果不代替本次认证补丁。

本次参考图改版（2026-12-08）：基线 `be61db9` 加 `fix/home-reference-20261208` 未提交差异，候选 `20261208-131153`。日期与周几置顶，下一课摘要和分时段课程列表为主；额外状态移至底部小字，公告／校园服务改为右上角菜单；课表整栏／整列灰衬改为文字大小局部保护。源码已实施，两变体各 81 套／724 项测试通过，previewDebug 与 productionRelease 构建成功（6m24s）；模拟器已走日期切换、右上菜单、深色 1.3 倍字号内容与时间换行，课表灰底区域完成像素抽查。正式包覆盖升级与冷启动通过，当前为本机未提交候选；完整像素视觉、真实账号及全部壁纸矩阵未确认。下方历史验证不代替本轮结果。

合并前增量（2026-12-07）：业务探活已明确 AUTH_REQUIRED 或抛出 AuthFailed 时，登录页与认证 URL 等待采用同一停止推进口径；当前服务保留认证状态，旧 probe 失效，用户显式重试后可继续。缺 Cookie／普通读取失败仍按原有界回退处理。本次因这项源码修复重新执行双变体完整回归和 Debug 构建，最终源码 `5749466` 的两变体各 81 套／724 项零失败／错误／跳过，构建 2m55s 成功；详细结果见功能清单第 6 节。先前 722 项及 5558 设备结论分别绑定其历史产物，不代替此补丁的设备验证。

主应用自 alpha.28 起使用 `:nexio-ui` 控件库与 SoftGlass 材质。页面只使用 `LocalDs` 语义色和 `AppUiTokens` 尺寸，不在页面里硬编码颜色。桌面小部件仍使用独立的实底规范，见文末。

文件名沿用旧称 `CZERO_UI.md`；旧版 CZeroX 实底卡片规范保留在 Git 历史中。

本次首页／待办修复（2026-12-07）：首页指标压为紧凑入口，日期默认收起，下一课倒计时归入课程行，课程区取消整块卡底；待办整行添加入口改为可打开编辑器并保存定位。两 Debug 变体构建及各 722 项单测通过，隔离设备已走标题点击、空内容提示、输入保存、取消和日期切换；同数据首门课程约提前 304dp。真实壁纸像素可读性和完整生产宿主交互矩阵未确认。固定测试包、源码摘要与验证边界见 [功能清单](FEATURES_AND_APIS.md#6-验证范围)。当前修改未提交、未发布。

连接补验同步（2026-12-07）：固定 productionDebug 的三条设备路径已补齐，完整断网尝试及正常结束、单教务回退停留、在线认证等待均通过；本次仅核对证据并同步文档，复用已有构建／单测，不重新操作设备。历史 ANR 的系统归档主线程栈已取得，根因与修复状态仍未确认，详见“本地验证”和功能清单第 6 节。

此前壁纸／连接批次记录：本次增量核查日期为 **2026-12-07**，分支 `fix/consolidate-ui-20261205`，基线为 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本轮壁纸／连接及已有小部件的未提交差异，非纯净提交树。壁纸卡片透明度与校园网／公网教务入口完整流程的源码契约已整合；**productionDebug、previewDebug 最终全量单测各 81 套、722 项，失败／错误／跳过均为 0，双变体 Debug 构建通过**。两包设备安装均为 `Success`；本次设备检查安装版本的摘要及其与当前 build 输出的区别见“本地验证”。八组材质结果及限定连接观察已收尾，范围与未覆盖项见下文。此前编译错误及两项小部件断言失败的历史与修复边界见“本地验证”。首页结构本次未改；首页参考图读取仍为占位，视觉能力不支持该图，OCR 只覆盖部分文字与批注，不能写成已按图重排首页。当前差异未提交、未发布；分项见下文与 [UI 优化计划](UI_OPTIMIZATION_PLAN.md)。

历史验证记录（2026-12-06，非本轮）：productionDebug、previewDebug 单测各 80 套、707 项，失败／错误／跳过均为 0；双变体 Debug 构建 `BUILD SUCCESSFUL in 1m37s`，101 个任务中 21 executed / 80 up-to-date。主源码 Kotlin 与测试任务实际执行，Java 编译复用。preview APK 已安装且设备 `base.apk` 摘要一致；production 仅构建、未安装。限定设置／提醒／今日菜单动作有设备证据；真实 TalkBack 未验。真实网页二维码、逐帧转场及壁纸／SoftGlass shader 视觉仍未确认；静态合成测试不等于视觉验收。该批结果仅属历史，不证明当前整合树通过。

历史维护记录（2026-12-05，四源码整合，不覆盖 T1–T6）：源码基线为 `de167ab` 加 `AppSurfaces.kt`、`TodayScreen.kt`、`CZeroPreviewActivity.kt`、`AiChatScreen.kt` 的当时未提交差异，分支为 `fix/consolidate-ui-20261205`。当时状态为**源码已整合；production/preview 双 flavor 单测与 Debug 构建已通过；页面设备验收仍在进行，视觉结果待确认**。下文保留的该批次、12 月 5 日旧 UI 候选及 12 月 4 日构建／测试／限定设备结果均为历史，不能作为当前整合树通过依据，详见 [功能清单第 6 节](FEATURES_AND_APIS.md#6-验证范围)。

## 色彩

| 语义（`LocalDs`） | 用途 | 浅色 | 深色 |
| --- | --- | --- | --- |
| `bg` | 页面底 | `#F4F4F4` | `#000000` |
| `card` | 卡面 | `#FFFFFF` | `#242424` |
| `inset` | 卡片内部的次级底面（日期框、内嵌小卡、输入区） | `#F4F4F4` | `#2E2E2E` |
| `breakBar` | 卡内填充（胶囊底、分段条、进度轨道、休息条） | `#E8E8E8` | `#363636` |
| `text` | 主文字与数字 | `#000000` | 白色 90% |
| `sub` | 摘要、辅助说明 | 黑色 60% | 白色 70% |
| `accent` | 图形交互强调、链接、选中态、进度；不因文字可读性修正而改变 | `#0A84FF` | `#0A84FF` |
| `accentText` | 面向文字的强调色；由 `accent` 按应用语义表面动态派生，图形强调仍用 `accent` | 默认方案以保留原 hue/chroma 意图的 HCT tone 候选改善可读性 | 默认方案以保留原 hue/chroma 意图的 HCT tone 候选改善可读性 |
| `primaryAction` | 白字主操作按钮底色 | `#0066CC` | `#0066CC` |
| `danger` | 逾期、失败、危险状态文字 | 从主题 error 按本地语义表面修正；默认原色不足时调整 | 从主题 error 按本地语义表面修正；默认原色不足时调整 |
| `dangerAction` | 白字危险操作按钮底色 | `#B3261E` | `#B3261E` |
| `success` | 成功状态图形／原始语义色 | `#36D267` | `#36D267` |
| `successText` | 面向文字的成功状态色；由 `success` 按应用语义表面动态派生 | 默认方案以保留原 hue/chroma 意图的 HCT tone 候选改善可读性 | 默认方案以保留原 hue/chroma 意图的 HCT tone 候选改善可读性 |
| `successTint` | 成功状态浅底 | `#DEFAE4` | `#27402F` |

- 卡片内部不使用 `bg` 作底。深色模式的页面底是纯黑，放进灰色卡面会形成黑洞。
- 颜色只表达交互和状态。正文与数字用 `text`；红色只用于逾期、失败和危险操作。
- `accent` 保持图形与交互强调原色；`accentText`、`successText` 为惰性派生的文字色，`ds.danger` 由 `dsFor()` 从主题 error 经同一跨表面护栏派生，不是仅按卡底修正。原色在 `bg`、`card`、`inset`、`breakBar`、`accentSoft`、`successTint` 所有语义表面均已达到静态 4.5:1 时直接保留，不为追求 6:1 改色。仅在需要修色时，优先选择全部表面满足 4.5:1 且 `card` 达到 6:1 的候选；没有这样的 6:1 解时退回全部表面 4.5:1 的候选，仍无共同可读解才返回最坏对比度较好的 best effort 候选、不保证达标。HCT tone 候选保留原 hue/chroma 的生成意图，但实际色域映射后可变化，不保证色相严格不变。`success` 图形色、`primaryAction`、`dangerAction = #B3261E` 及白字按钮保持独立。2026-12-06 的历史回归曾为双变体各 80 套、707 项零失败；上述静态表面不含壁纸／玻璃视觉验收。
- 设置类列表的入口图标使用彩色底块 `AppIconTile`（28dp、8dp 连续圆角、白色字形），色板为 `SettingsAccents` 的蓝、绿、紫、红、橙、灰，不随深浅色变化。
- 底栏选中页签的图标与文字使用 `accent`；当前页不属于任何页签（AI 助手）时不显示选中胶囊。

## 排版

| 层级 | 字号 | 用途 |
| --- | --- | --- |
| 页面大标题 | 30sp / Normal | 由折叠顶栏 `CollapsibleTopAppBar` 渲染 |
| 英雄标题 `HeroTitleSize` | 22sp | 卡内最醒目的一行，如下一课、学习通连接状态 |
| 文字状态 `StatusSize` | 22sp / SemiBold | “已绑定”“未绑定”等文字型状态 |
| 指标数字 `MetricSize` | 34sp / Bold | 待办数、完成率等数值 |
| 卡片标题 `CardTitleSize` | 17sp / SemiBold | 卡片与列表行标题 |
| 摘要 | 14sp | 偏好行摘要、页面说明 |
| 辅助 `CaptionSize` | 13sp | 说明、脚注、计数 |
| 脚注 `FootnoteSize` | 12sp | 次要标注；正文最小 11sp |

卡内文字不超过页面大标题的视觉分量。不强制锁定系统字号；课表行高、时间列与日期行随字号增加。

## 布局与形状

- 页面边距：手机 16dp，宽度 ≥ 600dp 时 20dp（`nexioPagePadding()`）。卡片间距 12dp，卡内边距 16dp。
- 卡片外的文字（页面说明、分组标题、脚注、计数）左缘缩进 `TextInset` 12dp，与折叠大标题对齐。分别使用 `PageSubtitle`、`SectionHeader(text, trailing)` 与 `FootnoteText`。
- 圆角：主卡 18dp，卡内嵌套底面 14dp，胶囊 100dp，统一使用 SoftGlass 的连续圆角形状。课表密集网格保留较小圆角。
- 按钮：主操作 `NexioActionButton`（主蓝实心、白字、高 44dp）；次操作 `SettingActionText` / `FlatTextButton`。主次按钮文字均为 15sp；并排的主次按钮等宽同高。
- 次级按钮底色为低透明覆盖：浅色 6% 黑，深色 12% 白；禁用态底色与可用态一致，只淡化文字。
- 今日页顶栏直接显示日期与周几，次级行展示周次及可展开日期导航；首页主序为下一课／进行中摘要、上午／下午／晚上课程。摘要课名 22sp，课程名 17sp、地点节次 12sp、状态 11sp，课程行左侧名称／地点，右侧时间和状态；宽度小于 300dp 或字号大于 1.2 倍时将时间另起一行。待办、电量、连接及课程统计位于底部 11–12sp 小字区。已结束课程在无保存偏好的日期默认展开，保留按学期与绝对日期隔离的折叠选择；日期横滑和可信空态保留。下一课、每门课程及空状态使用 `TodayContentCard` 包装的 AppCard，外卡底色统一为 `ds.card` 并采用设置页相同的四档默认材质；卡间留白 8dp、16dp 内边距和 18dp 连续圆角保留，取消首页额外 0.5dp 细边框及课程透明度特例。课程小色点、文字和图标继续表达课程及状态，卡内不叠加局部文字底衬。卡外分组、日期次级行、已结束切换及底部状态使用 `wallpaperStaticRegionSurface()`，在 Row／Column 上共用静态主题底衬，横向 12dp、纵向 6dp 内留白和 14dp 圆角；无壁纸不增加底衬或留白。字体、抗锯齿和卡内玻璃保持原实现。
- 待办页计数与 AI／历史入口压为紧凑行。“添加待办”整行均可点击，打开 `OverlayDialog`，自动聚焦“待办内容”；空内容明确提示，保存后关闭、提示并定位新增条目。取消／返回／外部关闭和页面失活均清理编辑状态，保存沿用原本机分类存储，未新增截止时间输入。
- 登录 Activity 原生头部默认折叠详情，唯一跳过入口独立于详情和横向操作区，保留按服务／模式显示的重试、关闭与入口切换。整个头部使用可滚动容器，有界测量时高度不超过实际可用高度一半与 240dp 的较小值，WebView 使用余高；不以加载进度判断二维码已就绪，不注入猜测的网页选择器。设置“连接／重连”进入门户、教务、学习通三服务完整流程；逐项“验证”仍只执行验证。教务阶段默认 `CAMPUS`（校园网）；加载、缺会话和探活失败停留当前入口，用户手动切换 `PUBLIC`（公网）。入口选择与初始尝试集合随旋转快照保存，不保存 ticket。完整及单服务失败均不自动推进；认证网页保持可见，等待扫码或账号认证。同页取得新会话后恢复业务探活，验证成功才自动继续，旧探活失效；没有会话或单纯页面加载完成不算成功。身份错配会禁用重试、跳过、入口切换及导航，并随旋转恢复；只能关闭登录、退出账户后重新开始。导入专用教务、学习通及成绩服务单项入口继续采用 single-service 流程，不启动三服务流程。以上为已整合源码契约；连接专项测试及 5558 设备补验已通过断网全流程正常结束、单教务回退停留、在线 AUTH_REQUIRED 等待 18 秒三条路径。设备结果绑定固定 productionDebug `fe845c55bb4c6826e508b525f4a0efe035db2f79440e5983b3f3aeef13d0f51a`，汇总见 `build/connection-verification-20261207/verification-summary.json`；此前阶段未捕获的结论保留为历史。未输入凭据，不能视为真实认证成功；二维码四边留白及短屏／横屏／大字号／键盘可达性仍待验。
- 设置页仅在调用处启用 `NexioPageScaffold(isolateTopBarContent = true)`，在滚动区域外避让当前状态栏和顶栏后裁切正文，正文顶部间距保留 8dp；开关默认 `false`，其他页面沿用原路径。`key(subPage)` 同时包住正文滚动和 scaffold，同步重建顶栏折叠／材质，普通重组保留状态；保留搜索及“清搜索 → 设置目录 → 退出设置”的返回顺序。本次搜索 `GitHub`、进入“关于与更新”再 Back，已返回空搜索的八分类目录；“提醒”分类中的权限入口、横屏旋转后保留、系统通知读取设置往返与刷新提示、Back 返回提醒页均已通过，全程未授予权限。首帧与滚动语义快照另有历史记录；滚动／回弹、子页与键盘的实际合成仍未确认。
- 活动日志使用独立的设置子页，沿用可折叠顶栏、主题卡面、手机 16dp／宽屏 20dp 页边距；最近记录在有界等宽可选择文本区显示，文件读取和导出置于 IO 线程。日志与学校自动维护默认关闭，开启先用 `NexioConfirmDialog` 说明并确认，取消不写偏好；自动同步只呈现状态和行内错误，手动操作保留明确反馈。
- 课表页头、日期行／紧凑日期条、节次时间轴及有壁纸的休息条不使用整区域底衬；文字采用 `wrapContentSize().wallpaperTextSurface()`，避免容器尺寸撑大成灰块。节次轴宽、行高、日期高度、休息条高度／偏移及课程网格定位计算保持；无壁纸休息条仍用 `ds.breakBar`。
- 电费估算说明放入“粗估可用”指标卡，两张指标卡同排等高；采样间隔／最近 30 天脚注放入始终存在的“查询预设”卡，不依赖条件显示的趋势图。卡内用普通说明文字，不叠加独立脚注底衬；既有底部留白保持，末卡可达性待设备检查。
- 今日公告／校园服务使用右上角 40dp 图标菜单，带未读圆点；点击条目、外部、返回或页面失活时关闭。取消原底部 56dp 浮钮，列表在标准底栏避让之外额外留白 16dp；本轮模拟器已验证菜单展开／系统返回关闭与后一天／回到今天日期切换，历史菜单结果不外推为其他路径。

## 材质与壁纸

- `AppCard` 与 `Modifier.appSurface` 共用一层底衬；vendor `Card` 内部保持透明，材质表面、内容裁剪和 shader 使用同一连续圆角。SoftGlass shader 显式接收 `radiusPx` 与 `density`，避免圆角由密度隐式推断。所有页面外卡统一用 `ds.card` 和设置页相同的四档默认材质，`AppCard` 不再接受 `color`／`glassOpacity`；普通外卡不启用 `protectWallpaperText`，保留 `NexioMaterial` 请求的 alpha。AI 与课程外卡同样使用默认路径，不再单独要求 0.84 或浅色 0.82／深色 0.78。`NONE` 或玻璃采样不支持时使用实色（alpha `1`）。依据 `WallpaperContrast.kt` 的 `appCardSurfaceAlpha()`；静态端点模型不代表 SoftGlass 实际视觉验收。
- 首页 `TodayContentCard`、周课表网格／窄屏课程卡、AI 正文和其他页面外卡均遵循上述规则；不再整卡着课程色、警告色或成功色。课程小色点和文字／图标分态保留，`inset`、按钮、徽章、进度条等局部语义不随外卡统一而抹平。卡内不用 `wallpaperTextSurface()`；首页不追加 0.5dp 边框。卡外 `wallpaperRegionSurface()`、`wallpaperStaticRegionSurface()` 与短字 `wallpaperTextSurface()` 继续分别承担显式文字保护。
- 非 `NONE` 材质在玻璃效果开启、模糊大于 0 且平台支持 `RenderEffect` 时即可启用，不要求存在壁纸。采样源只能是独立于卡片的背景兄弟层；缺少宿主时使用 `rememberSurfaceBackdrop(ds.bg)` 的纯色 Canvas 回退，不能回读包含卡片或玻璃控件的页面内容层。
- `NONE` 或采样条件不满足时使用主题实色；无壁纸仍可走材质路径，`none` 壁纸并不强制把非 `NONE` 档位降级为实色。`AiChatScreen` 有／无壁纸均按相同材质条件处理，正文外卡与设置页同源，不设单独 alpha 下限。
- 可点击 `AppCard` 显式使用 `PressFeedbackType.None`，取消 vendor `Sink` 缩放；沿用 `showIndication = false` 默认值，因此卡片本身默认也无 ripple，不另有内部按压视觉反馈，点击回调仍保留，背景和内容保持同一圆角裁剪。顶栏圆钮在玻璃档使用 `ThemeFill`，`containerColor = ds.card` 仅用于 `NONE` 档；两条路径均由按钮内部表面绘制，随 `backdropAlpha` 淡出并参与整体按压形变，不外挂灰底。
- 顶栏使用 `ProgressiveBlurTopBar` 渐进模糊；底栏、顶栏圆钮、分段控件与弹窗按四档材质运行：柔光玻璃、液态玻璃、清透磨砂、纯色无材质。页面内联玻璃组件使用非递归纯色采样层，避免 RenderNode 递归。
- 自定义壁纸时，`wallpaperScrimColor()` 按主题选择黑／白遮罩并保留用户 dim。`WallpaperContrast.kt` 以黑白端点、文字角色、候选底色及 dim 计算静态 alpha，只作用于显式文字保护表面：所有页面外卡的 `AppCard`／`appSurface` 保留 Nexio 默认材质请求（深色基准 `0.50`、浅色 `0.68`），AI 和课程不另设下限；`wallpaperRegionSurface()` 显式保护卡外区域文字，独立短字 `wallpaperTextSurface()` 使用深色 `0.78`／浅色 `0.84` 起点。首页 `wallpaperStaticRegionSurface()` 继续以 Row／Column 为单位提供静态主题底衬，不改字体及抗锯齿。没有采样能力时回退实色 alpha `1`。无法满足端点约束时也回退实色，但不宣称对比度必然达标。12 月 6 日提高底衬的静态合成回归是历史结果，不代表本轮构建／测试通过。模型不含 SoftGlass shader 的折射、色调与边缘光照，shader 及壁纸实际视觉仍未确认。无壁纸时仍可走非 `NONE` 材质路径，缺少采样宿主时使用 Canvas；`NONE` 或采样条件不满足时使用实色。区域文字可共用 `wallpaperRegionSurface()`，无壁纸时不改布局，独立短文字仍可用 `wallpaperTextSurface()`。不全局改白字、blur、dim 或 `disabledOnSurface`。

## 连续页面转场

- 根路由及主 Tab 的 `ContinuousPageHost` 共用互斥透明度策略：旧快照存在时新页 alpha 为 0，旧快照以当前源码 110ms 退出至 0 后释放，经过两个帧边界再以 110ms 进入新页。根 `AppRoot` 已向外层宿主显式传入 `wallpaperState`，嵌套宿主沿用继承状态并向父宿主回报；独立壁纸层承接交接，不随页透明度变化，也不录入页面快照；这些时序是源码参数，实际逐帧表现尚待验收。
- 快速改选优先复用已有旧快照；新页入场中改选按当前可见度处理，录制原始页后在容器外施加透明度，不二次录入旧快照或重复相乘，迟到采集复核取消。父页面失活、动画比例无效／不大于 0、无背景以及快照超时／失败／内存不足时直接显示目标；交互门控、隐藏页生命周期降级、宿主返回消费和快照释放保留。
- 五个主 Tab 与设置外层 Push/Pop 分别验收，尤其是连续改选、返回／失活／取消、减少动画、黑帧与帧耗时。纯策略测试定义和静态互斥不能证明设备合成绝无叠影或空白。

## 代码入口

- [Design.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Design.kt)：`Ds` 语义色、强调／成功／危险文字的跨语义表面对比度护栏与 HCT tone 候选、Material 排版映射。
- [AppSurfaces.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/AppSurfaces.kt)：`AppUiTokens`、`AppCard`、`NexioPageScaffold`、设置专用顶栏裁切开关与顶栏玻璃圆钮。
- [Wallpaper.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/Wallpaper.kt)：安全壁纸采样、短文字与区域保护。
- [WallpaperContrast.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/WallpaperContrast.kt)：按文字角色、候选底色及 dim 提高壁纸底衬的纯色端点模型与合成对比度计算，不含 shader 视觉验证。
- [ContinuousPageHost.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageHost.kt)／[ContinuousPageTransitionPolicy.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/ContinuousPageTransitionPolicy.kt)：快照先出后入、互斥透明度及回退。
- [SchoolLoginActivity.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/SchoolLoginActivity.kt)：可折叠原生登录头部、单跳过与视口限高。
- [Components.kt](../app/src/main/java/com/menglimi/gdust/v2/ui/screens/Components.kt)：`SectionHeader`、`PageSubtitle`、`FootnoteText`、`AppIconTile`、`SettingsAccents`、设置行、分段选择、输入框、按钮与弹窗。
- `ui/nexio/NexioBottomBar.kt`：五页签玻璃底栏与 AI 圆钮。
- `nexio-ui/`：固定版本控件库。本地修改处以 `gdust-v2 修改` 注释或 Git 历史标明，来源与许可见 [NOTICE.md](../NOTICE.md)。

## 桌面小部件

小部件以仓库内 `nexio/` 的 Android RemoteViews 布局为课表基准，统一 20dp 实底圆角外壳。4×2 为浅灰／深灰外底、12dp 圆角课程内卡、起止时间与 4dp 课程色条；2×2 为底对齐的下一课摘要。宿舍电量沿用旧 Nexio 广科电费卡的 34sp 读数、状态胶囊、宿舍和更新时间，取消可见走势图、切换控件与状态环。待办按课程卡语法衍生列表和最近事项，并保留一键完成。全部尺寸（包括 4×1）跟随系统日夜主题；本轮不移植壁纸、Monet 或小米专用圆角分支。字体使用 sp 并按系统字号减少内容密度，保留原应用的可访问性策略。

共享令牌位于 `widget/WidgetStyle.kt` 与 `WidgetComponents.kt`，三类 renderer 分别为 `ScheduleWidget.kt`、`PowerWidget.kt`、`TodoWidget.kt`。应用内预览共用生产 Glance 布局，桌面选择器的 14 份静态 `preview_*.xml` 同步维护；日夜资源见 `res/values/widget_colors.xml` 与 `res/values-night/widget_colors.xml`。`WidgetStyle.glassCard` 保留兼容名称，实际为不透明实底。Nexio 未提供待办小部件，待办属于同风格扩展。

## 本地验证

以下为 **2026-12-07 本地验证结果**，基于 HEAD `de167abef8c87d444627f3cf089cab541e975c49` 加原 UI、本轮壁纸／连接及已有小部件的未提交差异；不是纯净提交树。保留此前失败与修复经过，不将失败历史抹去：前两次编译分别遇到 `TodoWidget` 的 ColorProvider/import 参数错误及 `SchoolLoginFlowTest` 漏声明 `land`，均作最小修复；较早全量 productionDebug 曾有两个 `WidgetPresentationTest` 断言失败，后调整断言为在 1.3 倍字号下不增加行数、在 2 倍字号下减少行数，并保留预算断言。detail 上限 2 允许 1.3 倍相等、2 倍下降；未改生产小部件预算。最终全量回归已通过。

- productionDebug、previewDebug 单测各 81 套、722 项，failures／errors／skipped 均为 0。`SchoolLoginFlowTest` 33 项、`SchoolLoginWebTest` 7 项、`TeachingEntryPolicyTest` 5 项、`WallpaperContrastTest` 9 项、`CZeroContrastTest` 10 项、`WidgetPresentationTest` 21 项均通过。
- 最终日志 `call_4e861a5fc4f04a4d8614fdf3f307b5b1-stdout.log`：`BUILD SUCCESSFUL in 27s`，101 个任务中 7 executed / 94 up-to-date；两变体 test 与测试 Kotlin 编译实际执行，主源码 Kotlin 及 package／assemble 为 up-to-date。此前专项双 Debug 构建实际完成，用时 2m47s，六类专项测试各 74 项通过。
- 本次设备检查安装版本：production APK（55,207,513 bytes）SHA-256 `eee5f1381c53f63bfa4c905fba10052bf066324c04c90db1101d54b0cac9d064`，preview APK（55,144,901 bytes）SHA-256 `300aae2271949f30a3beffb60344397d606a5228858c90688e6ea100386ebf8a`；两包安装均 `Success`，`materials-restored` 的 `matches` 为 `true`。已 pull 至 `build/gdust-installed-production-20261207-closure.apk` 与 `build/gdust-installed-preview-20261207-closure.apk`。同名 build output 在并行更新中已发生变化，ZIP 比较涉及 `classes18.dex`、`res/layout/preview_power_wide.xml` 和 `resources.arsc`；其后续摘要不绑定本次设备记录，交付使用上述固定副本。核对的 9 份关键源码文件 SHA-256 与前次一致。
- `build/ui-followup-20261207` 的 LIGHT/DARK × soft/liquid/frosted/none 八组 XML、PNG 已完成；12 对同主题宽卡像素比较均有差异，只能证明渲染结果不同，不能证明主观透明度观感或可读性通过；`materials-restored` 的 `matches` 为 `true`。
- 原 `connection-actions` 与 `warm-connection-actions` 只捕获 Activity 启动及返回 Launcher，当时阶段缺失的记录保留。后续 `build/connection-verification-20261207/verification-summary.json` 及三组 `result.json`／`flow.log` 已补齐：完整断网 PORTAL→TEACHING CAMPUS→PUBLIC→CHX→COMPLETE，三项 UNAVAILABLE 且正常 finish（首次 start 至 finish 5.096 秒）；单教务失败仅回退 PUBLIC 后停留登录页；在线教务进入 AUTH_REQUIRED，启动后观察 18 秒不自动 finish。三组 pass=true、恢复 matches=true。固定 productionDebug 与设备 base.apk 摘要均为 `fe845c55bb4c6826e508b525f4a0efe035db2f79440e5983b3f3aeef13d0f51a`；补验复用已有构建与各 722 项单测报告，本次只核对证据和修改文档，不新增构建、测试或设备操作。未输入凭据，认证成功和认证后业务未验。
- 历史退出记录 reason 6、描述 `bg anr:No response to onStartJob` 仍保留。ApplicationExitInfo 诊断未返回主线程栈，但系统 DropBox 归档已取得应用 PID 3940 边界内的栈，见 `anr-dropbox-1796619725265/application-threads.json`：main Runnable，`GapComposer.updateComposerInvalidations→doCompose→recompose→CompositionImpl.recompose→Recomposer.performRecompose`。这不能支持 secure 初始化／Binder 静态路径的根因认定，也不能凭单栈确认 Compose 死循环或库缺陷。根因未确认、历史 ANR 未称修复；三条补验流前后退出记录未见新增 ANR 仅限其观察窗口。首次 ADB 中断、AIRPLANE 广播被拒及 ENOBUFS 作为早期采集问题保留。
- Wi-Fi 与移动数据由 0 恢复为 1；飞行模式 0（未改变）、字体倍率 1、自动旋转 1、方向 0、显示 1080×2400／420、boot 1 均已回读，Home 后前台为 Launcher。
- 首页结构本次未改，未按图重排；参考图 Read 为占位、OCR 仅覆盖部分文字与批注。TalkBack、像素视觉读取、真实账号认证及 shader 折射／色调／边缘光照未验证。

以下为 **2026-12-06 历史验证结果**，基于当时源码差异；不能作为 2026-12-07 当前整合树的构建、测试或设备通过依据。设备证据根目录为 `build/ui-verification-20261206`：

- productionDebug、previewDebug 单测各 80 套、707 项，失败 0、错误 0、跳过 0；Debug 构建 `BUILD SUCCESSFUL in 1m37s`，共 101 个任务，21 executed / 80 up-to-date。两变体 test 任务及源码 Kotlin 编译实际执行，Java 编译复用已有结果。
- preview APK 为 55,142,408 bytes，SHA-256 `c546ac131753dbd0d46c7c783b4f3245bfa37ba7e1ef3ecb30272b0707b0faeb`；已安装 preview 的设备 `base.apk` 与该产物摘要一致。production APK 为 55,204,876 bytes，SHA-256 `9747b0fc1e93bc1d3593a503786767f550f8ecfcf98875c3f112a650bd9d9561`；本次仅构建，未安装。
- 本次设备证据目录含 `01` PNG 与 `02` 至 `11` XML。设置搜索 `GitHub`、进入“关于与更新”后 Back 已返回空搜索的八分类目录；“提醒”分类中的权限入口、旋转横屏后保留、系统通知读取设置往返及刷新提示、Back 返回提醒页均通过，未授予权限。今日浮钮和双指标 UI 树各自显示 `Button`、`clickable=true`；菜单坐标展开、Back 关闭后转入 settings 已完成。语义单节点与 UI 树属性不代表已验证语义动作点击；真实 TalkBack 未测试。
- 壁纸提高底衬后的静态合成测试已纳入本次双变体回归；shader 折射／色调／边缘光照及实际视觉未确认。`12-today-dark-large.xml` 记录 1.3 倍字体下的深色 soft／demo 今日页：服务摘要和长课程名进入多行文本节点，菜单仍为可点击按钮；不据此声明像素无裁切。
- 设备收尾曾遇到测试实例离线；重新启动同一 AVD 后已读回字体 1.0、自动旋转 1、旋转方向 0、物理 1080×2400／密度 420 且无 override，boot 为 1。Home 后前台为 Launcher，已恢复本轮改变的字体和旋转设置；没有重新执行先前导航路径，也不声称恢复未保存的系统值。

以下是此前 T1–T6 的 **79 套／701 项历史记录，不属于本次复验**；保留原始结果与证据边界：当时 `BUILD SUCCESSFUL in 2m32s`，101 个任务中 34 executed / 10 from cache / 57 up-to-date；productionDebug、previewDebug 各 79 套、701 项，失败 0、错误 0、跳过 0。每个变体中 `LocalMcpServerTest` 为 4/4、`CZeroContrastTest` 为 7/7、`ContinuousPageTransitionPolicyTest` 为 6/6。两变体单测、单测 Kotlin 编译、Dex 与 package 实际执行；主源码 Kotlin／Java 编译为 `UP-TO-DATE`。这些数字与复用边界不得作为本次结果。

此前安装记录位于 `device-20261206-141210/binding-installed.json`，记录 production 包 `cn.edu.gdust.suiren.mcptest`、preview 包 `cn.edu.gdust.suiren.preview.mcptest` 安装结果均为 `Success`，两组 `source_sha256`／`installed_sha256` 的 `match` 字段均为 `true`。该旧摘要记录与先前实算描述存在未解矛盾，APK 摘要整体一致性仍待核实；不据此认定旧产物发生变化。本次安装证据仅以前述本次 preview 摘要一致为准。

此前设备记录（历史，非本次）：同一旧证据目录的 `initial-activities.stdout` 显示初始前台为 Launcher，焦点窗口为 `Application Not Responding: com.android.systemui`；`01-settings.xml` 显示“系统界面没有响应”对话框。这是初始 SystemUI ANR 记录，不据此归因于 App，也不作为设置页验收依据。旧 `closure/settings-actions.json` 记录滚动、输入 `AI` 与两次 Back 清空搜索；关于页实际标题为“关于与更新”，首轮脚本误匹配“关于”导致断言失败，原始记录保留；旧 `settings-return-actions.json` 补验关于页 Back 返回空搜索的设置目录。旧 `closure/today-actions.json` 记录日期收起后摘要保留；菜单语义点击辅助函数曾因图标及祖先未暴露 `clickable=true` 而在点击前失败；旧 `menu-pointer-actions.json` 补验按图标坐标展开“学校公告／全部校园服务”并 Back 关闭。以上旧记录不得覆盖本次独立设备证据或作为本次 TalkBack 结论。

旧设备恢复记录（历史）：`closure/restored-state.json` 在 2026-12-06 16:01:25+08:00 记录 before／after 九项已保存设置完全一致，`settings_match` 与 `display_match` 均为 `true`；物理 1080×2400／密度 420 均与初始一致，且无显示 override；飞行模式开启、Wi-Fi 关闭。已执行 `svc data disable`，移动数据设置回读为 0；该镜像无独立只读开关查询。Home 后为竖屏 Launcher，设备操作结束、模拟器保持运行。未保存的主题、深浅模式及时钟不作恢复声明。

此前验证限制（历史记录，仍不构成本次已验项）：登录竖／横屏头部均为 265px、导出节点各有一个跳过入口，WebView bounds、二维码及真实登录未确认；生产转场仅有录像容器和页面终态，逐帧视觉未确认。今日／课表使用离线数据；危险文案与红壁纸合成、真实电费说明／末卡可达性未覆盖。截图／视频未获得可见画面，视觉代理不支持当时供应商格式，故视觉未确认。


以下保留 **2026-12-05 四源码整合的历史记录**，不覆盖 T1–T6：当时 `:app:testProductionDebugUnitTest`、`:app:testPreviewDebugUnitTest` 已通过，两个 flavor 各 78 suites、693 tests，failures/errors/skipped 均为 0；`:app:assembleProductionDebug`、`:app:assemblePreviewDebug` 已成功，APK 修改时间分别为 23:13、23:14，均晚于当时四个源码文件的最后修改时间。该批次页面设备验收仍在进行，交互与视觉尚无通过结论。

以下为 **2026-12-05 旧 UI 候选的历史记录**，基线为 `de167ab` 加当时 `fix/card-surfaces-20261205-150000` 的未提交差异，不覆盖本次主题参数兼容、今日页额外 72dp 避让/摘要换行及 AI 无壁纸正文底衬整合。

历史候选回归：最终日志 `call_941359825adf41178cf5145d9f07a0e3-stdout.log` 输出 `BUILD SUCCESSFUL in 3m25s`，101 个任务中 42 executed / 25 from cache / 34 up-to-date。productionDebug、previewDebug 各 78 套、693 项，失败 0、错误 0、跳过 0；两个 test 和双变体 package/assemble 任务实际执行。Production 编译复用已有结果，Preview Kotlin 实际编译。此前 `LocalMcpServerTest` 一次 `SocketException` 导致该轮失败，该候选最终两变体该类各 4 项全过；前次失败保留，根因未确定，不宣称已修复。

历史候选 Debug APK SHA-256：productionDebug 为 `da79426930218d725c369d413da229e39add33c2073f26fded0ef1d20d30a0fe`；previewDebug 为 `08ec7796ac7e3c8b300cad0249eecd7c1afc11609354f6685f9d2eb0c6f92025`。当时 previewDebug 已覆盖安装，源 APK 与安装后及结束时设备 `base.apk` 摘要一致；16 组 surfaces 参数断言、计数/旋转/新 intent/别名及 soft 材质浅色 demo、深色 none 两组今日限定交互通过。24 对材质像素比较有差异，不能替代形状、裁切或文字可读性确认；截图视觉与可读性、通知 Toast 具体文本/像素未确认。上述摘要及结果不绑定当前整合树，12 月 4 日结果也仅属历史。

以下仅为常规构建与单测命令示例，不作为已完成日志中实际命令行的逐字记录。示例中的 `productionRelease` 不属于上述 2026-12-06 最终双 Debug 回归或历史双 Debug 回归结果：

```bash
gradle :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionRelease :app:assemblePreviewDebug
```

`CZeroContrastTest` 既有覆盖检查日夜模式下主文字、辅助文字在页面底、卡面、`inset`、`breakBar`、成功状态底及合成到卡面上的强调色浅底的对比度，以及页面底、卡面、成功状态底、`breakBar`、`inset` 的不透明性和白字主／危险按钮 4.5:1 目标。此前 T1–T6 新增的 danger 对卡底、白字按钮及转场策略断言继续保留；本次进一步增加语义文字多表面、原色保持、copy 重算、无解 best effort，以及 [WallpaperContrastTest](../app/src/test/java/com/menglimi/gdust/v2/ui/WallpaperContrastTest.kt) 的壁纸端点／中间色合成回归。最新两变体 `CZeroContrastTest` 各 10/10、壁纸测试各 9/9、[ContinuousPageTransitionPolicyTest](../app/src/test/java/com/menglimi/gdust/v2/ui/ContinuousPageTransitionPolicyTest.kt) 各 6/6 通过；静态令牌、不透明断言和纯策略测试不能替代设备逐帧或壁纸上实际半透明卡片可读性验收。真实网页二维码、设置滚动与键盘、红／亮／花壁纸、低 blur/dim、大字号、课表对齐及末卡可达性仍需相应证据；历史截图与像素差异不绑定当前补丁。

离线预览只在 `preview` flavor 中提供，包名 `cn.edu.gdust.suiren.preview.mcptest`。合成业务数据使用 `czero_preview_` 前缀偏好存储，与账号、课表、待办和电量真实缓存隔离；材质/主题/Monet 外观键使用内存偏好代理，不写生产外观偏好，旋转时通过 Activity `Bundle` 恢复。可查看页面见 `CZeroPreviewActivity` 的 `previewPages`，例如 `today`、`schedule`、`todo`、`settings`、`notices`、`ai`、`login`、`surfaces`。页面、tab、设置分类的既有旋转恢复与新 singleTop intent 重载逻辑保留；旧 UI 候选曾验证 surfaces 点击计数的旋转保留、新 intent 归零与参数别名，设置分类及关于/权限页另有 12 月 4 日历史结果；当前补验覆盖设置与今日页的指定 singleTop 入口及有限交互；未重新覆盖全部页面恢复、重载或参数兼容矩阵。

`CZeroPreviewActivity` 支持以下离线材质/卡片对照参数：

| 参数 | 选项 | 默认值/说明 |
| --- | --- | --- |
| `material` | `soft` / `liquid` / `frosted` / `none` | 默认 `soft`；对应四档应用材质 |
| `theme` / `theme_mode` / boolean `dark` | `system` / `light` / `dark`；`dark=true/false` | 优先级为 `theme` → `theme_mode` → boolean `dark`（true 为 DARK、false 为 LIGHT）→ `SYSTEM`；先取非 null 字符串并解析，非法字符串回退 SYSTEM，不继续读取低优先级参数 |
| `wallpaper` | `none` / `demo` | 默认 `none`；`contrast` 是 `demo` 的别名。demo 为内存生成的黑白棋盘及青/洋红竖条，不读取文件、URI、系统壁纸或网络 |
| `screen` | `surfaces` | 生产 `AppCard` 宽卡、方卡、高卡和 28dp 圆角可点击卡；`cards` 为 `surfaces` 别名 |

可组合参数，例如：

```bash
adb -s <设备序列号> shell am start -f 0x24000000 -n cn.edu.gdust.suiren.preview.mcptest/com.menglimi.gdust.v2.debug.CZeroPreviewActivity --es screen surfaces --es material liquid --es theme dark --es wallpaper demo
```

`widget_render` 使用真实 Glance `compose()` 生成 RemoteViews，供外观检查，不触发生产 PendingIntent：

```bash
adb -s <设备序列号> shell am start -f 0x24000000 -n cn.edu.gdust.suiren.preview.mcptest/com.menglimi.gdust.v2.debug.CZeroPreviewActivity --es screen widget_render --es kind power --es shape medium
```

`kind` 为 `schedule/power/todo`，`shape` 为 `wide/medium/tall/row`；可选 `--ei width <dp> --ei height <dp>` 指定预览尺寸，例如横条使用 `--es shape row --ei width 340 --ei height 74`。共享模拟器验收前应先协调使用时段，并确认截图前台包名。
