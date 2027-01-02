using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The stamps of the course: streaks, kanji, words, grammar, reading and each level learned. An earned stamp
/// is a solid kanji seal in its colour, leaning as a stamp pressed by hand does; the rest are grey with how far
/// there is to go. Stamps earned since the page was last shown are marked New. Opened from Progress.
/// </summary>
public sealed partial class StampsPage : PageBase
{
    private static readonly double[] Tilt = [-9, 6, -4, 10, -7, 3];

    public StampsPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var record = StudyRecord.Of(S);
        var stamps = Stamps.Of(S, record);
        var earned = stamps.Count(s => s.Earned);

        // Earned since last shown: marked New once, then remembered on this device (seen_stamps).
        var seen = Stamps.Seen(S.Store);
        var fresh = stamps.Where(s => s.Earned && !seen.Contains(s.Caption)).Select(s => s.Caption).ToHashSet();
        Stamps.MarkSeen(S.Store, stamps.Where(s => s.Earned).Select(s => s.Caption));

        var page = new StackPanel();
        page.Children.Add(Kit.Header("Stamps", "印", $"{earned} of {stamps.Count} earned", back: Main.Back));
        page.Children.Add(Kit.Note("A stamp is earned by a streak, or by how many kanji, words, grammar points and reading passages you have learned, and for each level of the course you have moved past.", 13.5));
        if (fresh.Count > 0)
        {
            var news = Kit.SoftNote(fresh.Count == 1 ? "1 new stamp since you last looked." : $"{fresh.Count} new stamps since you last looked.", Theme.Of(Tint.Sentences));
            news.Margin = new Thickness(0, 14, 0, 0);
            page.Children.Add(news);
        }

        // Each kind in its own section; earned first so a new one is easy to find.
        var groups = new (string Title, string Glyph, Func<Stamp, bool> Of)[]
        {
            ("Streaks", "続", s => !IsLevel(s) && s.Tint == Tint.Dialogue),
            ("Kanji", "字", s => !IsLevel(s) && s.Tint == Tint.Kanji),
            ("Words", "語", s => !IsLevel(s) && s.Tint == Tint.Words),
            ("Grammar", "法", s => !IsLevel(s) && s.Tint == Tint.Grammar),
            ("Reading", "読", s => !IsLevel(s) && s.Tint == Tint.Sentences),
        };
        var used = new HashSet<Stamp>();
        foreach (var (title, glyph, of) in groups)
        {
            var group = stamps.Where(s => !used.Contains(s) && of(s)).ToList();
            if (group.Count == 0) continue;
            used.UnionWith(group);
            page.Children.Add(Section(title, glyph, group, stamps, fresh));
        }
        var levels = stamps.Where(s => !used.Contains(s)).ToList();
        if (levels.Count > 0) page.Children.Add(Section("Levels", "級", levels, stamps, fresh));
        return page;
    }

    private static bool IsLevel(Stamp s) => s.Caption.EndsWith(" learned", StringComparison.Ordinal);

    private static UIElement Section(string title, string glyph, List<Stamp> group, List<Stamp> all, HashSet<string> fresh)
    {
        var count = group.Count(s => s.Earned);
        var seals = new WrapPanel { Spacing = 18, LineSpacing = 18 };
        foreach (var stamp in group.OrderByDescending(s => s.Earned).ThenBy(s => all.IndexOf(s)))
            seals.Children.Add(Seal(stamp, all.IndexOf(stamp), fresh.Contains(stamp.Caption)));
        var head = Kit.Section(title, glyph, Kit.T($"{count} of {group.Count}", 14, 600, Theme.Muted, wrap: false));
        var column = new StackPanel();
        column.Children.Add(head);
        seals.Margin = new Thickness(4, 4, 0, 0);
        column.Children.Add(seals);
        return column;
    }

    /// <summary>One stamp: a solid kanji tile in its colour once earned, grey until then, with its name under it.</summary>
    private static FrameworkElement Seal(Stamp stamp, int seed, bool fresh)
    {
        var color = Theme.Block(stamp.Tint);
        var glyphSize = stamp.Glyph.Length switch { 1 => 30.0, 2 => 22.0, _ => 17.0 };
        var tile = Kit.GlyphTile(stamp.Glyph, color, 72, locked: !stamp.Earned);
        // The glyph is sized for one kanji: two or three are set smaller so they fit the seal.
        if (tile.Child is TextBlock text && stamp.Glyph.All(c => c >= 0x2E80)) text.FontSize = glyphSize;
        if (stamp.Earned) tile.RenderTransform = new RotateTransform { Angle = Tilt[seed % Tilt.Length], CenterX = 36, CenterY = 36 };
        tile.HorizontalAlignment = HorizontalAlignment.Center;
        tile.Margin = new Thickness(0, 6, 0, 0);

        var column = Kit.Column(5, tile);
        if (fresh)
        {
            var chip = Kit.Chip("New", color, solid: true);
            chip.HorizontalAlignment = HorizontalAlignment.Center;
            column.Children.Add(chip);
        }
        var name = Kit.T(stamp.Caption, 13, 700, stamp.Earned ? Theme.Ink : Theme.Muted, lines: 2);
        name.TextAlignment = TextAlignment.Center;
        name.HorizontalAlignment = HorizontalAlignment.Center;
        column.Children.Add(name);
        if (!stamp.Earned && stamp.Goal > 1)
        {
            var far = Kit.Note($"{Math.Min(stamp.Reached, stamp.Goal):N0} / {stamp.Goal:N0}", 11.5, Theme.Faint);
            far.HorizontalAlignment = HorizontalAlignment.Center;
            column.Children.Add(far);
        }
        column.Width = 104;
        ToolTipService.SetToolTip(column, stamp.Earned ? stamp.Deed : $"{stamp.Deed}: {Math.Min(stamp.Reached, stamp.Goal):N0} of {stamp.Goal:N0}");
        return column;
    }
}
