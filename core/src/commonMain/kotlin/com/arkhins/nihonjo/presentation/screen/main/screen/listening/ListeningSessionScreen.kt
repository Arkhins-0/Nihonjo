package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import com.arkhins.nihonjo.presentation.common.editorial.ColorBurst
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.Color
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
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.QuestionKind
import com.arkhins.nihonjo.core.exam.ListeningAudio
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.core.listening.ListeningResponse
import com.arkhins.nihonjo.core.listening.ListeningSkill
import com.arkhins.nihonjo.core.listening.toSpeakText
import com.arkhins.nihonjo.core.speech.listeningLevelRate
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.MultiplatformBackHandler
import com.arkhins.nihonjo.presentation.common.PlayButton
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.ChoiceState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseCard
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseChoice
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseJapaneseText
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseMessage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseChipColors
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningSessionScreenContract.MistakesState
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningSessionScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.ListeningSessionScreenContract.WorkedExample

/** A listening drill: one question at a time, heard first and read only after answering. */
@Composable
fun ListeningSessionScreen(
    config: ListeningConfig,
    mainNavigationState: MainNavigationState,
    viewModel: ListeningSessionScreenContract.ViewModel = getMultiplatformViewModel()
) {
    LaunchedEffect(Unit) { viewModel.start(config) }
    // Leaving the screen any way ends what is being said.
    DisposableEffect(Unit) { onDispose { viewModel.stopPlaying() } }

    val state by viewModel.state.collectAsState()
    val back = { mainNavigationState.navigateBack() }

    when (val current = state) {
        ScreenState.Loading -> CourseLoading()
        ScreenState.Empty -> CourseMessage(
            title = "Nothing to listen to yet",
            body = "There's nothing to ask from what you've studied at this level. Study some of it " +
                    "first, or choose \"JLPT syllabus\" on the Listening page.",
            action = "Back",
            onAction = back
        )

        is ScreenState.Asking -> {
            val example = current.example
            if (example != null) ExampleUI(example, current.config.level, viewModel) else AskingUI(current, viewModel, onLeave = back)
        }

        is ScreenState.Finished -> ResultsUI(
            state = current,
            onSendMistakes = viewModel::sendMistakes,
            onAgain = viewModel::again,
            onTrain = viewModel::train,
            onDone = back
        )
    }
}

// region Asking

