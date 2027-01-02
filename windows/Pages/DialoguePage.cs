using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The day's dialogue: one two-person conversation from the level's listening items, a new one each day
/// (they go round in order). It is shown line by line with its speakers, with its English, and can be played
/// where this PC has a Japanese voice; then its question is answered, with the reason for every choice. The
/// dialogue counts as done for today once it is answered through, and the next one comes up next time.
/// The page works as text where the PC has no Japanese voice. With a voice, <see cref="Open"/> plays it as
/// a listening session instead (hear it first, read it after), as the phone does.
/// </summary>
public sealed partial class DialoguePage : PageBase
{
    private readonly DayDialogue _dialogue;
    private readonly List<ListeningQuestion> _questions;
    private readonly Dictionary<int, int> _picked = [];
    private bool _furigana = true;
    private bool _completed;
    private readonly Dictionary<int, Border> _bubbles = [];
    private FontIcon? _playIcon;

    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    public DialoguePage(MainWindow main, DayDialogue dialogue) : base(main)
    {
        _dialogue = dialogue;
        _questions = Listening.ToQuestions(dialogue.Item);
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
        OnKey(VirtualKey.F, () =>
        {
            _furigana = !_furigana;
            Render();
        });
    }

    /// <summary>
    /// Opens the day's dialogue: as a listening session where this PC has a Japanese voice (it is heard first and
    /// read after, and finishing it marks it done), as this text page where it has none.
    /// </summary>
    public static void Open(MainWindow main, DayDialogue dialogue) =>
        main.Push(Speaker.Available ? new ListeningPage(main, Listening.ConfigOf(dialogue)) : new DialoguePage(main, dialogue));

