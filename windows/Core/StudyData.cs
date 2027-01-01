using System.IO.Compression;
using System.Net.Http.Headers;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nihonjo.Core;

/// <summary>
/// The study data, from the newest data release (data-vN) of the Nihonjo repository, the same files the
/// phones download: the dictionary (kanji, words, sentences, strokes) and the course (grammar, kanji order).
/// Each zip is checked against data.json's SHA-256 before its database replaces the old one.
/// </summary>
public static partial class StudyData
{
    private const string Repo = "Arkhins-0/Nihonjo";
    private static readonly string[] Needed = ["dictionary", "course"];

    public static string DictionaryFile => Path.Combine(Paths.Data, "dictionary.db");
    public static string CourseFile => Path.Combine(Paths.Data, "course.db");
    private static string VersionsFile => Path.Combine(Paths.Data, "versions.json");

    /// <summary>True when both databases are here.</summary>
    public static bool Ready => File.Exists(DictionaryFile) && File.Exists(CourseFile);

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
    /// to show and a fraction from 0 to 1. Returns how many categories were updated.
    /// </summary>
    public static async Task<int> Update(Action<string, double> progress, CancellationToken cancel = default)
    {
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
        var updated = 0;
        for (var i = 0; i < Needed.Length; i++)
        {
            var name = Needed[i];
            var entry = categories.GetProperty(name);
            var version = entry.GetProperty("version").GetInt32();
            var target = name == "dictionary" ? DictionaryFile : CourseFile;
            if (installed.GetValueOrDefault(name) >= version && File.Exists(target)) continue;

            var file = entry.GetProperty("file").GetString()!;
            var tag = entry.TryGetProperty("tag", out var t) ? t.GetString()! : newest;
            var size = entry.TryGetProperty("size", out var s) ? s.GetInt64() : 0;
            var sha = entry.GetProperty("sha256").GetString()!;
            var label = name == "dictionary" ? "the dictionary" : "the course";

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
                    progress($"Downloading {label}… {done / 1_048_576.0:0.0} MB", (i + part * 0.9) / Needed.Length);
                }
            }

            progress($"Checking {label}…", (i + 0.95) / Needed.Length);
            string hash;
            await using (var check = File.OpenRead(zipPath))
                hash = Convert.ToHexStringLower(await SHA256.HashDataAsync(check, cancel));
            if (!string.Equals(hash, sha, StringComparison.OrdinalIgnoreCase))
            {
                File.Delete(zipPath);
                throw new InvalidDataException($"The download of {label} was damaged. Try again.");
            }

            using (var zip = ZipFile.OpenRead(zipPath))
            {
                var db = zip.Entries.First(e => e.Name.EndsWith(".sql", StringComparison.OrdinalIgnoreCase));
                var temp = target + ".new";
                db.ExtractToFile(temp, overwrite: true);
                Microsoft.Data.Sqlite.SqliteConnection.ClearAllPools();
                File.Move(temp, target, overwrite: true);
            }
            File.Delete(zipPath);
            installed[name] = version;
            File.WriteAllText(VersionsFile, JsonSerializer.Serialize(installed));
            updated++;
        }
        progress("Study data is up to date.", 1);
        return updated;
    }
}
