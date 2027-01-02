using System.Text.Json;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Scenes of how something is said: the tone of it (feeling), where it comes from (evidence), who stands higher (register).</summary>
internal static class ToneScenes
{
    private static bool Flag(SceneInput input, string name) =>
        input.Scene?.Params.TryGetValue(name, out var v) == true && v.ValueKind == JsonValueKind.True;

    /// <summary>A cubic curve from [a] to [b] as points.</summary>
    private static List<Point> Cubic(Point a, Point c1, Point c2, Point b, int steps = 20)
    {
        var list = new List<Point>();
        for (var i = 0; i <= steps; i++)
        {
            var t = (double)i / steps;
            var u = 1 - t;
            list.Add(new Point(
                u * u * u * a.X + 3 * u * u * t * c1.X + 3 * u * t * t * c2.X + t * t * t * b.X,
                u * u * u * a.Y + 3 * u * u * t * c1.Y + 3 * u * t * t * c2.Y + t * t * t * b.Y));
        }
        return list;
    }

    // ---- Feeling: the tone of what's said

    private enum BubbleStyle { Speech, Thought, Burst }

    private static Color FeelingColor(string tone) => tone switch
    {
        "agree" or "inform" or "check-memory" => Theme.Of(Tint.Words),
        "desire" or "wish" or "cant-help" => Theme.Of(Tint.Kanji),
        "regret" or "nostalgia" => Theme.Of(Tint.Dialogue),
        "strong-denial" or "blame" => Theme.Wrong,
        "relief" => Theme.Of(Tint.Sentences),
        "resolve" => Theme.Of(Tint.Skill),
        _ => Sc.Amber,
    };

    private static string FeelingCaption(SceneInput input) => (input.Param("tone") ?? "inform") switch
    {
        "agree" => "checking you agree",
        "check-memory" => "trying to remember",
        "exclaim" => "said with feeling",
        "surprise" => "to my surprise",
        "regret" => "wishing it hadn't been",
        "desire" => "wanting it",
        "wish" => "hoping for it",
        "strong-denial" => "certainly not",
        "cant-help" => "can't help it",
        "resolve" => "I won't, I've decided",
        "nostalgia" => "how it used to be",
        "blame" => "it's your fault",
        "relief" => "what a relief",
        "hard-to" => "hard to do",
        _ => "telling you something new",
    };

