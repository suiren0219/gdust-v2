# 更新日志

这里记录广科课程表主 Android 应用的正式版本变化。历史版本与附件见 [GitHub Releases](https://github.com/suiren0219/gdust-v2/releases)。

## 20261222-082824（2026-12-22）

版本码 `20261225`，适用于 Android 13 及以上。[直接下载 APK](https://github.com/suiren0219/gdust-v2/releases/download/20261222-082824/gdust-v2-20261222-082824-release.apk) · [发布说明与验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261222-082824)

### 数据边界与冷启动解析

- **AI 与外观契约下沉**：AI 会话 JSON 编解码和归档校验迁移到 data 层；主题、材质、折射与课表文字颜色的备份键由稳定存储契约归一化，Repository 不再反向依赖 UI 类型。
- **独立课表按需解析**：目录读取只处理元数据和当前选中的课表；未选中文档在切换时才解析，解析失败不会写入新的选择或覆盖原目录。
- **课表时间逻辑归属 data**：课程分享、教务校历、系统日历和 Repository 共用 `SchoolScheduleClock`，避免数据层依赖 `ui.schedule`。

### 验证与边界

- 本地四并发执行双变体单元测试：ProductionDebug／PreviewDebug 各 107 套／1049 项、ChaoxingCore 12 套／120 项，失败、错误与跳过均为 0。
- `:app:assembleProductionRelease` 通过，R8 与 `lintVitalProductionRelease` 通过。
- 精确 tag `20261222-082824`（合并提交 `00555ac510b0653f8c1df07ac21d4260c43d7b9c`）的 [Actions 构建 #50940325830](https://github.com/suiren0219/gdust-v2/actions/runs/50940325830) 成功，云端 `ProductionDebug` 与 `PreviewDebug` 各 107 套／1049 项、`ChaoxingCore` 12 套／120 项，失败、错误与跳过均为 0。
- 云端 unsigned APK SHA-256 为 `9516b284bd71b6682fd38df1663d63a5012a5b65a1eead634877befd73fc8d4f`；正式 APK 基于该产物在本机以原正式证书完成 16 KiB 页对齐与 APK v3 签名，证书 SHA-256 为 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d`。
- 正式 APK SHA-256 为 `d97f14c3725cc214a202e234a6a02561c9002141480481201c6c93a8b8324eac`，签名前后 992 个非签名载荷文件内容一致。Release 已正式发布；本轮未对正式包做模拟器覆盖升级验收，设备冷启动、真实课表文件导入和校园网络行为不在本次验证范围内。

## 20261221-220611（2026-12-21）

版本码 `20261224`，适用于 Android 13 及以上。[直接下载 APK](https://github.com/suiren0219/gdust-v2/releases/download/20261221-220611/gdust-v2-20261221-220611-release.apk) · [发布说明与验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261221-220611)

### 性能与稳定性

- **课表同步写入串行化**：门户、教务前台和后台同步共用 `ScheduleSyncCoordinator`，课表快照写盘迁移到 IO，并保留会话代数保护，降低旧请求覆盖新课表和主线程 `commit()` 卡顿风险。
- **待办与宿舍采样读取去重**：同一待办 JSON 在 `Store` 内复用解码快照；宿舍采样解码、排序迁移到 IO，激活、缓存监听与手动刷新通过可取消读取流合并，避免重复解析和旧结果回写。
- **构建提速**：本地与 GitHub Actions 的 Gradle worker 上限提升到 4，同时保留项目级 `--no-parallel` 约束。

### 验证与边界

- 精确 tag `20261221-220611`（合并提交 `fb32fae3c84791122fbace61f85ca2a064b634c2`）的 [Actions 构建 #50829757220](https://github.com/suiren0219/gdust-v2/actions/runs/50829757220) 成功，云端 `ProductionDebug` 与 `PreviewDebug` 各 106 套／1046 项、`ChaoxingCore` 12 套／120 项，失败、错误与跳过均为 0。
- 云端 unsigned APK SHA-256 为 `9bd7f34f605b081b9437acf26eb07f6f91dcf21cdfa85f08603fc765ccc31447`；正式 APK 基于该产物在本机以原正式证书完成 16 KiB 页对齐与 APK v3 签名，证书 SHA-256 为 `317613d243be7e891195613c6858b1a98d8cece7a1b39ba63933822c36807d6d`。
- 正式 APK SHA-256 为 `cbc5650dd963ce5e59389897dddc8579ce0e20c0c23d0cdf1732cef279d90a89`，签名前后 992 个非签名载荷文件内容一致。Release 已正式发布；本轮未对正式包做模拟器覆盖升级验收，真实校园网络耗时和设备帧率不在本次验证范围内。

## 20261221-153526（2026-12-21）

版本码 `20261223`，适用于 Android 13 及以上。[直接下载 APK](https://github.com/suiren0219/gdust-v2/releases/download/20261221-153526/gdust-v2-20261221-153526-release.apk) · [发布说明与验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261221-153526)

### 修复

- **宿舍电费页闪退（PR #34）**：本机电量采样缓存为 JSON `null` 或含空项时，点击电费 Tab 会因空引用排序崩溃。现改为容错解码：缺失、`null`、损坏 JSON 与空条目一律安全回退，页面正常显示。

### 新增

- **兼容登录可记住账号密码（PR #35）**：兼容登录新增“记住账号和密码”开关；登录成功后写入本机 Keystore 加密存储，下次进入自动预填；关闭开关立即清除，退出登录保留已勾选凭据。验证码仍需每次手动输入，不提供 OCR 或自动识别。

### 验证与边界

- 精确 tag `20261221-153526`（提交 `30c87502d439229f8311db4e3eed450fbfe2109f`）的 [Actions 构建 #50771982996](https://github.com/suiren0219/gdust-v2/actions/runs/50771982996) 成功，云端 `ProductionDebug` 与 `PreviewDebug` 各 104 套／1041 项、`ChaoxingCore` 12 套／120 项，失败、错误与跳过均为 0。
- 正式 APK 来自该 tag 的云端 unsigned 产物（SHA-256 `4ecf71d6a4483f0c1c479b09de185a5b4da693f966a427de3dc7201f0df8be6c`），在本机以原正式证书完成 16 KiB 页对齐与 APK v3 签名，签名前后 992 个载荷文件内容完全一致。
- 宿舍闪退修复曾在独立模拟器以 `samples = null` 复现并验证；本轮未对正式包做设备覆盖升级验收。保存的凭据不进入应用备份，Keystore 损坏重建时会一并清除。

APK SHA-256：`951a9a1378cf41477aaf71255eec9e8c8d4bdbd5846ee4ede3f9e5cf1518c1e2`

[完整变更：20261218-180218 → 20261221-153526](https://github.com/suiren0219/gdust-v2/compare/20261218-180218...20261221-153526)

## 20261218-180218（2026-12-18）

版本码 `20261218`，适用于 Android 13 及以上。[直接下载 APK](https://github.com/suiren0219/gdust-v2/releases/download/20261218-180218/gdust-v2-20261218-180218-release.apk) · [发布说明与验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261218-180218)

### 新增与调整

- **校园 JSON 课表功能包接入（PR #32）**：学校整学期课表读取改由受限的 GDUST campus-pack v2 `timetable` 能力构造请求与映射 `kbList`；公开索引与适配包 JSON 按需从 GitHub 获取、Gitee 备用，下载使用无 Cookie 客户端，并支持 7 天有效缓存、6 小时失败重试间隔与本地内置包回退。
- **保留既有账户与调度边界**：统一登录、教务 Cookie、会话代次校验与四小时目标 WorkManager 同步节奏不变；远程 JSON 不执行脚本或登录流程，不携带学校凭据，不上报个人课表。

### 验证与边界

- 精确 tag `20261218-180218`（源码提交 `5606ab2690298ff9ba8b56c7d25298ae4cec13b2`）的 [Actions 构建 #50275427880](https://github.com/suiren0219/gdust-v2/actions/runs/50275427880) 成功，云端 `ProductionDebug` 与 `PreviewDebug` 各 95 套／977 项、`ChaoxingCore` 12 套／120 项，失败、错误与跳过均为 0。
- 正式 APK 来自该 tag 的云端 unsigned 产物（SHA-256 `9ebac452446169aeb5602a30865b70100b39c3eb6ddfddd7f6797b5e53534368`），在本机以原正式证书完成 16 KiB 页对齐与 APK v3 签名，签名前后 1070 个载荷文件内容完全一致。
- 限定 API 36 模拟器 `farm_api36` 完成从 `20261212-161500` 覆盖升级（首次安装时间保留，启动可见登录入口，无崩溃）。真机、Launcher 交互、真实学校登录／教务同步及后台 WorkManager 实际执行仍未验证。

APK SHA-256：`5feb706de07df62616b6c35877dde4f3dc3eb4e65c4610b90bf5b110ccfcaf80`

[完整变更：20261212-161500 → 20261218-180218](https://github.com/suiren0219/gdust-v2/compare/20261212-161500...20261218-180218)

## 20261212-161500（2026-12-12）

版本码 `20261217`，适用于 Android 13 及以上。[直接下载 APK](https://github.com/suiren0219/gdust-v2/releases/download/20261212-161500/gdust-v2-20261212-161500-release.apk) · [发布说明与验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261212-161500)

### 新增与调整

- **全面 Nexio UI 重构与去冗余**：全站迁至纯 NexioUI + SoftGlass 组件与统一语义色板（`#101010` 深色底、`#363636/#404040` 容器抬升、HCT 对比度护栏、渐进模糊折叠顶栏与悬浮胶囊底栏），清理冗余外卡封装与硬编码色值，优化壁纸对比度下限保护（≥ 4.6:1）、课表 1–20 周选择器首行展示与 1.3× 大字号适配。
- **7 套卡片外观方案 & 可视化画廊**：在「设置 → 外观与数据 → 卡片外观与玻璃材质」升级提供 **柔光玻璃 / 液态玻璃 / 清透磨砂 / 水彩彩玻 / 极光棱边 / 暖纸轻卡 / 纯色无材质** 七套风格；接入 `SoftGlass 0.1.4` 实时折射与方向边光，解锁今日页壁纸玻璃效果，新增今日卡/课表卡实时预览窗与折射强度、倒角边光、模糊半径、底衬通透度、课表文字配色五项微调；课表显示设置与 14 款桌面小部件同步呼应。
- **文件导入、AI 附件与一键日历同步（含于本版）**：支持 `VIEW` / `SEND` 及应用内选择导入课表 JSON（新增独立课表）、本应用备份二次确认覆盖恢复与 ICS 日历去重转待办；AI 学习助手支持文档/图片附件草稿；设置页支持按需授权并原子同步课表与待办至本应用专用系统日历。

### 验证与边界

- 精确 tag `20261212-161500`（源码提交 `164077313e2900b32a40f1056b300577c922a8c2`）的 [Actions 构建 #48951292748](https://github.com/suiren0219/gdust-v2/actions/runs/48951292748) 全部成功，云端 `ProductionDebug` 与 `PreviewDebug` 各 93 套／968 项、`ChaoxingCore` 12 套／120 项，失败、错误与跳过均为 0。
- 正式 APK 来自该 tag 的云端 unsigned 产物，在本机以原正式证书完成 16 KiB 页／4 字节对齐及 APK v3 签名，签名前后 991 个载荷文件内容完全一致。
- 限定 API 36 模拟器完成从 `20261210-164000` 覆盖升级与冷启动（1899 ms，首次安装时间保留），设备 `base.apk`、本机正式包与 GitHub 回下载 APK 的 SHA-256 一致；并已通过 7 套外观、可视化画廊与 1.3× 大字号深色壁纸的模拟器截图肉眼验收。
- 真机／桌面 Launcher 小部件实际放置交互、真实联网登录与业务调用、真实模型发送及系统日历提醒实际送达仍待后续验证。

APK SHA-256：`39fcfa904368b87c3839884be7ba8304ca686d204e55239a1fecaa24b438a674`

[完整变更：20261210-164000 → 20261212-161500](https://github.com/suiren0219/gdust-v2/compare/20261210-164000...20261212-161500)

## 20261210-164000（2026-12-10）

版本码 `20261216`，适用于 Android 13 及以上。[直接下载 APK](https://github.com/suiren0219/gdust-v2/releases/download/20261210-164000/gdust-v2-20261210-164000-release.apk) · [发布说明与验包附件](https://github.com/suiren0219/gdust-v2/releases/tag/20261210-164000)

### 新增与调整

- **本机活动日志**：设置 → 外观与数据 → 活动日志，默认关闭，阅读说明并确认后开启。记录应用生命周期、会话维护、同步、后台任务、通知事件及未捕获 Java／Kotlin 异常，支持查看、刷新、导出 TXT 和确认清空；关闭后保留已有历史。
- **学校自动维护可选**：设置 → 课表与同步。门户／教务会话维护与课表自动同步默认关闭，旧版本开启值也需要阅读新说明并重新同意。自动操作不再弹出加载或认证失败窗口，手动同步可以接管；手动导入、连接及学习通、电量和通知的独立开关继续保留。
- **统一卡片材质**：各页面外卡与设置页共用主题底色和四档默认材质，课程及状态通过小色点、文字和图标区分。
- **校园公告降噪**：门户和官网来源按标题过滤反诈、常规安全宣传，办事、紧急及明确风险通知优先保留；教务来源沿用原有规则，原始缓存和已读状态不变。

### 修复

- 前台会话恢复按服务隔离普通失败，确认账号错配后终止后续读取；取消、旧响应和迟到回调不再覆盖新的会话状态，学习通网页 HTTP 429 纳入共享暂停与冷却。
- 首页卡外文字改用带留白和圆角的区域底衬，覆盖日期导航、课程分组及底部状态等区域；无壁纸时不额外增加留白。
- 日志开关、读取和清空遇到 IO 失败时向页面报告；备份恢复前取消旧同步任务，避免旧任务更新新页面状态。

### 验证与边界

- [PR #29](https://github.com/suiren0219/gdust-v2/pull/29) 已合并。精确 tag 的 [Actions 构建 #48517909440](https://github.com/suiren0219/gdust-v2/actions/runs/48517909440) 成功，两个 App 变体各 87 套／866 项、核心库 12 套／120 项，失败、错误及跳过均为 0。
- 正式 APK 来自该 tag 的云端 unsigned 产物，在本机以原正式证书签名；v3 签名、16 KiB 页／4 字节 ZIP 对齐通过，签名前后 950 个文件内容一致。限定模拟器从 `20261210-002354` 覆盖升级和冷启动通过，首次安装时间保持；设备 APK、交付包与 GitHub 回下载 APK 的 SHA-256 一致。
- 日志开关、导出、清空及学校维护开启提示的完整 GUI、真实 CAS 续租、已登录业务数据迁移、通知送达和完整视觉尚未验证。
- 日志只在本机限量保存，不参与备份、不自动上传，不记录凭据、通知正文或异常 message；原生崩溃、ANR 和系统杀进程不能保证捕获。通知提交成功不等于送达。学校维护可能增加流量和耗电，四小时周期为目标，受系统调度与学校认证限制。

APK SHA-256：`1790824157c98e4f34240d83ab520addc59fa4cf4aa3b1e0d529d8cedd90a9d3`

[完整变更：20261210-002354 → 20261210-164000](https://github.com/suiren0219/gdust-v2/compare/20261210-002354...20261210-164000)
