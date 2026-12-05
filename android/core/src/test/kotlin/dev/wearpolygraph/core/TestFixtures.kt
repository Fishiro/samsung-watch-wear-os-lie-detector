package dev.wearpolygraph.core

import dev.wearpolygraph.core.model.DeviceInfo
import dev.wearpolygraph.core.model.SensorBackend
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.model.SessionMetadata
import dev.wearpolygraph.core.time.IdGenerator
import dev.wearpolygraph.core.time.ManualClock
import dev.wearpolygraph.core.time.isoUtc

/** Dữ liệu dùng chung cho các test. */
object TestFixtures {
    fun sequentialIds(prefix: String = "id"): IdGenerator {
        var n = 0
        return IdGenerator { "$prefix-${++n}" }
    }

    fun metadata(clock: ManualClock, sessionId: String = "session-test") = SessionMetadata(
        sessionId = sessionId,
        participantCode = "P001",
        protocolVersion = "pilot-0.1",
        consent = true,
        appVersion = "test",
        device = DeviceInfo("TestWatch", "TestCo", "16", "test/fingerprint", null, SensorBackend.FAKE),
        startTime = isoUtc(clock.wall),
        startWallMs = clock.wall,
        startElapsedNs = clock.elapsed,
        sensorsRequested = SensorType.entries,
        sensorsAvailable = SensorType.entries,
    )
}
