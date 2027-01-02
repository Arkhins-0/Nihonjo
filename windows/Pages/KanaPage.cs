using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>One part of the Study page's path for the course's kana stage (the phone's "あ Kana" and "か Kana review").</summary>
public sealed record KanaPart(string Glyph, string Title, string Detail, bool HasWork, bool Done, Action? Start);

/// <summary>
/// The kana chart: hiragana and katakana as tables (the gojūon by row, dakuten and handakuten, the small
/// kana, and the combinations). A click on a kana sounds it and shows its reading and how it is written,
/// stroke by stroke. Beside the chart, the kana practice: new kana taught a few at a time, and those due.
/// </summary>
public sealed class KanaPage(MainWindow main) : PageBase(main)
{
    private KanaScript _script = KanaScript.Hiragana;
    private string? _selected;
    private KanaStore? _kana;
    private ScrollViewer? _chart;
    private double _chartOffset;

    public override void Shown(object? arg)
    {
        _kana = new KanaStore(S.Store);
        Set(Build());
    }

    public override void Hidden()
    {
        base.Hidden();
        KanaVoice.Stop();
        Speaker.Stop();
    }

    private void Redraw()
    {
        if (_chart is { IsLoaded: true }) _chartOffset = _chart.VerticalOffset;
        Set(Build());
    }

    // ---- For the Study page

    /// <summary>
    /// The kana parts of the Study page's path: "Kana" (the new kana, each taught first) and "Kana review"
    /// (the kana due). Empty unless the course starts with a kana stage (CourseSettings.kanaFirst).
    /// </summary>
    public static List<KanaPart> StudyParts(MainWindow main, UserStore store)
    {
        var parts = new List<KanaPart>();
        try
        {
            var kana = new KanaStore(store);
            if (!kana.KanaFirst) return parts;
            var today = kana.Today();
            if (today.New.Count > 0)
                parts.Add(new KanaPart("あ", "Kana", $"{today.New.Count} new · {today.Started} of {today.Total} started", true, false,
                    () => main.Push(new KanaPracticePage(main, today.New, "Kana", "あ"))));
            else if (today.Unfinished)
                parts.Add(new KanaPart("あ", "Kana", "Done for today", false, true, null));
            if (today.Due.Count > 0)
                parts.Add(new KanaPart("か", "Kana review", Kit.Count(today.Due.Count, "kana", "kana") + " to review", true, false,
                    () => main.Push(new KanaPracticePage(main, today.Due, "Kana review", "か"))));
        }
        catch (Exception e)
        {
            Log.Write("kana parts: " + e.Message);
        }
        return parts;
    }

    /// <summary>The course's kana stage is still on: it started with kana and some are not started. New kanji wait until then.</summary>
    public static bool InStage(UserStore store)
    {
        try
        {
            return new KanaStore(store).InStage();
        }
        catch (Exception e)
        {
            Log.Write("kana stage: " + e.Message);
            return false;
        }
    }

    // ---- The page

    private UIElement Build()
    {
        var kana = _kana!;
        var cards = kana.CardsOf();
        var started = kana.Started();
        var today = kana.Today();

        var page = new Grid { Padding = new Thickness(40, 44, 40, 24), MaxWidth = 1120 };
        page.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        page.RowDefinitions.Add(new RowDefinition());
        page.Children.Add(Kit.Header("Kana", "仮名", "Hiragana and katakana", back: Main.Back));

        // The chart scrolls on its own, so the kana picked stays in view beside it.
        var chart = new StackPanel { Spacing = 0 };
        chart.Children.Add(Practice(today, started));
        var tabs = new PillTabs(["Hiragana", "Katakana"], (int)_script, i =>
        {
            _script = (KanaScript)i;
            _selected = null;
            Redraw();
        }, _ => Theme.Block(Tint.Skill));
        tabs.Margin = new Thickness(0, 20, 0, 6);
        chart.Children.Add(tabs);
        chart.Children.Add(Kit.Note("Kana you have started are coloured. Click one to hear it and see how it is written.", 13));

        chart.Children.Add(Kit.Section("Basic kana", "五十音"));
        chart.Children.Add(Table(KanaData.ChartRows(_script), 5, started));
        chart.Children.Add(Kit.Section("Dakuten and handakuten", "濁音"));
        chart.Children.Add(Table(KanaData.DakutenRows(_script), 5, started));
        chart.Children.Add(Kit.Section("Small kana", "小書き"));
        chart.Children.Add(Table(KanaData.SmallRows(_script), 5, started));
        chart.Children.Add(Kit.Section("Combinations", "拗音"));
        chart.Children.Add(Combinations(started));

        var scroll = new ScrollViewer
        {
            Content = new Border { Child = chart, Padding = new Thickness(0, 0, 24, 40) },
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
        };
        var offset = _chartOffset;
        if (offset > 0) scroll.Loaded += (_, _) => scroll.ChangeView(null, offset, null, true);
        _chart = scroll;

        var detail = new ScrollViewer
        {
            Content = Detail(cards, started),
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            Width = 350,
            Margin = new Thickness(4, 0, 0, 0),
        };
        var body = new Grid { ColumnSpacing = 8 };
        body.ColumnDefinitions.Add(new ColumnDefinition());
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        body.Children.Add(scroll);
        Grid.SetColumn(detail, 1);
        body.Children.Add(detail);
        Grid.SetRow(body, 1);
        page.Children.Add(body);
        return page;
    }

    /// <summary>The practice: learn new kana, review those due, and how many are started.</summary>
    private UIElement Practice(KanaToday today, HashSet<string> started)
    {
        var color = Theme.Block(Tint.Skill);
        var hira = KanaData.Hiragana.Count(k => started.Contains(k.Kana));
        var kata = KanaData.Katakana.Count(k => started.Contains(k.Kana));
        string learn = today.New.Count > 0
            ? $"{Kit.Count(today.New.Count, "new kana", "new kana")} today"
            : today.Unfinished ? "Done for today. More tomorrow" : "Every kana is started";
        var review = today.Due.Count > 0 ? $"{Kit.Count(today.Due.Count, "kana", "kana")} to review" : "Nothing to review now";

        var blocks = Kit.Cols(12,
            Kit.ColorBlock("あ", "Learn kana", learn, color, today.New.Count > 0 ? today.New.Count.ToString() : null,
                today.New.Count > 0 ? () => Main.Push(new KanaPracticePage(Main, today.New, "Learn kana", "あ")) : null, 120),
            Kit.ColorBlock("か", "Kana review", review, Theme.Block(Tint.Words), today.Due.Count > 0 ? today.Due.Count.ToString() : null,
                today.Due.Count > 0 ? () => Main.Push(new KanaPracticePage(Main, today.Due, "Kana review", "か")) : null, 120));
        var progress = Kit.Row(28,
            Progress("Hiragana", hira, KanaData.Hiragana.Count),
            Progress("Katakana", kata, KanaData.Katakana.Count));
        progress.Margin = new Thickness(4, 14, 0, 0);
        var column = Kit.Column(0, blocks, progress);
        return column;
    }

    private static FrameworkElement Progress(string name, int done, int total)
    {
        var bar = Kit.Bar(total == 0 ? 0 : (double)done / total, Theme.Of(Tint.Skill));
        bar.Width = 220;
        return Kit.Column(5, Kit.Note($"{name}: {done} of {total} started", 13), bar);
    }

    // ---- The chart

    private Button Cell(string kana, string romaji, bool started, double size = 28)
    {
        var picked = _selected == kana;
        var glyph = Kit.J(kana, size, 500, started ? Theme.Of(Tint.Skill) : Theme.Ink, wrap: false);
        glyph.HorizontalAlignment = HorizontalAlignment.Center;
        var reading = Kit.T(romaji, 11.5, 600, Theme.Faint, wrap: false);
        reading.HorizontalAlignment = HorizontalAlignment.Center;
        var content = Kit.Column(0, glyph, reading);
        content.VerticalAlignment = VerticalAlignment.Center;
        content.Margin = new Thickness(4, 8, 4, 8);
        var button = Kit.Press(content, picked ? Theme.Soft(Tint.Skill) : Theme.Card, () => Pick(kana), 10, kana + ", " + romaji);
        button.Height = 66;
        return button;
    }

    private void Pick(string kana)
    {
        _selected = kana;
        KanaVoice.Play(kana);
        Redraw();
    }

    private Grid Table(IReadOnlyList<string?[]> rows, int columns, HashSet<string> started)
    {
        var cells = new List<UIElement?>();
        foreach (var row in rows)
            for (var i = 0; i < columns; i++)
            {
                var kana = i < row.Length ? row[i] : null;
                if (kana != null && KanaData.Find(kana) is { } info) cells.Add(Cell(kana, info.Label, started.Contains(kana)));
                else cells.Add(new Border { Height = 66 });
            }
        return Kit.Tiles(columns, 6, [.. cells]);
    }

    private Grid Combinations(HashSet<string> started)
    {
        var cells = new List<UIElement?>();
        foreach (var row in KanaData.CombinationRows(_script))
            foreach (var (kana, romaji) in row)
                cells.Add(Cell(kana, romaji, started.Contains(kana[..1]) && started.Contains(kana[1..]), 26));
        return Kit.Tiles(3, 6, [.. cells]);
    }

    // ---- The kana picked

    private (string Romaji, string? Note, IReadOnlyList<string> Alt)? Reading(string kana)
    {
        if (KanaData.Find(kana) is { } info) return (info.Label, info.Note, info.Alt);
        foreach (var row in KanaData.CombinationRows(_script))
            foreach (var combination in row)
                if (combination.Kana == kana) return (combination.Romaji, null, []);
        return null;
    }

    private UIElement Detail(Dictionary<string, Card> cards, HashSet<string> started)
    {
        var color = Theme.Block(Tint.Skill);
        if (_selected == null || Reading(_selected) is not { } reading)
        {
            var empty = Kit.Column(8, Kit.T("Pick a kana", 20, 700),
                Kit.Note("Its reading, its sound and its strokes show here.", 13.5));
            if (!KanaVoice.CanSpeak) empty.Children.Add(NoSound());
            return Kit.Card(empty, 22);
        }

        var kana = _selected;
        var body = new StackPanel { Spacing = 14 };
        var script = KanaData.Find(kana)?.Script ?? _script;
        body.Children.Add(Kit.Row(8, Kit.Chip(script == KanaScript.Hiragana ? "Hiragana" : "Katakana", color, solid: true),
            started.Contains(kana) || (kana.Length > 1 && kana.All(c => started.Contains(c.ToString()))) ? Kit.Chip("Started", Theme.Of(Tint.Skill)) : null));

        // The strokes of each character, drawn in order; a click draws them again.
        var drawings = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center };
        var size = kana.Length > 1 ? 120.0 : 200.0;
        var drawn = 0;
        foreach (var letter in kana)
        {
            var strokes = KanjiPictures.Strokes(letter.ToString());
            if (strokes.Count > 0) drawings.Children.Add(new StrokeView(strokes, Theme.Of(Tint.Skill), size));
            drawn += strokes.Count;
        }
        if (drawings.Children.Count == 0)
        {
            var big = Kit.J(kana, 110, 500, wrap: false);
            big.HorizontalAlignment = HorizontalAlignment.Center;
            body.Children.Add(big);
        }
        else
        {
            body.Children.Add(drawings);
            var note = Kit.Note($"{Kit.Count(drawn, "stroke")} · click to draw again", 12.5);
            note.HorizontalAlignment = HorizontalAlignment.Center;
            body.Children.Add(note);
        }

        var sound = Kit.IconButton(Kit.PlayIcon, () => KanaVoice.Play(kana), "Hear " + reading.Romaji, color, Theme.White, 48);
        body.Children.Add(Kit.Split(Kit.T(reading.Romaji, 44, 700, Theme.Of(Tint.Skill), wrap: false, tracking: -1), sound));
        if (reading.Alt.Count > 0) body.Children.Add(Kit.Note("Also read: " + string.Join(", ", reading.Alt), 13.5));
        if (reading.Note is { } line) body.Children.Add(Kit.SoftNote(line, Theme.Of(Tint.Skill)));
        if (cards.TryGetValue(kana, out var card))
        {
            var due = card.Due is { } at ? (at <= DateTimeOffset.Now ? "Due now" : "Next review in " + Fsrs.Label(at - DateTimeOffset.Now)) : "";
            body.Children.Add(Kit.Note(due, 13));
        }
        if (!KanaVoice.CanSpeak) body.Children.Add(NoSound());
        return Kit.Card(body, 22);
    }

    private static UIElement NoSound() => Kit.SoftNote(
        "This PC has no kana voice yet. Settings, then Data, then Check for new study data gets it. A Japanese voice in Windows works too.",
        Theme.Of(Tint.Dialogue));
}
