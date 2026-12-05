import com.arkhins.nihonjo.core.speech.SpeechPiece
import com.arkhins.nihonjo.core.speech.speechPieces
import kotlin.test.Test
import kotlin.test.assertEquals

class SpeechPausesTest {

    @Test
    fun pausesAfterCommasAndStops() {
        assertEquals(
            listOf(
                SpeechPiece("いいえ、", 250),
                SpeechPiece("まだです。", 450),
                SpeechPiece("すみません、", 250),
                SpeechPiece("今から出します。", 0)
            ),
            speechPieces("いいえ、まだです。すみません、今から出します。")
        )
    }

    @Test
    fun closingQuotesStayWithTheirPiece() {
        assertEquals(
            listOf(SpeechPiece("「はい。」", 450), SpeechPiece("と言いました。", 0)),
            speechPieces("「はい。」と言いました。")
        )
    }

    @Test
    fun aLineWithoutMarksIsOnePiece() {
        assertEquals(listOf(SpeechPiece("大人", 0)), speechPieces("大人"))
        assertEquals(emptyList(), speechPieces(""))
    }

    @Test
    fun slowerSpeechPausesLonger() {
        assertEquals(500, speechPieces("はい、そうです", rate = 0.5f).first().pauseMillis)
    }

}
