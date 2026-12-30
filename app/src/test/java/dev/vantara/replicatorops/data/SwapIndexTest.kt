package dev.vantara.replicatorops.data

import dev.vantara.replicatorops.slicer.CuraGcode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SwapIndexTest {
    private fun file(): String = buildString {
        appendLine("; start")
        appendLine("T0")
        appendLine("G28")
        for (layer in 1..6) {
            appendLine(";LAYER_CHANGE")
            appendLine(";TYPE:Outer wall")
            appendLine("G1 X10 Y10 E1")
            if (layer == 3 || layer == 5) {
                val (from, to) = if (layer == 3) 0 to 2 else 2 to 0
                CuraGcode.toolChange(from, to, layer * 0.2, CuraGcode.ToolChange()).forEach { appendLine(it) }
                appendLine(";TYPE:Outer wall")
                appendLine("G1 X20 Y20 E1")
            }
        }
    }

    private fun index(text: String) = SwapIndex.parse(text.byteInputStream(Charsets.ISO_8859_1))

    @Test fun findsQidiSwaps() {
        val text = file()
        val idx = index(text)
        assertEquals(2, idx.total)
        val first = idx.swaps.first { it.number == 1 }
        assertEquals(0, first.fromTool)
        assertEquals(2, first.toTool)
        assertEquals(3, first.layer)
        assertEquals(5, idx.swaps.first { it.number == 2 }.layer)
    }

    @Test fun stepsFollowThePosition() {
        val text = file()
        val idx = index(text)
        fun at(marker: String, nth: Int = 0): Long {
            var i = -1
            repeat(nth + 1) { i = text.indexOf(marker, i + 1) }
            return i.toLong() + 1
        }
        assertEquals(SwapStep.CUTTING, idx.status(at("CUT_FILAMENT")).step)
        assertEquals(SwapStep.UNLOADING, idx.status(at("UNLOAD_T0")).step)
        assertEquals(SwapStep.LOADING, idx.status(at("\nT2") + 1).step)
        assertEquals(SwapStep.PURGING, idx.status(at("; FLUSH_START")).step)
        assertEquals(SwapStep.FINISHING, idx.status(at("BUFFER_MONITORING ENABLE=1")).step)
        val during = idx.status(at("CUT_FILAMENT"))
        assertEquals(1, during.current?.number)
        assertEquals(1, during.left)
        // Between swaps: none current, the next is swap 2 on layer 5.
        val between = idx.status(at(";LAYER_CHANGE", 3))
        assertNull(between.current)
        assertEquals(5, between.next?.layer)
        assertEquals("Swaps 1 of 2 done · next at layer 5", SwapText.upcoming(between))
    }

    @Test fun plainToolLines() {
        val idx = index("T0\n;LAYER_CHANGE\nG1 X1 E1\n;LAYER_CHANGE\nT1\nG1 E5\n;TYPE:Wall\nG1 X2 E1\n")
        assertEquals(1, idx.total)
        assertEquals(2, idx.swaps.first { it.number == 1 }.layer)
    }

    @Test fun text() {
        val box = BoxState(
            slots = listOf(
                BoxSlot(0, true, "PLA", 0xFFFFFFFF), BoxSlot(1, true, "PLA", 0xFF000000),
                BoxSlot(2, true, "PETG", 0xFFD0202A), BoxSlot(3, false, null, null),
            ),
            temperature = null, humidity = null, target = null, activeSlot = 0,
        )
        val st = SwapStatus(Swap(1, 0, 2, 3, 0, 10, emptyList()), SwapStep.CUTTING, 4, null, 3)
        assertEquals("Slot 1 PLA White → Slot 3 PETG Red", SwapText.route(st, box))
        assertEquals("Swap 1/4 · Cutting the filament · to Slot 3 PETG Red", SwapText.short(st, box))
        assertNotNull(SwapText.title(st))
    }
}
