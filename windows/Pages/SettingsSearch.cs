using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Windows.System;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>One setting that can be found: its name, the words it can be found by, and where it lives.</summary>
/// <param name="Title">The name as the settings page shows it.</param>
/// <param name="Glyph">The kanji tile of its row.</param>
/// <param name="Group">The settings group: course, lessons, sound, look, data, help, or account.</param>
/// <param name="Words">More words that find it, in lower case.</param>
public sealed record SettingEntry(string Title, string Glyph, string Group, string Words);

/// <summary>
/// The You page's search field: type a word ("voice", "theme", "backup") and the settings that match
/// are listed with the page they are on ("You › Sound and alerts"); a click opens that page.
/// Entry point: <c>page.Children.Add(SettingsSearch.Build(Main, body))</c> where [body] is everything
/// else on the You page; while a word is typed the results take the place of [body].
/// </summary>
public static class SettingsSearch
{
    private static readonly (string Key, string Title, Tint Tint)[] Groups =
    [
        ("course", "Course", Tint.Kanji),
        ("lessons", "Lessons and practice", Tint.Grammar),
        ("sound", "Sound and alerts", Tint.Dialogue),
        ("look", "Look", Tint.Skill),
        ("data", "Data", Tint.Words),
        ("help", "Help and links", Tint.Sentences),
        ("account", "Account", Tint.Skill),
    ];

    /// <summary>Every setting in the settings groups and on the You page, as those pages list them.</summary>
    public static readonly SettingEntry[] Index =
    [
        // Course
        new("Goal", "級", "course", "level jlpt n5 n4 n3 n2 n1 target course teaches"),
        new("Start from", "始", "course", "level beginning known earlier levels skip"),
        new("Finish by", "試", "course", "exam date jlpt july december deadline no date own pace"),
        new("A date of your own", "日", "course", "deadline finish date calendar pick"),
        new("Pace", "歩", "course", "speed new kanji words grammar a day minutes relaxed steady fast"),
        new("Review before the exam", "復", "course", "review days last days exam mock"),
        new("Learning now", "今", "course", "plan level days left new material"),
        new("A day", "日", "course", "plan today daily"),
        new("New material ends", "終", "course", "plan finish end date"),
        new("Most new kanji a day", "字", "course", "daily most limit maximum kanji"),
        new("Most new words a day", "語", "course", "daily most limit maximum words vocabulary"),
        new("Most reading passages a day", "読", "course", "daily most limit maximum reading passages"),
        new("Most reviews a day", "復", "course", "daily most limit maximum reviews cards"),
        new("A study day starts at", "時", "course", "day start reset hour midnight time 4 am"),

        // Lessons and practice
        new("Readings over kanji", "読", "lessons", "furigana reading mode hiragana learned kanji every never ruby"),

        // Sound and alerts
        new("Japanese voice", "声", "sound", "add voice install windows speech no sound missing"),
        new("Read answers aloud", "音", "sound", "speak audio sound voice answer play"),
        new("Speed", "遅", "sound", "slow normal voice speech rate"),
        new("Women's voice", "声", "sound", "voice woman female speech choose"),
        new("Men's voice", "人", "sound", "voice man male speech choose"),

        // Look
        new("Theme", "色", "look", "light dark black system night mode appearance"),
        new("Accent colour", "色", "look", "color accent rose sakura palette swatch"),

        // Data
        new("Study data", "落", "data", "update download dictionary course audio pictures version check new"),
        new("Back up progress", "記", "data", "backup save export file documents"),
        new("Restore from a backup", "戻", "data", "backup restore import file replace"),
        new("Open the data folder", "開", "data", "files folder explorer location progress"),

        // Help and links
        new("Keyboard shortcuts", "鍵", "help", "keys keyboard hotkeys ctrl alt esc"),
        new("Website", "網", "help", "nihonjo.arkhins.com web site"),
        new("Downloads", "落", "help", "download page phone app install"),
        new("Sponsor", "援", "help", "support github donate"),
        new("Buy me a coffee", "茶", "help", "support donate thanks"),
        new("Credits", "情", "help", "about arkhins studio made by"),
        new("Version", "版", "help", "about app number"),
        new("What's new", "新", "help", "changelog changes release notes updates version"),
        new("Check for updates", "新", "help", "update newer version download app"),

        // You page itself
        new("Account and sync", "同", "account", "sign in sign out email google sync phone cloud profile"),
    ];

