using System.Text.Json;
using Microsoft.Data.Sqlite;

namespace Nihonjo.Core;

/// <summary>One shape of a kanji's drawn picture, on the same 109 × 109 grid as its strokes. [Color] names a colour of <see cref="KanjiPictures.SceneColors"/> or "tint"; [Width] is the line width, or 0 for a filled shape.</summary>
public sealed record SceneShape(string Color, string Path, double Width);

/// <summary>A kanji's picture from the pictures pack: the book's drawing (WebP bytes), which book, and its words for it.</summary>
public sealed record BookPicture(string Source, byte[] Image, string? Story);

/// <summary>A part a kanji is made of and which of the kanji's strokes (from 0) it takes.</summary>
public sealed record KanjiPart(string Radical, IReadOnlyList<int> Strokes);

/// <summary>Everything the lesson and the kanji page can show of a kanji's picture. Empty parts mean there is nothing of that kind.</summary>
public sealed record KanjiPictureSet(
    string Kanji,
    string? Hint,
    IReadOnlyList<SceneShape> Scene,
    IReadOnlyList<BookPicture> Books,
    IReadOnlyList<KanjiPart> Parts,
    IReadOnlyDictionary<string, string> PartNames)
{
    /// <summary>The book picture the phone shows first (the pack lists them in the order it prefers), or null.</summary>
    public BookPicture? Book => Books.Count > 0 ? Books[0] : null;

    public bool HasAnything => Scene.Count > 0 || Books.Count > 0;
}

/// <summary>
/// How a kanji is pictured when it is taught, as the phone app does it: the book picture of the downloaded
/// pictures pack (data/pictures.sql, table kanji_picture: kanji, source, position, story, image) with the
/// book's description; else the app's own drawing and one-line hint from the course's kanji/pictures_nN.json;
/// and the parts the kanji is made of (dictionary table kanji_radical) with plain names from kanji/parts.json.
/// Every reader gives nothing, and never throws, when its data is missing.
/// </summary>
public static class KanjiPictures
{
    /// <summary>The colours pictures are drawn in, as RGB (the phone's SceneColors).</summary>
    public static readonly IReadOnlyDictionary<string, uint> SceneColors = new Dictionary<string, uint>
    {
        ["sun"] = 0xFFB020, ["moon"] = 0xB8A6F0, ["leaf"] = 0x3FAF6A, ["leafDark"] = 0x2B8A52,
        ["brown"] = 0x9A6A42, ["wood"] = 0xB07A4A, ["woodDark"] = 0x7A5232, ["water"] = 0x3C9EE8,
        ["fire"] = 0xFF6A2F, ["flame"] = 0xFFC24A, ["cloud"] = 0x9FB2C6, ["rock"] = 0x7F95B5,
        ["rockDark"] = 0x5F7596, ["snow"] = 0xE9F0F8, ["ground"] = 0x8A6A4A, ["skin"] = 0xE8A27C,
        ["violet"] = 0x8A5CF6, ["rose"] = 0xE8304F, ["blue"] = 0x1A8FE0, ["dark"] = 0x2A2230,
        ["pale"] = 0xF1E9EE, ["paleDark"] = 0xD8CCD3, ["outline"] = 0x8F7F88, ["gold"] = 0xF2B705,
        ["goldDark"] = 0xC98F00, ["sky"] = 0x6FB7FF, ["blanket"] = 0x4FC3F7, ["steam"] = 0xB4C2D0,
        ["tongue"] = 0xFF8FA3, ["bird"] = 0x5C9FD6, ["hair"] = 0x5A4636, ["grain"] = 0xC9A23A,
        ["shell"] = 0xF0C9A8, ["fruit"] = 0xFF8A3D, ["stone"] = 0x9A8F96,
    };

    /// <summary>The colour of a shape that takes the lesson's own colour.</summary>
    public const string TintColor = "tint";

    /// <summary>Books no longer shown, though a pack downloaded before may still hold their pictures.</summary>
    private static readonly HashSet<string> RetiredSources = ["SonnaKanji"];

    private static readonly object Gate = new();
    private static Course? _course;
    private static Dictionary<string, (string Hint, List<SceneShape> Scene)> _own = [];
    private static Dictionary<string, string> _names = [];

    /// <summary>True when the pictures pack is on this PC.</summary>
    public static bool PackHere => StudyData.HasPictures;

    /// <summary>The picture of [kanji]: its book pictures, drawing, hint and parts. Never null; parts of it are empty when missing.</summary>
    public static KanjiPictureSet Of(Course course, string kanji)
    {
        Dictionary<string, string> names;
        (string Hint, List<SceneShape> Scene) own = default;
        lock (Gate)
        {
            Load(course);
            names = _names;
            if (!_own.TryGetValue(kanji, out own)) own = ("", []);
        }
        return new KanjiPictureSet(kanji, own.Hint.Length > 0 ? own.Hint : null, own.Scene, Books(kanji), Parts(kanji), names);
    }

