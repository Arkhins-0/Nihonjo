using System.Diagnostics;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Nihonjo.Core;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>
/// A grammar point acted out: a short scene on a card with its example sentence building under it,
/// the same scenes as the phone app. It plays once when it appears; "Play again" plays it again;
/// a click on the sentence says it aloud when Windows has a Japanese voice.
/// </summary>
public static class GrammarScenes
{
    /// <summary>Returns the playing scene for the point, or null when it has nothing to show.</summary>
    public static FrameworkElement? View(Nihonjo.Core.Study study, Nihonjo.Core.GrammarPoint point, bool readings)
    {
        try
        {
            if (point.Examples.Count == 0) return null;
            var at = point.Scene?.Example ?? 0;
            var example = at >= 0 && at < point.Examples.Count ? point.Examples[at] : point.Examples[0];
            return new ScenePlayer(point, example, readings);
        }
        catch (Exception e)
        {
            Log.Write("grammar scene: " + e.Message);
            return null;
        }
    }

    /// <summary>The scene for a point's animation; `build`, and any scene not known, builds the sentence.</summary>
    internal static SceneSpec SpecOf(GrammarScene? scene) => scene?.Scene switch
    {
        "morph" => BasicScenes.Morph(scene),
        "particle" => BasicScenes.Particle,
        "distance" => ConceptScenes.Distance,
        "timeline" => FlowScenes.Timeline,
        "compare" => ConceptScenes.Compare,
        "rule" => ConceptScenes.Rule,
        "certainty" => ConceptScenes.Certainty,
        "question" => ConceptScenes.Question,
        "cause" => FlowScenes.Cause,
        "condition" => FlowScenes.Condition,
        "contrast" => FlowScenes.Contrast,
        "topic" => FlowScenes.Topic,
        "giving" => PeopleScenes.Giving,
        "goal" => PeopleScenes.Goal,
        "change" => PeopleScenes.Change,
        "feeling" => ToneScenes.Feeling,
        "stack" => ExtentScenes.Stack,
        "pick" => ExtentScenes.Pick,
        "evidence" => ToneScenes.Evidence,
        "lens" => ViewScenes.Lens,
        "voice" => ViewScenes.Voice,
        "meter" => ExtentScenes.Meter,
        "register" => ToneScenes.Register,
        _ => BasicScenes.Build,
    };
}

/// <summary>The card a scene plays on, with the clock that drives it.</summary>
internal sealed partial class ScenePlayer : Grid
{
    /// <summary>How long one beat of a scene lasts: one thing moving.</summary>
    private const double BeatMillis = 900;

    private readonly SceneSpec _spec;
    private readonly SceneInput _input;
    private readonly Stage _stage = new();
    private readonly TextBlock? _caption;
    private readonly TextBlock _english;
    private readonly List<(FrameworkElement Cell, ScenePiece Piece)> _cells = [];
    private readonly DispatcherTimer _timer = new() { Interval = TimeSpan.FromMilliseconds(16) };
    private readonly Stopwatch _clock = new();
    private int _plays;
    private double _delay;
    private bool _still;

