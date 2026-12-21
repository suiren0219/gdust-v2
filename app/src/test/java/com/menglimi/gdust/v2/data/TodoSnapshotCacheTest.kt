package com.menglimi.gdust.v2.data

import com.google.gson.Gson
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TodoSnapshotCacheTest {
    @Test
    fun identicalJsonReusesDecodedSnapshotAndChangedJsonInvalidatesIt() {
        val decodes = AtomicInteger()
        val cache = TodoSnapshotCache {
            decodes.incrementAndGet()
            parseTodos(it, Gson())
        }
        val json = "[{\"id\":1,\"text\":\"待办\",\"done\":false}]"

        val first = cache.load(json)
        val second = cache.load(json)
        val changed = cache.load("[{\"id\":2,\"text\":\"新的待办\",\"done\":false}]")

        assertSame(first, second)
        assertEquals(2, decodes.get())
        assertEquals(1L, first.single().id)
        assertEquals(2L, changed.single().id)
    }

    @Test
    fun malformedJsonStillBecomesStableEmptySnapshot() {
        val decodes = AtomicInteger()
        val cache = TodoSnapshotCache {
            decodes.incrementAndGet()
            emptyList()
        }

        val first = cache.load("not-json")
        val second = cache.load("not-json")

        assertSame(first, second)
        assertEquals(1, decodes.get())
        assertEquals(emptyList<Todo>(), first)
    }
}
