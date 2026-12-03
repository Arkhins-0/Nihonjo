package com.arkhins.nihonjo.presentation.screen.main.screen.about

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.BuildConfig
import androidx.compose.foundation.Image
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.arkhins_logo
import com.arkhins.nihonjo.core.listening.ListeningRecordings
import org.koin.compose.koinInject
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialRow
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.dialog.VersionChangeDialog

/** About Nihonjo: the version, where the code lives, what changed and who made it. */
@Composable
fun AboutScreenUI(
    onUpButtonClick: () -> Unit,
    openLink: (String) -> Unit
) {

    var shouldShowVersionChangeDialog by remember { mutableStateOf(false) }
    if (shouldShowVersionChangeDialog) {
        VersionChangeDialog { shouldShowVersionChangeDialog = false }
    }

    var showCredits by remember { mutableStateOf(false) }
    if (showCredits) {
        CreditsSheet(
            onDismiss = { showCredits = false },
            openLink = openLink
        )
    }

    EditorialPage(
        title = resolveString { appName },
        glyph = "日",
        eyebrow = "About",
        onBack = onUpButtonClick
    ) {

        Row(
            modifier = Modifier.padding(horizontal = EditorialMargin),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EditorialChip(resolveString { about.version(BuildConfig.versionName) }, emphasis = true)
            EditorialChip("Free and open source")
        }

        EditorialSection("The app", "情報")

        EditorialRow(
            glyph = "源",
            title = resolveString { about.githubTitle },
            detail = resolveString { about.githubDescription },
            onClick = { openLink(NihonjoGithubLink) }
        )

        EditorialRow(
            glyph = "新",
            title = resolveString { about.versionChangesTitle },
            detail = resolveString { about.versionChangesDescription },
            onClick = { shouldShowVersionChangeDialog = true }
        )

        EditorialRow(
            glyph = "謝",
            title = resolveString { about.creditsTitle },
            detail = "The people behind Nihonjo",
            onClick = { showCredits = true }
        )

    }

}

/** One person in the credits. */
private data class Developer(
    val name: String,
    val role: String,
    val initial: String,
    val link: String,
    /** A logo shown in place of the initial badge. */
    val logo: DrawableResource? = null
)

private val Developers = listOf(
    Developer(
        name = "Arkhins",
        role = "Owner & Maintainer · arkhins.com",
        initial = "A",
        link = "https://arkhins.com",
        logo = Res.drawable.arkhins_logo
    )
)

/** Credits in a pull-up sheet, the way Arkhime shows its developers: a card per person. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreditsSheet(
    onDismiss: () -> Unit,
    openLink: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary, width = 32.dp, height = 4.dp)
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)
        ) {
            Text(
                text = "Developers",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Developers.forEachIndexed { index, developer ->
                    DeveloperCard(
                        developer = developer,
                        highlight = index == 0,
                        onClick = { openLink(developer.link) }
                    )
                }
            }
            RecordedVoices()
        }
    }
}

/** The credit each recorded voice asks for. Shown once the app lists recordings to download. */
@Composable
private fun RecordedVoices() {
    val recordings = koinInject<ListeningRecordings>()
    LaunchedEffect(recordings) { recordings.load() }
    val voices by recordings.credits.collectAsState()
    if (voices.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Recorded voices",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
        )
        voices.forEach { voice ->
            Text(text = voice, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        Text(
            text = "The listening recordings are made with VOICEVOX. They are not under the app's licence: " +
                    "each voice's own terms apply to them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
    }
}

@Composable
private fun DeveloperCard(
    developer: Developer,
    highlight: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The studio's logo when there is one, otherwise a round badge with the initial
        // (bundled, not fetched: the app works offline).
        val logo = developer.logo
        if (logo != null) {
            Image(
                painter = painterResource(logo),
                contentDescription = "${developer.name} logo",
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
            )
        } else Box(
            modifier = Modifier.size(64.dp).clip(CircleShape)
                .background(
                    if (highlight) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = developer.initial,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(start = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = developer.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = developer.role,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2
            )
        }
    }
}
