using System.Text.Json.Nodes;

namespace Nihonjo.Core;

/// <summary>One kana to study: its card, whether it is met for the first time, and the deck it is kept in.</summary>
public sealed record KanaItem(KanaInfo Info, Card Card, bool IsNew);

/// <summary>Today's kana: new ones (taught first), those due, and how far the kana stage has come.</summary>
public sealed record KanaToday(IReadOnlyList<KanaItem> New, IReadOnlyList<KanaItem> Due, int Started, int Total)
{
    /// <summary>Some kana are still not started.</summary>
    public bool Unfinished => Started < Total;
}

/// <summary>
/// The learner's kana cards, kept the phone's way: a hiragana and a katakana deck of 80 kana each (the
/// decks "Hiragana" and "Katakana", which the course's kana stage names in its kanaDeckIds), a flashcard per
/// kana in fsrs_card (practice type 1, the letter reading card, keyed by the kana itself) and each answer in
/// review_history with its deck. A kana written on the phone (type 0) counts as started and comes to its
/// first flashcard from the next day. UserStore's own card view leaves kana out, so nothing here changes it.
/// </summary>
public sealed class KanaStore(UserStore store)
{
    /// <summary>New kana a day in the kana stage (the phone's KanaPerDay).</summary>
    public const int PerDay = 20;

    private PhoneStore Phone => store.Phone;

    // ---- The course's kana stage

    /// <summary>The course started with a kana stage (CourseSettings.kanaFirst): new kanji wait until every kana is started.</summary>
    public bool KanaFirst => Phone.Object("course_settings")?["kanaFirst"] is JsonValue value && value.TryGetValue<bool>(out var on) && on;

    /// <summary>The kana decks the course names, hiragana first; empty when it names none.</summary>
    private List<long> CourseDecks()
    {
        var ids = new List<long>();
        if (Phone.Object("course_settings")?["kanaDeckIds"] is JsonArray array)
            foreach (var id in array)
                if (id is JsonValue value && value.TryGetValue<long>(out var number)) ids.Add(number);
        return ids;
    }

    /// <summary>Still in the kana stage: the course starts with kana and some are not started.</summary>
    public bool InStage() => KanaFirst && Read().Started.Count < KanaData.Hiragana.Count + KanaData.Katakana.Count;

    // ---- What is studied

    private sealed record Cards(Dictionary<string, Card> Reading, HashSet<string> Written)
    {
        public HashSet<string> Started { get; } = [.. Reading.Keys, .. Written];
    }

    private Cards Read()
    {
        var reading = new Dictionary<string, Card>();
        var written = new HashSet<string>();
        foreach (var card in Phone.Cards())
        {
            if (!KanaData.IsKana(card.Key)) continue;
            if (card.Type == PracticeType.KanjiReading) reading[card.Key] = card.Card;
            else if (card.Type == PracticeType.KanjiWriting) written.Add(card.Key);
        }
        return new Cards(reading, written);
    }

    /// <summary>The memory card of each kana studied, by the kana.</summary>
    public Dictionary<string, Card> CardsOf() => Read().Reading;

    /// <summary>The kana already started (answered, or written on the phone).</summary>
    public HashSet<string> Started() => Read().Started;

    /// <summary>How many kana were started on a study day.</summary>
    public int StartedOn(DateOnly day)
    {
        long from = store.DayStart(day).ToUnixTimeMilliseconds(), to = store.DayEnd(day).ToUnixTimeMilliseconds();
        return Phone.FirstReviews().Count(f => KanaData.IsKana(f.Key.Key) && f.Key.Type == PracticeType.KanjiReading && f.Value >= from && f.Value < to);
    }

    /// <summary>
    /// Today's kana: the kana not started yet, hiragana first in the decks' order, up to a day's share
    /// ([PerDay] less those started today); and the flashcards due, the soonest first.
    /// </summary>
    public KanaToday Today()
    {
        var cards = Read();
        var today = store.Today;
        var end = store.DayEnd(today);
        var all = KanaData.Hiragana.Concat(KanaData.Katakana).ToList();

        var left = Math.Max(0, PerDay - StartedOn(today));
        var fresh = all.Where(k => !cards.Started.Contains(k.Kana)).Take(left)
            .Select(k => new KanaItem(k, Card.Fresh, true)).ToList();

        var due = cards.Reading.Where(c => c.Value.Due is { } at && at < end)
            .OrderBy(c => c.Value.Due)
            .Select(c => new KanaItem(KanaData.Find(c.Key)!, c.Value, false))
            .ToList();
        // A kana written on the phone comes to its first flashcard from the day after.
        var first = Phone.FirstReviews();
        foreach (var kana in cards.Written.Where(k => !cards.Reading.ContainsKey(k)))
            if (first.TryGetValue((kana, PracticeType.KanjiWriting), out var at) && store.StudyDay(DateTimeOffset.FromUnixTimeMilliseconds(at)) < today)
                due.Add(new KanaItem(KanaData.Find(kana)!, Card.Started, false));
        return new KanaToday(fresh, due.Take(Math.Max(1, store.MostReviews)).ToList(), cards.Started.Count, all.Count);
    }

    // ---- Decks

    /// <summary>The deck a script's kana are kept in: the course's, else the one named for it, else 0 when there is none yet.</summary>
    private long DeckOf(KanaScript script)
    {
        var decks = Phone.LetterDecks();
        var course = CourseDecks();
        if (course.Count == 2 && decks.Any(d => d.Id == course[(int)script])) return course[(int)script];
        var name = script == KanaScript.Hiragana ? "Hiragana" : "Katakana";
        return decks.Where(d => d.Name == name).Select(d => d.Id).DefaultIfEmpty(0).Min();
    }

    /// <summary>The deck of [script], made with all 80 kana when the phone's course has not made it.</summary>
    private long EnsureDeck(KanaScript script)
    {
        if (DeckOf(script) is var found and > 0) return found;
        return Phone.CreateLetterDeck(script == KanaScript.Hiragana ? "Hiragana" : "Katakana", KanaData.Of(script).Select(k => k.Kana));
    }

    // ---- Answers

    /// <summary>Saves an answer: the kana's flashcard and a line in the review history, as the phone does, and marks the data as changed.</summary>
    public void Save(KanaInfo kana, Card card, Grade grade, TimeSpan took)
    {
        var deck = EnsureDeck(kana.Script);
        var now = card.LastReview ?? DateTimeOffset.Now;
        Phone.Together(() =>
        {
            Phone.Upsert(kana.Kana, PracticeType.KanjiReading, card);
            Phone.AddReview(new PhoneReview(kana.Kana, PracticeType.KanjiReading, now.ToUnixTimeMilliseconds(),
                (long)Math.Min(took.TotalMilliseconds, 60_000), (int)grade, grade == Grade.Again ? 1 : 0, deck));
        });
        store.CardsChanged();
        Phone.Touch();
    }
}
