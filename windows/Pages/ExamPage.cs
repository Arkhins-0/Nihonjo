using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The mock exam of the phone app: a timed test at one JLPT level (vocabulary, grammar, reading and, where this PC
/// has a Japanese voice, listening), laid out for a desktop. The intro picks the level and shows the past tests;
/// the session has the question in the middle, the list of questions at the side, the clock on top and a fixed
/// bar below; the result marks each part and reviews every answer. The test is saved after every answer, so it can
/// be carried on after the app was closed, and the clock counts on meanwhile, as it would in a real exam.
/// Keys: 1 to 4 answer, the arrows move, F flags, Enter goes on, P plays a recording, Esc leaves.
/// </summary>
public sealed partial class ExamPage : PageBase
{
    private enum Mode { Intro, Taking, TimeUp, Result }

    private Mode _mode = Mode.Intro;
    private bool _started;
    private readonly bool _resume;
    private int _level = 5;
    private string? _message;

    /// <summary>A question asked before something is thrown away or ended: "leave", "finish" or "discard".</summary>
    private string? _confirm;

    private Exam? _exam;
    private readonly Dictionary<string, List<int>> _answers = [];
    private readonly HashSet<string> _flagged = [];
    private readonly Dictionary<string, int> _played = [];
    private readonly Dictionary<string, long> _spent = [];
    private int _current;
    private long _startedAt, _shownAt;
    private bool _furigana = true;
    private bool _timedOut;

    private readonly DispatcherTimer _clock = new() { Interval = TimeSpan.FromSeconds(1) };
    private readonly DispatcherTimer _autoplay = new() { Interval = TimeSpan.FromMilliseconds(1200) };
    private TextBlock? _clockText;
    private Border? _playerHost;

    /// <summary>Holds the keyboard focus, so the keys never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    /// <summary>[resume]: go straight into the unfinished test, if there is one.</summary>
    public ExamPage(MainWindow main, bool resume = false) : base(main)
    {
        _resume = resume;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        _clock.Tick += (_, _) => Tick();
        _autoplay.Tick += (_, _) =>
        {
            _autoplay.Stop();
            Play();
        };
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5, VirtualKey.Number6, VirtualKey.Number7, VirtualKey.Number8, VirtualKey.Number9 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4, VirtualKey.NumberPad5, VirtualKey.NumberPad6, VirtualKey.NumberPad7, VirtualKey.NumberPad8, VirtualKey.NumberPad9 };
        for (var i = 0; i < top.Length; i++)
        {
            var index = i;
            OnKey(top[i], () => Digit(index));
            OnKey(pad[i], () => Digit(index));
        }
        OnKey(VirtualKey.Right, () => Move(1));
        OnKey(VirtualKey.Down, () => Move(1));
        OnKey(VirtualKey.Left, () => Move(-1));
        OnKey(VirtualKey.Up, () => Move(-1));
        OnKey(VirtualKey.Enter, Primary);
        OnKey(VirtualKey.F, ToggleFlag);
        OnKey(VirtualKey.P, () => Taking && PlayNow());
        OnKey(VirtualKey.Back, ClearAnswer);
        OnKey(VirtualKey.Delete, ClearAnswer);
    }

    private bool Taking => _mode == Mode.Taking && _exam != null && _confirm == null;

    private void OnKey(VirtualKey key, Func<bool> action)
    {
        var accel = new KeyboardAccelerator { Key = key };
        accel.Invoked += (_, e) =>
        {
            if (FocusManager.GetFocusedElement(XamlRoot) is TextBox) return;
            if (action()) e.Handled = true;
        };
        KeyboardAccelerators.Add(accel);
    }

    private void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    // ---- The page's life

    public override void Shown(object? arg)
    {
        Speaker.Changed -= OnSpeaker;
        Speaker.Changed += OnSpeaker;
        if (!_started)
        {
            _started = true;
            _level = Math.Clamp(S.Store.Level, 1, 5);
            _furigana = S.Store.Readings;
            if (_resume && ExamRecords.InProgress(S.Store) is { } saved)
            {
                Continue(saved);
                return;
            }
        }
        if (_mode == Mode.Taking)
        {
            // Time away is not a question's.
            _shownAt = ExamRecords.Now();
            if (Left() <= 0)
            {
                TimeUp();
                return;
            }
            _clock.Start();
            Render();
            PlayWhenShown();
            return;
        }
        Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Changed -= OnSpeaker;
        _clock.Stop();
        _autoplay.Stop();
        Speaker.Stop();
        if (_mode == Mode.Taking && _exam != null)
        {
            Tally();
            Save();
        }
    }

    /// <summary>Esc closes a question first, then asks before leaving a test, and otherwise goes back a page.</summary>
    public override bool Escape()
    {
        if (_confirm != null)
        {
            _confirm = null;
            Render();
            return true;
        }
        if (_mode == Mode.Taking)
        {
            AskLeave();
            return true;
        }
        return false;
    }

    private void Render()
    {
        _clockText = null;
        _playerHost = null;
        UIElement content = _mode switch
        {
            Mode.Taking when _exam != null => Session(),
            Mode.TimeUp => Scroll(TimeUpView()),
            Mode.Result => Scroll(ResultView()),
            _ => Scroll(IntroView()),
        };
        _anchor.Content = content;
        TakeFocus();
    }

    // ---- Starting, resuming and leaving

    private void Begin()
    {
        _message = null;
        _confirm = null;
        Exam exam;
        try
        {
            exam = new ExamBuilder(S).Build(_level, Speaker.Available);
        }
        catch (Exception e)
        {
            Log.Write("mock exam: " + e);
            _message = "The test could not be put together. Check that the study data is installed and try again.";
            Render();
            return;
        }
        if (exam.Questions.Count == 0)
        {
            _message = $"There are no questions to ask for N{_level} in the study data yet.";
            Render();
            return;
        }
        _exam = exam;
        _answers.Clear();
        _flagged.Clear();
        _played.Clear();
        _spent.Clear();
        _current = 0;
        _timedOut = false;
        _startedAt = _shownAt = ExamRecords.Now();
        ExamRecords.Start(S.Store, exam, _startedAt);
        _mode = Mode.Taking;
        ScrollToTop();
        _clock.Start();
        Render();
        PlayWhenShown();
    }

    /// <summary>Starts the test, asking first when another one is unfinished: it would be thrown away.</summary>
    private void AskStart()
    {
        if (ExamRecords.InProgress(S.Store) != null)
        {
            _confirm = "discard";
            Render();
            return;
        }
        Begin();
    }

    private void Continue(InProgressExam saved)
    {
        _exam = saved.Exam;
        _level = saved.Exam.Config.LevelNumber;
        _answers.Clear();
        foreach (var (id, response) in saved.Answers) _answers[id] = response;
        _flagged.Clear();
        _flagged.UnionWith(saved.Flagged);
        _played.Clear();
        foreach (var (id, plays) in saved.Played) _played[id] = plays;
        _spent.Clear();
        foreach (var (id, ms) in saved.Spent) _spent[id] = ms;
        _current = saved.Current;
        _startedAt = saved.StartedAt;
        _shownAt = ExamRecords.Now();
        _timedOut = false;
        _confirm = null;
        _mode = Mode.Taking;
        ScrollToTop();
        if (Left() <= 0)
        {
            TimeUp();
            return;
        }
        _clock.Start();
        Render();
        PlayWhenShown();
    }

    private void AskLeave()
    {
        _confirm = "leave";
        Speaker.Stop();
        _autoplay.Stop();
        Render();
    }

    private void SaveAndLeave()
    {
        // Hidden() writes the answers once more as the page goes.
        Main.Back();
    }

    private void Discard()
    {
        _clock.Stop();
        _autoplay.Stop();
        Speaker.Stop();
        ExamRecords.ClearInProgress(S.Store);
        _mode = Mode.Intro;
        _confirm = null;
        _exam = null;
        Main.Back();
    }

    // ---- The clock

    private int Left() =>
        _exam?.Config.Minutes is { } minutes ? Math.Max(0, minutes * 60 - (int)((ExamRecords.Now() - _startedAt) / 1000)) : int.MaxValue;

    private static string Clock(int seconds) =>
        seconds >= 3600 ? $"{seconds / 3600}:{seconds % 3600 / 60:00}:{seconds % 60:00}" : $"{seconds / 60}:{seconds % 60:00}";

    private void Tick()
    {
        var left = Left();
        if (_clockText != null)
        {
            _clockText.Text = Clock(left);
            _clockText.Foreground = Kit.B(left <= 300 ? Theme.Wrong : Theme.Ink);
        }
        if (left <= 0) TimeUp();
    }

    /// <summary>The time ran out. Nothing goes in the history until the learner chooses to see the result.</summary>
    private void TimeUp()
    {
        _clock.Stop();
        _autoplay.Stop();
        Speaker.Stop();
        if (_mode == Mode.Taking) Tally();
        Save();
        _mode = Mode.TimeUp;
        _confirm = null;
        ScrollToTop();
        Render();
    }

    /// <summary>The time since the question was shown goes to it; one stretch counts at most ten minutes.</summary>
    private void Tally()
    {
        if (_exam == null || _current >= _exam.Questions.Count) return;
        var now = ExamRecords.Now();
        var id = _exam.Questions[_current].Id;
        _spent[id] = _spent.GetValueOrDefault(id) + Math.Clamp(now - _shownAt, 0, 600_000);
        _shownAt = now;
    }

    private void Save()
    {
        if (_exam == null) return;
        ExamRecords.SaveAnswers(S.Store, new SavedAnswers
        {
            StartedAt = _startedAt,
            Answers = _answers.ToDictionary(a => a.Key, a => a.Value),
            Flagged = [.. _flagged],
            Current = _current,
            Played = _played.ToDictionary(p => p.Key, p => p.Value),
            Spent = _spent.ToDictionary(s => s.Key, s => s.Value),
        });
    }

    // ---- Answering and moving

    private ExamQuestion Question => _exam!.Questions[_current];

    private void Answer(ExamQuestion q, List<int>? response)
    {
        if (response == null || response.Count == 0) _answers.Remove(q.Id);
        else _answers[q.Id] = response;
        Save();
        Render();
    }

    private void Pick(ExamQuestion q, int choice)
    {
        var picked = _answers.TryGetValue(q.Id, out var a) && a.Count == 1 && a[0] == choice;
        Answer(q, picked ? null : new List<int> { choice });
    }

    private bool ClearAnswer()
    {
        if (!Taking) return false;
        Answer(Question, null);
        return true;
    }

    private bool Digit(int index)
    {
        if (!Taking) return false;
        var q = Question;
        if (q.IsOrdering)
        {
            var order = _answers.GetValueOrDefault(q.Id) ?? [];
            var free = PartOrder(q).Where(p => !order.Contains(p)).ToList();
            if (index < free.Count) Answer(q, [.. order, free[index]]);
            return true;
        }
        if (index < q.Choices.Count) Pick(q, index);
        return true;
    }

    private bool Move(int step)
    {
        if (!Taking) return false;
        GoTo(_current + step);
        return true;
    }

    private void GoTo(int index)
    {
        if (_exam == null) return;
        index = Math.Clamp(index, 0, _exam.Questions.Count - 1);
        if (index == _current) return;
        Tally();
        _current = index;
        _autoplay.Stop();
        Speaker.Stop();
        Save();
        Render();
        PlayWhenShown();
    }

    private bool ToggleFlag()
    {
        if (!Taking) return false;
        var id = Question.Id;
        if (!_flagged.Add(id)) _flagged.Remove(id);
        Save();
        Render();
        return true;
    }

    /// <summary>Enter goes on to the next question, or asks to finish from the last one.</summary>
    private bool Primary()
    {
        if (!Taking) return false;
        Next();
        return true;
    }

    private void Next()
    {
        if (_exam == null) return;
        if (_current >= _exam.Questions.Count - 1) AskFinish();
        else GoTo(_current + 1);
    }

    private void AskFinish()
    {
        _confirm = "finish";
        Speaker.Stop();
        _autoplay.Stop();
        Render();
    }

    // ---- Listening

    private void OnSpeaker()
    {
        DispatcherQueue.TryEnqueue(() =>
        {
            if (_mode != Mode.Taking || _playerHost == null || _exam == null) return;
            var q = Question;
            if (q.Audio != null) _playerHost.Child = Player(q);
        });
    }

    /// <summary>A recording starts by itself the first time it is shown, as in the real test, after a moment so passing through doesn't use it up.</summary>
    private void PlayWhenShown()
    {
        _autoplay.Stop();
        if (_mode != Mode.Taking || _exam == null || _confirm != null || !Speaker.Available) return;
        var q = Question;
        if (q.Audio == null || _exam.AudioKey(q) is not { } key || _played.ContainsKey(key)) return;
        _autoplay.Start();
    }

    private int PlaysLeft(ExamQuestion q) =>
        _exam?.AudioKey(q) is { } key ? Math.Max(0, _exam.Config.MaxPlays - _played.GetValueOrDefault(key)) : 0;

    private bool PlayNow()
    {
        Play();
        return true;
    }

    private void Play()
    {
        if (_mode != Mode.Taking || _exam == null || !Speaker.Available) return;
        var q = Question;
        if (q.Audio == null || _exam.AudioKey(q) is not { } key || PlaysLeft(q) == 0) return;
        // Counted when it starts: stopping part-way does not give the play back.
        _played[key] = _played.GetValueOrDefault(key) + 1;
        Save();
        Speaker.Say(q.Audio.ToSpeak(_exam.Config.LevelNumber));
        if (_playerHost != null) _playerHost.Child = Player(q);
    }

    // ---- Finishing

    private sealed class Outcome
    {
        public List<SectionScore> Sections { get; init; } = [];
        public int Correct { get; init; }
        public int Total { get; init; }
        public bool Passed { get; init; }
        public long Seconds { get; init; }
        public bool TimedOut { get; init; }
        public int Percent => Total == 0 ? 0 : Correct * 100 / Total;
    }

    private Outcome? _outcome;

    private void Finish(bool timedOut)
    {
        if (_exam == null) return;
        if (!timedOut && _mode == Mode.Taking) Tally();
        _clock.Stop();
        _autoplay.Stop();
        Speaker.Stop();
        var exam = _exam;
        var sections = new List<SectionScore>();
        foreach (var section in ExamSections.All)
        {
            var questions = exam.Questions.Where(q => q.Section == section).ToList();
            if (questions.Count == 0) continue;
            sections.Add(new SectionScore
            {
                Section = section.ToString(),
                Correct = questions.Count(q => q.IsCorrect(_answers.GetValueOrDefault(q.Id))),
                Total = questions.Count,
            });
        }
        var correct = sections.Sum(s => s.Correct);
        var total = sections.Sum(s => s.Total);
        var level = exam.Config.LevelNumber;
        var passed = PassMark.Passed(level, exam.Config.Mock, sections);
        // A timed test that ran out while the app was away counts its full time, not the time away.
        var elapsed = (ExamRecords.Now() - _startedAt) / 1000;
        var seconds = exam.Config.Minutes is { } minutes ? Math.Min(elapsed, minutes * 60L) : elapsed;
        _outcome = new Outcome { Sections = sections, Correct = correct, Total = total, Passed = passed, Seconds = seconds, TimedOut = timedOut };
        try
        {
            ExamRecords.ClearInProgress(S.Store);
            ExamRecords.Save(S.Store, new ExamAttempt
            {
                FinishedAt = ExamRecords.Now(),
                Title = exam.Config.Title,
                LevelNumber = level,
                Mock = exam.Config.Mock,
                Correct = correct,
                Total = total,
                Passed = passed,
                Sections = sections,
                Seconds = seconds,
            });
            var notebook = new MixUpNotebook(S.Store.Phone);
            foreach (var question in exam.Questions)
            {
                if (question.SourceKind != "grammar" || question.IsOrdering || question.Choices.Count == 0) continue;
                if (!_answers.TryGetValue(question.Id, out var given) || given.Count != 1) continue;
                var picked = given[0];
                if (picked == question.Answer || picked < 0 || picked >= question.Choices.Count) continue;
                if (question.Answer < 0 || question.Answer >= question.Choices.Count) continue;
                notebook.Record(question.SourceId, level, question.Choices[picked], question.Choices[question.Answer], question.Prompt,
                    question.Reason(picked), question.Reason(question.Answer) ?? question.Explanation);
            }
        }
        catch (Exception e)
        {
            Log.Write("mock exam: could not save the result: " + e.Message);
        }
        _timedOut = timedOut;
        _mode = Mode.Result;
        _confirm = null;
        _onlyWrong = false;
        _open.Clear();
        ScrollToTop();
        Render();
    }

    private void SeeTimedOutResult() => Finish(timedOut: true);
}
