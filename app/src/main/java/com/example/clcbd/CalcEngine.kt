package com.example.clcbd

import kotlin.math.abs
import kotlin.math.round

object CalcEngine {

    private val banglaMap = mapOf(
        '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
        '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
    )

    private val englishMap = banglaMap.entries.associate { (k, v) -> v to k }

    fun toBanglaDigits(input: String): String =
        input.map { banglaMap[it] ?: it }.joinToString("")

    fun toEnglishDigits(input: String): String =
        input.map { englishMap[it] ?: it }.joinToString("")

    fun toggleSign(expression: String): String {
        val norm = normalize(expression)
        if (norm.isEmpty()) return "-"

        var i = norm.length - 1
        while (i >= 0 && (norm[i].isDigit() || norm[i] == '.' || norm[i] == '%')) {
            i--
        }
        val tailStart = i + 1
        if (tailStart >= norm.length) {
            return if (norm.endsWith("-")) norm.dropLast(1) else "$norm-"
        }

        val prefix = norm.substring(0, tailStart)
        val tail = norm.substring(tailStart)

        return if (prefix.endsWith("-") && (prefix.length == 1 || prefix[prefix.length - 2] in "+-*/(")) {
            prefix.dropLast(1) + tail
        } else {
            "$prefix-$tail"
        }
    }

    fun evaluateLive(expression: String): String? {
        val norm = normalize(expression)
        if (norm.isEmpty()) return null
        if (norm.last() in "+-*/(") return null

        return try {
            val openCount = norm.count { it == '(' }
            val closeCount = norm.count { it == ')' }
            if (closeCount > openCount) return null
            val balanced = norm + ")".repeat(openCount - closeCount)
            val resolvedPercent = resolvePercentages(balanced) ?: return null
            val value = Parser(resolvedPercent).parse() ?: return null
            if (value.isNaN() || value.isInfinite()) null else formatNumber(value)
        } catch (_: Exception) {
            null
        }
    }

    private fun normalize(input: String): String =
        toEnglishDigits(input)
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace(" ", "")

    private fun resolvePercentages(expr: String): String? {
        val regex = Regex("""(-?\d+(?:\.\d+)?)%""")
        var current = expr
        var guard = 0
        while (regex.containsMatchIn(current) && guard < 30) {
            guard++
            current = regex.replace(current) { match ->
                val pct = match.groupValues[1].toDoubleOrNull() ?: return@replace match.value
                val startIdx = match.range.first
                val prevOpIdx = if (startIdx > 0) startIdx - 1 else -1

                val value = if (prevOpIdx > 0 && (current[prevOpIdx] == '+' || current[prevOpIdx] == '-')) {
                    val leftPart = current.substring(0, prevOpIdx)
                    val base = try {
                        Parser(balanceParens(leftPart)).parse() ?: 0.0
                    } catch (_: Exception) {
                        0.0
                    }
                    abs(base) * (pct / 100.0)
                } else {
                    pct / 100.0
                }
                formatNumber(value)
            }
        }
        return if (current.contains('%')) null else current
    }

    private fun balanceParens(expr: String): String {
        val open = expr.count { it == '(' }
        val close = expr.count { it == ')' }
        return if (open > close) expr + ")".repeat(open - close) else expr
    }

    private class Parser(private val expr: String) {
        private var pos = 0
        private val n = expr.length

        fun parse(): Double? {
            val result = parseExpr() ?: return null
            skipWs()
            return if (pos == n) result else null
        }

        private fun skipWs() {
            while (pos < n && expr[pos].isWhitespace()) pos++
        }

        private fun parseExpr(): Double? {
            var left = parseTerm() ?: return null
            while (true) {
                skipWs()
                if (pos >= n) break
                val op = expr[pos]
                if (op == '+' || op == '-') {
                    pos++
                    val right = parseTerm() ?: return null
                    left = if (op == '+') left + right else left - right
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): Double? {
            var left = parseFactor() ?: return null
            while (true) {
                skipWs()
                if (pos >= n) break
                val op = expr[pos]
                if (op == '*' || op == '/') {
                    pos++
                    val right = parseFactor() ?: return null
                    if (op == '/') {
                        if (right == 0.0) return null
                        left /= right
                    } else {
                        left *= right
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parseFactor(): Double? {
            skipWs()
            if (pos >= n) return null
            if (expr[pos] == '+') {
                pos++
                return parseFactor()
            }
            if (expr[pos] == '-') {
                pos++
                val v = parseFactor() ?: return null
                return -v
            }
            if (expr[pos] == '(') {
                pos++
                val inside = parseExpr() ?: return null
                skipWs()
                if (pos < n && expr[pos] == ')') pos++
                return inside
            }
            val start = pos
            while (pos < n && (expr[pos].isDigit() || expr[pos] == '.')) pos++
            if (start == pos) return null
            return expr.substring(start, pos).toDoubleOrNull()
        }
    }

    private fun formatNumber(value: Double): String {
        val rounded = round(value * 1e9) / 1e9
        val longVal = rounded.toLong()
        return if (rounded == longVal.toDouble()) {
            longVal.toString()
        } else {
            rounded.toString().trimEnd('0').trimEnd('.')
        }
    }
}
