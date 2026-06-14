package dev.makt

import kotlin.test.Test
import kotlin.test.assertEquals

class BuiltinTest {

    @Test
    fun permutationsOfAList() {
        val result = makt("[1, 2, 3].permutations()")
        assertEquals(6, result.size)
        assertEquals(
            materializedSet(
                listOf(1, 2, 3),
                listOf(1, 3, 2),
                listOf(2, 1, 3),
                listOf(2, 3, 1),
                listOf(3, 1, 2),
                listOf(3, 2, 1),
            ),
            result,
        )
    }

    @Test
    fun charsSplitsString() {
        assertEquals(
            materializedSet(listOf("a", "b", "c")),
            makt("\"abc\".chars()"),
        )
    }

    @Test
    fun joinConcatenatesElements() {
        assertEquals(materializedSet("1-2-3"), makt("[1, 2, 3].join(\"-\")"))
        assertEquals(materializedSet("abc"), makt("[\"a\", \"b\", \"c\"].join(\"\")"))
    }

    @Test
    fun sizeAndReverse() {
        assertEquals(materializedSet(3), makt("[1, 2, 3].size()"))
        assertEquals(materializedSet(3), makt("\"abc\".size()"))
        assertEquals(materializedSet(listOf(3, 2, 1)), makt("[1, 2, 3].reverse()"))
        assertEquals(materializedSet("cba"), makt("\"abc\".reverse()"))
    }

    @Test
    fun functionCallFormEquivalentToMethod() {
        assertEquals(
            makt("[1, 2, 3].permutations()"),
            makt("permutations([1, 2, 3])"),
        )
    }

    @Test
    fun builtinsDistributeOverPermutations() {
        // Each receiver materialization gets its own orderings.
        assertEquals(
            materializedSet(listOf(1, 2), listOf(2, 1), listOf(3, 4), listOf(4, 3)),
            makt("{[1, 2], [3, 4]}.permutations()"),
        )
    }
}
