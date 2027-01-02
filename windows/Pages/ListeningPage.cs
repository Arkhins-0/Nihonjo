using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// A listening session, made for the keyboard: a recording is played and never shown, the answer is picked
/// (1 to 4), checked (Enter), and only then what was said is written out, with a reason for every choice.
/// Space plays or stops it, S plays it slowly, Enter goes on. The first time a question type comes up, its
/// worked example is shown before it, as each part of the real paper starts with one. The same rules as the
/// phone app's listening session; finishing notes today as studied, ticks the recordings done, and moves the
/// day's dialogue on when that is what was played.
/// </summary>
public sealed partial class ListeningPage : PageBase
{
    private ListeningConfig _config;
    private List<ListeningQuestion> _questions = [];
    private readonly Dictionary<string, ListeningResponse> _responses = [];
    private Dictionary<ListeningType, List<ListeningQuestion>> _examples = [];
    private HashSet<string> _seen = [];
    private int _current;
    private int? _selected;
    private bool _finished;
    private bool _built;
    private bool _confirmLeave;

    /// <summary>The question type's worked example on screen; First when it waits in front of the type's first question.</summary>
    private (ListeningType Type, List<ListeningQuestion> Questions, bool First)? _example;

    /// <summary>The page's own Furigana chip: off hides every reading here. Not saved.</summary>
    private bool _furigana = true;

    /// <summary>Read along: the words on screen while they are said, before answering. Stays on for the drill.</summary>
    private bool _readAlong;

    // What shows the recording being said, updated in place as the voice moves on.
    private FontIcon? _playIcon;
    private TextBlock? _playLabel;
    private SpeakText? _audio;
    private readonly Dictionary<int, Border> _bubbles = [];

    private readonly List<UIElement> _actions = [];

    /// <summary>Holds the keyboard focus, so Space and the numbers never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    public ListeningPage(MainWindow main, ListeningConfig config) : base(main)
    {
        _config = config;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4 };
        for (var i = 0; i < top.Length; i++)
        {
            var index = i;
            OnKey(top[i], () => Pick(index));
            OnKey(pad[i], () => Pick(index));
        }
        OnKey(VirtualKey.Enter, Go);
        OnKey(VirtualKey.Space, TogglePlay);
        OnKey(VirtualKey.S, () => PlayCurrent(slow: true));
        OnKey(VirtualKey.D, DontKnow);
        OnKey(VirtualKey.F, ToggleFurigana);
        OnKey(VirtualKey.A, AKey);
        OnKey(VirtualKey.E, ToggleExample);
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

    private void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    // ---- Life of the page

    public override void Shown(object? arg)
    {
        Speaker.Changed -= OnSpeaking;
        Speaker.Changed += OnSpeaking;
        if (!_built)
        {
            _built = true;
            Begin();
        }
        else Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Changed -= OnSpeaking;
        Speaker.Stop();
    }

    /// <summary>Esc closes an example; once something was answered it asks before leaving (a drill isn't saved); then goes back.</summary>
    public override bool Escape()
    {
        if (_example != null)
        {
            CloseExample();
            return true;
        }
        if (!_finished && _questions.Count > 0 && _responses.Count > 0 && !_confirmLeave)
        {
            _confirmLeave = true;
            Render();
            return true;
        }
        return false;
    }

    private void Leave()
    {
        if (!Escape()) Main.Back();
    }

    private bool Readings => _furigana && S.Store.Readings;

    private int Level => _config.Level;

    private ListeningQuestion Question => _questions[_current];

    private ListeningResponse? ResponseOf(ListeningQuestion q) => _responses.GetValueOrDefault(q.Id);

    // ---- The session

    private void Begin()
    {
        Listening.Use(S.Course);
        Speaker.Stop();
        _responses.Clear();
        _current = 0;
        _selected = null;
        _example = null;
        _finished = false;
        _confirmLeave = false;
        _questions = Listening.Build(S.Course, _config, Speaker.Available, () => S.Store.GrammarLearned().Keys.ToHashSet());
        _examples = Listening.Examples(Listening.Items(S.Course, Level));
        _seen = Listening.Seen(S.Store);
        Open();
    }

