package com.example.clcbd

object CalcEngine {
    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBanglaDigits(input: String): String =
        input.map { ch -> if (ch in '0'..'9') bnDigits[ch - '0'] else ch }.joinToString("")

    fun toEnglishDigits(input: String): String =
        input.map { ch ->
            val idx = bnDigits.indexOf(ch)
            if (idx >= 0) ('0' + idx) else ch
        }.joinToString("")

    fun evaluateLive(expression: String): String? {
        val clean = toEnglishDigits(expression)
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .trim()

        if (clean.isEmpty() || clean.last() in "+-*/.") return null
        return try {
            val value = evalSimple(clean)
            if (!value.isFinite()) return null
            if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun evalSimple(expr: String): Double {
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) i++
                    tokens.add(expr.substring(start, i))
                }
                c in "+-*/()" -> {
                    tokens.add(c.toString())
                    i++
                }
                else -> throw IllegalArgumentException("Invalid char")
            }
        }
        val output = mutableListOf<String>()
        val ops = ArrayDeque<String>()
        fun prec(op: String) = when (op) { "+", "-" -> 1; "*", "/" -> 2; else -> 0 }

        for (t in tokens) {
            when {
                t.toDoubleOrNull() != null -> output.add(t)
                t == "(" -> ops.addLast(t)
                t == ")" -> {
                    while (ops.isNotEmpty() && ops.last() != "(") output.add(ops.removeLast())
                    if (ops.isNotEmpty()) ops.removeLast()
                }
                t in listOf("+", "-", "*", "/") -> {
                    while (ops.isNotEmpty() && ops.last() != "(" && prec(ops.last()) >= prec(t)) {
                        output.add(ops.removeLast())
                    }
                    ops.addLast(t)
                }
            }
        }
        while (ops.isNotEmpty()) output.add(ops.removeLast())

        val stack = ArrayDeque<Double>()
        for (t in output) {
            val num = t.toDoubleOrNull()
            if (num != null) stack.addLast(num)
            else {
                val b = stack.removeLast()
                val a = if (stack.isNotEmpty()) stack.removeLast() else 0.0
                val res = when (t) {
                    "+" -> a + b
                    "-" -> a - b
                    "*" -> a * b
                    "/" -> if (b == 0.0) Double.NaN else a / b
                    else -> 0.0
                }
                stack.addLast(res)
            }
        }
        return stack.last()
    }
}
