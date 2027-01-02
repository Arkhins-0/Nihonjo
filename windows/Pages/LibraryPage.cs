using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The Library section: the kanji of a level as a grid of cells, its grammar as a list, and a dictionary
/// that searches as you type. Tab, level, filter and search text are kept while the page is away.
/// </summary>
public sealed partial class LibraryPage : PageBase
{
    private static readonly string[] TabNames = ["Kanji", "Grammar", "Dictionary"];
    private static readonly string[] LevelNames = ["N5", "N4", "N3", "N2", "N1"];
    private const int MaxResults = 80;

    private sealed record Group(string Name, string Japanese, List<string> Kanji);

    private readonly DispatcherTimer _wait = new() { Interval = TimeSpan.FromMilliseconds(180) };
    private int _tab;
    private int _level;
    private string _query = "";
    private string _filter = "";
    private Border _results = new();
    private Border _list = new();
    private TextBox? _box;
    private int _starterLevel;
    private List<WordBrief> _starter = [];

    public LibraryPage(MainWindow main) : base(main)
    {
        _wait.Tick += (_, _) =>
        {
            _wait.Stop();
            DrawResults();
        };
    }

    public override void Shown(object? arg)
    {
        if (_level == 0) _level = Math.Clamp(S.Store.Level, 1, 5);
        var focus = false;
        if (arg is string key)
        {
            switch (key)
            {
                case "kanji": _tab = 0; break;
                case "grammar": _tab = 1; break;
                case "search":
                case "dictionary":
                    _tab = 2;
                    focus = true;
                    break;
            }
            ScrollToTop();
        }
        Redraw();
        if (focus) FocusBox();
    }

    public override void Hidden()
    {
        _wait.Stop();
        base.Hidden();
    }

    private void Redraw() => Set(Scroll(Build()));

