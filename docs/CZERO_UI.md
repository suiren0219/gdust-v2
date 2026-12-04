# 界面规范（NexioUI + SoftGlass）

主应用自 alpha.28 起使用 `:nexio-ui` 控件库与 SoftGlass 材质。页面只使用 `LocalDs` 语义色和 `AppUiTokens` 尺寸，不在页面里硬编码颜色。桌面小部件仍使用独立的实底规范，见文末。

文件名沿用旧称 `CZERO_UI.md`；旧版 CZeroX 实底卡片规范保留在 Git 历史中。

## 色彩

| 语义（`LocalDs`） | 用途 | 浅色 | 深色 |
| --- | --- | --- | --- |
| `bg` | 页面底 | `#F4F4F4` | `#000000` |
| `card` | 卡面 | `#FFFFFF` | `#242424` |
| `inset` | 卡片内部的次级底面（日期框、内嵌小卡、输入区） | `#F4F4F4` | `#2E2E2E` |
| `breakBar` | 卡内填充（胶囊底、分段条、进度轨道、休息条） | `#E8E8E8` | `#363636` |
| `text` | 主文字与数字 | `#000000` | 白色 90% |
| `sub` | 摘要、辅助说明 | 黑色 60% | 白色 70% |
| `accent` | 交互强调、链接、选中态、进度 | `#0A84FF` | `#0A84FF` |
| `primaryAction` | 白字主操作按钮底色 | `#0066CC` | `#0066CC` |
| `danger` | 逾期、失败、危险状态文字 | `#E94634` | `#F12522` |
| `dangerAction` | 白字危险操作按钮底色 | `#B3261E` | `#B3261E` |
| `success` | 成功状态 | `#36D267` | `#36D267` |
| `successTint` | 成功状态浅底 | `#DEFAE4` | `#27402F` |

- 卡片内部不使用 `bg` 作底。深色模式的页面底是纯黑，放进灰色卡面会形成黑洞。
- 颜色只表达交互和状态。正文与数字用 `text`；红色只用于逾期、失败和危险操作。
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

## 材质与壁纸

- 顶栏使用 `ProgressiveBlurTopBar` 渐进模糊；底栏、顶栏圆钮、分段控件与弹窗使用 SoftGlass 玻璃，档位见 `UiStyle.kt`（柔光玻璃、液态玻璃、清透磨砂、纯色无材质）。
- 页面内联玻璃组件使用非递归纯色采样层（`rememberSurfaceBackdrop`），避免 RenderNode 递归。
- 加载自定义壁纸后，卡片统一半透明，裸露在壁纸上的说明文字带主题底衬（`wallpaperTextSurface`）。

## 代码入口

- `ui/Design.kt`：`Ds` 语义色、Material 排版映射。
- `ui/AppSurfaces.kt`：`AppUiTokens`、`AppCard`、`NexioPageScaffold`、顶栏玻璃圆钮。
- `ui/screens/Components.kt`：`SectionHeader`、`PageSubtitle`、`FootnoteText`、`AppIconTile`、`SettingsAccents`、设置行、分段选择、输入框、按钮与弹窗。
- `ui/nexio/NexioBottomBar.kt`：五页签玻璃底栏与 AI 圆钮。
- `nexio-ui/`：固定版本控件库。本地修改处以 `gdust-v2 修改` 注释或 Git 历史标明，来源与许可见 [NOTICE.md](../NOTICE.md)。

## 桌面小部件

小部件使用 `widget/WidgetStyle.kt` 的实底背景、文字色与趋势图，日夜色见 `res/values/widget_colors.xml` 与 `res/values-night/widget_colors.xml`。小部件圆角 24dp，最低字号 11sp，卡面不透明。`WidgetStyle.glassCard` 只保留内部调用名称，实际为不透明实底。

## 本地验证

构建与单测在仓库根目录运行：

```bash
gradle :app:testProductionDebugUnitTest :app:testPreviewDebugUnitTest :app:assembleProductionRelease :app:assemblePreviewDebug
```

`CZeroContrastTest` 检查日夜模式下主文字、辅助文字在页面底、卡面、`inset`、`breakBar`、成功状态底及合成到卡面上的强调色浅底的对比度，并检查页面底、卡面、成功状态底、`breakBar` 与 `inset` 的不透明性。另验证实际白字主操作与危险操作按钮底色达到 4.5:1。壁纸上实际半透明卡片可读性仍待截图专项验收；按钮配色更新后的设备观感也未重拍。

离线预览只在 `preview` flavor 中提供，包名 `cn.edu.gdust.suiren.preview.mcptest`。合成数据使用 `czero_preview_` 前缀偏好存储，与账号、课表、待办和电量真实缓存隔离。可查看的页面见 `CZeroPreviewActivity` 中的 `previewPages`，例如 `today`、`schedule`、`todo`、`settings`、`notices`、`ai`、`login`。

```bash
adb -s <设备序列号> shell am start -f 0x24000000 -n cn.edu.gdust.suiren.preview.mcptest/com.menglimi.gdust.v2.debug.CZeroPreviewActivity --es screen today
```

`widget_render` 使用真实 Glance `compose()` 生成 RemoteViews，供外观检查，不触发生产 PendingIntent：

```bash
adb -s <设备序列号> shell am start -f 0x24000000 -n cn.edu.gdust.suiren.preview.mcptest/com.menglimi.gdust.v2.debug.CZeroPreviewActivity --es screen widget_render --es kind power --es shape medium
```

`kind` 为 `schedule/power/todo`，`shape` 为 `wide/medium/tall/row`；可选 `--ei width <dp> --ei height <dp>` 指定预览尺寸，例如横条使用 `--es shape row --ei width 340 --ei height 74`。共享模拟器验收前应先协调使用时段，并确认截图前台包名。
