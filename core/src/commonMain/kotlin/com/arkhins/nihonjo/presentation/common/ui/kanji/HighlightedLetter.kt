package com.arkhins.nihonjo.presentation.common.ui.kanji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.copyCentered

@Composable
fun HighlightedLetter(
    letter: String,
    onClick: ((String) -> Unit)? = null,
    aspectRatioConstraintOrientation: Orientation = Orientation.Horizontal,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier: Modifier = Modifier
) {

    val constraintModifier = when (aspectRatioConstraintOrientation) {
        Orientation.Vertical -> Modifier.height(IntrinsicSize.Min).aspectRatio(1f, true)
        Orientation.Horizontal -> Modifier.width(IntrinsicSize.Min).aspectRatio(1f)
    }

    Text(
        text = letter,
        fontSize = 28.sp,
        fontFamily = MaterialTheme.japaneseFontFamily,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = constraintModifier
            .then(modifier)
            .clip(RoundedCornerShape(14.dp))
            .aspectRatio(1f, true)
            .background(containerColor)
            .clickable(enabled = onClick != null) { onClick!!(letter) }
            .padding(8.dp)
            .wrapContentSize(unbounded = true),
        style = MaterialTheme.typography.bodyLarge.copyCentered()
    )

}