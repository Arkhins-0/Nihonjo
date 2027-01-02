using System.IO.Compression;
using System.Net.Http.Headers;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nihonjo.Core;

/// <summary>
/// The study data, from the newest data release (data-vN) of the Nihonjo repository, the same files the
/// phones download: the dictionary (kanji, words, sentences, strokes) and the course (grammar, kanji order),
/// and two packs the app can do without: the kana voice (audio) and the kanji pictures (pictures).
/// Each zip is checked against data.json's SHA-256 before its database replaces the old one.
/// </summary>
public static partial class StudyData
{
    private const string Repo = "Arkhins-0/Nihonjo";
    private static readonly string[] Needed = ["dictionary", "course"];

    /// <summary>Packs the app starts without: no kana sound, no kanji pictures until they are here.</summary>
    public static readonly string[] Optional = ["audio", "pictures"];

    /// <summary>The layout of each category this app reads (the phone's DataCategories.schemas); a newer one is left alone.</summary>
    private static readonly Dictionary<string, int> Schemas = new() { ["dictionary"] = 2, ["course"] = 1, ["audio"] = 1, ["pictures"] = 1 };

    public static string DictionaryFile => Path.Combine(Paths.Data, "dictionary.db");
    public static string CourseFile => Path.Combine(Paths.Data, "course.db");

    /// <summary>The kanji pictures: a SQLite file with the table kanji_picture. Missing until the pack is downloaded.</summary>
    public static string PicturesFile => Path.Combine(Paths.Data, "pictures.sql");

    /// <summary>The kana voice and any other recorded files, one file each, as the phone keeps them (data/audio).</summary>
    public static string AudioFolder => Path.Combine(Paths.Data, "audio");

    private static readonly Regex AudioName = new(@"^[A-Za-z0-9._-]+\.(opus|wav|mp3)$", RegexOptions.Compiled);

    /// <summary>Why an optional pack could not be fetched in the last update, or null. The update itself still went through.</summary>
    public static string? OptionalProblem { get; private set; }
    private static string VersionsFile => Path.Combine(Paths.Data, "versions.json");

    /// <summary>True when both databases are here. The optional packs are not needed for this.</summary>
    public static bool Ready => File.Exists(DictionaryFile) && File.Exists(CourseFile);

    public static bool HasPictures => File.Exists(PicturesFile);

    /// <summary>The installed version of each category, as data.json numbered them.</summary>
    public static Dictionary<string, int> Installed()
    {
        try
        {
            return File.Exists(VersionsFile)
                ? JsonSerializer.Deserialize<Dictionary<string, int>>(File.ReadAllText(VersionsFile)) ?? []
                : [];
        }
        catch
        {
            return [];
        }
    }

    [GeneratedRegex(@"^data-v(\d+)$")]
    private static partial Regex DataTag();

    private static HttpClient Client()
    {
        var client = new HttpClient { Timeout = TimeSpan.FromMinutes(10) };
        client.DefaultRequestHeaders.UserAgent.Add(new ProductInfoHeaderValue("Nihonjo-Windows", "0.1"));
        client.DefaultRequestHeaders.Accept.Add(new MediaTypeWithQualityHeaderValue("application/vnd.github+json"));
        return client;
    }

    /// <summary>
    /// Downloads every category whose version went up (all of them the first time). [progress] gets a line
    /// to show and a fraction from 0 to 1. Returns how many categories were updated. The optional packs
    /// (audio, pictures) are fetched too unless [withOptional] is off; when one of them fails the update
    /// still goes through and <see cref="OptionalProblem"/> says what happened.
    /// </summary>
    public static async Task<int> Update(Action<string, double> progress, CancellationToken cancel = default, bool withOptional = true)
    {
        OptionalProblem = null;
        using var client = Client();
        progress("Looking for the newest study data…", 0);
        var releases = JsonDocument.Parse(await client.GetStringAsync($"https://api.github.com/repos/{Repo}/releases?per_page=100", cancel));
        var newest = releases.RootElement.EnumerateArray()
            .Select(r => r.GetProperty("tag_name").GetString() ?? "")
            .Select(tag => (tag, m: DataTag().Match(tag)))
            .Where(x => x.m.Success)
            .OrderByDescending(x => int.Parse(x.m.Groups[1].Value))
            .Select(x => x.tag)
            .FirstOrDefault() ?? throw new InvalidOperationException("No study data release was found.");

        var index = JsonDocument.Parse(await client.GetStringAsync($"https://github.com/{Repo}/releases/download/{newest}/data.json", cancel));
        var categories = index.RootElement.GetProperty("categories");
        var installed = Installed();
        var names = withOptional ? Needed.Concat(Optional).ToArray() : Needed;
        var updated = 0;
        var problems = new List<string>();
        for (var i = 0; i < names.Length; i++)
        {
            var name = names[i];
            var required = Needed.Contains(name);
            JsonElement entry;
            if (required) entry = categories.GetProperty(name);
            else if (!categories.TryGetProperty(name, out entry)) continue;
            var version = entry.GetProperty("version").GetInt32();
            if (!required && entry.TryGetProperty("schema", out var schema) && schema.GetInt32() > Schemas[name]) continue;
            if (installed.GetValueOrDefault(name) >= version && CategoryHere(name)) continue;
            try
            {
                await Fetch(client, newest, name, entry, i, names.Length, progress, cancel);
                installed[name] = version;
                File.WriteAllText(VersionsFile, JsonSerializer.Serialize(installed));
                updated++;
            }
            catch (Exception e) when (!required && e is not OperationCanceledException)
            {
                Log.Write($"study data {name}: {e.Message}");
                problems.Add(Label(name));
            }
        }
        if (problems.Count > 0)
            OptionalProblem = $"Could not get {string.Join(" and ", problems)}. Check for new study data again later; the rest is up to date.";
        progress("Study data is up to date.", 1);
        return updated;
    }

