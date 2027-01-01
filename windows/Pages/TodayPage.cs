using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The start of each day, laid out as a desktop dashboard: today's study and the button to begin, the
/// streak, how far through the level, what comes up next and how well things are remembered.
/// </summary>
public sealed partial class TodayPage : PageBase
{
    public TodayPage(MainWindow main) : base(main)
    {
        KeyboardAccelerators.Add(MainWindow.Accel(VirtualKey.Enter, VirtualKeyModifiers.Control, () => Main.Open("study")));
    }

    public override void Shown(object? arg)
    {
        Children.Clear();
        Children.Add(Scroll(Build()));
    }

    private UIElement Build()
    {
        var plan = S.Plan();
        var store = S.Store;
        var page = new StackPanel { Spacing = 12 };

        var hour = DateTime.Now.Hour;
        var greeting = hour < 5 ? "Studying late" : hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        page.Children.Add(Kit.Row(10, Kit.Title(greeting), Kit.Tag(Kit.Level(store.Level), Kit.Rose)));
        page.Children.Add(Kit.Caption(DateTime.Now.ToString("dddd d MMMM")));

        // Today's study beside the streak.
        var top = new Grid { ColumnSpacing = 12, Margin = new Thickness(0, 12, 0, 0) };
        top.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(2, GridUnitType.Star) });
        top.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        top.Children.Add(TodayCard(plan));
        var streak = StreakCard();
        Grid.SetColumn(streak, 1);
        top.Children.Add(streak);
        page.Children.Add(top);

        page.Children.Add(Kit.Section("Your level"));
        var level = new Grid { ColumnSpacing = 12 };
        level.ColumnDefinitions.Add(new ColumnDefinition());
        level.ColumnDefinitions.Add(new ColumnDefinition());
        level.Children.Add(Progress("Kanji", "漢", plan.KanjiLearned, plan.KanjiInLevel, Kit.KanjiColor));
        var words = Progress("Words", "語", plan.WordsLearned, plan.WordsInLevel, Kit.WordsColor);
        Grid.SetColumn(words, 1);
        level.Children.Add(words);
        page.Children.Add(level);

        var charts = new Grid { ColumnSpacing = 12 };
        charts.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(3, GridUnitType.Star) });
        charts.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(2, GridUnitType.Star) });
        charts.Children.Add(Column("Coming up", ForecastCard()));
        var memory = Column("Memory in a month", MemoryCard());
        Grid.SetColumn(memory, 1);
        charts.Children.Add(memory);
        page.Children.Add(charts);

        page.Children.Add(Kit.Section("The last 20 weeks"));
        page.Children.Add(Kit.Card(Heatmap(), 20));
        return page;
    }

    private static StackPanel Column(string title, UIElement card) => Kit.Column(0, Kit.Section(title), card);

    private Border TodayCard(TodayPlan plan)
    {
        var counts = new Grid { ColumnSpacing = 8 };
        var items = new (string Label, int Count, Color Color)[]
        {
            ("Reviews", plan.Due.Count, Kit.Rose),
            ("New kanji", plan.NewKanji.Count, Kit.KanjiColor),
            ("New words", plan.NewWords.Count, Kit.WordsColor),
        };
        for (var i = 0; i < items.Length; i++)
        {
            counts.ColumnDefinitions.Add(new ColumnDefinition());
            var (label, count, color) = items[i];
            var cell = Kit.Column(0,
                new TextBlock { Text = count.ToString(), FontSize = 40, FontWeight = FontWeights.SemiBold, Foreground = count > 0 ? Kit.B(color) : Kit.Faint },
                Kit.Caption(label));
            Grid.SetColumn(cell, i);
            counts.Children.Add(cell);
        }

        var body = new StackPanel { Spacing = 16 };
        body.Children.Add(Kit.Subtitle(plan.Total > 0 ? "Today's study" : "All done for today"));
        body.Children.Add(counts);
        if (plan.Total > 0)
        {
            var minutes = Math.Max(1, (int)Math.Round(plan.Due.Count * 0.15 + plan.NewKanji.Count * 1.0 + plan.NewWords.Count * 0.6));
            var start = Kit.Accent("Start studying", (_, _) => Main.Open("study"));
            start.Padding = new Thickness(24, 8, 24, 8);
            body.Children.Add(Kit.Row(14, start,
                new TextBlock { Text = $"About {minutes} min  ·  Ctrl Enter", Foreground = Kit.Muted, VerticalAlignment = VerticalAlignment.Center }));
            if (plan.DueLater > 0)
                body.Children.Add(Kit.Caption($"{plan.DueLater} more reviews wait for tomorrow, so the day stays a fair size."));
        }
        else
        {
            var next = S.Store.Cards().Values.Select(c => c.Due).Where(d => d != null).Min();
            body.Children.Add(Kit.Caption(next is { } at
                ? $"The next review comes {When(at)}. You can still look things up in the dictionary or read grammar."
                : "Change the new kanji and words a day in Settings to study more."));
        }
        return Kit.Card(body, 24);
    }

    private static string When(DateTimeOffset at)
    {
        var span = at - DateTimeOffset.Now;
        if (span <= TimeSpan.Zero) return "now";
        return "in " + Fsrs.Label(span) + (span.TotalDays >= 1 ? $" ({at.ToLocalTime():ddd d MMM})" : "");
    }

    private Border StreakCard()
    {
        var store = S.Store;
        var streak = store.Streak();
        var today = store.History(1)[0];
        var body = Kit.Column(4,
            Kit.Row(8,
                new TextBlock { Text = "続", FontFamily = Kit.JapaneseFont, FontSize = 22, Foreground = Kit.B(Kit.Rose), VerticalAlignment = VerticalAlignment.Center },
                Kit.Subtitle("Streak")),
            new TextBlock { Text = streak.ToString(), FontSize = 40, FontWeight = FontWeights.SemiBold },
            Kit.Caption(streak == 1 ? "day in a row" : "days in a row"),
            new Border { Height = 1, Background = Kit.Divider, Margin = new Thickness(0, 10, 0, 10) },
            Kit.T($"{today.Reviews} answers today, {Math.Round(today.Time.TotalMinutes)} min", 13, brush: Kit.Muted),
            Kit.T($"{store.TotalReviews():N0} answers in all", 13, brush: Kit.Muted));
        return Kit.Card(body, 24);
    }

    private static Border Progress(string label, string glyph, int done, int total, Color color)
    {
        var bar = new ProgressBar { Minimum = 0, Maximum = Math.Max(1, total), Value = done, Foreground = Kit.B(color), Margin = new Thickness(0, 10, 0, 0) };
        var mark = new Border
        {
            Width = 40, Height = 40, CornerRadius = new CornerRadius(8), Background = Kit.Soft(color),
            Child = new TextBlock { Text = glyph, FontFamily = Kit.JapaneseFont, FontSize = 20, Foreground = Kit.B(color), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center },
        };
        var text = Kit.Column(0,
            new TextBlock { Text = label, FontWeight = FontWeights.SemiBold },
            Kit.Caption(total > 0 ? $"{done} of {total} learned · {Math.Round(100.0 * done / total)}%" : "Not in this level"));
        var row = Kit.Row(12, mark, text);
        return Kit.Card(Kit.Column(0, row, bar));
    }

    /// <summary>Reviews due on each of the next 14 study days, as columns.</summary>
    private Border ForecastCard()
    {
        const int days = 14;
        var counts = S.Forecast(days);
        var most = Math.Max(1, counts.Max());
        var grid = new Grid { Height = 150, ColumnSpacing = 6 };
        for (var i = 0; i < days; i++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            var height = counts[i] == 0 ? 2 : Math.Max(4, 110.0 * counts[i] / most);
            var column = new Grid();
            column.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
            column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            var stack = new StackPanel { VerticalAlignment = VerticalAlignment.Bottom };
            if (counts[i] > 0) stack.Children.Add(new TextBlock { Text = counts[i].ToString(), FontSize = 11, Foreground = Kit.Muted, HorizontalAlignment = HorizontalAlignment.Center });
            stack.Children.Add(new Rectangle { Height = height, RadiusX = 3, RadiusY = 3, Fill = i == 0 ? Kit.B(Kit.Rose) : Kit.Soft(Kit.Rose, 0x80) });
            column.Children.Add(stack);
            var day = DateTime.Today.AddDays(i);
            var label = new TextBlock { Text = i == 0 ? "Today" : day.ToString("ddd")[..2], FontSize = 11, Foreground = Kit.Faint, HorizontalAlignment = HorizontalAlignment.Center, Margin = new Thickness(0, 4, 0, 0) };
            Grid.SetRow(label, 1);
            column.Children.Add(label);
            ToolTipService.SetToolTip(column, $"{day:ddd d MMM}: {counts[i]} reviews");
            Grid.SetColumn(column, i);
            grid.Children.Add(column);
        }
        var week = counts.Take(7).Sum();
        return Kit.Card(Kit.Column(10, Kit.Caption($"{week} reviews in the next 7 days"), grid), 20);
    }

    /// <summary>The cards by how likely they are still remembered a month from now.</summary>
    private Border MemoryCard()
    {
        var (strong, good, fading, weak) = S.Memory();
        var total = strong + good + fading + weak;
        var bands = new (string Label, int Count, Color Color, string Note)[]
        {
            ("Strong", strong, Color.FromArgb(255, 0x2F, 0xA8, 0x6B), "90% or more"),
            ("Good", good, Kit.WordsColor, "75 to 90%"),
            ("Fading", fading, Kit.GrammarColor, "50 to 75%"),
            ("Weak", weak, Kit.KanjiColor, "under 50%"),
        };
        var bar = new Grid { Height = 14, ColumnSpacing = 2 };
        var legend = new StackPanel { Spacing = 8, Margin = new Thickness(0, 14, 0, 0) };
        for (var i = 0; i < bands.Length; i++)
        {
            var (label, count, color, note) = bands[i];
            bar.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(Math.Max(count, 0.0001), GridUnitType.Star) });
            var piece = new Rectangle { Fill = Kit.B(color), RadiusX = 3, RadiusY = 3 };
            Grid.SetColumn(piece, i);
            if (count > 0) bar.Children.Add(piece);

            var row = new Grid();
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            row.Children.Add(new Ellipse { Width = 10, Height = 10, Fill = Kit.B(color), VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 10, 0) });
            var name = Kit.Row(6, new TextBlock { Text = label }, new TextBlock { Text = note, Foreground = Kit.Faint, FontSize = 12, VerticalAlignment = VerticalAlignment.Center });
            Grid.SetColumn(name, 1);
            row.Children.Add(name);
            var number = new TextBlock { Text = count.ToString(), FontWeight = FontWeights.SemiBold };
            Grid.SetColumn(number, 2);
            row.Children.Add(number);
            legend.Children.Add(row);
        }
        if (total == 0)
            return Kit.Card(Kit.Caption("Answer a few cards and you'll see how well they stay with you."), 20);
        return Kit.Card(Kit.Column(0, Kit.Caption($"{total} kanji and words studied"), new Border { Height = 10 }, bar, legend), 20);
    }

    /// <summary>One square a study day, a column a week, darker for more answers.</summary>
    private UIElement Heatmap()
    {
        const int weeks = 20;
        var history = S.Store.History(weeks * 7);
        var most = Math.Max(1, history.Max(h => h.Reviews));
        var today = S.Store.Today;
        // Columns start on Monday; the last column holds this week up to today.
        var offset = ((int)today.DayOfWeek + 6) % 7;
        var grid = new Grid { RowSpacing = 4, ColumnSpacing = 4, HorizontalAlignment = HorizontalAlignment.Left };
        for (var r = 0; r < 7; r++) grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(14) });
        for (var c = 0; c <= weeks; c++) grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(14) });
        foreach (var (day, reviews, time) in history)
        {
            var back = today.DayNumber - day.DayNumber;
            var column = weeks - (back - offset + 6) / 7;
            if (back <= offset) column = weeks;
            var row = ((int)day.DayOfWeek + 6) % 7;
            if (column < 0) continue;
            var level = reviews == 0 ? 0 : 0.25 + 0.75 * reviews / most;
            var cell = new Rectangle
            {
                RadiusX = 3, RadiusY = 3,
                Fill = reviews == 0 ? Kit.ControlFillQuiet : Kit.Soft(Kit.Rose, (byte)(255 * level)),
            };
            ToolTipService.SetToolTip(cell, $"{day:ddd d MMM}: {reviews} answers, {Math.Round(time.TotalMinutes)} min");
            Grid.SetRow(cell, row);
            Grid.SetColumn(cell, column);
            grid.Children.Add(cell);
        }
        var days = history.Count(h => h.Reviews > 0);
        return Kit.Column(10, grid, Kit.Caption($"Studied on {days} of the last {weeks * 7} days"));
    }
}
