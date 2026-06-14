package dev.makt

import kotlin.test.Test
import kotlin.test.assertEquals

class EvaluationTest {

    @Test
    fun permutationResult() {
        assertEquals(materializedSet(1, 2, 3), makt("{1, 2, 3}"))
    }

    @Test
    fun materializationDistributesScalarOverPermutation() {
        assertEquals(
            materializedSet(2, 3, 4),
            makt("var x = {1, 2, 3}\nx + 1"),
        )
    }

    @Test
    fun listAppendKeepsSingleValue() {
        assertEquals(
            materializedSet(listOf(1, 2, 3, 4)),
            makt("var my_list = [1, 2, 3]\nmy_list + 4"),
        )
    }

    @Test
    fun permutationAddDistributes() {
        assertEquals(
            materializedSet(5, 6, 7),
            makt("var my_permutation = {1, 2, 3}\nmy_permutation + 4"),
        )
    }

    @Test
    fun stringConcatenation() {
        assertEquals(
            materializedSet("ab", "ac"),
            makt("'a' + {'b', 'c'}"),
        )
    }

    @Test
    fun spreadConvertsListToPermutation() {
        assertEquals(
            materializedSet(1, 2, 3),
            makt("var my_list = [1, 2, 3]\n*my_list"),
        )
    }

    @Test
    fun toListConvertsPermutationToList() {
        assertEquals(
            materializedSet(listOf(1, 2, 3)),
            makt("var p = {1, 2, 3}\np[]"),
        )
    }

    @Test
    fun arithmeticTypes() {
        assertEquals(materializedSet(5), makt("2 + 3"))
        assertEquals(materializedSet(6), makt("2 * 3"))
        assertEquals(materializedSet(2.5), makt("5 / 2.0"))
        assertEquals(materializedSet(-1), makt("2 - 3"))
        assertEquals(materializedSet(-2), makt("-2"))
    }

    @Test
    fun nestedPermutationsExpand() {
        // Two independent permutations -> full cartesian product.
        assertEquals(
            materializedSet(4, 5, 6),
            makt("{1, 2} + {3, 4}"),
        )
    }

    @Test
    fun listOfPermutationsExpands() {
        assertEquals(
            materializedSet(listOf(1, 3), listOf(1, 4), listOf(2, 3), listOf(2, 4)),
            makt("[{1, 2}, {3, 4}]"),
        )
    }

    @Test
    fun deepExpansionChain() {
        // Spread a list, add a permutation, the whole thing materializes fully.
        assertEquals(
            materializedSet(11, 12, 21, 22),
            makt("var xs = [10, 20]\n*xs + {1, 2}"),
        )
    }
}
