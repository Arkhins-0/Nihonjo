using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;
using Path = Microsoft.UI.Xaml.Shapes.Path;

namespace Nihonjo.Ui;

// The shared parts of the grammar scenes: the clock a scene reads, what it is told about the
// example, the small pieces it draws with. A scene builds its elements once, then registers what
// moves as a tick; the player runs every tick each frame with the time in beats.

/// <summary>Where a scene is in its play, in beats: 0 at the start, the spec's Beats at the end.</summary>
internal sealed class SceneTime
{
    public double Now { get; set; }

    /// <summary>How far beat [index] has gone, 0 to 1.</summary>
    public double Beat(int index) => Math.Clamp(Now - index, 0, 1);

    /// <summary>The same, eased so things settle instead of stopping dead.</summary>
    public double Eased(int index) => Ease(Beat(index));

    /// <summary>How far the stretch from beat [from] to beat [to] has gone, 0 to 1.</summary>
    public double Span(double from, double to) => Math.Clamp((Now - from) / (to - from), 0, 1);

    /// <summary>The fast-out-slow-in curve: a cubic bezier through (0.4, 0) and (0.2, 1).</summary>
    public static double Ease(double t)
    {
        t = Math.Clamp(t, 0, 1);
        double lo = 0, hi = 1, s = t;
        for (var i = 0; i < 24; i++)
        {
            s = (lo + hi) / 2;
            var x = 3 * (1 - s) * (1 - s) * s * 0.4 + 3 * (1 - s) * s * s * 0.2 + s * s * s;
            if (x < t) lo = s; else hi = s;
        }
        return 3 * (1 - s) * s * s + s * s * s;
    }
}

/// <summary>A scene: how many beats it plays, the beat the grammar lands on, when the sentence builds, the stage it draws.</summary>
internal sealed class SceneSpec
{
    public double Beats { get; init; }
    public double Landing { get; init; }
    public double SentenceFrom { get; init; }
    public double SentenceTo { get; init; }
    public double StageHeight { get; init; } = 130;

    /// <summary>The plain line under the stage when the point has no caption of its own.</summary>
    public Func<SceneInput, string?>? Caption { get; init; }

    public required Action<Stage, SceneInput> Build { get; init; }
}

/// <summary>A word of the example as a scene labels it: 手を洗う, "wash hands".</summary>
internal sealed record SceneWord(string Ja, string? En);

/// <summary>A piece of the example as the scene shows it: a word with its reading, or a run of kana.</summary>
internal sealed record ScenePiece(string Text, string? Reading, bool Marked);

/// <summary>The stage of one scene: a box to put elements in and the ticks that move them.</summary>
internal sealed class Stage
{
    private readonly List<Action> _ticks = [];

    public Grid Root { get; } = new();
    public SceneTime T { get; } = new();

    /// <summary>Something to do each frame: set opacity, position, scale, or redraw.</summary>
    public void On(Action tick) => _ticks.Add(tick);

    public void Tick()
    {
        foreach (var tick in _ticks) tick();
    }

    /// <summary>Puts [element] in the middle of the stage.</summary>
    public void Center(FrameworkElement element)
    {
        element.HorizontalAlignment = HorizontalAlignment.Center;
        element.VerticalAlignment = VerticalAlignment.Center;
        Root.Children.Add(element);
    }
}

/// <summary>What a scene acts out: the point, its settings, the example it uses, cut into pieces to show.</summary>
internal sealed class SceneInput
{
    public GrammarPoint Point { get; }
    public GrammarScene? Scene { get; }
    public GrammarExample Example { get; }
    public List<string> Keys { get; }
    public List<ScenePiece> Pieces { get; }

    public SceneInput(GrammarPoint point, GrammarExample example, bool hideUnmet)
    {
        Point = point;
        Scene = point.Scene;
        Example = example;
        Keys = GrammarKeys(point.Pattern);
        Pieces = MakePieces(example.Ja, Keys);
    }

    public string? Param(string name) => Scene?.Param(name) is { } v && !string.IsNullOrWhiteSpace(v) ? v : null;

    public string? Variant => Scene?.Variant;

    /// <summary>A word of the example the scene shows ([name] a, b, giver…), with its English.</summary>
    public SceneWord? Label(string name) => Param(name) is { } ja ? new SceneWord(ja, Param(name + "_en")) : null;

    // ---- Cutting the example into pieces

    private static bool IsJp(char c) =>
        c is >= '\u3040' and <= '\u30FF' or >= '\u4E00' and <= '\u9FFF' or >= '\u3400' and <= '\u4DBF' or '々' or 'ー' or '〜' or '～';

