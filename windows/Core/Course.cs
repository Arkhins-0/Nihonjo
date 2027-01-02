using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using Microsoft.Data.Sqlite;

namespace Nihonjo.Core;

/// <summary>
/// A word in a course sentence: as written in the dictionary (W, R), its meaning, and the form the
/// sentence uses (S: 食べました for 食べる).
/// </summary>
public sealed class SentenceWord
{
    public string W { get; init; } = "";
    public string R { get; init; } = "";
    public string En { get; init; } = "";
    public string S { get; init; } = "";
}

/// <summary>A sentence of the course in furigana markup (私[わたし]は…), with its English.</summary>
public sealed class GrammarExample
{
    public string Ja { get; init; } = "";
    public string En { get; init; } = "";
    public List<SentenceWord> Words { get; init; } = [];
}

/// <summary>How a grammar point sounds: casual, neutral, polite, formal, written or literary, and who uses it.</summary>
public sealed class GrammarUsage
{
    public string Register { get; init; } = "";
    public string Line { get; init; } = "";
}

/// <summary>
/// A question on a grammar point. "cloze": Sentence has a gap (＿＿) filled by one of Choices.
/// "order": the sentence is Prefix + Parts in order + Suffix, built from its parts.
/// </summary>
public sealed partial class GrammarQuiz
{
    public string Type { get; init; } = "";
    public string? Sentence { get; init; }
    public List<string> Choices { get; init; } = [];
    public int Answer { get; init; }
    public string? Prefix { get; init; }
    public string? Suffix { get; init; }
    public List<string> Parts { get; init; } = [];
    public string En { get; init; } = "";

    /// <summary>Why the answer is right here.</summary>
    public string? Why { get; init; }

    /// <summary>Why each choice is right or not, in the order of Choices.</summary>
    public List<string> Reasons { get; init; } = [];

    public List<SentenceWord> Words { get; init; } = [];

    [JsonIgnore]
    public bool IsOrdering => Type == "order";

    [GeneratedRegex("＿+")]
    public static partial Regex Blank();

    /// <summary>The sentence with its answer in place, in furigana markup.</summary>
    public string Complete() => IsOrdering
        ? (Prefix ?? "") + string.Concat(Parts) + (Suffix ?? "")
        : Blank().Replace(Sentence ?? "", Answer >= 0 && Answer < Choices.Count ? Choices[Answer] : "");

    /// <summary>The sentence with one of its choices in the gap.</summary>
    public string Filled(int choice) => Blank().Replace(Sentence ?? "", Choices[choice]);

    public string? Reason(int choice) =>
        choice >= 0 && choice < Reasons.Count && !string.IsNullOrWhiteSpace(Reasons[choice]) ? Reasons[choice] : null;
}

/// <summary>A step of a build page: a form and what was done to get it (食べ, "drop る").</summary>
public sealed class LessonStep
{
    public string Ja { get; init; } = "";
    public string Note { get; init; } = "";
}

/// <summary>One side of a contrast page: the same moment said with Label.</summary>
public sealed class LessonPair
{
    public string Label { get; init; } = "";
    public string Ja { get; init; } = "";
    public string En { get; init; } = "";
    public List<SentenceWord> Words { get; init; } = [];
}

/// <summary>
/// One page of a grammar lesson. Kind says which fields it uses: hook (Text, Ja), idea (Title, Text),
/// build (Title, Text, Steps), example (Ja, Text), contrast (Title, Text, Pairs), mistake (Text, Wrong,
/// Right), usage (Text, maybe Ja), check (Question, Ja with ＿＿, Choices, Answer, Why, Reasons) and
/// recap (Points). Every Ja comes with En and Words.
/// </summary>
public sealed class LessonPage
{
    public string Kind { get; init; } = "";
    public string? Title { get; init; }
    public string? Text { get; init; }
    public string? Ja { get; init; }
    public string? En { get; init; }
    public List<SentenceWord> Words { get; init; } = [];
    public List<LessonStep> Steps { get; init; } = [];
    public List<LessonPair> Pairs { get; init; } = [];
    public string? Wrong { get; init; }
    public string? Right { get; init; }
    public string? Question { get; init; }
    public List<string> Choices { get; init; } = [];
    public int Answer { get; init; }
    public string? Why { get; init; }
    public List<string> Reasons { get; init; } = [];
    public List<string> Points { get; init; } = [];
}

