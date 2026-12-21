package com.jamesjmtaylor.weg2015

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class OfflineGuideTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun allCatalogAssetsArePackagedWithoutInternetPermission() {
        val activity = compose.activity
        assertEquals(PackageManager.PERMISSION_DENIED,
            activity.checkSelfPermission(Manifest.permission.INTERNET))
        val records = readCatalog(activity.assets).records
        assertEquals(4205, records.size)
        assertEquals(mapOf(Tab.LAND to 2510, Tab.AIR to 1225, Tab.SEA to 470),
            records.groupingBy { it.domain }.eachCount())
        assertEquals(12188, records.sumOf { it.photoCount })
        val decoded = mutableSetOf<Tab>()
        records.forEach { record ->
            assertTrue(record.model.isNotBlank() && record.role.isNotBlank())
            assertTrue(record.origin.isNotBlank() && record.description.isNotBlank())
            assertTrue(record.photoCount > 0)
            repeat(record.photoCount) { index ->
                activity.assets.open(record.photo(index)).use { input -> assertTrue(input.read() >= 0) }
            }
            if (decoded.add(record.domain)) {
                val source = ImageDecoder.createSource(activity.assets, record.photo(0))
                val image = ImageDecoder.decodeBitmap(source) { decoder, _, _ -> decoder.setTargetSampleSize(4) }
                assertTrue(image.width > 0 && image.height > 0)
                image.recycle()
            }
        }
    }

    @Test fun searchDetailGalleryAndTabState(): Unit = with(compose) {
        waitForText("16 DEC 2026")
        onNode(hasSetTextAction()).performTextInput("Bogdan")
        waitForText("Bogdan 2251")
        onNodeWithText("Air").performClick()
        onNode(hasSetTextAction()).performTextInput("a320")
        onNodeWithText("Airbus A320").performClick()
        onNodeWithText("Next").performScrollTo().performClick()
        waitForText("2 of 3")
        onNodeWithText("Back to Air").performScrollTo().performClick()
        onNodeWithText("Sea").performClick()
        onNode(hasSetTextAction()).performTextInput("Arktika")
        waitForText("Arktika class")
        onNodeWithText("Air").performClick()
        onNode(hasSetTextAction()).assertTextContains("a320")
        onNodeWithText("Airbus A320").assertIsDisplayed()
    }

    @Test fun singleCardRoundAndReplay(): Unit = with(compose) {
        waitForText("Cards")
        onNodeWithText("Cards").performClick()
        onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        onNodeWithText("Start set").performScrollTo().performClick()
        waitForText("1 of 1")
        val models = readCatalog(activity.assets).records.map { it.model }
        val choice = models.first { onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(10_000) {
            onAllNodes(hasText(choice) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(choice).performScrollTo().performClick()
        onNodeWithText("View results").performScrollTo().performClick()
        onNodeWithText("Set complete").assertIsDisplayed()
        onNodeWithText("Study again").performClick()
        onNodeWithText("1 of 1").assertIsDisplayed()
        onNodeWithText("End set").performClick()
        onNodeWithText("Flashcards").assertExists()
    }
}
