package com.jamesjmtaylor.weg2015

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.jamesjmtaylor.weg2015.ui.theme.WorldwideEquipmentGuideTheme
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
    CARDS(R.string.cards, R.drawable.ic_cards)
}