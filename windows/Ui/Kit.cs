using System.Text;
using System.Text.RegularExpressions;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Automation;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Markup;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;
using Windows.UI.Text;
using Path = Microsoft.UI.Xaml.Shapes.Path;

namespace Nihonjo.Ui;

/// <summary>
/// The building blocks of a page, the same language as the phone app, laid out for a window.
/// Everything is flat colour: no gradients, no rings, no shadows, and a border only for a state
/// (picked, right, wrong). A page is built in three levels, so the eye knows where to go:
///   1. one hero block in a solid colour, for what to do now;
///   2. colour blocks in the study colours, for the main choices;
///   3. plain cards and grouped lists, for everything else.
/// Numbers are set big on the block they belong to, and a kanji stands in for every icon.
/// </summary>
public static class Kit
{
    // ---- Type: Plus Jakarta Sans for the interface, Noto Sans JP for Japanese, both shipped with the app

    private const string Noto = "ms-appx:///Assets/Fonts/noto_sans_jp.ttf#Noto Sans JP";
    private const string Tail = ", " + Noto + ", Yu Gothic UI, Segoe UI";

    public static readonly FontFamily Regular = new("ms-appx:///Assets/Fonts/jakarta.ttf#Plus Jakarta Sans" + Tail);
    public static readonly FontFamily SemiBold = new("ms-appx:///Assets/Fonts/jakarta_semi_bold.ttf#Plus Jakarta Sans" + Tail);
    public static readonly FontFamily Bold = new("ms-appx:///Assets/Fonts/jakarta_bold.ttf#Plus Jakarta Sans" + Tail);
    public static readonly FontFamily JapaneseFont = new(Noto + ", Yu Gothic UI, Meiryo UI, Segoe UI");
    public static readonly FontFamily Icons = new("Segoe Fluent Icons, Segoe MDL2 Assets");
    public static readonly FontFamily Mono = new("Cascadia Mono, Consolas");

    public static FontFamily Face(int weight) => weight >= 650 ? Bold : weight >= 500 ? SemiBold : Regular;

    public static FontWeight Weight(int weight) => new() { Weight = (ushort)weight };

    public static SolidColorBrush B(Color c) => new(c);

    /// <summary>Text in the interface font. [lines] caps it and ends it with an ellipsis.</summary>
    public static TextBlock T(string text, double size = 14, int weight = 400, Color? color = null, bool wrap = true, int lines = 0, double tracking = 0)
    {
        var t = new TextBlock
        {
            Text = text,
            FontSize = size,
            FontWeight = Weight(weight),
            FontFamily = Face(weight),
            Foreground = B(color ?? Theme.Ink),
            TextWrapping = wrap ? TextWrapping.Wrap : TextWrapping.NoWrap,
        };
        if (lines > 0) t.MaxLines = lines;
        if (lines > 0 || !wrap) t.TextTrimming = TextTrimming.CharacterEllipsis;
        if (tracking != 0) t.CharacterSpacing = (int)Math.Round(tracking / size * 1000);
        return t;
    }

    /// <summary>Japanese text: kanji, kana, a sentence.</summary>
    public static TextBlock J(string text, double size = 18, int weight = 400, Color? color = null, bool wrap = true)
    {
        var t = T(text, size, weight, color, wrap);
        t.FontFamily = JapaneseFont;
        return t;
    }

    /// <summary>The quiet line under a title.</summary>
    public static TextBlock Note(string text, double size = 13, Color? color = null, int lines = 0) =>
        T(text, size, 500, color ?? Theme.Muted, lines: lines);

    /// <summary>An icon from Windows' own icon font, for the few universal marks: arrow, lock, play, search.</summary>
    public static FontIcon Icon(string glyph, double size = 16, Color? color = null) =>
        new() { Glyph = glyph, FontFamily = Icons, FontSize = size, Foreground = B(color ?? Theme.Ink), IsHitTestVisible = false };

    public const string ArrowIcon = "\uE72A";
    public const string BackIcon = "\uE72B";
    public const string ChevronIcon = "\uE76C";
    public const string LockIcon = "\uE72E";
    public const string PlayIcon = "\uE768";
    public const string StopIcon = "\uE71A";
    public const string SearchIcon = "\uE721";
    public const string CloseIcon = "\uE711";
    public const string CheckIcon = "\uE73E";
    public const string UpIcon = "\uE70E";
    public const string DownIcon = "\uE70D";
    public const string RedoIcon = "\uE72C";

    // ---- Layout helpers

    public static StackPanel Row(double spacing, params UIElement?[] children)
    {
        var p = new StackPanel { Orientation = Orientation.Horizontal, Spacing = spacing };
        foreach (var c in children) if (c != null) p.Children.Add(c);
        return p;
    }

    public static StackPanel Column(double spacing, params UIElement?[] children)
    {
        var p = new StackPanel { Spacing = spacing };
        foreach (var c in children) if (c != null) p.Children.Add(c);
        return p;
    }

    public static Border Gap(double height = 8, double width = 0) => new() { Height = height, Width = width };

    /// <summary>Children side by side in columns of equal width, all as tall as the tallest.</summary>
    public static Grid Cols(double spacing, params UIElement?[] children) =>
        Cols(spacing, children.Select(_ => 1.0).ToArray(), children);

