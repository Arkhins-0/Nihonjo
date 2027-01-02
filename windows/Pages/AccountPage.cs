using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The account: signing in (in the browser, on the Nihonjo website), how the sync with the account
/// stands, and the question asked when this PC and the account both changed. Signed out, the PC keeps
/// its progress to itself; signed in, it is the same progress as on the phone.
/// </summary>
public sealed partial class AccountPage : PageBase
{
    private string? _problem;
    // The answer picked to "both copies changed" that throws one copy away: asked once more before it is done.
    private SyncChoice? _asking;

    public AccountPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build(), 880));

    private Account Account => Main.Account;
    private Sync? Sync => Main.Sync;
    private static Color Teal => Theme.Of(Tint.Skill);
    private static Color Violet => Theme.Of(Tint.Dialogue);

    private void Redraw() => Shown(null);

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Account", "人", "You", back: Main.Back));
        if (Account.SignedIn) SignedIn(page);
        else SignedOut(page);
        return page;
    }

    // ---- Signed out

    private void SignedOut(StackPanel page)
    {
        var waiting = Account.SigningIn;
        var words = Kit.Column(6,
            Kit.T("One progress on this PC and your phone", 22, 700, tracking: -0.4),
            Kit.Note("Sign in and your cards, reviews, grammar, decks and settings are the same on every device. " +
                     "Study on the phone in the morning and the PC knows it in the evening.", 14.5));

        FrameworkElement action;
        if (waiting)
        {
            var line = Kit.Row(12,
                new ProgressRing { IsActive = true, Width = 20, Height = 20, Foreground = Kit.B(Teal) },
                Kit.T("Waiting for your browser. Sign in there and come back.", 14.5, 600, Theme.Ink, wrap: false));
            foreach (var child in line.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
            action = Kit.Column(14, line, Kit.Pill("Cancel", Account.CancelSignIn, height: 40));
        }
        else
        {
            action = Kit.Column(10,
                Kit.Main("Sign in", SignIn),
                Kit.Note("Opens nihonjo.arkhins.com in your browser, and comes back here by itself.", 12.5));
        }
        action.Margin = new Thickness(0, 14, 0, 0);
        words.Children.Add(action);
        page.Children.Add(Kit.Card(words, 26));

        if (_problem != null)
        {
            var note = Kit.SoftNote(_problem, Theme.Wrong, "Not signed in");
            note.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(note);
        }

        page.Children.Add(Kit.Section("How it works", "同期"));
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("受", "A new PC takes the account's progress", "Nothing studied here yet: the account's copy comes down by itself.", Teal),
            Kit.ListRow("送", "What you study here goes up", "At the next sync: when the app opens, and from the Sync button.", Teal),
            Kit.ListRow("比", "You decide when both changed", "Keep both, this PC's, or the account's. Nothing is replaced without asking.", Teal),
            Kit.ListRow("守", "Signing out keeps this PC's progress", "It stays here; the account keeps its copy too.", Teal)));
    }

    private async void SignIn()
    {
        if (Account.SigningIn) return;
        _problem = null;
        var signing = Account.SignIn();
        Redraw();
        _problem = await signing;
        if (_problem == null) Main.RunSync();
        Redraw();
    }

    // ---- Signed in

    private void SignedIn(StackPanel page)
    {
        var user = Account.User;
        var name = string.IsNullOrWhiteSpace(user?.Name) ? (string.IsNullOrWhiteSpace(user?.Email) ? "Signed in" : user!.Email) : user!.Name;
        var email = string.IsNullOrWhiteSpace(user?.Name) || string.IsNullOrWhiteSpace(user?.Email) ? "This PC syncs with your account" : user!.Email;
        var state = Sync?.State ?? SyncState.Off;
        var busy = Sync?.Busy ?? false;
        var newer = state == SyncState.NeedsChoice && Sync?.Diff == SyncDiff.RemoteUnsupported;

        var syncNow = Kit.Pill("Sync now", Main.RunSync, height: 36);
        syncNow.IsEnabled = !busy;
        FrameworkElement trailing = busy
            ? new ProgressRing { IsActive = true, Width = 22, Height = 22, Foreground = Kit.B(Teal), Margin = new Thickness(0, 0, 8, 0) }
            : syncNow;

        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("人", name, email, Violet, trailing: Kit.Pill("Sign out", SignOut, height: 36)),
            Kit.ListRow(newer ? "版" : Glyph(state), "Sync", Detail(state), MainWindow.SyncColor(state),
                value: busy ? null : newer ? "Update Nihonjo" : Sync?.Label, trailing: trailing)));

        if (state == SyncState.NeedsChoice) Choice(page);
        else _asking = null;

        if (state == SyncState.Failed && Sync?.Problem is { } problem)
        {
            var note = Kit.SoftNote(problem, Theme.Wrong, "Could not sync");
            note.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(note);
        }

        page.Children.Add(Kit.Section("The two copies", "記録"));
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("机", "This PC", Stamp(S.Store.Phone.Info, "Nothing studied here yet"), Theme.Of(Tint.Words)),
            Kit.ListRow("雲", "Your account", Sync?.Remote is { } remote ? Stamp(remote, "No progress saved yet") : "Not asked yet", Violet)));

        var foot = Kit.Note("Syncs when the app opens, when you come back to it after a while, and from Sync now. " +
                            "What you study in between waits as “Changes to upload”.", 12.5);
        foot.Margin = new Thickness(8, 14, 8, 0);
        page.Children.Add(foot);
    }

    private static string Glyph(SyncState state) => state switch
    {
        SyncState.Uploading => "送",
        SyncState.Downloading => "受",
        SyncState.Merging => "合",
        SyncState.NeedsChoice => "比",
        SyncState.Failed => "誤",
        _ => "同",
    };

    private string Detail(SyncState state) => state switch
    {
        SyncState.Checking => "Asking your account what it holds…",
        SyncState.Uploading => "Sending this PC's progress to your account. Keep the app open.",
        SyncState.Downloading => "Bringing your progress from your account to this PC. Keep the app open.",
        SyncState.Merging => "Joining this PC's progress with your account's. Keep the app open.",
        SyncState.ChangesToUpload => "What you studied here since the last sync is waiting to go up.",
        SyncState.NeedsChoice => Sync?.Diff == SyncDiff.RemoteUnsupported
            ? "Your account's copy is from a newer Nihonjo."
            : "This PC and your account both changed. Choose below.",
        SyncState.Failed => "The last sync did not finish. Your progress on this PC is unchanged.",
        _ => Sync?.SyncedAt is { } at ? "In step with your account since " + Time(at) : "In step with your account",
    };

    private static string Time(DateTimeOffset at)
    {
        var local = at.ToLocalTime();
        var time = local.ToString("HH:mm", CultureInfo.InvariantCulture);
        return local.Date == DateTime.Today ? time : Kit.Date(at) + ", " + time;
    }

    private static string Stamp(DataInfo info, string empty) =>
        info.DataTimestamp is { } ms ? "Last changed " + Time(DateTimeOffset.FromUnixTimeMilliseconds(ms)) : empty;

    private void SignOut()
    {
        Account.SignOut();
        _problem = null;
        _asking = null;
        Redraw();
    }

    // ---- Both copies changed

    private void Choice(StackPanel page)
    {
        if (Sync?.Diff == SyncDiff.RemoteUnsupported)
        {
            // A copy from a newer app is never read or replaced from here: there is nothing to choose.
            _asking = null;
            var newer = Kit.SoftNote("Your account's copy was made by a newer version of Nihonjo than this one. " +
                                     "Update Nihonjo on this PC, then sync again. Nothing was changed, here or in your account.",
                Theme.Wrong, "版  This PC's app is too old to sync");
            newer.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(newer);
            return;
        }

        page.Children.Add(Kit.Section("Both copies changed", "比較"));
        if (_asking is { } asked)
        {
            var account = asked == SyncChoice.KeepThisDevice;
            var title = account ? "Replace your account's copy with this PC's?" : "Replace this PC's progress with your account's?";
            var lost = account
                ? "What your other devices studied since their last sync with this PC is lost. They take this PC's progress at their next sync."
                : "What you studied on this PC since its last sync is lost.";
            var buttons = Kit.Row(8,
                Kit.Pill("Cancel", () => { _asking = null; Redraw(); }, height: 40),
                Kit.Pill(account ? "Replace the account's copy" : "Replace this PC's progress", () => Resolve(asked), Theme.Wrong, 40));
            buttons.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(Kit.TintCard(Kit.Column(4, Kit.T(title, 16, 700), Kit.T(lost, 14, 500, Theme.Ink), buttons), Theme.Wrong, 18));
            return;
        }

        var note = Kit.Note("This PC and your account each hold progress the other doesn't have. Pick what to keep.", 14);
        note.Margin = new Thickness(8, 0, 8, 10);
        page.Children.Add(note);
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("合", "Keep both", "Joins the two. Every review is kept, and for each card the later study wins.", Teal,
                onClick: () => Resolve(SyncChoice.KeepBoth)),
            Kit.ListRow("送", "Keep this PC's", "Your account's copy is replaced with this PC's progress.", Theme.Of(Tint.Words),
                onClick: () => Ask(SyncChoice.KeepThisDevice)),
            Kit.ListRow("受", "Keep the account's", "This PC's progress is replaced with your account's copy.", Violet,
                onClick: () => Ask(SyncChoice.KeepAccount))));
    }

    private void Ask(SyncChoice choice)
    {
        _asking = choice;
        Redraw();
    }

    private async void Resolve(SyncChoice choice)
    {
        _asking = null;
        if (Sync is not { } sync) return;
        try
        {
            await sync.Resolve(choice);
        }
        catch (Exception e)
        {
            Log.Write($"sync: {e.GetType().Name}: {e.Message}");
        }
        Redraw();
    }
}
