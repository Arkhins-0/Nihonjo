using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Small drawing helpers the later scenes share: outlines and dashed marks the plain Ink surface does not have.</summary>
internal static class Draw
{
    /// <summary>A rounded rectangle drawn as a line (solid or dashed).</summary>
    public static void Outline(Ink ink, double x, double y, double width, double height, double radius, Color color, double line, bool dashed = false)
    {
        if (width <= 0 || height <= 0) return;
        var box = new Rectangle
        {
            Width = width,
            Height = height,
            RadiusX = radius,
            RadiusY = radius,
            Stroke = Kit.B(color),
            StrokeThickness = line,
        };
        if (dashed) box.StrokeDashArray = new DoubleCollection { 3, 2.5 };
        Canvas.SetLeft(box, x);
        Canvas.SetTop(box, y);
        ink.Canvas.Children.Add(box);
    }

    /// <summary>A circle drawn as a line, dashed when only thought of.</summary>
    public static void Circle(Ink ink, double cx, double cy, double r, Color color, double line, bool dashed = false)
    {
        if (r <= 0) return;
        var ring = new Ellipse { Width = r * 2, Height = r * 2, Stroke = Kit.B(color), StrokeThickness = line };
        if (dashed) ring.StrokeDashArray = new DoubleCollection { 3, 2.5 };
        Canvas.SetLeft(ring, cx - r);
        Canvas.SetTop(ring, cy - r);
        ink.Canvas.Children.Add(ring);
    }

    /// <summary>A dashed straight line.</summary>
    public static void Dashes(Ink ink, double x1, double y1, double x2, double y2, Color color, double line)
    {
        var length = Math.Sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1));
        if (length < 1) return;
        var dx = (x2 - x1) / length;
        var dy = (y2 - y1) / length;
        for (double d = 0; d < length; d += 11)
        {
            var end = Math.Min(d + 6, length);
            ink.Line(x1 + dx * d, y1 + dy * d, x1 + dx * end, y1 + dy * end, color, line);
        }
    }

    /// <summary>A column as wide as the stage (up to 560), its first child an AtPanel so it takes the full width.</summary>
    public static StackPanel Wide(double spacing, params FrameworkElement[] children)
    {
        var column = Kit.Column(spacing, children);
        column.MaxWidth = 560;
        column.HorizontalAlignment = HorizontalAlignment.Center;
        column.VerticalAlignment = VerticalAlignment.Center;
        return column;
    }

    /// <summary>A heart, as a filled shape at [cx, cy] about [r] across.</summary>
    public static void Heart(Ink ink, double cx, double cy, double r, Color color)
    {
        var points = new List<Point>();
        for (var i = 0; i <= 28; i++)
        {
            var a = Math.PI * 2 * i / 28;
            var x = 16 * Math.Pow(Math.Sin(a), 3);
            var y = -(13 * Math.Cos(a) - 5 * Math.Cos(2 * a) - 2 * Math.Cos(3 * a) - Math.Cos(4 * a));
            points.Add(new Point(cx + x * r / 17, cy + y * r / 17));
        }
        ink.Fill(points, color);
    }
}

/// <summary>Scenes of how much and which: a gauge (meter), blocks piling up (stack), a set with one picked (pick).</summary>
internal static class ExtentScenes
{
    // ---- Meter: how far, how much

    private const double GaugeLeft = 0.06;
    private const double GaugeSpan = 0.8;

    private sealed record MeterPlan(double Stop, double? Mark, bool More = false);

    private static MeterPlan PlanOf(string mode) => mode switch
    {
        "too-much" => new(1.14, 1),
        "extreme" => new(0.97, 0.45),
        "at-least" => new(0.35, 0.35, true),
        "barely" => new(0.9, 0.9),
        "slight" => new(0.2, null),
        "falls-short" => new(0.55, 0.85),
        _ => new(0.6, 0.6),
    };

    private static string MeterCaption(SceneInput input) => (input.Param("mode") ?? "extent") switch
    {
        "more-more" => "the more this, the more that",
        "opposite" => "as one goes up, the other goes down",
        "too-much" => "too much, past the limit",
        "at-least" => "at least this much",
        "extreme" => "that much, far more than usual",
        "barely" => "only just made it",
        "slight" => "a little, a touch of it",
        "falls-short" => "not enough, it falls short",
        _ => "to about this point",
    };

