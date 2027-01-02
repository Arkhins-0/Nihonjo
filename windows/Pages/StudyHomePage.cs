using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The Study section: today in one solid block (what comes next, how much is left, Start), the day as
/// a path of parts beside it, how far through the level, and what the coming week holds.
/// </summary>
public sealed partial class StudyHomePage : PageBase
{
    /// <summary>One part of the day: what it is, whether it still has work, and how it starts.</summary>
    private sealed record Part(string Glyph, string Title, string Detail, Tint Tint, bool HasWork, bool Done, Action? Start);

    public StudyHomePage(MainWindow main) : base(main)
    {
        KeyboardAccelerators.Add(MainWindow.Accel(VirtualKey.Enter, VirtualKeyModifiers.Control, () => _start?.Invoke()));
        KeyboardAcceleratorPlacementMode = Microsoft.UI.Xaml.Input.KeyboardAcceleratorPlacementMode.Hidden;
    }

    private Action? _start;

    public override void Shown(object? arg) => Set(Scroll(Build()));

    /// <summary>This PC can't say Japanese yet: a line that says so and leads to where the voice is added.</summary>
    private FrameworkElement VoiceNote()
    {
        var color = Theme.Of(Tint.Dialogue);
        var words = Kit.Column(1,
            Kit.T("Sound is off: this PC has no Japanese voice yet", 15, 700),
            Kit.Note("Add Windows' free Japanese voice to hear words, sentences and examples.", 13));
        words.VerticalAlignment = VerticalAlignment.Center;
        var buttons = Kit.Row(8,
            Kit.Pill("Add the voice", Main.OpenSound, color, 38),
            Kit.Pill("Not now", () => { S.Store.VoiceNoteHidden = true; Shown(null); }, height: 38));
        var row = Kit.Split(Kit.Row(14, Kit.GlyphTile("音", color, 40), words), buttons, 16);
        var card = Kit.TintCard(row, color, 14);
        card.Margin = new Thickness(0, 0, 0, 16);
        return card;
    }

    private UIElement Build()
    {
        var plan = S.Plan();
        var store = S.Store;
        var today = store.Today;
        var parts = Parts(plan);
        var next = parts.FirstOrDefault(p => p.HasWork);
        _start = next?.Start;

        // The streak as the phone counts it: a rest day between two study days does not break it.
        var streak = S.Streak();
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Study", "学習", Kit.Date(today), streak >= 2 ? $"連 {streak} days" : null));

        var left = new StackPanel();
        _readingGoal = plan.ReadingGoal;
        left.Children.Add(StartBlock(plan, parts, next));
        if (HeldNote(plan) is { } held) left.Children.Add(held);
        left.Children.Add(Kit.Section("Your level", "級", Kit.Chip("JLPT " + Kit.Level(store.Level), Theme.Of(Theme.Level(store.Level)))));
        left.Children.Add(LevelCard(plan));
        var pace = Kit.Note(PaceNote(plan));
        pace.Margin = new Thickness(6, 14, 6, 0);
        left.Children.Add(pace);

        var right = new StackPanel();
        var newKanji = plan.NewKanji.Select(k => k.Key.Item).ToList();
        var todayTitle = newKanji.Count > 0 ? "Today · " + string.Join(" ", newKanji.Take(5)) + (newKanji.Count > 5 ? "…" : "") : "Today's path";
        var section = Kit.Section(todayTitle, "今日");
        section.Margin = new Thickness(4, 0, 4, 10);
        right.Children.Add(section);
        for (var i = 0; i < parts.Count; i++) right.Children.Add(Step(i, parts, next));
        right.Children.Add(Kit.Section("Coming up", "先", Kit.Pill("Reviews ahead", () => Main.Push(new ReviewsAheadPage(Main)), height: 36)));
        right.Children.Add(ComingUp());

        if (!Speaker.Available && !store.VoiceNoteHidden) page.Children.Add(VoiceNote());
        try
        {
            if (StudyDataNotice.Card(Main, () => Shown(null)) is { } news) page.Children.Add(news);
        }
        catch (Exception e)
        {
            Log.Write("study data notice: " + e.Message);
        }
        page.Children.Add(Kit.Cols(28, left, right));
        return page;
    }

    private int _readingGoal = 1;

    /// <summary>One more day's worth of the level, on top of today's plan.</summary>
    private void StudyMore()
    {
        S.Store.StudyMore(_readingGoal);
        Shown(null);
    }

