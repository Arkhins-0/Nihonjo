namespace Nihonjo.Core;

/// <summary>One thing to study: a card, and whether it is met for the first time (taught before it is asked).</summary>
public sealed record StudyItem(CardKey Key, Card Card, bool IsNew);

/// <summary>Today's study, worked out from the cards and the settings.</summary>
public sealed record TodayPlan(
    IReadOnlyList<StudyItem> Due,
    IReadOnlyList<StudyItem> NewKanji,
    IReadOnlyList<StudyItem> NewWords,
    int DueLater,
    int KanjiLearned,
    int KanjiInLevel,
    int WordsLearned,
    int WordsInLevel)
{
    public int Total => Due.Count + NewKanji.Count + NewWords.Count;
}

/// <summary>
/// Plans the day the way the phone's course does, in short: reviews that are due, then a few new kanji
/// in the course's order, then new words of the level whose kanji are all learned already. A word with a
/// kanji not learned yet waits, so every word is met with kanji the learner can read.
/// </summary>
public sealed class Study(Dictionary dictionary, Course course, UserStore store)
{
    public Dictionary Dictionary { get; } = dictionary;
    public Course Course { get; } = course;
    public UserStore Store { get; } = store;

    /// <summary>The most reviews a day; the rest wait for tomorrow, so a day away never becomes a wall.</summary>
    public const int MostReviews = 150;

    public TodayPlan Plan()
    {
        var level = Store.Level;
        var today = Store.Today;
        var end = Store.DayEnd(today);
        var cards = Store.Cards();

        var dueAll = cards.Where(c => c.Value.Due is { } due && due < end)
            .OrderBy(c => c.Value.Due)
            .Select(c => new StudyItem(c.Key, c.Value, false))
            .ToList();
        var due = dueAll.Take(MostReviews).ToList();

        var learnedKanji = cards.Keys.Where(k => k.Kind == ItemKind.Kanji).Select(k => k.Item).ToHashSet();
        var order = Course.KanjiOrder(level);
        if (order.Count == 0) order = Dictionary.KanjiOfLevel(level);
        var kanjiLeft = Math.Max(0, Store.NewKanjiPerDay - Store.StartedOn(today, ItemKind.Kanji));
        var newKanji = order.Where(k => !learnedKanji.Contains(k)).Take(kanjiLeft)
            .Select(k => new StudyItem(new CardKey(ItemKind.Kanji, k), Card.Fresh, true))
            .ToList();

        // Words: met once every kanji in them is learned (today's new kanji count, as they come first).
        var readable = learnedKanji.Concat(newKanji.Select(k => k.Key.Item)).ToHashSet();
        var deck = Dictionary.DeckWords(level);
        var learnedWords = cards.Keys.Where(k => k.Kind == ItemKind.Word).Select(k => k.Item).ToHashSet();
        var wordsLeft = Math.Max(0, Store.NewWordsPerDay - Store.StartedOn(today, ItemKind.Word));
        var newWords = deck
            .Where(w => !learnedWords.Contains(w.Id.ToString()))
            .Where(w => (w.Kanji ?? "").Where(Japanese.IsKanji).All(c => readable.Contains(c.ToString())))
            .Take(wordsLeft)
            .Select(w => new StudyItem(new CardKey(ItemKind.Word, w.Id.ToString()), Card.Fresh, true))
            .ToList();

        return new TodayPlan(
            due, newKanji, newWords,
            DueLater: dueAll.Count - due.Count,
            KanjiLearned: order.Count(learnedKanji.Contains),
            KanjiInLevel: order.Count,
            WordsLearned: deck.Count(w => learnedWords.Contains(w.Id.ToString())),
            WordsInLevel: deck.Count);
    }

    /// <summary>Reviews due on each of the next [days] study days, today first (anything overdue counts as today).</summary>
    public List<int> Forecast(int days)
    {
        var today = Store.Today;
        var counts = new int[days];
        foreach (var card in Store.Cards().Values)
        {
            if (card.Due is not { } due) continue;
            var offset = Math.Max(0, Store.StudyDay(due).DayNumber - today.DayNumber);
            if (offset < days) counts[offset]++;
        }
        return counts.ToList();
    }

    /// <summary>How many cards are in each memory band a month from now: strong, good, fading, weak.</summary>
    public (int Strong, int Good, int Fading, int Weak) Memory()
    {
        var later = DateTimeOffset.Now.AddDays(30);
        int strong = 0, good = 0, fading = 0, weak = 0;
        foreach (var card in Store.Cards().Values)
        {
            if (Fsrs.Retrievability(card, later) is not { } r) continue;
            var p = (int)Math.Round(r * 100);
            if (p >= 90) strong++;
            else if (p >= 75) good++;
            else if (p >= 50) fading++;
            else weak++;
        }
        return (strong, good, fading, weak);
    }
}
