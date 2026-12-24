# 正方教评 SDK

`nexio/core/src/commonMain/kotlin/com/haooz/chedule/data/evaluation` 提供供课表软件调用的跨平台教评领域层。

## 能力

- 查询待评/已评教学班列表
- 获取某门课的动态教评模板
- 从 HTML 动态解析分组、题目和评分选项
- 校验答案是否属于对应题目
- 保存草稿
- 校验完整答案后提交
- 识别 HTTP 认证失效和登录页响应

题目数量、分组数量和选项 ID 都从详情页读取，不依赖固定的 12 项或 16 项问卷。

## 依赖宿主的部分

SDK 不创建账号登录、不读取 Cookie、不保存会话，也不负责教务入口选择。宿主需要注入：

1. 已登录正方教务会话的 HTTP 传输；
2. 经过宿主白名单校验的教务 base URL；
3. 现有的 CookieJar、会话版本、取消和重定向策略；
4. `isAllowedUrl` 白名单回调，SDK 会在每次请求前校验 HTTP(S) scheme，并要求初始 URL 通过该回调；
5. 禁止自动跟随跨 origin 重定向，或提供能校验重定向目标的会话 HTTP 实现。

`isAllowedUrl` 只校验 SDK 交给 `HttpService` 的初始 URL，不能约束 HTTP 客户端内部跟随的重定向目标。因此，在课表软件接入前必须关闭自动重定向，或让传输层在每次重定向时重新执行同一 origin 白名单。已有 `HttpService` 的宿主可以使用 `HttpServiceEvaluationTransport` 作为适配器。若宿主的
`HttpService` 没有 CookieJar，需要先接入课表软件现有的会话实现，不能直接用无状态 HTTP
客户端代替，否则列表会返回登录页。当前仓库只提供 SDK 领域层和测试，尚未在 `androidApp` 或 `ui-shared` 放入生产调用点；产品接入需要另行完成会话传输和 UI 接线。

## 基本用法

```kotlin
val transport = HttpServiceEvaluationTransport(
    http = sessionHttpService,
    baseUrl = teachingBaseUrl, // 宿主已验证的正方上下文根，例如包含 /jwglxt
    isAllowedUrl = teachingUrlPolicy::allows, // 只允许宿主已登记的教务 origin
)
val evaluation = EvaluationClient(transport)

val page = evaluation.listCourses()
val course = page.items.first { it.submitStatus.contains("未评") }
val template = evaluation.getTemplate(course)

// UI 根据 template.sections/questions/options 渲染选择器，答案来自用户当前选择。
val answers: Map<String, String> = uiState.selectedOptionIds
val draft = EvaluationDraft(
    answers = answers,
    comment = uiState.comment,
)

// 自动保存草稿；提交前应由用户在 UI 中明确确认。
evaluation.save(course, template, draft)
if (uiState.userConfirmedSubmit) {
    evaluation.submit(course, template, draft)
}
```

SDK 不默认替用户选择某个评价等级；选项由课表软件 UI 或用户操作产生。`submit` 会拒绝
缺题、未知题目、非法选项和超过 500 字的评语。

## 协议端点

相对宿主提供的正方上下文根，SDK 使用以下固定路径：

- `xspjgl/xspj_cxXspjIndex.html?doType=query&gnmkdm=N401605`
- `xspjgl/xspj_cxXspjDisplay.html?gnmkdm=N401605`
- `xspjgl/xspj_bcXspj.html?gnmkdm=N401605`
- `xspjgl/xspj_tjXspj.html?gnmkdm=N401605`（提交端点按公开客户端参考设置；本校实例尚未联调）

保存和提交的 body 使用 `application/x-www-form-urlencoded`，动态字段形如：

```text
modelList[0].xspjList[0].childXspjList[0].pfdjdmxmb_id=<option-id>
```

SDK 会依据模板的真实索引和值构造这些字段，不把教师、课程或选项 ID 写死。

## 测试

`nexio/core` 属于 `nexio` 独立子工程，测试需在 `nexio` 目录执行：

```bash
cd nexio
./gradlew :core:jvmTest --no-daemon
./gradlew :core:check --no-daemon
```

测试覆盖动态 HTML 解析、URL 编码、答案校验、列表 JSON 解析、登录页识别以及保存/提交
端点调用。未使用真实账号或真实教务请求进行自动化测试。
