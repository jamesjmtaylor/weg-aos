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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

internal enum class Difficulty(val label: Int, val choices: Int, val seconds: Int) {
    EASY(R.string.easy, 3, 0),
    MEDIUM(R.string.medium, 6, 10),
    HARD(R.string.hard, 9, 5)
}

internal data class Question(val answer: Equipment, val choices: List<Equipment>)

internal fun questions(pool: List<Equipment>, count: Int, difficulty: Difficulty, seed: Int): List<Question> {
    val random = Random(seed)
    val byDomain = pool.groupBy { it.domain }
    return pool.shuffled(random).take(count).map { answer ->
        val alternatives = byDomain.getValue(answer.domain).filterNot { it.id == answer.id }
            .shuffled(random).take(difficulty.choices - 1)
        Question(answer, (alternatives + answer).shuffled(random))
    }
}

@Composable
internal fun StudyScreen(catalog: Catalog) {
    val domains = remember(catalog) { catalog.records.map { it.domain }.distinct() }
    var selected by rememberSaveable { mutableStateOf(domains.map { it.name }) }
    var count by rememberSaveable { mutableIntStateOf(10) }
    var difficulty by rememberSaveable { mutableStateOf(Difficulty.EASY) }
    var seed by rememberSaveable { mutableStateOf<Int?>(null) }
    val pool = remember(catalog, selected) { catalog.records.filter { it.domain.name in selected } }
    val session = seed
    if (session != null) {
        BackHandler { seed = null }
        key(session) {
            val deck = remember { questions(pool, count, difficulty, session) }
            StudyRound(deck, difficulty, onFinish = { seed = null }, onReplay = { seed = Random.nextInt() })
        }
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CatalogHeading(catalog.version, stringResource(R.string.study))
        Text(stringResource(R.string.study_help))
        Text(stringResource(R.string.categories), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            domains.forEach { tab ->
                val checked = tab.name in selected
                Row(
                    Modifier.heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox) {
                        selected = if (it) selected + tab.name else selected - tab.name
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked, onCheckedChange = null)
                    Text(stringResource(tab.label), Modifier.padding(start = 6.dp))
                }
            }
        }
        Text(stringResource(R.string.count, count.coerceAtMost(pool.size), pool.size),
            style = MaterialTheme.typography.titleMedium)
        Slider(
            value = count.coerceAtMost(50).toFloat(),
            onValueChange = { count = it.roundToInt() },
            enabled = pool.size > 1,
            valueRange = 1f..pool.size.coerceAtLeast(2).toFloat(),
            steps = 0
        )
        Text(stringResource(R.string.difficulty), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup()) {
            Difficulty.entries.forEach { level ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = level == difficulty,
                        role = Role.RadioButton,
                        onClick = { difficulty = level }
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(level == difficulty, onClick = null)
                    Text(stringResource(level.label), Modifier.padding(start = 10.dp).weight(1f))
                    Text(
                        if (level.seconds == 0) stringResource(R.string.untimed, level.choices)
                        else stringResource(R.string.timed, level.choices, level.seconds),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (pool.isEmpty()) Text(stringResource(R.string.no_set), color = MaterialTheme.colorScheme.error)
        Button(
            onClick = { seed = Random.nextInt() },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            enabled = pool.isNotEmpty()
        ) { Text(stringResource(R.string.start)) }
    }
}

@Composable
private fun StudyRound(deck: List<Question>, level: Difficulty, onFinish: () -> Unit, onReplay: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    if (index == deck.size) {
        StudyResults(score, deck.size, onFinish, onReplay)
        return
    }
    key(index) {
        val question = deck[index]
        var ready by remember { mutableStateOf(false) }
        var remaining by rememberSaveable { mutableIntStateOf(level.seconds) }
        var guess by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(ready, guess) {
            while (ready && guess == null && remaining > 0) {
                delay(1000.milliseconds)
                remaining--
            }
        }

        StudyCard(
            question, index, deck.size, remaining = remaining.takeIf { level.seconds > 0 },
            ready = ready, guess = guess, onReady = { ready = true }, onFinish = onFinish,
            onGuess = { if (guess == null && (level.seconds == 0 || remaining > 0)) guess = it },
            onNext = {
                if (guess == question.answer.id) score++
                index++
            }
        )
    }
}

@Composable
internal fun StudyCard(
    question: Question,
    index: Int,
    total: Int,
    remaining: Int?,
    ready: Boolean,
    guess: String?,
    onReady: () -> Unit,
    onFinish: () -> Unit,
    onGuess: (String) -> Unit,
    onNext: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.position, index + 1, total))
            if (remaining != null) Text(stringResource(R.string.remaining, remaining))
            TextButton(onClick = onFinish) { Text(stringResource(R.string.exit)) }
        }
        LinearProgressIndicator(progress = { index.toFloat() / total }, Modifier.fillMaxWidth())
        LocalPhoto(question.answer, Modifier.fillMaxWidth().height(220.dp),
            description = stringResource(R.string.question), onReady = onReady)
        if (guess != null || remaining == 0) {
            val feedback = when (guess) {
                null -> R.string.expired
                question.answer.id -> R.string.correct
                else -> R.string.incorrect
            }
            Text(stringResource(feedback, question.answer.model), style = MaterialTheme.typography.titleMedium)
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (index + 1 == total) R.string.results else R.string.next))
            }
        } else {
            Text(stringResource(R.string.question), style = MaterialTheme.typography.titleMedium)
            val columns = if (remaining == null || question.choices.any { it.model.length > 28 }) 1 else 3
            question.choices.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { choice ->
                        OutlinedButton(
                            onClick = { onGuess(choice.id) },
                            enabled = ready,
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                        ) {
                            Text(
                                choice.model,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun StudyResults(score: Int, total: Int, onFinish: () -> Unit, onReplay: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.complete), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.percentage, score * 100 / total),
            style = MaterialTheme.typography.displayLarge)
        Text(stringResource(R.string.score, score, total))
        Button(onClick = onReplay) { Text(stringResource(R.string.again)) }
        TextButton(onClick = onFinish) { Text(stringResource(R.string.setup)) }
    }
}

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
        previewQuestion, index = 9, total = 10, remaining = 4, ready = true, guess = previewAirliner.id,
        onReady = {}, onFinish = {}, onGuess = {}, onNext = {}
    )
}

@ScreenPreview
@Composable
private fun CardResultsPreview() = PreviewScreen {
    StudyResults(score = 8, total = 10, onFinish = {}, onReplay = {})
}