    /// <summary>
    /// The Japanese pieces of a pattern, to find it in its examples: "〜ではありません / 〜じゃありません"
    /// gives ではありません and じゃありません. English notes in brackets are dropped.
    /// </summary>
    public static List<string> GrammarKeys(string pattern)
    {
        var plain = System.Text.RegularExpressions.Regex.Replace(Japanese.Plain(pattern), @"\(.*?\)|（.*?）", " ");
        return System.Text.RegularExpressions.Regex.Split(plain, @"[〜～~/・、,\s]+")
            .Select(p => p.Trim())
            .Where(p => p.Length > 0 && p.All(c => IsJp(c) && c != '〜' && c != '～'))
            .Distinct()
            .OrderByDescending(p => p.Length)
            .ToList();
    }

    private static readonly string Punctuation = "、。！？!?」』）)…，．";

    /// <summary>
    /// The example cut into pieces to build one by one: each word with a reading on its own, kana runs
    /// split where the grammar starts and ends; punctuation is never marked. A word with a kanji the
    /// learner has not met is written in its reading, as everywhere in the app.
    /// </summary>
    private static List<ScenePiece> MakePieces(string markup, List<string> keys)
    {
        var parts = Japanese.ParseMarkup(markup);
        var plain = string.Concat(parts.Select(p => p.Text));
        var marked = new bool[plain.Length];
        foreach (var key in keys)
        {
            var at = plain.IndexOf(key, StringComparison.Ordinal);
            while (at >= 0 && Enumerable.Range(at, key.Length).Any(i => marked[i]))
                at = plain.IndexOf(key, at + 1, StringComparison.Ordinal);
            if (at >= 0) for (var i = at; i < at + key.Length; i++) marked[i] = true;
        }
        var pieces = new List<ScenePiece>();
        var offset = 0;
        foreach (var part in parts)
        {
            var text = part.Text;
            var any = Enumerable.Range(offset, text.Length).Any(i => marked[i]);
            if (part.Reading != null && Furigana.Met is { } met && text.Any(c => Japanese.IsKanji(c) && !met.Contains(c)))
                pieces.Add(new ScenePiece(part.Reading, null, any));
            else if (part.Reading != null)
                pieces.Add(new ScenePiece(text, part.Reading, any));
            else
            {
                var run = new System.Text.StringBuilder();
                var runMarked = false;
                for (var i = 0; i < text.Length; i++)
                {
                    var m = marked[offset + i] && !Punctuation.Contains(text[i]);
                    if (run.Length > 0 && m != runMarked)
                    {
                        pieces.Add(new ScenePiece(run.ToString(), null, runMarked));
                        run.Clear();
                    }
                    if (run.Length == 0) runMarked = m;
                    run.Append(text[i]);
                }
                if (run.Length > 0) pieces.Add(new ScenePiece(run.ToString(), null, runMarked));
            }
            offset += text.Length;
        }
        return pieces;
    }

    // ---- Words from the example

    private static bool IsHira(char c) => c is >= 'ぁ' and <= 'ゖ';

    private static readonly HashSet<string> Particles = ["は", "が", "を", "に", "へ", "で", "と", "も", "の", "や", "か", "から", "まで", "より", "ね", "よ"];

    private static bool Trimmable(char c) => char.IsWhiteSpace(c) || "、。！？!?「」『』（）()…，．".Contains(c);

    /// <summary>The text without punctuation or spaces at its ends.</summary>
    public static string Clean(string text)
    {
        var a = 0;
        var b = text.Length;
        while (a < b && Trimmable(text[a])) a++;
        while (b > a && Trimmable(text[b - 1])) b--;
        return text[a..b];
    }

    /// <summary>Text shorter than [max] letters, else cut with an ellipsis.</summary>
    public static string Short(string text, int max = 9) => text.Length <= max ? text : text[..(max - 1)] + "…";

    /// <summary>The first piece the grammar is marked on, or -1 when the sentence doesn't show it.</summary>
    public int MarkedIndex => Pieces.FindIndex(p => p.Marked);

    /// <summary>The marked pieces after the first one, for patterns in two parts (から〜まで).</summary>
    public int NextMarked(int after)
    {
        for (var i = after + 1; i < Pieces.Count; i++) if (Pieces[i].Marked) return i;
        return -1;
    }

