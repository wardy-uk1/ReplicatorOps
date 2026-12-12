package dev.vantara.replicatorops.data

import dev.vantara.replicatorops.data.NozzleClearCommands.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NozzleClearTest {
    @Test fun materialNames() {
        assertEquals("PLA", NozzleClearCommands.materialKey("PLA Matte"))
        assertEquals("PLA-CF", NozzleClearCommands.materialKey("PLA-CF"))
        assertEquals("PETG", NozzleClearCommands.materialKey("QIDI PETG Rapido"))
        assertEquals("PETG-CF", NozzleClearCommands.materialKey("PETG-CF"))
        assertEquals("PA-CF", NozzleClearCommands.materialKey("PA12-CF"))
        assertEquals("ABS", NozzleClearCommands.materialKey("ABS-GF"))
        assertEquals("ASA", NozzleClearCommands.materialKey("asa"))
        assertEquals("TPU", NozzleClearCommands.materialKey("TPU 95A"))
        assertEquals("PC", NozzleClearCommands.materialKey("PC"))
        assertNull(NozzleClearCommands.materialKey("Mystery"))
        assertNull(NozzleClearCommands.materialKey(null))
    }

    @Test fun commands() {
        assertEquals("NOZZLE_CLEAR MODE=SET LENGTH=100 MATERIAL=PETG", NozzleClearCommands.start(Mode.SET, 100, "PETG"))
        assertEquals("NOZZLE_CLEAR MODE=PULSE CYCLES=10", NozzleClearCommands.start(Mode.PULSE, 10, null))
        assertEquals("NOZZLE_CLEAR MODE=CONTINUOUS MAX=300", NozzleClearCommands.start(Mode.CONTINUOUS, 300, "nonsense"))
        assertEquals("NOZZLE_CLEAR MODE=SET LENGTH=500", NozzleClearCommands.start(Mode.SET, 9999, null))
    }
}
