package com.menglimi.gdust.v2.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** DTEND 按 ICS 标准为不含结束点；全日事件保留 allDay，日期不伪造上课节次。 */
data class IcsImportEvent(
    val title: String,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val location: String = "",
    val description: String = "",
    val allDay: Boolean = false,
)

class IcsImportException(message: String) : IllegalArgumentException(message)

/**
 * 独立于 Android 的严格 ICS 导入器。仅支持 VEVENT 与有限 WEEKLY 规则；
 * 不支持的重复/覆盖规则、未知时区、损坏事件或任一上限均整份失败，不返回部分结果。
 * 无 TZID 的 floating time 按调用方 defaultZone 解释；已知 IANA TZID 使用系统时区库。
 */
object IcsImportCodec {
    const val MAX_EVENTS = 5000
    const val MAX_DAYS = 366L
    private const val MAX_TEXT_LENGTH = 4 * 1024 * 1024
    private val dateFormat = DateTimeFormatter.BASIC_ISO_DATE
    private val dateTimeFormat = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss", Locale.ROOT)
        .withResolverStyle(java.time.format.ResolverStyle.STRICT)
    private val weekdays = mapOf(
        "MO" to DayOfWeek.MONDAY, "TU" to DayOfWeek.TUESDAY, "WE" to DayOfWeek.WEDNESDAY,
        "TH" to DayOfWeek.THURSDAY, "FR" to DayOfWeek.FRIDAY, "SA" to DayOfWeek.SATURDAY, "SU" to DayOfWeek.SUNDAY,
    )

    fun parse(text: String, defaultZone: ZoneId = ZoneId.systemDefault()): List<IcsImportEvent> {
        try {
            return parseCalendar(text, defaultZone)
        } catch (failure: IcsImportException) {
            throw failure
        } catch (_: Exception) {
            throw IcsImportException("ICS 日期、时间或格式无效，未导入任何事件。")
        }
    }

    private data class Property(val name: String, val params: Map<String, String>, val value: String)
    private data class DateValue(val time: ZonedDateTime, val allDay: Boolean, val floating: Boolean)

    private fun parseCalendar(text: String, zone: ZoneId): List<IcsImportEvent> {
        ensure(text.length <= MAX_TEXT_LENGTH, "ICS 文件超过 4 MiB 文本限制，请拆分后导入。")
        val unfolded = mutableListOf<String>()
        for (line in text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            if (line.startsWith(' ') || line.startsWith('\t')) {
                ensure(unfolded.isNotEmpty(), "ICS 折行缺少上一行。")
                unfolded[unfolded.lastIndex] += line.drop(1)
            } else if (line.isNotEmpty()) unfolded += line
        }
        val stack = mutableListOf<String>()
        val rawEvents = mutableListOf<List<Property>>()
        var current: MutableList<Property>? = null
        var calendarCount = 0
        for (line in unfolded) {
            val property = property(line)
            if (property.name == "BEGIN") {
                val component = property.value.uppercase(Locale.ROOT)
                when {
                    stack.isEmpty() -> {
                        ensure(component == "VCALENDAR" && calendarCount == 0, "文件必须包含且仅包含一个 VCALENDAR。")
                        calendarCount++
                    }
                    stack.last() == "VCALENDAR" -> ensure(component in setOf("VEVENT", "VTIMEZONE"),
                        "暂不支持 $component 组件，请导出仅含日历事件的 ICS。")
                    stack.last() == "VEVENT" -> ensure(component == "VALARM", "暂不支持事件内的 $component 组件。")
                    stack.last() == "VTIMEZONE" -> ensure(component in setOf("STANDARD", "DAYLIGHT"), "ICS 时区组件无效。")
                    else -> throw IcsImportException("ICS 组件嵌套无效。")
                }
                stack += component
                if (component == "VEVENT") current = mutableListOf()
            } else if (property.name == "END") {
                ensure(stack.isNotEmpty() && stack.last() == property.value.uppercase(Locale.ROOT), "ICS 组件没有正确闭合。")
                if (stack.last() == "VEVENT") {
                    rawEvents += requireNotNull(current).toList()
                    ensure(rawEvents.size <= MAX_EVENTS, "ICS 原始事件超过 5000 条，未导入任何事件。")
                    current = null
                }
                stack.removeAt(stack.lastIndex)
            } else {
                ensure(stack.isNotEmpty(), "ICS 属性位于 VCALENDAR 之外。")
                if (stack.last() == "VEVENT") current?.add(property)
                if (stack.last() == "VCALENDAR" && property.name == "METHOD") {
                    ensure(property.value.uppercase(Locale.ROOT) in setOf("PUBLISH", "REQUEST"),
                        "暂不支持此 ICS METHOD（如取消或回复），未导入任何事件。")
                }
                if (stack.last() == "VTIMEZONE" && property.name == "TZID") {
                    // 仅使用系统已有的时区规则；不默默忽略自定义 VTIMEZONE 的偏移。
                    ensure(runCatching { ZoneId.of(property.value) }.isSuccess, "暂不支持自定义时区：${property.value.take(80)}。")
                }
            }
        }
        ensure(calendarCount == 1 && stack.isEmpty(), "ICS 文件不完整，缺少 VCALENDAR 或结束标记。")
        ensure(rawEvents.isNotEmpty(), "ICS 中没有可导入的日历事件。")
        val result = mutableListOf<IcsImportEvent>()
        for ((index, properties) in rawEvents.withIndex()) {
            try {
                result += expand(properties, zone, MAX_EVENTS - result.size)
            } catch (failure: IcsImportException) {
                throw IcsImportException("第 ${index + 1} 个事件：${failure.message}")
            }
        }
        if (result.isNotEmpty()) {
            val earliest = result.minOf { it.start.toInstant() }
            val latest = result.maxOf { it.end.toInstant() }
            // 自然日范围优先，允许时区切换带来的一小时长短差。
            val startDate = earliest.atZone(zone).toLocalDate()
            val endDate = latest.atZone(zone).toLocalDate()
            ensure(ChronoUnit.DAYS.between(startDate, endDate) <= MAX_DAYS,
                "ICS 日期跨度超过 366 天，请缩小导出范围；未导入任何事件。")
        }
        return result.sortedWith(compareBy({ it.start.toInstant() }, { it.title }))
    }

