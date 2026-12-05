package com.arkhins.nihonjo.presentation.screen.main.screen.course.common.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.formationBlocks

/**
 * The scene any point can use: its recipe (Noun + で + Verb) pops in tile by tile, the example
 * builds underneath, and the grammar's own tiles pulse as the sentence completes.
 *
 * Beats: 0 the recipe, 1–3 the sentence, 3 the grammar lands, 3–4 the English.
 */
internal val BuildScene = SceneSpec(
    beats = 4f,
    landing = 3f,
    sentenceFrom = 1f,
    sentenceTo = 3f,
    stageHeight = 110.dp
) { time, input ->
    val blocks = remember(input.point) { recipeBlocks(input.point.formation, input.point.pattern) }
    val pulse = pulse(time.beat(3))
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            val appear = time.span(index.toFloat() / blocks.size, (index + 1f) / blocks.size)
            if (index > 0) {
                Text(
                    text = "+",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.align(Alignment.CenterVertically).graphicsLayer { alpha = appear }
                )
            }
            val grammar = block.firstOrNull()?.isSceneJapanese() == true
            SceneTile(
                text = block,
                tint = StudyTint.Grammar,
                filled = grammar,
                modifier = Modifier.align(Alignment.CenterVertically).graphicsLayer {
                    alpha = appear
                    val scale = (0.6f + 0.4f * appear) * (if (grammar) pulse else 1f)
                    scaleX = scale
                    scaleY = scale
                }
            )
        }
    }
}

/** The recipe's blocks: the first formation line with a "+", else the pattern itself. */
private fun recipeBlocks(formation: List<String>, pattern: String): List<String> =
    formation.firstNotNullOfOrNull { formationBlocks(it) }?.blocks
        ?: listOf(stripFuriganaMarkup(pattern).replace(Regex("\\s*[（(].*?[)）]"), "").trim())

/** A swell and back as [t] goes from 0 to 1: 1, up to 1.18, 1. */
internal fun pulse(t: Float): Float = 1f + 0.18f * sin(PI.toFloat() * t)

/**
 * A word on a rounded tile: solid in the [tint] for the grammar's own words, white with an
 * outline for slots and other words.
 */
@Composable
internal fun SceneTile(
    text: String,
    tint: StudyTint,
    filled: Boolean,
    modifier: Modifier = Modifier,
    fontSize: Int = 16
) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text = text,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = if (text.firstOrNull()?.isSceneJapanese() == true) MaterialTheme.japaneseFontFamily else null,
        color = if (filled) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .background(if (filled) tint.light else MaterialTheme.colorScheme.surfaceContainerLowest, shape)
            .border(1.5.dp, if (filled) tint.light else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

/** Kana, kanji and the marks that go with them. */
internal fun Char.isSceneJapanese(): Boolean =
    this in '぀'..'ヿ' || this in '一'..'鿿' || this in '㐀'..'䶿' ||
            this == '々' || this == 'ー' || this == '〜' || this == '～'
