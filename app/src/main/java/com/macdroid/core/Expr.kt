package com.macdroid.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * A small recursive-descent math parser used by Calculator and Search.
 * Supports + - * / ^ %, parentheses, unary minus, implicit multiplication (2π, 3(4)),
 * constants pi/π/e and functions sin cos tan asin acos atan sqrt √ ln log abs exp floor ceil round fact.
 */
object Expr {
    class ParseException(msg: String) : Exception(msg)

    fun evaluate(input: String, degrees: Boolean = false): Double {
        val p = Parser(normalize(input), degrees)
        val v = p.parseExpression()
        p.skipWs()
        if (!p.atEnd()) throw ParseException("Unexpected '${p.peek()}'")
        return v
    }

    /** Returns null if the text isn't a math expression worth showing (for Search). */
    fun tryEvaluate(input: String): Double? {
        val t = input.trim()
        if (t.length < 2) return null
        if (!t.any { it.isDigit() || it == 'π' }) return null
        if (!t.any { it in "+-*/^%×÷()√!" } && !t.contains("sqrt") && !t.contains("sin") && !t.contains("cos")) return null
        return try { evaluate(t).takeIf { !it.isNaN() } } catch (_: Exception) { null }
    }

    fun format(v: Double): String {
        if (v.isNaN()) return "Error"
        if (v.isInfinite()) return if (v > 0) "∞" else "-∞"
        if (v == floor(v) && abs(v) < 1e15) return v.roundToLong().toString()
        val a = abs(v)
        if (a >= 1e15 || a < 1e-9) return "%.8e".format(v).replace(Regex("0+e"), "e").replace(".e", "e")
        var s = "%.10f".format(v).trimEnd('0').trimEnd('.')
        if (s == "-0") s = "0"
        return s
    }

    private fun normalize(s: String) = s.replace('×', '*').replace('÷', '/').replace('−', '-').replace(",", "")

    private class Parser(val s: String, val degrees: Boolean) {
        var i = 0
        fun atEnd() = i >= s.length
        fun peek(): Char = s[i]
        fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }

        fun parseExpression(): Double {
            var v = parseTerm()
            while (true) {
                skipWs()
                if (atEnd()) return v
                when (peek()) {
                    '+' -> { i++; v += parseTerm() }
                    '-' -> { i++; v -= parseTerm() }
                    else -> return v
                }
            }
        }

        fun parseTerm(): Double {
            var v = parseUnary()
            while (true) {
                skipWs()
                if (atEnd()) return v
                val c = peek()
                when {
                    c == '*' -> { i++; v *= parseUnary() }
                    c == '/' -> { i++; val d = parseUnary(); v = if (d == 0.0) Double.NaN else v / d }
                    c == '%' -> {
                        // "50%" is a percentage; "7 % 3" is modulo.
                        i++
                        skipWs()
                        v = if (atEnd() || peek() in "+-*/)") v / 100.0 else v % parseUnary()
                    }
                    c == '(' || c.isLetter() || c == 'π' || c == '√' -> v *= parseUnary() // implicit multiplication
                    else -> return v
                }
            }
        }

        fun parseUnary(): Double {
            skipWs()
            if (!atEnd() && peek() == '-') { i++; return -parseUnary() }
            if (!atEnd() && peek() == '+') { i++; return parseUnary() }
            return parsePower()
        }

        fun parsePower(): Double {
            var base = parsePostfix()
            skipWs()
            if (!atEnd() && (peek() == '^' || s.startsWith("**", i))) {
                i += if (peek() == '^') 1 else 2
                val exp = parseUnary()
                base = base.pow(exp)
            }
            return base
        }

        fun parsePostfix(): Double {
            var v = parsePrimary()
            while (true) {
                skipWs()
                if (!atEnd() && peek() == '!') { i++; v = factorial(v) } else return v
            }
        }

        fun parsePrimary(): Double {
            skipWs()
            if (atEnd()) throw ParseException("Unexpected end")
            val c = peek()
            if (c == '(') {
                i++
                val v = parseExpression()
                skipWs()
                if (!atEnd() && peek() == ')') i++ // tolerate a missing closing paren
                return v
            }
            if (c.isDigit() || c == '.') {
                val start = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                if (i < s.length && (s[i] == 'e' || s[i] == 'E') && i + 1 < s.length &&
                    (s[i + 1].isDigit() || ((s[i + 1] == '-' || s[i + 1] == '+') && i + 2 < s.length && s[i + 2].isDigit()))) {
                    i += 2
                    while (i < s.length && s[i].isDigit()) i++
                }
                return s.substring(start, i).toDoubleOrNull() ?: throw ParseException("Bad number")
            }
            if (c == 'π') { i++; return Math.PI }
            if (c == '√') { i++; return kotlin.math.sqrt(parsePostfix()) }
            if (c.isLetter()) {
                val start = i
                while (i < s.length && s[i].isLetter()) i++
                val name = s.substring(start, i).lowercase()
                when (name) {
                    "pi" -> return Math.PI
                    "e" -> return Math.E
                }
                val arg = parsePostfixOrParen()
                val rad = if (degrees) Math.toRadians(arg) else arg
                return when (name) {
                    "sin" -> kotlin.math.sin(rad)
                    "cos" -> kotlin.math.cos(rad)
                    "tan" -> kotlin.math.tan(rad)
                    "asin" -> kotlin.math.asin(arg).let { if (degrees) Math.toDegrees(it) else it }
                    "acos" -> kotlin.math.acos(arg).let { if (degrees) Math.toDegrees(it) else it }
                    "atan" -> kotlin.math.atan(arg).let { if (degrees) Math.toDegrees(it) else it }
                    "sqrt" -> kotlin.math.sqrt(arg)
                    "ln" -> ln(arg)
                    "log" -> log10(arg)
                    "abs" -> abs(arg)
                    "exp" -> kotlin.math.exp(arg)
                    "floor" -> floor(arg)
                    "ceil" -> kotlin.math.ceil(arg)
                    "round" -> kotlin.math.round(arg)
                    "fact" -> factorial(arg)
                    else -> throw ParseException("Unknown function $name")
                }
            }
            throw ParseException("Unexpected '$c'")
        }

        private fun parsePostfixOrParen(): Double = parsePostfix()

        private fun factorial(v: Double): Double {
            if (v < 0 || v != floor(v)) return Double.NaN
            if (v > 170) return Double.POSITIVE_INFINITY
            var r = 1.0
            var k = 2
            while (k <= v) { r *= k; k++ }
            return r
        }
    }
}
