package com.arkhins.nihonjo.presentation.screen.main.screen.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.core.update.appVersionLabel
import com.arkhins.nihonjo.presentation.common.editorial.EditorialChip
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialPage
import com.arkhins.nihonjo.presentation.common.editorial.EditorialSection
import com.arkhins.nihonjo.presentation.common.editorial.PartRow
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.dialog.CreditsDialog
import com.arkhins.nihonjo.presentation.dialog.VersionChangeDialog

/** About Nihonjo: the version, where the code lives, what changed and who made it. The full credits are on the website. */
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
        CreditsDialog(
            onOpenCredits = { openLink(NihonjoCreditsLink) },
            onDismissRequest = { showCredits = false }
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
            EditorialChip(resolveString { about.version(appVersionLabel()) }, emphasis = true)
            EditorialChip("Free and open source")
        }

        EditorialSection("The app", "情報")

        Column(
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartRow(
                glyph = "源",
                title = resolveString { about.githubTitle },
                detail = resolveString { about.githubDescription },
                tint = StudyTint.Skill,
                onClick = { openLink(NihonjoGithubLink) }
            )

            PartRow(
                glyph = "新",
                title = resolveString { about.versionChangesTitle },
                detail = resolveString { about.versionChangesDescription },
                tint = StudyTint.Grammar,
                onClick = { shouldShowVersionChangeDialog = true }
            )

            // A pull-up about the app and Arkhins Studio; the full list stays on the website.
            PartRow(
                glyph = "謝",
                title = resolveString { about.creditsTitle },
                detail = "Nihonjo and Arkhins Studio; the full list is on the website",
                tint = StudyTint.Dialogue,
                onClick = { showCredits = true }
            )
        }

    }

}