    /// <summary>
    /// A gauge fills to show how far: ほど and くらい stop at a mark, すぎる spills over the end, も runs far
    /// past the usual mark, せめて stops at a minimum with more still open, ぎみ fills only a little,
    /// かろうじて just reaches the line. ば〜ほど shows two gauges rising together, につれて one rising as the other falls.
    /// Beats: 0 the empty gauge, 1 to 2 it fills (lands at 2), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Meter = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = MeterCaption,
        Build = MeterStage,
    };

    private static void MeterStage(Stage s, SceneInput input)
    {
        var mode = input.Param("mode") ?? "extent";
        if (mode is "more-more" or "opposite")
        {
            TwoGauges(s, input, mode == "opposite");
            return;
        }
        var plan = PlanOf(mode);
        var amber = Sc.Amber;
        var track = Theme.Line;
        var ink = Theme.Muted;
        var stopAt = GaugeLeft + GaugeSpan * Math.Min(plan.Stop, 1.08);

        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var gauge = new Ink(null, 36);
        var word = input.SideA() is { } a ? Sc.Label(a, true) : null;
        var words = new Grid();
        if (word != null) words.Children.Add(AtPanel.Of(word, stopAt));
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, stopAt), gauge.Canvas, words));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            if (word != null) word.Opacity = t.Eased(2);
            gauge.Clear();
            var w = gauge.W;
            if (w <= 1) return;
            var left = w * GaugeLeft;
            var span = w * GaugeSpan;
            const double h = 18;
            var y = 18.0;
            var shown = t.Eased(0);
            Draw.Outline(gauge, left, y - h / 2, span, h, h / 2, Theme.Alpha(track, shown), 2);
            // The mark the grammar measures against: dashed across the gauge.
            if (plan.Mark is { } mark)
                Draw.Dashes(gauge, left + span * mark, y - h + 4, left + span * mark, y + h - 4, Theme.Alpha(ink, shown), 2);
            var reach = plan.Stop * SceneTime.Ease(t.Span(1, 2));
            if (plan.More && t.Now >= 2)
                // At least this much, and more is fine: the rest of the way dashed.
                Draw.Outline(gauge, left, y - h / 2, span * Math.Min(plan.Stop + 0.35, 1), h, h / 2, Theme.Alpha(amber, 0.6 * t.Eased(2)), 2, true);
            var inside = Math.Min(reach, 1);
            if (inside > 0) gauge.Box(left, y - h / 2, span * inside, h, h / 2, amber);
            if (reach > 1)
            {
                // Too much: it spills past the end, and drips.
                gauge.Box(left + span - h / 2, y - h / 2, span * (reach - 1) + h / 2, h, h / 2, Theme.Wrong);
                var drip = t.Span(2, 3);
                if (drip > 0)
                    for (var i = 0; i < 3; i++)
                    {
                        var x = left + span + span * (reach - 1) * (0.3 + 0.3 * i);
                        gauge.Dot(x, Math.Min(34, y + h / 2 + drip * (5 + 3 * i)), 3, Theme.Alpha(Theme.Wrong, 1 - drip));
                    }
            }
        });
    }

    private static Color Second(bool falling) => falling ? Theme.Of(Tint.Words) : Sc.Amber;

    private static SceneWord? AfterLastMarked(SceneInput input)
    {
        var last = input.Pieces.FindLastIndex(p => p.Marked);
        if (last < 0) return null;
        return input.ClauseAfter(last) is { } text ? new SceneWord(text, null) : null;
    }

    private static void TwoGauges(Stage s, SceneInput input, bool falling)
    {
        var amber = Sc.Amber;
        var second = Second(falling);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var one = GaugeRow(input.SideA(), amber, out var inkOne, out var rowOne);
        var two = GaugeRow(input.Label("b") ?? AfterLastMarked(input), second, out var inkTwo, out var rowTwo);
        s.Root.Children.Add(Draw.Wide(6, AtPanel.Of(tile, 0.62), rowOne, rowTwo));
        s.On(() =>
        {
            var t = s.T;
            var rise = SceneTime.Ease(t.Span(1, 2));
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            rowOne.Opacity = t.Eased(0);
            rowTwo.Opacity = t.Eased(0);
            Fill(inkOne, 0.15 + 0.8 * rise, amber);
            Fill(inkTwo, falling ? 0.95 - 0.75 * rise : 0.15 + 0.8 * rise, second);
        });
    }

    private static void Fill(Ink ink, double level, Color color)
    {
        ink.Clear();
        var w = ink.W;
        if (w <= 1) return;
        Draw.Outline(ink, 1, 1, w - 2, ink.H - 2, ink.H / 2, Theme.Line, 2);
        ink.Box(0, 0, w * Math.Clamp(level, 0, 1), ink.H, ink.H / 2, color);
    }

    /// <summary>A word and its gauge in one row.</summary>
    private static Grid GaugeRow(SceneWord? word, Color color, out Ink ink, out Grid row)
    {
        ink = new Ink(null, 16);
        ink.Canvas.VerticalAlignment = VerticalAlignment.Center;
        row = new Grid { ColumnSpacing = 10 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(96) });
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        if (word != null)
        {
            var label = Sc.Label(word);
            label.HorizontalAlignment = HorizontalAlignment.Right;
            label.VerticalAlignment = VerticalAlignment.Center;
            row.Children.Add(label);
        }
        Grid.SetColumn(ink.Canvas, 1);
        row.Children.Add(ink.Canvas);
        return row;
    }

    // ---- Stack: and on top of that

    private static string StackCaption(SceneInput input) => (input.Param("kind") ?? "on-top") switch
    {
        "not-only" => "not only this, that too",
        "even-more" => "and, worse still, even that",
        _ => "this, and on top of it, that",
    };

    /// <summary>
    /// Adding one thing to another: the first block sits on the ground, the grammar comes beside it and
    /// the second block drops on top (だけでなく, 上に, し). For ばかりか the top block is the big, surprising one.
    /// Beats: 0 the first block, 1 the grammar, 2 the second drops on (the landing), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Stack = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 140,
        Caption = StackCaption,
        Build = StackStage,
    };

    private static void StackStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "on-top";
        var surprise = kind == "even-more";
        var top = surprise ? Theme.Of(Tint.Kanji) : Sc.Amber;
        var upper = new ClauseCardView(input.SideB(), top, fontSize: surprise ? 18 : 15);
        var lower = new ClauseCardView(input.SideA(), Theme.Faint);
        var ground = new Ink(130, 4);
        ground.Line(2, 2, 128, 2, Theme.Line, 3);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var stack = Sc.Col(4, upper.Root, lower.Root, ground.Canvas);
        var row = Sc.Row(12, VerticalAlignment.Bottom,
            stack,
            Sc.Side(s, surprise ? "and even" : "and also", () => s.T.Eased(1), tile));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            var land = t.Eased(2);
            Sc.Put(upper.Root, land, Sc.Pulse(t.Beat(2)), 0, (1 - land) * -40);
            Sc.Pop(lower.Root, t.Eased(0));
            Sc.Pop(tile, t.Eased(1));
        });
    }

    // ---- Pick: one of a set

    private static readonly double[] Slots = [0.14, 0.32, 0.5, 0.68, 0.86];

    private sealed record Look(double Lit, double Alpha = 1, double Struck = 0, bool Dashed = false);

    private static Look LookOf(string kind, int i, SceneTime t, bool strikeOthers)
    {
        var pick = t.Eased(1);
        var land = t.Eased(2);
        // Lighting up one after another across the set, from beat 1 to 2.
        var wave = t.Span(1 + i * 0.2, 1.2 + i * 0.2);
        var faded = new Look(0, 1 - 0.55 * land);
        switch (kind)
        {
            case "nothing-but" or "every" or "complete-list" or "per":
                return new Look(wave);
            case "even":
                return i == 4 ? new Look(pick) : new Look(0.45 * land);
            case "at-least":
                return i == 0 ? new Look(pick) : new Look(0, 1 - 0.4 * land, Dashed: true);
            case "any":
                // The choice runs along the set and settles on none in particular: any one will do.
                var runner = (int)(t.Span(1, 2) * 4.99);
                return new Look(t.Now is >= 1 and <= 2 && i == runner ? 1 : 0.4 * land);
            case "some":
                return i == 2 ? new Look(pick, Dashed: true) : faded;
            case "none":
                return new Look(0, 1 - 0.6 * land, Dashed: land > 0.5);
            case "sample-list":
                return i switch { 0 => new Look(pick), 2 => new Look(land), _ => faded };
            case "things-like":
                return i == 1 ? new Look(pick, Dashed: true) : faded;
            case "alternatives":
                return i switch { 1 => new Look(pick * (1 - 0.5 * land)), 3 => new Look(land), _ => faded };
            case "not-every":
                return i == 3 ? new Look(wave * (1 - land), Dashed: land > 0.5) : new Look(wave);
            case "except":
                return i == 3 ? new Look(0, 1 - 0.4 * land, land) : new Look(wave);
            default:
                return i == 2 ? new Look(pick) : new Look(0, 1 - 0.65 * land, strikeOthers ? land : 0);
        }
    }

    private static double TileAt(string kind) => kind switch
    {
        "even" => Slots[4],
        "at-least" => Slots[0],
        "things-like" or "sample-list" => Slots[1],
        "except" => Slots[3],
        _ => 0.5,
    };

    /// <summary>Which of the example's words go under which thing: コーヒー under the one picked by だけ.</summary>
    private static List<(SceneWord Word, double Slot)> Labels(string kind, SceneWord? before, SceneWord? after)
    {
        var list = new List<(SceneWord, double)>();
        void Add(SceneWord? word, double slot)
        {
            if (word != null) list.Add((word, slot));
        }
        switch (kind)
        {
            case "only" or "nothing-but" or "per" or "some": Add(before, 0.5); break;
            case "even": Add(before, Slots[4]); break;
            case "at-least": Add(before, Slots[0]); break;
            case "things-like": Add(before, Slots[1]); break;
            case "except": Add(before, Slots[3]); break;
            case "sample-list": Add(before, Slots[0]); Add(after, Slots[2]); break;
            case "alternatives": Add(before, Slots[1]); Add(after, Slots[3]); break;
        }
        return list;
    }

    private static string PickCaption(SceneInput input) => (input.Param("kind") ?? "only") switch
    {
        "only" => input.GrammarLabel.StartsWith("しか", StringComparison.Ordinal) ? "only this, and no more" : "just this one",
        "nothing-but" => "nothing but this",
        "even" => "even this one",
        "at-least" => "at least this much",
        "any" => "any one will do",
        "some" => "some one, not sure which",
        "none" => "not a single one",
        "every" => "every one of them",
        "sample-list" => "a few, among others",
        "complete-list" => "all of these",
        "alternatives" => "this or that",
        "things-like" => "something like this",
        "not-every" => "not always all of them",
        "except" => "all but this one",
        "per" => "for each one",
        _ => "picking from the set",
    };

    /// <summary>
    /// A set of five things and what the grammar does with them: picks one and fades the rest (だけ; しか
    /// crosses them out), picks the edge one to stand for all (さえ, でも), lights them all (誰でも, どの〜も),
    /// empties them (誰も), picks two as samples among more (や, たり), swaps between two (か), leaves one out
    /// (を除いて), gives each one its share (につき).
    /// Beats: 0 the set, 1 the pick, 2 the rest answer to it (the landing), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Pick = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = PickCaption,
        Build = PickStage,
    };

    private static void PickStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "only";
        var label = input.GrammarLabel;
        var strikeOthers = input.Variant == "shika" || label.StartsWith("しか", StringComparison.Ordinal);
        var at = input.MarkedIndex;
        var before = input.Label("a") ?? (at >= 0 && input.WordBefore(at) is { } b ? new SceneWord(b, null) : null);
        var after = input.Label("b") ?? (at >= 0 && input.WordAfter(input.MarkedEnd) is { } c ? new SceneWord(c, null) : null);
        var amber = Sc.Amber;
        var ring = Theme.Muted;

        var tile = Sc.Tile(SceneInput.Short(label, 8), true, 15);
        var set = new Ink(null, 46);
        var names = new Grid();
        var named = new List<FrameworkElement>();
        foreach (var (word, slot) in Labels(kind, before, after))
        {
            var one = Sc.Label(new SceneWord(SceneInput.Short(word.Ja, 6), word.En), true);
            names.Children.Add(AtPanel.Of(one, slot));
            named.Add(one);
        }
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, TileAt(kind)), set.Canvas, names));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            names.Opacity = t.Eased(1);
            set.Clear();
            var w = set.W;
            if (w <= 1) return;
            const double r = 14;
            const double stroke = 2.5;
            var y = 46 - r - 4;
            var land = t.Eased(2);
            // A bracket round the whole set: all of them.
            if (kind is "every" or "complete-list" or "even" && land > 0)
            {
                const double pad = 6;
                Draw.Outline(set, w * Slots[0] - r - pad, y - r - pad, w * (Slots[4] - Slots[0]) + 2 * (r + pad), 2 * (r + pad), r + pad,
                    Theme.Alpha(amber, land), 2);
            }
            for (var i = 0; i < Slots.Length; i++)
            {
                var cx = w * Slots[i];
                var shown = t.Span(i * 0.15, 0.4 + i * 0.15);
                var look = LookOf(kind, i, t, strikeOthers);
                var alpha = shown * look.Alpha;
                Draw.Circle(set, cx, y, r, Theme.Alpha(ring, alpha), stroke, look.Dashed);
                if (look.Lit > 0)
                    set.Dot(cx, y, r * (0.45 + 0.55 * look.Lit) * (look.Lit >= 1 ? Sc.Pulse(t.Beat(2)) : 1), Theme.Alpha(amber, alpha));
                if (look.Struck > 0)
                    set.Line(cx - r, y + r, cx - r + 2 * r * look.Struck, y + r - 2 * r * look.Struck, Theme.Wrong, 3);
                // につき: one share for each.
                if (kind == "per" && land > 0) set.Dot(cx, y - r - 7 * land, 4, Theme.Alpha(amber, land));
            }
        });
    }
}
