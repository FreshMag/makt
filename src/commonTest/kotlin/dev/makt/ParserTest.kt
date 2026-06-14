package dev.makt

import dev.makt.parser.BinaryOp
import dev.makt.parser.BinaryOperator
import dev.makt.parser.CallExpr
import dev.makt.parser.Identifier
import dev.makt.parser.IntLiteral
import dev.makt.parser.ListLiteral
import dev.makt.parser.MacroDecl
import dev.makt.parser.MethodCallExpr
import dev.makt.parser.Parser
import dev.makt.parser.PermutationLiteral
import dev.makt.parser.ToListExpr
import dev.makt.parser.UnaryOp
import dev.makt.parser.UnaryOperator
import dev.makt.parser.VarDecl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ParserTest {

    private fun program(src: String) = Parser(src).parseProgram()

    @Test
    fun parsesVarDeclWithPermutation() {
        val p = program("var x = {1, 2, 3}\nx")
        val decl = assertIs<VarDecl>(p.statements.single())
        assertEquals("x", decl.name)
        val perm = assertIs<PermutationLiteral>(decl.expr)
        assertEquals(3, perm.elements.size)
        assertIs<Identifier>(p.result)
    }

    @Test
    fun parsesListLiteral() {
        val p = program("[1, 2, 3]")
        val list = assertIs<ListLiteral>(p.result)
        assertEquals(3, list.elements.size)
    }

    @Test
    fun additivePrecedenceIsLowerThanMultiplicative() {
        val p = program("1 + 2 * 3")
        val add = assertIs<BinaryOp>(p.result)
        assertEquals(BinaryOperator.ADD, add.op)
        assertIs<IntLiteral>(add.left)
        val mul = assertIs<BinaryOp>(add.right)
        assertEquals(BinaryOperator.MUL, mul.op)
    }

    @Test
    fun parsesMacroDeclaration() {
        val p = program("def plus_minus(x, y):\n    {x + y, x - y}\nplus_minus(1, 2)")
        val macro = assertIs<MacroDecl>(p.statements.single())
        assertEquals("plus_minus", macro.name)
        assertEquals(listOf("x", "y"), macro.params)
        assertTrue(!macro.extension)
        assertIs<PermutationLiteral>(macro.body)
        assertIs<CallExpr>(p.result)
    }

    @Test
    fun parsesExtensionMacro() {
        val p = program("extend def square(x):\n    x * x\n5.square()")
        val macro = assertIs<MacroDecl>(p.statements.single())
        assertTrue(macro.extension)
        val call = assertIs<MethodCallExpr>(p.result)
        assertEquals("square", call.name)
    }

    @Test
    fun parsesSpreadAndToList() {
        assertIs<UnaryOp>(program("*my_list").result).also {
            assertEquals(UnaryOperator.SPREAD, it.op)
        }
        assertIs<ToListExpr>(program("p[]").result)
    }

    @Test
    fun parsesChainedMethodCalls() {
        val p = program("(a + b).chars().permutations().join(\"\")")
        val join = assertIs<MethodCallExpr>(p.result)
        assertEquals("join", join.name)
        val perms = assertIs<MethodCallExpr>(join.receiver)
        assertEquals("permutations", perms.name)
        val chars = assertIs<MethodCallExpr>(perms.receiver)
        assertEquals("chars", chars.name)
    }

    @Test
    fun reportsSyntaxErrors() {
        assertFailsWith<ParseException> { program("var = 3") }
        assertFailsWith<ParseException> { program("{1, 2") }
    }
}
