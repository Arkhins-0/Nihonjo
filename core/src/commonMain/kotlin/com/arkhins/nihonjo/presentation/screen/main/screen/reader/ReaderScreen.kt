package com.arkhins.nihonjo.presentation.screen.main.screen.reader

import com.arkhins.nihonjo.presentation.common.ui.FuriganaCell
import com.arkhins.nihonjo.presentation.common.ui.FuriganaPart
import com.arkhins.nihonjo.presentation.common.ui.furiganaLayout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.app_data.AppDataRepository
import com.arkhins.nihonjo.core.app_data.data.JapaneseWord
import com.arkhins.nihonjo.core.reader.ReaderPiece
import com.arkhins.nihonjo.core.reader.ReaderSentences
import com.arkhins.nihonjo.core.reader.TextReader
import com.arkhins.nihonjo.core.user_data.database.VocabCardData
import com.arkhins.nihonjo.core.user_data.database.VocabPracticeRepository
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.SoftNote
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.speakText
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.dialog.SaveWordDialog
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.info.toInfoScreenData
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val Example = "今日は朝から雨が降っています。駅まで歩いて行きましたが、傘を忘れてしまいました。" +
        "コンビニで新しい傘を買って、電車に乗りました。"

/** A word tapped in the text: where it is, and the word once it has been found. */
private class Picked(val start: Int, val length: Int, val word: JapaneseWord?, val done: Boolean = false)

/**
 * Read anything: paste Japanese text, then read it with furigana over its kanji words and tap any
 * word, kana words and particles too, to see what it means. Readings come from the dictionary,
 * so a word with several readings shows its most common one. A tapped word can be saved as a card,
 * with the sentence it was in as its example, and on Android the text can come from a photo.
 */
@Composable
fun ReaderScreen(mainNavigationState: MainNavigationState) {
    val appData = koinInject<AppDataRepository>()
    val reader = remember { TextReader(appData) }
    ReaderContent(
        reader = reader,
        onBack = { mainNavigationState.navigateBack() },
        onDetails = { word -> mainNavigationState.navigate(MainDestination.Info(word.toInfoScreenData())) }
    )
}

