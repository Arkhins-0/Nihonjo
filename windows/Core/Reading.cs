using System.Globalization;
using System.Runtime.CompilerServices;
using System.Text.Json;
using System.Text.Json.Nodes;

namespace Nihonjo.Core;

/// <summary>A word a reading passage teaches: as written, its reading and a short meaning.</summary>
public sealed class ReadingVocab
{
    public string Word { get; init; } = "";
    public string Reading { get; init; } = "";
    public string Meaning { get; init; } = "";
}

/// <summary>A question on a passage: the text, the choices, the right one, and why (in English, with Japanese quoted).</summary>
public sealed class ReadingQuestion
{
    public string Question { get; init; } = "";
    public List<string> Choices { get; init; } = [];
    public int Answer { get; init; }
    public string Explanation { get; init; } = "";

    /// <summary>Why each choice is right or not, in the order of the choices.</summary>
    public List<string> Reasons { get; init; } = [];
}

/// <summary>
/// A reading passage of the course (course/reading_nX.json). Text and questions are furigana markup
/// (私[わたし]は). Kind: short, medium, long, notice, opinion, compare, text-grammar.
/// </summary>
public sealed class ReadingPassage
{
    public string Id { get; init; } = "";
    public string Title { get; init; } = "";
    public string Kind { get; init; } = "short";
    public string Text { get; init; } = "";
    public string Translation { get; init; } = "";
    public List<ReadingVocab> Vocab { get; init; } = [];
    public List<ReadingQuestion> Questions { get; init; } = [];

    /// <summary>The JLPT level of the passage (5 for N5 … 1 for N1), set when it is read from its file.</summary>
    public int Level { get; set; }
}

/// <summary>A passage on the reading list: its best score, what it waits for, and how many of its words are new.</summary>
public sealed record ReadingItem(ReadingPassage Passage, int? Best, string? Locked, int? NewWords);

/// <summary>How far a level's reading is: passages read of all, and the average of the best scores in percent.</summary>
public sealed record ReadingProgress(int Level, int Done, int Total, int AveragePercent)
{
    public double Fraction => Total > 0 ? (double)Done / Total : 0;
}

/// <summary>
/// Reading on today's path: the passage to read next, whether the day's passages are read, and what the
/// rest wait for. Worked out as the phone's course does.
/// </summary>
public sealed record ReadingToday(
    int Level,
    ReadingPassage? Next,
    int? KanjiToGo,
    int ReadsToday,
    int Goal,
    int Total,
    IReadOnlyDictionary<string, int> PassageKanjiToGo)
{
    /// <summary>The day's passages are read.</summary>
    public bool Done => ReadsToday >= Goal;

    public int Left => Math.Max(0, Goal - ReadsToday);

    /// <summary>There is a passage to read now.</summary>
    public bool HasWork => !Done && Next != null;

    /// <summary>The passage is held back until more kanji are learned.</summary>
    public bool Locked => !Done && KanjiToGo != null;

    /// <summary>Whether the course has any reading in the levels it teaches.</summary>
    public bool Any => Total > 0;

    /// <summary>The line under "Reading" on the day's path, as the phone words it.</summary>
    public string Detail
    {
        get
        {
            if (Done) return "Done for today";
            if (KanjiToGo is { } n) return ReadingCourse.WaitsFor(n);
            if (Next == null) return "All passages read";
            var title = Japanese.Plain(Next.Title);
            return Left > 1 ? $"{Left} passages today · N{Next.Level} · {title}" : $"N{Next.Level} · {title}";
        }
    }
}

/// <summary>
/// The course's reading passages: reads them from the course data, chooses the day's passage, and keeps
/// the scores the phone's way (course_progress.readingScores and the counters beside it), so a passage
/// read here counts as read on the phone and the other way round.
/// </summary>
public sealed class ReadingCourse(Study study)
{
    private static readonly JsonSerializerOptions Json = new() { PropertyNameCaseInsensitive = true };
    private static readonly ConditionalWeakTable<Course, Dictionary<int, List<ReadingPassage>>> Cache = new();

    /// <summary>A passage opens once this share of its kanji (each counted every time it is written) is met.</summary>
    public const double ReadableShare = 0.95;

    /// <summary>Passages a day, on top of the level's own, read from levels already learned.</summary>
    public const int CatchUpPerDay = 2;

    private sealed class ReadingFile
    {
        public List<ReadingPassage> Passages { get; init; } = [];
    }

