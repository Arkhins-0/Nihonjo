package com.arkhins.nihonjo.presentation.dialog

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.accentBlockColor
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.arkhins_logo
import com.arkhins.nihonjo.core.update.appVersionLabel
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.SheetButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.ui.AppIconMark
import org.jetbrains.compose.resources.painterResource

/**
 * Credits, as a pull-up: the app and its maker, Arkhins Studio, in a few lines. The full list of people
 * and open projects is kept in one place, the website's credits page, which the button opens.
 */
@Composable
fun CreditsDialog(
    onOpenCredits: () -> Unit,
    onDismissRequest: () -> Unit
) {
    MultiplatformDialog(onDismissRequest) {
        Column(
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp).heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = EditorialMargin - 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroBlock(color = accentBlockColor(), art = "日") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconMark(size = 64.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Nihonjo",
                                fontSize = 30.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp,
                                color = Color.White
                            )
                            Text(
                                text = "Version ${appVersionLabel()}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                Column(Modifier.fillMaxWidth().plainCard().padding(18.dp)) {
                    Paragraph(
                        "Nihonjo is a free, open-source app for learning Japanese a little each day, from N5 to N1. " +
                                "You write kana and kanji stroke by stroke, learn words and grammar from lessons that " +
                                "build on each other, listen to conversations, and take mock JLPT tests laid out like " +
                                "the real exam. It works offline and only goes online for new lessons and updates."
                    )
                }

                Column(Modifier.fillMaxWidth().plainCard().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(Res.drawable.arkhins_logo),
                            contentDescription = "Arkhins Studio logo",
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Arkhins Studio",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Paragraph(
                        "Nihonjo is designed and built at Arkhins Studio, the studio of Arkhins, who owns and " +
                                "maintains the app. Nihonjo is open source: anyone can read its code or report a " +
                                "problem on GitHub."
                    )

                    Paragraph(
                        "The dictionary, the kanji strokes and the other open data Nihonjo uses are made by many " +
                                "people and projects. They are thanked by name on the website."
                    )
                }
            }

            Row(
                modifier = Modifier.padding(start = EditorialMargin, end = EditorialMargin, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetButton(primary = true, onClick = onOpenCredits) {
                    Text("See all credits")
                }
                SheetButton(primary = false, onClick = onDismissRequest) {
                    Text("Close")
                }
            }
            Text(
                text = "nihonjo.arkhins.com/credits",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
}