    /// <summary>
    /// What is said, in a speech bubble whose shape and colour carry the tone, with a sign beside it: ね
    /// reaches out to the listener, who nods; よ is an arrow to them; っけ fading dots; ことか and なんて a burst;
    /// たい and ほしい a thought bubble with a heart; てたまらない a gauge filling over; まい a firm wall; ものだ a
    /// clock turning back; ほっとした a sigh. たがる is someone else's wish.
    /// Beats: 0 the speaker and the bubble, 1 the grammar and the sign, 2 the landing, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Feeling = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = FeelingCaption,
        Build = FeelingStage,
    };

    /// <summary>A bubble behind what's said: with a tail to the speaker, as a thought, or as a burst.</summary>
    private sealed class BubbleView
    {
        private readonly Canvas _back = new() { IsHitTestVisible = false };
        private readonly BubbleStyle _style;
        private readonly Color _color;

        public Grid Root { get; } = new();

        public BubbleView(FrameworkElement content, BubbleStyle style, Color color)
        {
            _style = style;
            _color = color;
            content.Margin = new Thickness(16, 9, 16, 9);
            Root.Children.Add(_back);
            Root.Children.Add(content);
            Root.Margin = new Thickness(12, 0, 0, 12);
            Root.SizeChanged += (_, e) => Draw(e.NewSize);
        }

        private void Draw(Size size)
        {
            _back.Children.Clear();
            var fill = Kit.B(Theme.Alpha(_color, 0.1));
            var line = Kit.B(_color);
            const double stroke = 2.5;
            if (_style == BubbleStyle.Burst)
            {
                var points = new PointCollection();
                for (var k = 0; k < 36; k++)
                {
                    var a = 2 * Math.PI * k / 36;
                    var outward = k % 2 == 0 ? 8 : 0;
                    points.Add(new Point(size.Width / 2 + (size.Width * 0.56 + outward) * Math.Cos(a), size.Height / 2 + (size.Height * 0.62 + outward) * Math.Sin(a)));
                }
                _back.Children.Add(new Polygon { Points = points, Fill = fill, Stroke = line, StrokeThickness = stroke, StrokeLineJoin = PenLineJoin.Round });
                return;
            }
            var box = new Rectangle
            {
                Width = size.Width,
                Height = size.Height,
                RadiusX = size.Height / 2,
                RadiusY = size.Height / 2,
                Fill = fill,
                Stroke = line,
                StrokeThickness = stroke,
            };
            if (_style == BubbleStyle.Thought) box.StrokeDashArray = new DoubleCollection { 3.5, 2.4 };
            _back.Children.Add(box);
            if (_style == BubbleStyle.Thought)
            {
                // A thought: small rounds trailing down to the speaker.
                Dot(-2, size.Height + 2, 4);
                Dot(-9, size.Height + 9, 2.5);
            }
            else
            {
                _back.Children.Add(new Polygon
                {
                    Points = new PointCollection { new Point(12, size.Height - 1), new Point(-8, size.Height + 10), new Point(24, size.Height - 1) },
                    Fill = line,
                });
            }
        }

        private void Dot(double cx, double cy, double r)
        {
            var dot = new Ellipse { Width = r * 2, Height = r * 2, Fill = Kit.B(_color) };
            Canvas.SetLeft(dot, cx - r);
            Canvas.SetTop(dot, cy - r);
            _back.Children.Add(dot);
        }
    }

    private static void FeelingStage(Stage s, SceneInput input)
    {
        var tone = input.Param("tone") ?? "inform";
        var others = Flag(input, "others") || input.GrammarLabel.Contains("がる", StringComparison.Ordinal);
        var color = FeelingColor(tone);
        var speaker = others ? Theme.Of(Tint.Words) : Sc.Amber;
        var listener = Theme.Of(Tint.Words);
        var ink = Theme.Muted;
        var style = tone switch
        {
            "exclaim" or "surprise" => BubbleStyle.Burst,
            "desire" or "wish" or "nostalgia" or "check-memory" => BubbleStyle.Thought,
            _ => BubbleStyle.Speech,
        };
        var said = input.SideA();

        var me = new Ink(36, 52);
        me.Person(18, 52, 52, speaker);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 6), true, 15);
        var content = Sc.Row(4, VerticalAlignment.Center,
            said != null ? Kit.J(SceneInput.Short(said.Ja, 6), 15, 700, Theme.Ink, wrap: false) : null,
            tile);
        var bubble = new BubbleView(content, style, color);
        bubble.Root.Margin = new Thickness(12, 0, 0, 36);
        var sign = new Ink(56, 52);

        var row = Sc.Row(10, VerticalAlignment.Bottom,
            Sc.Side(s, others ? "them" : "me", () => s.T.Eased(0), me.Canvas),
            bubble.Root,
            Sc.Side(s, tone is "agree" or "inform" or "blame" ? "you" : null, () => s.T.Eased(1), sign.Canvas));
        s.Center(row);

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(me.Canvas, t.Eased(0));
            Sc.Pop(bubble.Root, t.Eased(0));
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            sign.Clear();
            FeelingSign(sign, tone, t, color, listener, ink);
        });
    }

    private static void FeelingSign(Ink g, string tone, SceneTime time, Color color, Color listener, Color ink)
    {
        var t = time.Eased(1);
        var land = time.Beat(2);
        const double stroke = 3;
        var w = g.W;
        var h = g.H;
        switch (tone)
        {
            case "agree" or "inform" or "blame":
            {
                // The listener, and what's said reaching them; with ね they nod.
                var nod = tone == "agree" ? Math.Abs(Math.Sin(Math.PI * 2 * land)) * 3 : 0;
                g.Person(w * 0.76, h + nod, h * 0.85, Theme.Alpha(listener, time.Eased(0)));
                var y = h * 0.4;
                var end = new Point(w * 0.46, y);
                var way = tone == "agree"
                    ? Sc.Quad(new Point(0, y), new Point(w * 0.23, y - 14), end)
                    : new List<Point> { new(0, y), end };
                var arrow = tone == "blame" ? Theme.Wrong : color;
                g.Poly(Sc.PartOf(way, t), arrow, stroke);
                if (t >= 1) g.ArrowHead(end, tone == "agree" ? 0.55 : 0, arrow, stroke);
                break;
            }
            case "strong-denial" or "resolve" or "hard-to":
            {
                // A firm wall.
                var wall = tone switch { "strong-denial" => Theme.Wrong, "hard-to" => ink, _ => color };
                var top = h - h * 0.9 * t;
                g.Box(w * 0.3, top, 10, h - top, 3, wall);
                break;
            }
            case "cant-help":
            {
                // A gauge filling past its top.
                var left = w * 0.3;
                const double bar = 16;
                Draw.Outline(g, left, 4, bar, h - 4, 5, ink, 2);
                var level = time.Span(1, 2);
                var top = h - (h - 4) * level;
                g.Box(left, top, bar, h - top, 5, color);
                if (time.Now >= 2)
                    for (var i = 0; i < 3; i++)
                    {
                        var drop = time.Span(2, 2.8);
                        var x = left + bar / 2 + (i - 1) * 9 * drop;
                        g.Dot(x, 4 - drop * 10 + Math.Abs(i - 1) * 4, 3, Theme.Alpha(color, 1 - drop));
                    }
                break;
            }
            case "desire" or "wish":
                if (t > 0) Draw.Heart(g, w * 0.4, h * 0.45, 12 * t * Sc.Pulse(land), color);
                break;
            case "exclaim" or "surprise":
            {
                // Lines bursting out.
                var cx = w * 0.2;
                var cy = h * 0.45;
                foreach (var a in new[] { -0.7, 0, 0.7 })
                    if (t > 0)
                        g.Line(cx + 6 * Math.Cos(a), cy + 6 * Math.Sin(a), cx + (6 + 22 * t) * Math.Cos(a), cy + (6 + 22 * t) * Math.Sin(a), color, stroke);
                break;
            }
            case "regret":
            {
                // Sinking down.
                var way = Sc.Quad(new Point(4, h * 0.15), new Point(w * 0.45, h * 0.15), new Point(w * 0.45, h * 0.85));
                g.Poly(Sc.PartOf(way, t), color, stroke);
                if (t >= 1) g.ArrowHead(new Point(w * 0.45, h * 0.85), Math.PI / 2, color, stroke);
                break;
            }
            case "nostalgia":
            {
                // A clock whose hand turns back.
                var cx = w * 0.4;
                var cy = h * 0.5;
                const double r = 15;
                Draw.Circle(g, cx, cy, r, Theme.Alpha(color, time.Eased(0)), stroke);
                g.Line(cx, cy, cx, cy - r * 0.55, color, stroke);
                var a = -Math.PI / 2 - 2 * Math.PI * t;
                g.Line(cx, cy, cx + r * 0.75 * Math.Cos(a), cy + r * 0.75 * Math.Sin(a), color, stroke * 0.8);
                break;
            }
            case "relief":
            {
                // A long sigh out.
                var way = Cubic(new Point(2, h * 0.3), new Point(w * 0.3, h * 0.05), new Point(w * 0.4, h * 0.75), new Point(w * 0.85, h * 0.55));
                g.Poly(Sc.PartOf(way, t), color, stroke);
                break;
            }
            case "check-memory":
                // Dots fading away: something half remembered.
                for (var i = 0; i < 3; i++)
                {
                    var shown = Math.Clamp(t * 3 - i, 0, 1) * (1 - 0.3 * i);
                    g.Dot(8 + 16 * i, h * 0.45, 5 - i, Theme.Alpha(color, shown));
                }
                break;
            default:
            {
                var y = h * 0.4;
                g.Poly(Sc.PartOf([new Point(0, y), new Point(w * 0.6, y)], t), color, stroke);
                if (t >= 1) g.ArrowHead(new Point(w * 0.6, y), 0, color, stroke);
                break;
            }
        }
    }

    // ---- Evidence: where I got it from

    private static string EvidenceSense(string source) => source switch
    {
        "heard" => "I heard",
        "according-to" => "they say",
        "inferred" => "I gather",
        "typical" => "typical",
        "like" => "just like",
        "apparent" => "it seems",
        _ => "I see",
    };

    private static string EvidenceCaption(SceneInput input) => (input.Param("source") ?? "looks") switch
    {
        "heard" => "I heard it from someone",
        "according-to" => "so the source says",
        "inferred" => "judging from what I see",
        "typical" => "just like one should be",
        "like" => "just like that",
        "apparent" => "it seems that way",
        _ => "it looks that way",
    };

    /// <summary>
    /// Where what's said comes from: a dotted line runs from the thing to an eye (looks so: そうだ, みたい), to
    /// an ear with sound waves (heard: そうだ, らしい, によると), to a thinking head (worked out: ようだ), to a star
    /// (typical: らしい), or to ≈ (just like: ような).
    /// Beats: 0 the sense and the thing, 1 the line with the grammar, 2 the landing, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Evidence = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = EvidenceCaption,
        Build = EvidenceStage,
    };

    private static void EvidenceStage(Stage s, SceneInput input)
    {
        var source = input.Param("source") ?? "looks";
        var amber = Sc.Amber;
        var blue = Theme.Of(Tint.Words);
        var icon = new Ink(48, 48);
        var card = new ClauseCardView(input.SideA(), amber);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var arrow = Arrows.Make(s, () => s.T.Eased(1), amber, 56, reversed: true, dashed: true, label: tile);
        arrow.Margin = new Thickness(0, 0, 0, 30);
        var row = Sc.Row(6, VerticalAlignment.Bottom,
            Sc.Side(s, EvidenceSense(source), () => s.T.Eased(0), icon.Canvas),
            arrow,
            Sc.Side(s, null, () => 0, card.Root));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(icon.Canvas, t.Eased(0), Sc.Pulse(t.Beat(2)));
            Sc.Pop(card.Root, t.Eased(0));
            icon.Clear();
            SenseIcon(icon, source, t.Eased(1), blue);
        });
    }

    /// <summary>The sense the news comes in by.</summary>
    private static void SenseIcon(Ink g, string source, double t, Color color)
    {
        var w = g.W;
        var h = g.H;
        var cx = w / 2;
        var cy = h / 2;
        const double stroke = 3;
        switch (source)
        {
            case "heard" or "according-to":
                // A head, and sound waves coming in from the right.
                g.Dot(w * 0.3, cy, w * 0.2, color);
                for (var i = 0; i < 3; i++)
                {
                    var shown = Math.Clamp(t * 3 - (2 - i), 0, 1);
                    var r = w * (0.3 + 0.13 * i);
                    g.Arc(w * 0.3, cy, r, -40, 80, Theme.Alpha(color, shown), stroke);
                }
                break;
            case "inferred":
                // A head thinking: dots rising.
                g.Dot(w * 0.32, h * 0.62, w * 0.22, color);
                for (var i = 0; i < 3; i++)
                {
                    var shown = Math.Clamp(t * 3 - i, 0, 1);
                    g.Dot(w * (0.55 + 0.13 * i), h * (0.42 - 0.14 * i), 2.5 + i, Theme.Alpha(color, shown));
                }
                break;
            case "typical":
            {
                // A star: just what one of these is like.
                var points = new List<Point>();
                for (var k = 0; k < 10; k++)
                {
                    var a = Math.PI / 5 * k - Math.PI / 2;
                    var r = k % 2 == 0 ? w * 0.45 : w * 0.2;
                    points.Add(new Point(cx + r * Math.Cos(a), cy + r * Math.Sin(a)));
                }
                g.Fill(points, color);
                break;
            }
            case "like":
                // ≈: alike.
                foreach (var row in new[] { -0.14, 0.14 })
                {
                    var y = cy + h * row;
                    var wave = Sc.Quad(new Point(w * 0.12, y), new Point(w * 0.31, y - 10), new Point(w * 0.5, y));
                    wave.AddRange(Sc.Quad(new Point(w * 0.5, y), new Point(w * 0.69, y + 10), new Point(w * 0.88, y)));
                    g.Poly(wave, color, stroke * 1.3);
                }
                break;
            default:
            {
                // An eye, looking toward the thing.
                var ew = w * 0.45;
                var eh = h * 0.24;
                var outline = Sc.Quad(new Point(cx - ew, cy), new Point(cx, cy - eh * 2), new Point(cx + ew, cy));
                outline.AddRange(Sc.Quad(new Point(cx + ew, cy), new Point(cx, cy + eh * 2), new Point(cx - ew, cy)));
                g.Poly(outline, color, stroke);
                g.Dot(cx + ew * 0.35 * t, cy, eh * 0.85, color);
                if (source == "apparent")
                    for (var i = 0; i < 2; i++)
                        g.Dot(cx + ew * (0.6 + 0.35 * i), cy - eh * (1.9 + 0.9 * i), 2 + i, Theme.Alpha(color, t));
                break;
            }
        }
    }

    // ---- Register: who stands higher

    private static string RegisterCaption(SceneInput input) => (input.Param("kind") ?? "polite") switch
    {
        "honorific" => "raising the other person",
        "humble" => "lowering myself",
        "plain" => "plain, as in a dictionary",
        "casual" => "casual, among friends",
        "formal-written" => "formal, in writing",
        "classical" => "old written style",
        _ => "polite, to anyone",
    };

    /// <summary>
    /// The speaker and the other person on steps: honorific words lift the other up, humble words step me
    /// down, polite ones stand me a little below, plain and casual leave us level. Formal writing has a page
    /// in place of the speaker.
    /// Beats: 0 the two, level, 1 the grammar moves a step, 2 the landing, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Register = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 140,
        Caption = RegisterCaption,
        Build = RegisterStage,
    };

    private static void RegisterStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "polite";
        var amber = Sc.Amber;
        var blue = Theme.Of(Tint.Words);
        var step = Theme.Line;
        var ink = Theme.Muted;
        // How high each one stands, in steps: both start on the middle one.
        const double level = 0.5;
        var (meTo, youTo) = kind switch
        {
            "honorific" => (level, 1.0),
            "humble" => (0.0, level),
            "polite" => (0.25, level),
            _ => (level, level),
        };
        var writing = kind is "formal-written" or "classical";
        var tileAt = kind switch { "honorific" => 0.7, "humble" or "polite" => 0.3, _ => 0.5 };
        // Who is lifted: the one the sentence speaks of (社長, 田中先生), else simply "you".
        string? other = null;
        if (kind == "honorific")
        {
            var first = input.NounBefore('は');
            var second = input.NounBefore('が');
            other = first != null && first != "私" ? first : second != null && second != "私" ? second : null;
        }

        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var steps = new Ink(null, 70);
        var names = new Grid();
        names.Children.Add(AtPanel.Of(Sc.Caption(writing ? "in writing" : "me"), 0.3));
        names.Children.Add(AtPanel.Of(other != null ? Sc.Label(new SceneWord(other, null), true) : Sc.Caption(writing ? "the reader" : "you"), 0.7));
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, tileAt), steps.Canvas, names));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            steps.Canvas.Opacity = t.Eased(0);
            names.Opacity = t.Eased(0);
            steps.Clear();
            var w = steps.W;
            if (w <= 1) return;
            var move = t.Eased(1);
            var me = level + (meTo - level) * move;
            var you = level + (youTo - level) * move;
            const double ground = 70;
            const double rise = 28;
            const double tall = 34;
            const double half = 26;
            var at = new[] { (0.3, me), (0.7, you) };
            for (var i = 0; i < 2; i++)
            {
                var (fraction, height) = at[i];
                var x = w * fraction;
                var top = ground - rise * height;
                if (ground - top > 1) steps.Box(x - half, top, half * 2, ground - top, 6, step);
                if (i == 0 && writing)
                {
                    // A page of formal writing, in place of a speaker.
                    var px = x - 12;
                    var py = top - 32;
                    Draw.Outline(steps, px, py, 24, 30, 3, ink, 2);
                    for (var line = 0; line < 3; line++)
                    {
                        var y = py + 9 + 7 * line;
                        steps.Line(px + 5, y, px + 19, y, ink, 2);
                    }
                }
                else steps.Person(x, top, tall, i == 0 ? amber : blue);
            }
        });
    }
}