    private static bool CategoryHere(string name) => name switch
    {
        "dictionary" => File.Exists(DictionaryFile),
        "course" => File.Exists(CourseFile),
        "pictures" => File.Exists(PicturesFile),
        _ => Directory.Exists(AudioFolder) && Directory.EnumerateFiles(AudioFolder).Any(),
    };

    private static string Label(string name) => name switch
    {
        "dictionary" => "the dictionary",
        "course" => "the course",
        "audio" => "the kana voice",
        _ => "the kanji pictures",
    };

    /// <summary>Downloads one category's zip, checks it, and puts what is in it in place.</summary>
    private static async Task Fetch(HttpClient client, string newest, string name, JsonElement entry, int position, int count,
        Action<string, double> progress, CancellationToken cancel)
    {
        var file = entry.GetProperty("file").GetString()!;
        var tag = entry.TryGetProperty("tag", out var t) ? t.GetString()! : newest;
        var size = entry.TryGetProperty("size", out var s) ? s.GetInt64() : 0;
        var sha = entry.GetProperty("sha256").GetString()!;
        var label = Label(name);

        var zipPath = Path.Combine(Paths.Data, name + ".zip.part");
        await using (var response = await client.GetStreamAsync($"https://github.com/{Repo}/releases/download/{tag}/{file}", cancel))
        await using (var output = File.Create(zipPath))
        {
            var buffer = new byte[1 << 16];
            long done = 0;
            int read;
            while ((read = await response.ReadAsync(buffer, cancel)) > 0)
            {
                await output.WriteAsync(buffer.AsMemory(0, read), cancel);
                done += read;
                var part = size > 0 ? (double)done / size : 0.5;
                progress($"Downloading {label}… {done / 1_048_576.0:0.0} MB", (position + part * 0.9) / count);
            }
        }

        progress($"Checking {label}…", (position + 0.95) / count);
        string hash;
        await using (var check = File.OpenRead(zipPath))
            hash = Convert.ToHexStringLower(await SHA256.HashDataAsync(check, cancel));
        if (!string.Equals(hash, sha, StringComparison.OrdinalIgnoreCase))
        {
            File.Delete(zipPath);
            throw new InvalidDataException($"The download of {label} was damaged. Try again.");
        }

        try
        {
            using var zip = ZipFile.OpenRead(zipPath);
            var db = zip.Entries.FirstOrDefault(e => e.Name.Equals(name + ".sql", StringComparison.OrdinalIgnoreCase))
                     ?? zip.Entries.First(e => e.Name.EndsWith(".sql", StringComparison.OrdinalIgnoreCase));
            var temp = Path.Combine(Paths.Data, name + ".sql.new");
            db.ExtractToFile(temp, overwrite: true);
            try
            {
                switch (name)
                {
                    case "dictionary":
                    case "course":
                        Microsoft.Data.Sqlite.SqliteConnection.ClearAllPools();
                        File.Move(temp, name == "dictionary" ? DictionaryFile : CourseFile, overwrite: true);
                        break;
                    case "pictures":
                        CheckTable(temp, "kanji_picture");
                        Microsoft.Data.Sqlite.SqliteConnection.ClearAllPools();
                        File.Move(temp, PicturesFile, overwrite: true);
                        break;
                    default:
                        InstallAudio(temp);
                        break;
                }
            }
            finally
            {
                if (File.Exists(temp)) File.Delete(temp);
            }
        }
        finally
        {
            File.Delete(zipPath);
        }
    }

    /// <summary>SQLite must open the file and find [table] filled, as the phone checks before it keeps a pack.</summary>
    private static void CheckTable(string file, string table)
    {
        using var db = new Microsoft.Data.Sqlite.SqliteConnection(new Microsoft.Data.Sqlite.SqliteConnectionStringBuilder
        {
            DataSource = file,
            Mode = Microsoft.Data.Sqlite.SqliteOpenMode.ReadOnly,
            Pooling = false,
        }.ToString());
        db.Open();
        using var command = db.CreateCommand();
        command.CommandText = $"SELECT COUNT(*) FROM {table}";
        if (Convert.ToInt64(command.ExecuteScalar()) <= 0) throw new InvalidDataException($"{table} is empty");
    }

    /// <summary>Writes each row of audio_file (name, data) to the audio folder, when the name is a plain audio file name.</summary>
    private static void InstallAudio(string file)
    {
        using var db = new Microsoft.Data.Sqlite.SqliteConnection(new Microsoft.Data.Sqlite.SqliteConnectionStringBuilder
        {
            DataSource = file,
            Mode = Microsoft.Data.Sqlite.SqliteOpenMode.ReadOnly,
            Pooling = false,
        }.ToString());
        db.Open();
        using var command = db.CreateCommand();
        command.CommandText = "SELECT name, data FROM audio_file";
        Directory.CreateDirectory(AudioFolder);
        var written = 0;
        using var reader = command.ExecuteReader();
        while (reader.Read())
        {
            var fileName = reader.GetString(0);
            if (!AudioName.IsMatch(fileName)) continue;
            var target = Path.Combine(AudioFolder, fileName);
            var part = target + ".new";
            File.WriteAllBytes(part, (byte[])reader[1]);
            File.Move(part, target, overwrite: true);
            written++;
        }
        if (written == 0) throw new InvalidDataException("audio_file is empty");
    }
}
