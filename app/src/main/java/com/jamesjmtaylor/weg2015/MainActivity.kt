package com.jamesjmtaylor.weg2015

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.jamesjmtaylor.weg2015.ui.theme.WorldwideEquipmentGuideTheme
import com.jamesjmtaylor.weg2015.utils.Analytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WorldwideEquipmentGuideTheme {
                WorldwideEquipmentGuideApp()
            }
        }
    }
}

@Composable
fun WorldwideEquipmentGuideApp() {
    val assets = LocalContext.current.assets
    val load by produceState<Result<Catalog>?>(null, assets) {
        value = withContext(Dispatchers.IO) {
            try {
                Result.success(readCatalog(assets))
            } catch (e: IOException) {
                Result.failure(e)
            } catch (e: JSONException) {
                Result.failure(e)
            }
        }
    }
    val catalog = load?.getOrNull()
    if (catalog == null) {
        Scaffold { padding ->
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                if (load == null) CircularProgressIndicator() else Text(stringResource(R.string.load_error))
            }
        }
        return
    }

    GuideContent(catalog)
}

@Composable
internal fun GuideContent(catalog: Catalog, initialTab: Tab = Tab.LAND) {
    var current by rememberSaveable { mutableStateOf(initialTab) }
    val context = LocalContext.current
    LaunchedEffect(current) {
        Analytics.saveTabView(context, current.name)
    }
    val screens = rememberSaveableStateHolder()
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            Tab.entries.forEach { tab ->
                item(
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(stringResource(tab.label)) },
                    selected = tab == current,
                    onClick = { current = tab }
                )
            }
        }
    ) {
        Scaffold { padding ->
            Box(Modifier.padding(padding)) {
                screens.SaveableStateProvider(current.name) {
                    if (current == Tab.CARDS) StudyScreen(catalog)
                    else BrowseScreen(catalog, current)
                }
            }
        }
    }
}

internal enum class Tab(val label: Int, val icon: Int) {
    LAND(R.string.land, R.drawable.ic_land),
    AIR(R.string.air, R.drawable.ic_air),
    SEA(R.string.sea, R.drawable.ic_sea),
    CARDS(R.string.cards, R.drawable.ic_card)
}

@Preview(name = "Light", widthDp = 390, heightDp = 844)
@Preview(name = "Dark", widthDp = 390, heightDp = 844, uiMode = Configuration.UI_MODE_NIGHT_YES)
internal annotation class ScreenPreview

internal val previewAirliner = Equipment(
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

private fun previewEquipment(tab: Tab, model: String, role: String, origin: String) = Equipment(
    id = model, model = model, title = "$model $role", role = role,
    description = "$role from $origin.", domain = tab, origin = origin, photoCount = 1
)

internal val previewCatalog = Catalog(
    version = "16 DEC 2026",
    records = listOf(
        previewEquipment(Tab.LAND, "Caterpillar D5", "Bulldozer", "United States"),
        previewEquipment(Tab.LAND, "Komatsu PC130-8", "Excavator", "Japan"),
        previewEquipment(Tab.LAND, "Mercedes-Benz G290", "Ambulance", "Germany"),
        previewEquipment(Tab.LAND, "Oshkosh Striker 3000", "Airport fire truck", "United States"),
        previewAirliner,
        previewEquipment(Tab.AIR, "Beechcraft 1900D", "Regional airliner", "United States"),
        previewEquipment(Tab.AIR, "Tupolev Tu-204", "Jet airliner", "Russia"),
        previewEquipment(Tab.AIR, "Xian MA60", "Regional airliner", "China"),
        previewEquipment(Tab.SEA, "Arktika class", "Icebreaker", "Russia"),
        previewEquipment(Tab.SEA, "Kremenets class", "Rescue tug", "Ukraine"),
        previewEquipment(Tab.SEA, "Sudirohusodo class", "Hospital ship", "Indonesia"),
        previewEquipment(Tab.SEA, "Type 920", "Hospital ship", "China")
    )
)

internal val previewQuestion = Question(
    answer = previewAirliner,
    choices = previewCatalog.records.filter { it.domain == Tab.AIR }.take(3)
)

@Composable
internal fun PreviewScreen(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        WorldwideEquipmentGuideTheme(dynamicColor = false) {
            Surface(Modifier.fillMaxSize(), content = content)
        }
    }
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
private fun CardSetupPreview() = PreviewScreen { GuideContent(previewCatalog, Tab.CARDS) }