using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The Progress section: the streak in one solid block, the main figures, how far through the level, then
/// the charts plain on the page in a wide grid (reviews coming up, memory, what is completed, growth,
/// strength, your week, study time) and a heatmap of the last twenty weeks. "All charts" opens the
/// charts over any range.
/// </summary>
public sealed partial class ProgressPage : PageBase
{
    private sealed record DayTotal(int Answers, int Right, TimeSpan Time);

    private static readonly CultureInfo Inv = CultureInfo.InvariantCulture;

    private Dictionary<DateOnly, DayTotal> _days = [];
    private DateOnly _today;

    public ProgressPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var store = S.Store;
        _today = store.Today;
        var all = store.Reviews(DateTimeOffset.FromUnixTimeMilliseconds(0));
        _days = all.GroupBy(r => store.StudyDay(r.At)).ToDictionary(
            g => g.Key,
            g => new DayTotal(g.Count(), g.Count(r => r.Grade != Grade.Again), TimeSpan.FromTicks(g.Sum(r => r.Time.Ticks))));
        var cards = store.Cards();
        var plan = S.Plan();
        var level = store.Level;
        var streak = store.Streak();
        var best = Math.Max(store.BestStreak(), streak);
        try
        {
            // As the phone counts it: a rest day between two study days does not break the streak.
            var record = StudyRecord.Of(S);
            streak = record.Streak;
            best = record.BestStreak;
        }
        catch (Exception e)
        {
            Log.Write("progress streak: " + e.Message);
        }
        var spent = TimeSpan.FromTicks(all.Sum(r => r.Time.Ticks));
        var right = all.Count(r => r.Grade != Grade.Again);

        var page = new StackPanel();
        page.Children.Add(Kit.Header("Progress", "歩", "Your study so far"));

        // The streak as the hero, and the two running totals beside it.
        var hero = StreakHero(streak, best, _days.Count);
        var answers = Kit.Column(2,
            Kit.Figure(all.Count.ToString("N0", Inv), "Answers in all", size: 34),
            Kit.Note(all.Count == 0 ? "None yet" : $"{100 * right / all.Count}% of them right"));
        var time = Kit.Column(2,
            Kit.Figure(Span(spent), "Time studied", size: 34),
            Kit.Note(_days.Count == 0 ? "None yet" : $"About {Span(TimeSpan.FromTicks(spent.Ticks / _days.Count))} on a day you study"));
        var side = new Grid { RowSpacing = 16 };
        side.RowDefinitions.Add(new RowDefinition());
        side.RowDefinitions.Add(new RowDefinition());
        var answersCard = Kit.Card(answers);
        var timeCard = Kit.Card(time);
        answers.VerticalAlignment = VerticalAlignment.Center;
        time.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetRow(timeCard, 1);
        side.Children.Add(answersCard);
        side.Children.Add(timeCard);
        page.Children.Add(Kit.Cols(16, new[] { 3.0, 2.0 }, hero, side));

        if (all.Count == 0 && cards.Count == 0)
        {
            var empty = Kit.Card(Kit.Note("Answer a few cards and your progress shows here.", 15), 24);
            empty.Margin = new Thickness(0, 16, 0, 0);
            page.Children.Add(empty);
            page.Children.Add(Kit.Section("Your level", "級", Kit.Chip("JLPT " + Kit.Level(level), Theme.Of(Theme.Level(level)))));
            page.Children.Add(LevelCard(plan));
            return page;
        }

        // What has been learned, as solid blocks in the study colours.
        var kanjiLearned = cards.Keys.Count(k => k.Kind == ItemKind.Kanji);
        var wordsLearned = cards.Keys.Count(k => k.Kind == ItemKind.Word);
        var grammarLearned = store.GrammarLearned().Count;
        var learned = Kit.Cols(12,
            Kit.ColorBlock("字", "Kanji", $"{plan.KanjiLearned} of {plan.KanjiInLevel} in {Kit.Level(level)}", Theme.Block(Tint.Kanji), kanjiLearned.ToString("N0", Inv), null, 132),
            Kit.ColorBlock("語", "Words", $"{plan.WordsLearned} of {plan.WordsInLevel} in {Kit.Level(level)}", Theme.Block(Tint.Words), wordsLearned.ToString("N0", Inv), null, 132),
            Kit.ColorBlock("法", "Grammar", $"{plan.GrammarLearned} of {plan.GrammarInLevel} in {Kit.Level(level)}", Theme.Block(Tint.Grammar), grammarLearned.ToString("N0", Inv), null, 132));
        learned.Margin = new Thickness(0, 16, 0, 0);
        page.Children.Add(learned);

        page.Children.Add(Kit.Section("Your level", "級", Kit.Chip("JLPT " + Kit.Level(level), Theme.Of(Theme.Level(level)))));
        page.Children.Add(LevelCard(plan));

        // The charts: plain on the page, two to a row.
        page.Children.Add(Kit.Section("Charts", "図表", Kit.Pill("All charts", () => Main.Push(new ChartsPage(Main)), height: 36)));
        page.Children.Add(ChartGrid());

