# 学习通作业获取流程与接口实测

原始验证基准：`be61db9`（完整提交 `be61db9ea0e9d8fc15e8d06bcfa7553a9338b683`）；原始采集日期：2026-12-09。原记录位于 `fix/chx-0910-20261209`，包含当时未提交的 0910 识别修复及文档差异。2026-12-10 整合到 `chore/integrate-20261210`（基线 `c270ace` + 门户提交 `0c802d0`）。此次仅整合脱敏文档并静态核对相关模块，未重跑联网、未构建、未重跑测试；原始实测及离线结果不能视为整合分支已通过同等验证。

除明确标注的整合核对外，下文“本次”均指原始采集。实测由独立本地 Python 读取工具完成，不是已安装 App 的设备验收，也不代表修复已经合入 main。

本次跑通了“有效学习通会话 → 默认课程列表 → 单课落地页 → 作业列表 → 一份已有作答的查看页”。正文协议主要是 HTML。学校教务课表属于另一条认证和数据链，学习通课程列表不能当作学校周课表。

## 1. 已取得的结果与统计口径

| 范围 | 本次结果 | 限制 |
| --- | --- | --- |
| 默认课程清单 | 发现并尝试 53 个课程班级记录 | 包含同名不同班级或不同课程 ID；不代表所有文件夹、分页及历史课程 |
| 作业列表 | 52 门取得列表结果：33 门有导出条目、19 门符合本次明确空态 | 另 1 门的重定向入口不在诊断工具允许范围，未取得其作业列表；不能说 53 门全部成功 |
| 列表条目 | 原始导出共 133 条：未交 36、待批阅 6、已完成 86、待互评 4、已互评 1 | 128 条提取到数字标识和详情路径，5 条未提取到标识；133 是导出条目数，不能直接认定为唯一作业总数 |
| 作业题目 | 已验证 1 份已有作答记录的题目正文，页面题量为 1 | 其余题目未批量导出；查看 GET 的服务端隐性副作用未独立验证 |
| 课程正文和媒体 | 尚未完整取得 | App 章节目录接口两次单次检查均为 403；网页章节请求曾因本地字段检查提前终止；未下载完整视频或文档 |

作业批次发生在 `2026-12-09T17:11:07+08:00` 至 `17:15:26+08:00`，159 次串行请求，106 次 HTTP 200、53 次 HTTP 302。阶段分布：首页 1、课程清单 1、课程入口及落地页 105、作业列表 52。请求结束后至少间隔 1.5 秒再发送下一次；本次没有并发向同一账号批量发请求。

该批次没有触发工具的 0910、9010、验证码、账号锁定或 429 暂停分支。这不建立服务器风控阈值，也不保证后续请求不受限。章节接口的 403 是另一批次的事实，不能当成作业清单阶段触发风控。

## 2. 本次未出现明确风控时采用的具体做法

这批读取使用账号持有者已有的有效会话，沿服务端页面给出的课程入口和签名完成请求。以下是本次实际采用的设置及其工程作用，不是服务器公开规则，也不是已经建立因果关系的“防风控配方”。

| 实际做法 | 具体情况 | 能确认的作用／限制 |
| --- | --- | --- |
| 复用一个会话 | 一批共用一个 Requests Session，Cookie 留在进程内，接收服务端 Set-Cookie 更新 | 减少反复登录和丢失会话上下文；没有做单字段认证必要性试验 |
| 每课现取页面参数 | 校验课程、班级和 cpi；从当前落地页取 `t`、`enc`、`workEnc` | 避免跨课、过期参数和签名混用导致的失败；签名沿用页面原值 |
| 按正常入口顺序 | 清单 → 课程入口 → 实际落地页 → 作业列表 | 入口及参数有页面证据；没有猜测其他课程或他人作业 ID |
| 账号远端并发为 1 | 逐课串行，一个请求完成后才发下一次 | 约束同时在途请求数；本地代码审查和离线统计可以并行 |
| 至少 1.5 秒完成后间隔 | 共享 Client 在请求结束时记录时间，下一次开始前等待至少 1.5 秒 | 控制本批请求量；这个值是诊断工具配置，未测出平台阈值，不能宣称小于它就会受限或大于它一定安全 |
| 减少额外请求 | HOME 和课程清单每批各一次，作业批次未调用任务点统计、全部题目或播放器 | 159 次仅完成清单和列表，不含批量题目；题目另做 7 请求单样本验证 |
| 停止而非自动重放 | 识别 0910／9010／明确验证页、账号限制、登录要求或 429 时暂停；无业务自动重试循环 | 成功批次未实际命中这些分支，因此人工验证后的恢复效果仍未实测 |
| 按页面类型取响应 | HOME／课程发现使用移动 UA；课程正文／作业列表使用项目的桌面 UA，Referer 来自本课程页 | 本次设置能取得所需 HTML；未独立证明 UA 或 Referer 能消除风控 |
| 保存后本地解析 | 列表响应解析完立即落盘；需要核对时先读本地 JSON／文本 | 避免为了反复检查同一份数据而再次请求服务端 |

