package com.arkhins.nihonjo.presentation.screen.main.screen.listening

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.arkhins.nihonjo.core.listening.askable
import com.arkhins.nihonjo.core.listening.skillCounts
import com.arkhins.nihonjo.core.speech.JapaneseSpeech
import com.arkhins.nihonjo.core.speech.SpeechAvailability
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.presentation.common.PullUpAlert
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialNote
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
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

    private val _jlptCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val jlptCounts: StateFlow<Map<String, Int>> = _jlptCounts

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
        _jlptCounts.value = items.askable().groupingBy { it.type }.eachCount()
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
    val jlptCounts by viewModel.jlptCounts.collectAsState()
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

        // The level's real voices come first: they make the conversations sound like people.
        pack?.let { state ->
            VoicePackCard(
                level = level,
                state = state,
                onDownload = { viewModel.downloadPack(level) },
                onCancel = { viewModel.cancelPack(level) },
                onRemove = { removing = level }
            )
        }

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
            ListeningDrill.entries.filter { it.jlpt }.forEach { drill ->
                // A type the level's paper has, but with nothing written for it yet, is left out.
                val written = drill.type == null || drill.type.key in jlptTypes
                // How many items it can ask: the mix asks from all of them.
                val count = if (drill.type == null) jlptCounts.values.sum() else jlptCounts[drill.type.key]
                if (written || !drill.opensAt(level)) {
                    DrillRow(drill, level, jlptReady, count = count?.takeIf { it > 0 }, onOpen = { open(drill) })
                }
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

/** The darker end of the voice card's violet. */
private val PackDeep = Color(0xFF5B33D6)

/**
 * The level's recorded voices as a violet card, first on the page: the three voices, what they
 * are, and getting them, their download, or that they are on.
 */
@Composable
private fun VoicePackCard(
    level: JlptLevel,
    state: PackState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit
) {
    val haptic = rememberHaptic()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 8.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(StudyTint.Dialogue.light, PackDeep)))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Hana, Ren and the narrator, overlapping a little.
        val faces = listOf(ListeningCharacter.Hana, ListeningCharacter.Ren, ListeningCharacter.Narrator)
        Box(Modifier.height(44.dp).width((44 + 34 * (faces.size - 1)).dp)) {
            faces.forEachIndexed { index, character ->
                Box(Modifier.offset(x = (34 * index).dp)) { CharacterAvatar(character, size = 44.dp, ring = true) }
            }
        }

        val (title, body) = when (state) {
            is PackState.Offered -> if (state.failed) {
                "The download didn't finish" to "Check the connection and try again. What has arrived is kept."
            } else {
                "Real voices for ${level.label}" to
                        "Two-person conversations at the test's ${level.label} speed. ${megabytes(state.bytes)}, once."
            }

            is PackState.Downloading -> "Getting the ${level.label} voices… ${state.percent}%" to
                    "${megabytes(state.received)} of ${megabytes(state.bytes)}. Keep the app open."

            is PackState.Installed -> "Real voices on" to
                    "${level.label} conversations are played by Hana, Ren and the narrator. " +
                    "${megabytes(state.bytes)} on this device."
        }
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.9f)
        )

        if (state is PackState.Downloading) {
            Box(
                Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.3f))
            ) {
                Box(Modifier.fillMaxWidth(state.percent / 100f).height(6.dp).clip(CircleShape).background(Color.White))
            }
        }

        val (label, action) = when (state) {
            is PackState.Offered -> (if (state.failed) "Try again" else "↓  Get the ${level.label} voices") to onDownload
            is PackState.Downloading -> "Stop" to onCancel
            is PackState.Installed -> "Remove" to onRemove
        }
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PackDeep,
            modifier = Modifier.padding(top = 10.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable { haptic(Haptic.Tick); action() }
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

private fun megabytes(bytes: Long): String = "${((bytes + 500_000) / 1_000_000).coerceAtLeast(1)} MB"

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
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
            .then(if (open) Modifier.clickable { haptic(Haptic.Tick); onOpen() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
                .background(if (open) violet.soft else MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = drill.glyph,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = if (open) violet.color else MaterialTheme.colorScheme.outline
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = drill.title,
                style = MaterialTheme.typography.titleMedium,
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
                modifier = Modifier.clip(CircleShape).background(violet.soft).padding(horizontal = 9.dp, vertical = 4.dp)
            )
            else -> Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), MaterialTheme.colorScheme.outline)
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
