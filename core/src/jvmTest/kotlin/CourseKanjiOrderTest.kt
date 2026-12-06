import com.arkhins.nihonjo.core.course.CourseKanjiOrder
import com.arkhins.nihonjo.core.course.KanjiOrder
import com.arkhins.nihonjo.core.course.KanjiOrderFile
import java.io.File
import kotlinx.serialization.json.Json
import com.arkhins.nihonjo.core.srs.SrsItemStatus
import com.arkhins.nihonjo.presentation.common.ScreenLetterPracticeType
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.DeckDetailsItemData
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.data.PracticeItemSummary
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.use_case.DefaultDeckDetailsCreateLetterGroupsUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CourseKanjiOrderTest {

    init {
        // The order is course content: read files/course/kanji_order.json as the app does.
        CourseKanjiOrder.current = KanjiOrder.of(
            Json { ignoreUnknownKeys = true }.decodeFromString<KanjiOrderFile>(
                File("src/commonMain/composeResources/files/course/kanji_order.json").readText()
            )
        )
    }

    // N5 as the data lists it: by frequency, with four extra kanji at the end.
    private val n5ByFrequency = ("日一国人年大十二本中長出三時行見月分後前生五間上東四今金九入学高円子外八六下来気小七山話女" +
            "北午百書先名川千水半男西電校語土木聞食車何南万毎白天母火右読友左休父雨丈無誰貼").map(Char::toString)

    private val levelKanji = CourseKanjiOrder.levels.map { level -> level.flatMap { it.kanji.map(Char::toString) } }

    @Test
    fun numbersComeFirst() {
        assertEquals("一二三四", CourseKanjiOrder.sorted(n5ByFrequency).take(4).joinToString(""))
    }

    @Test
    fun keepsEveryKanjiOnce() {
        val sorted = CourseKanjiOrder.sorted(n5ByFrequency)
        assertEquals(n5ByFrequency.sorted(), sorted.sorted())
    }

    @Test
    fun kanjiInNoThemeComeLastInTheirOwnOrder() {
        assertEquals(listOf("一", "b", "a"), CourseKanjiOrder.sorted(listOf("b", "a", "一")))
    }

    @Test
    fun everyLevelHasAllItsKanjiOnce() {
        assertEquals(listOf(84, 169, 387, 398, 1344), levelKanji.map { it.size })
        val all = levelKanji.flatten()
        assertEquals(all.size, all.toSet().size, "a kanji is in two themes")
        assertEquals(n5ByFrequency.toSet(), levelKanji[0].toSet())
        CourseKanjiOrder.levels.flatten().forEach { assertTrue(it.kanji.isNotEmpty(), it.name) }
    }

    @Test
    fun themesStartWithNumbersAndTime() {
        CourseKanjiOrder.levels.forEach { level ->
            assertTrue(level[0].name.startsWith("Numbers"), level[0].name)
            assertTrue(level[1].name.startsWith("Time"), level[1].name)
        }
        assertEquals("Mostly in names", CourseKanjiOrder.levels.last().last().name)
        assertEquals("Numbers and money", CourseKanjiOrder.themeOf("円")?.name)
        assertEquals("Food and drink", CourseKanjiOrder.themeOf("飲")?.name)
        assertNull(CourseKanjiOrder.themeOf("a"))
    }

    @Test
    fun lookAlikesAreNotTaughtTheSameDay() {
        val sorted = CourseKanjiOrder.sorted(n5ByFrequency)
        listOf("人" to "入", "右" to "左", "木" to "本", "日" to "白", "大" to "天", "母" to "毎").forEach { (a, b) ->
            assertTrue(kotlin.math.abs(sorted.indexOf(a) - sorted.indexOf(b)) > 4, "$a and $b are too close")
        }
    }

    @Test
    fun deckPageGroupsKanjiByTheme() {
        val letters = n5ByFrequency.mapIndexed { i, kanji -> letter(kanji, i) }
        val groups = DefaultDeckDetailsCreateLetterGroupsUseCase()(
            items = letters,
            visibleItems = letters,
            type = ScreenLetterPracticeType.Writing,
            probeKanaGroups = true,
            previousSelectionStates = null,
            byTheme = true
        ).groups
        assertEquals("一二三四五", groups[0].items.joinToString("") { it.character })
        assertEquals("Numbers and money", groups[0].theme?.name)
        groups.forEach { group ->
            assertTrue(group.items.size <= 6)
            assertTrue(group.items.all { CourseKanjiOrder.themeOf(it.character) == group.theme }, group.key.value)
        }
        assertEquals(n5ByFrequency.sorted(), groups.flatMap { it.items.map { it.character } }.sorted())
        assertEquals((1..groups.size).toList(), groups.map { it.index })

        val plain = DefaultDeckDetailsCreateLetterGroupsUseCase()(
            items = letters, visibleItems = letters, type = ScreenLetterPracticeType.Writing,
            probeKanaGroups = true, previousSelectionStates = null, byTheme = false
        ).groups
        assertEquals("日一国人年大", plain[0].items.joinToString("") { it.character })
        assertNull(plain[0].theme)
    }

    private fun letter(kanji: String, index: Int): DeckDetailsItemData.LetterData {
        val summary = PracticeItemSummary(null, null, null, 0, 0, SrsItemStatus.New)
        return DeckDetailsItemData.LetterData(
            character = kanji,
            positionInPractice = index,
            frequency = index,
            summaryMap = ScreenLetterPracticeType.entries.associateWith { summary }
        )
    }

}
