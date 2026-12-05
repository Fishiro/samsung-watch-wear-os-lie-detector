package dev.wearpolygraph.core

import dev.wearpolygraph.core.session.IllegalSessionTransition
import dev.wearpolygraph.core.session.SessionState
import dev.wearpolygraph.core.session.SessionStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionStateMachineTest {
    @Test
    fun `luong chuan di het cac trang thai`() {
        val m = SessionStateMachine()
        listOf(
            SessionState.PREPARING,
            SessionState.BASELINE,
            SessionState.RUNNING,
            SessionState.STOPPING,
            SessionState.STOPPED,
        ).forEach { m.transition(it) }
        assertEquals(SessionState.STOPPED, m.state)
    }

    @Test
    fun `khong duoc bo qua baseline`() {
        val m = SessionStateMachine()
        m.transition(SessionState.PREPARING)
        assertFalse(m.canTransition(SessionState.RUNNING))
        assertThrows(IllegalSessionTransition::class.java) { m.transition(SessionState.RUNNING) }
    }

    @Test
    fun `STOPPED la trang thai cuoi`() {
        val m = SessionStateMachine(SessionState.STOPPED)
        SessionState.entries.forEach { assertFalse(m.canTransition(it)) }
    }

    @Test
    fun `co the dung som trong baseline va tu ERROR`() {
        val m = SessionStateMachine(SessionState.BASELINE)
        m.transition(SessionState.ERROR)
        m.transition(SessionState.STOPPING)
        m.transition(SessionState.STOPPED)
        assertEquals(SessionState.STOPPED, m.state)
    }
}
