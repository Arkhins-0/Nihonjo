using System.Text.RegularExpressions;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>The scene any point can use (build), a word changing its ending (morph), and what a particle does.</summary>
internal static class BasicScenes
{
    // ---- Build: the recipe pops in tile by tile, the example builds underneath

    /// <summary>
    /// The scene any point can use: its recipe (Noun + で + Verb) pops in tile by tile, the example
    /// builds underneath, and the grammar's own tiles pulse as the sentence completes.
    /// Beats: 0 the recipe, 1 to 3 the sentence, 3 the grammar lands, 3 to 4 the English.
    /// </summary>
    public static readonly SceneSpec Build = new()
    {
        Beats = 4,
        Landing = 3,
        SentenceFrom = 1,
        SentenceTo = 3,
        StageHeight = 110,
        Build = BuildStage,
    };

    private static void BuildStage(Stage s, SceneInput input)
    {
        var blocks = RecipeBlocks(input.Point.Formation, input.Point.Pattern);
        var panel = new WrapPanel { Spacing = 6, LineSpacing = 6 };
        var items = new List<(FrameworkElement Item, int Index, bool Grammar)>();
        for (var index = 0; index < blocks.Count; index++)
        {
            if (index > 0)
            {
                var plus = Kit.T("+", 16, 700, Theme.Faint, wrap: false);
                plus.Margin = new Thickness(0, 7, 0, 0);
                panel.Children.Add(plus);
                items.Add((plus, index, false));
            }
            var grammar = blocks[index].Length > 0 && Sc.IsJp(blocks[index][0]);
            var tile = Sc.Tile(blocks[index], grammar);
            panel.Children.Add(tile);
            items.Add((tile, index, grammar));
        }
        panel.HorizontalAlignment = HorizontalAlignment.Center;
        panel.VerticalAlignment = VerticalAlignment.Center;
        s.Root.Children.Add(panel);
        s.On(() =>
        {
            var t = s.T;
            var pulse = Sc.Pulse(t.Beat(3));
            foreach (var (item, index, grammar) in items)
            {
                var appear = t.Span((double)index / blocks.Count, (index + 1.0) / blocks.Count);
                if (item is Border)
                    Sc.Put(item, appear, (0.6 + 0.4 * appear) * (grammar ? pulse : 1));
                else
                    item.Opacity = appear;
            }
        });
    }

    /// <summary>The recipe's blocks: the first formation line with a "+", else the pattern itself.</summary>
    private static List<string> RecipeBlocks(List<string> formation, string pattern)
    {
        foreach (var line in formation)
            if (FormationBlocks(line) is { } blocks)
                return blocks;
        return [Regex.Replace(Japanese.Plain(pattern), @"\s*[（(].*?[)）]", "").Trim()];
    }

    /// <summary>"Noun + で + Verb" as its blocks; a note in brackets after the last block is dropped. Null when the line has no "+".</summary>
    private static List<string>? FormationBlocks(string line)
    {
        if (!line.Contains('+')) return null;
        var parts = line.Split('+').Select(p => Japanese.Plain(p.Trim())).Where(p => p.Length > 0).ToList();
        if (parts.Count < 2) return null;
        var last = parts[^1];
        var bracket = last.IndexOf(" (", StringComparison.Ordinal);
        if (bracket > 0 && Sc.IsJp(last[0]))
        {
            parts[^1] = last[..bracket].Trim();
        }
        return parts;
    }

    // ---- Morph: an ending changing

    /// <summary>
    /// One word changing its ending: the part that stays holds still while the old ending lifts out
    /// and the new one drops in, with the change written small under it (ます → ません). A chain
    /// (書く → 書いて → 書いてください) changes step by step.
    /// </summary>
    public static SceneSpec Morph(GrammarScene? scene)
    {
        var steps = Math.Max(1, scene?.ParamList("to").Count ?? 1);
        var landing = 1.0 + steps;
        return new SceneSpec
        {
            Beats = landing + 2,
            Landing = landing,
            SentenceFrom = landing,
            SentenceTo = landing + 1.5,
            StageHeight = 130,
            Build = MorphStage,
        };
    }

