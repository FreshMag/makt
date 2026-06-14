package dev.makt.runtime

import dev.makt.EvalException
import dev.makt.parser.BinaryOp
import dev.makt.parser.BinaryOperator
import dev.makt.parser.BoolLiteral
import dev.makt.parser.CallExpr
import dev.makt.parser.DecimalLiteral
import dev.makt.parser.Expr
import dev.makt.parser.Identifier
import dev.makt.parser.IntLiteral
import dev.makt.parser.ListLiteral
import dev.makt.parser.MacroDecl
import dev.makt.parser.MethodCallExpr
import dev.makt.parser.PermutationLiteral
import dev.makt.parser.StringLiteral
import dev.makt.parser.ToListExpr
import dev.makt.parser.UnaryOp
import dev.makt.parser.UnaryOperator

/** A top-level binding: the [expr] to evaluate and the [frame] it belongs to. */
class Binding(val expr: Expr, val frame: Int)

/**
 * Evaluates a MAKT AST into a list of [Materialization]s.
 *
 * The evaluator is *non-deterministic with shared choices*: an expression
 * expands into every branch of its permutation tree, and each branch records the
 * [BondKey]s it fixed. Combining sub-expressions takes the cartesian product but
 * keeps only branches that agree on shared bonds — this is what makes `x + x`
 * collapse to `{2, 4, 6}` instead of the full 9-way product.
 *
 * @property globals top-level variable bindings (context + source `var`s)
 * @property macros macro definitions by name (context + source `def`s)
 * @property maxDepth guards against unbounded macro recursion
 */
