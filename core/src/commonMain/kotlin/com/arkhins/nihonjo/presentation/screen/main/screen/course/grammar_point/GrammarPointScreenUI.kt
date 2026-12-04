package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarLessonContent
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point.GrammarPointScreenContract.ScreenState

@Composable
fun GrammarPointScreenUI(
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onPractise: () -> Unit
) {
    var showFurigana by rememberSaveable { mutableStateOf(true) }

    CoursePage(
        title = "Grammar",
        glyph = "文",
        onBack = navigateBack,
        actions = { FuriganaToggle(showFurigana, tint = StudyTint.Grammar) { showFurigana = !showFurigana } }
    ) {
        when (val current = state.value) {
            ScreenState.Loading -> item { CourseLoading(Modifier.padding(top = 48.dp)) }

            ScreenState.NotFound -> item {
                Text(
                    text = "This grammar point is not in this version.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp)
                )
            }

            is ScreenState.Loaded -> {
                item { GrammarLessonContent(current.level, current.point, showFurigana) }
                item {
                    CoursePrimaryButton(
                        text = "Practise this point",
                        onClick = onPractise,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp),
                        color = StudyTint.Grammar.light
                    )
                }
            }
        }
    }
}
