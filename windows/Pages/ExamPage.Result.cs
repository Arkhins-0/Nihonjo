using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>The intro (level, past tests), the time-up page and the result with its review of every answer.</summary>
public sealed partial class ExamPage
{
    private bool _onlyWrong;

    /// <summary>The questions whose passage is open in the review.</summary>
    private readonly HashSet<string> _open = [];

    // ---- The intro

    private UIElement IntroView()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Mock exam", "模試", "Test what you know", back: Main.Back));
        if (_message != null)
        {
            var note = Kit.SoftNote(_message, Theme.Wrong);
            note.Margin = new Thickness(0, 0, 0, 16);
            page.Children.Add(note);
        }

        var history = ExamRecords.History(S.Store);
        var left = new StackPanel();
        left.Children.Add(Unfinished());
        left.Children.Add(Kit.Section("Pick a level", "級"));
        left.Children.Add(StartPanel());

        var right = new StackPanel();
        right.Children.Add(Predictor(history));
        right.Children.Add(Kit.Section("History", "記録"));
        right.Children.Add(History(history));

        page.Children.Add(Kit.Cols(36, [1.15, 1], left, right));
        return page;
    }

    private UIElement Unfinished()
    {
        var saved = ExamRecords.InProgress(S.Store);
        if (saved == null) return new Border();
        var config = saved.Exam.Config;
        var secondsLeft = saved.SecondsLeft(ExamRecords.Now());
        var clock = config.Minutes == null ? "" : secondsLeft <= 0 ? " · time is up" : $" · {Math.Max(1, secondsLeft / 60)} min left";
        var block = Kit.ColorBlock("続", $"Continue {config.Title}", $"{saved.Answered} of {saved.Exam.Questions.Count} answered{clock}",
            Theme.Block(Theme.Level(config.LevelNumber)), $"{saved.Answered}/{saved.Exam.Questions.Count}", () => Continue(saved), 128);
        var column = new StackPanel { Spacing = 8 };
        column.Children.Add(Kit.Section("Unfinished", "続き"));
        column.Children.Add(block);
        column.Children.Add(Kit.Note("Starting another test asks before throwing this one away. The clock keeps running while you are away.", 12.5));
        return column;
    }

    private UIElement StartPanel()
    {
        var listening = Speaker.Available;
        var config = ExamConfig.ForMock(_level, listening);
        var questions = MockShape.Vocabulary + MockShape.Grammar + (listening ? MockShape.Listening(_level) : 0);
        var column = new StackPanel { Spacing = 14 };

        var tabs = new PillTabs([.. new[] { 5, 4, 3, 2, 1 }.Select(Kit.Level)], 5 - _level, i =>
        {
            _level = 5 - i;
            _confirm = null;
            Render();
        }, i => Theme.Block(Theme.Level(5 - i)));
        column.Children.Add(tabs);

        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow("Mock exam"));
        words.Children.Add(Kit.T($"N{_level} mock exam", 30, 700, Theme.White, tracking: -0.8));
        var figures = Kit.Row(32,
            Kit.HeroFigure($"N{_level}", "Level", 34),
            Kit.HeroFigure((config.Minutes ?? 0).ToString(), "Minutes", 34),
            Kit.HeroFigure(questions.ToString(), "Questions", 34));
        figures.Margin = new Thickness(0, 12, 0, 0);
        words.Children.Add(figures);
        var start = Kit.HeroPill("Start the exam", AskStart, "Enter");
        start.Margin = new Thickness(0, 18, 0, 0);
        words.Children.Add(start);
        column.Children.Add(Kit.Hero(Theme.Block(Tint.Kanji), "試", words, padding: 26, artSize: 190));

        if (_confirm == "discard")
            column.Children.Add(ConfirmBar("Throw away the unfinished test?",
                "Starting this test throws away the one in progress. To carry on with it instead, use Continue above.",
                ("Keep it", () => { _confirm = null; Render(); }, null),
                ("Discard it and start", () => { ExamRecords.ClearInProgress(S.Store); Begin(); }, Theme.AccentBlock)));

        var parts = listening
            ? $"{MockShape.Vocabulary} vocabulary questions, {MockShape.Grammar} grammar questions, {MockShape.ReadingPassages} reading passages and {MockShape.Listening(_level)} listening questions, in {config.Minutes} minutes."
            : $"{MockShape.Vocabulary} vocabulary questions, {MockShape.Grammar} grammar questions and {MockShape.ReadingPassages} reading passages, in {config.Minutes} minutes.";
        column.Children.Add(Kit.Note(parts, 14));
        column.Children.Add(Kit.Note(listening
            ? "Listening comes last. Each recording starts by itself and plays once, as in the JLPT, so have the sound on."
            : "Listening is left out: this PC has no Japanese voice. Add the Japanese voice in the settings to include it.", 14));
        column.Children.Add(Kit.Note(
            "Nothing is marked until you finish. You can go back, change answers and flag questions. " +
            $"The pass mark is an estimate: about {PassMark.Total(_level, true)}% overall and {PassMark.SectionMinimum}% in each scored part.", 14));
        return column;
    }

    private UIElement Predictor(List<ExamAttempt> history)
    {
        var predictions = PassPredictor.Predict(history);
        if (predictions.Count == 0) return new Border();
        var column = new StackPanel();
        column.Children.Add(Kit.Section("Pass predictor", "合否"));
        column.Children.Add(Kit.Note($"From your last {PassPredictor.Window} mock exams at each level, the newest counting most, on the JLPT's scale: each part out of 60 and a minimum of {JlptScale.PartMinimumOf60} in every part.", 12.5));
        var rows = predictions.Select(p =>
        {
            var parts = string.Join(" · ", p.Parts.Select(part =>
                $"{part.Label} {(part.Points is { } points ? $"{points}/{part.Max}" : "not tested")}{(part.UnderMinimum ? $" (under {part.Minimum})" : "")}"));
            var total = p.Untested.Count == 0
                ? $"{p.Total} of {JlptScale.Max}, pass {p.PassTotal}"
                : $"{p.Total} of {p.TestedMax} tested, about {p.Needed} needed";
            return (UIElement?)Kit.ListRow($"N{p.Level}", $"N{p.Level} · {p.ChanceLabel}", $"{total} · {parts} · {Kit.Count(p.Mocks, "mock")}",
                Theme.Block(Theme.Level(p.Level)), p.Total.ToString(), done: p.Chance == PassChance.Likely);
        }).ToArray();
        column.Children.Add(Kit.ListGroup(rows));
        return column;
    }

    private UIElement History(List<ExamAttempt> history)
    {
        if (history.Count == 0) return Kit.Note("Your finished tests show here, newest first.", 14);
        var rows = history.Select(a => (UIElement?)Kit.ListRow($"N{a.LevelNumber}", a.Title, $"{a.Correct}/{a.Total} · {Kit.Date(a.At)}",
            Theme.Block(Theme.Level(a.LevelNumber)), $"{a.Percent}%",
            trailing: Kit.Chip(a.Passed ? "Passed" : "Not passed", a.Passed ? Theme.Right : Theme.Wrong))).ToArray();
        return Kit.ListGroup(rows);
    }

    // ---- Time up

    private UIElement TimeUpView()
    {
        var exam = _exam!;
        var answered = AnsweredCount();
        var words = new StackPanel { Spacing = 8 };
        words.Children.Add(Kit.Eyebrow(exam.Config.Title));
        words.Children.Add(Kit.T("Time's up", 34, 700, Theme.White, tracking: -1));
        words.Children.Add(Kit.T($"{answered} of {exam.Questions.Count} questions were answered. See the result to mark the test and save it to your history, or throw it away.", 14.5, 600, Theme.White80));
        var actions = Kit.Row(10, Kit.HeroPill("See my result", SeeTimedOutResult, "Enter"), OnHero("Throw it away", Discard));
        actions.Margin = new Thickness(0, 18, 0, 0);
        words.Children.Add(actions);
        var hero = Kit.Hero(Theme.Block(Tint.Kanji), "終", words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 40, 0, 0);
        hero.VerticalAlignment = VerticalAlignment.Top;
        var page = new StackPanel();
        page.Children.Add(hero);
        return page;
    }

    private static FrameworkElement OnHero(string text, Action onClick)
    {
        var label = Kit.T(text, 15, 700, Theme.White, wrap: false);
        label.Margin = new Thickness(20, 0, 20, 0);
        label.VerticalAlignment = VerticalAlignment.Center;
        var button = Kit.Press(label, Color.FromArgb(0x33, 255, 255, 255), onClick, 24, text, Color.FromArgb(0x4D, 255, 255, 255));
        button.Height = 48;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        return button;
    }

    // ---- The result

    private UIElement ResultView()
    {
        var exam = _exam!;
        var outcome = _outcome!;
        var config = exam.Config;
        var passed = outcome.Passed;
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Result", "結果", config.Title, back: Main.Back));

        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow(config.Title));
        words.Children.Add(Kit.T(passed ? "Passed" : "Not passed yet", 34, 700, Theme.White, tracking: -1));
        var figures = Kit.Row(34,
            Kit.HeroFigure($"{outcome.Percent}%", "score", 40),
            Kit.HeroFigure($"{outcome.Correct}/{outcome.Total}", "right", 34),
            Kit.HeroFigure(ExamRecords.Duration(outcome.Seconds), "taken", 34));
        foreach (var child in figures.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Bottom;
        figures.Margin = new Thickness(0, 14, 0, 0);
        words.Children.Add(figures);
        var detail = (outcome.TimedOut ? "Time ran out, so the test finished on its own. " : "")
            + $"Estimated pass mark: {PassMark.Total(config.LevelNumber, config.Mock)}% overall and {PassMark.SectionMinimum}% in each scored part.";
        var under = PassMark.UnderMinimum(config.LevelNumber, outcome.Sections);
        if (under.Count > 0) detail += " Under the minimum: " + string.Join(", ", under.Select(s => s.Label())) + ".";
        var note = Kit.T(detail, 13.5, 600, Theme.White80);
        note.MaxWidth = 620;
        note.Margin = new Thickness(0, 12, 0, 0);
        words.Children.Add(note);
        var again = Kit.HeroPill("Done", Main.Back, "Esc");
        again.Margin = new Thickness(0, 18, 0, 0);
        words.Children.Add(again);
        page.Children.Add(Kit.Hero(passed ? Theme.Block(Tint.Sentences) : Theme.Block(Tint.Kanji), passed ? "合" : "試", words, padding: 30, artSize: 210));

        var leftColumn = new StackPanel();
        leftColumn.Children.Add(Kit.Section("By part", "内訳"));
        leftColumn.Children.Add(ByPart(outcome, under));
        var rightColumn = new StackPanel();
        rightColumn.Children.Add(Kit.Section("Time", "時間"));
        rightColumn.Children.Add(Pacing(exam));
        page.Children.Add(Kit.Cols(36, [1.15, 1], leftColumn, rightColumn));

        page.Children.Add(Kit.Section("By question type", "参考"));
        page.Children.Add(Kit.Note("Graded as on the real score report: A is 67% or more right, B is 34 to 66%, C is less.", 12.5));
        page.Children.Add(ByType(exam));

        var wrong = exam.Questions.Count(q => !q.IsCorrect(_answers.GetValueOrDefault(q.Id)));
        var filter = new PillTabs([$"All {exam.Questions.Count}", $"Wrong {wrong}"], _onlyWrong ? 1 : 0, i =>
        {
            _onlyWrong = i == 1;
            Render();
        });
        page.Children.Add(Kit.Section("Answers", "答え", filter));
        if (wrong == 0) page.Children.Add(Kit.Note("No mistakes to review. Well done.", 14));
        var reviews = new StackPanel { Spacing = 12 };
        for (var i = 0; i < exam.Questions.Count; i++)
        {
            var q = exam.Questions[i];
            if (_onlyWrong && q.IsCorrect(_answers.GetValueOrDefault(q.Id))) continue;
            reviews.Children.Add(Review(i, q));
        }
        page.Children.Add(reviews);
        return page;
    }

    private UIElement ByPart(Outcome outcome, HashSet<ExamSection> under)
    {
        var rows = outcome.Sections.Select(s =>
        {
            var part = s.Part;
            var tint = part?.Tint() ?? Tint.Neutral;
            var low = part is { } p && under.Contains(p);
            return (UIElement?)Kit.ListRow(part?.Glyph() ?? "試", part == null ? s.Section : $"{part.Value.Label()}  {part.Value.Japanese()}",
                low ? $"Under the {PassMark.SectionMinimum}% minimum" : $"{s.Correct} of {s.Total} right",
                Theme.Block(tint), $"{s.Percent}%");
        }).ToArray();
        return Kit.ListGroup(rows);
    }

    /// <summary>How long each written part took against its share of the time.</summary>
    private UIElement Pacing(Exam exam)
    {
        var budget = ExamRecords.Budget(exam);
        var spent = ExamRecords.Spent(exam, _spent);
        var rows = new List<UIElement?>();
        foreach (var section in ExamSections.Written)
        {
            if (!spent.TryGetValue(section, out var took) || took == 0 || exam.Questions.All(q => q.Section != section)) continue;
            var line = budget.TryGetValue(section, out var share)
                ? $"{ExamRecords.Duration(took)} · {ExamRecords.Against(took, share)}"
                : ExamRecords.Duration(took);
            rows.Add(Kit.ListRow(section.Glyph(), section.Label(), line, Theme.Block(section.Tint())));
        }
        if (rows.Count == 0) return Kit.Note("The time spent on each part shows here once a test has been taken.", 14);
        var column = new StackPanel { Spacing = 8 };
        column.Children.Add(Kit.ListGroup([.. rows]));
        column.Children.Add(Kit.Note("Each part's share of the time is set by how long its questions usually take. On the day, move on from a question that holds you up and come back to it.", 12.5));
        return column;
    }

    private UIElement ByType(Exam exam)
    {
        var rows = exam.Questions.GroupBy(q => q.Kind == QuestionKind.GrammarStar ? QuestionKind.GrammarOrder : q.Kind)
            .Select(g =>
            {
                var right = g.Count(q => q.IsCorrect(_answers.GetValueOrDefault(q.Id)));
                var grade = QuestionKinds.Grade(right, g.Count());
                return (UIElement?)Kit.ListRow(g.First().Section.Glyph(), g.Key.PaperName(), $"{right} of {g.Count()} right",
                    Theme.Block(g.First().Section.Tint()), grade,
                    trailing: Kit.Chip(grade, grade == "A" ? Theme.Right : grade == "B" ? Theme.Due : Theme.Wrong, solid: true));
            }).ToArray();
        return Kit.ListGroup(rows);
    }

    // ---- The review of each answer

    private UIElement Review(int index, ExamQuestion q)
    {
        var response = _answers.GetValueOrDefault(q.Id);
        var right = q.IsCorrect(response);
        var unanswered = response == null || response.Count == 0;
        var tint = q.Section.Tint();
        var body = new StackPanel { Spacing = 10 };

        var head = Kit.Split(
            Kit.Row(10, Kit.Chip($"{index + 1}", Theme.Block(tint), solid: true), Kit.T(q.Kind.PaperName(), 13, 600, Theme.Muted, wrap: false)),
            Kit.Chip(right ? "Right" : unanswered ? "Not answered" : "Wrong", right ? Theme.Right : Theme.Wrong));
        body.Children.Add(head);

        if (q.Audio is { } audio)
        {
            var speak = audio.ToSpeak(_exam!.Config.LevelNumber);
            var script = new StackPanel { Spacing = 4 };
            foreach (var line in audio.Script.Split('\n')) script.Children.Add(Jp(line, 17));
            var row = Kit.Row(14, Kit.Play(speak, Theme.Block(Tint.Dialogue), 40), Kit.Note("What was said", 13));
            body.Children.Add(row);
            body.Children.Add(script);
            if (!string.IsNullOrWhiteSpace(audio.Translation)) body.Children.Add(Kit.Note(audio.Translation!, 13));
        }

        if (q.Passage is { } passage)
        {
            var open = _open.Contains(q.Id);
            var toggle = Kit.Pill(open ? "Hide the text" : "Show the text", () =>
            {
                if (!_open.Add(q.Id)) _open.Remove(q.Id);
                Render();
            }, height: 34);
            body.Children.Add(toggle);
            if (open)
            {
                var text = Kit.Column(8, Jp(passage.Title, 16, 700), Lines(passage.Text, 17));
                if (!string.IsNullOrWhiteSpace(passage.Translation)) text.Children.Add(Kit.Note(passage.Translation, 13));
                body.Children.Add(Kit.Card(text, 16, fill: Theme.CardHigh));
            }
        }

        if (!string.IsNullOrWhiteSpace(q.Prompt))
            body.Children.Add(q.PromptIsJapanese ? Jp(q.Prompt, 21) : Kit.T(q.Prompt, 19, 700));

        if (q.IsOrdering)
        {
            string Sentence(IEnumerable<int> order) => (q.Prefix ?? "") + string.Concat(order.Select(i => q.Parts[i])) + (q.Suffix ?? "");
            body.Children.Add(ReviewLine("Your order", unanswered ? "Not answered" : Sentence(response!), right ? Theme.Right : Theme.Wrong));
            body.Children.Add(ReviewLine("Right order", Sentence(Enumerable.Range(0, q.Parts.Count)), Theme.Right));
        }
        else
        {
            var picked = response is { Count: 1 } ? response[0] : -1;
            for (var i = 0; i < q.Choices.Count; i++)
            {
                var mark = i == q.Answer ? 2 : i == picked ? 3 : 0;
                body.Children.Add(ReviewChoice(q, i, mark));
            }
        }

        if (!string.IsNullOrWhiteSpace(q.Explanation))
        {
            var explanation = string.Join("\n", q.Explanation.Split('\n').Where(l => l.Trim().Length > 0));
            body.Children.Add(Kit.SoftNote(explanation, Theme.Of(Tint.Skill), "Why"));
        }
        return Kit.Card(body, 20);
    }

    private FrameworkElement ReviewLine(string label, string sentence, Color color)
    {
        var text = Kit.Column(2, Kit.T(label, 12, 700, color, wrap: false), Jp(sentence, 19));
        return Kit.TintCard(text, color, 14, 12);
    }

    /// <summary>A choice of the question: the right one in green, a wrong pick in red, with the reason for it where there is one.</summary>
    private FrameworkElement ReviewChoice(ExamQuestion q, int index, int mark)
    {
        var edge = mark == 2 ? Theme.Right : mark == 3 ? Theme.Wrong : Theme.Muted;
        var text = q.Choices[index];
        FrameworkElement shown = q.ChoicesAreJapanese ? Jp(text, 18, mark == 0 ? 500 : 600) : Kit.T(text.Length > 0 ? char.ToUpperInvariant(text[0]) + text[1..] : text, 15, mark == 0 ? 500 : 600);
        var english = q.ChoicesEn.Count > index && q.ChoicesSpoken ? q.ChoicesEn[index] : null;
        var column = Kit.Column(3, shown);
        if (english != null) column.Children.Add(Kit.Note(english, 13));
        if (q.Reason(index) is { } reason) column.Children.Add(Kit.Note(reason, 12.5, mark == 0 ? Theme.Faint : null));

        var grid = new Grid { ColumnSpacing = 12 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(22) });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        var number = Kit.T((index + 1).ToString(), 13, 700, edge, wrap: false);
        number.VerticalAlignment = VerticalAlignment.Top;
        number.Margin = new Thickness(0, 2, 0, 0);
        grid.Children.Add(number);
        Grid.SetColumn(column, 1);
        grid.Children.Add(column);
        if (mark == 0) return new Border { Child = grid, Padding = new Thickness(12, 6, 12, 6) };
        var tag = mark == 2 ? "Right answer" : "Your answer";
        column.Children.Insert(0, Kit.T(tag, 11.5, 700, edge, wrap: false));
        return Kit.TintCard(grid, edge, 12, 12);
    }
}
