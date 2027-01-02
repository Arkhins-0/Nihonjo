package com.arkhins.nihonjo.presentation.screen.main.screen.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.ColorBlock
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.ListGroup
import com.arkhins.nihonjo.presentation.common.editorial.ListRow
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.block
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

        // The hero: the version, big, on the accent.
        HeroBlock(
            color = accentBlockColor(),
            art = "日",
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
        ) {
            BlockEyebrow("Free and open source")
            Text(
                text = appVersionLabel(),
                fontSize = 40.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
                color = Color.White,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = resolveString { about.version(appVersionLabel()) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.86f)
            )
        }

        EditorialSection("The app", "情報")

        Row(
            modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ColorBlock(
                glyph = "源",
                title = resolveString { about.githubTitle },
                detail = resolveString { about.githubDescription },
                color = StudyTint.Skill.block,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { openLink(NihonjoGithubLink) }
            )
            ColorBlock(
                glyph = "新",
                title = resolveString { about.versionChangesTitle },
                detail = resolveString { about.versionChangesDescription },
                color = StudyTint.Grammar.block,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { shouldShowVersionChangeDialog = true }
            )
        }

        Spacer(Modifier.height(10.dp))
        ListGroup {
            // A pull-up about the app and Arkhins Studio; the full list stays on the website.
            ListRow(
                glyph = "謝",
                title = resolveString { about.creditsTitle },
                detail = "Nihonjo and Arkhins Studio; the full list is on the website",
                color = StudyTint.Dialogue.block,
                onClick = { showCredits = true }
            )
        }

    }

}
