package dev.makt.lexer

import dev.makt.LexException

/**
 * Converts MAKT source text into a list of [Token]s.
 *
 * Whitespace (including newlines) is insignificant and only separates tokens.
 * Line comments start with `#` and run to the end of the line.
 *
 * Strings may be delimited with single (`'`) or double (`"`) quotes and support
 * the escapes `\\`, `\'`, `\"`, `\n`, `\t` and `\r`.
 */
class Lexer(private val source: String) {
    private var pos = 0
    private var line = 1
    private var column = 1

    private val keywords = mapOf(
        "var" to TokenType.VAR,
        "def" to TokenType.DEF,
        "extend" to TokenType.EXTEND,
    )

    fun tokenize(): List<Token> {
        val tokens = mutableListOf<Token>()
        var depth = 0
        while (true) {
            val sawNewline = skipTrivia()
            // A newline between two tokens at bracket depth 0 is a candidate
            // statement separator; deeper newlines are pure whitespace.
            if (sawNewline && depth == 0 && tokens.isNotEmpty()) {
                tokens += Token(TokenType.NEWLINE, "\\n", line, column)
            }
            if (isAtEnd()) {
                tokens += Token(TokenType.EOF, "", line, column)
                break
            }
            val token = nextToken()
            when (token.type) {
                TokenType.LPAREN, TokenType.LBRACKET, TokenType.LBRACE -> depth++
                TokenType.RPAREN, TokenType.RBRACKET, TokenType.RBRACE -> if (depth > 0) depth--
                else -> {}
            }
            tokens += token
        }
        return dropContinuationNewlines(tokens)
    }

    /**
     * Removes NEWLINE tokens that are line continuations rather than statement
     * breaks: after an operator / opening token that still needs a right-hand
     * side, or before a `.` (method chain) or a binary-only operator (`+`, `/`).
     * `*` and `-` are left as breaks because they double as unary operators.
     */
    private fun dropContinuationNewlines(tokens: List<Token>): List<Token> {
        val result = ArrayList<Token>(tokens.size)
        for (i in tokens.indices) {
            val token = tokens[i]
            if (token.type == TokenType.NEWLINE) {
                val prev = result.lastOrNull()
                val next = tokens.getOrNull(i + 1)
                if (isContinuation(prev, next)) continue
            }
            result += token
        }
        return result
    }

    private fun isContinuation(prev: Token?, next: Token?): Boolean {
        if (prev == null) return true
        if (next == null || next.type == TokenType.EOF) return true
        if (prev.type in CONTINUE_AFTER) return true
        if (next.type in CONTINUE_BEFORE) return true
        return false
    }

    private fun nextToken(): Token {
        val startLine = line
        val startColumn = column
        val c = peek()
        return when {
            c.isDigit() -> number(startLine, startColumn)
            c == '\'' || c == '"' -> string(c, startLine, startColumn)
            c.isLetter() || c == '_' -> identifierOrKeyword(startLine, startColumn)
            else -> symbol(startLine, startColumn)
        }
    }

    private fun symbol(startLine: Int, startColumn: Int): Token {
        val c = advance()
        val type = when (c) {
            '{' -> TokenType.LBRACE
            '}' -> TokenType.RBRACE
            '[' -> TokenType.LBRACKET
            ']' -> TokenType.RBRACKET
            '(' -> TokenType.LPAREN
            ')' -> TokenType.RPAREN
            ',' -> TokenType.COMMA
            ':' -> TokenType.COLON
            '.' -> TokenType.DOT
            '=' -> TokenType.ASSIGN
            '+' -> TokenType.PLUS
            '-' -> TokenType.MINUS
            '*' -> TokenType.STAR
            '/' -> TokenType.SLASH
            else -> throw LexException("Unexpected character '$c'", startLine, startColumn)
        }
        return Token(type, c.toString(), startLine, startColumn)
    }

    private fun number(startLine: Int, startColumn: Int): Token {
        val sb = StringBuilder()
        while (!isAtEnd() && peek().isDigit()) sb.append(advance())
        var isDecimal = false
        // Only treat '.' as a decimal point when followed by a digit, so that
        // `expr.method()` still lexes the dot as a member access.
        if (!isAtEnd() && peek() == '.' && peekNext()?.isDigit() == true) {
            isDecimal = true
            sb.append(advance()) // consume '.'
            while (!isAtEnd() && peek().isDigit()) sb.append(advance())
        }
        return Token(
            if (isDecimal) TokenType.DECIMAL else TokenType.INT,
            sb.toString(),
            startLine,
            startColumn,
        )
    }

    private fun string(quote: Char, startLine: Int, startColumn: Int): Token {
        advance() // opening quote
        val sb = StringBuilder()
        while (true) {
            if (isAtEnd()) throw LexException("Unterminated string", startLine, startColumn)
            val c = advance()
            when {
                c == quote -> return Token(TokenType.STRING, sb.toString(), startLine, startColumn)
                c == '\\' -> {
                    if (isAtEnd()) throw LexException("Unterminated escape", line, column)
                    val esc = advance()
                    sb.append(
                        when (esc) {
                            'n' -> '\n'
                            't' -> '\t'
                            'r' -> '\r'
                            '\\' -> '\\'
                            '\'' -> '\''
                            '"' -> '"'
                            else -> throw LexException("Invalid escape '\\$esc'", line, column)
                        },
                    )
                }
                else -> sb.append(c)
            }
        }
    }

    private fun identifierOrKeyword(startLine: Int, startColumn: Int): Token {
        val sb = StringBuilder()
        while (!isAtEnd() && (peek().isLetterOrDigit() || peek() == '_')) sb.append(advance())
        val text = sb.toString()
        val type = keywords[text] ?: TokenType.IDENTIFIER
        return Token(type, text, startLine, startColumn)
    }

    /** Skips spaces, tabs, comments and newlines, reporting whether a newline was seen. */
    private fun skipTrivia(): Boolean {
        var sawNewline = false
        while (!isAtEnd()) {
            val c = peek()
            when {
                c == '\n' -> {
                    sawNewline = true
                    advance()
                }
                c == ' ' || c == '\t' || c == '\r' -> advance()
                c == '#' -> while (!isAtEnd() && peek() != '\n') advance()
                else -> return sawNewline
            }
        }
        return sawNewline
    }

    private companion object {
        /** A NEWLINE after one of these is a continuation (left side needs more). */
        val CONTINUE_AFTER = setOf(
            TokenType.PLUS,
            TokenType.MINUS,
            TokenType.STAR,
            TokenType.SLASH,
            TokenType.ASSIGN,
            TokenType.COLON,
            TokenType.COMMA,
            TokenType.DOT,
            TokenType.LPAREN,
            TokenType.LBRACKET,
            TokenType.LBRACE,
        )

        /** A NEWLINE before one of these is a continuation. `*`/`-` are excluded
         *  because they may begin a new statement as unary operators. */
        val CONTINUE_BEFORE = setOf(
            TokenType.PLUS,
            TokenType.SLASH,
            TokenType.DOT,
        )
    }

    private fun isAtEnd() = pos >= source.length

    private fun peek() = source[pos]

    private fun peekNext(): Char? = if (pos + 1 < source.length) source[pos + 1] else null

    private fun advance(): Char {
        val c = source[pos++]
        if (c == '\n') {
            line++
            column = 1
        } else {
            column++
        }
        return c
    }
}
