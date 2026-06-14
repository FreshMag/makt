package dev.makt.parser

import dev.makt.ParseException
import dev.makt.lexer.Lexer
import dev.makt.lexer.Token
import dev.makt.lexer.TokenType

/**
 * A recursive-descent / precedence-climbing parser that turns a token stream
 * into a [Program].
 *
 * Newlines are insignificant; declarations are recognized by their leading
 * keyword (`var`, `def`, `extend`) and the trailing bare expression becomes the
 * program [result][Program.result]. Operator precedence, from loosest to
 * tightest, is: additive (`+ -`), multiplicative (`* /`), unary (`* -`),
 * postfix (`.method()`, `[]`), primary.
 */
class Parser(
    private val tokens: List<Token>,
    private val ids: NodeIdGen = NodeIdGen(),
) {
    private var pos = 0

    constructor(source: String, ids: NodeIdGen = NodeIdGen()) :
        this(Lexer(source).tokenize(), ids)

    fun parseProgram(): Program {
        val statements = mutableListOf<Stmt>()
        var result: Expr? = null
        skipNewlines()
        while (!check(TokenType.EOF)) {
            when (peek().type) {
                TokenType.VAR -> statements += varDecl()
                TokenType.DEF, TokenType.EXTEND -> statements += macroDecl()
                else -> result = expression()
            }
            skipNewlines()
        }
        return Program(statements, result)
    }

    /** Parses a single MAKT expression (used by the Kotlin API for macro bodies). */
    fun parseExpressionOnly(): Expr {
        skipNewlines()
        val expr = expression()
        skipNewlines()
        expect(TokenType.EOF, "end of expression")
        return expr
    }

    private fun skipNewlines() {
        while (check(TokenType.NEWLINE)) advance()
    }

    // ----- declarations -----------------------------------------------------

    private fun varDecl(): VarDecl {
        expect(TokenType.VAR, "'var'")
        val name = expect(TokenType.IDENTIFIER, "variable name").lexeme
        expect(TokenType.ASSIGN, "'='")
        return VarDecl(ids.next(), name, expression())
    }

    private fun macroDecl(): MacroDecl {
        val extension = match(TokenType.EXTEND)
        expect(TokenType.DEF, "'def'")
        val name = expect(TokenType.IDENTIFIER, "macro name").lexeme
        expect(TokenType.LPAREN, "'('")
        val params = mutableListOf<String>()
        if (!check(TokenType.RPAREN)) {
            do {
                params += expect(TokenType.IDENTIFIER, "parameter name").lexeme
            } while (match(TokenType.COMMA))
        }
        expect(TokenType.RPAREN, "')'")
        expect(TokenType.COLON, "':'")
        return MacroDecl(ids.next(), name, params, expression(), extension)
    }

    // ----- expressions -------------------------------------------------------

    private fun expression(): Expr = additive()

    private fun additive(): Expr {
        var left = multiplicative()
        while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            val op = if (advance().type == TokenType.PLUS) BinaryOperator.ADD else BinaryOperator.SUB
            left = BinaryOp(ids.next(), op, left, multiplicative())
        }
        return left
    }

    private fun multiplicative(): Expr {
        var left = unary()
        while (check(TokenType.STAR) || check(TokenType.SLASH)) {
            val op = if (advance().type == TokenType.STAR) BinaryOperator.MUL else BinaryOperator.DIV
            left = BinaryOp(ids.next(), op, left, unary())
        }
        return left
    }

    private fun unary(): Expr {
        if (check(TokenType.STAR)) {
            advance()
            return UnaryOp(ids.next(), UnaryOperator.SPREAD, unary())
        }
        if (check(TokenType.MINUS)) {
            advance()
            return UnaryOp(ids.next(), UnaryOperator.NEGATE, unary())
        }
        return postfix()
    }

    private fun postfix(): Expr {
        var expr = primary()
        while (true) {
            when {
                check(TokenType.DOT) -> {
                    advance()
                    val name = expect(TokenType.IDENTIFIER, "method name").lexeme
                    expect(TokenType.LPAREN, "'('")
                    val args = argumentList()
                    expr = MethodCallExpr(ids.next(), expr, name, args)
                }
                check(TokenType.LBRACKET) -> {
                    advance()
                    expect(TokenType.RBRACKET, "']' (only '[]' is supported)")
                    expr = ToListExpr(ids.next(), expr)
                }
                else -> return expr
            }
        }
    }

    private fun primary(): Expr {
        val token = peek()
        return when (token.type) {
            TokenType.INT -> {
                advance()
                IntLiteral(ids.next(), token.lexeme.toLong())
            }
            TokenType.DECIMAL -> {
                advance()
                DecimalLiteral(ids.next(), token.lexeme.toDouble())
            }
            TokenType.STRING -> {
                advance()
                StringLiteral(ids.next(), token.lexeme)
            }
            TokenType.IDENTIFIER -> {
                advance()
                if (check(TokenType.LPAREN)) {
                    advance()
                    CallExpr(ids.next(), token.lexeme, argumentList())
                } else {
                    Identifier(ids.next(), token.lexeme)
                }
            }
            TokenType.LPAREN -> {
                advance()
                val inner = expression()
                expect(TokenType.RPAREN, "')'")
                inner
            }
            TokenType.LBRACKET -> ListLiteral(ids.next(), collection(TokenType.RBRACKET))
            TokenType.LBRACE -> {
                advance()
                val elements = mutableListOf<Expr>()
                if (!check(TokenType.RBRACE)) {
                    do {
                        elements += expression()
                    } while (match(TokenType.COMMA))
                }
                expect(TokenType.RBRACE, "'}'")
                PermutationLiteral(ids.next(), elements)
            }
            else -> throw error("Unexpected token '${token.lexeme.ifEmpty { token.type.name }}'")
        }
    }

    /** Parses `[ a, b, c ]`; the opening `[` is consumed here. */
    private fun collection(closing: TokenType): List<Expr> {
        advance() // opening bracket
        val elements = mutableListOf<Expr>()
        if (!check(closing)) {
            do {
                elements += expression()
            } while (match(TokenType.COMMA))
        }
        expect(closing, "']'")
        return elements
    }

    /** Parses the remainder of an argument list; the `(` has already been consumed. */
    private fun argumentList(): List<Expr> {
        val args = mutableListOf<Expr>()
        if (!check(TokenType.RPAREN)) {
            do {
                args += expression()
            } while (match(TokenType.COMMA))
        }
        expect(TokenType.RPAREN, "')'")
        return args
    }

    // ----- token helpers -----------------------------------------------------

    private fun peek() = tokens[pos]

    private fun check(type: TokenType) = peek().type == type

    private fun advance(): Token = tokens[pos++]

    private fun match(type: TokenType): Boolean {
        if (check(type)) {
            advance()
            return true
        }
        return false
    }

    private fun expect(type: TokenType, what: String): Token {
        if (check(type)) return advance()
        throw error("Expected $what but found '${peek().lexeme.ifEmpty { peek().type.name }}'")
    }

    private fun error(message: String): ParseException {
        val t = peek()
        return ParseException(message, t.line, t.column)
    }
}