    /// <summary>Puts the cursor in the search box once the page is on screen.</summary>
    private void FocusBox() => DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () =>
    {
        _box?.Focus(FocusState.Keyboard);
        _box?.SelectAll();
    });

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Library", "書庫", "Look it up", trailing: Kit.Row(8,
            Kit.Pill("Decks", () => Main.Push(new DecksPage(Main)), height: 36),
            Kit.Pill("Reader", () => Main.Push(new ReaderPage(Main)), height: 36),
            Kit.Pill("Kana chart", () => Main.Push(new KanaPage(Main)), height: 36))));

        var tabs = new PillTabs(TabNames, _tab, i =>
        {
            _tab = i;
            ScrollToTop();
            Redraw();
            if (i == 2 && _query.Length == 0) FocusBox();
        });
        PillTabs? levels = null;
        if (_tab < 2)
            levels = new PillTabs(LevelNames, 5 - _level, i =>
            {
                _level = 5 - i;
                ScrollToTop();
                Redraw();
            }, i => Theme.Block(Theme.Level(5 - i)));
        var bar = Kit.Column(12, tabs, levels);
        bar.Margin = new Thickness(0, 0, 0, 20);
        page.Children.Add(bar);

        page.Children.Add(_tab switch
        {
            0 => KanjiBody(),
            1 => GrammarBody(),
            _ => DictionaryBody(),
        });
        return page;
    }

    // ---- Shared

    /// <summary>"23 of 80 learned" set big, over a flat bar.</summary>
    private static Border Summary(int done, int total, string tail, Tint tint)
    {
        var number = Kit.T(done.ToString(), 36, 700, Theme.Of(tint), wrap: false, tracking: -0.8);
        number.VerticalAlignment = VerticalAlignment.Bottom;
        var rest = Kit.T($"of {total} {tail}", 16, 600, Theme.Muted, wrap: false);
        rest.VerticalAlignment = VerticalAlignment.Bottom;
        rest.Margin = new Thickness(0, 0, 0, 6);
        return Kit.Card(Kit.Column(12,
            Kit.Row(10, number, rest),
            Kit.Bar(total > 0 ? (double)done / total : 0, Theme.Of(tint), height: 10)), 22);
    }

    private static Border Empty(string title, string hint) =>
        Kit.Card(Kit.Column(4, Kit.T(title, 17, 700), Kit.Note(hint, 13.5)), 22);

    // ---- Kanji

    private static List<string> Letters(string text) =>
        text.Where(c => !char.IsWhiteSpace(c)).Select(c => c.ToString()).ToList();

    private UIElement KanjiBody()
    {
        var cards = S.Store.Cards();
        var groups = S.Course.KanjiThemes(_level)
            .Select(t => new Group(t.Name, t.JapaneseName, Letters(t.Kanji)))
            .Where(g => g.Kanji.Count > 0)
            .ToList();
        if (groups.Count == 0)
        {
            var all = S.Dictionary.KanjiOfLevel(_level);
            if (all.Count > 0) groups.Add(new Group($"{Kit.Level(_level)} kanji", "", all));
        }

        var body = new StackPanel();
        if (groups.Count == 0)
        {
            body.Children.Add(Empty("No kanji here yet", "The study data has no kanji for " + Kit.Level(_level) + "."));
            return body;
        }

        bool Learned(string k) => cards.ContainsKey(new CardKey(ItemKind.Kanji, k));
        var total = groups.Sum(g => g.Kanji.Count);
        var done = groups.Sum(g => g.Kanji.Count(Learned));
        body.Children.Add(Summary(done, total, "learned", Tint.Kanji));

        foreach (var group in groups)
        {
            var mine = group.Kanji.Count(Learned);
            body.Children.Add(Kit.Section(group.Name, group.Japanese, Kit.Note($"{mine} of {group.Kanji.Count}")));
            var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var kanji in group.Kanji) wrap.Children.Add(KanjiCell(kanji, Learned(kanji)));
            body.Children.Add(wrap);
        }
        return body;
    }

    /// <summary>A square cell: solid in the kanji colour once studied, a plain card before.</summary>
    private Button KanjiCell(string kanji, bool learned)
    {
        var text = Kit.J(kanji, 30, 600, learned ? Theme.White : Theme.Ink, wrap: false);
        text.HorizontalAlignment = HorizontalAlignment.Center;
        text.VerticalAlignment = VerticalAlignment.Center;
        var cell = Kit.Press(text, learned ? Theme.Block(Tint.Kanji) : Theme.Card, () => Main.Push(new KanjiDetailPage(Main, kanji)), 10, kanji);
        cell.Width = 64;
        cell.Height = 64;
        cell.HorizontalAlignment = HorizontalAlignment.Left;
        cell.VerticalAlignment = VerticalAlignment.Top;
        return cell;
    }

    // ---- Grammar

    private UIElement GrammarBody()
    {
        var points = S.Course.Grammar(_level);
        var body = new StackPanel { Spacing = 16 };
        if (points.Count == 0)
        {
            body.Children.Add(Empty("No grammar here yet", "The study data has no grammar points for " + Kit.Level(_level) + "."));
            return body;
        }
        var learned = S.Store.GrammarLearned();
        body.Children.Add(Summary(points.Count(p => learned.ContainsKey(p.Id)), points.Count, "learned", Tint.Grammar));

        var filter = Kit.Field("Filter by pattern or meaning");
        filter.Text = _filter;
        body.Children.Add(filter);

        var color = Theme.Block(Tint.Grammar);
        void Draw()
        {
            var shown = points
                .Select((p, i) => (Point: p, Number: i + 1))
                .Where(x => _filter.Length == 0
                    || x.Point.Pattern.Contains(_filter, StringComparison.OrdinalIgnoreCase)
                    || x.Point.Meaning.Contains(_filter, StringComparison.OrdinalIgnoreCase))
                .ToList();
            if (shown.Count == 0)
            {
                _list.Child = Empty("No grammar points match", "Try a shorter pattern, or a word from the meaning.");
                return;
            }
            var rows = shown.Select(x => Kit.ListRow(x.Number.ToString(), Japanese.Plain(x.Point.Pattern), x.Point.Meaning, color,
                done: learned.ContainsKey(x.Point.Id),
                onClick: () => Main.Push(new GrammarDetailPage(Main, x.Point)))).ToList();
            _list.Child = LibraryParts.TwoColumns(rows);
        }
        _list = new Border();
        Draw();
        filter.TextChanged += (_, _) =>
        {
            _filter = filter.Text.Trim();
            Draw();
        };
        body.Children.Add(_list);
        return body;
    }

    // ---- Dictionary

    private UIElement DictionaryBody()
    {
        var box = Kit.Field("Search in Japanese or English", 60);
        box.FontSize = 17;
        box.Text = _query;
        box.TextChanged += (_, _) =>
        {
            _query = box.Text;
            _wait.Stop();
            _wait.Start();
        };
        _box = box;
        _results = new Border();
        DrawResults();
        return Kit.Column(18, box, _results);
    }

    /// <summary>Counts the searches, so a slow one that finishes late does not replace a newer one.</summary>
    private int _searchRun;

    private async void DrawResults()
    {
        var text = _query.Trim();
        var run = ++_searchRun;
        var target = _results;
        if (text.Length == 0)
        {
            _results.Child = Welcome();
            return;
        }
        // A search by meaning reads the whole dictionary, so it runs beside the window, not in it.
        var dictionary = S.Dictionary;
        List<WordBrief> words;
        try
        {
            words = await Task.Run(() => dictionary.Search(text, MaxResults));
        }
        catch (Exception e)
        {
            Log.Write("library search: " + e.Message);
            words = [];
        }
        if (run != _searchRun || target != _results) return;
        KanjiInfo? kanji = null;
        if (text.Length == 1 && Japanese.IsKanji(text[0]))
        {
            try
            {
                kanji = S.Dictionary.Kanji(text);
            }
            catch (Exception e)
            {
                Log.Write("library kanji: " + e.Message);
            }
        }

        var panel = new StackPanel { Spacing = 14 };
        if (kanji != null) panel.Children.Add(KanjiOffer(kanji));
        if (words.Count > 0)
        {
            var count = Kit.Note(words.Count >= MaxResults ? $"The first {MaxResults} words" : Kit.Count(words.Count, "word"));
            count.Margin = new Thickness(6, 0, 0, 0);
            panel.Children.Add(count);
            panel.Children.Add(LibraryParts.TwoColumns(words.Select(w => LibraryParts.WordRow(Main, w)).ToList(), 10));
        }
        else if (kanji == null)
            panel.Children.Add(Empty("No words match", "Check the spelling, or try the reading in kana, or a shorter word."));
        _results.Child = panel;
    }

    /// <summary>A single kanji typed: its own page first.</summary>
    private UIElement KanjiOffer(KanjiInfo info)
    {
        var meanings = info.Meanings.Count > 0 ? string.Join(", ", info.Meanings.Take(3)) : "Kanji";
        var readings = string.Join("、", info.On.Take(2).Concat(info.Kun.Take(2)));
        return Kit.ListGroup(Kit.ListRow(info.Character, meanings, readings.Length > 0 ? readings : "Kanji page", Theme.Block(Tint.Kanji),
            value: info.Level is { } level ? Kit.Level(level) : null,
            onClick: () => Main.Push(new KanjiDetailPage(Main, info.Character))));
    }

    /// <summary>Nothing typed: a plain hint, and a few words of the studied level to start from.</summary>
    private UIElement Welcome()
    {
        var level = Math.Clamp(S.Store.Level, 1, 5);
        if (_starterLevel != level)
        {
            try
            {
                _starter = S.Dictionary.DeckWords(level).Take(16).ToList();
            }
            catch (Exception e)
            {
                Log.Write("library starter: " + e.Message);
                _starter = [];
            }
            _starterLevel = level;
        }
        var panel = new StackPanel();
        panel.Children.Add(Kit.Card(Kit.Column(6,
            Kit.T("Look up any word", 17, 700),
            Kit.Note("Type it in kanji or kana (食べる, たべる), or a meaning in English (eat). The list follows as you type.", 13.5)), 22));
        if (_starter.Count > 0)
        {
            panel.Children.Add(Kit.Section($"Start with {Kit.Level(level)} words", "語"));
            panel.Children.Add(LibraryParts.TwoColumns(_starter.Select(w => LibraryParts.WordRow(Main, w)).ToList(), 10));
        }
        return panel;
    }
}

