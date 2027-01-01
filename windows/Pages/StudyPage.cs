using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// A study session, made for the keyboard: a new kanji or word is taught first and asked a few cards
/// later; a review shows the front, Space shows the answer, and 1 to 4 grade it. A card that comes back
/// within the hour (a learning step) is asked again in the same session.
/// </summary>
public sealed partial class StudyPage : PageBase
{
    private sealed class Entry(CardKey key, Card card, bool lesson)
    {
        public CardKey Key { get; } = key;
        public Card Card { get; set; } = card;
        public bool Lesson { get; set; } = lesson;
        public bool IsNew { get; } = lesson;
    }

    private readonly List<Entry> _queue = [];
    private Entry? _current;
    private bool _revealed;
    private bool _active;
    private DateTimeOffset _shownAt;
    private DateTimeOffset _startedAt;
    private int _answered, _again, _learned;
    private FrameworkElement? _footer;

    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    public StudyPage(MainWindow main) : base(main)
    {
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Space, Primary);
        OnKey(VirtualKey.Enter, Primary);
        OnKey(VirtualKey.Escape, () => { if (_active) Finish(); else Main.Open("today"); });
        var grades = new[] { Grade.Again, Grade.Hard, Grade.Good, Grade.Easy };
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4 };
        for (var i = 0; i < 4; i++)
        {
            var grade = grades[i];
            OnKey(top[i], () => Answer(grade));
            OnKey(pad[i], () => Answer(grade));
        }
    }

    private void OnKey(VirtualKey key, Action action)
    {
        var accel = new KeyboardAccelerator { Key = key };
        accel.Invoked += (_, e) =>
        {
            // Typing in a box elsewhere never grades a card.
            if (Microsoft.UI.Xaml.Input.FocusManager.GetFocusedElement(XamlRoot) is TextBox) return;
            e.Handled = true;
            action();
        };
        KeyboardAccelerators.Add(accel);
    }

    public override void Shown(object? arg)
    {
        if (!_active) Begin();
        else Render();
    }

    private void Begin()
    {
        var plan = S.Plan();
        _queue.Clear();
        _queue.AddRange(plan.Due.Select(d => new Entry(d.Key, d.Card, false)));
        // New things come after the reviews: kanji first, so their words are met with them known.
        _queue.AddRange(plan.NewKanji.Select(d => new Entry(d.Key, d.Card, true)));
        _queue.AddRange(plan.NewWords.Select(d => new Entry(d.Key, d.Card, true)));
        _answered = _again = _learned = 0;
        _startedAt = DateTimeOffset.Now;
        _active = _queue.Count > 0;
        Next();
    }

    private void Next()
    {
        _current = _queue.Count > 0 ? _queue[0] : null;
        if (_current != null) _queue.RemoveAt(0);
        _revealed = false;
        _shownAt = DateTimeOffset.Now;
        if (_current == null && _active) _active = false;
        Render();
    }

    /// <summary>Space and Enter: continue after a lesson, show the answer, or answer Good.</summary>
    private void Primary()
    {
        if (_current == null)
        {
            Main.Open("today");
            return;
        }
        if (_current.Lesson) Learned();
        else if (!_revealed)
        {
            _revealed = true;
            Render();
        }
        else Answer(Grade.Good);
    }

    /// <summary>After a lesson: the item is asked a few cards later, once something else came between.</summary>
    private void Learned()
    {
        if (_current == null) return;
        _current.Lesson = false;
        _learned++;
        _queue.Insert(Math.Min(_queue.Count, 3), _current);
        Next();
    }

    private void Answer(Grade grade)
    {
        if (_current == null || _current.Lesson || !_revealed) return;
        var now = DateTimeOffset.Now;
        var next = Fsrs.Schedule(_current.Card, now)[grade];
        S.Store.Save(_current.Key, next, grade, now - _shownAt);
        _answered++;
        if (grade == Grade.Again) _again++;
        if (next.Due is { } due && due - now < TimeSpan.FromHours(1))
        {
            _current.Card = next;
            _queue.Insert(Math.Min(_queue.Count, grade == Grade.Again ? 4 : 8), _current);
        }
        Next();
    }

    private void Finish()
    {
        _active = false;
        _queue.Clear();
        _current = null;
        Render();
    }

    // ---- Drawing

    private void Render()
    {
        var layout = new Grid { ColumnSpacing = 0 };
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(260) });

        _footer = null;
        UIElement main = _current == null ? Done()
            : _current.Lesson ? (_current.Key.Kind == ItemKind.Kanji ? KanjiLesson(_current.Key.Item) : WordLesson(_current.Key.Item))
            : Quiz(_current);
        // The card scrolls; what to do next stays in a bar below it, always in sight.
        var column = new Grid();
        column.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.Children.Add(new ScrollViewer { Content = main, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(36, 24, 36, 24) });
        if (_footer != null)
        {
            var bar = new Border
            {
                Child = _footer,
                Padding = new Thickness(36, 14, 36, 16),
                BorderBrush = Kit.CardStroke,
                BorderThickness = new Thickness(0, 1, 0, 0),
            };
            Grid.SetRow(bar, 1);
            column.Children.Add(bar);
        }
        layout.Children.Add(column);
        var rail = Rail();
        Grid.SetColumn(rail, 1);
        layout.Children.Add(rail);
        _anchor.Content = layout;
        TakeFocus();
    }

    /// <summary>The session holds the keyboard focus, so Space and the numbers never press a button by chance.</summary>
    private void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    private Border Rail()
    {
        var left = _queue.Count + (_current != null ? 1 : 0);
        var newLeft = _queue.Count(e => e.Lesson) + (_current is { Lesson: true } ? 1 : 0);
        var panel = new StackPanel { Spacing = 6 };
        panel.Children.Add(Kit.Subtitle("Session"));
        var total = left + _answered;
        panel.Children.Add(new ProgressBar { Minimum = 0, Maximum = Math.Max(1, _answered + left), Value = _answered, Margin = new Thickness(0, 8, 0, 8) });
        panel.Children.Add(Stat("Cards left", left.ToString(), Kit.Rose));
        panel.Children.Add(Stat("New to learn", newLeft.ToString(), Kit.WordsColor));
        panel.Children.Add(Stat("Answered", _answered.ToString(), Kit.SentenceColor));
        panel.Children.Add(Stat("Again", _again.ToString(), Kit.GrammarColor));
        if (_answered > 0 || _learned > 0)
            panel.Children.Add(Kit.Caption($"{(int)Math.Round((DateTimeOffset.Now - _startedAt).TotalMinutes)} min so far"));

        panel.Children.Add(Kit.Section("Keys"));
        foreach (var (key, what) in new[] { ("Space", "Show the answer"), ("1  2  3  4", "Again, Hard, Good, Easy"), ("Enter", "Good, or carry on"), ("Esc", "End the session") })
        {
            var row = new Grid();
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(84) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(new Border
            {
                Child = new TextBlock { Text = key, FontSize = 12, FontFamily = new FontFamily("Cascadia Mono, Consolas") },
                BorderBrush = Kit.CardStroke, BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(4),
                Padding = new Thickness(6, 1, 6, 2), HorizontalAlignment = HorizontalAlignment.Left,
            });
            var text = new TextBlock { Text = what, FontSize = 12, Foreground = Kit.Muted, VerticalAlignment = VerticalAlignment.Center, TextWrapping = TextWrapping.Wrap };
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }
        if (_active)
        {
            var end = Kit.Plain("End session", (_, _) => Finish());
            end.Margin = new Thickness(0, 16, 0, 0);
            panel.Children.Add(end);
        }
        return new Border
        {
            Child = panel,
            Padding = new Thickness(20, 24, 20, 20),
            Background = Kit.Layer,
            BorderBrush = Kit.CardStroke,
            BorderThickness = new Thickness(1, 0, 0, 0),
        };
    }

    private static Grid Stat(string label, string value, Color color)
    {
        var row = new Grid();
        row.ColumnDefinitions.Add(new ColumnDefinition());
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        row.Children.Add(Kit.Row(8,
            new Microsoft.UI.Xaml.Shapes.Ellipse { Width = 8, Height = 8, Fill = Kit.B(color), VerticalAlignment = VerticalAlignment.Center },
            new TextBlock { Text = label, Foreground = Kit.Muted }));
        var number = new TextBlock { Text = value, FontWeight = FontWeights.SemiBold };
        Grid.SetColumn(number, 1);
        row.Children.Add(number);
        return row;
    }

    private UIElement Done()
    {
        var plan = S.Plan();
        var panel = new StackPanel { Spacing = 10, MaxWidth = 560, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 60, 0, 0) };
        panel.Children.Add(new TextBlock { Text = _answered > 0 ? "お疲れ様" : "準備", FontFamily = Kit.JapaneseFont, FontSize = 48, Foreground = Kit.B(Kit.Rose) });
        if (_answered > 0 || _learned > 0)
        {
            panel.Children.Add(Kit.Title("Session done"));
            var right = _answered == 0 ? 100 : (int)Math.Round(100.0 * (_answered - _again) / _answered);
            panel.Children.Add(Kit.T($"{_answered} answers, {_learned} new learned, {right}% remembered the first time, in {Math.Max(1, (int)Math.Round((DateTimeOffset.Now - _startedAt).TotalMinutes))} min.", 15, brush: Kit.Muted));
        }
        else panel.Children.Add(Kit.Title(plan.Total > 0 ? "Ready when you are" : "Nothing to study right now"));
        var buttons = Kit.Row(8);
        if (plan.Total > 0)
            buttons.Children.Add(Kit.Accent(_answered > 0 ? $"Keep going ({plan.Total})" : $"Start ({plan.Total})", (_, _) => Begin()));
        buttons.Children.Add(Kit.Plain("Back to Today", (_, _) => Main.Open("today")));
        buttons.Margin = new Thickness(0, 12, 0, 0);
        panel.Children.Add(buttons);
        return panel;
    }

    // ---- Lessons

    private UIElement KanjiLesson(string character)
    {
        var info = S.Dictionary.Kanji(character);
        var page = new StackPanel { Spacing = 14, MaxWidth = 860 };
        page.Children.Add(Kit.Row(0, Kit.Tag("New kanji", Kit.KanjiColor), info?.Level is { } level ? Kit.Tag(Kit.Level(level), Kit.Rose) : new Border()));
        var body = new Grid { ColumnSpacing = 28 };
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        body.ColumnDefinitions.Add(new ColumnDefinition());
        var strokes = info?.Strokes ?? [];
        UIElement drawing = strokes.Count > 0
            ? new StrokeView(strokes, Kit.KanjiColor, 240)
            : new TextBlock { Text = character, FontSize = 180, FontFamily = Kit.JapaneseFont };
        body.Children.Add(Kit.Column(8, Kit.Card(drawing, 12), Kit.Caption(strokes.Count > 0 ? $"{strokes.Count} strokes · click to draw again" : "")));
        var facts = KanjiFacts(info, character, examples: 5);
        Grid.SetColumn(facts, 1);
        body.Children.Add(facts);
        page.Children.Add(body);
        _footer = Carry("Got it");
        return page;
    }

    private StackPanel KanjiFacts(KanjiInfo? info, string character, int examples)
    {
        var facts = new StackPanel { Spacing = 6 };
        facts.Children.Add(new TextBlock { Text = info is { Meanings.Count: > 0 } ? string.Join(", ", info.Meanings.Take(4)) : character, FontSize = 28, FontWeight = FontWeights.SemiBold, TextWrapping = TextWrapping.Wrap });
        if (info == null) return facts;
        if (info.On.Count > 0) facts.Children.Add(Reading("On", info.On));
        if (info.Kun.Count > 0) facts.Children.Add(Reading("Kun", info.Kun));
        if (info.Examples.Count > 0)
        {
            facts.Children.Add(Kit.Section("Words with it"));
            foreach (var w in info.Examples.Take(examples)) facts.Children.Add(WordRow(w));
        }
        return facts;
    }

    private static Grid Reading(string label, IEnumerable<string> readings)
    {
        var row = new Grid { Margin = new Thickness(0, 4, 0, 0) };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(48) });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        row.Children.Add(new TextBlock { Text = label, Foreground = Kit.Faint, VerticalAlignment = VerticalAlignment.Center });
        var text = new TextBlock { Text = string.Join("、", readings), FontFamily = Kit.JapaneseFont, FontSize = 18, TextWrapping = TextWrapping.Wrap };
        Grid.SetColumn(text, 1);
        row.Children.Add(text);
        return row;
    }

    private static Grid WordRow(WordBrief w)
    {
        var row = new Grid { ColumnSpacing = 14 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(150) });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        row.Children.Add(Kit.Column(0,
            new TextBlock { Text = w.Kana, FontSize = 11, FontFamily = Kit.JapaneseFont, Foreground = Kit.Muted },
            new TextBlock { Text = w.Kanji ?? w.Kana, FontSize = 20, FontFamily = Kit.JapaneseFont }));
        var meaning = new TextBlock { Text = w.Meaning, Foreground = Kit.Muted, VerticalAlignment = VerticalAlignment.Bottom, TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 0, 0, 3) };
        Grid.SetColumn(meaning, 1);
        row.Children.Add(meaning);
        return row;
    }

    private UIElement WordLesson(string item)
    {
        var page = new StackPanel { Spacing = 12, MaxWidth = 860 };
        page.Children.Add(Kit.Row(0, Kit.Tag("New word", Kit.WordsColor)));
        if (!long.TryParse(item, out var id) || S.Dictionary.Brief(id) is not { } brief)
        {
            page.Children.Add(Kit.T("This word isn't in the dictionary any more.", 15));
            _footer = Carry("Skip");
            return page;
        }
        page.Children.Add(Furigana.Build([new Ruby(brief.Kanji ?? brief.Kana, brief.Kanji != null ? brief.Kana : null)], 56));
        page.Children.Add(Senses(id, 4));

        var kanji = (brief.Kanji ?? "").Where(Japanese.IsKanji).Distinct().ToList();
        if (kanji.Count > 0)
        {
            page.Children.Add(Kit.Section("Its kanji"));
            var chips = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var c in kanji)
            {
                var info = S.Dictionary.Kanji(c.ToString());
                chips.Children.Add(Kit.Card(Kit.Row(10,
                    new TextBlock { Text = c.ToString(), FontSize = 28, FontFamily = Kit.JapaneseFont, Foreground = Kit.B(Kit.KanjiColor) },
                    new TextBlock { Text = info?.Meanings.FirstOrDefault() ?? "", VerticalAlignment = VerticalAlignment.Center, Foreground = Kit.Muted }), 10));
            }
            page.Children.Add(chips);
        }
        page.Children.Add(Example(brief.Kanji ?? brief.Kana));
        _footer = Carry("Got it");
        return page;
    }

    private UIElement Senses(long id, int most)
    {
        var panel = new StackPanel { Spacing = 6 };
        var word = S.Dictionary.Word(id);
        if (word == null) return panel;
        var n = 0;
        foreach (var sense in word.Senses.Take(most))
        {
            n++;
            var row = new Grid { ColumnSpacing = 10 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(20) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(new TextBlock { Text = n.ToString(), Foreground = Kit.Faint, FontSize = 16 });
            var text = Kit.Column(0, new TextBlock { Text = string.Join("; ", sense.Glosses), FontSize = 17, TextWrapping = TextWrapping.Wrap });
            if (sense.PartsOfSpeech.Count > 0) text.Children.Add(Kit.Caption(string.Join(", ", sense.PartsOfSpeech)));
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }
        return panel;
    }

    /// <summary>A sentence that uses the word, with readings over it, when the dictionary has one.</summary>
    private UIElement Example(string text)
    {
        var sentence = S.Dictionary.SentencesWith(text, 1).FirstOrDefault();
        if (sentence == null) return new Border();
        return Kit.Column(0, Kit.Section("In a sentence"),
            Kit.Card(Kit.Column(6, Furigana.Build(sentence.Parts, 20), Kit.T(sentence.Translation, 14, brush: Kit.Muted))));
    }

    private Button Carry(string text)
    {
        var button = Kit.Accent(text + "   (Space)", (_, _) => Learned());
        button.Padding = new Thickness(24, 8, 24, 8);
        return button;
    }

    // ---- Reviews

    private const double QuizWidth = 660;

    private UIElement Quiz(Entry entry)
    {
        var page = new Grid { RowSpacing = 18, MaxWidth = QuizWidth };
        page.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        page.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        page.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

        var kanji = entry.Key.Kind == ItemKind.Kanji;
        var color = kanji ? Kit.KanjiColor : Kit.WordsColor;
        WordBrief? brief = !kanji && long.TryParse(entry.Key.Item, out var id) ? S.Dictionary.Brief(id) : null;
        var front = kanji ? entry.Key.Item : brief?.Kanji ?? brief?.Kana ?? "?";

        var card = new StackPanel { Spacing = 4, HorizontalAlignment = HorizontalAlignment.Center };
        card.Children.Add(new TextBlock
        {
            Text = front,
            FontSize = (kanji ? 150 : front.Length > 4 ? 56 : 80) * (_revealed ? 0.6 : 1),
            FontFamily = Kit.JapaneseFont,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
        });
        card.Children.Add(new TextBlock
        {
            Text = kanji ? "What does it mean, and how is it read?" : "How is it read, and what does it mean?",
            Foreground = Kit.Muted, HorizontalAlignment = HorizontalAlignment.Center,
        });
        var tags = Kit.Row(0, Kit.Tag(kanji ? "Kanji" : "Word", color), Kit.Tag(entry.IsNew ? "New" : entry.Card.State == CardState.Review ? "Review" : "Learning", Kit.Rose));
        tags.HorizontalAlignment = HorizontalAlignment.Center;
        var frontCard = Kit.Card(Kit.Column(12, tags, card), 32);
        page.Children.Add(frontCard);

        if (_revealed)
        {
            UIElement answer;
            if (kanji) answer = KanjiFacts(S.Dictionary.Kanji(entry.Key.Item), entry.Key.Item, examples: 3);
            else if (brief != null)
                answer = Kit.Column(10,
                    new TextBlock { Text = brief.Kana, FontSize = 30, FontFamily = Kit.JapaneseFont, Foreground = Kit.B(Kit.WordsColor) },
                    Senses(brief.Id, 3), Example(brief.Kanji ?? brief.Kana));
            else answer = Kit.T("This word isn't in the dictionary any more.", 15);
            var back = Kit.Card(answer, 24);
            Grid.SetRow(back, 1);
            page.Children.Add(back);
            var grades = GradeButtons(entry.Card);
            grades.MaxWidth = QuizWidth;
            _footer = grades;
        }
        else
        {
            var show = Kit.Accent("Show answer   (Space)", (_, _) => { _revealed = true; Render(); });
            show.HorizontalAlignment = HorizontalAlignment.Center;
            show.Padding = new Thickness(32, 10, 32, 10);
            _footer = show;
        }
        return page;
    }

    private Grid GradeButtons(Card card)
    {
        var now = DateTimeOffset.Now;
        var options = Fsrs.Schedule(card, now);
        var grid = new Grid { ColumnSpacing = 8 };
        var grades = new (Grade Grade, string Label, Color Color)[]
        {
            (Grade.Again, "Again", Kit.KanjiColor),
            (Grade.Hard, "Hard", Kit.GrammarColor),
            (Grade.Good, "Good", Kit.SentenceColor),
            (Grade.Easy, "Easy", Kit.WordsColor),
        };
        for (var i = 0; i < grades.Length; i++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            var (grade, label, color) = grades[i];
            var interval = options[grade].Due is { } due ? Fsrs.Label(due - now) : "";
            var button = new Button
            {
                HorizontalAlignment = HorizontalAlignment.Stretch,
                Padding = new Thickness(8, 10, 8, 10),
                BorderBrush = Kit.Soft(color, 0x90),
                Content = Kit.Column(2,
                    new TextBlock { Text = $"{i + 1}  {label}", FontWeight = FontWeights.SemiBold, Foreground = Kit.B(color), HorizontalAlignment = HorizontalAlignment.Center },
                    new TextBlock { Text = interval, FontSize = 12, Foreground = Kit.Muted, HorizontalAlignment = HorizontalAlignment.Center }),
            };
            button.Click += (_, _) => Answer(grade);
            Grid.SetColumn(button, i);
            grid.Children.Add(button);
        }
        return grid;
    }
}
