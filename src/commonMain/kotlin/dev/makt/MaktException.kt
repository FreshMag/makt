package dev.makt

/** Base type for all errors raised by the MAKT engine. */
sealed class MaktException(message: String) : RuntimeException(message)

/** Raised while tokenizing source text. */
class LexException(message: String, val line: Int, val column: Int) :
    MaktException("Lex error at $line:$column: $message")

/** Raised while parsing tokens into an AST. */
class ParseException(message: String, val line: Int, val column: Int) :
    MaktException("Parse error at $line:$column: $message")

/** Raised while evaluating a MAKT program. */
class EvalException(message: String) : MaktException("Evaluation error: $message")