    private fun expand(properties: List<Property>, zone: ZoneId, remaining: Int): List<IcsImportEvent> {
        val fields = properties.groupBy { it.name }
        for (unsupported in listOf("RDATE", "EXRULE", "RECURRENCE-ID", "DURATION")) {
            ensure(unsupported !in fields, "暂不支持 $unsupported，未导入任何事件。")
        }
        ensure(fields["STATUS"]?.any { it.value.equals("CANCELLED", true) } != true,
            "包含取消事件，暂不支持取消/覆盖规则。")
        fun one(name: String, required: Boolean = false): Property? {
            val values = fields[name].orEmpty()
            ensure(values.size <= 1, "$name 重复定义。")
            ensure(!required || values.isNotEmpty(), "缺少 $name。")
            return values.firstOrNull()
        }
        val title = one("SUMMARY")?.let { textValue(it) }?.ifBlank { "未命名事件" } ?: "未命名事件"
        val startProperty = requireNotNull(one("DTSTART", true))
        val start = dateValue(startProperty, zone)
        val end = one("DTEND")?.let { dateValue(it, zone) } ?: if (start.allDay) {
            start.copy(time = start.time.plusDays(1))
        } else throw IcsImportException("定时事件缺少 DTEND，无法确定结束时间。")
        ensure(start.allDay == end.allDay, "DTSTART 与 DTEND 的日期类型不一致。")
        ensure(end.time.toInstant() > start.time.toInstant(), "DTEND 必须晚于 DTSTART（全日结束日期不含当天）。")
        ensure(ChronoUnit.DAYS.between(start.time.toLocalDate(), end.time.withZoneSameInstant(start.time.zone).toLocalDate()) <= MAX_DAYS,
            "事件时长超过 366 天。")
        val prototype = IcsImportEvent(title, start.time, end.time,
            one("LOCATION")?.let(::textValue).orEmpty(), one("DESCRIPTION")?.let(::textValue).orEmpty(), start.allDay)
        val exclusions = fields["EXDATE"].orEmpty().flatMap { ex ->
            ex.value.split(',').map { raw ->
                val value = dateValue(ex.copy(value = raw), zone)
                ensure(value.allDay == start.allDay, "EXDATE 与 DTSTART 类型不一致。")
                value.time.toInstant()
            }
        }.toSet()
        val rule = one("RRULE") ?: return if (start.time.toInstant() in exclusions) emptyList() else {
            ensure(remaining > 0, "ICS 展开后超过 5000 条，未导入任何事件。")
            listOf(prototype)
        }
        ensure(rule.params.isEmpty(), "RRULE 参数暂不支持。")
        val parts = linkedMapOf<String, String>()
        for (part in rule.value.uppercase(Locale.ROOT).split(';')) {
            val pair = part.split('=', limit = 2)
            ensure(pair.size == 2 && pair[1].isNotEmpty() && parts.put(pair[0], pair[1]) == null, "RRULE 格式无效或字段重复。")
        }
        ensure(parts.keys.all { it in setOf("FREQ", "INTERVAL", "BYDAY", "COUNT", "UNTIL", "WKST") },
            "RRULE 包含暂不支持的复杂重复规则。")
        ensure(parts["FREQ"] == "WEEKLY", "目前仅支持 FREQ=WEEKLY 的重复事件。")
        val interval = parts["INTERVAL"]?.let { positiveInt(it, "INTERVAL") } ?: 1
        val count = parts["COUNT"]?.let { positiveInt(it, "COUNT") }
        ensure(count == null || count <= MAX_EVENTS, "COUNT 超过 5000 条限制。")
        ensure((count != null) xor ("UNTIL" in parts), "重复事件必须且只能以 COUNT 或 UNTIL 限定范围。")
        val until = parts["UNTIL"]?.let { raw ->
            val value = dateValue(Property("UNTIL", if (start.allDay) mapOf("VALUE" to "DATE") else emptyMap(), raw),
                start.time.zone)
            ensure(value.allDay == start.allDay, "UNTIL 与 DTSTART 的日期类型不一致。")
            if (!start.allDay && !start.floating) ensure(raw.endsWith('Z'), "带时区的 DTSTART 要求 UNTIL 使用 UTC（Z）。")
            ensure(value.time.toInstant() >= start.time.toInstant(), "UNTIL 早于 DTSTART。")
            ensure(ChronoUnit.DAYS.between(start.time.toLocalDate(), value.time.withZoneSameInstant(start.time.zone).toLocalDate()) < MAX_DAYS,
                "重复范围超过 366 天，未导入任何事件。")
            value.time.toInstant()
        }
        val days = parts["BYDAY"]?.split(',')?.map { day ->
            weekdays[day] ?: throw IcsImportException("仅支持不带序号的 BYDAY（如 MO,WE），不支持 $day。")
        }?.toSet() ?: setOf(start.time.dayOfWeek)
        ensure(start.time.dayOfWeek in days, "DTSTART 与 BYDAY 不匹配，无法可靠展开。")
        val weekStart = parts["WKST"]?.let { weekdays[it] ?: throw IcsImportException("WKST 无效。") } ?: DayOfWeek.MONDAY
        val anchor = start.time.toLocalDate().with(TemporalAdjusters.previousOrSame(weekStart))
        val duration = Duration.between(start.time.toInstant(), end.time.toInstant())
        val allDayLength = ChronoUnit.DAYS.between(start.time.toLocalDate(), end.time.toLocalDate())
        val events = mutableListOf<IcsImportEvent>()
        var generated = 0
        var date = start.time.toLocalDate()
        while (count == null || generated < count) {
            // UNTIL 已到下一天即可结束，不为检查上界额外构造无效的夏令时时刻。
            if (until != null && date > until.atZone(start.time.zone).toLocalDate()) break
            ensure(ChronoUnit.DAYS.between(start.time.toLocalDate(), date) < MAX_DAYS,
                "重复范围超过 366 天，未导入任何事件。")
            val week = ChronoUnit.DAYS.between(anchor, date) / 7
            if (date.dayOfWeek in days && week % interval == 0L) {
                val occurrence = if (start.allDay) date.atStartOfDay(start.time.zone)
                    else strictAt(date.atTime(start.time.toLocalTime()), start.time.zone)
                if (until != null && occurrence.toInstant() > until) break
                generated++ // COUNT 包括被 EXDATE 排除的原始重复次数。
                if (occurrence.toInstant() !in exclusions) {
                    ensure(events.size < remaining, "ICS 展开后超过 5000 条，未导入任何事件。")
                    val occurrenceEnd = if (start.allDay) date.plusDays(allDayLength).atStartOfDay(start.time.zone)
                        else occurrence.plus(duration).withZoneSameInstant(end.time.zone)
                    events += prototype.copy(start = occurrence, end = occurrenceEnd)
                }
            }
            date = date.plusDays(1)
        }
        return events
    }

