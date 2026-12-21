package com.jamesjmtaylor.weg2015

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun DetailScreen(
    item: Equipment,
    initiallyExpanded: Set<Int> = emptySet(),
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(item.model) },
                        actions = {
                            IconButton(onClick = onClose) {
                                Icon(
                                    painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    )
                }
            ) { padding ->
                Detail(
                    item = item,
                    initiallyExpanded = initiallyExpanded,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
internal fun Detail(
    item: Equipment,
    initiallyExpanded: Set<Int> = emptySet(),
    modifier: Modifier = Modifier
) {
    val pager = rememberPagerState { item.photoCount }
    val scope = rememberCoroutineScope()
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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

@ScreenPreview
@Composable
private fun EquipmentDetailPreview() = PreviewScreen {
    DetailScreen(previewAirliner, initiallyExpanded = setOf(1), onClose = {})
}
