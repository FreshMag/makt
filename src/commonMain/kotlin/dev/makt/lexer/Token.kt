package dev.makt.lexer

/** The kind of a lexical [Token]. */
enum class TokenType {
    // Literals
    INT,
    DECIMAL,
    STRING,
    IDENTIFIER,

    // Keywords
    VAR,
    DEF,
    EXTEND,

    // Grouping
    LBRACE, // {
    RBRACE, // }
    LBRACKET, // [
    RBRACKET, // ]
    LPAREN, // (
    RPAREN, // )

    // Punctuation / operators
    COMMA, // ,
    COLON, // :
    DOT, // .
    ASSIGN, // =
    PLUS, // +
    MINUS, // -
    STAR, // *
    SLASH, // /

    NEWLINE, // statement separator

    EOF,
}

/**
 * A single lexical token produced by the [Lexer].
 *
 * @property type the [TokenType]
 * @property lexeme the raw text of the token (for literals this is the decoded value)
 * @property line 1-based line number of the first character
 * @property column 1-based column number of the first character
 */
data class Token(
    val type: TokenType,
    val lexeme: String,
    val line: Int,
    val column: Int,
)
