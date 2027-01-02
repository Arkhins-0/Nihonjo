using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>Where the pointer is over a chart: the line of words to show, and the strip to mark (left edge and width).</summary>
public sealed record HoverHit(string Text, double X, double Width);

/// <summary>Draws a chart into a canvas of the given size and says what sits under an x position (null: nothing).</summary>
public delegate Func<double, HoverHit?>? Painter(PlotCanvas plot, double width, double height);

/// <summary>One line of a line chart.</summary>
public sealed record PlotLine(string Name, IReadOnlyList<double> Values, Color Color);

/// <summary>A run of days drawn as one bar or one step of a line.</summary>
public sealed record Bucket(string Label, DateOnly From, DateOnly To)
{
    public IEnumerable<DateOnly> Days()
    {
        for (var day = From; day <= To; day = day.AddDays(1)) yield return day;
    }

    /// <summary>"12 Mar 2026", or "3 Mar to 9 Mar" for a week.</summary>
    public string Range => From == To ? Kit.Date(From) : $"{Charts.Short(From)} to {Charts.Short(To)}";
}

/// <summary>
/// A canvas a chart is drawn on, drawn again whenever it changes size. The pointer over it marks the
/// bar or point under it and puts what it holds in the value line above the chart.
/// </summary>
public sealed partial class PlotCanvas : Canvas
{
    private readonly Painter _paint;
    private readonly TextBlock _readout;
    private readonly string _idle;
    private readonly Rectangle _cursor;
    private Func<double, HoverHit?>? _hit;

    public PlotCanvas(Painter paint, double height, TextBlock readout, string idle)
    {
        _paint = paint;
        _readout = readout;
        _idle = idle;
        Height = height;
        Background = Kit.B(Color.FromArgb(0, 0, 0, 0));
        _cursor = new Rectangle { Fill = Kit.B(Theme.Alpha(Theme.Line, 0.45)), IsHitTestVisible = false, Visibility = Visibility.Collapsed };
        _readout.Text = idle;
        SizeChanged += (_, e) => Redraw(e.NewSize.Width, e.NewSize.Height);
        PointerMoved += (_, e) => Move(e);
        PointerExited += (_, _) => Leave();
    }

    private void Redraw(double width, double height)
    {
        Children.Clear();
        Children.Add(_cursor);
        _cursor.Visibility = Visibility.Collapsed;
        _hit = null;
        if (width <= 0 || height <= 0) return;
        try
        {
            _hit = _paint(this, width, height);
        }
        catch (Exception e)
        {
            Log.Write("chart: " + e.Message);
        }
    }

    private void Move(Microsoft.UI.Xaml.Input.PointerRoutedEventArgs e)
    {
        var hit = _hit?.Invoke(e.GetCurrentPoint(this).Position.X);
        if (hit == null)
        {
            Leave();
            return;
        }
        _readout.Text = hit.Text;
        _cursor.Width = Math.Max(1, hit.Width);
        _cursor.Height = Math.Max(1, ActualHeight);
        Canvas.SetLeft(_cursor, hit.X);
        Canvas.SetTop(_cursor, 0);
        _cursor.Visibility = Visibility.Visible;
    }

    private void Leave()
    {
        _readout.Text = _idle;
        _cursor.Visibility = Visibility.Collapsed;
    }
}

/// <summary>
/// The Progress charts, drawn for a desktop window: plain on the page under a heading and a hairline,
/// side by side in a wide grid, with axis labels in the faint colour and a value line that follows the
/// pointer. Every colour comes from Theme, so they read in light, dark and black.
/// </summary>
public static class Charts
{
    private static readonly CultureInfo Inv = CultureInfo.InvariantCulture;

    public static readonly string[] WeekdayShort = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
    private static readonly string[] WeekdayFull = ["Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays"];

    public enum Grain { Day, Week, Month }

    private enum Align { Start, Middle, End }

    // ---- Names and colours

    public static string PartName(ChartPart part) => part switch
    {
        ChartPart.Kanji => "Kanji",
        ChartPart.Words => "Words",
        _ => "Grammar",
    };

    public static Color PartColor(ChartPart part) => Theme.Of(part switch
    {
        ChartPart.Kanji => Tint.Kanji,
        ChartPart.Words => Tint.Words,
        _ => Tint.Grammar,
    });

    /// <summary>"9 Dec".</summary>
    public static string Short(DateOnly day) => day.ToString("d MMM", Inv);

    /// <summary>Minutes as "45 min", "2 h" or "1 h 20 min".</summary>
    public static string MinutesLabel(int minutes) =>
        minutes < 60 ? minutes + " min" : minutes % 60 == 0 ? $"{minutes / 60} h" : $"{minutes / 60} h {minutes % 60} min";

    private static int Minutes(long millis) => (int)((millis + 30_000) / 60_000);

    /// <summary>A share as "4.8%", or "12%" from ten up.</summary>
    public static string PercentText(double percent) =>
        percent >= 10 || Math.Abs(percent - Math.Round(percent)) < 0.05 ? Math.Round(percent).ToString("0", Inv) + "%" : percent.ToString("0.0", Inv) + "%";

