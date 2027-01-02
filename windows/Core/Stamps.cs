using System.Globalization;
using System.Text.Json.Nodes;
using Nihonjo.Ui;

namespace Nihonjo.Core;

/// <summary>A run of study days in a row, rest days inside it included but not counted.</summary>
public sealed record StudyRun(DateOnly Start, DateOnly End, int Length);

/// <summary>What a milestone counts.</summary>
public enum MilestoneKind { Kanji, Words, Grammar, Reviews, Days }

/// <summary>A count reached (<see cref="ReachedOn"/> set) or the next one ahead, with how far along <see cref="Current"/> is.</summary>
public sealed record Milestone(MilestoneKind Kind, int Target, DateOnly? ReachedOn, int Current)
{
    public string Noun => Kind switch
    {
        MilestoneKind.Kanji => "kanji",
        MilestoneKind.Words => "words",
        MilestoneKind.Grammar => "grammar points",
        MilestoneKind.Reviews => "reviews",
        _ => "days studied",
    };

    public string Glyph => Kind switch
    {
        MilestoneKind.Kanji => "字",
        MilestoneKind.Words => "語",
        MilestoneKind.Grammar => "法",
        MilestoneKind.Reviews => "復",
        _ => "日",
    };

    public Tint Tint => Kind switch
    {
        MilestoneKind.Kanji => Nihonjo.Ui.Tint.Kanji,
        MilestoneKind.Words => Nihonjo.Ui.Tint.Words,
        MilestoneKind.Grammar => Nihonjo.Ui.Tint.Grammar,
        MilestoneKind.Reviews => Nihonjo.Ui.Tint.Skill,
        _ => Nihonjo.Ui.Tint.Sentences,
    };

    public string Title => $"{Target.ToString("N0", CultureInfo.InvariantCulture)} {Noun}";
}

/// <summary>A day or a week that stands out, with its figure.</summary>
public sealed record StudyMark(DateOnly Date, int Value);

/// <summary>One month in the history.</summary>
public sealed record StudyMonth(int Year, int Month, int Reviews, long Millis, int Days)
{
    public int Minutes => (int)((Millis + 30_000) / 60_000);
}

/// <summary>
/// Everything studied since the first day, worked out from the answers and the other study days the phone
/// notes (reading, listening and tests), the way the phone's "Your history" and its streaks do. Nothing new
/// is stored. Weeks start on Monday; a study day rolls over at the reset hour.
/// </summary>
public sealed class StudyRecord
{
    private const int RestDayEvery = 7;

    public DateOnly Today { get; private init; }

    /// <summary>The first day anything was studied, or null before the first review.</summary>
    public DateOnly? FirstDay { get; private init; }

    /// <summary>Answers on each day, and the time they took (each counts up to a minute).</summary>
    public Dictionary<DateOnly, int> Reviews { get; private init; } = [];
    public Dictionary<DateOnly, long> Millis { get; private init; } = [];

    /// <summary>Answers on each day by grade: Again, Hard, Good, Easy.</summary>
    public Dictionary<DateOnly, int[]> Grades { get; private init; } = [];

    /// <summary>Days with answers, and days studied without (reading, listening, a test).</summary>
    public HashSet<DateOnly> Studied { get; private init; } = [];
    public HashSet<DateOnly> OtherOnly { get; private init; } = [];

    /// <summary>Days a missed day was forgiven as a rest day.</summary>
    public HashSet<DateOnly> RestDays { get; private init; } = [];

    public List<StudyRun> Runs { get; private init; } = [];

    public int TotalReviews { get; private init; }
    public long TotalMillis { get; private init; }
    public int TotalMinutes => (int)((TotalMillis + 30_000) / 60_000);
    public int Streak { get; private init; }
    public StudyRun? LongestStreak { get; private init; }
    public int BestStreak => Math.Max(LongestStreak?.Length ?? 0, Streak);
    public Dictionary<ChartPart, int> Started { get; private init; } = [];
    public StudyMark? BestDay { get; private init; }
    public StudyMark? LongestDay { get; private init; }
    public StudyMark? BestWeek { get; private init; }

    /// <summary>Newest first.</summary>
    public List<StudyMonth> Months { get; private init; } = [];

