using System.Text.RegularExpressions;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Media.Animation;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// A grammar point taught in pages, then asked. A session runs over its points in the phone app's order:
/// for each point its lesson (one page at a time) and every question of the point, then one more question
/// per point in a mixed order. A miss in a point's questions shows the lesson again as a recap and asks one
/// more question at the end. Learn-only: a point is learned once its questions were answered; there are no
/// reviews of grammar.
/// </summary>
public sealed partial class GrammarLessonPage : PageBase
{
    /// <summary>One step of the session: a lesson of a point (or its recap), or one question.</summary>
    private sealed class Turn
    {
        public required GrammarPoint Point { get; init; }
        public GrammarQuiz? Quiz { get; init; }
        public bool Recap { get; init; }
        public int Group { get; init; }
        public bool Last { get; init; }

        /// <summary>The first group of questions of a point: the one its score is kept from.</summary>
        public bool First { get; init; }
    }

    private readonly List<GrammarPoint> _points;
    private readonly List<Turn> _turns = [];
    private readonly Dictionary<int, int> _mistakes = [];
    private readonly Dictionary<string, (int Right, int Total)> _scores = [];
    private readonly HashSet<string> _recorded = [];
    private bool _dealt;
    private int _pos;
    private int _nextGroup;
    private int _pointsDone;
    private int _pointsRight;

    // The step on screen.
    private int _page;
    private readonly Dictionary<int, int> _checks = [];
    private bool? _result;
    private int? _picked;
    private readonly List<int> _order = [];
    private List<int> _bank = [];
    private bool _peek;

    /// <summary>The page's own Furigana chip: off hides every reading here. Not saved, as on the phone.</summary>
    private bool _furigana = true;

    /// <summary>The buttons that move the session on. They stay in one place, at the foot of the page on the right, whatever the page shows.</summary>
    private readonly List<UIElement> _actions = [];

    /// <summary>A window wide enough to list the lesson's pages down its left side.</summary>
    private bool _wide = true;

    /// <summary>The scrolling part of the step on screen, to keep its place when the step is drawn again.</summary>
    private ScrollViewer? _view;

    /// <summary>The step on screen is new: its parts come in one after another.</summary>
    private bool _enter;

    private readonly DispatcherTimer _reveal = new() { Interval = TimeSpan.FromMilliseconds(140) };
    private ScrollViewer? _revealTarget;

    public GrammarLessonPage(MainWindow main, GrammarPoint point) : this(main, new List<GrammarPoint> { point })
    {
    }

    public GrammarLessonPage(MainWindow main, IReadOnlyList<GrammarPoint> points) : base(main)
    {
        _points = points.DistinctBy(p => p.Id).ToList();

        _reveal.Tick += (_, _) =>
        {
            _reveal.Stop();
            _revealTarget?.ChangeView(null, _revealTarget.ScrollableHeight, null, false);
        };
        Unloaded += (_, _) => StopTimers();
        SizeChanged += (_, e) =>
        {
            var wide = e.NewSize.Width >= 940;
            if (wide == _wide) return;
            _wide = wide;
            Render();
        };

        // 1 to 4 pick; Enter or Space goes on; ← and → turn the pages; Backspace takes a placed part back.
        for (var i = 0; i < 4; i++)
        {
            var at = i;
            KeyboardAccelerators.Add(Bind((VirtualKey)(49 + i), () => Choose(at)));
            KeyboardAccelerators.Add(Bind((VirtualKey)(97 + i), () => Choose(at)));
        }
        KeyboardAccelerators.Add(Bind(VirtualKey.Enter, Go));
        KeyboardAccelerators.Add(Bind(VirtualKey.Space, Go));
        KeyboardAccelerators.Add(Bind(VirtualKey.Right, NextPage));
        KeyboardAccelerators.Add(Bind(VirtualKey.Left, PreviousPage));
        KeyboardAccelerators.Add(Bind(VirtualKey.Back, TakeLastBack));
        KeyboardAccelerators.Add(Bind(VirtualKey.F, ToggleFurigana));
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
    }

    private static KeyboardAccelerator Bind(VirtualKey key, Func<bool> act)
    {
        var accel = new KeyboardAccelerator { Key = key };
        accel.Invoked += (_, e) => e.Handled = act();
        return accel;
    }

    // ---- Life of the page

    public override void Shown(object? arg)
    {
        if (!_dealt) Deal();
        Render(top: true);
    }

    public override void Hidden()
    {
        StopTimers();
        Speaker.Stop();
        base.Hidden();
    }

    /// <summary>Esc closes the lesson peeked at in a question when it is open; otherwise the window goes back a page.</summary>
    public override bool Escape()
    {
        if (!_peek) return false;
        _peek = false;
        Render();
        return true;
    }

    private void StopTimers() => _reveal.Stop();

    private bool Readings => _furigana && S.Store.Readings;

    private bool ToggleFurigana()
    {
        if (!_dealt || Current == null) return false;
        _furigana = !_furigana;
        Render();
        return true;
    }

    private Turn? Current => _pos >= 0 && _pos < _turns.Count ? _turns[_pos] : null;

    private bool ButtonFocused => XamlRoot != null && FocusManager.GetFocusedElement(XamlRoot) is Button;

    // ---- The session

    /// <summary>The questions of a point that can be asked as they are.</summary>
    private static List<GrammarQuiz> Quizzes(GrammarPoint point) => point.Quiz
        .Where(q => q.IsOrdering ? q.Parts.Count > 0 : q.Choices.Count > 1 && q.Answer >= 0 && q.Answer < q.Choices.Count)
        .ToList();

    private static List<T> Shuffled<T>(IEnumerable<T> items) => items.OrderBy(_ => Random.Shared.Next()).ToList();

    private List<Turn> GroupOf(GrammarPoint point, IReadOnlyList<GrammarQuiz> quizzes, bool first)
    {
        var group = _nextGroup++;
        return quizzes.Select((quiz, i) => new Turn
        {
            Point = point,
            Quiz = quiz,
            Group = group,
            Last = i == quizzes.Count - 1,
            First = first,
        }).ToList();
    }

    /// <summary>New points: the lesson, every question, and one more question at the end, in a mixed order.</summary>
    private void Deal()
    {
        _dealt = true;
        StopTimers();
        _turns.Clear();
        _mistakes.Clear();
        _scores.Clear();
        _nextGroup = 0;
        _pointsDone = 0;
        _pointsRight = 0;
        var recaps = new List<Turn>();
        foreach (var point in _points)
        {
            _turns.Add(new Turn { Point = point });
            var quizzes = Quizzes(point);
            if (quizzes.Count == 0) continue;
            _turns.AddRange(GroupOf(point, quizzes, true));
            recaps.AddRange(GroupOf(point, [quizzes[Random.Shared.Next(quizzes.Count)]], false));
        }
        _turns.AddRange(Shuffled(recaps));
        _pos = 0;
        EnterTurn();
    }

    /// <summary>A new step starts clean.</summary>
    private void EnterTurn()
    {
        _page = 0;
        _checks.Clear();
        _result = null;
        _picked = null;
        _order.Clear();
        _peek = false;
        _bank = Current?.Quiz is { IsOrdering: true } quiz ? MakeBank(quiz.Parts.Count) : [];
    }

