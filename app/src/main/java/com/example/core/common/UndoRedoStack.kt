package com.example.core.common

/**
 * Bounded generic undo/redo stack for immutable editor documents.
 */
class UndoRedoStack<T>(private val maxHistory: Int = 40) {
    private val undoDeque = ArrayDeque<T>()
    private val redoDeque = ArrayDeque<T>()

    val canUndo: Boolean get() = undoDeque.isNotEmpty()
    val canRedo: Boolean get() = redoDeque.isNotEmpty()
    val undoCount: Int get() = undoDeque.size
    val redoCount: Int get() = redoDeque.size

    fun pushUndoState(snapshot: T) {
        if (undoDeque.lastOrNull() == snapshot) return
        undoDeque.addLast(snapshot)
        while (undoDeque.size > maxHistory) {
            undoDeque.removeFirst()
        }
        redoDeque.clear()
    }

    fun undo(current: T): T? {
        if (undoDeque.isEmpty()) return null
        val previous = undoDeque.removeLast()
        redoDeque.addLast(current)
        return previous
    }

    fun redo(current: T): T? {
        if (redoDeque.isEmpty()) return null
        val next = redoDeque.removeLast()
        undoDeque.addLast(current)
        return next
    }

    fun clear() {
        undoDeque.clear()
        redoDeque.clear()
    }
}