    private static string Num(double value) => value.ToString("0.#", Inv);

    // ---- Days, grouped

    /// <summary>One bucket to a day.</summary>
    public static List<Bucket> DaysOf(DateOnly from, DateOnly to)
    {
        var n = to.DayNumber - from.DayNumber + 1;
        var list = new List<Bucket>();
        for (var i = 0; i < n; i++)
        {
            var day = from.AddDays(i);
            list.Add(new Bucket(n <= 31 ? day.Day.ToString(Inv) : Short(day), day, day));
        }
        return list;
    }

    /// <summary>
    /// Up to a month a bar is a day, up to about half a year a week (counted from the first day of the
    /// range), and beyond that a calendar month, so a whole record of years stays readable.
    /// </summary>
    public static (Grain Grain, List<Bucket> Buckets) BucketsOf(DateOnly from, DateOnly to)
    {
        var n = to.DayNumber - from.DayNumber + 1;
        if (n <= 31) return (Grain.Day, DaysOf(from, to));
        var list = new List<Bucket>();
        if (n <= 180)
        {
            for (var w = 0; w < (n + 6) / 7; w++)
            {
                var start = from.AddDays(w * 7);
                var end = start.AddDays(6);
                if (end > to) end = to;
                list.Add(new Bucket(Short(start), start, end));
            }
            return (Grain.Week, list);
        }
        var manyYears = from.Year != to.Year;
        var cursor = from;
        while (cursor <= to)
        {
            var monthEnd = new DateOnly(cursor.Year, cursor.Month, 1).AddMonths(1).AddDays(-1);
            var end = monthEnd > to ? to : monthEnd;
            var name = cursor.ToString("MMM", Inv);
            list.Add(new Bucket(manyYears ? $"{name} {cursor.Year % 100}" : name, cursor, end));
            cursor = end.AddDays(1);
        }
        return (Grain.Month, list);
    }

    private static string GrainNote(Grain grain) => $"Each bar is one {grain.ToString().ToLowerInvariant()}.";

    // ---- The frame of a chart

    /// <summary>
    /// A chart on the page: its name and a line under it, a big figure at the right, a hairline, then the
    /// chart, a quiet note and an action if it has one. No box around it.
    /// </summary>
    public static FrameworkElement Frame(string title, string? summary, string? figure, Color figureColor, UIElement body, string? note = null, UIElement? action = null)
    {
        var head = Kit.Split(
            Kit.Column(1, Kit.T(title, 17, 700, wrap: false), summary == null ? null : Kit.Note(summary, 12.5, lines: 2)),
            figure == null ? null : Kit.T(figure, 30, 700, figureColor, wrap: false, tracking: -0.8));
        var rule = new Border { Height = 1, Background = Kit.B(Theme.Line), Opacity = 0.55 };
        var column = Kit.Column(12, head, rule, body);
        if (note != null) column.Children.Add(Kit.Note(note, 12, Theme.Faint));
        if (action != null) column.Children.Add(action);
        return column;
    }

    private static TextBlock Empty(string text)
    {
        var note = Kit.Note(text, 13.5);
        note.Margin = new Thickness(0, 14, 0, 14);
        return note;
    }

    /// <summary>Names with their numbers, each after a dot in its colour.</summary>
    public static FrameworkElement Legend(IEnumerable<(string Name, string Value, Color Color)> items)
    {
        var wrap = new WrapPanel { Spacing = 22, LineSpacing = 6 };
        foreach (var (name, value, color) in items)
        {
            var dot = new Ellipse { Width = 9, Height = 9, Fill = Kit.B(color), VerticalAlignment = VerticalAlignment.Center };
            var row = Kit.Row(6, dot, Kit.T(name, 12.5, 700, Theme.Ink, wrap: false));
            if (value.Length > 0) row.Children.Add(Kit.T(value, 12.5, 500, Theme.Muted, wrap: false));
            wrap.Children.Add(row);
        }
        return wrap;
    }

    /// <summary>A chart under its value line: the line shows [idle] until the pointer is over the chart.</summary>
    private static FrameworkElement Plot(Painter paint, double height, string idle)
    {
        var readout = Kit.T(idle, 12.5, 600, Theme.Muted, wrap: false);
        readout.MinHeight = 18;
        return Kit.Column(4, readout, new PlotCanvas(paint, height, readout, idle));
    }

    // ---- Drawing helpers

    private static void Put(Canvas canvas, UIElement element, double left, double top)
    {
        element.IsHitTestVisible = false;
        Canvas.SetLeft(element, left);
        Canvas.SetTop(element, top);
        canvas.Children.Add(element);
    }

    private static Rectangle Box(double width, double height, Color color, double radius = 0) => new()
    {
        Width = Math.Max(0, width),
        Height = Math.Max(0, height),
        Fill = Kit.B(color),
        RadiusX = radius,
        RadiusY = radius,
    };

