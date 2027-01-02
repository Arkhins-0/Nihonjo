using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Documents;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// Waiting for kanji: the words learned in kana that are not in the word quiz yet, by the kanji they wait for.
/// A course word is shown and asked in kana until every kanji of it is learned; this page shows how many words
/// each kanji still to learn is part of, and how many it opens by itself, so one kanji can be learned together
/// with the words it makes. The kanji that opens the most is first. Opened from Progress.
/// </summary>
public sealed partial class WaitingWordsPage : PageBase
{
    private WaitingReport _report = new([], []);
    private char? _open;

    public WaitingWordsPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        // Read again when the page comes back from a lesson: the kanji just learned has left the list.
        _report = WaitingWords.Report(S);
        if (_open is { } open && _report.Kanji.All(k => k.Kanji != open)) _open = null;
        Redraw();
    }

    private void Redraw() => Set(Scroll(Build()));

    private static string Words(int count) => count == 1 ? "1 word" : $"{count} words";

    /// <summary>What learning this kanji does, in one line: how many words it is in, and how many it opens by itself.</summary>
    private static string OpensLine(WaitingKanji kanji)
    {
        var opens = kanji.Opens == 0 ? "opens none alone"
            : kanji.Opens == kanji.Words.Count ? (kanji.Opens == 1 ? "opens it" : "opens all of them")
            : $"opens {kanji.Opens} alone";
        return $"In {Words(kanji.Words.Count)} · {opens}";
    }

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Waiting for kanji", "待", "Progress · words still in kana", back: Main.Back));
        var report = _report;
        if (report.Words.Count == 0)
        {
            page.Children.Add(Kit.Note("No word is waiting. Every word you have learned is written with its kanji, and is in the word quiz.", 15));
            return page;
        }

        page.Children.Add(Kit.Row(48,
            Kit.Figure(report.Words.Count.ToString(), report.Words.Count == 1 ? "word waiting" : "words waiting", Theme.Of(Tint.Kanji), size: 40),
            Kit.Figure(report.Kanji.Count.ToString(), "kanji to learn", size: 40),
            Kit.Figure(report.Kanji.Count(k => k.Opens > 0).ToString(), "open a word alone", size: 40)));
        var note = Kit.Note("You learned these words in kana, because a kanji in them is not learned yet. A word turns to kanji, and joins the word quiz, once every kanji in it is learned. Pick a kanji to see its words.", 13.5);
        note.Margin = new Thickness(0, 12, 0, 0);
        page.Children.Add(note);

        page.Children.Add(Kit.Section("Kanji, most words first", "漢字"));
        var color = Theme.Of(Tint.Kanji);
        var rows = report.Kanji.Select(k =>
        {
            var row = Kit.ListRow(k.Kanji.ToString(), k.Meaning.Length > 0 ? k.Meaning : k.Kanji.ToString(), OpensLine(k) + (k.Level is { } level ? " · " + Kit.Level(level) : ""),
                Theme.Block(Tint.Kanji), k.Words.Count.ToString(), onClick: () => { _open = _open == k.Kanji ? null : k.Kanji; Redraw(); });
            // The open kanji is marked with a wash of its colour.
            if (_open == k.Kanji) return (UIElement)new Border { Background = Kit.B(Theme.Soft(color)), CornerRadius = new CornerRadius(8), Child = row };
            return row;
        }).ToArray();
        var list = Kit.ListGroup(rows);
        var open = report.Kanji.FirstOrDefault(k => k.Kanji == _open);
        page.Children.Add(open == null
            ? list
            : Kit.Cols(40, [2.0, 3.0], list, Detail(open)));
        return page;
    }

    /// <summary>The words an open kanji waits in, and the way to learn it.</summary>
    private FrameworkElement Detail(WaitingKanji kanji)
    {
        var color = Theme.Of(Tint.Kanji);
        var head = Kit.Row(14, Kit.GlyphTile(kanji.Kanji.ToString(), Theme.Block(Tint.Kanji), 56),
            Kit.Column(1, Kit.T(kanji.Meaning.Length > 0 ? kanji.Meaning : kanji.Kanji.ToString(), 20, 700, wrap: false), Kit.Note(OpensLine(kanji), 13)));
        var rows = kanji.Words.Select(w => WordRow(w, kanji.Kanji, color)).ToArray();

        var actions = Kit.Row(12);
        if (kanji.CanLearn)
        {
            var item = new StudyItem(new CardKey(ItemKind.Kanji, kanji.Kanji.ToString()), Card.Fresh, true);
            actions.Children.Add(Kit.Main($"Learn {kanji.Kanji} now",
                () => Main.Push(new SessionPage(Main, [item], $"Learn {kanji.Kanji}", "字")), height: 44));
        }
        else
        {
            var why = Kit.Note(kanji.Level is { } level ? $"Taught in {Kit.Level(level)}, a level you have not reached yet" : "Not a kanji of your course", 13);
            why.VerticalAlignment = VerticalAlignment.Center;
            actions.Children.Add(why);
        }
        actions.Children.Add(Kit.Pill("Kanji page", () => Main.Push(new KanjiDetailPage(Main, kanji.Kanji.ToString())), height: 44));
        return Kit.Column(14, head, Kit.ListGroup(rows), actions);
    }

    /// <summary>One waiting word: its kana as it is shown now, its kanji form with the kanji still missing in colour, its meaning.</summary>
    private FrameworkElement WordRow(WaitingWord word, char opened, Windows.UI.Color color)
    {
        var written = new TextBlock { FontFamily = Kit.JapaneseFont, FontSize = 15 };
        foreach (var c in word.Kanji)
        {
            var run = new Run { Text = c.ToString() };
            if (word.Missing.Contains(c))
            {
                run.Foreground = Kit.B(color);
                run.FontWeight = Kit.Weight(700);
            }
            else run.Foreground = Kit.B(Theme.Muted);
            written.Inlines.Add(run);
        }
        var top = Kit.Row(10, Kit.J(word.Kana, 17, 700, wrap: false), written);
        foreach (var child in top.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Bottom;
        var others = word.Missing.Where(c => c != opened).ToList();
        var status = others.Count == 0
            ? Kit.T("opens", 12.5, 700, Theme.Of(Tint.Sentences), wrap: false)
            : Kit.J("also " + string.Concat(others), 13, 700, Theme.Muted, wrap: false);
        status.VerticalAlignment = VerticalAlignment.Center;
        var grid = new Grid { ColumnSpacing = 14, MinHeight = 44, Margin = new Thickness(8, 6, 12, 6) };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var words = Kit.Column(1, top, Kit.Note(word.Meaning, 12.5, lines: 1));
        words.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(words);
        Grid.SetColumn(status, 1);
        grid.Children.Add(status);
        return Kit.Press(grid, Windows.UI.Color.FromArgb(0, 0, 0, 0), () => Main.Push(new WordDetailPage(Main, word.WordId)), 8, word.Kana);
    }
}
