package com.menglimi.gdust.v2.data

import java.util.Collections

/** 按原始 JSON 复用只读快照；写入、恢复或清空后，下次读取自动失效。 */
internal class TodoSnapshotCache(private val decode: (String) -> List<Todo>) {
    private var cachedJson: String? = null
    private var cached: List<Todo> = emptyList()

    @Synchronized
    fun load(json: String): List<Todo> {
        if (json == cachedJson) return cached
        val decoded = Collections.unmodifiableList(decode(json).toList())
        cached = decoded
        cachedJson = json
        return decoded
    }
}