    /// <summary>The word just before piece [index], skipping punctuation; null at the start.</summary>
    public string? WordBefore(int index)
    {
        for (var i = index - 1; i >= 0; i--)
        {
            var text = Clean(Pieces[i].Text);
            if (text.Length == 0 || Pieces[i].Marked) continue;
            // Kana after a word with a reading belong to it: 山本 + さん, 食べ + ます.
            var previous = i > 0 ? Pieces[i - 1] : null;
            return Pieces[i].Reading == null && previous is { Reading: not null, Marked: false } &&
                   text.All(IsHira) && !Particles.Contains(text)
                ? Clean(previous.Text) + text
                : text;
        }
        return null;
    }

    /// <summary>The word just after piece [index], with the kana that end it (行 + きます is 行きます).</summary>
    public string? WordAfter(int index)
    {
        var i = index + 1;
        while (i < Pieces.Count && (Pieces[i].Marked || Clean(Pieces[i].Text).Length == 0)) i++;
        return i >= Pieces.Count ? null : WordAt(i);
    }

    /// <summary>The first word of the sentence when it comes before piece [index], else null.</summary>
    public string? FirstWordBefore(int index)
    {
        var first = Pieces.FindIndex(p => Clean(p.Text).Length > 0);
        if (first < 0) return null;
        // Only a word that is not the one right before the grammar.
        var before = -1;
        for (var i = index - 1; i >= 0; i--)
            if (Clean(Pieces[i].Text).Length > 0 && !Pieces[i].Marked) { before = i; break; }
        return first < index && first != before ? WordAt(first) : null;
    }

    private string WordAt(int i)
    {
        var piece = Pieces[i];
        var next = i + 1 < Pieces.Count ? Pieces[i + 1] : null;
        var text = piece.Reading != null && next is { Reading: null, Marked: false } && next.Text.All(IsHira) && !Particles.Contains(next.Text)
            ? piece.Text + next.Text
            : piece.Text;
        return Clean(text);
    }

    /// <summary>Each run of marked pieces as one text: どこ and あそこ in どこですか。あそこです。</summary>
    public List<string> MarkedRuns
    {
        get
        {
            var runs = new List<string>();
            var run = new System.Text.StringBuilder();
            foreach (var piece in Pieces)
            {
                if (piece.Marked) run.Append(piece.Text);
                else if (run.Length > 0)
                {
                    runs.Add(Clean(run.ToString()));
                    run.Clear();
                }
            }
            if (run.Length > 0) runs.Add(Clean(run.ToString()));
            return runs.Where(r => r.Length > 0).ToList();
        }
    }

    /// <summary>The grammar as the example writes it, else the pattern's own words (ている for しています).</summary>
    public string GrammarLabel => MarkedRuns.FirstOrDefault() ?? Keys.FirstOrDefault() ?? "〜";

    // ---- Clauses of the example

    private const string SentenceEnds = "。！？!?";
    private const string ClauseBreaks = "。、！？!?";

    private string Joined(int from, int to) => string.Concat(Pieces.Skip(from).Take(Math.Max(0, to - from)).Select(p => p.Text));

    /// <summary>The last piece of the grammar, across a short gap inside it; -1 when the example doesn't show it.</summary>
    public int MarkedEnd
    {
        get
        {
            var i = MarkedIndex;
            if (i < 0) return -1;
            while (true)
            {
                while (i + 1 < Pieces.Count && Pieces[i + 1].Marked) i++;
                var next = NextMarked(i);
                if (next < 0) return i;
                var gap = Joined(i + 1, next);
                if (gap.Length > 2 || gap.Any(c => ClauseBreaks.Contains(c))) return i;
                i = next;
            }
        }
    }

    /// <summary>A long clause cut to what follows its topic: 医者だ in 田中さんのお父さんは医者だ.</summary>
    private static string? Focus(string text)
    {
        var clause = Clean(text);
        if (clause.Length == 0) return null;
        if (clause.Length <= 6) return clause;
        var topic = clause.LastIndexOf('は');
        return topic >= 1 && topic < clause.Length - 2 ? Clean(clause[(topic + 1)..]) : clause;
    }

    /// <summary>The clause that ends just before piece [index]: 今日は寒い in 今日は寒いから.</summary>
    public string? ClauseBefore(int index)
    {
        if (index <= 0) return null;
        var text = Clean(Joined(0, index));
        var clause = Clean(text[(text.LastIndexOfAny(ClauseBreaks.ToCharArray()) + 1)..]);
        if (clause.Length > 2 && "はのがをも".Contains(clause[^1])) clause = clause[..^1];
        var focused = Focus(clause);
        if (focused == null) return null;
        return focused.Length > 6 ? "…" + focused[^5..] : focused;
    }

