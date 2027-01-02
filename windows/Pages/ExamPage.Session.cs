using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>The test being taken: the question in the middle, the questions at the side, the clock on top, a bar below.</summary>
public sealed partial class ExamPage
{
    private const double RailWidth = 272;

    private UIElement Session()
    {
        var q = Question;
        var layout = new Grid();
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(RailWidth) });

        var column = new Grid();
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.RowDefinitions.Add(new RowDefinition());
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.Children.Add(TopBar(q));

        var holder = new Grid { MaxWidth = 860, Padding = new Thickness(40, 8, 40, 24) };
        holder.Children.Add(QuestionView(q));
        var scroll = new ScrollViewer
        {
            Content = holder,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
        };
        Grid.SetRow(scroll, 1);
        column.Children.Add(scroll);

        var footer = Footer();
        footer.MaxWidth = 780;
        var bar = new Border { Child = footer, Padding = new Thickness(40, 12, 40, 20) };
        Grid.SetRow(bar, 2);
        column.Children.Add(bar);

        layout.Children.Add(column);
        var rail = Rail();
        Grid.SetColumn(rail, 1);
        layout.Children.Add(rail);
        return layout;
    }

    // ---- The top of the page

    private Grid TopBar(ExamQuestion q)
    {
        var exam = _exam!;
        var tint = q.Section.Tint();
        var answered = AnsweredCount();
        var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(40, 44, 40, 14), MaxWidth = 780 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(Kit.IconButton(Kit.BackIcon, AskLeave, "Leave the test"));

        var tile = Kit.GlyphTile(q.Section.Glyph(), Theme.Block(tint), 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);

        var position = $"Question {_current + 1} of {exam.Questions.Count} · {answered} answered";
        var name = Kit.Row(10, Kit.T(q.Section.Label(), 17, 700, wrap: false), Kit.J(q.Section.Japanese(), 14, 700, Theme.Of(tint), wrap: false));
        foreach (var child in name.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        var words = Kit.Column(5, name, Kit.Note(position, 12.5), Kit.Bar((double)answered / exam.Questions.Count, Theme.Block(tint), height: 6));
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);

        var right = Kit.Row(14);
        if (HasJapanese(q)) right.Children.Add(Kit.FuriganaChip(_furigana, () => { _furigana = !_furigana; Render(); }, Theme.Of(tint)));
        if (exam.Config.Minutes != null)
        {
            var left = Left();
            _clockText = Kit.T(Clock(left), 24, 700, left <= 300 ? Theme.Wrong : Theme.Ink, wrap: false, tracking: -0.4);
            _clockText.FontFamily = Kit.Bold;
            right.Children.Add(_clockText);
        }
        foreach (var child in right.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(right, 3);
        grid.Children.Add(right);
        return grid;
    }

    private static bool HasJapanese(ExamQuestion q) =>
        Furigana.HasReadings(q.Prompt) || Furigana.HasReadings(q.Passage?.Text) || q.Choices.Any(Furigana.HasReadings) || q.Parts.Any(Furigana.HasReadings);

    private int AnsweredCount() => _exam!.Questions.Count(q => _answers.TryGetValue(q.Id, out var a) && a.Count > 0);

    // ---- The bar below

    private FrameworkElement Footer()
    {
        var exam = _exam!;
        if (_confirm == "leave")
            return ConfirmBar("Leave the test?",
                "Save and leave keeps your answers: carry on from Practice. The clock keeps running while you are away, as it would in the real test.",
                ("Keep going", () => { _confirm = null; Render(); PlayWhenShown(); }, null),
                ("Discard the test", Discard, Theme.Wrong),
                ("Save and leave", SaveAndLeave, Theme.AccentBlock));
        if (_confirm == "finish")
        {
            var unanswered = exam.Questions.Count - AnsweredCount();
            var flagged = _flagged.Count;
            var text = (unanswered == 0 ? "Every question is answered. " : $"{unanswered} not answered yet; they count as wrong. ")
                + (flagged > 0 ? $"{Kit.Count(flagged, "question")} flagged. " : "")
                + "You can't change answers after this.";
            return ConfirmBar("Finish the test?", text,
                ("Go back", () => { _confirm = null; Render(); PlayWhenShown(); }, null),
                ("Finish and see my score", () => Finish(timedOut: false), Theme.AccentBlock));
        }

        var q = Question;
        var last = _current >= exam.Questions.Count - 1;
        var flaggedNow = _flagged.Contains(q.Id);
        var hints = new WrapPanel { Spacing = 16, LineSpacing = 4, VerticalAlignment = VerticalAlignment.Center };
        foreach (var (key, what) in new[] { ("1 2 3 4", "answer"), ("← →", "move"), ("F", "flag"), ("Enter", "next") })
        {
            var hint = Kit.Row(6, Kit.Key(key), Kit.Note(what, 12.5));
            foreach (var child in hint.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
            hints.Children.Add(hint);
        }

        var back = Kit.Pill("Back", () => GoTo(_current - 1), height: 48);
        back.IsEnabled = _current > 0;
        var flag = Kit.Pill(flaggedNow ? "Flagged" : "Flag", () => ToggleFlag(), flaggedNow ? Theme.Block(Tint.Grammar) : null, 48, "F");
        var next = Kit.Main(last ? "Finish" : "Next", Next, "Enter", 48);
        var actions = Kit.Row(10, back, flag, next);
        actions.HorizontalAlignment = HorizontalAlignment.Right;
        return Kit.Split(hints, actions, 20);
    }

    private static FrameworkElement ConfirmBar(string title, string text, params (string Label, Action Click, Color? Color)[] buttons)
    {
        var row = Kit.Row(10);
        foreach (var (label, click, color) in buttons) row.Children.Add(Kit.Pill(label, click, color, 44));
        row.HorizontalAlignment = HorizontalAlignment.Right;
        var body = Kit.Column(12, Kit.T(title, 16, 700), Kit.Note(text, 13.5), row);
        return Kit.Card(body, 18);
    }

    // ---- The list of questions at the side

    private Border Rail()
    {
        var exam = _exam!;
        var answered = AnsweredCount();
        var panel = new StackPanel();
        panel.Children.Add(Kit.Eyebrow("Questions", Theme.Faint));
        var figures = Kit.Tiles(3, 10,
            Kit.Figure(answered.ToString(), "Answered", Theme.Of(Tint.Sentences), size: 26),
            Kit.Figure((exam.Questions.Count - answered).ToString(), "Left", Theme.Muted, size: 26),
            Kit.Figure(_flagged.Count.ToString(), "Flagged", Theme.Of(Tint.Grammar), size: 26));
        figures.Margin = new Thickness(0, 12, 0, 6);
        panel.Children.Add(figures);

        foreach (var section in ExamSections.All)
        {
            var indices = Enumerable.Range(0, exam.Questions.Count).Where(i => exam.Questions[i].Section == section).ToList();
            if (indices.Count == 0) continue;
            var done = indices.Count(i => _answers.TryGetValue(exam.Questions[i].Id, out var a) && a.Count > 0);
            var head = Kit.Split(
                Kit.Row(8, Kit.T(section.Label(), 13.5, 700, Theme.Of(section.Tint()), wrap: false), Kit.J(section.Japanese(), 12, 600, Theme.Faint, wrap: false)),
                Kit.T($"{done}/{indices.Count}", 12.5, 600, Theme.Muted, wrap: false));
            head.Margin = new Thickness(0, 16, 0, 8);
            panel.Children.Add(head);
            var squares = new WrapPanel { Spacing = 6, LineSpacing = 6 };
            foreach (var i in indices) squares.Children.Add(Square(i));
            panel.Children.Add(squares);
        }

        var keys = Kit.Eyebrow("Keys", Theme.Faint);
        keys.Margin = new Thickness(0, 26, 0, 10);
        panel.Children.Add(keys);
        var list = new List<(string Key, string What)>
        {
            ("1 2 3 4", "Pick an answer; again to clear it"),
            ("← →", "Previous or next question"),
            ("F", "Flag to check later"),
            ("Enter", "Next, or finish at the end"),
            ("Del", "Clear the answer"),
        };
        if (Question.Audio != null) list.Add(("P", "Play the recording"));
        list.Add(("Esc", "Leave the test"));
        foreach (var (key, what) in list)
        {
            var row = new Grid { ColumnSpacing = 10, Margin = new Thickness(0, 0, 0, 8) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(66) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(Kit.Key(key));
            var text = Kit.Note(what, 12.5);
            text.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }

        var scroll = new ScrollViewer { Content = panel, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        return new Border { Child = scroll, Padding = new Thickness(24, 56, 20, 0), Background = Kit.B(Theme.Side) };
    }

    /// <summary>One question as a numbered square: filled in its part's colour once answered, ringed when it is the one shown, dotted when flagged.</summary>
    private Button Square(int index)
    {
        var q = _exam!.Questions[index];
        var answered = _answers.TryGetValue(q.Id, out var a) && a.Count > 0;
        var here = index == _current;
        var label = Kit.T((index + 1).ToString(), 12.5, 700, answered ? Theme.White : Theme.Muted, wrap: false);
        label.HorizontalAlignment = HorizontalAlignment.Center;
        label.VerticalAlignment = VerticalAlignment.Center;
        var grid = new Grid();
        grid.Children.Add(label);
        if (_flagged.Contains(q.Id))
            grid.Children.Add(new Ellipse
            {
                Width = 8, Height = 8, Fill = Kit.B(Theme.Due),
                HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(0, 3, 3, 0), IsHitTestVisible = false,
            });
        var button = Kit.Press(grid, answered ? Theme.Block(q.Section.Tint()) : Theme.CardHigh, () => GoTo(index), 8,
            $"Question {index + 1}" + (answered ? ", answered" : "") + (_flagged.Contains(q.Id) ? ", flagged" : ""));
        button.Width = 34;
        button.Height = 34;
        if (here)
        {
            button.BorderThickness = new Thickness(2);
            var ring = Kit.B(Theme.Ink);
            foreach (var resource in new[] { "ButtonBorderBrush", "ButtonBorderBrushPointerOver", "ButtonBorderBrushPressed", "ButtonBorderBrushDisabled" })
                button.Resources[resource] = ring;
            button.BorderBrush = ring;
        }
        return button;
    }

    // ---- The question

    /// <summary>Japanese text: course markup shows its readings when the Furigana chip is on; plain text stays plain.</summary>
    private FrameworkElement Jp(string text, double size, int weight = 500, Color? color = null) =>
        text.Contains('[') ? Furigana.Markup(text, size, _furigana, color, weight: weight) : Kit.J(text, size, weight, color);

    /// <summary>A passage, a line at a time.</summary>
    private FrameworkElement Lines(string text, double size, Color? color = null)
    {
        var column = new StackPanel { Spacing = 6 };
        foreach (var line in text.Split('\n'))
        {
            if (line.Trim().Length == 0) column.Children.Add(Kit.Gap(6));
            else column.Children.Add(Jp(line, size, 500, color));
        }
        return column;
    }

    private UIElement QuestionView(ExamQuestion q)
    {
        var tint = q.Section.Tint();
        var color = Theme.Of(tint);
        var page = new StackPanel { Spacing = 16 };
        page.Children.Add(Kit.Row(10, Kit.Chip(q.Section.Japanese(), Theme.Block(tint), solid: true), Kit.T(q.Kind.Instruction(), 14.5, 600, Theme.Muted)));

        // A notice comes after its question, as in the real 情報検索: you search it for what is asked.
        var notice = q.Passage is { Kind: "notice" } n ? n : null;
        if (q.Passage is { } passage && notice == null)
        {
            var text = Kit.Column(10, Jp(passage.Title, 17, 700), Lines(passage.Text, 19));
            page.Children.Add(Kit.Card(text, 22));
        }

        if (q.Audio != null)
        {
            _playerHost = new Border { Child = Player(q) };
            page.Children.Add(_playerHost);
        }

        if (!string.IsNullOrWhiteSpace(q.Prompt))
        {
            if (!q.PromptIsJapanese)
                page.Children.Add(Kit.T(q.Prompt, 26, 700));
            else if (Japanese.Plain(q.Prompt).Length <= 8 && q.Passage == null && q.Audio == null)
            {
                var big = Kit.J(Japanese.Plain(q.Prompt), 46, 500, Theme.White, wrap: false);
                big.HorizontalAlignment = HorizontalAlignment.Center;
                page.Children.Add(new Border
                {
                    Child = big, Background = Kit.B(Theme.Block(tint)), CornerRadius = new CornerRadius(Kit.PanelCorner),
                    Padding = new Thickness(20, 26, 20, 26),
                });
            }
            else page.Children.Add(Kit.Card(Jp(q.Prompt, 24, 500), 20));
        }

        if (notice != null) page.Children.Add(Kit.Card(Lines(notice.Text, 18), 20));

        if (q.IsOrdering) page.Children.Add(OrderingView(q, color));
        else
        {
            var response = _answers.GetValueOrDefault(q.Id);
            var choices = new StackPanel { Spacing = 8 };
            for (var i = 0; i < q.Choices.Count; i++)
            {
                var at = i;
                var picked = response is { Count: 1 } && response[0] == i;
                choices.Children.Add(Kit.Choice(ChoiceContent(q, i), picked ? 1 : 0, () => Pick(q, at), color, $"Answer {i + 1}", i < 9 ? (i + 1).ToString() : null));
            }
            page.Children.Add(choices);
        }

        if (_answers.TryGetValue(q.Id, out var given) && given.Count > 0)
        {
            var clear = Kit.Pill("Clear answer", () => Answer(q, null), height: 36, hint: "Del");
            page.Children.Add(clear);
        }
        return page;
    }

    private FrameworkElement ChoiceContent(ExamQuestion q, int index)
    {
        var text = q.Choices[index];
        if (q.ChoicesSpoken)
        {
            // Heard, not read: only its number is shown, as on the real answer sheet.
            return Kit.T($"Answer {index + 1}", 17, 600, wrap: false);
        }
        if (q.ChoicesAreJapanese) return Jp(text, 20);
        return Kit.T(text.Length > 0 ? char.ToUpperInvariant(text[0]) + text[1..] : text, 16, 600);
    }

    // ---- Putting parts in order

    /// <summary>The parts of an ordering question, shuffled the same way each time the question is drawn and never already in order.</summary>
    private List<int> PartOrder(ExamQuestion q)
    {
        var seed = (int)(_startedAt % 1_000_003);
        foreach (var c in q.Id) seed = seed * 31 + c;
        var random = new Random(seed);
        var inOrder = Enumerable.Range(0, q.Parts.Count).ToList();
        var list = inOrder.ToList();
        for (var tries = 0; tries < 10; tries++)
        {
            for (var i = list.Count - 1; i > 0; i--)
            {
                var j = random.Next(i + 1);
                (list[i], list[j]) = (list[j], list[i]);
            }
            if (!list.SequenceEqual(inOrder)) break;
        }
        if (list.Count > 1 && list.SequenceEqual(inOrder)) list.Reverse();
        return list;
    }

    private UIElement OrderingView(ExamQuestion q, Color color)
    {
        var order = _answers.GetValueOrDefault(q.Id) ?? [];
        var stack = new StackPanel { Spacing = 14 };

        var sentence = new StackPanel { Spacing = 10 };
        if (!string.IsNullOrEmpty(q.Prefix)) sentence.Children.Add(Jp(q.Prefix, 22));
        var slots = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        for (var slot = 0; slot < q.Parts.Count; slot++)
        {
            var part = slot < order.Count ? order[slot] : (int?)null;
            var content = part is { } p ? Jp(q.Parts[p], 20) : Kit.J("　　　", 20);
            var button = Kit.Press(Pad(content), Theme.CardHigh, part is { } taken ? () => Answer(q, order.Where(o => o != taken).ToList()) : null, 10, part == null ? "Empty place" : "Take back");
            slots.Children.Add(button);
        }
        sentence.Children.Add(slots);
        if (!string.IsNullOrEmpty(q.Suffix)) sentence.Children.Add(Jp(q.Suffix, 22));
        stack.Children.Add(Kit.Card(sentence, 20));

        var free = PartOrder(q).Where(p => !order.Contains(p)).ToList();
        var pool = new WrapPanel { Spacing = 8, LineSpacing = 8 };
        for (var i = 0; i < free.Count; i++)
        {
            var part = free[i];
            var key = Kit.Key((i + 1).ToString());
            key.VerticalAlignment = VerticalAlignment.Center;
            var row = Kit.Row(10, key, Jp(q.Parts[part], 20));
            pool.Children.Add(Kit.Press(Pad(row), Theme.Soft(color), () => Answer(q, [.. order, part]), 10, q.Parts[part]));
        }
        stack.Children.Add(pool);
        stack.Children.Add(Kit.Note("Pick the parts in the order of the sentence. Pick a placed part to take it back.", 12.5));
        return stack;
    }

    private static FrameworkElement Pad(FrameworkElement content)
    {
        content.Margin = new Thickness(16, 11, 16, 11);
        content.VerticalAlignment = VerticalAlignment.Center;
        return content;
    }

    // ---- The recording

    /// <summary>
    /// A listening question's recording. It starts by itself and plays once, as in the JLPT. What is said is shown
    /// in the answer review, never here.
    /// </summary>
    private UIElement Player(ExamQuestion q)
    {
        var color = Theme.Block(Tint.Dialogue);
        var speak = q.Audio!.ToSpeak(_exam!.Config.LevelNumber);
        var playing = speak.Same(Speaker.Speaking);
        var left = PlaysLeft(q);
        var can = Speaker.Available && !playing && left > 0;
        var mark = Kit.Icon(playing ? "\uE767" : Kit.PlayIcon, 22, can || playing ? Theme.White : Theme.Muted);
        mark.HorizontalAlignment = HorizontalAlignment.Center;
        mark.VerticalAlignment = VerticalAlignment.Center;
        var button = Kit.Press(mark, can || playing ? color : Theme.CardHigh, can ? Play : null, 32, can ? "Play the recording" : "Recording");
        button.Width = 64;
        button.Height = 64;
        var title = playing ? "Listening…" : left == 0 ? "Played" : "Play";
        var detail = !Speaker.Available ? "This PC has no Japanese voice, so the recording can't be played."
            : "Each recording plays once, as in the JLPT";
        var words = Kit.Column(2, Kit.T(title, 18, 700), Kit.Note(detail, 13));
        words.VerticalAlignment = VerticalAlignment.Center;
        return Kit.Card(Kit.Row(18, button, words), 20);
    }
}