    /// <summary>Reached ones, newest first.</summary>
    public List<Milestone> Milestones { get; private init; } = [];

    /// <summary>The next milestone of each kind.</summary>
    public List<Milestone> NextMilestones { get; private init; } = [];

    private static readonly (MilestoneKind Kind, int[] Targets)[] Targets =
    [
        (MilestoneKind.Kanji, [10, 50, 100, 250, 500, 1000, 1500, 2000]),
        (MilestoneKind.Words, [50, 100, 250, 500, 1000, 2000, 4000, 6000, 8000]),
        (MilestoneKind.Grammar, [10, 25, 50, 100, 200, 300, 400]),
        (MilestoneKind.Reviews, [100, 500, 1000, 5000, 10000, 25000, 50000, 100000]),
        (MilestoneKind.Days, [7, 30, 50, 100, 200, 365, 500, 1000]),
    ];

    /// <summary>The Monday that starts a date's week.</summary>
    public static DateOnly WeekStart(DateOnly day) => day.AddDays(-(((int)day.DayOfWeek + 6) % 7));

    /// <summary>The days studied without answers: the phone's <c>other_study_days</c>.</summary>
    public static HashSet<DateOnly> OtherDays(UserStore store)
    {
        var days = new HashSet<DateOnly>();
        if (store.Phone.Array("other_study_days") is { } array)
            foreach (var node in array)
                if (node is JsonValue value && value.TryGetValue<string>(out var text) &&
                    DateOnly.TryParseExact(text, "yyyy-MM-dd", CultureInfo.InvariantCulture, DateTimeStyles.None, out var day))
                    days.Add(day);
        return days;
    }

    public static StudyRecord Of(Study study)
    {
        var store = study.Store;
        var t = study.Timeline();
        var today = t.Today;
        var other = OtherDays(store);

        var grades = new Dictionary<DateOnly, int[]>();
        foreach (var review in store.Reviews(DateTimeOffset.FromUnixTimeMilliseconds(0)))
        {
            var day = store.StudyDay(review.At);
            if (!grades.TryGetValue(day, out var counts)) grades[day] = counts = new int[4];
            counts[Math.Clamp((int)review.Grade, 1, 4) - 1]++;
        }

        var studied = t.Reviews.Keys.Concat(other).ToHashSet();
        var otherOnly = other.Where(d => !t.Reviews.ContainsKey(d)).ToHashSet();
        var first = studied.Count == 0 ? (DateOnly?)null : studied.Min();

        // Runs of days in a row, then the rest days that join them.
        var rest = new HashSet<DateOnly>();
        var runs = RunsOf(studied, today, rest);
        var streak = runs.Where(r => r.End == today || r.End == today.AddDays(-1)).Select(r => r.Length).DefaultIfEmpty(0).Max();
        var longest = runs.Count == 0 ? null : runs.MaxBy(r => r.Length);

        var bestDay = t.Reviews.Count == 0 ? (KeyValuePair<DateOnly, int>?)null : t.Reviews.MaxBy(p => p.Value);
        var longestDay = t.Millis.Count == 0 ? (KeyValuePair<DateOnly, long>?)null : t.Millis.MaxBy(p => p.Value);
        var weeks = t.Reviews.GroupBy(p => WeekStart(p.Key)).Select(g => (Start: g.Key, Sum: g.Sum(p => p.Value))).ToList();
        var bestWeek = weeks.Count == 0 ? ((DateOnly Start, int Sum)?)null : weeks.MaxBy(w => w.Sum);

        var months = studied.GroupBy(d => (d.Year, d.Month)).Select(g => new StudyMonth(
                g.Key.Year, g.Key.Month,
                g.Sum(d => t.Reviews.GetValueOrDefault(d)),
                g.Sum(d => t.Millis.GetValueOrDefault(d)),
                g.Count()))
            .OrderByDescending(m => m.Year).ThenByDescending(m => m.Month).ToList();

        // The day the n-th item, review or study day was reached.
        static List<DateOnly> Expand(Dictionary<DateOnly, int> perDay) =>
            perDay.OrderBy(p => p.Key).SelectMany(p => Enumerable.Repeat(p.Key, p.Value)).ToList();
        var counted = new Dictionary<MilestoneKind, List<DateOnly>>
        {
            [MilestoneKind.Kanji] = Expand(t.Started[ChartPart.Kanji]),
            [MilestoneKind.Words] = Expand(t.Started[ChartPart.Words]),
            [MilestoneKind.Grammar] = Expand(t.Started[ChartPart.Grammar]),
            [MilestoneKind.Reviews] = Expand(t.Reviews),
            [MilestoneKind.Days] = studied.OrderBy(d => d).ToList(),
        };
        var reached = new List<Milestone>();
        var next = new List<Milestone>();
        foreach (var (kind, targets) in Targets)
        {
            var dates = counted[kind];
            foreach (var target in targets)
                if (dates.Count >= target) reached.Add(new Milestone(kind, target, dates[target - 1], dates.Count));
            if (targets.Where(x => x > dates.Count).Select(x => (int?)x).FirstOrDefault() is { } ahead)
                next.Add(new Milestone(kind, ahead, null, dates.Count));
        }

        return new StudyRecord
        {
            Today = today,
            FirstDay = first,
            Reviews = t.Reviews,
            Millis = t.Millis,
            Grades = grades,
            Studied = studied,
            OtherOnly = otherOnly,
            RestDays = rest,
            Runs = runs,
            TotalReviews = t.Reviews.Values.Sum(),
            TotalMillis = t.Millis.Values.Sum(),
            Streak = streak,
            LongestStreak = longest,
            Started = counted.Where(p => p.Key <= MilestoneKind.Grammar).ToDictionary(
                p => p.Key == MilestoneKind.Kanji ? ChartPart.Kanji : p.Key == MilestoneKind.Words ? ChartPart.Words : ChartPart.Grammar,
                p => p.Value.Count),
            BestDay = bestDay is { } b ? new StudyMark(b.Key, b.Value) : null,
            LongestDay = longestDay is { } l ? new StudyMark(l.Key, (int)((l.Value + 30_000) / 60_000)) : null,
            BestWeek = bestWeek is { } w ? new StudyMark(w.Start, w.Sum) : null,
            Months = months,
            Milestones = reached.OrderByDescending(m => m.ReachedOn).ThenByDescending(m => m.Target).ToList(),
            NextMilestones = next,
        };
    }

