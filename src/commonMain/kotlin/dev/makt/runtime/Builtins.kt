package dev.makt.runtime

import dev.makt.EvalException

/**
 * Pure value transformations backing MAKT's built-in operations. These operate
 * on already-materialized [Value]s; the [Evaluator] is responsible for threading
 * bonds and distributing over permutations.
 */
internal object Builtins {

    val names = setOf("chars", "join", "permutations", "size", "reverse")

    fun isBuiltin(name: String) = name in names

    /** `"abc".chars()` -> `['a', 'b', 'c']` */
    fun chars(value: Value): Value {
        val s = (value as? StringValue) ?: throw EvalException("chars() expects a string, got ${value.typeName()}")
        return ListValue(s.value.map { StringValue(it.toString()) })
    }

    /** `[a, b].join(sep)` -> `"a<sep>b"` using each element's display form. */
    fun join(value: Value, separator: Value): Value {
        val list = (value as? ListValue) ?: throw EvalException("join() expects a list, got ${value.typeName()}")
        return StringValue(list.elements.joinToString(separator.display()) { it.display() })
    }

    /** Length of a list or string. */
    fun size(value: Value): Value = when (value) {
        is ListValue -> IntValue(value.elements.size.toLong())
        is StringValue -> IntValue(value.value.length.toLong())
        else -> throw EvalException("size() expects a list or string, got ${value.typeName()}")
    }

    /** Reverses a list or string. */
    fun reverse(value: Value): Value = when (value) {
        is ListValue -> ListValue(value.elements.reversed())
        is StringValue -> StringValue(value.value.reversed())
        else -> throw EvalException("reverse() expects a list or string, got ${value.typeName()}")
    }

    /** Every distinct ordering of [elements]; the basis of `list.permutations()`. */
    fun permutationsOf(elements: List<Value>): List<List<Value>> {
        if (elements.isEmpty()) return listOf(emptyList())
        val result = mutableListOf<List<Value>>()
        val used = BooleanArray(elements.size)
        val current = ArrayList<Value>(elements.size)
        fun recurse() {
            if (current.size == elements.size) {
                result += current.toList()
                return
            }
            for (i in elements.indices) {
                if (used[i]) continue
                used[i] = true
                current += elements[i]
                recurse()
                current.removeAt(current.size - 1)
                used[i] = false
            }
        }
        recurse()
        return result
    }
}

internal fun Value.typeName(): String = when (this) {
    is IntValue -> "int"
    is DecimalValue -> "decimal"
    is StringValue -> "string"
    is BoolValue -> "bool"
    is ListValue -> "list"
}
