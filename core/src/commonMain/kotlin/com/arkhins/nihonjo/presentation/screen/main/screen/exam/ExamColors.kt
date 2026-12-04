package com.arkhins.nihonjo.presentation.screen.main.screen.exam

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint

/** Each part of the test has its colour: vocabulary red, grammar amber, reading green, listening violet. */
val ExamSection.tint: StudyTint
    get() = when (this) {
        ExamSection.Vocabulary -> StudyTint.Kanji
        ExamSection.Grammar -> StudyTint.Grammar
        ExamSection.Reading -> StudyTint.Sentences
        ExamSection.Listening -> StudyTint.Dialogue
    }

/** The part's name as a small filled pill in its colour: 文字・語彙. */
@Composable
fun SectionChip(section: ExamSection, modifier: Modifier = Modifier) {
    Text(
        text = section.japanese,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = modifier.clip(CircleShape)
            .background(section.tint.color)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** A thin bar in a part's colour on a quiet track. */
@Composable
fun TintedProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Int = 4) {
    Box(
        modifier = modifier.fillMaxWidth().height(height.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height.dp).clip(CircleShape)
                .background(color)
        )
    }
}