    /// <summary>The entries that match what was typed, best first: every word typed must be in the name, the words or the page's name.</summary>
    public static List<SettingEntry> Find(string query)
    {
        var words = query.ToLowerInvariant().Split([' ', ',', '.', '-'], StringSplitOptions.RemoveEmptyEntries);
        if (words.Length == 0) return [];
        var found = new List<(SettingEntry Entry, int Score)>();
        foreach (var entry in Index)
        {
            var title = entry.Title.ToLowerInvariant();
            var group = GroupTitle(entry.Group).ToLowerInvariant();
            var score = 0;
            foreach (var word in words)
            {
                var s = Score(word, title, group, entry.Words);
                if (s == 0) { score = 0; break; }
                score += s;
            }
            if (score > 0) found.Add((entry, score));
        }
        return found.OrderByDescending(f => f.Score).Select(f => f.Entry).ToList();
    }

    private static int Score(string word, string title, string group, string words)
    {
        if (title.StartsWith(word)) return 6;
        if (title.Split(' ').Any(t => t.StartsWith(word))) return 5;
        if (title.Contains(word)) return 4;
        if (words.Split(' ').Any(t => t.StartsWith(word))) return 3;
        if (words.Contains(word)) return 2;
        if (group.Contains(word)) return 1;
        return 0;
    }

    private static string GroupTitle(string key) => Groups.First(g => g.Key == key).Title;

    /// <summary>Opens the page a setting is on.</summary>
    public static void Open(MainWindow main, SettingEntry entry)
    {
        if (entry.Group == "account") main.OpenAccount();
        else main.Push(new SettingsGroupPage(main, entry.Group));
    }

    /// <summary>
    /// The search field, with the page's own content under it. Typing swaps that content for the list of
    /// matching settings; clearing the field brings it back. Enter opens the first result.
    /// </summary>
    public static FrameworkElement Build(MainWindow main, UIElement body)
    {
        var field = Kit.Field("Search settings: voice, theme, backup…", 44);
        field.Margin = new Thickness(0, 0, 0, 14);
        Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(field, "Search settings");
        var results = new StackPanel { Visibility = Visibility.Collapsed };
        var host = new StackPanel();
        host.Children.Add(field);
        host.Children.Add(results);
        host.Children.Add(body);

        List<SettingEntry> shown = [];
        field.TextChanged += (_, _) =>
        {
            var query = field.Text.Trim();
            results.Children.Clear();
            shown = Find(query);
            var searching = query.Length > 0;
            results.Visibility = searching ? Visibility.Visible : Visibility.Collapsed;
            ((UIElement)body).Visibility = searching ? Visibility.Collapsed : Visibility.Visible;
            if (!searching) return;
            if (shown.Count == 0)
            {
                var none = Kit.Note("No setting matches that. Try another word, like voice, theme or backup.", 14);
                none.Margin = new Thickness(6, 4, 6, 0);
                results.Children.Add(none);
                return;
            }
            var rows = shown.Take(10).Select(entry =>
            {
                var (_, title, tint) = Groups.First(g => g.Key == entry.Group);
                return (UIElement?)Kit.ListRow(entry.Glyph, entry.Title, "You › " + title, Theme.Block(tint), onClick: () => Open(main, entry));
            }).ToArray();
            results.Children.Add(Kit.ListGroup(rows));
        };
        field.KeyDown += (_, e) =>
        {
            if (e.Key == VirtualKey.Enter && shown.Count > 0 && field.Text.Trim().Length > 0)
            {
                e.Handled = true;
                Open(main, shown[0]);
            }
            else if (e.Key == VirtualKey.Escape && field.Text.Length > 0)
            {
                e.Handled = true;
                field.Text = "";
            }
        };
        return host;
    }
}