    /// <summary>
    /// Plays the question now on screen. The first time its type comes up, the type's worked example is shown
    /// before it, as each part of the real paper starts with one.
    /// </summary>
    private void Open()
    {
        _selected = null;
        if (_questions.Count == 0)
        {
            Render();
            return;
        }
        var type = ListeningType.Of(Question.Kind);
        if (type != null && !_seen.Contains(type.Key) && _examples.TryGetValue(type, out var example))
        {
            _seen.Add(type.Key);
            try
            {
                Listening.SaveSeen(S.Store, _seen);
            }
            catch (Exception e)
            {
                Log.Write("listening seen: " + e.Message);
            }
            _example = (type, example, true);
            Render();
            return;
        }
        Render();
        PlayCurrent(slow: false);
    }

    private bool HasExample => _example == null && ListeningType.Of(Question.Kind) is { } type && _examples.ContainsKey(type);

    private void ToggleExample()
    {
        if (_finished || _questions.Count == 0 || _confirmLeave) return;
        if (_example != null) CloseExample();
        else ShowExample();
    }

    private void ShowExample()
    {
        if (!HasExample) return;
        var type = ListeningType.Of(Question.Kind)!;
        Speaker.Stop();
        _example = (type, _examples[type], false);
        Render();
    }

    private void CloseExample()
    {
        if (_example is not { } example) return;
        Speaker.Stop();
        _example = null;
        Render();
        // The question waited behind its type's first example; one opened from a question was already heard.
        if (example.First) PlayCurrent(slow: false);
    }

    private void Pick(int index)
    {
        if (_finished || _example != null || _confirmLeave || _questions.Count == 0) return;
        var q = Question;
        if (ResponseOf(q) != null || index >= q.Choices.Count) return;
        _selected = index;
        Render();
    }

    private void Check()
    {
        if (_selected is not { } choice) return;
        Answer(choice);
    }

    /// <summary>Not knowing is an answer too: it shows what was said and counts as wrong.</summary>
    private void DontKnow()
    {
        if (_finished || _example != null || _confirmLeave || _questions.Count == 0 || ResponseOf(Question) != null) return;
        Answer(-1);
    }

    private void Answer(int choice)
    {
        var q = Question;
        // The first answer stands: a second one doesn't change it.
        if (ResponseOf(q) != null) return;
        _responses[q.Id] = new ListeningResponse(choice, choice == q.Answer);
        _selected = null;
        Render();
    }

    private void Go()
    {
        if (_confirmLeave)
        {
            _confirmLeave = false;
            Render();
            return;
        }
        if (_questions.Count == 0) return;
        if (_finished)
        {
            Main.Back();
            return;
        }
        if (_example != null)
        {
            CloseExample();
            return;
        }
        if (ResponseOf(Question) == null) Check();
        else Next();
    }

    private void Next()
    {
        Speaker.Stop();
        var previous = Question;
        if (_current == _questions.Count - 1)
        {
            Complete();
            _finished = true;
            Render();
            return;
        }
        _current++;
        // The questions of one recording share it: it isn't played again for each.
        if (!ReferenceEquals(Question.Audio, previous.Audio)) Open();
        else
        {
            _selected = null;
            Render();
        }
    }

    /// <summary>A finished session (the day's dialogue too) counts as a day studied; every recording asked shows as done.</summary>
    private void Complete()
    {
        try
        {
            Listening.Finish(S.Store, _questions.Select(q => q.ItemId).OfType<string>(), _config.DayDialogue);
        }
        catch (Exception e)
        {
            Log.Write("listening done: " + e.Message);
        }
    }

    private void Again()
    {
        if (_questions.Count == 0) return;
        Begin();
    }

    private void Train(ListeningSkill skill)
    {
        _config = _config with { Drill = ListeningDrill.JlptMix, Skill = skill.Key, ItemId = null, DayDialogue = false };
        Begin();
    }

    private void ToggleFurigana()
    {
        if (_questions.Count == 0) return;
        _furigana = !_furigana;
        Render();
    }

    private void AKey()
    {
        if (_finished) Again();
        else ToggleReadAlong();
    }

    private void ToggleReadAlong()
    {
        if (_questions.Count == 0 || _finished || _example != null) return;
        _readAlong = !_readAlong;
        Render();
    }

    // ---- The voice

    private SpeakText? TextOf(ListeningQuestion? q) => q?.Audio?.ToSpeak(Level);

