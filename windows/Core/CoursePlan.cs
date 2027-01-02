using System.Globalization;
using System.Text.Json.Nodes;

namespace Nihonjo.Core;

/// <summary>A pace of the learner's own, for a course with no exam date: so much new a day.</summary>
public sealed record CoursePace(string Id, string Label, int Kanji, int Words, int Grammar, string Time)
{
    public static readonly CoursePace[] All =
    [
        new("light", "Light", 3, 10, 2, "about 15 minutes a day"),
        new("steady", "Steady", 5, 20, 3, "about 30 minutes a day"),
        new("fast", "Fast", 10, 40, 5, "an hour or more a day"),
    ];

    public static CoursePace? Of(string? id) => All.FirstOrDefault(p => p.Id == id);
}

/// <summary>
/// What the learner chose for the course, as the phone keeps it in "course_settings": the level aimed
/// for, the exam date or a pace of their own, the days kept for review, the level started from, and
/// the most new material a day. Levels are JLPT numbers: 5 for N5 … 1 for N1.
/// </summary>
public sealed record CourseSettings(
    int TargetLevel, DateOnly ExamDate, int ReviewDays, int StartLevel, CoursePace? Pace, bool OwnDeadline,
    bool Writes, bool KanaFirst, int? MaxKanji, int? MaxWords, int? MaxReading)
{
    public const int DefaultReviewDays = 30;
    public static readonly int[] ReviewDaysChoices = [0, 14, 30, 60];

    /// <summary>The levels the course teaches, easiest first.</summary>
    public List<int> Levels => Enumerable.Range(0, Math.Max(1, StartLevel - TargetLevel + 1)).Select(i => StartLevel - i).ToList();

    public static CourseSettings? Parse(JsonObject? course)
    {
        if (course == null) return null;
        static long? Number(JsonNode? node) => node is JsonValue value && value.TryGetValue<long>(out var number) ? number : null;
        static string? Text(JsonNode? node) => node is JsonValue value && value.TryGetValue<string>(out var text) ? text : null;
        static bool? Flag(JsonNode? node) => node is JsonValue value && value.TryGetValue<bool>(out var flag) ? flag : null;
        var target = (int)Math.Clamp(Number(course["targetLevel"]) ?? 5, 1, 5);
        var start = (int)Math.Clamp(Number(course["startLevel"]) ?? 5, target, 5);
        if (!DateOnly.TryParseExact(Text(course["examDate"]), "yyyy-MM-dd", CultureInfo.InvariantCulture, DateTimeStyles.None, out var exam))
            exam = DateOnly.FromDateTime(DateTime.Today).AddYears(1);
        static int? Most(long? value) => value is > 0 ? (int)Math.Min(value.Value, 500) : null;
        return new CourseSettings(target, exam, (int)Math.Max(0, Number(course["reviewDays"]) ?? DefaultReviewDays), start,
            CoursePace.Of(Text(course["ownPace"])), Flag(course["ownDeadline"]) ?? false,
            // New kanji learned by writing them: on for phones when never chosen, off on a PC.
            Flag(course["learnByWriting"]) ?? false, Flag(course["kanaFirst"]) ?? false,
            Most(Number(course["maxKanjiPerDay"])), Most(Number(course["maxWordsPerDay"])), Most(Number(course["maxReadingPerDay"])));
    }
}

/// <summary>What is still to be started in one level.</summary>
public sealed record LevelWork(int Level, int Kanji, int Vocab, int Grammar, int Reading = 0)
{
    public bool IsEmpty => Kanji <= 0 && Vocab <= 0 && Grammar <= 0 && Reading <= 0;
}

/// <summary>How far one level of the course has come.</summary>
public sealed record CourseLevel(int Level, int KanjiLearned, int KanjiTotal, int VocabLearned, int VocabTotal,
    int GrammarLearned, int GrammarTotal, int ReadingDone, int ReadingTotal)
{
    public bool Unfinished => KanjiLearned < KanjiTotal || VocabLearned < VocabTotal || GrammarLearned < GrammarTotal || ReadingDone < ReadingTotal;

    public int Done => KanjiLearned + VocabLearned + GrammarLearned + ReadingDone;

    public int Total => KanjiTotal + VocabTotal + GrammarTotal + ReadingTotal;
}

/// <summary>
/// How much is left and the daily pace that finishes it. Levels are taken one at a time: new material
/// comes only from [CurrentLevel], and the per-day numbers finish that level in [LevelDaysLeft] days.
/// Reviews cover every level already started.
/// </summary>
public sealed record CoursePlan(
    int DaysLeft, int StudyDaysLeft, int KanjiRemaining, int VocabRemaining, int GrammarRemaining, int CurrentLevel,
    int LevelDaysLeft, int KanjiPerDay, int VocabPerDay, int GrammarPerDay, int ReadingPerDay, bool AllStarted,
    bool ExamReached = false, DateOnly? FinishDate = null, bool BehindSchedule = false, bool OwnPace = false,
    DateOnly? ProjectedFinish = null, bool HeldByDailyMost = false)
{
    /// <summary>Days kept free before the exam for review.</summary>
    public int ReviewDays => DaysLeft - StudyDaysLeft;
}

