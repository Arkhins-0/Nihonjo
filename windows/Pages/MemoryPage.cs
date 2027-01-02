using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Memory: how firmly each kanji and word is held. A hero with the average of what is left a month
/// from now, the forgetting curve of kanji and of words, then every card weakest first. The ring on
/// a row is the month figure; the bands are by what is left 30 days ahead.
/// </summary>
public sealed partial class MemoryPage : PageBase
{
    private const int Step = 60;

    private List<MemoryItem> _items = [];
    private int _kind;      // 0 all, 1 kanji, 2 words
    private int _band = -1; // -1 every band, else 0 strong … 3 weak
    private int _shown = Step;

    public MemoryPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        _items = S.MemoryItems();
        Set(Scroll(Build()));
    }

    /// <summary>Draws again. A new filter starts at the top of the list; "Show more" stays where it is.</summary>
    private void Redraw(bool top)
    {
        if (top) ScrollToTop();
        Set(Scroll(Build()));
    }

    private UIElement Build()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Memory", "記", "Held a month from now", back: Main.Back));
        if (_items.Count == 0)
        {
            page.Children.Add(Kit.Card(Kit.Note("Review a few kanji or words and each shows here, with how firmly you hold it.", 15), 24));
            return page;
        }

        page.Children.Add(HeroBlock());

        page.Children.Add(Kit.Section("Forgetting curve", "忘"));
        var curve = S.Curve();
        page.Children.Add(Kit.Cols(16,
            CurveCard("Kanji", ItemKind.Kanji, Tint.Kanji, curve),
            CurveCard("Words", ItemKind.Word, Tint.Words, curve)));

        page.Children.Add(Kit.Section("Every card", "一覧"));
        page.Children.Add(Filters());
        page.Children.Add(CardList());
        return page;
    }

    // ---- The hero

    private FrameworkElement HeroBlock()
    {
        var average = (int)Math.Round(_items.Average(i => i.Month));
        var today = (int)Math.Round(_items.Average(i => i.Now));
        var counts = Enumerable.Range(0, 4).Select(b => _items.Count(i => i.Band == b)).ToArray();

        var ring = new Ring(average / 100.0, Theme.White, Color.FromArgb(0x3D, 255, 255, 255), 108, 11,
            Kit.T(average + "%", 26, 700, Theme.White, wrap: false));
        var words = Kit.Column(4,
            Kit.Eyebrow("A month from now"),
            Kit.T($"About {average}% is still remembered", 22, 700, Theme.White, lines: 2),
            Kit.T($"Across {Kit.Count(_items.Count, "card")}, if you stop reviewing. Today it is {today}%.", 13.5, 600, Theme.White80, lines: 3));
        words.VerticalAlignment = VerticalAlignment.Center;
        var figures = Kit.Row(26, counts.Select((n, b) => (UIElement)Kit.HeroFigure(n.ToString("N0"), Study.Bands[b].Label, 26)).ToArray());
        figures.VerticalAlignment = VerticalAlignment.Center;

        var top = new Grid { ColumnSpacing = 24 };
        top.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        top.ColumnDefinitions.Add(new ColumnDefinition());
        top.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        top.Children.Add(ring);
        Grid.SetColumn(words, 1);
        top.Children.Add(words);
        Grid.SetColumn(figures, 2);
        top.Children.Add(figures);

        var pill = Kit.HeroPill("Review the weakest", () => Main.Push(new SessionPage(Main, S.Weakest(40), "Weakest cards", "弱")),
            Kit.Count(Math.Min(40, _items.Count), "card"));
        pill.Margin = new Thickness(0, 22, 0, 0);
        return Kit.Hero(Theme.AccentBlock, "記", Kit.Column(0, top, pill), artSize: 190);
    }

    // ---- The forgetting curve

    private static Border CurveCard(string name, ItemKind kind, Tint tint, Dictionary<ItemKind, List<double>> curve)
    {
        var color = Theme.Of(tint);
        if (!curve.TryGetValue(kind, out var values) || values.Count < 2)
            return Kit.Card(Kit.Column(6, Kit.T(name, 16, 700), Kit.Note($"No {name.ToLowerInvariant()} studied yet")));

        var n = values.Count;
        var points = values.Select((v, i) => new Point(i / (n - 1.0), Math.Clamp(v, 0, 1))).ToList();
        var head = Kit.Split(
            Kit.Column(1, Kit.T(name, 16, 700), Kit.Note($"{Percent(values[0])}% today, {Percent(values[^1])}% in a month", 12.5)),
            Kit.T(Percent(values[^1]) + "%", 26, 700, color, wrap: false, tracking: -0.6));
        var foot = Kit.Split(Kit.Note("Today", 11.5, Theme.Faint), Kit.Note("In 30 days", 11.5, Theme.Faint));
        return Kit.Card(Kit.Column(14, head, Lines(120, points, color), foot));
    }

    private static int Percent(double fraction) => (int)Math.Round(fraction * 100);

    /// <summary>One flat line over faint guides at 0, 50 and 100 %, drawn once the canvas knows its width.</summary>
    private static Canvas Lines(double height, IReadOnlyList<Point> points, Color color)
    {
        var canvas = new Canvas { Height = height };
        const double pad = 6;
        canvas.SizeChanged += (_, e) =>
        {
            canvas.Children.Clear();
            var width = e.NewSize.Width;
            if (width <= 0) return;
            Point At(Point p) => new(pad + p.X * (width - 2 * pad), pad + (1 - p.Y) * (height - 2 * pad));
            foreach (var guide in new[] { 0.0, 0.5, 1.0 })
            {
                var rule = new Rectangle { Width = width, Height = 1, Fill = Kit.B(Theme.CardHigh) };
                Canvas.SetTop(rule, At(new Point(0, guide)).Y);
                canvas.Children.Add(rule);
            }
            var line = new Polyline
            {
                Stroke = Kit.B(color),
                StrokeThickness = 3,
                StrokeLineJoin = PenLineJoin.Round,
                StrokeStartLineCap = PenLineCap.Round,
                StrokeEndLineCap = PenLineCap.Round,
            };
            foreach (var p in points) line.Points.Add(At(p));
            canvas.Children.Add(line);
            var end = At(points[^1]);
            var dot = new Ellipse { Width = 9, Height = 9, Fill = Kit.B(color) };
            Canvas.SetLeft(dot, end.X - 4.5);
            Canvas.SetTop(dot, end.Y - 4.5);
            canvas.Children.Add(dot);
        };
        return canvas;
    }

    // ---- Filters and the list

    private List<MemoryItem> OfKind() =>
        _kind == 0 ? _items : _items.Where(i => i.Key.Kind == (_kind == 1 ? ItemKind.Kanji : ItemKind.Word)).ToList();

    private FrameworkElement Filters()
    {
        var ofKind = OfKind();
        var kinds = new List<string>
        {
            $"All {_items.Count}",
            $"Kanji {_items.Count(i => i.Key.Kind == ItemKind.Kanji)}",
            $"Words {_items.Count(i => i.Key.Kind == ItemKind.Word)}",
        };
        var bands = new List<string> { "Every band" };
        for (var b = 0; b < 4; b++) bands.Add($"{Study.Bands[b].Label} {ofKind.Count(i => i.Band == b)}");

        var kindTabs = new PillTabs(kinds, _kind, i =>
        {
            _kind = i;
            _shown = Step;
            Redraw(true);
        });
        var bandTabs = new PillTabs(bands, _band + 1, i =>
        {
            _band = i - 1;
            _shown = Step;
            Redraw(true);
        }, i => i == 0 ? Theme.AccentBlock : Theme.Block(Theme.Band(i - 1)));
        var tabs = new WrapPanel { Spacing = 24, LineSpacing = 10 };
        tabs.Children.Add(kindTabs);
        tabs.Children.Add(bandTabs);
        return tabs;
    }

    private FrameworkElement CardList()
    {
        var filtered = OfKind();
        if (_band >= 0) filtered = filtered.Where(i => i.Band == _band).ToList();
        var column = new StackPanel();

        var what = _kind == 1 ? "kanji" : _kind == 2 ? "words" : "cards";
        if (filtered.Count == 0)
        {
            var band = _band >= 0 ? Study.Bands[_band].Label.ToLowerInvariant() : null;
            var empty = Kit.Card(Kit.Note(band == null ? $"No {what} yet." : $"No {what} are {band}. Pick another band to see them.", 14), 20);
            empty.Margin = new Thickness(0, 14, 0, 0);
            column.Children.Add(empty);
            return column;
        }

        var line = Kit.Note(_band < 0
            ? $"All {filtered.Count}, the weakest first. The ring is what is left in a month with no reviews."
            : $"{filtered.Count} {Study.Bands[_band].Label.ToLowerInvariant()}, the weakest first. The ring is what is left in a month with no reviews.", 13);
        line.Margin = new Thickness(4, 14, 4, 10);
        column.Children.Add(line);

        var now = DateTimeOffset.Now;
        var rows = filtered.Take(_shown).Select(item => Row(item, now)).ToArray();
        column.Children.Add(Kit.ListGroup(rows));

        if (filtered.Count > _shown)
        {
            var more = Kit.Pill("Show more", () =>
            {
                _shown += Step;
                Redraw(false);
            }, hint: $"{_shown} of {filtered.Count}");
            more.HorizontalAlignment = HorizontalAlignment.Center;
            more.Margin = new Thickness(0, 16, 0, 0);
            column.Children.Add(more);
        }
        return column;
    }

    /// <summary>"97% today, 91% in a month · review in 39 days".</summary>
    private static string HeldLine(MemoryItem item, DateTimeOffset now)
    {
        var held = $"{item.Now}% today, {item.Month}% in a month";
        if (item.Due is not { } due) return held;
        var days = (long)Math.Floor(((due - now).TotalHours + 12) / 24);
        var next = days <= 0 ? "due now" : days == 1 ? "review tomorrow" : $"review in {days} days";
        return $"{held} · {next}";
    }

    private FrameworkElement Row(MemoryItem item, DateTimeOffset now)
    {
        var kanji = item.Key.Kind == ItemKind.Kanji;
        var face = item.Face;
        var color = Theme.Of(Theme.Band(item.Band));
        var held = Kit.Note(HeldLine(item, now), 12.5, lines: 1);

        var tile = kanji
            ? Kit.GlyphTile(face.Written, Theme.Block(Tint.Kanji), 48)
            : Kit.GlyphTile("語", Theme.Block(Tint.Words), 48);
        FrameworkElement text;
        if (kanji)
        {
            var name = Kit.T(face.Meaning.Length > 0 ? face.Meaning : face.Written, 15.5, 700, lines: 1);
            var reading = face.Reading != null ? Kit.J(face.Reading, 13, 500, Theme.Muted, wrap: false) : null;
            text = Kit.Column(1, name, reading, held);
        }
        else
        {
            var written = Kit.J(face.Written, 20, 700, wrap: false);
            var detail = Kit.Note(face.Reading != null ? $"{face.Reading} · {face.Meaning}" : face.Meaning, 12.5, lines: 1);
            text = Kit.Column(1, written, detail, held);
        }
        text.VerticalAlignment = VerticalAlignment.Center;

        var ring = new Ring(item.Month / 100.0, color, Theme.CardHigh, 48, 5,
            Kit.T(item.Month.ToString(), 13, 700, color, wrap: false));

        var grid = new Grid { ColumnSpacing = 14, MinHeight = 48, Margin = new Thickness(10, 7, 12, 7) };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(tile);
        Grid.SetColumn(text, 1);
        grid.Children.Add(text);
        Grid.SetColumn(ring, 2);
        grid.Children.Add(ring);

        Action? open = null;
        if (kanji) open = () => Main.Push(new KanjiDetailPage(Main, item.Key.Item));
        else if (long.TryParse(item.Key.Item, out var id)) open = () => Main.Push(new WordDetailPage(Main, id));
        return Kit.Press(grid, Color.FromArgb(0, 0, 0, 0), open, 8, face.Written);
    }
}