    private ListeningQuestion? Showing => _finished || _questions.Count == 0 ? null : _example?.Questions.FirstOrDefault() ?? Question;

    private bool IsPlaying => _audio != null && _audio.Same(Speaker.Speaking);

    private void PlayCurrent(bool slow)
    {
        if (_finished || _questions.Count == 0 || _confirmLeave) return;
        var text = TextOf(Showing);
        if (text == null || !Speaker.Available) return;
        Speaker.Say(text, slow ? Math.Min(Speaker.Rate, 0.75) : null);
    }

    private void TogglePlay()
    {
        if (_finished || _questions.Count == 0 || _confirmLeave) return;
        var text = TextOf(Showing);
        if (text == null) return;
        if (text.Same(Speaker.Speaking)) Speaker.Stop();
        else PlayCurrent(slow: false);
    }

    private void OnSpeaking() => DispatcherQueue.TryEnqueue(UpdatePlaying);

    /// <summary>The play button and the line being said, brought up to date without drawing the page again.</summary>
    private void UpdatePlaying()
    {
        var playing = IsPlaying;
        if (_playIcon != null) _playIcon.Glyph = playing ? Kit.StopIcon : Kit.PlayIcon;
        if (_playLabel != null) _playLabel.Text = playing ? "Listening…" : _playLabelText;
        var line = playing ? Speaker.SpeakingLine : null;
        foreach (var (index, box) in _bubbles) ListeningUi.Light(box, line == index);
    }

    private string _playLabelText = "Listen, then answer";

    // ---- Drawing

    private void Render()
    {
        _bubbles.Clear();
        _actions.Clear();
        _playIcon = null;
        _playLabel = null;
        _audio = null;
        if (_questions.Count == 0) _anchor.Content = Scroll(Empty(), 900);
        else if (_finished) _anchor.Content = Scroll(Results(), 1120);
        else _anchor.Content = Frame();
        TakeFocus();
    }

    private UIElement Empty()
    {
        var column = Kit.Column(14);
        column.Children.Add(Kit.Header(_config.Name, "聴", "Listening", null, Main.Back));
        if (!Speaker.Available)
        {
            column.Children.Add(Kit.SoftNote("Listening is played by a Japanese voice, and Windows has none on this PC yet. " +
                "Add Windows' free Japanese voice, then come back.", Theme.Of(Tint.Dialogue), "No Japanese voice on this PC"));
            column.Children.Add(Kit.Main("Add the Japanese voice", Main.OpenSound, null, 48));
        }
        else
        {
            column.Children.Add(Kit.SoftNote(_config.Drill.UsesPool && _config.Studied
                    ? "There is nothing to ask from what you have learned at this level. Learn some grammar first, or choose JLPT syllabus on the Listening page."
                    : "There is nothing to listen to at this level for this drill yet.",
                Theme.Of(Tint.Dialogue), "Nothing to listen to yet"));
            column.Children.Add(Kit.Pill("Back", Main.Back, null, 44, "Esc"));
        }
        return column;
    }

