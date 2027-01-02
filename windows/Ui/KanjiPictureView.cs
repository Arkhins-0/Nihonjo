using System.Runtime.InteropServices.WindowsRuntime;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Automation;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Documents;
using Microsoft.UI.Xaml.Markup;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Media.Imaging;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.Storage.Streams;
using Windows.UI;
using Path = Microsoft.UI.Xaml.Shapes.Path;

namespace Nihonjo.Ui;

/// <summary>
/// A new kanji's picture, as the phone's lesson shows it. With the pictures pack: the book's drawing beside
/// the kanji drawn from its strokes (each part in its own colour) with the book's words under them. Without
/// it, the app's own drawing with the kanji's strokes over it (a click shows the kanji alone and back). Then
/// the parts the kanji is made of. Gives null when there is nothing to show, so one line hooks it in:
/// <c>if (KanjiPictureView.For(S, kanji) is { } picture) page.Children.Add(picture);</c>
/// </summary>
public static class KanjiPictureView
{
    /// <summary>The colours a kanji's parts are drawn in, in the order the parts are listed.</summary>
    private static Color[] PartColors => new[] { Tint.Kanji, Tint.Words, Tint.Grammar, Tint.Dialogue, Tint.Sentences, Tint.Skill }.Select(Theme.Of).ToArray();

    /// <summary>True when there is a picture (or parts) to show for the kanji.</summary>
    public static bool Has(Study s, string kanji)
    {
        var set = KanjiPictures.Of(s.Course, kanji);
        return set.HasAnything || set.Parts.Count > 0;
    }

    /// <summary>
    /// The picture block for [kanji]. [detail] is the kanji page: every book picture is shown, not only the
    /// first. [parts] adds the row of parts the kanji is made of.
    /// </summary>
    public static UIElement? For(Study s, string kanji, bool detail = false, bool parts = true)
    {
        try
        {
            var set = KanjiPictures.Of(s.Course, kanji);
            var strokes = KanjiPictures.Strokes(kanji);
            var block = new StackPanel { Spacing = 14 };
            if (set.Book is { } book)
            {
                block.Children.Add(BookCard(kanji, book, strokes, set.Parts));
                if (detail)
                    foreach (var more in set.Books.Skip(1)) block.Children.Add(BookCard(kanji, more, [], []));
            }
            else if (set.Scene.Count > 0 && strokes.Count > 0) block.Children.Add(SceneCard(set, strokes));
            if (parts && set.Parts.Count > 0) block.Children.Add(MadeOf(set));
            return block.Children.Count > 0 ? block : null;
        }
        catch (Exception e)
        {
            Log.Write("kanji picture: " + e.Message);
            return null;
        }
    }

    // ---- The book's picture

    private static UIElement BookCard(string kanji, BookPicture book, IReadOnlyList<string> strokes, IReadOnlyList<KanjiPart> parts)
    {
        var row = Kit.Row(20, PictureFrame(kanji, book));
        if (strokes.Count > 0)
        {
            var drawn = Coloured(strokes, parts, 190);
            drawn.VerticalAlignment = VerticalAlignment.Center;
            row.Children.Add(drawn);
        }
        var column = Kit.Column(12, row);
        if (!string.IsNullOrWhiteSpace(book.Story)) column.Children.Add(Description(book.Story!, Theme.Of(Tint.Kanji)));
        return Kit.Card(column, 16);
    }

    /// <summary>The book's picture, black on white as in the book, at the book's own shape (mostly wider than tall).</summary>
    private static Border PictureFrame(string kanji, BookPicture book)
    {
        var fallback = Kit.Note("This picture can't be shown on this PC", 12.5, Theme.PillInk);
        fallback.TextAlignment = TextAlignment.Center;
        fallback.VerticalAlignment = VerticalAlignment.Center;
        fallback.Visibility = Visibility.Collapsed;
        var image = new Image { Stretch = Stretch.Uniform };
        AutomationProperties.SetName(image, "Picture of " + kanji);
        var inside = new Grid();
        inside.Children.Add(fallback);
        inside.Children.Add(image);
        Show(image, fallback, book.Image);
        return new Border
        {
            Width = 300,
            Height = 230,
            Background = Kit.B(Theme.White),
            CornerRadius = new CornerRadius(Kit.PanelCorner),
            Padding = new Thickness(8),
            Child = inside,
            VerticalAlignment = VerticalAlignment.Center,
        };
    }

    private static async void Show(Image image, UIElement fallback, byte[] bytes)
    {
        try
        {
            var bitmap = new BitmapImage { DecodePixelWidth = 640 };
            using var stream = new InMemoryRandomAccessStream();
            await stream.WriteAsync(bytes.AsBuffer());
            stream.Seek(0);
            await bitmap.SetSourceAsync(stream);
            image.Source = bitmap;
        }
        catch (Exception e)
        {
            // Windows without a WebP codec: the words still show.
            Log.Write("picture: " + e.Message);
            fallback.Visibility = Visibility.Visible;
        }
    }

    /// <summary>
    /// The book's words for the picture: its first line the English, with the words the book prints in bold
    /// between double stars in bold and the kanji's colour; the lines after it the Japanese.
    /// </summary>
    private static UIElement Description(string text, Color tint)
    {
        var lines = text.Split('\n').Select(l => l.Trim()).Where(l => l.Length > 0).ToList();
        var column = new StackPanel { Spacing = 4 };
        if (lines.Count == 0) return column;
        var english = Kit.T("", 16, 500);
        var pieces = lines[0].Split("**");
        for (var i = 0; i < pieces.Length; i++)
        {
            var run = new Run { Text = pieces[i] };
            if (i % 2 == 1)
            {
                run.FontFamily = Kit.Bold;
                run.FontWeight = Kit.Weight(700);
                run.Foreground = Kit.B(tint);
            }
            english.Inlines.Add(run);
        }
        column.Children.Add(english);
        foreach (var japanese in lines.Skip(1)) column.Children.Add(Kit.J(japanese, 14.5, 400, Theme.Muted));
        return column;
    }

