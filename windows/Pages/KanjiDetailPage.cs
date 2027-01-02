using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// One kanji: a solid hero with its meanings, its strokes drawn in order, its readings, a line to
/// remember it by, how well it is remembered, the words it is in and sentences that use it.
/// </summary>
public sealed partial class KanjiDetailPage(MainWindow main, string kanji) : PageBase(main)
{
    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Kanji", "字", "Library", back: Main.Back));

        KanjiInfo? info = null;
        try
        {
            info = S.Dictionary.Kanji(kanji);
        }
        catch (Exception e)
        {
            Log.Write("kanji page: " + e.Message);
        }
        if (info == null)
        {
            page.Children.Add(Kit.Card(Kit.Column(10,
                Kit.J(kanji, 48, 700, Theme.Of(Tint.Kanji), wrap: false),
                Kit.T("This kanji isn't in the dictionary", 17, 700),
                Kit.Pill("Back", Main.Back)), 24));
            return page;
        }

        var key = new CardKey(ItemKind.Kanji, kanji);
        var card = S.Store.Card(key);

        // The hero and the strokes, side by side.
        var hero = Hero(info, card != null);
        if (info.Strokes.Count > 0)
            page.Children.Add(Kit.Cols(20, new[] { 5.0, 3.0 }, hero, StrokeCard(info)));
        else
            page.Children.Add(hero);

        if (KanjiPictureView.For(S, kanji, detail: true) is FrameworkElement picture)
        {
            picture.Margin = new Thickness(0, 20, 0, 0);
            page.Children.Add(picture);
        }

        // Readings, the line to remember it, memory | words.
        var left = new StackPanel();
        left.Children.Add(Kit.Section("Readings", "読み", Kit.Play(Speech.OfReadings(info.On, info.Kun), Theme.Block(Tint.Kanji), 34)));
        left.Children.Add(Kit.Card(ReadingsBody(info), 22));
        if (S.Course.KanjiHint(kanji) is { Length: > 0 } hint)
        {
            var note = Kit.SoftNote(hint, Theme.Of(Tint.Kanji), "To remember it");
            note.Margin = new Thickness(0, 14, 0, 0);
            left.Children.Add(note);
        }
        left.Children.Add(Kit.Section("Memory", "記憶"));
        left.Children.Add(LibraryParts.MemoryCard(card, Tint.Kanji));

        var right = new StackPanel();
        right.Children.Add(Kit.Section("Words with it", "語"));
        if (info.Examples.Count > 0)
            right.Children.Add(Kit.ListGroup(info.Examples.Select(w => LibraryParts.WordRow(Main, w)).ToArray()));
        else
            right.Children.Add(Kit.Card(Kit.Note("No example words for this kanji.", 13.5), 22));
        page.Children.Add(Kit.Cols(24, new[] { 1.0, 1.0 }, left, right));

        // Sentences.
        List<Sentence> sentences;
        try
        {
            sentences = S.Dictionary.SentencesWith(kanji, 4);
        }
        catch (Exception e)
        {
            Log.Write("kanji sentences: " + e.Message);
            sentences = [];
        }
        if (sentences.Count > 0)
        {
            page.Children.Add(Kit.Section("Example sentences", "例文"));
            page.Children.Add(Kit.Tiles(2, 12, sentences.Select(s => (UIElement)LibraryParts.SentenceCard(S, s, kanji, Theme.Of(Tint.Kanji))).ToArray()));
        }
        return page;
    }

    private FrameworkElement Hero(KanjiInfo info, bool studied)
    {
        var glyph = Kit.J(kanji, 120, 700, Theme.White, wrap: false);
        glyph.LineHeight = 132;
        glyph.VerticalAlignment = VerticalAlignment.Center;

        var tags = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        if (info.Level is { } level) tags.Children.Add(LibraryParts.HeroTag("JLPT " + Kit.Level(level)));
        if (info.Strokes.Count > 0) tags.Children.Add(LibraryParts.HeroTag(Kit.Count(info.Strokes.Count, "stroke")));
        if (studied) tags.Children.Add(LibraryParts.HeroTag("Studied"));

        var meanings = info.Meanings.Count > 0 ? string.Join(", ", info.Meanings.Take(4)) : "Kanji";
        var words = Kit.Column(12,
            Kit.Eyebrow("Kanji"),
            Kit.T(meanings, 28, 700, Theme.White, lines: 3, tracking: -0.6),
            tags);
        words.VerticalAlignment = VerticalAlignment.Center;

        var grid = new Grid { ColumnSpacing = 28 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.Children.Add(glyph);
        Grid.SetColumn(words, 1);
        grid.Children.Add(words);
        return Kit.Hero(Theme.Block(Tint.Kanji), null, grid, padding: 30);
    }

    /// <summary>The kanji drawn stroke by stroke; a click draws it again.</summary>
    private static Border StrokeCard(KanjiInfo info)
    {
        var view = new StrokeView(info.Strokes, Theme.Of(Tint.Kanji), 190);
        view.HorizontalAlignment = HorizontalAlignment.Center;
        var note = Kit.Note($"{Kit.Count(info.Strokes.Count, "stroke")} · click to draw again", 12.5);
        note.HorizontalAlignment = HorizontalAlignment.Center;
        var card = Kit.Card(Kit.Column(10, view, note), 20);
        card.VerticalAlignment = VerticalAlignment.Stretch;
        return card;
    }

    private static UIElement ReadingsBody(KanjiInfo info)
    {
        var body = new StackPanel { Spacing = 16 };
        void Add(string label, IReadOnlyList<string> readings)
        {
            if (readings.Count == 0) return;
            var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var reading in readings) wrap.Children.Add(LibraryParts.Form(reading));
            body.Children.Add(Kit.Column(8, Kit.Note(label, 12.5), wrap));
        }
        Add("On readings", info.On);
        Add("Kun readings", info.Kun);
        if (body.Children.Count == 0) body.Children.Add(Kit.Note("No readings in the dictionary.", 13.5));
        return body;
    }
}
