package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.content.ContentBadge
import com.arkhins.nihonjo.core.content.ContentUpdater
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import org.koin.compose.koinInject

/**
 * "New" (green) or "Updated" (blue) beside an item that came in or changed with a lesson
 * download, until it is opened. Nothing for the rest.
 */
@Composable
fun ContentBadgeChip(id: String, modifier: Modifier = Modifier) {
    val updater = koinInject<ContentUpdater>()
    val badges by updater.badges.collectAsState()
    val badge = badges[id] ?: return
    val tint = if (badge == ContentBadge.New) StudyTint.Sentences else StudyTint.Words
    Text(
        text = badge.label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
        modifier = modifier.clip(CircleShape).background(tint.color).padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
