using System.Text;
using System.Text.RegularExpressions;
using Microsoft.UI;
using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Markup;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Foundation;
using Windows.UI;
using FontWeight = Windows.UI.Text.FontWeight;
using Path = Microsoft.UI.Xaml.Shapes.Path;

namespace Nihonjo.Ui;

/// <summary>
/// The look of Nihonjo on Windows: the system's own Fluent surfaces, type and controls, with the app's
/// colour for each kind of study (kanji red, words blue, grammar amber) and its rose for the main action.
/// </summary>
public static class Kit
{
    public static Color Rose => Color.FromArgb(255, 0xE2, 0x45, 0x6A);
    public static Color KanjiColor => Color.FromArgb(255, 0xE5, 0x48, 0x4D);
    public static Color WordsColor => Color.FromArgb(255, 0x3E, 0x8E, 0xDE);
    public static Color GrammarColor => Color.FromArgb(255, 0xE0, 0x9A, 0x0B);
    public static Color SentenceColor => Color.FromArgb(255, 0x2F, 0xA8, 0x6B);
    public static Color SkillColor => Color.FromArgb(255, 0x1B, 0xA8, 0xA0);

    public static readonly FontFamily JapaneseFont = new("Noto Sans JP, Yu Gothic UI, Meiryo UI, Segoe UI");
    public static readonly FontFamily MinchoFont = new("Yu Mincho, MS Mincho, Noto Serif JP, Yu Gothic UI");

    public static Brush B(Color c) => new SolidColorBrush(c);

    public static Brush Soft(Color c, byte alpha = 0x26) => new SolidColorBrush(Color.FromArgb(alpha, c.R, c.G, c.B));

    /// <summary>
    /// Whether the window shows the dark theme. The colours below are Windows' own Fluent values for the
    /// theme shown (the app's choice, not only Windows' setting), so pages are built again when it changes.
    /// </summary>
    public static bool Dark { get; set; } = true;

    private static Brush Fluent(uint dark, uint light)
    {
        var v = Dark ? dark : light;
        return new SolidColorBrush(Color.FromArgb((byte)(v >> 24), (byte)(v >> 16), (byte)(v >> 8), (byte)v));
    }

    public static Brush Ink => Fluent(0xFFFFFFFF, 0xE4000000);
    public static Brush Muted => Fluent(0xC5FFFFFF, 0x9E000000);
    public static Brush Faint => Fluent(0x87FFFFFF, 0x72000000);
    public static Brush CardFill => Fluent(0x0DFFFFFF, 0xB3FFFFFF);
    public static Brush CardStroke => Fluent(0x19000000, 0x0F000000);
    public static Brush Layer => Fluent(0x4C3A3A3A, 0x80FFFFFF);
    public static Brush Divider => Fluent(0x15FFFFFF, 0x14000000);
    public static Brush ControlFill => Fluent(0x0FFFFFFF, 0xB3FFFFFF);
    public static Brush ControlFillQuiet => Fluent(0x15FFFFFF, 0x0A000000);
    public static Brush ControlBorder => Fluent(0x18FFFFFF, 0x29000000);

    public static TextBlock T(string text, double size = 14, FontWeight? weight = null, Brush? brush = null, bool japanese = false)
    {
        var t = new TextBlock
        {
            Text = text,
            FontSize = size,
            TextWrapping = TextWrapping.Wrap,
            Foreground = brush ?? Ink,
        };
        if (weight is { } w) t.FontWeight = w;
        if (japanese || text.Any(Japanese.IsJapanese)) t.FontFamily = JapaneseFont;
        return t;
    }

    /// <summary>A page title in the Windows display style.</summary>
    public static TextBlock Title(string text) => new()
    {
        Text = text,
        Style = (Style)Application.Current.Resources["TitleTextBlockStyle"],
        Margin = new Thickness(0, 0, 0, 4),
    };

    public static TextBlock Subtitle(string text) => new()
    {
        Text = text,
        Style = (Style)Application.Current.Resources["SubtitleTextBlockStyle"],
    };

    public static TextBlock Caption(string text) => new()
    {
        Text = text,
        Style = (Style)Application.Current.Resources["CaptionTextBlockStyle"],
        Foreground = Muted,
        TextWrapping = TextWrapping.Wrap,
    };

    /// <summary>A section label over a group of content.</summary>
    public static TextBlock Section(string text) => new()
    {
        Text = text,
        Style = (Style)Application.Current.Resources["BodyStrongTextBlockStyle"],
        Margin = new Thickness(0, 18, 0, 8),
    };