    private Study S => study;

    private string TodayText => S.Store.Today.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

    // ---- The files

    /// <summary>The passages of a level (5 for N5 … 1 for N1), in the file's order.</summary>
    public List<ReadingPassage> Passages(int level)
    {
        var cache = Cache.GetOrCreateValue(S.Course);
        lock (cache)
        {
            if (cache.TryGetValue(level, out var cached)) return cached;
            var list = new List<ReadingPassage>();
            try
            {
                if (S.Course.File($"course/reading_n{level}.json") is { } text)
                    list = JsonSerializer.Deserialize<ReadingFile>(text, Json)?.Passages ?? [];
                foreach (var passage in list) passage.Level = level;
            }
            catch (Exception e)
            {
                Log.Write($"reading n{level}: {e.Message}");
            }
            cache[level] = list;
            return list;
        }
    }

    /// <summary>A passage by its id ("n5-r01"; the level is in the id).</summary>
    public ReadingPassage? Find(string id) =>
        id.Length > 1 && char.IsDigit(id[1]) ? Passages(id[1] - '0').FirstOrDefault(p => p.Id == id) : null;

    /// <summary>The levels the course teaches, easiest (N5) first.</summary>
    public List<int> CourseLevels()
    {
        var settings = S.Store.Phone.Object("course_settings");
        var start = (int)Math.Clamp(Number(settings?["startLevel"], 5), 1, 5);
        var target = (int)Math.Clamp(Number(settings?["targetLevel"], S.Store.Level), 1, 5);
        if (target > start) target = start;
        return Enumerable.Range(target, start - target + 1).Reverse().ToList();
    }

    public static string KindLabel(string kind) => kind switch
    {
        "short" => "Short passage",
        "medium" => "Medium passage",
        "long" => "Long passage",
        "notice" => "Information retrieval",
        "opinion" => "Author's argument",
        "compare" => "Comparing two texts",
        "text-grammar" => "Text grammar",
        _ => kind,
    };

    public static string WaitsFor(int kanjiToGo) => kanjiToGo == 1 ? "Opens after 1 more kanji" : $"Opens after {kanjiToGo} more kanji";

    // ---- What the phone keeps (course_progress in the synced settings)

    private static long Number(JsonNode? node, long fallback) =>
        node is JsonValue value && value.TryGetValue<long>(out var number) ? number : fallback;

    private static string? Text(JsonNode? node) =>
        node is JsonValue value && value.TryGetValue<string>(out var text) ? text : null;

    private JsonObject? CourseProgress() => S.Store.Phone.Object("course_progress");

    /// <summary>Passage id to the number of questions answered right on the best try.</summary>
    public Dictionary<string, int> Scores()
    {
        var scores = new Dictionary<string, int>();
        if (CourseProgress()?["readingScores"] is JsonObject all)
            foreach (var (id, value) in all)
                if (value is JsonValue v && v.TryGetValue<int>(out var n)) scores[id] = n;
        return scores;
    }

    /// <summary>Passages finished today; "Study more" allows one more per extra day.</summary>
    public int ReadsToday()
    {
        var progress = CourseProgress();
        if (Text(progress?["lastReadingDate"]) != TodayText) return 0;
        var count = (int)Number(progress?["readingCountToday"], 0);
        // Saved before passages were counted: today's one passage.
        return count == 0 ? 1 : count;
    }

    /// <summary>
    /// Keeps the score of a passage: the best of the tries, the day's count (a passage read again the same
    /// day does not count twice), and the day as studied. Synced with the account.
    /// </summary>
    public void SaveScore(string passageId, int correct)
    {
        MarkStudiedToday();
        var phone = S.Store.Phone;
        var progress = CourseProgress() ?? new JsonObject();
        var scores = progress["readingScores"] as JsonObject ?? new JsonObject();
        var had = scores.ContainsKey(passageId);
        var best = Math.Max((int)Number(scores[passageId], 0), correct);
        var today = TodayText;
        var sameDay = Text(progress["lastReadingDate"]) == today;
        var before = (int)Number(progress["readingCountToday"], 0);
        var isNewToday = !sameDay || !had;
        var count = !sameDay ? 1 : isNewToday ? Math.Max(before, 1) + 1 : Math.Max(before, 1);
        scores[passageId] = best;
        progress["readingScores"] = scores;
        progress["lastReadingDate"] = today;
        progress["readingCountToday"] = count;
        phone.SetObject("course_progress", progress, syncs: true);
    }

