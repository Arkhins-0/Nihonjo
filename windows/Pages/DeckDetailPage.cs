using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// One deck: at the left how far it has come (new, learning, due, done, each a filter), the buttons that
/// study it and, for the learner's own deck, edit and delete; at the right every kanji as a tile or a
/// table row, every word as a row, with each one's state. Kanji sort by the order added, how common,
/// name or when they are due.
/// </summary>
public sealed partial class DeckDetailPage(MainWindow main, DeckKind kind, long id) : PageBase(main)
{
    private const int PageSize = 150;

    // Kept between decks: how the list is shown.
    private static bool _table;
    private static int _sort;
    private static bool _descending;

    private static readonly string[] SortNames = ["Added", "Common", "Name", "Review"];

    private Decks _decks = null!;
    private DeckInfo? _deck;
    private TodayPlan? _plan;
    private DeckState? _only;
    private string _query = "";
    private int _shown = PageSize;
    private bool _confirmDelete;
    private Dictionary<string, int>? _frequency;
    private Border _list = new();

    public override void Shown(object? arg)
    {
        _decks = new Decks(S);
        _deck = _decks.Find(kind, id);
        if (_deck == null)
        {
            Set(Scroll(Kit.Column(16, Kit.Header("Deck", "札", back: Main.Back), Kit.Card(Kit.Note("This deck is gone.", 15), 22))));
            return;
        }
        _plan = S.Plan();
        Set(Scroll(Build()));
    }

    public override bool Escape()
    {
        if (!_confirmDelete) return false;
        _confirmDelete = false;
        Shown(null);
        return true;
    }

    private static Tint TintOf(DeckKind k) => k == DeckKind.Letters ? Tint.Kanji : Tint.Words;

    private Color Tone(DeckState state) => state switch
    {
        DeckState.New => Theme.Of(Tint.Words),
        DeckState.Due => Theme.Of(Tint.Kanji),
        DeckState.Learning => Theme.Of(Tint.Grammar),
        _ => Theme.Of(Tint.Sentences),
    };

    private static string Name(DeckState state) => state switch
    {
        DeckState.New => "New",
        DeckState.Due => "Due",
        DeckState.Learning => "Learning",
        _ => "Done",
    };

