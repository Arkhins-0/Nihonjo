using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Scenes of how things go together: in time (timeline), cause, condition, contrast, and the little words は, が, も (topic).</summary>
internal static class FlowScenes
{
    /// <summary>Arrows sit this far up from a side column's bottom, level with the middle of its card.</summary>
    private const double ArrowLift = 30;

    // ---- Timeline: when things happen

    /// <summary>An event on the time line: from and to as fractions of its width, on lane 0 (on the line) or 1.</summary>
    private sealed record Ev(double From, double To, int Lane = 0, int Beat = 1, bool Grammar = false, bool Dashed = false);

    private sealed class Plan(List<Ev> spans, double tileAt, string caption, double? now = null, double? flag = null, int grammarBeat = 1)
    {
        public List<Ev> Spans { get; } = spans;
        public double TileAt { get; } = tileAt;
        public string Caption { get; } = caption;
        public double? Now { get; } = now;
        public double? Flag { get; } = flag;
        public int GrammarBeat { get; } = grammarBeat;

        private bool TwoLanes => Spans.Any(e => e.Lane > 0);

        /// <summary>Where the grammar's event is labelled: under its block (the upper lane's middle for two lanes).</summary>
        public double AAt => Spans.FirstOrDefault(e => e.Grammar) is { } g ? (TwoLanes ? 0.27 : (g.From + g.To) / 2) : TileAt;

        /// <summary>Where the other event is labelled.</summary>
        public double BAt => Spans.FirstOrDefault(e => !e.Grammar) is { } o ? (TwoLanes ? 0.73 : (o.From + o.To) / 2) : 0.75;
    }

    private static Plan PlanOf(string relation) => relation switch
    {
        "past" => new([new(0.1, 0.42, Grammar: true)], 0.26, "before now", now: 0.75),
        "future" => new([new(0.6, 0.9, Grammar: true)], 0.75, "after now", now: 0.35),
        "sequence" => new([new(0.05, 0.4, Grammar: true), new(0.56, 0.92, Beat: 2)], 0.48, "first this, then that"),
        "after" => new([new(0.05, 0.4, Grammar: true), new(0.56, 0.92, Beat: 2)], 0.48, "once this is done, that"),
        "before" => new([new(0.05, 0.4), new(0.56, 0.92, Beat: 2, Grammar: true)], 0.48, "that comes first", grammarBeat: 2),
        "while" => new([new(0.12, 0.88, Lane: 1, Grammar: true), new(0.12, 0.88, Beat: 2)], 0.5, "at the same time"),
        "during" => new([new(0.05, 0.95, Lane: 1, Grammar: true), new(0.3, 0.7, Beat: 2)], 0.5, "all through that time"),
        "moment" => new([new(0.05, 0.95, Lane: 1, Grammar: true), new(0.42, 0.56, Beat: 2)], 0.5, "at some point within it"),
        "still" => new([new(0.05, 0.95, Lane: 1, Grammar: true), new(0.45, 0.8, Beat: 2)], 0.3, "left as it was"),
        "in-the-middle" => new([new(0.15, 0.6, Grammar: true), new(0.6, 0.92, Beat: 2, Grammar: true, Dashed: true)], 0.4, "going on now", now: 0.6),
        "not-yet" => new([new(0.62, 0.9, Grammar: true, Dashed: true)], 0.76, "hasn't happened yet", now: 0.5),
        "already" => new([new(0.12, 0.4, Grammar: true)], 0.26, "done already", now: 0.6),
        "just-did" => new([new(0.32, 0.58, Grammar: true)], 0.45, "only just now", now: 0.62),
        "about-to" => new([new(0.64, 0.9, Grammar: true, Dashed: true)], 0.77, "just about to", now: 0.6),
        "by" => new([new(0.2, 0.5, Grammar: true)], 0.72, "some time before the deadline", flag: 0.72),
        "until" => new([new(0.06, 0.72, Grammar: true)], 0.72, "all the way up to then", flag: 0.72),
        "since" => new([new(0.3, 0.8, Grammar: true)], 0.3, "from then until now", now: 0.8, flag: 0.3),
        "habit" or "sometimes" => new(
            [new(0.08, 0.2, Grammar: true), new(0.44, 0.56, Beat: 2, Grammar: true), new(0.8, 0.92, Beat: 2, Grammar: true)],
            0.5, "now and then"),
        "every-time" => new(
            [
                new(0.06, 0.16, Lane: 1, Grammar: true), new(0.18, 0.28, Beat: 2),
                new(0.4, 0.5, Lane: 1, Grammar: true), new(0.52, 0.62, Beat: 2),
                new(0.74, 0.84, Lane: 1, Grammar: true), new(0.86, 0.96, Beat: 2),
            ],
            0.45, "each time, every time"),
        "experience" => new([new(0.16, 0.3, Grammar: true)], 0.23, "once, some time before now", now: 0.8),
        _ => new([new(0.05, 0.4, Grammar: true), new(0.56, 0.92, Beat: 2)], 0.48, "one after the other"),
    };

