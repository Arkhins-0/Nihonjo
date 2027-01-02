using System.Text.Json;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Scenes of people and their aims: giving and receiving, aiming at a goal, one state becoming another.</summary>
internal static class PeopleScenes
{
    /// <summary>The point on a line of points at [progress] (0 to 1) of its length.</summary>
    private static Point Along(IReadOnlyList<Point> path, double progress)
    {
        var part = Sc.PartOf(path, progress);
        return part.Count == 0 ? path[0] : part[^1];
    }

    private static bool Flag(SceneInput input, string name) =>
        input.Scene?.Params.TryGetValue(name, out var v) == true && v.ValueKind == JsonValueKind.True;

    // ---- Giving: who gives to whom

    private static string GivingCaption(SceneInput input) => input.Param("verb") switch
    {
        "kureru" or "kudasaru" => "someone gives to me",
        "morau" or "itadaku" => "I get it from someone",
        "sashiageru" => "I give, humbly",
        "yaru" => "I give, down to them",
        _ => "I give to someone",
    };

    /// <summary>
    /// Giving and receiving: 私 in a dashed circle (my side), someone else, and a gift (or a sparkle, for a
    /// kindness done: 〜てあげる) travelling between them. あげる goes out from my side; くれる and もらう come in to me.
    /// Beats: 0 the people, 1 the arrow and the verb, 2 the gift travels (lands at 3), 3.5 to 5 the sentence.
    /// </summary>
    public static readonly SceneSpec Giving = new()
    {
        Beats = 5.5,
        Landing = 3,
        SentenceFrom = 3.5,
        SentenceTo = 5,
        StageHeight = 150,
        Caption = GivingCaption,
        Build = GivingStage,
    };

    private static void GivingStage(Stage s, SceneInput input)
    {
        var verb = input.Param("verb") ?? "ageru";
        var action = Flag(input, "action");
        var inward = verb is "kureru" or "kudasaru" or "morau" or "itadaku";
        var giver = input.Label("giver");
        var receiver = input.Label("receiver");
        // My side is whoever of the two is the speaker; with no labels, 私 and someone in the sentence.
        var labelledMe = inward ? receiver : giver;
        var labelledOther = inward ? giver : receiver;
        var me = labelledMe?.Ja
            ?? input.Pieces.Select(p => SceneInput.Clean(p.Text)).FirstOrDefault(t => t is "私" or "僕" or "わたし")
            ?? "私";
        var other = labelledOther?.Ja
            ?? Enumerable.Range(0, input.Pieces.Count)
                .Where(i => SceneInput.Clean(input.Pieces[i].Text) is "に" or "が" or "は" or "から")
                .Select(i => input.WordBefore(i))
                .FirstOrDefault(w => w != null && w != me && w.Length <= 5)
            ?? "あの人";
        var amber = Sc.Amber;
        var blue = Theme.Of(Tint.Words);

        var mine = Person(me, amber, true, out var mineInk);
        var theirs = Person(other, blue, false, out var theirInk);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var arrow = Arrows.Make(s, () => s.T.Eased(1), amber, 120, reversed: inward, label: tile);
        arrow.VerticalAlignment = VerticalAlignment.Bottom;
        arrow.Margin = new Thickness(0, 0, 0, 22);
        var travel = new Ink(120, 70);
        var between = new Grid { Width = 120, Height = 70 };
        between.Children.Add(arrow);
        between.Children.Add(travel.Canvas);
        var row = Sc.Row(4, VerticalAlignment.Bottom, mine, between, theirs);
        var thing = input.Label("thing") is { } w ? Sc.Label(w, true) : null;
        var column = Sc.Col(6, row, thing);
        s.Center(column);

        s.On(() =>
        {
            var t = s.T;
            var shown = t.Eased(0);
            Sc.Put(mine, shown, (0.6 + 0.4 * shown) * (inward ? Sc.Pulse(t.Beat(3)) : 1));
            Sc.Put(theirs, shown, (0.6 + 0.4 * shown) * (inward ? 1 : Sc.Pulse(t.Beat(3))));
            if (thing != null) thing.Opacity = t.Eased(2);
            travel.Clear();
            if (t.Now < 2) return;
            var go = t.Eased(2);
            var y = 70 - 31.0;
            var from = inward ? 110.0 : 10.0;
            var to = inward ? 10.0 : 110.0;
            var x = from + (to - from) * go;
            var hop = Math.Sin(Math.PI * go) * 10;
            if (action) Sparkle(travel, x, y - hop, 9, amber);
            else Gift(travel, x, y - hop, 9, amber);
        });
        _ = mineInk;
        _ = theirInk;
    }

