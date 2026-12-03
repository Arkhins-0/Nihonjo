package com.arkhins.nihonjo.presentation.screen.main.screen.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.exam.ExamPool
import com.arkhins.nihonjo.core.listening.ListeningConfig
import com.arkhins.nihonjo.core.listening.ListeningDrill
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import com.arkhins.nihonjo.core.listening.ListeningSetup
import com.arkhins.nihonjo.core.listening.ListeningSkill
import com.arkhins.nihonjo.core.listening.PackState
import com.arkhins.nihonjo.core.listening.skillCounts
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialProgressBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.TileState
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

        /** The skills the level's items train, with how many items each has. */
        val skills: StateFlow<List<Pair<ListeningSkill, Int>>>

        /** The levels that have recorded voices to download, and where each download stands. */
        val packs: StateFlow<Map<JlptLevel, PackState>>

        fun load()
        fun change(setup: ListeningSetup)
        fun installVoice()
        fun downloadPack(level: JlptLevel)
        fun cancelPack(level: JlptLevel)
        fun removePack(level: JlptLevel)
    }
}

class ListeningHomeViewModel(
    private val viewModelScope: CoroutineScope,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val speech: JapaneseSpeech,
    private val content: CourseContentRepository,
    private val recordings: ListeningRecordings
) : ListeningHomeScreenContract.ViewModel {

    private val _setup = MutableStateFlow<ListeningSetup?>(null)
    override val setup: StateFlow<ListeningSetup?> = _setup

    override val availability: StateFlow<SpeechAvailability> get() = speech.availability

    private val _jlptTypes = MutableStateFlow<Set<String>>(emptySet())
    override val jlptTypes: StateFlow<Set<String>> = _jlptTypes

    private val _skills = MutableStateFlow<List<Pair<ListeningSkill, Int>>>(emptyList())
    override val skills: StateFlow<List<Pair<ListeningSkill, Int>>> = _skills

    override val packs: StateFlow<Map<JlptLevel, PackState>> get() = recordings.packs

    override fun load() {
        // Coming back from the system's voice settings may have changed what the device can say.
        speech.refresh()
        if (_setup.value != null) return
        viewModelScope.launch { recordings.load() }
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

    private suspend fun loadTypes(levelNumber: Int) {
        val items = content.listeningItems(JlptLevel.of(levelNumber))
        _jlptTypes.value = items.map { it.type }.toSet()
        _skills.value = items.skillCounts()
    }

    override fun installVoice() = speech.installVoice()

    override fun downloadPack(level: JlptLevel) = recordings.download(level)
    override fun cancelPack(level: JlptLevel) = recordings.cancel(level)
    override fun removePack(level: JlptLevel) = recordings.remove(level)

}

// endregion

/**
 * The Listening page: pick a level and a drill. The drills are spoken by the device's Japanese
 * voice; the JLPT questions also have recorded voices to download, which need no voice.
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
    val skills by viewModel.skills.collectAsState()
    val packs by viewModel.packs.collectAsState()
    var showSkills by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<JlptLevel?>(null) }

    val current = setup
    if (current == null) {
        CourseLoading()
        return
    }
    val level = JlptLevel.of(current.levelNumber)
    val ready = availability == SpeechAvailability.Ready
    val pack = packs[level]
    // With the level's recordings on the device, its JLPT questions play without a voice.
    val jlptReady = ready || pack is PackState.Installed

    removing?.let { target ->
        PullUpAlert(
            title = "Remove the ${target.label} recordings?",
            message = "The questions stay, read by your device's voice where it has one. You can download the recordings again.",
            confirmLabel = "Remove",
            onConfirm = { viewModel.removePack(target); removing = null },
            dismissLabel = "Keep them",
            onDismiss = { removing = null },
            destructive = true
        )
    }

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
                EditorialRow(
                    glyph = "声",
                    title = "Install the Japanese voice",
                    detail = "Opens your device's voice settings. Come back here when it's done.",
                    onClick = viewModel::installVoice
                )
            }

            SpeechAvailability.Unavailable -> EditorialNote(
                if (packs.isEmpty()) {
                    "This device has no Japanese voice, so the drills can't be played here."
                } else {
                    "This device has no Japanese voice. The JLPT questions are played with recorded voices: " +
                            "download them for the level you want."
                }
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
                        label = { Text(option.label) }, colors = courseChipColors()
                    )
                }
            }

            SetupLabel("Questions")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 20).forEach { option ->
                    FilterChip(
                        selected = current.questionCount == option,
                        onClick = { viewModel.change(current.copy(questionCount = option)) },
                        label = { Text("$option") }, colors = courseChipColors()
                    )
                }
            }

            SetupLabel("Words and grammar from")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExamPool.entries.forEach { option ->
                    FilterChip(
                        selected = current.pool == option,
                        onClick = { viewModel.change(current.copy(pool = option)) },
                        label = { Text(option.label) }, colors = courseChipColors()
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
                "Written like the real paper, with a reason for every choice after you answer. " + when {
                    pack is PackState.Installed -> "Recorded voices play the speakers."
                    ready -> "Your device's voice plays every speaker: lower for men, higher for women."
                    else -> "They need the recorded voices, or a Japanese voice on the device."
                }
            )
            pack?.let { state ->
                PackRow(
                    level = level,
                    state = state,
                    onDownload = { viewModel.downloadPack(level) },
                    onCancel = { viewModel.cancelPack(level) },
                    onRemove = { removing = level }
                )
            }
            ListeningDrill.entries.filter { it.jlpt }.forEach { drill ->
                // A type the level's paper has, but with nothing written for it yet, is left out.
                val written = drill.type == null || drill.type.key in jlptTypes
                if (written || !drill.opensAt(level)) DrillRow(drill, level, jlptReady, onOpen = { open(drill) })
            }
            if (skills.isNotEmpty()) {
                EditorialRow(
                    glyph = "技",
                    title = "Train a skill",
                    detail = "One thing the paper tests at a time: ${skills.size} skills at ${level.label}",
                    state = if (jlptReady) TileState.Open else TileState.Locked,
                    onClick = if (jlptReady) {
                        { showSkills = !showSkills }
                    } else null,
                    trailing = { EditorialChip(if (showSkills) "Hide" else "Show") }
                )
                if (showSkills && jlptReady) skills.forEach { (skill, count) ->
                    EditorialRow(
                        glyph = skill.glyph,
                        title = skill.title,
                        detail = skill.detail,
                        onClick = { start(ListeningDrill.JlptMix, skill) },
                        tileSize = 44,
                        trailing = { EditorialChip("$count") }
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

/** The level's recorded voices: to download, on their way, or on the device. */
@Composable
private fun PackRow(
    level: JlptLevel,
    state: PackState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit
) {
    when (state) {
        is PackState.Offered -> EditorialRow(
            glyph = "録",
            title = if (state.failed) "The download didn't finish" else "Download recorded voices",
            detail = if (state.failed) {
                "Check the connection and tap to go on. What has arrived is kept."
            } else {
                "${level.label} · ${megabytes(state.bytes)}. A different voice for each speaker, kept on this device."
            },
            onClick = onDownload,
            trailing = { EditorialChip(if (state.failed) "Retry" else "Get") }
        )

        is PackState.Downloading -> {
            EditorialRow(
                glyph = "録",
                title = "Downloading… ${state.percent}%",
                detail = "${megabytes(state.received)} of ${megabytes(state.bytes)}. Keep the app open.",
                onClick = onCancel,
                trailing = { EditorialChip("Stop") }
            )
            EditorialProgressBar(
                fraction = state.percent / 100f,
                modifier = Modifier.padding(horizontal = EditorialMargin).padding(bottom = 8.dp)
            )
        }

        is PackState.Installed -> EditorialRow(
            glyph = "録",
            title = "Recorded voices",
            detail = "${level.label} · ${megabytes(state.bytes)} on this device",
            onClick = onRemove,
            trailing = { EditorialChip("Remove") }
        )
    }
}

private fun megabytes(bytes: Long): String = "${((bytes + 500_000) / 1_000_000).coerceAtLeast(1)} MB"

@Composable
private fun DrillRow(drill: ListeningDrill, level: JlptLevel, ready: Boolean, onOpen: () -> Unit) {
    val opens = drill.opensAt(level)
    EditorialRow(
        glyph = drill.glyph,
        title = drill.title,
        detail = drill.detail,
        state = if (opens && ready) TileState.Open else TileState.Locked,
        onClick = if (opens && ready) onOpen else null,
        trailing = if (opens) null else {
            { EditorialChip("From ${drill.fromLevel.label}") }
        }
    )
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
