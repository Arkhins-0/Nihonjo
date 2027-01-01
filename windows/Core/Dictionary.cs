using System.Text.Json;
using Microsoft.Data.Sqlite;

namespace Nihonjo.Core;

public sealed record KanjiInfo(
    string Character,
    IReadOnlyList<string> Meanings,
    IReadOnlyList<string> On,
    IReadOnlyList<string> Kun,
    IReadOnlyList<string> Strokes,
    int? Level,
    IReadOnlyList<WordBrief> Examples);

/// <summary>A word in a list: its dictionary entry, how it is written and read, and a short meaning.</summary>
public sealed record WordBrief(long Id, string? Kanji, string Kana, string Meaning);

public sealed record Sense(IReadOnlyList<string> Glosses, IReadOnlyList<string> PartsOfSpeech);

public sealed record WordInfo(long Id, IReadOnlyList<string> Writings, IReadOnlyList<string> Readings, IReadOnlyList<Sense> Senses);

/// <summary>One piece of a sentence: its text and, over kanji, its reading.</summary>
public sealed record Ruby(string Text, string? Reading);

public sealed record Sentence(long Id, string Text, string Translation, IReadOnlyList<Ruby> Parts);

/// <summary>Reads the dictionary database of the study data: kanji, words, sentences and strokes.</summary>
public sealed class Dictionary : IDisposable
{
    private readonly SqliteConnection _db;

