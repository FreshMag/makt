package dev.makt

import dev.makt.parser.MacroDecl
import dev.makt.parser.NodeIdGen
import dev.makt.parser.Parser
import dev.makt.runtime.Binding

/**
 * A reusable execution context holding variables and macros defined from Kotlin.
 *
 * Context entries are visible to a script exactly as if they had been declared
 * inside it; a script may also override them by re-declaring the same name.
 * Build one with [maktContext].
 */
class MaktContext internal constructor(
    internal val variables: List<ContextVariable>,
    internal val macros: List<ContextMacro>,
) {
    companion object {
        /** A context with no variables or macros. */
        val EMPTY = MaktContext(emptyList(), emptyList())
    }
}

internal class ContextVariable(val name: String, val value: MaktValue)

internal class ContextMacro(
    val name: String,
    val params: List<String>,
    val bodySource: String,
    val extension: Boolean,
)

/** DSL builder for [MaktContext]. */
class MaktContextBuilder internal constructor() {
    private val variables = mutableListOf<ContextVariable>()
    private val macros = mutableListOf<ContextMacro>()

    /** Declares a variable from a [MaktValue] (e.g. [permutation], [list]). */
    fun variable(name: String, value: MaktValue) {
        variables += ContextVariable(name, value)
    }

    /** Declares a variable from a raw Kotlin value (primitive or [List]). */
    fun variable(name: String, value: Any?) {
        variables += ContextVariable(name, maktValueOf(value))
    }

    /**
     * Declares a macro whose [body] is a MAKT expression in source form, e.g.
     * `macro("square", "x", body = "x * x")`.
     */
    fun macro(name: String, vararg params: String, extension: Boolean = false, body: String) {
        macros += ContextMacro(name, params.toList(), body, extension)
    }

    internal fun build(): MaktContext = MaktContext(variables.toList(), macros.toList())
}

/** Creates a [MaktContext] using the DSL. */
fun maktContext(block: MaktContextBuilder.() -> Unit): MaktContext =
    MaktContextBuilder().apply(block).build()

/** Lowers context entries into evaluator bindings using a shared [ids] generator. */
internal fun MaktContext.lower(
    ids: NodeIdGen,
    globals: MutableMap<String, Binding>,
    macros: MutableMap<String, MacroDecl>,
) {
    for (v in variables) {
        globals[v.name] = Binding(v.value.toExpr(ids), dev.makt.runtime.Evaluator.GLOBAL_FRAME)
    }
    for (m in this.macros) {
        val body = Parser(m.bodySource, ids).parseExpressionOnly()
        macros[m.name] = MacroDecl(ids.next(), m.name, m.params, body, m.extension)
    }
}
