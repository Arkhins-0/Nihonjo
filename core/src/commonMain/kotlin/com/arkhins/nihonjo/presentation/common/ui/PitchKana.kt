package com.arkhins.nihonjo.presentation.common.ui

import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import org.koin.compose.koinInject
import com.arkhins.nihonjo.core.course.CourseContentRepository
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.core.course.PitchAccent
import com.arkhins.nihonjo.presentation.common.theme.japaneseFontFamily

/** A word's usual pitch accent, or null while it loads or when it isn't known. */
@Composable
fun rememberPitchAccent(kanji: String?, kana: String): Int? {
    val shown = koinInject<AppPitchLine>().enabled.collectAsState().value
    val content = koinInject<CourseContentRepository>()
    val accent by produceState<Int?>(null, kanji, kana) {
        value = PitchAccent.of(content.pitchAccents(), kanji, kana).firstOrNull()
    }
    return accent.takeIf { shown }
}

/** Whether readings show the pitch line (You > Settings > Pitch line). Off by default. */
class AppPitchLine(private val appPreferences: PreferencesContract.AppPreferences) {

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    init {
        CoroutineScope(Dispatchers.Main).launch { _enabled.value = appPreferences.pitchLineEnabled.get() }
    }

    suspend fun setEnabled(value: Boolean) {
        _enabled.value = value
        appPreferences.pitchLineEnabled.set(value)
    }
}

/**
 * The kana with a line over the morae said high, a step down where the pitch falls and a step up
 * where it rises. When the pitch falls right after the word (尾高) the step is drawn at the end, so
 * it shows the particle after it is low.
 */
@Composable
fun PitchKana(
    kana: String,
    accent: Int,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    letterSpacing: TextUnit = 3.sp
) {
    val morae = PitchAccent.morae(kana)
    if (morae.isEmpty()) return
    val highs = PitchAccent.highs(morae.size, accent)
    // What comes after the word: high for 平板, low otherwise.
    val afterHigh = accent == 0
    Row(modifier.padding(top = 4.dp)) {
        morae.forEachIndexed { index, mora ->
            val high = highs[index]
            val nextHigh = highs.getOrNull(index + 1) ?: afterHigh
            Text(
                text = mora,
                fontFamily = MaterialTheme.japaneseFontFamily,
                fontSize = fontSize,
                letterSpacing = letterSpacing,
                fontWeight = FontWeight.SemiBold,
                color = color,
                modifier = Modifier.drawBehind {
                    val stroke = 1.5.dp.toPx()
                    val top = -2.dp.toPx()
                    val tick = size.height * 0.4f
                    if (high) drawLine(color, Offset(0f, top), Offset(size.width, top), stroke)
                    if (high != nextHigh) drawLine(color, Offset(size.width, top), Offset(size.width, top + tick), stroke)
                }
            )
        }
    }
}