    public Dictionary(string file)
    {
        _db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file, Mode = SqliteOpenMode.ReadOnly }.ToString());
        _db.Open();
    }

    public void Dispose() => _db.Dispose();

    private List<T> Query<T>(string sql, Func<SqliteDataReader, T> row, params (string, object?)[] args)
    {
        using var command = _db.CreateCommand();
        command.CommandText = sql;
        foreach (var (name, value) in args) command.Parameters.AddWithValue(name, value ?? DBNull.Value);
        using var reader = command.ExecuteReader();
        var list = new List<T>();
        while (reader.Read()) list.Add(row(reader));
        return list;
    }

    /// <summary>The kanji of a JLPT level (5 for N5 … 1 for N1), most used first.</summary>
    public List<string> KanjiOfLevel(int level) => Query(
        """
        SELECT c.kanji FROM kanji_classification c LEFT JOIN kanji_data d ON d.kanji = c.kanji
        WHERE c.class = $class ORDER BY d.frequency IS NULL, d.frequency
        """,
        r => r.GetString(0), ("$class", $"n{level}"));

    /// <summary>The JLPT level of each kanji that has one.</summary>
    public Dictionary<string, int> KanjiLevels() => Query(
            "SELECT kanji, class FROM kanji_classification WHERE class IN ('n1','n2','n3','n4','n5')",
            r => (r.GetString(0), int.Parse(r.GetString(1)[1..])))
        .GroupBy(x => x.Item1).ToDictionary(g => g.Key, g => g.Max(x => x.Item2));

    public KanjiInfo? Kanji(string character)
    {
        var meanings = Query("SELECT meaning FROM kanji_meaning WHERE kanji = $k ORDER BY priority", r => r.GetString(0), ("$k", character));
        var readings = Query("SELECT reading_type, reading FROM kanji_reading WHERE kanji = $k", r => (r.GetString(0), r.GetString(1)), ("$k", character));
        var strokes = Query("SELECT stroke_path FROM character_stroke WHERE character = $k ORDER BY stroke_number", r => r.GetString(0), ("$k", character));
        if (meanings.Count == 0 && readings.Count == 0 && strokes.Count == 0) return null;
        var level = Query("SELECT class FROM kanji_classification WHERE kanji = $k AND class IN ('n1','n2','n3','n4','n5')",
            r => int.Parse(r.GetString(0)[1..]), ("$k", character)).DefaultIfEmpty().Max();
        var examples = Query(
                """
                SELECT x.vocab_id, x.kanji, x.kana FROM letter_vocab_example x
                LEFT JOIN vocab_kanji_element e ON e.entry_id = x.vocab_id AND e.reading = x.kanji
                WHERE x.letter = $k ORDER BY e.priority IS NULL, e.priority LIMIT 8
                """,
                r => (r.GetInt64(0), r.IsDBNull(1) ? null : r.GetString(1), r.GetString(2)), ("$k", character))
            .Select(x => new WordBrief(x.Item1, x.Item2, x.Item3, ShortMeaning(x.Item1)))
            .ToList();
        return new KanjiInfo(
            character,
            meanings,
            readings.Where(r => r.Item1 == "on").Select(r => r.Item2).ToList(),
            readings.Where(r => r.Item1 == "kun").Select(r => r.Item2).ToList(),
            strokes,
            level == 0 ? null : level,
            examples);
    }

    /// <summary>The first few English meanings of a word's first sense.</summary>
    public string ShortMeaning(long entryId) => string.Join(", ", Query(
        """
        SELECT g.gloss_text FROM vocab_sense s JOIN vocab_sense_gloss g ON g.sense_id = s.id
        WHERE s.entry_id = $id ORDER BY s.id LIMIT 3
        """,
        r => r.GetString(0), ("$id", entryId)));

    /// <summary>Each JLPT deck word's easiest level: 0 for N5 … 4 for N1, so a learner's words come first.</summary>
    private const string JlptLevel =
        "SELECT jmdict_seq AS entry_id, MIN(CASE deck WHEN 'n5' THEN 0 WHEN 'n4' THEN 1 WHEN 'n3' THEN 2 WHEN 'n2' THEN 3 WHEN 'n1' THEN 4 ELSE 9 END) AS level FROM vocab_deck_card GROUP BY jmdict_seq";

    /// <summary>
    /// Words that start with [text] when it is Japanese, or whose meaning holds it when it is English: a
    /// meaning that is the word itself ("eat", "to eat") first, then one that starts with it, then the rest,
    /// the common words first in each.
    /// </summary>
    public List<WordBrief> Search(string text, int limit = 80)
    {
        text = text.Trim();
        if (text.Length == 0) return [];
        var japanese = text.Any(Japanese.IsJapanese);
        List<long> ids;
        if (japanese)
        {
            var hira = Japanese.ToHiragana(text);
            ids = Query(
                $"""
                SELECT entry_id, MIN(p) FROM (
                    SELECT entry_id, CASE WHEN reading = $t THEN -1 ELSE IFNULL(priority, 99999) END AS p FROM vocab_kanji_element WHERE reading LIKE $like
                    UNION ALL
                    SELECT entry_id, CASE WHEN reading = $h THEN -1 ELSE IFNULL(priority, 99999) END AS p FROM vocab_kana_element WHERE reading LIKE $hlike
                ) x LEFT JOIN ({JlptLevel}) j USING(entry_id)
                GROUP BY entry_id ORDER BY MIN(p) < 0 DESC, MIN(IFNULL(j.level, 9)), MIN(p) LIMIT $limit
                """,
                r => r.GetInt64(0), ("$t", text), ("$like", text + "%"), ("$h", hira), ("$hlike", hira + "%"), ("$limit", limit));
        }
        else ids = SearchEnglish(text, limit);
        return ids.Select(Brief).Where(b => b != null).Select(b => b!).ToList();
    }

    private Dictionary<long, long>? _firstSense;
    private Dictionary<long, int>? _jlpt;
    private Dictionary<long, int>? _priority;

    /// <summary>
    /// English: every meaning that holds the text, ranked in memory. A meaning that is the word itself
    /// ("eat", "to eat") beats one that starts with it, which beats the rest; a word's first meaning beats
    /// its later ones; then the easier JLPT level, then the more common word.
    /// </summary>
    private List<long> SearchEnglish(string text, int limit)
    {
        _firstSense ??= Query("SELECT entry_id, MIN(id) FROM vocab_sense GROUP BY entry_id", r => (r.GetInt64(0), r.GetInt64(1)))
            .ToDictionary(x => x.Item1, x => x.Item2);
        _jlpt ??= Query(
                "SELECT jmdict_seq, MIN(CASE deck WHEN 'n5' THEN 0 WHEN 'n4' THEN 1 WHEN 'n3' THEN 2 WHEN 'n2' THEN 3 WHEN 'n1' THEN 4 ELSE 9 END) FROM vocab_deck_card GROUP BY jmdict_seq",
                r => (r.GetInt64(0), r.GetInt32(1)))
            .ToDictionary(x => x.Item1, x => x.Item2);
        _priority ??= Query(
                "SELECT entry_id, MIN(priority) FROM (SELECT entry_id, priority FROM vocab_kanji_element UNION ALL SELECT entry_id, priority FROM vocab_kana_element) WHERE priority IS NOT NULL GROUP BY entry_id",
                r => (r.GetInt64(0), r.GetInt32(1)))
            .ToDictionary(x => x.Item1, x => x.Item2);

        var hits = Query(
            "SELECT g.sense_id, s.entry_id, g.gloss_text FROM vocab_sense_gloss g JOIN vocab_sense s ON s.id = g.sense_id WHERE g.gloss_text LIKE $any",
            r => (Sense: r.GetInt64(0), Entry: r.GetInt64(1), Gloss: r.GetString(2)),
            ("$any", "%" + text + "%"));
        var t = text.ToLowerInvariant();
        int Tier(string gloss)
        {
            var g = gloss.ToLowerInvariant();
            if (g.StartsWith("to ")) g = g[3..];
            if (g == t) return 0;
            if (g.StartsWith(t + " (")) return 1;
            if (g.StartsWith(t + " ") || g.StartsWith(t + ",") || g.StartsWith(t + ";")) return 2;
            if (g.StartsWith(t)) return 3;
            return g.Contains(" " + t) ? 4 : 5;
        }
        return hits
            .GroupBy(h => h.Entry)
            .Select(g => (
                Entry: g.Key,
                Score: g.Min(h => Tier(h.Gloss) + (_firstSense.GetValueOrDefault(h.Entry) == h.Sense ? 0 : 6)),
                Level: _jlpt.GetValueOrDefault(g.Key, 9),
                Common: _priority.GetValueOrDefault(g.Key, 99999)))
            .OrderBy(x => x.Score).ThenBy(x => x.Level).ThenBy(x => x.Common)
            .Take(limit)
            .Select(x => x.Entry)
            .ToList();
    }

    public WordBrief? Brief(long id)
    {
        var info = Word(id);
        if (info == null) return null;
        return new WordBrief(id, info.Writings.FirstOrDefault(), info.Readings.FirstOrDefault() ?? "",
            string.Join(", ", info.Senses.FirstOrDefault()?.Glosses.Take(3) ?? []));
    }

    public WordInfo? Word(long id)
    {
        var writings = Query("SELECT reading FROM vocab_kanji_element WHERE entry_id = $id ORDER BY priority IS NULL, priority, element_id", r => r.GetString(0), ("$id", id));
        var readings = Query("SELECT reading FROM vocab_kana_element WHERE entry_id = $id ORDER BY priority IS NULL, priority, element_id", r => r.GetString(0), ("$id", id));
        if (readings.Count == 0) return null;
        var senseIds = Query("SELECT id FROM vocab_sense WHERE entry_id = $id ORDER BY id", r => r.GetInt64(0), ("$id", id));
        var senses = senseIds.Select(s => new Sense(
                Query("SELECT gloss_text FROM vocab_sense_gloss WHERE sense_id = $s", r => r.GetString(0), ("$s", s)),
                Query("SELECT part_of_speech FROM vocab_sense_part_of_speech WHERE sense_id = $s", r => r.GetString(0), ("$s", s))))
            .Where(s => s.Glosses.Count > 0)
            .ToList();
        return new WordInfo(id, writings, readings, senses);
    }

    /// <summary>The words of a JLPT vocabulary deck (5 for N5 … 1 for N1), in the deck's order.</summary>
    public List<WordBrief> DeckWords(int level) => Query(
        "SELECT jmdict_seq, kanji, kana, IFNULL(definition, '') FROM vocab_deck_card WHERE deck = $d ORDER BY rowid",
        r => new WordBrief(r.GetInt64(0), r.IsDBNull(1) ? null : r.GetString(1), r.GetString(2), r.GetString(3)),
        ("$d", $"n{level}"));

    /// <summary>Example sentences holding [text], the best rated first.</summary>
    public List<Sentence> SentencesWith(string text, int limit = 6) => Query(
        "SELECT tatoeba_id, sentence, translation, furigana FROM sentence WHERE sentence LIKE $t ORDER BY LENGTH(sentence) > 40, score DESC LIMIT $limit",
        r => new Sentence(r.GetInt64(0), r.GetString(1), r.GetString(2), ParseRuby(r.IsDBNull(3) ? null : r.GetString(3), r.GetString(1))),
        ("$t", "%" + text + "%"), ("$limit", limit));

    private static List<Ruby> ParseRuby(string? json, string plain)
    {
        if (string.IsNullOrEmpty(json)) return [new Ruby(plain, null)];
        try
        {
            using var doc = JsonDocument.Parse(json);
            return doc.RootElement.EnumerateArray()
                .Select(p => new Ruby(p.GetProperty("t").GetString() ?? "", p.TryGetProperty("a", out var a) ? a.GetString() : null))
                .ToList();
        }
        catch
        {
            return [new Ruby(plain, null)];
        }
    }
}