    /// <summary>Children side by side, each as wide as its weight says.</summary>
    public static Grid Cols(double spacing, double[] weights, params UIElement?[] children)
    {
        var grid = new Grid { ColumnSpacing = spacing };
        for (var i = 0; i < children.Length; i++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(i < weights.Length ? weights[i] : 1, GridUnitType.Star) });
            if (children[i] is not FrameworkElement child) continue;
            Grid.SetColumn(child, i);
            grid.Children.Add(child);
        }
        return grid;
    }

    /// <summary>Children in rows of [perRow] columns of equal width: a grid of blocks.</summary>
    public static Grid Tiles(int perRow, double spacing, params UIElement?[] children)
    {
        var items = children.Where(c => c != null).Cast<UIElement>().ToList();
        var grid = new Grid { ColumnSpacing = spacing, RowSpacing = spacing };
        for (var c = 0; c < perRow; c++) grid.ColumnDefinitions.Add(new ColumnDefinition());
        for (var i = 0; i < items.Count; i++)
        {
            if (i % perRow == 0) grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            Grid.SetRow((FrameworkElement)items[i], i / perRow);
            Grid.SetColumn((FrameworkElement)items[i], i % perRow);
            grid.Children.Add(items[i]);
        }
        return grid;
    }

    /// <summary>[left] takes the room, [right] keeps its own width at the end.</summary>
    public static Grid Split(UIElement left, UIElement? right, double spacing = 12)
    {
        var grid = new Grid { ColumnSpacing = spacing };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(left);
        if (right is FrameworkElement r)
        {
            r.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(r, 1);
            grid.Children.Add(r);
        }
        return grid;
    }

    // ---- Things that are pressed

    private static double Luminance(Color c) => (0.2126 * c.R + 0.7152 * c.G + 0.0722 * c.B) / 255;

    /// <summary>
    /// Anything that can be pressed: flat, in [fill], a little lighter or darker under the pointer.
    /// It is a real button, so the keyboard reaches it. [name] is what a screen reader says.
    /// </summary>
    public static Button Press(UIElement content, Color fill, Action? onClick, double radius = 24, string? name = null, Color? hover = null)
    {
        Color over, down;
        if (hover is { } given) { over = given; down = given; }
        else if (fill.A < 255) { over = Theme.Hover; down = Theme.Hover; }
        else
        {
            var toward = Luminance(fill) < 0.6 ? Theme.White : Theme.C(0x000000);
            var step = Luminance(fill) < 0.6 ? 0.10 : 0.05;
            over = Theme.Mix(fill, toward, step);
            down = Theme.Mix(fill, toward, step * 1.8);
        }
        var button = new Button
        {
            Content = content,
            Padding = new Thickness(0),
            BorderThickness = new Thickness(0),
            CornerRadius = new CornerRadius(radius),
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Stretch,
            HorizontalContentAlignment = HorizontalAlignment.Stretch,
            VerticalContentAlignment = VerticalAlignment.Stretch,
            MinWidth = 0,
            MinHeight = 0,
            Background = B(fill),
        };
        var clear = B(Color.FromArgb(0, 0, 0, 0));
        button.Resources["ButtonBackground"] = B(fill);
        button.Resources["ButtonBackgroundPointerOver"] = B(over);
        button.Resources["ButtonBackgroundPressed"] = B(down);
        button.Resources["ButtonBackgroundDisabled"] = B(fill.A < 255 ? fill : Theme.Mix(fill, Theme.Page, 0.55));
        foreach (var key in new[] { "ButtonBorderBrush", "ButtonBorderBrushPointerOver", "ButtonBorderBrushPressed", "ButtonBorderBrushDisabled" })
            button.Resources[key] = clear;
        if (name != null) AutomationProperties.SetName(button, name);
        if (onClick != null) button.Click += (_, _) => onClick();
        return button;
    }

    /// <summary>A pill button. [color] null is the plain one; a colour makes it solid with white words.</summary>
    public static Button Pill(string text, Action? onClick, Color? color = null, double height = 44, string? hint = null, string? icon = null)
    {
        var ink = color == null ? Theme.Ink : Theme.White;
        var row = Row(8, T(text, 15, 700, ink, wrap: false));
        if (icon != null) row.Children.Add(Icon(icon, 14, ink));
        if (hint != null) row.Children.Add(T(hint, 12, 600, Theme.Alpha(ink, 0.7), wrap: false));
        foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        row.HorizontalAlignment = HorizontalAlignment.Center;
        row.VerticalAlignment = VerticalAlignment.Center;
        row.Margin = new Thickness(22, 0, 22, 0);
        var button = Press(row, color ?? Theme.CardHigh, onClick, height / 2, text);
        button.Height = height;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        button.VerticalAlignment = VerticalAlignment.Center;
        return button;
    }

    /// <summary>
    /// The readings switch of one page, as the phone app's "Furigana" chip: on shows the readings over
    /// kanji on this page, off hides them. It is not saved; the setting decides which kanji get a reading.
    /// </summary>
    public static Button FuriganaChip(bool on, Action onClick, Color tint)
    {
        var ink = on ? tint : Theme.Muted;
        var row = Row(6);
        if (on) row.Children.Add(Icon(CheckIcon, 12, ink));
        row.Children.Add(T("Furigana", 14, 700, ink, wrap: false));
        row.Children.Add(T("F", 12, 600, Theme.Alpha(ink, 0.7), wrap: false));
        foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        row.VerticalAlignment = VerticalAlignment.Center;
        row.Margin = new Thickness(14, 0, 14, 0);
        var button = Press(row, on ? Theme.Soft(tint) : Theme.CardHigh, onClick, 18, on ? "Furigana, on" : "Furigana, off");
        button.Height = 36;
        button.Margin = new Thickness(0, 0, 0, 6);
        return button;
    }

    /// <summary>The page's one main action: a solid pill in the accent.</summary>
    public static Button Main(string text, Action? onClick, string? hint = null, double height = 48) =>
        Pill(text, onClick, Theme.AccentBlock, height, hint, ArrowIcon);

    /// <summary>The action on a hero block: a white pill with dark words and an arrow.</summary>
    public static Button HeroPill(string text, Action? onClick, string? hint = null)
    {
        var row = Row(8, T(text, 16, 700, Theme.PillInk, wrap: false), Icon(ArrowIcon, 15, Theme.PillInk));
        if (hint != null) row.Children.Add(T(hint, 12, 600, Theme.Alpha(Theme.PillInk, 0.6), wrap: false));
        foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        row.VerticalAlignment = VerticalAlignment.Center;
        row.Margin = new Thickness(22, 0, 18, 0);
        var button = Press(row, Theme.White, onClick, 24, text, Theme.C(0xF1E9EC));
        button.Height = 48;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        return button;
    }

    /// <summary>A small round button holding one icon: back, close, play.</summary>
    public static Button IconButton(string icon, Action? onClick, string name, Color? fill = null, Color? ink = null, double size = 44)
    {
        var mark = Icon(icon, size * 0.38, ink ?? Theme.Ink);
        mark.HorizontalAlignment = HorizontalAlignment.Center;
        mark.VerticalAlignment = VerticalAlignment.Center;
        var button = Press(mark, fill ?? Theme.Card, onClick, size * 0.3, name);
        button.Width = size;
        button.Height = size;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        button.VerticalAlignment = VerticalAlignment.Center;
        ToolTipService.SetToolTip(button, name);
        return button;
    }

    // ---- Small pieces

    /// <summary>The solid kanji tile: flat colour with the kanji in white. Locked, it is grey.</summary>
    public static Border GlyphTile(string glyph, Color color, double size = 44, bool locked = false)
    {
        var kanji = glyph.All(c => c >= 0x2E80);
        var text = J(glyph, size * (kanji ? 0.5 : 0.36), 700, locked ? Theme.Faint : Theme.White, wrap: false);
        if (!kanji) text.FontFamily = Bold;
        text.HorizontalAlignment = HorizontalAlignment.Center;
        text.VerticalAlignment = VerticalAlignment.Center;
        return new Border
        {
            Width = size,
            Height = size,
            CornerRadius = new CornerRadius(size * 0.3),
            Background = B(locked ? Theme.CardHigh : color),
            Child = text,
            VerticalAlignment = VerticalAlignment.Center,
        };
    }

    /// <summary>Done, as a stamp: 済 in a round mark, pressed a little askew.</summary>
    public static Border DoneStamp(Color color, double size = 26)
    {
        var text = J("済", size * 0.5, 700, Theme.White, wrap: false);
        text.HorizontalAlignment = HorizontalAlignment.Center;
        text.VerticalAlignment = VerticalAlignment.Center;
        var stamp = new Border
        {
            Width = size,
            Height = size,
            CornerRadius = new CornerRadius(size / 2),
            Background = B(color),
            Child = text,
            RenderTransformOrigin = new Point(0.5, 0.5),
            RenderTransform = new RotateTransform { Angle = -12 },
            VerticalAlignment = VerticalAlignment.Center,
        };
        AutomationProperties.SetName(stamp, "Done");
        return stamp;
    }

    /// <summary>A small rounded label: a fact about something, like its level. With a colour it is tinted.</summary>
    public static Border Chip(string text, Color? color = null, bool solid = false)
    {
        var ink = solid ? Theme.White : color ?? Theme.Muted;
        var fill = solid ? color ?? Theme.AccentBlock : color is { } c ? Theme.Soft(c) : Theme.CardHigh;
        var label = T(text, 12.5, 700, ink, wrap: false);
        if (text.Any(Japanese.IsJapanese)) label.FontFamily = JapaneseFont;
        return new Border
        {
            Child = label,
            Background = B(fill),
            CornerRadius = new CornerRadius(10),
            Padding = new Thickness(10, 4, 10, 5),
            VerticalAlignment = VerticalAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Left,
        };
    }

    /// <summary>A key of the keyboard, named beside what it does.</summary>
    public static Border Key(string text, Color? ink = null, Color? fill = null) => new()
    {
        Child = new TextBlock { Text = text, FontSize = 12, FontFamily = Mono, Foreground = B(ink ?? Theme.Muted) },
        Background = B(fill ?? Theme.CardHigh),
        CornerRadius = new CornerRadius(6),
        Padding = new Thickness(7, 2, 7, 3),
        VerticalAlignment = VerticalAlignment.Center,
        HorizontalAlignment = HorizontalAlignment.Left,
    };

    /// <summary>A number set big over its name, for a row of figures.</summary>
    public static StackPanel Figure(string value, string label, Color? color = null, Color? labelColor = null, double size = 30)
    {
        var number = T(value, size, 700, color ?? Theme.Ink, wrap: false, tracking: -0.8);
        number.LineHeight = size * 1.12;
        return Column(1, number, T(label, 12, 600, labelColor ?? Theme.Muted, wrap: false));
    }

    /// <summary>A figure in white, for a solid block.</summary>
    public static StackPanel HeroFigure(string value, string label, double size = 30) =>
        Figure(value, label, Theme.White, Theme.White80, size);

    /// <summary>A flat bar filled as far as [fraction].</summary>
    public static Grid Bar(double fraction, Color color, Color? track = null, double height = 8)
    {
        fraction = double.IsNaN(fraction) ? 0 : Math.Clamp(fraction, 0, 1);
        var grid = new Grid { Height = height };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(Math.Max(fraction, 0.0001), GridUnitType.Star) });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(Math.Max(1 - fraction, 0.0001), GridUnitType.Star) });
        var back = new Border { Background = B(track ?? Theme.CardHigh), CornerRadius = new CornerRadius(height / 2) };
        Grid.SetColumnSpan(back, 2);
        grid.Children.Add(back);
        if (fraction > 0) grid.Children.Add(new Border { Background = B(color), CornerRadius = new CornerRadius(height / 2), MinWidth = height });
        return grid;
    }

    /// <summary>A shape from SVG path data, drawn in a [box] × [box] space and shown at [size].</summary>
    public static Viewbox Shape(string data, Color color, double size, double box = 24)
    {
        var path = new Path { Fill = B(color), Width = box, Height = box };
        try
        {
            path.Data = (Geometry)XamlBindingHelper.ConvertValue(typeof(Geometry), StrokeView.Normalize(data));
        }
        catch (Exception e)
        {
            Log.Write("shape: " + e.Message);
        }
        return new Viewbox { Child = path, Width = size, Height = size, Stretch = Stretch.Uniform, VerticalAlignment = VerticalAlignment.Center };
    }

    /// <summary>The flame of the streak.</summary>
    public static Viewbox Flame(double size, Color color) => Shape(
        "M19.48 12.35 C17.91 8.27 12.32 8.05 13.67 2.12 C13.77 1.68 13.3 1.34 12.92 1.57 C9.29 3.71 6.68 8 8.87 13.62 " +
        "C9.05 14.08 8.51 14.51 8.12 14.21 C6.31 12.84 6.12 10.87 6.28 9.46 C6.34 8.94 5.66 8.69 5.37 9.12 C4.69 10.16 4 11.84 4 14.37 " +
        "C4.38 19.97 9.11 21.69 10.81 21.91 C13.24 22.22 15.87 21.77 17.76 20.04 C19.84 18.11 20.6 15.03 19.48 12.35 Z " +
        "M10.2 17.38 C11.64 17.03 12.38 15.99 12.58 15.07 C12.91 13.64 11.62 12.24 12.49 9.98 C12.82 11.85 15.76 13.02 15.76 15.06 " +
        "C15.84 17.59 13.1 19.76 10.2 17.38 Z",
        color, size);

    // ---- Cards and blocks

    /// <summary>
    /// The largest corner a surface gets. This is a desktop window: panels have small corners, as the
    /// rest of Windows does, not the large round ones of a phone's cards.
    /// </summary>
    public const double PanelCorner = 12;

    /// <summary>A plain panel: flat, no border, small corners.</summary>
    public static Border Card(UIElement child, double padding = 20, double radius = PanelCorner, Color? fill = null) => new()
    {
        Child = child,
        Background = B(fill ?? Theme.Card),
        CornerRadius = new CornerRadius(Math.Min(radius, PanelCorner)),
        Padding = new Thickness(padding),
    };

    /// <summary>A card in a colour, faint: the colour at a low strength over the page.</summary>
    public static Border TintCard(UIElement child, Color color, double padding = 20, double radius = 24) =>
        Card(child, padding, radius, Theme.Soft(color));

    /// <summary>The small capitals line at the top of a block.</summary>
    public static TextBlock Eyebrow(string text, Color? color = null) =>
        T(text.ToUpperInvariant(), 12, 700, color ?? Theme.White80, wrap: false, tracking: 1.2);

    /// <summary>
    /// The hero of a page: one solid block of colour holding what to do now, with white text on it.
    /// [art] prints a kanji big and faint on its right side; it never adds to the block's size.
    /// </summary>
    public static FrameworkElement Hero(Color color, string? art, UIElement content, Action? onClick = null, double padding = 26, double artSize = 170)
    {
        var grid = new Grid();
        if (!string.IsNullOrWhiteSpace(art))
        {
            var canvas = new Canvas { IsHitTestVisible = false };
            var glyph = J(art[..1], artSize, 700, Color.FromArgb(0x29, 255, 255, 255), wrap: false);
            glyph.LineHeight = artSize;
            canvas.Children.Add(glyph);
            grid.Children.Add(canvas);
            grid.SizeChanged += (_, e) =>
            {
                grid.Clip = new RectangleGeometry { Rect = new Rect(0, 0, e.NewSize.Width, e.NewSize.Height) };
                glyph.Measure(new Size(double.PositiveInfinity, double.PositiveInfinity));
                Canvas.SetLeft(glyph, e.NewSize.Width - glyph.DesiredSize.Width + artSize * 0.12);
                Canvas.SetTop(glyph, (e.NewSize.Height - glyph.DesiredSize.Height) / 2);
            };
        }
        grid.Children.Add(new Border { Child = content, Padding = new Thickness(padding) });
        if (onClick != null) return Press(grid, color, onClick, 16);
        return new Border { Child = grid, Background = B(color), CornerRadius = new CornerRadius(16) };
    }

    /// <summary>
    /// A main choice as a solid block in its study colour: the kanji big at the top, an arrow in the
    /// corner when it opens, then a figure if it has one, its name and a line under it.
    /// </summary>
    public static FrameworkElement ColorBlock(string glyph, string title, string? detail, Color color, string? figure = null, Action? onClick = null, double minHeight = 150)
    {
        var top = new Grid();
        top.Children.Add(J(glyph, 34, 700, Theme.White, wrap: false));
        if (onClick != null)
        {
            var arrow = Icon(ArrowIcon, 13, Theme.White);
            arrow.HorizontalAlignment = HorizontalAlignment.Center;
            arrow.VerticalAlignment = VerticalAlignment.Center;
            top.Children.Add(new Border
            {
                Width = 30,
                Height = 30,
                CornerRadius = new CornerRadius(15),
                Background = B(Color.FromArgb(0x38, 255, 255, 255)),
                Child = arrow,
                HorizontalAlignment = HorizontalAlignment.Right,
                VerticalAlignment = VerticalAlignment.Top,
            });
        }
        var words = new StackPanel { VerticalAlignment = VerticalAlignment.Bottom, Margin = new Thickness(0, 14, 0, 0) };
        if (figure != null) words.Children.Add(T(figure, 34, 700, Theme.White, wrap: false, tracking: -0.8));
        words.Children.Add(T(title, 16, 700, Theme.White, lines: 2));
        if (detail != null) words.Children.Add(T(detail, 12.5, 600, Theme.White80, lines: 2));

        var grid = new Grid { MinHeight = minHeight - 36, Margin = new Thickness(18) };
        grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        grid.Children.Add(top);
        Grid.SetRow(words, 1);
        grid.Children.Add(words);
        if (onClick != null) return Press(grid, color, onClick, PanelCorner, title);
        return new Border { Child = grid, Background = B(color), CornerRadius = new CornerRadius(PanelCorner) };
    }

    /// <summary>
    /// Rows that belong together, as a table on the page: a hairline above, between the rows and
    /// below, and no box around them.
    /// </summary>
    public static Border ListGroup(params UIElement?[] rows)
    {
        var column = new StackPanel();
        foreach (var row in rows)
        {
            if (row == null) continue;
            if (column.Children.Count > 0)
                column.Children.Add(new Border { Height = 1, Background = B(Theme.Line), Opacity = 0.55, Margin = new Thickness(8, 0, 8, 0) });
            column.Children.Add(row);
        }
        return new Border
        {
            Child = column,
            BorderBrush = B(Theme.Line),
            BorderThickness = new Thickness(0, 1, 0, 1),
            Padding = new Thickness(0, 3, 0, 3),
        };
    }

    /// <summary>
    /// One row of a list group: a small kanji tile in the row's colour, the name and a line under it,
    /// then its figure in the colour, and a stamp when done, a lock, or an arrow when it opens.
    /// [trailing] takes the place of the mark: a switch, a stepper, a button.
    /// </summary>
    public static FrameworkElement ListRow(string glyph, string title, string? detail, Color color, string? value = null,
        bool done = false, bool locked = false, Action? onClick = null, UIElement? trailing = null)
    {
        var grid = new Grid { ColumnSpacing = 14, MinHeight = 44, Margin = new Thickness(8, 6, 12, 6) };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(GlyphTile(glyph, color, 38, locked));

        var name = T(title, 15.5, 700, locked ? Theme.Faint : Theme.Ink, lines: 1);
        if (title.Any(Japanese.IsJapanese)) name.FontFamily = JapaneseFont;
        var words = Column(1, name, detail != null ? Note(detail, 12.5, lines: 2) : null);
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 1);
        grid.Children.Add(words);

        if (value != null)
        {
            var figure = T(value, 17, 700, locked ? Theme.Faint : color, wrap: false);
            figure.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(figure, 2);
            grid.Children.Add(figure);
        }
        FrameworkElement? mark = trailing as FrameworkElement
            ?? (done ? DoneStamp(color)
                : locked ? Icon(LockIcon, 15, Theme.Faint)
                : onClick != null ? Icon(ChevronIcon, 13, Theme.Faint) : null);
        if (mark != null)
        {
            mark.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(mark, 3);
            grid.Children.Add(mark);
        }
        if (done) grid.Opacity = 0.62;
        if (onClick != null && !locked) return Press(grid, Color.FromArgb(0, 0, 0, 0), onClick, 8, title);
        return grid;
    }

    /// <summary>
    /// The thing to do next, as a solid block in its colour: a small capitals line, its name, a line
    /// under it and a white round arrow, with its kanji printed faintly behind.
    /// </summary>
    public static FrameworkElement NextBlock(string eyebrow, string glyph, string title, string? detail, Color color, Action onClick)
    {
        var words = Column(2, Eyebrow(eyebrow), T(title, 22, 700, Theme.White, lines: 1), detail != null ? T(detail, 13.5, 600, Theme.White80, lines: 2) : null);
        words.VerticalAlignment = VerticalAlignment.Center;
        var arrow = Icon(ArrowIcon, 16, color);
        arrow.HorizontalAlignment = HorizontalAlignment.Center;
        arrow.VerticalAlignment = VerticalAlignment.Center;
        var round = new Border { Width = 40, Height = 40, CornerRadius = new CornerRadius(20), Background = B(Theme.White), Child = arrow };
        var block = Hero(color, glyph, Split(words, round), onClick, 18, 104);
        if (block is Button button)
        {
            button.CornerRadius = new CornerRadius(PanelCorner);
            AutomationProperties.SetName(button, title);
        }
        return block;
    }

    /// <summary>
    /// One step of a path down the page: its number in a round mark on a line that joins the steps,
    /// and [content] beside it. [state]: 0 still ahead, 1 the next one (solid in [color]), 2 done
    /// (a stamp), 3 locked.
    /// </summary>
    public static Grid PathStep(int number, int state, Color color, bool first, bool last, UIElement content, double gap = 10)
    {
        var grid = new Grid { ColumnSpacing = 12 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(30) });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        var line = new Grid { HorizontalAlignment = HorizontalAlignment.Center, Width = 2 };
        line.RowDefinitions.Add(new RowDefinition());
        line.RowDefinitions.Add(new RowDefinition());
        if (!first) line.Children.Add(new Border { Background = B(Theme.CardHigh), Margin = new Thickness(0, 0, 0, gap / 2) });
        if (!last)
        {
            var lower = new Border { Background = B(Theme.CardHigh), Margin = new Thickness(0, -gap / 2, 0, 0) };
            Grid.SetRow(lower, 1);
            line.Children.Add(lower);
        }
        grid.Children.Add(line);
        FrameworkElement mark;
        if (state == 2) mark = DoneStamp(color, 28);
        else
        {
            var text = state == 3 ? (FrameworkElement)Icon(LockIcon, 12, Theme.Faint) : T(number.ToString(), 13, 700, state == 1 ? Theme.White : Theme.Muted, wrap: false);
            text.HorizontalAlignment = HorizontalAlignment.Center;
            text.VerticalAlignment = VerticalAlignment.Center;
            mark = new Border { Width = 28, Height = 28, CornerRadius = new CornerRadius(14), Background = B(state == 1 ? color : Theme.CardHigh), Child = text };
        }
        mark.HorizontalAlignment = HorizontalAlignment.Center;
        mark.VerticalAlignment = VerticalAlignment.Center;
        mark.Margin = new Thickness(0, 0, 0, last ? 0 : gap);
        grid.Children.Add(mark);
        if (content is FrameworkElement body)
        {
            body.Margin = new Thickness(0, 0, 0, last ? 0 : gap);
            Grid.SetColumn(body, 1);
            grid.Children.Add(body);
        }
        return grid;
    }

    /// <summary>
    /// An answer to pick. [state]: 0 to be picked, 1 picked (tinted, with a border in [tint]), 2 right
    /// (green, ticked), 3 wrong (red, crossed), 4 set aside (dim). The border shows a state only.
    /// [key] names the key that picks it ("1").
    /// </summary>
    public static Button Choice(UIElement content, int state, Action? onClick, Color? tint = null, string? name = null, string? key = null)
    {
        var edge = state switch { 1 => tint ?? Theme.Primary, 2 => Theme.Right, 3 => Theme.Wrong, _ => (Color?)null };
        var fill = state switch { 1 => Theme.Soft(tint ?? Theme.Primary), 2 => Theme.Soft(Theme.Right), 3 => Theme.Soft(Theme.Wrong), 4 => Theme.CardLow, _ => Theme.CardHigh };
        var grid = new Grid { ColumnSpacing = 12, Margin = new Thickness(16, 13, 16, 13) };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        if (key != null) grid.Children.Add(Key(key));
        if (content is FrameworkElement body)
        {
            body.VerticalAlignment = VerticalAlignment.Center;
            if (state == 4) body.Opacity = 0.5;
            Grid.SetColumn(body, 1);
            grid.Children.Add(body);
        }
        if (state is 2 or 3)
        {
            var mark = Icon(state == 2 ? CheckIcon : CloseIcon, 15, edge);
            mark.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(mark, 2);
            grid.Children.Add(mark);
        }
        var button = Press(grid, fill, state == 0 ? onClick : null, 10, name, state == 0 ? null : fill);
        if (edge is { } line)
        {
            button.BorderThickness = new Thickness(1.5);
            foreach (var resource in new[] { "ButtonBorderBrush", "ButtonBorderBrushPointerOver", "ButtonBorderBrushPressed", "ButtonBorderBrushDisabled" })
                button.Resources[resource] = B(line);
            button.BorderBrush = B(line);
        }
        return button;
    }

    /// <summary>A short note on a faint card of a colour: a warning in red, a tip in teal, why an answer is right in green.</summary>
    public static Border SoftNote(string text, Color color, string? title = null) =>
        TintCard(Column(2, title != null ? T(title, 13, 700, color) : null, T(text, 14, 500, Theme.Ink)), color, 16, 18);

    // ---- The page's own words

    /// <summary>
    /// Page opening: a small accent line over a large title, and the page's kanji on a solid tag of
    /// the accent at the right. Two kanji stand one under the other, like the label on a book's spine.
    /// A pushed page gets a back button before its title.
    /// </summary>
    public static Grid Header(string title, string glyph, string? eyebrow = null, string? badge = null, Action? back = null, UIElement? trailing = null)
    {
        var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(0, 0, 0, 18) };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        if (back != null)
        {
            var button = IconButton(BackIcon, back, "Back");
            button.VerticalAlignment = VerticalAlignment.Bottom;
            button.Margin = new Thickness(0, 0, 0, 4);
            grid.Children.Add(button);
        }
        var words = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Bottom };
        if (eyebrow != null)
        {
            var line = Row(10, T(eyebrow, 14, 600, Theme.Primary, wrap: false, tracking: 0.6));
            if (badge != null)
            {
                var pill = Chip(badge, Theme.Primary);
                pill.CornerRadius = new CornerRadius(12);
                line.Children.Add(pill);
            }
            words.Children.Add(line);
        }
        var name = T(title, 38, 700, Theme.Ink, tracking: -1.2);
        name.LineHeight = 44;
        if (title.Any(Japanese.IsJapanese)) name.FontFamily = JapaneseFont;
        words.Children.Add(name);
        Grid.SetColumn(words, 1);
        grid.Children.Add(words);
        if (trailing is FrameworkElement end)
        {
            end.VerticalAlignment = VerticalAlignment.Bottom;
            Grid.SetColumn(end, 2);
            grid.Children.Add(end);
        }
        if (!string.IsNullOrWhiteSpace(glyph))
        {
            var tag = HeaderTag(glyph);
            Grid.SetColumn(tag, 3);
            grid.Children.Add(tag);
        }
        return grid;
    }

    private static Border HeaderTag(string glyph)
    {
        var kanji = glyph.All(c => c >= 0x2E80);
        var stack = new StackPanel { VerticalAlignment = VerticalAlignment.Center, HorizontalAlignment = HorizontalAlignment.Center };
        if (kanji)
        {
            foreach (var letter in glyph)
            {
                var text = J(letter.ToString(), 26, 700, Theme.White, wrap: false);
                text.LineHeight = 31;
                text.HorizontalAlignment = HorizontalAlignment.Center;
                stack.Children.Add(text);
            }
        }
        else stack.Children.Add(T(glyph, 20, 700, Theme.White, wrap: false));
        return new Border
        {
            Child = stack,
            Background = B(Theme.AccentBlock),
            CornerRadius = new CornerRadius(18),
            MinHeight = 52,
            MinWidth = 52,
            Padding = kanji ? new Thickness(0, 9, 0, 9) : new Thickness(14, 0, 14, 0),
            VerticalAlignment = VerticalAlignment.Bottom,
        };
    }

    /// <summary>A section label: its name set bold, with the Japanese word after it in the accent.</summary>
    public static Grid Section(string english, string japanese, UIElement? trailing = null)
    {
        var words = Row(8, T(english, 20, 700, Theme.Ink, wrap: false, tracking: -0.3));
        if (japanese.Length > 0)
        {
            var word = J(japanese, 14, 700, Theme.Primary, wrap: false);
            word.VerticalAlignment = VerticalAlignment.Center;
            word.Margin = new Thickness(0, 3, 0, 0);
            words.Children.Add(word);
        }
        var grid = Split(words, trailing);
        grid.Margin = new Thickness(4, 26, 4, 10);
        return grid;
    }

    // ---- Choices

    /// <summary>A switch: a pill that is solid in [color] when on.</summary>
    public static Button Switch(bool on, Action<bool> changed, string name, Color? color = null)
    {
        var knob = new Border { Width = 20, Height = 20, CornerRadius = new CornerRadius(10), Background = B(Theme.White), VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(3, 0, 3, 0) };
        var track = new Border { Width = 48, Height = 26, CornerRadius = new CornerRadius(13), Child = knob };
        void Draw()
        {
            track.Background = B(on ? color ?? Theme.AccentBlock : Theme.CardHigh);
            knob.HorizontalAlignment = on ? HorizontalAlignment.Right : HorizontalAlignment.Left;
            knob.Background = B(on || Theme.Dark ? Theme.White : Theme.Faint);
        }
        Draw();
        Button? button = null;
        button = Press(track, Color.FromArgb(0, 0, 0, 0), () =>
        {
            on = !on;
            Draw();
            AutomationProperties.SetName(button!, name + (on ? ", on" : ", off"));
            changed(on);
        }, 13, name + (on ? ", on" : ", off"), Color.FromArgb(0, 0, 0, 0));
        button.HorizontalAlignment = HorizontalAlignment.Right;
        button.VerticalAlignment = VerticalAlignment.Center;
        return button;
    }

    /// <summary>A number with a button to each side of it.</summary>
    public static StackPanel Stepper(int value, int min, int max, int step, Action<int> changed, string name, Func<int, string>? label = null)
    {
        var text = T("", 17, 700, Theme.Ink, wrap: false);
        text.MinWidth = 44;
        text.TextAlignment = TextAlignment.Center;
        text.VerticalAlignment = VerticalAlignment.Center;
        void Draw() => text.Text = label?.Invoke(value) ?? value.ToString();
        Draw();
        Button Side(string sign, int by)
        {
            var mark = T(sign, 18, 700, Theme.Ink, wrap: false);
            mark.HorizontalAlignment = HorizontalAlignment.Center;
            mark.VerticalAlignment = VerticalAlignment.Center;
            var button = Press(mark, Theme.CardHigh, () =>
            {
                var next = Math.Clamp(value + by, min, max);
                if (next == value) return;
                value = next;
                Draw();
                changed(value);
            }, 12, name + (by > 0 ? ", more" : ", fewer"));
            button.Width = 36;
            button.Height = 36;
            return button;
        }
        var row = Row(4, Side("−", -step), text, Side("+", step));
        row.VerticalAlignment = VerticalAlignment.Center;
        return row;
    }

    /// <summary>A text box in the flat style: a pill on the card colour, with no line under it.</summary>
    public static TextBox Field(string placeholder, double height = 48, Color? fill = null)
    {
        var box = new TextBox
        {
            PlaceholderText = placeholder,
            FontSize = 15,
            FontFamily = SemiBold,
            Height = height,
            Padding = new Thickness(20, (height - 21) / 2, 12, 0),
            CornerRadius = new CornerRadius(height / 2),
            BorderThickness = new Thickness(0),
            Foreground = B(Theme.Ink),
            Background = B(fill ?? Theme.Card),
        };
        var back = B(fill ?? Theme.Card);
        var clear = B(Color.FromArgb(0, 0, 0, 0));
        foreach (var key in new[] { "TextControlBackground", "TextControlBackgroundPointerOver", "TextControlBackgroundFocused" })
            box.Resources[key] = back;
        foreach (var key in new[] { "TextControlBorderBrush", "TextControlBorderBrushPointerOver", "TextControlBorderBrushFocused" })
            box.Resources[key] = clear;
        foreach (var key in new[] { "TextControlForeground", "TextControlForegroundPointerOver", "TextControlForegroundFocused" })
            box.Resources[key] = B(Theme.Ink);
        foreach (var key in new[] { "TextControlPlaceholderForeground", "TextControlPlaceholderForegroundPointerOver", "TextControlPlaceholderForegroundFocused" })
            box.Resources[key] = B(Theme.Faint);
        box.Resources["TextControlBorderThemeThicknessFocused"] = new Thickness(0);
        box.SelectionHighlightColor = B(Theme.Alpha(Theme.Primary, 0.45));
        return box;
    }

    /// <summary>A play button that says Japanese aloud. It takes no room where Windows has no Japanese voice.</summary>
    public static FrameworkElement Play(string japanese, Color? color = null, double size = 40) =>
        Play(Speech.Of(japanese), color, size);

    /// <summary>The same for words already built for the voice: a word by its reading, a conversation with its speakers.</summary>
    public static FrameworkElement Play(SpeakText text, Color? color = null, double size = 40)
    {
        if (!Speaker.Available || text.IsBlank) return new Border();
        var mark = Icon(PlayIcon, size * 0.38, Theme.White);
        mark.HorizontalAlignment = HorizontalAlignment.Center;
        mark.VerticalAlignment = VerticalAlignment.Center;
        var button = Press(mark, color ?? Theme.AccentBlock, () => Speaker.Toggle(text), size / 2, "Read aloud");
        button.Width = size;
        button.Height = size;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        button.VerticalAlignment = VerticalAlignment.Center;
        ToolTipService.SetToolTip(button, "Read aloud");
        // A stop sign while its own words are being said.
        void Update() => mark.Glyph = text.Same(Speaker.Speaking) ? StopIcon : PlayIcon;
        button.Loaded += (_, _) =>
        {
            Speaker.Changed -= Update;
            Speaker.Changed += Update;
            Update();
        };
        button.Unloaded += (_, _) => Speaker.Changed -= Update;
        return button;
    }

    public static string Level(int level) => $"N{level}";

    /// <summary>"9 Dec 2026".</summary>
    public static string Date(DateOnly day) => day.ToString("d MMM yyyy", System.Globalization.CultureInfo.InvariantCulture);

    public static string Date(DateTimeOffset at) => at.ToLocalTime().ToString("d MMM yyyy", System.Globalization.CultureInfo.InvariantCulture);

    /// <summary>"1 kanji", "3 kanji", "1 word", "4 words".</summary>
    public static string Count(int n, string one, string? many = null) => $"{n} {(n == 1 ? one : many ?? one + "s")}";
}

