package com.tantalum.onefinance.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

/** A message for the app snackbar, optionally undoable. Survives the screen or sheet that posted it. */
data class UndoMessage(val text: String, val actionLabel: String? = null, val undo: (suspend () -> Unit)? = null)

class UndoBus(private val appScope: CoroutineScope) {
    private val _messages = MutableSharedFlow<UndoMessage>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<UndoMessage> = _messages

    fun post(message: UndoMessage) { _messages.tryEmit(message) }

    fun runUndo(message: UndoMessage) {
        val undo = message.undo ?: return
        appScope.launch { runCatching { undo() }.onFailure { android.util.Log.e("UndoBus", "undo failed", it) } }
    }
}