/// <summary>Small helpers for Japanese text.</summary>
public static class Japanese
{
    public static bool IsKanji(char c) => c is >= '\u4E00' and <= '\u9FFF' or >= '\u3400' and <= '\u4DBF' or '々';

    public static bool IsKana(char c) => c is >= '\u3040' and <= '\u30FF';

    public static bool IsJapanese(char c) => IsKanji(c) || IsKana(c) || c is >= '\uFF00' and <= '\uFFEF';

    /// <summary>Katakana to hiragana, so either finds a word.</summary>
    public static string ToHiragana(string text) =>
        new(text.Select(c => c is >= '\u30A1' and <= '\u30F6' ? (char)(c - 0x60) : c).ToArray());

    /// <summary>Course text "私[わたし]は" as pieces with their readings: the run of kanji before [ ] takes the reading.</summary>
    public static List<Ruby> ParseMarkup(string markup)
    {
        var parts = new List<Ruby>();
        var plain = new System.Text.StringBuilder();
        var i = 0;
        while (i < markup.Length)
        {
            var c = markup[i];
            if (c == '[')
            {
                var end = markup.IndexOf(']', i);
                var start = plain.Length;
                while (start > 0 && (IsKanji(plain[start - 1]) || char.IsDigit(plain[start - 1]))) start--;
                if (end > i && start < plain.Length)
                {
                    var baseText = plain.ToString(start, plain.Length - start);
                    plain.Length = start;
                    if (plain.Length > 0) parts.Add(new Ruby(plain.ToString(), null));
                    plain.Clear();
                    parts.Add(new Ruby(baseText, markup[(i + 1)..end]));
                    i = end + 1;
                    continue;
                }
            }
            plain.Append(c);
            i++;
        }
        if (plain.Length > 0) parts.Add(new Ruby(plain.ToString(), null));
        return parts;
    }

    /// <summary>Course text with its readings taken out: "私[わたし]は" as "私は".</summary>
    public static string Plain(string markup) => string.Concat(ParseMarkup(markup).Select(p => p.Text));
}