    public ScenePlayer(GrammarPoint point, GrammarExample example, bool readings)
    {
        _input = new SceneInput(point, example, false);
        _spec = GrammarScenes.SpecOf(point.Scene);
        var amber = Theme.Of(Tint.Grammar);

        // The stage, with "Play again" in its corner.
        _stage.Root.Height = _spec.StageHeight;
        _spec.Build(_stage, _input);
        var again = Kit.Press(
            Kit.Row(6, Kit.Icon(Kit.RedoIcon, 12, Theme.Muted), Kit.T("Play again", 12.5, 600, Theme.Muted, wrap: false)),
            Theme.CardHigh, Play, 15, "Play again");
        if (((StackPanel)again.Content).Children[0] is FrameworkElement icon) icon.VerticalAlignment = VerticalAlignment.Center;
        ((StackPanel)again.Content).Margin = new Thickness(12, 0, 12, 0);
        ((StackPanel)again.Content).VerticalAlignment = VerticalAlignment.Center;
        ((FrameworkElement)((StackPanel)again.Content).Children[1]).VerticalAlignment = VerticalAlignment.Center;
        again.Height = 30;
        again.HorizontalAlignment = HorizontalAlignment.Right;
        again.VerticalAlignment = VerticalAlignment.Top;
        var stage = new Grid();
        stage.Children.Add(_stage.Root);
        stage.Children.Add(again);

        // What the scene says, in one plain line for this point.
        var line = _input.Param("caption") ?? _spec.Caption?.Invoke(_input);
        if (line != null) _caption = Kit.T(line, 15, 700, amber);

        // The example, building piece by piece.
        var sentence = new WrapPanel { LineSpacing = 4 };
        var showReadings = readings && _input.Pieces.Any(p => p.Reading != null);
        foreach (var piece in _input.Pieces)
        {
            var cell = new StackPanel { HorizontalAlignment = HorizontalAlignment.Left };
            if (showReadings)
            {
                var reading = Kit.J(piece.Reading ?? " ", 10.5, 500, Theme.Muted, wrap: false);
                reading.HorizontalAlignment = HorizontalAlignment.Center;
                if (piece.Reading == null) reading.Opacity = 0;
                cell.Children.Add(reading);
            }
            var word = Kit.J(piece.Text, 21, 600, piece.Marked ? amber : Theme.Ink, wrap: false);
            var holder = new Border
            {
                Child = word,
                CornerRadius = new CornerRadius(4),
                HorizontalAlignment = HorizontalAlignment.Center,
                Background = piece.Marked ? Kit.B(Theme.Soft(amber)) : null,
            };
            cell.Children.Add(holder);
            sentence.Children.Add(cell);
            _cells.Add((cell, piece));
        }
        sentence.Margin = new Thickness(0, 6, 0, 0);
        sentence.HorizontalAlignment = HorizontalAlignment.Left;
        if (Speaker.Available)
        {
            var plain = Japanese.Plain(example.Ja);
            sentence.Tapped += (_, _) => Speaker.Say(plain);
            sentence.Background = Kit.B(Color.FromArgb(0, 0, 0, 0));
        }

        _english = Kit.T(example.En, 14, 600, Theme.Muted);
        _english.Margin = new Thickness(0, 4, 0, 0);

        var column = new StackPanel();
        column.Children.Add(stage);
        if (_caption != null)
        {
            _caption.Margin = new Thickness(0, 2, 0, 0);
            column.Children.Add(_caption);
        }
        column.Children.Add(sentence);
        column.Children.Add(_english);

        Children.Add(column);
        Background = Kit.B(Theme.Card);
        CornerRadius = new CornerRadius(Kit.PanelCorner);
        Padding = new Thickness(18, 12, 18, 16);

        _timer.Tick += (_, _) => Frame();
        _stage.Root.SizeChanged += (_, _) => Render();
        Loaded += (_, _) => Play();
        Unloaded += (_, _) =>
        {
            _timer.Stop();
            _clock.Stop();
        };
    }

    private static bool AnimationsOn()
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

    /// <summary>Plays the scene from its start; with Windows animations off it shows the finished picture at once.</summary>
    private void Play()
    {
        _still = !AnimationsOn();
        _delay = _plays == 0 ? 450 : 150;
        _plays++;
        if (_still)
        {
            _timer.Stop();
            _clock.Reset();
            _stage.T.Now = _spec.Beats;
            Render();
            return;
        }
        _stage.T.Now = 0;
        Render();
        _clock.Restart();
        _timer.Start();
    }

    private void Frame()
    {
        var beats = (_clock.Elapsed.TotalMilliseconds - _delay) / BeatMillis;
        _stage.T.Now = Math.Clamp(beats, 0, _spec.Beats);
        Render();
        if (beats >= _spec.Beats)
        {
            _timer.Stop();
            _clock.Stop();
        }
    }

    private void Render()
    {
        var t = _stage.T;
        try
        {
            _stage.Tick();
        }
        catch (Exception e)
        {
            Log.Write("scene tick: " + e.Message);
            _timer.Stop();
        }
        if (_caption != null) _caption.Opacity = t.Span(_spec.Landing - 0.5, _spec.Landing + 0.3);
        var reveal = t.Span(_spec.SentenceFrom, _spec.SentenceTo);
        var count = Math.Max(1, _cells.Count);
        for (var i = 0; i < _cells.Count; i++)
        {
            var shown = Math.Clamp(reveal * count - i, 0, 1);
            Sc.Put(_cells[i].Cell, shown, 1, 0, (1 - shown) * 14);
        }
        _english.Opacity = t.Span(_spec.SentenceTo, _spec.SentenceTo + 0.6);
    }
}
