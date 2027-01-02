using System.Globalization;
using System.Text.RegularExpressions;

namespace Nihonjo.Core;

/// <summary>A point on the 109 x 109 grid a kanji's strokes are drawn on (KanjiSize in the phone app).</summary>
public readonly record struct Pt(double X, double Y);

/// <summary>
/// One stroke as a polyline on the 109 x 109 grid, measured along its length like the phone's PathMeasure:
/// a point at any fraction of its length, and the part of it up to a fraction (to draw it in).
/// </summary>
public sealed class StrokeShape
{
    private readonly double[] _along;

    public IReadOnlyList<Pt> Points { get; }
    public double Length { get; }

    public StrokeShape(IReadOnlyList<Pt> points)
    {
        Points = points;
        _along = new double[points.Count];
        for (var i = 1; i < points.Count; i++)
            _along[i] = _along[i - 1] + Math.Sqrt(Math.Pow(points[i].X - points[i - 1].X, 2) + Math.Pow(points[i].Y - points[i - 1].Y, 2));
        Length = points.Count > 0 ? _along[^1] : 0;
    }

    /// <summary>The point [fraction] (0 to 1) of the way along the stroke.</summary>
    public Pt At(double fraction)
    {
        if (Points.Count == 0) return default;
        if (Length <= 0 || Points.Count == 1) return Points[0];
        var target = Math.Clamp(fraction, 0, 1) * Length;
        int lo = 0, hi = _along.Length - 1;
        while (hi - lo > 1)
        {
            var mid = (lo + hi) / 2;
            if (_along[mid] <= target) lo = mid;
            else hi = mid;
        }
        var span = _along[hi] - _along[lo];
        var t = span <= 0 ? 0 : (target - _along[lo]) / span;
        return new Pt(Points[lo].X + (Points[hi].X - Points[lo].X) * t, Points[lo].Y + (Points[hi].Y - Points[lo].Y) * t);
    }

    /// <summary>The stroke from its start to [fraction] of its length.</summary>
    public List<Pt> Partial(double fraction)
    {
        var list = new List<Pt>();
        if (Points.Count == 0) return list;
        if (fraction >= 1) return [.. Points];
        var target = Math.Max(0, fraction) * Length;
        list.Add(Points[0]);
        for (var i = 1; i < Points.Count && _along[i] <= target; i++) list.Add(Points[i]);
        list.Add(At(fraction));
        return list;
    }

    private static readonly Regex Token = new(@"[A-Za-z]|[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?");

