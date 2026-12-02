package com.studiostefan.mathslabstudio.life.edit

import com.studiostefan.mathslabstudio.life.model.LiveCells

/** Bounded undo log storing only cells that changed. */
class UndoHistory(private val maxActions: Int = 20, private val maxBytes: Int = 32 * 1024 * 1024) {
    data class UndoResult(val cells: LiveCells, val editedSinceInitial: Boolean)
    private data class Entry(val added: LongArray, val removed: LongArray, val editedBefore: Boolean) {
        val bytes get() = (added.size + removed.size) * Long.SIZE_BYTES + 32
    }
    private val entries = ArrayDeque<Entry>()
    private var bytes = 0
    val size get() = entries.size

    /** Returns false without changing the log when this action cannot fit. */
    fun record(before: LiveCells, after: LiveCells, editedBefore: Boolean): Boolean {
        val old = before.copyPackedCells(); val new = after.copyPackedCells()
        val oldSet = old.toHashSet(); val newSet = new.toHashSet()
        val added = new.filterNot(oldSet::contains).toLongArray()
        val removed = old.filterNot(newSet::contains).toLongArray()
        val entry = Entry(added, removed, editedBefore)
        if (entry.bytes > maxBytes) return false
        while (entries.isNotEmpty() && (entries.size >= maxActions || bytes + entry.bytes > maxBytes)) bytes -= entries.removeFirst().bytes
        entries.addLast(entry); bytes += entry.bytes
        return true
    }

    fun undo(current: LiveCells): UndoResult? {
        val entry = entries.removeLastOrNull() ?: return null
        bytes -= entry.bytes
        val values = current.copyPackedCells().toMutableSet()
        entry.added.forEach(values::remove)
        entry.removed.forEach(values::add)
        return UndoResult(LiveCells.fromPacked(values.toLongArray()), entry.editedBefore)
    }

    fun clear() { entries.clear(); bytes = 0 }
}
