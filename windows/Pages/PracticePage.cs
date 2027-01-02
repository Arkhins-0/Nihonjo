using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The Practice section: what is due today (kanji as flashcards, words as a quiz), grammar to learn,
/// and the cards that keep slipping.
/// </summary>
public sealed partial class PracticePage : PageBase
{
    public PracticePage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    private UIElement Build()
    {
        var plan = S.Plan();
        var store = S.Store;
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Practice", "練習", "Reviews, grammar and weak spots"));

        page.Children.Add(ReviewBlock(plan));

        // The main choices, each a solid block in its study colour.
        var trouble = S.TroubleSpots();
        var weakest = S.Weakest(40);
        var learned = store.GrammarLearned();
        var grammar = S.Course.Grammar(store.Level);
        var blocks = new List<UIElement?>();
        if (plan.NextGrammar is { } next)
            blocks.Add(Kit.ColorBlock("文", "Learn grammar", $"Next: {Japanese.Plain(next.Pattern)}", Theme.Block(Tint.Grammar),
                $"{plan.GrammarLearned}/{plan.GrammarInLevel}", () => Main.Push(new GrammarLessonPage(Main, next))));
        else
            blocks.Add(Kit.ColorBlock("文", "Grammar", plan.GrammarInLevel > 0 ? "Every point of the level is learned" : "No grammar in this level",
                Theme.Block(Tint.Grammar), $"{plan.GrammarLearned}/{plan.GrammarInLevel}", () => Main.Open("library", "grammar")));

        blocks.Add(trouble.Count > 0
            ? Kit.ColorBlock("苦", "Trouble spots", $"Missed {Study.MinMisses} times or more in {Study.TroubleDays} days", Theme.Block(Tint.Kanji),
                trouble.Count.ToString(), () => Main.Push(new SessionPage(Main, trouble.Select(t => new StudyItem(t.Key, t.Card, false)).ToList(), "Trouble spots", "苦")))
            : Kit.ColorBlock("苦", "Trouble spots", "Nothing keeps slipping right now", Theme.Block(Tint.Kanji), "0"));

        blocks.Add(weakest.Count > 0
            ? Kit.ColorBlock("弱", "Weakest cards", "Review the least held ahead of their day", Theme.Block(Tint.Skill),
                weakest.Count.ToString(), () => Main.Push(new SessionPage(Main, weakest, "Weakest cards", "弱")))
            : Kit.ColorBlock("弱", "Weakest cards", "Study a few cards first", Theme.Block(Tint.Skill), "0"));

        try
        {
            var read = S.Reading.Progress(store.Level);
            if (read.Total > 0)
                blocks.Add(Kit.ColorBlock("読", "Reading", read.Done > 0 ? $"{Kit.Level(store.Level)} passages · {read.AveragePercent}% right on average" : $"{Kit.Level(store.Level)} passages with questions",
                    Theme.Block(Tint.Sentences), $"{read.Done}/{read.Total}", () => Main.Push(new ReadingListPage(Main, store.Level))));

            var (heard, recordings) = Listening.Progress(S.Course, store, store.Level);
            blocks.Add(Kit.ColorBlock("聴", "Listening", Speaker.Available ? "Conversations, questions and drills by ear" : "Needs a Japanese voice on this PC",
                Theme.Block(Tint.Dialogue), $"{heard}/{recordings}", () => Main.Push(new ListeningHomePage(Main))));

            var sentences = new SentenceCourse(S).Today(plan, again: true);
            if (sentences.Count > 0)
                blocks.Add(Kit.ColorBlock("句", "Sentences", "Read the word in a sentence", Theme.Block(Tint.Sentences), sentences.Count.ToString(),
                    () => Main.Push(new SentencesPage(Main, sentences))));

            var exam = ExamRecords.InProgress(store);
            blocks.Add(exam != null
                ? Kit.ColorBlock("続", "Resume mock exam", $"{exam.Exam.Config.Title}: {exam.Answered} of {exam.Exam.Questions.Count} answered",
                    Theme.Block(Tint.Kanji), $"{exam.Answered}/{exam.Exam.Questions.Count}", () => Main.Push(new ExamPage(Main, resume: true)))
                : Kit.ColorBlock("試", "Mock exam", "A timed test laid out like the JLPT", Theme.Block(Tint.Kanji), null, () => Main.Push(new ExamPage(Main))));

            var mixUps = new MixUpNotebook(store.Phone).Count;
            blocks.Add(Kit.ColorBlock("迷", "Mix-ups", mixUps > 0 ? "Grammar choices you picked by mistake" : "None yet: wrong grammar choices are kept here",
                Theme.Block(Tint.Grammar), mixUps > 0 ? mixUps.ToString() : null, () => Main.Push(new MixUpsPage(Main))));
            blocks.Add(Kit.ColorBlock("似", "Look-alikes", "は or が, ば, たら, と or なら: side by side, then which one fits",
                Theme.Block(Tint.Grammar), null, () => Main.Push(new LookalikesPage(Main))));
            blocks.Add(Kit.ColorBlock("数", "Counters, dates and times", "いっぽん, みっか, よじ: read and heard",
                Theme.Block(Tint.Skill), null, () => Main.Push(new NumbersPage(Main))));

            var toWrite = Writing.Due(S);
            if (toWrite.Count > 0)
                blocks.Add(Kit.ColorBlock("書", "Write kanji", "Kanji due to be written again, stroke by stroke", Theme.Block(Tint.Kanji),
                    toWrite.Count.ToString(), () => Main.Push(new WritingPage(Main, toWrite, "Write kanji"))));

            blocks.Add(Kit.ColorBlock("仮", "Kana", "Hiragana and katakana: the chart and practice", Theme.Block(Tint.Skill), null,
                () => Main.Push(new KanaPage(Main))));
        }
        catch (Exception e)
        {
            Log.Write("practice blocks: " + e.Message);
        }

        page.Children.Add(Kit.Section("More practice", "練習"));
        page.Children.Add(Kit.Tiles(blocks.Count >= 4 ? 4 : 3, 12, [.. blocks]));

        var left = new StackPanel();
        left.Children.Add(Kit.Section("Trouble spots", "苦手", trouble.Count > 0 ? Kit.Chip(Kit.Count(trouble.Count, "card"), Theme.Of(Tint.Kanji)) : null));
        left.Children.Add(TroubleList(trouble));

        var right = new StackPanel();
        right.Children.Add(Kit.Section("Grammar you learned", "文法", Kit.Pill("All grammar", () => Main.Open("library", "grammar"), height: 36)));
        right.Children.Add(LearnedList(grammar, learned));

        page.Children.Add(Kit.Cols(28, left, right));
        return page;
    }