/// <summary>Tabs as pills in a row: the current one solid, the rest plain.</summary>
public sealed partial class PillTabs : StackPanel
{
    private readonly IReadOnlyList<string> _labels;
    private readonly Action<int> _changed;
    private readonly Func<int, Color>? _colorOf;
    private readonly double _height;
    private int _selected;

    /// <summary>[colorOf] gives a tab its own colour when picked (a level's colour); without it the accent is used.</summary>
    public PillTabs(IReadOnlyList<string> labels, int selected, Action<int> changed, Func<int, Color>? colorOf = null, double height = 40)
    {
        _labels = labels;
        _selected = selected;
        _changed = changed;
        _colorOf = colorOf;
        _height = height;
        Orientation = Orientation.Horizontal;
        Spacing = 6;
        Draw();
    }

    public int Selected
    {
        get => _selected;
        set
        {
            if (_selected == value) return;
            _selected = value;
            Draw();
        }
    }

    private void Draw()
    {
        Children.Clear();
        for (var i = 0; i < _labels.Count; i++)
        {
            var at = i;
            var picked = i == _selected;
            var text = Kit.T(_labels[i], 14.5, picked ? 700 : 600, picked ? Theme.White : Theme.Muted, wrap: false);
            if (_labels[i].Any(Japanese.IsJapanese)) text.FontFamily = Kit.JapaneseFont;
            text.VerticalAlignment = VerticalAlignment.Center;
            text.HorizontalAlignment = HorizontalAlignment.Center;
            text.Margin = new Thickness(18, 0, 18, 1);
            var button = Kit.Press(text, picked ? _colorOf?.Invoke(i) ?? Theme.AccentBlock : Theme.Card, () =>
            {
                if (at == _selected) return;
                _selected = at;
                Draw();
                _changed(at);
            }, _height / 2, _labels[i]);
            button.Height = _height;
            Children.Add(button);
        }
    }
}

