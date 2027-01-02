using System.Text.Json;

namespace Nihonjo.Core;

// The Practice extras of the phone app: grammar look-alikes (course/lookalikes.json), counters, dates and times
// (course/numbers.json, with the phone's NumberDrill) and the kanji twins of "Spot the twin".

/// <summary>A pattern of a look-alike set: how it appears in a blank (Label), its grammar point, and when to pick it.</summary>
public sealed class LookalikeMember
{
    public string Label { get; init; } = "";
    public string Point { get; init; } = "";
    public string Rule { get; init; } = "";
}

/// <summary>An example of a member (Member is its index), mostly one situation said each way.</summary>
public sealed class LookalikePair
{
    public string Ja { get; init; } = "";
    public string En { get; init; } = "";
    public int Member { get; init; }
    public List<SentenceWord> Words { get; init; } = [];
}

/// <summary>A which-one question: Ja has ＿＿ where one of the members' labels (Choices) goes.</summary>
public sealed class LookalikeDrill
{
    public string Ja { get; init; } = "";
    public List<string> Choices { get; init; } = [];
    public int Answer { get; init; }
    public string? Why { get; init; }
    public List<string> Reasons { get; init; } = [];
    public string En { get; init; } = "";
    public List<SentenceWord> Words { get; init; } = [];
}

/// <summary>A look-alike group: two to four patterns with one plain rule each, examples, and a which-one drill.</summary>
public sealed class LookalikeGroup
{
    public string Id { get; init; } = "";
    public string Level { get; init; } = "N5";
    public string Title { get; init; } = "";
    public List<LookalikeMember> Members { get; init; } = [];
    public List<LookalikePair> Pairs { get; init; } = [];
    public List<LookalikeDrill> Drill { get; init; } = [];

    /// <summary>5 for N5 … 1 for N1.</summary>
    public int Jlpt => Level.Length == 2 && Level[0] == 'N' && char.IsDigit(Level[1]) ? Level[1] - '0' : 5;
}

/// <summary>One number with its counter: "3本", read さんぼん. Also are other readings that are right too.</summary>
public sealed class NumberItem
{
    public string Written { get; init; } = "";
    public string Reading { get; init; } = "";
    public List<string> Also { get; init; } = [];

    /// <summary>Wrong readings people often give for this one.</summary>
    public List<string> Traps { get; init; } = [];

    public HashSet<string> Readings => [Reading, .. Also];
}

/// <summary>One way of counting: 本 for long things, 日 for dates, 分 for minutes and so on. Kind: Counters, Dates or Times.</summary>
public sealed class NumberSet
{
    public string Id { get; init; } = "";
    public string Counter { get; init; } = "";
    public string Title { get; init; } = "";
    public string Counts { get; init; } = "";
    public string Rule { get; init; } = "";
    public string Kind { get; init; } = "Counters";
    public List<NumberItem> Items { get; init; } = [];
}

/// <summary>One question of the numbers drill. Heard: the reading is said and the choices are written forms.</summary>
public sealed record NumberQuestion(NumberSet Set, NumberItem Item, bool Heard, List<string> Choices, int Answer);

public static class PracticeExtras
{
    private static readonly JsonSerializerOptions Json = new() { PropertyNameCaseInsensitive = true };

    private sealed class LookalikesFile { public List<LookalikeGroup> Groups { get; init; } = []; }

    private sealed class NumbersFile { public List<NumberSet> Sets { get; init; } = []; }

    private static Course? _of;
    private static List<LookalikeGroup>? _groups;
    private static List<NumberSet>? _sets;

    private static void Reset(Course course)
    {
        if (ReferenceEquals(_of, course)) return;
        _of = course;
        _groups = null;
        _sets = null;
    }

    /// <summary>The grammar look-alike sets, by level as the file has them.</summary>
    public static List<LookalikeGroup> Lookalikes(Course course)
    {
        Reset(course);
        if (_groups != null) return _groups;
        try
        {
            _groups = course.File("course/lookalikes.json") is { } text ? JsonSerializer.Deserialize<LookalikesFile>(text, Json)?.Groups ?? [] : [];
        }
        catch (Exception e)
        {
            Log.Write("look-alikes: " + e.Message);
            _groups = [];
        }
        return _groups;
    }

    /// <summary>The counters, dates and times of the numbers drill.</summary>
    public static List<NumberSet> NumberSets(Course course)
    {
        Reset(course);
        if (_sets != null) return _sets;
        try
        {
            _sets = course.File("course/numbers.json") is { } text ? JsonSerializer.Deserialize<NumbersFile>(text, Json)?.Sets ?? [] : [];
        }
        catch (Exception e)
        {
            Log.Write("numbers: " + e.Message);
            _sets = [];
        }
        return _sets;
    }

    // ---- The numbers drill, as the phone's NumberDrill

    private static List<T> Shuffled<T>(IEnumerable<T> items) => items.OrderBy(_ => Random.Shared.Next()).ToList();