本次脚本没有执行代理池轮换、账号轮换、验证码自动处理或设备标识生成。HTTP 客户端可能沿用宿主预先配置的网络出口，本次没有隔离测量出口因素，因此不声称一定直连、固定公网 IP 或 IP 对结果无影响。

**可以复现的是请求顺序、参数来源和客户端请求控制；不能从一次成功批次得出服务器的风控判定原因。** 若以后服务端要求验证，应保留已取得结果并走官方人工验证流程，而不是加并发、改写签名或重复请求来试探限制。

## 3. 请求顺序

```text
账号持有者正常网页登录，取得目标 URL 可用的会话
  → GET 学习通 HOME，校验页面结构
  → POST courselistdata，解析课程身份和入口
  → GET 课程 stucoursemiddle
  → 校验 302 Location 后 GET mycourse/stu 落地页
  → 核对课程身份，读取 enc / workEnc / t / moocDomainName
  → GET 课程声明的 work/list，解析作业条目或明确空态
  → 可选：取列表给出的已有作答链接
  → GET work/task → 校验 302 → GET work/view
  → 保存题目文本，停止；不提交或修改作答
```

首页和课程清单每批只读取一次；逐课共享本批会话。进入课程之后所用的签名必须来自该课程本次实际落地页，不能从其他课程、旧缓存或示例中复制。

## 4. 接口与请求头

简称：`M1=https://mooc1.chaoxing.com`，`M2=https://mooc2-ans.chaoxing.com`。下表 `{...}` 均为参数占位符。

| 步骤 | 方法和地址 | 参数来源及响应 |
| --- | --- | --- |
| 会话验证 | `GET M2 /mooc2-ans/visit/interaction` | HTML；读取实际首页的会话结构标志 |
| 课程清单 | `POST M2 /mooc2-ans/visit/courselistdata` | 表单见下文；返回课程卡片 HTML |
| 课程入口 | `GET M1 /visit/stucoursemiddle?courseid={courseId}&clazzid={classId}&cpi={cpi}&ismooc2=1&v=2` | URL 与身份来自课程卡片；本次通常返回 302 |
| 课程落地页 | `GET M2 /mooc2-ans/mycourse/stu?{服务端Location中的参数}` | 保留实际 Location；HTML 提供身份和签名隐藏字段 |
| 作业列表 | `GET M1 {前缀}/mooc2/work/list[.html]?courseId={courseId}&classId={classId}&cpi={cpi}&ut=s&t={pageT}&stuenc={pageEnc}&enc={pageWorkEnc}` | 优先课程页声明的列表入口；本次观察到 `/mooc2/work/list` 返回列表 HTML |
| 已有作答入口 | `GET M1 /mooc-ans/mooc2/work/task?{列表提供的完整参数}` | 本次成功样本包含 `workId={workId}`、`answerId={existingAnswerId}`、`enc={detailEnc}`；保留其他原参数，不自行生成签名 |
| 已有作答查看页 | `GET M1 /mooc-ans/mooc2/work/view?{服务端Location中的参数}` | 上一步返回 302 后读取；本次成功返回“作业详情”及实际题目正文 |

列表路径兼容范围为 `/mooc2/work/list`、`/mooc-ans/mooc2/work/list` 及两者带 `.html` 的形式。查看页此次只验证了表中的一个样本；其他 `view/look/selectWorkQuestionYiPiYue` 路由不能因名称相似就算实测通过。

请求头按阶段使用：

