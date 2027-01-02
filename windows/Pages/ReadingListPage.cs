using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The reading passages of a level: what to read next, how far through the level, and every passage with
/// its best score. A passage opens as the day's path opens it: once 95 % of its kanji are met; the ones
/// that wait say how many more kanji they need. A passage is read again from here as often as wanted.
/// </summary>
public sealed partial class ReadingListPage : PageBase
{
    private int? _level;
    private int _filter;
    private List<int> _levels = [];
    private List<ReadingItem> _items = [];
    private ReadingProgress _progress = new(5, 0, 0, 0);

    /// <summary>[level] is the JLPT level to open on (5 for N5 … 1 for N1); the level being studied when not given.</summary>
    public ReadingListPage(MainWindow main, int? level = null) : base(main)
    {
        _level = level;
        KeyboardAcceleratorPlacementMode = Microsoft.UI.Xaml.Input.KeyboardAcceleratorPlacementMode.Hidden;
        KeyboardAccelerators.Add(MainWindow.Accel(VirtualKey.Enter, VirtualKeyModifiers.Control, ReadNext));
    }

    private ReadingPassage? Next => _items.FirstOrDefault(i => i.Locked == null && i.Best == null)?.Passage;

    private void ReadNext()
    {
        if (Next is { } passage) Main.Push(new ReadingPage(Main, passage.Id));
    }

    public override void Shown(object? arg)
    {
        var reading = new ReadingCourse(S);
        _levels = reading.CourseLevels();
        var today = reading.Today();
        _level ??= _levels.Contains(S.Store.Level) ? S.Store.Level : _levels.FirstOrDefault(5);
        if (!_levels.Contains(_level.Value) && _levels.Count > 0) _level = _levels[0];
        _items = reading.Items(_level.Value, today);
        _progress = reading.Progress(_level.Value);
        Set(Scroll(Build()));
    }

    private UIElement Build()
    {
        var level = _level ?? 5;
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Reading", "読", "Passages and questions", null, Main.Back));

        if (_levels.Count > 1)
        {
            var tabs = new PillTabs(_levels.Select(Kit.Level).ToList(), Math.Max(0, _levels.IndexOf(level)), i =>
            {
                _level = _levels[i];
                _filter = 0;
                Shown(null);
            }, i => Theme.Of(Theme.Level(_levels[i])));
            tabs.Margin = new Thickness(0, 0, 0, 16);
            page.Children.Add(tabs);
        }

        if (_items.Count == 0)
        {
            page.Children.Add(Kit.Card(Kit.Note($"No reading passages for {Kit.Level(level)} in this version yet.", 15), 24));
            return page;
        }

        page.Children.Add(Summary(level));

        var locked = _items.Count(i => i.Locked != null);
        var toRead = _items.Count(i => i.Locked == null && i.Best == null);
        var read = _items.Count(i => i.Best != null);
        var labels = new List<string> { $"All {_items.Count}", $"To read {toRead}", $"Read {read}" };
        if (locked > 0) labels.Add($"Locked {locked}");
        var filters = new PillTabs(labels, Math.Min(_filter, labels.Count - 1), i =>
        {
            _filter = i;
            Set(Scroll(Build()));
        }, null, 36);
        filters.Margin = new Thickness(0, 22, 0, 12);
        page.Children.Add(filters);

        var shown = _filter switch
        {
            1 => _items.Where(i => i.Locked == null && i.Best == null).ToList(),
            2 => _items.Where(i => i.Best != null).ToList(),
            3 => _items.Where(i => i.Locked != null).ToList(),
            _ => _items,
        };
        if (shown.Count == 0) page.Children.Add(Kit.Note("Nothing here.", 14));
        else page.Children.Add(Kit.ListGroup(shown.Select(Row).ToArray()));
        return page;
    }

    /// <summary>The next passage on a solid green block, with the level's ring and figures.</summary>
    private FrameworkElement Summary(int level)
    {
        var next = Next;
        var locked = _items.Count(i => i.Locked != null);
        var percent = (int)Math.Round(_progress.Fraction * 100);
        var centre = Kit.T(percent + "%", 20, 700, Theme.White, wrap: false);
        centre.HorizontalAlignment = HorizontalAlignment.Center;
        var ring = new Ring(_progress.Fraction, Theme.White, Color.FromArgb(0x3D, 255, 255, 255), 92, 9, centre);

        var title = Kit.J(next == null ? "Nothing left to read now" : Japanese.Plain(next.Title), 28, 700, Theme.White, wrap: true);
        title.MaxLines = 2;
        var words = Kit.Column(5,
            Kit.Eyebrow(next == null ? $"{Kit.Level(level)} reading" : $"{Kit.Level(level)} reading · next up"),
            title,
            Kit.T(locked > 0 ? $"{locked} open as you learn their kanji" : "Unread first, fewest new words on top", 14, 600, Theme.White80));
        var figures = Kit.Row(32,
            Kit.HeroFigure(_progress.Done.ToString(), "read", 30),
            Kit.HeroFigure(_progress.Total.ToString(), "passages", 30),
            _progress.Done > 0 ? Kit.HeroFigure(_progress.AveragePercent + "%", "average score", 30) : null);
        figures.Margin = new Thickness(0, 16, 0, 0);
        var body = new StackPanel();
        body.Children.Add(Kit.Split(words, ring, 18));
        body.Children.Add(figures);
        if (next != null)
        {
            var pill = Kit.HeroPill("Read next", ReadNext, "Ctrl Enter");
            pill.Margin = new Thickness(0, 20, 0, 0);
            body.Children.Add(pill);
        }
        return Kit.Hero(Theme.Block(Tint.Sentences), "読", body, artSize: 190);
    }

    private UIElement? Row(ReadingItem item)
    {
        var p = item.Passage;
        var locked = item.Locked;
        var words = item.NewWords switch
        {
            null => "",
            0 => " · every word studied",
            1 => " · 1 new word",
            var n => $" · {n} new words",
        };
        return Kit.ListRow(
            p.Kind == "notice" ? "知" : "読",
            Japanese.Plain(p.Title),
            locked ?? ReadingCourse.KindLabel(p.Kind) + words,
            Theme.Block(Tint.Sentences),
            locked == null && item.Best != null ? $"{item.Best}/{p.Questions.Count}" : null,
            done: locked == null && item.Best != null,
            locked: locked != null,
            onClick: locked != null ? null : () => Main.Push(new ReadingPage(Main, p.Id)));
    }
}