    private fun positiveInt(raw: String, field: String): Int = raw.toIntOrNull()?.takeIf { it > 0 }
        ?: throw IcsImportException("$field 必须是有效正整数。")

    private fun dateValue(property: Property, defaultZone: ZoneId): DateValue {
        ensure(property.params.keys.all { it in setOf("VALUE", "TZID") }, "${property.name} 包含暂不支持的参数。")
        val raw = property.value
        val type = property.params["VALUE"]?.uppercase(Locale.ROOT)
        ensure(type == null || type in setOf("DATE", "DATE-TIME"), "日期 VALUE 类型暂不支持。")
        val allDay = type == "DATE"
        if (allDay) {
            ensure("TZID" !in property.params && raw.matches(Regex("[0-9]{8}")), "全日事件应使用 VALUE=DATE:yyyyMMdd。")
            return DateValue(LocalDate.parse(raw, dateFormat).atStartOfDay(defaultZone), true, true)
        }
        ensure(raw.matches(Regex("[0-9]{8}T[0-9]{6}Z?")), "日期时间应为 yyyyMMdd'T'HHmmss，或 VALUE=DATE 的全日日期。")
        val utc = raw.endsWith('Z')
        ensure(!utc || "TZID" !in property.params, "UTC 日期时间不能同时指定 TZID。")
        val zone = if (utc) ZoneOffset.UTC else property.params["TZID"]?.let { id ->
            runCatching { ZoneId.of(id) }.getOrNull() ?: throw IcsImportException("未知或不支持的时区：${id.take(80)}。")
        } ?: defaultZone
        val dateTime = LocalDateTime.parse(raw.removeSuffix("Z"), dateTimeFormat)
        return DateValue(strictAt(dateTime, zone), false, !utc && "TZID" !in property.params)
    }

