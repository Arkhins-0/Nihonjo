using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The calendars of study days: a month with the day picked shown beside it, and a year of squares. A day
/// studied is green, fuller the more reviews it had; days studied in reading, listening or a test are
/// lightly green; a rest day (one missed day, at most once a week, that keeps a streak) is marked. Opened
/// from Progress.
/// </summary>
public sealed partial class CalendarPage : PageBase
{
    private static readonly CultureInfo Inv = CultureInfo.InvariantCulture;
    // Weeks start on Sunday, as on the phone's calendars.
    private static readonly string[] DayLabels = ["日", "月", "火", "水", "木", "金", "土"];
    private static readonly string[] Grades = ["Again", "Hard", "Good", "Easy"];
    private const double YearCell = 15, YearGap = 3;

    private StudyRecord _record = null!;
    private int _year, _month;
    private DateOnly _picked;

    public CalendarPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        _record = StudyRecord.Of(S);
        if (_year == 0)
        {
            _year = _record.Today.Year;
            _month = _record.Today.Month;
            _picked = _record.Today;
        }
        Redraw();
    }

    private void Redraw() => Set(Scroll(Build()));

    private static int SundayIndex(DateOnly day) => (int)day.DayOfWeek;

    private static Color Green => Theme.Of(Tint.Sentences);

    /// <summary>A studied day's fill: a light day still shows clearly, the busiest is solid.</summary>
    private Color Fill(DateOnly day, int most)
    {
        var reviews = _record.Reviews.GetValueOrDefault(day);
        if (reviews > 0) return Theme.Mix(Theme.Page, Green, 0.3 + 0.7 * reviews / most);
        return _record.OtherOnly.Contains(day) ? Theme.Mix(Theme.Page, Green, 0.3) : Color.FromArgb(0, 0, 0, 0);
    }

    private UIElement Build()
    {
        var r = _record;
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Calendar", "暦", "Days you studied", back: Main.Back));
        if (r.FirstDay == null)
        {
            page.Children.Add(Kit.Note("The calendar fills in as you study.", 15));
            return page;
        }

        var figures = Kit.Row(48,
            Kit.Figure(r.Streak.ToString(), r.Streak == 1 ? "Day in a row" : "Days in a row", Green, size: 40),
            Kit.Figure(r.BestStreak.ToString(), "Longest streak", size: 40),
            Kit.Figure(r.Studied.Count.ToString("N0", Inv), "Days studied", size: 40));
        page.Children.Add(figures);
        var rule = Kit.Note("One missed day between two study days, at most once a week, is a rest day: it does not break the streak and is not counted. Reading, listening and tests count as study days.", 12.5, Theme.Faint);
        rule.Margin = new Thickness(0, 10, 0, 0);
        page.Children.Add(rule);

        // ---- Month
        var first = new DateOnly(_year, _month, 1);
        var title = Kit.T(first.ToString("MMMM yyyy", Inv), 15, 700, wrap: false);
        title.VerticalAlignment = VerticalAlignment.Center;
        title.TextAlignment = Microsoft.UI.Xaml.TextAlignment.Center;
        title.MinWidth = 150;
        var nav = Kit.Row(8,
            Kit.IconButton(Kit.BackIcon, () => MoveMonth(-1), "Previous month", size: 36),
            title,
            Kit.IconButton(Kit.ChevronIcon, () => MoveMonth(1), "Next month", size: 36));
        page.Children.Add(Kit.Section("Month", "月", nav));
        page.Children.Add(Kit.Cols(40, [3.0, 2.0], MonthGrid(first), DayPanel()));

        // ---- Year
        var yearTitle = Kit.T(_year.ToString(), 15, 700, wrap: false);
        yearTitle.VerticalAlignment = VerticalAlignment.Center;
        yearTitle.TextAlignment = Microsoft.UI.Xaml.TextAlignment.Center;
        yearTitle.MinWidth = 60;
        var yearNav = Kit.Row(8,
            Kit.IconButton(Kit.BackIcon, () => { _year--; Redraw(); }, "Previous year", size: 36),
            yearTitle,
            Kit.IconButton(Kit.ChevronIcon, () => { _year++; Redraw(); }, "Next year", size: 36));
        page.Children.Add(Kit.Section("Year", "年", yearNav));
        page.Children.Add(YearGrid());
        return page;
    }

    private void MoveMonth(int by)
    {
        var moved = new DateOnly(_year, _month, 1).AddMonths(by);
        _year = moved.Year;
        _month = moved.Month;
        Redraw();
    }

    // ---- The month

    private FrameworkElement MonthGrid(DateOnly first)
    {
        var r = _record;
        var most = Math.Max(1, r.Reviews.Values.DefaultIfEmpty(1).Max());
        var start = first.AddDays(-SundayIndex(first));
        var last = first.AddMonths(1).AddDays(-1);
        var end = last.AddDays(6 - SundayIndex(last));
        var weeks = (end.DayNumber - start.DayNumber + 1) / 7;

        var grid = new Grid { ColumnSpacing = 6, RowSpacing = 6, MaxWidth = 460, HorizontalAlignment = HorizontalAlignment.Left };
        for (var c = 0; c < 7; c++) grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        for (var w = 0; w < weeks; w++) grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        for (var c = 0; c < 7; c++)
        {
            var label = Kit.J(DayLabels[c], 14, 700, Theme.Muted, wrap: false);
            label.HorizontalAlignment = HorizontalAlignment.Center;
            label.Margin = new Thickness(0, 0, 0, 4);
            Grid.SetColumn(label, c);
            grid.Children.Add(label);
        }
        for (var i = 0; i < weeks * 7; i++)
        {
            var day = start.AddDays(i);
            var inMonth = day.Month == first.Month;
            var fill = inMonth ? Fill(day, most) : Color.FromArgb(0, 0, 0, 0);
            var solid = inMonth && r.Reviews.GetValueOrDefault(day) > 0 && r.Reviews[day] * 10 > most * 6;
            var ink = !inMonth ? Theme.Faint : solid ? Theme.White : Theme.Ink;
            var number = Kit.T(day.Day.ToString(), 15, day == r.Today ? 700 : 500, ink, wrap: false);
            number.HorizontalAlignment = HorizontalAlignment.Center;
            number.VerticalAlignment = VerticalAlignment.Center;
            // A ring: today in green, the day picked in ink, a rest day dashed-faint.
            var ring = day == _picked && inMonth ? Theme.Ink : day == r.Today && inMonth ? Green
                : inMonth && r.RestDays.Contains(day) ? Theme.Faint : Color.FromArgb(0, 0, 0, 0);
            var cell = new Border
            {
                Height = 46,
                CornerRadius = new CornerRadius(23),
                Background = Kit.B(fill),
                BorderBrush = Kit.B(ring),
                BorderThickness = new Thickness(2),
                Child = number,
            };
            if (inMonth)
            {
                var picked = day;
                cell.Tapped += (_, _) => { _picked = picked; Redraw(); };
                ToolTipService.SetToolTip(cell, DayText(day));
            }
            Grid.SetColumn(cell, i % 7);
            Grid.SetRow(cell, i / 7 + 1);
            grid.Children.Add(cell);
        }
        return grid;
    }

    private string DayText(DateOnly day)
    {
        var r = _record;
        if (r.Reviews.TryGetValue(day, out var n)) return $"{Kit.Date(day)}: {Kit.Count(n, "review")}";
        return $"{Kit.Date(day)}: " + (r.OtherOnly.Contains(day) ? "studied" : r.RestDays.Contains(day) ? "rest day" : "no study");
    }

    /// <summary>The day picked: its answers, time and grades.</summary>
    private FrameworkElement DayPanel()
    {
        var r = _record;
        var day = _picked;
        var name = Kit.T($"{Charts.WeekdayShort[((int)day.DayOfWeek + 6) % 7]} {Kit.Date(day)}", 20, 700, wrap: false);
        var rows = new List<UIElement?>();
        if (r.Reviews.TryGetValue(day, out var reviews))
        {
            var minutes = (int)((r.Millis.GetValueOrDefault(day) + 30_000) / 60_000);
            rows.Add(Kit.Row(40,
                Kit.Figure(reviews.ToString("N0", Inv), reviews == 1 ? "Review" : "Reviews", Green, size: 34),
                Kit.Figure(Charts.MinutesLabel(minutes), "Time", size: 34)));
            var grades = r.Grades.GetValueOrDefault(day) ?? new int[4];
            var max = Math.Max(1, grades.Max());
            var colors = new[] { Theme.Wrong, Theme.Due, Green, Theme.Of(Tint.Words) };
            var bars = new StackPanel { Spacing = 8, Margin = new Thickness(0, 6, 0, 0) };
            for (var i = 0; i < 4; i++)
            {
                var label = Kit.T(Grades[i], 13, 600, Theme.Muted, wrap: false);
                label.Width = 56;
                var count = Kit.T(grades[i].ToString(), 13, 700, wrap: false);
                count.Width = 40;
                count.TextAlignment = Microsoft.UI.Xaml.TextAlignment.Right;
                var bar = Kit.Bar((double)grades[i] / max, colors[i], height: 6);
                bar.VerticalAlignment = VerticalAlignment.Center;
                var row = new Grid { ColumnSpacing = 10 };
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                row.ColumnDefinitions.Add(new ColumnDefinition());
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                row.Children.Add(label);
                Grid.SetColumn(bar, 1);
                row.Children.Add(bar);
                Grid.SetColumn(count, 2);
                row.Children.Add(count);
                bars.Children.Add(row);
            }
            rows.Add(bars);
        }
        else
        {
            rows.Add(Kit.Note(r.OtherOnly.Contains(day) ? "Studied without card reviews: reading, listening or a test."
                : r.RestDays.Contains(day) ? "A rest day. It kept your streak going."
                : day > r.Today ? "Not here yet." : "No study this day.", 14));
        }
        return Kit.Card(Kit.Column(14, [name, .. rows]), 22);
    }

    // ---- The year

    /// <summary>A square for each day of the year in week columns (Sunday at the top), the month names over them.</summary>
    private FrameworkElement YearGrid()
    {
        var r = _record;
        var most = Math.Max(1, r.Reviews.Values.DefaultIfEmpty(1).Max());
        var yearStart = new DateOnly(_year, 1, 1);
        var yearEnd = new DateOnly(_year, 12, 31);
        var weeks = (yearEnd.DayNumber - yearStart.AddDays(-SundayIndex(yearStart)).DayNumber) / 7 + 1;

        var grid = new Grid { ColumnSpacing = YearGap, RowSpacing = YearGap, HorizontalAlignment = HorizontalAlignment.Left };
        grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(18) });
        for (var row = 0; row < 7; row++) grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(YearCell) });
        for (var c = 0; c < weeks; c++) grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(YearCell) });

        var empty = Theme.CardHigh;
        for (var day = yearStart; day <= yearEnd; day = day.AddDays(1))
        {
            var week = (day.DayNumber - yearStart.AddDays(-SundayIndex(yearStart)).DayNumber) / 7;
            if (day.Day == 1)
            {
                var month = Kit.T(day.ToString("MMM", Inv), 11, 600, Theme.Faint, wrap: false);
                Grid.SetColumn(month, week);
                Grid.SetColumnSpan(month, Math.Min(3, weeks - week));
                grid.Children.Add(month);
            }
            var studied = r.Studied.Contains(day);
            var square = new Border
            {
                CornerRadius = new CornerRadius(3),
                Background = Kit.B(studied ? Fill(day, most) is { A: > 0 } f ? f : Theme.Mix(Theme.CardHigh, Green, 0.3) : empty),
                BorderBrush = Kit.B(day == r.Today ? Theme.Ink : r.RestDays.Contains(day) ? Theme.Faint : Color.FromArgb(0, 0, 0, 0)),
                BorderThickness = new Thickness(day == r.Today || r.RestDays.Contains(day) ? 1.5 : 0),
            };
            ToolTipService.SetToolTip(square, DayText(day));
            var picked = day;
            square.Tapped += (_, _) => { _picked = picked; _year = picked.Year; _month = picked.Month; Redraw(); };
            Grid.SetColumn(square, week);
            Grid.SetRow(square, SundayIndex(day) + 1);
            grid.Children.Add(square);
        }

        var inYear = r.Studied.Count(d => d.Year == _year);
        var reviews = r.Reviews.Where(p => p.Key.Year == _year).Sum(p => p.Value);
        var key = Kit.Row(6, Kit.Note("Studied", 11.5, Theme.Faint));
        key.Children.Add(new Border { Width = 14, Height = 14, CornerRadius = new CornerRadius(3), Background = Kit.B(Theme.Mix(Theme.CardHigh, Green, 0.3)) });
        key.Children.Add(new Border { Width = 14, Height = 14, CornerRadius = new CornerRadius(3), Background = Kit.B(Green) });
        key.Children.Add(Kit.Note("fuller for more reviews · outlined: today or a rest day", 11.5, Theme.Faint));
        foreach (var child in key.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Center;

        var scroller = new ScrollViewer
        {
            Content = grid,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollMode = ScrollMode.Auto,
            VerticalScrollMode = ScrollMode.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
        };
        return Kit.Column(12, scroller,
            Kit.Note($"{_year}: {Kit.Count(inYear, "day")} studied, {Kit.Count(reviews, "review")}.", 13),
            key);
    }
}