    private void Advance()
    {
        var turn = Current;
        // A point with no questions is learned when its lesson is done.
        if (turn is { Quiz: null, Recap: false } && Quizzes(turn.Point).Count == 0)
        {
            Record(turn.Point, 1, 1);
            _pointsDone++;
            _pointsRight++;
        }
        _pos++;
        EnterTurn();
        Render(top: true);
    }

    /// <summary>A point is learned once, whatever happens after: its first group of questions gives its score.</summary>
    private void Record(GrammarPoint point, int right, int total)
    {
        if (!_recorded.Add(point.Id)) return;
        _scores[point.Id] = (right, total);
        S.Store.GrammarDone(point.Id, right, total);
    }

    /// <summary>A question is answered. The last of a group closes it; a miss brings the lesson back and one more question.</summary>
    private void Answered(Turn turn, bool correct)
    {
        if (!correct) _mistakes[turn.Group] = _mistakes.GetValueOrDefault(turn.Group) + 1;
        if (!turn.Last) return;
        var mistakes = _mistakes.GetValueOrDefault(turn.Group);
        if (turn.First)
        {
            var total = Quizzes(turn.Point).Count;
            Record(turn.Point, Math.Max(0, total - mistakes), total);
        }
        if (mistakes > 0)
        {
            _turns.Insert(_pos + 1, new Turn { Point = turn.Point, Recap = true });
            var others = Quizzes(turn.Point).Where(q => !ReferenceEquals(q, turn.Quiz)).ToList();
            var retry = others.Count > 0 ? others[Random.Shared.Next(others.Count)] : turn.Quiz!;
            _turns.AddRange(GroupOf(turn.Point, [retry], false));
        }
        _pointsDone++;
        if (mistakes == 0) _pointsRight++;
    }

    private double Progress => _turns.Count == 0 ? 0 : (double)_pos / _turns.Count;

    /// <summary>The parts in a shuffled order, never offered already in the right one: that would give the answer away.</summary>
    private static List<int> MakeBank(int count)
    {
        var inOrder = Enumerable.Range(0, count).ToList();
        var candidate = Shuffled(inOrder);
        var tries = 0;
        while (candidate.SequenceEqual(inOrder) && count > 1 && tries++ < 10) candidate = Shuffled(inOrder);
        if (candidate.SequenceEqual(inOrder) && count > 1) candidate = Enumerable.Reverse(inOrder).ToList();
        return candidate;
    }

    /// <summary>The Japanese pieces of a pattern, to find it in its examples: 〜ではありません / 〜じゃありません gives two.</summary>
    private static List<string> GrammarKeys(string pattern)
    {
        var plain = Regex.Replace(Japanese.Plain(pattern), @"\(.*?\)|（.*?）", " ");
        return Regex.Split(plain, @"[〜～~/・、,\s]+")
            .Select(p => p.Trim())
            .Where(p => p.Length > 0 && p.All(IsKeyLetter))
            .Distinct()
            .OrderByDescending(p => p.Length)
            .ToList();
    }

    private static bool IsKeyLetter(char c) =>
        c is >= '\u3040' and <= '\u30FF' or >= '\u4E00' and <= '\u9FFF' or >= '\u3400' and <= '\u4DBF' or '々' or 'ー';

    /// <summary>The first piece of the current point's pattern found in [markup], to set apart in the sentence.</summary>
    private string? MarkOf(string markup)
    {
        var point = Current?.Point;
        if (point == null) return null;
        var plain = Japanese.Plain(markup);
        return GrammarKeys(point.Pattern).FirstOrDefault(k => plain.Contains(k, StringComparison.Ordinal));
    }

    // ---- Drawing

    private void Render(bool top = false, bool toEnd = false)
    {
        if (!_dealt) return;
        var offset = top || _view is not { IsLoaded: true } ? 0 : _view.VerticalOffset;
        _actions.Clear();
        _enter = top && Motion;
        var turn = Current;
        if (_turns.Count == 0 || turn == null)
        {
            // Nothing to ask, or the end: one block on the usual page.
            var page = new StackPanel { Spacing = 14 };
            if (_turns.Count == 0) AddNothing(page);
            else AddFinish(page);
            _view = null;
            ScrollToTop();
            Set(Scroll(page, 1000));
            return;
        }

        var view = Frame(turn);
        if (offset > 0) view.Loaded += (_, _) => view.ChangeView(null, offset, null, true);
        _view = view;
        if (!toEnd) return;
        // After the new part has been laid out, the page goes to its end.
        _revealTarget = view;
        _reveal.Stop();
        _reveal.Start();
    }

    /// <summary>Windows' own setting: with animations off, everything is simply there.</summary>
    private static bool Motion
    {
        get
        {
            try
            {
                return new Windows.UI.ViewManagement.UISettings().AnimationsEnabled;
            }
            catch
            {
                return true;
            }
        }
    }

    /// <summary>
    /// The step as a desktop window shows it: the title and how far the session has come stay at the top,
    /// the pages of a lesson are listed down the left (on a wide window), the page itself scrolls in the
    /// middle, and the buttons that move on keep their place at the bottom right.
    /// </summary>
    private ScrollViewer Frame(Turn turn)
    {
        var point = turn.Point;
        var amber = Theme.Of(Tint.Grammar);
        var level = point.Level > 0 ? Kit.Level(point.Level) : null;
        var chip = Kit.FuriganaChip(_furigana, () => ToggleFurigana(), amber);
        var paged = turn.Quiz == null && !turn.Recap && point.Lesson.Count > 0;

        var top = new StackPanel();
        var header = turn.Quiz != null
            ? Kit.Header("Grammar", "文", "Practise it", level, Main.Back, chip)
            : Kit.Header(Japanese.Plain(point.Pattern), "文", turn.Recap ? "One more look" : "New grammar", level, Main.Back, chip);
        header.Margin = new Thickness(0, 0, 0, 12);
        top.Children.Add(header);
        // How far through the whole session.
        top.Children.Add(Kit.Bar(Progress, amber, Theme.Soft(Tint.Grammar), 4));

        var content = new StackPanel { Spacing = 16 };
        if (turn.Quiz != null) AddQuiz(content, turn);
        else AddLesson(content, turn);

        var width = paged ? 800.0 : 920.0;
        var holder = new Grid { Padding = new Thickness(0, 24, 20, 36), HorizontalAlignment = HorizontalAlignment.Left };
        holder.Children.Add(content);
        var scroll = new ScrollViewer
        {
            Content = holder,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
        };
        scroll.SizeChanged += (_, e) => holder.Width = Math.Max(0, Math.Min(width, e.NewSize.Width));

        var body = new Grid { ColumnSpacing = 40 };
        if (paged && _wide)
        {
            body.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            body.ColumnDefinitions.Add(new ColumnDefinition());
            body.Children.Add(Outline(point));
            Grid.SetColumn(scroll, 1);
        }
        body.Children.Add(scroll);

        var keys = turn.Quiz == null
            ? paged ? "←  →  turn the pages   ·   Enter  next   ·   F  furigana" : "Enter  go on   ·   F  furigana"
            : turn.Quiz.IsOrdering
                ? "Click the parts in order   ·   Backspace  take one back   ·   Enter  check, then next"
                : "1 to 4  answer   ·   Enter  next   ·   F  furigana";

        var root = new Grid { MaxWidth = 1180, Margin = new Thickness(0, 34, 0, 0), Padding = new Thickness(40, 10, 40, 0) };
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.RowDefinitions.Add(new RowDefinition());
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.Children.Add(top);
        Grid.SetRow(body, 1);
        root.Children.Add(body);
        var foot = Foot(keys);
        Grid.SetRow(foot, 2);
        root.Children.Add(foot);
        Set(root);
        return scroll;
    }