    private fun strictAt(dateTime: LocalDateTime, zone: ZoneId): ZonedDateTime {
        val offsets = zone.rules.getValidOffsets(dateTime)
        ensure(offsets.isNotEmpty(), "日期时间落在夏令时跳过的时段，无法可靠导入。")
        // RFC 5545：回拨产生两个同名本地时刻时采用第一次出现的时刻。
        return ZonedDateTime.ofStrict(dateTime, offsets.first(), zone)
    }

    private fun property(line: String): Property {
        var quoted = false
        var colon = -1
        for (index in line.indices) {
            if (line[index] == '"') quoted = !quoted
            if (line[index] == ':' && !quoted) { colon = index; break }
        }
        ensure(colon > 0 && !quoted, "ICS 属性格式无效。")
        val header = line.substring(0, colon)
        val segments = mutableListOf<String>()
        var from = 0
        quoted = false
        for (index in header.indices) {
            if (header[index] == '"') quoted = !quoted
            if (header[index] == ';' && !quoted) { segments += header.substring(from, index); from = index + 1 }
        }
        segments += header.substring(from)
        val name = segments.first().uppercase(Locale.ROOT)
        ensure(name.matches(Regex("[A-Z0-9-]+")), "ICS 属性名称无效。")
        val params = linkedMapOf<String, String>()
        for (segment in segments.drop(1)) {
            val pair = segment.split('=', limit = 2)
            ensure(pair.size == 2 && pair[1].isNotEmpty(), "ICS 属性参数格式无效。")
            val key = pair[0].uppercase(Locale.ROOT)
            ensure(params.put(key, pair[1].removeSurrounding("\"")) == null, "ICS 属性参数重复。")
        }
        return Property(name, params, line.substring(colon + 1))
    }

    private fun textValue(property: Property): String {
        ensure(property.params.keys.all { it == "LANGUAGE" || it == "VALUE" }, "${property.name} 的编码或参数暂不支持。")
        ensure(property.params["VALUE"]?.uppercase(Locale.ROOT).let { it == null || it == "TEXT" }, "文本 VALUE 类型无效。")
        val result = StringBuilder()
        var index = 0
        while (index < property.value.length) {
            val char = property.value[index++]
            if (char != '\\') result.append(char)
            else {
                ensure(index < property.value.length, "文本转义不完整。")
                result.append(when (val escaped = property.value[index++]) {
                    'n', 'N' -> '\n'
                    '\\', ';', ',' -> escaped
                    else -> throw IcsImportException("不支持的文本转义。")
                })
            }
        }
        return result.toString()
    }

    private fun ensure(condition: Boolean, message: String) {
        if (!condition) throw IcsImportException(message)
    }
}