/// <summary>A ring filled as far as a fraction, with anything in its middle.</summary>
public sealed partial class Ring : Grid
{
    public Ring(double fraction, Color color, Color track, double size = 76, double stroke = 8, UIElement? content = null)
    {
        Width = size;
        Height = size;
        VerticalAlignment = VerticalAlignment.Center;
        fraction = double.IsNaN(fraction) ? 0 : Math.Clamp(fraction, 0, 1);
        Children.Add(new Ellipse { Stroke = Kit.B(track), StrokeThickness = stroke });
        if (fraction >= 0.999) Children.Add(new Ellipse { Stroke = Kit.B(color), StrokeThickness = stroke });
        else if (fraction > 0.001)
        {
            var r = (size - stroke) / 2;
            var c = size / 2;
            var angle = 2 * Math.PI * fraction;
            var figure = new PathFigure { StartPoint = new Point(c, c - r), IsClosed = false };
            figure.Segments.Add(new ArcSegment
            {
                Point = new Point(c + r * Math.Sin(angle), c - r * Math.Cos(angle)),
                Size = new Size(r, r),
                IsLargeArc = fraction > 0.5,
                SweepDirection = SweepDirection.Clockwise,
            });
            var geometry = new PathGeometry();
            geometry.Figures.Add(figure);
            Children.Add(new Path
            {
                Data = geometry,
                Stroke = Kit.B(color),
                StrokeThickness = stroke,
                StrokeStartLineCap = PenLineCap.Round,
                StrokeEndLineCap = PenLineCap.Round,
            });
        }
        if (content is FrameworkElement middle)
        {
            middle.HorizontalAlignment = HorizontalAlignment.Center;
            middle.VerticalAlignment = VerticalAlignment.Center;
            Children.Add(middle);
        }
    }
}