    /// <summary>The clause after piece [index], up to the next grammar piece or the end of its sentence.</summary>
    public string? ClauseAfter(int index)
    {
        if (index < 0) return null;
        var text = new System.Text.StringBuilder();
        var i = index + 1;
        while (i < Pieces.Count && !Pieces[i].Marked) text.Append(Pieces[i++].Text);
        // A sentence that ends with the grammar (寒いわけだ。) has nothing after it.
        if (text.Length > 0 && SentenceEnds.Contains(text[0])) return null;
        var after = Clean(text.ToString());
        // A joining word left over from the grammar (わけではないが、一方で、) isn't part of the clause.
        var comma = after.IndexOf('、');
        if (comma is >= 1 and <= 4 && after[..comma].All(IsHira)) after = Clean(after[(comma + 1)..]);
        var end = after.IndexOfAny(SentenceEnds.ToCharArray());
        if (end < 0) end = after.Length;
        return Focus(after[..end]);
    }

    /// <summary>The words between the grammar's two pieces: 雨が降っ in たとえ雨が降っても.</summary>
    private string? ClauseInside()
    {
        var first = MarkedIndex;
        if (first < 0) return null;
        var end = first;
        while (end + 1 < Pieces.Count && Pieces[end + 1].Marked) end++;
        var next = NextMarked(end);
        return next < 0 ? null : Focus(Joined(end + 1, next));
    }

    /// <summary>The sentence before the one the grammar ends: 窓が開いてる in 窓が開いてる。寒いわけだ。</summary>
    public string? SentenceBefore(int index)
    {
        if (index <= 0) return null;
        var text = Clean(Joined(0, index));
        var end = text.LastIndexOfAny(SentenceEnds.ToCharArray());
        if (end <= 0) return null;
        var before = text[..end];
        return Focus(before[(before.LastIndexOfAny(ClauseBreaks.ToCharArray()) + 1)..]);
    }

    /// <summary>What comes before the grammar: the point's own `a` label, else the example's clause.</summary>
    public SceneWord? SideA()
    {
        if (Label("a") is { } own) return own;
        var text = ClauseBefore(MarkedIndex) ?? ClauseInside();
        return text == null ? null : new SceneWord(text, null);
    }

    /// <summary>What comes after the grammar: the point's own `b` label, else the example's clause.</summary>
    public SceneWord? SideB()
    {
        if (Label("b") is { } own) return own;
        int end;
        if (ClauseBefore(MarkedIndex) == null && ClauseInside() != null)
        {
            // たとえ…ても: the result follows the grammar's last piece.
            end = Pieces.FindLastIndex(p => p.Marked);
        }
        else end = MarkedEnd;
        var text = ClauseAfter(end);
        return text == null ? null : new SceneWord(text, null);
    }

    private static readonly string[] NameEndings = ["さん", "さま", "くん", "ちゃん"];

    private static bool IsNounLetter(char c) => c is >= '\u4E00' and <= '\u9FFF' or >= 'ァ' and <= 'ヺ' or 'ー' or '々';

    /// <summary>The noun just before the first [particle] of the example that isn't [skip]: 社長 in 社長はもう….</summary>
    public string? NounBefore(char particle, string? skip = null)
    {
        var plain = string.Concat(Pieces.Select(p => p.Text));
        var at = plain.IndexOf(particle);
        while (at > 0)
        {
            var head = plain[..at];
            var ending = NameEndings.FirstOrDefault(e => head.EndsWith(e, StringComparison.Ordinal));
            var start = head.Length - (ending?.Length ?? 0);
            while (start > 0 && IsNounLetter(head[start - 1])) start--;
            var noun = head[start..];
            if (noun.Length > 0 && IsNounLetter(noun[0]) && noun != skip) return noun;
            at = plain.IndexOf(particle, at + 1);
        }
        return null;
    }
}

/// <summary>Small helpers every scene uses: the tile, the labels, transforms, layout of rows and columns.</summary>
internal static class Sc
{
    /// <summary>The grammar colour of scenes, as text and marks.</summary>
    public static Color Amber => Theme.Of(Tint.Grammar);

    /// <summary>The grammar colour as a solid fill with white text on it.</summary>
    public static Color AmberBlock => Theme.Block(Tint.Grammar);

    public static bool IsJp(char c) =>
        c is >= '\u3040' and <= '\u30FF' or >= '\u4E00' and <= '\u9FFF' or >= '\u3400' and <= '\u4DBF' or '々' or 'ー' or '〜' or '～';

