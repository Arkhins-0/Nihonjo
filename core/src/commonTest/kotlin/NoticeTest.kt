import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.NoticeBlock
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.noticeColumnWidths
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.noticeTextWidth
import com.arkhins.nihonjo.presentation.screen.main.screen.course.common.parseNotice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoticeTest {

    @Test
    fun aNoticeIsReadAsHeadingTableAndList() {
        val blocks = parseNotice(
            "プール　時間[じかん]\n\n曜日[ようび]　時間[じかん]\n月[げつ]　9時[くじ]\n火[か]　10時[じゅうじ]\n\n" +
                    "【お金[かね]】\n・大人[おとな] 400円[よんひゃくえん]\n　子[こ]どもは 200円[にひゃくえん]です。"
        )
        assertEquals(NoticeBlock.Heading("プール　時間[じかん]"), blocks.first())
        val table = blocks.filterIsInstance<NoticeBlock.Table>().single()
        assertEquals(3, table.rows.size)
        assertEquals(listOf("月[げつ]", "9時[くじ]"), table.rows[1])
        assertTrue(NoticeBlock.Label("【お金[かね]】") in blocks)
        assertTrue(NoticeBlock.Bullet("大人[おとな] 400円[よんひゃくえん]") in blocks)
        // an indented line with nothing to its right is a line, not a table row
        assertEquals(NoticeBlock.Line("子[こ]どもは 200円[にひゃくえん]です。"), blocks.last())
    }

    @Test
    fun aTablesFirstRowNamesItsColumnsUnlessItIsARowLikeTheOthers() {
        fun table(vararg rows: String) = NoticeBlock.Table(rows.map { it.split("|") })
        assertTrue(table("時間[じかん]|料金[りょうきん]", "午前[ごぜん]|200円[にひゃくえん]", "午後[ごご]|300円[さんびゃくえん]").titled)
        // a timetable starts with a time, a price list holds a price: both are rows like the others
        assertFalse(table("9時[くじ]|集合[しゅうごう]", "10時[じゅうじ]|出発[しゅっぱつ]", "12時[じゅうにじ]|昼[ひる]ごはん").titled)
        assertFalse(table("Aランチ|700円[ななひゃくえん]", "Bランチ|850円[はっぴゃくごじゅうえん]", "Cランチ|900円[きゅうひゃくえん]").titled)
        assertFalse(table("午前[ごぜん]|9時[くじ]", "午後[ごご]|2時[にじ]").titled)
    }

    @Test
    fun aColumnIsAsWideAsItsWidestCellAndReadingsWidenIt() {
        val rows = listOf(
            listOf("時間", "体育館", "音楽室"),
            // the last cell of a short row spreads over the columns left: it widens none
            listOf("12時", "昼休みです。ゆっくり休んでください。")
        )
        val widths = noticeColumnWidths(rows, showFurigana = false)
        assertEquals(3, widths.size)
        assertEquals(3f, widths[1])
        assertEquals(3f, widths[2])
        assertEquals(3f, noticeTextWidth("受講料[じゅこうりょう]", showFurigana = false))
        assertTrue(noticeTextWidth("受講料[じゅこうりょう]", showFurigana = true) > 6f)
    }

}