    /// <summary>
    /// The runs of study days, with rest days as the phone has them: one missed day between two runs, at most
    /// once a week, does not break a streak (the rest day is not counted). If the last study day was the day
    /// before yesterday and a rest day is free, yesterday is the rest day and the streak is still alive today.
    /// </summary>
    private static List<StudyRun> RunsOf(HashSet<DateOnly> days, DateOnly today, HashSet<DateOnly> rest)
    {
        var plain = new List<StudyRun>();
        foreach (var day in days.OrderBy(d => d))
        {
            if (plain.Count > 0 && plain[^1].End.AddDays(1) == day) plain[^1] = plain[^1] with { End = day, Length = plain[^1].Length + 1 };
            else plain.Add(new StudyRun(day, day, 1));
        }
        if (plain.Count == 0) return plain;

        var runs = new List<StudyRun>();
        DateOnly? lastRest = null;
        bool RestFree(DateOnly day) => lastRest is not { } r || r.AddDays(RestDayEvery) <= day;
        foreach (var run in plain)
        {
            if (runs.Count > 0)
            {
                var gap = runs[^1].End.AddDays(1);
                if (gap.AddDays(1) == run.Start && RestFree(gap))
                {
                    runs[^1] = new StudyRun(runs[^1].Start, run.End, runs[^1].Length + run.Length);
                    lastRest = gap;
                    rest.Add(gap);
                    continue;
                }
            }
            runs.Add(run);
        }
        var last = runs[^1];
        var yesterday = today.AddDays(-1);
        if (last.End.AddDays(1) == yesterday && RestFree(yesterday))
        {
            runs[^1] = last with { End = yesterday };
            rest.Add(yesterday);
        }
        return runs;
    }
}

/// <summary>One stamp to collect: a seal with its kanji, earned once <see cref="Reached"/> gets to <see cref="Goal"/>.</summary>
public sealed record Stamp(string Glyph, string Caption, Tint Tint, int Reached, int Goal, string Deed)
{
    public bool Earned => Reached >= Goal;
}

