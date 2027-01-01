using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// A desktop dictionary: type Japanese (kanji, kana or romaji-free kana) or English, pick a word from the
/// list, and read it on the right with all its meanings, its kanji and sentences that use it.
/// </summary>
public sealed partial class DictionaryPage : PageBase
{
    private readonly TextBox _box = new() { PlaceholderText = "Search in Japanese or English   (Ctrl F)", FontSize = 15 };
    private readonly ListView _results = new() { SelectionMode = ListViewSelectionMode.Single };
    private readonly ScrollViewer _detail = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(32, 8, 36, 36) };
    private readonly TextBlock _found = Kit.Caption("");
    private readonly DispatcherTimer _wait = new() { Interval = TimeSpan.FromMilliseconds(180) };
    private List<WordBrief> _words = [];

    public DictionaryPage(MainWindow main) : base(main)
    {
        RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(380) });
        ColumnDefinitions.Add(new ColumnDefinition());

        var head = Kit.Column(8, Kit.Title("Dictionary"), _box, _found);
        head.Padding = new Thickness(36, 20, 16, 8);
        Children.Add(head);

        _results.Margin = new Thickness(24, 0, 8, 16);
        Grid.SetRow(_results, 1);
        Children.Add(_results);
        var side = new Border { Child = _detail, BorderBrush = Kit.CardStroke, BorderThickness = new Thickness(1, 0, 0, 0) };
        Grid.SetColumn(side, 1);
        Grid.SetRowSpan(side, 2);
        Children.Add(side);

        _box.TextChanged += (_, _) =>
        {
            _wait.Stop();
            _wait.Start();
        };
        _box.KeyDown += (_, e) =>
        {
            if (e.Key == Windows.System.VirtualKey.Down && _results.Items.Count > 0)
            {
                _results.SelectedIndex = Math.Max(0, _results.SelectedIndex);
                (_results.ContainerFromIndex(_results.SelectedIndex) as ListViewItem)?.Focus(FocusState.Keyboard);
                e.Handled = true;
            }
            else if (e.Key == Windows.System.VirtualKey.Enter && _words.Count > 0)
            {
                _results.SelectedIndex = 0;
                e.Handled = true;
            }
        };
        _wait.Tick += (_, _) =>
        {
            _wait.Stop();
            Search(_box.Text.Trim());
        };
        _results.SelectionChanged += (_, _) =>
        {
            if (_results.SelectedIndex >= 0 && _results.SelectedIndex < _words.Count) ShowWord(_words[_results.SelectedIndex].Id);
        };
        Welcome();
    }

    public override void Shown(object? arg)
    {
        switch (arg)
        {
            case long id:
                if (S.Dictionary.Brief(id) is { } brief)
                {
                    _box.Text = brief.Kanji ?? brief.Kana;
                    _wait.Stop();
                    Search(_box.Text);
                    var at = _words.FindIndex(w => w.Id == id);
                    if (at >= 0) _results.SelectedIndex = at;
                    else ShowWord(id);
                }
                break;
            case string text:
                if (text.Length > 0) _box.Text = text;
                FocusBox();
                break;
            default:
                if (_box.Text.Length == 0) FocusBox();
                break;
        }
    }

    /// <summary>Puts the cursor in the search box once the page is on screen.</summary>
    private void FocusBox() => DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () =>
    {
        _box.Focus(FocusState.Keyboard);
        _box.SelectAll();
    });

    private void Search(string text)
    {
        _results.Items.Clear();
        _words = text.Length == 0 ? [] : S.Dictionary.Search(text);
        foreach (var w in _words) _results.Items.Add(Row(w));
        _found.Text = text.Length == 0 ? "" : _words.Count == 0 ? "No words found" : _words.Count >= 80 ? "The first 80 words" : $"{_words.Count} words";
        if (text.Length == 0) Welcome();
    }

    private static UIElement Row(WordBrief w) => Kit.Column(0,
        Kit.Row(8,
            new TextBlock { Text = w.Kanji ?? w.Kana, FontSize = 18, FontFamily = Kit.JapaneseFont },
            new TextBlock { Text = w.Kanji != null ? w.Kana : "", FontFamily = Kit.JapaneseFont, Foreground = Kit.Muted, VerticalAlignment = VerticalAlignment.Center }),
        new TextBlock { Text = w.Meaning, FontSize = 12, Foreground = Kit.Muted, TextTrimming = TextTrimming.CharacterEllipsis, Margin = new Thickness(0, 0, 0, 6) });

    private void Welcome()
    {
        var panel = new StackPanel { Spacing = 10, Margin = new Thickness(0, 60, 0, 0), MaxWidth = 460, HorizontalAlignment = HorizontalAlignment.Left };
        panel.Children.Add(new TextBlock { Text = "辞書", FontSize = 56, FontFamily = Kit.JapaneseFont, Foreground = Kit.Soft(Kit.WordsColor, 0xB0) });
        panel.Children.Add(Kit.Subtitle("Look up any word"));
        panel.Children.Add(Kit.T("Type it in kanji or kana (食べる, たべる), or search the meaning in English (eat). The list updates as you type; ↓ moves into it.", 14, brush: Kit.Muted));
        _detail.Content = panel;
    }

    private void ShowWord(long id)
    {
        var word = S.Dictionary.Word(id);
        if (word == null)
        {
            _detail.Content = Kit.Caption("This word isn't in the dictionary.");
            return;
        }
        var writing = word.Writings.FirstOrDefault();
        var reading = word.Readings.FirstOrDefault() ?? "";
        var panel = new StackPanel { Spacing = 6, Margin = new Thickness(0, 16, 0, 0) };
        panel.Children.Add(Furigana.Build([new Ruby(writing ?? reading, writing != null ? reading : null)], 48));

        var others = word.Writings.Skip(1).Concat(word.Readings.Skip(1)).ToList();
        if (others.Count > 0) panel.Children.Add(new TextBlock { Text = "Also " + string.Join("、", others), FontFamily = Kit.JapaneseFont, Foreground = Kit.Muted });
        var studied = S.Store.Card(new CardKey(ItemKind.Word, id.ToString()));
        if (studied != null) panel.Children.Add(Kit.Row(0, Kit.Tag("In your study", Kit.WordsColor)));

        panel.Children.Add(Kit.Section("Meanings"));
        var n = 0;
        string? lastPos = null;
        foreach (var sense in word.Senses)
        {
            var pos = string.Join(", ", sense.PartsOfSpeech);
            if (pos.Length > 0 && pos != lastPos)
            {
                panel.Children.Add(new TextBlock { Text = pos, FontSize = 12, Foreground = Kit.Faint, Margin = new Thickness(0, 6, 0, 0) });
                lastPos = pos;
            }
            n++;
            var row = new Grid { ColumnSpacing = 10 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(22) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(new TextBlock { Text = n + ".", Foreground = Kit.Faint, FontSize = 15 });
            var text = new TextBlock { Text = string.Join("; ", sense.Glosses), FontSize = 15, TextWrapping = TextWrapping.Wrap, IsTextSelectionEnabled = true };
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }

        var kanji = (writing ?? "").Where(Japanese.IsKanji).Distinct().ToList();
        if (kanji.Count > 0)
        {
            panel.Children.Add(Kit.Section("Kanji"));
            var chips = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var c in kanji)
            {
                var info = S.Dictionary.Kanji(c.ToString());
                var chip = new Button
                {
                    Padding = new Thickness(12, 6, 14, 6),
                    Content = Kit.Row(10,
                        new TextBlock { Text = c.ToString(), FontSize = 26, FontFamily = Kit.JapaneseFont, Foreground = Kit.B(Kit.KanjiColor) },
                        Kit.Column(0,
                            new TextBlock { Text = info?.Meanings.FirstOrDefault() ?? "", FontWeight = FontWeights.SemiBold },
                            new TextBlock { Text = info?.Level is { } l ? Kit.Level(l) : "", FontSize = 11, Foreground = Kit.Faint })),
                };
                var character = c.ToString();
                chip.Click += (_, _) => Main.Open("kanji", character);
                chips.Children.Add(chip);
            }
            panel.Children.Add(chips);
        }

        var sentences = S.Dictionary.SentencesWith(writing ?? reading, 5);
        if (sentences.Count > 0)
        {
            panel.Children.Add(Kit.Section("Sentences"));
            foreach (var sentence in sentences)
                panel.Children.Add(Kit.Card(Kit.Column(4,
                    Furigana.Build(sentence.Parts, 18),
                    new TextBlock { Text = sentence.Translation, Foreground = Kit.Muted, TextWrapping = TextWrapping.Wrap, IsTextSelectionEnabled = true }), 14));
        }
        _detail.Content = panel;
        _detail.ChangeView(null, 0, null, true);
    }
}