    /// <summary>A stroke from SVG path data (KanjiVG: M, m, C, c, S, s; lines and quadratics too). Curves are cut into short lines.</summary>
    public static StrokeShape FromSvg(string d)
    {
        var points = new List<Pt>();
        var tokens = Token.Matches(d).Select(m => m.Value).ToList();
        var i = 0;
        char command = 'M';
        double x = 0, y = 0, startX = 0, startY = 0, lastX = 0, lastY = 0;
        var lastWasCubic = false;
        double Next() => double.Parse(tokens[i++], CultureInfo.InvariantCulture);
        bool HasNumber() => i < tokens.Count && !char.IsLetter(tokens[i][0]);
        while (i < tokens.Count)
        {
            if (char.IsLetter(tokens[i][0])) command = tokens[i++][0];
            else if (command is 'M') command = 'L';
            else if (command is 'm') command = 'l';
            var relative = char.IsLower(command);
            var ox = relative ? x : 0;
            var oy = relative ? y : 0;
            switch (char.ToUpperInvariant(command))
            {
                case 'M':
                    x = ox + Next();
                    y = oy + Next();
                    startX = x;
                    startY = y;
                    points.Add(new Pt(x, y));
                    lastWasCubic = false;
                    break;
                case 'L':
                    x = ox + Next();
                    y = oy + Next();
                    points.Add(new Pt(x, y));
                    lastWasCubic = false;
                    break;
                case 'H':
                    x = ox + Next();
                    points.Add(new Pt(x, y));
                    lastWasCubic = false;
                    break;
                case 'V':
                    y = oy + Next();
                    points.Add(new Pt(x, y));
                    lastWasCubic = false;
                    break;
                case 'C':
                case 'S':
                    {
                        double x1, y1;
                        if (char.ToUpperInvariant(command) == 'C')
                        {
                            x1 = ox + Next();
                            y1 = oy + Next();
                        }
                        else if (lastWasCubic)
                        {
                            x1 = 2 * x - lastX;
                            y1 = 2 * y - lastY;
                        }
                        else
                        {
                            x1 = x;
                            y1 = y;
                        }
                        var x2 = ox + Next();
                        var y2 = oy + Next();
                        var x3 = ox + Next();
                        var y3 = oy + Next();
                        for (var s = 1; s <= 24; s++)
                        {
                            var t = s / 24.0;
                            var u = 1 - t;
                            points.Add(new Pt(
                                u * u * u * x + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3,
                                u * u * u * y + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3));
                        }
                        lastX = x2;
                        lastY = y2;
                        x = x3;
                        y = y3;
                        lastWasCubic = true;
                        break;
                    }
                case 'Q':
                    {
                        var x1 = ox + Next();
                        var y1 = oy + Next();
                        var x2 = ox + Next();
                        var y2 = oy + Next();
                        for (var s = 1; s <= 16; s++)
                        {
                            var t = s / 16.0;
                            var u = 1 - t;
                            points.Add(new Pt(u * u * x + 2 * u * t * x1 + t * t * x2, u * u * y + 2 * u * t * y1 + t * t * y2));
                        }
                        x = x2;
                        y = y2;
                        lastWasCubic = false;
                        break;
                    }
                case 'Z':
                    x = startX;
                    y = startY;
                    points.Add(new Pt(x, y));
                    lastWasCubic = false;
                    break;
                default:
                    // An arc or anything else the strokes never use: skip its numbers.
                    while (HasNumber()) i++;
                    break;
            }
        }
        return new StrokeShape(points);
    }
}

/// <summary>What one stroke drawn by the learner came to.</summary>
public sealed record StrokeResult(bool Correct, StrokeShape Shown, int Index);

/// <summary>
/// Whether a drawn stroke is the stroke asked for, as the phone's DefaultKanjiStrokeEvaluator decides: both are
/// cut into 22 points evenly along their length, and the errors of length, centre, size and of each point's
/// distance are added; a sum of 100 or less passes.
/// </summary>
public static class StrokeChecker
{
    public const double Threshold = 100;
    private const int Points = 22;
    private const double KanjiSize = 109;
    private const double MinScale = 1;

    public static bool Similar(StrokeShape reference, StrokeShape drawn) => Error(reference, drawn) <= Threshold;

    public static double Error(StrokeShape first, StrokeShape second)
    {
        if (first.Length <= 0 || second.Length <= 0 || first.Points.Count < 2 || second.Points.Count < 2) return Threshold + 1;
        var a = Sample(first);
        var b = Sample(second);

        var lengthError = 20 * Math.Abs(first.Length - second.Length) / KanjiSize;
        var centerA = new Pt(a.Average(p => p.X), a.Average(p => p.Y));
        var centerB = new Pt(b.Average(p => p.X), b.Average(p => p.Y));
        var centerError = 2 * Distance(centerA, centerB);

        var ca = a.Select(p => new Pt(p.X - centerA.X, p.Y - centerA.Y)).ToArray();
        var cb = b.Select(p => new Pt(p.X - centerB.X, p.Y - centerB.Y)).ToArray();
        var (aw, ah) = (Math.Max(MinScale, ca.Max(p => p.X) - ca.Min(p => p.X)), Math.Max(MinScale, ca.Max(p => p.Y) - ca.Min(p => p.Y)));
        var (bw, bh) = (Math.Max(MinScale, cb.Max(p => p.X) - cb.Min(p => p.X)), Math.Max(MinScale, cb.Max(p => p.Y) - cb.Min(p => p.Y)));
        var scaleError = 5 * (Math.Max(aw, bw) / Math.Min(aw, bw) + Math.Max(ah, bh) / Math.Min(ah, bh));

        var sx = bw / aw;
        var sy = bh / ah;
        var sum = 0.0;
        for (var i = 0; i < Points; i++) sum += Distance(new Pt(ca[i].X * sx, ca[i].Y * sy), cb[i]);
        return lengthError + centerError + scaleError + 0.2 * sum;
    }