    private static void MorphStage(Stage s, SceneInput input)
    {
        var from = input.Scene?.Param("from") is { } f ? SceneInput.Clean(f) : null;
        var to = (input.Scene?.ParamList("to") ?? []).Select(SceneInput.Clean).Where(x => x.Length > 0).ToList();
        if (string.IsNullOrEmpty(from) || to.Count == 0)
        {
            Build.Build(s, input);
            return;
        }
        var chain = new List<string> { from };
        chain.AddRange(to);
        var amber = Sc.Amber;

        var stem = Kit.J("", 32, 700, Theme.Ink, wrap: false);
        var old = Kit.J("", 32, 700, Theme.Ink, wrap: false);
        var next = Kit.J("", 32, 700, amber, wrap: false);
        var nextBack = new Border { Child = next, CornerRadius = new CornerRadius(6), Background = Kit.B(Theme.Soft(Tint.Grammar)) };
        stem.VerticalAlignment = VerticalAlignment.Bottom;
        var ending = new Grid { VerticalAlignment = VerticalAlignment.Bottom };
        old.VerticalAlignment = VerticalAlignment.Bottom;
        old.HorizontalAlignment = HorizontalAlignment.Left;
        nextBack.VerticalAlignment = VerticalAlignment.Bottom;
        nextBack.HorizontalAlignment = HorizontalAlignment.Left;
        ending.Children.Add(old);
        ending.Children.Add(nextBack);
        var word = Kit.Row(0, stem, ending);

        var note = Kit.J(" ", 14, 700, amber, wrap: false);
        var chip = new Border
        {
            Child = note,
            CornerRadius = new CornerRadius(8),
            Padding = new Thickness(10, 3, 10, 3),
            Background = Kit.B(Theme.Soft(Tint.Grammar)),
            HorizontalAlignment = HorizontalAlignment.Center,
        };
        word.HorizontalAlignment = HorizontalAlignment.Center;
        var column = Kit.Column(10, word, chip);
        s.Center(column);

        s.On(() =>
        {
            var t = s.T;
            if (t.Now < 1)
            {
                stem.Text = chain[0];
                old.Text = "";
                next.Text = "";
                nextBack.Opacity = 0;
                note.Text = " ";
                chip.Opacity = 0;
                Sc.Appear(word, t.Eased(0));
                return;
            }
            var step = Math.Clamp((int)Math.Floor(t.Now), 1, chain.Count - 1);
            var e = t.Eased(step);
            var before = chain[step - 1];
            var after = chain[step];
            var kept = MorphStem(before, after);
            var oldEnd = before[kept.Length..];
            var newEnd = after[kept.Length..];
            stem.Text = kept;
            old.Text = oldEnd;
            next.Text = newEnd;
            Sc.Put(word);
            Sc.Put(old, 1 - e, 1, 0, -e * 26);
            Sc.Put(nextBack, e, 1, 0, (1 - e) * 26);
            note.Text = oldEnd.Length == 0 ? "+ " + newEnd
                : newEnd.Length == 0 ? "− " + oldEnd
                : oldEnd.Length + newEnd.Length <= 12 ? oldEnd + " → " + newEnd
                : " ";
            chip.Opacity = e;
        });
    }

    /// <summary>
    /// The part of [before] that stays when it becomes [after]: their shared start, but never cutting
    /// into an ending that changes as a whole (先生です → 先生ではありません keeps 先生, not 先生で).
    /// </summary>
    private static string MorphStem(string before, string after)
    {
        var n = 0;
        while (n < before.Length && n < after.Length && before[n] == after[n]) n++;
        var shared = n;
        foreach (var ending in WholeEndings)
        {
            if (before.EndsWith(ending, StringComparison.Ordinal) && before.Length - ending.Length < shared)
                return before[..(before.Length - ending.Length)][..Math.Min(shared, before.Length - ending.Length)];
        }
        return before[..shared];
    }