    /// <summary>Faint text on the chart, set by its centre line (y) and where [x] falls on it.</summary>
    private static void Label(Canvas canvas, string text, double x, double y, Align align, double limit)
    {
        var block = Kit.T(text, 11, 600, Theme.Faint, wrap: false);
        block.Measure(new Size(double.PositiveInfinity, double.PositiveInfinity));
        var width = block.DesiredSize.Width;
        var left = align == Align.Middle ? x - width / 2 : align == Align.End ? x - width : x;
        left = Math.Max(0, Math.Min(left, limit - width));
        Put(canvas, block, left, y - block.DesiredSize.Height / 2);
    }

    private static Color Dim(Color color) => Theme.Mix(color, Theme.Page, 0.62);

    /// <summary>A round top for an axis: even whole numbers below ten, then 1, 2, 4, 6, 8 or 10 of a power of ten.</summary>
    private static double NiceMax(double value)
    {
        if (value <= 0) return 2;
        if (value <= 10) return Math.Max(2, Math.Ceiling(value / 2) * 2);
        var magnitude = Math.Pow(10, Math.Floor(Math.Log10(value)));
        foreach (var step in new[] { 1.0, 2, 4, 6, 8, 10 })
            if (value <= step * magnitude + 1e-9) return step * magnitude;
        return 10 * magnitude;
    }

    /// <summary>A round top for a share: 2, 4, 10, 20, 40, 60 or 100 percent.</summary>
    private static double PercentTop(double value)
    {
        foreach (var top in new[] { 2.0, 4, 10, 20, 40, 60, 100 })
            if (value <= top + 1e-9) return top;
        return 100;
    }

    // ---- The drawings

    /// <summary>
    /// Flat bars, one to a label, stacked when there are several series. [tip] is the line shown while the
    /// pointer is over a bar; [highlight] keeps one bar solid and dims the rest.
    /// </summary>
    public static FrameworkElement BarChart(IReadOnlyList<IReadOnlyList<double>> series, IReadOnlyList<Color> colors, IReadOnlyList<string> labels,
        Func<int, string> tip, string idle, Func<double, string>? axis = null, int highlight = -1, double height = 190)
    {
        var n = labels.Count;
        var totals = new double[n];
        for (var i = 0; i < n; i++)
            foreach (var s in series)
                if (i < s.Count) totals[i] += s[i];
        var top = NiceMax(n == 0 ? 0 : totals.Max());
        Func<double, string> format = axis ?? (v => Num(v));

        Painter paint = (plot, w, h) =>
        {
            const double left = 42, bottom = 22, pad = 8;
            var plotW = Math.Max(10, w - left);
            var plotH = Math.Max(10, h - bottom - pad);
            for (var g = 0; g <= 2; g++)
            {
                var y = pad + plotH * (1 - g / 2.0);
                Put(plot, Box(plotW, 1, g == 0 ? Theme.Line : Theme.Alpha(Theme.Line, 0.5)), left, y);
                Label(plot, format(top * g / 2), left - 8, y, Align.End, w);
            }
            var slot = plotW / n;
            var barW = Math.Max(2, Math.Min(30, slot * 0.66));
            for (var i = 0; i < n; i++)
            {
                var x = left + slot * i + (slot - barW) / 2;
                var floor = pad + plotH;
                for (var s = 0; s < series.Count; s++)
                {
                    var v = i < series[s].Count ? series[s][i] : 0;
                    if (v <= 0) continue;
                    var bar = Math.Max(1, plotH * v / top);
                    floor -= bar;
                    Put(plot, Box(barW, bar, highlight < 0 || i == highlight ? colors[s] : Dim(colors[s]), 2), x, floor);
                }
            }
            var every = Math.Max(1, (int)Math.Ceiling(n / Math.Max(1.0, plotW / 46)));
            for (var i = 0; i < n; i++)
            {
                if ((n - 1 - i) % every != 0) continue;
                Label(plot, labels[i], left + slot * (i + 0.5), h - bottom / 2 + 2, Align.Middle, w);
            }
            return x =>
            {
                var i = (int)Math.Floor((x - left) / slot);
                return i < 0 || i >= n ? null : new HoverHit(tip(i), left + slot * i, slot);
            };
        };
        return Plot(paint, height, idle);
    }