    private static StackPanel Person(string name, Color color, bool inGroup, out Ink ink)
    {
        ink = new Ink(56, 56);
        if (inGroup) Draw.Circle(ink, 28, 28, 26, Theme.Alpha(color, 0.6), 2, true);
        ink.Person(28, 47, 35, color);
        var tile = Sc.Tile(SceneInput.Short(name, 5), false, 15);
        return Sc.Col(4, ink.Canvas, tile);
    }

    /// <summary>A small present: a box with a ribbon.</summary>
    private static void Gift(Ink ink, double cx, double cy, double r, Color color)
    {
        ink.Box(cx - r, cy - r, r * 2, r * 2, r * 0.3, color);
        ink.Line(cx, cy - r, cx, cy + r, Theme.White, r * 0.3);
        ink.Line(cx - r, cy, cx + r, cy, Theme.White, r * 0.3);
    }

    /// <summary>A four-pointed sparkle, for a kindness done rather than a thing.</summary>
    private static void Sparkle(Ink ink, double cx, double cy, double r, Color color)
    {
        var points = new List<Point>();
        for (var i = 0; i < 8; i++)
        {
            var angle = Math.PI / 4 * i - Math.PI / 2;
            var radius = i % 2 == 0 ? r * 1.3 : r * 0.4;
            points.Add(new Point(cx + radius * Math.Cos(angle), cy + radius * Math.Sin(angle)));
        }
        ink.Fill(points, color);
    }

    // ---- Goal: aiming at something

    private static string GoalCaption(SceneInput input) => (input.Param("kind") ?? "purpose") switch
    {
        "intend" => "what I mean to do",
        "plan" => "what's planned",
        "purpose" => "doing this, for that",
        "go-to-do" => "going there to do it",
        "so-that" => "so that it turns out so",
        "try-to" => "making a habit of it",
        "try-out" => "try it and see",
        "decide" => "choosing this one",
        "prepare" => "done ahead, ready for later",
        "pretend" => "acting as if",
        _ => "aiming at it",
    };

