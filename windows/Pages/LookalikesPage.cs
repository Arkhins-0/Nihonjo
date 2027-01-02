using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>Grammar look-alikes by level: the patterns learners and the exam mix up, each set with its drill.</summary>
public sealed class LookalikesPage : PageBase
{
    public LookalikesPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    /// <summary>How many sets there are, for a Practice row.</summary>
    public static int SetCount(Study study) => PracticeExtras.Lookalikes(study.Course).Count;

    private UIElement Build()
    {
        var groups = PracticeExtras.Lookalikes(S.Course);
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Look-alikes", "似", "Grammar that gets mixed up", null, Main.Back));

        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow("Grammar that gets mixed up"));
        var figures = Kit.Row(32,
            Kit.HeroFigure(groups.Count.ToString(), "sets", 36),
            Kit.HeroFigure(groups.Sum(g => g.Members.Count).ToString(), "patterns", 36),
            Kit.HeroFigure(groups.Sum(g => g.Drill.Count).ToString(), "questions", 36));
        foreach (var child in figures.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Bottom;
        figures.Margin = new Thickness(0, 8, 0, 0);
        words.Children.Add(figures);
        var line = Kit.T("Each set puts the patterns side by side with one rule each, then asks which one fits, as the JLPT's grammar questions do.", 14, 600, Theme.White80, lines: 3);
        line.MaxWidth = 600;
        line.Margin = new Thickness(0, 6, 0, 0);
        words.Children.Add(line);
        page.Children.Add(Kit.Hero(Theme.Block(Tint.Grammar), "似", words, artSize: 200));

        if (groups.Count == 0)
        {
            page.Children.Add(Kit.Note("The look-alike sets come with the course data: none are downloaded on this PC yet.", 14).Spaced(16));
            return page;
        }
        for (var level = 5; level >= 1; level--)
        {
            var ofLevel = groups.Where(g => g.Jlpt == level).ToList();
            if (ofLevel.Count == 0) continue;
            page.Children.Add(Kit.Section(Kit.Level(level), "似"));
            page.Children.Add(Kit.ListGroup([.. ofLevel.Select(group => (UIElement?)Kit.ListRow(GlyphOf(group.Title), Japanese.Plain(group.Title),
                $"{group.Members.Count} patterns · {group.Drill.Count} questions", Theme.Block(Theme.Level(level)),
                onClick: () => Main.Push(new LookalikeGroupPage(Main, group))))]));
        }
        return page;
    }

    /// <summary>The title's first kanji, else its first kana: 何 for 何か or 何も, ば for ば, たら...</summary>
    private static string GlyphOf(string title)
    {
        var plain = Japanese.Plain(title);
        var c = plain.FirstOrDefault(Japanese.IsKanji);
        if (c == default) c = plain.FirstOrDefault(Japanese.IsKana);
        if (c == default && plain.Length > 0) c = plain[0];
        return c == default ? "似" : c.ToString();
    }
}

internal static class LookalikeExtras
{
    public static T Spaced<T>(this T element, double top) where T : FrameworkElement
    {
        element.Margin = new Thickness(0, top, 0, 0);
        return element;
    }
}

/// <summary>One look-alike set: each pattern with its rule and examples side by side, then the which-one drill.</summary>
public sealed class LookalikeGroupPage : PageBase
{
    private readonly LookalikeGroup _group;

    public LookalikeGroupPage(MainWindow main, LookalikeGroup group) : base(main) => _group = group;

    public override void Shown(object? arg) => Set(Scroll(Build()));

    /// <summary>Each pattern of a set in its own colour, so they stand apart at a glance.</summary>
    public static Color MemberColor(int index) => Theme.Block(new[] { Tint.Grammar, Tint.Words, Tint.Dialogue, Tint.Kanji }[index % 4]);

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header(Japanese.Plain(_group.Title), "似", $"{_group.Level} look-alikes", null, Main.Back));

        var cards = new List<UIElement?>();
        for (var i = 0; i < _group.Members.Count; i++) cards.Add(Member(i));
        page.Children.Add(Kit.Tiles(_group.Members.Count >= 3 ? 3 : _group.Members.Count, 16, [.. cards]));

        page.Children.Add(Kit.Section("Which one?", "どっち"));
        if (_group.Drill.Count == 0)
        {
            page.Children.Add(Kit.Note("This set has no questions yet.", 14));
            return page;
        }
        var start = Kit.Main($"Start the {Kit.Count(_group.Drill.Count, "question")}", () => Main.Push(new LookalikeDrillPage(Main, _group)), "Enter", 52);
        start.HorizontalAlignment = HorizontalAlignment.Left;
        page.Children.Add(Kit.Note("Pick which pattern fits the blank, with why each one does or doesn't. A wrong pick is kept in Mix-ups.", 14).Spaced(0));
        page.Children.Add(start.Spaced(12));
        return page;
    }

    private UIElement Member(int index)
    {
        var member = _group.Members[index];
        var color = MemberColor(index);
        var label = Japanese.Plain(member.Label);
        var body = new StackPanel { Spacing = 10 };
        var tag = Kit.Card(Kit.J(label, 26, 700, Theme.White, wrap: false), 10, 10, color);
        tag.HorizontalAlignment = HorizontalAlignment.Left;
        body.Children.Add(tag);
        body.Children.Add(Kit.T(member.Rule, 15, 500));
        foreach (var pair in _group.Pairs.Where(p => p.Member == index))
        {
            var sentence = Furigana.Markup(pair.Ja, 20, S.Store.Readings, null, label, color);
            var lines = Kit.Column(2, sentence, Kit.Note(pair.En, 13.5));
            body.Children.Add(Kit.Split(lines, Kit.Play(Speech.OfMarkup(pair.Ja), color, 36)));
            if (pair.Words.Count > 0)
                body.Children.Add(Kit.Note(string.Join("   ", pair.Words.Select(w => $"{w.W} {w.R} {w.En}")), 12.5, Theme.Faint));
        }
        if (S.Course.Point(member.Point) is { } point)
            body.Children.Add(Kit.Pill("Open the lesson", () => Main.Push(new GrammarDetailPage(Main, point)), height: 38));
        var card = Kit.Card(body, 18);
        card.VerticalAlignment = VerticalAlignment.Top;
        return card;
    }
}
