using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Scenes of ideas: near and far (distance), more and less (compare), allowed and not (rule), sure or not (certainty), asking (question).</summary>
internal static class ConceptScenes
{
    // ---- Distance: こ, そ, あ, ど

    private static readonly Dictionary<string, string[]> DistanceSeries = new()
    {
        ["kore"] = ["これ", "それ", "あれ", "どれ"],
        ["kono"] = ["この", "その", "あの", "どの"],
        ["koko"] = ["ここ", "そこ", "あそこ", "どこ"],
        ["kochira"] = ["こちら", "そちら", "あちら", "どちら"],
        ["konna"] = ["こんな", "そんな", "あんな", "どんな"],
        ["kou"] = ["こう", "そう", "ああ", "どう"],
    };

    /// <summary>
    /// The speaker and the listener with a thing near each and one far from both: こ near me, そ near
    /// you, あ over there, ど the question. The ones the example uses light up.
    /// Beats: 0 the two people, 1 the four words, 2 the example's ones light, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Distance = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 170,
        Build = DistanceStage,
    };

    private static void DistanceStage(Stage s, SceneInput input)
    {
        var series = DistanceSeries.TryGetValue(input.Param("series") ?? "", out var found) ? found : DistanceSeries["kore"];
        var runs = input.MarkedRuns;
        var lit = Enumerable.Range(0, series.Length).Where(i => runs.Any(r => r == series[i] || r.StartsWith(series[i], StringComparison.Ordinal))).ToList();
        var captions = new[]
        {
            "near me", "near you", "over there",
            input.Param("series") switch { "koko" => "where?", "konna" => "what kind?", "kou" => "how?", _ => "which?" },
        };
        var me = Sc.Amber;
        var you = Theme.Of(Tint.Words);
        var faint = Theme.Faint;
        var thing = input.Label("a");
        var first = lit.Count > 0 ? lit.Min() : -1;

        var grid = new Grid { MaxWidth = 520, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        var columns = new List<(StackPanel Column, Ink Picture, Border Tile, TextBlock Caption, FrameworkElement? Thing, int Index)>();
        for (var index = 0; index < series.Length; index++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            // Who or where the word is near.
            var ink = new Ink(56, 40);
            switch (index)
            {
                case 0: ink.Person(28, 40, 40, me); break;
                case 1: ink.Person(28, 40, 40, you); break;
                case 2:
                    // Far from both: small and away, on a far hill.
                    ink.Dot(56 * 0.7, 40 * 0.3, 40 * 0.16, faint);
                    ink.Line(0, 40, 56, 40, faint, 2);
                    break;
                default:
                    ink.Ring(28, 40 * 0.6, 40 * 0.32, Theme.Alpha(faint, 0.5), 2);
                    break;
            }
            var word = series[index];
            var tile = Sc.Tile(word, false, word.Length > 3 ? 15 : 17);
            var caption = Sc.Caption(captions[index]);
            FrameworkElement? extra = null;
            if (thing != null && index == first) extra = Sc.Label(thing, strong: true);
            else if (thing != null) extra = new Border { Height = 34 };
            var column = Sc.Col(6, ink.Canvas, tile, caption, extra);
            Grid.SetColumn(column, index);
            grid.Children.Add(column);
            columns.Add((column, ink, tile, caption, extra, index));
        }
        s.Root.Children.Add(grid);
        s.On(() =>
        {
            var t = s.T;
            foreach (var (column, ink, tile, caption, extra, index) in columns)
            {
                var shown = t.Span(1 + index * 0.2, 1.6 + index * 0.2);
                var on = lit.Contains(index);
                column.Opacity = lit.Count > 0 && !on ? 1 - 0.55 * t.Eased(2) : 1;
                ink.Canvas.Opacity = t.Eased(0);
                Sc.Fill(tile, on && t.Now >= 2);
                Sc.Pop(tile, shown, on ? Sc.Pulse(t.Beat(2)) : 1);
                caption.Opacity = shown;
                if (extra != null && index == first) extra.Opacity = t.Eased(2);
            }
        });
    }

    // ---- Compare: bars side by side

    private sealed record Bar(string Name, double Height, bool Win, string? Tile = null, bool Mark = false, string? En = null);

    private static string CompareCaption(SceneInput input) => input.Param("mode") switch
    {
        "not-as" => "not as much as the other",
        "most" => "the most of them all",
        "which" => "which one? this one",
        "equal" => "the same",
        _ => "more than the other",
    };

    /// <summary>
    /// Bars that compare: A taller than B (より), one of two picked (のほうが), the tallest of a set
    /// (いちばん), A short of B's mark (ほど〜ない), or the two even (同じ).
    /// Beats: 0 the names, 1 the bars rise together, 2 the winner rises on (the landing), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Compare = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 165,
        Caption = CompareCaption,
        Build = CompareStage,
    };

    private const double BarMax = 72;

    private static void CompareStage(Stage s, SceneInput input)
    {
        var label = input.GrammarLabel;
        var at = input.MarkedIndex;
        var mode = input.Param("mode") ?? "more-than";
        // The names come from the example where they can: A は B より.
        var b = at >= 0 ? input.WordBefore(at) : null;
        var a = at >= 0 ? input.FirstWordBefore(at) : null;
        var pair = Enumerable.Range(0, input.Pieces.Count)
            .Where(i => SceneInput.Clean(input.Pieces[i].Text) == "と")
            .Select(i => input.WordBefore(i)).Where(w => w != null).Select(w => w!).ToList();
        var la = input.Label("a");
        var lb = input.Label("b");
        var nameA = la?.Ja ?? (mode == "which" ? pair.ElementAtOrDefault(0) : a) ?? "A";
        var nameB = lb?.Ja ?? (mode == "which" ? pair.ElementAtOrDefault(1) : b) ?? "B";
        var bars = mode switch
        {
            "not-as" => new List<Bar> { new(nameA, 0.62, false, En: la?.En), new(nameB, 1, false, label, true, lb?.En) },
            "most" => new List<Bar> { new("", 0.45, false), new("", 0.68, false), new(la?.Ja ?? "", 1, true, label, En: la?.En), new("", 0.55, false) },
            "which" => new List<Bar> { new(nameA, 0.62, false, En: la?.En), new(nameB, 1, true, label, En: lb?.En) },
            "equal" => new List<Bar> { new(nameA, 0.8, false, En: la?.En), new(nameB, 0.8, false, label, En: lb?.En) },
            _ => new List<Bar> { new(nameA, 1, true, En: la?.En), new(nameB, 0.62, false, label, En: lb?.En) },
        };
        var common = bars.Min(x => x.Height);
        var tallest = bars.Max(x => x.Height);

        var row = new List<FrameworkElement>();
        var ticks = new List<Action>();
        foreach (var bar in bars)
        {
            var tile = bar.Tile != null ? Sc.Tile(bar.Tile, true, 14) : null;
            var top = new Grid { Height = 30, Width = 48 };
            if (tile != null)
            {
                tile.HorizontalAlignment = HorizontalAlignment.Center;
                tile.VerticalAlignment = VerticalAlignment.Bottom;
                top.Children.Add(tile);
            }
            var color = bar.Win ? Sc.Amber : Theme.Alpha(Theme.Faint, 0.55);
            var fill = new Border
            {
                Width = 40,
                Height = 0,
                CornerRadius = new CornerRadius(10, 10, 4, 4),
                Background = Kit.B(color),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Bottom,
            };
            var box = new Grid { Width = 48, Height = BarMax };
            box.Children.Add(fill);
            // ほど: the mark the other bar doesn't reach.
            Ink? mark = null;
            if (mode == "not-as" && !bar.Mark)
            {
                mark = new Ink(48, BarMax);
                var y = BarMax * (1 - tallest);
                for (double x = 0; x < 48; x += 9) mark.Line(x, y, Math.Min(x + 5, 48), y, Sc.AmberBlock, 2);
                box.Children.Add(mark.Canvas);
            }
            var name = Sc.Label(new SceneWord(bar.Name.Length == 0 ? " " : bar.Name, bar.En), bar.Win);
            var column = Sc.Col(4, top, box, name);
            row.Add(column);
            var barRef = bar;
            ticks.Add(() =>
            {
                var t = s.T;
                // Everyone rises to the shortest together, then the taller ones go on.
                var rise = common * t.Eased(1) + (barRef.Height - common) * t.Eased(2);
                fill.Height = BarMax * Math.Clamp(rise, 0, 1);
                Sc.Put(fill, 1, barRef.Win ? Sc.Pulse(t.Beat(2)) : 1);
                if (tile != null) Sc.Pop(tile, t.Eased(barRef.Mark ? 1 : 2));
                name.Opacity = t.Eased(0);
            });
        }
        var panel = Sc.Row(18, VerticalAlignment.Bottom, row.ToArray());
        s.Center(panel);
        s.On(() =>
        {
            foreach (var tick in ticks) tick();
        });
    }

    // ---- Rule: may, must, must not

    private static string RuleCaption(SceneInput input) => (input.Param("kind") ?? "may") switch
    {
        "may" => "it's allowed",
        "must" => "you have to",
        "must-not" or "cannot-socially" => "it's not allowed",
        "need-not" or "no-need" => "no need to",
        "should-not" => "please don't",
        "better" => "the better thing to do",
        "instruction" => "someone said to",
        _ => "it would be good to",
    };

    /// <summary>
    /// A sign for the rule: a tick for may, a crossed circle for must not, an exclamation for must,
    /// the exclamation struck out for need not, a nudging arrow for should and better, a cross for
    /// please don't. The grammar sits beside it with what it means.
    /// Beats: 0 the sign's ring, 1 its mark draws, 2 the grammar lands, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Rule = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 120,
        Caption = RuleCaption,
        Build = RuleStage,
    };

    private static void RuleStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "may";
        var green = Theme.Of(Tint.Sentences);
        var color = kind switch
        {
            "may" or "need-not" or "no-need" => green,
            "must-not" or "cannot-socially" or "should-not" => Theme.Wrong,
            _ => Sc.Amber,
        };
        var sign = new Ink(84, 84);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 18);
        var about = input.Label("a") is { } w ? Sc.Label(w) : null;
        var words = Sc.Col(8, about, tile);
        words.HorizontalAlignment = HorizontalAlignment.Left;
        foreach (var child in words.Children) ((FrameworkElement)child).HorizontalAlignment = HorizontalAlignment.Left;
        var row = Sc.Row(20, VerticalAlignment.Center, sign.Canvas, words);
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Put(sign.Canvas, 1, Sc.Pulse(t.Beat(2)));
            sign.Clear();
            const double stroke = 6;
            var r = 42 - stroke;
            var cx = 42.0;
            var cy = 42.0;
            sign.Dot(cx, cy, r, Theme.Alpha(color, 0.12 * t.Eased(0)));
            sign.Arc(cx, cy, r, -90, 360 * t.Eased(0), color, stroke);
            var e = t.Eased(1);
            var strokes = new List<List<Point>>();
            switch (kind)
            {
                case "may":
                    strokes.Add([new Point(cx - r * 0.45, cy + r * 0.02), new Point(cx - r * 0.1, cy + r * 0.38), new Point(cx + r * 0.5, cy - r * 0.35)]);
                    break;
                case "must-not" or "cannot-socially":
                    strokes.Add([new Point(cx - r * 0.7, cy + r * 0.7), new Point(cx + r * 0.7, cy - r * 0.7)]);
                    break;
                case "should-not":
                    strokes.Add([new Point(cx - r * 0.4, cy - r * 0.4), new Point(cx + r * 0.4, cy + r * 0.4)]);
                    strokes.Add([new Point(cx + r * 0.4, cy - r * 0.4), new Point(cx - r * 0.4, cy + r * 0.4)]);
                    break;
                case "should" or "better" or "instruction":
                    // A nudge: an arc bending toward the right way.
                    strokes.Add(Sc.Quad(new Point(cx - r * 0.5, cy + r * 0.35), new Point(cx - r * 0.3, cy - r * 0.45), new Point(cx + r * 0.45, cy - r * 0.2)));
                    break;
                default:
                    // must / need not: an exclamation mark.
                    strokes.Add([new Point(cx, cy - r * 0.55), new Point(cx, cy + r * 0.15)]);
                    break;
            }
            foreach (var line in strokes) sign.Poly(Sc.PartOf(line, e), color, stroke);
            if (kind is "must" or "need-not" or "no-need" && e > 0.6)
                sign.Dot(cx, cy + r * 0.45, stroke * 0.7, color);
            if (kind is "should" or "better" or "instruction" && e >= 1)
                sign.ArrowHead(new Point(cx + r * 0.45, cy - r * 0.2), 0.2, color, stroke);
            // Need not: the must is struck through.
            if (kind is "need-not" or "no-need")
                sign.Poly(Sc.PartOf([new Point(cx - r * 0.6, cy - r * 0.6), new Point(cx + r * 0.6, cy + r * 0.6)], t.Eased(2)), green, stroke * 0.8);
            if (about != null) about.Opacity = t.Eased(0);
            Sc.Pop(tile, t.Eased(1));
        });
    }

    // ---- Certainty: a dial from no way to sure

    private static string CertaintyCaption(SceneInput input) => input.Param("source") switch
    {
        "logic" => "sure, by reasoning",
        "sure" => "certain",
        "impossible" => "no way",
        _ => "a guess",
    };

    /// <summary>
    /// How sure the speaker is, on a dial from 0 (no way) to 100 (sure): the needle sweeps to the
    /// point's value, with where the guess comes from written under it.
    /// Beats: 0 the dial, 1 to 2 the needle sweeps (lands at 2), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Certainty = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 120,
        Caption = CertaintyCaption,
        Build = CertaintyStage,
    };

    private static void CertaintyStage(Stage s, SceneInput input)
    {
        var value = Math.Clamp(input.Scene?.IntParam("value") ?? 70, 0, 100) / 100.0;
        var color = Sc.Amber;
        var dial = new Ink(130, 72);
        var percent = Kit.T("0%", 15, 700, color, wrap: false);
        var gauge = Sc.Col(0, dial.Canvas, percent);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 18);
        var about = input.Label("a") is { } w ? Sc.Label(w) : null;
        var words = Sc.Col(8, about, tile);
        foreach (var child in words.Children) ((FrameworkElement)child).HorizontalAlignment = HorizontalAlignment.Left;
        var row = Sc.Row(18, VerticalAlignment.Center, gauge, words);
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            dial.Canvas.Opacity = t.Eased(0);
            dial.Clear();
            const double stroke = 10;
            var r = 65 - stroke;
            var cx = 65.0;
            var cy = 72 - 4.0;
            dial.Arc(cx, cy, r, 180, 180, Theme.Line, stroke);
            var now = value * SceneTime.Ease(t.Span(1, 2));
            dial.Arc(cx, cy, r, 180, 180 * now, color, stroke);
            // The needle.
            var angle = Math.PI * (1 + now);
            dial.Line(cx, cy, cx + (r - stroke) * Math.Cos(angle), cy + (r - stroke) * Math.Sin(angle), Theme.Ink, 3);
            dial.Dot(cx, cy, 5, Theme.Ink);
            percent.Text = $"{(int)(value * 100 * SceneTime.Ease(t.Span(1, 2)))}%";
            if (about != null) about.Opacity = t.Eased(0);
            Sc.Put(tile, t.Eased(1), (0.6 + 0.4 * t.Eased(1)) * Sc.Pulse(t.Beat(2)));
        });
    }

    // ---- Question: a card that turns over

    private static string? QuestionCaption(SceneInput input)
    {
        if (input.Param("word") != null) return null;
        var label = input.GrammarLabel;
        return label switch
        {
            _ when label.EndsWith("ませんか", StringComparison.Ordinal) => "inviting: shall we?",
            _ when label.EndsWith("ましょうか", StringComparison.Ordinal) => "offering: shall I?",
            _ when label.EndsWith("かな", StringComparison.Ordinal) => "wondering to yourself",
            _ when label.Contains("どうか", StringComparison.Ordinal) => "whether or not",
            _ => "asking",
        };
    }

    /// <summary>
    /// A question: with a question word, a ? card turns over to show it (何, いつ, どう); else the
    /// sentence's end takes the question ending with a rising arrow, a soft wondering for かな, and
    /// yes / no for かどうか.
    /// Beats: 0 the card or the sentence's end, 1 the turn or the ending drops in, 2 the landing, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Question = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 120,
        Caption = QuestionCaption,
        Build = QuestionStage,
    };

    private static void QuestionStage(Stage s, SceneInput input)
    {
        var word = input.Param("word");
        var color = Sc.Amber;
        if (word != null)
        {
            var about = input.Label("a") is { } w ? Sc.Label(w) : null;
            var mark = Kit.J("?", 40, 700, color, wrap: false);
            mark.HorizontalAlignment = HorizontalAlignment.Center;
            mark.VerticalAlignment = VerticalAlignment.Center;
            var card = new Border
            {
                Width = 104,
                Height = 84,
                CornerRadius = new CornerRadius(18),
                Child = mark,
            };
            var rowWord = Sc.Row(16, VerticalAlignment.Center, about, card);
            s.Center(rowWord);
            s.On(() =>
            {
                var t = s.T;
                if (about != null) about.Opacity = t.Eased(0);
                // The card turns: it narrows to an edge at half way and opens on the other side.
                var turn = t.Eased(1);
                var face = Math.Abs(Math.Cos(Math.PI * turn));
                var front = turn < 0.5;
                mark.Text = front ? "?" : word;
                mark.FontSize = front ? 40 : word.Length > 3 ? 20 : 28;
                mark.Foreground = Kit.B(front ? color : Theme.White);
                card.Background = Kit.B(front ? Theme.Soft(Tint.Grammar) : Sc.AmberBlock);
                var e = t.Eased(0);
                Sc.Put(card, e, (0.6 + 0.4 * e) * Sc.Pulse(t.Beat(2)), 0, 0, Math.Max(face, 0.02));
            });
            return;
        }
        var label = input.GrammarLabel;
        var at = input.MarkedIndex;
        var aboutWord = input.Label("a");
        string before;
        if (aboutWord != null) before = aboutWord.Ja;
        else
        {
            var guess = at >= 0 ? input.WordBefore(at) : null;
            before = guess != null && guess.Length <= 5 ? guess : "……";
        }
        var kind = label.Contains("どうか", StringComparison.Ordinal) ? "yes-no" : label.EndsWith("かな", StringComparison.Ordinal) ? "wonder" : "ask";
        var beforeTile = Sc.Tile(before, false, 18);
        var labelTile = Sc.Tile(SceneInput.Short(label, 8), true, 18);
        var ink = new Ink(40, 44);
        var top = Sc.Row(6, VerticalAlignment.Bottom, beforeTile, labelTile, ink.Canvas);
        Border? yes = null;
        Border? no = null;
        FrameworkElement? below = null;
        if (kind == "yes-no")
        {
            // Whether: yes or no, the two weighed in turn.
            yes = Sc.Tile("○", false, 16, Theme.Block(Tint.Sentences));
            no = Sc.Tile("×", false, 16, Theme.Block(Tint.Kanji));
            below = Sc.Row(10, VerticalAlignment.Center, yes, no);
        }
        else if (aboutWord?.En != null) below = Sc.Caption(aboutWord.En);
        var column = Sc.Col(8, top, below);
        s.Center(column);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(beforeTile, t.Eased(0));
            var drop = t.Eased(1);
            Sc.Put(labelTile, drop, Sc.Pulse(t.Beat(2)), 0, (1 - drop) * -24);
            ink.Clear();
            var e = t.Eased(2);
            if (kind == "ask")
            {
                // The voice rising at the end.
                ink.Poly(Sc.PartOf(Sc.Quad(new Point(2, 38), new Point(24, 38), new Point(36, 6)), e), color, 3);
                if (e >= 1) ink.ArrowHead(new Point(36, 6), -1.2, color, 3);
            }
            else if (kind == "wonder")
            {
                for (var i = 0; i < 3; i++)
                {
                    // A small thought cloud: three dots rising.
                    var shown = Math.Clamp(e * 3 - i, 0, 1);
                    ink.Dot(6 + i * 12, 38 - i * 14, 3 + i * 2, Theme.Alpha(color, shown));
                }
            }
            if (yes != null && no != null)
            {
                var swing = Math.Sin(Math.PI * 2 * t.Span(2, 3));
                Sc.Fill(yes, swing > 0);
                Sc.Fill(no, swing < 0);
                Sc.Pop(yes, t.Eased(2));
                Sc.Pop(no, t.Eased(2));
            }
            else if (below != null) below.Opacity = t.Eased(0);
        });
    }
}