    private static Pt[] Sample(StrokeShape shape)
    {
        var list = new Pt[Points];
        for (var i = 0; i < Points; i++) list[i] = shape.At((double)i / (Points - 1));
        return list;
    }

    private static double Distance(Pt p, Pt q) => Math.Sqrt((p.X - q.X) * (p.X - q.X) + (p.Y - q.Y) * (p.Y - q.Y));
}

/// <summary>
/// Writing one kanji stroke by stroke, with the phone's rules (DefaultCharacterWriterState): each drawn stroke is
/// checked against the next real stroke; a wrong one counts as a mistake and is refused, and from the third
/// mistake on a wrong stroke is answered with the real stroke as a hint. A hint asked for counts as a mistake;
/// revealing the rest counts each stroke left as one.
/// </summary>
public sealed class StrokeWriter(IReadOnlyList<StrokeShape> strokes)
{
    public IReadOnlyList<StrokeShape> Strokes { get; } = strokes;
    public int Count => Strokes.Count;

    /// <summary>Strokes written right so far.</summary>
    public int Drawn { get; private set; }

    /// <summary>Mistakes so far, counted over the whole kanji as the phone counts them.</summary>
    public int Mistakes { get; private set; }

    public bool Skipped { get; private set; }
    public bool Done => Drawn >= Count;

    /// <summary>Checks a stroke drawn by the learner against the next stroke of the kanji. Null when none is left.</summary>
    public StrokeResult? Submit(StrokeShape drawn)
    {
        if (Done) return null;
        var index = Drawn;
        var real = Strokes[index];
        if (StrokeChecker.Similar(real, drawn))
        {
            Drawn++;
            return new StrokeResult(true, real, index);
        }
        Mistakes++;
        return new StrokeResult(false, Mistakes > 2 ? real : drawn, index);
    }

    /// <summary>The hint was asked for: the next stroke is shown, and it counts as a mistake.</summary>
    public void Hint()
    {
        if (Done) return;
        Mistakes++;
    }

    /// <summary>The rest of the kanji is shown at once; each stroke not written counts as a mistake.</summary>
    public void Skip()
    {
        if (Done) return;
        Mistakes += Count - Drawn;
        Drawn = Count;
        Skipped = true;
    }
}

/// <summary>A kanji to write: its writing card (a new one when it was never written) and whether it is met for the first time.</summary>
public sealed record WritingItem(string Kanji, Card Card, bool IsNew);

/// <summary>What is written today, and how an answer is graded from the strokes.</summary>
public static class Writing
{
    /// <summary>The phone's rule for a kanji written cleanly: one stroke none wrong, two or three fewer than two, more up to two.</summary>
    public static bool IsClean(int mistakes, int strokes) => strokes switch
    {
        1 => mistakes == 0,
        2 or 3 => mistakes < 2,
        _ => mistakes <= 2,
    };

    /// <summary>The share of strokes written right first time over a session, as the phone's summary counts it (0 to 100).</summary>
    public static int Accuracy(int strokes, int mistakes) => strokes <= 0 ? 100 : (int)Math.Round(100.0 * Math.Max(0, strokes - mistakes) / strokes);

