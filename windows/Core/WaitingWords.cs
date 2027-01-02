using System.Text.Json.Nodes;

namespace Nihonjo.Core;

/// <summary>A learned course word still in kana: <see cref="Missing"/> are the kanji of it not learned yet.</summary>
public sealed record WaitingWord(long WordId, string Kanji, string Kana, string Meaning, List<char> Missing);

/// <summary>
/// A kanji not learned yet, and the learned words waiting for it. <see cref="Opens"/> of them need only this
/// kanji: learning it turns them to kanji and sends them to the word quiz.
/// </summary>
public sealed record WaitingKanji(char Kanji, string Meaning, int? Level, bool CanLearn, List<WaitingWord> Words, int Opens);

public sealed record WaitingReport(List<WaitingWord> Words, List<WaitingKanji> Kanji);

/// <summary>
/// The words learned in kana that wait for a kanji, and the kanji they wait for: the page behind "Waiting for
/// kanji" on Progress. A course word with a kanji not learned yet is taught and asked in kana, and stays out of
/// the word quiz until every kanji of it is learned.
/// </summary>
public static class WaitingWords
{
    /// <summary>The learned words of the course's decks written with a kanji not learned yet, and not marked as known.</summary>
    public static List<WaitingWord> Words(Study study)
    {
        var store = study.Store;
        var course = store.Phone.Object("course_settings");
        if (course == null || course["vocabDeckIds"] is not JsonObject decks) return [];
        var courseDecks = new HashSet<long>();
        foreach (var (_, node) in decks)
            if (node is JsonValue value && value.TryGetValue<long>(out var id)) courseDecks.Add(id);

        var marked = new HashSet<long>();
        if (store.Phone.Object("known_items")?["wordCards"] is JsonArray cards)
            foreach (var card in cards)
                if (card is JsonValue value && value.TryGetValue<long>(out var id)) marked.Add(id);

        var known = study.ReadableKanjiNow();
        var list = new List<WaitingWord>();
        foreach (var key in store.Cards().Keys)
        {
            if (key.Kind != ItemKind.Word || !long.TryParse(key.Item, out var wordId)) continue;
            if (store.DeckEntry(wordId) is not { } entry || !courseDecks.Contains(entry.DeckId) || marked.Contains(entry.Id)) continue;
            if (string.IsNullOrEmpty(entry.Kanji)) continue;
            var missing = CoursePlanner.MissingKanji(entry.Kanji, known);
            if (missing.Count == 0) continue;
            list.Add(new WaitingWord(wordId, entry.Kanji, entry.Kana, entry.Meaning ?? "", missing));
        }
        return list;
    }

    /// <summary>How many learned words wait, and for how many kanji: the line on Progress.</summary>
    public static (int Words, int Kanji) Count(Study study)
    {
        var words = Words(study);
        return (words.Count, words.SelectMany(w => w.Missing).Distinct().Count());
    }

    /// <summary>The kanji the words wait for: most words first, then most opened alone, then in order.</summary>
    public static WaitingReport Report(Study study)
    {
        var words = Words(study);
        if (words.Count == 0) return new WaitingReport([], []);
        var opened = CoursePlanner.WordsOpenedBy(words.Select(w => w.Kanji), study.ReadableKanjiNow());

        // Where the course teaches each kanji, and whether its level is reached.
        var settings = study.Store.Course();
        var current = study.Plan().Course?.CurrentLevel;
        var levelOf = new Dictionary<char, int>();
        foreach (var level in settings.Levels)
            foreach (var kanji in study.KanjiOf(level))
                if (kanji.Length == 1) levelOf.TryAdd(kanji[0], level);

        var list = words.SelectMany(w => w.Missing.Select(c => (Kanji: c, Word: w)))
            .GroupBy(p => p.Kanji, p => p.Word)
            .Select(g =>
            {
                var place = levelOf.TryGetValue(g.Key, out var level) ? (int?)level : null;
                var meanings = study.Dictionary.Kanji(g.Key.ToString())?.Meanings.Take(3) ?? [];
                return new WaitingKanji(
                    g.Key,
                    string.Join(", ", meanings),
                    place,
                    // A level is reached once the course is at it or past it (N5 is level 5, the first).
                    place != null && current != null && place >= current,
                    // Those it opens by itself first, then the shortest words.
                    g.OrderBy(w => w.Missing.Count).ThenBy(w => w.Kana.Length).ToList(),
                    opened.GetValueOrDefault(g.Key));
            })
            .OrderByDescending(k => k.Words.Count).ThenByDescending(k => k.Opens).ThenBy(k => k.Kanji)
            .ToList();
        return new WaitingReport(words, list);
    }
}