    /// <summary>Notes today as studied: a passage read keeps the streak going as card reviews do. Once a day is enough.</summary>
    private void MarkStudiedToday()
    {
        var phone = S.Store.Phone;
        var today = TodayText;
        var days = phone.Array("other_study_days") ?? new JsonArray();
        if (days.Any(d => Text(d) == today)) return;
        days.Add(today);
        while (days.Count > 800) days.RemoveAt(0);
        phone.SetObject("other_study_days", days, syncs: true);
    }

    // ---- When a passage opens

    /// <summary>
    /// The fewest unmet kanji that open [text]: it opens once 95 % of its kanji (only those in [taught],
    /// each counted every time it is written) are in [met]. The kanji written most often are counted
    /// first. Empty when it can be read already.
    /// </summary>
    public static List<char> KanjiThatOpen(string text, HashSet<char> met, HashSet<char> taught)
    {
        var counted = Japanese.Plain(text).Where(taught.Contains).ToList();
        if (counted.Count == 0) return [];
        var needed = (int)Math.Ceiling(counted.Count * ReadableShare);
        var known = counted.Count(met.Contains);
        if (known >= needed) return [];
        var unmet = counted.Where(c => !met.Contains(c)).GroupBy(c => c).Select(g => (Kanji: g.Key, Times: g.Count()))
            .OrderByDescending(x => x.Times).ToList();
        var opening = new List<char>();
        foreach (var (kanji, times) in unmet)
        {
            known += times;
            opening.Add(kanji);
            if (known >= needed) break;
        }
        return opening;
    }

    private record Candidate(int Level, ReadingPassage Passage, int ToGo);

    /// <summary>The kanji met now (plus today's new ones) and the kanji taught by the levels from the current one down.</summary>
    private (HashSet<char> Met, HashSet<char> Taught) Kanji(TodayPlan? plan, List<int> levels, int current)
    {
        var met = S.ReadableKanjiNow().Where(k => k.Length > 0).Select(k => k[0]).ToHashSet();
        var planned = plan ?? S.Plan();
        foreach (var item in planned.NewKanji)
            if (item.Key.Item.Length > 0) met.Add(item.Key.Item[0]);
        var taught = new HashSet<char>(met);
        foreach (var level in levels.Where(l => l >= current))
        {
            var order = S.Course.KanjiOrder(level);
            if (order.Count == 0) order = S.Dictionary.KanjiOfLevel(level);
            foreach (var k in order)
                if (k.Length > 0) taught.Add(k[0]);
        }
        return (met, taught);
    }

    // ---- For the day's plan

    /// <summary>The passages of a level: how many are read, and how many there are.</summary>
    public (int Done, int Total) Counts(int level)
    {
        var passages = Passages(level);
        if (passages.Count == 0) return (0, 0);
        var scores = Scores();
        return (passages.Count(p => scores.ContainsKey(p.Id)), passages.Count);
    }

    /// <summary>
    /// The kanji to teach first so a passage opens: when no unread passage can be read yet, those that open
    /// the one closest to opening. The kanji come by theme, and those themes often aren't in the passages,
    /// so "Opens after 3 more kanji" would stay at 3 however many kanji were studied. Empty when a passage
    /// can be read already.
    /// </summary>
    public List<string> KanjiFirst(int current, HashSet<char> met)
    {
        var levels = CourseLevels();
        var scores = Scores();
        var taught = new HashSet<char>(met);
        foreach (var level in levels.Where(l => l >= current))
            foreach (var k in S.KanjiOf(level))
                if (k.Length > 0) taught.Add(k[0]);
        List<char>? closest = null;
        foreach (var level in levels.Where(l => l >= current))
        {
            foreach (var passage in Passages(level).Where(p => !scores.ContainsKey(p.Id)))
            {
                // A passage of a level already learned, or one that can be read now: nothing to teach first.
                if (level != current) return [];
                var opening = KanjiThatOpen(passage.Text, met, taught);
                if (opening.Count == 0) return [];
                if (closest == null || opening.Count < closest.Count) closest = opening;
            }
        }
        return closest?.Select(c => c.ToString()).ToList() ?? [];
    }

    // ---- Today

