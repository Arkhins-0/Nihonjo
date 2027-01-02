package com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.ui

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.presentation.common.ExtraListSpacerState
import com.arkhins.nihonjo.presentation.common.ExtraSpacer
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditItemAction
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditItemActionIndicator
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.DeckEditScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.VocabDeckEditListItem

/** A word deck being made or changed: an Add a word row, then its words as cards. */
@Composable
fun VocabDeckEditingUI(
    screenState: ScreenState.VocabDeckEditing,
    extraListSpacerState: ExtraListSpacerState,
    onItemClick: (VocabDeckEditListItem) -> Unit,
    toggleRemoval: (VocabDeckEditListItem) -> Unit,
    editItem: (VocabDeckEditListItem) -> Unit,
    addWord: () -> Unit
) {

    val list = screenState.list.value

    LazyVerticalGrid(
        columns = GridCells.Adaptive(340.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = EditorialMargin - 8.dp)
            .onGloballyPositioned { extraListSpacerState.updateList(it) }
    ) {

        item(span = { GridItemSpan(maxLineSpan) }) {
            // The one main action of the page: a wide block in the words' blue.
            ColorBlock(
                glyph = "語",
                title = "Add a word",
                detail = "Type its kanji, reading and meaning",
                color = StudyTint.Words.block,
                minHeight = 110.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = addWord
            )
        }

        if (list.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EditorialNote(
                    text = "No words yet. Add them here, or with the ＋ beside a word in the dictionary " +
                            "and after a practice once the deck is saved.",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        }

        items(list) { listItem ->
            WordCard(
                item = listItem,
                onClick = { onItemClick(listItem) },
                onEdit = { editItem(listItem) },
                onToggleRemoval = { toggleRemoval(listItem) }
            )
        }

        extraListSpacerState.ExtraSpacer(this)

    }

}

/**
 * A word in the deck as a card, like on the deck page: the reading over the word, the meaning
 * under it, and Edit and Remove at the end. A word set to go is faded and struck through, with
 * Undo in place of Remove.
 */
@Composable
private fun WordCard(
    item: VocabDeckEditListItem,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleRemoval: () -> Unit
) {
    val data = item.resultCardData.value
    val word = data.kanjiReading ?: data.kanaReading
    val reading = data.kanaReading.takeIf { data.kanjiReading != null && it != data.kanjiReading }
    val meaning = item.meaning.collectAsState()
    val removed = item.action.value == DeckEditItemAction.Remove
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = Modifier.fillMaxWidth()
            .plainCard(shape)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f).alpha(if (removed) 0.45f else 1f)) {
            if (reading != null) {
                Text(
                    text = reading,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = word,
                    fontFamily = MaterialTheme.japaneseFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    textDecoration = if (removed) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                DeckEditItemActionIndicator(item.action)
            }
            Crossfade(meaning.value) {
                Text(
                    text = (it as? RefreshableData.Loaded<String>)?.value.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!removed) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onToggleRemoval) {
            Icon(
                imageVector = if (removed) Icons.AutoMirrored.Rounded.Undo else Icons.Rounded.DeleteOutline,
                contentDescription = if (removed) "Keep" else "Remove",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