    private FrameworkElement Frame()
    {
        var violet = Theme.Of(Tint.Dialogue);
        var inExample = _example != null;
        var q = Showing!;
        var response = inExample ? new ListeningResponse(q.Answer, true) : ResponseOf(q);

        var tools = Kit.Row(8);
        if (!inExample)
        {
            if (HasExample) tools.Children.Add(Kit.Pill("Example", ShowExample, null, 36, "E"));
            tools.Children.Add(Toggle("Read along", "A", _readAlong, ToggleReadAlong, violet));
        }
        tools.Children.Add(Kit.FuriganaChip(_furigana, () => ToggleFurigana(), violet));

        var eyebrow = inExample ? "Example" : $"Question {_current + 1} of {_questions.Count}";
        var header = inExample
            ? Kit.Header(_example!.Value.Type.Title, "例", "Example", Listening.SpeedLabel(Level), Leave, tools)
            : Kit.Header(_config.Name, "聴", eyebrow, Listening.SpeedLabel(Level), Leave, tools);
        header.Margin = new Thickness(0, 0, 0, 12);

        var top = new StackPanel();
        top.Children.Add(header);
        if (!inExample) top.Children.Add(Segments());

        // The recording on the left: play, and what was said; the question on the right.
        var left = Kit.Column(16, Player(q, response != null || inExample));
        if (Transcript(q, response != null || inExample) is { } transcript) left.Children.Add(transcript);

        var right = Kit.Column(14);
        if (_confirmLeave) right.Children.Add(ConfirmLeave());
        if (inExample) right.Children.Add(HowItGoes(_example!.Value.Type));
        right.Children.Add(Kit.Note(q.Kind.Instruction(), 14));
        foreach (var each in inExample ? _example!.Value.Questions : new List<ListeningQuestion> { q })
        {
            var answered = inExample ? new ListeningResponse(each.Answer, true) : response;
            if (each.Prompt.Length > 0) right.Children.Add(Furigana.Markup(each.Prompt, 22, Readings, weight: 500));
            right.Children.Add(Choices(each, answered, inExample));
            if (answered != null)
                right.Children.Add(Feedback(each, answered, inExample ? "The answer, and why" : null));
        }

        var body = Kit.Cols(32, [2, 3], left, right);
        var holder = new Grid { Padding = new Thickness(0, 22, 20, 36), HorizontalAlignment = HorizontalAlignment.Left };
        holder.Children.Add(body);
        var scroll = new ScrollViewer
        {
            Content = holder,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
        };
        scroll.SizeChanged += (_, e) => holder.Width = Math.Max(0, Math.Min(1060, e.NewSize.Width));

        string keys;
        if (inExample)
        {
            keys = "Space  play   ·   S  slowly   ·   F  furigana   ·   Enter  " + (_example!.Value.First ? "start the questions" : "back to the question");
            _actions.Add(Kit.Main(_example!.Value.First ? "Start the questions" : "Back to the question", CloseExample, "Enter", 48));
        }
        else if (response == null)
        {
            keys = "Space  play or stop   ·   S  slowly   ·   1 to " + Math.Max(2, q.Choices.Count) + "  pick   ·   Enter  check   ·   D  don't know   ·   A  read along   ·   F  furigana";
            _actions.Add(Kit.Pill("I don't know", DontKnow, null, 48, "D"));
            var check = Kit.Main("Check", Check, "Enter", 48);
            if (_selected == null) check.Opacity = 0.4;
            _actions.Add(check);
        }
        else
        {
            keys = "Space  play again   ·   S  slowly   ·   Enter  go on   ·   F  furigana";
            _actions.Add(Kit.Main(_current == _questions.Count - 1 ? "See results" : "Next", Next, "Enter", 48));
        }

        var root = new Grid { MaxWidth = 1180, Margin = new Thickness(0, 34, 0, 0), Padding = new Thickness(40, 10, 40, 0) };
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.RowDefinitions.Add(new RowDefinition());
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.Children.Add(top);
        Grid.SetRow(scroll, 1);
        root.Children.Add(scroll);
        var foot = Foot(keys);
        Grid.SetRow(foot, 2);
        root.Children.Add(foot);
        UpdatePlayingSoon();
        return root;
    }

