package dev.wearpolygraph.core

import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.model.SessionMetadata
import dev.wearpolygraph.core.session.RecordingSession
import dev.wearpolygraph.core.session.SessionState
import dev.wearpolygraph.core.storage.SessionJson
import dev.wearpolygraph.core.storage.SessionRepository
import dev.wearpolygraph.core.storage.SessionWriter
import dev.wearpolygraph.core.time.ManualClock
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RecordingSessionTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val clock = ManualClock()

    private fun newSession(dir: File = tmp.newFolder("s1")) =
        RecordingSession(TestFixtures.metadata(clock), SessionWriter(dir), clock, TestFixtures.sequentialIds())

    private fun eda(value: Double) =
        SensorSample(SensorType.EDA, clock.wall, clock.elapsed, clock.wall, QualityFlag.VALID, 0, listOf(value))

    @Test
    fun `phien day du ghi dung cac file`() {
        val dir = tmp.newFolder("full")
        val s = newSession(dir)
        s.start()
        s.onSamples(listOf(eda(1.0))) // trước baseline -> bị bỏ
        s.beginBaseline()
        repeat(3) { clock.advanceMs(1000); s.onSamples(listOf(eda(2.0 + it))) }
        s.endBaseline()
        clock.advanceMs(500)
        s.mark(EventType.QUESTION_START, questionId = "Q01", category = QuestionCategory.NEUTRAL)
        clock.advanceMs(2000)
        s.mark(EventType.ANSWER_START, questionId = "Q01")
        s.stop()

        assertEquals(SessionState.STOPPED, s.state.value)
        assertEquals(1L, s.droppedSamples)

        val csv = File(dir, "samples_eda.csv").readLines()
        assertEquals(SensorType.EDA.csvHeader.joinToString(","), csv.first())
        assertEquals(4, csv.size) // header + 3 mẫu

        val events = File(dir, "events.jsonl").readLines().map { SessionJson.parseToJsonElement(it).jsonObject }
        val types = events.map { it.getValue("event_type").jsonPrimitive.content }
        assertTrue(types.containsAll(listOf("BASELINE_START", "BASELINE_END", "QUESTION_START", "ANSWER_START", "SYSTEM")))
        // mọi event có đủ các khóa schema yêu cầu (kể cả null)
        val required = listOf("event_id", "session_id", "event_type", "timestamp_wall_ms", "timestamp_elapsed_ns", "source",
            "question_id", "question_category", "answer_ground_truth", "operator_note", "system_code", "detail")
        events.forEach { e -> required.forEach { k -> assertTrue("thiếu $k", e.containsKey(k)) } }

        val meta = SessionWriter.readMetadata(dir)
        assertNotNull(meta)
        assertEquals("USER_STOP", meta!!.endReason)
        assertNotNull(meta.endTime)
    }

    @Test
    fun `khong cho marker khi chua ghi`() {
        val s = newSession()
        s.start()
        assertThrows(IllegalStateException::class.java) { s.mark(EventType.QUESTION_START) }
    }

    @Test
    fun `khong cho tao phien thieu consent hoac ma nguoi tham gia la ten that`() {
        val base = TestFixtures.metadata(clock)
        assertThrows(IllegalArgumentException::class.java) {
            RecordingSession(base.copy(consent = false), SessionWriter(tmp.newFolder()), clock)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecordingSession(base.copy(participantCode = "Nguyễn Văn A"), SessionWriter(tmp.newFolder()), clock)
        }
        assertTrue(SessionMetadata.isValidParticipantCode("P001"))
    }

    @Test
    fun `phuc hoi phien bi gian doan`() {
        val root = tmp.newFolder("root")
        val repo = SessionRepository(root)
        val s = newSession(repo.sessionDir("session-test"))
        s.start()
        s.beginBaseline()
        s.flushToDisk()
        // giả lập app bị kill: không gọi stop()
        val recovered = repo.recoverInterrupted(clock)
        assertEquals(listOf("session-test"), recovered)
        assertEquals(SessionRepository.END_REASON_RECOVERED, repo.list().single().metadata.endReason)
    }
}