class Evaluator(
    private val globals: Map<String, Binding>,
    private val macros: Map<String, MacroDecl>,
    private val maxDepth: Int = 1000,
) {
    /** Lexical scope: parameter [locals] (already concrete) and the bond [frame]. */
    private class Scope(val locals: Map<String, Value>, val frame: Int)

    private var frameCounter = GLOBAL_FRAME
    private var depth = 0

    /** Materializes the program's result expression. */
    fun evaluate(expr: Expr): List<Materialization> = eval(expr, Scope(emptyMap(), GLOBAL_FRAME))

    private fun eval(expr: Expr, scope: Scope): List<Materialization> = when (expr) {
        is IntLiteral -> single(IntValue(expr.value))
        is DecimalLiteral -> single(DecimalValue(expr.value))
        is StringLiteral -> single(StringValue(expr.value))
        is BoolLiteral -> single(BoolValue(expr.value))
        is Identifier -> evalIdentifier(expr, scope)
        is ListLiteral -> evalList(expr, scope)
        is PermutationLiteral -> evalPermutation(expr, scope)
        is BinaryOp -> evalBinary(expr, scope)
        is UnaryOp -> evalUnary(expr, scope)
        is ToListExpr -> evalToList(expr, scope)
        is CallExpr -> evalCall(expr, scope)
        is MethodCallExpr -> evalMethodCall(expr, scope)
    }

    private fun single(value: Value) = listOf(Materialization(value, emptyMap()))

    private fun evalIdentifier(expr: Identifier, scope: Scope): List<Materialization> {
        scope.locals[expr.name]?.let { return single(it) }
        val binding = globals[expr.name]
            ?: throw EvalException("Undefined variable '${expr.name}'")
        // Globals are evaluated in their own (defining) frame, with no caller
        // locals visible — this keeps a global bonded everywhere it is referenced.
        return eval(binding.expr, Scope(emptyMap(), binding.frame))
    }

    private fun evalList(expr: ListLiteral, scope: Scope): List<Materialization> {
        var acc: List<Materialization> = listOf(Materialization(ListValue(emptyList()), emptyMap()))
        for (element in expr.elements) {
            val elementMats = eval(element, scope)
            val next = ArrayList<Materialization>(acc.size * elementMats.size)
            for (a in acc) {
                val prefix = (a.value as ListValue).elements
                for (e in elementMats) {
                    if (a.compatibleWith(e)) {
                        next += Materialization(ListValue(prefix + e.value), a.mergeChoices(e))
                    }
                }
            }
            acc = next
        }
        return acc
    }

    private fun evalPermutation(expr: PermutationLiteral, scope: Scope): List<Materialization> {
        val key = BondKey(expr.id, scope.frame)
        val result = ArrayList<Materialization>()
        expr.elements.forEachIndexed { branch, element ->
            for (m in eval(element, scope)) {
                result += Materialization(m.value, m.choices + (key to branch))
            }
        }
        return result
    }

    private fun evalBinary(expr: BinaryOp, scope: Scope): List<Materialization> {
        val left = eval(expr.left, scope)
        val right = eval(expr.right, scope)
        return combineMaterializations(left, right) { l, r -> applyBinary(expr.op, l, r) }
    }

    private fun evalUnary(expr: UnaryOp, scope: Scope): List<Materialization> = when (expr.op) {
        UnaryOperator.NEGATE -> eval(expr.operand, scope).map {
            Materialization(negate(it.value), it.choices)
        }
        UnaryOperator.SPREAD -> {
            val key = BondKey(expr.id, scope.frame)
            eval(expr.operand, scope).flatMap { m ->
                val list = (m.value as? ListValue)
                    ?: throw EvalException("Unary '*' expects a list, got ${m.value.typeName()}")
                list.elements.mapIndexed { branch, element ->
                    Materialization(element, m.choices + (key to branch))
                }
            }
        }
    }

    private fun evalToList(expr: ToListExpr, scope: Scope): List<Materialization> {
        // Collapse all alternatives of the operand into one list value, discarding
        // their internal bonds (the permutation has been fully consumed).
        val collected = eval(expr.operand, scope).map { it.value }.distinct()
        return listOf(Materialization(ListValue(collected), emptyMap()))
    }

    // ----- calls -------------------------------------------------------------

    private fun evalCall(expr: CallExpr, scope: Scope): List<Materialization> {
        macros[expr.callee]?.let { return callMacro(it, expr.args, scope) }
        if (Builtins.isBuiltin(expr.callee)) {
            if (expr.args.isEmpty()) {
                throw EvalException("Built-in '${expr.callee}' requires a receiver argument")
            }
            return callBuiltin(expr.callee, expr.args.first(), expr.args.drop(1), scope, expr.id)
        }
        throw EvalException("Unknown function or macro '${expr.callee}'")
    }

    private fun evalMethodCall(expr: MethodCallExpr, scope: Scope): List<Materialization> {
        macros[expr.name]?.let { return callMacro(it, listOf(expr.receiver) + expr.args, scope) }
        if (Builtins.isBuiltin(expr.name)) {
            return callBuiltin(expr.name, expr.receiver, expr.args, scope, expr.id)
        }
        throw EvalException("Unknown method or macro '${expr.name}'")
    }

    private fun callMacro(macro: MacroDecl, argExprs: List<Expr>, scope: Scope): List<Materialization> {
        if (argExprs.size != macro.params.size) {
            throw EvalException(
                "Macro '${macro.name}' expects ${macro.params.size} argument(s) but got ${argExprs.size}",
            )
        }
        if (++depth > maxDepth) {
            depth--
            throw EvalException("Maximum macro recursion depth ($maxDepth) exceeded near '${macro.name}'")
        }
        try {
            val argMats = argExprs.map { eval(it, scope) }
            val combos = cartesian(argMats)
            val frame = ++frameCounter
            val result = ArrayList<Materialization>()
            for ((values, argChoices) in combos) {
                val locals = HashMap<String, Value>(macro.params.size)
                macro.params.forEachIndexed { i, p -> locals[p] = values[i] }
                val bodyScope = Scope(locals, frame)
                for (bodyMat in eval(macro.body, bodyScope)) {
                    if (argChoices.isCompatibleWith(bodyMat.choices)) {
                        result += Materialization(bodyMat.value, argChoices.mergedWith(bodyMat.choices))
                    }
                }
            }
            return result
        } finally {
            depth--
        }
    }

    private fun callBuiltin(
        name: String,
        receiverExpr: Expr,
        argExprs: List<Expr>,
        scope: Scope,
        nodeId: Int,
    ): List<Materialization> {
        val receiver = eval(receiverExpr, scope)
        return when (name) {
            "chars" -> {
                requireArity(name, argExprs, 0)
                receiver.map { Materialization(Builtins.chars(it.value), it.choices) }
            }
            "size" -> {
                requireArity(name, argExprs, 0)
                receiver.map { Materialization(Builtins.size(it.value), it.choices) }
            }
            "reverse" -> {
                requireArity(name, argExprs, 0)
                receiver.map { Materialization(Builtins.reverse(it.value), it.choices) }
            }
            "join" -> {
                requireArity(name, argExprs, 1)
                val separators = eval(argExprs[0], scope)
                combineMaterializations(receiver, separators) { list, sep -> Builtins.join(list, sep) }
            }
            "permutations" -> {
                requireArity(name, argExprs, 0)
                val key = BondKey(nodeId, scope.frame)
                receiver.flatMap { m ->
                    val list = (m.value as? ListValue)
                        ?: throw EvalException("permutations() expects a list, got ${m.value.typeName()}")
                    Builtins.permutationsOf(list.elements).mapIndexed { branch, ordering ->
                        Materialization(ListValue(ordering), m.choices + (key to branch))
                    }
                }
            }
            else -> throw EvalException("Unknown built-in '$name'")
        }
    }

    private fun requireArity(name: String, args: List<Expr>, expected: Int) {
        if (args.size != expected) {
            throw EvalException("Built-in '$name' expects $expected extra argument(s) but got ${args.size}")
        }
    }

    /** Bonded cartesian product over the materializations of several arguments. */
    private fun cartesian(lists: List<List<Materialization>>): List<Pair<List<Value>, Map<BondKey, Int>>> {
        var acc = listOf(Pair(emptyList<Value>(), emptyMap<BondKey, Int>()))
        for (mats in lists) {
            val next = ArrayList<Pair<List<Value>, Map<BondKey, Int>>>()
            for ((values, choices) in acc) {
                for (m in mats) {
                    if (choices.isCompatibleWith(m.choices)) {
                        next += Pair(values + m.value, choices.mergedWith(m.choices))
                    }
                }
            }
            acc = next
        }
        return acc
    }

    // ----- value operations --------------------------------------------------

    private fun applyBinary(op: BinaryOperator, left: Value, right: Value): Value = when (op) {
        BinaryOperator.ADD -> add(left, right)
        BinaryOperator.SUB -> arithmetic(op, left, right)
        BinaryOperator.MUL -> arithmetic(op, left, right)
        BinaryOperator.DIV -> arithmetic(op, left, right)
    }

    private fun add(left: Value, right: Value): Value = when {
        left is ListValue || right is ListValue -> listAdd(left, right)
        left is StringValue || right is StringValue -> StringValue(left.display() + right.display())
        else -> arithmetic(BinaryOperator.ADD, left, right)
    }

    private fun listAdd(left: Value, right: Value): Value = when {
        left is ListValue && right is ListValue -> ListValue(left.elements + right.elements)
        left is ListValue -> ListValue(left.elements + right)
        else -> ListValue(listOf(left) + (right as ListValue).elements)
    }

    private fun arithmetic(op: BinaryOperator, left: Value, right: Value): Value {
        if (left is IntValue && right is IntValue) {
            val a = left.value
            val b = right.value
            return when (op) {
                BinaryOperator.ADD -> IntValue(a + b)
                BinaryOperator.SUB -> IntValue(a - b)
                BinaryOperator.MUL -> IntValue(a * b)
                BinaryOperator.DIV -> {
                    if (b == 0L) throw EvalException("Division by zero")
                    IntValue(a / b)
                }
            }
        }
        val a = toDouble(left) ?: throw typeError(op, left, right)
        val b = toDouble(right) ?: throw typeError(op, left, right)
        return DecimalValue(
            when (op) {
                BinaryOperator.ADD -> a + b
                BinaryOperator.SUB -> a - b
                BinaryOperator.MUL -> a * b
                BinaryOperator.DIV -> {
                    if (b == 0.0) throw EvalException("Division by zero")
                    a / b
                }
            },
        )
    }

    private fun negate(value: Value): Value = when (value) {
        is IntValue -> IntValue(-value.value)
        is DecimalValue -> DecimalValue(-value.value)
        else -> throw EvalException("Unary '-' expects a number, got ${value.typeName()}")
    }

    private fun toDouble(value: Value): Double? = when (value) {
        is IntValue -> value.value.toDouble()
        is DecimalValue -> value.value
        else -> null
    }

    private fun typeError(op: BinaryOperator, left: Value, right: Value) =
        EvalException("Cannot apply $op to ${left.typeName()} and ${right.typeName()}")

    companion object {
        const val GLOBAL_FRAME = 0
    }
}