    public static double Pulse(double t) => 1 + 0.18 * Math.Sin(Math.PI * t);

    public static double Clamp(double v) => Math.Clamp(v, 0, 1);

    // ---- Transforms

    public static CompositeTransform Xf(FrameworkElement e)
    {
        if (e.RenderTransform is CompositeTransform existing) return existing;
        var made = new CompositeTransform();
        e.RenderTransform = made;
        e.RenderTransformOrigin = new Point(0.5, 0.5);
        return made;
    }

    /// <summary>Sets how an element shows: opacity, size (about its middle) and offset.</summary>
    public static void Put(FrameworkElement e, double alpha = 1, double scale = 1, double tx = 0, double ty = 0, double scaleX = 1)
    {
        e.Opacity = Clamp(alpha);
        var xf = Xf(e);
        xf.ScaleX = scale * scaleX;
        xf.ScaleY = scale;
        xf.TranslateX = tx;
        xf.TranslateY = ty;
    }

    /// <summary>Fades and lifts in as [amount] goes from 0 to 1.</summary>
    public static void Appear(FrameworkElement e, double amount, double rise = 14, double tx = 0, double alphaScale = 1, double scale = 1) =>
        Put(e, amount * alphaScale, scale, tx, (1 - amount) * rise);

    /// <summary>Pops in, from small to full size, as [amount] goes from 0 to 1; [extra] scales it further (a pulse).</summary>
    public static void Pop(FrameworkElement e, double amount, double extra = 1, double tx = 0, double alphaScale = 1) =>
        Put(e, amount * alphaScale, (0.6 + 0.4 * amount) * extra, tx);

    // ---- Layout

    public static StackPanel Row(double spacing, VerticalAlignment align, params FrameworkElement?[] children)
    {
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = spacing };
        foreach (var child in children)
        {
            if (child == null) continue;
            child.VerticalAlignment = align;
            row.Children.Add(child);
        }
        return row;
    }

    public static StackPanel Col(double spacing, params FrameworkElement?[] children)
    {
        var col = new StackPanel { Spacing = spacing };
        foreach (var child in children)
        {
            if (child == null) continue;
            child.HorizontalAlignment = HorizontalAlignment.Center;
            col.Children.Add(child);
        }
        return col;
    }

    // ---- Things to show

    /// <summary>A word on a rounded tile: solid in the grammar colour for the grammar's own words, plain for others.</summary>
    public static Border Tile(string text, bool filled, double size = 16, Color? fill = null)
    {
        var jp = text.Length > 0 && IsJp(text[0]);
        var label = jp ? Kit.J(text, size, 700, null, false) : Kit.T(text, size, 700, null, false);
        var tile = new Border
        {
            Child = label,
            CornerRadius = new CornerRadius(12),
            Padding = new Thickness(12, 7, 12, 7),
            Tag = fill,
        };
        Fill(tile, filled);
        return tile;
    }

    /// <summary>Switches a tile between solid and plain.</summary>
    public static void Fill(Border tile, bool filled)
    {
        var color = tile.Tag is Color given ? given : AmberBlock;
        tile.Background = Kit.B(filled ? color : Theme.CardHigh);
        if (tile.Child is TextBlock text) text.Foreground = Kit.B(filled ? Theme.White : Theme.Ink);
    }

    /// <summary>A short line of English under a scene: "near me", "before now".</summary>
    public static TextBlock Caption(string text) => Kit.T(text, 12, 600, Theme.Muted, wrap: false);

    /// <summary>A word of the example with its English under it; [strong] puts it in the grammar colour.</summary>
    public static StackPanel Label(SceneWord word, bool strong = false)
    {
        var ja = Kit.J(SceneInput.Short(word.Ja, 8), 15, 700, strong ? Amber : Theme.Ink, wrap: false);
        var col = Col(0, ja);
        if (!string.IsNullOrWhiteSpace(word.En))
            col.Children.Add(new TextBlock
            {
                Text = word.En,
                FontSize = 11,
                FontFamily = Kit.Regular,
                Foreground = Kit.B(Theme.Muted),
                HorizontalAlignment = HorizontalAlignment.Center,
            });
        return col;
    }

    /// <summary>A card or figure with a short line of English under it: "why", "result", "me".</summary>
    public static StackPanel Side(Stage s, string? caption, Func<double> shown, FrameworkElement content)
    {
        var line = Caption(caption ?? " ");
        s.On(() => line.Opacity = Clamp(shown()));
        return Col(4, content, line);
    }

    /// <summary>[path] cut at [progress] (0 to 1) of its length.</summary>
    public static List<Point> PartOf(IReadOnlyList<Point> path, double progress)
    {
        var part = new List<Point>();
        if (path.Count == 0 || progress <= 0) return part;
        progress = Clamp(progress);
        var total = 0.0;
        for (var i = 1; i < path.Count; i++) total += Dist(path[i - 1], path[i]);
        var goal = total * progress;
        part.Add(path[0]);
        var run = 0.0;
        for (var i = 1; i < path.Count; i++)
        {
            var d = Dist(path[i - 1], path[i]);
            if (run + d >= goal)
            {
                var f = d <= 0 ? 0 : (goal - run) / d;
                part.Add(new Point(path[i - 1].X + (path[i].X - path[i - 1].X) * f, path[i - 1].Y + (path[i].Y - path[i - 1].Y) * f));
                return part;
            }
            part.Add(path[i]);
            run += d;
        }
        return part;
    }

    private static double Dist(Point a, Point b) => Math.Sqrt((b.X - a.X) * (b.X - a.X) + (b.Y - a.Y) * (b.Y - a.Y));

    /// <summary>A quadratic curve from [a] through the pull of [c] to [b], as points.</summary>
    public static List<Point> Quad(Point a, Point c, Point b, int steps = 16)
    {
        var list = new List<Point>();
        for (var i = 0; i <= steps; i++)
        {
            var t = (double)i / steps;
            var u = 1 - t;
            list.Add(new Point(u * u * a.X + 2 * u * t * c.X + t * t * b.X, u * u * a.Y + 2 * u * t * c.Y + t * t * b.Y));
        }
        return list;
    }
}

