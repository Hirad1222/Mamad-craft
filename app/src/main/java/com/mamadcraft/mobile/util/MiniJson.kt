package com.mamadcraft.mobile.util

/**
 * Tiny, dependency-free JSON parser covering the subset needed by the app:
 * status responses, fabric.mod.json, and similar documents.
 *
 * Supported: objects, arrays, strings (full escape set), integers, decimals,
 * booleans, null. Numbers without a fraction/exponent become [Long], others
 * become [Double]. This avoids org.json so the logic is fully unit-testable
 * on the JVM.
 */
object MiniJson {

    class JsonParseException(message: String, val position: Int) : Exception(message)

    fun parse(text: String): Any? {
        val parser = Parser(text)
        parser.skipWhitespace()
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.eof()) throw parser.error("Unexpected trailing content")
        return value
    }

    fun asMap(node: Any?): Map<String, Any?>? = node as? Map<String, Any?>

    fun asList(node: Any?): List<Any?>? = node as? List<Any?>

    fun str(map: Map<String, Any?>?, key: String): String? = map?.get(key) as? String

    fun int(map: Map<String, Any?>?, key: String): Int? = when (val raw = map?.get(key)) {
        is Long -> raw.toInt()
        is Double -> raw.toInt()
        else -> null
    }

    private class Parser(private val src: String) {
        var pos = 0

        fun eof() = pos >= src.length

        fun error(message: String) = JsonParseException("$message (position $pos)", pos)

        fun skipWhitespace() {
            while (!eof() && src[pos].isWhitespace()) pos++
        }

        fun parseValue(): Any? {
            if (eof()) throw error("Unexpected end of input")
            return when (val c = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseKeyword("true", true)
                'f' -> parseKeyword("false", false)
                'n' -> parseKeyword("null", null)
                else -> {
                    if (c == '-' || c.isDigit()) parseNumber() else throw error("Unexpected character '$c'")
                }
            }
        }

        fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (!eof() && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (eof() || src[pos] != '"') throw error("Expected string key in object")
                val key = parseString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                map[key] = parseValue()
                skipWhitespace()
                if (eof()) throw error("Unterminated object")
                when (src[pos++]) {
                    ',' -> continue
                    '}' -> return map
                    else -> throw error("Expected ',' or '}' in object")
                }
            }
        }

        fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (!eof() && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                skipWhitespace()
                list.add(parseValue())
                skipWhitespace()
                if (eof()) throw error("Unterminated array")
                when (src[pos++]) {
                    ',' -> continue
                    ']' -> return list
                    else -> throw error("Expected ',' or ']' in array")
                }
            }
        }

        fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                if (eof()) throw error("Unterminated string")
                val c = src[pos++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> sb.append(readEscape())
                    c.code < 0x20 -> throw error("Control character in string")
                    else -> sb.append(c)
                }
            }
        }

        fun readEscape(): Char {
            if (eof()) throw error("Unterminated escape sequence")
            return when (val e = src[pos++]) {
                '"' -> '"'
                '\\' -> '\\'
                '/' -> '/'
                'b' -> '\b'
                'f' -> '\u000C'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'u' -> {
                    if (pos + 4 > src.length) throw error("Incomplete unicode escape")
                    val hex = src.substring(pos, pos + 4)
                    val code = hex.toIntOrNull(16) ?: throw error("Invalid unicode escape \\u$hex")
                    pos += 4
                    code.toChar()
                }
                else -> throw error("Unknown escape '\\$e'")
            }
        }

        fun parseNumber(): Any {
            val start = pos
            if (!eof() && src[pos] == '-') pos++
            while (!eof() && (src[pos].isDigit() || src[pos] == '.' || src[pos] == 'e' || src[pos] == 'E' ||
                    src[pos] == '+' || src[pos] == '-')
            ) {
                pos++
            }
            if (pos == start) throw error("Invalid number")
            val text = src.substring(start, pos)
            return if (text.contains('.') || text.contains('e') || text.contains('E')) {
                text.toDoubleOrNull() ?: throw error("Invalid number '$text'")
            } else {
                text.toLongOrNull() ?: throw error("Invalid number '$text'")
            }
        }

        fun parseKeyword(word: String, value: Any?): Any? {
            if (pos + word.length > src.length) throw error("Invalid literal")
            if (src.substring(pos, pos + word.length) != word) throw error("Invalid literal at $pos")
            pos += word.length
            return value
        }

        fun expect(expected: Char) {
            if (eof() || src[pos] != expected) throw error("Expected '$expected'")
            pos++
        }
    }
}
