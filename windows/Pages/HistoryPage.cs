using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Your history, as the phone has it: everything studied since the first day. The totals, a square for every
/// day, the last days with their answers by grade and time, each month, the records and the milestones.
/// Opened from Progress.
/// </summary>
public sealed partial class HistoryPage : PageBase
{
    private static readonly CultureInfo Inv = CultureInfo.InvariantCulture;
    private const int WeeksPerBlock = 26;
    private const double Cell = 20, Gap = 4;
    private static readonly string[] Grade = ["Again", "Hard", "Good", "Easy"];

    private StudyRecord _record = null!;
    private TextBlock _picked = null!;
    private Border? _pickedSquare;

    public HistoryPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    private static string Num(int n) => n.ToString("N0", Inv);

    private UIElement Build()
    {
        _record = StudyRecord.Of(S);
        var r = _record;
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Your history", "歴", r.FirstDay is { } f ? "Since " + Kit.Date(f) : "Progress", back: Main.Back));
        page.Children.Add(Kit.Note("Everything you have studied since your first day. Days studied in reading, listening and tests count too.", 13.5));
        if (r.FirstDay == null)
        {
            var empty = Kit.Note("Your history starts with your first review.", 15);
            empty.Margin = new Thickness(0, 24, 0, 0);
            page.Children.Add(empty);
            return page;
        }

        // ---- All time
        page.Children.Add(Kit.Section("All time", "総計"));
        var figures = Kit.Tiles(4, 16,
            Kit.Figure(Num(r.TotalReviews), "Reviews", Theme.Of(Tint.Dialogue), size: 34),
            Kit.Figure(Charts.MinutesLabel(r.TotalMinutes), "Time studied", Theme.Of(Tint.Skill), size: 34),
            Kit.Figure(Num(r.Studied.Count), "Days studied", Theme.Of(Tint.Sentences), size: 34),
            Kit.Figure(Num(r.BestStreak), "Longest streak", size: 34));
        figures.Margin = new Thickness(4, 0, 0, 0);
        page.Children.Add(figures);
        var learned = Kit.Cols(12,
            Kit.ColorBlock("字", "Kanji", "started", Theme.Block(Tint.Kanji), Num(r.Started.GetValueOrDefault(ChartPart.Kanji)), null, 112),
            Kit.ColorBlock("語", "Words", "started", Theme.Block(Tint.Words), Num(r.Started.GetValueOrDefault(ChartPart.Words)), null, 112),
            Kit.ColorBlock("法", "Grammar", "learned", Theme.Block(Tint.Grammar), Num(r.Started.GetValueOrDefault(ChartPart.Grammar)), null, 112));
        learned.Margin = new Thickness(0, 18, 0, 0);
        page.Children.Add(learned);
        var count = Kit.Note("Kanji, words and grammar count everything you have started. Time counts each review for up to a minute.", 12.5, Theme.Faint);
        count.Margin = new Thickness(4, 10, 0, 0);
        page.Children.Add(count);

        // ---- Every day
        page.Children.Add(Kit.Section("Every day", "毎日"));
        page.Children.Add(EveryDay());

        // ---- Two columns: days and months | records and milestones
        var left = Kit.Column(0,
            Kit.Section("Day by day", "日々"), Days(),
            Kit.Section("Month by month", "月別"), Months());
        var right = Kit.Column(0,
            Kit.Section("Records", "記録"), Records(),
            Kit.Section("Milestones", "節目"), MilestoneList());
        page.Children.Add(Kit.Cols(40, left, right));
        return page;
    }

    // ---- Every day

    private static Color Shade(int level) =>
        level <= 0 ? Theme.CardHigh : Theme.Mix(Theme.CardHigh, Theme.Of(Tint.Sentences), 0.3 + 0.7 * level / 4.0);

    /// <summary>How dark a day's square is: 0 for none, then 1 to 4 by its share of the busiest day.</summary>
    private static int Level(int reviews, int max) => reviews <= 0 ? 0
        : reviews * 4 <= max ? 1
        : reviews * 2 <= max ? 2
        : reviews * 4 <= max * 3 ? 3
        : 4;

    private string DayLine(DateOnly day)
    {
        var text = $"{Charts.WeekdayShort[((int)day.DayOfWeek + 6) % 7]} {Kit.Date(day)} · ";
        if (_record.Reviews.TryGetValue(day, out var n))
            return text + $"{Kit.Count(n, "review")}, {Charts.MinutesLabel((int)((_record.Millis.GetValueOrDefault(day) + 30_000) / 60_000))}";
        return text + (_record.Studied.Contains(day) ? "studied" : _record.RestDays.Contains(day) ? "rest day" : "no study");
    }