    /// <summary>A Fluent card: the layer fill, a hairline border and 8 px corners.</summary>
    public static Border Card(UIElement child, double padding = 16) => new()
    {
        Child = child,
        Background = CardFill,
        BorderBrush = CardStroke,
        BorderThickness = new Thickness(1),
        CornerRadius = new CornerRadius(8),
        Padding = new Thickness(padding),
    };

    /// <summary>A small coloured tag: "N5", "Kanji", "noun".</summary>
    public static Border Tag(string text, Color color) => new()
    {
        Child = new TextBlock { Text = text, FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = B(color) },
        Background = Soft(color),
        CornerRadius = new CornerRadius(4),
        Padding = new Thickness(6, 2, 6, 2),
        Margin = new Thickness(0, 0, 6, 0),
        VerticalAlignment = VerticalAlignment.Center,
    };

    public static StackPanel Row(double spacing, params UIElement[] children)
    {
        var p = new StackPanel { Orientation = Orientation.Horizontal, Spacing = spacing };
        foreach (var c in children) p.Children.Add(c);
        return p;
    }

    public static StackPanel Column(double spacing, params UIElement[] children)
    {
        var p = new StackPanel { Spacing = spacing };
        foreach (var c in children) p.Children.Add(c);
        return p;
    }

    public static FontIcon Icon(string glyph, double size = 16) => new() { Glyph = glyph, FontSize = size };

    /// <summary>A glyph icon from Japanese text (漢, 文), for the navigation.</summary>
    public static FontIcon KanjiIcon(string glyph) => new() { Glyph = glyph, FontFamily = JapaneseFont, FontSize = 16 };

    public static Button Accent(string text, RoutedEventHandler click)
    {
        var b = new Button { Content = text, Style = (Style)Application.Current.Resources["AccentButtonStyle"] };
        b.Click += click;
        return b;
    }

    public static Button Plain(string text, RoutedEventHandler click)
    {
        var b = new Button { Content = text };
        b.Click += click;
        return b;
    }

    public static string Level(int level) => $"N{level}";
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
    public static FrameworkElement Build(IEnumerable<Ruby> parts, double size = 20, bool readings = true, Brush? brush = null)
    {
        var panel = new WrapPanel { LineSpacing = 4 };
        foreach (var part in parts)
        {
            // Plain text breaks per character, so a long sentence still wraps.
            if (part.Reading == null)
            {
                foreach (var c in part.Text) panel.Children.Add(Piece(c.ToString(), null, size, readings, brush));
            }
            else panel.Children.Add(Piece(part.Text, part.Reading, size, readings, brush));
        }
        return panel;
    }

    private static StackPanel Piece(string text, string? reading, double size, bool readings, Brush? brush)
    {
        var stack = new StackPanel { HorizontalAlignment = HorizontalAlignment.Center };
        stack.Children.Add(new TextBlock
        {
            Text = reading ?? " ",
            FontSize = size * 0.5,
            FontFamily = Kit.JapaneseFont,
            Foreground = Kit.Muted,
            HorizontalAlignment = HorizontalAlignment.Center,
            Opacity = readings && reading != null ? 1 : 0,
        });
        stack.Children.Add(new TextBlock
        {
            Text = text,
            FontSize = size,
            FontFamily = Kit.JapaneseFont,
            Foreground = brush ?? Kit.Ink,
            HorizontalAlignment = HorizontalAlignment.Center,
        });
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
    private int _shown;

    public StrokeView(IReadOnlyList<string> strokes, Color color, double size = 200)
    {
        _color = color;
        Width = size;
        Height = size;
        var canvas = new Canvas { Width = 109, Height = 109 };
        // Guide lines: a light cross through the middle, as on writing paper.
        canvas.Children.Add(new Line { X1 = 54.5, Y1 = 0, X2 = 54.5, Y2 = 109, Stroke = Kit.Divider, StrokeThickness = 0.5, StrokeDashArray = [4, 4] });
        canvas.Children.Add(new Line { X1 = 0, Y1 = 54.5, X2 = 109, Y2 = 54.5, Stroke = Kit.Divider, StrokeThickness = 0.5, StrokeDashArray = [4, 4] });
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
                Stroke = Kit.Ink,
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
        Background = new SolidColorBrush(Colors.Transparent);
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
        if (_shown > 0) _paths[_shown - 1].Stroke = Kit.Ink;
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
    private static string Normalize(string d)
    {
        var sb = new StringBuilder();
        foreach (Match m in Token.Matches(d)) sb.Append(m.Value).Append(' ');
        return sb.ToString().TrimEnd();
    }
}