    /// <summary>Why nothing new comes today, when something holds it back: reviews piled up, or the exam is here.</summary>
    private FrameworkElement? HeldNote(TodayPlan plan)
    {
        string glyph, title, detail;
        if (plan.CatchUp is { } catchUp)
        {
            glyph = "復";
            title = "Catch-up day";
            detail = $"{catchUp.Reviews} reviews are waiting. New kanji and words come back once fewer than {catchUp.ResumesBelow} are due.";
        }
        else if (plan.Course is { ExamReached: true })
        {
            glyph = "試";
            title = "Exam day is here";
            detail = "Nothing new from today on. Your reviews carry on.";
        }
        else if (plan.KanaStage)
        {
            glyph = "あ";
            title = "Kana first";
            detail = "Kanji and words start once every kana has been met.";
        }
        else return null;
        var color = Theme.Of(Tint.Grammar);
        var words = Kit.Column(1, Kit.T(title, 15, 700), Kit.Note(detail, 13));
        words.VerticalAlignment = VerticalAlignment.Center;
        var row = new Grid { ColumnSpacing = 14 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        row.ColumnDefinitions.Add(new ColumnDefinition());
        row.Children.Add(Kit.GlyphTile(glyph, Theme.Block(Tint.Grammar), 40));
        Grid.SetColumn(words, 1);
        row.Children.Add(words);
        var card = Kit.TintCard(row, color, 14, Kit.PanelCorner);
        card.Margin = new Thickness(0, 12, 0, 0);
        return card;
    }

    /// <summary>The course's pace in plain words: what a day holds, and when the level and the course end.</summary>
    private static string PaceNote(TodayPlan plan)
    {
        if (plan.Course is not { } course) return "";
        var level = "JLPT " + Kit.Level(course.CurrentLevel);
        if (course.AllStarted) return "Everything in the course is started. Your reviews carry on. Change the goal in You, under Course.";
        if (course.ExamReached) return "The exam date is here, so nothing new is added. Change the date in You, under Course.";
        var parts = new List<string>();
        if (course.KanjiPerDay > 0) parts.Add(Kit.Count(course.KanjiPerDay, "new kanji", "new kanji"));
        if (course.VocabPerDay > 0) parts.Add(Kit.Count(course.VocabPerDay, "word"));
        if (course.GrammarPerDay > 0) parts.Add(Kit.Count(course.GrammarPerDay, "grammar point"));
        if (course.ReadingPerDay > 0) parts.Add(Kit.Count(course.ReadingPerDay, "reading passage"));
        var day = parts.Count switch
        {
            0 => "Nothing new",
            1 => parts[0],
            _ => string.Join(", ", parts.Take(parts.Count - 1)) + " and " + parts[^1],
        };
        var text = $"{day} a day finishes {level} in about {Kit.Count(course.LevelDaysLeft, "day")}.";
        if (course.OwnPace)
        {
            if (course.ProjectedFinish is { } end) text += $" At your own pace the course ends around {Kit.Date(end)}.";
        }
        else
        {
            text += $" {Kit.Count(course.DaysLeft, "day")} to the exam";
            text += course.BehindSchedule
                ? ": the days kept for review have begun, so new material carries on up to it."
                : course.ReviewDays > 0 ? $", the last {course.ReviewDays} kept for review." : ".";
            if (course.HeldByDailyMost && course.ProjectedFinish is { } late)
                text += $" Your daily most holds the pace back: new material ends around {Kit.Date(late)}.";
        }
        return text + " Change it in You, under Course.";
    }

    private List<Part> Parts(TodayPlan plan)
    {
        var store = S.Store;
        var today = store.Today;
        var parts = new List<Part>();

        // Kana, when the course starts with it. Until every kana has been met, kana is the whole day.
        foreach (var kana in KanaPage.StudyParts(Main, store))
            parts.Add(new Part(kana.Glyph, kana.Title, kana.Detail, Tint.Skill, kana.HasWork, kana.Done, kana.Start));
        if (plan.KanaStage) return parts;

        // Reviews: what is due today. Nothing due isn't something done, so it shows only with work.
        var dueKanji = plan.Due.Where(i => i.Key.Kind == ItemKind.Kanji).ToList();
        var dueWords = plan.Due.Where(i => i.Key.Kind == ItemKind.Word).ToList();
        var later = plan.DueLater > 0 ? $" · {plan.DueLater} more wait for tomorrow" : "";
        if (dueKanji.Count > 0)
            parts.Add(new Part("札", "Kanji flashcards", Kit.Count(dueKanji.Count, "card") + " · kanji you have learned" + later,
                Tint.Kanji, true, false, () => Main.Push(new SessionPage(Main, dueKanji, "Kanji flashcards", "札"))));
        if (dueWords.Count > 0)
            parts.Add(new Part("問", "Word quiz", (dueWords.Count == 1 ? "1 word · pick its reading" : $"{dueWords.Count} words · pick their reading") + (dueKanji.Count == 0 ? later : ""),
                Tint.Neutral, true, false, () => Main.Push(new SessionPage(Main, dueWords, "Word quiz", "問"))));

        var kanjiToday = store.StartedOn(today, ItemKind.Kanji);
        // Kanji to write: the new ones when the course learns by writing, and those due to be written again.
        var writes = store.Course().Writes;
        var writing = new List<WritingItem>();
        try
        {
            writing = writes ? Writing.Session(S, plan) : Writing.Due(S);
        }
        catch (Exception e)
        {
            Log.Write("study writing: " + e.Message);
        }
        if (writing.Count > 0 || writes && kanjiToday > 0)
        {
            var fresh = writing.Count(w => w.IsNew);
            var rewrite = writing.Count - fresh;
            var detail = writing.Count == 0 ? Kit.Count(kanjiToday, "kanji", "kanji") + " learned today"
                : fresh > 0 && rewrite > 0 ? $"{fresh} new · {rewrite} to write again"
                : fresh > 0 ? string.Join(" ", writing.Take(8).Select(w => w.Kanji))
                : Kit.Count(rewrite, "kanji", "kanji") + " to write again";
            parts.Add(new Part("書", "Write kanji", detail, Tint.Kanji, writing.Count > 0, writing.Count == 0,
                writing.Count > 0 ? () => Main.Push(new WritingPage(Main, writing, "Write kanji")) : null));
        }
        if (!writes && (plan.NewKanji.Count > 0 || kanjiToday > 0))
            parts.Add(new Part("字", "New kanji",
                plan.NewKanji.Count > 0 ? string.Join(" ", plan.NewKanji.Take(8).Select(k => k.Key.Item)) : Kit.Count(kanjiToday, "kanji", "kanji") + " learned today",
                Tint.Kanji, plan.NewKanji.Count > 0, plan.NewKanji.Count == 0,
                plan.NewKanji.Count > 0 ? () => Main.Push(new SessionPage(Main, plan.NewKanji, "New kanji", "字")) : null));

        // Words: the new ones, and those learned in kana that come back now that their kanji are known.
        var wordsToday = store.StartedOn(today, ItemKind.Word);
        var again = plan.KanjiAgain ?? [];
        var wordItems = plan.NewWords.Concat(again).ToList();
        if (wordItems.Count > 0 || wordsToday > 0)
        {
            var detail = plan.NewWords.Count > 0
                ? Kit.Count(plan.NewWords.Count, "new word") + (again.Count > 0 ? $" · {again.Count} now with their kanji" : "")
                : again.Count > 0 ? Kit.Count(again.Count, "word") + " you know, now with " + (again.Count == 1 ? "its" : "their") + " kanji"
                : Kit.Count(wordsToday, "word") + " learned today";
            parts.Add(new Part("語", plan.NewWords.Count > 0 || again.Count == 0 ? "New words" : "Words", detail,
                Tint.Words, wordItems.Count > 0, wordItems.Count == 0,
                wordItems.Count > 0 ? () => Main.Push(new SessionPage(Main, wordItems, plan.NewWords.Count > 0 ? "New words" : "Words", "語")) : null));
        }

        // Grammar: the points still to learn today, taught one after the other in one lesson.
        var grammarLeft = plan.GrammarLeft;
        var learned = store.GrammarLearned();
        var points = grammarLeft > 0 ? S.Course.Grammar(store.Level).Where(p => !learned.ContainsKey(p.Id)).Take(grammarLeft).ToList() : [];
        if (points.Count > 0)
            parts.Add(new Part("文", "Grammar", $"{points.Count} new · {string.Join(", ", points.Select(p => Japanese.Plain(p.Pattern)))}", Tint.Grammar, true, false,
                () => Main.Push(new GrammarLessonPage(Main, points))));
        else if (plan.GrammarToday > 0)
            parts.Add(new Part("文", "Grammar", "Done for today", Tint.Grammar, false, true, null));

        // Decks of one's own: each is a part with its reviews and its share of the day's new cards.
        try
        {
            foreach (var deck in new Decks(S).OwnToday(plan))
            {
                var own = deck;
                parts.Add(new Part(own.Words ? "単" : "自", own.Title, own.Detail, own.Words ? Tint.Words : Tint.Kanji, true, false,
                    () => Main.Push(new SessionPage(Main, own.Items, own.Title, own.Glyph))));
            }
        }
        catch (Exception e)
        {
            Log.Write("own decks: " + e.Message);
        }

        // Sentences with the kanji met so far, a passage to read and the day's dialogue. None of them on
        // exam day and after it: the course adds nothing new then.
        if (plan.Course is { ExamReached: true }) return parts;
        try
        {
            var sentences = new SentenceCourse(S);
            var unit = sentences.Today(plan);
            if (unit.Count > 0)
                parts.Add(new Part("句", "Sentences", SentenceCourse.Detail(unit, false), Tint.Sentences, true, false,
                    () => Main.Push(new SentencesPage(Main, unit))));
            else if (sentences.DoneToday)
                parts.Add(new Part("句", "Sentences", "Done for today", Tint.Sentences, false, true, null));

            var reading = S.Reading.Today(plan);
            if (reading.Any)
                parts.Add(new Part("読", "Reading", reading.Detail, Tint.Sentences, reading.HasWork, reading.Done,
                    reading.HasWork ? () => Main.Push(new ReadingPage(Main, reading.Next!.Id)) : null));

            if (Listening.DialogueToday(S.Course, store) is { } dialogue)
                parts.Add(new Part("話", "Dialogue", dialogue.DoneToday ? "Done for today" : dialogue.About, Tint.Dialogue,
                    !dialogue.DoneToday, dialogue.DoneToday, () => DialoguePage.Open(Main, dialogue)));
        }
        catch (Exception e)
        {
            Log.Write("study parts: " + e.Message);
        }
        return parts;
    }

    /// <summary>Today in one solid block: what comes next, how much is left, Start, and a ring for the day.</summary>
    private FrameworkElement StartBlock(TodayPlan plan, List<Part> parts, Part? next)
    {
        var done = parts.Count(p => p.Done);
        var left = parts.Count(p => p.HasWork);
        var title = Kit.T(next?.Title ?? "All done", 30, 700, Theme.White, lines: 2, tracking: -0.8);
        title.LineHeight = 34;
        string detail;
        if (next == null)
        {
            var soon = S.Store.Cards().Values.Select(c => c.Due).Where(d => d != null).Min();
            detail = soon is { } at ? "The next review comes " + When(at) + "." : "Come back tomorrow for your reviews.";
            if (plan.CanStudyMore) detail += " Study more adds another day's worth of this level.";
        }
        else detail = left == 1 ? next.Detail : $"{next.Detail} · {Kit.Count(left, "part")} left";

        var words = Kit.Column(6, Kit.Eyebrow("Today"), title, Kit.T(detail, 14, 600, Theme.White80, lines: 3));
        var ring = new Ring(parts.Count == 0 ? 1 : (double)done / parts.Count, Theme.White, Color.FromArgb(0x3D, 255, 255, 255), 84, 8,
            Kit.Column(0, Centered(Kit.T($"{done}/{parts.Count}", 18, 700, Theme.White, wrap: false)), Centered(Kit.T("parts", 11, 600, Theme.White80, wrap: false))));
        ring.VerticalAlignment = VerticalAlignment.Top;
        var body = new StackPanel();
        body.Children.Add(Kit.Split(words, ring, 16));
        if (next != null)
        {
            var pill = Kit.HeroPill(done > 0 ? "Continue" : "Start", next.Start, "Ctrl Enter");
            pill.Margin = new Thickness(0, 20, 0, 0);
            body.Children.Add(pill);
        }
        else
        {
            // Today's plan is done: one more day's worth of the level, or practice.
            var more = plan.CanStudyMore ? Kit.HeroPill("Study more", StudyMore) : Kit.HeroPill("Practise weak spots", () => Main.Open("practice"));
            more.Margin = new Thickness(0, 20, 0, 0);
            body.Children.Add(more);
        }
        return Kit.Hero(Theme.AccentBlock, "学", body, artSize: 200);
    }

    private static TextBlock Centered(TextBlock text)
    {
        text.HorizontalAlignment = HorizontalAlignment.Center;
        return text;
    }

    private static string When(DateTimeOffset at)
    {
        var span = at - DateTimeOffset.Now;
        if (span <= TimeSpan.Zero) return "now";
        return "in " + Fsrs.Label(span) + (span.TotalDays >= 1 ? $", on {Kit.Date(at)}" : "");
    }

    /// <summary>One part of the day as a step on the path: the next one a solid block in its colour, the others plain rows.</summary>
    private Grid Step(int index, List<Part> parts, Part? next)
    {
        var part = parts[index];
        var color = Theme.Block(part.Tint);
        UIElement content;
        if (ReferenceEquals(part, next) && part.Start != null)
            content = Kit.NextBlock("Next", part.Glyph, part.Title, part.Detail, color, part.Start);
        else
        {
            var row = Kit.ListRow(part.Glyph, part.Title, part.Detail, color, done: part.Done, onClick: part.Start);
            content = new Border { Child = row, Background = Kit.B(Theme.Card), CornerRadius = new CornerRadius(Kit.PanelCorner), Padding = new Thickness(4) };
        }
        return Kit.PathStep(index + 1, ReferenceEquals(part, next) ? 1 : part.Done ? 2 : 0, color, index == 0, index == parts.Count - 1, content);
    }

    /// <summary>How far through the level: kanji, words and grammar, each a bar in its colour.</summary>
    private Border LevelCard(TodayPlan plan)
    {
        Grid Line(string glyph, string name, int done, int total, Tint tint)
        {
            var grid = new Grid { ColumnSpacing = 14 };
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            grid.Children.Add(Kit.GlyphTile(glyph, Theme.Block(tint), 44));
            var top = Kit.Split(Kit.T(name, 15.5, 700), Kit.T(total > 0 ? $"{done} of {total}" : "None in this level", 13, 600, Theme.Muted, wrap: false));
            var body = Kit.Column(7, top, Kit.Bar(total > 0 ? (double)done / total : 0, Theme.Of(tint)));
            body.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(body, 1);
            grid.Children.Add(body);
            return grid;
        }
        var lines = Kit.Column(16,
            Line("字", "Kanji", plan.KanjiLearned, plan.KanjiInLevel, Tint.Kanji),
            Line("語", "Words", plan.WordsLearned, plan.WordsInLevel, Tint.Words),
            Line("文", "Grammar", plan.GrammarLearned, plan.GrammarInLevel, Tint.Grammar));
        if (plan.Levels?.FirstOrDefault(l => l.Level == plan.Course?.CurrentLevel) is { ReadingTotal: > 0 } level)
            lines.Children.Add(Line("読", "Reading", level.ReadingDone, level.ReadingTotal, Tint.Sentences));
        return Kit.Card(lines);
    }

    /// <summary>The reviews of the next seven days, as flat columns with the count over each.</summary>
    private Border ComingUp()
    {
        const int days = 7;
        var counts = S.Forecast(days);
        var most = Math.Max(1, counts.Max());
        var grid = new Grid { Height = 132, ColumnSpacing = 8 };
        var today = S.Store.Today;
        for (var i = 0; i < days; i++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            var column = new Grid();
            column.RowDefinitions.Add(new RowDefinition());
            column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            var stack = new StackPanel { VerticalAlignment = VerticalAlignment.Bottom, Spacing = 4 };
            stack.Children.Add(Centered(Kit.T(counts[i].ToString(), 12.5, 700, counts[i] > 0 ? (i == 0 ? Theme.Primary : Theme.Ink) : Theme.Faint, wrap: false)));
            stack.Children.Add(new Border
            {
                Height = counts[i] == 0 ? 4 : Math.Max(8, 84.0 * counts[i] / most),
                CornerRadius = new CornerRadius(7),
                Background = Kit.B(counts[i] == 0 ? Theme.CardHigh : i == 0 ? Theme.AccentBlock : Theme.Soft(Theme.Primary)),
            });
            column.Children.Add(stack);
            var day = today.AddDays(i);
            var label = Centered(Kit.T(i == 0 ? "Today" : day.ToString("ddd", System.Globalization.CultureInfo.InvariantCulture), 11.5, 600, Theme.Faint, wrap: false));
            label.Margin = new Thickness(0, 6, 0, 0);
            Grid.SetRow(label, 1);
            column.Children.Add(label);
            ToolTipService.SetToolTip(column, $"{Kit.Date(day)}: {Kit.Count(counts[i], "review")}");
            Grid.SetColumn(column, i);
            grid.Children.Add(column);
        }
        var week = counts.Sum();
        return Kit.Card(Kit.Column(12, Kit.Note(week == 0 ? "No reviews in the next 7 days yet" : Kit.Count(week, "review") + " in the next 7 days"), grid));
    }
}
