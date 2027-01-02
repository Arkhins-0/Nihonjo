using System.Globalization;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// One group of settings from the You section, as a list of rows. Each row has its kanji, its name, a
/// line saying what is set now, and its control at the end. A change is saved at once and the page
/// is drawn again, so the line under the name always tells the truth.
/// </summary>
public sealed partial class SettingsGroupPage : PageBase
{
    private const string WebsiteUrl = "https://nihonjo.arkhins.com/";
    private const string DownloadsUrl = "https://nihonjo.arkhins.com/downloads/";
    private const string SponsorUrl = "https://github.com/sponsors/Arkhins-0";
    private const string CoffeeUrl = "https://buymeacoffee.com/Arkhins";
    private const string SampleSentence = "こんにちは、日本語を勉強しましょう。";

    private static readonly Color Grey = Theme.C(0x55556A);
    private static readonly Color Orange = Theme.C(0xF06A1D);

    private readonly string _key;

    // What the Data page keeps across redraws: a redraw must not lose an update under way.
    private bool _busy;
    private string _line = "";
    private double _fraction;
    private string? _error;
    private string? _note;
    private Color _noteColor;
    private TextBlock? _lineText;
    private Border? _barHost;

    public SettingsGroupPage(MainWindow main, string key) : base(main)
    {
        _key = key;
    }

    private static (string Title, string Glyph) Meta(string key) => key switch
    {
        "course" => ("Course", "講"),
        "lessons" => ("Lessons and practice", "習"),
        "sound" => ("Sound and alerts", "音"),
        "look" => ("Look", "表"),
        "data" => ("Data", "記"),
        _ => ("Help and links", "案"),
    };

    public override void Shown(object? arg)
    {
        if (arg != null) ScrollToTop();
        Set(Scroll(Build(), 880));
    }

    private UIElement Build()
    {
        var (title, glyph) = Meta(_key);
        var page = new StackPanel();
        page.Children.Add(Kit.Header(title, glyph, "You", back: Main.Back));
        switch (_key)
        {
            case "course": Course(page); break;
            case "lessons": Lessons(page); break;
            case "sound": Sound(page); break;
            case "look": Look(page); break;
            case "data": Data(page); break;
            default: Help(page); break;
        }
        return page;
    }

    /// <summary>A setting was changed and saved: the words under it are read again.</summary>
    private void Redraw() => Shown(null);

    private static Color Of(Tint tint) => Theme.Block(tint);

    /// <summary>A row whose choices are pills: they sit on their own line under the words, so they never crowd them.</summary>
    private static FrameworkElement TabRow(string glyph, string title, string detail, Color color, PillTabs tabs)
    {
        tabs.Margin = new Thickness(68, 0, 12, 12);
        tabs.HorizontalAlignment = HorizontalAlignment.Left;
        return Kit.Column(0, Kit.ListRow(glyph, title, detail, color), tabs);
    }

    private static void OpenUrl(string url)
    {
        try
        {
            _ = Launcher.LaunchUriAsync(new Uri(url));
        }
        catch (Exception e)
        {
            Log.Write("open: " + e.Message);
        }
    }

    // ---- Course

