namespace Nihonjo.Core;

/// <summary>One part of a version: its name (none for a short list) and its changes.</summary>
public sealed record ChangeGroup(string? Title, string[] Lines);

/// <summary>One version with its day and its change groups. [Phone] marks the phone app's versions.</summary>
public sealed record ChangeRelease(string Version, DateOnly Date, bool Phone, ChangeGroup[] Groups);

/// <summary>
/// What changed in each version. The Windows app's own versions come first; below them are the
/// phone app's course and study changes that the Windows app shares. Also keeps which version the
/// learner last saw, so the page opens once after an update (a PC-only setting, never synced).
/// </summary>
public static class Changelog
{
    private const string SeenKey = "last_seen_version";

    /// <summary>The Windows app's version, as the project file names it (for example 0.1.0).</summary>
    public static string Current => typeof(Changelog).Assembly.GetName().Version?.ToString(3) ?? "0.1.0";

    /// <summary>The Windows app's own versions, newest first.</summary>
    public static readonly ChangeRelease[] Windows =
    [
        new("0.1.0", new DateOnly(2027, 1, 2), false,
        [
            new("Study", [
                "Your day's plan: reviews due, new kanji and words, catch-up days and the pace of your course",
                "Kanji flashcards, word lessons and the word reading quiz, with the keys on the keyboard",
                "Grammar lessons in pages, with a moving picture for each point and the reason each answer is right",
                "Kanji writing: trace a new kanji stroke by stroke, then write it from memory or from its picture",
                "Your own kanji and word decks, studied with the day's plan",
            ]),
            new("Reading and listening", [
                "Reading passages, the day's sentences, listening drills and the day's dialogue",
                "Kana: charts, the kana voice and kana practice",
                "Kanji pictures with each kanji's story",
                "Reader: paste any Japanese text, with furigana and each word's meaning",
            ]),
            new("Practice", [
                "Mix-ups: the grammar choices you picked by mistake, kept with their reasons and drilled",
                "Grammar look-alikes side by side, then which one fits",
                "Counters, dates and times: read and heard",
                "Word quiz kinds: pick the reading, pick the kanji, and fill the chat",
            ]),
            new("Exam and progress", [
                "Mock exams by level with each part's own clock and a mark sheet",
                "Progress, charts, memory and reviews ahead",
                "Your history, your weeks, a calendar of study days, stamps and the words waiting for a kanji",
            ]),
            new("Account and data", [
                "Sign in to keep the same progress on this PC and your phone",
                "Study data for the dictionary, course, kana voice and kanji pictures, downloaded in one go",
                "Back up and restore your progress; the backup file opens on the phone too",
                "Settings in six groups: Course, Lessons and practice, Sound and alerts, Look, Data and Help and links",
                "Search the settings, see what is new, and check for a newer version",
            ]),
        ]),
    ];

