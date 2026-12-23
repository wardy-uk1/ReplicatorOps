package dev.vantara.replicatorops.data

import dev.vantara.replicatorops.alert.RedAlerts
import dev.vantara.replicatorops.ui.Voice
import dev.vantara.replicatorops.ui.VoiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedModeTest {
    @Test fun modeFromFactor() {
        assertEquals(SpeedMode.QUIET, SpeedMode.of(0.5))
        assertEquals(SpeedMode.NORMAL, SpeedMode.of(1.0))
        assertEquals(SpeedMode.FAST, SpeedMode.of(1.24))
        assertEquals(SpeedMode.SPEEDY, SpeedMode.of(1.66))
        assertNull(SpeedMode.of(1.1))
    }

    @Test fun voice() {
        assertEquals(VoiceCommand.SPEED_QUIET, Voice.parse("Computer, speed quiet"))
        assertEquals(VoiceCommand.SPEED_SPEEDY, Voice.parse("speedy mode"))
        assertEquals(VoiceCommand.SPEED_FAST, Voice.parse("computer fast mode"))
        assertEquals(VoiceCommand.SPEED_NORMAL, Voice.parse("normal speed"))
        assertEquals(VoiceCommand.TIME_LEFT, Voice.parse("how long is left"))
    }

    @Test fun notificationSteps() {
        assertEquals(SpeedMode.FAST, RedAlerts.stepSpeed(100, faster = true))
        assertEquals(SpeedMode.QUIET, RedAlerts.stepSpeed(100, faster = false))
        assertNull(RedAlerts.stepSpeed(166, faster = true))
        assertNull(RedAlerts.stepSpeed(50, faster = false))
        assertEquals(SpeedMode.FAST, RedAlerts.stepSpeed(110, faster = true))
    }

    @Test fun timeLeftFollowsSpeedStraightAway() {
        // Half way after an hour at 100%: about an hour left. Switching to Quiet doubles it.
        val p = PrinterState(progress = 0.5, printDuration = 3600.0, speedFactor = 1.0, paceFactor = 1.0)
        val normal = p.remaining(7200.0)!!
        val quiet = p.copy(speedFactor = 0.5).remaining(7200.0)!!
        assertEquals(3600.0, normal, 1.0)
        assertEquals(7200.0, quiet, 1.0)
    }
}
