using System.Globalization;
using System.Text.Json;

namespace Nihonjo.Core;

/// <summary>What is newer in the study data: the names of the categories (dictionary, course, audio, pictures).</summary>
public sealed record StudyDataNews(string[] Names)
{
    /// <summary>In words: "the dictionary and the course".</summary>
    public string Summary => Names.Length switch
    {
        0 => "",
        1 => StudyData.Describe(Names[0]),
        _ => string.Join(", ", Names.Take(Names.Length - 1).Select(StudyData.Describe)) + " and " + StudyData.Describe(Names[^1]),
    };
}

/// <summary>
/// The quiet check at start, as the phone tells the learner when newer study data is out. It looks at
/// most once a day (a PC-only setting), remembers what it found so the notice stays until the data is
/// updated or the learner says Later (which hides it until the next day), and never shows an error.
/// </summary>
public static partial class StudyData
{
    private const string CheckedKey = "study_data_checked";
    private const string RemoteKey = "study_data_remote";
    private const string LaterKey = "study_data_later";

    /// <summary>The category in words: "the dictionary", "the kana voice".</summary>
    internal static string Describe(string name) => Label(name);

    private static string Today => DateTime.Now.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

    /// <summary>
    /// Looks for newer study data, at most once a day, and returns what is newer, or null for nothing
    /// (up to date, no connection, Later pressed today, or the data is not installed yet). Call it at
    /// start without awaiting anything else; it is safe to call again, and it never throws.
    /// </summary>
    public static async Task<StudyDataNews?> CheckQuiet(UserStore store, CancellationToken cancel = default)
    {
        try
        {
            if (!Ready) return null;
            if (store.Get(CheckedKey, "") != Today)
            {
                var remote = await Remote(cancel);
                if (remote != null)
                {
                    store.Set(RemoteKey, JsonSerializer.Serialize(remote));
                    store.Set(CheckedKey, Today);
                    store.Set(LaterKey, "");
                }
            }
        }
        catch (Exception e) when (e is not OperationCanceledException)
        {
            Log.Write("study data check: " + e.Message);
        }
        return Pending(store);
    }

    /// <summary>What the last check found that is still newer than what is installed, or null (also null after Later today).</summary>
    public static StudyDataNews? Pending(UserStore store)
    {
        try
        {
            if (!Ready || store.Get(LaterKey, "") == Today) return null;
            var text = store.Get(RemoteKey, "");
            if (text.Length == 0) return null;
            var remote = JsonSerializer.Deserialize<Dictionary<string, int>>(text) ?? [];
            var installed = Installed();
            var names = remote.Where(kv => installed.GetValueOrDefault(kv.Key) < kv.Value || !CategoryHere(kv.Key))
                .Select(kv => kv.Key)
                .OrderBy(name => Array.IndexOf(["dictionary", "course", "audio", "pictures"], name))
                .ToArray();
            return names.Length == 0 ? null : new StudyDataNews(names);
        }
        catch
        {
            return null;
        }
    }

    /// <summary>"Later": the notice is hidden until tomorrow's check.</summary>
    public static void Later(UserStore store) => store.Set(LaterKey, Today);

    /// <summary>After an update: forget what was found, so the notice is gone until a new check finds more.</summary>
    public static void ClearNews(UserStore store) => store.Set(RemoteKey, "");

    /// <summary>The newest data release's version of each category this app reads, or null when it cannot be read.</summary>
    private static async Task<Dictionary<string, int>?> Remote(CancellationToken cancel)
    {
        using var client = Client();
        client.Timeout = TimeSpan.FromSeconds(20);
        var releases = JsonDocument.Parse(await client.GetStringAsync($"https://api.github.com/repos/{Repo}/releases?per_page=100", cancel));
        var newest = releases.RootElement.EnumerateArray()
            .Select(r => r.GetProperty("tag_name").GetString() ?? "")
            .Select(tag => (tag, m: DataTag().Match(tag)))
            .Where(x => x.m.Success)
            .OrderByDescending(x => int.Parse(x.m.Groups[1].Value))
            .Select(x => x.tag)
            .FirstOrDefault();
        if (newest == null) return null;

        var index = JsonDocument.Parse(await client.GetStringAsync($"https://github.com/{Repo}/releases/download/{newest}/data.json", cancel));
        var categories = index.RootElement.GetProperty("categories");
        var found = new Dictionary<string, int>();
        foreach (var name in Needed.Concat(Optional))
        {
            if (!categories.TryGetProperty(name, out var entry)) continue;
            // A layout this app does not read is left alone, as Update does for the optional packs.
            if (!Needed.Contains(name) && entry.TryGetProperty("schema", out var schema) && schema.GetInt32() > Schemas[name]) continue;
            found[name] = entry.GetProperty("version").GetInt32();
        }
        return found;
    }
}
