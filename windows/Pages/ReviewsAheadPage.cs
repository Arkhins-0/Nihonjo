using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Reviews ahead: a month calendar with how many reviews come back under each date, and the cards due
/// on the day picked. It opens on tomorrow. Weeks start on Monday; anything overdue counts as today.
/// </summary>
public sealed partial class ReviewsAheadPage : PageBase
{
    private const int Step = 60;
    private const int MinDaysAhead = 60;
    private static readonly CultureInfo Inv = CultureInfo.InvariantCulture;

    private Dictionary<DateOnly, List<DueCard>> _due = [];
    private DateOnly _today;
    private DateOnly _last;
    private DateOnly _day;    // the day picked; default (never set) until the page first shows
    private DateOnly _month;  // the first of the month shown
    private int _limit = Step;

    public ReviewsAheadPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        _today = S.Store.Today;
        _due = S.DueByDay();
        _last = _today.AddDays(MinDaysAhead);
        if (_due.Count > 0 && _due.Keys.Max() > _last) _last = _due.Keys.Max();
        if (_day == default || _day < _today || _day > _last) _day = _today.AddDays(1);
        if (_month == default) _month = new DateOnly(_day.Year, _day.Month, 1);
        Set(Scroll(Build()));
    }

    private void Redraw() => Set(Scroll(Build()));

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Reviews ahead", "先", "Progress · what comes back each day", back: Main.Back));
        var calendar = MonthCard();
        calendar.VerticalAlignment = VerticalAlignment.Top;
        page.Children.Add(Kit.Cols(24, new[] { 1.0, 1.2 }, calendar, DayPanel()));
        return page;
    }

    // ---- The calendar

    private FrameworkElement MonthCard()
    {
        var first = _month;
        var firstMonth = new DateOnly(_today.Year, _today.Month, 1);
        var lastMonth = new DateOnly(_last.Year, _last.Month, 1);
        var canBack = first > firstMonth;
        var canOn = first < lastMonth;
        var total = _due.Where(d => d.Key.Year == first.Year && d.Key.Month == first.Month).Sum(d => d.Value.Count);

        // The month, how much comes back in it, and the arrows to the months beside it.
        var words = Kit.Column(1,
            Kit.T(first.ToString("MMMM yyyy", Inv), 22, 700, wrap: false, tracking: -0.4),
            Kit.T(total == 0 ? "Nothing comes back this month" : Kit.Count(total, "review") + " this month", 13, 600,
                total > 0 ? Theme.Primary : Theme.Muted, wrap: false));
        var before = Kit.IconButton(Kit.BackIcon, canBack ? () => { _month = first.AddMonths(-1); Redraw(); } : null,
            "Month before", Theme.CardHigh, canBack ? null : Theme.Faint, 40);
        var after = Kit.IconButton(Kit.ArrowIcon, canOn ? () => { _month = first.AddMonths(1); Redraw(); } : null,
            "Month after", Theme.CardHigh, canOn ? null : Theme.Faint, 40);
        before.IsEnabled = canBack;
        after.IsEnabled = canOn;
        var head = Kit.Split(words, Kit.Row(8, before, after));
        head.Margin = new Thickness(6, 0, 0, 14);

        // Weekday names, Monday first.
        var names = new Grid { ColumnSpacing = 4 };
        var letters = new[] { "M", "T", "W", "T", "F", "S", "S" };
        for (var c = 0; c < 7; c++)
        {
            names.ColumnDefinitions.Add(new ColumnDefinition());
            var letter = Kit.T(letters[c], 12, 600, Theme.Faint, wrap: false);
            letter.HorizontalAlignment = HorizontalAlignment.Center;
            Grid.SetColumn(letter, c);
            names.Children.Add(letter);
        }
        names.Margin = new Thickness(0, 0, 0, 6);

        var lead = ((int)first.DayOfWeek + 6) % 7;
        var days = DateTime.DaysInMonth(first.Year, first.Month);
        var weeks = (lead + days + 6) / 7;
        var grid = new Grid { ColumnSpacing = 4, RowSpacing = 4 };
        for (var c = 0; c < 7; c++) grid.ColumnDefinitions.Add(new ColumnDefinition());
        for (var w = 0; w < weeks; w++) grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        for (var n = 1; n <= days; n++)
        {
            var cell = Cell(new DateOnly(first.Year, first.Month, n));
            var at = lead + n - 1;
            Grid.SetRow(cell, at / 7);
            Grid.SetColumn(cell, at % 7);
            grid.Children.Add(cell);
        }

        var tomorrow = Kit.Pill("Tomorrow", () => Pick(_today.AddDays(1)), height: 36);
        var today = Kit.Pill("Today", () => Pick(_today), height: 36);
        var quick = Kit.Row(8, tomorrow, today);
        quick.Margin = new Thickness(0, 16, 0, 0);
        var note = Kit.Note("The small number under a date is how many reviews come back that day.", 12.5);
        note.Margin = new Thickness(6, 12, 6, 0);

        return Kit.Card(Kit.Column(0, head, names, grid, quick, note), 18);
    }

    private void Pick(DateOnly day)
    {
        _day = day;
        _month = new DateOnly(day.Year, day.Month, 1);
        _limit = Step;
        Redraw();
    }

    /// <summary>One date: its number and, small under it in the accent, how many come back. The day picked is a solid accent cell.</summary>
    private FrameworkElement Cell(DateOnly day)
    {
        var open = day >= _today && day <= _last;
        var picked = day == _day;
        var count = open && _due.TryGetValue(day, out var list) ? list.Count : 0;

        var number = Kit.T(day.Day.ToString(), 16, picked || day == _today ? 700 : 500,
            picked ? Theme.White : open ? Theme.Ink : Theme.Alpha(Theme.Faint, 0.6), wrap: false);
        var small = Kit.T(count > 0 ? count.ToString() : " ", 11, 700, picked ? Theme.White : Theme.Primary, wrap: false);
        number.HorizontalAlignment = HorizontalAlignment.Center;
        small.HorizontalAlignment = HorizontalAlignment.Center;
        var content = Kit.Column(0, number, small);
        content.VerticalAlignment = VerticalAlignment.Center;
        content.HorizontalAlignment = HorizontalAlignment.Center;

        if (!open) return new Border { Height = 54, Child = content };
        var fill = picked ? Theme.AccentBlock : day == _today ? Theme.CardHigh : Color.FromArgb(0, 0, 0, 0);
        var button = Kit.Press(content, fill, () => Pick(day), 14, Kit.Date(day));
        button.Height = 54;
        return button;
    }

    // ---- The day picked

    private FrameworkElement DayPanel()
    {
        var day = _day;
        var cards = _due.TryGetValue(day, out var found) ? found : new List<DueCard>();
        var kanji = cards.Where(c => c.Key.Kind == ItemKind.Kanji).ToList();
        var words = cards.Where(c => c.Key.Kind == ItemKind.Word).ToList();
        var ahead = day.DayNumber - _today.DayNumber;
        var relative = ahead switch { 0 => "Today", 1 => "Tomorrow", _ => $"In {ahead} days" };

        var count = Kit.T(cards.Count.ToString(), 64, 700, Theme.White, wrap: false, tracking: -2);
        count.LineHeight = 68;
        var unit = Kit.T(cards.Count == 1 ? "review" : "reviews", 18, 700, Theme.White80, wrap: false);
        unit.VerticalAlignment = VerticalAlignment.Bottom;
        unit.Margin = new Thickness(0, 0, 0, 12);
        var content = Kit.Column(6,
            Kit.Eyebrow(relative),
            Kit.T($"{day.ToString("dddd", Inv)} {Kit.Date(day)}", 18, 700, Theme.White, wrap: false),
            Kit.Row(10, count, unit),
            cards.Count > 0 ? Kit.T($"{Kit.Count(kanji.Count, "kanji", "kanji")} · {Kit.Count(words.Count, "word")}", 14, 600, Theme.White80, wrap: false) : null,
            ahead == 0 ? Kit.T("Today also holds anything overdue. The daily review limit can move some to the next day.", 12.5, 600, Theme.White80) : null);
        var hero = Kit.Hero(Theme.Block(Tint.Sentences), "暦", content, artSize: 170);

        var column = new StackPanel();
        column.Children.Add(hero);

        if (cards.Count == 0)
        {
            var empty = Kit.Card(Kit.Column(4,
                Kit.T("Nothing comes back", 18, 700),
                Kit.Note($"No reviews are due on {Kit.Date(day)}. Pick another day.", 14)), 22);
            empty.Margin = new Thickness(0, 16, 0, 0);
            column.Children.Add(empty);
            return column;
        }

        if (kanji.Count > 0)
        {
            column.Children.Add(Kit.Section($"Kanji · {kanji.Count}", "字"));
            column.Children.Add(Kit.ListGroup(kanji.Take(_limit).Select(c => Row(c, true)).ToArray()));
        }
        if (words.Count > 0)
        {
            column.Children.Add(Kit.Section($"Words · {words.Count}", "語"));
            column.Children.Add(Kit.ListGroup(words.Take(_limit).Select(c => Row(c, false)).ToArray()));
        }
        if (Math.Max(kanji.Count, words.Count) > _limit)
        {
            var more = Kit.Pill("Show more", () =>
            {
                _limit += Step;
                Redraw();
            });
            more.HorizontalAlignment = HorizontalAlignment.Center;
            more.Margin = new Thickness(0, 16, 0, 0);
            column.Children.Add(more);
        }
        return column;
    }

    /// <summary>A card due: the kanji or word, its reading and meaning, and the time it comes due.</summary>
    private FrameworkElement Row(DueCard card, bool kanji)
    {
        var face = card.Face;
        var time = card.Due <= DateTimeOffset.Now ? "Now" : card.Due.ToLocalTime().ToString("HH:mm", Inv);
        Action? open = null;
        if (kanji) open = () => Main.Push(new KanjiDetailPage(Main, card.Key.Item));
        else if (long.TryParse(card.Key.Item, out var id)) open = () => Main.Push(new WordDetailPage(Main, id));

        if (kanji)
            return Kit.ListRow(face.Written, face.Meaning.Length > 0 ? face.Meaning : face.Written, face.Reading,
                Theme.Block(Tint.Kanji), time, onClick: open);
        return Kit.ListRow("語", face.Written, face.Reading != null ? $"{face.Reading} · {face.Meaning}" : face.Meaning,
            Theme.Block(Tint.Words), time, onClick: open);
    }
}