/// <summary>
/// The stamps of the course, as the phone has them: streaks, kanji, words, grammar, reading and each level
/// learned. They are worked out from the data each time (nothing is stored but which were already shown,
/// <c>seen_stamps</c>, which stays on this device).
/// </summary>
public static class Stamps
{
    public static List<Stamp> Of(Study study, StudyRecord record)
    {
        var plan = study.Plan();
        var levels = study.Levels();
        var courseLevels = plan.Levels?.Select(l => l.Level).ToHashSet();
        if (courseLevels != null) levels = levels.Where(l => courseLevels.Contains(l.Level)).ToList();
        var kanji = levels.Sum(l => l.KanjiDone);
        var words = levels.Sum(l => l.WordsDone);
        var grammar = levels.Sum(l => l.GrammarDone);
        var reading = plan.Levels?.Sum(l => l.ReadingDone) ?? 0;
        var best = record.BestStreak;

        var list = new List<Stamp>();
        // Each stamp shows its number in kanji; the first of a kind shows the kind itself.
        foreach (var (days, glyph) in new[] { (1, "初"), (3, "三"), (7, "七"), (30, "三十"), (100, "百"), (365, "年") })
            list.Add(new Stamp(glyph, days == 1 ? "First day" : $"{days}-day streak", Tint.Dialogue, best, days,
                days == 1 ? "The first day of study" : $"{days} days of study in a row"));
        foreach (var (goal, glyph) in new[] { (1, "字"), (10, "十"), (100, "百"), (500, "五百"), (1000, "千"), (2000, "二千") })
            list.Add(new Stamp(glyph, goal == 1 ? "First kanji" : $"{goal} kanji", Tint.Kanji, kanji, goal,
                goal == 1 ? "The first kanji learned" : $"{goal} kanji learned"));
        foreach (var (goal, glyph) in new[] { (1, "語"), (50, "五十"), (500, "五百"), (2000, "二千"), (5000, "五千") })
            list.Add(new Stamp(glyph, goal == 1 ? "First word" : $"{goal} words", Tint.Words, words, goal,
                goal == 1 ? "The first word learned" : $"{goal} words learned"));
        foreach (var (goal, glyph) in new[] { (1, "法"), (10, "十"), (100, "百"), (300, "三百") })
            list.Add(new Stamp(glyph, goal == 1 ? "First grammar" : $"{goal} grammar", Tint.Grammar, grammar, goal,
                goal == 1 ? "The first grammar point learned" : $"{goal} grammar points learned"));
        foreach (var (goal, glyph) in new[] { (1, "読"), (25, "二十五"), (100, "百") })
            list.Add(new Stamp(glyph, goal == 1 ? "First reading" : $"{goal} readings", Tint.Sentences, reading, goal,
                goal == 1 ? "The first reading passage read" : $"{goal} reading passages read"));
        // A level counts as learned once the course has moved past it.
        if (plan.Levels != null && plan.Course != null)
            foreach (var level in plan.Levels)
                list.Add(new Stamp(Kit.Level(level.Level), $"{Kit.Level(level.Level)} learned", Theme.Level(level.Level),
                    level.Level > plan.Course.CurrentLevel ? 1 : 0, 1, $"Every part of JLPT {Kit.Level(level.Level)} learned"));
        return list;
    }

    /// <summary>The captions of the stamps already shown as earned on this device.</summary>
    public static HashSet<string> Seen(UserStore store) =>
        (store.Phone.Array("seen_stamps") ?? []).Select(n => n is JsonValue v && v.TryGetValue<string>(out var s) ? s : null)
        .OfType<string>().ToHashSet();

    /// <summary>Notes these stamps as shown. Device only: it does not count as a change of the data.</summary>
    public static void MarkSeen(UserStore store, IEnumerable<string> captions)
    {
        var all = Seen(store);
        var before = all.Count;
        all.UnionWith(captions);
        if (all.Count == before) return;
        store.Phone.SetObject("seen_stamps", new JsonArray([.. all.Select(c => (JsonNode)JsonValue.Create(c)!)]), syncs: false);
    }

    /// <summary>How many stamps are earned, of how many: the line for Progress.</summary>
    public static (int Earned, int Total) Count(Study study)
    {
        var list = Of(study, StudyRecord.Of(study));
        return (list.Count(s => s.Earned), list.Count);
    }
}
