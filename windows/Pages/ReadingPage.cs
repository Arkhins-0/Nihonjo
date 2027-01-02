using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// A reading passage on a desktop: the passage on the left, its questions on the right, each column
/// scrolling on its own, and a fixed bar below for checking and leaving. Keys 1 to 8 pick a choice for the
/// question marked at the left (it moves to the next unanswered one by itself; Up and Down move it), Enter
/// checks the answers once all are given and leaves once they are checked. The score is kept the phone's
/// way, so a passage read here is read on the phone too.
/// </summary>
public sealed partial class ReadingPage : PageBase
{
    private readonly string _id;
    private ReadingPassage? _passage;
    private ReadingCourse? _reading;
    private int?[] _answers = [];
    private bool _checked;
    private bool _furigana = true;
    private bool _translation;
    private int _active;
    private int _best;
    private List<ReadingVocab> _newWords = [];

    private readonly ScrollViewer _left = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
    private readonly ScrollViewer _right = new() { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
    private readonly Border _topHost = new();
    private readonly Border _barHost = new();
    private readonly List<Border> _lines = [];
    private SpeakText? _readAloud;

    /// <summary>Holds the keyboard focus, so the number keys and Enter never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    public ReadingPage(MainWindow main, string passageId) : base(main)
    {
        _id = passageId;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Enter, Primary);
        OnKey(VirtualKey.Up, () => Move(-1));
        OnKey(VirtualKey.Down, () => Move(1));
        OnKey(VirtualKey.T, ToggleTranslation);
        OnKey(VirtualKey.F, ToggleFurigana);
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5, VirtualKey.Number6, VirtualKey.Number7, VirtualKey.Number8 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4, VirtualKey.NumberPad5, VirtualKey.NumberPad6, VirtualKey.NumberPad7, VirtualKey.NumberPad8 };
        for (var i = 0; i < top.Length; i++)
        {
            var choice = i;
            OnKey(top[i], () => PickActive(choice));
            OnKey(pad[i], () => PickActive(choice));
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

    private static Color Green => Theme.Of(Tint.Sentences);

    private static Color GreenBlock => Theme.Block(Tint.Sentences);

    private bool Readings => _furigana && S.Store.Readings;

    public override void Shown(object? arg)
    {
        _reading ??= new ReadingCourse(S);
        if (_passage == null)
        {
            _passage = _reading.Find(_id);
            if (_passage != null)
            {
                _answers = new int?[_passage.Questions.Count];
                try
                {
                    _newWords = _reading.NewWords([_passage]).GetValueOrDefault(_passage.Id) ?? [];
                }
                catch (Exception e)
                {
                    Log.Write("reading new words: " + e.Message);
                }
            }
        }
        Speaker.Changed -= OnSpeech;
        Speaker.Changed += OnSpeech;
        Build();
    }

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Changed -= OnSpeech;
        Speaker.Stop();
    }

    // ---- What the keys do

    private void Primary()
    {
        if (_passage == null) return;
        if (_checked) Main.Back();
        else Check();
    }

    private void PickActive(int choice)
    {
        if (_checked || _passage == null || _active >= _passage.Questions.Count) return;
        Pick(_active, choice);
    }

    private void Pick(int question, int choice)
    {
        if (_checked || _passage == null || choice >= _passage.Questions[question].Choices.Count) return;
        _answers[question] = choice;
        _active = question;
        // On to the next question still waiting for an answer.
        for (var step = 1; step < _answers.Length; step++)
        {
            var next = (question + step) % _answers.Length;
            if (_answers[next] == null)
            {
                _active = next;
                break;
            }
        }
        DrawRight();
        DrawBar();
        TakeFocus();
    }

    private void Move(int by)
    {
        if (_checked || _passage == null || _answers.Length == 0) return;
        _active = Math.Clamp(_active + by, 0, _answers.Length - 1);
        DrawRight();
    }

