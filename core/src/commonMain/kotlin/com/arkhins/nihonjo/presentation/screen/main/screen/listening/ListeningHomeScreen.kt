package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.core.listening.ListeningDrill
import com.arkhins.nihonjo.core.listening.ListeningSetup
import com.arkhins.nihonjo.core.listening.ListeningSkill
import com.arkhins.nihonjo.core.listening.PictureItemsKey
import com.arkhins.nihonjo.core.listening.askable
import com.arkhins.nihonjo.core.listening.hasPictures
import com.arkhins.nihonjo.core.listening.skillCounts
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroPill
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.ProgressRing
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.levelTint
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading

// region Contract and view model

interface ListeningHomeScreenContract {
    interface ViewModel {
        /** Null until the last setup has been read. */
        val setup: StateFlow<ListeningSetup?>
        val availability: StateFlow<SpeechAvailability>

        /** The 聴解 question types the level picked has items for; empty when it has none. */
        val jlptTypes: StateFlow<Set<String>>

        /** How many items the level has to ask of each 聴解 question type, by its key. */
        val jlptCounts: StateFlow<Map<String, Int>>

        /** The skills the level's items train, with how many items each has. */
        val skills: StateFlow<List<Pair<ListeningSkill, Int>>>

        /** How many of the level's listening items there are, and how many of them are done. */
        val listProgress: StateFlow<Pair<Int, Int>>

        fun load()
        fun change(setup: ListeningSetup)
        fun installVoice()
    }
}

class ListeningHomeViewModel(
    private val viewModelScope: CoroutineScope,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val speech: JapaneseSpeech,
    private val content: CourseContentRepository,
    private val courseManager: CourseManager
) : ListeningHomeScreenContract.ViewModel {

    private val _setup = MutableStateFlow<ListeningSetup?>(null)
    override val setup: StateFlow<ListeningSetup?> = _setup

    override val availability: StateFlow<SpeechAvailability> get() = speech.availability

    private val _jlptTypes = MutableStateFlow<Set<String>>(emptySet())
    override val jlptTypes: StateFlow<Set<String>> = _jlptTypes

    private val _jlptCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val jlptCounts: StateFlow<Map<String, Int>> = _jlptCounts

    private val _skills = MutableStateFlow<List<Pair<ListeningSkill, Int>>>(emptyList())
    override val skills: StateFlow<List<Pair<ListeningSkill, Int>>> = _skills

    private val _listProgress = MutableStateFlow(0 to 0)
    override val listProgress: StateFlow<Pair<Int, Int>> = _listProgress

    override fun load() {
        // Coming back from the system's voice settings may have changed what the device can say.
        speech.refresh()
        // Coming back from the level's list, or from a session, may have ticked more items.
        _setup.value?.let { setup -> viewModelScope.launch { loadListProgress(setup.levelNumber) } }
        if (_setup.value != null) return
        viewModelScope.launch {
            val setup = appPreferences.listeningSetup.get()
            _setup.value = setup
            loadTypes(setup.levelNumber)
        }
    }

    override fun change(setup: ListeningSetup) {
        _setup.value = setup
        viewModelScope.launch {
            appPreferences.listeningSetup.set(setup)
            loadTypes(setup.levelNumber)
        }
    }

    private suspend fun loadListProgress(levelNumber: Int) {
        val done = courseManager.listeningDoneIds()
        val items = content.listeningItems(JlptLevel.of(levelNumber))
        _listProgress.value = items.count { it.id in done } to items.size
    }

    private suspend fun loadTypes(levelNumber: Int) {
        loadListProgress(levelNumber)
        val items = content.listeningItems(JlptLevel.of(levelNumber))
        // Picture items are counted twice: under their type, and under [PictureItemsKey] for the Pictures drill.
        _jlptTypes.value = items.map { it.type }.toSet() + if (items.any { it.hasPictures }) setOf(PictureItemsKey) else emptySet()
        val askable = items.askable()
        _jlptCounts.value = askable.groupingBy { it.type }.eachCount() +
                (PictureItemsKey to askable.count { it.hasPictures })
        _skills.value = items.skillCounts()
    }

    override fun installVoice() = speech.installVoice()

}

// endregion

