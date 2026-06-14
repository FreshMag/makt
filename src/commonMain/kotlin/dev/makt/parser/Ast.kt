package dev.makt.parser

/**
 * Generates unique, stable identifiers for AST nodes.
 *
 * Node identity is the basis for *bonded materialization*: every permutation
 * producing node carries an id, and two references that resolve to the same
 * node share a bond. A single [NodeIdGen] is shared between the parser and the
 * Kotlin API so that synthesized nodes never collide with parsed ones.
 */
class NodeIdGen {
    private var next = 0
    fun next(): Int = next++
}

/** Root of the AST hierarchy. Every node has a unique [id]. */
sealed interface Node {
    val id: Int
}

/** A top-level declaration (`var` or `def`). */
sealed interface Stmt : Node

/** An expression that materializes to one or more values. */
sealed interface Expr : Node

/**
 * A complete MAKT program: zero or more declarations followed by the optional
 * trailing [result] expression whose materialization is the program's output.
 */
class Program(
    val statements: List<Stmt>,
    val result: Expr?,
)

/** `var name = expr` */
class VarDecl(
    override val id: Int,
    val name: String,
    val expr: Expr,
) : Stmt

/** `def name(params): body` optionally prefixed with `extend`. */
class MacroDecl(
    override val id: Int,
    val name: String,
    val params: List<String>,
    val body: Expr,
    val extension: Boolean,
) : Stmt

class IntLiteral(override val id: Int, val value: Long) : Expr

class DecimalLiteral(override val id: Int, val value: Double) : Expr

class StringLiteral(override val id: Int, val value: String) : Expr

/** Boolean literal. The grammar has no boolean syntax; this is produced only by
 *  the Kotlin API when a boolean context value is supplied. */
class BoolLiteral(override val id: Int, val value: Boolean) : Expr

class Identifier(override val id: Int, val name: String) : Expr

/** `[a, b, c]` — a single list value. */
class ListLiteral(override val id: Int, val elements: List<Expr>) : Expr

/** `{a, b, c}` — alternative values (a permutation). */
class PermutationLiteral(override val id: Int, val elements: List<Expr>) : Expr

enum class BinaryOperator { ADD, SUB, MUL, DIV }

class BinaryOp(
    override val id: Int,
    val op: BinaryOperator,
    val left: Expr,
    val right: Expr,
) : Expr

enum class UnaryOperator {
    /** Unary `*` — converts a list into a permutation. */
    SPREAD,

    /** Unary `-` — arithmetic negation. */
    NEGATE,
}

class UnaryOp(
    override val id: Int,
    val op: UnaryOperator,
    val operand: Expr,
) : Expr

/** `expr[]` — collapses a permutation into a single list value. */
class ToListExpr(override val id: Int, val operand: Expr) : Expr

/** `name(args)` — a free function / macro call. */
class CallExpr(
    override val id: Int,
    val callee: String,
    val args: List<Expr>,
) : Expr

/** `receiver.name(args)` — method / extension call sugar for `name(receiver, args)`. */
class MethodCallExpr(
    override val id: Int,
    val receiver: Expr,
    val name: String,
    val args: List<Expr>,
) : Expr
