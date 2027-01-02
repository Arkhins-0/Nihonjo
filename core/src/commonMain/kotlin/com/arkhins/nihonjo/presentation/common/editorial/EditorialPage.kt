package com.arkhins.nihonjo.presentation.common.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton

/** The widest a page's text runs on tablets and desktop. */
val EditorialPageMaxWidth = 640.dp

/**
 * A pushed page in the app's style: the back chevron, a big title with its kanji
 * printed faint behind it, the content, and optionally one main action at the bottom.
 */
@Composable
fun EditorialPage(
    title: String,
    glyph: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    scrollable: Boolean = true,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        EditorialBackBar(onBack)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.fillMaxHeight().widthIn(max = EditorialPageMaxWidth)
                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            ) {
                EditorialHeader(title = title, glyph = glyph, eyebrow = eyebrow, topPadding = 0.dp)
                content()
                Spacer(Modifier.height(16.dp))
            }
        }
        if (bottomBar != null) {
            Box(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 8.dp, bottom = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(Modifier.widthIn(max = EditorialPageMaxWidth)) { bottomBar() }
            }
        }
    }
}

/** Just the back chevron, for pages that lay out their own header. */
@Composable
fun EditorialBackBar(onBack: () -> Unit) {
    Row(Modifier.padding(start = 4.dp, top = 4.dp)) { CourseBackButton(onBack) }
}

/**
 * Big figures side by side on a soft card, each with its name under it,
 * like a scoreboard: "79 kanji · 680 words · 87 grammar".
 */
@Composable
fun EditorialStatCard(
    stats: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    margin: Dp = EditorialMargin
) {
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = margin)
            .plainCard()
            .padding(vertical = 18.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        stats.forEach { (value, label) ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = value,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
