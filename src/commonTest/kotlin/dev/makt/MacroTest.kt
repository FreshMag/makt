package dev.makt

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MacroTest {

    @Test
    fun macroExpandsEveryArgumentCombination() {
        val result = makt(
            """
            var one_two = {1, 2}
            var three_four = {3, 4}
            def plus_minus(x, y):
                {x + y, x - y}
            plus_minus(one_two, three_four)
            """.trimIndent(),
        )
        // 1±3, 1±4, 2±3, 2±4 deduped.
        assertEquals(materializedSet(4, -2, 5, -3, -1, 6), result)
    }

    @Test
    fun mapperReturnsOneValuePerCombination() {
        assertEquals(
            materializedSet(1, 4, 9),
            makt("def square(x): x * x\nsquare({1, 2, 3})"),
        )
    }

    @Test
    fun extensionMacroViaMethodSyntax() {
        assertEquals(
            materializedSet(25),
            makt("extend def square(x): x * x\n5.square()"),
        )
    }

    @Test
    fun macroReturningPermutationOverPermutationInput() {
        // x in {1,3,5} -> {x+1, x-1}: {2,0} ∪ {4,2} ∪ {6,4} = {0,2,4,6}.
        assertEquals(
            materializedSet(0, 2, 4, 6),
            makt("def pm(x): {x + 1, x - 1}\npm({1, 3, 5})"),
        )
    }

    @Test
    fun nestedExpansionCombinated() {
        val result = makt(
            """
            def combinated(str1, str2):
                (str1 + str2).chars().permutations().join("")
            combinated("ab", "c")
            """.trimIndent(),
        )
        assertEquals(
            materializedSet("abc", "acb", "bac", "bca", "cab", "cba"),
            result,
        )
    }

    @Test
    fun arityMismatchFails() {
        assertFailsWith<EvalException> { makt("def f(x): x\nf(1, 2)") }
    }

    @Test
    fun unknownNameFails() {
        assertFailsWith<EvalException> { makt("nope(1)") }
        assertFailsWith<EvalException> { makt("undefined_var") }
    }
}