@Composable
private fun AskingUI(
    state: ScreenState.Asking,
    viewModel: ListeningSessionScreenContract.ViewModel,
    onLeave: () -> Unit
) {
    val question = state.question
    val response = state.response
    // The choice picked and not checked yet: like a reading passage, it is checked on "Check".
    var selected by remember(state.current) { mutableStateOf<Int?>(null) }
    // A right answer is felt as it is checked; a wrong one is felt by the choice itself.
    val checkHaptic = rememberHaptic()
    val speaking by viewModel.speaking.collectAsState()
    val speakingLine by viewModel.speakingLine.collectAsState()
    val level = state.config.level
    val isPlaying = question.audio?.toSpeakText(level).let { it != null && it == speaking }

    var confirmLeave by remember { mutableStateOf(false) }
    var showFurigana by remember { mutableStateOf(true) }
    // Read along: the words on screen while they are said, before answering. Stays on for the drill.
    var readAlong by remember { mutableStateOf(false) }

    // Back asks first once something has been answered: the session isn't kept.
    val leave = { if (state.responses.isEmpty()) onLeave() else confirmLeave = true }
    MultiplatformBackHandler { leave() }

    if (confirmLeave) {
        PullUpAlert(
            title = "Leave the drill?",
            message = "${state.responses.size} of ${state.questions.size} answered. A drill isn't saved: " +
                    "leaving now starts a new one next time.",
            confirmLabel = "Leave",
            onConfirm = { confirmLeave = false; onLeave() },
            dismissLabel = "Keep going",
            onDismiss = { confirmLeave = false }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = leave) { Icon(Icons.Rounded.Close, "Leave the drill") }
            Spacer(Modifier.weight(1f))
            if (state.hasExample) TextButton(onClick = viewModel::showExample) { Text("Example", fontWeight = FontWeight.Bold) }
            FilterChip(
                selected = readAlong,
                onClick = { readAlong = !readAlong },
                label = { Text("Read along") },
                colors = courseChipColors(StudyTint.Dialogue)
            )
            FuriganaToggle(showFurigana) { showFurigana = !showFurigana }
        }

        Column(Modifier.padding(horizontal = EditorialMargin, vertical = 8.dp)) {
            // One bar per question, and the level with how fast it is spoken.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SegmentedProgress(
                    segments = state.questions.mapIndexed { index, item ->
                        val answer = state.responses[item.id]
                        when {
                            answer != null -> if (answer.correct) SegmentState.Right else SegmentState.Wrong
                            index == state.current -> SegmentState.Current
                            else -> SegmentState.Ahead
                        }
                    },
                    right = MaterialTheme.extraColorScheme.success,
                    wrong = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                SpeedChip(level)
            }
            Spacer(Modifier.size(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "聴解  ${state.config.name.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = StudyTint.Dialogue.color,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Question ${state.current + 1} of ${state.questions.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = CourseContentMaxWidth).fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = EditorialMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = question.kind.instruction,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Player(
                    isPlaying = isPlaying,
                    answered = response != null,
                    onPlay = { if (isPlaying) viewModel.stopPlaying() else viewModel.play() },
                    onPlaySlowly = { viewModel.play(slow = true) }
                )

                // Typing what you hear can't be read along: the words would be the answer.
                val audio = question.audio
                if (readAlong && response == null && audio != null && question.kind != QuestionKind.ListenDictation) {
                    ReadAlong(audio, showFurigana, playingLine = speakingLine.takeIf { isPlaying })
                }

                // A passage's question is read, like its choices; everything else is only heard.
                if (question.prompt.isNotBlank()) {
                    CourseJapaneseText(
                        markup = question.prompt,
                        showFurigana = showFurigana,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
                    )
                }

                // A scene question shows its picture, with the arrow at the person who speaks.
                question.scene?.let { ListeningSceneCard(it) }

                if (question.kind == QuestionKind.ListenDictation) {
                    Dictation(question, response, onCheck = viewModel::answerTyped)
                } else {
                    Choices(question, response, selected, showFurigana, onSelect = { selected = it })
                }

                if (response != null) Feedback(question, response, showFurigana, playingLine = speakingLine.takeIf { isPlaying }, level = level)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (response == null) {
                // Not knowing is an answer too: it shows what was said and counts as wrong.
                FlatPillButton(
                    text = "I don't know",
                    onClick = { viewModel.answer(NoChoice) },
                    modifier = Modifier.weight(1f)
                )
                if (question.kind != QuestionKind.ListenDictation) {
                    InvertedButton(
                        onClick = {
                            selected?.let { choice ->
                                if (choice == question.answer) checkHaptic(Haptic.Confirm)
                                viewModel.answer(choice)
                            }
                        },
                        enabled = selected != null,
                        modifier = Modifier.weight(1f)
                    ) { Text("Check") }
                }
            } else {
                InvertedButton(onClick = viewModel::next, modifier = Modifier.weight(1f)) {
                    Text(if (state.isLast) "See results" else "Next")
                }
            }
        }
    }
}

private const val NoChoice = -1

/** A quiet second button: a flat pill on a plain fill, no outline. */
@Composable
private fun FlatPillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = rememberHaptic()
    Box(
        modifier = modifier.heightIn(min = 52.dp).clip(CircleShape).background(plainCardColor())
            .clickable { haptic(Haptic.Tick); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * What is being said, on screen while it plays: a conversation as its bubbles with the line being
 * said lit up, anything else as its lines. No English: working out the meaning is still the drill.
 */
@Composable
private fun ReadAlong(audio: ListeningAudio, showFurigana: Boolean, playingLine: Int?) {
    val conversation = remember(audio) { audio.conversation() }
    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "READ ALONG",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = StudyTint.Dialogue.color
            )
            if (conversation != null) {
                Conversation(conversation, showFurigana = showFurigana, playingLine = playingLine, showTranslation = false)
            } else {
                audio.script.split("\n").filter { it.isNotBlank() }.forEach { line ->
                    CourseJapaneseText(markup = line, showFurigana = showFurigana)
                }
            }
        }
    }
}

/**
 * A question type worked through before its first question, as each part of the real paper
 * starts: how it goes, a recording to hear, its answer and the reason for every choice.
 */
