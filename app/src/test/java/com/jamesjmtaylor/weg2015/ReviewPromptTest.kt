package com.jamesjmtaylor.weg2015

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptTest {
    @Test fun promptsOnlyAboveSeventyPercent() {
        assertFalse(shouldPromptForReview(0, 10, false))
        assertFalse(shouldPromptForReview(7, 10, false))
        assertFalse(shouldPromptForReview(707, 1000, false))
        assertTrue(shouldPromptForReview(71, 100, false))
        assertTrue(shouldPromptForReview(8, 10, false))
        assertTrue(shouldPromptForReview(1, 1, false))
    }

    @Test fun doesNotPromptAgain() {
        assertFalse(shouldPromptForReview(10, 10, true))
    }

    @Test fun doesNotPromptForAnEmptySet() {
        assertFalse(shouldPromptForReview(0, 0, false))
    }
}