    // ---- The kanji drawn from its strokes

    private static Geometry? ToGeometry(string d)
    {
        try
        {
            return (Geometry)XamlBindingHelper.ConvertValue(typeof(Geometry), StrokeView.Normalize(d));
        }
        catch (Exception e)
        {
            Log.Write("picture path: " + e.Message);
            return null;
        }
    }

    private static Path Line(string d, Color color, double width)
    {
        return new Path
        {
            Data = ToGeometry(d),
            Stroke = Kit.B(color),
            StrokeThickness = width,
            StrokeStartLineCap = PenLineCap.Round,
            StrokeEndLineCap = PenLineCap.Round,
            StrokeLineJoin = PenLineJoin.Round,
        };
    }

    /// <summary>The kanji's strokes all drawn at once, each part in its own colour.</summary>
    private static Viewbox Coloured(IReadOnlyList<string> strokes, IReadOnlyList<KanjiPart> parts, double size)
    {
        var colors = PartColors;
        var colorOf = new Dictionary<int, Color>();
        for (var i = 0; i < parts.Count; i++)
            foreach (var stroke in parts[i].Strokes) colorOf[stroke] = colors[i % colors.Length];
        var canvas = new Canvas { Width = 109, Height = 109 };
        for (var i = 0; i < strokes.Count; i++)
            canvas.Children.Add(Line(strokes[i], colorOf.GetValueOrDefault(i, Theme.Ink), 5));
        return new Viewbox { Child = canvas, Width = size, Height = size, Stretch = Stretch.Uniform };
    }

    // ---- The app's own drawing

    private static Color SceneColor(string name) =>
        KanjiPictures.SceneColors.TryGetValue(name, out var rgb) ? Theme.C(rgb) : Theme.C(0x9A8F96);

    /// <summary>The kanji's drawing with its strokes over it. "Picture" and "Kanji" switch between the drawing under them and the kanji alone.</summary>
    private static UIElement SceneCard(KanjiPictureSet set, IReadOnlyList<string> strokes)
    {
        var colors = PartColors;
        var tint = Theme.Of(Tint.Kanji);
        var colorOf = new Dictionary<int, Color>();
        for (var i = 0; i < set.Parts.Count; i++)
            foreach (var stroke in set.Parts[i].Strokes) colorOf[stroke] = colors[i % colors.Length];

        var canvas = new Canvas { Width = 109, Height = 109 };
        var scene = new Canvas { Width = 109, Height = 109 };
        foreach (var shape in set.Scene)
        {
            if (ToGeometry(shape.Path) is not { } geometry) continue;
            var color = shape.Color == KanjiPictures.TintColor ? Theme.Alpha(tint, 0.2) : SceneColor(shape.Color);
            var path = new Path { Data = geometry };
            if (shape.Width > 0)
            {
                path.Stroke = Kit.B(color);
                path.StrokeThickness = shape.Width;
                path.StrokeStartLineCap = PenLineCap.Round;
                path.StrokeEndLineCap = PenLineCap.Round;
                path.StrokeLineJoin = PenLineJoin.Round;
            }
            else path.Fill = Kit.B(color);
            scene.Children.Add(path);
        }
        canvas.Children.Add(scene);
        var lines = strokes.Select(d => Line(d, tint, 6)).ToList();
        foreach (var line in lines) canvas.Children.Add(line);

        void Apply(bool picture)
        {
            scene.Opacity = picture ? 1 : 0;
            for (var i = 0; i < lines.Count; i++)
            {
                lines[i].Stroke = Kit.B(picture ? Theme.Alpha(tint, 0.9) : colorOf.GetValueOrDefault(i, tint));
                lines[i].StrokeThickness = picture ? 6 : 4;
            }
        }
        Apply(true);

        var tabs = new PillTabs(["Picture", "Kanji"], 0, i => Apply(i == 0), _ => Theme.AccentBlock, 32);
        tabs.HorizontalAlignment = HorizontalAlignment.Center;
        var view = new Viewbox { Child = canvas, Width = 260, Height = 260, Stretch = Stretch.Uniform, HorizontalAlignment = HorizontalAlignment.Center };
        var column = Kit.Column(10, tabs, view);
        column.HorizontalAlignment = HorizontalAlignment.Center;
        var card = Kit.Card(column, 16);
        card.HorizontalAlignment = HorizontalAlignment.Left;
        return card;
    }

    // ---- The parts

    /// <summary>The parts the kanji is made of, each in its colour with its plain name and stroke count.</summary>
    private static UIElement MadeOf(KanjiPictureSet set)
    {
        var colors = PartColors;
        var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        for (var i = 0; i < set.Parts.Count; i++)
        {
            var part = set.Parts[i];
            var count = part.Strokes.Count == 1 ? "1 stroke" : $"{part.Strokes.Count} strokes";
            var text = set.PartNames.TryGetValue(part.Radical, out var name) && name.Length > 0 ? $"{name} · {count}" : count;
            var note = Kit.Note(text, 13);
            note.VerticalAlignment = VerticalAlignment.Center;
            wrap.Children.Add(Kit.Card(Kit.Row(10, Kit.J(part.Radical, 26, 700, colors[i % colors.Length], wrap: false), note), 10, 10));
        }
        var label = Kit.Eyebrow("Made of", Theme.Faint);
        return Kit.Column(8, label, wrap);
    }
}