    private void Check()
    {
        if (_passage == null || _checked || _answers.Any(a => a == null)) return;
        _checked = true;
        var correct = Correct;
        try
        {
            _reading!.SaveScore(_passage.Id, correct);
            _best = _reading.Scores().GetValueOrDefault(_passage.Id, correct);
        }
        catch (Exception e)
        {
            Log.Write("reading score: " + e.Message);
            _best = correct;
        }
        DrawRight(top: true);
        DrawBar();
        TakeFocus();
    }

    private int Correct => _passage == null ? 0 : _passage.Questions.Where((q, i) => _answers[i] == q.Answer).Count();

    private void ToggleFurigana()
    {
        _furigana = !_furigana;
        Build();
    }

    private void ToggleTranslation()
    {
        if (!_checked) return;
        _translation = !_translation;
        DrawLeft();
        DrawBar();
    }

    private void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    // ---- The page

    /// <summary>The whole page again (first time, or the furigana switch changed), keeping where the columns were scrolled to.</summary>
    private void Build()
    {
        if (_passage == null)
        {
            _anchor.Content = Missing();
            return;
        }
        var leftAt = _left.VerticalOffset;
        var rightAt = _right.VerticalOffset;
        var layout = new Grid();
        layout.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        layout.RowDefinitions.Add(new RowDefinition());
        layout.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        _topHost.Child = TopBar();
        layout.Children.Add(_topHost);

        _left.Padding = new Thickness(0, 6, 22, 24);
        _right.Padding = new Thickness(0, 6, 22, 24);
        DrawLeft();
        DrawRight();
        var body = Kit.Cols(28, [1.15, 1], _left, _right);
        body.Margin = new Thickness(40, 0, 18, 0);
        body.MaxWidth = 1240;
        Grid.SetRow(body, 1);
        layout.Children.Add(body);

        DrawBar();
        Grid.SetRow(_barHost, 2);
        layout.Children.Add(_barHost);
        _anchor.Content = layout;
        DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () =>
        {
            _left.ChangeView(null, leftAt, null, true);
            _right.ChangeView(null, rightAt, null, true);
        });
        TakeFocus();
    }

    private UIElement Missing()
    {
        var page = new StackPanel { MaxWidth = 720, Margin = new Thickness(40, 60, 40, 40), Spacing = 14 };
        page.Children.Add(Kit.Header("Reading", "読", null, null, Main.Back));
        page.Children.Add(Kit.Card(Kit.Note("This passage is not in this version.", 15), 24));
        return page;
    }

    private Grid TopBar()
    {
        var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(40, 44, 40, 14), MaxWidth = 1200 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(Kit.IconButton(Kit.BackIcon, Main.Back, "Back"));
        var tile = Kit.GlyphTile(_passage!.Kind == "notice" ? "知" : "読", GreenBlock, 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);
        var chips = Kit.Row(8, Kit.Chip("N" + _passage.Level, Theme.Of(Theme.Level(_passage.Level))),
            Kit.T(ReadingCourse.KindLabel(_passage.Kind), 13.5, 600, Theme.Muted, wrap: false));
        foreach (var child in chips.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Center;
        var words = Kit.Column(3, Kit.T("Reading", 17, 700, lines: 1), chips);
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);
        var chip = Kit.FuriganaChip(_furigana, ToggleFurigana, Green);
        chip.Margin = new Thickness(0);
        chip.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(chip, 3);
        grid.Children.Add(chip);
        return grid;
    }

    // ---- Text pieces

    /// <summary>Course text: a line with readings gets them over its kanji; running English stays plain text.</summary>
    private FrameworkElement Rich(string markup, double size, int weight = 500, Color? color = null)
    {
        var plain = Japanese.Plain(markup);
        if (!plain.Any(Japanese.IsJapanese)) return Kit.T(plain, size, weight, color ?? Theme.Ink);
        if (!markup.Contains('[')) return Kit.J(plain, size, weight, color ?? Theme.Ink);
        return Furigana.Markup(markup, size, Readings, color, weight: weight);
    }

    // ---- The passage (left)

    private void DrawLeft()
    {
        var p = _passage!;
        var page = new StackPanel { Spacing = 16 };
        var title = Rich(p.Title, 30, 700);
        page.Children.Add(title);

        if (_newWords.Count > 0)
        {
            var wrap = new WrapPanel { Spacing = 8, LineSpacing = 8 };
            foreach (var word in _newWords.DistinctBy(w => w.Word))
            {
                var row = Kit.Row(8, Kit.J(word.Word, 16, 700, Theme.Ink, false));
                if (word.Reading != word.Word) row.Children.Add(Kit.J(word.Reading, 12.5, 500, Theme.Muted, false));
                row.Children.Add(Kit.T(word.Meaning, 12.5, 700, Theme.Of(Tint.Words), false));
                foreach (var child in row.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Center;
                wrap.Children.Add(new Border { Child = row, Background = Kit.B(Theme.Soft(Tint.Words)), CornerRadius = new CornerRadius(12), Padding = new Thickness(11, 7, 11, 7) });
            }
            page.Children.Add(Kit.Column(6, Kit.Eyebrow(_newWords.Count == 1 ? "New word" : "New words", Theme.Of(Tint.Words)), wrap));
        }

        var paragraphs = p.Text.Split('\n').Where(t => !string.IsNullOrWhiteSpace(t)).ToList();
        _readAloud = Speech.OfLines(paragraphs.Select(t => ("N", t)).ToList());
        if (Speaker.Available && !_readAloud.IsBlank)
        {
            var player = Kit.Row(12, Kit.Play(_readAloud, GreenBlock, 44), Kit.T("Read aloud", 14.5, 700));
            foreach (var child in player.Children.OfType<FrameworkElement>()) child.VerticalAlignment = VerticalAlignment.Center;
            page.Children.Add(Kit.Card(player, 12, 14));
        }

        _lines.Clear();
        if (p.Kind == "notice")
        {
            page.Children.Add(Kit.Note("In the test, read the questions first, then look for what they need.", 13.5));
            page.Children.Add(Notice(p.Text));
        }
        else
        {
            for (var i = 0; i < paragraphs.Count; i++)
            {
                var text = paragraphs[i];
                FrameworkElement body = Furigana.Markup(text, 21, Readings);
                body.VerticalAlignment = VerticalAlignment.Center;
                UIElement content = body;
                if (paragraphs.Count > 1 && Speaker.Available)
                {
                    var play = Kit.Play(Speech.OfMarkup(text), Theme.Faint, 30);
                    play.VerticalAlignment = VerticalAlignment.Top;
                    content = Kit.Split(body, play, 10);
                }
                var line = new Border { Child = content, CornerRadius = new CornerRadius(10), Padding = new Thickness(8, 6, 8, 6) };
                _lines.Add(line);
                page.Children.Add(line);
            }
        }

        if (_checked && _translation)
        {
            var translation = Kit.Column(6, Kit.Eyebrow("Translation", Green), Kit.T(p.Translation.Replace("\n\n", "\n"), 15, 500, lines: 0));
            page.Children.Add(Kit.TintCard(translation, Green, 16, 14));
        }

        if (p.Vocab.Count > 0)
        {
            page.Children.Add(Kit.Section("Words", "語"));
            var rows = p.Vocab.Select(word =>
            {
                var text = word.Reading == word.Word ? word.Word : $"{word.Word}（{word.Reading}）";
                var name = Kit.J(text, 17, 600, wrap: false);
                var left = Kit.Column(1, name, Kit.Note(word.Meaning, 13));
                return (UIElement?)Kit.Split(left, Speaker.Available ? Kit.Play(Speech.OfWord(word.Reading, word.Word), Theme.Faint, 28) : null, 10);
            }).ToArray();
            page.Children.Add(Kit.ListGroup(rows));
        }

        _left.Content = page;
        OnSpeech();
    }

    /// <summary>Lights the paragraph being read aloud.</summary>
    private void OnSpeech()
    {
        if (_lines.Count == 0) return;
        void Apply()
        {
            var line = _readAloud != null && _readAloud.Same(Speaker.Speaking) ? Speaker.SpeakingLine : null;
            for (var i = 0; i < _lines.Count; i++) _lines[i].Background = line == i ? Kit.B(Theme.Soft(Tint.Sentences)) : null;
        }
        if (DispatcherQueue.HasThreadAccess) Apply();
        else DispatcherQueue.TryEnqueue(Apply);
    }

    // ---- A notice, drawn as the sheet it is

    private sealed record NoticeBlock(string Kind, string Text, List<List<string>>? Rows = null);

    private const char CellSpace = '　';

    private static List<string> Cells(string line) => line.Split(CellSpace).Select(c => c.Trim()).Where(c => c.Length > 0).ToList();

    private static bool IsTableRow(string line) =>
        !line.StartsWith('・') && !line.StartsWith('※') && !line.StartsWith('【') && Cells(line).Count >= 2;

    /// <summary>
    /// A notice's text: the first line is its heading, 【…】 lines label a section, lines whose cells are set
    /// apart by a full-width space are table rows when two or more follow each other, and ・ lines are list rows.
    /// </summary>
    private static List<NoticeBlock> ParseNotice(string text)
    {
        var lines = text.Split('\n').Select(l => l.TrimEnd()).ToList();
        var blocks = new List<NoticeBlock>();
        var index = 0;
        var headed = false;
        while (index < lines.Count)
        {
            var line = lines[index];
            if (string.IsNullOrWhiteSpace(line))
            {
                if (blocks.Count > 0 && blocks[^1].Kind != "gap") blocks.Add(new NoticeBlock("gap", ""));
                index++;
            }
            else if (!headed)
            {
                blocks.Add(new NoticeBlock("heading", line.Trim()));
                headed = true;
                index++;
            }
            else if (line.StartsWith('【'))
            {
                blocks.Add(new NoticeBlock("label", line.Trim()));
                index++;
            }
            else if (IsTableRow(line) && index + 1 < lines.Count && IsTableRow(lines[index + 1]))
            {
                var rows = new List<List<string>>();
                while (index < lines.Count && IsTableRow(lines[index])) rows.Add(Cells(lines[index++]));
                blocks.Add(new NoticeBlock("table", "", rows));
            }
            else if (line.StartsWith('・'))
            {
                blocks.Add(new NoticeBlock("bullet", line[1..].Trim()));
                index++;
            }
            else
            {
                blocks.Add(new NoticeBlock("line", line.Trim()));
                index++;
            }
        }
        while (blocks.Count > 0 && blocks[^1].Kind == "gap") blocks.RemoveAt(blocks.Count - 1);
        return blocks;
    }

    private UIElement Notice(string text)
    {
        var sheet = new StackPanel();
        foreach (var block in ParseNotice(text))
        {
            switch (block.Kind)
            {
                case "heading":
                    sheet.Children.Add(new Border { Child = Rich(block.Text, 19, 700), Background = Kit.B(Theme.Soft(Tint.Sentences)), Padding = new Thickness(16, 12, 16, 12) });
                    break;
                case "label":
                    var label = Rich(block.Text, 16, 700, Green);
                    label.Margin = new Thickness(16, 8, 16, 2);
                    sheet.Children.Add(label);
                    break;
                case "bullet":
                    var row = new Grid { ColumnSpacing = 6, Margin = new Thickness(16, 3, 16, 3) };
                    row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                    row.ColumnDefinitions.Add(new ColumnDefinition());
                    row.Children.Add(Kit.J("・", 16, 500, wrap: false));
                    var item = Rich(block.Text, 16);
                    Grid.SetColumn(item, 1);
                    row.Children.Add(item);
                    sheet.Children.Add(row);
                    break;
                case "line":
                    var plain = Rich(block.Text, 16);
                    plain.Margin = new Thickness(16, 3, 16, 3);
                    sheet.Children.Add(plain);
                    break;
                case "gap":
                    sheet.Children.Add(new Border { Height = 8 });
                    break;
                case "table":
                    sheet.Children.Add(NoticeTable(block.Rows!));
                    break;
            }
        }
        sheet.Children.Add(new Border { Height = 10 });
        return new Border
        {
            Child = sheet,
            Background = Kit.B(Theme.Card),
            BorderBrush = Kit.B(Theme.Line),
            BorderThickness = new Thickness(1.5),
            CornerRadius = new CornerRadius(Kit.PanelCorner),
        };
    }

    /// <summary>A table whose columns are as wide as what they hold; a short row's last cell takes the columns left.</summary>
    private UIElement NoticeTable(List<List<string>> rows)
    {
        var columns = rows.Max(r => r.Count);
        var grid = new Grid { Margin = new Thickness(12, 6, 12, 6) };
        for (var c = 0; c < columns; c++)
        {
            var widest = rows.Where(r => r.Count == columns || c < r.Count - 1).Select(r => Japanese.Plain(r.ElementAtOrDefault(c) ?? "").Length).DefaultIfEmpty(1).Max();
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(Math.Clamp(widest, 2, 16), GridUnitType.Star) });
        }
        var titled = rows.Count > 2 && rows[0].Count == columns && !rows[0][0].Any(char.IsDigit) && !rows[0].Any(c => c.Contains('円'));
        for (var r = 0; r < rows.Count; r++)
        {
            grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            for (var c = 0; c < rows[r].Count; c++)
            {
                var head = titled && r == 0;
                var cell = new Border
                {
                    Child = Rich(rows[r][c], 15, head ? 700 : 500),
                    Padding = new Thickness(8, 7, 8, 7),
                    Background = head ? Kit.B(Theme.Soft(Tint.Sentences)) : null,
                    BorderBrush = Kit.B(Theme.Line),
                    BorderThickness = new Thickness(c > 0 ? 1 : 0, r > 0 ? 1 : 0, 0, 0),
                };
                Grid.SetRow(cell, r);
                Grid.SetColumn(cell, c);
                if (c == rows[r].Count - 1) Grid.SetColumnSpan(cell, columns - c);
                grid.Children.Add(cell);
            }
        }
        return grid;
    }

    // ---- The questions (right)

    private void DrawRight(bool top = false)
    {
        var p = _passage!;
        var offset = top ? 0 : _right.VerticalOffset;
        var page = new StackPanel { Spacing = 20 };
        if (_checked) page.Children.Add(ScoreBlock());
        page.Children.Add(Kit.Eyebrow($"Questions · {p.Questions.Count}", Theme.Faint));
        for (var i = 0; i < p.Questions.Count; i++) page.Children.Add(QuestionBlock(i));
        _right.Content = page;
        // The column keeps where it was scrolled to, once the new questions are laid out.
        DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _right.ChangeView(null, offset, null, true));
    }

    private UIElement QuestionBlock(int index)
    {
        var q = _passage!.Questions[index];
        var picked = _answers[index];
        var active = !_checked && index == _active;
        var stack = new StackPanel { Spacing = 8 };

        var head = new Grid { ColumnSpacing = 12 };
        head.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        head.ColumnDefinitions.Add(new ColumnDefinition());
        var number = Kit.GlyphTile((index + 1).ToString(), GreenBlock, 34);
        number.VerticalAlignment = VerticalAlignment.Top;
        head.Children.Add(number);
        var ask = Rich(q.Question, 19, 600);
        ask.Margin = new Thickness(0, 4, 0, 0);
        Grid.SetColumn(ask, 1);
        head.Children.Add(ask);
        stack.Children.Add(head);

        for (var c = 0; c < q.Choices.Count; c++)
        {
            var at = c;
            var look = !_checked ? (picked == c ? 1 : 0) : c == q.Answer ? 2 : picked == c ? 3 : 4;
            stack.Children.Add(Kit.Choice(Rich(q.Choices[c], 18, 500), look, () => Pick(index, at), Green,
                Japanese.Plain(q.Choices[c]), active ? (c + 1).ToString() : null));
        }
        if (_checked && Why(q, picked) is { } why) stack.Children.Add(why);

        var box = new Border
        {
            Child = stack,
            Padding = new Thickness(12, 4, 0, 6),
            BorderBrush = Kit.B(active ? Green : Color.FromArgb(0, 0, 0, 0)),
            BorderThickness = new Thickness(3, 0, 0, 0),
        };
        box.Tapped += (_, _) =>
        {
            if (_checked || _active == index) return;
            _active = index;
            DrawRight();
        };
        return box;
    }

    /// <summary>Why the answer is right and, when the pick was wrong, why that one does not fit.</summary>
    private static UIElement? Why(ReadingQuestion q, int? picked)
    {
        string? Reason(int i) => i >= 0 && i < q.Reasons.Count && !string.IsNullOrWhiteSpace(q.Reasons[i]) ? q.Reasons[i] : null;
        var right = !string.IsNullOrWhiteSpace(q.Explanation) ? q.Explanation : Reason(q.Answer);
        var wrong = picked is { } p && p != q.Answer ? Reason(p) : null;
        if (right == null && wrong == null) return null;
        string Named(int i, string fallback)
        {
            var name = i >= 0 && i < q.Choices.Count ? Japanese.Plain(q.Choices[i]) : "";
            return name.Length is > 0 and <= 10 ? name : fallback;
        }
        var column = new StackPanel { Spacing = 10, Margin = new Thickness(4, 6, 0, 0) };
        if (wrong != null && picked is { } pick)
            column.Children.Add(Kit.Column(2, Kit.T($"Why not {Named(pick, "your answer")}", 14, 700, Theme.Wrong), Kit.T(Japanese.Plain(wrong), 14.5, 500, Theme.Ink)));
        if (right != null)
            column.Children.Add(Kit.Column(2, Kit.T($"Why {Named(q.Answer, "this answer")}", 14, 700, Theme.Right), Kit.T(Japanese.Plain(right), 14.5, 500, Theme.Ink)));
        return column;
    }

    /// <summary>The result: the score beside a ring of it, and the best so far.</summary>
    private UIElement ScoreBlock()
    {
        var total = _passage!.Questions.Count;
        var correct = Correct;
        var fraction = total == 0 ? 1 : (double)correct / total;
        var centre = Kit.T($"{(int)Math.Round(fraction * 100)}%", 20, 700, Theme.White, wrap: false);
        centre.HorizontalAlignment = HorizontalAlignment.Center;
        var ring = new Ring(fraction, Theme.White, Color.FromArgb(0x3D, 255, 255, 255), 92, 9, centre);
        var words = Kit.Column(4,
            Kit.Eyebrow("Your score"),
            Kit.T($"{correct} of {total} right", 32, 700, Theme.White, tracking: -0.8),
            Kit.T(_best > correct ? $"Your best is {_best} of {total}." : correct == total ? "Every answer right." : "Read it again and try for more.", 14, 600, Theme.White80));
        return Kit.Hero(GreenBlock, "読", Kit.Split(words, ring, 18), padding: 24, artSize: 150);
    }

    // ---- The bar

    private void DrawBar()
    {
        var p = _passage!;
        var answered = _answers.Count(a => a != null);
        string hint;
        var actions = Kit.Row(10);
        if (!_checked)
        {
            hint = answered == _answers.Length
                ? "All answered. Enter checks them."
                : $"{answered} of {_answers.Length} answered · 1 to {Math.Max(2, p.Questions.Select(q => q.Choices.Count).DefaultIfEmpty(2).Max())} pick · Up and Down change question";
            var check = Kit.Pill("Check answers", answered == _answers.Length ? Check : null, GreenBlock, 48, "Enter");
            check.Opacity = answered == _answers.Length ? 1 : 0.45;
            actions.Children.Add(check);
        }
        else
        {
            hint = "Your score is kept. Enter leaves.";
            actions.Children.Add(Kit.Pill(_translation ? "Hide translation" : "Show translation", ToggleTranslation, null, 48, "T"));
            actions.Children.Add(Kit.Pill("Done", Main.Back, GreenBlock, 48, "Enter", Kit.ArrowIcon));
        }
        var text = Kit.Note(hint, 13);
        text.VerticalAlignment = VerticalAlignment.Center;
        _barHost.Child = Kit.Split(text, actions, 16);
        _barHost.Padding = new Thickness(40, 12, 40, 20);
        _barHost.BorderBrush = Kit.B(Theme.Line);
        _barHost.BorderThickness = new Thickness(0, 1, 0, 0);
    }
}