    private void OnKey(VirtualKey key, Action action)
    {
        var accel = new KeyboardAccelerator { Key = key };
        accel.Invoked += (_, e) =>
        {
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

    public override void Shown(object? arg)
    {
        Listening.Use(S.Course);
        Speaker.Changed -= OnSpeaking;
        Speaker.Changed += OnSpeaking;
        Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Changed -= OnSpeaking;
        Speaker.Stop();
    }

    private bool Readings => _furigana && S.Store.Readings;

    private int Level => _dialogue.Level;

    private bool Answered => _questions.Count > 0 && _questions.All(q => _picked.ContainsKey(_questions.IndexOf(q)));

    private SpeakText? Recording => _questions.FirstOrDefault()?.Audio?.ToSpeak(Level);

    private void OnSpeaking() => DispatcherQueue.TryEnqueue(() =>
    {
        var playing = Recording is { } text && text.Same(Speaker.Speaking);
        if (_playIcon != null) _playIcon.Glyph = playing ? Kit.StopIcon : Kit.PlayIcon;
        var line = playing ? Speaker.SpeakingLine : null;
        foreach (var (index, box) in _bubbles) ListeningUi.Light(box, line == index);
    });

    private void TogglePlay()
    {
        if (Recording is not { } text || !Speaker.Available) return;
        Speaker.Toggle(text);
    }

    private void Pick(int choice)
    {
        // The question asked is the first one not answered yet; the first answer stands.
        var at = _questions.FindIndex(q => !_picked.ContainsKey(_questions.IndexOf(q)));
        if (at < 0 || choice >= _questions[at].Choices.Count) return;
        _picked[at] = choice;
        Render();
    }

    private void Go()
    {
        if (!Answered) return;
        if (!_completed)
        {
            _completed = true;
            try
            {
                Listening.Finish(S.Store, [_dialogue.Item.Id], dayDialogue: true);
            }
            catch (Exception e)
            {
                Log.Write("dialogue done: " + e.Message);
            }
        }
        Main.Back();
    }

    // ---- Drawing

    private void Render()
    {
        _bubbles.Clear();
        _playIcon = null;
        var violet = Theme.Of(Tint.Dialogue);

        var header = Kit.Header("Dialogue", "話", "Today's dialogue", Listening.SpeedLabel(Level), Main.Back, Kit.FuriganaChip(_furigana, () =>
        {
            _furigana = !_furigana;
            Render();
        }, violet));
        header.Margin = new Thickness(0, 0, 0, 12);

        var about = Kit.Column(4, Kit.T(_dialogue.About, 22, 700, lines: 3));
        if (_dialogue.DoneToday)
            about.Children.Add(Kit.Note("You have done today's dialogue. You can go over it again."));
        else if (!Speaker.Available)
            about.Children.Add(Kit.Note("This PC has no Japanese voice, so the dialogue is shown as text. Add the voice to hear it."));

        var left = Kit.Column(16, about);
        var conversation = _questions.FirstOrDefault()?.Audio?.Conversation();
        var lines = Kit.Column(10, Kit.Eyebrow("The conversation", violet));
        if (conversation != null) lines.Children.Add(ListeningUi.Conversation(conversation, Readings, translation: true, _bubbles));
        else
            foreach (var line in _dialogue.Item.Lines)
                lines.Children.Add(Kit.Column(2, Furigana.Markup(line.Text, 19, Readings), Kit.Note(line.En)));
        left.Children.Add(lines);

        var right = Kit.Column(14);
        if (Speaker.Available && Recording is { } recording)
        {
            var icon = Kit.Icon(recording.Same(Speaker.Speaking) ? Kit.StopIcon : Kit.PlayIcon, 22, Theme.White);
            icon.HorizontalAlignment = HorizontalAlignment.Center;
            icon.VerticalAlignment = VerticalAlignment.Center;
            _playIcon = icon;
            var play = Kit.Press(icon, Theme.Block(Tint.Dialogue), () =>
            {
                TogglePlay();
                TakeFocus();
            }, 28, "Play or stop");
            play.Width = 56;
            play.Height = 56;
            right.Children.Add(Kit.Card(Kit.Split(Kit.Column(1, Kit.T("Listen to it", 16, 700), Kit.Note("Space plays or stops the conversation.")), play, 16), 18));
        }

        var asked = _questions.FindIndex(q => !_picked.ContainsKey(_questions.IndexOf(q)));
        for (var i = 0; i < _questions.Count; i++)
        {
            if (asked >= 0 && i > asked) break;
            right.Children.Add(Question(i));
        }

        var body = Kit.Cols(32, [3, 2], left, right);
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

        var foot = new Grid
        {
            ColumnSpacing = 16,
            MinHeight = 80,
            Padding = new Thickness(0, 14, 0, 18),
            BorderBrush = Kit.B(Theme.Line),
            BorderThickness = new Thickness(0, 1, 0, 0),
        };
        foot.ColumnDefinitions.Add(new ColumnDefinition());
        foot.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var hint = Kit.Note("1 to 4  answer   ·   " + (Speaker.Available ? "Space  play   ·   " : "") + "F  furigana   ·   Enter  done", 12.5, Theme.Faint, 1);
        hint.VerticalAlignment = VerticalAlignment.Center;
        foot.Children.Add(hint);
        var done = Kit.Main("Done for today", Go, "Enter", 48);
        if (!Answered) done.Opacity = 0.4;
        done.HorizontalAlignment = HorizontalAlignment.Right;
        Grid.SetColumn(done, 1);
        foot.Children.Add(done);

        var root = new Grid { MaxWidth = 1180, Margin = new Thickness(0, 34, 0, 0), Padding = new Thickness(40, 10, 40, 0) };
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.RowDefinitions.Add(new RowDefinition());
        root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.Children.Add(header);
        Grid.SetRow(scroll, 1);
        root.Children.Add(scroll);
        Grid.SetRow(foot, 2);
        root.Children.Add(foot);
        _anchor.Content = root;
        TakeFocus();
    }

    /// <summary>The question on the dialogue: its choices to pick, and after the pick the right one with the reason for each.</summary>
    private FrameworkElement Question(int index)
    {
        var q = _questions[index];
        var picked = _picked.TryGetValue(index, out var choice) ? choice : (int?)null;
        var column = Kit.Column(10, Kit.Eyebrow("Question", Theme.Of(Tint.Dialogue)));
        var ask = _dialogue.Item.Asks[index];
        var question = ask.Question.Length > 0 ? ask.Question : q.Prompt;
        if (question.Length > 0)
        {
            column.Children.Add(Furigana.Markup(question, 20, Readings));
            if (ask.En.Length > 0) column.Children.Add(Kit.Note(ask.En));
        }
        for (var i = 0; i < q.Choices.Count; i++)
        {
            var at = i;
            var state = picked == null ? 0 : i == q.Answer ? 2 : i == picked ? 3 : 4;
            var text = Kit.Column(1, Furigana.Markup(q.Choices[i], 18, Readings));
            if (picked != null && i < q.ChoicesEn.Count && q.ChoicesEn[i].Length > 0) text.Children.Add(Kit.Note(q.ChoicesEn[i], 13));
            column.Children.Add(Kit.Choice(text, state, () => Pick(at), Theme.Of(Tint.Dialogue), Japanese.Plain(q.Choices[i]), (i + 1).ToString()));
        }
        if (picked != null)
        {
            var right = picked == q.Answer;
            var accent = right ? Theme.Right : Theme.Wrong;
            var why = Kit.Column(6, Kit.T(right ? "Right" : "Not quite", 17, 700, accent));
            for (var i = 0; i < q.Reasons.Count; i++)
            {
                if (q.Reasons[i].Length == 0) continue;
                var row = new Grid { ColumnSpacing = 10 };
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(18) });
                row.ColumnDefinitions.Add(new ColumnDefinition());
                row.Children.Add(Kit.T((i + 1).ToString(), 15, 700, i == q.Answer ? Theme.Right : Theme.Faint, wrap: false));
                var note = Kit.Note(q.Reasons[i], 13.5);
                Grid.SetColumn(note, 1);
                row.Children.Add(note);
                why.Children.Add(row);
            }
            column.Children.Add(Kit.TintCard(why, accent, 18, 12));
        }
        return column;
    }
}
