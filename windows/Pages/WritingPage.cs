using System.Runtime.InteropServices.WindowsRuntime;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Automation;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Media.Imaging;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.Storage.Streams;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Learning and reviewing kanji by writing them, as the phone's "Write kanji" does. A new kanji is taught first
/// (its picture, strokes, meanings, readings and words); then its strokes are traced one by one with the next stroke
/// shown; then it is written from memory with the meaning and readings as the prompt. Every stroke drawn is checked
/// against the real stroke: a wrong one is refused, and from the third mistake the real stroke is shown. When the
/// kanji is written, Again, Hard, Good or Easy is chosen and saved with the number of mistakes; a kanji that comes
/// back within a day is asked again in the same session. Every answer is saved as it is given.
/// </summary>
public sealed class WritingPage : PageBase
{
    private enum Stage { Lesson, Study, Write }

    /// <summary>Of the kanji written in review, this share is asked as "write from the picture" (the phone's PICTURE_SHARE).</summary>
    private const int PictureShare = 40;

    private sealed class Entry(WritingItem item)
    {
        public string Kanji { get; } = item.Kanji;
        public Card Card { get; set; } = item.Card;
        public bool IsNew { get; } = item.IsNew;
        public int Repeats { get; set; }
        public Stage Stage { get; set; }
        public BookPicture? Picture { get; set; }
        public KanjiInfo? Info { get; set; }
    }

    private readonly IReadOnlyList<WritingItem> _items;
    private readonly string _title;
    private readonly List<Entry> _queue = [];
    private readonly Grid _padSlot = new();
    private readonly TextBlock _mistakesText = Kit.Note("", 13);
    private Entry? _current;
    private WritingPad? _pad;
    private bool _started, _active;
    private DateTimeOffset _shownAt, _startedAt;
    private TimeSpan _took;
    private int _answered, _again, _learned, _strokes, _mistakes, _leftBehind, _skipped;