    private void UpdatePlayingSoon() => DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, UpdatePlaying);

    /// <summary>The bar at the foot: which keys work on the left, the buttons that move on at the right. Always there, always the same height.</summary>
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
        var hint = Kit.Note(keys, 12.5, Theme.Faint, 2);
        hint.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(hint);
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
        foreach (var action in _actions) row.Children.Add(action);
        Grid.SetColumn(row, 1);
        grid.Children.Add(row);
        return grid;
    }

    /// <summary>A small switch of the page, like the Furigana chip: solid tint when on.</summary>
    private static Button Toggle(string label, string key, bool on, Action click, Color tint)
    {
        var ink = on ? tint : Theme.Muted;
        var row = Kit.Row(6);
        if (on) row.Children.Add(Kit.Icon(Kit.CheckIcon, 12, ink));
        row.Children.Add(Kit.T(label, 14, 700, ink, wrap: false));
        row.Children.Add(Kit.T(key, 12, 600, Theme.Alpha(ink, 0.7), wrap: false));
        foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        row.VerticalAlignment = VerticalAlignment.Center;
        row.Margin = new Thickness(14, 0, 14, 0);
        var button = Kit.Press(row, on ? Theme.Soft(tint) : Theme.CardHigh, click, 18, label + (on ? ", on" : ", off"));
        button.Height = 36;
        button.Margin = new Thickness(0, 0, 0, 6);
        return button;
    }

    /// <summary>One short bar for each question: still to come, the one on screen, right or wrong.</summary>
    private FrameworkElement Segments()
    {
        var grid = new Grid { ColumnSpacing = 4, Height = 6, Margin = new Thickness(0, 0, 0, 4) };
        for (var i = 0; i < _questions.Count; i++)
        {
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            var answer = ResponseOf(_questions[i]);
            var color = answer != null ? (answer.Correct ? Theme.Right : Theme.Wrong)
                : i == _current ? Theme.Of(Tint.Dialogue)
                : Theme.CardHigh;
            var bar = new Border { CornerRadius = new CornerRadius(3), Background = Kit.B(color) };
            Grid.SetColumn(bar, i);
            grid.Children.Add(bar);
        }
        return grid;
    }

    private FrameworkElement ConfirmLeave()
    {
        var words = Kit.Column(2,
            Kit.T("Leave the drill?", 15, 700),
            Kit.Note($"{_responses.Count} of {_questions.Count} answered. A drill isn't saved: leaving now starts a new one next time."));
        var buttons = Kit.Row(8,
            Kit.Pill("Keep going", () => { _confirmLeave = false; Render(); }, null, 40, "Enter"),
            Kit.Pill("Leave", () => { _confirmLeave = false; Main.Back(); }, Theme.Wrong, 40, "Esc"));
        return Kit.TintCard(Kit.Column(12, words, buttons), Theme.Wrong, 16, 18);
    }

    /// <summary>The play control, large, in the speakers' violet; a slower replay under it. What is said stays hidden until the answer.</summary>
    private FrameworkElement Player(ListeningQuestion q, bool answered)
    {
        var violet = Theme.Block(Tint.Dialogue);
        _audio = TextOf(q);
        var icon = Kit.Icon(IsPlaying ? Kit.StopIcon : Kit.PlayIcon, 34, Theme.White);
        icon.HorizontalAlignment = HorizontalAlignment.Center;
        icon.VerticalAlignment = VerticalAlignment.Center;
        _playIcon = icon;
        var button = Kit.Press(icon, violet, () =>
        {
            TogglePlay();
            TakeFocus();
        }, 44, "Play or stop");
        button.Width = 88;
        button.Height = 88;
        button.HorizontalAlignment = HorizontalAlignment.Center;

        _playLabelText = answered ? "Listen again" : "Listen, then answer";
        var label = Kit.T(IsPlaying ? "Listening…" : _playLabelText, 17, 700, wrap: false);
        label.HorizontalAlignment = HorizontalAlignment.Center;
        _playLabel = label;
        var note = Kit.Note(answered ? "What was said is below" : "You can replay as often as you like", 13);
        note.HorizontalAlignment = HorizontalAlignment.Center;
        note.TextAlignment = TextAlignment.Center;
        var slow = Kit.Pill("Slowly", () =>
        {
            PlayCurrent(slow: true);
            TakeFocus();
        }, null, 36, "S");
        slow.HorizontalAlignment = HorizontalAlignment.Center;
        var column = Kit.Column(8, button, label, note, slow);
        column.Children[0].SetValue(FrameworkElement.MarginProperty, new Thickness(0, 4, 0, 6));
        return Kit.Card(column, 24);
    }

    /// <summary>
    /// What is said, as its speakers' bubbles with the line being said lit up, or as its lines. Read along shows
    /// it before the answer without English (working out the meaning is still the drill); after it, in full.
    /// </summary>
    private FrameworkElement? Transcript(ListeningQuestion q, bool answered)
    {
        var audio = q.Audio;
        if (audio == null || (!answered && !_readAlong)) return null;
        var column = Kit.Column(10, Kit.Eyebrow(answered ? "What was said" : "Read along", Theme.Of(Tint.Dialogue)));
        var conversation = audio.Conversation();
        if (conversation != null)
            column.Children.Add(ListeningUi.Conversation(conversation, Readings, answered, _bubbles));
        else
        {
            var japanese = audio.Script.Split('\n').Where(l => !string.IsNullOrWhiteSpace(l)).ToList();
            foreach (var line in japanese) column.Children.Add(Furigana.Markup(line, 19, Readings));
            if (answered && !string.IsNullOrWhiteSpace(audio.Translation))
                column.Children.Add(Kit.T(audio.Translation, 15, 500, Theme.Muted));
        }
        return column;
    }

    private FrameworkElement HowItGoes(ListeningType type)
    {
        var column = Kit.Column(8, Kit.Eyebrow("How it goes in the test", Theme.Primary));
        var n = 0;
        foreach (var step in type.Steps)
        {
            n++;
            var row = new Grid { ColumnSpacing = 10 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(18) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(Kit.T(n.ToString(), 15, 700, Theme.Faint, wrap: false));
            var text = Kit.T(step, 15, 500);
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            column.Children.Add(row);
        }
        if (type.Tip.Length > 0) column.Children.Add(Kit.Note(type.Tip, 13.5));
        return Kit.Card(column, 18);
    }

    private FrameworkElement Choices(ListeningQuestion q, ListeningResponse? response, bool example)
    {
        var tint = Theme.Of(Tint.Dialogue);
        var column = Kit.Column(8);
        for (var i = 0; i < q.Choices.Count; i++)
        {
            var index = i;
            FrameworkElement content;
            // Heard, not read: the words appear with the answer.
            if (q.ChoicesSpoken && response == null) content = new Border { Height = 22 };
            else if (q.ChoicesAreJapanese) content = Furigana.Markup(q.Choices[i], 19, Readings);
            else content = Kit.T(q.Choices[i], 16, 600);
            var state = response == null ? (_selected == i ? 1 : 0)
                : i == q.Answer ? 2
                : i == response.Choice ? 3
                : 4;
            var name = q.ChoicesSpoken && response == null ? $"Choice {i + 1}" : Japanese.Plain(q.Choices[i]);
            column.Children.Add(Kit.Choice(content, state, example ? null : () => Pick(index), tint, name, (i + 1).ToString()));
        }
        return column;
    }

    /// <summary>The verdict, why each choice is or isn't right, and what was said when it is not a conversation.</summary>
    private FrameworkElement Feedback(ListeningQuestion q, ListeningResponse response, string? heading)
    {
        var accent = heading != null ? Theme.Primary : response.Correct ? Theme.Right : Theme.Wrong;
        var column = Kit.Column(8, Kit.T(heading ?? (response.Correct ? "Right" : "Not quite"), 17, 700, accent));
        if (q.Reasons.Any(r => r.Length > 0))
        {
            var why = Kit.Eyebrow("Why", Theme.Primary);
            why.Margin = new Thickness(0, 6, 0, 0);
            column.Children.Add(why);
            for (var i = 0; i < q.Reasons.Count; i++)
            {
                var row = new Grid { ColumnSpacing = 10 };
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(18) });
                row.ColumnDefinitions.Add(new ColumnDefinition());
                row.Children.Add(Kit.T((i + 1).ToString(), 15, 700, i == q.Answer ? Theme.Right : Theme.Faint, wrap: false));
                var text = Kit.Column(1);
                if (i < q.ChoicesEn.Count && q.ChoicesEn[i].Length > 0) text.Children.Add(Kit.T(q.ChoicesEn[i], 14, 700));
                text.Children.Add(Kit.Note(q.Reasons[i], 13.5));
                Grid.SetColumn(text, 1);
                row.Children.Add(text);
                column.Children.Add(row);
            }
        }
        if (!string.IsNullOrWhiteSpace(q.Explanation))
            column.Children.Add(Kit.T(Japanese.Plain(q.Explanation), 14, 600, Theme.Muted));
        return Kit.TintCard(column, accent, 18, 12);
    }

    // ---- The results

    private UIElement Results()
    {
        var correct = _questions.Count(q => ResponseOf(q)?.Correct == true);
        var total = _questions.Count;
        var wrong = total - correct;
        var percent = total == 0 ? 0 : (int)Math.Round(100.0 * correct / total);

        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow(_config.Title));
        words.Children.Add(Kit.T($"{correct} of {total} right", 34, 700, Theme.White, tracking: -1));
        var figures = Kit.Row(34, Kit.HeroFigure(correct.ToString(), "Right", 34), Kit.HeroFigure(wrong.ToString(), "Wrong", 34), Kit.HeroFigure(percent + "%", "Score", 34));
        figures.Margin = new Thickness(0, 14, 0, 0);
        words.Children.Add(figures);
        var actions = Kit.Row(10, Kit.HeroPill("Again, with new questions", Again, "A"), Quiet("Done", Main.Back, "Enter"));
        actions.Margin = new Thickness(0, 22, 0, 0);
        words.Children.Add(actions);
        var hero = Kit.Hero(Theme.Block(Tint.Dialogue), "聴", words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 0, 0, 0);

        var left = new StackPanel();
        left.Children.Add(hero);
        if (wrong == 0) left.Children.Add(Kit.Note("No mistakes. Well done.").WithMargin(6, 14, 6, 0));

        // What each question turned on, the weakest first. Not shown for a session on one skill.
        var bySkill = _questions.GroupBy(q => ListeningSkill.Of(q.Skill)).Where(g => g.Key != null)
            .Select(g => (Skill: g.Key!, Right: g.Count(q => ResponseOf(q)?.Correct == true), Total: g.Count()))
            .OrderBy(x => x.Right * 100 / x.Total)
            .ToList();
        if (bySkill.Count > 1)
        {
            left.Children.Add(Kit.Section("By skill", "技能"));
            left.Children.Add(Kit.Note("What each question turned on, weakest first. Press one to practise only that.").WithMargin(6, 0, 6, 8));
            left.Children.Add(Kit.ListGroup(bySkill.Select(x => (UIElement?)Kit.ListRow(
                x.Skill.Glyph, x.Skill.Title, x.Skill.Detail,
                // Weak skills (under two in three right) in red, the rest in the listening violet.
                x.Right * 3 < x.Total * 2 ? Theme.Block(Tint.Kanji) : Theme.Block(Tint.Dialogue),
                $"{x.Right}/{x.Total}", onClick: () => Train(x.Skill))).ToArray()));
        }

        var right = new StackPanel();
        right.Children.Add(Kit.Section("What you heard", "答え"));
        right.Children.Add(Kit.ListGroup(_questions.Select((q, i) => (UIElement?)AnswerRow(i, q)).ToArray()));

        var page = new StackPanel();
        page.Children.Add(Kit.Header("Listening", "聴", "Finished", null, Main.Back));
        page.Children.Add(Kit.Cols(28, left, right));
        return page;
    }

    private static Button Quiet(string text, Action click, string hint)
    {
        var row = Kit.Row(8, Kit.T(text, 15, 700, Theme.White, wrap: false), Kit.T(hint, 12, 600, Theme.Alpha(Theme.White, 0.7), wrap: false));
        foreach (var child in row.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        row.Margin = new Thickness(20, 0, 20, 0);
        row.VerticalAlignment = VerticalAlignment.Center;
        var button = Kit.Press(row, Color.FromArgb(0x33, 255, 255, 255), click, 24, text, Color.FromArgb(0x4D, 255, 255, 255));
        button.Height = 48;
        button.HorizontalAlignment = HorizontalAlignment.Left;
        return button;
    }

    /// <summary>One question in the results: what was said, what it means, and the answer given when it was wrong.</summary>
    private UIElement AnswerRow(int index, ListeningQuestion q)
    {
        var response = ResponseOf(q);
        var right = response?.Correct == true;
        var audio = q.Audio;
        string title;
        string? detail = null;
        if (q.Prompt.Length > 0) title = Japanese.Plain(q.Prompt);
        else if (audio != null)
        {
            // A conversation is listed by its opening line; a word or sentence in full.
            title = Japanese.Plain(Listening.WithoutLabel((audio.Summary is { Length: > 0 } s ? s : audio.Script).Split('\n')[0]));
            if (audio.Summary == null && !string.IsNullOrWhiteSpace(audio.Translation)) detail = audio.Translation;
        }
        else title = "Listening";
        var rightAnswer = Japanese.Plain(q.Choices.ElementAtOrDefault(q.Answer) ?? "");
        var given = response is { Choice: >= 0 } r && r.Choice < q.Choices.Count ? Japanese.Plain(q.Choices[r.Choice]) : "no answer";
        if (!right) detail = $"You: {given} · Right: {rightAnswer}";
        else if (q.Prompt.Length > 0) detail = rightAnswer;
        var play = audio != null ? Kit.Play(audio.ToSpeak(Level), Theme.Block(Tint.Dialogue), 34) : null;
        return Kit.ListRow((index + 1).ToString(), title, detail, right ? Theme.Right : Theme.Wrong, trailing: play);
    }
}