/// <summary>A drawing surface: shapes drawn fresh each frame, in its own pixels.</summary>
internal sealed class Ink
{
    public Canvas Canvas { get; }
    public double H { get; }

    /// <summary>A surface [width] wide, or as wide as its place gives when [width] is null.</summary>
    public Ink(double? width, double height)
    {
        H = height;
        Canvas = new Canvas { Height = height, IsHitTestVisible = false };
        if (width is { } w) Canvas.Width = w;
        else Canvas.HorizontalAlignment = HorizontalAlignment.Stretch;
    }

    public double W => double.IsNaN(Canvas.Width) ? Canvas.ActualWidth : Canvas.Width;

    public void Clear() => Canvas.Children.Clear();

    private static void Style(Shape shape, Color color, double width, bool dashed = false)
    {
        shape.Stroke = Kit.B(color);
        shape.StrokeThickness = width;
        if (dashed) shape.StrokeDashArray = new DoubleCollection { 3, 2.5 };
        else
        {
            shape.StrokeStartLineCap = PenLineCap.Round;
            shape.StrokeEndLineCap = PenLineCap.Round;
            shape.StrokeLineJoin = PenLineJoin.Round;
        }
    }

    private void Place(UIElement shape, double x, double y)
    {
        Canvas.SetLeft(shape, x);
        Canvas.SetTop(shape, y);
        Canvas.Children.Add(shape);
    }

    public void Line(double x1, double y1, double x2, double y2, Color color, double width)
    {
        var line = new Line { X1 = x1, Y1 = y1, X2 = x2, Y2 = y2 };
        Style(line, color, width);
        Canvas.Children.Add(line);
    }

    /// <summary>A filled circle.</summary>
    public void Dot(double cx, double cy, double r, Color color)
    {
        if (r <= 0) return;
        Place(new Ellipse { Width = r * 2, Height = r * 2, Fill = Kit.B(color) }, cx - r, cy - r);
    }

    /// <summary>A circle drawn as a line.</summary>
    public void Ring(double cx, double cy, double r, Color color, double width)
    {
        if (r <= 0) return;
        var ring = new Ellipse { Width = r * 2, Height = r * 2 };
        Style(ring, color, width);
        Place(ring, cx - r, cy - r);
    }

    /// <summary>Part of a circle: from [start] degrees (0 is three o'clock, turning clockwise) by [sweep] degrees.</summary>
    public void Arc(double cx, double cy, double r, double start, double sweep, Color color, double width)
    {
        if (sweep <= 0.01 || r <= 0) return;
        if (sweep >= 359.9)
        {
            Ring(cx, cy, r, color, width);
            return;
        }
        var a0 = start * Math.PI / 180;
        var a1 = (start + sweep) * Math.PI / 180;
        var figure = new PathFigure { StartPoint = new Point(cx + r * Math.Cos(a0), cy + r * Math.Sin(a0)), IsClosed = false };
        figure.Segments.Add(new ArcSegment
        {
            Point = new Point(cx + r * Math.Cos(a1), cy + r * Math.Sin(a1)),
            Size = new Size(r, r),
            IsLargeArc = sweep > 180,
            SweepDirection = SweepDirection.Clockwise,
        });
        var geometry = new PathGeometry();
        geometry.Figures.Add(figure);
        var path = new Path { Data = geometry };
        Style(path, color, width);
        Canvas.Children.Add(path);
    }

