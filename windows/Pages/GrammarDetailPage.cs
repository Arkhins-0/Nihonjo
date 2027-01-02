using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The reference card of one grammar point: its pattern and meaning on a solid hero, how it is formed,
/// what it means, a note, how it sounds, and every example. Learned by going through its lesson and questions, never reviewed.
/// </summary>
public sealed partial class GrammarDetailPage : PageBase
{
    private readonly GrammarPoint point;

    /// <summary>The page's own Furigana chip: off hides every reading here. Not saved, as on the phone.</summary>
    private bool _furigana = true;

    public GrammarDetailPage(MainWindow main, GrammarPoint point) : base(main)
    {
        this.point = point;
        var key = new Microsoft.UI.Xaml.Input.KeyboardAccelerator { Key = Windows.System.VirtualKey.F };
        key.Invoked += (_, e) =>
        {
            ToggleFurigana();
            e.Handled = true;
        };
        KeyboardAccelerators.Add(key);
        KeyboardAcceleratorPlacementMode = Microsoft.UI.Xaml.Input.KeyboardAcceleratorPlacementMode.Hidden;
    }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    private void ToggleFurigana()
    {
        _furigana = !_furigana;
        Set(Scroll(Build()));
    }

    private UIElement Build()
    {
        var tint = Tint.Grammar;
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Grammar", "文", "Library", back: Main.Back,
            trailing: Kit.FuriganaChip(_furigana, ToggleFurigana, Theme.Of(tint))));

        var learned = S.Store.GrammarLearned();
        var isLearned = learned.TryGetValue(point.Id, out var learnedAt);

        // The hero: the pattern big, and its meaning.
        var title = Kit.J(Japanese.Plain(point.Pattern), 44, 700, Theme.White);
        title.LineHeight = 54;
        var words = Kit.Column(8,
            Kit.Eyebrow(point.Level > 0 ? "Grammar · " + Kit.Level(point.Level) : "Grammar"),
            title,
            Kit.T(point.Meaning, 20, 600, Theme.White, lines: 3));
        page.Children.Add(Kit.Hero(Theme.Block(tint), "文", words, padding: 30, artSize: 200));

        // The one action, and where the point stands.
        var state = isLearned
            ? Kit.Row(10, Kit.DoneStamp(Theme.Of(tint), 30), Kit.T("Learned on " + Kit.Date(learnedAt), 14, 600, Theme.Muted, wrap: false))
            : Kit.Row(10, Kit.T("Not learned yet", 14, 600, Theme.Muted, wrap: false));
        foreach (var child in state.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        // With a lesson in pages it starts there; a point with none goes straight to its questions.
        var pages = point.Lesson.Count;
        var start = pages > 0 ? $"Start lesson · {pages} {(pages == 1 ? "page" : "pages")}" : "Practise this point";
        var action = Kit.Row(18,
            Kit.Main(start, () => Main.Push(new GrammarLessonPage(Main, point))),
            state);
        action.Margin = new Thickness(0, 18, 0, 0);
        page.Children.Add(action);

        // Formation, explanation, notes and usage | examples.
        var left = new StackPanel();
        if (point.Formation.Count > 0)
        {
            left.Children.Add(Kit.Section("Formation", "形"));
            var lines = new StackPanel { Spacing = 8 };
            foreach (var line in point.Formation) lines.Children.Add(Formation(line));
            left.Children.Add(Kit.Card(lines, 16));
        }
        if (point.Explanation.Length > 0)
        {
            left.Children.Add(Kit.Section("How it works", "説明"));
            var text = Kit.T(point.Explanation, 15, 500, Theme.Ink);
            text.LineHeight = 23;
            left.Children.Add(Kit.Card(text, 22));
        }
        if (!string.IsNullOrWhiteSpace(point.Notes))
        {
            var note = Kit.SoftNote(point.Notes!, Theme.Of(Tint.Skill), "Good to know");
            note.Margin = new Thickness(0, 14, 0, 0);
            left.Children.Add(note);
        }
        if (point.Usage is { } usage && (usage.Register.Length > 0 || usage.Line.Length > 0))
        {
            left.Children.Add(Kit.Section("Usage", "用法"));
            var body = new StackPanel { Spacing = 10 };
            if (usage.Register.Length > 0) body.Children.Add(Kit.Chip(Capital(usage.Register), Theme.Of(tint)));
            if (usage.Line.Length > 0) body.Children.Add(Kit.T(usage.Line, 15, 500, Theme.Ink));
            left.Children.Add(Kit.Card(body, 22));
        }

        var right = new StackPanel();
        if (point.Examples.Count > 0)
        {
            right.Children.Add(Kit.Section("Examples", "例文"));
            var mark = MarkOf(point.Pattern);
            var list = new StackPanel { Spacing = 12 };
            foreach (var example in point.Examples) list.Children.Add(Example(example, mark, Theme.Of(tint)));
            right.Children.Add(list);
        }

        if (left.Children.Count > 0 && right.Children.Count > 0) page.Children.Add(Kit.Cols(24, new[] { 1.0, 1.0 }, left, right));
        else if (left.Children.Count > 0) page.Children.Add(left);
        else page.Children.Add(right);
        return page;
    }

    private static Border Formation(string line)
    {
        var text = Kit.T(line, 15.5, 600, Theme.Ink);
        return new Border
        {
            Child = text,
            Background = Kit.B(Theme.CardHigh),
            CornerRadius = new CornerRadius(14),
            Padding = new Thickness(14, 10, 14, 11),
        };
    }

    private Border Example(GrammarExample example, string? mark, Windows.UI.Color markColor)
    {
        var text = Kit.Column(6,
            Furigana.Markup(example.Ja, 22, _furigana && S.Store.Readings, null, mark, markColor),
            Kit.Note(example.En, 14));
        return Kit.Card(Kit.Split(text, Kit.Play(example.Ja)), 18);
    }

    /// <summary>The fixed part of a pattern ("〜ている" gives "ている"), to set apart in colour in the examples.</summary>
    private static string? MarkOf(string pattern)
    {
        var first = pattern.Split('/', '／', '、', '(', '（', '・', '[', '+')[0];
        first = first.Trim('〜', '～', '…', ' ', '　', '-');
        return first.Length >= 2 ? first : null;
    }

    private static string Capital(string text) => text.Length == 0 ? text : char.ToUpperInvariant(text[0]) + text[1..];
}