    /// <summary>
    /// Flat lines over faint guides, one point to a label. [min] to [max] is the height of the chart;
    /// [xLabel] names a point on the bottom edge and [tip] is the line shown while the pointer is near it.
    /// </summary>
    public static FrameworkElement LineChart(IReadOnlyList<PlotLine> lines, Func<int, string> xLabel, Func<int, string> tip, double min, double max,
        Func<double, string> axis, string idle, double height = 190, bool dots = false)
    {
        var n = lines.Count == 0 ? 0 : lines.Min(l => l.Values.Count);
        if (n < 2) return Empty("Not enough to draw a line yet.");

        Painter paint = (plot, w, h) =>
        {
            const double left = 46, right = 16, pad = 10, bottom = 24;
            var plotW = Math.Max(10, w - left - right);
            var plotH = Math.Max(10, h - bottom - pad);
            double X(int i) => left + plotW * i / (n - 1);
            double Y(double v) => pad + plotH * (1 - (Math.Clamp(v, min, max) - min) / Math.Max(1e-9, max - min));
            for (var g = 0; g <= 2; g++)
            {
                var y = pad + plotH * (1 - g / 2.0);
                Put(plot, Box(plotW, 1, g == 0 ? Theme.Line : Theme.Alpha(Theme.Line, 0.5)), left, y);
                Label(plot, axis(min + (max - min) * g / 2), left - 8, y, Align.End, w);
            }
            var ticks = Math.Clamp((int)(plotW / 130), 2, 6);
            var last = -1;
            for (var k = 0; k < ticks; k++)
            {
                var i = (int)Math.Round(k * (n - 1.0) / (ticks - 1));
                if (i == last) continue;
                last = i;
                Label(plot, xLabel(i), X(i), h - bottom / 2 + 2, Align.Middle, w);
            }
            foreach (var line in lines)
            {
                var stroke = new Polyline
                {
                    Stroke = Kit.B(line.Color),
                    StrokeThickness = 2.5,
                    StrokeLineJoin = PenLineJoin.Round,
                    StrokeStartLineCap = PenLineCap.Round,
                    StrokeEndLineCap = PenLineCap.Round,
                };
                for (var i = 0; i < n; i++) stroke.Points.Add(new Point(X(i), Y(line.Values[i])));
                Put(plot, stroke, 0, 0);
                for (var i = 0; i < n; i++)
                {
                    if (!dots && i != n - 1) continue;
                    var dot = new Ellipse { Width = 8, Height = 8, Fill = Kit.B(line.Color) };
                    Put(plot, dot, X(i) - 4, Y(line.Values[i]) - 4);
                }
            }
            return x =>
            {
                var i = (int)Math.Round((x - left) / plotW * (n - 1));
                if (i < 0 || i >= n) return null;
                return new HoverHit(tip(i), X(i) - 0.5, 1);
            };
        };
        return Plot(paint, height, idle);
    }

    /// <summary>One dot for each item, in its colour, as large as the room allows: all of it in sight at once.</summary>
    public static FrameworkElement Dots(IReadOnlyList<Color> colors, double height = 84)
    {
        var canvas = new Canvas { Height = height };
        canvas.SizeChanged += (_, e) =>
        {
            canvas.Children.Clear();
            var width = e.NewSize.Width;
            if (width <= 0 || colors.Count == 0) return;
            var d = 12.0;
            for (; d > 3; d -= 1)
            {
                var cell = d + 3;
                if (Math.Floor(width / cell) * Math.Floor(height / cell) >= colors.Count) break;
            }
            var step = d + 3;
            var cols = Math.Max(1, (int)Math.Floor(width / step));
            for (var i = 0; i < colors.Count; i++)
            {
                var y = i / cols * step;
                if (y + d > height) break;
                Put(canvas, new Ellipse { Width = d, Height = d, Fill = Kit.B(colors[i]) }, i % cols * step, y);
            }
        };
        return canvas;
    }

    // ---- Coming up

    /// <summary>
    /// Reviews due on each day (or week, or month) of a range, stacked by kanji and words. Anything overdue
    /// counts as today. On the Progress page [tab] gives the figure as what is due today.
    /// </summary>
    public static FrameworkElement Upcoming(ChartTimeline t, DateOnly from, DateOnly to, Grain grain, List<Bucket> buckets, bool tab, UIElement? action = null)
    {
        var color = Theme.Of(Tint.Sentences);
        var parts = new[] { ChartPart.Kanji, ChartPart.Words, ChartPart.Grammar };
        var n = buckets.Count;
        var perPart = parts.ToDictionary(p => p, p => buckets.Select(b => b.Days().Sum(d => t.Due[p].GetValueOrDefault(d))).ToList());
        var perBucket = Enumerable.Range(0, n).Select(i => parts.Sum(p => perPart[p][i])).ToList();
        var all = perBucket.Sum();
        var days = to.DayNumber - from.DayNumber + 1;
        var dueToday = parts.Sum(p => t.Due[p].GetValueOrDefault(t.Today));
        var skip = tab ? 1 : 0;
        var busiest = -1;
        for (var i = skip; i < n; i++)
            if (perBucket[i] > 0 && (busiest < 0 || perBucket[i] > perBucket[busiest])) busiest = i;

        var summary = all == 0 ? "Reviews due in this range"
            : tab ? $"{dueToday} due today · {all} in the next two weeks"
            : $"{all} reviews due in {(days == 1 ? "this day" : $"these {days} days")}";
        var figure = all == 0 ? null : (tab ? dueToday : all).ToString("N0", Inv);
        if (all == 0) return Frame("Coming up", summary, null, color, Empty(tab ? "Study a few kanji or words and their reviews show here." : "Nothing is due in this range."), action: action);

        var shown = parts.Where(p => perPart[p].Sum() > 0).ToList();
        string Tip(int i)
        {
            var split = string.Join(", ", shown.Where(p => perPart[p][i] > 0).Select(p => $"{PartName(p)} {perPart[p][i]}"));
            return $"{buckets[i].Range}: {Kit.Count(perBucket[i], "review")}" + (split.Length > 0 && shown.Count > 1 ? $" ({split})" : "");
        }
        var chart = BarChart(
            shown.Select(p => (IReadOnlyList<double>)perPart[p].Select(v => (double)v).ToList()).ToList(),
            shown.Select(PartColor).ToList(),
            buckets.Select(b => b.Label).ToList(),
            Tip, "Point at a bar for the day", highlight: -1);
        var legend = Legend(shown.Select(p => (PartName(p), perPart[p].Sum().ToString("N0", Inv), PartColor(p))));

        var note = busiest >= 0
            ? $"Busiest {grain.ToString().ToLowerInvariant()} ahead: {buckets[busiest].Range}, with {perBucket[busiest]} reviews. "
            : "";
        if (grain != Grain.Day) note += GrainNote(grain) + " ";
        if (from == t.Today) note += "Anything overdue counts as today.";
        return Frame("Coming up", summary, figure, color, Kit.Column(12, chart, legend), note.Trim(), action);
    }

