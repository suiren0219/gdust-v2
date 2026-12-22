package com.menglimi.gdust.v2.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.util.UUID

internal enum class IndependentScheduleOrigin(val label: String) {
    LOCAL("本地新建"), CLOUD_IMPORT("个人云导入"), FILE_IMPORT("文件导入"),
}

internal class IndependentSchedule(
    val id: String,
    val name: String,
    val revision: Long,
    val savedAt: Long,
    private val document: String,
    val origin: IndependentScheduleOrigin = IndependentScheduleOrigin.CLOUD_IMPORT,
    private val parseSchedule: (String) -> ScheduleShareCodec.ParsedSchedule = ScheduleShareCodec::parse,
    initialSchedule: ScheduleShareCodec.ParsedSchedule? = null,
) {
    val schedule: ScheduleShareCodec.ParsedSchedule by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        (initialSchedule ?: parseSchedule(document)).also { require(it.name == name) { "独立课表名称与内容不一致" } }
    }

    internal fun rawDocument(): String = document
}

internal data class ScheduleCatalog(val selectedId: String = SCHOOL, val schedules: List<IndependentSchedule> = emptyList()) {
    val selected: IndependentSchedule? get() = schedules.firstOrNull { it.id == selectedId }
    companion object { const val SCHOOL = "school" }
}

