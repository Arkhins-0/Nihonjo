package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint

// region Topic: は, が and も

/**
 * The three little words of N5, each with its own picture, labelled with the example's own words:
 *
 * - `topic` (は): the topic card gets the は tag, and an arrow goes to what is said about it.
 * - `subject` (が): a marker comes down on one card, "this one", the new news; then what it did.
 * - `also` (も): someone else with the same thing said about them, faint; then the も card joins
 *   them and the same words land for it too.
 *
 * Beats: 0 the first card, 1 the grammar's tile, 2 what is said lands, 3–4.5 the sentence.
 */
internal val TopicScene = SceneSpec(
    beats = 5f,
    landing = 2f,
    sentenceFrom = 3f,
    sentenceTo = 4.5f,
    stageHeight = 140.dp,
    caption = { input ->
        when (input.param("kind")) {
            "subject" -> "this one, not another: the new news"
            "also" -> "the same goes for this one too"
            else -> "as for this, here is what we say"
        }
    }
) { time, input ->
    when (input.param("kind")) {
        "subject" -> SubjectShape(time, input)
        "also" -> AlsoShape(time, input)
        else -> TopicShape(time, input)
    }
}

@Composable
private fun BoxScope.TopicShape(time: SceneTime, input: SceneInput) {
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SideColumn("the topic", time.eased(0)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ClauseCard(input.sideA(), MaterialTheme.colorScheme.outline, Modifier.pop(time.eased(0)))
                SceneTile(short(input.grammarLabel, 3), SceneTint, filled = true, fontSize = 16, modifier = Modifier.pop(time.eased(1)))
            }
        }
        LinkArrow(
            progress = time.span(1.3f, 2f),
            color = SceneTint.color,
            width = 40.dp,
            modifier = Modifier.padding(bottom = ArrowLift)
        )
        SideColumn("what we say", time.eased(2)) {
            ClauseCard(input.sideB(), StudyTint.Words.color, Modifier.pop(time.eased(2)).pulsing(time.beat(2)))
        }
    }
}

@Composable
private fun BoxScope.SubjectShape(time: SceneTime, input: SceneInput) {
    val marker = SceneTint.color
    Row(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SideColumn("this one", time.eased(1)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // A marker coming down onto the card: this one.
                Canvas(Modifier.size(22.dp, 16.dp).graphicsLayer {
                    alpha = time.eased(1)
                    translationY = (1f - time.eased(1)) * -14.dp.toPx()
                }) {
                    val tri = Path().apply {
                        moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close()
                    }
                    drawPath(tri, marker)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ClauseCard(input.sideA(), marker, Modifier.pop(time.eased(0)).pulsing(time.beat(1)))
                    SceneTile(short(input.grammarLabel, 3), SceneTint, filled = true, fontSize = 16, modifier = Modifier.pop(time.eased(1)))
                }
            }
        }
        LinkArrow(
            progress = time.span(1.3f, 2f),
            color = marker,
            width = 40.dp,
            modifier = Modifier.padding(bottom = ArrowLift)
        )
        SideColumn("what happened", time.eased(2)) {
            ClauseCard(input.sideB(), StudyTint.Words.color, Modifier.pop(time.eased(2)))
        }
    }
}

@Composable
private fun BoxScope.AlsoShape(time: SceneTime, input: SceneInput) {
    val said = input.sideB()
    // Someone named before も (田中さんは先生です。山本さんも…), else just "the others".
    val other = input.nounBefore('は')?.let { SceneWord(it, null) } ?: SceneWord("ほかの人", "the others")
    val faint = MaterialTheme.colorScheme.outline
    Column(
        modifier = Modifier.align(Alignment.Center).padding(end = 22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.graphicsLayer { alpha = 0.55f * time.eased(0) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ClauseCard(other, faint, dashed = true)
            LinkArrow(progress = time.eased(0), color = faint, width = 32.dp)
            ClauseCard(said, faint, dashed = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ClauseCard(input.sideA(), MaterialTheme.colorScheme.outline, Modifier.pop(time.eased(1)))
                SceneTile(short(input.grammarLabel, 3), SceneTint, filled = true, fontSize = 16, modifier = Modifier.pop(time.eased(1)))
            }
            LinkArrow(progress = time.span(1.3f, 2f), color = SceneTint.color, width = 32.dp)
            ClauseCard(said, StudyTint.Sentences.color, Modifier.pop(time.eased(2)).pulsing(time.beat(2)))
        }
        SceneCaption("the same, too", Modifier.padding(start = 4.dp).graphicsLayer { alpha = time.eased(2) })
    }
}

// endregion