/// <summary>Reviews have piled up: new cards wait until fewer than [ResumesBelow] are due.</summary>
public sealed record CatchUp(int Reviews, int ResumesBelow);

/// <summary>Exam dates and the daily pace that finishes the course before one. The phone's planner, rule for rule.</summary>
public static class CoursePlanner
{
    // The most new material a day, however close the exam: about 70 new items, which grow to some 700
    // reviews a day. More than that isn't learned, only seen.
    private const int MaxKanjiPerDay = 15;
    private const int MaxWordsPerDay = 40;
    private const int MaxGrammarPerDay = 6;
    private const int OwnPaceReadingPerDay = 3;
    private const int MaxReadingPerDay = 5;

    /// <summary>Reviews a day for each new card a day, once the reviews have built up.</summary>
    public const int ReviewsPerNewCard = 10;

    /// <summary>Never fewer reviews than this make a catch-up day.</summary>
    public const int CatchUpMinimum = 150;

    /// <summary>Above this many minutes a day the pace is called out as hard to keep up.</summary>
    public const int HeavyDayMinutes = 60;

    /// <summary>New cards wait while this many reviews are due: a day and a half's worth at [newPerDay] new a day.</summary>
    public static int CatchUpAt(int newPerDay) => Math.Max(CatchUpMinimum, newPerDay * ReviewsPerNewCard * 3 / 2);

    /// <summary>Minutes a day at [newPerDay] new items once the reviews have built up.</summary>
    public static int DailyMinutes(int newPerDay) => (newPerDay * 30 + newPerDay * ReviewsPerNewCard * 8 + 59) / 60;

    // Rough effort: a kanji takes about two words' time, a grammar point about three, a passage about four.
    private static long Work(LevelWork level) =>
        Math.Max(0, level.Kanji) * 2L + Math.Max(0, level.Vocab) + Math.Max(0, level.Grammar) * 3L + Math.Max(0, level.Reading) * 4L;

    private static int Capped(int left, int days, int cap, int? own) =>
        left <= 0 ? 0 : Math.Max(1, Math.Min(Math.Min((left + days - 1) / days, cap), own ?? int.MaxValue));

    // Days a level takes when spread over [days], each kind of material held to its daily most.
    private static int LevelDaysAt(LevelWork level, int days, CourseSettings most)
    {
        int Take(int left, int cap, int? own)
        {
            if (left <= 0) return 0;
            var perDay = Capped(left, days, cap, own);
            return (left + perDay - 1) / perDay;
        }
        return new[]
        {
            Take(level.Kanji, MaxKanjiPerDay, most.MaxKanji), Take(level.Vocab, MaxWordsPerDay, most.MaxWords),
            Take(level.Grammar, MaxGrammarPerDay, null), Take(level.Reading, MaxReadingPerDay, most.MaxReading), 1,
        }.Max();
    }

    /// <summary>
    /// The plan of a course with an exam date. [remaining] lists every course level, easiest first; the
    /// first with anything left is the current one. Study days are shared between the unfinished levels
    /// by how much each holds, so working one level at a time still finishes everything before the exam.
    /// </summary>
    public static CoursePlan Plan(CourseSettings course, IReadOnlyList<LevelWork> remaining, DateOnly today)
    {
        var daysLeft = Math.Max(0, course.ExamDate.DayNumber - today.DayNumber);
        // New material ends on a fixed date, the review days before the exam.
        var finishDate = course.ExamDate.AddDays(-Math.Max(0, course.ReviewDays));
        var daysToFinish = finishDate.DayNumber - today.DayNumber;
        // Past the finish date with material left: carry on up to the exam instead.
        var behind = daysToFinish < 1 && remaining.Any(l => !l.IsEmpty);
        var studyDays = Math.Max(1, daysToFinish >= 1 ? daysToFinish : daysLeft);

        var open = remaining.Where(l => !l.IsEmpty).ToList();
        var current = open.FirstOrDefault();
        var totalWork = open.Sum(Work);
        int DaysFor(LevelWork level) => totalWork == 0 ? studyDays : Math.Max(1, (int)(studyDays * Work(level) / totalWork));
        var levelDays = current != null ? DaysFor(current) : studyDays;
        // On exam day and after it, nothing new.
        var examReached = daysLeft == 0;
        int PerDay(int left, int cap, int? own) => examReached ? 0 : Capped(left, levelDays, cap, own);

        var projected = today.AddDays(open.Sum(level => LevelDaysAt(level, DaysFor(level), course)));
        var anyMost = course.MaxKanji != null || course.MaxWords != null || course.MaxReading != null;
        return new CoursePlan(
            DaysLeft: daysLeft,
            StudyDaysLeft: studyDays,
            KanjiRemaining: remaining.Sum(l => Math.Max(0, l.Kanji)),
            VocabRemaining: remaining.Sum(l => Math.Max(0, l.Vocab)),
            GrammarRemaining: remaining.Sum(l => Math.Max(0, l.Grammar)),
            CurrentLevel: current?.Level ?? remaining[^1].Level,
            LevelDaysLeft: current != null ? LevelDaysAt(current, levelDays, course) : levelDays,
            KanjiPerDay: PerDay(current?.Kanji ?? 0, MaxKanjiPerDay, course.MaxKanji),
            VocabPerDay: PerDay(current?.Vocab ?? 0, MaxWordsPerDay, course.MaxWords),
            GrammarPerDay: PerDay(current?.Grammar ?? 0, MaxGrammarPerDay, null),
            ReadingPerDay: PerDay(current?.Reading ?? 0, MaxReadingPerDay, course.MaxReading),
            AllStarted: current == null,
            ExamReached: examReached,
            FinishDate: finishDate,
            BehindSchedule: behind,
            ProjectedFinish: open.Count > 0 ? projected : null,
            HeldByDailyMost: anyMost && open.Count > 0 && projected > finishDate);
    }

