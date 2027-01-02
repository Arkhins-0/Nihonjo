package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.StepState
import com.arkhins.nihonjo.presentation.common.editorial.PathStep
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.BlockArt
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import com.arkhins.nihonjo.presentation.common.editorial.tintCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import com.arkhins.nihonjo.presentation.common.editorial.PartTile
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import com.arkhins.nihonjo.presentation.common.editorial.PartCard
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.srs.StudyMemory
import com.arkhins.nihonjo.core.srs.TroubleSpots
import com.arkhins.nihonjo.core.course.DayDialogue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.CourseDashboard
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.KanaPerDay
import com.arkhins.nihonjo.core.course.LevelProgress
import com.arkhins.nihonjo.core.course.ExtraBatch
import com.arkhins.nihonjo.core.course.TodayCards
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.course.HeavyDayMinutes
import com.arkhins.nihonjo.core.course.dailyMinutes
import com.arkhins.nihonjo.core.course.readingWaitsFor
import com.arkhins.nihonjo.core.course.writingDetail
import com.arkhins.nihonjo.core.course.flashcardsDetail
import com.arkhins.nihonjo.core.course.wordQuizDetail
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import com.arkhins.nihonjo.presentation.common.editorial.LevelNode
import com.arkhins.nihonjo.presentation.common.editorial.LevelNodeState
import com.arkhins.nihonjo.presentation.common.editorial.LevelPath
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.ui.WideColumnGap
import com.arkhins.nihonjo.presentation.common.ui.WideLayout
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.countOf
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseFormat

/** One part of the day's study, in the order the Start button runs them. */
private data class StudyPart(
    val glyph: String,
    val title: String,
    val detail: String,
    val hasWork: Boolean,
    /** Not open yet (reading held back until the level is far enough along). */
    val locked: Boolean = false,
    /** Reviews only: having none left doesn't mean anything was studied today. */
    val reviewOnly: Boolean = false,
    /** Its colour: kanji red, words blue, grammar amber… */
    val tint: StudyTint = tintOf(glyph),
    val start: () -> Unit
)

private fun tintOf(glyph: String): StudyTint = when (glyph) {
    "あ", "か" -> StudyTint.Skill
    "書", "字", "自" -> StudyTint.Kanji
    // The word quiz reviews words, so it is blue with them (it used to fall through to grey).
    "語", "単", "問" -> StudyTint.Words
    "文" -> StudyTint.Grammar
    "読" -> StudyTint.Sentences
    else -> StudyTint.Neutral
}

/**
 * The Study tab: where the course stands, one button that opens the next
 * unfinished part of today, and every part listed so any can be picked.
 */