/// <summary>Lays its children left to right and wraps them onto new lines, as text wraps.</summary>
public sealed partial class WrapPanel : Panel
{
    public double Spacing { get; set; }
    public double LineSpacing { get; set; }

    protected override Size MeasureOverride(Size available)
    {
        double x = 0, y = 0, line = 0, widest = 0;
        foreach (var child in Children)
        {
            child.Measure(new Size(available.Width, double.PositiveInfinity));
            var size = child.DesiredSize;
            if (x > 0 && x + size.Width > available.Width)
            {
                y += line + LineSpacing;
                x = 0;
                line = 0;
            }
            x += size.Width + Spacing;
            line = Math.Max(line, size.Height);
            widest = Math.Max(widest, x - Spacing);
        }
        return new Size(double.IsInfinity(available.Width) ? widest : Math.Min(widest, available.Width), y + line);
    }

    protected override Size ArrangeOverride(Size final)
    {
        double x = 0, y = 0, line = 0;
        foreach (var child in Children)
        {
            var size = child.DesiredSize;
            if (x > 0 && x + size.Width > final.Width)
            {
                y += line + LineSpacing;
                x = 0;
                line = 0;
            }
            child.Arrange(new Rect(x, y, size.Width, size.Height));
            x += size.Width + Spacing;
            line = Math.Max(line, size.Height);
        }
        return final;
    }
}