    /// <summary>
    /// Aiming at a goal: a person on the left, a target on the right, and the way between them says how: a
    /// dashed line for a plan (つもり, 予定), a straight arrow that hits for a purpose (ために, に行く), a soft arc
    /// for so that (ように), steps for an effort kept up (ようにする), a fork for choosing (にする, ことにする), a
    /// box set down ahead for getting ready (ておく), and a try that reaches a faint target for てみる.
    /// Beats: 0 the person and the target, 1 the way draws, 2 it arrives (the landing), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Goal = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 150,
        Caption = GoalCaption,
        Build = GoalStage,
    };

    /// <summary>A target: two rings and a centre.</summary>
    private static void Target(Ink ink, Point c, double r, Color color, double alpha)
    {
        var tone = Theme.Alpha(color, alpha);
        Draw.Circle(ink, c.X, c.Y, r, tone, 3);
        Draw.Circle(ink, c.X, c.Y, r * 0.5, tone, 3);
        ink.Dot(c.X, c.Y, r * 0.18, tone);
    }

    private static void GoalStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "purpose";
        var amber = Sc.Amber;
        var ink = Theme.Muted;
        var faint = Theme.Line;
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var field = new Ink(null, 64);
        var a = input.Label("a");
        var b = input.Label("b");
        var planOnly = kind is "intend" or "plan" or "decide" or "try-out";
        var labels = new Grid();
        StackPanel? la = a != null ? Sc.Label(a, planOnly && b == null) : null;
        StackPanel? lb = b != null ? Sc.Label(b, true) : null;
        if (la != null) labels.Children.Add(AtPanel.Of(la, planOnly && b == null ? 0.84 : 0.14));
        if (lb != null) labels.Children.Add(AtPanel.Of(lb, 0.84));
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, 0.5), field.Canvas, labels));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1));
            if (la != null) la.Opacity = t.Eased(1);
            if (lb != null) lb.Opacity = t.Eased(2);
            field.Clear();
            var w = field.W;
            if (w <= 1) return;
            const double h = 64;
            var y = h * 0.62;
            var start = new Point(w * 0.12, y);
            var goal = new Point(w * 0.84, y);
            var shown = t.Eased(0);
            field.Person(start.X, h - 2, h * 0.8, Theme.Alpha(ink, shown));
            var ringColor = kind == "try-out" && t.Now < 2 ? faint : amber;
            var hit = Sc.Pulse(t.Beat(2));
            var from = new Point(start.X + 16, y);
            if (kind == "decide")
            {
                // Two places to go; one is chosen.
                var up = new Point(goal.X, y - 20);
                var down = new Point(goal.X, y + 14);
                Target(field, up, 10 * hit, amber, shown);
                Target(field, down, 8, faint, shown);
                var fork = new Point(w * 0.5, y);
                field.Poly(Sc.PartOf([from, fork, new Point(down.X - 14, down.Y)], t.Eased(1) * 0.9), faint, 3, true);
                field.Poly(Sc.PartOf([from, fork, new Point(up.X - 16, up.Y)], t.Eased(1)), amber, 4);
                if (t.Now >= 2) field.ArrowHead(new Point(up.X - 16, up.Y), Math.Atan2(up.Y - fork.Y, up.X - fork.X), amber, 4);
                return;
            }
            Target(field, goal, 13 * hit, ringColor, shown);
            var end = new Point(goal.X - 18, y);
            var way = kind == "so-that"
                ? Sc.Quad(from, new Point((from.X + end.X) / 2, y - 34), end)
                : new List<Point> { from, end };
            switch (kind)
            {
                case "intend" or "plan":
                    field.Poly(Sc.PartOf(way, t.Eased(1)), amber, 3, true);
                    break;
                case "try-to":
                    // Steps kept up, one after another, toward the goal.
                    const int steps = 6;
                    for (var i = 0; i < steps; i++)
                    {
                        var f = Math.Clamp(t.Span(1, 2) * steps - i, 0, 1);
                        var p = Along(way, (i + 0.5) / steps);
                        field.Dot(p.X, p.Y + (i % 2 == 0 ? -4 : 4), 4, Theme.Alpha(amber, f));
                    }
                    break;
                case "prepare":
                    // Something set down ahead of time, then the person comes to it later.
                    var box = t.Eased(1);
                    var drop = (1 - box) * -26;
                    field.Box(goal.X - 34, y - 8 + drop, 16, 14, 3, Theme.Alpha(amber, box));
                    field.Poly(Sc.PartOf([from, new Point(goal.X - 40, y)], t.Eased(2)), faint, 3, true);
                    break;
                default:
                    field.Poly(Sc.PartOf(way, t.Eased(1)), amber, 4);
                    if (t.Now >= 2) field.ArrowHead(end, kind == "so-that" ? 0.6 : 0, amber, 4);
                    break;
            }
        });
    }

    // ---- Change: one state becoming another

    private static string ChangeCaption(SceneInput input) => (input.Param("kind") ?? "become") switch
    {
        "become" => "it becomes something new",
        "come-to" => "now it can, now it does",
        "gradually" => "little by little",
        "start" or "burst-start" => "it starts",
        "regret-finish" => "done, and can't be undone",
        "completely" => "all the way",
        "half-done" => "stopped half way",
        "finish" or "left-in-place" => "done, and left that way",
        "away" => "going on, away from here",
        "toward" => "coming this way",
        "decided" => "it was decided",
        _ => "a change",
    };

    /// <summary>
    /// A change: an empty ring filling into a full one (なる), a bar growing to full (ようになる), starting at a
    /// flag (始める, 出す), filling and snapping shut (てしまう), a thing set down and left so (てある), an arrow
    /// leaving (ていく) or arriving (てくる), and a choice made for me (ことになる).
    /// Beats: 0 the start state, 1 to 2 the change (lands at 2), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Change = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 150,
        Caption = ChangeCaption,
        Build = ChangeStage,
    };

    private static void ChangeStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "become";
        var amber = Sc.Amber;
        var ink = Theme.Muted;
        var faint = Theme.Line;
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var field = new Ink(null, 60);
        var labels = new Grid();
        StackPanel? la = input.Label("a") is { } a ? Sc.Label(a) : null;
        StackPanel? lb = input.Label("b") is { } b ? Sc.Label(b, true) : null;
        if (la != null) labels.Children.Add(AtPanel.Of(la, 0.22));
        if (lb != null) labels.Children.Add(AtPanel.Of(lb, kind == "become" ? 0.78 : 0.5));
        s.Root.Children.Add(Draw.Wide(4, AtPanel.Of(tile, 0.5), field.Canvas, labels));

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            if (la != null) la.Opacity = t.Eased(0);
            if (lb != null) lb.Opacity = t.Eased(2);
            field.Clear();
            var w = field.W;
            if (w <= 1) return;
            const double h = 60;
            var y = h * 0.55;
            var shown = t.Eased(0);
            var change = SceneTime.Ease(t.Span(1, 2));
            switch (kind)
            {
                case "become":
                {
                    var pa = new Point(w * 0.22, y);
                    var pb = new Point(w * 0.78, y);
                    const double r = 18;
                    Draw.Circle(field, pa.X, pa.Y, r, Theme.Alpha(faint, shown), 3);
                    field.Poly(Sc.PartOf([new Point(pa.X + r + 8, y), new Point(pb.X - r - 10, y)], t.Eased(1)), amber, 3);
                    if (t.Now >= 1) field.Dot(pb.X, pb.Y, r * (0.4 + 0.6 * change), Theme.Alpha(amber, 0.25 + 0.75 * change));
                    break;
                }
                case "away" or "toward":
                {
                    // The speaker stays; the action moves away from them, or comes to them.
                    field.Person(w * 0.14, h - 2, h * 0.85, Theme.Alpha(ink, shown));
                    var near = w * 0.26;
                    var far = w * 0.92;
                    var (from, to) = kind == "away" ? (near, far) : (far, near);
                    field.Poly(Sc.PartOf([new Point(from, y), new Point(to, y)], change), amber, 4);
                    if (change > 0.05) field.ArrowHead(new Point(from + (to - from) * change, y), kind == "away" ? 0 : Math.PI, amber, 4);
                    break;
                }
                case "decided":
                {
                    // A card stamped from above: settled, and not by me alone.
                    Draw.Outline(field, w * 0.4, y - 16, w * 0.2, 32, 6, Theme.Alpha(faint, shown), 3);
                    var stamp = new Point(w * 0.5, y - (1 - change) * 30);
                    Draw.Circle(field, stamp.X, stamp.Y, 11, Theme.Alpha(amber, change), 3);
                    if (change >= 1)
                        field.Poly([new Point(stamp.X - 5, stamp.Y), new Point(stamp.X - 1, stamp.Y + 4), new Point(stamp.X + 6, stamp.Y - 4)], amber, 3);
                    break;
                }
                case "finish" or "left-in-place":
                {
                    // Something put in place before, and left that way.
                    var surface = y + 12;
                    field.Line(w * 0.25, surface, w * 0.75, surface, Theme.Alpha(faint, shown), 3);
                    var drop = (1 - change) * -30;
                    field.Box(w * 0.44, surface - 20 + drop, w * 0.12, 20, 4, Theme.Alpha(amber, 0.3 + 0.7 * change));
                    break;
                }
                default:
                {
                    // A bar: grows to full, starts at a flag, fills and shuts, or stops half way.
                    var left = w * 0.1;
                    var right = w * 0.9;
                    const double bar = 16;
                    var flag = kind is "start" or "burst-start";
                    var startAt = flag ? left + (right - left) * 0.3 : left;
                    var full = kind == "half-done" ? 0.5 : 1;
                    Draw.Outline(field, left, y - bar / 2, right - left, bar, bar / 2, Theme.Alpha(faint, shown), 2);
                    if (flag) field.Line(startAt, y - 18, startAt, y + 18, Theme.Alpha(ink, shown), 2);
                    var width = (right - startAt) * full * change;
                    if (width > 0) field.Box(startAt, y - bar / 2, width, bar, bar / 2, amber);
                    if (kind == "regret-finish" && t.Now >= 2)
                    {
                        // Shut: done, and it can't be undone.
                        var k = t.Span(2, 2.6);
                        var shake = Math.Sin(k * Math.PI * 6) * 3 * (1 - k);
                        field.Line(right + 6 + shake, y - 16, right + 6 + shake, y + 16, Theme.Wrong, 4);
                    }
                    break;
                }
            }
        });
    }
}
