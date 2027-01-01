using System.Text.Json;
using Microsoft.Data.Sqlite;

namespace Nihonjo.Core;

public sealed record GrammarExample(string Japanese, string English);

public sealed record GrammarQuiz(string Sentence, IReadOnlyList<string> Choices, int Answer, string English, string Why);

public sealed record GrammarPoint(
    string Id,
    int Level,
    string Pattern,
    string Meaning,
    IReadOnlyList<string> Formation,
    string Explanation,
    string Notes,
    IReadOnlyList<GrammarExample> Examples,
    IReadOnlyList<GrammarQuiz> Quiz);

public sealed record KanjiTheme(string Name, string JapaneseName, string Kanji);

/// <summary>The course files of the study data: grammar points and the order kanji are taught in.</summary>
public sealed class Course
{
    private readonly Dictionary<string, string> _files = [];
    private readonly Dictionary<int, List<GrammarPoint>> _grammar = [];

    public Course(string file)
    {
        using var db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file, Mode = SqliteOpenMode.ReadOnly }.ToString());
        db.Open();
        using var command = db.CreateCommand();
        command.CommandText = "SELECT name, text FROM course_file";
        using var reader = command.ExecuteReader();
        while (reader.Read()) _files[reader.GetString(0)] = reader.GetString(1);
    }

    private static string Str(JsonElement e, string name) =>
        e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";

    /// <summary>The grammar points of a JLPT level (5 for N5 … 1 for N1), in course order.</summary>
    public List<GrammarPoint> Grammar(int level)
    {
        if (_grammar.TryGetValue(level, out var cached)) return cached;
        var list = new List<GrammarPoint>();
        if (_files.TryGetValue($"course/grammar_n{level}.json", out var json))
        {
            using var doc = JsonDocument.Parse(json);
            foreach (var p in doc.RootElement.GetProperty("points").EnumerateArray())
            {
                var formation = p.TryGetProperty("formation", out var f) && f.ValueKind == JsonValueKind.Array
                    ? f.EnumerateArray().Select(x => x.GetString() ?? "").ToList()
                    : [];
                var examples = p.TryGetProperty("examples", out var ex) && ex.ValueKind == JsonValueKind.Array
                    ? ex.EnumerateArray().Select(x => new GrammarExample(Str(x, "ja"), Str(x, "en"))).ToList()
                    : [];
                var quiz = p.TryGetProperty("quiz", out var q) && q.ValueKind == JsonValueKind.Array
                    ? q.EnumerateArray()
                        .Where(x => x.TryGetProperty("choices", out var c) && c.ValueKind == JsonValueKind.Array)
                        .Select(x => new GrammarQuiz(
                            Str(x, "sentence"),
                            x.GetProperty("choices").EnumerateArray().Select(c => c.GetString() ?? "").ToList(),
                            x.TryGetProperty("answer", out var a) && a.ValueKind == JsonValueKind.Number ? a.GetInt32() : 0,
                            Str(x, "en"),
                            Str(x, "why")))
                        .Where(x => x.Sentence.Length > 0 && x.Choices.Count > 1)
                        .ToList()
                    : [];
                list.Add(new GrammarPoint(Str(p, "id"), level, Str(p, "pattern"), Str(p, "meaning"), formation,
                    Str(p, "explanation"), Str(p, "notes"), examples, quiz));
            }
        }
        _grammar[level] = list;
        return list;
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
}
