package com.jamesjmtaylor.weg2015

import android.graphics.ImageDecoder
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jamesjmtaylor.weg2015.utils.Analytics
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun BrowseScreen(
    catalog: Catalog,
    tab: Tab,
    initialQuery: String = "",
    initialSelected: String? = null
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var selected by rememberSaveable { mutableStateOf(initialSelected) }
    val grid = rememberLazyGridState()
    val record = catalog.records.find { it.id == selected }
    if (record != null) BackHandler { selected = null }

    val matches = remember(catalog, tab, query) {
        catalog.records.filter { it.domain == tab && it.matches(query) }
    }
    val context = LocalContext.current
    val inspecting = LocalInspectionMode.current
    LaunchedEffect(query, matches.size) {
        if (!inspecting && query.isNotBlank()) {
            delay(500)
            Analytics.saveUserSearch(context, query, matches.size)
        }
    }
    LaunchedEffect(record?.id) {
        record?.let {
            if (!inspecting) Analytics.saveEquipmentView(context, it.model, it.domain.name)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                grid.requestScrollToItem(0)
            },
            singleLine = true,
            label = { Text(stringResource(R.string.search)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { query = ""; grid.requestScrollToItem(0) }) {
                        Text(stringResource(R.string.clear))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (matches.isEmpty()) {
            Text(stringResource(R.string.empty_search), Modifier.padding(vertical = 20.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            state = grid,
            contentPadding = PaddingValues(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(matches, key = { it.id }) { item ->
                ElevatedCard(onClick = { selected = item.id }) {
                    LocalPhoto(item, Modifier.fillMaxWidth().aspectRatio(1.5f), thumbnail = true)
                    Text(item.model, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                }
            }
        }
    }
    if (record != null) DetailScreen(record) { selected = null }
}

@Composable
internal fun LocalPhoto(
    item: Equipment,
    modifier: Modifier,
    index: Int = 0,
    thumbnail: Boolean = false,
    description: String? = null,
    onReady: () -> Unit = {}
) {
    if (LocalInspectionMode.current) {
        SideEffect(onReady)
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(painterResource(item.domain.icon), description, Modifier.fillMaxSize(0.55f),
                tint = MaterialTheme.colorScheme.primary)
        }
        return
    }
    val path = item.photo(index)
    val assets = LocalContext.current.assets
    val ready by rememberUpdatedState(onReady)
    val photo by produceState<Result<ImageBitmap>?>(null, path, thumbnail) {
        value = null
        val result = withContext(Dispatchers.IO) {
            try {
                val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(assets, path)) { decoder, info, _ ->
                    val limit = if (thumbnail) 512 else 1600
                    val longest = maxOf(info.size.width, info.size.height)
                    if (longest > limit) {
                        decoder.setTargetSize(
                            (info.size.width * limit / longest).coerceAtLeast(1),
                            (info.size.height * limit / longest).coerceAtLeast(1)
                        )
                    }
                }
                Result.success(bitmap.asImageBitmap())
            } catch (e: IOException) {
                Log.e("LocalPhoto", "Cannot read $path", e)
                Result.failure(e)
            }
        }
        value = result
        if (result.isSuccess) ready()
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val bitmap = photo?.getOrNull()
        when {
            bitmap != null -> Image(bitmap, description, Modifier.fillMaxSize(),
                contentScale = if (thumbnail) ContentScale.Crop else ContentScale.Fit)
            photo == null -> CircularProgressIndicator(Modifier.size(24.dp))
            else -> Text(stringResource(R.string.photo_error))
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
@androidx.compose.ui.tooling.preview.Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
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
    BrowseScreen(previewCatalog, Tab.AIR, initialSelected = previewAirliner.id)
}