    /// <summary>The hero: what is due today, as kanji flashcards and the word quiz.</summary>
    private FrameworkElement ReviewBlock(TodayPlan plan)
    {
        var kanji = plan.Due.Where(d => d.Key.Kind == ItemKind.Kanji).ToList();
        var words = plan.Due.Where(d => d.Key.Kind == ItemKind.Word).ToList();
        var due = plan.Due.Count;
        var title = Kit.T(due > 0 ? "Reviews due today" : "No reviews due", 30, 700, Theme.White, tracking: -0.8);
        var detail = Kit.T(due > 0
            ? "Kanji come back as flashcards. Words come back as a quiz: pick the reading, then say how well you knew it."
            : "Reviews come back here when they are due. Until then, learn a grammar point or go over your weakest cards.",
            14, 600, Theme.White80, lines: 3);
        detail.MaxWidth = 560;
        detail.HorizontalAlignment = HorizontalAlignment.Left;
        var body = Kit.Column(6, Kit.Eyebrow("Reviews"), title, detail);
        if (due > 0)
        {
            var figures = Kit.Row(32,
                Kit.HeroFigure(due.ToString(), "due today", 34),
                Kit.HeroFigure(kanji.Count.ToString(), "kanji"),
                Kit.HeroFigure(words.Count.ToString(), words.Count == 1 ? "word" : "words"));
            foreach (var child in figures.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Bottom;
            figures.Margin = new Thickness(0, 14, 0, 0);
            body.Children.Add(figures);
            Action flashcards = () => Main.Push(new SessionPage(Main, kanji, "Kanji flashcards", "札"));
            Action quiz = () => Main.Push(new SessionPage(Main, words, "Word quiz", "問"));
            // One white button for what comes first, and a quieter one beside it when both are due.
            var actions = Kit.Row(10);
            if (kanji.Count > 0) actions.Children.Add(Kit.HeroPill("Kanji flashcards", flashcards));
            if (words.Count > 0) actions.Children.Add(kanji.Count > 0 ? PlainOnHero("Word quiz", quiz) : Kit.HeroPill("Word quiz", quiz));
            actions.Margin = new Thickness(0, 20, 0, 0);
            body.Children.Add(actions);
        }
        return Kit.Hero(Theme.AccentBlock, "練", body, artSize: 210);
    }

    /// <summary>A second, quieter action on a solid block: white words on a faint white pill.</summary>
    private static FrameworkElement PlainOnHero(string text, Action onClick)
    {
        var label = Kit.T(text, 15, 700, Theme.White, wrap: false);
        label.Margin = new Thickness(20, 0, 20, 0);
        label.VerticalAlignment = VerticalAlignment.Center;
        var button = Kit.Press(label, Windows.UI.Color.FromArgb(0x33, 255, 255, 255), onClick, 24, text, Windows.UI.Color.FromArgb(0x4D, 255, 255, 255));
        button.Height = 48;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        return button;
    }

    private FrameworkElement TroubleList(List<TroubleSpot> trouble)
    {
        if (trouble.Count == 0)
            return Kit.Card(Kit.Note("A card you answer \"Again\" three times in a month shows here, so you can give it extra time."));
        var rows = trouble.Take(8).Select(spot =>
        {
            var kanji = spot.Key.Kind == ItemKind.Kanji;
            var face = spot.Face;
            return (UIElement?)Kit.ListRow(kanji ? face.Written : "語", kanji ? face.Meaning : face.Written,
                kanji ? face.Reading : face.Meaning, Theme.Block(kanji ? Tint.Kanji : Tint.Words),
                value: "× " + spot.Misses,
                onClick: () => Main.Push(kanji ? new KanjiDetailPage(Main, spot.Key.Item) : new WordDetailPage(Main, long.Parse(spot.Key.Item))));
        }).ToArray();
        return Kit.ListGroup(rows);
    }

    private FrameworkElement LearnedList(List<GrammarPoint> grammar, Dictionary<string, DateTimeOffset> learned)
    {
        var points = grammar.Where(p => learned.ContainsKey(p.Id)).OrderByDescending(p => learned[p.Id]).Take(6).ToList();
        if (points.Count == 0)
            return Kit.Card(Kit.Note("A grammar point is learned once, in a short lesson and a quiz, and is not reviewed afterwards. The points you finish show here to read again."));
        var rows = points.Select(point => (UIElement?)Kit.ListRow("文", Japanese.Plain(point.Pattern), point.Meaning, Theme.Block(Tint.Grammar),
            value: Kit.Date(learned[point.Id]), onClick: () => Main.Push(new GrammarDetailPage(Main, point)))).ToArray();
        return Kit.ListGroup(rows);
    }
}
