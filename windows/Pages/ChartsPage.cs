using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The charts that run over time, opened from Progress: growth, study time and your week over a range
/// looked back on, and reviews coming up over a range looked ahead at. A range is 7, 30 or 90 days or
/// everything; long ranges are grouped by week or month.
/// </summary>
public sealed partial class ChartsPage : PageBase
{
    private int _backDays = 30;   // 0: the whole record
    private int _aheadDays = 14;  // 0: as far as the last review waiting

    public ChartsPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Redraw();

    private void Redraw() => Set(Scroll(Build()));

    /// <summary>The quick choices: 7, 30 and 90 days where shorter than the whole span, and all of it.</summary>
    private static List<int> Choices(int span)
    {
        var list = new List<int>();
        foreach (var days in new[] { 7, 30, 90 })
            if (days < span) list.Add(days);
        list.Add(0);
        return list;
    }

    private static string RangeName(int days) => days == 0 ? "All" : days + " days";

    private FrameworkElement Tabs(int span, int chosen, Action<int> picked)
    {
        var choices = Choices(span);
        var at = choices.IndexOf(chosen);
        if (at < 0) at = choices.Count - 1;
        return new PillTabs(choices.Select(RangeName).ToList(), at, i => picked(choices[i]));
    }

    private UIElement Build()
    {
        var t = S.Timeline();
        var page = new StackPanel();
        var first = t.FirstDay;
        page.Children.Add(Kit.Header("Charts", "図", first is { } f ? "Since " + Kit.Date(f) : "Progress", back: Main.Back));
        if (first is not { } start)
        {
            page.Children.Add(Kit.Note("Your charts start with your first review.", 15));
            return page;
        }
        page.Children.Add(Kit.Note("Pick the whole record or a stretch of it. Long ranges are grouped by week or month.", 13.5));

        // ---- Looking back: the first day to today
        var backSpan = t.Today.DayNumber - start.DayNumber + 1;
        var backDays = _backDays == 0 || _backDays >= backSpan ? backSpan : _backDays;
        var from = t.Today.AddDays(-(backDays - 1));
        var reviews = 0;
        long millis = 0;
        for (var day = from; day <= t.Today; day = day.AddDays(1))
        {
            reviews += t.Reviews.GetValueOrDefault(day);
            millis += t.Millis.GetValueOrDefault(day);
        }
        var figures = Kit.Row(48,
            Kit.Figure(reviews.ToString("N0"), reviews == 1 ? "Review" : "Reviews", Theme.Primary, size: 40),
            Kit.Figure(Charts.MinutesLabel((int)((millis + 30_000) / 60_000)), "Study time", size: 40),
            Kit.Figure(backDays.ToString(), backDays == 1 ? "Day" : "Days", size: 40));
        figures.Margin = new Thickness(0, 16, 0, 0);

        page.Children.Add(Kit.Section("Looking back", "過去", Tabs(backSpan, _backDays, days =>
        {
            _backDays = days;
            Redraw();
        })));
        page.Children.Add(figures);

        var (grain, buckets) = Charts.BucketsOf(from, t.Today);
        var backTiles = Kit.Tiles(2, 44,
            Charts.Growth(t, S.CourseTotals(), from, t.Today, buckets, false),
            Charts.StudyTime(t, from, t.Today, grain, buckets, false),
            Charts.Week(t, from, t.Today, $"{reviews:N0} reviews from {Kit.Date(from)} to {Kit.Date(t.Today)}."));
        backTiles.Margin = new Thickness(0, 22, 0, 0);
        page.Children.Add(backTiles);

        if (Charts.TestScores(ExamRecords.History(S.Store)) is { } scores)
        {
            page.Children.Add(Kit.Section("Test scores", "試"));
            scores.Margin = new Thickness(0, 10, 0, 0);
            page.Children.Add(scores);
        }

        // ---- Looking ahead: today to the last review waiting
        var aheadSpan = t.LastDueDay.DayNumber - t.Today.DayNumber + 1;
        var aheadDays = _aheadDays == 0 || _aheadDays >= aheadSpan ? aheadSpan : _aheadDays;
        var to = t.Today.AddDays(aheadDays - 1);
        var (aheadGrain, aheadBuckets) = Charts.BucketsOf(t.Today, to);
        page.Children.Add(Kit.Section("Looking ahead", "先", aheadSpan > 1
            ? Tabs(aheadSpan, _aheadDays, days =>
            {
                _aheadDays = days;
                Redraw();
            })
            : null));
        var ahead = Charts.Upcoming(t, t.Today, to, aheadGrain, aheadBuckets, false);
        ahead.Margin = new Thickness(0, 10, 0, 0);
        page.Children.Add(ahead);
        return page;
    }
}
