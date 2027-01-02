using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// What's new: each version of the Windows app with its day and its change groups, then the
/// course and study changes of the phone app that the Windows app shares. Opened from You, Help and
/// links, and once after the app was updated to a new version (see <see cref="Changelog.ShowAfterUpdate"/>).
/// </summary>
public sealed class WhatsNewPage : PageBase
{
    private static readonly Tint[] GroupTints = [Tint.Kanji, Tint.Words, Tint.Grammar, Tint.Sentences, Tint.Dialogue, Tint.Skill];

    public WhatsNewPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        if (arg != null) ScrollToTop();
        Changelog.MarkSeen(S.Store);
        Set(Scroll(Build(), 880));
    }

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("What's new", "新", "You", back: Main.Back));

        page.Children.Add(Kit.Section("Nihonjo for Windows", "窓"));
        Releases(page, Changelog.Windows);

        page.Children.Add(Kit.Section("Shared with the phone app", "共"));
        var note = Kit.Note("Changes to the course and to studying that the phone app made and this app shares. The phone's own version numbers are shown.", 13);
        note.Margin = new Thickness(6, 0, 6, 0);
        page.Children.Add(note);
        Releases(page, Changelog.Shared);
        return page;
    }

    private static void Releases(StackPanel page, ChangeRelease[] releases)
    {
        for (var i = 0; i < releases.Length; i++)
        {
            var release = releases[i];
            var latest = i == 0;
            var tag = Kit.Chip(release.Version, latest ? Theme.Primary : null, solid: latest);
            var date = Kit.T(Kit.Date(release.Date), 13, 600, Theme.Muted, wrap: false);
            date.VerticalAlignment = VerticalAlignment.Center;
            var head = Kit.Split(tag, date, 12);
            head.Margin = new Thickness(6, i == 0 ? 14 : 26, 6, 6);
            page.Children.Add(head);

            var rows = new List<UIElement?>();
            for (var g = 0; g < release.Groups.Length; g++)
            {
                var group = release.Groups[g];
                var color = latest ? Theme.Of(GroupTints[g % GroupTints.Length]) : Theme.Muted;
                rows.Add(Group(group, color));
            }
            page.Children.Add(Kit.ListGroup(rows.ToArray()));
        }
    }

    private static FrameworkElement Group(ChangeGroup group, Color color)
    {
        var column = Kit.Column(6);
        if (group.Title != null) column.Children.Add(Kit.T(group.Title, 14, 700, color));
        foreach (var line in group.Lines)
        {
            var dot = new Border
            {
                Width = 6, Height = 6, CornerRadius = new CornerRadius(3), Background = Kit.B(color),
                Margin = new Thickness(0, 8, 0, 0), VerticalAlignment = VerticalAlignment.Top,
            };
            var text = Kit.T(line, 14, 500, Theme.Ink);
            var row = new Grid { ColumnSpacing = 10 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(dot);
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            column.Children.Add(row);
        }
        column.Margin = new Thickness(8, 10, 8, 10);
        return column;
    }
}
