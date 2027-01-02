using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Makes a deck of one's own or changes one: its name, and what is in it. Kanji come from a level's grid
/// or from typed or pasted text; words are found with the dictionary search. Nothing is saved until Save,
/// as on the phone; the list at the right shows what stays, what is added and what is taken out.
/// </summary>
public sealed partial class DeckEditPage(MainWindow main, DeckKind kind, long? id = null) : PageBase(main)
{
    private const int GridStep = 200;

    private Decks _decks = null!;
    private bool _loaded;
    private string _originalName = "";
    private string _name = "";
    private bool _leaving;
    private string _problem = "";

    // Kanji: the list in order (what the deck held, then what was added), what it held, what is taken out.
    private readonly List<string> _order = [];
    private readonly HashSet<string> _all = [];
    private HashSet<string> _original = [];
    private readonly HashSet<string> _removed = [];
    private int _level;
    private int _gridShown = GridStep;
    private string _note = "";

    // Words: what the deck held (by card), what was added, which held cards are taken out.
    private List<DeckItem> _kept = [];
    private readonly List<WordBrief> _added = [];
    private readonly HashSet<long> _removedCards = [];
    private readonly DispatcherTimer _wait = new() { Interval = TimeSpan.FromMilliseconds(180) };
    private string _query = "";
    private int _run;

    private Border _gridHost = new();
    private Border _listHost = new();
    private Border _resultsHost = new();
    private Border _barHost = new();
    private Border _noteHost = new();

    private bool Letters => kind == DeckKind.Letters;

    private bool Dirty => _name.Trim() != _originalName
        || (Letters ? _removed.Count > 0 || _all.Any(k => !_original.Contains(k)) : _added.Count > 0 || _removedCards.Count > 0);

    public override void Hidden()
    {
        _wait.Stop();
        base.Hidden();
    }

    public override bool Escape()
    {
        if (_leaving || !Dirty) return false;
        _leaving = true;
        DrawBar();
        return true;
    }

    public override void Shown(object? arg)
    {
        _decks = new Decks(S);
        if (!_loaded)
        {
            _loaded = true;
            _wait.Tick += (_, _) =>
            {
                _wait.Stop();
                Search();
            };
            _level = Math.Clamp(S.Store.Level, 1, 5);
            if (id is { } deckId && _decks.Find(kind, deckId) is { } deck)
            {
                _name = _originalName = deck.Name;
                foreach (var item in deck.Items)
                {
                    if (Letters)
                    {
                        _order.Add(item.Key);
                        _all.Add(item.Key);
                    }
                }
                _original = [.. _all];
                _kept = [.. deck.Items];
            }
        }
        Set(Scroll(Build(), 1200));
    }

    // ---- The page