@Composable
fun CourseDashboardUI(
    dashboard: CourseDashboard,
    onEdit: () -> Unit,
    onStop: () -> Unit,
    onStudyMore: () -> Unit,
    onStudyKanji: (TodayCards<String>) -> Unit,
    onStudyKanjiWriting: (TodayCards<String>) -> Unit,
    onStudyVocab: (TodayCards<Long>) -> Unit,
    onStudyVocabReview: (TodayCards<Long>) -> Unit,
    onStudyGrammar: () -> Unit,
    onOpenReading: (passageId: String) -> Unit,
    onOpenGrammarList: (JlptLevel) -> Unit,
    onOpenReadingList: (JlptLevel) -> Unit,
    onOpenExam: () -> Unit = {},
    onOpenListening: () -> Unit = {},
    onOpenDialogue: (DayDialogue) -> Unit = {}
) {
    var showSentences by remember { mutableStateOf(false) }
    val courseManager = koinInject<CourseManager>()
    val scope = rememberCoroutineScope()
    if (showSentences && dashboard.unitSentences.isNotEmpty()) {
        UnitSentencesDialog(
            sentences = dashboard.unitSentences,
            onClose = { showSentences = false },
            onDone = { showSentences = false; scope.launch { courseManager.markSentencesDone() } }
        )
    }
    // Listening is spoken by the phone's own Japanese voices, so it is offered only where they are.
    val speechAvailability by koinInject<JapaneseSpeech>().availability.collectAsState()


    val plan = dashboard.plan
    val level = dashboard.currentLevel

    fun cardsDetail(cards: TodayCards<*>): String = when {
        cards.new.isEmpty() && cards.due.isEmpty() -> "Done for today"
        cards.due.isEmpty() -> "${cards.new.size} new"
        cards.new.isEmpty() -> "${cards.due.size} to review"
        else -> "${cards.new.size} new · ${cards.due.size} to review"
    }

    val reading = dashboard.nextReading
    // Learning by writing: new kanji and kana show their strokes and are written; flashcards
    // review them. Otherwise everything is on flashcards.
    val writes = dashboard.settings.writes
    val kana = dashboard.kana
    val kanaPart = kana?.takeIf { dashboard.kanaStage || it.all.isNotEmpty() }?.let {
        StudyPart(
            glyph = "あ", title = "Kana",
            detail = cardsDetail(it),
            hasWork = it.all.isNotEmpty(),
            start = { if (writes) onStudyKanjiWriting(it) else onStudyKanji(it) }
        )
    }
    val kanaReviewPart = dashboard.kanaReview?.takeIf { it.all.isNotEmpty() }?.let {
        StudyPart(
            glyph = "か", title = "Kana review",
            detail = "${it.due.size} to review",
            hasWork = true,
            reviewOnly = true,
            start = { onStudyKanji(it) }
        )
    }
    val kanjiParts = dashboard.kanjiWriting?.let { writing ->
        listOf(
            // Named for what each does, so the two don't read as the same thing twice: new kanji
            // and those due again are written; the flashcards ask what kanji already written mean.
            StudyPart(
                glyph = "書", title = "Write kanji",
                detail = writingDetail(writing.new.size, writing.due.size),
                hasWork = writing.all.isNotEmpty(),
                start = { onStudyKanjiWriting(writing) }
            ),
            StudyPart(
                glyph = "字", title = "Kanji flashcards",
                detail = flashcardsDetail(dashboard.kanjiRecognition.due.size),
                hasWork = dashboard.kanjiRecognition.all.isNotEmpty(),
                reviewOnly = true,
                start = { onStudyKanji(dashboard.kanjiRecognition) }
            )
        )
    } ?: listOf(
        StudyPart(
            glyph = "字", title = "Kanji",
            detail = cardsDetail(dashboard.kanjiRecognition),
            hasWork = dashboard.kanjiRecognition.all.isNotEmpty(),
            start = { onStudyKanji(dashboard.kanjiRecognition) }
        )
    )
    // Kana first: until every kana has been started, kana is the whole day.
    val parts = if (dashboard.kanaStage) listOfNotNull(kanaPart, kanaReviewPart) else listOfNotNull(
        kanaPart,
        kanaReviewPart,
        *kanjiParts.toTypedArray(),
        StudyPart(
            glyph = "語", title = "Words",
            // The words the kanji open are named, so the unit reads as one thing.
            detail = cardsDetail(dashboard.vocab) + dashboard.unlockedWords.takeIf { it.isNotEmpty() && dashboard.vocab.new.isNotEmpty() }
                ?.let { words -> " · " + words.take(4).joinToString("、") + if (words.size > 4) "…" else "" }.orEmpty(),
            hasWork = dashboard.vocab.all.isNotEmpty(),
            start = { onStudyVocab(dashboard.vocab) }
        ),
        // Words learned on flashcards are reviewed by picking their reading.
        StudyPart(
            glyph = "問", title = "Word quiz",
            detail = wordQuizDetail(dashboard.vocabReview.due.size),
            hasWork = dashboard.vocabReview.all.isNotEmpty(),
            reviewOnly = true,
            start = { onStudyVocabReview(dashboard.vocabReview) }
        ),
        StudyPart(
            glyph = "文", title = "Grammar",
            detail = if (dashboard.grammarNewLeft == 0) "Done for today" else "${dashboard.grammarNewLeft} new",
            hasWork = dashboard.grammarNewLeft > 0,
            start = onStudyGrammar
        ),
        // Decks you made yourself (Library > My decks) come after the course's study.
        dashboard.ownKanji?.let { cards ->
            StudyPart(
                glyph = "自", title = "Your kanji decks",
                detail = cardsDetail(cards),
                hasWork = cards.all.isNotEmpty(),
                start = { onStudyKanji(cards) }
            )
        },
        dashboard.ownVocab?.let { cards ->
            StudyPart(
                glyph = "単", title = "Your word decks",
                detail = cardsDetail(cards),
                hasWork = cards.all.isNotEmpty(),
                start = { onStudyVocab(cards) }
            )
        },
        // Then the day's reading and listening: input last, once the new words are met.
        // A few sentences made only of kanji already met, each asked as the test's first question:
        // how the underlined word with a new kanji is read.
        StudyPart(
            glyph = "句", title = "Sentences",
            detail = if (dashboard.sentencesDoneToday) "Done for today"
            else if (dashboard.unitSentences.any { it.question != null })
                "${countOf(dashboard.unitSentences.size, "sentence")} · read the underlined word"
            else "${countOf(dashboard.unitSentences.size, "sentence")} with your kanji",
            hasWork = dashboard.unitSentences.isNotEmpty(),
            tint = StudyTint.Sentences,
            start = { showSentences = true }
        ).takeIf { dashboard.unitSentences.isNotEmpty() || dashboard.sentencesDoneToday },
        StudyPart(
            glyph = "読", title = "Reading",
            detail = when {
                dashboard.readingDoneToday -> "Done for today"
                dashboard.readingKanjiToGo != null -> readingWaitsFor(dashboard.readingKanjiToGo)
                reading == null -> "All passages read"
                // More than one today: how many, so "Done" doesn't come after the first.
                dashboard.readingLeftToday > 1 -> "${dashboard.readingLeftToday} passages today · ${reading.first.label} · " +
                        stripFuriganaMarkup(reading.second.title)
                else -> "${reading.first.label} · ${stripFuriganaMarkup(reading.second.title)}"
            },
            hasWork = !dashboard.readingDoneToday && reading != null,
            locked = !dashboard.readingDoneToday && dashboard.readingKanjiToGo != null,
            start = { reading?.let { onOpenReading(it.second.id) } }
        ),
        // The day's conversation, when the phone has a voice to say it.
        dashboard.dialogue?.takeIf { speechAvailability == SpeechAvailability.Ready }?.let { dialogue ->
            StudyPart(
                glyph = "話", title = "Dialogue",
                detail = if (dialogue.doneToday) "Done for today" else dialogue.about,
                hasWork = !dialogue.doneToday,
                tint = StudyTint.Dialogue,
                // It counts as done once its questions are answered, not when it is opened.
                start = { onOpenDialogue(dialogue) }
            )
        }
    )
    val next = parts.firstOrNull { it.hasWork }
    val partsLeft = parts.count { it.hasWork }
    // Something was finished today (a part still locked doesn't count), so the button says Continue.
    val anyDone = parts.any { !it.hasWork && !it.locked && !it.reviewOnly }

    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

    // The moments of the day: words opened once the kanji are learned, and the day done.
    // Kept across trips to a lesson and back, so they show on coming back to Study.
    // The day each moment was set for: one left from an earlier day doesn't show.
    var kanjiPendingDay by rememberSaveable { mutableStateOf<String?>(null) }
    var dayPendingDay by rememberSaveable { mutableStateOf<String?>(null) }
    val todayKey = today.toString()
    val moments = remember { mutableStateListOf<UnitMoment>() }
    val kanjiLeft = dashboard.unitKanji.isNotEmpty()
    LaunchedEffect(kanjiLeft) {
        if (kanjiLeft) kanjiPendingDay = todayKey
        else if (kanjiPendingDay != null) {
            val pendingToday = kanjiPendingDay == todayKey
            kanjiPendingDay = null
            if (!pendingToday) return@LaunchedEffect
            if (dashboard.unlockedWords.isNotEmpty()) moments.add(UnitMoment.Unlocked(dashboard.unlockedWords))
        }
    }
    val dayDone = next == null && anyDone
    LaunchedEffect(dayDone) {
        if (!dayDone) dayPendingDay = todayKey
        else if (dayPendingDay != null) {
            val pendingToday = dayPendingDay == todayKey
            dayPendingDay = null
            if (!pendingToday) return@LaunchedEffect
            moments.add(
                UnitMoment.DayDone(
                    streak = dashboard.streak.coerceAtLeast(1),
                    wordsOpened = dashboard.unlockedWords.size,
                    paceLine = plan.finishDate?.takeIf { !plan.ownPace && !plan.allStarted }
                        ?.let { "At this pace ${dashboard.target.label} is learned by ${it.courseFormat()}." }
                        ?: plan.takeIf { it.ownPace }?.let { "At this pace about ${countOf(it.daysLeft, "day")} to go." },
                    canStudyMore = dashboard.nextExtraBatch != null
                )
            )
        }
    }
    // The level being learned moved on: the one before it is done.
    var lastLevel by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(dashboard.currentLevel) {
        val previous = lastLevel?.let { name -> JlptLevel.entries.firstOrNull { it.name == name } }
        lastLevel = dashboard.currentLevel.name
        if (previous != null && dashboard.currentLevel.number < previous.number) {
            val done = dashboard.levels.firstOrNull { it.level == previous }
            moments.add(
                0,
                UnitMoment.LevelDone(
                    level = previous.label,
                    next = dashboard.currentLevel.label,
                    kanji = done?.kanjiTotal ?: 0,
                    words = done?.vocabLearned ?: 0
                )
            )
        }
    }
    moments.firstOrNull()?.let { moment ->
        UnitMomentDialog(moment, onDismiss = { moments.removeAt(0) }, onStudyMore = onStudyMore)
    }

    // Today's section names the unit's kanji while they are still to learn.
    val todayTitle = dashboard.unitKanji.takeIf { it.isNotEmpty() }
        ?.let { "Today · " + it.take(5).joinToString(" ") + if (it.size > 5) "…" else "" } ?: "Today"

    // The page in blocks, so a phone stacks them and a desktop window sets them in two columns.
    val header: @Composable () -> Unit = {
        EditorialHeader(
            title = "Study", glyph = "学習", eyebrow = today.courseFormat(),
            // A streak worth showing: two days or more in a row.
            badge = dashboard.streak.takeIf { it >= 2 }?.let { "連 $it days" }
        )
    }

    // Parts with nothing to do today ("Nothing to review now") are left out.
    val shownParts = parts.filterNot { it.reviewOnly && !it.hasWork && !it.locked }
    val partsDone = shownParts.count { !it.hasWork && !it.locked }
    val partsOpen = shownParts.count { !it.locked }

    // The goal: the level, the days left in the level's colour, and the path of levels.
    val standfirst: @Composable () -> Unit = {
        val goalTint = levelTint(dashboard.target.label)
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = EditorialMargin - 8.dp)
                .padding(top = 10.dp)
                .plainCard(RoundedCornerShape(28.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "GOAL",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = "JLPT ${dashboard.target.label}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${plan.daysLeft}",
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = goalTint.color
                    )
                    Text(
                        text = when {
                            plan.ownPace -> if (plan.daysLeft == 1) "day left at your pace" else "days left at your pace"
                            dashboard.settings.ownDeadline -> if (plan.daysLeft == 1) "day to your date" else "days to your date"
                            plan.daysLeft == 1 -> "day to the exam"
                            else -> "days to the exam"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            // A level opens its kanji, words and grammar.
            LevelPath(
                nodes = dashboard.levels.map { it.toNode(level) },
                margins = false,
                onClick = { index -> onOpenGrammarList(dashboard.levels[index].level) }
            )
        }
    }

    // Today in one solid block: what comes next, how much is left, Start, and a ring for the day.
    val startBlock: @Composable () -> Unit = {
        val extraBatch = dashboard.nextExtraBatch
        val unitKanji = dashboard.unitKanji.takeIf { it.isNotEmpty() }
            ?.let { it.take(5).joinToString(" ") + if (it.size > 5) "…" else "" }
        HeroBlock(
            color = accentBlockColor(),
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp),
            onClick = when {
                next != null -> next.start
                extraBatch != null -> onStudyMore
                else -> null
            }
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    BlockEyebrow(if (unitKanji != null) "Today · $unitKanji" else "Today")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            next != null -> next.title
                            extraBatch != null -> "Plan done"
                            else -> "All done"
                        },
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            next != null && partsLeft == 1 -> next.detail
                            next != null -> "${next.detail} · ${countOf(partsLeft, "part")} left"
                            extraBatch != null ->
                                if (dashboard.extraBatchesToday == 0) "Keep going to get ahead: ${extraBatch.describe()}"
                                else "${countOf(dashboard.extraBatchesToday, "extra day")} done today. One more? ${extraBatch.describe()}"
                            else -> "Come back tomorrow for your reviews"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                ProgressRing(
                    fraction = if (partsOpen == 0) 1f else partsDone.toFloat() / partsOpen,
                    color = Color.White,
                    track = Color.White.copy(alpha = 0.24f)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$partsDone/$partsOpen",
                            fontSize = 18.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "parts",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }
            }
            if (next != null || extraBatch != null) {
                Spacer(Modifier.height(18.dp))
                HeroPill(
                    text = when {
                        next == null -> "Study more"
                        anyDone -> "Continue"
                        else -> "Start"
                    }
                )
            }
        }
    }

    fun stateOf(part: StudyPart): TileState = when {
        part.locked -> TileState.Locked
        part.hasWork -> TileState.Open
        // No reviews due isn't something done today: no tick.
        part.reviewOnly -> TileState.Open
        else -> TileState.Done
    }

    // One part of the day as a step on the path: the next one is a solid block in its colour,
    // the others are plain rows, ticked once done.
    val partStep: @Composable (Int, StudyPart, List<StudyPart>) -> Unit = { index, part, all ->
        val state = stateOf(part)
        val isNext = part === next
        PathStep(
            number = index + 1,
            state = when {
                state == TileState.Locked -> StepState.Locked
                state == TileState.Done -> StepState.Done
                isNext -> StepState.Next
                else -> StepState.Ahead
            },
            color = part.tint.block,
            first = index == 0,
            last = index == all.lastIndex
        ) {
            if (isNext) {
                NextPartBlock(part.glyph, part.title, part.detail, part.tint.block, part.start)
            } else {
                PartStepRow(part.glyph, part.title, part.detail, part.tint, state, if (part.hasWork) part.start else null)
            }
        }
    }

    val readingLeft = dashboard.levels.firstOrNull { it.level == level }
        ?.let { it.readingTotal - it.readingDone }?.coerceAtLeast(0) ?: 0
    val paceNote: @Composable () -> Unit = {
        Spacer(Modifier.height(4.dp))
        EditorialNote(
            if (dashboard.kanaStage) {
                "Kana comes first: about $KanaPerDay new kana a day, " +
                        (if (writes) "each written from its strokes before it is asked. " else "each taught before it is asked. ") +
                        "Kanji, words, grammar and reading open when every kana has been started."
            } else if (plan.examReached) {
                "Exam day has come, so no new material is added. Reviews carry on. " +
                        "To keep learning, choose your next exam date with Change level or date below."
            } else if (dashboard.catchUp != null) {
                "Catch-up day: ${countOf(dashboard.catchUp.reviews, "review")} are waiting, so nothing new is added today. " +
                        "New cards come back once fewer than ${dashboard.catchUp.resumesBelow} are left: " +
                        "a pile of reviews only grows when new cards are added on top."
            } else if (plan.behindSchedule) {
                "The planned finish date has passed, so new material now runs up to the exam. " +
                        "A later exam date or a lower level makes the days lighter."
            } else if (plan.allStarted) {
                "Every level is started. Until the exam the days are for review."
            } else if (dashboard.extraBatchesToday > 0) {
                "You studied ${countOf(dashboard.extraBatchesToday, "extra day")} today. The pace is worked out " +
                        "again tomorrow from what is left, so the days after get lighter."
            } else if (plan.heldByDailyMost && plan.projectedFinish != null) {
                "Your daily most holds the pace: at it, everything is learned by " +
                        "${plan.projectedFinish.courseFormat()}, after " +
                        "${if (dashboard.settings.ownDeadline) "your date" else "the planned finish"}. " +
                        "A higher daily most or a later date in Change level or date catches up."
            } else if (plan.kanjiPerDay + plan.vocabPerDay + plan.grammarPerDay == 0 && readingLeft > 0) {
                "${level.label} is learned apart from ${countOf(readingLeft, "reading passage")}. " +
                        "Read them, a few a day: the next level starts once every one is read."
            } else {
                // Each new card brings reviews: say what the pace costs a day once they build up.
                val minutes = dailyMinutes(plan.kanjiPerDay * (if (writes) 2 else 1) + plan.vocabPerDay + plan.grammarPerDay)
                "${level.label} in ${countOf(plan.levelDaysLeft, "day")}: about ${plan.kanjiPerDay} kanji, " +
                        "${countOf(plan.vocabPerDay, "word")} and ${countOf(plan.grammarPerDay, "grammar point")} a day, " +
                        "about $minutes minutes once reviews build up." +
                        if (minutes > HeavyDayMinutes) " A later exam date or a slower pace makes the days lighter." else ""
            }
        )
    }

    val levelRow: @Composable (LevelProgress) -> Unit = { progress ->
        val node = progress.toNode(level)
        PartCard(
            glyph = progress.level.label,
            tint = levelTint(progress.level.label),
            progress = if (node.state == LevelNodeState.Locked) null else node.fraction,
            title = when (node.state) {
                LevelNodeState.Done -> "${progress.level.label} finished"
                LevelNodeState.Current -> "${progress.level.label} in progress"
                LevelNodeState.Locked -> "${progress.level.label}"
            },
            detail = if (node.state == LevelNodeState.Locked) {
                "Opens when the level before it is done"
            } else {
                "${progress.kanjiStarted}/${progress.kanjiTotal} kanji · " +
                        "${progress.vocabStarted}/${progress.vocabTotal} words · " +
                        "${progress.grammarLearned}/${progress.grammarTotal} grammar · " +
                        "${progress.readingDone}/${progress.readingTotal} reading"
            },
            state = when (node.state) {
                LevelNodeState.Done -> TileState.Done
                LevelNodeState.Current -> TileState.Open
                LevelNodeState.Locked -> TileState.Locked
            },
            onClick = { onOpenGrammarList(progress.level) }
        )
    }

    WideLayout { wide ->
        if (wide) {
            // Desktop: today and the goal on the left, today's path and the levels on the right.
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                header()
                Row(horizontalArrangement = Arrangement.spacedBy(WideColumnGap)) {
                    Column(Modifier.weight(1f)) {
                        startBlock()
                        standfirst()
                        paceNote()
                    }
                    Column(Modifier.weight(1f)) {
                        EditorialSection(todayTitle, "今日")
                        parts.forEachIndexed { index, part -> partStep(index, part, parts) }
                        EditorialSection("Levels", "級")
                        dashboard.levels.forEach { progress -> levelRow(progress) }
                    }
                }
            }
        } else {
            val listState = rememberLazyListState()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item { header() }
                    item { startBlock() }
                    item { standfirst() }
                    item { EditorialSection("Today's path", "今日") }
                    // Today's parts in the order Start runs them, as steps down a path.
                    shownParts.forEachIndexed { index, part ->
                        item(key = "part-${part.glyph}-${part.title}") { partStep(index, part, shownParts) }
                    }
                    item { paceNote() }
                }
            }
        }
    }
}