    /// <summary>Endings that change as one piece, longest first.</summary>
    private static readonly string[] WholeEndings = new[] { "でした", "ました", "ません", "です", "ます", "だった", "ない", "では", "じゃ", "だ" }
        .OrderByDescending(e => e.Length).ToArray();

    // ---- Particle: what a particle does

    /// <summary>
    /// What a particle does, in one of three shapes: an arrow (を, に/へ to a place, で as a means,
    /// から from), a frame (で as the place, に as a time, に where something is), or a pair joined
    /// (と with, と / や / か between nouns, から〜まで from one to the other).
    /// Beats: 0 the first word, 1 the arrow, frame or join with the particle, 2 the rest, 3 to 4.5 the sentence.
    /// </summary>
    public static readonly SceneSpec Particle = new()
    {
        Beats = 5,
        Landing = 2,
        SentenceFrom = 3,
        SentenceTo = 4.5,
        StageHeight = 130,
        Build = ParticleStage,
    };

    private static void ParticleStage(Stage s, SceneInput input)
    {
        var at = input.MarkedIndex;
        var noun = at >= 0 ? input.WordBefore(at) : null;
        if (at < 0 || noun == null)
        {
            Build.Build(s, input);
            return;
        }
        var particle = SceneInput.Clean(input.Pieces[at].Text);
        var after = input.WordAfter(at);
        var first = input.FirstWordBefore(at);
        var role = input.Param("role") ?? "object";
        switch (role)
        {
            case "place":
            case "existence":
            case "time":
                FrameShape(s, noun, particle, after, role == "time");
                break;
            case "with":
            case "and":
            case "or":
                JoinShape(s, role == "with" ? first ?? "私" : noun, role == "with" ? noun : after ?? "…", particle, role == "with", role == "or");
                break;
            case "from-to":
            {
                var second = input.NextMarked(at);
                var end = second >= 0 ? input.WordBefore(second) : after;
                TrackShape(s, noun, end ?? "…", particle, second >= 0 ? SceneInput.Clean(input.Pieces[second].Text) : null);
                break;
            }
            default:
            {
                // An arrow: what the particle points from and to.
                var (left, right, reversed) = role switch
                {
                    // を: the action lands on the thing.
                    "object" => (noun, after ?? "…", true),
                    // で as a means: the tool makes the action happen.
                    "means" => (noun, after ?? "…", false),
                    // から / に from a person: it comes from them.
                    "source" => (noun, first ?? "私", false),
                    // に / へ: to a place or a person.
                    _ => (first ?? "私", noun, false),
                };
                ArrowShape(s, left, right, particle, reversed, role is "object" or "means" or "source");
                break;
            }
        }
    }