@Composable
private fun ExampleUI(example: WorkedExample, level: JlptLevel, viewModel: ListeningSessionScreenContract.ViewModel) {
    val speaking by viewModel.speaking.collectAsState()
    val speakingLine by viewModel.speakingLine.collectAsState()
    val isPlaying = example.questions.first().audio?.toSpeakText(level).let { it != null && it == speaking }
    var showFurigana by remember { mutableStateOf(true) }
    MultiplatformBackHandler { viewModel.closeExample() }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = viewModel::closeExample) { Icon(Icons.Rounded.Close, "Close the example") }
            Spacer(Modifier.weight(1f))
            SpeedChip(level)
            FuriganaToggle(showFurigana) { showFurigana = !showFurigana }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = CourseContentMaxWidth).fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = EditorialMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "例  EXAMPLE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(example.type.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }

                CourseCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "HOW IT GOES IN THE TEST",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        example.type.steps.forEachIndexed { index, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("${index + 1}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            }
                        }
                        Text(
                            text = example.type.tip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Player(
                    isPlaying = isPlaying,
                    answered = true,
                    onPlay = { if (isPlaying) viewModel.stopPlaying() else viewModel.playExample() },
                    onPlaySlowly = { viewModel.playExample(slow = true) }
                )

                example.questions.forEachIndexed { index, question ->
                    val answered = ListeningResponse(choice = question.answer, correct = true)
                    if (question.prompt.isNotBlank()) {
                        CourseJapaneseText(
                            markup = question.prompt,
                            showFurigana = showFurigana,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
                        )
                    }
                    question.scene?.let { ListeningSceneCard(it) }
                    Choices(question, answered, selected = null, showFurigana = showFurigana, onSelect = {})
                    // Two questions on one recording: what is said is written out once.
                    Feedback(
                        question, answered, showFurigana,
                        heading = "The answer, and why",
                        script = index == 0,
                        playingLine = speakingLine.takeIf { isPlaying },
                        level = level
                    )
                }
            }
        }

        InvertedButton(
            onClick = viewModel::closeExample,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 12.dp)
        ) { Text(if (example.first) "Start the questions" else "Back to the question") }
    }
}

