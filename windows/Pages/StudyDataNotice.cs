using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The notice that newer study data is out, as a card for the Study page (like StudyHomePage.VoiceNote):
/// "Update" gets it, "Later" hides the card until tomorrow's check. Build it with
/// <see cref="Card"/>; it is null when nothing is newer. While updating it shows its own progress line.
/// </summary>
public sealed class StudyDataNotice : Grid
{
    private readonly MainWindow _main;
    private readonly StudyDataNews _news;
    private readonly Action _redraw;
    private bool _busy;
    private string _line = "";
    private double _fraction;
    private string? _error;

    private StudyDataNotice(MainWindow main, StudyDataNews news, Action redraw)
    {
        _main = main;
        _news = news;
        _redraw = redraw;
        Draw();
    }

    /// <summary>
    /// The card, or null when no newer study data was found (or Later was pressed today). [redraw] is the
    /// page's own redraw (for example <c>() =&gt; Shown(null)</c>): it is called after Later.
    /// </summary>
    public static FrameworkElement? Card(MainWindow main, Action redraw)
    {
        if (main.Study?.Store is not { } store || StudyData.Pending(store) is not { } news) return null;
        var card = new StudyDataNotice(main, news, redraw) { Margin = new Thickness(0, 0, 0, 16) };
        return card;
    }

    private void Draw()
    {
        var color = Theme.Of(Tint.Words);
        var words = Kit.Column(1,
            Kit.T("Newer study data is out", 15, 700),
            Kit.Note($"There is a new version of {_news.Summary}. Get it to study with the latest words, kanji and lessons.", 13));
        words.VerticalAlignment = VerticalAlignment.Center;

        UIElement right;
        if (_busy)
        {
            right = Kit.Column(6, Kit.Note(_line, 13), Kit.Bar(_fraction, Theme.AccentBlock));
            ((FrameworkElement)right).Width = 260;
        }
        else
        {
            right = Kit.Row(8,
                Kit.Pill("Update", Update, color, 38),
                Kit.Pill("Later", Later, height: 38));
        }
        var body = Kit.Column(10, Kit.Split(Kit.Row(14, Kit.GlyphTile("落", color, 40), words), right, 16));
        if (_error != null) body.Children.Add(Kit.T(_error, 13, 600, Theme.Wrong));
        Children.Clear();
        Children.Add(Kit.TintCard(body, color, 14));
    }

    private void Later()
    {
        if (_main.Study?.Store is { } store) StudyData.Later(store);
        _redraw();
    }

    private async void Update()
    {
        if (_busy) return;
        _busy = true;
        _error = null;
        _line = "Looking for the newest study data…";
        _fraction = 0;
        Draw();
        try
        {
            await StudyData.Update((line, fraction) => DispatcherQueue.TryEnqueue(() =>
            {
                _line = line;
                _fraction = fraction;
                Draw();
            }));
            if (_main.Study?.Store is { } store) StudyData.ClearNews(store);
            _busy = false;
            _main.Reload();
        }
        catch (Exception e)
        {
            Log.Write("study data notice: " + e);
            _busy = false;
            _error = "The study data could not be updated. Check the internet connection and try again.";
            Draw();
        }
    }
}