@Composable
private fun ReaderContent(
    reader: TextReader,
    onBack: () -> Unit,
    onDetails: (JapaneseWord) -> Unit
) {
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var pieces by remember { mutableStateOf<List<ReaderPiece>?>(null) }
    var reading by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var showFurigana by rememberSaveable { mutableStateOf(true) }
    var picked by remember { mutableStateOf<Picked?>(null) }

    // Saving a tapped word as a card, with the sentence it was in.
    val sentences = koinInject<ReaderSentences>()
    val vocabRepository = koinInject<VocabPracticeRepository>()
    var saving by remember { mutableStateOf<Pair<JapaneseWord, String>?>(null) }
    var savedCount by remember { mutableStateOf(0) }
    var inDeck by remember { mutableStateOf(false) }
    val pickedWord = picked?.word
    LaunchedEffect(pickedWord, savedCount) {
        inDeck = pickedWord != null && runCatching {
            vocabRepository.getDecksContainingWord(pickedWord.reading.kanjiReading, pickedWord.reading.kanaReading).isNotEmpty()
        }.getOrDefault(false)
    }

    // Photo text: the text read off a photo fills the box.
    var photoBusy by remember { mutableStateOf(false) }
    var photoNote by remember { mutableStateOf<String?>(null) }
    val photoReader = rememberPhotoTextReader(
        onStart = { photoBusy = true; photoNote = null },
        onDone = { text ->
            photoBusy = false
            photoNote = when {
                text == null -> "Couldn't read that photo. Try another one."
                text.isBlank() -> "No Japanese found in that photo."
                else -> { input = text; null }
            }
        }
    )

    fun startReading() {
        val text = input.trim()
        if (text.isEmpty()) return
        loading = true
        picked = null
        scope.launch {
            pieces = reader.read(text)
            reading = true
            loading = false
        }
    }

    // After the phone turns, the text being read is read again.
    LaunchedEffect(Unit) { if (reading && pieces == null) startReading() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                CourseBackButton { if (reading) { reading = false; picked = null } else onBack() }
                Spacer(Modifier.weight(1f))
                if (reading) {
                    Text(
                        text = "Furigana",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Switch(checked = showFurigana, onCheckedChange = { showFurigana = it }, modifier = Modifier.padding(end = 20.dp))
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                    EditorialHeader(
                        title = "Read",
                        glyph = "読",
                        eyebrow = if (reading) "Tap a word to see what it means" else "Paste any Japanese text",
                        topPadding = 0.dp
                    )
                    val loaded = pieces
                    if (reading && loaded != null) {
                        ReadingText(
                            text = input.trim(),
                            pieces = loaded,
                            showFurigana = showFurigana,
                            picked = picked,
                            onPick = { start, length, piece ->
                                picked = Picked(start, length, null)
                                scope.launch {
                                    val form = piece?.match
                                    val found = if (form != null) {
                                        reader.word(form)
                                    } else {
                                        reader.lookUp(input.trim(), start)?.let { (span, match) ->
                                            picked = Picked(start, span.length, null)
                                            reader.word(match)
                                        }
                                    }
                                    picked = picked?.let { Picked(it.start, it.length, found, done = true) }
                                }
                            }
                        )
                        Spacer(Modifier.height(220.dp))
                    } else {
                        InputArea(
                            text = input,
                            onTextChange = { input = it; photoNote = null },
                            onExample = { input = Example; photoNote = null },
                            photoReader = photoReader,
                            photoBusy = photoBusy,
                            photoNote = photoNote
                        )
                    }
                }
            }

            if (!reading) {
                Box(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
                    if (loading) {
                        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        EditorialStartButton(
                            title = "Read it",
                            detail = if (input.isBlank()) "Paste or type some Japanese first" else "${input.trim().length} characters",
                            enabled = input.isNotBlank(),
                            doneWhenDisabled = false,
                            onClick = { startReading() }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = reading && picked != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            picked?.let { current ->
                WordCard(
                    picked = current,
                    inDeck = inDeck,
                    onDetails = onDetails,
                    onSave = { word ->
                        saving = word to ReaderSentences.around(input.trim(), current.start, current.length)
                    },
                    onClose = { picked = null }
                )
            }
        }
    }

    saving?.let { (word, sentence) ->
        SaveWordDialog(
            cardData = remember(word) {
                VocabCardData(
                    kanjiReading = word.reading.kanjiReading,
                    kanaReading = word.reading.kanaReading,
                    meaning = word.combinedGlossary(),
                    dictionaryId = word.id
                )
            },
            onDismissRequest = { saving = null },
            onSaved = {
                scope.launch {
                    sentences.save(word.reading.kanjiReading, word.reading.kanaReading, sentence)
                    savedCount++
                }
            }
        )
    }
}

/** The box to paste or type into, with Paste, an example to try and, where there is one, Photo text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InputArea(
    text: String,
    onTextChange: (String) -> Unit,
    onExample: () -> Unit,
    photoReader: PhotoTextReader?,
    photoBusy: Boolean,
    photoNote: String?
) {
    val clipboard = LocalClipboardManager.current
    Column {
        Column(Modifier.padding(horizontal = EditorialMargin - 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // The writing area and its actions are one large plain card.
            Column(Modifier.fillMaxWidth().plainCard(RoundedCornerShape(28.dp)).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontSize = 19.sp,
                        lineHeight = 30.sp
                    ),
                    placeholder = { Text("A news story, a message, song lyrics, a page of a book…") },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmallAction("Paste", StudyTint.Words) { clipboard.getText()?.text?.let(onTextChange) }
                    SmallAction("Try an example", StudyTint.Sentences, onClick = onExample)
                    if (text.isNotEmpty()) SmallAction("Clear", StudyTint.Neutral) { onTextChange("") }
                    if (photoReader != null) {
                        // Text off a photo: one from the gallery or one taken now.
                        SmallAction("Photo", StudyTint.Skill, Icons.Rounded.PhotoLibrary, enabled = !photoBusy) { photoReader.pickPhoto() }
                        SmallAction("Camera", StudyTint.Skill, Icons.Rounded.PhotoCamera, enabled = !photoBusy) { photoReader.takePhoto() }
                    }
                }
                if (photoReader != null && photoBusy) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = StudyTint.Skill.color, strokeWidth = 2.dp)
                        Text(
                            text = "Reading the photo…",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (photoReader != null && photoNote != null) SoftNote(photoNote, StudyTint.Kanji)
        }
        EditorialNote(
            "Furigana go over the kanji words and every word can be tapped for its meaning. " +
                    "Readings come from the dictionary, so a word with more than one shows its most common one.",
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

@Composable
private fun SmallAction(
    label: String,
    tint: StudyTint,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptic = rememberHaptic()
    Row(
        modifier = Modifier.clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(enabled = enabled) { haptic(Haptic.Tick); onClick() }
            .padding(start = if (icon != null) 14.dp else 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp).size(18.dp), tint.color)
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * The text as it reads, paragraph by paragraph: each word found with its furigana over it, the
 * rest letter by letter so that any of it can be tapped. The tapped word sits on a soft blue.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingText(
    text: String,
    pieces: List<ReaderPiece>,
    showFurigana: Boolean,
    picked: Picked?,
    onPick: (start: Int, length: Int, piece: ReaderPiece?) -> Unit
) {
    val haptic = rememberHaptic()
    val textStyle = MaterialTheme.typography.titleLarge.copy(
        fontFamily = MaterialTheme.japaneseFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 34.sp
    )
    val annotationStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = MaterialTheme.japaneseFontFamily,
        fontSize = 11.sp
    )
    val highlight = StudyTint.Words.soft

    // Words split into paragraphs at line breaks; a word never spans one.
    val cells = remember(pieces) {
        pieces.flatMap { piece ->
            if (piece.match != null) listOf(Cell(piece.text, piece.start, piece))
            else piece.text.mapIndexed { i, c -> Cell(c.toString(), piece.start + i, null) }
        }
    }
    val paragraphs = remember(cells) {
        val result = mutableListOf(mutableListOf<Cell>())
        cells.forEach { if (it.text == "\n") result += mutableListOf<Cell>() else result.last() += it }
        result.filter { it.isNotEmpty() }
    }

    // Where each part of a paragraph goes: a reading hangs over the kana beside it, in its own
    // word or the next, as far as it needs (the shared furigana layout), never over another reading.
    val measurer = rememberTextMeasurer()
    val places = remember(paragraphs, showFurigana, textStyle, annotationStyle) {
        paragraphs.map { paragraph ->
            val letter = measurer.measure("あ", textStyle).size.width.toFloat()
            val parts = paragraph.flatMap { cell ->
                val furigana = cell.piece?.furigana?.takeIf { showFurigana }
                furigana?.compounds?.map { compound ->
                    FuriganaPart(
                        textWidth = measurer.measure(compound.text, textStyle).size.width.toFloat(),
                        readingWidth = compound.annotation
                            ?.let { measurer.measure(it, annotationStyle, maxLines = 1).size.width.toFloat() }
                    )
                } ?: listOf(FuriganaPart(measurer.measure(cell.text, textStyle).size.width.toFloat()))
            }
            furiganaLayout(parts, edgeRoom = letter * 0.75f, spacing = letter * 0.12f)
        }
    }

    Column(
        modifier = Modifier.padding(horizontal = EditorialMargin),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        paragraphs.forEachIndexed { paragraphIndex, paragraph ->
            val paragraphPlaces = places[paragraphIndex]
            // The first part of each cell in the paragraph's layout.
            val firstParts = paragraph.runningFold(0) { at, cell ->
                at + (cell.piece?.furigana?.takeIf { showFurigana }?.compounds?.size ?: 1)
            }
            FlowRow {
                paragraph.forEachIndexed { cellIndex, cell ->
                    val cellPart = firstParts[cellIndex]
                    val selected = picked != null && cell.start >= picked.start && cell.start < picked.start + picked.length
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        // A shaped background, not a clip: a reading may hang past its word.
                        modifier = Modifier
                            .background(if (selected) highlight else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable(enabled = cell.text.isNotBlank()) {
                                haptic(Haptic.Tick)
                                onPick(cell.start, cell.text.length, cell.piece)
                            }
                    ) {
                        if (showFurigana) {
                            // Readings over the kanji parts only, each over its own kanji.
                            val furigana = cell.piece?.furigana
                            if (furigana != null) {
                                Row {
                                    furigana.compounds.forEachIndexed { i, compound ->
                                        val place = paragraphPlaces.getOrNull(cellPart + i)
                                        FuriganaCell(width = place?.width ?: 0f, shift = place?.shift ?: 0f) {
                                            Text(
                                                text = compound.annotation.orEmpty(),
                                                style = annotationStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(compound.text, style = textStyle)
                                        }
                                    }
                                }
                                return@Column
                            }
                            Text(" ", style = annotationStyle)
                        }
                        Text(cell.text, style = textStyle)
                    }
                }
            }
        }
    }
}

private class Cell(val text: String, val start: Int, val piece: ReaderPiece?)

/**
 * The tapped word on a card at the bottom: the word with its reading, its meanings, Listen, Details
 * and Save (as a card, with the sentence it was in as its example).
 */
@Composable
private fun WordCard(
    picked: Picked,
    inDeck: Boolean,
    onDetails: (JapaneseWord) -> Unit,
    onSave: (JapaneseWord) -> Unit,
    onClose: () -> Unit
) {
    val tint = StudyTint.Words
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(plainCardColor())
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 18.dp)
    ) {
        val word = picked.word
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (word == null) {
                    Text(
                        text = if (picked.done) "Not in the dictionary" else "Looking it up…",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val kanji = word.reading.kanjiReading
                    if (kanji != null) {
                        Text(
                            text = word.reading.kanaReading,
                            fontFamily = MaterialTheme.japaneseFontFamily,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = kanji ?: word.reading.kanaReading,
                        fontFamily = MaterialTheme.japaneseFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp
                    )
                }
            }
            if (word != null) PlayButton(remember(word) { word.speakText() }, tint = tint.color)
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (word != null) {
            Text(
                text = word.glossary.take(4).joinToString("; "),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, end = 12.dp)
            )
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val haptic = rememberHaptic()
                Row(
                    modifier = Modifier.clip(CircleShape)
                        .background(tint.block)
                        .clickable { haptic(Haptic.Tick); onDetails(word) }
                        .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Icon(Icons.Default.ArrowOutward, null, Modifier.padding(start = 4.dp).size(16.dp), Color.White)
                }
                // Save as a card; a word already in a deck can still go into another.
                SmallAction(
                    label = if (inDeck) "In a deck" else "Save",
                    tint = StudyTint.Sentences,
                    icon = if (inDeck) Icons.Rounded.Check else Icons.Rounded.Add
                ) { onSave(word) }
            }
        }
    }
}
