package dev.vantara.replicatorops.data

/** Words for a filament swap, shared by Status, the notification and the widget. */
object SwapText {
    /** Box slot (0-based) that feeds a tool, from QIDI's tool map. */
    fun slotOf(tool: Int, box: BoxState?): Int = box?.toolMap?.get(tool) ?: tool

    /** "Slot 3 PLA Red". */
    fun slot(tool: Int, box: BoxState?): String {
        val i = slotOf(tool, box)
        val s = box?.slots?.getOrNull(i)
        return listOfNotNull("Slot ${i + 1}", s?.material, ColourNames.of(s?.color)).joinToString(" ")
    }

    /** "Swap 12 of 48", or "Loading filament" for the first load. */
    fun title(st: SwapStatus): String? {
        val c = st.current ?: return null
        return if (c.number > 0) "Changing filament · swap ${c.number} of ${st.total}" else "Loading filament"
    }

    /** "Slot 1 PLA White → Slot 3 PLA Red". */
    fun route(st: SwapStatus, box: BoxState?): String? {
        val c = st.current ?: return null
        val to = slot(c.toTool, box)
        return c.fromTool?.let { "${slot(it, box)} → $to" } ?: to
    }

    /** "Next swap at layer 45 · 36 to go", or "No more swaps". */
    fun upcoming(st: SwapStatus): String? {
        if (st.total == 0) return null
        val n = st.next ?: return "All ${st.total} swaps done"
        val done = st.total - st.left
        return "Swaps $done of ${st.total} done · next at layer ${n.layer}"
    }

    /** One line for small spaces: "Swap 12/48 · Cutting the filament · to Slot 3 PLA Red". */
    fun short(st: SwapStatus, box: BoxState?): String? {
        val c = st.current ?: return null
        val head = if (c.number > 0) "Swap ${c.number}/${st.total}" else "Loading filament"
        return listOfNotNull(head, st.step?.label, "to ${slot(c.toTool, box)}").joinToString(" · ")
    }
}