    /// <summary>A square for every day since the first, a column per week (Monday at the top), in rows of half a year, newest row first.</summary>
    private FrameworkElement EveryDay()
    {
        var r = _record;
        var first = r.FirstDay ?? r.Today;
        var lastMonday = StudyRecord.WeekStart(r.Today);
        var firstMonday = StudyRecord.WeekStart(first);
        var weeks = (lastMonday.DayNumber - firstMonday.DayNumber) / 7 + 1;
        var blocks = (weeks + WeeksPerBlock - 1) / WeeksPerBlock;
        var max = Math.Max(1, r.Reviews.Values.DefaultIfEmpty(1).Max());

        _picked = Kit.T(DayLine(r.Today), 14, 700, wrap: false);
        var column = new StackPanel { Spacing = 12 };
        for (var block = 0; block < blocks; block++)
        {
            var grid = new Grid { ColumnSpacing = Gap, RowSpacing = Gap, HorizontalAlignment = HorizontalAlignment.Left };
            grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(16) });
            for (var row = 0; row < 7; row++) grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(Cell) });
            for (var c = 0; c < WeeksPerBlock; c++) grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(Cell) });
            var lastMonth = -1;
            for (var c = 0; c < WeeksPerBlock; c++)
            {
                var monday = lastMonday.AddDays(-(block * WeeksPerBlock + (WeeksPerBlock - 1 - c)) * 7);
                // The month's name over the week its first day falls in.
                var monthStart = Enumerable.Range(0, 7).Select(i => monday.AddDays(i)).FirstOrDefault(d => d.Day == 1);
                var label = monthStart != default ? monthStart.Month : c == 0 ? monday.Month : -1;
                if (label > 0 && label != lastMonth && c <= WeeksPerBlock - 3)
                {
                    var name = Kit.T(new DateOnly(2000, label, 1).ToString("MMM", Inv), 11, 600, Theme.Faint, wrap: false);
                    Grid.SetColumn(name, c);
                    Grid.SetColumnSpan(name, 3);
                    grid.Children.Add(name);
                    lastMonth = label;
                }
                for (var row = 0; row < 7; row++)
                {
                    var day = monday.AddDays(row);
                    if (day > r.Today) break;
                    var reviews = r.Reviews.GetValueOrDefault(day);
                    var studied = reviews > 0 || r.Studied.Contains(day);
                    var square = new Border
                    {
                        CornerRadius = new CornerRadius(4),
                        Background = Kit.B(Shade(Level(reviews == 0 && studied ? 1 : reviews, max))),
                        BorderBrush = Kit.B(Theme.Ink),
                        BorderThickness = new Thickness(day == r.Today ? 1.5 : 0),
                    };
                    var picked = day;
                    square.Tapped += (_, _) => Pick(square, picked);
                    ToolTipService.SetToolTip(square, DayLine(day));
                    Grid.SetColumn(square, c);
                    Grid.SetRow(square, row + 1);
                    grid.Children.Add(square);
                }
            }
            column.Children.Add(grid);
        }

        var key = Kit.Row(6, Kit.Note("Less", 11.5, Theme.Faint));
        for (var level = 0; level <= 4; level++)
            key.Children.Add(new Border { Width = 14, Height = 14, CornerRadius = new CornerRadius(3), Background = Kit.B(Shade(level)), VerticalAlignment = VerticalAlignment.Center });
        key.Children.Add(Kit.Note("More", 11.5, Theme.Faint));
        foreach (var child in key.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Center;

        var thisMonth = r.Reviews.Where(p => p.Key.Year == r.Today.Year && p.Key.Month == r.Today.Month).Sum(p => p.Value);
        var readout = Kit.Split(_picked, key, 24);
        var note = Kit.Note($"Each square is a day, darker for more reviews. Click one to see it. This month: {Kit.Count(thisMonth, "review")}.", 12.5, Theme.Faint);
        return Kit.Column(12, column, readout, note);
    }

    private void Pick(Border square, DateOnly day)
    {
        if (_pickedSquare != null && _pickedSquare != square)
            _pickedSquare.BorderThickness = new Thickness(_pickedSquare.Tag is true ? 1.5 : 0);
        square.Tag ??= square.BorderThickness.Left > 0;
        square.BorderThickness = new Thickness(1.5);
        _pickedSquare = square;
        _picked.Text = DayLine(day);
    }

    // ---- Day by day: the last days studied, with their answers by grade

    private FrameworkElement Days()
    {
        var r = _record;
        var rows = new List<UIElement>();
        foreach (var day in r.Studied.OrderByDescending(d => d).Take(14))
        {
            var reviews = r.Reviews.GetValueOrDefault(day);
            var name = day == r.Today ? "Today" : day == r.Today.AddDays(-1) ? "Yesterday" : Charts.WeekdayShort[((int)day.DayOfWeek + 6) % 7] + " " + Kit.Date(day);
            string detail;
            if (reviews == 0) detail = "Reading, listening or a test";
            else
            {
                var g = r.Grades.GetValueOrDefault(day) ?? new int[4];
                var minutes = (int)((r.Millis.GetValueOrDefault(day) + 30_000) / 60_000);
                detail = $"{Charts.MinutesLabel(minutes)} · " + string.Join(", ", Enumerable.Range(0, 4).Where(i => g[i] > 0).Select(i => $"{g[i]} {Grade[i].ToLowerInvariant()}"));
            }
            var words = Kit.Column(1, Kit.T(name, 15, 700, wrap: false), Kit.Note(detail, 12.5, lines: 2));
            var figure = Kit.T(reviews == 0 ? "Studied" : Kit.Count(reviews, "review"), 14, 700, reviews == 0 ? Theme.Muted : Theme.Of(Tint.Sentences), wrap: false);
            figure.VerticalAlignment = VerticalAlignment.Center;
            var row = Kit.Split(words, figure, 16);
            row.Margin = new Thickness(8, 8, 12, 8);
            rows.Add(row);
        }
        return Kit.ListGroup([.. rows]);
    }

    // ---- Month by month

    private FrameworkElement Months()
    {
        var r = _record;
        var max = Math.Max(1, r.Months.Max(m => m.Reviews));
        var rows = r.Months.Select(m =>
        {
            var head = Kit.Split(
                Kit.T(new DateOnly(m.Year, m.Month, 1).ToString("MMMM yyyy", Inv), 15, 700, wrap: false),
                Kit.T(Kit.Count(m.Reviews, "review"), 14, 700, Theme.Of(Tint.Words), wrap: false), 16);
            var column = Kit.Column(6, head, Kit.Bar((double)m.Reviews / max, Theme.Of(Tint.Words), height: 6),
                Kit.Note($"{Kit.Count(m.Days, "day")} · {Charts.MinutesLabel(m.Minutes)}", 12.5));
            column.Margin = new Thickness(8, 8, 12, 8);
            return (UIElement)column;
        });
        return Kit.ListGroup([.. rows]);
    }

    // ---- Records

    private FrameworkElement Records()
    {
        var r = _record;
        var rows = new List<(string Label, string Value, string? Detail)>();
        if (r.FirstDay is { } first) rows.Add(("First day", Kit.Date(first), null));
        if (r.BestDay is { } day) rows.Add(("Most reviews in a day", Num(day.Value), Kit.Date(day.Date)));
        if (r.BestWeek is { } week) rows.Add(("Most reviews in a week", Num(week.Value), "Week of " + Kit.Date(week.Date)));
        if (r.LongestDay is { } longest) rows.Add(("Longest day", Charts.MinutesLabel(longest.Value), Kit.Date(longest.Date)));
        if (r.LongestStreak is { } streak) rows.Add(("Longest streak", Kit.Count(streak.Length, "day"), $"{Kit.Date(streak.Start)} to {Kit.Date(streak.End)}"));
        rows.Add(("Streak now", Kit.Count(r.Streak, "day"), null));
        var color = Theme.Of(Tint.Grammar);
        return Kit.ListGroup([.. rows.Select(x =>
        {
            var words = Kit.Column(1, Kit.T(x.Label, 15, 700, wrap: false), x.Detail == null ? null : Kit.Note(x.Detail, 12.5));
            var value = Kit.T(x.Value, 18, 700, color, wrap: false);
            value.VerticalAlignment = VerticalAlignment.Center;
            var row = Kit.Split(words, value, 16);
            row.Margin = new Thickness(8, 8, 12, 8);
            return (UIElement)row;
        })]);
    }

    // ---- Milestones

    private FrameworkElement MilestoneList()
    {
        var r = _record;
        var column = new StackPanel { Spacing = 16 };
        if (r.Milestones.Count > 0)
            column.Children.Add(Kit.ListGroup([.. r.Milestones.Select(m => Kit.ListRow(m.Glyph, m.Title, null, Theme.Of(m.Tint),
                Kit.Date(m.ReachedOn!.Value), done: false))]));
        if (r.NextMilestones.Count > 0)
        {
            column.Children.Add(Kit.Note("Next", 12.5, Theme.Faint));
            column.Children.Add(Kit.ListGroup([.. r.NextMilestones.Select(m => Kit.ListRow(m.Glyph, m.Title,
                $"{Num(m.Current)} of {Num(m.Target)}", Theme.Of(m.Tint), Num(m.Target - m.Current) + " to go", locked: true))]));
        }
        if (column.Children.Count == 0) column.Children.Add(Kit.Note("Counts you reach as you study show here.", 13.5));
        return column;
    }
}
