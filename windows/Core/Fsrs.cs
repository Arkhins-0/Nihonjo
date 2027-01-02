namespace Nihonjo.Core;

public enum CardState { New = 0, Learning = 1, Review = 2, Relearning = 3 }

public enum Grade { Again = 1, Hard = 2, Good = 3, Easy = 4 }

/// <summary>A card's memory: the same fields and meaning as the phone app's FSRS card.</summary>
public sealed record Card(
    CardState State,
    double Stability,
    double Difficulty,
    TimeSpan Interval,
    DateTimeOffset? LastReview,
    int Reps,
    int Lapses)
{
    public static Card Fresh => new(CardState.New, 0, 0, TimeSpan.Zero, null, 0, 0);

    /// <summary>
    /// A card never answered, for something already learned another way (a word on its lesson card, a
    /// kanji written in its lesson): it skips the first step a minute away, so Good sends it to another day.
    /// </summary>
    public static Card Started => Fresh with { State = CardState.Learning };

    public DateTimeOffset? Due => LastReview is { } last ? last + Interval : null;
}

/// <summary>
/// FSRS-5, as the phone app schedules (core/srs/fsrs in the Kotlin app): the same weights, steps and
/// rules, so a card is spaced out the same way on Windows and on the phone.
/// </summary>
public static class Fsrs
{
    private static readonly double[] W =
    [
        0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192, 1.01925,
        1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621
    ];

    private const double Factor = 19.0 / 81;
    private const double Decay = -0.5;
    private const double Retention = 0.9;
    private static readonly TimeSpan MaxInterval = TimeSpan.FromDays(355);
    private const double MinStability = 0.01;

    /// <summary>The chance (0 to 1) the card is still remembered at [now]; null before its first review.</summary>
    public static double? Retrievability(Card card, DateTimeOffset now)
    {
        if (card.LastReview is not { } last || card.Stability <= 0) return null;
        var days = Math.Max(0, (now - last).TotalDays);
        return Math.Pow(1 + Factor * days / card.Stability, Decay);
    }

    /// <summary>The card after each of the four answers given at [now].</summary>
    public static Dictionary<Grade, Card> Schedule(Card card, DateTimeOffset now)
    {
        Card Next(CardState state, Grade grade, TimeSpan? interval = null, bool lapse = false)
        {
            var (difficulty, stability) = Updated(card, grade, now);
            return new Card(state, stability, difficulty, interval ?? NextInterval(stability), now, card.Reps + 1,
                lapse ? card.Lapses + 1 : card.Lapses);
        }

        var result = new Dictionary<Grade, Card>();
        switch (card.State)
        {
            case CardState.New:
                result[Grade.Again] = Next(CardState.Learning, Grade.Again, TimeSpan.FromMinutes(1));
                result[Grade.Hard] = Next(CardState.Learning, Grade.Hard, TimeSpan.FromMinutes(5));
                result[Grade.Good] = Next(CardState.Learning, Grade.Good, TimeSpan.FromMinutes(10));
                result[Grade.Easy] = Next(CardState.Review, Grade.Easy);
                break;
            case CardState.Learning:
            case CardState.Relearning:
            {
                result[Grade.Again] = Next(card.State, Grade.Again, TimeSpan.FromMinutes(5));
                result[Grade.Hard] = Next(card.State, Grade.Hard, TimeSpan.FromMinutes(10));
                var good = Next(CardState.Review, Grade.Good);
                result[Grade.Good] = good;
                var easy = Next(CardState.Review, Grade.Easy);
                result[Grade.Easy] = easy with { Interval = Max(easy.Interval, good.Interval + TimeSpan.FromDays(1)) };
                break;
            }
            default:
            {
                // A lapse is a review forgotten: only Again counts as one.
                result[Grade.Again] = Next(CardState.Relearning, Grade.Again, TimeSpan.FromMinutes(5), lapse: true);
                var hard = Next(CardState.Review, Grade.Hard);
                var good = Next(CardState.Review, Grade.Good);
                var easy = Next(CardState.Review, Grade.Easy);
                var hardInterval = Min(hard.Interval, good.Interval);
                var goodInterval = Max(good.Interval, hardInterval + TimeSpan.FromDays(1));
                var easyInterval = Max(easy.Interval, goodInterval + TimeSpan.FromDays(1));
                result[Grade.Hard] = hard with { Interval = hardInterval };
                result[Grade.Good] = good with { Interval = goodInterval };
                result[Grade.Easy] = easy with { Interval = easyInterval };
                break;
            }
        }
        return result;
    }