/**
 * The Listening page: pick a level and a drill. Everything is spoken by the phone's own Japanese
 * voices, a female and a male one for the speakers where the phone has both.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListeningHomeScreen(
    mainNavigationState: MainNavigationState,
    viewModel: ListeningHomeScreenContract.ViewModel = getMultiplatformViewModel()
) {
    LaunchedEffect(Unit) { viewModel.load() }
    val setup by viewModel.setup.collectAsState()
    val availability by viewModel.availability.collectAsState()
    val jlptTypes by viewModel.jlptTypes.collectAsState()
    val jlptCounts by viewModel.jlptCounts.collectAsState()
    val skills by viewModel.skills.collectAsState()
    val listProgress by viewModel.listProgress.collectAsState()
    var showSkills by rememberSaveable { mutableStateOf(false) }

    val current = setup
    if (current == null) {
        CourseLoading()
        return
    }
    val level = JlptLevel.of(current.levelNumber)
    val ready = availability == SpeechAvailability.Ready
    val cardMargin = EditorialMargin - 8.dp

    val start: (ListeningDrill, ListeningSkill?) -> Unit = { drill, skill ->
        mainNavigationState.navigate(
            MainDestination.ListeningSession(
                ListeningConfig(
                    drill = drill,
                    levelNumber = current.levelNumber,
                    questionCount = current.questionCount,
                    pool = current.pool,
                    skill = skill?.key
                )
            )
        )
    }
    val open: (ListeningDrill) -> Unit = { drill -> start(drill, null) }
    val openList: () -> Unit = { mainNavigationState.navigate(MainDestination.ListeningList(level.number)) }

    EditorialPage(
        title = "Listening",
        glyph = "聴",
        eyebrow = "Train your ear",
        onBack = { mainNavigationState.navigateBack() }
    ) {

        when (availability) {
            SpeechAvailability.Ready -> EditorialNote(
                "You hear it first and read it only after you answer. Replay as often as you like, " +
                        "at the usual speed or slowly."
            )

            SpeechAvailability.NeedsInstall -> {
                EditorialSection("Japanese voice", "音声")
                EditorialNote(
                    "The drills are spoken by your device's Japanese voice, and it isn't installed yet. " +
                            "It's a free download from your device's text-to-speech settings."
                )
                ListGroup {
                    ListRow(
                        glyph = "声",
                        title = "Install the Japanese voice",
                        detail = "Opens your device's voice settings. Come back here when it's done.",
                        color = StudyTint.Dialogue.block,
                        onClick = viewModel::installVoice
                    )
                }
            }

            SpeechAvailability.Unavailable -> EditorialNote(
                "This device has no Japanese voice, so the drills can't be played here."
            )
        }

        // The hero: how much of the level's listening is done, and the way to carry on.
        val done = listProgress.first
        val total = listProgress.second
        val fraction = if (total > 0) done.toFloat() / total else 0f
        val heroAction: (() -> Unit)? = if (ready && jlptTypes.isNotEmpty()) {
            { open(ListeningDrill.JlptMix) }
        } else if (total > 0) {
            openList
        } else null
        HeroBlock(
            color = StudyTint.Dialogue.block,
            modifier = Modifier.padding(horizontal = cardMargin).padding(top = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BlockEyebrow(levelSpeedLabel(level))
                    Text(
                        text = done.toString(),
                        fontSize = 56.sp,
                        lineHeight = 60.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.5).sp,
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = "of $total recordings done",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
                ProgressRing(
                    fraction = fraction,
                    color = Color.White,
                    track = Color.White.copy(alpha = 0.25f),
                    size = 92.dp,
                    stroke = 9.dp
                ) {
                    Text(
                        text = "${(fraction * 100).toInt()}%",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            if (heroAction != null) {
                HeroPill(
                    text = "Continue",
                    modifier = Modifier.padding(top = 18.dp),
                    onClick = heroAction
                )
            }
        }

        // The level's items one by one, ticked as they are finished, like the grammar list. First under the
        // hero, so it is found without scrolling; the level below changes which list it opens.
        if (listProgress.second > 0) {
            EditorialSection("Your list", "一覧")
            ListGroup {
                ListRow(
                    glyph = level.label,
                    title = "All ${level.label} listening",
                    detail = "$done of $total done · change the level under Set up",
                    color = StudyTint.Dialogue.block,
                    value = "$done/$total",
                    onClick = openList
                )
            }
        }

        EditorialSection("Set up", "設定")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = cardMargin).plainCard().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SetupLabel("Level")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JlptLevel.entries.forEach { option ->
                    SetupPill(
                        text = option.label,
                        selected = level == option,
                        color = levelTint(option.label).block,
                        onClick = { viewModel.change(current.copy(levelNumber = option.number)) }
                    )
                }
            }

            SetupLabel("Questions")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 20).forEach { option ->
                    SetupPill(
                        text = "$option",
                        selected = current.questionCount == option,
                        color = accentBlockColor(),
                        onClick = { viewModel.change(current.copy(questionCount = option)) }
                    )
                }
            }

            SetupLabel("Words and grammar from")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExamPool.entries.forEach { option ->
                    SetupPill(
                        text = option.label,
                        selected = current.pool == option,
                        color = accentBlockColor(),
                        onClick = { viewModel.change(current.copy(pool = option)) }
                    )
                }
            }
            Text(
                text = current.pool.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (jlptTypes.isNotEmpty()) {
            EditorialSection("JLPT questions", "聴解")
            EditorialNote(
                "Written like the real paper, with a reason for every choice after you answer. " + if (ready) {
                    "Your phone's voices play the speakers: a female voice for the women, a male one for the men."
                } else {
                    "They need a Japanese voice on the device."
                }
            )
            val visible = ListeningDrill.entries.filter { it.jlpt }.mapNotNull { drill ->
                // A type the level's paper has, but with nothing written for it yet, is left out.
                val written = when {
                    drill == ListeningDrill.Pictures -> PictureItemsKey in jlptTypes
                    else -> drill.type == null || drill.type.key in jlptTypes
                }
                // How many items it can ask: the mix asks from all of them, pictures among them.
                val count = when {
                    drill == ListeningDrill.Pictures -> jlptCounts[PictureItemsKey]
                    drill.type == null -> jlptCounts.filterKeys { it != PictureItemsKey }.values.sum()
                    else -> drill.type?.let { jlptCounts[it.key] }
                }?.takeIf { it > 0 }
                if (written || !drill.opensAt(level)) drill to count else null
            }
            // The full paper is the one wide block; each question type is a row under it.
            visible.firstOrNull { it.first == ListeningDrill.JlptMix }?.let { (drill, count) ->
                ColorBlock(
                    glyph = drill.glyph,
                    title = drill.title,
                    detail = drill.detail,
                    color = StudyTint.Dialogue.block,
                    figure = count?.toString(),
                    minHeight = 132.dp,
                    modifier = Modifier.padding(horizontal = cardMargin).fillMaxWidth()
                        .alpha(if (ready) 1f else 0.45f),
                    onClick = if (ready) {
                        { open(drill) }
                    } else null
                )
            }
            val rows = visible.filter { it.first != ListeningDrill.JlptMix }
            if (rows.isNotEmpty() || skills.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ListGroup {
                    rows.forEach { (drill, count) ->
                        DrillListRow(drill, level, ready, StudyTint.Dialogue.block, count) { open(drill) }
                    }
                    if (skills.isNotEmpty()) {
                        ListRow(
                            glyph = "技",
                            title = "Train a skill",
                            detail = "One thing the paper tests at a time: ${skills.size} skills at ${level.label} · " +
                                    if (showSkills) "tap to hide" else "tap to show",
                            color = StudyTint.Skill.block,
                            state = if (ready) TileState.Open else TileState.Locked,
                            onClick = if (ready) {
                                { showSkills = !showSkills }
                            } else null
                        )
                    }
                }
            }
            if (skills.isNotEmpty() && showSkills && ready) {
                Spacer(Modifier.height(10.dp))
                ListGroup {
                    skills.forEach { (skill, count) ->
                        ListRow(
                            glyph = skill.glyph,
                            title = skill.title,
                            detail = skill.detail,
                            color = StudyTint.Skill.block,
                            value = "$count",
                            onClick = { start(ListeningDrill.JlptMix, skill) }
                        )
                    }
                }
            }
        }

        // These are made on the spot from the word lists, so only a voice can say them.
        if (availability != SpeechAvailability.Unavailable) {
            EditorialSection("Words and sentences", "練習")
            val poolDrills = ListeningDrill.entries.filter { it.usesPool }
            poolDrills.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = cardMargin).padding(bottom = 10.dp)
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { drill ->
                        ColorBlock(
                            glyph = drill.glyph,
                            title = drill.title,
                            detail = drill.detail,
                            color = poolTint(drill).block,
                            modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (ready) 1f else 0.45f),
                            onClick = if (ready) {
                                { open(drill) }
                            } else null
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            EditorialSection("Sounds of spoken Japanese", "音")
            EditorialNote("These don't depend on what you've studied: they train the ear for the level you picked.")
            ListGroup {
                ListeningDrill.entries.filter { !it.usesPool && !it.jlpt }.forEach { drill ->
                    DrillListRow(drill, level, ready, StudyTint.Skill.block, null) { open(drill) }
                }
            }
        }
    }
}

/** Words read blue, sentences green, a passage violet. */
private fun poolTint(drill: ListeningDrill): StudyTint = when (drill) {
    ListeningDrill.WhichWord, ListeningDrill.WordMeaning -> StudyTint.Words
    ListeningDrill.SentenceMeaning, ListeningDrill.Dictation -> StudyTint.Sentences
    else -> StudyTint.Dialogue
}

/** A drill as a row: its kanji tile, its name and what it asks, and how many items it has. */
@Composable
private fun DrillListRow(
    drill: ListeningDrill,
    level: JlptLevel,
    ready: Boolean,
    color: Color,
    count: Int?,
    onOpen: () -> Unit
) {
    val opens = drill.opensAt(level)
    val open = opens && ready
    ListRow(
        glyph = drill.glyph,
        title = drill.title,
        detail = drill.detail,
        color = color,
        value = count?.takeIf { open }?.toString(),
        state = if (open) TileState.Open else TileState.Locked,
        onClick = onOpen,
        trailing = if (!opens) ({ EditorialChip("From ${drill.fromLevel.label}") }) else null
    )
}

/** One choice of the set-up card: a pill, solid in its colour once picked. */
@Composable
private fun SetupPill(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) color else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { haptic(Haptic.Tick); onClick() }
            .padding(horizontal = 18.dp, vertical = 9.dp)
    )
}

@Composable
private fun SetupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}