    /// <summary>Kanji whose writing card is due by the end of today, the soonest first, as many as a day's reviews allow.</summary>
    public static List<WritingItem> Due(Study s)
    {
        var store = s.Store;
        var end = store.DayEnd(store.Today);
        return new WritingStore(store).Cards()
            .Where(c => c.Value.Due is { } due && due < end)
            .OrderBy(c => c.Value.Due)
            .Take(Math.Max(1, store.MostReviews))
            .Select(c => new WritingItem(c.Key, c.Value, false))
            .ToList();
    }

    /// <summary>The day's new kanji to learn by writing them: the plan's new kanji when the course learns by writing, else none.</summary>
    public static List<WritingItem> ToLearn(Study s, TodayPlan? plan = null)
    {
        if (!s.Store.Course().Writes) return [];
        return (plan ?? s.Plan()).NewKanji.Select(i => new WritingItem(i.Key.Item, Card.Fresh, true)).ToList();
    }

    /// <summary>A session: the new kanji first in the course's order, then the reviews shuffled, as the phone does for a course.</summary>
    public static List<WritingItem> Session(Study s, TodayPlan? plan = null, bool includeNew = true)
    {
        var items = includeNew ? ToLearn(s, plan) : [];
        var known = items.Select(i => i.Kanji).ToHashSet();
        items.AddRange(Due(s).Where(i => !known.Contains(i.Kanji)).OrderBy(_ => Random.Shared.Next()));
        return items;
    }

    /// <summary>The writing hint mode the learner chose on the phone: "OnlyNew" (strokes shown for new kanji), "All" or "None".</summary>
    public static string HintMode(UserStore store) =>
        store.Phone.Text("writing_hint_mode") is { } mode && (mode.Equals("All", StringComparison.OrdinalIgnoreCase) || mode.Equals("None", StringComparison.OrdinalIgnoreCase))
            ? (mode.Equals("All", StringComparison.OrdinalIgnoreCase) ? "All" : "None")
            : "OnlyNew";
}

/// <summary>
/// The learner's kanji writing cards, kept the phone's way: a flashcard per kanji in fsrs_card (practice type 0, the
/// kanji as key) and each answer in review_history with the mistakes and the kanji's deck. UserStore's own card
/// view only reads these, so nothing here changes it.
/// </summary>
public sealed class WritingStore(UserStore store)
{
    private PhoneStore Phone => store.Phone;

    /// <summary>The writing card of each kanji written, by the kanji.</summary>
    public Dictionary<string, Card> Cards()
    {
        var cards = new Dictionary<string, Card>();
        foreach (var card in Phone.Cards())
            if (card.Type == PracticeType.KanjiWriting && card.Key.Length == 1 && Japanese.IsKanji(card.Key[0]))
                cards[card.Key] = card.Card;
        return cards;
    }

    /// <summary>The deck a kanji is kept in: the course's deck first, else the lowest; 0 when it is in none.</summary>
    private long DeckOf(string kanji)
    {
        var names = Phone.LetterDecks().ToDictionary(d => d.Id, d => d.Name);
        return Phone.Letters().Where(l => l.Character == kanji)
            .OrderBy(l => names.GetValueOrDefault(l.DeckId, "").StartsWith("JLPT ", StringComparison.Ordinal) ? 0 : 1).ThenBy(l => l.DeckId)
            .Select(l => l.DeckId).DefaultIfEmpty(0).First();
    }

    /// <summary>Saves an answer: the kanji's writing card and a line of history with the mistakes, as the phone does, and marks the data as changed.</summary>
    public void Save(string kanji, Card card, Grade grade, TimeSpan took, int mistakes)
    {
        var deck = DeckOf(kanji);
        var now = card.LastReview ?? DateTimeOffset.Now;
        Phone.Together(() =>
        {
            Phone.Upsert(kanji, PracticeType.KanjiWriting, card);
            Phone.AddReview(new PhoneReview(kanji, PracticeType.KanjiWriting, now.ToUnixTimeMilliseconds(),
                (long)Math.Min(took.TotalMilliseconds, 60_000), (int)grade, mistakes, deck));
        });
        store.CardsChanged();
        Phone.Touch();
    }
}