    /// <summary>
    /// The phone app's changes that the Windows app shares (course, lessons and study), newest first.
    /// Lines about the phone's own screens, vibration, widgets and speaking practice are left out.
    /// </summary>
    public static readonly ChangeRelease[] Shared =
    [
        new("1.1.0.0", new DateOnly(2027, 1, 1), true,
        [
            new("Improvements", [
                "New Waiting for kanji page on Progress: the words written in kana until their kanji are learned, and which kanji frees the most of them",
                "New kanji come in a better order: the ones that free the most waiting words are taught first",
                "The first Word quiz of new words is spread out: at most 40 a day, the oldest first",
                "Word quiz: some words are asked the other way round, and some as Fill the chat with a line from Hana or Ren",
                "Explanations of answers show the readings over their kanji",
                "A kanji with no picture of its own shows its oldest written form beside it",
                "Reviews ahead: the calendar shows how many reviews fall on each day",
                "Memory: each row names both figures, how firmly it is held today and a month from now",
            ]),
            new("Fixes", [
                "A deck's Learn and Review tabs show the same counts, and its list and filter agree with them",
                "Words waiting for a kanji you haven't learned are no longer counted as reviews",
                "Course text shows the reading over every kanji you have learned",
            ]),
        ]),
        new("1.0.2.5", new DateOnly(2027, 1, 1), true,
        [
            new("Improvements", [
                "New Memory page: every kanji and word by how firmly you hold it, the weakest first",
                "New Reviews ahead page: see every kanji and word that comes back on a day",
                "Fresh charts: a forgetting curve, rings, a week dial, a review calendar and a study-time wave",
                "A kanji's page shows the book's picture beside the kanji, with the book's description under them",
            ]),
        ]),
        new("1.0.2.4", new DateOnly(2027, 1, 1), true,
        [
            new("Improvements", [
                "Every book description was checked against the page, with its Japanese",
                "Dialogues and sentences: pick an answer, then Check, as in reading passages",
                "Listening has a list for each level showing which items you have done",
                "Progress has a Charts page: see your whole record or any range of days",
            ]),
        ]),
        new("1.0.2.2", new DateOnly(2026, 12, 31), true,
        [
            new("Improvements", [
                "Grammar is learned once and no longer comes back as reviews",
                "Reviews are spread out: a big study day no longer comes back as one big review day",
                "A word is shown in kanji only once all of its kanji are learned; until then it's in kana",
                "Reading passages and grammar examples write words with kanji not learned yet in kana",
                "The day's sentences change every day, and one is for a kanji learned earlier",
            ]),
            new("Bug fixes", [
                "Coming up counted cards that are never asked, so today showed far too many reviews",
                "A word learned yesterday now always gets its first word quiz",
                "Charts and the course pace follow your daily reset time instead of midnight",
            ]),
        ]),
        new("1.0.2.1", new DateOnly(2026, 12, 24), true,
        [
            new("Improvements", [
                "The course's sentences are asked as on the test: a word is underlined and you pick how it's read",
                "A course reading passage stays locked until the course opens it, and says what it waits for",
            ]),
            new("Bug fixes", [
                "Reading no longer stays at \"Opens after 3 more kanji\": the kanji that open the next passage are taught first",
            ]),
        ]),
        new("1.0.2.0", new DateOnly(2026, 12, 20), true,
        [
            new("Improvements", [
                "A level is finished only when everything in it is done, its reading passages included",
                "When only reading is left in a level, up to 5 passages a day so it's finished soon",
                "Pick a date of your own to finish by, instead of a JLPT exam day",
                "Daily most: the most new kanji, words and reading passages you want a day",
                "Changing your plan keeps everything you have learned and your streak",
            ]),
        ]),
        new("1.0.1.10", new DateOnly(2026, 12, 20), true,
        [
            new("Improvements", [
                "Kanji lessons open with a picture and its story",
                "Word quiz: pick the reading of a word",
                "Reading is part of each level: its passages are paced with the level before the next one starts",
                "New study data comes as one download: dictionary, course, voice and pictures",
            ]),
        ]),
        new("1.0.1.9", new DateOnly(2026, 12, 15), true,
        [
            new("Improvements", [
                "Words show their kanji once you know at least half of them, with the reading over the rest",
                "Words you learned in kana come back the next day to be taught with their kanji, up to 10 a day",
            ]),
        ]),
        new("1.0.1.8", new DateOnly(2026, 12, 14), true,
        [
            new("Improvements", [
                "Read along: in a listening drill, see the words while they are said, with the line being said lit up",
                "Hear a word again and it comes in the other voice, a woman's then a man's",
            ]),
        ]),
        new("1.0.1.1", new DateOnly(2026, 12, 6), true,
        [
            new("Grammar and exam", [
                "Grammar lessons in pages, with a moving scene that shows what each pattern does",
                "Look-alikes: は or が, に or で and more, side by side, then a drill",
                "Exam day: the whole paper as on the day, with each part's own clock and a mark sheet",
                "The pass predictor: where each level stands on the JLPT's own scale, part by part",
                "About 20 more reading passages at every level",
            ]),
        ]),
        new("1.0.0.2", new DateOnly(2026, 12, 4), true,
        [
            new("Study", [
                "Each day is a unit: new kanji first, then the words they open, a few sentences and a conversation",
                "New grammar comes when you can read its examples",
                "Reviews come before new cards, with a catch-up day when they pile up",
                "Reading opens once you know nearly all of a passage's kanji",
                "One rest day a week keeps your streak, and listening, tests and reading count as study",
            ]),
            new("Listening and exam", [
                "Listening drills: which word, meanings, numbers and times, long or short sounds, casual speech, dictation",
                "JLPT-style listening for every level, with worked examples and results by skill",
                "A listening part in mock exams and the real pass rule",
            ]),
        ]),
        new("1.0.0.1", new DateOnly(2026, 12, 3), true,
        [
            new("Course", [
                "Start from a later level, or study without an exam date at your own pace",
                "Readings over kanji you haven't learned yet, in every passage and grammar quiz",
            ]),
            new("Exam", [
                "Results show your answer and the right one for every question",
                "Save a test and continue it later",
            ]),
        ]),
        new("1.0.0.0", new DateOnly(2026, 12, 2), true,
        [
            new(null, ["First release of Nihonjo"]),
        ]),
    ];

    // ---- Shown once after an update

    /// <summary>
    /// True when the app is now a different version from the one the learner last saw, so the
    /// changelog should open once. A first start has nothing to compare with: it only notes the
    /// version and returns false, as the phone does.
    /// </summary>
    public static bool ShowAfterUpdate(UserStore store)
    {
        var seen = store.Get(SeenKey, "");
        if (seen.Length == 0)
        {
            store.Set(SeenKey, Current);
            return false;
        }
        return seen != Current;
    }

    /// <summary>The learner has seen this version's changes: the page does not open again until the next version.</summary>
    public static void MarkSeen(UserStore store)
    {
        if (store.Get(SeenKey, "") != Current) store.Set(SeenKey, Current);
    }
}
