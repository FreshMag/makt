package dev.makt.runtime

/**
 * A fully concrete runtime value — the result of materializing one branch of a
 * permutation tree. Permutations themselves are *not* values: they are modelled
 * as the multiplicity of [Materialization]s an expression produces.
 */
sealed interface Value {
    /** Renders the value for string concatenation and `join`. */
    fun display(): String
}

data class IntValue(val value: Long) : Value {
    override fun display() = value.toString()
}

data class DecimalValue(val value: Double) : Value {
    override fun display(): String {
        // Render whole doubles without a trailing ".0" for predictable string output.
        return if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
    }
}

data class StringValue(val value: String) : Value {
    override fun display() = value
}

data class BoolValue(val value: Boolean) : Value {
    override fun display() = value.toString()
}

data class ListValue(val elements: List<Value>) : Value {
    override fun display() = elements.joinToString(prefix = "[", postfix = "]") { it.display() }
}