/// <summary>Japanese text with its readings above the kanji (furigana), wrapping like a paragraph.</summary>
public static class Furigana
{
    /// <summary>A reading written only in this letter is hidden: a line is drawn in its place.</summary>
    public const char Blank = '＿';

    /// <summary>
    /// [mark] is a piece of the plain text to set apart in [markColor]: the wrong part of a sentence,
    /// the grammar in an example. Colour only, never bold.
    /// </summary>
    public static FrameworkElement Build(IEnumerable<Ruby> parts, double size = 20, bool readings = true, Color? color = null,
        string? mark = null, Color? markColor = null, int weight = 500, bool? room = null)
    {
        var list = parts.ToList();
        // Room for readings only where a reading shows: a line without any sits close to the one above it.
        // Pieces that stand beside others say it themselves ([room]), so a row keeps one height.
        var space = room ?? (readings && list.Any(p => p.Reading != null));
        var panel = new WrapPanel { LineSpacing = space ? 4 : Math.Round(size * 0.3) };
        // Where the marked piece starts and ends in the plain text.
        var plain = string.Concat(list.Select(p => p.Text));
        var from = string.IsNullOrEmpty(mark) ? -1 : plain.IndexOf(mark, StringComparison.Ordinal);
        var to = from < 0 ? -1 : from + mark!.Length;
        var at = 0;
        foreach (var part in list)
        {
            // Plain text breaks per character, so a long sentence still wraps.
            if (part.Reading == null)
            {
                foreach (var c in part.Text)
                {
                    panel.Children.Add(Piece(c.ToString(), null, size, readings, at >= from && at < to ? markColor : color, weight, space));
                    at++;
                }
            }
            else
            {
                var marked = at < to && at + part.Text.Length > from;
                panel.Children.Add(Piece(part.Text, part.Reading, size, readings, marked ? markColor : color, weight, space));
                at += part.Text.Length;
            }
        }
        return panel;
    }

