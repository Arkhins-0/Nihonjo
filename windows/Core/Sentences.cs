using System.Globalization;
using System.Text.Json.Nodes;

namespace Nihonjo.Core;

/// <summary>
/// The test's first question (漢字読み): a word of the sentence is underlined and its reading is picked
/// from four. [From] to [To] are the pieces of the sentence (its Parts) that make the word.
/// </summary>
public sealed record WordReadingQuestion(int From, int To, string Answer, IReadOnlyList<string> Choices)
{
    public int AnswerIndex => Choices.ToList().IndexOf(Answer);
}

/// <summary>One of the unit's sentences, asked as on the test when one of its words can be asked.</summary>
public sealed record UnitSentence(Sentence Sentence, WordReadingQuestion? Question);

/// <summary>
/// The day's Sentences: a few short example sentences made only of kanji the learner has met, each with
/// one kanji they can read. A couple are for the newest kanji, the rest for kanji learned before, a
/// different few each day. Each is asked as the test's first question: the word with the kanji is
/// underlined and its reading picked from four; then the sentence is read out with its meaning. Done
/// is kept the phone's way (course_progress.sentencesDate), so the phone sees it as done.
/// </summary>
public sealed class SentenceCourse(Study study)
{
    /// <summary>Example sentences in a day's unit.</summary>
    public const int Count = 3;

    /// <summary>Of those, how many are for the newest kanji; the rest are for older ones, different each day.</summary>
    public const int NewestKanji = 2;

    private string TodayText => study.Store.Today.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

    private JsonObject? CourseProgress() => study.Store.Phone.Object("course_progress");

    private static string? Text(JsonNode? node) =>
        node is JsonValue value && value.TryGetValue<string>(out var text) ? text : null;

    private static long Number(JsonNode? node, long fallback) =>
        node is JsonValue value && value.TryGetValue<long>(out var number) ? number : fallback;

    /// <summary>The unit's sentences were read today.</summary>
    public bool DoneToday => Text(CourseProgress()?["sentencesDate"]) == TodayText;

    /// <summary>The unit's sentences were read: they count as done for today. Synced with the account.</summary>
    public void MarkDone()
    {
        var progress = CourseProgress() ?? new JsonObject();
        progress["sentencesDate"] = TodayText;
        study.Store.Phone.SetObject("course_progress", progress, syncs: true);
    }

    /// <summary>The line under "Sentences" on the day's path.</summary>
    public static string Detail(IReadOnlyList<UnitSentence> sentences, bool done) =>
        done ? "Done for today"
        : sentences.Any(s => s.Question != null) ? $"{CountOf(sentences.Count)} · read the underlined word"
        : $"{CountOf(sentences.Count)} with your kanji";

    private static string CountOf(int n) => n == 1 ? "1 sentence" : $"{n} sentences";

    /// <summary>
    /// Today's sentences; none once they are read, unless [again] asks for the same ones once more. Built
    /// from the kanji met so far and today's new kanji; the same all day, before and after the lessons.
    /// </summary>
    public List<UnitSentence> Today(TodayPlan? plan = null, bool again = false)
    {
        if (!again && DoneToday) return [];
        var store = study.Store;
        var progress = CourseProgress();
        // Each "Study more" today moves on to other sentences for the same kanji.
        var round = Text(progress?["extraDate"]) == TodayText ? (int)Number(progress?["extraBatches"], 0) : 0;

        var readable = study.ReadableKanjiNow().Where(k => k.Length > 0).Select(k => k[0]).ToHashSet();
        foreach (var item in (plan ?? study.Plan()).NewKanji)
            if (item.Key.Item.Length > 0) readable.Add(item.Key.Item[0]);

        // Where each kanji comes in its level: the newest is the one taught last.
        var order = study.Course.KanjiOrder(store.Level);
        if (order.Count == 0) order = study.Dictionary.KanjiOfLevel(store.Level);
        var rank = new Dictionary<char, int>();
        for (var i = 0; i < order.Count; i++)
            if (order[i].Length > 0) rank.TryAdd(order[i][0], i);

        var learned = readable.Where(rank.ContainsKey).OrderByDescending(k => rank[k]).ToList();
        var newest = learned.Take(NewestKanji).ToList();
        var older = learned.Skip(NewestKanji).ToList();
        var day = store.Today.DayNumber - 719162; // days since 1970-01-01
        var others = older.Count == 0
            ? new List<char>()
            : Enumerable.Range(0, Math.Min(Count - newest.Count, older.Count))
                .Select(i => older[Mod((day + round) * (Count - NewestKanji) + i, older.Count)]).ToList();

        var picked = new List<UnitSentence>();
        foreach (var kanji in newest.Concat(others).Distinct())
        {
            // Short ones, a different one each day, going round when a kanji has few.
            var fitting = study.Dictionary.SentencesOfKanji(kanji.ToString(), 80)
                .Where(s => s.Text.Length is >= 5 and <= 26 && !HasUnmetKanji(s.Text, readable) && picked.All(p => p.Sentence.Text != s.Text))
                .OrderBy(s => s.Text.Length)
                .ToList();
            if (fitting.Count == 0) continue;
            // Each is asked as on the test. Sentences whose word can't be asked (a reading the dictionary
            // does not agree with) give way to the next that can.
            var start = Mod(day + round, fitting.Count);
            UnitSentence? asked = null;
            foreach (var sentence in Enumerable.Range(0, fitting.Count).Select(i => fitting[(start + i) % fitting.Count]).Take(8))
            {
                var question = AskReading(sentence, kanji);
                if (question == null) continue;
                asked = new UnitSentence(sentence, question);
                break;
            }
            picked.Add(asked ?? new UnitSentence(fitting[start], null));
        }
        return picked;
    }

