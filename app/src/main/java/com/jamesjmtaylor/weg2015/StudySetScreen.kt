package com.jamesjmtaylor.weg2015

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jamesjmtaylor.weg2015.utils.Analytics
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun StudySetScreen(
    deck: List<Question>,
    difficulty: Difficulty,
    onClose: () -> Unit,
    onReplay: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.study)) },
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
                StudyRound(
                    deck = deck,
                    level = difficulty,
                    onFinish = onClose,
                    onReplay = onReplay,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
private fun StudyRound(
    deck: List<Question>,
    level: Difficulty,
    onFinish: () -> Unit,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    if (index == deck.size) {
        val context = LocalContext.current
        val inspecting = LocalInspectionMode.current
        LaunchedEffect(Unit) {
            if (!inspecting) {
                val categories = deck.map { it.answer.domain.name }.distinct().joinToString()
                Analytics.saveQuizResults(context, categories, score, level.seconds)
            }
        }
        StudyResults(score, deck.size, onFinish, onReplay, modifier)
        ReviewPrompt(score, deck.size, onFinish)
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
            ready = ready, guess = guess, onReady = { ready = true },
            onGuess = { if (guess == null && (level.seconds == 0 || remaining > 0)) guess = it },
            onNext = {
                if (guess == question.answer.id) score++
                index++
            },
            modifier = modifier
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
    onGuess: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.position, index + 1, total))
            if (remaining != null) Text(stringResource(R.string.remaining, remaining))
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
            Spacer(Modifier.weight(1f))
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
internal fun StudyResults(
    score: Int,
    total: Int,
    onFinish: () -> Unit,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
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
        onReady = {}, onGuess = {}, onNext = {}
    )
}

@ScreenPreview
@Composable
private fun CardFeedbackPreview() = PreviewScreen {
    StudyCard(
        previewQuestion, index = 9, total = 10, remaining = 4, ready = true, guess = previewAirliner.id,
        onReady = {}, onGuess = {}, onNext = {}
    )
}

@ScreenPreview
@Composable
private fun CardResultsPreview() = PreviewScreen {
    StudyResults(score = 8, total = 10, onFinish = {}, onReplay = {})
}
