package com.jamesjmtaylor.weg2015

import android.graphics.ImageDecoder
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
    if (record != null) {
        BackHandler { selected = null }
        Detail(record) { selected = null }
        return
    }

    val matches = remember(catalog, tab, query) {
        catalog.records.filter { it.domain == tab && it.matches(query) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        CatalogHeading(catalog.version, stringResource(tab.label))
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
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.role, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text(item.model, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CatalogHeading(version: String, title: String) {
    Column(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Text(stringResource(R.string.edition, version), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium)
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Detail(item: Equipment, initiallyExpanded: Set<Int> = emptySet(), onBack: () -> Unit) {
    val pager = rememberPagerState { item.photoCount }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back_to, stringResource(item.domain.label)))
        }
        Text(item.model, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(item.title, style = MaterialTheme.typography.bodyMedium)
        HorizontalPager(state = pager, modifier = Modifier.clip(RoundedCornerShape(16.dp))) { index ->
            LocalPhoto(item, Modifier.fillMaxWidth().heightIn(max = 440.dp).aspectRatio(1.4f), index = index,
                description = stringResource(R.string.photo, item.model, index + 1))
        }
        if (item.photoCount > 1) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton(enabled = pager.canScrollBackward, onClick = {
                    scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                }) { Text(stringResource(R.string.previous)) }
                Text(stringResource(R.string.position, pager.currentPage + 1, item.photoCount))
                TextButton(enabled = pager.canScrollForward, onClick = {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }) { Text(stringResource(R.string.next)) }
            }
        }
        Text(item.description)
        FactRow(stringResource(R.string.role), item.role)
        FactRow(stringResource(R.string.origin), item.origin)
        if (item.introduced.isNotEmpty()) FactRow(stringResource(R.string.introduced), item.introduced)
        if (item.proliferation.isNotEmpty()) FactRow(stringResource(R.string.proliferation), item.proliferation)
        SpecSections(item.sections, initiallyExpanded)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SpecSections(sections: List<SpecSection>, initiallyExpanded: Set<Int>) {
    var open by rememberSaveable { mutableStateOf(initiallyExpanded.joinToString(",")) }
    val expanded = open.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    sections.forEachIndexed { index, section ->
        val shown = index in expanded
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) {
                    open = (if (shown) expanded - index else expanded + index).joinToString(",")
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    section.title,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(if (shown) R.string.hide_section else R.string.show_section),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            if (shown) {
                section.facts.forEach { FactRow(it.label, it.value) }
                section.sections.forEach { SpecBlock(it, depth = 1) }
            }
        }
    }
}

@Composable
private fun SpecBlock(section: SpecSection, depth: Int = 0) {
    Column(Modifier.padding(start = (depth * 12).dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            section.title,
            Modifier.padding(top = 8.dp),
            style = if (depth == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        section.facts.forEach { FactRow(it.label, it.value) }
        section.sections.forEach { SpecBlock(it, depth + 1) }
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    HorizontalDivider()
    if (value.length > 80 || '\n' in value) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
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

@ScreenPreview
@Composable
private fun EquipmentDetailPreview() = PreviewScreen {
    Detail(previewAirliner, onBack = {}, initiallyExpanded = setOf(1))
}