    // ---- Memory

    /// <summary>
    /// How firmly what is studied is held: the chance each item is still remembered a month from now with no
    /// more reviews. Every item as a dot, the four bands, and the forgetting curve of kanji and of words.
    /// </summary>
    public static FrameworkElement Memory(IReadOnlyList<(ItemKind Kind, int Month)> scores, Dictionary<ItemKind, List<double>> curve, UIElement? action = null)
    {
        var color = Theme.Of(Tint.Skill);
        var total = scores.Count;
        if (total == 0)
            return Frame("Memory", "How much would stay with you a month from now", null, color, Empty("Review a few cards and your memory shows here."), action: action);

        var counts = new int[4];
        foreach (var s in scores) counts[Study.Band(s.Month)]++;
        var held = (counts[0] + counts[1]) * 100 / total;

        var dots = Dots(scores.OrderByDescending(s => s.Month).Select(s => Theme.Of(Theme.Band(Study.Band(s.Month)))).ToList());
        var bands = new UIElement[4];
        for (var b = 0; b < 4; b++)
            bands[b] = Kit.Column(1,
                Kit.Figure(counts[b].ToString("N0", Inv), Study.Bands[b].Label, Theme.Of(Theme.Band(b)), size: 26),
                Kit.Note(Study.Bands[b].Detail, 11.5, Theme.Faint));
        var body = Kit.Column(16, dots, Kit.Cols(8, bands));

        var lines = new List<PlotLine>();
        foreach (var (kind, name, tint) in new[] { (ItemKind.Kanji, "Kanji", Tint.Kanji), (ItemKind.Word, "Words", Tint.Words) })
            if (curve.TryGetValue(kind, out var values) && values.Count >= 2)
                lines.Add(new PlotLine(name, values.Select(v => v * 100).ToList(), Theme.Of(tint)));
        if (lines.Count > 0)
        {
            var low = (int)Math.Floor(lines.Min(l => l.Values.Min()));
            var floor = Math.Clamp((low - 10) / 10 * 10, 0, 80);
            var n = lines.Min(l => l.Values.Count);
            string When(int i) => i == 0 ? "Today" : i == n - 1 ? "In a month" : $"In {i} days";
            body.Children.Add(Kit.Column(2,
                Kit.T("If you stopped reviewing today", 14, 700, wrap: false),
                Kit.Note("How much you would still remember on each of the next 30 days", 12.5)));
            body.Children.Add(LineChart(lines, When,
                i => $"{When(i)}: " + string.Join(" · ", lines.Select(l => $"{l.Name} {Math.Round(l.Values[i]):0}%")),
                floor, 100, v => Math.Round(v) + "%", "Point at the lines for each day", 170));
            body.Children.Add(Legend(lines.Select(l =>
                (l.Name, $"{Math.Round(l.Values[Math.Min(7, l.Values.Count - 1)]):0}% in a week · {Math.Round(l.Values[^1]):0}% in a month", l.Color))));
        }
        return Frame("Memory", $"{held}% of {total} items would still be held in a month", held + "%", color, body,
            "The chance you would still remember each item a month from now if you stopped reviewing. Every review you get right pushes it up.", action);
    }

    // ---- Strength

