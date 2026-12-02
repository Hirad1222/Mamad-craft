package com.mamadcraft.mobile.core.server

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory console log buffer per server, shared between local process
 * output, RCON responses and UI. Oldest lines are evoked past [maxLines].
 */
class ConsoleLogBuffer(private val maxLines: Int = 500) {

    private val lines = ArrayDeque<String>(maxLines)
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val linesFlow: StateFlow<List<String>> = _lines.asStateFlow()

    fun append(line: String) {
        synchronized(this) {
            if (lines.size >= maxLines) lines.removeFirst()
            lines.addLast(line)
            _lines.value = lines.toList()
        }
    }

    fun clear() {
        synchronized(this) {
            lines.clear()
            _lines.value = emptyList()
        }
    }
}