/// <summary>Small pieces the Library pages share: a word row, the memory card, a sentence card.</summary>
internal static class LibraryParts
{
    private static readonly Color Clear = Color.FromArgb(0, 0, 0, 0);

    /// <summary>The rows in one grouped list, or, when there are many, in two side by side.</summary>
    public static UIElement TwoColumns(IReadOnlyList<UIElement> rows, int splitFrom = 8)
    {
        if (rows.Count < splitFrom) return Kit.ListGroup(rows.ToArray());
        var half = (rows.Count + 1) / 2;
        var left = Kit.ListGroup(rows.Take(half).ToArray());
        var right = Kit.ListGroup(rows.Skip(half).ToArray());
        left.VerticalAlignment = VerticalAlignment.Top;
        right.VerticalAlignment = VerticalAlignment.Top;
        return Kit.Cols(14, left, right);
    }

    /// <summary>A word in a list: the word and its reading, its meaning under it. Opens the word's page.</summary>
    public static FrameworkElement WordRow(MainWindow main, WordBrief w)
    {
        var head = Kit.Row(10, Kit.J(w.Kanji ?? w.Kana, 19, 600, Theme.Ink, wrap: false));
        if (w.Kanji != null) head.Children.Add(Kit.J(w.Kana, 13.5, 500, Theme.Muted, wrap: false));
        foreach (var child in head.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        var words = Kit.Column(1, head, Kit.Note(w.Meaning, 13, lines: 1));
        words.VerticalAlignment = VerticalAlignment.Center;

        var grid = new Grid { ColumnSpacing = 12, MinHeight = 48, Margin = new Thickness(16, 8, 14, 8) };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(words);
        var chevron = Kit.Icon(Kit.ChevronIcon, 13, Theme.Faint);
        chevron.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(chevron, 1);
        grid.Children.Add(chevron);
        return Kit.Press(grid, Clear, () => main.Push(new WordDetailPage(main, w.Id)), 8, w.Kanji ?? w.Kana);
    }

    /// <summary>A small label on a solid hero block: pale white, white words.</summary>
    public static Border HeroTag(string text)
    {
        var label = Kit.T(text, 12.5, 700, Theme.White, wrap: false);
        if (text.Any(Japanese.IsJapanese)) label.FontFamily = Kit.JapaneseFont;
        return new Border
        {
            Child = label,
            Background = Kit.B(Theme.Alpha(Theme.White, 0.22)),
            CornerRadius = new CornerRadius(10),
            Padding = new Thickness(10, 4, 10, 5),
            HorizontalAlignment = HorizontalAlignment.Left,
        };
    }

    /// <summary>A reading or a writing, set a little larger than a chip, on the card it sits in.</summary>
    public static Border Form(string text) => new()
    {
        Child = Kit.J(text, 17, 600, Theme.Ink, wrap: false),
        Background = Kit.B(Theme.CardHigh),
        CornerRadius = new CornerRadius(12),
        Padding = new Thickness(12, 6, 12, 7),
        HorizontalAlignment = HorizontalAlignment.Left,
    };

    /// <summary>How well a kanji or word is remembered: the chance today, when it comes back, or that it is not studied yet.</summary>
    public static Border MemoryCard(Card? card, Tint tint)
    {
        if (card == null)
            return Kit.Card(Kit.Column(3, Kit.T("Not studied yet", 17, 700), Kit.Note("It joins your reviews once you learn it in Study.", 13.5)), 22);
        var now = DateTimeOffset.Now;
        if (Fsrs.Retrievability(card, now) is not { } chance)
            return Kit.Card(Kit.Column(3, Kit.T("Started", 17, 700), Kit.Note("Its first review is still to come.", 13.5)), 22);

        var band = Theme.Of(Theme.Band(chance >= 0.9 ? 0 : chance >= 0.7 ? 1 : chance >= 0.5 ? 2 : 3));
        var number = Kit.T($"{(int)Math.Round(chance * 100)}%", 38, 700, band, wrap: false, tracking: -1);
        number.VerticalAlignment = VerticalAlignment.Bottom;
        var today = Kit.T("today", 15, 600, Theme.Muted, wrap: false);
        today.VerticalAlignment = VerticalAlignment.Bottom;
        today.Margin = new Thickness(0, 0, 0, 7);

        var next = card.Due is { } due
            ? due <= now ? "Review due now" : "Review in " + Fsrs.Label(due - now)
            : "";
        var facts = new List<string>();
        if (next.Length > 0) facts.Add(next);
        facts.Add(Kit.Count(card.Reps, "review") + (card.Lapses > 0 ? ", " + Kit.Count(card.Lapses, "lapse") : ""));
        if (card.LastReview is { } last) facts.Add("last on " + Kit.Date(last));
        return Kit.Card(Kit.Column(12,
            Kit.Row(8, number, today),
            Kit.Bar(chance, band, height: 10),
            Kit.Note(string.Join(" · ", facts), 13.5)), 22);
    }

    /// <summary>An example sentence: furigana (with [mark] in colour), its translation and a play button.</summary>
    public static Border SentenceCard(Study study, Sentence sentence, string? mark, Color markColor)
    {
        var text = Kit.Column(6,
            Furigana.Build(sentence.Parts, 21, study.Store.Readings, null, mark, markColor),
            Kit.Note(sentence.Translation, 13.5));
        return Kit.Card(Kit.Split(text, Kit.Play(sentence.Text)), 18);
    }
}
