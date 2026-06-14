package dev.makt

import kotlin.test.Test
import kotlin.test.assertEquals

class ApiTest {

    @Test
    fun contextPermutationVariable() {
        val context = maktContext {
            variable(
                "day_of_week",
                permutation(
                    listOf(
                        "monday",
                        "tuesday",
                        "wednesday",
                        "thursday",
                        "friday",
                        "saturday",
                        "sunday",
                    ),
                ),
            )
        }
        val result = makt("'Today is ' + day_of_week", context)
        assertEquals(
            materializedSet(
                "Today is monday",
                "Today is tuesday",
                "Today is wednesday",
                "Today is thursday",
                "Today is friday",
                "Today is saturday",
                "Today is sunday",
            ),
            result,
        )
    }

    @Test
    fun contextListVariable() {
        val context = maktContext { variable("xs", list(1, 2, 3)) }
        assertEquals(materializedSet(listOf(1, 2, 3, 4)), makt("xs + 4", context))
    }

    @Test
    fun contextPrimitiveVariable() {
        val context = maktContext { variable("greeting", "hello") }
        assertEquals(materializedSet("hello world"), makt("greeting + ' world'", context))
    }

    @Test
    fun contextMacro() {
        val context = maktContext { macro("square", "x", body = "x * x") }
        assertEquals(materializedSet(1, 4, 9), makt("square({1, 2, 3})", context))
    }

    @Test
    fun contextExtensionMacro() {
        val context = maktContext { macro("twice", "x", extension = true, body = "x + x") }
        assertEquals(materializedSet(10), makt("5.twice()", context))
    }

    @Test
    fun scriptOverridesContextVariable() {
        val context = maktContext { variable("x", 1) }
        assertEquals(materializedSet(2, 3), makt("var x = {2, 3}\nx", context))
    }

    @Test
    fun contextBondsBehaveLikeScriptBonds() {
        val context = maktContext { variable("x", permutation(1, 2, 3)) }
        assertEquals(materializedSet(2, 4, 6), makt("x + x", context))
    }

    @Test
    fun materializedSetEqualityAndContains() {
        val result = makt("{1, 2, 3}")
        assertEquals(3, result.size)
        kotlin.test.assertTrue(2L in result)
        kotlin.test.assertTrue(result.toList().containsAll(listOf(1L, 2L, 3L)))
    }
}