| 阶段 | User-Agent | Referer | 会话 |
| --- | --- | --- | --- |
| HOME、courselistdata | 下文的移动 UA | HOME | 对该目标 URL 有效的账号持有者学习通 Cookie |
| 课程入口及落地页 | 下文的桌面 UA | HOME | 逐跳重新按目标 URL 选择 Cookie |
| work/list | 桌面 UA | 本课程实际落地页 URL | 保留本课程会话及页面签名 |
| 已有作答查看 | 桌面 UA | 该课程实际作业列表 URL | 使用列表链接和服务端正常跳转 |

```text
移动 UA:
Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36

桌面 UA:
Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36
```

这些是本次实际使用的请求头，不是已证明的服务器最少必需集合。桌面 UA 用于读取含完整签名字段的课程正文；不能把 UA 切换解释为解除鉴权或风控。

`courselistdata` 使用 `application/x-www-form-urlencoded`，表单为：

```text
courseType=1
courseFolderId=0
query=
pageHeader=-1
single=0
superstarClass=0
isFirefly=0
courseLevelLabelId=0
fid=
from=
```

POST 在这里用于查询。表单中的 `fid` 为空是本次请求形态，不等于删除会话中的同名字段，也不表示任意 Cookie 可以省略。

## 5. 会话、课程身份和签名的来源

### 5.1 会话验证

HTTP 200、存在 `_uid` 或 `UID` 都不足以确认登录成功。原始核心判定同时检查首页的 `checkUserToken` 非零 32 位十六进制值、`stuPageHeader` 和 `loadStuJobInfo` 标志。出现可信登录重定向、401 或明确登录表单时结束本轮读取。

本次输入是账号持有者提供的 Cookie 请求头，没有保留原始 Cookie 的 Domain、Path、Expires 等元数据。独立工具只将它用于已核查的精确课程服务主机；这个做法不能证明任意子域可共享该 Cookie。App 正式接入仍应按每个目标 URL 从会话层读取 Cookie，保留服务端轮换的会话，账号切换后隔离旧响应。

一次省略部分字段的诊断请求曾跳转到登录页；完整会话随后成功。没有做逐字段必要性试验，不能认定某一个 Cookie 单独决定认证，也不能把那次跳转归因为风控。

### 5.2 课程卡片身份映射

| 卡片隐藏项 | 内部语义 | 后续参数名 |
| --- | --- | --- |
| `.courseId` | 课程 ID | 入口 `courseid`；作业列表 `courseId` |
| `.clazzId` | 班级 ID | 入口 `clazzid`；作业列表 `classId` |
| `.curPersonId` | 课程个人上下文标识 | `cpi` |

三项须为有效数字，且和卡片链接一致。`cpi` 不是账号 UID；不得由 UID 代替。课程名称不是唯一键，同名不同课程或班级应分开记录。课程卡片可出现在默认 `#courseList` 或置顶／普通分区，未知结构不能当成空课程清单。

### 5.3 课程落地页字段映射

| 落地页字段 | 用途 | 作业列表实际参数 |
| --- | --- | --- |
| `courseid`、`clazzid/classid`、`cpi` | 与所选卡片核对身份 | `courseId`、`classId`、`cpi` |
| `enc` | 课程页自身上下文签名 | **`stuenc={pageEnc}`** |
| `workEnc` | 作业 tab 的签名 | **`enc={pageWorkEnc}`** |
| `t` | 页面提供的时间／上下文字段 | 原样作为 `t={pageT}`，不自行生成或修改 |
| `moocDomainName` | 列表服务基址 | 仅校验通过的 HTTPS M1 基址 |
| `examEnc` | 考试 tab 字段 | 本次作业读取不用 |
| `knowledgeEnc` | 网页的其他章节／专题上下文 | 本次样本有此字段但为空；不能作为作业签名，也不能因此中断作业读取 |

**两个 `enc` 必须按表映射，不能互换。** 参数原值交给 URL builder 编码一次，不提前 urlencode 再二次编码。详情链接内的 `enc={detailEnc}` 属于另一处原始链接上下文，也不能用 `workEnc` 替换。

本次 webpage 脚本还显示了不同菜单的参数分支。脚本静态出现某个参数，不证明对应网页已经成功读取；章节目录仍未获得。

## 6. 作业列表和题目解析

本次独立导出器取 `.bottomList` 下的 `li`，标题优先 `.overHidden2/.work-title/.task-title`，状态读取 `.status`，时间读取 `.time`。保留服务端原状态，因而导出中仍区分“待批阅、待互评、已互评”。

