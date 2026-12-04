package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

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
import com.arkhins.nihonjo.presentation.common.editorial.SwipeUpHint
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
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import com.arkhins.nihonjo.core.listening.PackState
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
    "語", "単" -> StudyTint.Words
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
    onStudyGrammar: () -> Unit,
    onOpenReading: (passageId: String) -> Unit,
    onOpenGrammarList: (JlptLevel) -> Unit,
    onOpenReadingList: (JlptLevel) -> Unit,
    onOpenExam: () -> Unit = {},
    onOpenListening: () -> Unit = {},
    onOpenDialogue: (DayDialogue) -> Unit = {}
) {
    var confirmStop by remember { mutableStateOf(false) }
    var showSentences by remember { mutableStateOf(false) }
    // Trouble spots come from the review history: read again whenever the day's cards change.
    val studyMemory = koinInject<StudyMemory>()
    var troubleSpots by remember { mutableStateOf<TroubleSpots?>(null) }
    LaunchedEffect(dashboard) { troubleSpots = studyMemory.troubleSpots() }
    val courseManager = koinInject<CourseManager>()
    val scope = rememberCoroutineScope()
    if (showSentences && dashboard.unitSentences.isNotEmpty()) {
        UnitSentencesDialog(
            sentences = dashboard.unitSentences,
            onClose = { showSentences = false },
            onDone = { showSentences = false; scope.launch { courseManager.markSentencesDone() } }
        )
    }
    // Listening is spoken by the device's Japanese voice. Where there is none, it is offered
    // only if there are recorded voices to download.
    val speechAvailability by koinInject<JapaneseSpeech>().availability.collectAsState()
    val recordings = koinInject<ListeningRecordings>()
    LaunchedEffect(recordings) { recordings.load() }
    val recordedLevels by recordings.packs.collectAsState()

    if (confirmStop) {
        PullUpAlert(
            title = "Stop the course?",
            message = "Your decks and progress stay. You can start again any time.",
            confirmLabel = "Stop the course",
            onConfirm = { confirmStop = false; onStop() },
            dismissLabel = "Keep going",
            onDismiss = { confirmStop = false },
            destructive = true
        )
    }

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
            StudyPart(
                glyph = "書", title = "Kanji",
                detail = cardsDetail(writing),
                hasWork = writing.all.isNotEmpty(),
                start = { onStudyKanjiWriting(writing) }
            ),
            StudyPart(
                glyph = "字", title = "Kanji review",
                detail = dashboard.kanjiRecognition.due.size.let { if (it == 0) "Nothing to review now" else "${it} to review" },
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
        StudyPart(
            glyph = "文", title = "Grammar",
            detail = when {
                dashboard.grammarNewLeft + dashboard.grammarDue == 0 -> "Done for today"
                dashboard.grammarDue == 0 -> "${dashboard.grammarNewLeft} new"
                dashboard.grammarNewLeft == 0 -> "${dashboard.grammarDue} to review"
                else -> "${dashboard.grammarNewLeft} new · ${dashboard.grammarDue} to review"
            },
            hasWork = dashboard.grammarNewLeft + dashboard.grammarDue > 0,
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
        // A few sentences made only of kanji already met: the unit's words in use.
        StudyPart(
            glyph = "句", title = "Sentences",
            detail = if (dashboard.sentencesDoneToday) "Done for today"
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
                else -> "${reading.first.label} · ${stripFuriganaMarkup(reading.second.title)}"
            },
            hasWork = !dashboard.readingDoneToday && reading != null,
            locked = !dashboard.readingDoneToday && dashboard.readingKanjiToGo != null,
            start = { reading?.let { onOpenReading(it.second.id) } }
        ),
        // The day's conversation, when there is a voice to say it: the device's, or a recorded pack.
        dashboard.dialogue?.takeIf {
            speechAvailability == SpeechAvailability.Ready || recordedLevels[it.level] is PackState.Installed
        }?.let { dialogue ->
            StudyPart(
                glyph = "話", title = "Dialogue",
                detail = if (dialogue.doneToday) "Done for today" else dialogue.about,
                hasWork = !dialogue.doneToday,
                tint = StudyTint.Dialogue,
                start = { scope.launch { courseManager.markDialogueDone(); onOpenDialogue(dialogue) } }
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
    moments.firstOrNull()?.let { moment ->
        UnitMomentDialog(moment, onDismiss = { moments.removeAt(0) }, onStudyMore = onStudyMore)
    }

    // Today's section names the unit's kanji while they are still to learn.
    val todayTitle = dashboard.unitKanji.takeIf { it.isNotEmpty() }
        ?.let { "Today · " + it.take(5).joinToString(" ") + if (it.size > 5) "…" else "" } ?: "Today"

    // The page in blocks, so a phone stacks them and a desktop window sets them in two columns.
    val header: @Composable () -> Unit = {
        EditorialHeader(
            title = "Study", glyph = "学", eyebrow = today.courseFormat(),
            // A streak worth showing: two days or more in a row.
            badge = dashboard.streak.takeIf { it >= 2 }?.let { "連 $it days" }
        )
    }

    // Level and countdown, set like a magazine standfirst.
    val standfirst: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = EditorialMargin),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "JLPT ${dashboard.target.label}",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${plan.daysLeft}",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = when {
                    plan.ownPace -> if (plan.daysLeft == 1) " day left at your pace" else " days left at your pace"
                    plan.daysLeft == 1 -> " day to the exam"
                    else -> " days to the exam"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        LevelPath(dashboard.levels.map { it.toNode(level) })
        Spacer(Modifier.height(28.dp))
    }

    val startBlock: @Composable () -> Unit = {
        val extraBatch = dashboard.nextExtraBatch
        when {
            next != null -> EditorialStartButton(
                title = if (anyDone) "Continue" else "Start",
                detail = when {
                    partsLeft == 1 -> "${next.title} · ${next.detail}"
                    else -> "${next.title} next · ${countOf(partsLeft, "part")} left"
                },
                onClick = { next.start() }
            )

            // Today's plan is done: offer another day's worth, which lightens the days after.
            extraBatch != null -> {
                EditorialNote(
                    if (dashboard.extraBatchesToday == 0) "Today's plan is done. Keep going to get ahead:"
                    else "${countOf(dashboard.extraBatchesToday, "extra day")} done today. One more?"
                )
                Spacer(Modifier.height(8.dp))
                EditorialStartButton(
                    title = "Study more",
                    detail = extraBatch.describe(),
                    onClick = onStudyMore
                )
            }

            else -> EditorialStartButton(
                title = "All done for today",
                detail = "Come back tomorrow for your reviews",
                onClick = {},
                enabled = false
            )
        }
    }

    val partRow: @Composable (StudyPart) -> Unit = { part ->
        PartCard(
            glyph = part.glyph,
            title = part.title,
            detail = part.detail,
            tint = part.tint,
            state = when {
                part.locked -> TileState.Locked
                part.hasWork -> TileState.Open
                // No reviews due isn't something done today: no tick.
                part.reviewOnly -> TileState.Open
                else -> TileState.Done
            },
            onClick = if (part.hasWork) part.start else null
        )
    }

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
            } else {
                // Each new card brings reviews: say what the pace costs a day once they build up.
                val minutes = dailyMinutes(plan.kanjiPerDay * (if (writes) 2 else 1) + plan.vocabPerDay + plan.grammarPerDay)
                "New material comes from ${level.label} only. About ${plan.kanjiPerDay} kanji, " +
                        "${countOf(plan.vocabPerDay, "word")} and ${countOf(plan.grammarPerDay, "grammar point")} " +
                        "a day finish it in ${countOf(plan.levelDaysLeft, "day")}. Reviews cover every level you have started. " +
                        "Once they build up, that is about $minutes minutes a day." +
                        if (minutes > HeavyDayMinutes) " That is a lot to keep up every day: a later exam date or a slower pace makes the days lighter." else ""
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
                        "${progress.grammarLearned}/${progress.grammarTotal} grammar"
            },
            state = when (node.state) {
                LevelNodeState.Done -> TileState.Done
                LevelNodeState.Current -> TileState.Open
                LevelNodeState.Locked -> TileState.Locked
            },
            onClick = { onOpenGrammarList(progress.level) }
        )
    }

    val voicesCard: @Composable () -> Unit = {
        // The level's real voices: two-person conversations at the test's speed, offered right
        // under today's parts, by the dialogue they're for.
        when (val pack = recordedLevels[level]) {
            is PackState.Offered -> PartCard(
                glyph = "声",
                tint = StudyTint.Dialogue,
                title = "Real voices for ${level.label}",
                detail = (if (pack.failed) "The download stopped: tap to try again. " else "") +
                        "Conversations with two voices at the test's ${level.label} speed · ${(pack.bytes + 500_000) / 1_000_000} MB",
                onClick = { recordings.download(level) }
            )

            is PackState.Downloading -> PartCard(
                glyph = "声",
                tint = StudyTint.Dialogue,
                title = "Getting the ${level.label} voices",
                detail = "${pack.percent}% · tap to stop, it goes on from here next time",
                progress = pack.percent / 100f,
                onClick = { recordings.cancel(level) }
            )

            else -> Unit
        }
    }

    val examBlock: @Composable () -> Unit = {
        // What keeps being answered "Again": practised on its own, the most missed first.
        val spots = troubleSpots
        if (spots != null && spots.count > 0) {
            EditorialSection("Trouble spots", "弱")
            val letters = spots.letters.values.flatten().distinctBy { it.key.itemKey }
            if (letters.isNotEmpty()) PartCard(
                glyph = letters.first().key.itemKey,
                tint = StudyTint.Kanji,
                title = "Kanji you keep missing",
                detail = countOf(letters.size, "kanji", "kanji") + " · " +
                        letters.take(6).joinToString(" ") { it.key.itemKey },
                onClick = { onStudyKanji(TodayCards(new = emptyList(), due = letters.map { it.key.itemKey to it.deckId })) }
            )
            if (spots.words.isNotEmpty()) PartCard(
                glyph = "語",
                tint = StudyTint.Words,
                title = "Words you keep missing",
                detail = countOf(spots.words.size, "word") + " · " +
                        spots.words.take(4).mapNotNull { it.word?.data?.let { d -> d.kanjiReading ?: d.kanaReading } }.joinToString("、"),
                onClick = { onStudyVocab(TodayCards(new = emptyList(), due = spots.words.mapNotNull { s -> s.word?.let { it.cardId to it.deckId } })) }
            )
        }
        EditorialSection("Test yourself", "試験")
        PartCard(
            glyph = "試",
            tint = StudyTint.Kanji,
            title = "Take a test",
            detail = "A JLPT-style mock exam or your own test, with a score and pass or fail",
            onClick = onOpenExam
        )
        if (speechAvailability != SpeechAvailability.Unavailable || recordedLevels.isNotEmpty()) {
            PartCard(
                glyph = "聴",
                tint = StudyTint.Dialogue,
                title = "Listening",
                detail = when (speechAvailability) {
                    SpeechAvailability.Ready -> "Hear words, sentences, numbers and passages, then answer"
                    SpeechAvailability.NeedsInstall -> "Needs the Japanese voice: open to install it"
                    SpeechAvailability.Unavailable -> "JLPT listening questions with recorded voices"
                },
                onClick = onOpenListening
            )
        }
    }

    val footer: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = EditorialMargin - 12.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = onEdit) { Text("Change level or date") }
            TextButton(onClick = { confirmStop = true }) { Text("Stop course") }
        }
        EditorialNote(
            (dashboard.settings.pace?.let { "No exam date: ${it.label.lowercase()} pace. " }
                ?: "Exam on ${dashboard.examDate.courseFormat()}. ") +
                    "Grammar and reading are original material written for Nihonjo."
        )
    }

    WideLayout { wide ->
        if (wide) {
            // Desktop: where the course stands and the Start button on the left,
            // today's parts and the levels on the right.
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                header()
                Row(horizontalArrangement = Arrangement.spacedBy(WideColumnGap)) {
                    Column(Modifier.weight(1f)) {
                        Spacer(Modifier.height(24.dp))
                        standfirst()
                        startBlock()
                        paceNote()
                        footer()
                    }
                    Column(Modifier.weight(1f)) {
                        EditorialSection(todayTitle, "今日")
                        parts.forEach { part -> partRow(part) }
                        voicesCard()
                        EditorialSection("Levels", "級")
                        dashboard.levels.forEach { progress -> levelRow(progress) }
                        examBlock()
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
                    item { standfirst() }
                    item { startBlock() }
                    item { EditorialSection(todayTitle, "今日") }
                    parts.forEach { part -> item(key = part.title) { partRow(part) } }
                    item { voicesCard() }
                    item { paceNote() }
                    item { EditorialSection("Levels", "級") }
                    dashboard.levels.forEach { progress ->
                        item(key = "level-${progress.level.number}") { levelRow(progress) }
                    }
                    item { examBlock() }
                    item { footer() }
                }
                SwipeUpHint(listState, Modifier.align(Alignment.BottomCenter))
            }
        }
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
    val total = kanjiTotal + vocabTotal + grammarTotal
    val started = kanjiLearned + vocabLearned + grammarLearned
    val fraction = if (total == 0) 0f else started.toFloat() / total
    val state = when {
        level == current && fraction < 1f -> LevelNodeState.Current
        // Easier levels than the current one are finished; harder ones wait.
        level.number > current.number || fraction >= 1f -> LevelNodeState.Done
        else -> LevelNodeState.Locked
    }
    return LevelNode(level.label, state, fraction)
}
