using System.Net.Http.Headers;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nihonjo.Core;

/// <summary>What a check for a newer Windows app found.</summary>
public enum AppUpdateKind { UpToDate, Newer, Failed }

/// <param name="Kind">What was found.</param>
/// <param name="Version">The newer version, when there is one.</param>
/// <param name="Message">One plain sentence to show.</param>
public sealed record AppUpdateResult(AppUpdateKind Kind, string Version, string Message);

/// <summary>
/// Looks for a newer Windows app, in the same place the phone looks: the releases of the Nihonjo
/// repository on GitHub (the phone reads them in its updater, GitHubReleases.kt). A release counts for
/// Windows only when it carries a file named like Nihonjo-Windows-0.2.0.zip (or .exe, .msi, .msix): the
/// number in that name is the Windows app's version, since the release's own tag is the phone's.
/// Releases with no such file offer no Windows build, and then the answer is that the app is up to date.
/// Nothing is ever downloaded or run: the notice opens the downloads page in the browser.
/// </summary>
public static partial class AppUpdate
{
    public const string DownloadsUrl = "https://nihonjo.arkhins.com/downloads/";
    private const string Repo = "Arkhins-0/Nihonjo";

    [GeneratedRegex(@"windows[-_ ]?v?(\d+(?:\.\d+){1,3})\.(?:zip|exe|msi|msix)$", RegexOptions.IgnoreCase)]
    private static partial Regex WindowsAsset();

    /// <summary>Checks now. Never throws: a network problem comes back as a Failed result with a sentence.</summary>
    public static async Task<AppUpdateResult> Check(CancellationToken cancel = default)
    {
        var current = Changelog.Current;
        try
        {
            using var client = new HttpClient { Timeout = TimeSpan.FromSeconds(20) };
            client.DefaultRequestHeaders.UserAgent.Add(new ProductInfoHeaderValue("Nihonjo-Windows", current));
            client.DefaultRequestHeaders.Accept.Add(new MediaTypeWithQualityHeaderValue("application/vnd.github+json"));
            using var response = await client.GetAsync($"https://api.github.com/repos/{Repo}/releases?per_page=30", cancel);
            if ((int)response.StatusCode is 403 or 429)
                return new(AppUpdateKind.Failed, "", "The release list has been asked too often from this network in the last hour. Try again later.");
            if (!response.IsSuccessStatusCode)
                return new(AppUpdateKind.Failed, "", $"Could not check for updates ({(int)response.StatusCode}). Try again later.");
            using var releases = JsonDocument.Parse(await response.Content.ReadAsStringAsync(cancel));

            string? best = null;
            foreach (var release in releases.RootElement.EnumerateArray())
            {
                // A draft or a pre-release is never offered, as on the phone.
                if (Flag(release, "draft") || Flag(release, "prerelease")) continue;
                if (!release.TryGetProperty("assets", out var assets) || assets.ValueKind != JsonValueKind.Array) continue;
                foreach (var asset in assets.EnumerateArray())
                {
                    var name = asset.TryGetProperty("name", out var n) ? n.GetString() ?? "" : "";
                    var match = WindowsAsset().Match(name);
                    if (match.Success && (best == null || IsNewer(match.Groups[1].Value, best))) best = match.Groups[1].Value;
                }
            }

            if (best != null && IsNewer(best, current))
                return new(AppUpdateKind.Newer, best, $"Nihonjo for Windows {best} is out. You have {current}.");
            return new(AppUpdateKind.UpToDate, "", "You have the latest version of Nihonjo for Windows.");
        }
        catch (OperationCanceledException) when (cancel.IsCancellationRequested)
        {
            return new(AppUpdateKind.Failed, "", "The check was stopped.");
        }
        catch (Exception e)
        {
            Log.Write("app update check: " + e.Message);
            return new(AppUpdateKind.Failed, "", "Could not check for updates. Check the internet connection and try again.");
        }
    }

    private static bool Flag(JsonElement release, string name) =>
        release.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.True;

    /// <summary>Whether [remote] is a newer version than [local]: dotted numbers, a missing part counts as 0.</summary>
    public static bool IsNewer(string remote, string local)
    {
        var r = Segments(remote);
        var l = Segments(local);
        for (var i = 0; i < Math.Max(r.Length, l.Length); i++)
        {
            var a = i < r.Length ? r[i] : 0;
            var b = i < l.Length ? l[i] : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    private static int[] Segments(string version) =>
        version.Trim().TrimStart('v', 'V').Split('-', '+')[0].Split('.')
            .Select(part => int.TryParse(new string(part.TakeWhile(char.IsDigit).ToArray()), out var n) ? n : 0).ToArray();
}
