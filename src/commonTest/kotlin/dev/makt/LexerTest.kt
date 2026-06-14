package dev.makt

import dev.makt.lexer.Lexer
import dev.makt.lexer.TokenType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LexerTest {

    private fun types(src: String) = Lexer(src).tokenize().map { it.type }

    @Test
    fun tokenizesLiteralsAndOperators() {
        assertEquals(
            listOf(
                TokenType.INT,
                TokenType.PLUS,
                TokenType.DECIMAL,
                TokenType.STAR,
                TokenType.STRING,
                TokenType.EOF,
            ),
            types("1 + 2.5 * 'x'"),
        )
    }

    @Test
    fun distinguishesDecimalFromMethodAccess() {
        // `3.square()` must lex `.` as a DOT, not as a decimal point.
        assertEquals(
            listOf(
                TokenType.INT,
                TokenType.DOT,
                TokenType.IDENTIFIER,
                TokenType.LPAREN,
                TokenType.RPAREN,
                TokenType.EOF,
            ),
            types("3.square()"),
        )
    }

    @Test
    fun recognizesKeywords() {
        assertEquals(
            listOf(TokenType.EXTEND, TokenType.DEF, TokenType.VAR, TokenType.EOF),
            types("extend def var"),
        )
    }

    @Test
    fun handlesEscapesAndComments() {
        val tokens = Lexer("'a\\nb' # trailing comment\n\"c\"").tokenize()
        assertEquals("a\nb", tokens[0].lexeme)
        assertEquals(TokenType.NEWLINE, tokens[1].type) // statement separator survives the comment
        assertEquals("c", tokens[2].lexeme)
        assertEquals(TokenType.EOF, tokens[3].type)
    }

    @Test
    fun reportsUnterminatedString() {
        assertFailsWith<LexException> { Lexer("'oops").tokenize() }
    }
}
