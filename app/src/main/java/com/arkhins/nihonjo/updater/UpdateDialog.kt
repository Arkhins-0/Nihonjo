package com.arkhins.nihonjo.updater

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.InvertedButton
import com.arkhins.nihonjo.presentation.common.PullUpSheet
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString

/** The whole update in one pull-up sheet: download the release APK here, then let Android's installer take over. */
@Composable
fun UpdateDialog(controller: UpdateController) {
    val info = controller.info ?: return
    if (controller.hidden) return
    val stage = controller.stage
    val appName = resolveString { appName }
    val uriHandler = LocalUriHandler.current

    PullUpSheet(
        onDismiss = { controller.dismiss() },
        title = "Update available"
    ) {

        val bodyStyle = MaterialTheme.typography.bodyLarge
        val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant

        when (stage) {
            is UpdateStage.Downloading -> {
                Text("Downloading $appName v${info.version}…", style = bodyStyle, color = bodyColor)
                if (stage.fraction >= 0f) {
                    LinearProgressIndicator(
                        progress = { stage.fraction },
                        modifier = Modifier.fillMaxWidth(),
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Text(
                        text = "${(stage.fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }

            UpdateStage.NeedsPermission -> Text(
                "Android needs your permission to install apps from $appName. " +
                        "Turn it on, then come back and the install carries on by itself.",
                style = bodyStyle, color = bodyColor
            )

            UpdateStage.Installing -> Text("Android is asking you to confirm the install.", style = bodyStyle, color = bodyColor)
            is UpdateStage.Failed -> Text(stage.message, style = bodyStyle, color = bodyColor)
            UpdateStage.Idle -> {
                Text("$appName v${info.version} is ready to download.", style = bodyStyle, color = bodyColor)
                val notes = info.notes.trim()
                if (notes.isNotEmpty()) {
                    Text(
                        "WHAT CHANGED",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())
                    )
                }
            }
        }

        // The main action as a rose pill, then quieter ways out.
        val primary: Pair<String, () -> Unit>? = when (stage) {
            is UpdateStage.Downloading -> null
            UpdateStage.NeedsPermission -> "Open settings" to { controller.openInstallSettings() }
            UpdateStage.Installing -> "Install again" to { controller.install() }
            is UpdateStage.Failed -> "Try again" to { controller.update() }
            UpdateStage.Idle -> if (info.apkUrl != null || info.abiApks.isNotEmpty()) {
                "Update" to { controller.update() }
            } else {
                // No APK on the release: the browser is the only way through.
                "Open release page" to { uriHandler.openUri(info.releaseUrl) }
            }
        }

        Column(
            modifier = Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            primary?.let { (label, action) ->
                InvertedButton(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(label) }
            }
            if (stage == UpdateStage.Idle) {
                OutlinedButton(
                    onClick = { controller.skip() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = CircleShape
                ) { Text("Skip this version", fontWeight = FontWeight.Bold) }
            }
            TextButton(
                onClick = { controller.dismiss() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = CircleShape
            ) { Text(if (stage is UpdateStage.Downloading) "Hide" else "Later", fontWeight = FontWeight.Bold) }
        }
    }
}
