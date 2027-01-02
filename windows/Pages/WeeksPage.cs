using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// Your weeks: this week's reviews against the best week of the last year, the last 52 weeks as bars and
/// every week in a list, Monday to Sunday. A strong week shows up as a personal best. Opened from Progress.
/// </summary>
public sealed partial class WeeksPage : PageBase
{
    private static readonly CultureInfo Inv = CultureInfo.InvariantCulture;

    /// <summary>The weeks looked back on, this one included.</summary>
    public const int WeeksShown = 52;

    /// <summary>One study week and the answers given in it.</summary>
    public sealed record Week(DateOnly Start, int Reviews);

    public WeeksPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    /// <summary>The last weeks, oldest first, the last one being this week. Study days roll over at the reset hour.</summary>
    public static List<Week> WeeksOf(ChartTimeline t, int count = WeeksShown)
    {
        var thisMonday = StudyRecord.WeekStart(t.Today);
        var byWeek = t.Reviews.GroupBy(p => StudyRecord.WeekStart(p.Key)).ToDictionary(g => g.Key, g => g.Sum(p => p.Value));
        return Enumerable.Range(0, count).Select(i => thisMonday.AddDays(-7 * (count - 1 - i)))
            .Select(start => new Week(start, byWeek.GetValueOrDefault(start))).ToList();
    }

    /// <summary>The best week before this one, if any week had reviews.</summary>
    public static Week? PreviousBest(List<Week> weeks) =>
        weeks.Take(weeks.Count - 1).Where(w => w.Reviews > 0).OrderByDescending(w => w.Reviews).FirstOrDefault();

    private static string Short(DateOnly day) => Charts.Short(day);

    private UIElement Build()
    {
        var t = S.Timeline();
        var weeks = WeeksOf(t);
        var thisWeek = weeks[^1];
        var best = PreviousBest(weeks);
        var top = weeks.Max(w => w.Reviews);
        var personalBest = best != null && thisWeek.Reviews > best.Reviews;
        var color = Theme.Of(Tint.Skill);

        var page = new StackPanel();
        page.Children.Add(Kit.Header("Your weeks", "週", "Reviews a week, Monday to Sunday", back: Main.Back,
            trailing: personalBest ? Kit.Chip("Personal best", Theme.Of(Tint.Grammar), solid: true) : null));
        if (top == 0)
        {
            page.Children.Add(Kit.Note("Your weeks start with your first review.", 15));
            return page;
        }

        // The two numbers first: this week, and the best week to beat.
        var figures = Kit.Row(40,
            Kit.Figure(thisWeek.Reviews.ToString("N0", Inv), thisWeek.Reviews == 1 ? "review this week" : "reviews this week", color, size: 48),
            best == null ? null : Kit.Figure(best.Reviews.ToString("N0", Inv), "best week", size: 48));
        var line = best switch
        {
            null => "Your first week on the chart. Next week has this one to beat.",
            _ when personalBest => $"More than any week in the last year. The old best was {best.Reviews:N0}, the week of {Short(best.Start)}.",
            _ when thisWeek.Reviews == best.Reviews => "Level with your best week. One more review sets a new one.",
            _ => $"Best week: {best.Reviews:N0}, the week of {Short(best.Start)}. {best.Reviews - thisWeek.Reviews + 1:N0} more to beat it.",
        };
        var summary = Kit.Column(10, figures, Kit.T(line, 15, 500, Theme.Ink));

        // The weeks as bars: this week solid, the rest dimmed.
        var labels = weeks.Select(w => Short(w.Start)).ToList();
        var chart = Charts.BarChart([weeks.Select(w => (double)w.Reviews).ToList()], [color], labels,
            i => $"Week of {Short(weeks[i].Start)}: {Kit.Count(weeks[i].Reviews, "review")}" + (weeks[i] == best ? " (best)" : ""),
            "Point at a bar for the week", highlight: weeks.Count - 1);
        var framed = Charts.Frame($"Last {WeeksShown} weeks", "Reviews in each week", null, color, chart,
            best != null ? $"This week is solid. Best week: {Short(best.Start)}, {Kit.Count(best.Reviews, "review")}." : null);
        page.Children.Add(Kit.Cols(40, [2.0, 3.0], summary, framed));

        // Every week since the first with reviews, newest first.
        page.Children.Add(Kit.Section("Week by week", "毎週"));
        var firstWeek = weeks.FindIndex(w => w.Reviews > 0);
        var rows = new List<UIElement>();
        for (var i = weeks.Count - 1; i >= firstWeek; i--)
        {
            var week = weeks[i];
            var isBest = best != null && week == best;
            var name = i == weeks.Count - 1 ? "This week" : i == weeks.Count - 2 ? "Last week" : "Week of " + Kit.Date(week.Start);
            var head = Kit.Row(10, Kit.T(name, 15, 700, wrap: false),
                isBest ? Kit.Chip("Best", Theme.Of(Tint.Grammar)) : null);
            var days = Kit.Note($"{Short(week.Start)} to {Short(week.Start.AddDays(6))}", 12.5);
            var figure = Kit.T(week.Reviews.ToString("N0", Inv), 17, 700, i == weeks.Count - 1 ? color : Theme.Ink, wrap: false);
            var bar = Kit.Bar((double)week.Reviews / top, isBest ? Theme.Of(Tint.Grammar) : color, height: 6);
            bar.Margin = new Thickness(0, 4, 0, 0);
            var row = Kit.Split(Kit.Column(1, head, days, bar), figure, 20);
            row.Margin = new Thickness(8, 8, 12, 8);
            rows.Add(row);
        }
        // Two columns on a wide window: the list split in halves, newest first down the left.
        var half = (rows.Count + 1) / 2;
        page.Children.Add(rows.Count <= 6
            ? Kit.ListGroup([.. rows])
            : Kit.Cols(40, Kit.ListGroup([.. rows.Take(half)]), Kit.ListGroup([.. rows.Skip(half)])));
        return page;
    }
}
