package com.arkhins.nihonjo.presentation.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkhins.nihonjo.presentation.common.MultiplatformDialog
import com.arkhins.nihonjo.presentation.common.SheetButton
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCard
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.arkhins.nihonjo.core.app_data.DictionaryUpdateRecord
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject

/**
 * What changed in each version, newest first: the version as a coloured tag with its date, then
 * each part (Study, Listening...) in its own colour with its changes as dotted lines.
 */
@Composable
fun VersionChangeDialog(
    onDismissRequest: () -> Unit
) {

    // Dictionaries downloaded since the app was installed, above the app's own versions.
    val dictionaryUpdater = koinInject<DictionaryUpdater>()
    val dictionaries by produceState(emptyList<DictionaryUpdateRecord>()) {
        value = dictionaryUpdater.history()
    }

    MultiplatformDialog(onDismissRequest) {
        Column(
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp).heightIn(max = 600.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialMargin),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = resolveString { about.versionChangesTitle },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "新",
                    fontSize = 44.sp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth()
            ) {
                dictionaries.forEachIndexed { index, record ->
                    dictionary(record, latest = index == 0)
                }
                version("1.1.0.0", LocalDate(2027, 1, 1), latest = true) {
                    """
                    Improvements
                    - A new look on every page, in flat colour: one solid block at the top for what to do now, colour blocks for the main choices, and grouped lists for the rest
                    - Numbers come first: counts, scores and percentages are set big on lists, decks, tests and results
                    - Study: today's next part, a progress ring and Start in one block, then today's parts as a numbered path
                    - Practice: the mock exam, then listening and reading as colour blocks, and your weak spots with their counts
                    - Progress: your streak at the top, today's figures, each level with its ring, and every chart with its key figure
                    - You: what you are studying, your streak and your exam date in one block, and the settings in six groups: Course, Lessons and practice, Sound and alerts, Look, Data and account, Help and links
                    - Settings are named and described more plainly, and each choice opens a list with a line on what it does
                    - Choose your accent colour under You, Look: ten colours named after Japanese ones, from rose to sakura
                    - Reviews ahead: the calendar shows how many reviews fall on each day
                    - Memory: each row names both figures, how firmly it is held today and a month from now
                    - The tabs float in a dock, with the current tab filled in your accent colour
                    - Grammar and reading lists start with how far you are and a button for the next one, and can be filtered
                    - The mock exam picks its level, N5 to N1, in one block
                    - A finished part is stamped 済
                    - Data and account starts with your account and sync, then backup and history
                    - The listening list is the first row on the Listening page
                    - Finished shows kanji, words and grammar for each level
                    - The Strength dial's figure fits inside its rings
                    - New Waiting for kanji page on Progress: the words written in kana until their kanji are learned, and which kanji frees the most of them, with a button to learn it now
                    - New kanji come in a better order: the ones that free the most waiting words are taught first
                    - The first Word quiz of new words is spread out: at most 40 a day, the oldest first, so a long study day no longer lands as one huge quiz
                    - Word quiz: the choices are in two columns, and some words are asked the other way round: pick the kanji from the reading and meaning, or from hearing the word
                    - Kanji flashcards: some are asked as Spot the twin, the kanji picked among the ones it is mixed up with
                    - Word quiz: some words are asked as Fill the chat, a line from Hana or Ren with the word left out, to pick from four
                    - Write kanji: some reviews are asked as Write from the picture, with the kanji's picture beside its meaning
                    - A new kanji: what it is made of is now above how it is read. A swipe stops at the end of the page, and the next one turns it
                    - A new kanji's last page can be pulled up to go on: a circle fills with the pull, a vibration says letting go will go on, and pulling back lets it off
                    - A stamp's share picture is a colour block with the stamp as a seal, what it was earned for, and how many stamps are earned
                    - Explanations of answers show the readings over their kanji
                    - A kanji with no picture of its own shows its oldest written form (oracle bone, bronze or seal script) beside it

                    Fixes
                    - A deck's Learn and Review tabs show the same counts, and its list and filter agree with them
                    - Words waiting for a kanji you haven't learned are no longer counted as reviews: the Word quiz, Coming up and Reviews ahead show what a session really has
                    - Course text shows the reading over every kanji you have learned; Readings over kanji is now Learned kanji, Every kanji or Never
                    - Progress scrolls smoothly and no longer jumps back to the top
                    - Kanji and word practice keep your accent colour all the way through
                    - Stamps are no longer cut off at the top, and today's square in the year calendar keeps its whole outline
                    - ボタン (button) was in the N5 words twice, one of them opening the dictionary's entry for a peony; it is there once now
                    """
                }
                version("1.0.2.5", LocalDate(2027, 1, 1)) {
                    """
                    Improvements
                    - New Memory page: every kanji and word by how firmly you hold it, the weakest first, with a button to review them
                    - New Reviews ahead page: pick a day, or swipe, to see every kanji and word that comes back on it
                    - Fresh charts: a dot for every item you know, a forgetting curve, rings, a week dial, a review calendar and a study-time wave
                    - Charts fit the card, so a shared picture always shows the whole chart
                    - A kanji's page shows the book's picture beside the kanji, with the book's description under them
                    - The kanji lesson is two pages: the kanji stays at the top while its readings scroll under it
                    - Kanji flashcards read the readings aloud as the answer shows, when Play words in practice is on
                    - Reading passages scroll down to your score after Check
                    """
                }
                version("1.0.2.4", LocalDate(2027, 1, 1)) {
                    """
                    Improvements
                    - The kanji lesson shows the book's picture beside the kanji written in colour, with the book's description as text and its key word highlighted
                    - Every book description was checked against the page, with its Japanese
                    - Reading passages read notices aloud too
                    - Dialogues and sentences: pick an answer, then Check, as in reading passages
                    - Listening has a list for each level showing which items you have done
                    - Progress has a Charts page: see your whole record or any range of days
                    """
                }
                version("1.0.2.3", LocalDate(2027, 1, 1)) {
                    """
                    Improvements
                    - The kanji lesson shows the book's own page for the kanji, as wide as the screen: the kanji, its picture and the book's description of it
                    - Kanji Look and Learn's page comes first, and Kanji Pict-O-Graphix's where Look and Learn has none, so nearly every N5 and N4 kanji has one
                    """
                }
                version("1.0.2.2", LocalDate(2026, 12, 31)) {
                    """
                    Improvements
                    - Grammar is learned once and no longer comes back as reviews
                    - Reviews are spread out: a big study day no longer comes back as one big review day
                    - A word is shown in kanji only once all of its kanji are learned; until then it's in kana
                    - Reading passages and grammar examples write words with kanji not learned yet in kana
                    - The kanji lesson shows the book's picture and hint, or the app's own picture when the book has none
                    - The memory ring is one whole ring, with thin lines between its parts
                    - The day's sentences change every day, and one is for a kanji learned earlier
                    Bug fixes
                    - "Coming up" counted cards that are never asked (grammar, a word's old flashcard), so today showed far too many reviews
                    - The memory chart counted those cards too, so words looked like they were fading
                    - A word learned yesterday now always gets its first word quiz, even on days with no other quiz cards due
                    - A word sent back from a test now really comes back in your reviews
                    - The home screen widget counts the word quiz in its words due
                    - Repairing a missing course deck no longer resets your daily maximums
                    - Charts, the home dashboard and the course pace follow your daily reset time instead of midnight
                    - "Keep both" on a sync conflict keeps the days you studied without reviews and the kanji you marked as known
                    """
                }
                version("1.0.2.1", LocalDate(2026, 12, 24)) {
                    """
                    Improvements
                    - The course's sentences are asked as on the test: a word is underlined and you pick how it's read
                    - In Library, a course reading passage stays locked until the course opens it, and says what it waits for
                    - The kanji picture page has the picture's story in one centred line under the picture
                    Bug fixes
                    - Reading no longer stays at "Opens after 3 more kanji": the kanji that open the next passage are taught first
                    """
                }
                version("1.0.2.0", LocalDate(2026, 12, 20)) {
                    """
                    Improvements
                    - A level is finished only when everything in it is done, its reading passages included: the next level starts after that
                    - When only reading is left in a level, up to 5 passages a day so it's finished soon
                    - Pick a date of your own to finish by, instead of a JLPT exam day
                    - Daily most: the most new kanji, words and reading passages you want a day, whatever the date asks. The plan shows when you finish at it
                    - Changing your plan keeps everything you have learned and your streak
                    Bug fixes
                    - The level path on Study counts reading, as Progress does, so a level no longer shows Done with passages unread
                    - Saving your plan in a course that began with kana keeps its kana decks instead of making new ones
                    """
                }
                version("1.0.1.10", LocalDate(2026, 12, 20)) {
                    """
                    Improvements
                    - Kanji lessons open with a picture and its story
                    - Decks have Learn and Review tabs: learn a deck again like the course, without moving its reviews
                    - Word quiz: pick the reading of a word, in deck reviews and in the course
                    - Reading is part of each level: its passages are paced with the level before the next one starts
                    - New study data comes as one download, asked for when it's out: dictionary, course, voice and pictures
                    Bug fixes
                    - Kanji decks are grouped by theme again
                    - A session counts for the day it began, even if it ends after midnight
                    - 日曜日 is broken down into all three of its kanji
                    """
                }
                version("1.0.1.9", LocalDate(2026, 12, 15)) {
                    """
                    Improvements
                    - Words show their kanji once you know at least half of them, with the reading over the rest (月曜日 once 月 and 日 are learned)
                    - Words you learned in kana come back the next day to be taught with their kanji, up to 10 a day
                    - The kanji parts on Study are named for what they do: Write kanji, and Kanji flashcards for the ones you have written
                    Bug fixes
                    - Reading no longer waits on one passage: the easiest one you can read opens
                    - Words and sentences are always said in the women's voice, and start sooner
                    """
                }
                version("1.0.1.8", LocalDate(2026, 12, 14)) {
                    """
                    Improvements
                    - Read along: in a listening drill, see the words while they are said, with the line being said lit up
                    - Hear a word again and it comes in the other voice, a woman's then a man's
                    - Sentences you save words from in Read anything now go with your backups and sync
                    """
                }
                version("1.0.1.7", LocalDate(2026, 12, 13)) {
                    """
                    Improvements
                    - Charts on Progress: memory, strength by part, completed, growth as a share of your course, reviews coming up, your week, study time and test scores
                    - Your history (You > Data and account): everything since your first day, with a square for every day, each month, records and milestones
                    - Share any chart, history card or earned stamp as a picture

                    Bug fixes
                    - Study more opens Sentences again, with new sentences
                    - The update sheet shows the release notes neatly formatted
                    """
                }
                version("1.0.1.6", LocalDate(2026, 12, 13)) {
                    """
                    Improvements
                    - Anime style: a switch under the women's voice makes it brighter and a little quicker
                    - The Windows app looks and works like the Android app
                    - A fresh dictionary from this month's JMdict, KANJIDIC2 and KanjiVG: more meanings and example sentences
                    - N1 and N2 exam questions checked again, with a few readings and wordings fixed

                    Bug fixes
                    - The Windows app opens again
                    """
                }
                version("1.0.1.5", LocalDate(2026, 12, 12)) {
                    """
                    Improvements
                    - The voice reads each sentence as written, kanji and all, so words keep their own rise and fall instead of running together

                    Bug fixes
                    - The day's dialogue counts as done only once you answer it, not when you open it
                    """
                }
                version("1.0.1.4", LocalDate(2026, 12, 9)) {
                    """
                    Improvements
                    - Vibration: a page of its own with Light, Normal and Strong, and switches for taps, answers, writing strokes, page turns, milestones and the league
                    - Words are taught in kana until you learn their kanji, then once more with the kanji
                    - Kanji and word pages open much faster
                    - The dictionary updates itself when a new one is out, without a new app; Settings can allow mobile data
                    - Sync: Keep both joins this device's and your account's progress when both changed
                    - Your progress syncs once a day in the background, even when the app stays closed

                    Bug fixes
                    - Readings over kanji line up without gaps
                    - A kanji with no parts no longer shows an empty "Made of"
                    - The league shows the hours left on its last day, and when it ends
                    - Signing out waits until your progress is synced, and says how to sync it
                    - An update of the same version number is offered when it is newer
                    """
                }
                version("1.0.1.3", LocalDate(2026, 12, 8)) {
                    """
                    Bug fixes
                    - Study more brings back one more reading passage and one more dialogue each time, also after reading in the Library
                    - Each finished Dialogue moves on to a new conversation
                    - Say it: the sentence sits on one line again, kana no longer float up
                    - Say it: tries the phone's other speech services and asks for Japanese when it is missing
                    - Pitch line: your line starts and ends with your voice; background noise and stray jumps are left out

                    Improvements
                    - Account: name and photo open once your email is confirmed, and the app tells you why
                    """
                }
                version("1.0.1.2", LocalDate(2026, 12, 6)) {
                    """
                    Speaking
                    - Speaking check: say an example sentence and see which parts were heard
                    - Shadowing: record yourself after an example and compare the pitch lines
                    - Pitch accent: a line over the high part of a word's reading, turn it on in Settings

                    Reading and words
                    - Read anything takes a photo or the camera: menus, signs and book pages
                    - Tap an unknown word in your own text to save it as a card
                    - Readings over kanji: only over kanji you don't know yet, always or never
                    - Draw to search: write a kanji with your finger in the dictionary
                    - The read-aloud bar pulses with the voice

                    Grammar
                    - Every grammar pattern has its moving scene now, は, が and も included
                    - Scenes keep still when the phone's animations are turned off, and fit narrow phones

                    Exam
                    - The vocabulary part as on the real paper: words in context, paraphrase and usage
                    - Text grammar: a short text with numbered blanks, as the grammar paper ends
                    - Redo my mistakes: questions you got wrong come back until you get each right twice
                    - Time in the result: how long each part took, against its share of the time

                    Listening and numbers
                    - Picture listening for N5 to N3: pick the picture that matches what you hear
                    - Counters, dates and times: a drill for つ, 本, 枚, 人, ついたち, はつか and more

                    And
                    - Six colourful home-screen widgets
                    - Tap a day in the calendar on Progress to see what you studied
                    - Weekly league: join to see your week's reviews beside up to 29 other learners
                    - Pull down on the league to bring it up to date
                    - Signing in syncs your progress; signing out syncs it, then clears this phone
                    - Account: your Google name and photo, or pick your own name and photo
                    - A short swipe turns the page in kanji lessons
                    - New lessons and listening arrive by themselves, without an app update
                    - App updates must be installed to carry on
                    - More colour across the app
                    - Support Nihonjo: Sponsor on GitHub or buy a coffee, from the You tab
                    - Credits: a short page about Nihonjo and Arkhins Studio
                    - Test builds show -α or -β after the version number
                    """
                }
                version("1.0.1.1", LocalDate(2026, 12, 6)) {
                    """
                    Grammar
                    - Grammar lessons in pages, with a moving scene that shows what each pattern does
                    - Look-alikes: は or が, に or で, ば, たら, と or なら and more, side by side, then a drill
                    - Mix-ups: the grammar you pick by mistake is kept with its reasons, ready to drill
                    - Every answer says why it is right, and why the one you picked is wrong
                    - New words in a sentence show as chips with their reading and meaning

                    Exam
                    - Exam day: the whole paper as on the day, with each part's own clock, breaks and a mark sheet
                    - The pass predictor: where each level stands on the JLPT's own scale, part by part

                    Reading
                    - About 20 more passages at every level, and passages you can read with fewest new words come first

                    Progress
                    - Your weeks: reviews per week, with your personal best

                    And
                    - More colour: practice, exams, listening, the dictionary, kanji pages and lists
                    - You is sorted into pages, with a search, Check for updates and the version
                    - Everything in Nihonjo: every feature with a small preview, at the end of the tutorial and in You
                    """
                }
                version("1.0.1.0", LocalDate(2026, 12, 5)) {
                    """
                    A colourful new look
                    - Study is a goal card with each part of the day as a coloured tile
                    - Deck pages, the deck editor, word cards and every pull-up redone, with big rounded buttons
                    - Colour bursts when you finish: a practice, a passed exam, a day, new words, a new level
                    - A new flashcard layout

                    Practice
                    - A new Practice tab: mock exams, listening, reading and your weak spots in one place
                    - Read anything: paste Japanese, get readings over the words, tap any word for its meaning

                    Grammar
                    - Every grammar point says when to use it: casual, polite, formal, written or literary
                    - Furigana sits neatly over grammar examples and sentences, without gaps

                    Kanji and words
                    - N5 to N1 kanji are taught by theme (numbers, time, people, places...) with look-alikes kept apart
                    - A kanji or kana you already wrote skips the one-minute step
                    - Look-alike kanji in spelling questions, like the exam (体む for 休む)
                    - A 丶 written as a tick counts as right

                    Progress
                    - Stamps to collect for streaks, kanji, words, grammar, reading and levels
                    - Your longest streak

                    Listening
                    - Choose the voices: a woman's and a man's, with a sample on each tap
                    - The voice pauses at 、 and 。
                    """
                }
                version("1.0.0.2", LocalDate(2026, 12, 4)) {
                    """
                    A new look
                    - A short start: a few questions, one a screen, and a quick check that finds your level
                    - Colours for each part of the day, vibration on taps (turn it off in You)
                    - Swipe a card with its answer showing: left for Again, right for Good

                    Study
                    - Each day is a unit: new kanji first, then the words they open, a few sentences and a conversation
                    - New grammar comes when you can read its examples
                    - How well you remember each kanji and word, and "I know this already" on its page
                    - Trouble spots: practise the kanji and words you keep missing
                    - Study more shows what it adds
                    - Reviews come before new cards, with a catch-up day when they pile up, and the minutes a day on your pace
                    - Reading opens once you know nearly all of a passage's kanji
                    - Guess a new word from its kanji before it's shown, with a different example sentence each day
                    - One rest day a week keeps your streak, and listening, tests and reading count as study

                    Listening
                    - Your phone's Japanese voices: a woman's voice for the women and a man's for the men
                    - Read aloud lights up each paragraph of a passage as it is read
                    - Shadow it: say each line of a conversation after the speaker
                    - Listening drills: which word, meanings, numbers and times, long or short sounds, casual speech, dictation
                    - JLPT-style listening for every level, with worked examples and results by skill

                    Exam
                    - A listening part in mock exams, ★ ordering questions and the real pass rule
                    """
                }
                version("1.0.0.1", LocalDate(2026, 12, 3)) {
                    """
                    Course
                    - New kanji and kana are learned by writing them, then reviewed on flashcards (you can turn writing off at setup)
                    - Start from a later level, or study without an exam date at your own pace
                    - Readings over kanji you haven't learned yet, in every passage and grammar quiz
                    - The course no longer overwrites your Daily limits

                    Progress
                    - A new Progress page with your streak and a review forecast
                    - A new day starts at 4 AM

                    Exam
                    - See how many questions are answered, unanswered and flagged while you take a test
                    - Results show your answer and the right one for every question
                    - Save a test and continue it later
                    - When time runs out, you choose whether the result is saved
                    """
                }
                version("1.0.0.0", LocalDate(2026, 12, 2)) {
                    """
                    - First release of Nihonjo
                    """
                }
            }

            Row(modifier = Modifier.padding(start = EditorialMargin, end = EditorialMargin, top = 12.dp)) {
                SheetButton(primary = true, onClick = onDismissRequest) {
                    Text(resolveString { about.versionChangesButton })
                }
            }

        }
    }

}