    private UIElement Build()
    {
        var deck = _deck!;
        var letters = kind == DeckKind.Letters;
        var page = new StackPanel();
        page.Children.Add(Kit.Header(deck.Name, letters ? "字" : "語", letters ? "Kanji deck" : "Word deck", deck.Course ? "Course" : "Yours", Main.Back));
        var columns = Kit.Cols(32, [1, 2.4], Left(), Right());
        foreach (var child in columns.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Top;
        page.Children.Add(columns);
        return page;
    }

    // ---- The left pane: where the deck stands, and what to do

    private FrameworkElement Left()
    {
        var deck = _deck!;
        var tint = TintOf(kind);
        var pane = new StackPanel { Spacing = 16 };

        var counts = Kit.Tiles(3, 8,
            Count("New", deck.New, DeckState.New),
            Count("Due", deck.Due, DeckState.Due),
            Count("Learning", deck.Learning, DeckState.Learning),
            Count("Done", deck.Done, DeckState.Done),
            Count("All", deck.Size, null));
        pane.Children.Add(counts);
        pane.Children.Add(Kit.Column(6,
            Kit.Bar(deck.Size > 0 ? (double)deck.Started / deck.Size : 0, Theme.Of(tint), height: 8),
            Kit.Note($"{deck.Started} of {deck.Size} started", 12.5)));

        if (deck.Locked)
            pane.Children.Add(Kit.SoftNote($"This deck waits for {Kit.Level(deck.Level ?? 5)}: it gives no new cards until the course reaches that level. Reviews still come.", Theme.Of(Tint.Grammar), "Not open yet"));

        pane.Children.Add(Study());

        if (deck.NotStudiable > 0)
            pane.Children.Add(Kit.Note(IsLetters(deck) ? $"{Kit.Count(deck.NotStudiable, "kana", "kana")} here are studied on the Kana pages."
                : $"{Kit.Count(deck.NotStudiable, "word")} typed by hand on the phone can be studied there only.", 12.5, Theme.Faint));

        if (deck.Course)
            pane.Children.Add(Kit.Note("This is a course deck: the course keeps it, so it can't be renamed, changed or deleted.", 12.5, Theme.Faint));
        else
            pane.Children.Add(Manage());
        return pane;
    }

    private static bool IsLetters(DeckInfo deck) => deck.Kind == DeckKind.Letters;

    private FrameworkElement Count(string label, int value, DeckState? state)
    {
        var picked = _only == state;
        var color = state is { } s ? Tone(s) : Theme.Ink;
        var text = Kit.Figure(value.ToString(), label, color, picked ? Theme.Ink : Theme.Muted, 24);
        text.Margin = new Thickness(12, 9, 12, 9);
        var button = Kit.Press(text, picked ? Theme.Soft(state is { } t ? Tone(t) : Theme.Muted) : Theme.Card, () =>
        {
            _only = state;
            _shown = PageSize;
            Set(Scroll(Build()));
        }, 10, $"{label}, {value}");
        return button;
    }

    private FrameworkElement Study()
    {
        var deck = _deck!;
        var plan = _plan!;
        var batch = Math.Min(_decks.Batch(kind, plan), deck.NewToStudy);
        var due = deck.Items.Count(i => i.State == DeckState.Due && i.CanStudy);
        var glyph = IsLetters(deck) ? "字" : "語";
        var column = new StackPanel { Spacing = 10 };

        var learnNew = deck.Locked ? 0 : batch;
        if (learnNew > 0)
            column.Children.Add(Kit.Main($"Learn {Kit.Count(learnNew, IsLetters(deck) ? "kanji" : "word", IsLetters(deck) ? "kanji" : null)}",
                () => Go(_decks.NewItems(deck, learnNew), deck.Name + ": new", glyph)));
        if (due > 0)
            column.Children.Add(Kit.Pill($"Review {due} due", () => Go(_decks.DueItems(deck), deck.Name + ": review", glyph), Theme.Block(TintOf(kind)), 48));
        if (learnNew == 0 && due == 0)
            column.Children.Add(Kit.Note(deck.Size == 0 ? "The deck has nothing in it yet."
                : deck.Locked ? "Nothing to review yet."
                : deck.Started == 0 ? "Nothing here can be studied on this PC."
                : "All caught up: come back when cards are due.", 13.5));

        if (deck.Started > 0 && Visible().Any(i => i.CanStudy))
            column.Children.Add(Kit.Pill("Practise what is shown", () => Go(_decks.Practice(Visible()), deck.Name, glyph), height: 40));
        return column;
    }

    private void Go(List<StudyItem> items, string title, string glyph)
    {
        if (items.Count == 0) return;
        Main.Push(new SessionPage(Main, items, title, glyph));
    }

    private FrameworkElement Manage()
    {
        var deck = _deck!;
        if (_confirmDelete)
        {
            var lost = IsLetters(deck)
                ? $"This removes “{deck.Name}” and its list of {Kit.Count(deck.Size, "kanji", "kanji")}. The kanji you have learned stay learned; only the list goes."
                : $"This removes “{deck.Name}” and its {Kit.Count(deck.Size, "word")}. A word you learned only in this deck stops counting as started here; its history is kept.";
            var buttons = Kit.Row(8,
                Kit.Pill("Delete the deck", () =>
                {
                    _decks.Delete(deck);
                    Main.Back();
                }, Theme.Wrong, 40),
                Kit.Pill("Keep it", () =>
                {
                    _confirmDelete = false;
                    Set(Scroll(Build()));
                }, height: 40));
            return Kit.TintCard(Kit.Column(10,
                Kit.T("Delete this deck?", 16, 700),
                Kit.T(lost + " The deck goes from your phone and account too, after the next sync. This can't be undone.", 13.5, 500),
                buttons), Theme.Wrong, 16, 12);
        }
        return Kit.Row(8,
            Kit.Pill("Edit deck", () => Main.Push(new DeckEditPage(Main, kind, id)), height: 40),
            Kit.Pill("Delete", () =>
            {
                _confirmDelete = true;
                Set(Scroll(Build()));
            }, height: 40));
    }

    // ---- The right pane: the items

    private List<DeckItem> Visible()
    {
        var deck = _deck!;
        IEnumerable<DeckItem> items = deck.Items;
        if (_only is { } only) items = items.Where(i => i.State == only);
        if (kind == DeckKind.Words)
        {
            var q = _query.Trim();
            if (q.Length > 0)
                items = items.Where(i => i.Written.Contains(q, StringComparison.OrdinalIgnoreCase)
                    || (i.Reading?.Contains(q, StringComparison.OrdinalIgnoreCase) ?? false)
                    || Japanese.ToHiragana(i.Reading ?? i.Written).Contains(Japanese.ToHiragana(q), StringComparison.Ordinal)
                    || i.Meaning.Contains(q, StringComparison.OrdinalIgnoreCase));
            return items.ToList();
        }

        _frequency ??= SafeFrequency();
        IOrderedEnumerable<DeckItem> ordered = _sort switch
        {
            1 => Order(items, i => _frequency.TryGetValue(i.Key, out var f) ? f : int.MaxValue),
            2 => Order(items, i => i.Key, StringComparer.Ordinal),
            3 => Order(items, i => i.Memory?.Due ?? DateTimeOffset.MaxValue),
            _ => Order(items, i => i.Position),
        };
        return ordered.ToList();
    }

    private static IOrderedEnumerable<DeckItem> Order<T>(IEnumerable<DeckItem> items, Func<DeckItem, T> key, IComparer<T>? comparer = null) =>
        _descending ? items.OrderByDescending(key, comparer) : items.OrderBy(key, comparer);

    private Dictionary<string, int> SafeFrequency()
    {
        try
        {
            return S.Dictionary.KanjiFrequency();
        }
        catch (Exception e)
        {
            Log.Write("deck: frequency: " + e.Message);
            return [];
        }
    }

    private FrameworkElement Right()
    {
        var pane = new StackPanel { Spacing = 14 };
        pane.Children.Add(Toolbar());
        _list = new Border();
        DrawList();
        pane.Children.Add(_list);
        return pane;
    }

    private UIElement Toolbar()
    {
        if (kind == DeckKind.Words)
        {
            var box = Kit.Field("Find a word in this deck", 44);
            box.Text = _query;
            box.TextChanged += (_, _) =>
            {
                _query = box.Text;
                _shown = PageSize;
                DrawList();
            };
            return box;
        }

        var view = new PillTabs(["Tiles", "Table"], _table ? 1 : 0, i =>
        {
            _table = i == 1;
            DrawList();
        }, height: 36);
        var sort = new PillTabs(SortNames, _sort, i =>
        {
            _sort = i;
            DrawList();
        }, height: 36);
        var direction = Kit.IconButton(_descending ? Kit.DownIcon : Kit.UpIcon, null, _descending ? "Sorted high to low" : "Sorted low to high", Theme.CardHigh, size: 36);
        direction.Click += (_, _) =>
        {
            _descending = !_descending;
            Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(direction, _descending ? "Sorted high to low" : "Sorted low to high");
            if (direction.Content is FontIcon icon) icon.Glyph = _descending ? Kit.DownIcon : Kit.UpIcon;
            DrawList();
        };
        var bar = new WrapPanel { Spacing = 10, LineSpacing = 8 };
        bar.Children.Add(view);
        bar.Children.Add(sort);
        bar.Children.Add(direction);
        return bar;
    }

    private void DrawList()
    {
        var deck = _deck!;
        var items = Visible();
        var body = new StackPanel { Spacing = 12 };
        body.Children.Add(Kit.Note(items.Count == deck.Size ? Kit.Count(items.Count, kind == DeckKind.Letters ? "kanji" : "word", kind == DeckKind.Letters ? "kanji" : null)
            : $"{items.Count} of {deck.Size} shown", 12.5, Theme.Faint));
        if (items.Count == 0)
        {
            body.Children.Add(Kit.Card(Kit.Note(deck.Size == 0 ? "Nothing in this deck yet." : "Nothing matches.", 14), 20));
            _list.Child = body;
            return;
        }

        var shown = items.Take(_shown).ToList();
        if (kind == DeckKind.Letters && !_table)
        {
            var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var item in shown) wrap.Children.Add(Tile(item));
            body.Children.Add(wrap);
        }
        else body.Children.Add(Kit.ListGroup(shown.Select(Line).ToArray()));

        if (items.Count > shown.Count)
            body.Children.Add(Kit.Pill($"Show {Math.Min(PageSize, items.Count - shown.Count)} more", () =>
            {
                _shown += PageSize;
                DrawList();
            }, height: 40));
        _list.Child = body;
    }