    private static int Mod(int a, int n) => ((a % n) + n) % n;

    private static bool HasUnmetKanji(string text, HashSet<char> known) => text.Any(c => Japanese.IsKanji(c) && !known.Contains(c));

    // ---- The question

    /// <summary>The word of [sentence] with [kanji] in it, asked for its reading; null when none can be.</summary>
    private WordReadingQuestion? AskReading(Sentence sentence, char kanji)
    {
        var parts = sentence.Parts;
        var index = -1;
        for (var i = 0; i < parts.Count; i++)
            if (parts[i].Text.Contains(kanji) && parts[i].Reading != null)
            {
                index = i;
                break;
            }
        if (index < 0) return null;
        var word = parts[index];
        var reading = word.Reading!;
        var readings = study.Dictionary.KanjiReadings(kanji.ToString());

        // Only a reading the dictionary agrees with is asked: a few sentences carry a wrong one.
        var stems = readings.Select(r => Stem(r.Reading)).ToHashSet();
        bool bound;
        if (word.Text.Length == 1)
        {
            if (!stems.Contains(reading)) return null;
            // A kun reading with kana after it (ふる.い) is asked with them: 古い, as the test underlines.
            bound = readings.Any(r => r.Type == "kun" && r.Reading.Contains('.') && Stem(r.Reading) == reading);
        }
        else
        {
            if (!study.Dictionary.KanaFormsOf(word.Text).Contains(reading)) return null;
            bound = false;
        }
        var next = index + 1 < parts.Count ? parts[index + 1] : null;
        var tail = next != null && bound && next.Reading == null && next.Text.Length is >= 1 and <= 3 && next.Text.All(IsHiragana) ? next : null;
        var suffix = tail?.Text ?? "";
        var to = tail != null ? index + 1 : index;

        var random = new Random(Seed(sentence.Text));
        var wrong = new List<string>();
        // The test's traps: the kanji's other readings, then the reading a sound off.
        if (word.Text.Length == 1) wrong.AddRange(Shuffled(stems.Where(s => s != reading && s.Length > 0), random).Take(1));
        wrong.AddRange(Shuffled(NearReadings(reading), random));
        wrong.AddRange(Shuffled(study.Dictionary.KanaReadingsOfLength(reading.Length, 8).Select(Stem), random));
        var three = wrong.Where(w => w != reading && w.Length > 0).Distinct().Take(3).ToList();
        if (three.Count < 3) return null;
        var answer = reading + suffix;
        return new WordReadingQuestion(index, to, answer, Shuffled(three.Select(w => w + suffix).Append(answer), random));
    }

    /// <summary>A sentence's own seed, so its question reads the same whenever it is asked on a day.</summary>
    private static int Seed(string text)
    {
        var hash = 17;
        foreach (var c in text) hash = unchecked(hash * 31 + c);
        return hash;
    }