/** The play control, large, on a plain card in the speakers' violet; a slower replay under it. The text of what is said stays hidden until the answer. */
@Composable
private fun Player(
    isPlaying: Boolean,
    answered: Boolean,
    onPlay: () -> Unit,
    onPlaySlowly: () -> Unit
) {
    val haptic = rememberHaptic()
    Column(
        modifier = Modifier.fillMaxWidth().plainCard(RoundedCornerShape(28.dp))
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(92.dp).clip(CircleShape)
                .background(StudyTint.Dialogue.block)
                .clickable { haptic(Haptic.Press); onPlay() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Stop" else "Play again",
                tint = Color.White,
                modifier = Modifier.size(50.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = when {
                isPlaying -> "Listening…"
                answered -> "Listen again"
                else -> "Listen, then answer"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (answered) "What was said is below" else "You can replay as often as you like",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Slow",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { haptic(Haptic.Tick); onPlaySlowly() }
                .padding(horizontal = 22.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun Choices(
    question: ExamQuestion,
    response: ListeningResponse?,
    selected: Int?,
    showFurigana: Boolean,
    onSelect: (Int) -> Unit
) {
    // Picking only selects (a tick); it is marked right or wrong once checked.
    val haptic = rememberHaptic()
    val pick: (Int) -> Unit = { index ->
        haptic(Haptic.Tick)
        onSelect(index)
    }
    val idle: (Int) -> ChoiceState = { index -> if (index == selected) ChoiceState.Selected else ChoiceState.Idle }
    // A task asked with pictures: four picture tiles in place of the written choices.
    if (question.choicePictures.isNotEmpty()) {
        PictureChoices(
            question = question,
            stateOf = { index ->
                when {
                    response == null -> idle(index)
                    index == question.answer -> ChoiceState.Right
                    index == response.choice -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                }
            },
            showFurigana = showFurigana,
            onPick = { if (response == null) pick(it) }
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        question.choices.forEachIndexed { index, choice ->
            CourseChoice(
                state = when {
                    response == null -> idle(index)
                    index == question.answer -> ChoiceState.Right
                    index == response.choice -> ChoiceState.Wrong
                    else -> ChoiceState.Dimmed
                },
                onClick = { if (response == null) pick(index) }
            ) {
                if (question.choicesSpoken) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(end = 14.dp)
                    )
                }
                if (question.choicesSpoken && response == null) {
                    // Heard, not read: the words appear with the answer.
                    Spacer(Modifier.weight(1f))
                } else if (question.choicesAreJapanese) {
                    CourseJapaneseText(
                        markup = choice,
                        showFurigana = showFurigana,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = choice,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** What was said, as written and in English, with why. Shown only after the answer. */
@Composable
private fun Feedback(
    question: ExamQuestion,
    response: ListeningResponse,
    showFurigana: Boolean,
    /** Said in place of the verdict, for a worked example. */
    heading: String? = null,
    script: Boolean = true,
    /** The line of the conversation being said, lit up in its bubble. */
    playingLine: Int? = null,
    /** The level whose speed the lines are said at when shadowing. */
    level: JlptLevel? = null
) {
    val accent = when {
        heading != null -> MaterialTheme.colorScheme.primary
        response.correct -> MaterialTheme.extraColorScheme.success
        else -> MaterialTheme.colorScheme.error
    }
    val audio = question.audio
    // A conversation is shown as its speakers' bubbles, above the verdict and the reasons.
    val conversation = remember(audio) { audio?.conversation() }
    if (conversation != null && script) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "WHAT WAS SAID",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = StudyTint.Dialogue.color
            )
            var shadowedLine by remember(conversation) { mutableStateOf<Int?>(null) }
            Conversation(conversation, showFurigana = showFurigana, playingLine = shadowedLine ?: playingLine)
            ShadowPill(
                lines = conversation,
                voices = audio?.voices.orEmpty(),
                levelRate = level?.let { listeningLevelRate(it.number) } ?: 1f,
                onLine = { shadowedLine = it }
            )
        }
    }
    CourseCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = heading ?: if (response.correct) "Right" else "Not quite",
                style = MaterialTheme.typography.titleMedium,
                color = accent
            )
            if (audio != null && script && conversation == null) {
                val japanese = audio.script.split("\n").filter { it.isNotBlank() }
                val english = audio.translation.orEmpty().split("\n").filter { it.isNotBlank() }
                if (japanese.size > 1 && english.size == japanese.size) {
                    // A conversation: each line with its translation under it.
                    japanese.forEachIndexed { index, line ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            CourseJapaneseText(markup = line, showFurigana = showFurigana)
                            Text(
                                english[index],
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    japanese.forEach { line -> CourseJapaneseText(markup = line, showFurigana = showFurigana) }
                    audio.translation?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (question.reasons.any { it.isNotBlank() }) {
                Text(
                    text = "WHY",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
                question.reasons.forEachIndexed { index, reason ->
                    val isRight = index == question.answer
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isRight) MaterialTheme.extraColorScheme.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            question.choicesEn.getOrNull(index)?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            question.explanation?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = stripFuriganaMarkup(it),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// endregion

// region Dictation

@Composable
private fun Dictation(question: ExamQuestion, response: ListeningResponse?, onCheck: (String) -> Unit) {
    var typed by remember(question.id) { mutableStateOf("") }
    val shown = response?.typed ?: typed
    val accent = when {
        response == null -> MaterialTheme.colorScheme.onSurface
        response.correct -> MaterialTheme.extraColorScheme.success
        else -> MaterialTheme.colorScheme.error
    }

    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(24.dp))
            .background(plainCardColor())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = shown.ifEmpty { "Type what you hear" },
            fontSize = if (shown.isEmpty()) 16.sp else 32.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = MaterialTheme.japaneseFontFamily,
            color = if (shown.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else accent,
            textAlign = TextAlign.Center
        )
    }

    if (response == null) {
        KanaPad(value = typed, onValueChange = { typed = it })
        InvertedButton(
            onClick = { if (typed.isNotBlank()) onCheck(typed) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Check") }
    } else if (!response.correct) {
        Text(
            text = "It was ${question.typed.orEmpty()}",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = MaterialTheme.japaneseFontFamily
        )
    }
}

private val KanaRows = listOf(
    "あかさたなはまやらわ",
    "いきしちにひみ　り　",
    "うくすつぬふむゆるを",
    "えけせてねへめ　れ　",
    "おこそとのほもよろん"
)

private const val Plain = "かきくけこさしすせそたちつてとはひふへほ"
private const val Voiced = "がぎぐげござじずぜぞだぢづでどばびぶべぼ"
private const val HRow = "はひふへほ"
private const val BRow = "ばびぶべぼ"
private const val PRow = "ぱぴぷぺぽ"
private const val Large = "あいうえおつやゆよわ"
private const val Small = "ぁぃぅぇぉっゃゅょゎ"

/** Swaps the last character through [from] to [to] (and back), leaving the text alone when it isn't in either. */
private fun String.toggleLast(from: String, to: String): String {
    val last = lastOrNull() ?: return this
    val swapped = when {
        last in from -> to[from.indexOf(last)]
        last in to -> from[to.indexOf(last)]
        else -> return this
    }
    return dropLast(1) + swapped
}

/** は → ば → は, and ぱ → ば. */
private fun String.voiceLast(): String {
    val last = lastOrNull() ?: return this
    return if (last in PRow) dropLast(1) + BRow[PRow.indexOf(last)] else toggleLast(Plain, Voiced)
}

/** は → ぱ → は, and ば → ぱ. */
private fun String.halfVoiceLast(): String {
    val last = lastOrNull() ?: return this
    return if (last in BRow) dropLast(1) + PRow[BRow.indexOf(last)] else toggleLast(HRow, PRow)
}

/**
 * A kana keyboard in the order of the kana chart, so no Japanese keyboard has to be installed.
 * ゛ ゜ and 小 change the character just typed: か → が, は → ぱ, つ → っ.
 */
@Composable
private fun KanaPad(value: String, onValueChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        KanaRows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { kana ->
                    if (kana == '　') Spacer(Modifier.weight(1f))
                    else KanaKey(kana.toString(), Modifier.weight(1f)) { onValueChange(value + kana) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            KanaKey("゛", Modifier.weight(1f), quiet = true) { onValueChange(value.voiceLast()) }
            KanaKey("゜", Modifier.weight(1f), quiet = true) { onValueChange(value.halfVoiceLast()) }
            KanaKey("小", Modifier.weight(1f), quiet = true) { onValueChange(value.toggleLast(Large, Small)) }
            KanaKey("ー", Modifier.weight(1f), quiet = true) { onValueChange(value + "ー") }
            Box(
                modifier = Modifier.weight(1f).height(KanaKeyHeight).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onValueChange(value.dropLast(1)) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete", Modifier.size(20.dp))
            }
        }
    }
}

private val KanaKeyHeight = 44.dp

@Composable
private fun KanaKey(label: String, modifier: Modifier = Modifier, quiet: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = modifier.height(KanaKeyHeight).clip(RoundedCornerShape(10.dp))
            .background(
                if (quiet) MaterialTheme.colorScheme.surfaceContainerHighest
                else plainCardColor()
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = MaterialTheme.japaneseFontFamily
        )
    }
}

// endregion

// region Results

@Composable
private fun ResultsUI(
    state: ScreenState.Finished,
    onSendMistakes: () -> Unit,
    onAgain: () -> Unit,
    onTrain: (ListeningSkill) -> Unit,
    onDone: () -> Unit
) {
    val wrong = state.total - state.correct
    // The end of a session is felt as well as seen.
    val haptic = rememberHaptic()
    LaunchedEffect(Unit) { haptic(Haptic.Success) }

    Box(Modifier.fillMaxSize()) {
    EditorialPage(
        title = "${state.correct} of ${state.total} right",
        glyph = "聴",
        eyebrow = state.config.title,
        onBack = onDone
    ) {

        val share = state.correct.toFloat() / state.total.coerceAtLeast(1)
        HeroBlock(
            color = StudyTint.Dialogue.block,
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Figure("${state.correct}", "Right", color = Color.White, labelColor = Color.White.copy(alpha = 0.85f), size = 44.sp)
                    Figure("$wrong", "Wrong", color = Color.White, labelColor = Color.White.copy(alpha = 0.85f), size = 44.sp)
                }
                ProgressRing(
                    fraction = share,
                    color = Color.White,
                    track = Color.White.copy(alpha = 0.25f),
                    size = 92.dp,
                    stroke = 9.dp
                ) {
                    Text("${(share * 100).toInt()}%", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        if (state.wrongSources.isNotEmpty()) {
            EditorialSection("Mistakes", "復習")
            when (val mistakes = state.mistakes) {
                MistakesState.Idle -> {
                    EditorialNote(
                        "Send the words you got wrong back to today's reviews. " +
                                "Only items you've already started are sent; new ones keep their place."
                    )
                    InvertedButton(
                        onClick = onSendMistakes,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 4.dp)
                    ) { Text("Send mistakes to review") }
                }

                MistakesState.Sending -> EditorialNote("Sending…")
                is MistakesState.Sent -> EditorialNote(
                    buildString {
                        val result = mistakes.result
                        append(if (result.sent == 0) "Nothing was sent. " else "Sent ${result.sent} to today's reviews. ")
                        if (result.notStudied > 0) append("${result.notStudied} weren't studied yet, so they stay as new.")
                    }
                )
            }
        } else if (wrong == 0) {
            EditorialNote("No mistakes. Well done.")
        }

        // What each question turned on, the weakest first. Not shown for a session on one skill.
        val bySkill = remember(state.questions, state.responses) { state.bySkill }
        if (bySkill.size > 1) {
            EditorialSection("By skill", "技能")
            EditorialNote("What each question turned on, weakest first. Tap one to practise only that.")
            ListGroup {
                bySkill.forEach { score ->
                    ListRow(
                        glyph = score.skill.glyph,
                        title = score.skill.title,
                        detail = score.skill.detail,
                        // Weak skills (under two in three right) in red, the rest in the listening violet.
                        color = (if (score.correct * 3 < score.total * 2) StudyTint.Kanji else StudyTint.Dialogue).block,
                        value = "${score.correct}/${score.total}",
                        onClick = { onTrain(score.skill) }
                    )
                }
            }
        }

        EditorialSection("What you heard", "答え")
        Column(
            Modifier.fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp).plainCard().padding(vertical = 6.dp)
        ) {
            state.questions.forEachIndexed { index, question ->
                AnswerRow(index, question, state.responses[question.id], state.config.level)
            }
        }

        Spacer(Modifier.size(12.dp))
        InvertedButton(
            onClick = onAgain,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 4.dp)
        ) { Text("Again, with new questions") }
        FlatPillButton(
            text = "Done",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 4.dp)
        )
        Spacer(Modifier.size(12.dp))
    }
    // Most right gets a burst.
    if (state.correct * 10 >= state.total * 6) ColorBurst(originY = 0.18f, waves = 2)
    }
}

/** One question in the results: what was said, what it means, and the answer given when it was wrong. */
@Composable
private fun AnswerRow(index: Int, question: ExamQuestion, response: ListeningResponse?, level: JlptLevel) {
    val right = response?.correct == true
    val verdictColor = if (right) MaterialTheme.extraColorScheme.success else MaterialTheme.colorScheme.error
    val audio = question.audio

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(verdictColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text("${index + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = verdictColor)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (question.prompt.isNotBlank()) {
                Text(
                    text = stripFuriganaMarkup(question.prompt),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = MaterialTheme.japaneseFontFamily
                )
            } else if (audio != null) {
                // A conversation is listed by its opening line; a word or sentence in full.
                Text(
                    text = stripFuriganaMarkup(audio.summary ?: audio.script),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = MaterialTheme.japaneseFontFamily
                )
                if (audio.summary == null) {
                    audio.translation?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val rightAnswer = question.typed ?: question.choices.getOrNull(question.answer)?.let(::stripFuriganaMarkup)
            val given = response?.typed ?: response?.choice?.let { question.choices.getOrNull(it) }?.let(::stripFuriganaMarkup)
            if (!right) {
                Text(
                    text = "You: ${given ?: "no answer"} · Right: ${rightAnswer.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = verdictColor
                )
            } else if (question.prompt.isNotBlank() && rightAnswer != null) {
                Text(rightAnswer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (audio != null) PlayButton(remember(audio, level) { audio.toSpeakText(level) }, tint = MaterialTheme.colorScheme.outline)
    }
}

// endregion
