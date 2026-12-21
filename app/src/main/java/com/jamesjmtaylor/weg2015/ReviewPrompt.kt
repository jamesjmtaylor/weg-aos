package com.jamesjmtaylor.weg2015

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.core.net.toUri

internal fun shouldPromptForReview(score: Int, total: Int, previouslyPrompted: Boolean): Boolean =
    total > 0 && score.toLong() * 100 / total > 70 && !previouslyPrompted

@Composable
internal fun ReviewPrompt(score: Int, total: Int, onFinish: () -> Unit) {
    val inspecting = LocalInspectionMode.current
    val context = LocalContext.current
    var visible by rememberSaveable { mutableStateOf(inspecting) }
    LaunchedEffect(Unit) {
        if (inspecting) return@LaunchedEffect
        val preferences = context.getSharedPreferences(context.packageName, Context.MODE_PRIVATE)
        if (shouldPromptForReview(score, total, preferences.getBoolean("ratingPrompted", false))) {
            preferences.edit { putBoolean("ratingPrompted", true) }
            visible = true
        }
    }
    if (visible) {
        val dismiss = {
            visible = false
            onFinish()
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.review_title)) },
            text = { Text(stringResource(R.string.review_message, score * 100 / total)) },
            confirmButton = {
                TextButton(onClick = {
                    if (openReviewPage(context)) dismiss()
                }) {
                    Text(stringResource(R.string.review_open))
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss) { Text(stringResource(R.string.review_decline)) }
            }
        )
    }
}

private fun openReviewPage(context: Context): Boolean {
    val intent = Intent(
        Intent.ACTION_VIEW,
        "https://play.google.com/store/apps/details?id=${context.packageName}".toUri()
    )
    try {
        context.startActivity(Intent(intent).setPackage("com.android.vending"))
    } catch (e: ActivityNotFoundException) {
        Log.i("ReviewPrompt", "Google Play unavailable; opening review page in a browser", e)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.e("ReviewPrompt", "No application can open the review page", e)
            Toast.makeText(context, R.string.review_open_error, Toast.LENGTH_LONG).show()
            return false
        }
    }
    return true
}

@ScreenPreview
@Composable
private fun ReviewPromptPreview() = PreviewScreen {
    StudyResults(score = 8, total = 10, onFinish = {}, onReplay = {})
    ReviewPrompt(score = 8, total = 10, onFinish = {})
}