    private static void ArrowShape(Stage s, string left, string right, string particle, bool reversed, bool markLeft)
    {
        // The word the particle marks is the outlined one; the other is plain.
        var a = Sc.Tile(SceneInput.Short(left, 6), false, markLeft ? 20 : 17);
        var b = Sc.Tile(SceneInput.Short(right, 6), false, markLeft ? 17 : 20);
        var label = Sc.Tile(particle, true, 18);
        var arrow = Arrows.Make(s, () => s.T.Eased(1), Sc.Amber, 76, reversed, label: label, moving: true);
        arrow.Margin = new Thickness(0, 0, 0, 10);
        var row = Sc.Row(6, VerticalAlignment.Bottom, a, arrow, b);
        row.Margin = new Thickness(0, 8, 0, 0);
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            var hit = reversed ? Sc.Pulse(t.Beat(2)) : 1;
            Sc.Pop(a, t.Eased(0), hit);
            var arrive = !reversed ? Sc.Pulse(t.Beat(2)) : 1;
            Sc.Pop(b, reversed ? t.Eased(0) : t.Eased(1), arrive);
        });
    }

    private static void FrameShape(Stage s, string label, string particle, string? inside, bool round)
    {
        var name = Kit.J(SceneInput.Short(label, 6), 16, 700, Theme.Ink, wrap: false);
        var tag = Sc.Tile(particle, true, 14);
        var top = Sc.Row(4, VerticalAlignment.Center, name, tag);
        top.HorizontalAlignment = HorizontalAlignment.Left;
        top.VerticalAlignment = VerticalAlignment.Top;
        var frame = new Grid { MinWidth = 150, Height = 96, Padding = new Thickness(10) };
        frame.Children.Add(top);
        Border? tile = null;
        if (inside != null)
        {
            tile = Sc.Tile(SceneInput.Short(inside, 6), false, 17);
            tile.HorizontalAlignment = HorizontalAlignment.Center;
            tile.VerticalAlignment = VerticalAlignment.Bottom;
            frame.Children.Add(tile);
        }
        var box = new Border
        {
            Child = frame,
            BorderThickness = new Thickness(2.5),
            CornerRadius = new CornerRadius(round ? 48 : 20),
        };
        s.Center(box);
        s.On(() =>
        {
            var t = s.T;
            var drawn = t.Eased(1);
            box.Opacity = t.Eased(0);
            box.BorderBrush = Kit.B(Theme.Alpha(Sc.Amber, 0.25 + 0.75 * drawn));
            box.Background = Kit.B(Theme.Alpha(Theme.Soft(Tint.Grammar), 0.6 * drawn));
            Sc.Pop(tag, drawn);
            if (tile != null) Sc.Appear(tile, t.Eased(2), -20);
        });
    }

    private static void JoinShape(Stage s, string a, string b, string particle, bool together, bool alternate)
    {
        var left = Sc.Tile(SceneInput.Short(a, 6), false, 19);
        var mid = Sc.Tile(particle, true, 18);
        var right = Sc.Tile(SceneInput.Short(b, 6), false, 19);
        var row = Sc.Row(6, VerticalAlignment.Center, left, mid, right);
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            // と "with": the two come together and go on side by side.
            var close = together ? t.Eased(1) : 1;
            var walk = together ? t.Eased(2) * 18 : 0;
            Sc.Put(row, 1, 1, walk);
            // か "or": one then the other is picked.
            var pickA = alternate ? 1 - 0.5 * Math.Sin(Math.PI * t.Beat(2)) : 1;
            var pickB = alternate ? 0.5 + 0.5 * Math.Sin(Math.PI * t.Beat(2)) : 1;
            Sc.Pop(left, t.Eased(0), 1, (1 - close) * -26, pickA);
            Sc.Pop(mid, t.Eased(1));
            Sc.Pop(right, t.Eased(together ? 0 : 1), 1, (1 - close) * 26, pickB);
        });
    }

    private static void TrackShape(Stage s, string start, string end, string from, string? to)
    {
        var fromTile = Sc.Tile(from, true, 15);
        var startTile = Sc.Tile(SceneInput.Short(start, 6), false, 18);
        var endTile = Sc.Tile(SceneInput.Short(end, 6), false, 18);
        var toTile = to != null ? Sc.Tile(to, true, 15) : null;
        var ink = new Ink(70, 40);
        var leftCol = Sc.Col(4, fromTile, startTile);
        var rightCol = Sc.Col(4, toTile, endTile);
        var row = Sc.Row(6, VerticalAlignment.Bottom, leftCol, ink.Canvas, rightCol);
        row.Margin = new Thickness(0, 8, 0, 0);
        s.Center(row);
        s.On(() =>
        {
            var t = s.T;
            Sc.Pop(fromTile, t.Eased(1));
            Sc.Pop(startTile, t.Eased(0));
            if (toTile != null) Sc.Pop(toTile, t.Eased(2));
            Sc.Pop(endTile, t.Eased(1));
            // A dot runs along the track from the start to the end.
            ink.Clear();
            var y = 22.0;
            var run = t.Eased(2);
            ink.Line(0, y, 70, y, Theme.Alpha(Sc.Amber, 0.3 * t.Eased(1)), 3);
            ink.Line(0, y, 70 * run, y, Sc.Amber, 3);
            if (t.Now >= 1) ink.Dot(70 * run, y, 6, Sc.Amber);
        });
    }
}