    /// <summary>The bar at the foot of the step: which keys work on the left, the buttons that move on at the right. Always there, always the same height.</summary>
    private FrameworkElement Foot(string keys)
    {
        var grid = new Grid
        {
            ColumnSpacing = 16,
            MinHeight = 80,
            Padding = new Thickness(0, 14, 0, 18),
            BorderBrush = Kit.B(Theme.Line),
            BorderThickness = new Thickness(0, 1, 0, 0),
        };
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var hint = Kit.Note(keys, 12.5, Theme.Faint, 1);
        hint.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(hint);
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
        foreach (var action in _actions) row.Children.Add(action);
        Grid.SetColumn(row, 1);
        grid.Children.Add(row);
        return grid;
    }

    /// <summary>The pages of the lesson as a list to click: the ones read ticked, the one showing in amber.</summary>
    private FrameworkElement Outline(GrammarPoint point)
    {
        var amber = Theme.Of(Tint.Grammar);
        var list = new StackPanel { Spacing = 2, Width = 232, Margin = new Thickness(0, 24, 0, 24) };
        var title = Kit.Eyebrow("In this lesson", Theme.Faint);
        title.Margin = new Thickness(12, 0, 0, 10);
        list.Children.Add(title);
        for (var i = 0; i < point.Lesson.Count; i++)
        {
            var at = i;
            var here = i == _page;
            var done = i < _page;
            FrameworkElement mark = done
                ? Kit.Icon(Kit.CheckIcon, 12, Theme.Faint)
                : Kit.T((i + 1).ToString(), 13, 700, here ? amber : Theme.Faint, false);
            mark.Width = 18;
            if (mark is TextBlock number) number.TextAlignment = TextAlignment.Center;
            var name = KindLabel(point.Lesson[i].Kind);
            if (name.Length == 0) name = "Page " + (i + 1);
            var label = Kit.T(name, 14.5, here ? 700 : 600, here ? amber : done ? Theme.Muted : Theme.Ink, false);
            var row = Kit.Row(10, mark, label);
            foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
            row.Margin = new Thickness(12, 9, 12, 9);
            var button = Kit.Press(row, here ? Theme.Soft(Tint.Grammar) : Windows.UI.Color.FromArgb(0, 0, 0, 0), () =>
            {
                if (_page == at) return;
                _page = at;
                Render(top: true);
            }, 10, $"Page {i + 1}, {name}");
            button.HorizontalContentAlignment = HorizontalAlignment.Left;
            list.Children.Add(button);
        }
        return list;
    }

