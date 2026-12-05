package dev.wearpolygraph.watch.remote

import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteCommandTest {
    private fun parse(vararg kv: Pair<String, String?>) = RemoteCommand.parse(mapOf(*kv))

    @Test
    fun `start hop le can ma P001 va consent`() {
        assertEquals(RemoteCommand.Start("P001"), parse("cmd" to "start", "participant" to "P001", "consent" to "true").getOrThrow())
        assertTrue(parse("cmd" to "start", "participant" to "P001").isFailure)
        assertTrue(parse("cmd" to "start", "participant" to "P1", "consent" to "true").isFailure)
        assertTrue(parse("cmd" to "start", "participant" to "P001; rm -rf /", "consent" to "true").isFailure)
    }

    @Test
    fun `mark kiem tra loai ma cau va nhom`() {
        val ok = parse("cmd" to "mark", "type" to "QUESTION_START", "question" to "Q03", "category" to "RELEVANT").getOrThrow()
        assertEquals(RemoteCommand.Mark(EventType.QUESTION_START, "Q03", QuestionCategory.RELEVANT, ""), ok)
        assertTrue(parse("cmd" to "mark", "type" to "SYSTEM").isFailure)
        assertTrue(parse("cmd" to "mark", "type" to "BASELINE_START").isFailure)
        assertTrue(parse("cmd" to "mark", "type" to "NOTE", "question" to "../x").isFailure)
        assertTrue(parse("cmd" to "mark", "type" to "NOTE", "category" to "LIE").isFailure)
    }

    @Test
    fun `ghi chu bo ky tu dieu khien va cat do dai`() {
        val m = parse("cmd" to "mark", "type" to "NOTE", "note" to "a\nb\u0000c" + "x".repeat(500)).getOrThrow() as RemoteCommand.Mark
        assertTrue(m.note.startsWith("abc"))
        assertEquals(RemoteCommand.MAX_NOTE, m.note.length)
    }

    @Test
    fun `delete chi nhan uuid`() {
        assertTrue(parse("cmd" to "delete", "session" to "789f9fa7-a868-4e7d-8b06-8eee10ee232c").isSuccess)
        assertTrue(parse("cmd" to "delete", "session" to "../../databases").isFailure)
    }

    @Test
    fun `lenh la bi tu choi`() {
        assertTrue(parse("cmd" to "exec").isFailure)
        assertTrue(parse().isFailure)
    }
}
