using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// One word: a solid hero in the words colour with the word and its reading, every meaning numbered,
/// its kanji, other ways to write it, how well it is remembered and sentences that use it.
/// </summary>
public sealed partial class WordDetailPage(MainWindow main, long id) : PageBase(main)
{
    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Word", "語", "Library", back: Main.Back));

        WordInfo? info = null;
        try
        {
            info = S.Dictionary.Word(id);
        }
        catch (Exception e)
        {
            Log.Write("word page: " + e.Message);
        }
        if (info == null)
        {
            page.Children.Add(Kit.Card(Kit.Column(12,
                Kit.T("This word isn't in the dictionary", 17, 700),
                Kit.Note("It may have been removed when the study data was updated.", 13.5),
                Kit.Pill("Back", Main.Back)), 24));
            return page;
        }

        var writing = info.Writings.FirstOrDefault();
        var reading = info.Readings.FirstOrDefault() ?? "";
        var card = S.Store.Card(new CardKey(ItemKind.Word, id.ToString()));

        page.Children.Add(Hero(info, writing, reading, card != null));

        // Meanings and kanji | other forms and memory.
        var left = new StackPanel();
        left.Children.Add(Kit.Section("Meanings", "意味"));
        left.Children.Add(Meanings(info));
        var kanji = (writing ?? "").Where(Japanese.IsKanji).Distinct().Select(c => c.ToString()).ToList();
        if (kanji.Count > 0)
        {
            left.Children.Add(Kit.Section("Kanji", "字"));
            var wrap = new WrapPanel { Spacing = 10, LineSpacing = 10 };
            foreach (var k in kanji) wrap.Children.Add(KanjiCell(k));
            left.Children.Add(wrap);
        }

        var right = new StackPanel();
        var others = info.Writings.Skip(1).Concat(writing == null ? info.Readings.Skip(1) : info.Readings).Distinct().ToList();
        if (others.Count > 0)
        {
            right.Children.Add(Kit.Section("Other forms", "他"));
            var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var form in others) wrap.Children.Add(LibraryParts.Form(form));
            right.Children.Add(Kit.Card(wrap, 22));
        }
        if (card != null)
        {
            right.Children.Add(Kit.Section("Memory", "記憶"));
            right.Children.Add(LibraryParts.MemoryCard(card, Tint.Words));
        }
        if (right.Children.Count > 0) page.Children.Add(Kit.Cols(24, new[] { 3.0, 2.0 }, left, right));
        else page.Children.Add(left);

        // Sentences.
        List<Sentence> sentences;
        try
        {
            sentences = S.Dictionary.SentencesWith(writing ?? reading, 4);
        }
        catch (Exception e)
        {
            Log.Write("word sentences: " + e.Message);
            sentences = [];
        }
        if (sentences.Count > 0)
        {
            var mark = writing ?? reading;
            page.Children.Add(Kit.Section("Example sentences", "例文"));
            page.Children.Add(Kit.Tiles(2, 12, sentences.Select(s => (UIElement)LibraryParts.SentenceCard(S, s, mark, Theme.Of(Tint.Words))).ToArray()));
        }
        return page;
    }

    private FrameworkElement Hero(WordInfo info, string? writing, string reading, bool studied)
    {
        var shown = writing ?? reading;
        var size = shown.Length > 7 ? 40 : shown.Length > 4 ? 52 : 64;
        var word = Furigana.Build([new Ruby(shown, writing != null ? reading : null)], size, true, Theme.White);

        var first = info.Senses.FirstOrDefault();
        var meaning = first == null ? "" : string.Join(", ", first.Glosses.Take(3));
        var words = Kit.Column(10, Kit.Eyebrow("Word"), word);
        if (meaning.Length > 0) words.Children.Add(Kit.T(meaning, 20, 700, Theme.White, lines: 2));
        if (studied)
        {
            var tags = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            tags.Children.Add(LibraryParts.HeroTag("In your study"));
            words.Children.Add(tags);
        }

        var play = Kit.Play(reading, Theme.Alpha(Theme.White, 0.22), 48);
        return Kit.Hero(Theme.Block(Tint.Words), null, Kit.Split(words, play, 16), padding: 30);
    }

    /// <summary>Every sense numbered, its parts of speech over it when they change.</summary>
    private static Border Meanings(WordInfo info)
    {
        var rows = new StackPanel { Spacing = 16 };
        var n = 0;
        foreach (var sense in info.Senses)
        {
            n++;
            var number = Kit.T(n.ToString(), 13, 700, Theme.White, wrap: false);
            number.HorizontalAlignment = HorizontalAlignment.Center;
            number.VerticalAlignment = VerticalAlignment.Center;
            var mark = new Border
            {
                Width = 28,
                Height = 28,
                CornerRadius = new CornerRadius(14),
                Background = Kit.B(Theme.Block(Tint.Words)),
                Child = number,
                VerticalAlignment = VerticalAlignment.Top,
            };
            var text = Kit.Column(3);
            var pos = string.Join(", ", sense.PartsOfSpeech);
            if (pos.Length > 0) text.Children.Add(Kit.T(pos, 12, 600, Theme.Faint));
            text.Children.Add(Kit.T(string.Join("; ", sense.Glosses), 16.5, 600));

            var row = new Grid { ColumnSpacing = 14 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(mark);
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            rows.Children.Add(row);
        }
        if (n == 0) rows.Children.Add(Kit.Note("No meanings in the dictionary.", 13.5));
        return Kit.Card(rows, 22);
    }

    /// <summary>A kanji of the word as a cell that opens its page: solid once studied.</summary>
    private Button KanjiCell(string kanji)
    {
        var info = S.Dictionary.Kanji(kanji);
        var studied = S.Store.Card(new CardKey(ItemKind.Kanji, kanji)) != null;
        var glyph = Kit.J(kanji, 32, 600, studied ? Theme.White : Theme.Of(Tint.Kanji), wrap: false);
        glyph.VerticalAlignment = VerticalAlignment.Center;
        var words = Kit.Column(0,
            Kit.T(info?.Meanings.FirstOrDefault() ?? "Kanji", 14, 700, studied ? Theme.White : Theme.Ink, wrap: false, lines: 1),
            Kit.T(info?.Level is { } level ? Kit.Level(level) : "", 12, 600, studied ? Theme.White80 : Theme.Faint, wrap: false));
        words.VerticalAlignment = VerticalAlignment.Center;
        words.MaxWidth = 140;
        var row = Kit.Row(12, glyph, words);
        row.Margin = new Thickness(16, 0, 18, 0);
        row.VerticalAlignment = VerticalAlignment.Center;
        var cell = Kit.Press(row, studied ? Theme.Block(Tint.Kanji) : Theme.Card, () => Main.Push(new KanjiDetailPage(Main, kanji)), 10, kanji);
        cell.Height = 64;
        cell.HorizontalAlignment = HorizontalAlignment.Left;
        cell.VerticalAlignment = VerticalAlignment.Top;
        return cell;
    }
}