    /// <summary>Course text in furigana markup: 私[わたし]は学生[がくせい]です。</summary>
    public static FrameworkElement Markup(string markup, double size = 20, bool readings = true, Color? color = null,
        string? mark = null, Color? markColor = null, int weight = 500, bool? room = null) =>
        Build(Japanese.ParseMarkup(markup).Select(InKanaIfNotMet), size, readings, color, mark, markColor, weight, room);

    /// <summary>True when course text would show a reading over one of its words.</summary>
    public static bool HasReadings(string? markup) =>
        !string.IsNullOrEmpty(markup) && Japanese.ParseMarkup(markup).Select(InKanaIfNotMet).Any(p => p.Reading != null);

    /// <summary>
    /// The kanji the learner has started. Course text writes a word with any other kanji in kana, as
    /// the phone app does; null shows every word in its kanji.
    /// </summary>
    public static HashSet<char>? Met { get; set; }

    private static Ruby InKanaIfNotMet(Ruby part) =>
        Met != null && part.Reading != null && part.Text.Any(c => Japanese.IsKanji(c) && !Met.Contains(c))
            ? new Ruby(part.Reading, null)
            : part;

    private static StackPanel Piece(string text, string? reading, double size, bool readings, Color? color, int weight = 500, bool room = true)
    {
        var stack = new StackPanel { HorizontalAlignment = HorizontalAlignment.Center };
        if (!room)
        {
            var only = Kit.J(text, size, weight, color ?? Theme.Ink, wrap: false);
            only.HorizontalAlignment = HorizontalAlignment.Center;
            stack.Children.Add(only);
            return stack;
        }
        // A reading made of blanks is one to guess: a short line sits where it would be, no wider than its kanji.
        var blank = reading is { Length: > 0 } && reading.All(letter => letter == Blank);
        var above = Kit.J(reading == null || blank ? " " : reading, size * 0.5, 500, color is { } c && reading != null ? Theme.Alpha(c, 0.85) : Theme.Muted, wrap: false);
        above.HorizontalAlignment = HorizontalAlignment.Center;
        above.Opacity = readings && reading != null ? 1 : 0;
        var below = Kit.J(text, size, weight, color ?? Theme.Ink, wrap: false);
        below.HorizontalAlignment = HorizontalAlignment.Center;
        if (blank)
        {
            var line = new Border
            {
                Height = Math.Max(2, Math.Round(size * 0.045)),
                Width = Math.Max(12, text.Length * size * 0.72),
                CornerRadius = new CornerRadius(2),
                Background = Kit.B(color ?? Theme.Muted),
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Bottom,
                Margin = new Thickness(0, 0, 0, Math.Round(size * 0.1)),
            };
            var row = new Grid { HorizontalAlignment = HorizontalAlignment.Center };
            row.Children.Add(above);
            row.Children.Add(line);
            stack.Children.Add(row);
        }
        else stack.Children.Add(above);
        stack.Children.Add(below);
        return stack;
    }
}