    private static List<T> Shuffled<T>(IEnumerable<T> items, Random random)
    {
        var list = items.ToList();
        for (var i = list.Count - 1; i > 0; i--)
        {
            var j = random.Next(i + 1);
            (list[i], list[j]) = (list[j], list[i]);
        }
        return list;
    }

    private static bool IsHiragana(char c) => c is >= 'ぁ' and <= 'ゖ' or 'ー';

    private static string ToHiragana(string text) =>
        new(text.Select(c => c is >= 'ァ' and <= 'ヶ' ? (char)(c - 0x60) : c).ToArray());

    /// <summary>A dictionary reading (かえ.る, -ふる.す, コ) as written over the kanji: かえ, ふる, こ.</summary>
    public static string Stem(string reading)
    {
        var dot = reading.IndexOf('.');
        var head = dot >= 0 ? reading[..dot] : reading;
        return ToHiragana(head.Replace("-", ""));
    }

    private static readonly Dictionary<char, string> Voiced = new()
    {
        ['か'] = "が", ['き'] = "ぎ", ['く'] = "ぐ", ['け'] = "げ", ['こ'] = "ご",
        ['さ'] = "ざ", ['し'] = "じ", ['す'] = "ず", ['せ'] = "ぜ", ['そ'] = "ぞ",
        ['た'] = "だ", ['ち'] = "ぢ", ['つ'] = "づ", ['て'] = "で", ['と'] = "ど",
        ['は'] = "ばぱ", ['ひ'] = "びぴ", ['ふ'] = "ぶぷ", ['へ'] = "べぺ", ['ほ'] = "ぼぽ",
    };

    private static readonly Dictionary<char, char> Unvoiced = Voiced
        .SelectMany(pair => pair.Value.Select(marked => (Marked: marked, Plain: pair.Key)))
        .ToDictionary(x => x.Marked, x => x.Plain);

    private static readonly Dictionary<char, char> Small = new() { ['ゃ'] = 'や', ['ゅ'] = 'ゆ', ['ょ'] = 'よ' };

    private const string ORow = "おこごそぞとどのほぼぽもよょろを";
    private const string URow = "うくぐすずつづぬふぶぷむゆゅる";
    private const string ERow = "えけげせぜてでねへべぺめれ";

    /// <summary>Kana a small っ can come before.</summary>
    private const string Geminates = "かきくけこさしすせそたちつてとぱぴぷぺぽ";

    /// <summary>
    /// Readings a sound away from [reading], the slips the test's wrong answers are made of: a long vowel
    /// added or dropped (こう, こ), a sound voiced or not (か, が), a small っ or ゃゅょ or not.
    /// </summary>
    public static List<string> NearReadings(string reading)
    {
        var found = new List<string>();
        void Add(string text)
        {
            if (!found.Contains(text)) found.Add(text);
        }
        var r = reading;
        for (var i = 0; i < r.Length; i++)
        {
            var c = r[i];
            char? after = i + 1 < r.Length ? r[i + 1] : null;
            // Long vowels.
            if ((ORow.Contains(c) || URow.Contains(c)) && after == 'う') Add(r.Remove(i + 1, 1));
            else if ((ORow.Contains(c) || URow.Contains(c)) && after != 'う' && (after == null || !Small.ContainsKey(after.Value)))
                Add(r[..(i + 1)] + "う" + r[(i + 1)..]);
            if (ERow.Contains(c) && after == 'い') Add(r.Remove(i + 1, 1));
            // Voiced or not.
            if (Voiced.TryGetValue(c, out var marks))
                foreach (var mark in marks) Add(r[..i] + mark + r[(i + 1)..]);
            if (Unvoiced.TryGetValue(c, out var plain)) Add(r[..i] + plain + r[(i + 1)..]);
            // Small っ.
            if (c == 'っ') Add(r.Remove(i, 1));
            else if (i > 0 && Geminates.Contains(c) && r[i - 1] != 'っ' && r[i - 1] != 'ん') Add(r[..i] + "っ" + r[i..]);
            // Small ゃゅょ, written full size.
            if (Small.TryGetValue(c, out var full)) Add(r[..i] + full + r[(i + 1)..]);
            // ん dropped.
            if (c == 'ん' && r.Length > 2) Add(r.Remove(i, 1));
        }
        found.Remove(reading);
        return found.Where(x => x.Length > 0 && x[0] != 'っ' && x[0] != 'ん').ToList();
    }
}