    /// <summary>
    /// Today's reading: the easiest unread passage that can be read now (95 % of its kanji met, today's new
    /// ones counted). When none can be read yet, the one closest to opening, with how many kanji it waits for.
    /// Unread passages of the level being learned and the easier ones count; passages of harder levels wait.
    /// </summary>
    public ReadingToday Today(TodayPlan? plan = null)
    {
        var planned = plan ?? S.Plan();
        var current = planned.Course?.CurrentLevel ?? S.Store.Level;
        var levels = CourseLevels();
        var scores = Scores();
        var (met, taught) = Kanji(planned, levels, current);
        var counted = levels.Where(l => l >= current)
            .SelectMany(l => Passages(l).Where(p => !scores.ContainsKey(p.Id)).Select(p => new Candidate(l, p,
                l != current ? 0 : KanjiThatOpen(p.Text, met, taught).Count)))
            .ToList();
        var candidate = counted.FirstOrDefault(c => c.ToGo == 0) ?? counted.MinBy(c => c.ToGo);
        var toGo = candidate is { ToGo: > 0 } ? candidate.ToGo : (int?)null;
        return new ReadingToday(
            current,
            toGo == null ? candidate?.Passage : null,
            toGo,
            ReadsToday(),
            S.Store.ReadingGoal(planned.ReadingGoal),
            levels.Sum(l => Passages(l).Count),
            counted.Where(c => c.ToGo > 0).ToDictionary(c => c.Passage.Id, c => c.ToGo));
    }

    /// <summary>How much of a level's reading is done, and how well.</summary>
    public ReadingProgress Progress(int level)
    {
        var passages = Passages(level);
        var scores = Scores();
        var read = passages.Where(p => scores.ContainsKey(p.Id)).ToList();
        var average = read.Count == 0
            ? 0
            : (int)Math.Round(read.Average(p => p.Questions.Count == 0 ? 100.0 : 100.0 * Math.Min(scores[p.Id], p.Questions.Count) / p.Questions.Count));
        return new ReadingProgress(level, read.Count, passages.Count, average);
    }

    // ---- New words

    private HashSet<long>? _known;

    /// <summary>The dictionary entries of the words studied, plus those of the levels the course skips.</summary>
    private HashSet<long> KnownWords()
    {
        if (_known != null) return _known;
        var known = new HashSet<long>();
        foreach (var key in S.Store.Cards().Keys)
            if (key.Kind == ItemKind.Word && long.TryParse(key.Item, out var id)) known.Add(id);
        var start = (int)Math.Clamp(Number(S.Store.Phone.Object("course_settings")?["startLevel"], 5), 1, 5);
        for (var level = 5; level > start; level--)
            foreach (var word in S.Dictionary.DeckWords(level)) known.Add(word.Id);
        return _known = known;
    }

    /// <summary>The words of passages that are not studied yet, each list in the passage's order.</summary>
    public Dictionary<string, List<ReadingVocab>> NewWords(IEnumerable<ReadingPassage> passages)
    {
        var list = passages.ToList();
        var forms = S.Dictionary.WordIdsOf(list.SelectMany(p => p.Vocab).SelectMany(v => new[] { v.Word, v.Reading }));
        var known = KnownWords();
        bool IsNew(ReadingVocab word)
        {
            var entries = forms.GetValueOrDefault(word.Word) is { Count: > 0 } ids ? ids : forms.GetValueOrDefault(word.Reading) ?? [];
            return !entries.Any(known.Contains);
        }
        return list.ToDictionary(p => p.Id, p => p.Vocab.Where(IsNew).ToList());
    }

    // ---- The list of a level

    /// <summary>
    /// The passages of a level as the reading list shows them: open and unread first (fewest new words on
    /// top), then those read, then those still locked. A passage opens as it does on the day's path.
    /// </summary>
    public List<ReadingItem> Items(int level, ReadingToday today)
    {
        var scores = Scores();
        var passages = Passages(level);
        var newWords = NewWords(passages);
        string? LockOf(ReadingPassage p)
        {
            if (scores.ContainsKey(p.Id)) return null;
            if (level < today.Level) return $"Opens when you reach N{level}";
            if (level != today.Level) return null;
            return today.PassageKanjiToGo.TryGetValue(p.Id, out var n) ? WaitsFor(n) : null;
        }
        return passages
            .Select(p => new ReadingItem(p, scores.TryGetValue(p.Id, out var best) ? best : null, LockOf(p), newWords[p.Id].Count))
            .OrderBy(i => i.Locked != null).ThenBy(i => i.Best != null).ThenBy(i => i.NewWords ?? 0)
            .ToList();
    }
}