每条详情来自本条 `data`、`data-url` 或 `href`；从 query 提取数字 `workId/answerId`。`answerId=0` 是合法的尚未提交标识，但不代表读取它一定不会创建作答记录。本次成功的题目样本选择了已有的非零 answerId；没有批量打开未开始的作业。

相对详情链接 `work/task?...` 必须相对作业模块解析。例如列表处于 `/mooc-ans/mooc2/work/list` 时，它应解析为 `/mooc-ans/mooc2/work/task`，不能直接 urljoin 成 `/mooc-ans/mooc2/work/work/task`。绝对链接和每一跳 Location 仍须校验主机、路径及课程身份。

独立导出器本次确认空态采用三个条件同时满足：没有条目、存在 `.null-data`、“暂无作业”和 `0/0` 可见。该组合是本次已观察页面的证据，不能推广为所有服务端版本的通用空态协议。原始核心 `ChxWorkParser` 仍对空容器报未知，不能把独立脚本的成功状态写成 App 已支持空列表。

以下差异仍需保留：

- 原始核心 parser 只接受已有的状态集合，并将待批阅等归一为“已完成”；本次脚本能保存互评原文，不表示生产代码已适配互评。
- 原始核心 parser 按 workId 去重并检查冲突；本次简易导出器逐行保存，133 条尚需核对稳定标识、嵌套行或其他列表项。5 条无 ID 记录不能直接丢弃，也不能默认全部是独立作业。
- 可见 `x/y` 只是页面进度提示，未独立确认其分子、分母与分页语义；不能据此自行增删条目。本次没有经过验证的分页遍历，未覆盖未知异步追加数据。
- 成功题目样本的 302 最终落到 `/mooc-ans/mooc2/work/view`，确认有题量、题目及作答时间文本。保存的可见文本仍含界面提示和隐藏弹层文字，不是已净化的题库格式。
- 本次没有访问答案保存、提交、考试或学习进度上报接口，也没有打开题目附件。仅凭 GET 不能断言服务端完全没有访问日志或其他隐性副作用。

## 7. 失败分类与已确认的排障经验

| 现象 | 本次判读和处理 |
| --- | --- |
| 0910、9010、明确验证码／安全验证 | 记录暂停；停止队列，用户在官方网页完成验证后才检查原受阻业务 |
| HTTP 429 | 记录 Retry-After 和冷却期限；冷却和人工验证条件分别满足，不自动高频重试 |
| 401、可信登录跳转、明确密码登录表单 | 会话需要重新确认；不继续拿旧签名批量请求 |
| 普通 403 | 记录拒绝访问，不能只凭状态码认定为 0910；本次章节接口返回 403，未取得正文 |
| 空容器、HTTP 200 但未知结构 | 解析未知，不显示“没有作业” |
| `unreviewed_url` | 本地路由未支持，停止该入口；不算服务器风控，也不扩大到任意 URL |
| `TooManyRedirects` | 首轮诊断把 Requests 的 `max_redirects=0` 当作关闭跳转，正常 302 也报错；离线复现后改为 `allow_redirects=False` 并手动逐跳校验 |
| HTML 注释节点解析错误 | 解析器迭代时须检查元素类型；这是本地代码错误，不是账号被拦截 |
| 缺少／为空的 `knowledgeEnc` | 是章节试读的本地字段阻断；题目读取应独立继续。不能把空字段解释为服务器验证或无课程 |

原分支已补充字符串精确 `0910` 及 HTML 独立错误码组合的暂停识别，原有 `9010`、429 和人工恢复语义保留。原始记录中的核心离线回归为 12 套／120 项全通过，此次未重跑；没有复现真实 0910 后的人工恢复，G07 仍待验证。

原文的逐跳阶段路径校验待办适用于 [core ChxApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxApi.kt) 的 `readPage()`：仅对初始地址使用阶段路径条件，重定向后主要验证可信主机。整合时静态核对该 core 实现仍有此边界；生产接入若要保证“只读列表”，仍需对每跳验证阶段路径，不能把调用 `workList()` 理解为面对任意服务端跳转都绝不进入详情。

整合所涉夜间增量修改的是 [app/data ChxApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt)，与上述 core 属于不同实现。不能用 app 模块的修改认定 core 待办已完成，也不能把原始 core 的行为及验证结果直接套用于 app 增量；此次未验证 app 增量的运行时逐跳行为。