/** One part of a version: its name (none for a short list) and its changes. */
private class ChangeGroup(val title: String?, val lines: List<String>)

private fun parseChanges(text: String): List<ChangeGroup> {
    val groups = mutableListOf<ChangeGroup>()
    var title: String? = null
    var lines = mutableListOf<String>()
    fun flush() {
        if (title != null || lines.isNotEmpty()) groups += ChangeGroup(title, lines)
        title = null
        lines = mutableListOf()
    }
    text.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
        if (line.startsWith("- ")) lines += line.removePrefix("- ")
        else {
            flush()
            title = line
        }
    }
    flush()
    return groups
}

private val GroupTints = listOf(
    StudyTint.Kanji, StudyTint.Words, StudyTint.Grammar, StudyTint.Sentences, StudyTint.Dialogue, StudyTint.Skill
)

private val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun LazyListScope.version(
    versionNumber: String,
    releaseDate: LocalDate,
    latest: Boolean = false,
    changes: () -> String
) {
    val groups = parseChanges(changes())
    item(key = "v$versionNumber") {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = EditorialMargin, end = EditorialMargin, top = 20.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tagColor = if (latest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
            val tagText = if (latest) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Text(
                text = versionNumber,
                color = tagText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.background(tagColor, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Box(Modifier.weight(1f))
            Text(
                text = "${releaseDate.dayOfMonth} ${Months[releaseDate.monthNumber - 1]} ${releaseDate.year}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    groups.forEachIndexed { index, group ->
        item(key = "v$versionNumber-$index") {
            val tint = GroupTints[index % GroupTints.size]
            ChangeGroupBlock(group, if (latest) tint.color else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A dictionary update: its number and day, then what changed, from the notes it was published with. */
private fun LazyListScope.dictionary(record: DictionaryUpdateRecord, latest: Boolean) {
    item(key = "dict${record.version}") {
        val date = Instant.fromEpochMilliseconds(record.appliedAt)
            .toLocalDateTime(TimeZone.currentSystemDefault()).date
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = EditorialMargin, end = EditorialMargin, top = 20.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tint = StudyTint.Words.color
            Text(
                text = "Dictionary ${record.version}",
                color = if (latest) Color.White else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(
                        if (latest) StudyTint.Words.block else MaterialTheme.colorScheme.surfaceContainerHigh,
                        CircleShape
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Box(Modifier.weight(1f))
            Text(
                text = "${date.dayOfMonth} ${Months[date.monthNumber - 1]} ${date.year}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val lines = record.notes.split('\n', ';').map { it.trim().removePrefix("- ") }.filter { it.isNotEmpty() }
        ChangeGroupBlock(
            ChangeGroup("Dictionary", lines.ifEmpty { listOf("Fixes to words, kanji and sentences") }),
            if (latest) StudyTint.Words.color else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChangeGroupBlock(group: ChangeGroup, color: Color) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = EditorialMargin - 8.dp, vertical = 5.dp)
            .plainCard()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        group.title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier
            )
        }
        group.lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.padding(top = 8.dp).size(6.dp).background(color, CircleShape)
                )
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