    private static TimeSpan Min(TimeSpan a, TimeSpan b) => a < b ? a : b;

    private static TimeSpan Max(TimeSpan a, TimeSpan b) => a > b ? a : b;

    private static (double Difficulty, double Stability) Updated(Card card, Grade grade, DateTimeOffset now)
    {
        if (card.State == CardState.New || card.LastReview is null)
            return (InitialDifficulty(grade), W[(int)grade - 1]);

        var difficulty = NextDifficulty(card.Difficulty, grade);
        var elapsed = card.State is CardState.Learning or CardState.Relearning ? card.Interval : now - card.LastReview.Value;
        var r = Math.Pow(1 + Factor * elapsed.TotalDays / card.Stability, Decay);
        var stability = card.State switch
        {
            CardState.Learning or CardState.Relearning => card.Stability * Math.Exp(W[17] * ((int)grade - 3 + W[18])),
            _ when grade == Grade.Again => W[11] * Math.Pow(card.Difficulty, -W[12]) * (Math.Pow(card.Stability + 1, W[13]) - 1) * Math.Exp(W[14] * (1 - r)),
            _ => Recall(card.Difficulty, card.Stability, r, grade),
        };
        return (difficulty, Math.Max(stability, MinStability));
    }

    private static double Recall(double difficulty, double stability, double r, Grade grade)
    {
        var multiplier = grade switch { Grade.Hard => W[15], Grade.Easy => W[16], _ => 1.0 };
        return stability * (Math.Exp(W[8]) * (11 - difficulty) * Math.Pow(stability, -W[9]) * (Math.Exp(W[10] * (1 - r)) - 1) * multiplier + 1);
    }

    private static TimeSpan NextInterval(double stability)
    {
        var days = 9 * stability * (1 / Retention - 1);
        if (double.IsNaN(days)) return MaxInterval;
        var rounded = TimeSpan.FromDays(Math.Round(days));
        return rounded < TimeSpan.FromDays(1) ? TimeSpan.FromDays(1) : rounded > MaxInterval ? MaxInterval : rounded;
    }

    private static double InitialDifficulty(Grade grade) => Math.Clamp(W[4] - Math.Exp(W[5] * ((int)grade - 1)) + 1, 1, 10);

    private static double NextDifficulty(double difficulty, Grade grade)
    {
        var delta = -W[6] * ((int)grade - 3);
        var next = difficulty + (10.0 - difficulty) * delta / 9.0;
        return Math.Clamp(W[7] * InitialDifficulty(Grade.Easy) + (1 - W[7]) * next, 1, 10);
    }

    /// <summary>"10 min", "3 d", "2 mo": how long until a card comes back.</summary>
    public static string Label(TimeSpan interval) => interval.TotalMinutes < 60
        ? $"{Math.Max(1, (int)Math.Round(interval.TotalMinutes))} min"
        : interval.TotalHours < 24 ? $"{(int)Math.Round(interval.TotalHours)} h"
        : interval.TotalDays < 31 ? $"{(int)Math.Round(interval.TotalDays)} d"
        : interval.TotalDays < 365 ? $"{interval.TotalDays / 30:0.#} mo"
        : $"{interval.TotalDays / 365:0.#} y";
}
