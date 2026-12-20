package com.arkhins.nihonjo.presentation.screen.main.features

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.data.DataCategories
import com.arkhins.nihonjo.core.data.DataUpdateState
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.softCard
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import kotlin.math.roundToInt

private class DataSheetContent(
    val glyph: String,
    val title: String,
    val message: String,
    val tint: StudyTint = StudyTint.Skill,
    /** Null: no bar; otherwise how far the download is. */
    val progress: Float? = null,
    val primary: Pair<String, () -> Unit>? = null,
    val secondary: Pair<String, () -> Unit>? = null
)

/**
 * New study data (a data-vN release) must be downloaded before going on: this sheet can't be swiped
 * away. When the download fails (often no connection), the learner can go on with the data the app
 * has; the sheet comes back at the next start.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataUpdateSheet(
    state: DataUpdateState,
    onDownload: () -> Unit,
    onContinueOffline: () -> Unit,
    onRestart: () -> Unit,
    onUpdateApp: () -> Unit
) {
    val haptic = rememberHaptic()
    fun press(action: () -> Unit): () -> Unit = { haptic(Haptic.Press); action() }

    val content = when (state) {
        DataUpdateState.Idle -> return

        is DataUpdateState.Required -> DataSheetContent(
            glyph = "新",
            title = "New study data",
            message = buildString {
                append("New ")
                append(state.categories.joinToString(", ") { DataCategories.label(it) })
                append(" for Nihonjo, ")
                append(megabytes(state.bytes))
                append(". Your progress stays as it is.")
                if (state.notes.isNotBlank()) append("\n\n").append(state.notes)
            },
            primary = "Download now" to press(onDownload)
        )

        is DataUpdateState.Downloading -> DataSheetContent(
            glyph = "受",
            title = "Downloading study data",
            message = "Getting the ${DataCategories.label(state.category)}. Keep the app open, this takes a moment.",
            progress = state.progress.coerceIn(0f, 1f)
        )

        is DataUpdateState.Ready -> DataSheetContent(
            glyph = "完",
            title = "Study data ready",
            message = "Nihonjo starts again to use it. Your progress stays as it is.",
            primary = "Restart Nihonjo" to press(onRestart)
        )

        is DataUpdateState.Failed -> DataSheetContent(
            glyph = "圏",
            title = "Couldn't download",
            message = state.message + " You can go on with the data you have; Nihonjo asks again next time.",
            tint = StudyTint.Kanji,
            primary = "Try again" to press(onDownload),
            secondary = "Go on with the old data" to press(onContinueOffline)
        )

        is DataUpdateState.NeedsNewerApp -> DataSheetContent(
            glyph = "版",
            title = "Update Nihonjo first",
            message = "New study data is out, made for a newer Nihonjo. Update the app, then it downloads the data.",
            primary = "Check for updates" to press(onUpdateApp),
            secondary = "Not now" to press(onContinueOffline)
        )
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden }
    )

    ModalBottomSheet(
        onDismissRequest = {},
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary, width = 32.dp, height = 4.dp)
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = EditorialMargin).padding(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val tint = content.tint
            Column(
                modifier = Modifier.fillMaxWidth()
                    .softCard(tint, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(tint.color),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = content.glyph,
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            color = Color.White
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "STUDY DATA  データ",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = tint.color
                        )
                        Text(
                            text = content.title,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = content.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                content.progress?.let { progress ->
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = tint.color,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = tint.color
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content.primary?.let { (label, action) ->
                    InvertedButton(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
                content.secondary?.let { (label, action) ->
                    OutlinedButton(
                        onClick = action,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, tint.color.copy(alpha = 0.45f))
                    ) {
                        Text(label, fontWeight = FontWeight.Bold, color = tint.color)
                    }
                }
            }
        }
    }
}

private fun megabytes(bytes: Long): String {
    val tenths = (bytes / 100_000.0).roundToInt().coerceAtLeast(1)
    return "${tenths / 10}.${tenths % 10} MB"
}