    private UIElement Build()
    {
        var page = new StackPanel();
        var title = id == null ? (Letters ? "New kanji deck" : "New word deck") : "Edit deck";
        page.Children.Add(Kit.Header(title, Letters ? "字" : "語", Letters ? "Kanji deck" : "Word deck", back: Close));

        var columns = Kit.Cols(32, [1, 1.3], Left(), Right());
        foreach (var child in columns.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Top;
        page.Children.Add(columns);

        _barHost = new Border { Margin = new Thickness(0, 24, 0, 0) };
        DrawBar();
        page.Children.Add(_barHost);
        return page;
    }

    private void Close()
    {
        if (Dirty && !_leaving)
        {
            _leaving = true;
            DrawBar();
            return;
        }
        Main.Back();
    }

    private FrameworkElement Left()
    {
        var pane = new StackPanel { Spacing = 14 };
        pane.Children.Add(Kit.Eyebrow("Name", Theme.Faint));
        var name = Kit.Field("Name of the deck", 48);
        name.Text = _name;
        name.MaxLength = 60;
        name.TextChanged += (_, _) =>
        {
            _name = name.Text;
            _problem = "";
            DrawBar();
        };
        pane.Children.Add(name);

        _noteHost = new Border();
        if (Letters) LettersPane(pane);
        else WordsPane(pane);
        pane.Children.Add(_noteHost);
        DrawNote();
        return pane;
    }

    private void DrawNote() => _noteHost.Child = _note.Length > 0 ? Kit.Note(_note, 13) : null;

    private FrameworkElement Right()
    {
        var host = new StackPanel { Spacing = 10 };
        _listHost = new Border();
        host.Children.Add(_listHost);
        DrawList();
        return host;
    }

    // ---- Kanji

    private bool Has(string kanji) => _all.Contains(kanji) && !_removed.Contains(kanji);

    /// <summary>In the deck and out again: a kanji the deck held is marked taken out (and can come back); one added now just goes.</summary>
    private void Toggle(string kanji)
    {
        if (Has(kanji))
        {
            if (_original.Contains(kanji)) _removed.Add(kanji);
            else
            {
                _all.Remove(kanji);
                _order.Remove(kanji);
            }
        }
        else if (_original.Contains(kanji)) _removed.Remove(kanji);
        else if (_all.Add(kanji)) _order.Add(kanji);
    }

    private void LettersPane(StackPanel pane)
    {
        pane.Children.Add(Kit.Eyebrow("Type or paste kanji", Theme.Faint));
        var box = Kit.Field("Any text: the kanji in it are picked out", 96);
        box.AcceptsReturn = true;
        box.TextWrapping = TextWrapping.Wrap;
        box.CornerRadius = new CornerRadius(12);
        box.Padding = new Thickness(18, 12, 18, 12);
        pane.Children.Add(box);
        var add = Kit.Pill("Add these", async () =>
        {
            var text = box.Text;
            if (text.Trim().Length == 0) return;
            _note = "Checking…";
            DrawNote();
            var decks = _decks;
            var (known, unknown) = await Task.Run(() => decks.CheckLetters(text));
            var fresh = known.Count(k => !Has(k));
            foreach (var k in known)
                if (!Has(k)) Toggle(k);
            box.Text = "";
            _note = (fresh > 0 ? $"Added {Kit.Count(fresh, "kanji", "kanji")}. " : "Nothing new to add. ")
                + (unknown.Count > 0 ? "Not in the dictionary: " + string.Join(" ", unknown.Take(30)) + (unknown.Count > 30 ? " …" : "") : "");
            DrawNote();
            DrawList();
            DrawGrid();
            DrawBar();
        }, height: 40);
        pane.Children.Add(add);

        pane.Children.Add(Kit.Eyebrow("Or pick from a level", Theme.Faint));
        var tabs = new PillTabs(["N5", "N4", "N3", "N2", "N1"], 5 - _level, i =>
        {
            _level = 5 - i;
            _gridShown = GridStep;
            DrawGrid();
        }, i => Theme.Block(Theme.Level(5 - i)), 36);
        pane.Children.Add(tabs);
        _gridHost = new Border();
        pane.Children.Add(_gridHost);
        DrawGrid();
    }

    private void DrawGrid()
    {
        if (!Letters) return;
        var kanji = S.KanjiOf(_level);
        var panel = new StackPanel { Spacing = 10 };
        var missing = kanji.Where(k => !Has(k)).ToList();
        var actions = Kit.Row(8);
        if (missing.Count > 0)
            actions.Children.Add(Kit.Pill($"Add all {Kit.Level(_level)} ({missing.Count})", () =>
            {
                foreach (var k in missing) Toggle(k);
                DrawGrid();
                DrawList();
                DrawBar();
            }, height: 36));
        if (kanji.Count > missing.Count)
            actions.Children.Add(Kit.Pill("Take the level out", () =>
            {
                foreach (var k in kanji.Where(Has).ToList()) Toggle(k);
                DrawGrid();
                DrawList();
                DrawBar();
            }, height: 36));
        panel.Children.Add(actions);

        var wrap = new WrapPanel { Spacing = 6, LineSpacing = 6 };
        foreach (var k in kanji.Take(_gridShown)) wrap.Children.Add(Cell(k, 42, () =>
        {
            Toggle(k);
            DrawGrid();
            DrawList();
            DrawBar();
        }));
        panel.Children.Add(wrap);
        if (kanji.Count > _gridShown)
            panel.Children.Add(Kit.Pill($"Show {Math.Min(GridStep, kanji.Count - _gridShown)} more", () =>
            {
                _gridShown += GridStep;
                DrawGrid();
            }, height: 36));
        _gridHost.Child = panel;
    }

    /// <summary>A kanji as a button: solid in the kanji colour when it is in the deck.</summary>
    private Button Cell(string kanji, double size, Action click)
    {
        var inDeck = Has(kanji);
        var text = Kit.J(kanji, size * 0.5, 600, inDeck ? Theme.White : Theme.Ink, wrap: false);
        text.HorizontalAlignment = HorizontalAlignment.Center;
        text.VerticalAlignment = VerticalAlignment.Center;
        var cell = Kit.Press(text, inDeck ? Theme.Block(Tint.Kanji) : Theme.Card, click, 8, kanji + (inDeck ? ", in the deck" : ", not in the deck"));
        cell.Width = size;
        cell.Height = size;
        cell.HorizontalAlignment = HorizontalAlignment.Left;
        cell.VerticalAlignment = VerticalAlignment.Top;
        return cell;
    }

    // ---- Words

    private void WordsPane(StackPanel pane)
    {
        pane.Children.Add(Kit.Eyebrow("Find words", Theme.Faint));
        var box = Kit.Field("Search in Japanese or English", 48);
        box.Text = _query;
        box.TextChanged += (_, _) =>
        {
            _query = box.Text;
            _wait.Stop();
            _wait.Start();
        };
        pane.Children.Add(box);
        _resultsHost = new Border();
        pane.Children.Add(_resultsHost);
        Search();
    }

    private bool InDeck(long wordId) =>
        _added.Any(w => w.Id == wordId) || _kept.Any(k => k.WordId == wordId && !_removedCards.Contains(k.EntryId));

    private async void Search()
    {
        if (Letters) return;
        var text = _query.Trim();
        var run = ++_run;
        if (text.Length == 0)
        {
            _resultsHost.Child = Kit.Note("Type a word in kanji or kana (食べる, たべる), or its meaning in English (eat). Click a result to add it.", 13);
            return;
        }
        var dictionary = S.Dictionary;
        List<WordBrief> words;
        try
        {
            words = await Task.Run(() => dictionary.Search(text, 30));
        }
        catch (Exception e)
        {
            Log.Write("deck edit search: " + e.Message);
            words = [];
        }
        if (run != _run) return;
        if (words.Count == 0)
        {
            _resultsHost.Child = Kit.Note("No words match. Check the spelling, or try the reading in kana.", 13);
            return;
        }
        _resultsHost.Child = Kit.ListGroup(words.Select(ResultRow).ToArray());
    }

    private FrameworkElement ResultRow(WordBrief word)
    {
        var have = InDeck(word.Id);
        var head = Kit.Row(10, Kit.J(word.Kanji ?? word.Kana, 18, 600, Theme.Ink, wrap: false));
        if (word.Kanji != null) head.Children.Add(Kit.J(word.Kana, 13, 500, Theme.Muted, wrap: false));
        foreach (var child in head.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        var words = Kit.Column(1, head, Kit.Note(word.Meaning, 12.5, lines: 1));
        words.VerticalAlignment = VerticalAlignment.Center;
        var mark = have ? (FrameworkElement)Kit.Chip("In the deck", Theme.Of(Tint.Sentences)) : Kit.Icon("\uE710", 14, Theme.Of(Tint.Words));
        mark.VerticalAlignment = VerticalAlignment.Center;
        var grid = new Grid { ColumnSpacing = 12, MinHeight = 48, Margin = new Thickness(14, 6, 14, 6) };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(words);
        Grid.SetColumn(mark, 1);
        grid.Children.Add(mark);
        return Kit.Press(grid, Color.FromArgb(0, 0, 0, 0), have ? (Action?)null : () =>
        {
            _added.Add(word);
            Search();
            DrawList();
            DrawBar();
        }, 8, word.Kanji ?? word.Kana);
    }

    // ---- What the deck holds (at the right)

    private void DrawList()
    {
        var panel = new StackPanel { Spacing = 10 };
        if (Letters)
        {
            var count = _order.Count(Has);
            panel.Children.Add(Kit.Section("In this deck", "", Kit.Note(Kit.Count(count, "kanji", "kanji"), 13)));
            if (_order.Count == 0)
                panel.Children.Add(Kit.Card(Kit.Note("Nothing yet. Pick kanji from a level or paste some text.", 14), 20));
            else
            {
                var wrap = new WrapPanel { Spacing = 6, LineSpacing = 6 };
                foreach (var k in _order)
                {
                    var cell = Cell(k, 48, () =>
                    {
                        Toggle(k);
                        DrawList();
                        DrawGrid();
                        DrawBar();
                    });
                    if (_removed.Contains(k)) cell.Opacity = 0.35;
                    wrap.Children.Add(cell);
                }
                panel.Children.Add(wrap);
                var taken = _removed.Count;
                var fresh = _all.Count(k => !_original.Contains(k));
                panel.Children.Add(Kit.Note(
                    (fresh > 0 ? $"{fresh} to add. " : "") + (taken > 0 ? $"{taken} faded ones will be taken out. Click one to put it back. " : "")
                    + (fresh + taken == 0 ? "Click a kanji to take it out." : ""), 12.5, Theme.Faint));
            }
        }
        else
        {
            var rows = new List<UIElement>();
            foreach (var item in _kept) rows.Add(WordLine(item.Written, item.Reading, item.Meaning, _removedCards.Contains(item.EntryId), false, () =>
            {
                if (!_removedCards.Remove(item.EntryId)) _removedCards.Add(item.EntryId);
                DrawList();
                Search();
                DrawBar();
            }));
            foreach (var word in _added) rows.Add(WordLine(word.Kanji ?? word.Kana, word.Kanji != null ? word.Kana : null, word.Meaning, false, true, () =>
            {
                _added.Remove(word);
                DrawList();
                Search();
                DrawBar();
            }));
            var count = _kept.Count(k => !_removedCards.Contains(k.EntryId)) + _added.Count;
            panel.Children.Add(Kit.Section("In this deck", "", Kit.Note(Kit.Count(count, "word"), 13)));
            if (rows.Count == 0) panel.Children.Add(Kit.Card(Kit.Note("Nothing yet. Search for a word and click it to add it.", 14), 20));
            else panel.Children.Add(Kit.ListGroup(rows.ToArray()));
        }
        _listHost.Child = panel;
    }

    private static FrameworkElement WordLine(string written, string? reading, string meaning, bool removed, bool added, Action click)
    {
        var head = Kit.Row(10, Kit.J(written, 18, 600, Theme.Ink, wrap: false));
        if (reading != null) head.Children.Add(Kit.J(reading, 13, 500, Theme.Muted, wrap: false));
        foreach (var child in head.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        var words = Kit.Column(1, head, Kit.Note(meaning, 12.5, lines: 1));
        words.VerticalAlignment = VerticalAlignment.Center;
        words.Opacity = removed ? 0.4 : 1;
        var tag = removed ? Kit.Chip("Taken out · undo", Theme.Of(Tint.Kanji)) : added ? Kit.Chip("Added · remove", Theme.Of(Tint.Sentences)) : Kit.Chip("Remove");
        var grid = new Grid { ColumnSpacing = 12, MinHeight = 48, Margin = new Thickness(14, 6, 14, 6) };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(words);
        Grid.SetColumn(tag, 1);
        grid.Children.Add(tag);
        return Kit.Press(grid, Color.FromArgb(0, 0, 0, 0), click, 8, written);
    }

    // ---- The bar at the foot: Save, and the question when leaving with changes

    private void DrawBar()
    {
        if (_leaving)
        {
            var buttons = Kit.Row(8,
                Kit.Pill("Keep editing", () =>
                {
                    _leaving = false;
                    DrawBar();
                }, height: 40),
                Kit.Pill("Leave without saving", () => Main.Back(), Theme.Wrong, 40));
            _barHost.Child = Kit.TintCard(Kit.Column(10,
                Kit.T("Leave without saving?", 16, 700),
                Kit.Note("What you changed in this deck is lost.", 13.5),
                buttons), Theme.Wrong, 16, 12);
            return;
        }

        var name = _name.Trim();
        var changes = Letters
            ? $"{_all.Count(k => !_original.Contains(k))} to add · {_removed.Count} to take out"
            : $"{_added.Count} to add · {_removedCards.Count} to take out";
        var hint = Kit.Note(_problem.Length > 0 ? _problem : id == null ? "The deck is saved when you click Save." : changes, 13, _problem.Length > 0 ? Theme.Wrong : null);
        hint.VerticalAlignment = VerticalAlignment.Center;
        var save = Kit.Main(id == null ? "Save the deck" : "Save changes", Save);
        save.IsEnabled = name.Length > 0 && (id == null || Dirty);
        var cancel = Kit.Pill("Cancel", Close);
        var actions = Kit.Row(10, cancel, save);
        actions.HorizontalAlignment = HorizontalAlignment.Right;
        var bar = Kit.Split(hint, actions, 20);
        bar.Padding = new Thickness(0, 14, 0, 0);
        bar.BorderBrush = Kit.B(Theme.Line);
        bar.BorderThickness = new Thickness(0, 1, 0, 0);
        _barHost.Child = bar;
    }

    private void Save()
    {
        var name = _name.Trim();
        if (name.Length == 0) return;
        if (Decks.LevelOf(name) != null)
        {
            _problem = "That name belongs to the course's decks. Pick another.";
            DrawBar();
            return;
        }
        try
        {
            if (Letters)
            {
                var keep = _order.Where(Has).ToList();
                if (id is { } deck)
                    _decks.SaveLetters(deck, name, _all.Where(k => !_original.Contains(k)), _removed);
                else _decks.CreateLetters(name, keep);
            }
            else
            {
                if (id is { } deck)
                    _decks.SaveWords(deck, name, _added, _removedCards);
                else _decks.CreateWords(name, _added);
            }
        }
        catch (Exception e)
        {
            Log.Write("deck save: " + e.Message);
            _problem = "The deck could not be saved. Try again.";
            DrawBar();
            return;
        }
        Main.Back();
    }
}
