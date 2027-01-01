using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The course's grammar, to read like a reference book: the points of a level on the left, the one
/// picked on the right with how it is made, what it means, examples and a few questions to try.
/// Grammar is learned here, not reviewed.
/// </summary>
public sealed partial class GrammarPage : PageBase
{
    private readonly SelectorBar _levels = new();
    private readonly ListView _list = new() { SelectionMode = ListViewSelectionMode.Single };
    private readonly ScrollViewer _detail = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(32, 20, 36, 36) };
    private List<GrammarPoint> _points = [];
    private int _level;

    public GrammarPage(MainWindow main) : base(main)
    {
        RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(340) });
        ColumnDefinitions.Add(new ColumnDefinition());

        foreach (var level in new[] { 5, 4, 3, 2, 1 })
            _levels.Items.Add(new SelectorBarItem { Text = Kit.Level(level), Tag = level });
        _levels.SelectionChanged += (_, _) =>
        {
            if (_levels.SelectedItem?.Tag is int level && level != _level) ShowLevel(level);
        };
        var head = Kit.Column(4, Kit.Title("Grammar"), _levels);
        head.Padding = new Thickness(36, 20, 16, 8);
        Children.Add(head);

        _list.Margin = new Thickness(24, 0, 8, 16);
        Grid.SetRow(_list, 1);
        Children.Add(_list);
        _list.SelectionChanged += (_, _) =>
        {
            if (_list.SelectedIndex >= 0 && _list.SelectedIndex < _points.Count) ShowPoint(_points[_list.SelectedIndex]);
        };
        var side = new Border { Child = _detail, BorderBrush = Kit.CardStroke, BorderThickness = new Thickness(1, 0, 0, 0) };
        Grid.SetColumn(side, 1);
        Grid.SetRowSpan(side, 2);
        Children.Add(side);
    }

    public override void Shown(object? arg)
    {
        if (_level == 0) ShowLevel(S.Store.Level);
    }

    private void ShowLevel(int level)
    {
        _level = level;
        var item = _levels.Items.FirstOrDefault(i => (int)i.Tag == level);
        if (_levels.SelectedItem != item) _levels.SelectedItem = item;
        _points = S.Course.Grammar(level);
        _list.Items.Clear();
        var n = 0;
        foreach (var p in _points)
        {
            n++;
            var row = new Grid { ColumnSpacing = 10, Padding = new Thickness(0, 6, 0, 6) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(26) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(new TextBlock { Text = n.ToString(), Foreground = Kit.Faint, FontSize = 12, VerticalAlignment = VerticalAlignment.Center });
            var text = Kit.Column(0,
                new TextBlock { Text = Japanese.Plain(p.Pattern), FontSize = 16, FontFamily = Kit.JapaneseFont, TextTrimming = TextTrimming.CharacterEllipsis },
                new TextBlock { Text = p.Meaning, FontSize = 12, Foreground = Kit.Muted, TextTrimming = TextTrimming.CharacterEllipsis });
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            _list.Items.Add(row);
        }
        if (_points.Count > 0) _list.SelectedIndex = 0;
        else _detail.Content = Kit.Caption("No grammar for this level in the course yet.");
    }

    private void ShowPoint(GrammarPoint point)
    {
        var panel = new StackPanel { Spacing = 6, MaxWidth = 760, HorizontalAlignment = HorizontalAlignment.Left };
        panel.Children.Add(Kit.Row(0, Kit.Tag("Grammar", Kit.GrammarColor), Kit.Tag(Kit.Level(point.Level), Kit.Rose)));
        panel.Children.Add(Furigana.Build(Japanese.ParseMarkup(point.Pattern), 36, brush: Kit.B(Kit.GrammarColor)));
        panel.Children.Add(new TextBlock { Text = point.Meaning, FontSize = 20, FontWeight = FontWeights.SemiBold, TextWrapping = TextWrapping.Wrap });

        if (point.Formation.Count > 0)
        {
            panel.Children.Add(Kit.Section("How it's made"));
            foreach (var f in point.Formation)
                panel.Children.Add(new Border
                {
                    Child = Furigana.Build(Japanese.ParseMarkup(f), 16),
                    Background = Kit.Soft(Kit.GrammarColor, 0x18),
                    BorderBrush = Kit.Soft(Kit.GrammarColor, 0x50),
                    BorderThickness = new Thickness(1),
                    CornerRadius = new CornerRadius(6),
                    Padding = new Thickness(12, 6, 12, 8),
                    HorizontalAlignment = HorizontalAlignment.Left,
                });
        }
        if (point.Explanation.Length > 0)
        {
            panel.Children.Add(Kit.Section("What it does"));
            panel.Children.Add(Prose(point.Explanation));
        }
        if (point.Examples.Count > 0)
        {
            panel.Children.Add(Kit.Section("Examples"));
            foreach (var e in point.Examples)
                panel.Children.Add(Kit.Card(Kit.Column(4,
                    Furigana.Build(Japanese.ParseMarkup(e.Japanese), 19),
                    new TextBlock { Text = e.English, Foreground = Kit.Muted, TextWrapping = TextWrapping.Wrap, IsTextSelectionEnabled = true }), 14));
        }
        if (point.Notes.Length > 0)
        {
            panel.Children.Add(Kit.Section("Notes"));
            panel.Children.Add(Prose(point.Notes));
        }
        if (point.Quiz.Count > 0)
        {
            panel.Children.Add(Kit.Section("Try it"));
            foreach (var q in point.Quiz.Take(3)) panel.Children.Add(Question(q));
        }
        _detail.Content = panel;
        _detail.ChangeView(null, 0, null, true);
    }

    /// <summary>Course prose: paragraphs, with any Japanese in it set in the Japanese font.</summary>
    private static StackPanel Prose(string text)
    {
        var panel = new StackPanel { Spacing = 8 };
        foreach (var paragraph in text.Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
            panel.Children.Add(new TextBlock
            {
                Text = Japanese.Plain(paragraph),
                FontSize = 15,
                LineHeight = 24,
                TextWrapping = TextWrapping.Wrap,
                FontFamily = Kit.JapaneseFont,
                IsTextSelectionEnabled = true,
            });
        return panel;
    }

    private static Border Question(GrammarQuiz quiz)
    {
        var feedback = new TextBlock { TextWrapping = TextWrapping.Wrap, Visibility = Visibility.Collapsed, Margin = new Thickness(0, 6, 0, 0) };
        var choices = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        var buttons = new List<Button>();
        for (var i = 0; i < quiz.Choices.Count; i++)
        {
            var at = i;
            var button = new Button { Content = new TextBlock { Text = Japanese.Plain(quiz.Choices[i]), FontFamily = Kit.JapaneseFont, FontSize = 16 }, Padding = new Thickness(14, 6, 14, 6) };
            button.Click += (_, _) =>
            {
                var right = at == quiz.Answer;
                foreach (var b in buttons) b.IsEnabled = false;
                buttons[quiz.Answer].BorderBrush = Kit.B(Kit.SentenceColor);
                buttons[quiz.Answer].Background = Kit.Soft(Kit.SentenceColor);
                if (!right)
                {
                    button.BorderBrush = Kit.B(Kit.KanjiColor);
                    button.Background = Kit.Soft(Kit.KanjiColor);
                }
                feedback.Text = (right ? "Right. " : "Not quite. ") + Japanese.Plain(quiz.Why) + (quiz.English.Length > 0 ? "\n" + quiz.English : "");
                feedback.Foreground = right ? Kit.B(Kit.SentenceColor) : Kit.Ink;
                feedback.Visibility = Visibility.Visible;
            };
            buttons.Add(button);
            choices.Children.Add(button);
        }
        return Kit.Card(Kit.Column(10, Furigana.Build(Japanese.ParseMarkup(quiz.Sentence), 19), choices, feedback), 14);
    }
}
