package org.futo.inputmethod.latin.uix

/*
 * Inline calculator: after typing e.g. "199+123=", the suggestion bar offers the result.
 * Ported from Expressive Keyboard (MIT), EK:Plugins.kt (Calc) and EK:KeyboardService.kt
 * (editorCalculation).
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.theme.Typography
import kotlin.math.abs

val InlineCalculatorSetting = SettingsKey(booleanPreferencesKey("inline_calculator"), false)

/** Evaluates + − × ÷ ^ %, parentheses, and a comma or point as the decimal separator. */
object InlineCalculator {
    /** How much text before the cursor is looked at. */
    const val LOOKBACK = 161

    private val expression =
        Regex("""(?<![\p{L}\p{N}.,])([0-9.,+−×÷*/^%()\-][0-9.,+−×÷*/^%() \t\-]*)=$""")

    /** The result to offer for the text before the cursor, or null if it doesn't end in a sum. */
    fun resultAfterEquals(before: CharSequence): String? {
        if (before.length !in 1..LOOKBACK || before.last() != '=') return null
        val match = expression.find(before) ?: return null
        // The sum may start further back than what was read
        if (match.range.first == 0 && before.length >= LOOKBACK) return null
        val sum = match.groupValues[1].trim()
        if (sum.none { it in "+-−×÷*/^%" }) return null
        return eval(sum.replace("\t", ""))?.takeIf(Double::isFinite)?.let(::format)
    }

    fun eval(source: String): Double? {
        val s = source.replace(',', '.').replace('×', '*').replace('÷', '/').replace('−', '-')
            .replace(" ", "")
        if (s.isEmpty() || s.none { it.isDigit() }) return null
        return runCatching { Parser(s).parse() }.getOrNull()
    }

    private class Parser(private val s: String) {
        private var i = 0
        private fun peek() = if (i < s.length) s[i] else '\u0000'

        fun parse(): Double? = expr().takeIf { i == s.length && !it.isNaN() }

        private fun expr(): Double {
            var v = term()
            while (peek() == '+' || peek() == '-') {
                val op = s[i++]
                v = if (op == '+') v + term() else v - term()
            }
            return v
        }

        private fun term(): Double {
            var v = power()
            while (peek() == '*' || peek() == '/') {
                val op = s[i++]
                v = if (op == '*') v * power() else v / power()
            }
            return v
        }

        private fun power(): Double {
            var v = unary()
            while (peek() == '%') { i++; v /= 100.0 }
            if (peek() == '^') { i++; v = Math.pow(v, power()) }
            return v
        }

        private fun unary(): Double = when (peek()) {
            '-' -> { i++; -unary() }
            '+' -> { i++; unary() }
            '(' -> { i++; val v = expr(); require(peek() == ')'); i++; v }
            else -> number()
        }

        private fun number(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start)
            return s.substring(start, i).toDouble()
        }
    }

    private fun format(v: Double): String =
        if (v == Math.rint(v) && abs(v) < 1e15) {
            v.toLong().toString()
        } else {
            java.math.BigDecimal(v).round(java.math.MathContext(12)).stripTrailingZeros()
                .toPlainString()
        }
}

/** The offered result in the middle of the suggestion bar; tapping it inserts it. */
@Composable
fun RowScope.CalculatorOfferView(result: String, onPick: () -> Unit) {
    val scheme = LocalKeyboardScheme.current
    val description = stringResource(R.string.calculator_insert_result, result)

    Box(Modifier.weight(1.0f).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.primaryContainer)
                .clickable(onClick = onPick)
                .semantics { contentDescription = description }
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "= $result",
                color = scheme.onPrimaryContainer,
                style = Typography.Small.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    .withCustomFont(),
                maxLines = 1
            )
        }
    }
}
