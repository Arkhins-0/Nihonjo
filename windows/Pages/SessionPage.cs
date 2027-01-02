using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// A study session, made for the keyboard: a new kanji or word is taught first and asked a few cards
/// later; a review shows the front, Space shows the answer, and 1 to 4 grade it. A card that comes back
/// within the hour (a learning step) is asked again in the same session. Every answer is saved as it is
/// given, so leaving early loses nothing.
/// </summary>
public sealed partial class SessionPage : PageBase
{
    private sealed class Entry(CardKey key, Card card, bool lesson)
    {
        public CardKey Key { get; } = key;
        public Card Card { get; set; } = card;
        public bool Lesson { get; set; } = lesson;
        public bool IsNew { get; init; } = lesson;

        /// <summary>A word first taught in kana, shown once more now that its kanji are learned. It is not asked again here.</summary>
        public bool WithKanji { get; init; }

        /// <summary>Answered once in this session already: it comes back as the plain card.</summary>
        public bool Asked { get; set; }
    }

    private readonly IReadOnlyList<StudyItem> _items;
    private readonly string _title;
    private readonly string _glyph;
    private readonly List<Entry> _queue = [];
    private Entry? _current;
    private bool _revealed;
    private bool _started;
    private bool _active;
    private DateTimeOffset _shownAt;
    private DateTimeOffset _startedAt;
    private TimeSpan _took;
    private int _answered, _again, _learned;
    private FrameworkElement? _footer;

