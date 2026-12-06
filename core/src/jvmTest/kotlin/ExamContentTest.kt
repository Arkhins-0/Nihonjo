import com.arkhins.nihonjo.core.course.JlptLevel
import com.arkhins.nihonjo.core.course.ReadingFile
import com.arkhins.nihonjo.core.exam.Exam
import com.arkhins.nihonjo.core.exam.ExamConfig
import com.arkhins.nihonjo.core.exam.ExamDayShape
import com.arkhins.nihonjo.core.exam.ExamPace
import com.arkhins.nihonjo.core.exam.ExamQuestion
import com.arkhins.nihonjo.core.exam.ExamSection
import com.arkhins.nihonjo.core.exam.ExamVocabFile
import com.arkhins.nihonjo.core.exam.QuestionKind
import com.arkhins.nihonjo.core.exam.mistakeKey
import java.io.File
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The written vocabulary questions, the text-grammar passages, pacing and the mistake key. */
class ExamContentTest {

    private val json = Json { ignoreUnknownKeys = true }
    private fun file(name: String) = File("src/commonMain/composeResources/files/course/$name").readText()

    private fun balanced(text: String) = text.count { it == '[' } == text.count { it == ']' }

    @Test
    fun everyLevelHasItsVocabularyQuestions() {
        JlptLevel.entries.forEach { level ->
            val vocab = json.decodeFromString<ExamVocabFile>(file("exam_vocab_${level.fileSuffix}.json"))
            assertTrue(vocab.context.size >= 20, "${level.label} context: ${vocab.context.size}")
            assertTrue(vocab.paraphrase.size >= 20, "${level.label} paraphrase: ${vocab.paraphrase.size}")
            if (level == JlptLevel.N5) assertTrue(vocab.usage.isEmpty())
            else assertTrue(vocab.usage.size >= 15, "${level.label} usage: ${vocab.usage.size}")
            (vocab.context + vocab.paraphrase).forEach { item ->
                assertEquals(4, item.choices.size, item.id)
                assertEquals(4, item.choices.toSet().size, item.id)
                assertTrue(item.answer in 0..3, item.id)
                assertEquals(4, item.reasons.size, item.id)
                assertTrue(balanced(item.sentence), item.id)
            }
            vocab.context.forEach { assertTrue("（" in it.sentence && "）" in it.sentence, it.id) }
            vocab.paraphrase.forEach { assertEquals(1, Regex("【[^】]+】").findAll(it.sentence).count(), it.id) }
            vocab.usage.forEach { item ->
                assertEquals(4, item.choices.size, item.id)
                assertTrue(item.answer in 0..3, item.id)
                assertEquals(4, item.reasons.size, item.id)
            }
            val ids = (vocab.context + vocab.paraphrase).map { it.id } + vocab.usage.map { it.id }
            assertEquals(ids.size, ids.toSet().size, "${level.label}: an id is used twice")
        }
    }

    @Test
    fun everyTextGrammarBlankIsAskedInOrder() {
        JlptLevel.entries.forEach { level ->
            val passages = json.decodeFromString<ReadingFile>(file("text_grammar_${level.fileSuffix}.json")).passages
            assertTrue(passages.size >= 6, "${level.label}: ${passages.size} texts")
            passages.forEach { passage ->
                assertEquals("text-grammar", passage.kind, passage.id)
                assertTrue(passage.questions.size in 3..6, passage.id)
                // A mock exam's grammar part has room for one text of up to half its questions.
                assertTrue(passage.questions.size <= 6, passage.id)
                passage.questions.forEachIndexed { i, q ->
                    val blank = "（" + "${i + 1}".map { '０' + (it - '0') }.joinToString("") + "）"
                    assertEquals(blank, q.question, passage.id)
                    assertTrue(blank in passage.text, "${passage.id}: $blank")
                    assertEquals(4, q.choices.size, passage.id)
                    assertTrue(q.answer in 0..3, passage.id)
                }
            }
        }
    }

    @Test
    fun theVocabularyPartsAddUpToThePaper() {
        JlptLevel.entries.forEach { level ->
            assertEquals(ExamDayShape.vocabulary(level), ExamDayShape.vocabularyParts(level).sumOf { it.second }, level.label)
        }
    }

    private fun question(id: String, section: ExamSection, kind: QuestionKind = QuestionKind.WordReading) =
        ExamQuestion(id = id, section = section, kind = kind, prompt = id, choices = listOf("a", "b", "c", "d"))

    @Test
    fun readingGetsTheLargerShareOfTheTime() {
        val config = ExamConfig.mock(JlptLevel.N4)
        val exam = Exam(
            config,
            List(10) { question("v$it", ExamSection.Vocabulary) } + List(4) { question("r$it", ExamSection.Reading, QuestionKind.ReadingQuestion) }
        )
        val budget = ExamPace.budget(exam)
        // Shared by weight, rounded down per part: the parts add up to the test's time.
        assertTrue(kotlin.math.abs(config.minutes!! * 60L - budget.values.sum()) <= 2, "${budget.values.sum()}")
        assertTrue(budget.getValue(ExamSection.Reading) > budget.getValue(ExamSection.Vocabulary))
        assertTrue(ExamPace.budget(Exam(config.copy(minutes = null), exam.questions)).isEmpty())
    }

    @Test
    fun paceIsSaidPlainly() {
        assertEquals("on time", ExamPace.against(610, 600))
        assertEquals("3 min over", ExamPace.against(780, 600))
        assertEquals("1 min under", ExamPace.against(540, 600))
        assertEquals("2 min 5 s", ExamPace.duration(125))
    }

    @Test
    fun theSameQuestionHasTheSameKeyInAnyTest() {
        val a = question("q3", ExamSection.Vocabulary)
        assertEquals(a.mistakeKey, a.copy(id = "q17").mistakeKey)
        assertTrue(a.mistakeKey != a.copy(prompt = "other").mistakeKey)
    }
}
