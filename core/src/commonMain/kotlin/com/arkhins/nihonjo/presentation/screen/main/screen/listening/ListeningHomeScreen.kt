package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.levelChipColors
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.TileState
import com.arkhins.nihonjo.presentation.common.haptics.Haptic
import com.arkhins.nihonjo.presentation.common.haptics.rememberHaptic
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.MainDestination
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.courseChipColors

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
                PartRow(
                    glyph = "声",
                    tint = StudyTint.Dialogue,
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp),
                    title = "Install the Japanese voice",
                    detail = "Opens your device's voice settings. Come back here when it's done.",
                    onClick = viewModel::installVoice
                )
            }

            SpeechAvailability.Unavailable -> EditorialNote(
                "This device has no Japanese voice, so the drills can't be played here."
            )
        }

        // The level's items one by one, ticked as they are finished, like the grammar list. First on the
        // page, so it is found without scrolling; the level below changes which list it opens.
        if (listProgress.second > 0) {
            EditorialSection("Your list", "一覧")
            PartRow(
                glyph = level.label,
                title = "All ${level.label} listening",
                detail = "${listProgress.first} of ${listProgress.second} done · change the level under Set up",
                tint = StudyTint.Dialogue,
                modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
                onClick = { mainNavigationState.navigate(MainDestination.ListeningList(level.number)) }
            )
        }

        EditorialSection("Set up", "設定")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SetupLabel("Level")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JlptLevel.entries.forEach { option ->
                    FilterChip(
                        selected = level == option,
                        onClick = { viewModel.change(current.copy(levelNumber = option.number)) },
                        label = { Text(option.label) }, colors = levelChipColors(option)
                    )
                }
            }

            SetupLabel("Questions")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 20).forEach { option ->
                    FilterChip(
                        selected = current.questionCount == option,
                        onClick = { viewModel.change(current.copy(questionCount = option)) },
                        label = { Text("$option") }, colors = courseChipColors(StudyTint.Dialogue)
                    )
                }
            }

            SetupLabel("Words and grammar from")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExamPool.entries.forEach { option ->
                    FilterChip(
                        selected = current.pool == option,
                        onClick = { viewModel.change(current.copy(pool = option)) },
                        label = { Text(option.label) }, colors = courseChipColors(StudyTint.Dialogue)
                    )
                }
            }
            Text(
                text = current.pool.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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

        if (jlptTypes.isNotEmpty()) {
            EditorialSection("JLPT questions", "聴解")
            EditorialNote(
                "Written like the real paper, with a reason for every choice after you answer. " + if (ready) {
                    "Your phone's voices play the speakers: a female voice for the women, a male one for the men."
                } else {
                    "They need a Japanese voice on the device."
                }
            )
            ListeningDrill.entries.filter { it.jlpt }.forEach { drill ->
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
                }
                if (written || !drill.opensAt(level)) {
                    DrillRow(drill, level, ready, count = count?.takeIf { it > 0 }, onOpen = { open(drill) })
                }
            }
            if (skills.isNotEmpty()) {
                PartRow(
                    glyph = "技",
                    title = "Train a skill",
                    detail = "One thing the paper tests at a time: ${skills.size} skills at ${level.label} · " +
                            if (showSkills) "tap to hide" else "tap to show",
                    tint = StudyTint.Dialogue,
                    state = if (ready) TileState.Open else TileState.Locked,
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
                    onClick = if (ready) {
                        { showSkills = !showSkills }
                    } else null
                )
                if (showSkills && ready) skills.forEach { (skill, count) ->
                    PartRow(
                        glyph = skill.glyph,
                        title = skill.title,
                        detail = "${skill.detail} · $count",
                        tint = StudyTint.Dialogue,
                        modifier = Modifier.padding(start = EditorialMargin + 8.dp, end = EditorialMargin - 8.dp, top = 4.dp, bottom = 4.dp),
                        onClick = { start(ListeningDrill.JlptMix, skill) }
                    )
                }
            }
        }

        // These are made on the spot from the word lists, so only a voice can say them.
        if (availability != SpeechAvailability.Unavailable) {
            EditorialSection("Words and sentences", "練習")
            ListeningDrill.entries.filter { it.usesPool }.forEach { drill ->
                DrillRow(drill, level, ready, onOpen = { open(drill) })
            }

            EditorialSection("Sounds of spoken Japanese", "音")
            EditorialNote("These don't depend on what you've studied: they train the ear for the level you picked.")
            ListeningDrill.entries.filter { !it.usesPool && !it.jlpt }.forEach { drill ->
                DrillRow(drill, level, ready, onOpen = { open(drill) })
            }
        }
    }
}

/** A drill as a card: a violet kanji tile, its name and what it asks, and how many items it has. */
@Composable
private fun DrillRow(drill: ListeningDrill, level: JlptLevel, ready: Boolean, count: Int? = null, onOpen: () -> Unit) {
    val haptic = rememberHaptic()
    val opens = drill.opensAt(level)
    val open = opens && ready
    val violet = StudyTint.Dialogue
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp)
            .clip(shape)
            .background(if (open) violet.soft else MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                1.dp,
                if (open) violet.color.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                shape
            )
            .then(if (open) Modifier.clickable { haptic(Haptic.Tick); onOpen() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                .background(if (open) violet.color else MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = drill.glyph,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = if (open) Color.White else MaterialTheme.colorScheme.outline
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = drill.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (open) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = drill.detail,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            !opens -> EditorialChip("From ${drill.fromLevel.label}")
            !ready -> Icon(Icons.Rounded.Lock, "Locked", Modifier.size(18.dp), MaterialTheme.colorScheme.outline)
            count != null -> Text(
                text = "$count",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = violet.color,
                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(horizontal = 9.dp, vertical = 4.dp)
            )
            else -> Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), violet.color)
        }
    }
}

@Composable
private fun SetupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp)
    )
}
