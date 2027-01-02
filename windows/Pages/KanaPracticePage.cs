using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Kana practice, made for the keyboard. A new kana is taught first (its shape, its sound, how it is
/// written) and asked a few cards later; a review asks at once. Each question is one of two: a kana is
/// shown and its reading is picked, or a reading is shown (and sounded) and its kana is picked. Keys 1 to 8
/// pick; Space goes on. Right is saved as Good and wrong as Again, as a flashcard of the phone's kana deck,
/// so a kana that comes back within the hour is asked again in the same session. Every answer is saved as
/// it is given, so leaving early loses nothing.
/// </summary>
public sealed class KanaPracticePage : PageBase
{
    private const int Answers = 8;

    private sealed class Entry(KanaInfo info, Card card, bool lesson)
    {
        public KanaInfo Info { get; } = info;
        public Card Card { get; set; } = card;
        public bool Lesson { get; set; } = lesson;
        public bool IsNew { get; } = lesson;
    }

    /// <summary>A question: what is shown, what to pick among, which is right and what was picked.</summary>
    private sealed class Question
    {
        /// <summary>True: the kana is shown and its reading is picked. False: the reading is shown and the kana is picked.</summary>
        public bool PickReading;
        public List<string> Choices = [];
        public int Answer;
        public int? Picked;
    }

    private readonly IReadOnlyList<KanaItem> _items;
    private readonly string _title;
    private readonly string _glyph;
    private readonly List<Entry> _queue = [];
    private Entry? _current;
    private Question? _question;
    private bool _started, _active;
    private DateTimeOffset _shownAt, _startedAt;
    private TimeSpan _took;
    private int _answered, _again, _learned, _leftBehind;
    private FrameworkElement? _footer;
    private KanaStore? _kana;

    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    /// <summary>[items] in the order to study them: reviews as they are, new ones taught before they are asked.</summary>
    public KanaPracticePage(MainWindow main, IReadOnlyList<KanaItem> items, string title, string glyph) : base(main)
    {
        _items = items;
        _title = title;
        _glyph = glyph;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Space, Primary);
        OnKey(VirtualKey.Enter, Primary);
        OnKey(VirtualKey.P, SayCurrent);
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5, VirtualKey.Number6, VirtualKey.Number7, VirtualKey.Number8 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4, VirtualKey.NumberPad5, VirtualKey.NumberPad6, VirtualKey.NumberPad7, VirtualKey.NumberPad8 };
        for (var i = 0; i < top.Length; i++)
        {
            var index = i;
            OnKey(top[i], () => Choose(index));
            OnKey(pad[i], () => Choose(index));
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
            _kana = new KanaStore(S.Store);
            Begin();
        }
        else Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        KanaVoice.Stop();
        Speaker.Stop();
    }

    /// <summary>Esc ends the session and shows what was done; once more goes back.</summary>
    public override bool Escape()
    {
        if (!_active) return false;
        Finish();
        return true;
    }

    private void Begin()
    {
        _queue.Clear();
        _queue.AddRange(_items.Select(i => new Entry(i.Info, i.Card, i.IsNew)));
        _answered = _again = _learned = 0;
        _startedAt = DateTimeOffset.Now;
        _active = _queue.Count > 0;
        Next();
    }

    private void Next()
    {
        _current = _queue.Count > 0 ? _queue[0] : null;
        if (_current != null) _queue.RemoveAt(0);
        _shownAt = DateTimeOffset.Now;
        _question = _current is { Lesson: false } entry ? Ask(entry) : null;
        if (_current == null && _active)
        {
            _active = false;
            _took = DateTimeOffset.Now - _startedAt;
        }
        Render();
        // A reading shown asks for its sound to be heard.
        if (_question is { PickReading: false } && _current != null && S.Store.Speak) Sound(_current.Info);
        else if (_current is { Lesson: true } && S.Store.Speak) Sound(_current.Info);
    }

    private static void Sound(KanaInfo info) => KanaVoice.Play(info.Kana);

    private void SayCurrent()
    {
        if (_current != null) Sound(_current.Info);
    }

    /// <summary>Space and Enter: carry on after a lesson or an answer, or leave when done.</summary>
    private void Primary()
    {
        if (_current == null)
        {
            Main.Back();
            return;
        }
        if (_current.Lesson) Learned();
        else if (_question?.Picked != null) Next();
    }

    /// <summary>After a lesson: the kana is asked a few cards later, once something else came between.</summary>
    private void Learned()
    {
        if (_current == null) return;
        _current.Lesson = false;
        _learned++;
        _queue.Insert(Math.Min(_queue.Count, 3), _current);
        Next();
    }

    private void Finish()
    {
        _active = false;
        _took = DateTimeOffset.Now - _startedAt;
        _leftBehind = _queue.Count + (_current != null ? 1 : 0);
        _queue.Clear();
        _current = null;
        _question = null;
        KanaVoice.Stop();
        Render();
    }

    // ---- Questions

    private static List<T> Shuffled<T>(IEnumerable<T> items)
    {
        var list = items.ToList();
        for (var i = list.Count - 1; i > 0; i--)
        {
            var j = Random.Shared.Next(i + 1);
            (list[i], list[j]) = (list[j], list[i]);
        }
        return list;
    }

    /// <summary>
    /// A question on [entry]: the first time a kana is asked its reading is picked; after that either way.
    /// The other answers are kana of the same script that sound different, some that look or sound near it.
    /// A small kana is asked among the small ones.
    /// </summary>
    private Question Ask(Entry entry)
    {
        var info = entry.Info;
        var small = info.Group == KanaGroup.Small;
        var pickReading = small || entry.Card.LastReview == null || Random.Shared.Next(2) == 0;
        var pool = KanaData.Of(info.Script)
            .Where(k => k.Kana != info.Kana && (k.Group == KanaGroup.Small) == small)
            .Where(k => k.Romaji != info.Romaji && !info.Alt.Contains(k.Romaji) && !k.Alt.Contains(info.Romaji))
            .ToList();
        // Near ones first: the same consonant or the same vowel.
        var near = Shuffled(pool.Where(k => k.Romaji[0] == info.Romaji[0] || k.Romaji[^1] == info.Romaji[^1])).Take(4).ToList();
        var rest = Shuffled(pool.Except(near)).Take(Answers - 1 - near.Count);
        var others = near.Concat(rest).ToList();

        var choices = Shuffled(new[] { info }.Concat(others));
        return new Question
        {
            PickReading = pickReading,
            Choices = choices.Select(k => pickReading ? k.Label : k.Kana).ToList(),
            Answer = choices.FindIndex(k => k.Kana == info.Kana),
        };
    }

    private void Choose(int index)
    {
        if (_current == null || _current.Lesson || _question == null || _question.Picked != null) return;
        if (index >= _question.Choices.Count) return;
        var question = _question;
        question.Picked = index;
        var right = index == question.Answer;

        var now = DateTimeOffset.Now;
        var grade = right ? Grade.Good : Grade.Again;
        var next = Fsrs.Schedule(_current.Card, now)[grade];
        try
        {
            _kana!.Save(_current.Info, next, grade, now - _shownAt);
        }
        catch (Exception e)
        {
            Log.Write("kana save: " + e.Message);
        }
        _answered++;
        if (!right) _again++;
        if (next.Due is { } due && due - now < TimeSpan.FromHours(1))
        {
            _current.Card = next;
            _queue.Insert(Math.Min(_queue.Count, right ? 8 : 4), _current);
        }
        Render();
        if (S.Store.Speak) Sound(_current.Info);
    }

    // ---- Drawing

    private void Render()
    {
        var layout = new Grid();
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(264) });

        _footer = null;
        UIElement main = _current == null ? Done() : _current.Lesson ? Lesson(_current) : Quiz(_current, _question!);

        var column = new Grid();
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.RowDefinitions.Add(new RowDefinition());
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.Children.Add(TopBar());
        var holder = new Grid { MaxWidth = 820, Padding = new Thickness(40, 8, 40, 24) };
        holder.Children.Add(main);
        var scroll = new ScrollViewer { Content = holder, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        Grid.SetRow(scroll, 1);
        column.Children.Add(scroll);
        if (_footer != null)
        {
            _footer.MaxWidth = 740;
            var bar = new Border { Child = _footer, Padding = new Thickness(40, 12, 40, 20) };
            Grid.SetRow(bar, 2);
            column.Children.Add(bar);
        }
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

    private Grid TopBar()
    {
        var left = _queue.Count + (_current != null ? 1 : 0);
        var total = left + _answered;
        var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(40, 44, 40, 14), MaxWidth = 740 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(Kit.IconButton(Kit.BackIcon, () => { if (!Escape()) Main.Back(); }, _active ? "End the session" : "Back"));
        var tile = Kit.GlyphTile(_glyph, Theme.Block(Tint.Skill), 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);
        var words = Kit.Column(5, Kit.T(_title, 17, 700, lines: 1), Kit.Bar(total == 0 ? 1 : (double)_answered / total, Theme.Of(Tint.Skill), height: 6));
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);
        var count = Kit.T(_active ? $"{_answered} / {total}" : "Done", 15, 700, Theme.Muted, wrap: false);
        count.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(count, 3);
        grid.Children.Add(count);
        return grid;
    }

    private Border Rail()
    {
        var left = _queue.Count + (_current != null ? 1 : 0);
        var newLeft = _queue.Count(e => e.Lesson) + (_current is { Lesson: true } ? 1 : 0);
        var panel = new StackPanel();
        panel.Children.Add(Kit.Eyebrow("Session", Theme.Faint));
        var figures = Kit.Tiles(2, 14,
            Kit.Figure(left.ToString(), "Cards left", Theme.Primary),
            Kit.Figure(newLeft.ToString(), "New to learn", Theme.Of(Tint.Skill)),
            Kit.Figure(_answered.ToString(), "Answered", Theme.Of(Tint.Sentences)),
            Kit.Figure(_again.ToString(), "Missed", Theme.Of(Tint.Grammar)));
        figures.Margin = new Thickness(0, 12, 0, 0);
        panel.Children.Add(figures);

        var keys = Kit.Eyebrow("Keys", Theme.Faint);
        keys.Margin = new Thickness(0, 28, 0, 10);
        panel.Children.Add(keys);
        var list = new List<(string Key, string What)>
        {
            ("1 to 8", "Pick an answer"),
            ("Space", "Go on"),
            ("Enter", "Go on"),
            ("P", "Hear the kana"),
            ("Esc", "End the session"),
        };
        foreach (var (key, what) in list)
        {
            var row = new Grid { ColumnSpacing = 10, Margin = new Thickness(0, 0, 0, 8) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(78) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(Kit.Key(key));
            var text = Kit.Note(what, 12.5);
            text.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }
        if (_active)
        {
            var end = Kit.Pill("End session", Finish, height: 40);
            end.Margin = new Thickness(0, 14, 0, 0);
            panel.Children.Add(end);
        }
        return new Border { Child = panel, Padding = new Thickness(24, 56, 24, 24), Background = Kit.B(Theme.Side) };
    }

    private UIElement Done()
    {
        var studied = _answered > 0 || _learned > 0;
        var right = _answered == 0 ? 100 : (int)Math.Round(100.0 * (_answered - _again) / _answered);
        var minutes = Math.Max(1, (int)Math.Round(_took.TotalMinutes));
        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow(_title));
        var ended = !studied && _leftBehind > 0;
        words.Children.Add(Kit.T(studied ? "Session done" : ended ? "Session ended" : "Nothing to study here now", 34, 700, Theme.White, tracking: -1));
        if (studied)
        {
            var figures = Kit.Row(34,
                Kit.HeroFigure(_answered.ToString(), _answered == 1 ? "answer" : "answers", 34),
                Kit.HeroFigure(_learned.ToString(), "new learned", 34),
                Kit.HeroFigure(right + "%", "right first time", 34),
                Kit.HeroFigure(minutes.ToString(), "min", 34));
            figures.Margin = new Thickness(0, 16, 0, 0);
            words.Children.Add(figures);
        }
        else words.Children.Add(Kit.T(ended
            ? (_leftBehind == 1 ? "1 kana is still waiting. It stays" : $"{_leftBehind} kana are still waiting. They stay") + " in today's plan."
            : "Everything here is done for now. Come back when kana are due.", 14.5, 600, Theme.White80));
        var back = Kit.HeroPill("Back", Main.Back, "Enter");
        back.Margin = new Thickness(0, 22, 0, 0);
        words.Children.Add(back);
        var hero = Kit.Hero(studied ? Theme.Block(Tint.Sentences) : Theme.Block(Tint.Skill), studied ? "済" : _glyph, words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 40, 0, 0);
        hero.VerticalAlignment = VerticalAlignment.Top;
        return hero;
    }

    // ---- A new kana

    private UIElement Lesson(Entry entry)
    {
        var info = entry.Info;
        var color = Theme.Block(Tint.Skill);
        var page = new StackPanel { Spacing = 16 };
        page.Children.Add(Kit.Row(8, Kit.Chip("New " + (info.Script == KanaScript.Hiragana ? "hiragana" : "katakana"), color, solid: true),
            info.Group == KanaGroup.Small ? Kit.Chip("Small") : info.Group == KanaGroup.Dakuten ? Kit.Chip("Marked") : null));

        var strokes = KanjiPictures.Strokes(info.Kana);
        FrameworkElement drawing;
        if (strokes.Count > 0) drawing = new StrokeView(strokes, Theme.Of(Tint.Skill), 232);
        else
        {
            var big = Kit.J(info.Kana, 150, 500, wrap: false);
            big.HorizontalAlignment = HorizontalAlignment.Center;
            drawing = big;
        }
        var left = Kit.Column(8, Kit.Card(drawing, 14, 28),
            Kit.Note(strokes.Count > 0 ? $"{Kit.Count(strokes.Count, "stroke")} · click to draw again" : "", 12.5));

        var reading = Kit.T(info.Label, 64, 700, Theme.Of(Tint.Skill), wrap: false, tracking: -1.5);
        var facts = Kit.Column(10, Kit.Split(reading, SoundButton(info, color)));
        if (info.Alt.Count > 0) facts.Children.Add(Kit.Note("Also read: " + string.Join(", ", info.Alt), 14));
        if (info.Note is { } note) facts.Children.Add(Kit.SoftNote(note, Theme.Of(Tint.Skill)));
        if (!KanaVoice.CanSpeak) facts.Children.Add(NoSound());
        var body = new Grid { ColumnSpacing = 30 };
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        body.ColumnDefinitions.Add(new ColumnDefinition());
        body.Children.Add(left);
        Grid.SetColumn(facts, 1);
        body.Children.Add(facts);
        page.Children.Add(body);

        var got = Kit.Main("Got it", Learned, "Space", 52);
        got.HorizontalAlignment = HorizontalAlignment.Center;
        _footer = got;
        return page;
    }

    private static FrameworkElement SoundButton(KanaInfo info, Color color)
    {
        var button = Kit.IconButton(Kit.PlayIcon, () => Sound(info), "Hear " + info.Label, color, Theme.White, 48);
        button.VerticalAlignment = VerticalAlignment.Center;
        return button;
    }

    private static UIElement NoSound() => Kit.SoftNote(
        "This PC has no kana voice yet. Settings, then Data, then Check for new study data gets it. A Japanese voice in Windows works too.",
        Theme.Of(Tint.Dialogue));

    // ---- A question

    private UIElement Quiz(Entry entry, Question question)
    {
        var info = entry.Info;
        var color = Theme.Of(Tint.Skill);
        var answered = question.Picked != null;
        var page = new StackPanel { Spacing = 14 };
        var state = entry.IsNew ? "New" : entry.Card.State == CardState.Review ? "Review" : "Learning";
        var tags = Kit.Row(8, Kit.Chip(info.Script == KanaScript.Hiragana ? "Hiragana" : "Katakana", Theme.Block(Tint.Skill), solid: true), Kit.Chip(state));
        tags.HorizontalAlignment = HorizontalAlignment.Center;

        FrameworkElement front;
        if (question.PickReading)
        {
            var big = Kit.J(info.Kana, 120, 500, wrap: false);
            big.HorizontalAlignment = HorizontalAlignment.Center;
            front = big;
        }
        else
        {
            var reading = Kit.T(info.Label, 72, 700, color, wrap: false, tracking: -1.5);
            reading.HorizontalAlignment = HorizontalAlignment.Center;
            front = Kit.Column(6, reading, SoundRow(info));
        }
        var ask = Kit.Note(question.PickReading ? "How is it read?" : "Which kana is it?", 14);
        ask.HorizontalAlignment = HorizontalAlignment.Center;
        var face = Kit.Column(10, tags, front, ask);
        face.HorizontalAlignment = HorizontalAlignment.Stretch;
        page.Children.Add(Kit.Card(face, 30, 28));

        var choices = new List<UIElement?>();
        for (var i = 0; i < question.Choices.Count; i++)
        {
            var at = i;
            var look = !answered ? 0 : i == question.Answer ? 2 : i == question.Picked ? 3 : 4;
            var text = question.PickReading ? Kit.T(question.Choices[i], 22, 700, wrap: false) : Kit.J(question.Choices[i], 28, 500, wrap: false);
            choices.Add(Kit.Choice(text, look, () => Choose(at), color, question.Choices[i], (i + 1).ToString()));
        }
        page.Children.Add(Kit.Tiles(4, 10, [.. choices]));

        if (answered)
        {
            var right = question.Picked == question.Answer;
            var line = right ? $"{info.Kana} is read {info.Label}." : $"{info.Kana} is read {info.Label}, not {question.Choices[question.Picked!.Value]}.";
            if (!question.PickReading && !right) line = $"{info.Label} is written {info.Kana}.";
            var said = Kit.Column(2, Kit.T(right ? "Right" : "Not quite", 16, 700, right ? Theme.Right : Theme.Wrong), Kit.T(line, 14, 500),
                info.Note != null ? Kit.Note(info.Note, 13) : null);
            page.Children.Add(Kit.TintCard(Kit.Split(said, SoundButton(info, Theme.Block(Tint.Skill))), right ? Theme.Right : Theme.Wrong, 16, 18));
            var next = Kit.Main("Next", Next, "Space", 52);
            next.HorizontalAlignment = HorizontalAlignment.Center;
            _footer = next;
        }
        else
        {
            var hint = Kit.Note("Press 1 to " + question.Choices.Count + ", or click an answer", 13);
            hint.HorizontalAlignment = HorizontalAlignment.Center;
            _footer = hint;
        }
        return page;
    }

    private static FrameworkElement SoundRow(KanaInfo info)
    {
        var row = Kit.Row(8, Kit.IconButton(Kit.PlayIcon, () => Sound(info), "Hear it", Theme.Block(Tint.Skill), Theme.White, 40));
        row.HorizontalAlignment = HorizontalAlignment.Center;
        return row;
    }
}
