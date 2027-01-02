using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// Every deck the learner has, as two lists side by side: kanji decks at the left, word decks at the
/// right. The course's own decks come first, then the learner's. Each row says how big the deck is and
/// how much of it is started and due; a row opens the deck, and a button at the top makes a new one.
/// </summary>
public sealed partial class DecksPage(MainWindow main) : PageBase(main)
{
    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var decks = new Decks(S);
        var letters = decks.All(DeckKind.Letters);
        var words = decks.All(DeckKind.Words);

        var page = new StackPanel();
        var actions = Kit.Row(8,
            Kit.Pill("New kanji deck", () => Main.Push(new DeckEditPage(Main, DeckKind.Letters)), height: 40),
            Kit.Pill("New word deck", () => Main.Push(new DeckEditPage(Main, DeckKind.Words)), height: 40));
        page.Children.Add(Kit.Header("Decks", "札", "Your kanji and words", back: Main.Back, trailing: actions));

        var total = letters.Count + words.Count;
        var due = letters.Sum(d => d.Due) + words.Sum(d => d.Due);
        page.Children.Add(Kit.Note(
            $"{Kit.Count(total, "deck")}. {(due > 0 ? Kit.Count(due, "card") + " waiting for review." : "Nothing is waiting for review.")} "
            + "The course keeps its own decks; you can make more and study them like the rest.", 14));

        var left = Side(DeckKind.Letters, letters);
        var right = Side(DeckKind.Words, words);
        left.VerticalAlignment = VerticalAlignment.Top;
        right.VerticalAlignment = VerticalAlignment.Top;
        var columns = Kit.Cols(32, left, right);
        columns.Margin = new Thickness(0, 6, 0, 0);
        page.Children.Add(columns);
        return page;
    }

    private StackPanel Side(DeckKind kind, List<DeckInfo> decks)
    {
        var letters = kind == DeckKind.Letters;
        var tint = letters ? Tint.Kanji : Tint.Words;
        var side = new StackPanel();
        var figures = Kit.Row(22,
            Kit.Figure(decks.Sum(d => d.Size).ToString(), letters ? "kanji in decks" : "words in decks", Theme.Of(tint), size: 24),
            Kit.Figure(decks.Sum(d => d.Due).ToString(), "to review", Theme.Of(Tint.Grammar), size: 24));
        side.Children.Add(Kit.Section(letters ? "Kanji decks" : "Word decks", letters ? "字" : "語", figures));

        var course = decks.Where(d => d.Course).ToList();
        var own = decks.Where(d => !d.Course).ToList();
        if (course.Count > 0)
        {
            side.Children.Add(Label("The course"));
            side.Children.Add(Kit.ListGroup(course.Select(d => Row(d, tint)).ToArray()));
        }
        side.Children.Add(Label("Your decks"));
        if (own.Count > 0) side.Children.Add(Kit.ListGroup(own.Select(d => Row(d, tint)).ToArray()));
        else
        {
            var none = Kit.Card(Kit.Column(10,
                Kit.T(letters ? "No kanji deck of your own yet" : "No word deck of your own yet", 15.5, 700),
                Kit.Note(letters ? "Pick kanji from a level or paste a list, and study them as a deck." : "Look words up in the dictionary and collect the ones you want to learn.", 13),
                Kit.Pill(letters ? "Make a kanji deck" : "Make a word deck", () => Main.Push(new DeckEditPage(Main, kind)), Theme.Block(tint), 38)), 18);
            side.Children.Add(none);
        }
        return side;
    }

    private static TextBlock Label(string text)
    {
        var label = Kit.Eyebrow(text, Theme.Faint);
        label.Margin = new Thickness(4, 14, 4, 6);
        return label;
    }

    private FrameworkElement Row(DeckInfo deck, Tint tint)
    {
        var letters = deck.Kind == DeckKind.Letters;
        var unit = letters ? "kanji" : "word";
        var parts = new List<string> { letters ? Kit.Count(deck.Size, "kanji", "kanji") : Kit.Count(deck.Size, unit) };
        if (deck.Locked) parts.Add($"opens at {Kit.Level(deck.Level ?? 5)}");
        else
        {
            parts.Add($"{deck.Started} started");
            if (deck.New > 0) parts.Add($"{deck.New} new");
        }
        var glyph = deck.Level is { } level ? Kit.Level(level) : letters ? "字" : "語";
        var value = deck.Due > 0 ? $"{deck.Due} due" : null;
        var detail = string.Join(" · ", parts);
        var row = Kit.ListRow(glyph, deck.Name, detail, Theme.Block(tint), value, onClick: () => Main.Push(new DeckDetailPage(Main, deck.Kind, deck.Id)));
        if (deck.Size == 0) return row;

        // A thin bar under the row: how much of the deck is started.
        var bar = Kit.Bar((double)deck.Started / deck.Size, Theme.Of(tint), height: 4);
        bar.Margin = new Thickness(62, 0, 16, 8);
        return Kit.Column(0, row, bar);
    }
}
