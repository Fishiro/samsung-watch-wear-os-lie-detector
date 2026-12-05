package dev.wearpolygraph.core

import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.sensor.FakeSensorSource
import dev.wearpolygraph.core.session.RecordingSession
import dev.wearpolygraph.core.storage.SessionWriter
import dev.wearpolygraph.core.time.ManualClock
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Ghi một phiên hoàn chỉnh bằng FakeSensorSource vào `build/e2e-session/` để test Python
 * (analysis/tests/test_kotlin_output.py) kiểm tra định dạng do Kotlin sinh ra khớp schema.
 */
class EndToEndSessionTest {
    @Test
    fun `ghi phien day du cho kiem thu lien ngon ngu`() {
        val out = File(System.getProperty("e2e.out") ?: "build/e2e-session")
        out.deleteRecursively()
        val clock = ManualClock()
        val dir = File(out, "kotlin-e2e")
        val session = RecordingSession(TestFixtures.metadata(clock, "kotlin-e2e"), SessionWriter(dir), clock, TestFixtures.sequentialIds("ev"))
        val src = FakeSensorSource(TestScope(), clock)
        src.connect()
        session.start()
        session.updateSensors(SensorType.entries.toSet(), FakeSensorSource.SUPPORTED, "fake-1.0")
        src.start(SensorType.entries.toSet(), session)
        session.beginBaseline()

        fun run(seconds: Int) = repeat(seconds) { clock.advanceMs(1000); src.emitBatch(1000) }
        run(30)
        session.endBaseline()
        listOf("Q01" to QuestionCategory.NEUTRAL, "Q02" to QuestionCategory.RELEVANT).forEach { (q, c) ->
            run(5)
            session.mark(EventType.QUESTION_START, q, c)
            run(3)
            session.mark(EventType.ANSWER_START, q, c)
            run(3)
            session.mark(EventType.ANSWER_END, q, c)
        }
        run(10)
        session.stop()
        SensorType.entries.forEach { assertTrue("thiếu ${it.fileName}", File(dir, it.fileName).length() > 0) }
    }
}
