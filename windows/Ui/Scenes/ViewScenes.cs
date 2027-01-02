using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Scenes of a point of view: a noun seen in the light of something (lens), who does what to whom (voice).</summary>
internal static class ViewScenes
{
    // ---- Lens: seen in the light of something

    private enum LensShape { Lens, Aim, View, Fork, Source }

    private static string LensCaption(SceneInput input) => (input.Param("kind") ?? "about") switch
    {
        "regarding" => "on this matter",
        "connected-with" => "linked to this",
        "as-role" => "in the role of this",
        "centred-on" => "with this at the centre",
        "toward" => "aimed at this",
        "against" => "against this",
        "viewpoint" => "as seen by them",
        "depending-on" => "it depends on this",
        "by-agent" => "done by this one",
        "according" => "going by this",
        "based-on" => "built on this",
        "through" => "by way of this",
        "under" => "under this one's care",
        _ => "about this",
    };

    /// <summary>
    /// A noun of the example seen through the grammar: a lens frame draws round it (について, に関して, として); an
    /// arrow aims at it (に対して, red for against); from it a line of sight runs to what it sees (にとって); it
    /// forks two ways (によって, 次第); or it leads to what is built on it or done by it (に基づいて, によると,
    /// を通じて, のもとで).
    /// Beats: 0 the noun, 1 the lens or arrow with the grammar, 2 the landing, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Lens = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = LensCaption,
        Build = LensStage,
    };

    /// <summary>The outline of a stadium shape (a rounded box with full round ends) as points, from the top left going clockwise.</summary>
    private static List<Point> Stadium(double left, double top, double width, double height)
    {
        var r = height / 2;
        var points = new List<Point> { new(left + r, top), new(left + width - r, top) };
        for (var i = 1; i <= 12; i++)
        {
            var a = -Math.PI / 2 + Math.PI * i / 12;
            points.Add(new Point(left + width - r + r * Math.Cos(a), top + r + r * Math.Sin(a)));
        }
        points.Add(new Point(left + r, top + height));
        for (var i = 1; i <= 12; i++)
        {
            var a = Math.PI / 2 + Math.PI * i / 12;
            points.Add(new Point(left + r + r * Math.Cos(a), top + r + r * Math.Sin(a)));
        }
        return points;
    }

    private static void LensStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "about";
        var shape = kind switch
        {
            "toward" or "against" => LensShape.Aim,
            "viewpoint" => LensShape.View,
            "depending-on" => LensShape.Fork,
            "by-agent" or "according" or "based-on" or "through" or "under" => LensShape.Source,
            _ => LensShape.Lens,
        };
        var amber = Sc.Amber;
        var ink = Theme.Faint;
        var line = kind == "against" ? Theme.Wrong : amber;
        var nounAt = shape switch { LensShape.Lens => 0.5, LensShape.Aim => 0.66, _ => 0.22 };
        var tileAt = shape is LensShape.Lens or LensShape.Aim ? nounAt : 0.5;

        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var field = new Ink(null, 70);
        var noun = new ClauseCardView(input.SideA(), shape == LensShape.Lens ? amber : ink);
        var cards = new Grid { VerticalAlignment = VerticalAlignment.Center, IsHitTestVisible = false };
        cards.Children.Add(AtPanel.Of(noun.Root, nounAt));
        ClauseCardView? result = null;
        if (shape is LensShape.View or LensShape.Source)
        {
            result = new ClauseCardView(input.SideB(), amber);
            cards.Children.Add(AtPanel.Of(result.Root, 0.8));
        }
        var stage = new Grid { Height = 70 };
        stage.Children.Add(field.Canvas);
        stage.Children.Add(cards);
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, tileAt), stage));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            Sc.Pop(noun.Root, t.Eased(0));
            if (result != null) Sc.Pop(result.Root, t.Eased(2), Sc.Pulse(t.Beat(2)));
            field.Clear();
            var w = field.W;
            if (w <= 1) return;
            const double stroke = 3;
            var y = 35.0;
            var nx = w * nounAt;
            var e = t.Eased(1);
            switch (shape)
            {
                case LensShape.Lens:
                {
                    // A lens frame drawn round the noun, then its handle.
                    const double fw = 140;
                    const double fh = 58;
                    field.Poly(Sc.PartOf(CloseUp(Stadium(nx - fw / 2, y - fh / 2, fw, fh)), e), amber, stroke);
                    if (e >= 1)
                    {
                        var from = new Point(nx + fw * 0.36, y + fh * 0.44);
                        var k = t.Span(1.6, 2);
                        field.Line(from.X, from.Y, from.X + 12 * k, from.Y + 12 * k, amber, stroke * 1.6);
                    }
                    break;
                }
                case LensShape.Aim:
                {
                    var start = new Point(w * 0.04, y);
                    var end = new Point(nx - 64, y);
                    field.Poly(Sc.PartOf([start, end], e), line, stroke);
                    if (e >= 1) field.ArrowHead(end, 0, line, stroke);
                    break;
                }
                case LensShape.View:
                {
                    // A line of sight from the one whose view it is to what they see.
                    var start = new Point(w * 0.4, y);
                    var end = new Point(w * 0.6, y);
                    Draw.Circle(field, start.X, start.Y, 7, Theme.Alpha(amber, e), stroke);
                    field.Poly(Sc.PartOf([new Point(start.X + 9, y), end], e), amber, stroke, true);
                    break;
                }
                case LensShape.Fork:
                {
                    // One noun, two ways it can go.
                    var from = new Point(w * 0.42, y);
                    var ends = new[] { new Point(w * 0.78, y - 20), new Point(w * 0.78, y + 20) };
                    var swap = t.Span(2, 3) > 0.5;
                    for (var i = 0; i < ends.Length; i++)
                    {
                        var end = ends[i];
                        var chosen = (i == 0) != swap;
                        var color = chosen && t.Now >= 2 ? amber : ink;
                        field.Poly(Sc.PartOf([from, end], e), color, stroke);
                        if (e >= 1)
                        {
                            field.ArrowHead(end, Math.Atan2(end.Y - from.Y, end.X - from.X), color, stroke);
                            field.Dot(end.X + 12, end.Y, 6, color);
                        }
                    }
                    break;
                }
                default:
                {
                    var start = new Point(w * 0.42, y);
                    var end = new Point(w * 0.58, y);
                    field.Poly(Sc.PartOf([start, end], e), amber, stroke);
                    if (e >= 1) field.ArrowHead(end, 0, amber, stroke);
                    break;
                }
            }
        });
    }

    private static List<Point> CloseUp(List<Point> points)
    {
        points.Add(points[0]);
        return points;
    }

    // ---- Voice: who does what to whom

    private static string VoiceCaption(SceneInput input) => (input.Param("voice") ?? "passive") switch
    {
        "suffering-passive" => "it happened to me, sadly",
        "causative" => "made or let someone do it",
        "causative-passive" => "made to do it",
        "potential" => "able to do it",
        "spontaneous" => "it comes to mind by itself",
        _ => "it was done to them",
    };

    /// <summary>
    /// Who does it and who it is done to. Passive: the action goes from the doer to the other, and the one it
    /// lands on turns to the grammar colour, the one the sentence speaks of; suffering passive: a rain cloud
    /// over them. Causative: a push makes the other act; causative passive: the one pushed is the one spoken
    /// of. Potential: a can-do badge; spontaneous: a thought rising by itself.
    /// Beats: 0 the people, 1 the action (or the push), 2 the landing, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Voice = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 140,
        Caption = VoiceCaption,
        Build = VoiceStage,
    };

    private static void VoiceStage(Stage s, SceneInput input)
    {
        var voice = input.Param("voice") ?? "passive";
        var amber = Sc.Amber;
        var blue = Theme.Of(Tint.Words);
        var ink = Theme.Faint;
        // The names in the example: who は / が is about, and who に points at.
        var subject = input.NounBefore('は') ?? input.NounBefore('が');
        var other = input.NounBefore('に', subject);
        (string? Name, double At)[] names = voice switch
        {
            "passive" => [(other, 0.18), (subject, 0.72)],
            "causative" => [(subject, 0.14), (other, 0.48)],
            "causative-passive" => [(other, 0.14), (subject, 0.48)],
            "potential" => [(subject, 0.3)],
            "spontaneous" => [(subject, 0.4)],
            _ => [(subject, 0.5)],
        };
        var tileAt = voice switch
        {
            "passive" => 0.72,
            "causative" or "causative-passive" => 0.48,
            "potential" => 0.62,
            _ => 0.5,
        };

        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var field = new Ink(null, 62);
        var labels = new Grid();
        foreach (var (name, at) in names)
            if (name != null) labels.Children.Add(AtPanel.Of(Sc.Tile(SceneInput.Short(name, 5), false, 14), at));
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, tileAt), field.Canvas, labels));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            field.Canvas.Opacity = t.Eased(0);
            labels.Opacity = t.Eased(0);
            field.Clear();
            var w = field.W;
            if (w <= 1) return;
            const double h = 62;
            var ground = h - 2;
            var tall = h * 0.8;
            var y = ground - tall * 0.55;
            const double stroke = 4;
            var act = t.Eased(1);
            var land = t.Eased(2);
            void Arrow(double from, double to, double progress, Color color)
            {
                field.Poly(Sc.PartOf([new Point(from, y), new Point(to, y)], progress), color, stroke);
                if (progress >= 0.95) field.ArrowHead(new Point(to, y), 0, color, stroke);
            }
            switch (voice)
            {
                case "suffering-passive":
                {
                    // Under a rain cloud: it happened to them, and they suffered it.
                    var x = w * 0.5;
                    field.Person(x, ground, tall * 0.62, Theme.Mix(blue, amber, land));
                    foreach (var (dx, r) in new[] { (-13.0, 8.0), (0.0, 11.0), (13.0, 8.0) })
                        field.Dot(x + dx, 11, r, Theme.Alpha(ink, act));
                    if (act > 0)
                        for (var i = 0; i < 4; i++)
                        {
                            var fall = (t.Now * 1.4 + i * 0.27) % 1;
                            var dropX = x + (i - 1.5) * 9;
                            var dropY = 20 + fall * 9;
                            field.Line(dropX, dropY, dropX, dropY + 4, Theme.Alpha(blue, act), 2);
                        }
                    break;
                }
                case "causative" or "causative-passive":
                {
                    var boss = w * 0.14;
                    var doer = w * 0.48 + 5 * act;
                    field.Person(boss, ground, tall, ink);
                    // A push from the one who makes it happen...
                    Arrow(boss + 16, doer - 20, act, ink);
                    field.Person(doer, ground, tall, voice == "causative-passive" ? Theme.Mix(blue, amber, land) : blue);
                    // ...and the other does it.
                    Arrow(doer + 20, w * 0.92, land, amber);
                    break;
                }
                case "potential":
                {
                    field.Person(w * 0.3, ground, tall, blue);
                    // A can-do badge.
                    var c = new Point(w * 0.62, y);
                    var r = 16 * act;
                    if (r > 0)
                    {
                        field.Dot(c.X, c.Y, r, amber);
                        var tick = new List<Point>
                        {
                            new(c.X - r * 0.45, c.Y + r * 0.02), new(c.X - r * 0.1, c.Y + r * 0.38), new(c.X + r * 0.5, c.Y - r * 0.35),
                        };
                        field.Poly(Sc.PartOf(tick, land), Theme.White, 3);
                    }
                    break;
                }
                case "spontaneous":
                {
                    // A thought that rises by itself.
                    var x = w * 0.4;
                    field.Person(x, ground, tall, blue);
                    for (var i = 0; i < 3; i++)
                    {
                        var shown = Math.Clamp(act * 3 - i, 0, 1);
                        field.Dot(x + 16 + 14 * i, ground - tall - (2 + 6 * i) + 14, 3 + 2 * i, Theme.Alpha(amber, shown));
                    }
                    break;
                }
                default:
                {
                    // The action goes one way; the sentence is told from the one it lands on.
                    var doer = w * 0.18;
                    var receiver = w * 0.72;
                    field.Person(doer, ground, tall, ink);
                    Arrow(doer + 20, receiver - 22, act, ink);
                    field.Person(receiver, ground, tall, Theme.Mix(blue, amber, land));
                    break;
                }
            }
        });
    }
}
