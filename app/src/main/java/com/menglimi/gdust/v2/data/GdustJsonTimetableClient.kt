package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import okhttp3.Request

internal data class GdustJsonTimetableResult(
    val calendar: CalendarInfo,
    val blocks: List<CourseBlock>,
)

/** 按 Nexio JSON 适配包执行课表请求，并沿用现有会话证据校验。 */
internal class GdustJsonTimetableClient(
    private val pack: GdustTimetablePack,
    private val sendRequest: suspend (Request) -> SessionResponse,
) {
    suspend fun sync(base: String, calendar: CalendarInfo): GdustJsonTimetableResult {
        val response = try {
            sendRequest(pack.buildRequest(base, calendar))
        } catch (cancelled: CancellationException) {
            throw cancelled
        }
        val evidence = teachingSessionEvidence(response)
        if (evidence == false) {
            val status = response.status.takeIf { it in 300..399 || it == 401 || it == 901 } ?: 401
            throw AuthFailed(status, "教务会话已失效，请完成学校统一登录。")
        }
        if (response.status !in 200..299) {
            throw IllegalStateException("教务课表请求失败 HTTP ${response.status}")
        }
        if (evidence != true) throw IllegalStateException("教务未返回可验证的课表数据，请稍后重试。")
        val blocks = pack.parseSchedule(response.body, calendar)
        require(blocks.isNotEmpty()) { "教务功能包返回空课表" }
        return GdustJsonTimetableResult(calendar, blocks)
    }
}