    private void Course(StackPanel page)
    {
        var store = S.Store;
        var course = store.Course();
        var today = store.Today;
        var plan = S.Plan().Course;

        // The goal: the level aimed for, and the level the course starts from.
        var all = new[] { 5, 4, 3, 2, 1 };
        var goal = new PillTabs(all.Select(Kit.Level).ToList(), 5 - course.TargetLevel, i =>
        {
            var target = 5 - i;
            store.ChangeCourse(c =>
            {
                c["targetLevel"] = target;
                if (course.StartLevel < target) c["startLevel"] = target;
            });
            Redraw();
        }, i => Theme.Block(Theme.Level(5 - i)));
        var starts = all.Where(l => l >= course.TargetLevel).ToList();
        var start = new PillTabs(starts.Select(Kit.Level).ToList(), Math.Max(0, starts.IndexOf(course.StartLevel)), i =>
        {
            store.ChangeCourse(c => c["startLevel"] = starts[i]);
            Redraw();
        }, i => Theme.Block(Theme.Level(starts[i])));

        // Finish by an exam day, or study with no date at a pace of one's own.
        var dates = CoursePlanner.UpcomingExamDates(today);
        var ownPace = course.Pace != null;
        if (!ownPace && !dates.Contains(course.ExamDate)) dates.Insert(0, course.ExamDate);
        var whenLabels = new List<string> { "No date" };
        whenLabels.AddRange(dates.Select(Kit.Date));
        var when = new PillTabs(whenLabels, ownPace ? 0 : 1 + dates.IndexOf(course.ExamDate), i =>
        {
            store.ChangeCourse(c =>
            {
                if (i == 0) c["ownPace"] = course.Pace?.Id ?? "steady";
                else
                {
                    c.Remove("ownPace");
                    c["examDate"] = dates[i - 1].ToString("yyyy-MM-dd", System.Globalization.CultureInfo.InvariantCulture);
                    if (CoursePlanner.UpcomingExamDates(today).Contains(dates[i - 1])) c["ownDeadline"] = false;
                }
            });
            Redraw();
        });

        var rows = new List<UIElement?>
        {
            TabRow("級", "Goal", course.Levels.Count == 1
                ? $"The course teaches JLPT {Kit.Level(course.TargetLevel)}."
                : $"The course teaches JLPT {Kit.Level(course.StartLevel)} to {Kit.Level(course.TargetLevel)}, one level at a time.", Of(Tint.Kanji), goal),
            TabRow("始", "Start from", course.StartLevel == 5
                ? "From the beginning."
                : $"The levels before {Kit.Level(course.StartLevel)} count as known: their kanji are read without a lesson.", Of(Tint.Kanji), start),
            TabRow("試", "Finish by", ownPace
                ? "No exam date: the same amount every day, for as long as it takes."
                : $"The JLPT is held on the first Sunday of July and December. {Kit.Count(Math.Max(0, course.ExamDate.DayNumber - today.DayNumber), "day")} left.", Of(Tint.Grammar), when),
        };
        // A deadline that isn't a JLPT day: the course is paced to it the same way.
        var picker = new CalendarDatePicker
        {
            PlaceholderText = "Pick a date",
            MinDate = DateTimeOffset.Now.AddDays(8),
            MaxDate = DateTimeOffset.Now.AddYears(5),
            DateFormat = "{day.integer} {month.abbreviated} {year.full}",
            VerticalAlignment = VerticalAlignment.Center,
        };
        Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(picker, "A date of your own");
        if (course.OwnDeadline && !ownPace) picker.Date = new DateTimeOffset(course.ExamDate.ToDateTime(TimeOnly.MinValue));
        picker.DateChanged += (_, e) =>
        {
            if (e.NewDate is not { } date) return;
            var day = DateOnly.FromDateTime(date.LocalDateTime);
            if (!ownPace && day == course.ExamDate) return;
            store.ChangeCourse(c =>
            {
                c.Remove("ownPace");
                c["examDate"] = day.ToString("yyyy-MM-dd", System.Globalization.CultureInfo.InvariantCulture);
                c["ownDeadline"] = true;
            });
            Redraw();
        };
        rows.Add(Kit.ListRow("日", "A date of your own",
            course.OwnDeadline && !ownPace ? $"Your own deadline: {Kit.Date(course.ExamDate)}." : "A deadline that isn't a JLPT day. The course is paced to it the same way.",
            Of(Tint.Grammar), trailing: picker));

        if (ownPace)
        {
            var paces = CoursePace.All;
            var pace = new PillTabs(paces.Select(p => p.Label).ToList(), Math.Max(0, Array.IndexOf(paces, course.Pace)), i =>
            {
                store.ChangeCourse(c => c["ownPace"] = paces[i].Id);
                Redraw();
            });
            var p = course.Pace!;
            rows.Add(TabRow("歩", "Pace", $"{p.Kanji} new kanji, {p.Words} words and {p.Grammar} grammar points a day: {p.Time}.", Of(Tint.Skill), pace));
        }
        else
        {
            var choices = CourseSettings.ReviewDaysChoices;
            var picked = Array.IndexOf(choices, course.ReviewDays);
            var labels = choices.Select(d => d == 0 ? "None" : d + " days").ToList();
            // A number of days the phone kept that isn't one of the choices still shows as it is.
            if (picked < 0)
            {
                labels.Add(course.ReviewDays + " days");
                picked = labels.Count - 1;
            }
            var review = new PillTabs(labels, picked, i =>
            {
                if (i >= choices.Length) return;
                store.ChangeCourse(c => c["reviewDays"] = choices[i]);
                Redraw();
            });
            rows.Add(TabRow("復", "Review before the exam", course.ReviewDays == 0
                ? "New material runs right up to the exam."
                : $"Everything new is met {course.ReviewDays} days before the exam. Those days are for review and mock exams.", Of(Tint.Skill), review));
        }
        page.Children.Add(Kit.ListGroup(rows.ToArray()));

        // What the choices above come to.
        if (plan != null)
        {
            page.Children.Add(Kit.Section("The plan", "計"));
            var perDay = plan.KanjiPerDay * (course.Writes ? 2 : 1) + plan.VocabPerDay;
            var minutes = CoursePlanner.DailyMinutes(perDay);
            string ends, endsDetail;
            if (plan.AllStarted)
            {
                ends = "Done";
                endsDetail = "Everything in the course is started. Your reviews carry on.";
            }
            else if (plan.OwnPace)
            {
                ends = plan.ProjectedFinish is { } end ? Kit.Date(end) : "";
                endsDetail = $"About {Kit.Count(plan.DaysLeft, "day")} of new material at this pace.";
            }
            else
            {
                ends = plan.ProjectedFinish is { } end ? Kit.Date(end) : "";
                endsDetail = plan.BehindSchedule
                    ? "The days kept for review have begun with material left: new material carries on up to the exam."
                    : plan.HeldByDailyMost
                        ? $"Your daily most holds the pace back: this is after {Kit.Date(plan.FinishDate ?? course.ExamDate)}, the day review was to begin."
                        : $"Review begins on {Kit.Date(plan.FinishDate ?? course.ExamDate)}, {Kit.Count(plan.ReviewDays, "day")} before the exam.";
            }
            page.Children.Add(Kit.ListGroup(
                Kit.ListRow("今", "Learning now",
                    plan.AllStarted ? "Nothing new is left." : $"About {Kit.Count(plan.LevelDaysLeft, "day")} of new material left in this level.",
                    Theme.Block(Theme.Level(plan.CurrentLevel)), value: "JLPT " + Kit.Level(plan.CurrentLevel)),
                Kit.ListRow("日", "A day",
                    plan.ExamReached ? "The exam date is here: nothing new, reviews only."
                        : $"{Kit.Count(plan.KanjiPerDay, "new kanji", "new kanji")}, {Kit.Count(plan.VocabPerDay, "word")}, {Kit.Count(plan.GrammarPerDay, "grammar point")} and {Kit.Count(plan.ReadingPerDay, "reading passage")}."
                          + (minutes > CoursePlanner.HeavyDayMinutes ? " That is a lot to keep up every day." : ""),
                    Of(Tint.Sentences), value: plan.ExamReached || perDay == 0 ? null : $"about {minutes} min"),
                Kit.ListRow("終", "New material ends", endsDetail, Of(Tint.Skill), value: ends)));
        }

        // How new kanji are learned. The setting belongs to the course, so the phone follows it too.
        page.Children.Add(Kit.Section("New kanji", "書"));
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("書", "Learn new kanji by writing",
                course.Writes ? "New kanji are written stroke by stroke, then come back on flashcards. The phone does the same."
                              : "New kanji are learned on flashcards. The phone does the same.",
                Of(Tint.Kanji), trailing: Kit.Switch(course.Writes, on =>
                {
                    store.ChangeCourse(c => c["learnByWriting"] = on);
                    Redraw();
                }, "Learn new kanji by writing", Of(Tint.Kanji)))));

        // The most a day, whatever the date asks.
        page.Children.Add(Kit.Section("Daily most", "限"));
        var kanji = course.MaxKanji ?? 0;
        var words = course.MaxWords ?? 0;
        var passages = course.MaxReading ?? 0;
        var reviews = store.MostReviews;
        var hour = Math.Clamp(store.ResetHour, 0, 8);
        void Most(string key, int value) => store.ChangeCourse(c =>
        {
            if (value <= 0) c.Remove(key);
            else c[key] = value;
        });
        static string NoLimit(int value) => value == 0 ? "No limit" : value.ToString();
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("字", "Most new kanji a day",
                kanji == 0 ? "As many as the plan asks for (never more than 15)." : $"Never more than {kanji} a day, even when the date asks for more.",
                Of(Tint.Kanji), trailing: Kit.Stepper(kanji, 0, 15, 1, v => { Most("maxKanjiPerDay", v); Redraw(); }, "Most new kanji a day", NoLimit)),
            Kit.ListRow("語", "Most new words a day",
                words == 0 ? "As many as the plan asks for (never more than 40)." : $"Never more than {words} a day, even when the date asks for more.",
                Of(Tint.Words), trailing: Kit.Stepper(words, 0, 40, 5, v => { Most("maxWordsPerDay", v); Redraw(); }, "Most new words a day", NoLimit)),
            Kit.ListRow("読", "Most reading passages a day",
                passages == 0 ? "As many as the plan asks for (never more than 5)." : $"Never more than {passages} a day.",
                Of(Tint.Sentences), trailing: Kit.Stepper(passages, 0, 5, 1, v => { Most("maxReadingPerDay", v); Redraw(); }, "Most reading passages a day", NoLimit)),
            Kit.ListRow("復", "Most reviews a day",
                $"Up to {reviews} reviews a day on this PC. The rest wait for tomorrow.",
                Of(Tint.Grammar), trailing: Kit.Stepper(reviews, 50, 500, 25, v => { store.MostReviews = v; Redraw(); }, "Most reviews a day")),
            Kit.ListRow("時", "A study day starts at",
                hour == 0 ? "Midnight. Studying after it counts for the new day." : $"Studying before {hour}:00 counts for the day before.",
                Of(Tint.Skill), trailing: Kit.Stepper(hour, 0, 8, 1, v => { store.ResetHour = v; Redraw(); }, "A study day starts at", h => $"{h}:00"))));
    }

    // ---- Lessons and practice

    private void Lessons(StackPanel page)
    {
        var store = S.Store;
        var color = Of(Tint.Sentences);
        var modes = new[]
        {
            (Key: "known", Label: "Learned kanji", Detail: "Furigana for the kanji you know. Words with a kanji you haven't learned are in kana; readings show over the rest."),
            (Key: "always", Label: "Every kanji", Detail: "Furigana everywhere. Every word in its kanji, with the reading over it."),
            (Key: "never", Label: "Never", Detail: "No furigana. You read every kanji yourself."),
        };
        var mode = Math.Max(0, Array.FindIndex(modes, m => m.Key == store.ReadingMode));
        var readings = new PillTabs(modes.Select(m => m.Label).ToList(), mode, i =>
        {
            store.ReadingMode = modes[i].Key;
            Main.Restyle();
        });

        page.Children.Add(Kit.ListGroup(
            TabRow("読", "Readings over kanji", modes[mode].Detail, color, readings)));
    }

    // ---- Sound and alerts

    private string? _voiceNote;

    private void Sound(StackPanel page)
    {
        var store = S.Store;
        var color = Of(Tint.Dialogue);
        if (!Speaker.Available)
        {
            // No Japanese voice in Windows: nothing can be said until one is added.
            var add = Kit.Pill(Speaker.Installing ? "Adding…" : "Add the Japanese voice", AddVoice, Theme.AccentBlock, 36);
            add.IsEnabled = !Speaker.Installing;
            page.Children.Add(Kit.ListGroup(
                Kit.ListRow("声", "This PC has no Japanese voice yet",
                    "Nihonjo reads Japanese aloud with Windows' own Japanese voices. Windows adds them for free (about 60 MB) and asks you first.",
                    color, trailing: add),
                Kit.ListRow("設", "Or add it in Windows settings",
                    "Time and language › Speech › Manage voices › Add voices › Japanese", Grey,
                    trailing: Kit.Pill("Open", () => OpenUrl("ms-settings:speech"), height: 36)),
                Kit.ListRow("探", "Look again", "After adding the voice in Windows settings.", Grey,
                    trailing: Kit.Pill("Look", LookForVoice, height: 36))));
            if (Speaker.Installing)
            {
                var wait = Kit.SoftNote("Windows is downloading the Japanese voices. This takes a minute or two; you can keep studying.", color, "Adding the voice");
                wait.Margin = new Thickness(0, 12, 0, 0);
                page.Children.Add(wait);
            }
            else if (_voiceNote != null)
            {
                var note = Kit.SoftNote(_voiceNote, Theme.Wrong, "The voice was not added");
                note.Margin = new Thickness(0, 12, 0, 0);
                page.Children.Add(note);
            }
            return;
        }

        var speeds = new PillTabs(["Normal", "Slow"], store.SpeechSlow ? 1 : 0, i =>
        {
            store.SpeechSlow = i == 1;
            Main.UseVoices();
            Speaker.Say(SampleSentence);
            Redraw();
        });
        var rows = new List<UIElement?>
        {
            Kit.ListRow("音", "Read answers aloud",
                store.Speak ? "The answer is read aloud when it shows." : "Answers are not read aloud.",
                color, trailing: Kit.Switch(store.Speak, on => { store.Speak = on; Redraw(); }, "Read answers aloud", color)),
            TabRow("遅", "Speed", store.SpeechSlow ? "Slow: three quarters of the voice's speed" : "As the voice speaks", color, speeds),
        };
        var voices = Speaker.Voices;
        rows.Add(VoiceRow("声", "Women's voice", voices.Where(v => v.Woman).ToList(), store.VoiceWoman, id => store.VoiceWoman = id,
            "No women's voice in Windows: women speak higher in the men's voice.", "F", color));
        rows.Add(VoiceRow("人", "Men's voice", voices.Where(v => !v.Woman).ToList(), store.VoiceMan, id => store.VoiceMan = id,
            "No men's voice in Windows: men speak lower in the women's voice.", "M", color));
        page.Children.Add(Kit.ListGroup(rows.ToArray()));

        var more = Kit.Note("The voices are Windows' own. More can be added in Windows settings, under Time and language, Speech.", 12.5);
        more.Margin = new Thickness(8, 14, 8, 0);
        page.Children.Add(more);
    }

    /// <summary>One voice row: the voices to pick from as tabs when there are several, and a button that says a line in it.</summary>
    private FrameworkElement VoiceRow(string glyph, string title, List<VoiceChoice> choices, string chosen, Action<string> choose,
        string none, string speaker, Color color)
    {
        var sample = new SpeakText(SampleSentence, SampleSentence, [speaker]);
        var tryIt = Kit.Pill("Try it", () => Speaker.Say(sample), height: 36);
        if (choices.Count == 0) return Kit.ListRow(glyph, title, none, Grey, trailing: tryIt);
        var current = Math.Max(0, choices.FindIndex(c => c.Id == chosen));
        if (choices.Count == 1) return Kit.ListRow(glyph, title, choices[0].Name, color, trailing: tryIt);
        var tabs = new PillTabs(choices.Select(c => c.Name).ToList(), current, i =>
        {
            choose(choices[i].Id);
            Main.UseVoices();
            Speaker.Say(sample);
            Redraw();
        });
        tabs.Margin = new Thickness(68, 0, 12, 12);
        tabs.HorizontalAlignment = HorizontalAlignment.Left;
        return Kit.Column(0, Kit.ListRow(glyph, title, choices[current].Name, color, trailing: tryIt), tabs);
    }

    private async void AddVoice()
    {
        if (Speaker.Installing) return;
        _voiceNote = null;
        var adding = Speaker.InstallVoice();
        Redraw();
        _voiceNote = await adding;
        // With a voice, every page gets its play buttons.
        if (Speaker.Available) Main.Restyle();
        else Redraw();
    }

    private void LookForVoice()
    {
        Speaker.Refresh();
        if (Speaker.Available)
        {
            _voiceNote = null;
            Main.Restyle();
            return;
        }
        _voiceNote = "Windows still shows no Japanese voice. If you just added it, close Nihonjo and open it again.";
        Redraw();
    }

    // ---- Look

    private void Look(StackPanel page)
    {
        var store = S.Store;
        var themes = new (string Key, string Label, string Detail)[]
        {
            ("system", "System", "Follows Windows"),
            ("light", "Light", "Light pages"),
            ("dark", "Dark", "Dark pages"),
            ("black", "Black", "Pure black pages"),
        };
        var current = Math.Max(0, Array.FindIndex(themes, t => t.Key == store.Theme));
        var tabs = new PillTabs(themes.Select(t => t.Label).ToList(), current, i =>
        {
            store.Theme = themes[i].Key;
            Main.Restyle();
        });
        page.Children.Add(Kit.ListGroup(TabRow("色", "Theme", themes[current].Detail, Grey, tabs)));

        page.Children.Add(Kit.Section("Accent colour", "色"));
        var picked = Theme.AccentOf(store.Accent).Key;
        var cells = Theme.Accents.Select(a => (UIElement?)Swatch(a, a.Key == picked)).ToArray();
        page.Children.Add(Kit.Card(Kit.Tiles(5, 10, cells), 14));

        var note = Kit.Note("The accent changes buttons, tabs, the page kanji and progress. The study colours stay as they are.", 13);
        note.Margin = new Thickness(6, 14, 6, 0);
        page.Children.Add(note);
    }

    /// <summary>One accent: a solid cell in its own deep colour with its kanji and name, marked when it is the one in use.</summary>
    private FrameworkElement Swatch(AccentColor accent, bool picked)
    {
        var fill = Theme.C(accent.Light);
        var inner = new Grid { Margin = new Thickness(12, 10, 12, 10) };
        var words = Kit.Column(2,
            Kit.J(accent.Glyph, 30, 700, Theme.White, wrap: false),
            Kit.T(accent.Title, 13, 700, Theme.White, wrap: false));
        words.VerticalAlignment = VerticalAlignment.Bottom;
        inner.Children.Add(words);
        if (picked)
        {
            var tick = Kit.Icon(Kit.CheckIcon, 14, Theme.White);
            tick.HorizontalAlignment = HorizontalAlignment.Right;
            tick.VerticalAlignment = VerticalAlignment.Top;
            inner.Children.Add(tick);
        }
        var button = Kit.Press(inner, fill, picked ? null : () =>
        {
            S.Store.Accent = accent.Key;
            Main.Restyle();
        }, 20, accent.Title);
        button.Height = 96;
        if (picked)
        {
            // A border is allowed here: it is a state, the accent in use.
            var edge = Kit.B(Theme.Ink);
            button.BorderThickness = new Thickness(1.5);
            button.BorderBrush = edge;
            foreach (var resource in new[] { "ButtonBorderBrush", "ButtonBorderBrushPointerOver", "ButtonBorderBrushPressed", "ButtonBorderBrushDisabled" })
                button.Resources[resource] = edge;
            button.Resources["ButtonBackgroundPointerOver"] = Kit.B(fill);
            button.Resources["ButtonBackgroundPressed"] = Kit.B(fill);
        }
        return button;
    }

    // ---- Data

    private static string Capital(string s) => s.Length == 0 ? s : char.ToUpperInvariant(s[0]) + s[1..];

    private void Data(StackPanel page)
    {
        var installed = StudyData.Installed();
        var versions = installed.Count == 0
            ? "Not installed yet."
            : string.Join(" · ", installed.OrderBy(kv => kv.Key).Select(kv => $"{Capital(kv.Key)} {kv.Value}"));
        // The kana voice and the kanji pictures are not needed to start; say when they are missing.
        var missing = StudyData.Optional.Where(name => !installed.ContainsKey(name)).Select(Capital).ToList();
        if (installed.Count > 0 && missing.Count > 0) versions += $" · {string.Join(" and ", missing).ToLowerInvariant()} not installed: check for new study data to get them";

        var check = Kit.Pill("Check for new study data", CheckForData, height: 36);
        check.IsEnabled = !_busy;

        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("落", "Study data", versions, Of(Tint.Words), trailing: check),
            Kit.ListRow("記", "Back up progress",
                @"Saves a backup file to Documents\Nihonjo. The phone app can open it too.",
                Of(Tint.Words), trailing: Kit.Pill("Back up", BackUp, height: 36)),
            Kit.ListRow("戻", "Restore from a backup",
                "Replaces this PC's progress with a backup file from this PC or the phone.",
                Of(Tint.Words), trailing: Kit.Pill("Choose a file", ChooseBackup, height: 36)),
            Kit.ListRow("開", "Open the data folder", Paths.Root, Grey,
                trailing: Kit.Pill("Open", OpenDataFolder, height: 36))));

        if (_restoreFile != null)
        {
            // Asked once more: a restore throws away what is here.
            var buttons = Kit.Row(8,
                Kit.Pill("Cancel", () => { _restoreFile = null; Redraw(); }, height: 40),
                Kit.Pill("Replace this PC's progress", Restore, Theme.Wrong, 40));
            buttons.Margin = new Thickness(0, 12, 0, 0);
            var ask = Kit.TintCard(Kit.Column(4,
                Kit.T("Replace this PC's progress with this backup?", 16, 700),
                Kit.T(Path.GetFileName(_restoreFile) + ". Everything studied on this PC and not in the backup is lost. " +
                      "Signed in, the next sync asks which copy to keep.", 14, 500, Theme.Ink),
                buttons), Theme.Wrong, 18);
            ask.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(ask);
        }
        if (_busy)
        {
            _lineText = Kit.Note(_line, 13.5);
            _barHost = new Border { Child = Kit.Bar(_fraction, Theme.AccentBlock) };
            var progress = Kit.Card(Kit.Column(10, _lineText, _barHost), 18, 20);
            progress.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(progress);
        }
        else
        {
            _lineText = null;
            _barHost = null;
        }
        if (_error != null)
        {
            var error = Kit.SoftNote(_error, Theme.Wrong, "The study data could not be updated");
            error.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(error);
        }
        if (_note != null)
        {
            var note = Kit.SoftNote(_note, _noteColor);
            note.Margin = new Thickness(0, 12, 0, 0);
            page.Children.Add(note);
        }
    }

    private async void CheckForData()
    {
        if (_busy) return;
        _busy = true;
        _error = null;
        _note = null;
        _line = "Looking for the newest study data…";
        _fraction = 0;
        Redraw();
        try
        {
            var changed = await StudyData.Update((line, fraction) => DispatcherQueue.TryEnqueue(() =>
            {
                _line = line;
                _fraction = fraction;
                if (_lineText != null) _lineText.Text = line;
                if (_barHost != null) _barHost.Child = Kit.Bar(fraction, Theme.AccentBlock);
            }));
            _busy = false;
            if (changed > 0)
            {
                Main.Reload();
                return;
            }
            _note = "The study data is up to date.";
            _noteColor = Theme.Right;
            if (StudyData.OptionalProblem is { } problem)
            {
                _note = problem;
                _noteColor = Theme.Wrong;
            }
        }
        catch (Exception e)
        {
            Log.Write("update: " + e);
            _busy = false;
            _error = "Check the internet connection and try again.";
        }
        Redraw();
    }

    /// <summary>The progress as one backup file, the same kind the phone app makes and opens.</summary>
    private void BackUp()
    {
        _error = null;
        try
        {
            var folder = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments), "Nihonjo");
            Directory.CreateDirectory(folder);
            var file = Path.Combine(folder, $"nihonjo-progress-{DateTime.Now.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture)}.nihonjo");
            S.Store.Phone.Export(file);
            _note = "Your progress was saved to " + file + ".";
            _noteColor = Theme.Right;
        }
        catch (Exception e)
        {
            Log.Write("backup: " + e);
            _note = "Your progress could not be saved. Check that the Documents folder can be written to.";
            _noteColor = Theme.Wrong;
        }
        Redraw();
    }

    private string? _restoreFile;

    private async void ChooseBackup()
    {
        try
        {
            var picker = new Windows.Storage.Pickers.FileOpenPicker { SuggestedStartLocation = Windows.Storage.Pickers.PickerLocationId.DocumentsLibrary };
            picker.FileTypeFilter.Add(".nihonjo");
            picker.FileTypeFilter.Add(".zip");
            WinRT.Interop.InitializeWithWindow.Initialize(picker, WinRT.Interop.WindowNative.GetWindowHandle(Main));
            var file = await picker.PickSingleFileAsync();
            if (file == null) return;
            _restoreFile = file.Path;
            _note = null;
            _error = null;
        }
        catch (Exception e)
        {
            Log.Write("choose backup: " + e.Message);
            _note = "The file could not be opened.";
            _noteColor = Theme.Wrong;
        }
        Redraw();
    }

    private void Restore()
    {
        var file = _restoreFile;
        _restoreFile = null;
        if (file == null) return;
        try
        {
            // The backup is checked before it takes the place of what is here; what it replaced is kept once beside it.
            S.Store.Phone.Import(file);
            _note = "The backup is in place: " + Path.GetFileName(file) + ".";
            _noteColor = Theme.Right;
        }
        catch (BackupException e)
        {
            _note = e.Message.Replace("then sync again", "then restore again").Replace("then sync here again", "then make a new backup there");
            _noteColor = Theme.Wrong;
        }
        catch (Exception e)
        {
            Log.Write("restore: " + e);
            _note = "That file is not a Nihonjo backup. Nothing was changed.";
            _noteColor = Theme.Wrong;
        }
        Redraw();
    }

    private void OpenDataFolder()
    {
        try
        {
            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(Paths.Root) { UseShellExecute = true });
        }
        catch (Exception e)
        {
            Log.Write("open folder: " + e.Message);
        }
    }

    // ---- Help and links

    private void Help(StackPanel page)
    {
        page.Children.Add(Kit.Section("Keyboard shortcuts", "鍵"));
        page.Children.Add(Kit.Card(Kit.Column(14,
            Shortcut(["Ctrl", "1–5"], "Go to Study, Practice, Library, Progress or You"),
            Shortcut(["Alt", "1–5"], "The same, when another program has taken Ctrl 1–5"),
            Shortcut(["Ctrl", "F"], "Search the dictionary"),
            Shortcut(["Ctrl", ","], "Open You"),
            Shortcut(["Esc"], "Go back a page"),
            Shortcut(["Alt", "←"], "Go back a page"),
            Shortcut(["Ctrl", "Enter"], "Start today's study"),
            Shortcut(["Space"], "Show the answer"),
            Shortcut(["1–4"], "Grade a card: Again, Hard, Good, Easy"),
            Shortcut(["Enter"], "Continue")), 20));

        page.Children.Add(Kit.Section("Links", "網"));
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("網", "Website", "nihonjo.arkhins.com", Of(Tint.Kanji), onClick: () => OpenUrl(WebsiteUrl)),
            Kit.ListRow("落", "Downloads", "nihonjo.arkhins.com/downloads", Of(Tint.Words), onClick: () => OpenUrl(DownloadsUrl)),
            Kit.ListRow("援", "Sponsor", "Support Nihonjo on GitHub Sponsors", Of(Tint.Dialogue), onClick: () => OpenUrl(SponsorUrl)),
            Kit.ListRow("茶", "Buy me a coffee", "A one-off thank you", Of(Tint.Grammar), onClick: () => OpenUrl(CoffeeUrl))));

        page.Children.Add(Kit.Section("About", "情"));
        var version = typeof(MainWindow).Assembly.GetName().Version?.ToString(3) ?? "";
        page.Children.Add(Kit.ListGroup(
            Kit.ListRow("新", "What's new", "What changed in each version", Of(Tint.Sentences), onClick: () => Main.Push(new WhatsNewPage(Main))),
            new UpdateRow(),
            Kit.ListRow("情", "Credits", "Nihonjo is made by Arkhins Studio. The full list is on the website.", Grey, onClick: () => OpenUrl(WebsiteUrl)),
            Kit.ListRow("版", "Version", "Nihonjo for Windows", Grey, value: version)));
    }

    /// <summary>One shortcut: its keys, then what they do.</summary>
    private static Grid Shortcut(string[] keys, string text)
    {
        var grid = new Grid { ColumnSpacing = 16 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(150) });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        var row = Kit.Row(4, keys.Select(k => (UIElement?)Kit.Key(k)).ToArray());
        row.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(row);
        var words = Kit.T(text, 14, 500, Theme.Ink);
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 1);
        grid.Children.Add(words);
        return grid;
    }
}