## 8. 最小复现编排与项目对应

```text
session = 已验证且绑定当前账号的会话
courses = discoverCourses(session)          # HOME + courselistdata
for course in courses:
    checkCurrentIdentity()
    page = loadValidatedCoursePage(course) # 跟随已校验 Location
    tabs = readFieldsAndCheckIdentity(page, course)
    listPage = readWorkList(tabs, referer=page.url)
    recordRawStatusAndItems(listPage)       # 未知不当作零作业
    if verificationOrRateLimit:
        preserveResultsAndPause()
        break
# 题目查看单独执行，并使用页面提供的链接；不因章节失败取消已取得列表。
```

原始核心调用顺序是 `api.courses()` → `api.courseTabs(course)` → `api.workList(course, tabs)`。完整同步器还可能为“未交”读取详情以解析截止时间，作业列表诊断无需调用它。任务点接口 `stu-job-info` 不是作业列表，任务点全完成也不能跳过作业。

| 实现位置 | 原始研究可复用内容／整合模块边界 |
| --- | --- |
| [ChxSso.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxSso.kt) | HOME、会话候选、登录 URL 判断 |
| [ChxCourseApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxCourseApi.kt) | discoverWith、courseListRequest、requireBody、parseCourses、trustedCourseUrl |
| [core ChxApi.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxApi.kt) | courses、courseTabs、workListUrl、workDetailTarget、readPage；第 7 节逐跳阶段路径待办适用于此模块 |
| [app/data ChxApi.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxApi.kt) | 夜间增量修改所在的独立实现；不等同于 core 已修改或已验证 |
| [ChxWorkParser.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxWorkParser.kt) | 身份／隐藏域解析、详情链接和状态校验、截止时间解析 |
| [ChxWorkReader.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxWorkReader.kt) | 逐课结果隔离与未交详情截止时间读取 |
| [ChxRequestGate.kt](../chaoxing-core/src/main/kotlin/com/menglimi/chaoxing/ChxRequestGate.kt) | 串行、间隔、验证暂停、429 冷却 |
| [ChxRequestControl.kt](../app/src/main/java/com/menglimi/gdust/v2/data/ChxRequestControl.kt) | 账号身份隔离、原受阻业务恢复和会话复核 |
| [功能与接口清单](FEATURES_AND_APIS.md) | F09/G07、A16–A21 与原始实测边界 |

## 9. 本地证据与未完成范围

私人本机路径、账号、Cookie、签名值及实际课程题目不放入仓库。原始记录注明证据保留于仓库外的本地导出目录，路径和 SHA-256 由仓库外交付索引提供；此次未重新读取或校验这些原始证据文件。

| 本地证据文件名 | 用途 |
| --- | --- |
| 作业批次 `result.json`、`requests.json` | 53 门尝试、52 门列表结果、159 次请求及状态分布 |
| `course-list.json` | 本次卡片身份快照，保留课程、班级和个人上下文关系 |
| 各课程 `assignments.json`、`assignments-page.txt` | 条目字段、原状态及可见页面文字 |
| `作业清单.csv`、`课程作业.md`、`课程覆盖.json` | 原始 133 条导出的可读版本；不表示题目和课程正文全部取得 |
| 题目试读 `result.json`、`requests.json`、`assignment-questions.txt` | 7 次请求、一份已有作答查看页和真正题目正文 |
| `navigation-scripts.json`、`field-presence.json` | 网页菜单参数分支和字段存在／空值信息，不保留签名原值 |
| 两个章节试读 `requests.json`／`result.json` | App 目录接口的两次 403；补 `cx_xxt_passport=json` 后仍未成功 |

本次最后已验证的题目试读发生在 `2026-12-09T17:45:02+08:00` 至 `17:45:15+08:00`，5 次 HTTP 200、2 次 302，包含单课入口、列表、已有作答入口及查看页、两份网页导航脚本。之前“133 条全部是唯一作业”“53 门作业均成功”“章节 403 很可能由缺 passport 参数造成”等说法均没有得到充分验证，应按本文的范围理解。

当前仍欠缺：唯一作业数的最终核对、未支持课程入口、分页完整性、其余题目正文、网页章节目录和正文、资源文件及媒体本体。本文记录已验证的流程和接口，不将这些缺口或空作业、互评等尚未适配能力写成 App 已支持。
