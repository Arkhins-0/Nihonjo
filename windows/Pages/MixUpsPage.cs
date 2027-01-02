using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// Mix-ups, the phone's confusion notebook: the grammar choices picked where another belonged, the most repeated first,
/// each with why it doesn't fit and why the right one does, and a drill of the grammar of the top few.
/// </summary>
public sealed class MixUpsPage : PageBase
{
    /// <summary>How many points one drill takes.</summary>
    private const int DrillSize = 8;

    public MixUpsPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var notebook = new MixUpNotebook(S.Store.Phone);
        var list = notebook.Entries();
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Mix-ups", "迷", "Grammar you pick by mistake", null, Main.Back));
        if (list.Count == 0)
        {
            page.Children.Add(Kit.Card(Kit.Note("When you pick a wrong choice in a grammar question, here or in a test, the mix-up is kept here with the reasons, so the ones that keep coming back can be drilled.", 14)));
            return page;
        }

        var points = list.Select(c => c.PointId).Distinct().Take(DrillSize)
            .Select(id => S.Course.Point(id)).OfType<GrammarPoint>().ToList();
        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow("Your mix-ups"));
        var figures = Kit.Row(32,
            Kit.HeroFigure(list.Count.ToString(), list.Count == 1 ? "mix-up" : "mix-ups", 36),
            Kit.HeroFigure(points.Count.ToString(), points.Count == 1 ? "point to drill" : "points to drill", 36));
        foreach (var child in figures.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Bottom;
        figures.Margin = new Thickness(0, 8, 0, 0);
        words.Children.Add(figures);
        var line = Kit.T(list.Count == 1 ? "A drill goes through its grammar with fresh questions."
            : $"The most repeated first. A drill goes through the grammar of the top {points.Count} with fresh questions.", 14, 600, Theme.White80, lines: 3);
        line.MaxWidth = 560;
        line.Margin = new Thickness(0, 6, 0, 0);
        words.Children.Add(line);
        if (points.Count > 0)
        {
            var drill = Kit.HeroPill(points.Count == 1 ? "Drill it" : "Drill these", () => Main.Push(new GrammarLessonPage(Main, points)));
            drill.Margin = new Thickness(0, 16, 0, 0);
            words.Children.Add(drill);
        }
        page.Children.Add(Kit.Hero(Theme.Block(Tint.Grammar), "迷", words, artSize: 200));

        page.Children.Add(Kit.Section("Most repeated", "混同"));
        page.Children.Add(Kit.Tiles(2, 16, [.. list.Select(entry => (UIElement?)Card(notebook, entry))]));
        return page;
    }

    private UIElement Card(MixUpNotebook notebook, Confusion entry)
    {
        var picked = Japanese.Plain(entry.Picked);
        var answer = Japanese.Plain(entry.Answer);
        var body = new StackPanel { Spacing = 8 };
        var head = Kit.Split(Kit.J($"{picked}  for  {answer}", 20, 700, wrap: false),
            Kit.Chip(entry.Count == 1 ? "once" : $"{entry.Count} times", entry.Count > 1 ? Theme.Of(Tint.Grammar) : null, solid: entry.Count > 1));
        body.Children.Add(head);
        if (!string.IsNullOrWhiteSpace(entry.Sentence))
            body.Children.Add(Kit.J(System.Text.RegularExpressions.Regex.Replace(Japanese.Plain(entry.Sentence), "＿+", $"［{answer}］"), 17, 500));
        body.Children.Add(Kit.Note($"N{entry.LevelNumber}", 12.5, Theme.Faint));
        if (!string.IsNullOrWhiteSpace(entry.Why)) body.Children.Add(Why(answer, entry.Why!, true));
        if (!string.IsNullOrWhiteSpace(entry.Reason)) body.Children.Add(Why(picked, entry.Reason!, false));
        var sorted = Kit.Pill("I've got this now", () =>
        {
            notebook.Remove(entry.Key);
            Shown(null);
        }, height: 38);
        sorted.Margin = new Thickness(0, 4, 0, 0);
        body.Children.Add(sorted);
        var card = Kit.Card(body, 18);
        card.VerticalAlignment = VerticalAlignment.Top;
        return card;
    }

    /// <summary>One choice and the reason it fits (green) or doesn't (red).</summary>
    private static UIElement Why(string choice, string reason, bool right)
    {
        var color = right ? Theme.Right : Theme.Wrong;
        var text = Kit.Column(1, Kit.J(choice, 15, 700, color, wrap: false), Kit.Note(reason, 13.5));
        return new Border { Child = text, BorderBrush = Kit.B(color), BorderThickness = new Thickness(3, 0, 0, 0), Padding = new Thickness(10, 2, 0, 2) };
    }
}
