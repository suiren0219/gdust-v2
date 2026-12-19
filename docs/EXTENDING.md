# 开发指南

## 构建与测试

准备 JDK 21、Gradle 9.7.1 和 Android SDK Platform 37。将 SDK 路径配置在 `ANDROID_HOME` 或本地 `local.properties` 的 `sdk.dir`。本仓库没有 Gradle Wrapper；将 `GRADLE_HOME` 设为 Gradle 安装目录的绝对路径，然后在仓库根目录用 PowerShell 按绝对路径调用 `gradle.bat`：

```powershell
$gradle = Join-Path $env:GRADLE_HOME 'bin\gradle.bat'
& $gradle :app:testProductionDebugUnitTest :app:assembleProductionDebug
& $gradle :app:assembleProductionRelease
```

- 构建配置与版本号见 [app/build.gradle.kts](../app/build.gradle.kts)。主包支持 Android 13（API 33）及以上；当前已公开发布的正式版本为 [`20261218-180218`](https://github.com/suiren0219/gdust-v2/releases/tag/20261218-180218)（`versionCode` `20261218`，tag 提交 `5606ab2690298ff9ba8b56c7d25298ae4cec13b2`，[Actions #50275427880](https://github.com/suiren0219/gdust-v2/actions/runs/50275427880) 云端双变体各 977 项与核心库 120 项全通过，本机正式证书 16 KiB 对齐 v3 签名与模拟器从 `20261212-161500` 覆盖升级已核验）。新候选 tag `20261220-005500`（`versionCode` `20261220`，提交 `15500ebcaefef3cf2f4a73286f05e0d9fd8bef6d`）已完成云端构建（[Actions #50513930766](https://github.com/suiren0219/gdust-v2/actions/runs/50513930766)，双变体各 101 套／1030 项、核心库 12 套／120 项）与本机正式签名，暂存为 GitHub Draft Release 待确认发布。用户可见变化见[更新日志](../CHANGELOG.md)。上一正式发布为 `20261212-161500` / `versionCode` `20261217`。
- 本次整合日志与可选学校维护、session 账号错配／429／generation 保护、首页静态文字底衬、12 份卡片统一源码／测试及 3 份公告降噪源码／测试；旧 20 个工作树无有效独立增量回迁。最终 App 双变体各 87 套／866 项、核心库 12 套／120 项零失败／错误／跳过（本地核心库任务为 FROM-CACHE），productionDebug／previewDebug／productionRelease 构建成功（9m59s）；限定模拟器已以 install-r 覆盖安装整合 productionDebug，COLD 启动成功（TotalTime 11025ms），设置目录可达，观察期间未出现自动认证弹窗。精确 tag 的 [Actions 构建 #48517909440](https://github.com/suiren0219/gdust-v2/actions/runs/48517909440) 成功，云端 App 双变体各 866 项及核心库 120 项失败／错误／跳过均为 0。正式 APK 使用该云端产物在本机以原证书签名，v3 与 16 KiB 页 ZIP 对齐检查通过，签名前后 950 个文件内容一致；正式包覆盖升级、COLD 启动（567ms）及首次安装时间保持已验证，设备、交付及 GitHub 回下载 APK 摘要一致。日志操作与开启提示完整 GUI、真实 CAS、已登录业务数据迁移、通知送达和完整视觉仍未验证，详情见[功能清单当前记录](FEATURES_AND_APIS.md#当前维护记录2026-12-10)。本地检查点的 `20261210-140500` 曾通过三种 APK 构建、App 双变体各 87 套／859 项及核心库 12 套／120 项 UP-TO-DATE 增量复核，并核对原证书、v3、ZIP 对齐与签名前后 950 个文件内容一致；该批未安装设备，不替代本次整合验证。更早 `20261210-125000` 的 831 项记录继续按历史保留。
- 日志实现与纯 JVM 回归位于 `data/AppActivityLog.kt`、`data/ActivityLogSupport.kt` 及 `ActivityLogSupportTest.kt`；日志和开关放在 noBackup 私有目录，默认关闭，说明确认后开启，支持 SAF 导出与确认清空，preview 不安装主日志核心。学校门户／教务自动维护默认关闭，旧开启值须重新同意；自动路径只更新状态和日志，手动操作可接管，学习通、电量和通知各自规则保留。
- `productionDebug` 包名带 `.mcptest` 后缀。APK 位于 `app/build/outputs/apk/production/debug/app-production-debug.apk`，单元测试报告位于 `app/build/reports/tests/testProductionDebugUnitTest/index.html`。
- `previewDebug` 用于隔离的离线预览，可用 `:app:assemblePreviewDebug` 单独构建；`previewRelease` 已禁用，不产出 Release APK。
- `productionRelease` 启用 R8 和资源压缩。正式签名由 Git 忽略的 `signing/gdust-v2-release.jks` 与 `signing/keystore.properties` 提供，后者配置 `storePassword`、`keyAlias`、`keyPassword`。签名配置有效时产物为 `app/build/outputs/apk/production/release/app-production-release.apk`；未提供正式签名配置时为同目录下的 `app-production-release-unsigned.apk`，不能作为安装附件发布。

主工程与[独立应用](../independent-apps/README.md)中的学习助手共用 `chaoxing-core/build/`，相关 Gradle 调用须顺序执行，不要并行构建。

### GitHub tag 打包

[Android build 工作流](../.github/workflows/android.yml) 在 main 的 PR、main 推送、日期版本 tag（`20*-*`）及手动触发时运行。使用 JDK 21、Gradle 9.7.1、SDK API 37（安装包 `platforms;android-37.0`）和 Build Tools 36.0.0，执行学习通核心库与 productionDebug／previewDebug 单测并生成启用 R8 的 productionRelease。tag 必须与源码 `versionName` 完全一致。

云端不保存签名密钥，Actions artifact 提供 unsigned APK、SHA-256、版本元数据及绑定 commit／run 的 `build-info.json`。正式发布时下载精确 tag 对应的构建产物，在维护者本机使用原正式密钥进行 ZIP 对齐、签名与证书核对，确认包名、版本和升级兼容后再上传到该 tag 的 GitHub Release。不能把 unsigned APK 当作可安装的正式附件；本机固定候选 APK 也不能冒充 GitHub 编译的产物。

## 源码入口

| 改动 | 入口 |
| --- | --- |
| 应用初始化、路由与设置 | `App.kt`、`MainActivity.kt`、`ui/AppRoot.kt`、`ui/screens/SettingsScreen.kt` |
| 数据与本地存储 | `data/Repository.kt` 中的 `Repository` 和 `Store`，接口位于 `data/` |
| 教务与学习通 | `data/TeachingSsoClient.kt`、`data/TeachingGradeApi.kt`、`data/PortalGradeApi.kt`、`data/ChxCourseApi.kt`、`data/ChxNightBatch.kt`、`work/ChxNightSyncWorker.kt`、`ui/screens/ChxWebActivity.kt` |
| 电量采样、课程与待办提醒 | `work/PowerWorker.kt`、`work/LessonReminderAlarms.kt`、`work/TodoReminder.kt` |
| 桌面小部件 | `widget/ScheduleWidget.kt`、`widget/PowerWidget.kt`、`widget/TodoWidget.kt`、`widget/WidgetComponents.kt`、`widget/WidgetActions.kt`、`widget/WidgetDataSource.kt` |

上表路径相对于 `app/src/main/java/com/menglimi/gdust/v2/`。JUnit 测试使用对应的 `app/src/test/java/` 包结构。

## 贡献与验收

- 功能改动从目标基线开分支。PR 说明包含行为变化、验证结果和仍需设备确认的事项。当前排期以 GitHub Issues 和 PR 为准。[开放 PR](https://github.com/suiren0219/gdust-v2/pulls)
- 每次更新都要核对并同步维护[功能与接口清单](FEATURES_AND_APIS.md)，与代码放在同一提交或 PR。同步更新功能状态、未完成项、计划、接口及源码依据；无内容影响时，在清单维护记录中说明已核对及原因。具体要求见[仓库规则](../AGENTS.md)，提交 PR 时完成清单检查项。
- 交互和外观改动遵循[界面规范](CZERO_UI.md)。所有页面外卡复用设置页的 `ds.card` 与四档默认材质；`AppCard` 不再提供 `color`／`glassOpacity`，AI 0.84、课程 0.82／0.78 和首页额外 0.5dp 边框特例取消。`inset`、按钮、徽章及课程小色点／文字／图标的局部语义继续保留；首页卡外静态保护为横向 12dp／纵向 6dp、14dp 圆角，无壁纸不加留白。公告 `PORTAL`／`CAMPUS` 标题降噪须在缓存与刷新共用的展示投影中完成，保留教务源旧规则，办事及明确紧急风险优先，不改原数据、已读状态或请求频率。
- 登录、系统授权与桌面小部件等交互需要设备验证。并行工作时先核对工作树、设备分配与前台应用包名。[协作约定](../COORDINATION.md)
- 测试用例使用脱敏样本。签名、账号、Cookie、HAR 和本地配置留在本机。[忽略规则](../.gitignore)

## 历史资料

早期教务与学习通研究记录已留存在 Git 快照中。其中工作区路径、接口观测和发布状态属于当时的记录。[旧扩展记录](https://github.com/suiren0219/gdust-v2/blob/66f6b3f207abeaad2175abfc7a0e7116af324600/docs/EXTENDING.md)