/** The next part of the day on the path: a solid block in its colour, with its kanji and an arrow. */
@Composable
internal fun NextPartBlock(glyph: String, title: String, detail: String, color: Color, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(color)
            .clickable { haptic(Haptic.Press); onClick() }
    ) {
        BlockArt(glyph, fontSize = 96.sp, alpha = 0.18f)
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                BlockEyebrow("Next")
                Text(
                    text = title,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(22.dp), color) }
        }
    }
}

/** A part of the day on the path that isn't the next one: a plain row with its kanji in its colour. */
@Composable
internal fun PartStepRow(
    glyph: String,
    title: String,
    detail: String,
    tint: StudyTint,
    state: TileState,
    onClick: (() -> Unit)?
) {
    val haptic = rememberHaptic()
    val locked = state == TileState.Locked
    Row(
        modifier = Modifier.fillMaxWidth()
            .alpha(if (state == TileState.Done) 0.55f else 1f)
            .plainCard(RoundedCornerShape(22.dp))
            .then(if (onClick != null && !locked) Modifier.clickable { haptic(Haptic.Tick); onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (locked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = glyph,
            fontFamily = MaterialTheme.japaneseFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            maxLines = 1,
            softWrap = false,
            color = if (locked) MaterialTheme.colorScheme.outline else tint.color
        )
    }
}

/** "+4 kanji · +29 words · +4 grammar · about 66 more reviews this week" */
private fun ExtraBatch.describe(): String {
    val parts = listOfNotNull(
        "+$kanji kanji".takeIf { kanji > 0 },
        "+${countOf(words, "word")}".takeIf { words > 0 },
        "+$grammar grammar".takeIf { grammar > 0 }
    ).ifEmpty { listOf("Next reading passage") }
    val reviews = if (reviewsThisWeek > 0) " · about $reviewsThisWeek more reviews this week" else ""
    return parts.joinToString(" · ") + reviews
}

private fun LevelProgress.toNode(current: JlptLevel): LevelNode {
    // Reading is part of the level, as on Progress: a level is done once its passages are read too.
    val total = kanjiTotal + vocabTotal + grammarTotal + readingTotal
    val started = kanjiLearned + vocabLearned + grammarLearned + readingDone
    val fraction = if (total == 0) 0f else started.toFloat() / total
    val state = when {
        fraction >= 1f -> LevelNodeState.Done
        // The current level, and an easier one with passages still to read, show how far they are.
        level == current || level.number > current.number -> LevelNodeState.Current
        else -> LevelNodeState.Locked
    }
    return LevelNode(level.label, state, fraction)
}
