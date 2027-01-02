using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Windows.System;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// "Check for updates" as one row of a list group (Help and links, About): a Check button; the answer
/// replaces the words under the name. When a newer Windows app is out, a button opens the downloads
/// page in the browser. Nothing is downloaded or run. Use <c>new UpdateRow()</c> as a row.
/// </summary>
public sealed class UpdateRow : Grid
{
    private static readonly Windows.UI.Color Grey = Theme.C(0x55556A);
    private bool _busy;
    private AppUpdateResult? _result;

    public UpdateRow()
    {
        Draw();
    }

    private void Draw()
    {
        var color = _result?.Kind switch
        {
            AppUpdateKind.Newer => Theme.Of(Tint.Words),
            AppUpdateKind.Failed => Theme.Wrong,
            AppUpdateKind.UpToDate => Theme.Right,
            _ => Grey,
        };
        var detail = _busy ? "Checking for updates…" : _result?.Message ?? "Looks for a newer Nihonjo for Windows.";
        UIElement trailing;
        if (_result?.Kind == AppUpdateKind.Newer && !_busy)
        {
            var open = Kit.Pill("Open the download page", () => _ = Launcher.LaunchUriAsync(new Uri(AppUpdate.DownloadsUrl)), color, 36);
            var again = Kit.Pill("Check again", Check, height: 36);
            trailing = Kit.Row(8, again, open);
        }
        else
        {
            var check = Kit.Pill(_busy ? "Checking…" : "Check", Check, height: 36);
            check.IsEnabled = !_busy;
            trailing = check;
        }
        Children.Clear();
        Children.Add(Kit.ListRow("更", "Check for updates", detail, color, trailing: trailing));
    }

    private async void Check()
    {
        if (_busy) return;
        _busy = true;
        Draw();
        _result = await AppUpdate.Check();
        _busy = false;
        Draw();
    }
}