internal static class ElementMargin
{
    public static T WithMargin<T>(this T element, double left, double top, double right, double bottom) where T : FrameworkElement
    {
        element.Margin = new Thickness(left, top, right, bottom);
        return element;
    }
}

/// <summary>The people of the listening conversations, and a conversation drawn as bubbles. Shared by the listening session and the day's dialogue.</summary>
internal static class ListeningUi
{
    /// <summary>A name, a kanji for a face and a colour for each voice: Hana and Ren, Yui and Sota, the narrator.</summary>
    public static (string Name, string Face, Color Accent) Cast(string voice) => voice switch
    {
        "F" => ("Hana", "花", Theme.C(0xE8306F)),
        "M" => ("Ren", "蓮", Theme.C(0x1A6FE0)),
        "F2" => ("Yui", "結", Theme.C(0xF07A12)),
        "M2" => ("Sota", "蒼", Theme.C(0x0E9C8F)),
        _ => ("Narrator", "語", Theme.Faint),
    };

    public static bool IsNarrator(string voice) => voice is not ("F" or "M" or "F2" or "M2");

    /// <summary>
    /// A conversation as bubbles: the narrator and the first speaker on the left, everyone else on the right.
    /// [boxes] collects each line's bubble by its place in the recording, so the one being said can be lit.
    /// </summary>
    public static FrameworkElement Conversation(IReadOnlyList<ConversationLine> lines, bool readings, bool translation, Dictionary<int, Border>? boxes = null)
    {
        var first = lines.FirstOrDefault(l => !IsNarrator(l.Voice))?.Voice;
        var column = Kit.Column(10);
        foreach (var line in lines)
            column.Children.Add(Bubble(line, !IsNarrator(line.Voice) && line.Voice != first, readings, translation, boxes));
        return column;
    }

