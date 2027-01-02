package com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseBackButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseContentMaxWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePage
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CoursePrimaryButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.CourseTonalButton
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.FuriganaToggle
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarLessonContent
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.GrammarLessonPager
import com.arkhins.nihonjo.presentation.screen.main.screen.course.grammar_point.GrammarPointScreenContract.ScreenState

@Composable
fun GrammarPointScreenUI(
    state: State<ScreenState>,
    navigateBack: () -> Unit,
    onPractise: () -> Unit
) {
    var showFurigana by rememberSaveable { mutableStateOf(true) }
    // The lesson in pages, over the whole screen, until closed or finished.
    var inLesson by rememberSaveable { mutableStateOf(false) }

    val loaded = state.value as? ScreenState.Loaded
    if (inLesson && loaded != null && loaded.point.lesson.isNotEmpty()) {
        Scaffold { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.fillMaxHeight().widthIn(max = CourseContentMaxWidth)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CourseBackButton { inLesson = false }
                        FuriganaToggle(showFurigana, tint = StudyTint.Grammar) { showFurigana = !showFurigana }
                    }
                    GrammarLessonPager(
                        level = loaded.level,
                        point = loaded.point,
                        showFurigana = showFurigana,
                        doneLabel = "Practise this point",
                        onDone = { inLesson = false; onPractise() }
                    )
                }
            }
        }
        return
    }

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
                if (current.point.lesson.isNotEmpty()) {
                    item {
                        CoursePrimaryButton(
                            text = "Start lesson · ${current.point.lesson.size} pages",
                            onClick = { inLesson = true },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            color = StudyTint.Grammar.block
                        )
                    }
                }
                item { GrammarLessonContent(current.level, current.point, showFurigana) }
                item {
                    // With a lesson to start, practising is the second step, so it steps back.
                    if (current.point.lesson.isNotEmpty()) {
                        CourseTonalButton(
                            text = "Practise this point",
                            onClick = onPractise,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp)
                                .fillMaxWidth().heightIn(min = 52.dp)
                        )
                    } else {
                        CoursePrimaryButton(
                            text = "Practise this point",
                            onClick = onPractise,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp),
                            color = StudyTint.Grammar.block
                        )
                    }
                }
            }
        }
    }
}
