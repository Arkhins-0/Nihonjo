package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.app_data.Sentence
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.toSpeakText
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.FuriganaText

/**
 * The unit's sentences, one card each, swiped through: read it, hear it, then tap to see what it
 * means. Built only from kanji already met, so every one can be read.
 */
@Composable
fun UnitSentencesDialog(sentences: List<Sentence>, onClose: () -> Unit, onDone: () -> Unit) {
    val haptic = rememberHaptic()
    val pager = rememberPagerState { sentences.size + 1 }
    val scope = rememberCoroutineScope()
    val revealed = remember { mutableStateMapOf<Int, Boolean>() }
    val speech = koinInject<JapaneseSpeech>()
    val green = StudyTint.Sentences.color

    // Each sentence is read aloud when its card comes up.
    LaunchedEffect(pager.currentPage) {
        haptic(Haptic.Tick)
        sentences.getOrNull(pager.currentPage)?.let { speech.autoPlay(it.furigana.toSpeakText()) }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(vertical = 16.dp)) {
            // Close, and a bar a segment a card, filled in green.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "✕", fontSize = 20.sp, color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(6.dp)
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(sentences.size) { i ->
                        Box(
                            Modifier.weight(1f).height(6.dp).clip(CircleShape)
                                .background(if (i <= pager.currentPage) green else MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    }
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                val sentence = sentences.getOrNull(page)
                if (sentence == null) {
                    // The last card: the unit's sentences are read.
                    Column(
                        Modifier.fillMaxSize().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("文", fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 96.sp, fontWeight = FontWeight.Bold, color = green)
                        Text("Sentences read", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Every word in them was one you can read.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    return@HorizontalPager
                }
                val shown = revealed[page] == true
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 22.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(30.dp))
                            .clickable { haptic(Haptic.Tick); revealed[page] = !shown }
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            "SENTENCE ${page + 1} OF ${sentences.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = green
                        )
                        FuriganaText(
                            furiganaString = sentence.furigana,
                            textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = MaterialTheme.japaneseFontFamily)
                        )
                        PlayButton(text = sentence.furigana.toSpeakText(), size = 48.dp, tint = green)
                        AnimatedVisibility(shown) {
                            Text(
                                sentence.translation,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (!shown) {
                            Text(
                                "Tap to see what it means",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "← Swipe for the next one",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
            val last = pager.currentPage >= sentences.size
            Box(
                modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth().heightIn(min = 58.dp).clip(CircleShape)
                    .background(green)
                    .clickable {
                        if (last) { haptic(Haptic.Confirm); onDone() }
                        else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(if (last) "Done" else "Next", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