    /// <summary>A line through points.</summary>
    public void Poly(IReadOnlyList<Point> points, Color color, double width, bool dashed = false)
    {
        if (points.Count < 2) return;
        var collection = new PointCollection();
        foreach (var p in points) collection.Add(p);
        var line = new Polyline { Points = collection };
        Style(line, color, width, dashed);
        Canvas.Children.Add(line);
    }

    /// <summary>A filled shape through points.</summary>
    public void Fill(IReadOnlyList<Point> points, Color color)
    {
        var collection = new PointCollection();
        foreach (var p in points) collection.Add(p);
        Canvas.Children.Add(new Polygon { Points = collection, Fill = Kit.B(color) });
    }

    /// <summary>A filled rounded rectangle.</summary>
    public void Box(double x, double y, double width, double height, double radius, Color color)
    {
        if (width <= 0 || height <= 0) return;
        Place(new Rectangle { Width = width, Height = height, RadiusX = radius, RadiusY = radius, Fill = Kit.B(color) }, x, y);
    }

    /// <summary>A rounded rectangle drawn as a dashed line: something only thought of.</summary>
    public void DashedBox(double x, double y, double width, double height, double radius, Color color, double line)
    {
        if (width <= 0 || height <= 0) return;
        var box = new Rectangle { Width = width, Height = height, RadiusX = radius, RadiusY = radius };
        Style(box, color, line, dashed: true);
        Place(box, x, y);
    }

    /// <summary>The arrow head at [tip], pointing along [angle] (radians).</summary>
    public void ArrowHead(Point tip, double angle, Color color, double width)
    {
        var head = width * 2.8;
        foreach (var side in new[] { -0.6, 0.6 })
        {
            var a = angle + Math.PI + side;
            Line(tip.X, tip.Y, tip.X + head * Math.Cos(a), tip.Y + head * Math.Sin(a), color, width);
        }
    }

    /// <summary>A simple person standing on [feet]: a round head over a rounded body, [height] tall.</summary>
    public void Person(double feetX, double feetY, double height, Color color)
    {
        var head = height * 0.2;
        Dot(feetX, feetY - height + head, head, color);
        var bodyTop = feetY - height + head * 2.35;
        Box(feetX - head * 1.3, bodyTop, head * 2.6, feetY - bodyTop, head * 1.3, color);
    }
}

/// <summary>Takes the full width and puts its one child centred at a fraction of it, kept inside the edges.</summary>
internal sealed partial class AtPanel : Panel
{
    public double Fraction { get; set; } = 0.5;

    protected override Size MeasureOverride(Size available)
    {
        double height = 0, width = 0;
        foreach (var child in Children)
        {
            child.Measure(new Size(available.Width, double.PositiveInfinity));
            height = Math.Max(height, child.DesiredSize.Height);
            width = Math.Max(width, child.DesiredSize.Width);
        }
        return new Size(double.IsInfinity(available.Width) ? width : available.Width, height);
    }

    protected override Size ArrangeOverride(Size final)
    {
        foreach (var child in Children)
        {
            var size = child.DesiredSize;
            var x = Math.Clamp(final.Width * Fraction - size.Width / 2, 0, Math.Max(0, final.Width - size.Width));
            child.Arrange(new Rect(x, 0, size.Width, size.Height));
        }
        return final;
    }

    public static AtPanel Of(FrameworkElement child, double fraction)
    {
        var panel = new AtPanel { Fraction = fraction };
        panel.Children.Add(child);
        return panel;
    }
}

/// <summary>A clause of the example on a card tinted in a colour: dashed for something only thought of, struck through in red.</summary>
internal sealed class ClauseCardView
{
    private readonly Line _strike;
    private Size _size;
    private double _struck;

    public FrameworkElement Root { get; }

