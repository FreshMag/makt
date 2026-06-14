package dev.makt

import dev.makt.parser.MacroDecl
import dev.makt.parser.NodeIdGen
import dev.makt.parser.Parser
import dev.makt.parser.VarDecl
import dev.makt.runtime.Binding
import dev.makt.runtime.Evaluator

/**
 * Parses and evaluates a MAKT [source] program against an optional [context],
 * returning the unique set of materialized values produced by the program's
 * final expression.
 *
 * @throws LexException on invalid tokens
 * @throws ParseException on invalid syntax
 * @throws EvalException on a runtime error (undefined name, type mismatch, ...)
 */
fun makt(source: String, context: MaktContext = MaktContext.EMPTY): MaterializedSet {
    val ids = NodeIdGen()
    val program = Parser(source, ids).parseProgram()

    val globals = LinkedHashMap<String, Binding>()
    val macros = LinkedHashMap<String, MacroDecl>()

    // Context first, so script declarations may override context entries.
    context.lower(ids, globals, macros)

    for (stmt in program.statements) {
        when (stmt) {
            is VarDecl -> globals[stmt.name] = Binding(stmt.expr, Evaluator.GLOBAL_FRAME)
            is MacroDecl -> macros[stmt.name] = stmt
        }
    }

    val result = program.result
        ?: throw EvalException("Program has no result expression")

    val materializations = Evaluator(globals, macros).evaluate(result)
    return MaterializedSet.fromRuntime(materializations.map { it.value })
}