/** 单条原子写入：课程、作息/学期 JSON 与选中 id 一起保存；绝不写学校缓存键。 */
internal class ScheduleLibrary(
    private val read: () -> String?,
    private val write: (String) -> Unit,
    private val parseSchedule: (String) -> ScheduleShareCodec.ParsedSchedule = ScheduleShareCodec::parse,
) {
    private var cachedText: String? = null
    private var cachedCatalog: ScheduleCatalog? = null

    fun snapshot(): ScheduleCatalog = synchronized(lock) {
        val text = read() ?: return@synchronized ScheduleCatalog().also { cachedText = null; cachedCatalog = it }
        if (text == cachedText) cachedCatalog?.let { return@synchronized it }
        val root = McpJson.objectFrom(text, MAX_BYTES)
        require(McpJson.int(root, "version", 1..1) == 1)
        val list = root.getAsJsonArray("schedules") ?: error("独立课表数据损坏")
        require(list.size() <= 20)
        val schedules = list.map { item ->
            require(item.isJsonObject) { "独立课表数据无效" }
            val row = item.asJsonObject
            val id = McpJson.text(row, "id", 80)
            require(id.isNotBlank() && id != ScheduleCatalog.SCHOOL)
            val origin = row.get("origin")?.let { value ->
                require(value.isJsonPrimitive && value.asJsonPrimitive.isString) { "课表来源无效" }
                IndependentScheduleOrigin.valueOf(value.asString)
            } ?: IndependentScheduleOrigin.CLOUD_IMPORT
            val name = McpJson.text(row, "name", MAX_NAME_LENGTH).trim()
                .also { require(it.isNotEmpty()) { "课表名称无效" } }
            val revision = McpJson.long(row, "revision").also { require(it >= 0) { "课表版本无效" } }
            val document = McpJson.text(row, "document", MAX_DOCUMENT_BYTES)
                .also { require(it.toByteArray().size <= MAX_DOCUMENT_BYTES) { "独立课表大小超限" } }
            IndependentSchedule(id, name, revision, McpJson.long(row, "savedAt"), document, origin, parseSchedule)
        }
        require(schedules.map { it.id }.distinct().size == schedules.size)
        require(schedules.none { it.name == "学校课表" } && schedules.map { it.name }.distinct().size == schedules.size) {
            "独立课表名称冲突"
        }
        val selected = McpJson.text(root, "selectedId", 80)
        require(selected == ScheduleCatalog.SCHOOL || schedules.any { it.id == selected })
        ScheduleCatalog(selected, schedules).also {
            it.selected?.schedule
            cachedText = text
            cachedCatalog = it
        }
    }

    fun import(
        document: String,
        revision: Long,
        now: Long = System.currentTimeMillis(),
        origin: IndependentScheduleOrigin = IndependentScheduleOrigin.CLOUD_IMPORT,
    ): IndependentSchedule = synchronized(lock) {
        val source = McpJson.objectFrom(document, MAX_DOCUMENT_BYTES)
        require(!source.has("schedule_empty")) { "空白本地课表不可作为个人云课表导入" }
        val parsed = ScheduleShareCodec.parse(document)
        require(revision >= 0)
        val before = snapshot()
        require(before.schedules.size < MAX_SCHEDULES) { "独立课表数量已达上限" }
        val name = uniqueName(parsed.name, before.schedules)
        val renamed = if (name == parsed.name) parsed else ScheduleShareCodec.parse(
            ScheduleShareCodec.withMetadata(parsed.document, name, parsed.remarks),
        )
        val item = IndependentSchedule(
            UUID.randomUUID().toString(), name, revision, now, renamed.document, origin,
            parseSchedule = parseSchedule, initialSchedule = renamed,
        )
        persist(ScheduleCatalog(item.id, before.schedules + item))
        item
    }

    fun create(name: String, remarks: String, calendar: CalendarInfo, now: Long = System.currentTimeMillis()): IndependentSchedule = synchronized(lock) {
        val before = snapshot()
        require(before.schedules.size < MAX_SCHEDULES) { "独立课表数量已达上限" }
        val cleanRemarks = validateRemarks(remarks)
        val uniqueName = uniqueName(name, before.schedules)
        val parsed = ScheduleShareCodec.parse(ScheduleShareCodec.createEmpty(uniqueName, cleanRemarks, calendar))
        val item = IndependentSchedule(
            UUID.randomUUID().toString(), uniqueName, 0, now, parsed.document,
            IndependentScheduleOrigin.LOCAL, parseSchedule, parsed,
        )
        persist(ScheduleCatalog(item.id, before.schedules + item))
        item
    }

    fun update(id: String, name: String, remarks: String, now: Long = System.currentTimeMillis()): IndependentSchedule = synchronized(lock) {
        require(id != ScheduleCatalog.SCHOOL) { "学校课表不可改名或编辑" }
        val before = snapshot()
        val original = before.schedules.firstOrNull { it.id == id } ?: error("课表不存在")
        val cleanRemarks = validateRemarks(remarks)
        val uniqueName = uniqueName(name, before.schedules.filterNot { it.id == id })
        val parsed = ScheduleShareCodec.parse(ScheduleShareCodec.withMetadata(
            original.schedule.document, uniqueName, cleanRemarks,
        ))
        val updated = IndependentSchedule(
            id = original.id,
            name = uniqueName,
            revision = original.revision,
            savedAt = now,
            document = parsed.document,
            origin = original.origin,
            parseSchedule = parseSchedule,
            initialSchedule = parsed,
        )
        persist(before.copy(schedules = before.schedules.map { if (it.id == id) updated else it }))
        updated
    }

    fun delete(id: String) = synchronized(lock) {
        require(id != ScheduleCatalog.SCHOOL) { "学校课表不可删除" }
        val before = snapshot()
        require(before.schedules.any { it.id == id }) { "课表不存在" }
        val remaining = before.schedules.filterNot { it.id == id }
        persist(before.copy(
            selectedId = if (before.selectedId == id) ScheduleCatalog.SCHOOL else before.selectedId,
            schedules = remaining,
        ))
    }

    fun select(id: String) = synchronized(lock) {
        val before = snapshot()
        val target = before.schedules.firstOrNull { it.id == id }
        require(id == ScheduleCatalog.SCHOOL || target != null) { "课表不存在" }
        target?.schedule
        if (before.selectedId != id) persist(before.copy(selectedId = id))
    }

    private fun uniqueName(requested: String, schedules: List<IndependentSchedule>): String {
        val base = requested.trim().also { require(it.isNotEmpty() && it.length <= MAX_NAME_LENGTH) { "课表名称必须为 1–128 个字符" } }
        val used = schedules.map { it.name }.toSet() + "学校课表"
        if (base !in used) return base
        var index = 2
        while (true) {
            val suffix = " · ${index++}"
            val candidate = base.take(MAX_NAME_LENGTH - suffix.length) + suffix
            if (candidate !in used) return candidate
        }
    }

    private fun validateRemarks(value: String): String = value.trim().also {
        require(it.length <= ScheduleShareCodec.MAX_REMARKS_LENGTH) { "课表备注不能超过 ${ScheduleShareCodec.MAX_REMARKS_LENGTH} 个字符" }
    }

    private fun persist(catalog: ScheduleCatalog) {
        require(catalog.selectedId == ScheduleCatalog.SCHOOL || catalog.schedules.any { it.id == catalog.selectedId }) {
            "当前课表不存在"
        }
        require(catalog.schedules.size <= MAX_SCHEDULES && catalog.schedules.map { it.id }.distinct().size == catalog.schedules.size) {
            "独立课表目录无效"
        }
        require(catalog.schedules.all { it.id.isNotBlank() && it.id != ScheduleCatalog.SCHOOL && it.name.isNotBlank() && it.name.length <= MAX_NAME_LENGTH }) {
            "独立课表信息无效"
        }
        val text = JsonObject().apply {
            addProperty("version", 1); addProperty("selectedId", catalog.selectedId)
            add("schedules", JsonArray().apply {
                catalog.schedules.forEach { item -> add(JsonObject().apply {
                    addProperty("id", item.id); addProperty("name", item.name); addProperty("revision", item.revision)
                    addProperty("savedAt", item.savedAt); addProperty("document", item.rawDocument())
                    addProperty("origin", item.origin.name)
                }) }
            })
        }.toString()
        require(text.toByteArray().size <= MAX_BYTES) { "独立课表总大小超限" }
        write(text)
        cachedText = text
        cachedCatalog = catalog
    }

    companion object {
        const val KEY = "schedule_library_v1"
        private const val MAX_BYTES = 8 * 1024 * 1024
        private const val MAX_SCHEDULES = 20
        private const val MAX_NAME_LENGTH = 128
        private const val MAX_DOCUMENT_BYTES = 2 * 1024 * 1024
        private val lock = Any()
    }
}