    /// <summary>How well each part is held, in percent. Kanji and words come from memory; the test parts are not on the PC.</summary>
    public static FrameworkElement Strength(IReadOnlyList<(ItemKind Kind, int Month)> scores)
    {
        var color = Theme.Of(Tint.Dialogue);
        var rows = new List<(string Name, int Percent, Color Color)>();
        var kanji = scores.Where(s => s.Kind == ItemKind.Kanji).Select(s => s.Month).ToList();
        var words = scores.Where(s => s.Kind == ItemKind.Word).Select(s => s.Month).ToList();
        if (kanji.Count > 0) rows.Add(("Kanji", (int)Math.Round(kanji.Average()), Theme.Of(Tint.Kanji)));
        if (words.Count > 0) rows.Add(("Words", (int)Math.Round(words.Average()), Theme.Of(Tint.Words)));
        if (rows.Count == 0)
            return Frame("Strength by part", "Kanji and words from your memory", null, color, Empty("Study some cards to see your strengths."));

        var grid = new Grid { RowSpacing = 14, ColumnSpacing = 14 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(72) });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(56) });
        for (var i = 0; i < rows.Count; i++)
        {
            grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            var name = Kit.T(rows[i].Name, 14, 700, wrap: false);
            var bar = Kit.Bar(rows[i].Percent / 100.0, rows[i].Color, null, 10);
            bar.VerticalAlignment = VerticalAlignment.Center;
            var value = Kit.T(rows[i].Percent + "%", 18, 700, rows[i].Color, wrap: false);
            value.HorizontalAlignment = HorizontalAlignment.Right;
            name.VerticalAlignment = VerticalAlignment.Center;
            value.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetRow(name, i);
            Grid.SetRow(bar, i);
            Grid.SetRow(value, i);
            Grid.SetColumn(bar, 1);
            Grid.SetColumn(value, 2);
            grid.Children.Add(name);
            grid.Children.Add(bar);
            grid.Children.Add(value);
        }
        var average = (int)Math.Round(rows.Average(r => (double)r.Percent));
        var best = rows.OrderByDescending(r => r.Percent).First();
        var worst = rows.OrderBy(r => r.Percent).First();
        var summary = rows.Count < 2 ? "Kanji and words from your memory" : $"Strongest in {best.Name.ToLowerInvariant()}, weakest in {worst.Name.ToLowerInvariant()}";
        return Frame("Strength by part", summary, average + "%", color, grid,
            "How much you would still remember in a month. Grammar, reading and listening are scored from mock tests, which this app does not have.");
    }

    // ---- Completed

    /// <summary>What is done of each level: kanji and words started, grammar learned, as bars under each part.</summary>
    public static FrameworkElement Completed(IReadOnlyList<LevelProgress> levels)
    {
        var color = Theme.Of(Tint.Sentences);
        var done = levels.Sum(l => l.KanjiDone + l.WordsDone + l.GrammarDone);
        var total = levels.Sum(l => l.KanjiTotal + l.WordsTotal + l.GrammarTotal);
        if (total == 0)
            return Frame("Completed", "What you have covered of each level", null, color, Empty("The course is not loaded yet."));

        var grid = new Grid { RowSpacing = 14, ColumnSpacing = 18 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(40) });
        for (var c = 0; c < 3; c++) grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        var heads = new[] { (ChartPart.Kanji, "Kanji"), (ChartPart.Words, "Words"), (ChartPart.Grammar, "Grammar") };
        for (var c = 0; c < 3; c++)
        {
            var head = Kit.T(heads[c].Item2, 12.5, 700, PartColor(heads[c].Item1), wrap: false);
            Grid.SetColumn(head, c + 1);
            grid.Children.Add(head);
        }
        for (var r = 0; r < levels.Count; r++)
        {
            var level = levels[r];
            grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            var name = Kit.T(Kit.Level(level.Level), 15, 700, Theme.Of(Theme.Level(level.Level)), wrap: false);
            name.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetRow(name, r + 1);
            grid.Children.Add(name);
            var cells = new[]
            {
                (level.KanjiDone, level.KanjiTotal, ChartPart.Kanji),
                (level.WordsDone, level.WordsTotal, ChartPart.Words),
                (level.GrammarDone, level.GrammarTotal, ChartPart.Grammar),
            };
            for (var c = 0; c < 3; c++)
            {
                var (d, of, part) = cells[c];
                var shown = Math.Min(d, of);
                var finished = of > 0 && shown >= of;
                var cell = Kit.Column(4,
                    Kit.Bar(of == 0 ? 0 : (double)shown / of, PartColor(part), null, 6),
                    Kit.T($"{shown} of {of}", 11.5, finished ? 700 : 500, finished ? PartColor(part) : Theme.Muted, wrap: false));
                Grid.SetRow(cell, r + 1);
                Grid.SetColumn(cell, c + 1);
                grid.Children.Add(cell);
            }
        }
        return Frame("Completed", $"{done * 100 / total}% of the course · {done:N0} of {total:N0}", $"{done * 100 / total}%", color, grid,
            "Each level: kanji and words started, grammar lessons finished.");
    }

    // ---- Growth

    /// <summary>
    /// How much of each part of the course is started, over time, as a share of the part's own size so parts of
    /// very different sizes share one chart. Items started before the range open the line where you stood.
    /// </summary>
    public static FrameworkElement Growth(ChartTimeline t, Dictionary<ChartPart, int> totals, DateOnly from, DateOnly to, List<Bucket> buckets, bool tab, UIElement? action = null)
    {
        var color = Theme.Of(Tint.Words);
        var parts = new[] { ChartPart.Kanji, ChartPart.Words, ChartPart.Grammar };
        var counts = new Dictionary<ChartPart, List<int>>();
        foreach (var part in parts)
        {
            var perDay = t.Started[part];
            var running = perDay.Where(kv => kv.Key < from).Sum(kv => kv.Value);
            var points = new List<int> { running };
            foreach (var bucket in buckets)
            {
                running += bucket.Days().Sum(d => perDay.GetValueOrDefault(d));
                points.Add(running);
            }
            counts[part] = points;
        }
        var total = counts.Values.Sum(c => c[^1]);
        var started = counts.Values.Sum(c => c[^1] - c[0]);
        var days = to.DayNumber - from.DayNumber + 1;
        var summary = total == 0 ? "How much of each part of your course you have started"
            : tab ? $"+{started} started in {days} days · share of your course"
            : $"+{started} started in this range · share of your course";
        if (total == 0)
            return Frame("Growth", summary, null, color, Empty("Start a few kanji or words and your growth draws here."), action: action);

        var shown = parts.Where(p => totals.GetValueOrDefault(p) > 0 && counts[p][^1] > 0).ToList();
        var lines = shown.Select(p =>
        {
            var size = totals[p];
            return new PlotLine(PartName(p), counts[p].Select(c => Math.Min(c, size) * 100.0 / size).ToList(), PartColor(p));
        }).ToList();
        var top = PercentTop(lines.Count == 0 ? 0 : lines.Max(l => l.Values.Max()) * 1.05);
        string When(int i) => i == 0 ? Short(from) : i == buckets.Count ? "Today" : Short(buckets[i - 1].To);
        string Full(int i) => i == 0 ? Kit.Date(from) : Kit.Date(buckets[i - 1].To);

        var chart = LineChart(lines, When,
            i => $"{Full(i)}: " + string.Join(" · ", shown.Select(p => $"{PartName(p)} {counts[p][i]}")),
            0, top, v => PercentText(v), "Point at the lines for each day");
        var legend = Legend(shown.Select(p =>
        {
            var size = totals[p];
            var now = counts[p][^1];
            return (PartName(p), $"{now} of {size} · {PercentText(Math.Min(now, size) * 100.0 / size)}", PartColor(p));
        }));
        return Frame("Growth", summary, "+" + started, color, Kit.Column(12, chart, legend),
            "Started means reviewed at least once; grammar counts once its lesson is finished. The line ends where the range ends.", action);
    }

    // ---- Your week

    /// <summary>Reviews on each day of the week over a range, the busiest day solid.</summary>
    public static FrameworkElement Week(ChartTimeline t, DateOnly from, DateOnly to, string note)
    {
        var color = Theme.Of(Tint.Grammar);
        var perDay = new double[7];
        for (var day = from; day <= to; day = day.AddDays(1))
            perDay[((int)day.DayOfWeek + 6) % 7] += t.Reviews.GetValueOrDefault(day);
        var best = -1;
        for (var i = 0; i < 7; i++)
            if (perDay[i] > 0 && (best < 0 || perDay[i] > perDay[best])) best = i;
        if (best < 0)
            return Frame("Your week", "Reviews on each day of the week", null, color, Empty("No reviews in this range. Pick a wider one."));

        var chart = BarChart([perDay], [color], WeekdayShort,
            i => $"{WeekdayShort[i]}: {Kit.Count((int)perDay[i], "review")}", "Point at a bar for the day", highlight: best);
        return Frame("Your week", $"You review most on {WeekdayFull[best]}", WeekdayShort[best], color, chart, note);
    }

    // ---- Study time

    /// <summary>Minutes studied on each day (or week, or month) of a range. Each review counts for up to a minute.</summary>
    public static FrameworkElement StudyTime(ChartTimeline t, DateOnly from, DateOnly to, Grain grain, List<Bucket> buckets, bool tab)
    {
        var color = Theme.Of(Tint.Skill);
        var millis = buckets.Select(b => b.Days().Sum(d => t.Millis.GetValueOrDefault(d))).ToList();
        var minutes = millis.Select(Minutes).ToList();
        var totalMillis = millis.Sum();
        var totalMinutes = Minutes(totalMillis);
        var days = Math.Max(1, to.DayNumber - from.DayNumber + 1);
        var average = Minutes(totalMillis / days);
        if (totalMinutes == 0)
            return Frame("Study time", "Minutes studied", null, color, Empty(tab ? "Your study time shows here after a few reviews." : "No study time in this range. Pick a wider one."));

        var week = tab ? Minutes(buckets.TakeLast(7).Sum(b => b.Days().Sum(d => t.Millis.GetValueOrDefault(d)))) : 0;
        var summary = tab ? $"{MinutesLabel(average)} a day on average · {MinutesLabel(week)} this week"
            : $"{MinutesLabel(average)} a day on average · {MinutesLabel(totalMinutes)} in all";
        var best = 0;
        for (var i = 1; i < minutes.Count; i++)
            if (minutes[i] > minutes[best]) best = i;
        var chart = BarChart([minutes.Select(m => (double)m).ToList()], [color], buckets.Select(b => b.Label).ToList(),
            i => $"{buckets[i].Range}: {MinutesLabel(minutes[i])}", "Point at a bar for the day", v => MinutesLabel((int)Math.Round(v)));
        var note = tab
            ? $"Your longest day in the last two weeks: {buckets[best].Range}, {MinutesLabel(minutes[best])}. Each review counts for up to a minute."
            : (grain == Grain.Day ? "" : GrainNote(grain) + " ") + $"The longest: {buckets[best].Range}, {MinutesLabel(minutes[best])}. Each review counts for up to a minute.";
        return Frame("Study time", summary, MinutesLabel(tab ? average : totalMinutes), color, chart, note);
    }

    // ---- Answers and right answers

    /// <summary>Answers on each of the last 30 study days.</summary>
    public static FrameworkElement AnswersADay(ChartTimeline t)
    {
        var color = Theme.Primary;
        var buckets = DaysOf(t.Today.AddDays(-29), t.Today);
        var counts = buckets.Select(b => t.Reviews.GetValueOrDefault(b.From)).ToList();
        var sum = counts.Sum();
        if (sum == 0)
            return Frame("Answers a day", "The last 30 days", null, color, Empty("No answers in the last 30 days."));
        var chart = BarChart([counts.Select(c => (double)c).ToList()], [color], buckets.Select(b => b.Label).ToList(),
            i => $"{buckets[i].Range}: {Kit.Count(counts[i], "answer")}", "Point at a bar for the day");
        return Frame("Answers a day", $"{Kit.Count(counts.Count(c => c > 0), "day")} studied in the last 30", sum.ToString("N0", Inv), color, chart);
    }

    /// <summary>The share of answers that were right, on each study day of the last 30. Again counts as wrong.</summary>
    public static FrameworkElement RightAnswers(ChartTimeline t)
    {
        var color = Theme.Right;
        var days = new List<(DateOnly Day, double Share, int Right, int Answers)>();
        int right = 0, answers = 0;
        for (var i = 29; i >= 0; i--)
        {
            var day = t.Today.AddDays(-i);
            var n = t.Reviews.GetValueOrDefault(day);
            if (n == 0) continue;
            var r = t.Right.GetValueOrDefault(day);
            right += r;
            answers += n;
            days.Add((day, 100.0 * r / n, r, n));
        }
        if (answers == 0)
            return Frame("Right answers", "How many answers were right, a day", null, color, Empty("No answers in the last 30 days."));
        var figure = 100 * right / answers + "%";
        if (days.Count < 2)
            return Frame("Right answers", "Again counts as a wrong answer", figure, color, Empty("Answer on a second day and the line draws."));
        var chart = LineChart([new PlotLine("Right", days.Select(d => d.Share).ToList(), color)],
            i => i == days.Count - 1 ? "Today" : Short(days[i].Day),
            i => $"{Kit.Date(days[i].Day)}: {days[i].Right} of {Kit.Count(days[i].Answers, "answer")} right",
            0, 100, v => Math.Round(v) + "%", "Point at the line for each day", dots: true);
        return Frame("Right answers", "Again counts as a wrong answer", figure, color, chart, "Each point is a day you studied.");
    }

    // ---- Test scores

    /// <summary>
    /// The score of each of the last 20 tests, oldest on the left, as a line of dots. [attempts] are the finished tests
    /// newest first, as <c>ExamRecords.History</c> gives them; null when there are none, so the chart is left out as on
    /// the phone.
    /// </summary>
    public static FrameworkElement? TestScores(IReadOnlyList<ExamAttempt> attempts)
    {
        if (attempts.Count == 0) return null;
        var color = Theme.Of(Tint.Kanji);
        var shown = attempts.Take(20).Reverse().ToList();
        var last = shown[^1];
        var passed = shown.Count(a => a.Passed);
        var summary = $"Last N{last.LevelNumber} test {last.Percent}%{(last.Passed ? ", passed" : "")} · passed {passed} of {shown.Count}";
        if (shown.Count < 2)
            return Frame("Test scores", summary, last.Percent + "%", color, Empty("Take a second test and the line draws."));
        var chart = LineChart([new PlotLine("Score", shown.Select(a => (double)a.Percent).ToList(), color)],
            i => Short(DateOnly.FromDateTime(shown[i].At.DateTime)),
            i => $"{Kit.Date(shown[i].At)}: {shown[i].Title}, {shown[i].Correct} of {shown[i].Total} right, {shown[i].Percent}%{(shown[i].Passed ? ", passed" : "")}",
            0, 100, v => Math.Round(v) + "%", "Point at a dot for each test", dots: true);
        return Frame("Test scores", summary, last.Percent + "%", color, chart, "Each dot is one test, oldest on the left. The line at the top is 100%.");
    }
}
