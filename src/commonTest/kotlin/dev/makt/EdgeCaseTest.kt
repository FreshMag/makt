package dev.makt

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EdgeCaseTest {

    @Test
    fun emptyPermutationProducesEmptySet() {
        assertTrue(makt("{}").isEmpty())
        // Anything combined with an empty permutation yields nothing.
        assertTrue(makt("{} + 1").isEmpty())
    }

    @Test
    fun emptyListIsASingleValue() {
        assertEquals(materializedSet(emptyList<Any>()), makt("[]"))
        assertEquals(materializedSet(listOf(1)), makt("[] + 1"))
    }

    @Test
    fun duplicateValuesAreDeduplicated() {
        assertEquals(materializedSet("a", "b"), makt("{'a', 'a', 'b'}"))
        assertEquals(materializedSet(1), makt("{1, 1, 1}"))
    }

    @Test
    fun nestedCollections() {
        assertEquals(
            materializedSet(listOf(listOf(1, 2), listOf(3, 4))),
            makt("[[1, 2], [3, 4]]"),
        )
    }

    @Test
    fun singleElementPermutation() {
        assertEquals(materializedSet(42), makt("{42}"))
    }

    @Test
    fun deepMethodChainWithBonds() {
        // The same permutation reused after a round-trip through list/spread.
        assertEquals(
            materializedSet("aa", "bb"),
            makt("var x = {'a', 'b'}\nx + x"),
        )
    }

    @Test
    fun divisionByZeroFails() {
        assertFailsWith<EvalException> { makt("1 / 0") }
    }

    @Test
    fun typeMismatchFails() {
        assertFailsWith<EvalException> { makt("'a' - 1") }
        assertFailsWith<EvalException> { makt("*5") }
    }

    @Test
    fun missingResultFails() {
        assertFailsWith<EvalException> { makt("var x = {1, 2}") }
    }

    @Test
    fun whitespaceAndCommentsIgnored() {
        assertEquals(
            materializedSet(3),
            makt("# a comment\n  1   +   2   # trailing\n"),
        )
    }
}