    /// <summary>A part of a new step comes in after the ones before it: a short fade and rise.</summary>
    private static void Enter(UIElement part, int order, double stepMs = 90)
    {
        var move = new TranslateTransform { Y = 12 };
        part.RenderTransform = move;
        part.Opacity = 0;
        var begin = TimeSpan.FromMilliseconds(stepMs * order);
        var fade = new DoubleAnimation { From = 0, To = 1, Duration = new Duration(TimeSpan.FromMilliseconds(240)), BeginTime = begin };
        var rise = new DoubleAnimation
        {
            From = 12,
            To = 0,
            Duration = new Duration(TimeSpan.FromMilliseconds(320)),
            BeginTime = begin,
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut },
        };
        Storyboard.SetTarget(fade, part);
        Storyboard.SetTargetProperty(fade, "Opacity");
        Storyboard.SetTarget(rise, move);
        Storyboard.SetTargetProperty(rise, "Y");
        var board = new Storyboard();
        board.Children.Add(fade);
        board.Children.Add(rise);
        if (part is FrameworkElement { IsLoaded: false } element) element.Loaded += (_, _) => board.Begin();
        else board.Begin();
    }

    /// <summary>The words of a sentence come in one after another, from [startMs] on: the sentence builds as it is read.</summary>
    private void BuildUp(FrameworkElement sentence, double startMs)
    {
        if (!_enter || sentence is not WrapPanel wrap) return;
        for (var i = 0; i < wrap.Children.Count; i++)
        {
            var piece = wrap.Children[i];
            piece.Opacity = 0;
            var fade = new DoubleAnimation
            {
                From = 0,
                To = 1,
                Duration = new Duration(TimeSpan.FromMilliseconds(200)),
                BeginTime = TimeSpan.FromMilliseconds(startMs + i * 55),
            };
            Storyboard.SetTarget(fade, piece);
            Storyboard.SetTargetProperty(fade, "Opacity");
            var board = new Storyboard();
            board.Children.Add(fade);
            if (piece is FrameworkElement { IsLoaded: false } element) element.Loaded += (_, _) => board.Begin();
            else board.Begin();
        }
    }

    /// <summary>Content beside a thin rule in [color]: a sentence set apart without a box around it.</summary>
    private static Grid Ruled(UIElement content, Color color, UIElement? trailing = null)
    {
        var grid = new Grid { ColumnSpacing = 18 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(new Border { Width = 4, CornerRadius = new CornerRadius(2), Background = Kit.B(color) });
        if (content is FrameworkElement body)
        {
            body.Margin = new Thickness(0, 4, 0, 6);
            Grid.SetColumn(body, 1);
            grid.Children.Add(body);
        }
        if (trailing is FrameworkElement end)
        {
            end.VerticalAlignment = VerticalAlignment.Top;
            Grid.SetColumn(end, 2);
            grid.Children.Add(end);
        }
        return grid;
    }

    private static T Center<T>(T element) where T : FrameworkElement
    {
        element.HorizontalAlignment = HorizontalAlignment.Center;
        return element;
    }

    private static Button Primary(string text, Action onClick) =>
        Kit.Pill(text, onClick, Theme.Block(Tint.Grammar), 48, "Enter", Kit.ArrowIcon);

    // ---- Text pieces

    /// <summary>A sentence of the course with its readings; [mark] is set apart in [markColor] (colour only).</summary>
    private FrameworkElement Sentence(string markup, double size, Color? color = null, string? mark = null, Color? markColor = null, int weight = 500, bool? room = null) =>
        Furigana.Markup(markup, size, Readings, color, mark, markColor, weight, room);

    /// <summary>Course text: a short line gets its readings, running English stays plain text.</summary>
    private FrameworkElement Rich(string markup, double size, int weight = 500, Color? color = null)
    {
        var plain = Japanese.Plain(markup);
        if (!plain.Any(Japanese.IsJapanese) || !markup.Contains('[') || plain.Length > 70)
            return plain.Any(Japanese.IsJapanese) ? Kit.J(plain, size, weight, color ?? Theme.Ink) : Kit.T(plain, size, weight, color ?? Theme.Ink);
        return Furigana.Markup(markup, size, Readings, color, weight: weight);
    }

    /// <summary>Running text of a page: a little larger than the rest, with room between lines.</summary>
    private FrameworkElement? PageText(string? text, double size = 20, bool quiet = false)
    {
        if (string.IsNullOrWhiteSpace(text)) return null;
        if (quiet) return Kit.T(Japanese.Plain(text), 15, 500, Theme.Muted);
        var body = Rich(text, size, 500);
        if (body is TextBlock block) block.LineHeight = size * 1.45;
        return body;
    }

    /// <summary>A plain card with a small label in amber over its content: one part of a lesson.</summary>
    private static Border LabelCard(string label, params UIElement?[] body)
    {
        var column = new StackPanel { Spacing = 10 };
        column.Children.Add(Kit.Eyebrow(label, Theme.Of(Tint.Grammar)));
        foreach (var part in body) if (part != null) column.Children.Add(part);
        // A part of the page under a hairline, not a box of its own.
        return new Border
        {
            Child = column,
            BorderBrush = Kit.B(Theme.Line),
            BorderThickness = new Thickness(0, 1, 0, 0),
            Padding = new Thickness(0, 16, 0, 8),
        };
    }

    /// <summary>The words of a sentence, each with its reading and meaning.</summary>
    private static UIElement? WordsRow(IReadOnlyList<SentenceWord> words)
    {
        var list = words.Where(w => !string.IsNullOrWhiteSpace(w.W)).DistinctBy(w => w.W).Take(6).ToList();
        if (list.Count == 0) return null;
        var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        foreach (var word in list)
        {
            var row = Kit.Row(8, Kit.J(word.W, 17, 700, Theme.Ink, false));
            if (!string.IsNullOrWhiteSpace(word.R) && word.R != word.W) row.Children.Add(Kit.J(word.R, 13, 500, Theme.Muted, false));
            if (!string.IsNullOrWhiteSpace(word.En)) row.Children.Add(Kit.T(word.En, 13, 700, Theme.Of(Tint.Words), false));
            foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
            wrap.Children.Add(new Border
            {
                Child = row,
                Background = Kit.B(Theme.Soft(Tint.Words)),
                CornerRadius = new CornerRadius(12),
                Padding = new Thickness(11, 7, 11, 7),
            });
        }
        var column = Kit.Column(6, Kit.Eyebrow(list.Count == 1 ? "Word" : "Words", Theme.Of(Tint.Words)), wrap);
        column.Margin = new Thickness(4, 0, 4, 0);
        return column;
    }

    /// <summary>Moves the pieces of a drawn sentence into another wrapping line.</summary>
    private static void Move(FrameworkElement from, WrapPanel to)
    {
        if (from is not WrapPanel source)
        {
            to.Children.Add(from);
            return;
        }
        while (source.Children.Count > 0)
        {
            var child = source.Children[0];
            source.Children.RemoveAt(0);
            to.Children.Add(child);
        }
    }

    /// <summary>
    /// A sentence with a blank (＿＿): the blank is a line in amber; once answered, the choice stands in it
    /// in [fillColor]. A sentence without a blank is drawn as it is.
    /// </summary>
    private FrameworkElement BlankSentence(string markup, double size, string? fill = null, Color? fillColor = null, int weight = 600)
    {
        var parts = GrammarQuiz.Blank().Split(markup);
        if (parts.Length < 2) return Sentence(markup, size, weight: weight);
        var color = fillColor ?? Theme.Of(Tint.Grammar);
        // One height for every piece of the line: room for readings when any of them has one.
        var space = Readings && (parts.Any(Furigana.HasReadings) || Furigana.HasReadings(fill));
        var wrap = new WrapPanel { LineSpacing = 4 };
        for (var i = 0; i < parts.Length; i++)
        {
            if (i > 0)
            {
                var middle = fill != null
                    ? Furigana.Markup(fill, size, Readings, color, weight: weight, room: space)
                    : Kit.J("　", size, weight, color, false);
                middle.HorizontalAlignment = HorizontalAlignment.Center;
                var line = new Border { Height = 3, CornerRadius = new CornerRadius(2), Background = Kit.B(color) };
                var blank = new StackPanel { MinWidth = 56, Margin = new Thickness(4, 0, 4, 0) };
                if (space) blank.Children.Add(Kit.J(" ", size * 0.5, 500, color, false));
                blank.Children.Add(middle);
                blank.Children.Add(line);
                wrap.Children.Add(blank);
            }
            if (parts[i].Length > 0) Move(Sentence(parts[i], size, weight: weight, room: space), wrap);
        }
        return wrap;
    }

    // ---- The lesson

    private static string KindLabel(string kind) => kind switch
    {
        "hook" => "A moment",
        "idea" => "The idea",
        "build" => "How to make it",
        "example" => "Example",
        "contrast" => "Side by side",
        "mistake" => "Watch out",
        "usage" => "When to use it",
        "check" => "Quick check",
        "recap" => "To keep",
        _ => "",
    };

    private void AddLesson(StackPanel page, Turn turn)
    {
        var point = turn.Point;
        // A recap, and a point with no lesson pages, is one page with everything the point teaches.
        if (turn.Recap || point.Lesson.Count == 0)
        {
            page.Children.Add(PointContent(point, turn.Recap ? "One more look" : "New grammar"));
            _actions.Add(Primary(turn.Recap ? "Continue" : "Practise it", Advance));
            return;
        }

        var pages = point.Lesson;
        _page = Math.Clamp(_page, 0, pages.Count - 1);
        var amber = Theme.Of(Tint.Grammar);

        // A narrow window has no list of pages: one segment for each page stands in for it.
        if (!_wide)
        {
            var segments = new List<UIElement>();
            for (var i = 0; i < pages.Count; i++)
                segments.Add(Kit.Bar(i <= _page ? 1 : 0, amber, Theme.Soft(Tint.Grammar), 4));
            page.Children.Add(Kit.Cols(4, segments.ToArray()));
        }

        var view = LessonPageView(pages[_page], point);
        page.Children.Add(view);
        // The page's parts come in one after another, as it is read.
        if (_enter)
            for (var i = 0; i < view.Children.Count; i++) Enter(view.Children[i], i);
        // Back and Next keep their place at the foot of the page.
        if (_page > 0) _actions.Add(Kit.Pill("Back", () => GoPage(-1), null, 48, "←"));
        _actions.Add(_page >= pages.Count - 1
            ? Primary("Practise it", Advance)
            : Kit.Pill("Next", () => GoPage(1), Theme.Block(Tint.Grammar), 48, "Enter", Kit.ArrowIcon));
    }

    private void GoPage(int by)
    {
        _page += by;
        Render(top: true);
    }

    private bool NextPage()
    {
        var turn = Current;
        if (turn == null || turn.Quiz != null || turn.Recap || _page >= turn.Point.Lesson.Count - 1) return false;
        GoPage(1);
        return true;
    }

    private bool PreviousPage()
    {
        var turn = Current;
        if (turn == null || turn.Quiz != null || turn.Recap || _page <= 0) return false;
        GoPage(-1);
        return true;
    }

    /// <summary>One page of the lesson, by its kind.</summary>
    private StackPanel LessonPageView(LessonPage lesson, GrammarPoint point)
    {
        var amber = Theme.Of(Tint.Grammar);
        var column = new StackPanel { Spacing = 18 };
        var label = KindLabel(lesson.Kind);
        var counter = Kit.T($"{_page + 1} / {point.Lesson.Count}", 13.5, 700, Theme.Muted, false);
        counter.VerticalAlignment = VerticalAlignment.Center;
        var heading = Kit.Split(Kit.Eyebrow(label, amber), counter, 16);
        heading.Margin = new Thickness(0, 0, 4, -6);
        column.Children.Add(heading);
        if (!string.IsNullOrWhiteSpace(lesson.Title) && lesson.Kind != "check")
        {
            var title = Rich(lesson.Title!, 30, 700);
            if (title is TextBlock titleText) titleText.LineHeight = 38;
            column.Children.Add(title);
        }

        switch (lesson.Kind)
        {
            case "idea":
                AddIdea(column, lesson, point);
                break;
            case "build":
                AddBuild(column, lesson);
                break;
            case "contrast":
                AddContrast(column, lesson);
                break;
            case "mistake":
                AddMistake(column, lesson);
                break;
            case "check":
                AddCheck(column, lesson);
                break;
            case "recap":
                foreach (var line in lesson.Points) column.Children.Add(RecapLine(line));
                break;
            default:
                // hook, example, usage: the words and a sentence, side by side.
                AddSentencePage(column, lesson);
                break;
        }
        return column;
    }

    private void AddIdea(StackPanel column, LessonPage lesson, GrammarPoint point)
    {
        if (PageText(lesson.Text) is { } text) column.Children.Add(text);
        // The point acted out; where it has no scene, the pattern and what it means, large on the page.
        FrameworkElement? scene = null;
        try
        {
            scene = GrammarScenes.View(S, point, Readings);
        }
        catch (Exception e)
        {
            Log.Write("grammar scene: " + e.Message);
        }
        if (scene != null)
        {
            column.Children.Add(scene);
            return;
        }
        column.Children.Add(Ruled(Kit.Column(4,
            Sentence(point.Pattern, 34, Theme.Of(Tint.Grammar), weight: 700),
            Kit.T(point.Meaning, 18, 600, Theme.Muted)), Theme.Of(Tint.Grammar)));
    }

    private void AddBuild(StackPanel column, LessonPage lesson)
    {
        var amber = Theme.Of(Tint.Grammar);
        if (PageText(lesson.Text) is { } text) column.Children.Add(text);
        // The forms on the way, left to right, the last one the finished form.
        var wrap = new WrapPanel { Spacing = 10, LineSpacing = 12 };
        // Every step keeps one height, and its arrow goes to the next line with it.
        var space = Readings && lesson.Steps.Any(s => Furigana.HasReadings(s.Ja));
        for (var i = 0; i < lesson.Steps.Count; i++)
        {
            var step = lesson.Steps[i];
            var last = i == lesson.Steps.Count - 1;
            var card = Kit.Column(6, Sentence(step.Ja, 28, last ? amber : (Color?)null, weight: 700, room: space));
            if (!string.IsNullOrWhiteSpace(step.Note)) card.Children.Add(Kit.Chip(step.Note, amber));
            // Only the finished form stands on colour; the forms on the way are plain on the page.
            var block = new Border
            {
                Child = card,
                Background = Kit.B(last ? Theme.Soft(Tint.Grammar) : Windows.UI.Color.FromArgb(0, 0, 0, 0)),
                CornerRadius = new CornerRadius(14),
                Padding = last ? new Thickness(16, 10, 16, 12) : new Thickness(0, 10, 0, 12),
            };
            if (i == 0)
            {
                wrap.Children.Add(block);
                continue;
            }
            var arrow = Kit.Icon(Kit.ArrowIcon, 16, amber);
            arrow.VerticalAlignment = VerticalAlignment.Center;
            var pair = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10 };
            pair.Children.Add(arrow);
            pair.Children.Add(block);
            wrap.Children.Add(pair);
        }
        column.Children.Add(wrap);
        if (WordsRow(lesson.Words) is { } words) column.Children.Add(words);
    }

    private void AddContrast(StackPanel column, LessonPage lesson)
    {
        if (PageText(lesson.Text) is { } text) column.Children.Add(text);
        var cards = lesson.Pairs.Select(pair => (UIElement)SentenceCard(pair.Ja, pair.En, pair.Label, pair.Words)).ToArray();
        if (cards.Length is >= 2 and <= 3) column.Children.Add(Kit.Cols(28, cards));
        else foreach (var card in cards) column.Children.Add(card);
    }

    private void AddMistake(StackPanel column, LessonPage lesson)
    {
        if (PageText(lesson.Text) is { } text) column.Children.Add(text);
        var lines = new List<UIElement>();
        if (!string.IsNullOrWhiteSpace(lesson.Wrong)) lines.Add(MarkedLine(lesson.Wrong!, false));
        if (!string.IsNullOrWhiteSpace(lesson.Right)) lines.Add(MarkedLine(lesson.Right!, true));
        if (lines.Count == 2) column.Children.Add(Kit.Cols(28, lines.ToArray()));
        else foreach (var line in lines) column.Children.Add(line);
        if (PageText(lesson.En, quiet: true) is { } en) column.Children.Add(en);
        if (WordsRow(lesson.Words) is { } words) column.Children.Add(words);
    }

    private void AddSentencePage(StackPanel column, LessonPage lesson)
    {
        var text = PageText(lesson.Text);
        var card = string.IsNullOrWhiteSpace(lesson.Ja) ? null : SentenceCard(lesson.Ja!, lesson.En, null, null, 32);
        // An example leads with its sentence; a moment or a use leads with the words about it.
        var sentenceFirst = lesson.Kind == "example";
        if (sentenceFirst && card != null) column.Children.Add(card);
        if (text != null) column.Children.Add(text);
        if (!sentenceFirst && card != null) column.Children.Add(card);
        if (WordsRow(lesson.Words) is { } words) column.Children.Add(words);
    }

    /// <summary>
    /// A sentence set apart by an amber rule, the grammar in amber, its English under it and a button for
    /// the voice. Its words come in one after another when the page is new.
    /// </summary>
    private Grid SentenceCard(string ja, string? en, string? label, IReadOnlyList<SentenceWord>? words, double size = 28)
    {
        var amber = Theme.Of(Tint.Grammar);
        var body = new StackPanel { Spacing = 8 };
        if (label != null)
        {
            var tag = Kit.Chip(label, Theme.Block(Tint.Grammar), true);
            tag.HorizontalAlignment = HorizontalAlignment.Left;
            body.Children.Add(tag);
        }
        var sentence = Sentence(ja, size, null, MarkOf(ja), amber);
        BuildUp(sentence, 260);
        body.Children.Add(sentence);
        if (!string.IsNullOrWhiteSpace(en)) body.Children.Add(Kit.T(en, 15.5, 600, Theme.Muted));
        if (words != null && WordsRow(words) is { } row) body.Children.Add(row);
        return Ruled(body, amber, Kit.Play(ja, amber, 38));
    }

    /// <summary>A sentence marked wrong (red, with a cross) or right (green, with a tick).</summary>
    private Grid MarkedLine(string ja, bool right)
    {
        var color = right ? Theme.Right : Theme.Wrong;
        var mark = Kit.Icon(right ? Kit.CheckIcon : Kit.CloseIcon, 18, color);
        mark.VerticalAlignment = VerticalAlignment.Center;
        var grid = new Grid { ColumnSpacing = 14 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.Children.Add(mark);
        var sentence = Sentence(ja, 24, null, null, null, 600);
        Grid.SetColumn(sentence, 1);
        grid.Children.Add(sentence);
        return Ruled(grid, color);
    }

    private UIElement RecapLine(string text)
    {
        var grid = new Grid { ColumnSpacing = 14 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.Children.Add(new Border
        {
            Width = 8,
            Height = 8,
            CornerRadius = new CornerRadius(4),
            Background = Kit.B(Theme.Of(Tint.Grammar)),
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 11, 0, 0),
        });
        var line = Rich(text, 19, 600);
        if (line is TextBlock words) words.LineHeight = 28;
        Grid.SetColumn(line, 1);
        grid.Children.Add(line);
        return grid;
    }

    private int? CheckPick => _checks.TryGetValue(_page, out var pick) ? pick : null;

    /// <summary>One question to try the idea out, not counted anywhere; the why shows once answered.</summary>
    private void AddCheck(StackPanel column, LessonPage lesson)
    {
        var picked = CheckPick;
        var answered = picked != null;
        if (PageText(lesson.Question) is { } question) column.Children.Add(question);
        if (!string.IsNullOrWhiteSpace(lesson.Ja))
        {
            var fill = answered && lesson.Answer >= 0 && lesson.Answer < lesson.Choices.Count ? lesson.Choices[lesson.Answer] : null;
            var sentence = BlankSentence(lesson.Ja!, 30, fill, answered ? Theme.Right : (Color?)null);
            sentence.Margin = new Thickness(4, 0, 4, 0);
            column.Children.Add(sentence);
        }
        // The sentence's words come before the choices: a new word shouldn't stand in the way of the grammar.
        if (WordsRow(lesson.Words) is { } words) column.Children.Add(words);

        var choices = new List<UIElement>();
        for (var i = 0; i < lesson.Choices.Count; i++)
        {
            var at = i;
            var state = picked == null ? 0 : i == lesson.Answer ? 2 : picked == i ? 3 : 4;
            choices.Add(Kit.Choice(Rich(lesson.Choices[i], 20, 600), state, () => PickCheck(at), Theme.Of(Tint.Grammar),
                Japanese.Plain(lesson.Choices[i]), i < 4 ? (i + 1).ToString() : null));
        }
        if (choices.Count > 0) column.Children.Add(Kit.Tiles(2, 10, choices.ToArray()));

        if (!answered) return;
        if (WhyBlock(lesson.Choices, lesson.Answer, picked, lesson.Reasons, lesson.Why) is { } why)
            column.Children.Add(Ruled(why, lesson.Answer == picked ? Theme.Right : Theme.Wrong));
        if (PageText(lesson.En, quiet: true) is { } en) column.Children.Add(en);
    }

    private void PickCheck(int index)
    {
        var turn = Current;
        if (turn == null || turn.Quiz != null || turn.Recap || _page >= turn.Point.Lesson.Count) return;
        var lesson = turn.Point.Lesson[_page];
        if (lesson.Kind != "check" || CheckPick != null || index < 0 || index >= lesson.Choices.Count) return;
        _checks[_page] = index;
        Render(toEnd: true);
    }

    // ---- A point on one page

    /// <summary>
    /// Everything a point teaches on one page: the pattern and its meaning on a solid block, how it is formed,
    /// how it sounds, the explanation and a note, and the examples beside them.
    /// </summary>
    private UIElement PointContent(GrammarPoint point, string? label)
    {
        var amber = Theme.Of(Tint.Grammar);
        var keys = GrammarKeys(point.Pattern);
        var all = new StackPanel { Spacing = 14 };

        var eyebrow = (point.Level > 0 ? Kit.Level(point.Level) + " · " : "") + (label ?? "grammar point");
        all.Children.Add(Kit.Hero(Theme.Block(Tint.Grammar), "文", Kit.Column(6,
            Kit.Eyebrow(eyebrow),
            Sentence(point.Pattern, 38, Theme.White, weight: 700),
            Kit.T(point.Meaning, 19, 700, Theme.White80)), padding: 26, artSize: 170));

        var left = new StackPanel { Spacing = 14 };
        if (point.Formation.Count > 0)
        {
            var lines = new StackPanel { Spacing = 10 };
            foreach (var line in point.Formation) lines.Children.Add(FormationLine(line));
            left.Children.Add(LabelCard("Formation", lines));
        }
        if (point.Usage is { } usage && (usage.Register.Length > 0 || usage.Line.Length > 0)) left.Children.Add(UsageRow(usage));
        if (!string.IsNullOrWhiteSpace(point.Explanation))
        {
            var text = Rich(point.Explanation, 16, 500);
            if (text is TextBlock block) block.LineHeight = 25;
            left.Children.Add(LabelCard("Explanation", text));
        }
        if (!string.IsNullOrWhiteSpace(point.Notes))
            left.Children.Add(LabelCard("Notes", Rich(point.Notes!, 14.5, 500, Theme.Muted)));

        var right = new StackPanel { Spacing = 14 };
        if (point.Examples.Count > 0)
        {
            var list = new StackPanel { Spacing = 18 };
            foreach (var example in point.Examples)
            {
                var plain = Japanese.Plain(example.Ja);
                var mark = keys.FirstOrDefault(k => plain.Contains(k, StringComparison.Ordinal));
                var body = Kit.Column(4, Sentence(example.Ja, 24, null, mark, amber));
                if (!string.IsNullOrWhiteSpace(example.En)) body.Children.Add(Kit.T(example.En, 14.5, 600, Theme.Muted));
                if (WordsRow(example.Words) is { } words) body.Children.Add(words);
                list.Children.Add(Kit.Split(body, Kit.Play(example.Ja, amber, 38), 12));
            }
            right.Children.Add(LabelCard("Examples", list));
        }

        if (left.Children.Count > 0 && right.Children.Count > 0) all.Children.Add(Kit.Cols(16, left, right));
        else if (left.Children.Count > 0) all.Children.Add(left);
        else if (right.Children.Count > 0) all.Children.Add(right);
        return all;
    }

    /// <summary>One way of forming the point: blocks joined by "+", or the line as it is when it has no "+".</summary>
    private UIElement FormationLine(string line)
    {
        var plain = Japanese.Plain(line);
        if (!plain.Contains('+')) return Rich(line, 17, 600);
        var parts = plain.Split('+').Select(p => p.Trim()).Where(p => p.Length > 0).ToList();
        if (parts.Count < 2) return Rich(line, 17, 600);
        // A note in brackets after the grammar's last words is said beside the blocks.
        string? note = null;
        var last = parts[^1];
        var bracket = last.IndexOf(" (", StringComparison.Ordinal);
        if (bracket > 0 && Japanese.IsJapanese(last[0]))
        {
            note = last[(bracket + 1)..].Trim();
            parts[^1] = last[..bracket].Trim();
        }

        var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        for (var i = 0; i < parts.Count; i++)
        {
            if (i > 0)
            {
                var plus = Kit.T("+", 15, 700, Theme.Faint, false);
                plus.Margin = new Thickness(0, 6, 0, 0);
                wrap.Children.Add(plus);
            }
            // The grammar's own words in solid amber; the slots (Noun, Verb) on a lighter block.
            var japanese = Japanese.IsJapanese(parts[i][0]);
            wrap.Children.Add(new Border
            {
                Child = japanese ? Kit.J(parts[i], 15, 700, Theme.White, false) : Kit.T(parts[i], 14, 700, Theme.Ink, false),
                Background = Kit.B(japanese ? Theme.Block(Tint.Grammar) : Theme.CardHigh),
                CornerRadius = new CornerRadius(10),
                Padding = new Thickness(11, 6, 11, 7),
            });
        }
        if (note != null)
        {
            var text = Kit.Note(note, 13, null, 0);
            text.Margin = new Thickness(4, 6, 0, 0);
            wrap.Children.Add(text);
        }
        return wrap;
    }

    /// <summary>Who says it: the register as a small coloured label and a line on where it is used.</summary>
    private static UIElement UsageRow(GrammarUsage usage)
    {
        var tint = usage.Register.ToLowerInvariant() switch
        {
            "casual" => Tint.Sentences,
            "polite" => Tint.Words,
            "formal" => Tint.Dialogue,
            "written" => Tint.Kanji,
            "literary" => Tint.Skill,
            _ => Tint.Neutral,
        };
        var grid = new Grid { ColumnSpacing = 10, Margin = new Thickness(6, 0, 6, 0) };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        if (usage.Register.Length > 0)
        {
            var chip = Kit.Chip(char.ToUpperInvariant(usage.Register[0]) + usage.Register[1..], Theme.Of(tint));
            chip.VerticalAlignment = VerticalAlignment.Top;
            grid.Children.Add(chip);
        }
        if (usage.Line.Length > 0)
        {
            var line = Kit.Note(usage.Line, 14);
            line.Margin = new Thickness(0, 3, 0, 0);
            Grid.SetColumn(line, 1);
            grid.Children.Add(line);
        }
        return grid;
    }

    // ---- The questions

    private void AddQuiz(StackPanel page, Turn turn)
    {
        var quiz = turn.Quiz!;
        var amber = Theme.Of(Tint.Grammar);

        // What to do, and a look back at the point's lesson without leaving the question.
        var peek = Kit.Pill(_peek ? "Hide lesson" : "See lesson", TogglePeek, null, 38, _peek ? "Esc" : null);
        var head = Kit.Split(Kit.Eyebrow(quiz.IsOrdering ? "Put the parts in order" : "Choose what fits the blank", amber), peek);
        head.Margin = new Thickness(4, 4, 0, 0);
        page.Children.Add(head);
        if (_peek) page.Children.Add(PointContent(turn.Point, null));

        if (quiz.IsOrdering) AddOrdering(page, quiz);
        else AddChoices(page, quiz);

        if (_result is not { } correct) return;
        page.Children.Add(Feedback(turn, quiz, correct));
        _actions.Add(Primary("Next", Advance));
    }

    private void TogglePeek()
    {
        _peek = !_peek;
        Render();
    }

    private void AddChoices(StackPanel page, GrammarQuiz quiz)
    {
        var answered = _result != null;
        var fill = answered && _picked is { } at && at >= 0 && at < quiz.Choices.Count ? quiz.Choices[at] : null;
        Color? verdict = _result == true ? Theme.Right : _result == false ? Theme.Wrong : (Color?)null;
        var sentence = Center(BlankSentence(quiz.Sentence ?? "", 34, fill, verdict, 700));
        page.Children.Add(Kit.Card(sentence, 32, 28));
        if (WordsRow(quiz.Words) is { } words) page.Children.Add(words);

        // The choices as big tiles, two by two.
        var tiles = new List<UIElement>();
        for (var i = 0; i < quiz.Choices.Count; i++)
        {
            var index = i;
            var state = !answered ? 0 : i == quiz.Answer ? 2 : i == _picked ? 3 : 4;
            tiles.Add(Kit.Choice(Rich(quiz.Choices[i], 22, 700), state, () => PickChoice(index), Theme.Of(Tint.Grammar),
                Japanese.Plain(quiz.Choices[i]), i < 4 ? (i + 1).ToString() : null));
        }
        page.Children.Add(Kit.Tiles(2, 10, tiles.ToArray()));
    }

    private bool PickChoice(int index)
    {
        var turn = Current;
        var quiz = turn?.Quiz;
        if (turn == null || quiz == null || quiz.IsOrdering || _result != null || index < 0 || index >= quiz.Choices.Count) return false;
        _picked = index;
        _result = index == quiz.Answer;
        if (!_result.Value && quiz.Choices.Count > 0)
        {
            try
            {
                new MixUpNotebook(S.Store.Phone).Record(turn.Point.Id, turn.Point.Level, quiz.Choices[index], quiz.Choices[quiz.Answer],
                    quiz.Sentence ?? "", quiz.Reason(index), quiz.Why ?? quiz.Reason(quiz.Answer));
            }
            catch (Exception e)
            {
                Log.Write("mix-up: " + e.Message);
            }
        }
        Answered(turn, _result.Value);
        Render(toEnd: true);
        return true;
    }

    private Button Tile(string markup, Color fill, Color ink, Action? onClick, bool room)
    {
        var content = new Border { Child = Sentence(markup, 22, ink, room: room), Padding = new Thickness(14, 6, 14, 8), VerticalAlignment = VerticalAlignment.Center };
        var button = Kit.Press(content, fill, onClick, 14, Japanese.Plain(markup));
        button.MinHeight = 50;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        button.VerticalAlignment = VerticalAlignment.Top;
        return button;
    }

    /// <summary>The question to build the sentence from its parts.</summary>
    private void AddOrdering(StackPanel page, GrammarQuiz quiz)
    {
        var answered = _result != null;
        var amber = Tint.Grammar;
        // The parts keep one height: room for readings when any part has one.
        var space = Readings && quiz.Parts.Any(Furigana.HasReadings);

        // The sentence taking shape: what stands before, the parts placed, what stands after.
        var shape = new StackPanel { Spacing = 12 };
        if (!string.IsNullOrEmpty(quiz.Prefix)) shape.Children.Add(Sentence(quiz.Prefix, 26));
        var slots = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        for (var slot = 0; slot < quiz.Parts.Count; slot++)
        {
            if (slot >= _order.Count)
            {
                slots.Children.Add(new Border { Width = 72, Height = 50, CornerRadius = new CornerRadius(14), Background = Kit.B(Theme.CardHigh) });
                continue;
            }
            var part = _order[slot];
            // Once answered, a part is green where it belongs and red where it does not.
            var fill = !answered ? Theme.Block(amber) : part == slot ? Theme.Right : Theme.Wrong;
            Action? click = null;
            if (!answered)
                click = () =>
                {
                    _order.Remove(part);
                    Render();
                };
            slots.Children.Add(Tile(quiz.Parts[part], fill, Theme.White, click, space));
        }
        // What stands after the parts follows the last of them on its line, not alone on a line of its own.
        if (!string.IsNullOrEmpty(quiz.Suffix))
        {
            var after = Sentence(quiz.Suffix, 26, room: false);
            after.VerticalAlignment = VerticalAlignment.Bottom;
            after.Margin = new Thickness(0, 0, 0, 8);
            var holder = new Grid { MinHeight = 50 };
            holder.Children.Add(after);
            slots.Children.Add(holder);
        }
        shape.Children.Add(slots);
        page.Children.Add(Kit.Card(shape, 24, 28));

        if (WordsRow(quiz.Words) is { } words) page.Children.Add(words);
        if (answered) return;

        var bank = new WrapPanel { Spacing = 8, LineSpacing = 8, Margin = new Thickness(2, 2, 2, 0) };
        foreach (var index in _bank.Where(i => !_order.Contains(i)))
        {
            var at = index;
            bank.Children.Add(Tile(quiz.Parts[at], Theme.Soft(amber), Theme.Ink, () =>
            {
                _order.Add(at);
                Render();
            }, space));
        }
        page.Children.Add(bank);

        var ready = _order.Count == quiz.Parts.Count;
        _actions.Add(ready
            ? Kit.Pill("Check", CheckOrder, Theme.Block(amber), 48, "Enter")
            : Kit.Pill("Check", null, null, 48));
    }

    private void CheckOrder()
    {
        var turn = Current;
        var quiz = turn?.Quiz;
        if (turn == null || quiz == null || !quiz.IsOrdering || _result != null || _order.Count != quiz.Parts.Count) return;
        _result = _order.SequenceEqual(Enumerable.Range(0, quiz.Parts.Count));
        Answered(turn, _result.Value);
        Render(toEnd: true);
    }

    /// <summary>What followed the answer: right or not quite, the sentence whole with its English, where it comes from and why.</summary>
    private UIElement Feedback(Turn turn, GrammarQuiz quiz, bool correct)
    {
        var color = correct ? Theme.Right : Theme.Wrong;
        var complete = quiz.Complete();
        var title = Kit.Row(8, Kit.Icon(correct ? Kit.CheckIcon : Kit.CloseIcon, 18, color), Kit.T(correct ? "Right" : "Not quite", 20, 700, color, false));
        foreach (var child in title.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;

        var body = new StackPanel { Spacing = 10 };
        body.Children.Add(Kit.Split(title, Kit.Play(complete, Theme.Of(Tint.Grammar), 40)));
        body.Children.Add(Sentence(complete, 26, weight: 600));
        if (!string.IsNullOrWhiteSpace(quiz.En)) body.Children.Add(Kit.T(quiz.En, 16, 500, Theme.Ink));
        var point = turn.Point;
        var source = (point.Level > 0 ? Kit.Level(point.Level) + " · " : "") + Japanese.Plain(point.Pattern) + " · " + point.Meaning;
        body.Children.Add(Kit.T(source, 14, 600, Theme.Muted));
        if (WhyBlock(quiz.Choices, quiz.Answer, _picked, quiz.Reasons, quiz.Why) is { } why)
        {
            ((FrameworkElement)why).Margin = new Thickness(0, 6, 0, 0);
            body.Children.Add(why);
        }
        return Kit.TintCard(body, color, 22, 24);
    }

    /// <summary>Why an answer is right and, when the pick was wrong, why that one does not fit.</summary>
    private static UIElement? WhyBlock(IReadOnlyList<string> choices, int answer, int? picked, IReadOnlyList<string> reasons, string? why)
    {
        string? Reason(int index) =>
            index >= 0 && index < reasons.Count && !string.IsNullOrWhiteSpace(reasons[index]) ? reasons[index] : null;
        var right = !string.IsNullOrWhiteSpace(why) ? why : Reason(answer);
        var wrong = picked is { } p && p != answer ? Reason(p) : null;
        if (right == null && wrong == null) return null;

        // A short choice is named (Why not どの); a long one, a sentence, is not repeated.
        string Named(int index, string fallback)
        {
            var name = index >= 0 && index < choices.Count ? Japanese.Plain(choices[index]) : "";
            return name.Length is > 0 and <= 10 ? name : fallback;
        }

        var column = new StackPanel { Spacing = 10 };
        if (wrong != null && picked is { } q) column.Children.Add(WhyLine($"Why not {Named(q, "your answer")}", wrong, Theme.Wrong));
        if (right != null) column.Children.Add(WhyLine(choices.Count == 0 ? "Why" : $"Why {Named(answer, "this answer")}", right, Theme.Right));
        return column;
    }

    private static UIElement WhyLine(string label, string text, Color color) =>
        Kit.Column(2, Kit.T(label, 14, 700, color), Kit.T(Japanese.Plain(text), 15, 500, Theme.Ink));

    // ---- Nothing to ask, and the end

    private void AddNothing(StackPanel page)
    {
        page.Children.Add(Kit.Header("Grammar", "文", null, null, Main.Back));
        var words = Kit.Column(8,
            Kit.Eyebrow("Grammar"),
            Kit.T("Nothing to study right now", 30, 700, Theme.White),
            Kit.T("Today's new grammar points are done. The grammar list in the Library lets you read ahead.", 17, 600, Theme.White80),
            Kit.HeroPill("Back", Main.Back, "Enter"));
        ((FrameworkElement)words.Children[words.Children.Count - 1]).Margin = new Thickness(0, 12, 0, 0);
        page.Children.Add(Kit.Hero(Theme.Block(Tint.Grammar), "文", words, artSize: 200));
    }

    private void AddFinish(StackPanel page)
    {
        page.Children.Add(Kit.Header("Grammar", "文", null, null, Main.Back));
        var words = Kit.Column(8,
            Kit.Eyebrow("Grammar"),
            Kit.T("Session done", 34, 700, Theme.White),
            Kit.T($"{_pointsRight} of {_pointsDone} points right first time.", 18, 600, Theme.White80),
            Kit.HeroPill("Back", Main.Back, "Enter"));
        ((FrameworkElement)words.Children[words.Children.Count - 1]).Margin = new Thickness(0, 12, 0, 0);
        page.Children.Add(Kit.Hero(Theme.Block(Tint.Sentences), "済", words, artSize: 200));

        // Each point of the session with how its questions went.
        var rows = new List<UIElement>();
        foreach (var point in _points)
        {
            var value = _scores.TryGetValue(point.Id, out var score) ? $"{score.Right}/{score.Total}" : null;
            rows.Add(Kit.ListRow("文", Japanese.Plain(point.Pattern), point.Meaning, Theme.Block(Tint.Grammar), value));
        }
        if (rows.Count > 0) page.Children.Add(Kit.ListGroup(rows.ToArray()));
    }

    // ---- Keys

    /// <summary>1 to 4: picks a choice, in a question or on a quick check page.</summary>
    private bool Choose(int index)
    {
        var turn = Current;
        if (turn == null) return false;
        if (turn.Quiz != null) return PickChoice(index);
        if (turn.Recap || turn.Point.Lesson.Count == 0 || _page >= turn.Point.Lesson.Count) return false;
        var lesson = turn.Point.Lesson[_page];
        if (lesson.Kind != "check" || CheckPick != null || index >= lesson.Choices.Count) return false;
        PickCheck(index);
        return true;
    }

    /// <summary>Backspace takes the last placed part back.</summary>
    private bool TakeLastBack()
    {
        if (Current?.Quiz is not { IsOrdering: true } || _result != null || _order.Count == 0) return false;
        _order.RemoveAt(_order.Count - 1);
        Render();
        return true;
    }

    /// <summary>Enter or Space, unless a button has the focus and is pressed by it.</summary>
    private bool Go()
    {
        if (!_dealt || ButtonFocused) return false;
        var turn = Current;
        if (turn == null)
        {
            Main.Back();
            return true;
        }
        if (turn.Quiz == null)
        {
            if (!turn.Recap && turn.Point.Lesson.Count > 0 && _page < turn.Point.Lesson.Count - 1) GoPage(1);
            else Advance();
            return true;
        }
        if (_result != null)
        {
            Advance();
            return true;
        }
        if (turn.Quiz.IsOrdering && _order.Count == turn.Quiz.Parts.Count)
        {
            CheckOrder();
            return true;
        }
        return false;
    }
}