    private void Open(DeckItem item)
    {
        if (kind == DeckKind.Letters)
        {
            if (item.CanStudy) Main.Push(new KanjiDetailPage(Main, item.Key));
        }
        else if (item.WordId is { } word) Main.Push(new WordDetailPage(Main, word));
    }

    /// <summary>A square cell: new ones plain, the rest tinted by their state, due ones solid.</summary>
    private Button Tile(DeckItem item)
    {
        var color = Tone(item.State);
        var fill = item.State switch
        {
            DeckState.New => Theme.Card,
            DeckState.Due => Theme.Block(Tint.Kanji),
            _ => Theme.Soft(color),
        };
        var ink = item.State switch { DeckState.New => Theme.Ink, DeckState.Due => Theme.White, _ => color };
        var text = Kit.J(item.Written, 28, 600, ink, wrap: false);
        text.HorizontalAlignment = HorizontalAlignment.Center;
        text.VerticalAlignment = VerticalAlignment.Center;
        var cell = Kit.Press(text, fill, () => Open(item), 10, $"{item.Written}, {Name(item.State)}");
        cell.Width = 60;
        cell.Height = 60;
        cell.HorizontalAlignment = HorizontalAlignment.Left;
        cell.VerticalAlignment = VerticalAlignment.Top;
        Microsoft.UI.Xaml.Controls.ToolTipService.SetToolTip(cell, $"{item.Written}: {Name(item.State).ToLowerInvariant()}" + Next(item));
        return cell;
    }

