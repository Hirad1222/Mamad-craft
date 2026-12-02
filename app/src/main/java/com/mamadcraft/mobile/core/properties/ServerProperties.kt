package com.mamadcraft.mobile.core.properties

/**
 * A parser/serializer for `server.properties`-style files that keeps comments
 * and ordering intact and applies the same escaping rules as vanilla Minecraft
 * (backslash, colon, equals are escaped inside values).
 */
class ServerProperties private constructor(private val lines: MutableList<Line>) {

    sealed interface Line
    data class Comment(val text: String) : Line
    data object Blank : Line
    data class Setting(val key: String, val value: String) : Line

    operator fun get(key: String): String? =
        lines.filterIsInstance<Setting>().firstOrNull { it.key == key }?.value

    fun asMap(): Map<String, String> =
        lines.filterIsInstance<Setting>().associate { it.key to it.value }

    /** Sets or appends a setting, preserving position when it already exists. */
    fun set(key: String, value: String) {
        val index = lines.indexOfFirst { it is Setting && it.key == key }
        if (index >= 0) {
            lines[index] = Setting(key, value)
        } else {
            lines.add(Setting(key, value))
        }
    }

    fun serialize(): String = lines.joinToString("\n") { line ->
        when (line) {
            is Comment -> "#${line.text}"
            is Blank -> ""
            is Setting -> "${line.key}=${escapeValue(line.value)}"
        }
    } + "\n"

    companion object {
        fun parse(text: String): ServerProperties {
            val parsed = text.lineSequence().map { raw ->
                val trimmed = raw.trim()
                when {
                    trimmed.isEmpty() -> Blank
                    trimmed.startsWith("#") -> Comment(trimmed.removePrefix("#"))
                    else -> {
                        val eq = trimmed.indexOf('=')
                        if (eq <= 0) {
                            Comment(trimmed.removePrefix("#"))
                        } else {
                            Setting(trimmed.substring(0, eq).trim(), unescapeValue(trimmed.substring(eq + 1)))
                        }
                    }
                }
            }.toMutableList()
            // Drop trailing blank lines so that parse -> serialize -> parse is
            // idempotent regardless of how many newlines ended the file.
            // Interior blank lines are preserved.
            while (parsed.isNotEmpty() && parsed.last() is Blank) {
                parsed.removeAt(parsed.lastIndex)
            }
            return ServerProperties(parsed)
        }

        fun empty(): ServerProperties = parse("")

        /** Escaping compatible with java.util.Properties as used by vanilla. */
        fun escapeValue(value: String): String = value
            .replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("=", "\\=")
            .replace("\n", "\\n")

        fun unescapeValue(value: String): String {
            if (!value.contains('\\')) return value
            val sb = StringBuilder(value.length)
            var i = 0
            while (i < value.length) {
                val c = value[i]
                if (c == '\\' && i + 1 < value.length) {
                    when (val next = value[i + 1]) {
                        '\\' -> sb.append('\\')
                        ':' -> sb.append(':')
                        '=' -> sb.append('=')
                        'n' -> sb.append('\n')
                        else -> sb.append(next)
                    }
                    i += 2
                } else {
                    sb.append(c)
                    i += 1
                }
            }
            return sb.toString()
        }
    }
}