    /// <summary>Holds the keyboard focus, so Space and the numbers never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    /// <summary>
    /// [items] in the order to study them: reviews as they are, new ones taught before they are asked.
    /// A kanji is a flashcard; a word written with kanji is the word quiz (its reading is picked first).
    /// </summary>
    public SessionPage(MainWindow main, IReadOnlyList<StudyItem> items, string title, string glyph) : base(main)
    {
        _items = items;
        _title = title;
        _glyph = glyph;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Space, Primary);
        OnKey(VirtualKey.Enter, Primary);
        // 1 to 4 grade a card turned over; in the word quiz they first pick a reading.
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5, VirtualKey.Number6, VirtualKey.Number7, VirtualKey.Number8 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4, VirtualKey.NumberPad5, VirtualKey.NumberPad6, VirtualKey.NumberPad7, VirtualKey.NumberPad8 };
        for (var i = 0; i < top.Length; i++)
        {
            var index = i;
            OnKey(top[i], () => Digit(index));
            OnKey(pad[i], () => Digit(index));
        }
        OnKey(VirtualKey.P, SayCurrent);
        OnKey(VirtualKey.H, Hide);
    }

    private void OnKey(VirtualKey key, Action action)
    {
        var accel = new KeyboardAccelerator { Key = key };
        accel.Invoked += (_, e) =>
        {
            // Typing in a box elsewhere never grades a card.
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
            Begin();
        }
        else Render();
    }

    public override void Hidden()
    {
        base.Hidden();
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
        _queue.AddRange(_items.Select(i => new Entry(i.Key, i.Card, i.IsNew || i.WithKanji) { IsNew = i.IsNew, WithKanji = i.WithKanji }));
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
        _question = _current != null ? BuildQuestion(_current) : null;
        _twin = _current != null && _question == null ? BuildTwin(_current) : null;
        if (_current == null && _active)
        {
            _active = false;
            _took = DateTimeOffset.Now - _startedAt;
        }
        Render();
    }

    /// <summary>Space and Enter: carry on after a lesson, show the answer, answer Good, or leave when done.</summary>
    private void Primary()
    {
        if (_current == null)
        {
            Main.Back();
            return;
        }
        if (_current.Lesson) Learned();
        else if (!_revealed) Reveal();
        else Answer(Grade.Good);
    }

    private void Reveal()
    {
        if (_current == null || _revealed) return;
        _revealed = true;
        Render();
        if (S.Store.Speak) SayCurrent();
    }

    /// <summary>Turns a flashcard face up again, to try once more before grading. Not in the word quiz, where the answer is given.</summary>
    private void Hide()
    {
        if (_current == null || !_revealed || _question != null) return;
        _revealed = false;
        Speaker.Stop();
        Render();
    }

    /// <summary>After a lesson: the item is asked a few cards later, once something else came between.</summary>
    private void Learned()
    {
        if (_current == null) return;
        _current.Lesson = false;
        _learned++;
        var full = _current.Key.Kind == ItemKind.Word && long.TryParse(_current.Key.Item, out var id) ? S.Word(id) : null;
        if (_current.WithKanji)
        {
            // Taught again with its kanji: from now on it is just shown in kanji, and its reviews go on as they were.
            if (full?.Kanji != null) S.Store.MarkTaughtWithKanji(full.Kanji, full.Kana);
            Next();
            return;
        }
        // Shown in kana, as a kanji of it isn't learned yet: once they all are, it is taught again with them.
        if (full?.Kanji != null && S.StudyWord(full.Id)?.Kanji == null) S.Store.MarkTaughtInKana(full.Kanji, full.Kana);
        _queue.Insert(Math.Min(_queue.Count, 3), _current);
        Next();
    }

    private void Answer(Grade grade)
    {
        if (_current == null || _current.Lesson || !_revealed) return;
        var now = DateTimeOffset.Now;
        var next = Fsrs.Schedule(_current.Card, now)[grade];
        S.Store.Save(_current.Key, next, grade, now - _shownAt, lesson: _current.IsNew);
        _answered++;
        _current.Asked = true;
        if (grade == Grade.Again) _again++;
        if (next.Due is { } due && due - now < TimeSpan.FromHours(1))
        {
            _current.Card = next;
            _queue.Insert(Math.Min(_queue.Count, grade == Grade.Again ? 4 : 8), _current);
        }
        Next();
    }

    /// <summary>Cards still waiting when the session was ended by hand.</summary>
    private int _leftBehind;

    private void Finish()
    {
        _active = false;
        _took = DateTimeOffset.Now - _startedAt;
        _leftBehind = _queue.Count + (_current != null ? 1 : 0);
        _queue.Clear();
        _current = null;
        Speaker.Stop();
        Render();
    }

    /// <summary>The word of the card shown, said aloud (its reading, so it is never read another way).</summary>
    private void SayCurrent()
    {
        if (_current is not { Key.Kind: ItemKind.Word } entry || (!_revealed && !entry.Lesson)) return;
        if (long.TryParse(entry.Key.Item, out var id) && S.StudyWord(id) is { } brief) Speaker.Say(brief.Kana);
    }

    // ---- Drawing

    private void Render()
    {
        var layout = new Grid();
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(264) });

        _footer = null;
        UIElement main = _current == null ? Done()
            : _current.Lesson ? (_current.Key.Kind == ItemKind.Kanji ? KanjiLesson(_current.Key.Item) : WordLesson(_current.Key.Item))
            : Quiz(_current);

        // The card scrolls; what to do next stays in a bar below it, always in sight.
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

    /// <summary>Back, the session's name, how far through it, and a flat bar for that.</summary>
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
        var tile = Kit.GlyphTile(_glyph, Theme.AccentBlock, 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);
        var words = Kit.Column(5, Kit.T(_title, 17, 700, lines: 1), Kit.Bar(total == 0 ? 1 : (double)_answered / total, Theme.Primary, height: 6));
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);
        var count = Kit.T(_active ? $"{_answered} / {total}" : "Done", 15, 700, Theme.Muted, wrap: false);
        count.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(count, 3);
        grid.Children.Add(count);
        return grid;
    }

    /// <summary>The session in figures, and the keys that drive it.</summary>
    private Border Rail()
    {
        var left = _queue.Count + (_current != null ? 1 : 0);
        var newLeft = _queue.Count(e => e.Lesson) + (_current is { Lesson: true } ? 1 : 0);
        var panel = new StackPanel();
        panel.Children.Add(Kit.Eyebrow("Session", Theme.Faint));
        var figures = Kit.Tiles(2, 14,
            Kit.Figure(left.ToString(), "Cards left", Theme.Primary),
            Kit.Figure(newLeft.ToString(), "New to learn", Theme.Of(Tint.Words)),
            Kit.Figure(_answered.ToString(), "Answered", Theme.Of(Tint.Sentences)),
            Kit.Figure(_again.ToString(), "Again", Theme.Of(Tint.Grammar)));
        figures.Margin = new Thickness(0, 12, 0, 0);
        panel.Children.Add(figures);
        var minutes = (int)Math.Round((_active ? DateTimeOffset.Now - _startedAt : _took).TotalMinutes);
        if (_answered > 0 || _learned > 0)
        {
            var time = Kit.Note(minutes < 1 ? "Under a minute so far" : $"{minutes} min so far");
            time.Margin = new Thickness(0, 14, 0, 0);
            panel.Children.Add(time);
        }

        var keys = Kit.Eyebrow("Keys", Theme.Faint);
        keys.Margin = new Thickness(0, 28, 0, 10);
        panel.Children.Add(keys);
        var list = new List<(string Key, string What)>
        {
            ("Space", "Show the answer"),
            ("1 2 3 4", "Again, Hard, Good, Easy. In the word quiz, 1 to 8 pick an answer first"),
            ("H", "Hide the answer again"),
            ("Enter", "Good, or carry on"),
            ("Esc", "End the session"),
        };
        if (Speaker.Available) list.Insert(4, ("P", "Say the word"));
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
            ? (_leftBehind == 1 ? "1 card is still waiting. It stays" : $"{_leftBehind} cards are still waiting. They stay") + " in today's plan."
            : "Everything here is done for now. Come back when reviews are due.", 14.5, 600, Theme.White80));
        var back = Kit.HeroPill("Back", Main.Back, "Enter");
        back.Margin = new Thickness(0, 22, 0, 0);
        words.Children.Add(back);
        var hero = Kit.Hero(studied ? Theme.Block(Tint.Sentences) : Theme.AccentBlock, studied ? "済" : _glyph, words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 40, 0, 0);
        hero.VerticalAlignment = VerticalAlignment.Top;
        return hero;
    }

    // ---- Lessons

    private UIElement KanjiLesson(string character)
    {
        var info = S.Dictionary.Kanji(character);
        var color = Theme.Block(Tint.Kanji);
        var page = new StackPanel { Spacing = 16 };
        page.Children.Add(Kit.Row(8, Kit.Chip("New kanji", color, solid: true), info?.Level is { } level ? Kit.Chip(Kit.Level(level), Theme.Of(Theme.Level(level))) : null));
        // The picture the kanji grew from, when the pictures are downloaded.
        if (KanjiPictureView.For(S, character) is { } picture) page.Children.Add(picture);

        var strokes = info?.Strokes ?? [];
        FrameworkElement drawing;
        if (strokes.Count > 0) drawing = new StrokeView(strokes, Theme.Of(Tint.Kanji), 232);
        else
        {
            var big = Kit.J(character, 170, 500, wrap: false);
            big.HorizontalAlignment = HorizontalAlignment.Center;
            drawing = big;
        }
        var left = Kit.Column(8, Kit.Card(drawing, 14, 28),
            Kit.Note(strokes.Count > 0 ? $"{Kit.Count(strokes.Count, "stroke")} · click to draw again" : "", 12.5));
        var facts = KanjiFacts(info, character, examples: 5);
        var body = new Grid { ColumnSpacing = 30 };
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        body.ColumnDefinitions.Add(new ColumnDefinition());
        body.Children.Add(left);
        Grid.SetColumn(facts, 1);
        body.Children.Add(facts);
        page.Children.Add(body);
        _footer = Carry("Got it");
        return page;
    }

    private StackPanel KanjiFacts(KanjiInfo? info, string character, int examples)
    {
        var facts = new StackPanel { Spacing = 8 };
        facts.Children.Add(Kit.T(info is { Meanings.Count: > 0 } ? string.Join(", ", info.Meanings.Take(4)) : character, 28, 700, tracking: -0.6));
        if (info == null) return facts;
        if (info.On.Count > 0) facts.Children.Add(Reading("On", info.On));
        if (info.Kun.Count > 0) facts.Children.Add(Reading("Kun", info.Kun));
        if (S.Course.KanjiHint(character) is { } hint) facts.Children.Add(Kit.SoftNote(hint, Theme.Of(Tint.Kanji)));
        if (info.Examples.Count > 0)
        {
            var label = Kit.Eyebrow("Words with it", Theme.Faint);
            label.Margin = new Thickness(0, 10, 0, 0);
            facts.Children.Add(label);
            foreach (var w in info.Examples.Take(examples)) facts.Children.Add(WordRow(w));
        }
        return facts;
    }

    private static Grid Reading(string label, IEnumerable<string> readings)
    {
        var row = new Grid { ColumnSpacing = 10 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(44) });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        var name = Kit.T(label, 13, 700, Theme.Faint, wrap: false);
        name.VerticalAlignment = VerticalAlignment.Center;
        row.Children.Add(name);
        var text = Kit.J(string.Join("、", readings), 19, 500);
        Grid.SetColumn(text, 1);
        row.Children.Add(text);
        return row;
    }

    private static Grid WordRow(WordBrief w)
    {
        var row = new Grid { ColumnSpacing = 16 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(150) });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        row.Children.Add(Kit.Column(0, Kit.J(w.Kanji != null ? w.Kana : " ", 11.5, 500, Theme.Muted, wrap: false), Kit.J(w.Kanji ?? w.Kana, 20, 500, wrap: false)));
        var meaning = Kit.Note(w.Meaning, 13.5, lines: 2);
        meaning.VerticalAlignment = VerticalAlignment.Bottom;
        meaning.Margin = new Thickness(0, 0, 0, 3);
        Grid.SetColumn(meaning, 1);
        row.Children.Add(meaning);
        return row;
    }

    private UIElement WordLesson(string item)
    {
        var color = Theme.Block(Tint.Words);
        var page = new StackPanel { Spacing = 14 };
        var again = _current is { WithKanji: true };
        page.Children.Add(Kit.Row(8, Kit.Chip(again ? "Now with its kanji" : "New word", color, solid: true)));
        if (!long.TryParse(item, out var id) || S.StudyWord(id) is not { } brief)
        {
            page.Children.Add(Kit.T("This word isn't in the dictionary any more.", 15));
            _footer = Carry("Skip");
            return page;
        }
        var word = Furigana.Build([new Ruby(brief.Kanji ?? brief.Kana, brief.Kanji != null ? brief.Kana : null)], 56);
        page.Children.Add(Kit.Split(word, Kit.Play(brief.Kana, color, 48)));
        page.Children.Add(Senses(id, 4));

        var kanji = (brief.Kanji ?? "").Where(Japanese.IsKanji).Distinct().ToList();
        if (kanji.Count > 0)
        {
            var label = Kit.Eyebrow("Its kanji", Theme.Faint);
            label.Margin = new Thickness(0, 8, 0, 0);
            page.Children.Add(label);
            var chips = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var c in kanji)
            {
                var meaning = Kit.Note(S.Dictionary.Kanji(c.ToString())?.Meanings.FirstOrDefault() ?? "", 13.5);
                meaning.VerticalAlignment = VerticalAlignment.Center;
                chips.Children.Add(Kit.Card(Kit.Row(10, Kit.J(c.ToString(), 28, 500, Theme.Of(Tint.Kanji), wrap: false), meaning), 12, 18));
            }
            page.Children.Add(chips);
        }
        // A word with a kanji not learned yet is met by ear first: in kana now, with its kanji once they are learned.
        var written = S.Word(id)?.Kanji;
        if (brief.Kanji == null && written != null)
            page.Children.Add(Kit.Note($"Written {written}. You learn it in kana for now, and once more with its kanji when you know them.", 13.5));
        else if (again)
            page.Children.Add(Kit.Note("You learned this word in kana. You know all its kanji now, so from here on it is written with them.", 13.5));
        if (Example(written ?? brief.Kana) is { } example) page.Children.Add(example);
        _footer = Carry("Got it");
        return page;
    }

    private StackPanel Senses(long id, int most)
    {
        var panel = new StackPanel { Spacing = 8 };
        var word = S.Dictionary.Word(id);
        if (word == null) return panel;
        var n = 0;
        foreach (var sense in word.Senses.Take(most))
        {
            n++;
            var row = new Grid { ColumnSpacing = 12 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(20) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(Kit.T(n.ToString(), 16, 700, Theme.Faint, wrap: false));
            var text = Kit.Column(1, Kit.T(string.Join("; ", sense.Glosses), 17, 500));
            if (sense.PartsOfSpeech.Count > 0) text.Children.Add(Kit.Note(string.Join(", ", sense.PartsOfSpeech), 12.5, Theme.Faint));
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }
        return panel;
    }

    /// <summary>A sentence that uses the word, with readings over it, when the dictionary has one.</summary>
    private UIElement? Example(string text)
    {
        var sentence = S.Dictionary.SentencesWith(text, 1).FirstOrDefault();
        if (sentence == null) return null;
        var body = Kit.Column(6, Furigana.Build(sentence.Parts, 20, S.Store.Readings, mark: text, markColor: Theme.Of(Tint.Words)), Kit.Note(sentence.Translation, 14));
        var card = Kit.Card(Kit.Split(body, Kit.Play(sentence.Text, Theme.Block(Tint.Words))), 18, 22);
        card.Margin = new Thickness(0, 8, 0, 0);
        return card;
    }

    private Button Carry(string text)
    {
        var button = Kit.Main(text, Learned, "Space", 52);
        button.HorizontalAlignment = HorizontalAlignment.Center;
        return button;
    }

    // ---- Reviews

    private UIElement Quiz(Entry entry)
    {
        var page = new StackPanel { Spacing = 14 };
        var kanji = entry.Key.Kind == ItemKind.Kanji;
        var tint = kanji ? Tint.Kanji : Tint.Words;
        var brief = !kanji && long.TryParse(entry.Key.Item, out var id) ? S.StudyWord(id) : null;
        var front = kanji ? entry.Key.Item : brief?.Kanji ?? brief?.Kana ?? "?";
        if (_question != null)
        {
            // The word quiz: the readings first; once one is picked, the answer, and the grade still to choose.
            page.Children.Add(QuestionCard(entry, _question));
            if (_revealed)
            {
                page.Children.Add(Kit.TintCard(AnswerOf(entry, brief, withFront: true), Theme.Of(tint), 24, 28));
                _footer = GradeButtons(entry.Card);
            }
            else
            {
                var reveal = Kit.Pill("Show answer", Reveal, height: 48, hint: "Space");
                reveal.HorizontalAlignment = HorizontalAlignment.Center;
                _footer = reveal;
            }
            return page;
        }

        if (_twin != null) return TwinQuiz(entry, _twin);

        var text = Kit.J(front, (kanji ? 150 : front.Length > 4 ? 56 : 84) * (_revealed ? 0.62 : 1), 500);
        text.HorizontalAlignment = HorizontalAlignment.Center;
        text.TextAlignment = TextAlignment.Center;
        var ask = Kit.Note(kanji ? "What does it mean, and how is it read?" : "How is it read, and what does it mean?", 14);
        ask.HorizontalAlignment = HorizontalAlignment.Center;
        var state = entry.IsNew ? "New" : entry.Card.State == CardState.Review ? "Review" : "Learning";
        var tags = Kit.Row(8, Kit.Chip(kanji ? "Kanji" : "Word", Theme.Block(tint), solid: true), Kit.Chip(state));
        tags.HorizontalAlignment = HorizontalAlignment.Center;
        var face = Kit.Column(_revealed ? 6 : 14, tags, text);
        if (!_revealed) face.Children.Add(ask);
        page.Children.Add(Kit.Card(face, _revealed ? 24 : 40, 28));

        if (_revealed)
        {
            var hide = Kit.Pill("Hide answer", Hide, height: 34, hint: "H");
            hide.HorizontalAlignment = HorizontalAlignment.Center;
            face.Children.Add(hide);
            page.Children.Add(Kit.TintCard(AnswerOf(entry, brief, withFront: false), Theme.Of(tint), 24, 28));
            _footer = GradeButtons(entry.Card);
        }
        else
        {
            var show = Kit.Main("Show answer", Reveal, "Space", 52);
            show.HorizontalAlignment = HorizontalAlignment.Center;
            _footer = show;
        }
        return page;
    }

    /// <summary>The back of a card: a kanji's meanings, readings and words, or a word's reading, meanings and a sentence.</summary>
    private UIElement AnswerOf(Entry entry, WordBrief? brief, bool withFront)
    {
        if (entry.Key.Kind == ItemKind.Kanji)
        {
            var facts = KanjiFacts(S.Dictionary.Kanji(entry.Key.Item), entry.Key.Item, examples: 3);
            if (!withFront) return facts;
            var big = Kit.J(entry.Key.Item, 84, 500, Theme.Of(Tint.Kanji), wrap: false);
            big.VerticalAlignment = VerticalAlignment.Top;
            var grid = new Grid { ColumnSpacing = 24 };
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            grid.Children.Add(big);
            Grid.SetColumn(facts, 1);
            grid.Children.Add(facts);
            return grid;
        }
        if (brief == null) return Kit.T("This word isn't in the dictionary any more.", 15);
        FrameworkElement reading = withFront && brief.Kanji != null
            ? Furigana.Build([new Ruby(brief.Kanji, brief.Kana)], 38, true, Theme.Of(Tint.Words))
            : Kit.J(brief.Kana, 30, 500, Theme.Of(Tint.Words), wrap: false);
        var body = Kit.Column(12, Kit.Split(reading, Kit.Play(brief.Kana, Theme.Block(Tint.Words))), Senses(brief.Id, 3));
        if (Example(brief.Kanji ?? brief.Kana) is { } example) body.Children.Add(example);
        return body;
    }

    /// <summary>Again, Hard, Good, Easy: four solid buttons, each with its key and when the card comes back.</summary>
    private Grid GradeButtons(Card card)
    {
        var now = DateTimeOffset.Now;
        var options = Fsrs.Schedule(card, now);
        var grid = new Grid { ColumnSpacing = 8 };
        var grades = new[] { (Grade.Again, "Again"), (Grade.Hard, "Hard"), (Grade.Good, "Good"), (Grade.Easy, "Easy") };
        for (var i = 0; i < grades.Length; i++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            var (grade, label) = grades[i];
            var interval = options[grade].Due is { } due ? Fsrs.Label(due - now) : "";
            var name = Kit.Row(8, Kit.Key((i + 1).ToString(), Theme.White, Color.FromArgb(0x38, 255, 255, 255)), Kit.T(label, 16, 700, Theme.White, wrap: false));
            name.HorizontalAlignment = HorizontalAlignment.Center;
            var when = Kit.T(interval, 12.5, 600, Theme.White80, wrap: false);
            when.HorizontalAlignment = HorizontalAlignment.Center;
            var content = Kit.Column(3, name, when);
            content.VerticalAlignment = VerticalAlignment.Center;
            content.Margin = new Thickness(8, 11, 8, 12);
            var button = Kit.Press(content, Theme.Grade(i + 1), () => Answer(grade), 10, $"{label}, back in {interval}");
            Grid.SetColumn(button, i);
            grid.Children.Add(button);
        }
        return grid;
    }
}
