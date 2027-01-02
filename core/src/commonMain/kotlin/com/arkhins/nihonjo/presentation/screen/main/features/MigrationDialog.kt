package com.arkhins.nihonjo.presentation.screen.main.features

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import com.arkhins.nihonjo.Res
import com.arkhins.nihonjo.core.user_data.database.DatabaseMigrationState
import com.arkhins.nihonjo.migration_dialog_title
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog

@Composable
fun MigrationDialog(
    currentState: DatabaseMigrationState.Running
) {

    MultiplatformDialog(
        onDismissRequest = {},
        dismissible = false,
        title = { Text(stringResource(Res.string.migration_dialog_title)) },
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().plainCard().padding(18.dp).animateContentSize()
            ) {
                Text(currentState.message)
                val progress = currentState.progress
                if (progress != null && progress.total > 0) {
                    LinearProgressIndicator(
                        progress = { progress.run { current.toFloat() / total } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        buttons = {}
    )

}