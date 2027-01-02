using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The day's Sentences, made for the keyboard. Each sentence is asked as the test's first question: the
/// word with today's kanji is underlined and its reading is picked from four (keys 1 to 4), then Enter
/// checks it, the sentence is read out and its meaning shown, and Enter goes on. A sentence whose word
/// cannot be asked is simply read: Enter shows what it means. Built only from kanji already met. Done is
/// kept when the last card is left, the phone's way, so the phone counts the day's sentences as done.
/// </summary>
public sealed partial class SentencesPage : PageBase
{
    private readonly IReadOnlyList<UnitSentence> _items;
    private readonly Dictionary<int, int> _selected = [];
    private readonly Dictionary<int, int> _picked = [];
    private readonly HashSet<int> _revealed = [];
    private int _index;
    private bool _started;
    private DateTimeOffset _startedAt;

    /// <summary>Holds the keyboard focus, so the number keys and Enter never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    public SentencesPage(MainWindow main, IReadOnlyList<UnitSentence> sentences) : base(main)
    {
        _items = sentences;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Enter, Primary);
        OnKey(VirtualKey.Space, Primary);
        OnKey(VirtualKey.Left, Previous);
        OnKey(VirtualKey.P, SayCurrent);
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5, VirtualKey.Number6, VirtualKey.Number7, VirtualKey.Number8 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4, VirtualKey.NumberPad5, VirtualKey.NumberPad6, VirtualKey.NumberPad7, VirtualKey.NumberPad8 };
        for (var i = 0; i < top.Length; i++)
        {
            var choice = i;
            OnKey(top[i], () => Select(choice));
            OnKey(pad[i], () => Select(choice));
        }
    }

    private void OnKey(VirtualKey key, Action action)
    {
        var accel = new KeyboardAccelerator { Key = key };
        accel.Invoked += (_, e) =>
        {
            if (FocusManager.GetFocusedElement(XamlRoot) is TextBox) return;
            e.Handled = true;
            action();
        };
        KeyboardAccelerators.Add(accel);
    }

    public override void Shown(object? arg)
    {
        if (!_started)
        {
            _started = true;
            _startedAt = DateTimeOffset.Now;
            Enter();
        }
        else Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Stop();
    }

    private UnitSentence? Current => _index < _items.Count ? _items[_index] : null;

    private bool Answered(int index) =>
        _items[index].Question != null ? _picked.ContainsKey(index) : _revealed.Contains(index);

    // ---- What the keys do

    /// <summary>Enter and Space: check the reading, show what a sentence means, or go on.</summary>
    private void Primary()
    {
        if (Current is not { } item)
        {
            Finish();
            return;
        }
        if (!Answered(_index))
        {
            if (item.Question != null)
            {
                if (_selected.TryGetValue(_index, out var choice)) Check(choice);
            }
            else Reveal();
            return;
        }
        Next();
    }

    private void Select(int choice)
    {
        if (Current is not { Question: { } question } || Answered(_index) || choice >= question.Choices.Count) return;
        _selected[_index] = choice;
        Render();
    }

    private void Check(int choice)
    {
        _picked[_index] = choice;
        Render();
        AutoSay();
    }

    private void Reveal()
    {
        _revealed.Add(_index);
        Render();
    }

    private void Next()
    {
        _index++;
        Enter();
    }

    private void Previous()
    {
        if (_index == 0) return;
        _index--;
        Enter();
    }

    /// <summary>A card comes up: drawn, and read aloud unless saying it would give the answer away.</summary>
    private void Enter()
    {
        Speaker.Stop();
        Render();
        AutoSay();
    }

    private void AutoSay()
    {
        if (!S.Store.Speak || !Speaker.Available || Current is not { } item) return;
        if (item.Question == null || Answered(_index)) Speaker.Say(Speech.OfParts(item.Sentence.Parts));
    }

    private void SayCurrent()
    {
        if (Current is { } item && Answered(_index)) Speaker.Toggle(Speech.OfParts(item.Sentence.Parts));
    }

    private void Finish()
    {
        new SentenceCourse(S).MarkDone();
        Speaker.Stop();
        Main.Back();
    }

    // ---- Drawing

    private void Render()
    {
        var layout = new Grid();
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(264) });

        var column = new Grid();
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.RowDefinitions.Add(new RowDefinition());
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.Children.Add(TopBar());
        var holder = new Grid { MaxWidth = 820, Padding = new Thickness(40, 8, 40, 24) };
        holder.Children.Add(Current is { } item ? Card(item) : Summary());
        var scroll = new ScrollViewer { Content = holder, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        Grid.SetRow(scroll, 1);
        column.Children.Add(scroll);
        var bar = Bar();
        Grid.SetRow(bar, 2);
        column.Children.Add(bar);
        layout.Children.Add(column);
        var rail = Rail();
        Grid.SetColumn(rail, 1);
        layout.Children.Add(rail);
        _anchor.Content = layout;
        TakeFocus();
    }

    private void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    private static Color Green => Theme.Of(Tint.Sentences);

    private static Color GreenBlock => Theme.Block(Tint.Sentences);

    private Grid TopBar()
    {
        var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(40, 44, 40, 14), MaxWidth = 740 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(Kit.IconButton(Kit.BackIcon, Main.Back, "Back"));
        var tile = Kit.GlyphTile("句", GreenBlock, 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);
        var done = Math.Min(_index, _items.Count);
        var words = Kit.Column(5, Kit.T("Sentences", 17, 700, lines: 1),
            Kit.Bar(_items.Count == 0 ? 1 : (double)done / _items.Count, GreenBlock, height: 6));
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);
        var count = Kit.T(Current == null ? "Done" : $"{_index + 1} / {_items.Count}", 15, 700, Theme.Muted, wrap: false);
        count.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(count, 3);
        grid.Children.Add(count);
        return grid;
    }

    /// <summary>The sentence as it is asked: the word's reading hidden and the word in green; once answered, as it is.</summary>
    private UIElement Card(UnitSentence item)
    {
        var index = _index;
        var question = item.Question;
        var answered = Answered(index);
        var parts = item.Sentence.Parts.ToList();
        var body = new StackPanel { Spacing = 18 };

        body.Children.Add(Kit.Eyebrow(question != null
            ? $"How is the underlined word read? · {index + 1} of {_items.Count}"
            : $"Sentence {index + 1} of {_items.Count}", Green));

        FrameworkElement sentence;
        var size = parts.Sum(p => p.Text.Length) > 18 ? 30 : 36;
        if (question != null && !answered)
        {
            var hidden = parts.Select((p, i) => i >= question.From && i <= question.To && p.Reading != null
                ? new Ruby(p.Text, new string(Furigana.Blank, Math.Max(1, p.Reading.Length)))
                : p).ToList();
            var word = string.Concat(parts.Skip(question.From).Take(question.To - question.From + 1).Select(p => p.Text));
            sentence = Furigana.Build(hidden, size, S.Store.Readings, null, word, Green, 500, true);
        }
        else
        {
            var word = question != null ? string.Concat(parts.Skip(question.From).Take(question.To - question.From + 1).Select(p => p.Text)) : null;
            sentence = Furigana.Build(parts, size, question != null || S.Store.Readings, null, word, question != null ? Green : null, 500);
        }
        body.Children.Add(sentence);

        if (answered)
        {
            body.Children.Add(Kit.Split(Kit.T(item.Sentence.Translation, 18, 600, lines: 0), Kit.Play(Speech.OfParts(item.Sentence.Parts), GreenBlock, 44), 16));
        }
        else if (question == null)
            body.Children.Add(Kit.Note("Press Enter to see what it means.", 14));

        if (question != null)
        {
            var picked = _picked.TryGetValue(index, out var p) ? p : (int?)null;
            var chosen = _selected.TryGetValue(index, out var s) ? s : (int?)null;
            var tiles = new List<UIElement?>();
            for (var i = 0; i < question.Choices.Count; i++)
            {
                var at = i;
                var look = picked == null
                    ? (chosen == i ? 1 : 0)
                    : i == question.AnswerIndex ? 2 : i == picked ? 3 : 4;
                tiles.Add(Kit.Choice(Kit.J(question.Choices[i], 22, 600, wrap: false), look, () => Select(at), Green, question.Choices[i], (i + 1).ToString()));
            }
            body.Children.Add(Kit.Tiles(2, 10, [.. tiles]));
            if (picked is { } pick)
            {
                var right = pick == question.AnswerIndex;
                body.Children.Add(Kit.T(right ? $"Right: it is read {question.Answer}." : $"It is read {question.Answer}, not {question.Choices[pick]}.",
                    16, 700, right ? Theme.Right : Theme.Wrong));
            }
        }
        return Kit.Card(body, 28, 28);
    }

    /// <summary>How many readings were right, and the way out.</summary>
    private UIElement Summary()
    {
        var asked = _items.Count(i => i.Question != null);
        var right = _items.Select((item, i) => (item, i)).Count(x => x.item.Question != null && _picked.TryGetValue(x.i, out var p) && p == x.item.Question.AnswerIndex);
        var minutes = Math.Max(1, (int)Math.Round((DateTimeOffset.Now - _startedAt).TotalMinutes));
        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow("Sentences"));
        words.Children.Add(Kit.T(asked > 0 ? $"{right} of {asked} read right" : "Sentences read", 34, 700, Theme.White, tracking: -1));
        words.Children.Add(Kit.T(asked > 0 ? "The test's first question asks just this: how a word in a sentence is read." : "Every kanji in them is one you have met.",
            14.5, 600, Theme.White80));
        var figures = Kit.Row(34, Kit.HeroFigure(_items.Count.ToString(), _items.Count == 1 ? "sentence" : "sentences", 34),
            Kit.HeroFigure(minutes.ToString(), "min", 34));
        figures.Margin = new Thickness(0, 14, 0, 0);
        words.Children.Add(figures);
        var back = Kit.HeroPill("Done", Finish, "Enter");
        back.Margin = new Thickness(0, 22, 0, 0);
        words.Children.Add(back);
        var hero = Kit.Hero(GreenBlock, "句", words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 40, 0, 0);
        hero.VerticalAlignment = VerticalAlignment.Top;
        return hero;
    }

    /// <summary>The fixed bar under the card: the keys for this step on the left, what to do next on the right.</summary>
    private Border Bar()
    {
        string hint;
        Button action;
        var color = GreenBlock;
        if (Current is not { } item)
        {
            hint = "All read. Enter leaves.";
            action = Kit.Pill("Done", Finish, color, 48, "Enter", Kit.ArrowIcon);
        }
        else if (!Answered(_index))
        {
            if (item.Question != null)
            {
                var has = _selected.ContainsKey(_index);
                hint = has ? "Enter checks your pick" : "Pick a reading with 1 to " + item.Question.Choices.Count;
                action = Kit.Pill("Check", has ? Primary : null, color, 48, "Enter");
                action.Opacity = has ? 1 : 0.45;
            }
            else
            {
                hint = "Read it, then see what it means";
                action = Kit.Pill("Show meaning", Primary, color, 48, "Enter");
            }
        }
        else
        {
            var last = _index == _items.Count - 1;
            hint = Speaker.Available ? "P says it again" : "Enter goes on";
            action = Kit.Pill(last ? "Finish" : "Next", Primary, color, 48, "Enter", Kit.ArrowIcon);
        }
        var text = Kit.Note(hint, 13);
        text.VerticalAlignment = VerticalAlignment.Center;
        var grid = Kit.Split(text, action, 16);
        return new Border
        {
            Child = grid,
            Padding = new Thickness(40, 12, 40, 20),
            BorderBrush = Kit.B(Theme.Line),
            BorderThickness = new Thickness(0, 1, 0, 0),
        };
    }

    /// <summary>The session in figures, and the keys that drive it.</summary>
    private Border Rail()
    {
        var asked = _items.Select((item, i) => (item, i)).Where(x => x.item.Question != null && _picked.ContainsKey(x.i)).ToList();
        var right = asked.Count(x => _picked[x.i] == x.item.Question!.AnswerIndex);
        var panel = new StackPanel();
        panel.Children.Add(Kit.Eyebrow("Session", Theme.Faint));
        var figures = Kit.Tiles(2, 14,
            Kit.Figure(Math.Max(0, _items.Count - _index).ToString(), "Left", Green),
            Kit.Figure($"{right}/{asked.Count}", "Right", Theme.Right));
        figures.Margin = new Thickness(0, 12, 0, 0);
        panel.Children.Add(figures);

        var keys = Kit.Eyebrow("Keys", Theme.Faint);
        keys.Margin = new Thickness(0, 28, 0, 10);
        panel.Children.Add(keys);
        var list = new List<(string Key, string What)>
        {
            ("1 2 3 4", "Pick a reading"),
            ("Enter", "Check, show the meaning, go on"),
            ("Left", "Back one sentence"),
            ("Esc", "Leave"),
        };
        if (Speaker.Available) list.Insert(2, ("P", "Say the sentence"));
        foreach (var (key, what) in list)
        {
            var row = new Grid { ColumnSpacing = 10, Margin = new Thickness(0, 0, 0, 8) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(78) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(Kit.Key(key));
            var line = Kit.Note(what, 12.5);
            line.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(line, 1);
            row.Children.Add(line);
            panel.Children.Add(row);
        }
        return new Border { Child = panel, Padding = new Thickness(24, 56, 24, 24), Background = Kit.B(Theme.Side) };
    }
}
