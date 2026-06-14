package dev.makt

import kotlin.test.Test
import kotlin.test.assertEquals

class BondsTest {

    @Test
    fun sameVariableIsBonded() {
        // x + x materializes both occurrences to the same value.
        assertEquals(
            materializedSet(2, 4, 6),
            makt("var x = {1, 2, 3}\nx + x"),
        )
    }

    @Test
    fun bondsApplyThroughAliasVariables() {
        // y aliases x, so x and y share the same bond.
        assertEquals(
            materializedSet(2, 4, 6),
            makt("var x = {1, 2, 3}\nvar y = x\nx + y"),
        )
    }

    @Test
    fun distinctPermutationLiteralsAreIndependent() {
        assertEquals(
            materializedSet(2, 3, 4),
            makt("{1, 2} + {1, 2}"),
        )
    }

    @Test
    fun bondedArgumentThroughIdentityMacro() {
        // a + id(a) is bonded because the argument carries a's choice.
        assertEquals(
            materializedSet(2, 4),
            makt("var a = {1, 2}\ndef id(x): x\na + id(a)"),
        )
    }

    @Test
    fun separateMacroCallsAreIndependent() {
        // Two calls to f() are independent activations -> full product.
        assertEquals(
            materializedSet(2, 3, 4),
            makt("def f(): {1, 2}\nf() + f()"),
        )
    }

    @Test
    fun globalStaysBondedInsideMacroBody() {
        // g referenced both outside and inside f stays the same value.
        assertEquals(
            materializedSet(2, 4),
            makt("var g = {1, 2}\ndef f(x): x + g\ng + f(0)"),
        )
    }

    @Test
    fun bondsReduceExplosionAcrossManyOccurrences() {
        assertEquals(
            materializedSet(3, 6, 9),
            makt("var x = {1, 2, 3}\nx + x + x"),
        )
    }
}
