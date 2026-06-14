package dev.makt

import dev.makt.parser.BoolLiteral
import dev.makt.parser.DecimalLiteral
import dev.makt.parser.Expr
import dev.makt.parser.IntLiteral
import dev.makt.parser.ListLiteral
import dev.makt.parser.NodeIdGen
import dev.makt.parser.PermutationLiteral
import dev.makt.parser.StringLiteral

/**
 * A value supplied to a [MaktContext] from Kotlin. Mirrors the literal forms of
 * the language: primitives, [list]s and [permutation]s. These are lowered into
 * synthetic AST nodes so context values behave exactly like in-script literals,
 * bonds included.
 */
sealed class MaktValue {
    internal abstract fun toExpr(ids: NodeIdGen): Expr
}

/** A primitive value: [String], [Long]/[Int], [Double], or [Boolean]. */
class MaktPrimitive internal constructor(val value: Any) : MaktValue() {
    override fun toExpr(ids: NodeIdGen): Expr = when (value) {
        is String -> StringLiteral(ids.next(), value)
        is Long -> IntLiteral(ids.next(), value)
        is Int -> IntLiteral(ids.next(), value.toLong())
        is Double -> DecimalLiteral(ids.next(), value)
        is Float -> DecimalLiteral(ids.next(), value.toDouble())
        is Boolean -> BoolLiteral(ids.next(), value)
        else -> throw IllegalArgumentException("Unsupported MAKT primitive: ${value::class.simpleName}")
    }
}

/** A list value, e.g. `[1, 2, 3]`. */
class MaktList internal constructor(val items: List<MaktValue>) : MaktValue() {
    override fun toExpr(ids: NodeIdGen): Expr =
        ListLiteral(ids.next(), items.map { it.toExpr(ids) })
}

/** A permutation value, e.g. `{1, 2, 3}`. */
class MaktPermutation internal constructor(val items: List<MaktValue>) : MaktValue() {
    override fun toExpr(ids: NodeIdGen): Expr =
        PermutationLiteral(ids.next(), items.map { it.toExpr(ids) })
}

/** Wraps a raw Kotlin value as a [MaktValue]; already-wrapped values pass through. */
fun maktValueOf(value: Any?): MaktValue = when (value) {
    is MaktValue -> value
    is List<*> -> MaktList(value.map { maktValueOf(it) })
    is String, is Long, is Int, is Double, is Float, is Boolean -> MaktPrimitive(value!!)
    null -> throw IllegalArgumentException("MAKT values cannot be null")
    else -> throw IllegalArgumentException("Unsupported MAKT value: ${value::class.simpleName}")
}

/** Builds a [MaktPermutation] (`{ ... }`) from raw values. */
fun permutation(items: List<Any?>): MaktPermutation = MaktPermutation(items.map { maktValueOf(it) })

/** Builds a [MaktPermutation] (`{ ... }`) from raw values. */
fun permutation(vararg items: Any?): MaktPermutation = permutation(items.toList())

/** Builds a [MaktList] (`[ ... ]`) from raw values. */
fun list(items: List<Any?>): MaktList = MaktList(items.map { maktValueOf(it) })

/** Builds a [MaktList] (`[ ... ]`) from raw values. */
fun list(vararg items: Any?): MaktList = list(items.toList())
