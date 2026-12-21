package com.jamesjmtaylor.weg2015

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random

internal enum class Difficulty(val label: Int, val choices: Int, val seconds: Int) {
    EASY(R.string.easy, 3, 0),
    MEDIUM(R.string.medium, 4, 10),
    HARD(R.string.hard, 5, 5)
}

internal data class Question(val answer: Equipment, val choices: List<Equipment>)

internal fun questions(
    pool: List<Equipment>,
    count: Int,
    difficulty: Difficulty,
    seed: Int
): List<Question> {
    val random = Random(seed)
    val byDomain = pool.groupBy { it.domain }
    return pool.shuffled(random).take(count).map { answer ->
        val alternatives = byDomain.getValue(answer.domain).filterNot { it.id == answer.id }
            .shuffled(random).take(difficulty.choices - 1)
        Question(answer, (alternatives + answer).shuffled(random))
    }
}

@Composable
internal fun StudyScreen(
    catalog: Catalog,
    selectedDomains: List<String> = catalog.records.map { it.domain }.distinct().map { it.name }
) {
    val domains = remember(catalog) { catalog.records.map { it.domain }.distinct() }
    var selected by rememberSaveable { mutableStateOf(selectedDomains) }
    var qCount by rememberSaveable { mutableIntStateOf(10) }
    var difficulty by rememberSaveable { mutableStateOf(Difficulty.EASY) }
    var seed by rememberSaveable { mutableStateOf<Int?>(null) }
    val pool = remember(catalog, selected) { catalog.records.filter { it.domain.name in selected } }
    val session = seed
    if (session != null) {
        BackHandler { seed = null }
        key(session) {
            val deck = remember { questions(pool, qCount, difficulty, session) }
            StudySetScreen(
                deck = deck,
                difficulty = difficulty,
                onClose = { seed = null },
                onReplay = { seed = Random.nextInt() }
            )
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.study_help))
        Text(stringResource(R.string.categories), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            domains.forEach { tab ->
                val checked = tab.name in selected
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .toggleable(checked, role = Role.Checkbox) {
                            selected = if (it) selected + tab.name else selected - tab.name
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked, onCheckedChange = null)
                    Text(stringResource(tab.label), Modifier.padding(start = 6.dp))
                }
            }
        }
        val maxCountPossible = pool.size.coerceAtLeast(2).coerceAtMost(50)
        Text(
            stringResource(
                id = R.string.count,
                formatArgs = arrayOf(qCount.coerceAtMost(pool.size), pool.size)
            ),
            style = MaterialTheme.typography.titleMedium
        )
        if (maxCountPossible <= 5) Text(
            stringResource(R.string.no_set),
            color = MaterialTheme.colorScheme.error
        )
        else Slider(
            value = qCount.coerceAtMost(pool.size).toFloat(),
            onValueChange = { qCount = it.roundToInt() },
            enabled = pool.size > 5,
            valueRange = 5f..maxCountPossible.toFloat(),
            steps = 8
        )
        Text(stringResource(R.string.difficulty), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup()) {
            Difficulty.entries.forEach { level ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = level == difficulty,
                            role = Role.RadioButton,
                            onClick = { difficulty = level }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(level == difficulty, onClick = null)
                    Text(
                        stringResource(level.label), Modifier
                            .padding(start = 10.dp)
                            .weight(1f)
                    )
                    Text(
                        if (level.seconds == 0) stringResource(R.string.untimed, level.choices)
                        else stringResource(R.string.timed, level.choices, level.seconds),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { seed = Random.nextInt() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            enabled = pool.isNotEmpty()
        ) { Text(stringResource(R.string.start)) }
    }
}

@ScreenPreview
@Composable
private fun StudySetupPreview() = PreviewScreen { StudyScreen(previewCatalog) }

@ScreenPreview
@Composable
private fun StudySetupEmptyPreview() = PreviewScreen { StudyScreen(previewCatalog, emptyList()) }