    /// <summary>The plan for a learner with no exam date: a fixed amount a day, one level at a time.</summary>
    public static CoursePlan PlanOwnPace(CourseSettings course, CoursePace pace, IReadOnlyList<LevelWork> remaining, DateOnly today)
    {
        var kanjiADay = course.MaxKanji ?? pace.Kanji;
        var wordsADay = course.MaxWords ?? pace.Words;
        var readingADay = course.MaxReading ?? OwnPaceReadingPerDay;
        static int Days(int left, int perDay) => left <= 0 ? 0 : (left + perDay - 1) / perDay;
        int LevelDays(LevelWork level) => new[]
        {
            Days(level.Kanji, kanjiADay), Days(level.Vocab, wordsADay), Days(level.Grammar, pace.Grammar), Days(level.Reading, readingADay),
        }.Max();

        var open = remaining.Where(l => !l.IsEmpty).ToList();
        var current = open.FirstOrDefault();
        var daysLeft = open.Sum(LevelDays);
        static int PerDay(int left, int amount) => left <= 0 ? 0 : Math.Min(left, amount);
        return new CoursePlan(
            DaysLeft: daysLeft,
            StudyDaysLeft: daysLeft,
            KanjiRemaining: remaining.Sum(l => Math.Max(0, l.Kanji)),
            VocabRemaining: remaining.Sum(l => Math.Max(0, l.Vocab)),
            GrammarRemaining: remaining.Sum(l => Math.Max(0, l.Grammar)),
            CurrentLevel: current?.Level ?? remaining[^1].Level,
            LevelDaysLeft: current != null ? LevelDays(current) : 0,
            KanjiPerDay: PerDay(current?.Kanji ?? 0, kanjiADay),
            VocabPerDay: PerDay(current?.Vocab ?? 0, wordsADay),
            GrammarPerDay: PerDay(current?.Grammar ?? 0, pace.Grammar),
            ReadingPerDay: PerDay(current?.Reading ?? 0, readingADay),
            AllStarted: current == null,
            FinishDate: today.AddDays(daysLeft),
            OwnPace: true,
            ProjectedFinish: open.Count > 0 ? today.AddDays(daysLeft) : null);
    }

    /// <summary>JLPT is held on the first Sunday of July and December.</summary>
    public static List<DateOnly> UpcomingExamDates(DateOnly today, int count = 4)
    {
        static DateOnly FirstSunday(int year, int month)
        {
            var date = new DateOnly(year, month, 1);
            while (date.DayOfWeek != DayOfWeek.Sunday) date = date.AddDays(1);
            return date;
        }
        return Enumerable.Range(today.Year, 4)
            .SelectMany(year => new[] { FirstSunday(year, 7), FirstSunday(year, 12) })
            .Where(date => date > today.AddDays(7))
            .Take(count)
            .ToList();
    }

    /// <summary>The first sitting with about five months to prepare; a closer one is still pickable.</summary>
    public static DateOnly SuggestedExamDate(IReadOnlyList<DateOnly> dates, DateOnly today) =>
        dates.Where(d => d.DayNumber - today.DayNumber >= 150).DefaultIfEmpty(dates[0]).First();

    /// <summary>The kanji of [written] that are not in [known], each once, in the order they are written.</summary>
    public static List<char> MissingKanji(string written, ISet<string> known) =>
        written.Where(c => Japanese.IsKanji(c) && !known.Contains(c.ToString())).Distinct().ToList();

    /// <summary>How many waiting words each kanji would open by itself: the words whose only kanji not learned yet is that one.</summary>
    public static Dictionary<char, int> WordsOpenedBy(IEnumerable<string> waiting, ISet<string> known) =>
        waiting.Select(w => MissingKanji(w, known)).Where(m => m.Count == 1).GroupBy(m => m[0]).ToDictionary(g => g.Key, g => g.Count());
}