    /// <summary>" · due now", " · next 9 Dec 2026" or nothing.</summary>
    private static string Next(DeckItem item)
    {
        if (item.Memory?.Due is not { } due) return "";
        return item.State == DeckState.Due ? " · due now" : " · next " + Kit.Date(due);
    }

    /// <summary>One row of the table: the item, its reading and meaning, its state, and when it comes back.</summary>
    private FrameworkElement Line(DeckItem item)
    {
        string? reading = item.Reading;
        var meaning = item.Meaning;
        if (kind == DeckKind.Letters && item.Ref != null)
        {
            var face = S.Face(item.Ref);
            reading = face.Reading;
            meaning = face.Meaning;
        }
        var head = Kit.J(item.Written, item.Written.Length > 3 ? 18 : 24, 600, Theme.Ink, wrap: false);
        var words = Kit.Column(1,
            reading != null ? Kit.J(reading, 14.5, 600, Theme.Ink, wrap: false) : null,
            Kit.Note(meaning, 12.5, lines: 1));
        words.VerticalAlignment = VerticalAlignment.Center;
        var color = Tone(item.State);
        var chip = Kit.Chip(Name(item.State), color);
        var when = Kit.Note(item.State == DeckState.New ? "" : item.Memory?.Due is { } due ? item.State == DeckState.Due ? "now" : Kit.Date(due) : "", 12.5, Theme.Faint, 1);
        when.VerticalAlignment = VerticalAlignment.Center;
        when.TextAlignment = TextAlignment.Right;

        var grid = new Grid { ColumnSpacing = 14, MinHeight = 48, Margin = new Thickness(14, 6, 14, 6) };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(96) });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(86) });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(96) });
        head.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(head);
        Grid.SetColumn(words, 1);
        grid.Children.Add(words);
        Grid.SetColumn(chip, 2);
        grid.Children.Add(chip);
        Grid.SetColumn(when, 3);
        grid.Children.Add(when);
        return Kit.Press(grid, Color.FromArgb(0, 0, 0, 0), () => Open(item), 8, item.Written);
    }
}