    public ClauseCardView(SceneWord? word, Color color, bool dashed = false, double fontSize = 15, int max = 6)
    {
        var text = Kit.J(SceneInput.Short(word?.Ja ?? "…", max), fontSize, 700, Theme.Ink, wrap: false);
        var col = Sc.Col(0, text);
        if (!string.IsNullOrWhiteSpace(word?.En))
            col.Children.Add(new TextBlock
            {
                Text = word!.En,
                FontSize = 11,
                FontFamily = Kit.Regular,
                Foreground = Kit.B(Theme.Muted),
                HorizontalAlignment = HorizontalAlignment.Center,
            });
        col.Margin = new Thickness(10, 6, 10, 6);
        var grid = new Grid();
        var back = new Rectangle { RadiusX = 14, RadiusY = 14, Fill = Kit.B(Theme.Mix(Theme.Card, color, 0.2)) };
        if (dashed)
        {
            back.Stroke = Kit.B(color);
            back.StrokeThickness = 2;
            back.StrokeDashArray = new DoubleCollection { 3, 2.5 };
        }
        grid.Children.Add(back);
        grid.Children.Add(col);
        _strike = new Line
        {
            Stroke = Kit.B(Theme.Wrong),
            StrokeThickness = 3,
            StrokeStartLineCap = PenLineCap.Round,
            StrokeEndLineCap = PenLineCap.Round,
            Visibility = Visibility.Collapsed,
        };
        var overlay = new Canvas { IsHitTestVisible = false };
        overlay.Children.Add(_strike);
        grid.Children.Add(overlay);
        grid.SizeChanged += (_, e) =>
        {
            _size = e.NewSize;
            Apply();
        };
        Root = grid;
    }

    /// <summary>How far the red line has crossed the card, 0 to 1.</summary>
    public double Struck
    {
        set
        {
            _struck = value;
            Apply();
        }
    }

    private void Apply()
    {
        if (_struck <= 0 || _size.Width <= 10)
        {
            _strike.Visibility = Visibility.Collapsed;
            return;
        }
        var fx = 5.0;
        var fy = _size.Height - 5;
        var tx = _size.Width - 5;
        var ty = 5.0;
        var k = Math.Min(1, _struck);
        _strike.X1 = fx;
        _strike.Y1 = fy;
        _strike.X2 = fx + (tx - fx) * k;
        _strike.Y2 = fy + (ty - fy) * k;
        _strike.Visibility = Visibility.Visible;
    }
}

/// <summary>Arrows that draw themselves, with the grammar's tile riding above.</summary>
internal static class Arrows
{
    /// <summary>
    /// An arrow drawn left to right (or right to left) as [progress] goes from 0 to 1. [moving] puts its head
    /// at the drawn end as it grows (the particle arrows); otherwise the head comes when it is complete.
    /// [label] rides above the middle once it is half drawn.
    /// </summary>
    public static FrameworkElement Make(Stage s, Func<double> progress, Color color, double width = 64, bool reversed = false,
        bool dashed = false, Border? label = null, bool moving = false)
    {
        var ink = new Ink(width, 18);
        var top = new Grid { Height = 36 };
        if (label != null)
        {
            label.HorizontalAlignment = HorizontalAlignment.Center;
            label.VerticalAlignment = VerticalAlignment.Bottom;
            top.Children.Add(label);
        }
        var col = Sc.Col(0, top, ink.Canvas);
        col.Spacing = 0;
        top.HorizontalAlignment = HorizontalAlignment.Stretch;
        s.On(() =>
        {
            var p = Sc.Clamp(progress());
            ink.Clear();
            var y = 9.0;
            const double stroke = 3;
            if (moving)
            {
                if (p > 0)
                {
                    var start = reversed ? width : 0;
                    var end = start + (reversed ? -1 : 1) * width * p;
                    ink.Line(start, y, end, y, color, stroke);
                    if (p > 0.15)
                    {
                        var back = reversed ? 8 : -8;
                        ink.Line(end, y, end + back, y - 5.6, color, stroke);
                        ink.Line(end, y, end + back, y + 5.6, color, stroke);
                    }
                }
            }
            else
            {
                var start = reversed ? width - stroke : stroke;
                var end = reversed ? stroke : width - stroke;
                ink.Poly(Sc.PartOf([new Point(start, y), new Point(end, y)], p), color, stroke, dashed);
                if (p >= 1) ink.ArrowHead(new Point(end, y), reversed ? Math.PI : 0, color, stroke);
            }
            if (label != null)
            {
                var shown = Sc.Clamp((p - 0.4) / 0.6);
                if (moving) Sc.Put(label, shown, 0.7 + 0.3 * shown, 0, (1 - shown) * -18);
                else Sc.Pop(label, shown);
            }
        });
        return col;
    }
}