/// <summary>
/// How a grammar point is animated (course/grammar_scenes_nN.json): which scene (particle, timeline, morph…),
/// its settings, which of the point's examples it acts out, and a variant where two points share a setting.
/// </summary>
public sealed class GrammarScene
{
    public string Id { get; init; } = "";
    public string Scene { get; init; } = "";
    public Dictionary<string, JsonElement> Params { get; init; } = [];
    public int Example { get; init; }
    public string? Variant { get; init; }

    /// <summary>A setting as text: "means", "topic"…</summary>
    public string? Param(string name) =>
        Params.TryGetValue(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

    /// <summary>A setting that may be one text or a list of them (a morph's chain of forms).</summary>
    public List<string> ParamList(string name)
    {
        if (!Params.TryGetValue(name, out var v)) return [];
        if (v.ValueKind == JsonValueKind.String) return [v.GetString() ?? ""];
        if (v.ValueKind != JsonValueKind.Array) return [];
        return v.EnumerateArray().Where(e => e.ValueKind == JsonValueKind.String).Select(e => e.GetString() ?? "").ToList();
    }

    public int? IntParam(string name) =>
        Params.TryGetValue(name, out var v) && v.ValueKind == JsonValueKind.Number && v.TryGetInt32(out var n) ? n : null;
}

public sealed class GrammarPoint
{
    public string Id { get; init; } = "";
    public string Pattern { get; init; } = "";
    public string Meaning { get; init; } = "";
    public List<string> Formation { get; init; } = [];
    public string Explanation { get; init; } = "";
    public string? Notes { get; init; }
    public GrammarUsage? Usage { get; init; }
    public List<GrammarExample> Examples { get; init; } = [];
    public List<GrammarQuiz> Quiz { get; init; } = [];

    /// <summary>5 for N5 … 1 for N1.</summary>
    [JsonIgnore]
    public int Level { get; set; }

    /// <summary>Its lesson in pages, from lessons_nN.json; empty when it has none.</summary>
    [JsonIgnore]
    public List<LessonPage> Lesson { get; set; } = [];

    /// <summary>How it is animated, from grammar_scenes_nN.json; null when it has no scene of its own.</summary>
    [JsonIgnore]
    public GrammarScene? Scene { get; set; }
}

public sealed record KanjiTheme(string Name, string JapaneseName, string Kanji);

/// <summary>The course files of the study data: grammar points with their lessons, and the order kanji are taught in.</summary>
public sealed class Course
{
    private static readonly JsonSerializerOptions Json = new() { PropertyNameCaseInsensitive = true };

    private readonly Dictionary<string, string> _files = [];
    private readonly Dictionary<int, List<GrammarPoint>> _grammar = [];
    private Dictionary<string, string>? _hints;

    private sealed class GrammarFile
    {
        public List<GrammarPoint> Points { get; init; } = [];
    }

    private sealed class Lesson
    {
        public string Id { get; init; } = "";
        public List<LessonPage> Pages { get; init; } = [];
    }

    private sealed class ScenesFile
    {
        public List<GrammarScene> Scenes { get; init; } = [];
    }

    private sealed class LessonsFile
    {
        public List<Lesson> Lessons { get; init; } = [];
    }

