package com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.readingWaitsFor
import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.KnownWords
import com.arkhins.nihonjo.core.course.SentenceWord
import com.arkhins.nihonjo.core.course.ReadingProgressManager
import com.arkhins.nihonjo.core.course.stripFuriganaMarkup
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ReadingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.course.reading_list.ReadingListScreenContract.ScreenState

class ReadingListViewModel(
    private val viewModelScope: CoroutineScope,
    private val content: CourseContentRepository,
    private val readingProgress: ReadingProgressManager,
    private val knownWords: KnownWords,
    private val courseManager: CourseManager
) : ReadingListScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    /** Runs again each time the list comes back on screen, so scores follow what was just read. */
    override fun load(level: JlptLevel) {
        viewModelScope.launch {
            val scores = readingProgress.scores()
            val courseRuns = knownWords.get() != null
            // With a course running, a passage opens here when it opens on the Study tab: reading it
            // early showed its questions before its kanji were learned, and counted for the course.
            // Passages already read stay open to read again; levels learned stay open.
            val dashboard = if (courseRuns) courseManager.dashboard() else null
            fun lockOf(id: String): String? {
                val course = dashboard ?: return null
                if (id in scores) return null
                return when {
                    level.number < course.currentLevel.number -> "Opens when you reach ${level.label}"
                    level != course.currentLevel -> null
                    course.kanaStage -> "Opens once the kana are learned"
                    else -> course.passageKanjiToGo[id]?.let(::readingWaitsFor)
                }
            }
            val items = content.reading(level).map {
                ReadingListItem(
                    id = it.id,
                    title = stripFuriganaMarkup(it.title),
                    kind = it.kind,
                    questions = it.questions.size,
                    bestScore = scores[it.id],
                    newWords = if (!courseRuns) null else knownWords.countNew(
                        it.vocab.map { word -> SentenceWord(w = word.word, r = word.reading, en = word.meaning) }
                    ),
                    locked = lockOf(it.id)
                )
            }
            // Reading at your level: the passages open and not read yet come first, those with the
            // fewest new words at the top, then the ones already read, then those still locked.
            _state.value = ScreenState.Loaded(
                level = level,
                items = items.sortedWith(
                    compareBy<ReadingListItem> { it.locked != null }.thenBy { it.bestScore != null }.thenBy { it.newWords ?: 0 }
                )
            )
        }
    }

}
