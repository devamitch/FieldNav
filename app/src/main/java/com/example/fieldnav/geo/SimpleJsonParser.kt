// Package declaration: keeps our lightweight GeoJSON text reader inside `geo`.
package com.example.fieldnav.geo

/**
 * Pure-Kotlin JSON parser used by [GeoJsonParser] so reading GeoJSON works identically
 * on real Android phones AND in fast JVM unit tests (without needing Android framework classes).
 *
 * Think of `sealed interface JsonValue` as the 6 building blocks allowed in any JSON file:
 * Object (`{}`), Array (`[]`), String (`""`), Number (`13.14`), Boolean (`true`/`false`), or Null.
 */
sealed interface JsonValue {
    data class Obj(val entries: Map<String, JsonValue>) : JsonValue
    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue
}

/** Recursive-descent JSON text reader: walks character-by-character from left to right. */
object SimpleJsonParser {
    /** Parses raw JSON text into a strongly typed [JsonValue] tree, throwing clearly if malformed. */
    fun parse(input: String): JsonValue {
        val reader = Reader(input)
        reader.skipWhitespace()
        val value = reader.readValue()
        reader.skipWhitespace()
        if (!reader.isAtEnd()) {
            throw IllegalArgumentException("Unexpected trailing characters at index ${reader.pos}")
        }
        return value
    }

    private class Reader(private val src: String) {
        var pos: Int = 0

        fun isAtEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (!isAtEnd() && src[pos].isWhitespace()) {
                pos++
            }
        }

        fun readValue(): JsonValue {
            skipWhitespace()
            if (isAtEnd()) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> JsonValue.Str(readString())
                't', 'f' -> readBoolean()
                'n' -> readNull()
                '-', in '0'..'9' -> readNumber()
                else -> throw IllegalArgumentException("Unexpected token '$ch' at index $pos")
            }
        }

        private fun readObject(): JsonValue.Obj {
            expect('{')
            val map = linkedMapOf<String, JsonValue>()
            skipWhitespace()
            if (peek('}')) {
                pos++
                return JsonValue.Obj(map)
            }
            while (true) {
                skipWhitespace()
                if (!peek('"')) throw IllegalArgumentException("Expected string key at index $pos")
                val key = readString()
                skipWhitespace()
                expect(':')
                val value = readValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek('}') -> {
                        pos++
                        return JsonValue.Obj(map)
                    }
                    peek(',') -> pos++
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun readArray(): JsonValue.Arr {
            expect('[')
            val list = mutableListOf<JsonValue>()
            skipWhitespace()
            if (peek(']')) {
                pos++
                return JsonValue.Arr(list)
            }
            while (true) {
                list.add(readValue())
                skipWhitespace()
                when {
                    peek(']') -> {
                        pos++
                        return JsonValue.Arr(list)
                    }
                    peek(',') -> pos++
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (!isAtEnd()) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (isAtEnd()) throw IllegalArgumentException("Unterminated escape at $pos")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun readNumber(): JsonValue.Num {
            val start = pos
            if (peek('-')) pos++
            while (!isAtEnd() && src[pos].isDigit()) pos++
            if (peek('.')) {
                pos++
                if (isAtEnd() || !src[pos].isDigit()) {
                    throw IllegalArgumentException("Invalid decimal number at index $pos")
                }
                while (!isAtEnd() && src[pos].isDigit()) pos++
            }
            if (peek('e') || peek('E')) {
                pos++
                if (peek('+') || peek('-')) pos++
                if (isAtEnd() || !src[pos].isDigit()) {
                    throw IllegalArgumentException("Invalid exponent at index $pos")
                }
                while (!isAtEnd() && src[pos].isDigit()) pos++
            }
            val raw = src.substring(start, pos)
            val parsed = raw.toDoubleOrNull()
                ?: throw IllegalArgumentException("Malformed number '$raw'")
            return JsonValue.Num(parsed)
        }

        private fun readBoolean(): JsonValue.Bool {
            return if (src.startsWith("true", pos)) {
                pos += 4
                JsonValue.Bool(true)
            } else if (src.startsWith("false", pos)) {
                pos += 5
                JsonValue.Bool(false)
            } else {
                throw IllegalArgumentException("Invalid boolean at index $pos")
            }
        }

        private fun readNull(): JsonValue.Null {
            if (src.startsWith("null", pos)) {
                pos += 4
                return JsonValue.Null
            }
            throw IllegalArgumentException("Invalid null literal at index $pos")
        }

        private fun peek(expected: Char): Boolean = !isAtEnd() && src[pos] == expected

        private fun expect(expected: Char) {
            if (isAtEnd() || src[pos] != expected) {
                throw IllegalArgumentException("Expected '$expected' at index $pos")
            }
            pos++
        }
    }
}
