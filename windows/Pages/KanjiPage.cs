using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// Every kanji of a level, in the course's themes, with the one picked shown beside them: its strokes
/// drawn in order, meanings, readings, how it stands in the learner's memory and words that use it.
/// </summary>
public sealed partial class KanjiPage : PageBase
{
    private readonly SelectorBar _levels = new();
    private readonly ScrollViewer _gridScroll = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(36, 8, 24, 36) };
    private readonly ScrollViewer _detail = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(24, 8, 28, 28) };
    private readonly TextBlock _count = Kit.Caption("");
    private readonly Dictionary<string, Button> _tiles = [];
    private int _level;
    private string? _selected;

    public KanjiPage(MainWindow main) : base(main)
    {
        RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        ColumnDefinitions.Add(new ColumnDefinition());
        ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(400) });

        var find = new AutoSuggestBox { PlaceholderText = "Find a kanji: 水 or water", Width = 260, QueryIcon = new SymbolIcon(Symbol.Find) };
        find.QuerySubmitted += (_, e) => Find(e.QueryText.Trim());
        foreach (var level in new[] { 5, 4, 3, 2, 1 })
            _levels.Items.Add(new SelectorBarItem { Text = Kit.Level(level), Tag = level });
        _levels.SelectionChanged += (_, _) =>
        {
            if (_levels.SelectedItem?.Tag is int level && level != _level) ShowLevel(level);
        };

        var head = new Grid { Padding = new Thickness(36, 20, 28, 8), ColumnSpacing = 16 };
        head.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        head.ColumnDefinitions.Add(new ColumnDefinition());
        head.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        head.Children.Add(Kit.Column(0, Kit.Title("Kanji"), _count));
        var bar = _levels;
        bar.VerticalAlignment = VerticalAlignment.Bottom;
        Grid.SetColumn(bar, 1);
        head.Children.Add(bar);
        find.VerticalAlignment = VerticalAlignment.Bottom;
        Grid.SetColumn(find, 2);
        head.Children.Add(find);
        Grid.SetColumnSpan(head, 2);
        Children.Add(head);

        Grid.SetRow(_gridScroll, 1);
        Children.Add(_gridScroll);
        var side = new Border { Child = _detail, BorderBrush = Kit.CardStroke, BorderThickness = new Thickness(1, 0, 0, 0) };
        Grid.SetRow(side, 1);
        Grid.SetColumn(side, 1);
        Children.Add(side);
    }

    public override void Shown(object? arg)
    {
        var character = arg as string;
        var level = character != null && S.Dictionary.Kanji(character)?.Level is { } l ? l : _level == 0 ? S.Store.Level : _level;
        ShowLevel(level, force: true);
        if (character != null) Select(character);
        else if (_selected == null || !_tiles.ContainsKey(_selected)) Select(_tiles.Keys.FirstOrDefault());
        else Select(_selected);
    }

    private void Find(string text)
    {
        if (text.Length == 0) return;
        var character = text.FirstOrDefault(Japanese.IsKanji);
        if (character != default)
        {
            Shown(character.ToString());
            return;
        }
        // By meaning: the first kanji of the level shown, then of any level, with that meaning.
        var hit = S.Dictionary.Search(text, 40)
            .SelectMany(w => (w.Kanji ?? "").Where(Japanese.IsKanji))
            .Select(c => c.ToString())
            .FirstOrDefault(c => S.Dictionary.Kanji(c)?.Meanings.Any(m => m.Contains(text, StringComparison.OrdinalIgnoreCase)) == true);
        if (hit != null) Shown(hit);
    }

    private void ShowLevel(int level, bool force = false)
    {
        if (level == _level && !force && _tiles.Count > 0) return;
        _level = level;
        var item = _levels.Items.FirstOrDefault(i => (int)i.Tag == level);
        if (_levels.SelectedItem != item) _levels.SelectedItem = item;

        var learned = S.Store.Cards().Keys.Where(k => k.Kind == ItemKind.Kanji).Select(k => k.Item).ToHashSet();
        var themes = S.Course.KanjiThemes(level);
        var groups = themes.Count > 0
            ? themes.Select(t => (Name: t.Name, Japanese: t.JapaneseName, Kanji: t.Kanji.Select(c => c.ToString()).ToList())).ToList()
            : [("All kanji", "", S.Dictionary.KanjiOfLevel(level))];

        _tiles.Clear();
        var page = new StackPanel { Spacing = 4 };
        var total = 0;
        var known = 0;
        foreach (var (name, japanese, kanji) in groups)
        {
            if (kanji.Count == 0) continue;
            var done = kanji.Count(learned.Contains);
            var heading = Kit.Row(8, new TextBlock { Text = name, FontWeight = FontWeights.SemiBold });
            if (japanese.Length > 0) heading.Children.Add(new TextBlock { Text = japanese, FontFamily = Kit.JapaneseFont, Foreground = Kit.Faint });
            heading.Children.Add(new TextBlock { Text = $"{done}/{kanji.Count}", Foreground = Kit.Faint, FontSize = 12, VerticalAlignment = VerticalAlignment.Center });
            heading.Margin = new Thickness(0, 14, 0, 6);
            page.Children.Add(heading);
            var wrap = new WrapPanel { Spacing = 6, LineSpacing = 6 };
            foreach (var c in kanji)
            {
                if (_tiles.ContainsKey(c)) continue;
                var tile = Tile(c, learned.Contains(c));
                _tiles[c] = tile;
                wrap.Children.Add(tile);
                total++;
                if (learned.Contains(c)) known++;
            }
            page.Children.Add(wrap);
        }
        _count.Text = $"{known} of {total} learned in {Kit.Level(level)}";
        _gridScroll.Content = page;
        _gridScroll.ChangeView(null, 0, null, true);
    }

    private Button Tile(string character, bool learned)
    {
        var tile = new Button
        {
            Width = 54,
            Height = 54,
            Padding = new Thickness(0),
            Content = new TextBlock { Text = character, FontSize = 26, FontFamily = Kit.JapaneseFont, Foreground = learned ? Kit.B(Kit.KanjiColor) : Kit.Ink },
            Background = learned ? Kit.Soft(Kit.KanjiColor, 0x1C) : Kit.ControlFill,
            CornerRadius = new CornerRadius(6),
        };
        tile.Click += (_, _) => Select(character);
        return tile;
    }

    private void Select(string? character)
    {
        if (_selected != null && _tiles.TryGetValue(_selected, out var before)) before.BorderBrush = Kit.ControlBorder;
        _selected = character;
        if (character == null)
        {
            _detail.Content = null;
            return;
        }
        if (_tiles.TryGetValue(character, out var tile))
        {
            tile.BorderBrush = Kit.B(Kit.Rose);
            tile.StartBringIntoView(new BringIntoViewOptions { VerticalAlignmentRatio = 0.3, AnimationDesired = true });
        }
        _detail.Content = Detail(character);
    }

    private UIElement Detail(string character)
    {
        var info = S.Dictionary.Kanji(character);
        var panel = new StackPanel { Spacing = 6 };
        if (info == null)
        {
            panel.Children.Add(new TextBlock { Text = character, FontSize = 120, FontFamily = Kit.JapaneseFont });
            panel.Children.Add(Kit.Caption("This kanji isn't in the dictionary."));
            return panel;
        }

        var drawing = info.Strokes.Count > 0 ? new StrokeView(info.Strokes, Kit.KanjiColor, 200) : null;
        var box = Kit.Card(drawing != null ? drawing : new TextBlock { Text = character, FontSize = 150, FontFamily = Kit.JapaneseFont }, 12);
        box.HorizontalAlignment = HorizontalAlignment.Left;
        var replay = new Button { Content = Kit.Row(6, Kit.Icon("\uE768", 12), new TextBlock { Text = "Draw again" }), Visibility = drawing != null ? Visibility.Visible : Visibility.Collapsed };
        replay.Click += (_, _) => drawing?.Play();
        panel.Children.Add(Kit.Row(14, box, Kit.Column(6,
            info.Level is { } level ? Kit.Tag(Kit.Level(level), Kit.Rose) : new Border(),
            Kit.Caption($"{info.Strokes.Count} strokes"),
            replay)));

        panel.Children.Add(new TextBlock { Text = string.Join(", ", info.Meanings.Take(5)), FontSize = 22, FontWeight = FontWeights.SemiBold, TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 10, 0, 0) });
        if (info.On.Count > 0) panel.Children.Add(Line("On", string.Join("、", info.On)));
        if (info.Kun.Count > 0) panel.Children.Add(Line("Kun", string.Join("、", info.Kun)));

        panel.Children.Add(Kit.Section("In your study"));
        var card = S.Store.Card(new CardKey(ItemKind.Kanji, character));
        panel.Children.Add(Kit.T(card?.Due is { } due
            ? $"Learned. Next review {(due <= DateTimeOffset.Now ? "is due now" : "in " + Fsrs.Label(due - DateTimeOffset.Now))}; {Remembered(card)}."
            : "Not learned yet. It comes in the course's order, a few new kanji a day.", 13, brush: Kit.Muted));

        if (info.Examples.Count > 0)
        {
            panel.Children.Add(Kit.Section("Words with it"));
            foreach (var w in info.Examples.Take(8))
            {
                var row = new Button
                {
                    HorizontalAlignment = HorizontalAlignment.Stretch,
                    HorizontalContentAlignment = HorizontalAlignment.Left,
                    Background = new SolidColorBrush(Microsoft.UI.Colors.Transparent),
                    BorderThickness = new Thickness(0),
                    Padding = new Thickness(8, 6, 8, 6),
                    Content = Kit.Column(0,
                        Kit.Row(8,
                            new TextBlock { Text = w.Kanji ?? w.Kana, FontSize = 18, FontFamily = Kit.JapaneseFont },
                            new TextBlock { Text = w.Kana, FontFamily = Kit.JapaneseFont, Foreground = Kit.Muted, VerticalAlignment = VerticalAlignment.Center }),
                        new TextBlock { Text = w.Meaning, FontSize = 12, Foreground = Kit.Muted, TextTrimming = TextTrimming.CharacterEllipsis }),
                };
                row.Click += (_, _) => Main.Open("dictionary", w.Id);
                panel.Children.Add(row);
            }
        }
        return panel;
    }

    private static string Remembered(Card card) =>
        Fsrs.Retrievability(card, DateTimeOffset.Now) is { } r ? $"about {Math.Round(r * 100)}% likely remembered today" : "just started";

    private static Grid Line(string label, string text)
    {
        var row = new Grid { Margin = new Thickness(0, 4, 0, 0) };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(44) });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        row.Children.Add(new TextBlock { Text = label, Foreground = Kit.Faint, VerticalAlignment = VerticalAlignment.Center });
        var value = new TextBlock { Text = text, FontFamily = Kit.JapaneseFont, FontSize = 17, TextWrapping = TextWrapping.Wrap };
        Grid.SetColumn(value, 1);
        row.Children.Add(value);
        return row;
    }
}