/// <summary>
/// A kanji drawn from its strokes (KanjiVG paths in a 109 × 109 box), stroke by stroke in order: the
/// stroke being drawn in the study colour, the ones before it in ink. Click to draw it again.
/// </summary>
public sealed partial class StrokeView : Grid
{
    private readonly List<Path> _paths = [];
    private readonly DispatcherTimer _timer = new() { Interval = TimeSpan.FromMilliseconds(420) };
    private readonly Color _color;
    private readonly Color _ink;
    private int _shown;

    /// <summary>[ink] is the colour of the strokes already drawn; the page's ink when not given.</summary>
    public StrokeView(IReadOnlyList<string> strokes, Color color, double size = 200, Color? ink = null)
    {
        _color = color;
        _ink = ink ?? Theme.Ink;
        Width = size;
        Height = size;
        var canvas = new Canvas { Width = 109, Height = 109 };
        // Guide lines: a light cross through the middle, as on writing paper.
        var guide = Kit.B(Theme.Alpha(_ink, 0.16));
        canvas.Children.Add(new Line { X1 = 54.5, Y1 = 0, X2 = 54.5, Y2 = 109, Stroke = guide, StrokeThickness = 0.5, StrokeDashArray = [4, 4] });
        canvas.Children.Add(new Line { X1 = 0, Y1 = 54.5, X2 = 109, Y2 = 54.5, Stroke = guide, StrokeThickness = 0.5, StrokeDashArray = [4, 4] });
        foreach (var d in strokes)
        {
            Geometry? geometry = null;
            try
            {
                geometry = (Geometry)XamlBindingHelper.ConvertValue(typeof(Geometry), Normalize(d));
            }
            catch (Exception e)
            {
                Log.Write("stroke path: " + e.Message);
            }
            if (geometry == null) continue;
            var path = new Path
            {
                Data = geometry,
                Stroke = Kit.B(_ink),
                StrokeThickness = 3.6,
                StrokeStartLineCap = PenLineCap.Round,
                StrokeEndLineCap = PenLineCap.Round,
                StrokeLineJoin = PenLineJoin.Round,
                Opacity = 0,
            };
            _paths.Add(path);
            canvas.Children.Add(path);
        }
        Children.Add(new Viewbox { Child = canvas, Stretch = Stretch.Uniform });
        Background = Kit.B(Color.FromArgb(0, 0, 0, 0));
        _timer.Tick += (_, _) => Step();
        Tapped += (_, _) => Play();
        Loaded += (_, _) => Play();
        Unloaded += (_, _) => _timer.Stop();
    }

    public int StrokeCount => _paths.Count;

    public void Play()
    {
        _shown = 0;
        foreach (var p in _paths) p.Opacity = 0;
        _timer.Start();
    }

    private void Step()
    {
        if (_shown > 0) _paths[_shown - 1].Stroke = Kit.B(_ink);
        if (_shown >= _paths.Count)
        {
            _timer.Stop();
            return;
        }
        _paths[_shown].Stroke = Kit.B(_color);
        _paths[_shown].Opacity = 1;
        _shown++;
    }

    private static readonly Regex Token = new(@"[A-Za-z]|[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?");

    /// <summary>SVG path data as the XAML path syntax reads it: every number and command apart.</summary>
    public static string Normalize(string d)
    {
        var sb = new StringBuilder();
        foreach (Match m in Token.Matches(d)) sb.Append(m.Value).Append(' ');
        return sb.ToString().TrimEnd();
    }
}
