package com.jamesjmtaylor.weg2015

import org.junit.Assert.*
import org.junit.Test

class CatalogTest {
    private val pool = List(20) { index ->
        Equipment(
            id = index.toString(), model = "Model $index", title = "Vehicle $index",
            role = "Transport", description = "", domain = if (index < 10) Tab.LAND else Tab.AIR,
            origin = "France", dimensions = emptyMap(), photoCount = 1
        )
    }

    @Test fun searchMatchesModelOriginalTitleRoleAndCountry() {
        val item = pool.first()
        listOf(" mOdEl 0 ", "vehicle", "Trans", "france", "").forEach { assertTrue(item.matches(it)) }
        assertFalse(item.matches("ship"))
    }

    @Test fun deckIsStableForRestorationAndUsesDistinctSameDomainChoices() {
        Difficulty.entries.forEach { level ->
            val deck = questions(pool, 10, level, seed = 42)
            assertEquals(deck, questions(pool, 10, level, seed = 42))
            assertEquals(10, deck.size)
            assertEquals(10, deck.distinctBy { it.answer.id }.size)
            deck.forEach { card ->
                assertEquals(level.choices, card.choices.distinctBy { it.id }.size)
                assertEquals(1, card.choices.count { it == card.answer })
                assertTrue(card.choices.all { it.domain == card.answer.domain })
            }
        }
    }

    @Test fun shortSetsDoNotRepeatCardsOrInventOptions() {
        assertTrue(questions(emptyList(), 10, Difficulty.HARD, 13).isEmpty())
        val deck = questions(pool.take(3), 10, Difficulty.HARD, 13)
        assertEquals(3, deck.size)
        assertTrue(deck.all { it.choices.size == 3 })
        assertEquals(1, questions(pool, 1, Difficulty.EASY, 13).size)
    }
}