    /// <summary>Count questions from sets. About one in three is heard when withListening; the rest are read.</summary>
    public static List<NumberQuestion> Questions(IReadOnlyList<NumberSet> sets, int count = 10, bool withListening = true)
    {
        var pool = sets.SelectMany(set => set.Items.Select(item => (set, item))).ToList();
        if (pool.Count == 0) return [];
        var picked = Shuffled(pool).Concat(Shuffled(pool)).Take(count).ToList();
        var questions = new List<NumberQuestion>();
        for (var index = 0; index < picked.Count; index++)
        {
            var (set, item) = picked[index];
            var heard = withListening && set.Items.Count >= 4 && index % 3 == 2;
            questions.Add(heard ? HeardQuestion(set, item) : ReadQuestion(set, item));
        }
        return questions;
    }

    private static NumberQuestion ReadQuestion(NumberSet set, NumberItem item)
    {
        var choices = Shuffled(WrongReadings(set, item).Take(3).Append(item.Reading));
        return new NumberQuestion(set, item, false, choices, choices.IndexOf(item.Reading));
    }

    private static NumberQuestion HeardQuestion(NumberSet set, NumberItem item)
    {
        var others = Shuffled(set.Items.Where(i => i != item)).Take(3).Select(i => i.Written);
        var choices = Shuffled(others.Append(item.Written));
        return new NumberQuestion(set, item, true, choices, choices.IndexOf(item.Written));
    }

    /// <summary>
    /// Readings that sound right but aren't: the item's own traps first, then the number said the plain way with the
    /// counter's sound changed or not (さんほん, さんぽん for さんぼん), then other numbers of the same set.
    /// </summary>
    private static List<string> WrongReadings(NumberSet set, NumberItem item)
    {
        var right = item.Readings;
        var digits = new string(item.Written.TakeWhile(char.IsDigit).ToArray());
        var made = int.TryParse(digits, out var number) && number <= 10 && set.Counter.Length > 0 ? MadeUp(set, number) : [];
        var tricky = item.Traps.Concat(Shuffled(made)).Distinct().Where(t => !right.Contains(t) && t.Length > 0).ToList();
        var others = Shuffled(set.Items.Where(i => i != item).Select(i => i.Reading).Where(r => !right.Contains(r)));
        return tricky.Take(3).Concat(others).Distinct().ToList();
    }

    private static readonly Dictionary<int, string[]> NumberPrefixes = new()
    {
        [1] = ["いち"], [2] = ["に"], [3] = ["さん"], [4] = ["よん", "し"], [5] = ["ご"], [6] = ["ろく"],
        [7] = ["なな", "しち"], [8] = ["はち"], [9] = ["きゅう"], [10] = ["じゅう"],
    };

    private static readonly Dictionary<int, string> SmallTsu = new() { [1] = "いっ", [3] = "さっ", [6] = "ろっ", [8] = "はっ", [10] = "じゅっ" };
    private static readonly string[] SoundRows = ["はばぱ", "ひびぴ", "ふぶぷ", "へべぺ", "ほぼぽ", "かが", "こご", "さざ"];
    private const string DoublingSounds = "かきくけこさしすせそたちつてとはひふへほぱぴぷぺぽ";

    private static List<string> MadeUp(NumberSet set, int number)
    {
        var second = set.Items.Count > 1 ? set.Items[1].Reading : null;
        if (second == null) return [];
        var baseSound = second.StartsWith("に", StringComparison.Ordinal) ? second[1..] : second;
        if (baseSound.Length == 0) return [];
        if (set.Kind != "Counters" && set.Id != "fun") return [];
        if (set.Id is "tsu" or "nin") return [];
        var prefixes = NumberPrefixes.GetValueOrDefault(number, []);
        var first = baseSound[0];
        var row = SoundRows.FirstOrDefault(r => r.Contains(first));
        var bases = row == null ? [baseSound] : row.Select(c => c + baseSound[1..]).ToList();
        var made = new List<string>();
        foreach (var prefix in prefixes)
            foreach (var b in bases) made.Add(prefix + b);
        if (SmallTsu.TryGetValue(number, out var tsu) && DoublingSounds.Contains(first))
            foreach (var b in bases) made.Add(tsu + b);
        return made;
    }
}

/// <summary>Kanji that look alike, from the phone's list: the twins of "Spot the twin" and the wrong spellings of a word.</summary>
public static class KanjiTwins
{
    private static readonly Lazy<Dictionary<char, string>> Map = new(() =>
        ExamLookalikeData.Entries.SelectMany(e => e.Split(' ')).Where(e => e.Length >= 2)
            .GroupBy(e => e[0]).ToDictionary(g => g.Key, g => g.Last()[1..]));

    /// <summary>The kanji that look like the given one, closest first.</summary>
    public static string Of(char kanji) => Map.Value.GetValueOrDefault(kanji, "");

    /// <summary>Of the kanji flashcards with look-alikes, this share is asked as "spot the twin".</summary>
    public const int TwinShare = 30;

    /// <summary>
    /// The kanji among three of the ones it is mixed up with in a mixed order, or empty when it has fewer than two
    /// look-alikes or this turn isn't chosen.
    /// </summary>
    public static List<string> Twins(string character, bool hasMeanings)
    {
        if (!hasMeanings || Random.Shared.Next(100) >= TwinShare) return [];
        if (character.Length != 1) return [];
        var alike = Of(character[0]).Take(3).Select(c => c.ToString()).ToList();
        return alike.Count < 2 ? [] : alike.Append(character).OrderBy(_ => Random.Shared.Next()).ToList();
    }
}
