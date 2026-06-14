package dev.makt

import dev.makt.runtime.BoolValue
import dev.makt.runtime.DecimalValue
import dev.makt.runtime.IntValue
import dev.makt.runtime.ListValue
import dev.makt.runtime.StringValue
import dev.makt.runtime.Value
import kotlin.math.floor

/**
 * The result of running a MAKT program: the *set* of unique materialized
 * values produced by the final expression.
 *
 * Values are exposed as plain Kotlin objects: [Long] for integers, [Double] for
 * decimals, [String], [Boolean], and [List] of the same for MAKT lists. Equality
 * is by content, so a result can be compared directly against [materializedSet].
 */
class MaterializedSet internal constructor(
    val values: Set<Any?>,
) : Iterable<Any?> {

    val size: Int get() = values.size

    fun isEmpty(): Boolean = values.isEmpty()

    operator fun contains(value: Any?): Boolean = normalizeValue(value) in values

    override fun iterator(): Iterator<Any?> = values.iterator()

    override fun equals(other: Any?): Boolean =
        this === other || (other is MaterializedSet && values == other.values)

    override fun hashCode(): Int = values.hashCode()

    override fun toString(): String =
        values.joinToString(prefix = "{", postfix = "}") { renderValue(it) }

    companion object {
        internal fun fromRuntime(values: List<Value>): MaterializedSet =
            MaterializedSet(values.map { normalizeValue(toKotlin(it)) }.toSet())

        private fun toKotlin(value: Value): Any = when (value) {
            is IntValue -> value.value
            is DecimalValue -> value.value
            is StringValue -> value.value
            is BoolValue -> value.value
            is ListValue -> value.elements.map { toKotlin(it) }
        }
    }
}

/**
 * Builds a [MaterializedSet] from literal Kotlin values, canonicalizing numbers
 * so expectations written with `Int` literals compare equal to evaluated
 * results (which use `Long` and `Double`).
 */
fun materializedSet(vararg values: Any?): MaterializedSet =
    MaterializedSet(values.map { normalizeValue(it) }.toSet())

/**
 * Canonicalizes a value for set comparison: lists recurse, and every number is
 * reduced to a [Long] when it is integral or a [Double] otherwise. The integral
 * test uses arithmetic rather than `is Int`/`is Double` checks, which are
 * unreliable on Kotlin/JS where all numbers share one runtime type.
 */
internal fun normalizeValue(value: Any?): Any? = when (value) {
    is List<*> -> value.map { normalizeValue(it) }
    is Number -> {
        val d = value.toDouble()
        if (!d.isNaN() && !d.isInfinite() && d == floor(d)) value.toLong() else d
    }
    else -> value
}

private fun renderValue(value: Any?): String = when (value) {
    is String -> "\"$value\""
    is List<*> -> value.joinToString(prefix = "[", postfix = "]") { renderValue(it) }
    else -> value.toString()
}
