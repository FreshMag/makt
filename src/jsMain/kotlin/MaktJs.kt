@file:OptIn(ExperimentalJsExport::class)

// No package declaration: keeps the @JsExport surface at the bundle root, so
// JavaScript callers use `makt.evaluate(...)` rather than a nested path.

import dev.makt.MaktException
import dev.makt.makt

/**
 * The outcome of evaluating a MAKT program, shaped for JavaScript callers.
 *
 * @property ok `true` when evaluation succeeded
 * @property values the unique materialized values, each rendered to a display string
 * @property error the error message when [ok] is `false`, otherwise `null`
 */
@JsExport
class MaktEvalResult internal constructor(
    val ok: Boolean,
    val values: Array<String>,
    val error: String?,
)

/**
 * Evaluates a MAKT [source] program and returns its unique values, or a captured
 * error. Exposed to JavaScript as `makt.evaluate(source)`.
 */
@JsExport
fun evaluate(source: String): MaktEvalResult = try {
    val result = makt(source)
    MaktEvalResult(true, result.values.map { render(it) }.toTypedArray(), null)
} catch (e: MaktException) {
    MaktEvalResult(false, emptyArray(), e.message ?: "Unknown MAKT error")
} catch (e: Throwable) {
    MaktEvalResult(false, emptyArray(), e.message ?: e.toString())
}

private fun render(value: Any?): String = when (value) {
    is String -> "\"" + value + "\""
    is List<*> -> value.joinToString(separator = ", ", prefix = "[", postfix = "]") { render(it) }
    else -> value.toString()
}