    /// <summary>The course's drawings and hints and the parts' names, read once per course.</summary>
    private static void Load(Course course)
    {
        if (ReferenceEquals(_course, course)) return;
        _course = course;
        _own = [];
        _names = [];
        foreach (var level in new[] { 5, 4, 3, 2, 1 })
        {
            var name = $"kanji/pictures_n{level}.json";
            try
            {
                if (course.File(name) is not { } text) continue;
                using var doc = JsonDocument.Parse(text);
                if (!doc.RootElement.TryGetProperty("kanji", out var all) || all.ValueKind != JsonValueKind.Object) continue;
                foreach (var entry in all.EnumerateObject())
                {
                    if (entry.Value.ValueKind != JsonValueKind.Object) continue;
                    var hint = entry.Value.TryGetProperty("hint", out var h) && h.ValueKind == JsonValueKind.String ? h.GetString() ?? "" : "";
                    var scene = new List<SceneShape>();
                    if (entry.Value.TryGetProperty("scene", out var shapes) && shapes.ValueKind == JsonValueKind.Array)
                        foreach (var shape in shapes.EnumerateArray())
                        {
                            var d = shape.TryGetProperty("d", out var dv) && dv.ValueKind == JsonValueKind.String ? dv.GetString() ?? "" : "";
                            if (d.Length == 0) continue;
                            var c = shape.TryGetProperty("c", out var cv) && cv.ValueKind == JsonValueKind.String ? cv.GetString() ?? "" : "";
                            var w = shape.TryGetProperty("w", out var wv) && wv.ValueKind == JsonValueKind.Number ? wv.GetDouble() : 0;
                            scene.Add(new SceneShape(c, d, w));
                        }
                    _own[entry.Name] = (hint, scene);
                }
            }
            catch (Exception e)
            {
                Log.Write($"{name}: {e.Message}");
            }
        }
        try
        {
            if (course.File("kanji/parts.json") is { } text)
            {
                using var doc = JsonDocument.Parse(text);
                if (doc.RootElement.TryGetProperty("parts", out var parts) && parts.ValueKind == JsonValueKind.Object)
                    foreach (var part in parts.EnumerateObject())
                        if (part.Value.ValueKind == JsonValueKind.String) _names[part.Name] = part.Value.GetString() ?? "";
            }
        }
        catch (Exception e)
        {
            Log.Write($"kanji/parts.json: {e.Message}");
        }
    }

    private static SqliteConnection? Open(string file)
    {
        if (!File.Exists(file)) return null;
        var db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file, Mode = SqliteOpenMode.ReadOnly, Pooling = false }.ToString());
        db.Open();
        return db;
    }

    /// <summary>The kanji's pictures from the pack, in the order the pack lists them; empty without the pack.</summary>
    public static List<BookPicture> Books(string kanji)
    {
        var list = new List<BookPicture>();
        try
        {
            using var db = Open(StudyData.PicturesFile);
            if (db == null) return list;
            using var command = db.CreateCommand();
            command.CommandText = "SELECT source, story, image FROM kanji_picture WHERE kanji = $k ORDER BY position";
            command.Parameters.AddWithValue("$k", kanji);
            using var reader = command.ExecuteReader();
            while (reader.Read())
            {
                var source = reader.GetString(0);
                if (RetiredSources.Contains(source)) continue;
                list.Add(new BookPicture(source, (byte[])reader[2], reader.IsDBNull(1) ? null : reader.GetString(1)));
            }
        }
        catch (Exception e)
        {
            Log.Write("kanji pictures: " + e.Message);
        }
        return list;
    }

    /// <summary>
    /// The parts [kanji] is made of, as a learner would name them (the phone's kanjiParts): pieces lying
    /// wholly inside another part are left out, and the pieces of one part are joined.
    /// </summary>
    public static List<KanjiPart> Parts(string kanji)
    {
        try
        {
            using var db = Open(StudyData.DictionaryFile);
            if (db == null) return [];
            using var command = db.CreateCommand();
            command.CommandText = "SELECT radical, start_stroke, strokes_count FROM kanji_radical WHERE kanji = $k";
            command.Parameters.AddWithValue("$k", kanji);
            var pieces = new List<(string Radical, HashSet<int> Strokes)>();
            using (var reader = command.ExecuteReader())
                while (reader.Read())
                {
                    var radical = reader.GetString(0);
                    var start = reader.GetInt32(1);
                    var count = reader.GetInt32(2);
                    if (radical != kanji && count > 0) pieces.Add((radical, Enumerable.Range(start, count).ToHashSet()));
                }
            var outer = pieces.Where((piece, index) => !pieces.Where((other, at) =>
                    at != index && other.Radical != piece.Radical && piece.Strokes.IsSubsetOf(other.Strokes) &&
                    // Of two parts drawn with the same strokes, the first one stays.
                    (other.Strokes.Count > piece.Strokes.Count || at < index)).Any())
                .ToList();
            return outer.GroupBy(p => p.Radical)
                .Select(g => new KanjiPart(g.Key, g.SelectMany(p => p.Strokes).Distinct().OrderBy(n => n).ToList()))
                .ToList();
        }
        catch (Exception e)
        {
            Log.Write("kanji parts: " + e.Message);
            return [];
        }
    }

    /// <summary>The stroke paths of a kanji or kana from the dictionary, in order; empty when it has none.</summary>
    public static List<string> Strokes(string character)
    {
        var list = new List<string>();
        try
        {
            using var db = Open(StudyData.DictionaryFile);
            if (db == null) return list;
            using var command = db.CreateCommand();
            command.CommandText = "SELECT stroke_path FROM character_stroke WHERE character = $c ORDER BY stroke_number";
            command.Parameters.AddWithValue("$c", character);
            using var reader = command.ExecuteReader();
            while (reader.Read()) list.Add(reader.GetString(0));
        }
        catch (Exception e)
        {
            Log.Write("strokes: " + e.Message);
        }
        return list;
    }
}
