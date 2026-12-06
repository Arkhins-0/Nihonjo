package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily
import com.arkhins.nihonjo.presentation.common.ui.AppPitchLine
import com.arkhins.nihonjo.presentation.common.ui.PitchKana
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/** The pitch line over word readings, with a small example of what it looks like. */
class PitchLineSettingItem(private val pitchLine: AppPitchLine) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val scope = rememberCoroutineScope()
        val enabled = pitchLine.enabled.collectAsState().value
        Column {
            SettingsSwitchRow(
                title = "Pitch line",
                message = if (enabled) "A line over word readings shows where the voice is high"
                else "Off: readings show plain kana",
                isEnabled = enabled,
                onToggled = { scope.launch { pitchLine.setEnabled(!enabled) } },
                glyph = "音"
            )
            PitchPreview()
        }
    }

}

/** はし said two ways: the line is high where the voice is high, and steps down where it falls. */
@Composable
private fun PitchPreview() {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("How it looks", fontSize = 12.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Bottom) {
            Example("箸", "はし", 1, "chopsticks", ink)
            Example("橋", "はし", 2, "bridge", ink)
        }
        Text("Same kana, different pitch: high then low is 箸, low then high is 橋.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Example(kanji: String, kana: String, accent: Int, meaning: String, ink: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PitchKana(kana = kana, accent = accent, color = ink, fontSize = 18.sp, letterSpacing = 2.sp)
        Text(kanji, fontFamily = MaterialTheme.japaneseFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
        Text(meaning, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
