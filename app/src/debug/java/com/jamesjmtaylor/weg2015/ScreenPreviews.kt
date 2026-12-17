package com.jamesjmtaylor.weg2015

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import com.jamesjmtaylor.weg2015.ui.theme.WorldwideEquipmentGuideTheme

@Preview(name = "Light", widthDp = 390, heightDp = 844)
@Preview(name = "Dark", widthDp = 390, heightDp = 844, uiMode = Configuration.UI_MODE_NIGHT_YES)
private annotation class ScreenPreview

private val airliner = Equipment(
    id = "a320",
    model = "Airbus A320",
    title = "Airbus A320 French Jet Airliner",
    role = "Jet airliner",
    description = "The first member of the A320 family entered service with Air France in April 1988.",
    domain = Tab.AIR,
    origin = "France",
    introduced = "1988-04-18",
    proliferation = "France, Germany",
    sections = listOf(
        SpecSection("Dimensions", listOf(Fact("Overall Length", "37.57 m"), Fact("Height", "11.76 m"))),
        SpecSection("Fire Control", listOf(Fact("Flight management", "Yes"), Fact("Autopilot", "Yes"))),
        SpecSection("Protection", listOf(Fact("Ice detection", "Yes"))),
        SpecSection(
            "Communications",
            listOf(Fact("Radio", "VHF and HF")),
            listOf(SpecSection("Data link", listOf(Fact("Type", "ACARS"))))
        )
    ),
    photoCount = 3
)

private fun sample(tab: Tab, model: String, role: String, origin: String) = Equipment(
    id = model, model = model, title = "$model $role", role = role,
    description = "$role from $origin.", domain = tab, origin = origin, photoCount = 1
)

private val previewCatalog = Catalog(
    version = "16 DEC 2026",
    records = listOf(
        sample(Tab.LAND, "Caterpillar D5", "Bulldozer", "United States"),
        sample(Tab.LAND, "Komatsu PC130-8", "Excavator", "Japan"),
        sample(Tab.LAND, "Mercedes-Benz G290", "Ambulance", "Germany"),
        sample(Tab.LAND, "Oshkosh Striker 3000", "Airport fire truck", "United States"),
        airliner,
        sample(Tab.AIR, "Beechcraft 1900D", "Regional airliner", "United States"),
        sample(Tab.AIR, "Tupolev Tu-204", "Jet airliner", "Russia"),
        sample(Tab.AIR, "Xian MA60", "Regional airliner", "China"),
        sample(Tab.SEA, "Arktika class", "Icebreaker", "Russia"),
        sample(Tab.SEA, "Kremenets class", "Rescue tug", "Ukraine"),
        sample(Tab.SEA, "Sudirohusodo class", "Hospital ship", "Indonesia"),
        sample(Tab.SEA, "Type 920", "Hospital ship", "China")
    )
)

private val previewQuestion = Question(
    answer = airliner,
    choices = previewCatalog.records.filter { it.domain == Tab.AIR }.take(3)
)

@Composable
private fun PreviewScreen(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        WorldwideEquipmentGuideTheme(dynamicColor = false) {
            Surface(Modifier.fillMaxSize(), content = content)
        }
    }
}

@ScreenPreview
@Composable
private fun BrowseLandPreview() = PreviewScreen { BrowseScreen(previewCatalog, Tab.LAND) }

@ScreenPreview
@Composable
private fun BrowseAirPreview() = PreviewScreen { BrowseScreen(previewCatalog, Tab.AIR) }

@ScreenPreview
@Composable
private fun BrowseSeaPreview() = PreviewScreen { BrowseScreen(previewCatalog, Tab.SEA) }

@ScreenPreview
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun BrowseLandTabletPreview() = PreviewScreen { BrowseScreen(previewCatalog, Tab.LAND) }

@ScreenPreview
@Composable
private fun BrowseSearchPreview() = PreviewScreen {
    BrowseScreen(previewCatalog, Tab.AIR, initialQuery = "France")
}

@ScreenPreview
@Composable
private fun BrowseEmptyPreview() = PreviewScreen {
    BrowseScreen(previewCatalog, Tab.LAND, initialQuery = "submarine")
}

@ScreenPreview
@Composable
private fun BrowseDetailPreview() = PreviewScreen {
    BrowseScreen(previewCatalog, Tab.AIR, initialSelected = airliner.id)
}

@ScreenPreview
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun LandPreview() = PreviewScreen { GuideContent(previewCatalog, Tab.LAND) }

@ScreenPreview
@Composable
private fun AirPreview() = PreviewScreen { GuideContent(previewCatalog, Tab.AIR) }

@ScreenPreview
@Composable
private fun SeaPreview() = PreviewScreen { GuideContent(previewCatalog, Tab.SEA) }

@ScreenPreview
@Composable
private fun EquipmentDetailPreview() = PreviewScreen { Detail(airliner, onBack = {}, initiallyExpanded = setOf(1)) }

@ScreenPreview
@Composable
private fun CardSetupPreview() = PreviewScreen { GuideContent(previewCatalog, Tab.CARDS) }

@ScreenPreview
@Composable
private fun CardQuestionPreview() = PreviewScreen {
    StudyCard(
        previewQuestion, index = 2, total = 10, remaining = null, ready = true, guess = null,
        onReady = {}, onFinish = {}, onGuess = {}, onNext = {}
    )
}

@ScreenPreview
@Composable
private fun CardFeedbackPreview() = PreviewScreen {
    StudyCard(
        previewQuestion, index = 9, total = 10, remaining = 4, ready = true, guess = airliner.id,
        onReady = {}, onFinish = {}, onGuess = {}, onNext = {}
    )
}

@ScreenPreview
@Composable
private fun CardResultsPreview() = PreviewScreen {
    StudyResults(score = 8, total = 10, onFinish = {}, onReplay = {})
}