    public static FrameworkElement Bubble(ConversationLine line, bool right, bool readings, bool translation, Dictionary<int, Border>? boxes)
    {
        var (name, face, accent) = Cast(line.Voice);
        var avatar = new Border
        {
            Width = 36,
            Height = 36,
            CornerRadius = new CornerRadius(18),
            Background = Kit.B(accent),
            Child = Kit.J(face, 16, 700, Theme.White, wrap: false),
            VerticalAlignment = VerticalAlignment.Bottom,
        };
        ((FrameworkElement)avatar.Child).HorizontalAlignment = HorizontalAlignment.Center;
        ((FrameworkElement)avatar.Child).VerticalAlignment = VerticalAlignment.Center;
        var body = Kit.Column(2, Kit.T(name, 12, 700, accent, wrap: false), Furigana.Markup(line.Japanese, 17, readings));
        if (translation && line.English != null) body.Children.Add(Kit.Note(line.English, 13.5).WithMargin(0, 2, 0, 0));
        var box = new Border
        {
            Child = body,
            Background = Kit.B(Theme.Alpha(accent, Theme.Dark ? 0.2 : 0.13)),
            BorderBrush = Kit.B(Color.FromArgb(0, 0, 0, 0)),
            BorderThickness = new Thickness(2),
            CornerRadius = new CornerRadius(16),
            Padding = new Thickness(14, 8, 14, 10),
            MaxWidth = 460,
            Tag = accent,
        };
        if (boxes != null) boxes[line.Index] = box;
        // The bubble takes what is left beside the face, so a long line wraps inside a narrow column.
        var row = new Grid { ColumnSpacing = 10 };
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = right ? new GridLength(1, GridUnitType.Star) : GridLength.Auto });
        row.ColumnDefinitions.Add(new ColumnDefinition { Width = right ? GridLength.Auto : new GridLength(1, GridUnitType.Star) });
        box.HorizontalAlignment = right ? HorizontalAlignment.Right : HorizontalAlignment.Left;
        Grid.SetColumn(right ? avatar : box, 1);
        row.Children.Add(avatar);
        row.Children.Add(box);
        return row;
    }

    /// <summary>Lights a bubble while its line is being said: an edge in its speaker's colour.</summary>
    public static void Light(Border box, bool on) =>
        box.BorderBrush = Kit.B(on && box.Tag is Color accent ? accent : Color.FromArgb(0, 0, 0, 0));
}