    public Course(string file)
    {
        using var db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file, Mode = SqliteOpenMode.ReadOnly }.ToString());
        db.Open();
        using var command = db.CreateCommand();
        command.CommandText = "SELECT name, text FROM course_file";
        using var reader = command.ExecuteReader();
        while (reader.Read()) _files[reader.GetString(0)] = reader.GetString(1);
    }

    /// <summary>A course file as text ("course/reading_n5.json"), or null when the data has none.</summary>
    public string? File(string name) => _files.GetValueOrDefault(name);

    private static string Str(JsonElement e, string name) =>
        e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";

    /// <summary>The grammar points of a JLPT level (5 for N5 … 1 for N1), in course order, each with its lesson.</summary>
    public List<GrammarPoint> Grammar(int level)
    {
        if (_grammar.TryGetValue(level, out var cached)) return cached;
        var list = new List<GrammarPoint>();
        try
        {
            if (_files.TryGetValue($"course/grammar_n{level}.json", out var json))
                list = JsonSerializer.Deserialize<GrammarFile>(json, Json)?.Points ?? [];
            var lessons = _files.TryGetValue($"course/lessons_n{level}.json", out var text)
                ? (JsonSerializer.Deserialize<LessonsFile>(text, Json)?.Lessons ?? []).GroupBy(l => l.Id).ToDictionary(g => g.Key, g => g.First().Pages)
                : [];
            var scenes = _files.TryGetValue($"course/grammar_scenes_n{level}.json", out var sceneText)
                ? (JsonSerializer.Deserialize<ScenesFile>(sceneText, Json)?.Scenes ?? []).GroupBy(x => x.Id).ToDictionary(g => g.Key, g => g.First())
                : [];
            foreach (var point in list)
            {
                point.Level = level;
                if (scenes.TryGetValue(point.Id, out var scene)) point.Scene = scene;
                if (lessons.TryGetValue(point.Id, out var pages)) point.Lesson = pages;
            }
        }
        catch (Exception e)
        {
            Log.Write($"grammar n{level}: {e.Message}");
        }
        _grammar[level] = list;
        return list;
    }

    /// <summary>A grammar point by its id, in any level.</summary>
    public GrammarPoint? Point(string id)
    {
        for (var level = 5; level >= 1; level--)
            if (Grammar(level).FirstOrDefault(p => p.Id == id) is { } point)
                return point;
        return null;
    }

    /// <summary>The course's kanji themes for a level, in the order they are taught.</summary>
    public List<KanjiTheme> KanjiThemes(int level)
    {
        if (!_files.TryGetValue("course/kanji_order.json", out var json)) return [];
        using var doc = JsonDocument.Parse(json);
        var match = doc.RootElement.GetProperty("levels").EnumerateArray()
            .FirstOrDefault(l => Str(l, "level") == $"N{level}");
        if (match.ValueKind != JsonValueKind.Object) return [];
        return match.GetProperty("themes").EnumerateArray()
            .Select(t => new KanjiTheme(Str(t, "name"), Str(t, "japaneseName"), Str(t, "kanji")))
            .ToList();
    }

    /// <summary>The kanji of a level in teaching order.</summary>
    public List<string> KanjiOrder(int level) =>
        KanjiThemes(level).SelectMany(t => t.Kanji.Select(c => c.ToString())).ToList();

    /// <summary>A line to remember a kanji by ("The sun, a window with a bar"), where the course has one.</summary>
    public string? KanjiHint(string kanji)
    {
        if (_hints == null)
        {
            _hints = [];
            foreach (var (name, json) in _files.Where(f => f.Key.StartsWith("kanji/pictures_", StringComparison.Ordinal)))
            {
                try
                {
                    using var doc = JsonDocument.Parse(json);
                    if (!doc.RootElement.TryGetProperty("kanji", out var all) || all.ValueKind != JsonValueKind.Object) continue;
                    foreach (var entry in all.EnumerateObject())
                    {
                        var hint = entry.Value.ValueKind == JsonValueKind.Object ? Str(entry.Value, "hint") : "";
                        if (hint.Length > 0) _hints[entry.Name] = hint;
                    }
                }
                catch (Exception e)
                {
                    Log.Write($"{name}: {e.Message}");
                }
            }
        }
        return _hints.GetValueOrDefault(kanji);
    }
}
