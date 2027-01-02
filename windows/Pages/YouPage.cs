using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The You section: where the learner stands in one solid block, then the six groups of settings as
/// colour blocks, each opening its own page. Nothing here is changed; it only leads to the groups.
/// </summary>
public sealed partial class YouPage : PageBase
{
    public YouPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build(), 980));

    private UIElement Build()
    {
        var outer = new StackPanel();
        var page = new StackPanel();
        outer.Children.Add(Kit.Header("You", "私", "Settings and progress on this PC"));
        // The search field sits above the page; a typed word lists the matching settings in its place.
        outer.Children.Add(SettingsSearch.Build(Main, page));
        page.Children.Add(Hero());

        page.Children.Add(Kit.Section("Account", "同期"));
        var account = Main.Account;
        var state = Main.Sync?.State ?? SyncState.Off;
        page.Children.Add(Kit.ListGroup(account.SignedIn
            ? Kit.ListRow("同", "Account and sync",
                string.IsNullOrWhiteSpace(account.User?.Email) ? "Signed in" : account.User!.Email,
                Theme.Of(Tint.Skill), value: Main.Sync?.Label, onClick: Main.OpenAccount)
            : Kit.ListRow("人", "Sign in to sync", "The same progress on this PC and your phone",
                Theme.Of(Tint.Dialogue), onClick: Main.OpenAccount)));

        page.Children.Add(Kit.Section("Settings", "設定"));
        var accent = Theme.Accent.Title;
        page.Children.Add(Kit.Tiles(3, 12,
            Block("course", "講", "Course", "Your level and the daily pace", Tint.Kanji, Kit.Level(S.Store.Level)),
            Block("lessons", "習", "Lessons and practice", "Furigana: the readings over kanji", Tint.Grammar),
            Block("sound", "音", "Sound and alerts", "The voice that reads answers", Tint.Dialogue),
            Block("look", "表", "Look", "Theme and accent colour", Tint.Skill, accent),
            Block("data", "記", "Data", "Study data and this PC's progress", Tint.Words),
            Block("help", "案", "Help and links", "Shortcuts, website and version", Tint.Sentences)));

        var version = typeof(MainWindow).Assembly.GetName().Version?.ToString(3) ?? "";
        var foot = Kit.Note($"Nihonjo for Windows {version} · nihonjo.arkhins.com", 12);
        foot.HorizontalAlignment = HorizontalAlignment.Center;
        foot.TextAlignment = TextAlignment.Center;
        foot.Margin = new Thickness(0, 28, 0, 4);
        page.Children.Add(foot);
        return outer;
    }

    private FrameworkElement Block(string key, string glyph, string title, string detail, Tint tint, string? figure = null) =>
        Kit.ColorBlock(glyph, title, detail, Theme.Block(tint), figure, () => Main.Push(new SettingsGroupPage(Main, key)));

    /// <summary>What the learner is studying, and how far it has come, as white figures on the accent.</summary>
    private FrameworkElement Hero()
    {
        var store = S.Store;
        var cards = store.Cards();
        var kanji = cards.Keys.Count(k => k.Kind == ItemKind.Kanji);
        var words = cards.Keys.Count(k => k.Kind == ItemKind.Word);
        var grammar = store.GrammarLearned().Count;
        var streak = S.Streak();

        var figures = Kit.Row(32,
            Kit.HeroFigure(streak.ToString(), streak == 1 ? "day in a row" : "days in a row"),
            Kit.HeroFigure(kanji.ToString(), "kanji learned"),
            Kit.HeroFigure(words.ToString(), "words learned"),
            Kit.HeroFigure(grammar.ToString(), "grammar points"));
        figures.Margin = new Thickness(0, 18, 0, 0);

        var body = Kit.Column(4,
            Kit.Eyebrow("You are studying"),
            Kit.T("JLPT " + Kit.Level(store.Level), 34, 700, Theme.White, wrap: false, tracking: -0.8),
            figures);
        if (store.FirstDay() is { } first)
        {
            var since = Kit.T("Studying since " + Kit.Date(first), 13.5, 600, Theme.White80, wrap: false);
            since.Margin = new Thickness(0, 16, 0, 0);
            body.Children.Add(since);
        }
        return Kit.Hero(Theme.AccentBlock, "私", body, artSize: 190);
    }
}