        page.Children.Add(Kit.Section("Last 20 weeks", "日々"));
        page.Children.Add(Heat());

        try
        {
            var waiting = WaitingWords.Count(S);
            var (earned, total) = Stamps.Count(S);
            page.Children.Add(Kit.Section("More", "続"));
            page.Children.Add(Kit.ListGroup(
                Kit.ListRow("歴", "Your history", "Every day since you started", Theme.Block(Tint.Dialogue), onClick: () => Main.Push(new HistoryPage(Main))),
                Kit.ListRow("週", "Your weeks", "Reviews a week, and your best week", Theme.Block(Tint.Skill), onClick: () => Main.Push(new WeeksPage(Main))),
                Kit.ListRow("暦", "Calendar", "The days you studied, month by month", Theme.Block(Tint.Sentences), onClick: () => Main.Push(new CalendarPage(Main))),
                Kit.ListRow("印", "Stamps", "Milestones to collect", Theme.Block(Tint.Grammar), $"{earned} of {total}", onClick: () => Main.Push(new StampsPage(Main))),
                waiting.Words > 0
                    ? Kit.ListRow("待", "Waiting for kanji",
                        $"{Kit.Count(waiting.Words, "word")} still in kana, until {Kit.Count(waiting.Kanji, "kanji", "kanji")} {(waiting.Kanji == 1 ? "is" : "are")} learned",
                        Theme.Block(Tint.Kanji), waiting.Words.ToString(), onClick: () => Main.Push(new WaitingWordsPage(Main)))
                    : null));
        }
        catch (Exception e)
        {
            Log.Write("progress more: " + e.Message);
        }
        return page;
    }

    // ---- The streak

    private static FrameworkElement StreakHero(int streak, int best, int studied)
    {
        var flame = Kit.Flame(60, Theme.White);
        var number = Kit.T(streak.ToString(), 72, 700, Theme.White, wrap: false, tracking: -2);
        number.LineHeight = 76;
        number.VerticalAlignment = VerticalAlignment.Center;
        var unit = Kit.T(streak == 1 ? "day in a row" : "days in a row", 18, 700, Theme.White80, wrap: false);
        unit.VerticalAlignment = VerticalAlignment.Bottom;
        unit.Margin = new Thickness(0, 0, 0, 14);
        var top = Kit.Row(14, flame, number, unit);
        var content = Kit.Column(14,
            Kit.Eyebrow("Streak"),
            top,
            streak == 0 ? Kit.T("Answer a card today to start a streak.", 14, 600, Theme.White80) : null,
            Kit.Row(40, Kit.HeroFigure(best.ToString(), "Best streak"), Kit.HeroFigure(studied.ToString(), "Days studied")));
        return Kit.Hero(Theme.AccentBlock, "続", content, artSize: 190);
    }

    // ---- The level

    private static Border LevelCard(TodayPlan plan)
    {
        FrameworkElement Part(string name, int done, int total, Tint tint)
        {
            var percent = total > 0 ? (int)Math.Round(100.0 * done / total) : 0;
            var ring = new Ring(total > 0 ? (double)done / total : 0, Theme.Of(tint), Theme.CardHigh, 96, 10,
                Kit.T(percent + "%", 20, 700, Theme.Ink, wrap: false));
            var column = Kit.Column(10, ring, Kit.T(name, 15.5, 700, wrap: false), Kit.Note(total > 0 ? $"{done} of {total}" : "None in this level"));
            foreach (var child in column.Children.OfType<FrameworkElement>()) child.HorizontalAlignment = HorizontalAlignment.Center;
            return column;
        }
        var parts = new List<UIElement>
        {
            Part("Kanji", plan.KanjiLearned, plan.KanjiInLevel, Tint.Kanji),
            Part("Words", plan.WordsLearned, plan.WordsInLevel, Tint.Words),
            Part("Grammar", plan.GrammarLearned, plan.GrammarInLevel, Tint.Grammar),
        };
        if (plan.Levels?.FirstOrDefault(l => l.Level == plan.Course?.CurrentLevel) is { ReadingTotal: > 0 } level)
            parts.Add(Part("Reading", level.ReadingDone, level.ReadingTotal, Tint.Sentences));
        return Kit.Card(Kit.Cols(16, [.. parts]), 24);
    }

    // ---- Charts

    private static string Span(TimeSpan time)
    {
        var minutes = (int)Math.Round(time.TotalMinutes);
        if (minutes < 60) return minutes + " min";
        return minutes % 60 == 0 ? $"{minutes / 60} h" : $"{minutes / 60} h {minutes % 60} min";
    }

    /// <summary>
    /// Every chart of the Progress tab, two to a row. Coming up looks two weeks ahead, growth back to the
    /// first day (two weeks at least, sixty at most), your week over ninety days and study time over the
    /// last two weeks, as on the phone.
    /// </summary>
    private FrameworkElement ChartGrid()
    {
        var t = S.Timeline();
        var scores = S.MemoryScores();
        var today = t.Today;

        var aheadTo = today.AddDays(13);
        var ahead = Charts.DaysOf(today, aheadTo);

        var firstStart = t.Started.Values.SelectMany(d => d.Keys).Cast<DateOnly?>().Min();
        var span = firstStart is { } f ? Math.Clamp(today.DayNumber - f.DayNumber + 1, 14, 60) : 14;
        var growFrom = today.AddDays(-(span - 1));
        var grow = Charts.DaysOf(growFrom, today);

        var timeFrom = today.AddDays(-13);
        var timeDays = Charts.DaysOf(timeFrom, today);

        var openReviews = Kit.Pill("See each day", () => Main.Push(new ReviewsAheadPage(Main)), height: 36);
        var openMemory = Kit.Pill("See every kanji and word", () => Main.Push(new MemoryPage(Main)), height: 36);

        return Kit.Tiles(2, 44,
            Charts.Upcoming(t, today, aheadTo, Charts.Grain.Day, ahead, true, openReviews),
            Charts.Memory(scores, S.Curve(), openMemory),
            Charts.Completed(S.Levels()),
            Charts.Growth(t, S.CourseTotals(), growFrom, today, grow, true),
            Charts.Strength(scores),
            Charts.Week(t, today.AddDays(-89), today, "Reviews on each day of the week over the last 90 days. The busiest day is solid."),
            Charts.StudyTime(t, timeFrom, today, Charts.Grain.Day, timeDays, true),
            Charts.AnswersADay(t),
            Charts.RightAnswers(t),
            Charts.TestScores(ExamRecords.History(S.Store)));
    }

    // ---- Heatmap

    /// <summary>The last twenty weeks, a square to a day, darker the more was answered. Plain on the page.</summary>
    private FrameworkElement Heat()
    {
        const int weeks = 20;
        const double cell = 24, gap = 4;
        var monday = _today.AddDays(-(((int)_today.DayOfWeek + 6) % 7));
        var first = monday.AddDays(-(weeks - 1) * 7);
        var counts = new Dictionary<DateOnly, int>();
        for (var d = first; d <= _today; d = d.AddDays(1))
            if (_days.TryGetValue(d, out var v) && v.Answers > 0) counts[d] = v.Answers;
        var peak = Math.Max(1, counts.Count == 0 ? 1 : counts.Values.Max());

        Color Shade(int level) => level <= 0 ? Theme.CardHigh : Theme.Mix(Theme.CardHigh, Theme.Primary, 0.25 + 0.75 * level / 4.0);

        var grid = new Grid { ColumnSpacing = gap, RowSpacing = gap, HorizontalAlignment = HorizontalAlignment.Left };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        for (var w = 0; w < weeks; w++) grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(cell) });
        grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(16) });
        for (var r = 0; r < 7; r++) grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(cell) });

        var names = new[] { "Mon", "", "Wed", "", "Fri", "", "" };
        for (var r = 0; r < 7; r++)
        {
            if (names[r].Length == 0) continue;
            var name = Kit.T(names[r], 11, 600, Theme.Faint, wrap: false);
            name.VerticalAlignment = VerticalAlignment.Center;
            name.Margin = new Thickness(0, 0, 6, 0);
            Grid.SetRow(name, r + 1);
            grid.Children.Add(name);
        }
        for (var w = 0; w < weeks; w++)
        {
            var start = first.AddDays(w * 7);
            if (w == 0 || start.Month != first.AddDays((w - 1) * 7).Month)
            {
                var month = Kit.T(start.ToString("MMM", Inv), 11, 600, Theme.Faint, wrap: false);
                Grid.SetColumn(month, w + 1);
                Grid.SetColumnSpan(month, Math.Min(3, weeks - w));
                grid.Children.Add(month);
            }
            for (var r = 0; r < 7; r++)
            {
                var day = start.AddDays(r);
                if (day > _today) break;
                var n = counts.TryGetValue(day, out var c) ? c : 0;
                var square = new Border
                {
                    CornerRadius = new CornerRadius(3),
                    Background = Kit.B(Shade(n == 0 ? 0 : (int)Math.Ceiling(4.0 * n / peak))),
                };
                ToolTipService.SetToolTip(square, $"{Kit.Date(day)}: {Kit.Count(n, "answer")}");
                Grid.SetColumn(square, w + 1);
                Grid.SetRow(square, r + 1);
                grid.Children.Add(square);
            }
        }

        var inWindow = counts.Values.Sum();
        var figures = Kit.Column(14,
            Kit.Figure(inWindow.ToString("N0", Inv), "Answers", size: 26),
            Kit.Figure(counts.Count.ToString(), "Days studied", size: 26),
            Kit.Figure(counts.Count == 0 ? "0" : counts.Values.Max().ToString("N0", Inv), "Most in a day", size: 26));

        var key = Kit.Row(6, Kit.Note("Fewer", 11.5, Theme.Faint));
        for (var level = 0; level <= 4; level++)
            key.Children.Add(new Border { Width = 14, Height = 14, CornerRadius = new CornerRadius(3), Background = Kit.B(Shade(level)), VerticalAlignment = VerticalAlignment.Center });
        key.Children.Add(Kit.Note("More", 11.5, Theme.Faint));
        foreach (var child in key.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Center;

        return Kit.Column(16, Kit.Split(grid, figures, 40), key);
    }
}
