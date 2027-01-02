using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// "Spot the twin", the phone's second kind of kanji review: now and then a kanji that has look-alikes is asked the other
/// way round. Its meaning and readings are the question, and the kanji is picked among the ones it is mixed up with. A
/// pick shows the answer; the card is then graded as any other.
/// </summary>
public sealed partial class SessionPage
{
    private sealed class Twin
    {
        public List<string> Tiles = [];
        public string Answer = "";
        public string? Picked;
        public string Meaning = "";
        public string Readings = "";
    }

    private Twin? _twin;

    /// <summary>The twin question of a kanji review, or null for the plain flashcard.</summary>
    private Twin? BuildTwin(Entry entry)
    {
        if (entry.Lesson || entry.Key.Kind != ItemKind.Kanji) return null;
        try
        {
            var info = S.Dictionary.Kanji(entry.Key.Item);
            var tiles = KanjiTwins.Twins(entry.Key.Item, info is { Meanings.Count: > 0 });
            if (info == null || tiles.Count == 0) return null;
            return new Twin
            {
                Tiles = tiles,
                Answer = entry.Key.Item,
                Meaning = string.Join(", ", info.Meanings.Take(4)),
                Readings = string.Join("　", info.On.Concat(info.Kun).Take(6)),
            };
        }
        catch (Exception e)
        {
            Log.Write("spot the twin: " + e.Message);
            return null;
        }
    }

    private void TwinChoose(int index)
    {
        if (_twin == null || _revealed || index >= _twin.Tiles.Count) return;
        _twin.Picked = _twin.Tiles[index];
        Reveal();
    }

    private UIElement TwinQuiz(Entry entry, Twin twin)
    {
        var page = new StackPanel { Spacing = 14 };
        var state = entry.IsNew ? "New" : entry.Card.State == CardState.Review ? "Review" : "Learning";
        var tags = Kit.Row(8, Kit.Chip("Kanji", Theme.Block(Tint.Kanji), solid: true), Kit.Chip(state));
        tags.HorizontalAlignment = HorizontalAlignment.Center;
        var face = Kit.Column(10, tags, Kit.Note(_revealed ? "Did you know it?" : "Which kanji is it?", 14));
        ((FrameworkElement)face.Children[1]).HorizontalAlignment = HorizontalAlignment.Center;
        var meaning = Kit.T(twin.Meaning, 28, 700, lines: 2, tracking: -0.5);
        meaning.HorizontalAlignment = HorizontalAlignment.Center;
        meaning.TextAlignment = TextAlignment.Center;
        face.Children.Add(meaning);
        if (twin.Readings.Length > 0)
        {
            var readings = Kit.J(twin.Readings, 18, 600, Theme.Muted);
            readings.HorizontalAlignment = HorizontalAlignment.Center;
            readings.TextAlignment = TextAlignment.Center;
            face.Children.Add(readings);
        }
        page.Children.Add(Kit.Card(face, 32, 28));

        var tiles = new List<UIElement?>();
        for (var i = 0; i < twin.Tiles.Count; i++)
        {
            var at = i;
            var kanji = twin.Tiles[i];
            var look = !_revealed ? 0 : kanji == twin.Answer ? 2 : kanji == twin.Picked ? 3 : 4;
            var big = Kit.J(kanji, 48, 500, wrap: false);
            big.HorizontalAlignment = HorizontalAlignment.Center;
            tiles.Add(Kit.Choice(big, look, () => TwinChoose(at), Theme.Of(Tint.Kanji), kanji, (i + 1).ToString()));
        }
        page.Children.Add(Kit.Tiles(twin.Tiles.Count, 10, [.. tiles]));

        if (_revealed)
        {
            var hide = Kit.Pill("Hide answer", Hide, height: 34, hint: "H");
            hide.HorizontalAlignment = HorizontalAlignment.Center;
            page.Children.Add(hide);
            page.Children.Add(Kit.TintCard(AnswerOf(entry, null, withFront: true), Theme.Of(Tint.Kanji), 24, 28));
            _footer = GradeButtons(entry.Card);
        }
        else
        {
            var reveal = Kit.Pill("Show answer", Reveal, height: 48, hint: "Space");
            reveal.HorizontalAlignment = HorizontalAlignment.Center;
            _footer = reveal;
        }
        return page;
    }
}