    /// <summary>
    /// When things happen: a time line left to right with blocks for the events. The grammar's block is
    /// amber, others are grey; "now" is a tick on the line, a deadline a flag; the grammar's tile rides
    /// over the moment it names.
    /// Beats: 0 the line (and now), 1 the first event, 2 the second (the landing), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Timeline = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 150,
        Caption = input => PlanOf(input.Param("relation") ?? "sequence").Caption,
        Build = TimelineStage,
    };

    private static void TimelineStage(Stage s, SceneInput input)
    {
        var plan = PlanOf(input.Param("relation") ?? "sequence");
        var amber = Sc.Amber;
        var grey = Theme.Alpha(Theme.Faint, 0.6);
        var line = Theme.Line;
        var ink = Theme.Muted;

        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 8), true, 15);
        var tileBox = AtPanel.Of(tile, plan.TileAt);
        var axisInk = new Ink(null, 52);

        // The example's own events under their blocks: 手を洗う / wash hands, then 食べる / eat.
        var labels = new Grid();
        var la = input.Label("a");
        var lb = input.Label("b");
        StackPanel? labelA = la != null ? Sc.Label(la, true) : null;
        StackPanel? labelB = lb != null ? Sc.Label(lb) : null;
        if (labelA != null) labels.Children.Add(AtPanel.Of(labelA, plan.AAt));
        if (labelB != null) labels.Children.Add(AtPanel.Of(labelB, plan.BAt));
        if (plan.Now is { } nowAt && (la == null || Math.Abs(nowAt - plan.AAt) > 0.25))
            labels.Children.Add(AtPanel.Of(Sc.Caption("now"), nowAt));

        var column = Kit.Column(6, tileBox, axisInk.Canvas, labels);
        column.MaxWidth = 560;
        column.HorizontalAlignment = HorizontalAlignment.Center;
        column.VerticalAlignment = VerticalAlignment.Center;
        s.Root.Children.Add(column);

        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(plan.GrammarBeat), Sc.Pulse(t.Beat(2)));
            labels.Opacity = t.Eased(1);
            if (labelB != null) labelB.Opacity = t.Eased(2);

            axisInk.Clear();
            var w = axisInk.W;
            if (w <= 1) return;
            const double lane = 16;
            const double gap = 4;
            var axis = 52 - 8.0;
            var reach = t.Eased(0);
            // The time line, drawn in from the left, with an arrow head for the future.
            axisInk.Line(0, axis, w * reach, axis, line, 3);
            if (reach >= 1) axisInk.ArrowHead(new Point(w, axis), 0, line, 3);
            if (plan.Now is { } now)
            {
                var x = w * now;
                axisInk.Line(x, axis - 30, x, axis + 6, Theme.Alpha(ink, reach), 2);
            }
            if (plan.Flag is { } flag)
            {
                var x = w * flag;
                var top = axis - 34;
                axisInk.Line(x, top, x, axis, Theme.Alpha(ink, reach), 2);
                axisInk.Fill([new Point(x, top), new Point(x + 14, top + 6), new Point(x, top + 12)], Theme.Alpha(amber, reach));
            }
            foreach (var span in plan.Spans)
            {
                var grow = t.Eased(span.Beat);
                if (grow <= 0) continue;
                var left = w * span.From;
                var width = w * (span.To - span.From) * grow;
                var top = axis - gap - lane * (span.Lane + 1) - gap * span.Lane;
                var color = span.Grammar ? amber : grey;
                if (span.Dashed) axisInk.DashedBox(left, top, width, lane, lane / 2, color, 2);
                else axisInk.Box(left, top, width, lane, lane / 2, color);
            }
        });
    }

    // ---- Cause: this, so that

    private static string CauseCaption(SceneInput input) => (input.Param("tone") ?? "neutral") switch
    {
        "good" => "thanks to this",
        "bad" => "because of this, sadly",
        "basis" => "a clue, so it makes sense",
        "excuse" => "explaining the reason",
        "maybe" => "perhaps because of this",
        "response" => "in answer to this",
        _ => "this, so that",
    };

    /// <summary>
    /// A reason and what follows from it: a cause card sends an arrow to a result card. The arrow is
    /// green for a good result (おかげで), red for a bad one (せいで), dashed for a maybe (せいか); with
    /// the grammar at the end of the sentence (わけだ, んです) the clue is the sentence before.
    /// Beats: 0 the cause, 1 the arrow with the grammar, 2 the result lands, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Cause = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = CauseCaption,
        Build = CauseStage,
    };

    private static void CauseStage(Stage s, SceneInput input)
    {
        var tone = input.Param("tone") ?? "neutral";
        var color = tone switch
        {
            "good" => Theme.Of(Tint.Sentences),
            "bad" => Theme.Wrong,
            _ => Sc.Amber,
        };
        var before = input.SideA();
        var after = input.SideB();
        // わけだ, んです: what the grammar ends is the result, the sentence before it the reason.
        var earlier = after == null && input.Label("a") == null ? input.SentenceBefore(input.MarkedIndex) : null;
        var cause = earlier != null ? new SceneWord(earlier, null) : before;
        var result = earlier != null ? before : after;
        var basis = tone == "basis";

        var causeCard = new ClauseCardView(cause, Theme.Faint);
        var resultCard = new ClauseCardView(result, color, dashed: result == null);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var arrow = Arrows.Make(s, () => s.T.Eased(1), color, 64, dashed: tone == "maybe", label: tile);
        arrow.Margin = new Thickness(0, 0, 0, ArrowLift);
        var row = Sc.Row(6, VerticalAlignment.Bottom,
            Sc.Side(s, basis ? "clue" : "why", () => s.T.Eased(0), causeCard.Root),
            arrow,
            Sc.Side(s, basis ? "so" : "result", () => s.T.Eased(2), resultCard.Root));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(causeCard.Root, t.Eased(0));
            Sc.Pop(resultCard.Root, t.Eased(2), Sc.Pulse(t.Beat(2)));
        });
    }

    // ---- Condition: a gate

    private static (string If, string Then) ConditionWords(string kind) => kind switch
    {
        "even-if" => ("even if", "still"),
        "unless" => ("unless", "no"),
        "regret" => ("if only", "would have"),
        "whenever" => ("whenever", "then"),
        "once-inevitably" => ("once", "no way back"),
        "given-that" => ("if so", "then"),
        "if-then-found" => ("when I did", "I found"),
        "hypothetical" => ("in case", "then"),
        _ => ("if", "then"),
    };

    private static string ConditionCaption(SceneInput input) => (input.Param("kind") ?? "if") switch
    {
        "whenever" => "every time this, that",
        "if-then-found" => "did this, and found that",
        "given-that" => "if that's the case",
        "unless" => "not unless this",
        "once-inevitably" => "once this, no going back",
        "even-if" => "even so, it still happens",
        "hypothetical" => "in case this happens",
        "regret" => "if only I had",
        _ => "if this, then that",
    };

    /// <summary>
    /// A gate between a condition and its result. The condition opens it and the result walks through
    /// (ば, たら, と, なら); ても leaves it shut and the result comes over anyway; ないかぎり keeps it
    /// shut in red; ばよかった leaves both dashed, only wished; たら最後 slams it behind the result;
    /// と (whenever) shows a loop: every time.
    /// Beats: 0 the condition and the gate, 1 the grammar opens it, 2 the result through (the landing), 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Condition = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Caption = ConditionCaption,
        Build = ConditionStage,
    };

    private static void ConditionStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "if";
        var amber = Sc.Amber;
        var post = Theme.Faint;
        var shut = kind is "even-if" or "unless" or "regret";
        var (ifWord, thenWord) = ConditionWords(kind);

        var ifCard = new ClauseCardView(input.SideA(), amber, dashed: kind == "regret");
        var thenCard = new ClauseCardView(input.SideB(), kind == "unless" ? post : amber, dashed: shut && kind != "even-if");
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var gate = new Ink(56, 40);
        var blank = Sc.Caption(" ");
        blank.Opacity = 0;
        var middle = Sc.Col(4, tile, gate.Canvas, blank);
        var row = Sc.Row(6, VerticalAlignment.Bottom,
            Sc.Side(s, ifWord, () => s.T.Eased(0), ifCard.Root),
            middle,
            Sc.Side(s, thenWord, () => s.T.Eased(2), thenCard.Root));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            var open = shut ? 0 : kind == "once-inevitably" ? t.Eased(1) * (1 - t.Eased(2)) : t.Eased(1);
            var bar = kind == "unless" ? Theme.Wrong
                : shut ? post
                : kind == "once-inevitably" && t.Now >= 2 ? Theme.Wrong
                : amber;
            Sc.Pop(ifCard.Root, t.Eased(0));
            Sc.Pop(tile, t.Eased(1));
            gate.Canvas.Opacity = t.Eased(0);
            gate.Clear();
            const double stroke = 4;
            var left = stroke;
            var right = 56 - stroke;
            gate.Line(left, 2, left, 40, post, stroke);
            gate.Line(right, 2, right, 40, post, stroke);
            // The bar swings up from the left post as the gate opens.
            var pivotY = 40 * 0.4;
            var angle = -(Math.PI / 2.3) * open;
            var length = right - left;
            gate.Line(left, pivotY, left + length * Math.Cos(angle), pivotY + length * Math.Sin(angle), bar, stroke * 1.2);
            if (kind == "whenever" && t.Now >= 2)
                // Every time: a small loop under the open gate.
                gate.Arc(28, 40 * 0.72, 7, -60, 290 * t.Eased(2), amber, 2.5);

            var through = t.Span(1.3, 2);
            var pulse = Sc.Pulse(t.Beat(2));
            if (kind == "even-if")
                // ても: over the shut gate, from above.
                Sc.Put(thenCard.Root, t.Eased(2), pulse, 0, (1 - t.Eased(2)) * -30);
            else if (shut)
                Sc.Put(thenCard.Root, t.Eased(2) * 0.5, pulse, 0, (1 - t.Eased(2)) * 14);
            else
                Sc.Put(thenCard.Root, through, pulse, (1 - through) * -30, (1 - through) * 14);
        });
    }

    // ---- Contrast: but, although, instead

    private static string ContrastCaption(SceneInput input) => (input.Param("kind") ?? "but") switch
    {
        "although" => "even though this, that",
        "despite-expected" => "expected one thing, got another",
        "concession" => "true, but still",
        "rather-than" => "not that, but this",
        "instead" => "not this, this instead",
        "without" => "without doing this",
        _ => "this, but that",
    };

    /// <summary>
    /// Two things that pull against each other. が, けど, ものの: a seesaw, the first side sinks, then
    /// the second lands and tips it, the point that counts. のに: what was expected is crossed out and
    /// what happened takes its place. わけではない, ないで, ずに: the first is struck through and the
    /// other slides in.
    /// Beats: 0 the first side, 1 the grammar, 2 the second side lands, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Contrast = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 140,
        Caption = ContrastCaption,
        Build = ContrastStage,
    };

    private static void ContrastStage(Stage s, SceneInput input)
    {
        var kind = input.Param("kind") ?? "but";
        switch (kind)
        {
            case "despite-expected":
                ExpectedShape(s, input);
                break;
            case "rather-than" or "instead" or "without":
                SwapShape(s, input, kind);
                break;
            default:
                SeesawShape(s, input);
                break;
        }
    }

    /// <summary>How high the seesaw's plank sits above the stage's floor.</summary>
    private const double PlankLift = 20;

    private static void SeesawShape(Stage s, SceneInput input)
    {
        var amber = Sc.Amber;
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var cardA = new ClauseCardView(input.SideA(), Theme.Faint);
        var cardB = new ClauseCardView(input.SideB(), amber);
        var ink = new Ink(null, 84);
        var holderA = AtPanel.Of(cardA.Root, 0.22);
        var holderB = AtPanel.Of(cardB.Root, 0.78);
        holderA.VerticalAlignment = VerticalAlignment.Bottom;
        holderB.VerticalAlignment = VerticalAlignment.Bottom;
        var floor = new Grid { Height = 84 };
        floor.Children.Add(ink.Canvas);
        floor.Children.Add(holderA);
        floor.Children.Add(holderB);
        var column = Kit.Column(2, AtPanel.Of(tile, 0.5), floor);
        column.MaxWidth = 520;
        column.HorizontalAlignment = HorizontalAlignment.Center;
        column.VerticalAlignment = VerticalAlignment.Center;
        s.Root.Children.Add(column);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(tile, t.Eased(1), Sc.Pulse(t.Beat(2)));
            // The plank's slope: the first side sinks, then the second lands and tips it the other way.
            var slope = -0.1 * t.Eased(0) + 0.2 * t.Eased(2);
            ink.Clear();
            var w = ink.W;
            if (w <= 1) return;
            var cx = w / 2;
            var plank = 84 - PlankLift;
            var half = w * 0.44;
            ink.Fill([new Point(cx, plank), new Point(cx - 12, 84), new Point(cx + 12, 84)], amber);
            ink.Line(cx - half, plank - slope * half, cx + half, plank + slope * half, Theme.Faint, 5);
            // A card standing on the plank, riding up and down as it tips.
            var ea = t.Eased(0);
            var eb = t.Eased(2);
            Sc.Put(cardA.Root, ea, 1, 0, (1 - ea) * -24 - PlankLift - 3 + slope * (0.22 - 0.5) * w);
            Sc.Put(cardB.Root, eb, 1, 0, (1 - eb) * -24 - PlankLift - 3 + slope * (0.78 - 0.5) * w);
        });
    }

    private static void ExpectedShape(Stage s, SceneInput input)
    {
        var amber = Sc.Amber;
        var cardA = new ClauseCardView(input.SideA(), Theme.Faint);
        var expected = new ClauseCardView(new SceneWord("✓", "expected"), Theme.Faint, dashed: true);
        var happened = new ClauseCardView(input.SideB(), amber);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        var arrow = Arrows.Make(s, () => s.T.Eased(1), amber, 52, label: tile);
        var right = Sc.Col(6, expected.Root, happened.Root);
        var row = Sc.Row(6, VerticalAlignment.Center,
            Sc.Side(s, "did this", () => s.T.Eased(0), cardA.Root),
            arrow,
            right);
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(cardA.Root, t.Eased(0));
            // What was expected, crossed out; under it what happened.
            Sc.Pop(expected.Root, t.Eased(1));
            expected.Struck = t.Eased(2);
            Sc.Put(happened.Root, t.Eased(2), Sc.Pulse(t.Beat(2)), 0, (1 - t.Eased(2)) * 14);
        });
    }

    private static void SwapShape(Stage s, SceneInput input, string kind)
    {
        var amber = Sc.Amber;
        var (notWord, butWord) = kind switch
        {
            "rather-than" => ("not that", "but this"),
            "without" => ("without", "did this"),
            _ => ("not this", "this instead"),
        };
        var cardA = new ClauseCardView(input.SideA(), Theme.Faint, dashed: kind == "rather-than");
        var cardB = new ClauseCardView(input.SideB(), amber);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 7), true, 15);
        tile.Margin = new Thickness(0, 0, 0, 26);
        var row = Sc.Row(8, VerticalAlignment.Bottom,
            Sc.Side(s, notWord, () => s.T.Eased(0), cardA.Root),
            tile,
            Sc.Side(s, butWord, () => s.T.Eased(2), cardB.Root));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(cardA.Root, t.Eased(0));
            cardA.Struck = t.Eased(1);
            Sc.Pop(tile, t.Eased(1));
            var e = t.Eased(2);
            Sc.Put(cardB.Root, e, Sc.Pulse(t.Beat(2)), (1 - e) * 24, (1 - e) * 14);
        });
    }

    // ---- Topic: は, が, も

    /// <summary>
    /// The three little words of N5, each with its own picture, labelled with the example's own words:
    /// topic (は): the topic card gets the は tag, and an arrow goes to what is said about it;
    /// subject (が): a marker comes down on one card, "this one", the new news; then what it did;
    /// also (も): someone else with the same thing said about them, faint; then the も card joins
    /// them and the same words land for it too.
    /// Beats: 0 the first card, 1 the grammar's tile, 2 what is said lands, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Topic = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 140,
        Caption = input => input.Param("kind") switch
        {
            "subject" => "this one, not another: the new news",
            "also" => "the same goes for this one too",
            _ => "as for this, here is what we say",
        },
        Build = TopicStage,
    };

    private static void TopicStage(Stage s, SceneInput input)
    {
        switch (input.Param("kind"))
        {
            case "subject":
                SubjectShape(s, input);
                break;
            case "also":
                AlsoShape(s, input);
                break;
            default:
                TopicShape(s, input);
                break;
        }
    }

    private static void TopicShape(Stage s, SceneInput input)
    {
        var cardA = new ClauseCardView(input.SideA(), Theme.Faint);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 3), true, 16);
        var cardB = new ClauseCardView(input.SideB(), Theme.Of(Tint.Words));
        var arrow = Arrows.Make(s, () => s.T.Span(1.3, 2), Sc.Amber, 40);
        arrow.Margin = new Thickness(0, 0, 0, ArrowLift);
        var row = Sc.Row(6, VerticalAlignment.Bottom,
            Sc.Side(s, "the topic", () => s.T.Eased(0), Sc.Row(4, VerticalAlignment.Center, cardA.Root, tile)),
            arrow,
            Sc.Side(s, "what we say", () => s.T.Eased(2), cardB.Root));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(cardA.Root, t.Eased(0));
            Sc.Pop(tile, t.Eased(1));
            Sc.Pop(cardB.Root, t.Eased(2), Sc.Pulse(t.Beat(2)));
        });
    }

    private static void SubjectShape(Stage s, SceneInput input)
    {
        var marker = Sc.Amber;
        var cardA = new ClauseCardView(input.SideA(), marker);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 3), true, 16);
        var cardB = new ClauseCardView(input.SideB(), Theme.Of(Tint.Words));
        // A marker coming down onto the card: this one.
        var pointer = new Ink(22, 16);
        pointer.Fill([new Point(0, 0), new Point(22, 0), new Point(11, 16)], marker);
        var arrow = Arrows.Make(s, () => s.T.Span(1.3, 2), marker, 40);
        arrow.Margin = new Thickness(0, 0, 0, ArrowLift);
        var row = Sc.Row(6, VerticalAlignment.Bottom,
            Sc.Side(s, "this one", () => s.T.Eased(1), Sc.Col(2, pointer.Canvas, Sc.Row(4, VerticalAlignment.Center, cardA.Root, tile))),
            arrow,
            Sc.Side(s, "what happened", () => s.T.Eased(2), cardB.Root));
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Put(pointer.Canvas, t.Eased(1), 1, 0, (1 - t.Eased(1)) * -14);
            Sc.Pop(cardA.Root, t.Eased(0), Sc.Pulse(t.Beat(1)));
            Sc.Pop(tile, t.Eased(1));
            Sc.Pop(cardB.Root, t.Eased(2));
        });
    }

    private static void AlsoShape(Stage s, SceneInput input)
    {
        var said = input.SideB();
        // Someone named before も (田中さんは先生です。山本さんも…), else just "the others".
        var other = input.NounBefore('は') is { } name ? new SceneWord(name, null) : new SceneWord("ほかの人", "the others");
        var faint = Theme.Faint;

        var otherCard = new ClauseCardView(other, faint, dashed: true);
        var otherSaid = new ClauseCardView(said, faint, dashed: true);
        var fade = Arrows.Make(s, () => s.T.Eased(0), faint, 32);
        var upper = Sc.Row(6, VerticalAlignment.Center, otherCard.Root, fade, otherSaid.Root);

        var cardA = new ClauseCardView(input.SideA(), Theme.Faint);
        var tile = Sc.Tile(SceneInput.Short(input.GrammarLabel, 3), true, 16);
        var arrow = Arrows.Make(s, () => s.T.Span(1.3, 2), Sc.Amber, 32);
        var cardB = new ClauseCardView(said, Theme.Of(Tint.Sentences));
        var lower = Sc.Row(6, VerticalAlignment.Center, Sc.Row(4, VerticalAlignment.Center, cardA.Root, tile), arrow, cardB.Root);
        var note = Sc.Caption("the same, too");
        note.Margin = new Thickness(4, 0, 0, 0);

        var column = Kit.Column(6, upper, lower, note);
        upper.HorizontalAlignment = HorizontalAlignment.Left;
        lower.HorizontalAlignment = HorizontalAlignment.Left;
        note.HorizontalAlignment = HorizontalAlignment.Left;
        s.Center(column);
        s.On(() =>
        {
            var t = s.T;
            upper.Opacity = 0.55 * t.Eased(0);
            Sc.Pop(cardA.Root, t.Eased(1));
            Sc.Pop(tile, t.Eased(1));
            Sc.Pop(cardB.Root, t.Eased(2), Sc.Pulse(t.Beat(2)));
            note.Opacity = t.Eased(2);
        });
    }
}