    /// <summary>Holds the keyboard focus, so Space and the numbers never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    /// <summary>[items] in the order to write them: new kanji are taught first; reviews are written from memory.</summary>
    public WritingPage(MainWindow main, IReadOnlyList<WritingItem> items, string title) : base(main)
    {
        _items = items;
        _title = title;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Space, Primary);
        OnKey(VirtualKey.Enter, Primary);
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4 };
        for (var i = 0; i < top.Length; i++)
        {
            var grade = (Grade)(i + 1);
            OnKey(top[i], () => Answer(grade));
            OnKey(pad[i], () => Answer(grade));
        }
        OnKey(VirtualKey.H, () => _pad?.Hint());
        OnKey(VirtualKey.R, () => _pad?.Reveal());
        OnKey(VirtualKey.P, PlayStrokes);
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
            Begin();
        }
        else Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        _pad?.StopReplay();
    }

    /// <summary>Esc ends the session and shows what was done; once more goes back.</summary>
    public override bool Escape()
    {
        if (!_active) return false;
        Finish();
        return true;
    }

    // ---- The session

    private void Begin()
    {
        _queue.Clear();
        _queue.AddRange(_items.Select(i => new Entry(i)));
        _answered = _again = _learned = _strokes = _mistakes = _skipped = 0;
        _startedAt = DateTimeOffset.Now;
        _active = _queue.Count > 0;
        Next();
    }

    private void Next()
    {
        _current = null;
        _pad = null;
        while (_queue.Count > 0 && _current == null)
        {
            var entry = _queue[0];
            _queue.RemoveAt(0);
            entry.Info = S.Dictionary.Kanji(entry.Kanji);
            // A kanji without strokes in the dictionary can't be written here: it is left for another day.
            if (entry.Info is not { Strokes.Count: > 0 })
            {
                _skipped++;
                continue;
            }
            _current = entry;
        }
        _shownAt = DateTimeOffset.Now;
        if (_current != null) Prepare(_current);
        else if (_active)
        {
            _active = false;
            _took = DateTimeOffset.Now - _startedAt;
        }
        Render();
    }

    /// <summary>What a kanji opens with: its lesson when new (first time only), the traced strokes, or the writing from memory.</summary>
    private void Prepare(Entry entry)
    {
        var first = entry.Repeats == 0;
        // The phone's rule: "from the picture" for some kanji that aren't new, where the pictures pack has one.
        entry.Picture = !entry.IsNew && Random.Shared.Next(100) < PictureShare ? KanjiPictures.Of(S.Course, entry.Kanji).Book : null;
        if (entry.IsNew && first) entry.Stage = Stage.Lesson;
        else entry.Stage = ShouldStudy(entry) ? Stage.Study : Stage.Write;
        if (entry.Stage != Stage.Lesson) MakePad(entry);
    }

    private bool ShouldStudy(Entry entry) => entry.Repeats == 0 && Writing.HintMode(S.Store) switch
    {
        "All" => true,
        "None" => false,
        _ => entry.IsNew,
    };

    private void MakePad(Entry entry)
    {
        _pad = new WritingPad(entry.Info!.Strokes, 340, entry.Stage == Stage.Study, Theme.Of(Tint.Kanji), Theme.Ink);
        var pad = _pad;
        pad.Changed += () => _mistakesText.Text = MistakesLine();
        pad.Finished += () =>
        {
            if (_pad == pad) Render();
        };
        _mistakesText.Text = MistakesLine();
        _padSlot.Children.Clear();
        _padSlot.Children.Add(pad);
    }

    private string MistakesLine()
    {
        if (_pad == null || _current?.Stage == Stage.Study) return "";
        var m = _pad.Mistakes;
        return m == 0 ? "No mistakes" : Kit.Count(m, "mistake");
    }

    /// <summary>Space and Enter: on to the strokes, on to writing from memory, or Good once written.</summary>
    private void Primary()
    {
        if (_current == null)
        {
            Main.Back();
            return;
        }
        switch (_current.Stage)
        {
            case Stage.Lesson:
                _current.Stage = ShouldStudy(_current) ? Stage.Study : Stage.Write;
                _learned++;
                MakePad(_current);
                Render();
                break;
            case Stage.Study when _pad is { IsFinished: true }:
                _current.Stage = Stage.Write;
                MakePad(_current);
                Render();
                break;
            case Stage.Write when _pad is { IsFinished: true }:
                Answer(Grade.Good);
                break;
        }
    }

    private void PlayStrokes()
    {
        if (_pad is not { IsFinished: true } pad) return;
        if (pad.Replaying) pad.StopReplay();
        else pad.Replay();
        TakeFocus();
    }

    private void Answer(Grade grade)
    {
        if (_current is not { Stage: Stage.Write } entry || _pad is not { IsFinished: true } pad) return;
        var now = DateTimeOffset.Now;
        var next = Fsrs.Schedule(entry.Card, now)[grade];
        var mistakes = pad.Mistakes;
        new WritingStore(S.Store).Save(entry.Kanji, next, grade, now - _shownAt, mistakes);
        _answered++;
        _strokes += pad.Writer.Count;
        _mistakes += mistakes;
        if (grade == Grade.Again) _again++;
        // A kanji that comes back within a day is asked again in this session, a few cards later.
        if (next.Interval < TimeSpan.FromDays(1))
        {
            entry.Card = next;
            entry.Repeats++;
            _queue.Insert(PlaceBack(next), entry);
        }
        Next();
    }

    private static long Expected(Card card) =>
        (card.LastReview?.ToUnixTimeMilliseconds() ?? long.MinValue / 2) + (long)card.Interval.TotalMilliseconds;

    /// <summary>Where a card asked again goes, as the phone places it: by when it is expected, between 3 and 10 cards on.</summary>
    private int PlaceBack(Card card)
    {
        var at = Expected(card);
        var index = _queue.FindIndex(e => at < Expected(e.Card));
        if (index == -1) return Math.Min(_queue.Count, 9);
        if (index == 0 && _queue.Count > 0) return Math.Min(2, _queue.Count);
        return Math.Min(index, 9);
    }

    private void Finish()
    {
        _active = false;
        _took = DateTimeOffset.Now - _startedAt;
        _leftBehind = _queue.Count + (_current != null ? 1 : 0);
        _queue.Clear();
        _current = null;
        _pad = null;
        Render();
    }

    // ---- Drawing

    private void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    private static void Detach(FrameworkElement element)
    {
        switch (element.Parent)
        {
            case Panel panel: panel.Children.Remove(element); break;
            case Border border: border.Child = null; break;
            case ContentControl control: control.Content = null; break;
        }
    }

    private void Render()
    {
        // Both are kept across redraws, so both leave the old layout before the new one takes them.
        Detach(_padSlot);
        Detach(_mistakesText);
        var layout = new Grid();
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(264) });

        FrameworkElement? left = null;
        FrameworkElement? right = null;
        UIElement main;
        if (_current == null) main = Done();
        else if (_current.Stage == Stage.Lesson) main = Lesson(_current);
        else main = Writer(_current, out left, out right);
        _ = left;
        _ = right;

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
        if (_current != null)
        {
            var bar = Bar();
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
        var tile = Kit.GlyphTile("書", Theme.Block(Tint.Kanji), 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);
        var words = Kit.Column(5, Kit.T(_title, 17, 700, lines: 1), Kit.Bar(total == 0 ? 1 : (double)_answered / total, Theme.Of(Tint.Kanji), height: 6));
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);
        var count = Kit.T(_active ? $"{_answered} / {total}" : "Done", 15, 700, Theme.Muted, wrap: false);
        count.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(count, 3);
        grid.Children.Add(count);
        return grid;
    }

    /// <summary>The fixed bar under the card: the keys for this step on the left, what to do next on the right.</summary>
    private Border Bar()
    {
        var grid = new Grid { MaxWidth = 740, ColumnSpacing = 24 };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var entry = _current!;
        var finished = _pad is { IsFinished: true };
        string hint;
        FrameworkElement? action = null;
        switch (entry.Stage)
        {
            case Stage.Lesson:
                hint = "Space: go on to tracing it";
                action = Kit.Main(ShouldStudy(entry) ? "Trace it" : "Write it", Primary, "Space", 52);
                break;
            case Stage.Study:
                hint = finished ? "P: play the strokes" : "Trace each stroke as it appears. H shows it again";
                if (finished) action = Kit.Main("Now from memory", Primary, "Space", 52);
                break;
            default:
                hint = finished ? "1 2 3 4: Again, Hard, Good, Easy. P plays the strokes" : "Write it stroke by stroke. H: hint, R: show the rest";
                if (finished) action = GradeButtons(entry.Card);
                break;
        }
        var note = Kit.Note(hint, 12.5);
        note.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(note);
        if (action != null)
        {
            if (entry.Stage == Stage.Write) action.Width = 500;
            Grid.SetColumn(action, 1);
            grid.Children.Add(action);
        }
        return new Border { Child = grid, Padding = new Thickness(40, 12, 40, 20), HorizontalAlignment = HorizontalAlignment.Left };
    }

    private Border Rail()
    {
        var left = _queue.Count + (_current != null ? 1 : 0);
        var panel = new StackPanel();
        panel.Children.Add(Kit.Eyebrow("Session", Theme.Faint));
        var figures = Kit.Tiles(2, 14,
            Kit.Figure(left.ToString(), "Kanji left", Theme.Of(Tint.Kanji)),
            Kit.Figure(_learned.ToString(), "New met", Theme.Of(Tint.Words)),
            Kit.Figure(_answered.ToString(), "Written", Theme.Of(Tint.Sentences)),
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
            ("Mouse", "Draw each stroke with the mouse, a pen or a finger"),
            ("H", "Hint: shows the next stroke, counts as a mistake"),
            ("R", "Show the rest, each stroke left counts as a mistake"),
            ("P", "Play the strokes once written"),
            ("Space", "Carry on, or Good once written"),
            ("1 2 3 4", "Again, Hard, Good, Easy"),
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
        var right = Writing.Accuracy(_strokes, _mistakes);
        var minutes = Math.Max(1, (int)Math.Round(_took.TotalMinutes));
        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow(_title));
        var ended = !studied && _leftBehind > 0;
        words.Children.Add(Kit.T(studied ? "Session done" : ended ? "Session ended" : "Nothing to write here now", 34, 700, Theme.White, tracking: -1));
        if (studied)
        {
            var figures = Kit.Row(34,
                Kit.HeroFigure(_answered.ToString(), _answered == 1 ? "kanji" : "kanji", 34),
                Kit.HeroFigure(_learned.ToString(), "new learned", 34),
                Kit.HeroFigure(right + "%", "strokes right", 34),
                Kit.HeroFigure(minutes.ToString(), "min", 34));
            figures.Margin = new Thickness(0, 16, 0, 0);
            words.Children.Add(figures);
        }
        else words.Children.Add(Kit.T(ended
            ? (_leftBehind == 1 ? "1 kanji is still waiting. It stays" : $"{_leftBehind} kanji are still waiting. They stay") + " in today's plan."
            : _skipped > 0 ? "These kanji have no strokes in the dictionary yet." : "Everything here is done for now. Come back when reviews are due.", 14.5, 600, Theme.White80));
        var back = Kit.HeroPill("Back", Main.Back, "Enter");
        back.Margin = new Thickness(0, 22, 0, 0);
        words.Children.Add(back);
        var hero = Kit.Hero(studied ? Theme.Block(Tint.Sentences) : Theme.Block(Tint.Kanji), studied ? "済" : "書", words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 40, 0, 0);
        hero.VerticalAlignment = VerticalAlignment.Top;
        return hero;
    }

    // ---- A new kanji's lesson

    private UIElement Lesson(Entry entry)
    {
        var info = entry.Info!;
        var color = Theme.Block(Tint.Kanji);
        var page = new StackPanel { Spacing = 16 };
        page.Children.Add(Kit.Row(8, Kit.Chip("New kanji", color, solid: true), info.Level is { } level ? Kit.Chip(Kit.Level(level), Theme.Of(Theme.Level(level))) : null));
        if (KanjiPictureView.For(S, entry.Kanji) is { } picture) page.Children.Add(picture);
        var drawing = new StrokeView(info.Strokes, Theme.Of(Tint.Kanji), 232);
        var left = Kit.Column(8, Kit.Card(drawing, 14, 28), Kit.Note($"{Kit.Count(info.Strokes.Count, "stroke")} · click to draw again", 12.5));
        var facts = Facts(entry, hide: false, examples: 5);
        var body = new Grid { ColumnSpacing = 30 };
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        body.ColumnDefinitions.Add(new ColumnDefinition());
        body.Children.Add(left);
        Grid.SetColumn(facts, 1);
        body.Children.Add(facts);
        page.Children.Add(body);
        return page;
    }

    // ---- Tracing and writing

    private UIElement Writer(Entry entry, out FrameworkElement? left, out FrameworkElement? right)
    {
        var study = entry.Stage == Stage.Study;
        var finished = _pad is { IsFinished: true };
        var page = new Grid { ColumnSpacing = 30 };
        page.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        page.ColumnDefinitions.Add(new ColumnDefinition());

        // The square, with what can be asked of it under it.
        var actions = Kit.Row(8);
        if (!finished)
        {
            actions.Children.Add(Kit.Pill("Hint", () => { _pad?.Hint(); TakeFocus(); }, height: 36, hint: "H"));
            actions.Children.Add(Kit.Pill("Show the rest", () => { _pad?.Reveal(); TakeFocus(); }, height: 36, hint: "R"));
        }
        else actions.Children.Add(Kit.Pill("Play strokes", PlayStrokes, height: 36, hint: "P"));
        var pad = Kit.Column(10, _padSlot, actions, _mistakesText);
        page.Children.Add(pad);

        var prompt = new StackPanel { Spacing = 10 };
        var fromPicture = !study && entry.Picture != null;
        prompt.Children.Add(Kit.Eyebrow(study ? "Learn this kanji" : fromPicture ? "Write it from the picture" : "Write the kanji", Theme.Of(Tint.Kanji)));
        var reveal = study || finished;
        if (reveal)
        {
            var big = Kit.J(entry.Kanji, 84, 500, Theme.Of(Tint.Kanji), wrap: false);
            prompt.Children.Add(big);
        }
        if (fromPicture && !reveal) prompt.Children.Add(Picture(entry));
        prompt.Children.Add(Facts(entry, hide: !reveal, examples: 4));
        Grid.SetColumn(prompt, 1);
        page.Children.Add(prompt);
        left = pad;
        right = prompt;
        return page;
    }

    /// <summary>The meanings, readings and a few words: the prompt for writing. The kanji is left blank in the words until it is written.</summary>
    private StackPanel Facts(Entry entry, bool hide, int examples)
    {
        var info = entry.Info!;
        var facts = new StackPanel { Spacing = 8 };
        facts.Children.Add(Kit.T(info.Meanings.Count > 0 ? string.Join(", ", info.Meanings.Take(4)) : "?", 28, 700, tracking: -0.6));
        if (info.On.Count > 0) facts.Children.Add(ReadingRow("On", info.On));
        if (info.Kun.Count > 0) facts.Children.Add(ReadingRow("Kun", info.Kun));
        if (entry.Stage == Stage.Lesson && S.Course.KanjiHint(entry.Kanji) is { } hint) facts.Children.Add(Kit.SoftNote(hint, Theme.Of(Tint.Kanji)));
        if (info.Examples.Count > 0)
        {
            var label = Kit.Eyebrow("Words with it", Theme.Faint);
            label.Margin = new Thickness(0, 10, 0, 0);
            facts.Children.Add(label);
            foreach (var w in info.Examples.Take(examples)) facts.Children.Add(WordRow(w, entry.Kanji, hide));
        }
        return facts;
    }

    private static Grid ReadingRow(string label, IEnumerable<string> readings)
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

    private static Grid WordRow(WordBrief w, string kanji, bool hide)
    {
        var row = new Grid { ColumnSpacing = 16 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(150) });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        var written = w.Kanji != null && hide ? w.Kanji.Replace(kanji, "＿") : w.Kanji;
        row.Children.Add(Kit.Column(0, Kit.J(w.Kanji != null ? w.Kana : " ", 11.5, 500, Theme.Muted, wrap: false), Kit.J(written ?? w.Kana, 20, 500, wrap: false)));
        var meaning = Kit.Note(w.Meaning, 13.5, lines: 2);
        meaning.VerticalAlignment = VerticalAlignment.Bottom;
        meaning.Margin = new Thickness(0, 0, 0, 3);
        Grid.SetColumn(meaning, 1);
        row.Children.Add(meaning);
        return row;
    }

    /// <summary>The book's picture of the kanji, black on white, with its English line when that line doesn't show the kanji.</summary>
    private UIElement Picture(Entry entry)
    {
        var book = entry.Picture!;
        var fallback = Kit.Note("This picture can't be shown on this PC", 12.5, Theme.PillInk);
        fallback.TextAlignment = TextAlignment.Center;
        fallback.VerticalAlignment = VerticalAlignment.Center;
        fallback.Visibility = Visibility.Collapsed;
        var image = new Image { Stretch = Stretch.Uniform };
        AutomationProperties.SetName(image, "Picture of the kanji to write");
        var inside = new Grid();
        inside.Children.Add(fallback);
        inside.Children.Add(image);
        ShowImage(image, fallback, book.Image);
        var frame = new Border
        {
            Width = 280,
            Height = 200,
            Background = Kit.B(Theme.White),
            CornerRadius = new CornerRadius(Kit.PanelCorner),
            Padding = new Thickness(8),
            Child = inside,
            HorizontalAlignment = HorizontalAlignment.Left,
        };
        var column = Kit.Column(8, frame);
        var line = book.Story?.Split('\n').Select(l => l.Replace("**", "").Trim()).FirstOrDefault(l => l.Length > 0);
        if (line != null && !line.Contains(entry.Kanji)) column.Children.Add(Kit.Note(line, 14));
        return column;
    }

    private static async void ShowImage(Image image, UIElement fallback, byte[] bytes)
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
            Log.Write("writing picture: " + e.Message);
            fallback.Visibility = Visibility.Visible;
        }
    }

    /// <summary>Again, Hard, Good, Easy: four solid buttons, each with its key and when the kanji comes back.</summary>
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
