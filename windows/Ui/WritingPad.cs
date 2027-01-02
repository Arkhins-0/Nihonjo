using System.Diagnostics;
using Microsoft.UI.Input;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using Nihonjo.Core;
using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>
/// The square a kanji is written in, with the mouse, a pen or a finger. A cross of guide lines on a flat card;
/// the strokes written so far; each stroke drawn is checked by <see cref="StrokeWriter"/> (the phone's rules): a
/// right one glides into the real stroke's place, a wrong one flashes red and is taken away. In study mode the
/// next stroke is shown faintly, drawing itself in, to trace. In write mode nothing is shown until a hint is asked.
/// </summary>
public sealed class WritingPad : Grid
{
    private const double Box = 109;
    private const double Thick = 3.6;
    private const double GlideMs = 350;
    private const double DrawMs = 600;
    private const double FlashMs = 600;

    private sealed record Gliding(int Index, StrokeShape From, StrokeShape To, long Start, Polyline Line);

    private readonly StrokeWriter _writer;
    private readonly IReadOnlyList<StrokeShape> _strokes;
    private readonly bool _study;
    private readonly Color _ink;
    private readonly Color _mark;
    private readonly double _size;
    private readonly Canvas _canvas = new() { Width = Box, Height = Box, IsHitTestVisible = false };
    private readonly Canvas _settled = new();
    private readonly Canvas _overlay = new();
    private readonly Polyline _drawing;
    private readonly Polyline _guide;
    private readonly Polyline _flash;
    private readonly List<Gliding> _gliding = [];
    private readonly Stopwatch _clock = Stopwatch.StartNew();
    private readonly DispatcherTimer _tick = new() { Interval = TimeSpan.FromMilliseconds(16) };
    private readonly List<Pt> _points = [];
    private bool _down;
    private uint _pointer;
    private int _settledCount;
    private bool _finishedRaised;

    // The guide stroke: the next stroke, in study mode or after a hint.
    private int _guideIndex = -1;
    private long _guideStart;
    private bool _guideIsHint;
    private long _flashStart = -1;

    // The character drawn again, stroke by stroke.
    private int _replayIndex = -1;
    private long _replayStart;

    /// <summary>The last stroke has landed (or the rest was revealed): the kanji is written.</summary>
    public event Action? Finished;

    /// <summary>A stroke was checked, a hint asked for or the rest revealed: counts changed.</summary>
    public event Action? Changed;

    public WritingPad(IReadOnlyList<string> strokes, double size, bool study, Color mark, Color ink)
    {
        _strokes = strokes.Select(StrokeShape.FromSvg).ToList();
        _writer = new StrokeWriter(_strokes);
        _study = study;
        _mark = mark;
        _ink = ink;
        _size = size;
        Width = size;
        Height = size;
        Background = Kit.B(Theme.Card);
        BorderBrush = Kit.B(Theme.Alpha(mark, 0.5));
        BorderThickness = new Thickness(1.5);
        CornerRadius = new CornerRadius(Kit.PanelCorner);

        var guide = Kit.B(Theme.Alpha(ink, 0.16));
        _canvas.Children.Add(new Line { X1 = 54.5, Y1 = 0, X2 = 54.5, Y2 = Box, Stroke = guide, StrokeThickness = 0.5, StrokeDashArray = [4, 4] });
        _canvas.Children.Add(new Line { X1 = 0, Y1 = 54.5, X2 = Box, Y2 = 54.5, Stroke = guide, StrokeThickness = 0.5, StrokeDashArray = [4, 4] });
        _canvas.Children.Add(_settled);
        _guide = Line(Theme.Alpha(ink, 0.5));
        _flash = Line(Theme.Wrong);
        _drawing = Line(ink);
        _canvas.Children.Add(_guide);
        _canvas.Children.Add(_overlay);
        _canvas.Children.Add(_flash);
        _canvas.Children.Add(_drawing);
        Children.Add(new Viewbox { Child = _canvas, Stretch = Stretch.Uniform, Margin = new Thickness(2), IsHitTestVisible = false });

        PointerPressed += Pressed;
        PointerMoved += Moved;
        PointerReleased += Released;
        PointerCanceled += (_, _) => Cancel();
        PointerCaptureLost += (_, _) => Cancel();
        _tick.Tick += (_, _) => Update();
        Unloaded += (_, _) => _tick.Stop();
        if (_study && _strokes.Count > 0) Guide(0, hint: false, delay: 300);
    }

    public StrokeWriter Writer => _writer;
    public int Mistakes => _writer.Mistakes;
    public bool IsFinished => _writer.Done && _gliding.Count == 0;
    public double PadSize => _size;

    private Polyline Line(Color color) => new()
    {
        Stroke = Kit.B(color),
        StrokeThickness = Thick,
        StrokeStartLineCap = PenLineCap.Round,
        StrokeEndLineCap = PenLineCap.Round,
        StrokeLineJoin = PenLineJoin.Round,
        IsHitTestVisible = false,
    };

    private long Now => _clock.ElapsedMilliseconds;

    private static PointCollection Collect(IEnumerable<Pt> points)
    {
        var collection = new PointCollection();
        foreach (var p in points) collection.Add(new Windows.Foundation.Point(p.X, p.Y));
        return collection;
    }

    private void Run()
    {
        if (!_tick.IsEnabled) _tick.Start();
    }

    // ---- Asking for help

    /// <summary>Shows the next stroke drawing itself. It counts as a mistake, as on the phone.</summary>
    public void Hint()
    {
        if (_writer.Done || _replayIndex >= 0) return;
        _writer.Hint();
        Guide(_writer.Drawn, hint: true, delay: 0);
        Changed?.Invoke();
    }

    /// <summary>Shows the rest of the kanji at once; each stroke left counts as a mistake.</summary>
    public void Reveal()
    {
        if (_writer.Done || _replayIndex >= 0) return;
        _writer.Skip();
        _gliding.Clear();
        _overlay.Children.Clear();
        _guideIndex = -1;
        _guide.Points = new PointCollection();
        _drawing.Points = new PointCollection();
        _flash.Points = new PointCollection();
        _flashStart = -1;
        _down = false;
        ShowAll();
        Changed?.Invoke();
        RaiseFinished();
    }

    /// <summary>Draws the written kanji again, stroke by stroke.</summary>
    public void Replay()
    {
        if (!_writer.Done || _gliding.Count > 0) return;
        _settled.Children.Clear();
        _replayIndex = 0;
        _replayStart = Now;
        Run();
    }

    public bool Replaying => _replayIndex >= 0;

    /// <summary>Stops the replay and shows the whole kanji.</summary>
    public void StopReplay()
    {
        if (_replayIndex < 0) return;
        _replayIndex = -1;
        _overlay.Children.Clear();
        ShowAll();
    }

    private void Guide(int index, bool hint, long delay)
    {
        if (index < 0 || index >= _strokes.Count) return;
        _guideIndex = index;
        _guideIsHint = hint;
        _guideStart = Now + delay;
        _guide.Stroke = Kit.B(hint ? Theme.Wrong : Theme.Alpha(_ink, 0.5));
        _guide.Points = new PointCollection();
        Run();
    }

    private void ShowAll()
    {
        _settled.Children.Clear();
        foreach (var stroke in _strokes) _settled.Children.Add(Fixed(stroke.Points));
        _settledCount = _strokes.Count;
    }

    private Polyline Fixed(IEnumerable<Pt> points)
    {
        var line = Line(_ink);
        line.Points = Collect(points);
        return line;
    }

    // ---- Pointer input: a mouse, a pen or a finger

    private Pt Where(PointerRoutedEventArgs e)
    {
        var p = e.GetCurrentPoint(this).Position;
        return new Pt(p.X / _size * Box, p.Y / _size * Box);
    }

    private void Pressed(object sender, PointerRoutedEventArgs e)
    {
        if (_writer.Done || _replayIndex >= 0) return;
        var point = e.GetCurrentPoint(this);
        if (e.Pointer.PointerDeviceType == PointerDeviceType.Mouse && !point.Properties.IsLeftButtonPressed) return;
        if (!CapturePointer(e.Pointer)) return;
        _down = true;
        _pointer = e.Pointer.PointerId;
        _points.Clear();
        _points.Add(Where(e));
        _drawing.Points = Collect(_points);
        e.Handled = true;
    }

    private void Moved(object sender, PointerRoutedEventArgs e)
    {
        if (!_down || e.Pointer.PointerId != _pointer) return;
        var p = Where(e);
        var last = _points[^1];
        if (Math.Abs(p.X - last.X) + Math.Abs(p.Y - last.Y) < 0.25) return;
        _points.Add(p);
        _drawing.Points = Collect(_points);
        e.Handled = true;
    }

    private void Released(object sender, PointerRoutedEventArgs e)
    {
        if (!_down || e.Pointer.PointerId != _pointer) return;
        _down = false;
        ReleasePointerCapture(e.Pointer);
        _points.Add(Where(e));
        var drawn = new StrokeShape(_points.ToList());
        _points.Clear();
        // A tap, not a stroke: nothing to check.
        if (drawn.Length < 2)
        {
            _drawing.Points = new PointCollection();
            return;
        }
        Check(drawn);
        e.Handled = true;
    }

    private void Cancel()
    {
        if (!_down) return;
        _down = false;
        _points.Clear();
        _drawing.Points = new PointCollection();
    }

    private void Check(StrokeShape drawn)
    {
        var result = _writer.Submit(drawn);
        if (result == null)
        {
            _drawing.Points = new PointCollection();
            return;
        }
        _drawing.Points = new PointCollection();
        if (result.Correct)
        {
            var line = Line(_ink);
            line.Points = Collect(drawn.Points);
            _overlay.Children.Add(line);
            _gliding.Add(new Gliding(result.Index, drawn, result.Shown, Now, line));
            // The guide moves on to the stroke after this one, in study mode.
            if (_study && result.Index + 1 < _strokes.Count) Guide(result.Index + 1, hint: false, delay: (long)GlideMs);
            else if (_guideIndex == result.Index)
            {
                _guideIndex = -1;
                _guide.Points = new PointCollection();
            }
        }
        else
        {
            _flash.Points = Collect(result.Shown.Points);
            _flash.Opacity = 1;
            _flashStart = Now;
        }
        Changed?.Invoke();
        Run();
    }

    // ---- Animation

    private static double Ease(double t) => 1 - Math.Pow(1 - Math.Clamp(t, 0, 1), 3);

    private void Update()
    {
        var now = Now;
        var active = false;

        for (var i = _gliding.Count - 1; i >= 0; i--)
        {
            var g = _gliding[i];
            var t = (now - g.Start) / GlideMs;
            if (t >= 1)
            {
                _overlay.Children.Remove(g.Line);
                _settled.Children.Add(Fixed(g.To.Points));
                _settledCount++;
                _gliding.RemoveAt(i);
                continue;
            }
            g.Line.Points = Collect(Blend(g.From, g.To, Ease(t)));
            active = true;
        }

        if (_guideIndex >= 0)
        {
            var stroke = _strokes[_guideIndex];
            var t = (now - _guideStart) / DrawMs;
            if (now < _guideStart) active = true;
            else if (_guideIsHint && t > 1)
            {
                // A hint draws itself in red, then fades.
                var fade = (now - _guideStart - DrawMs) / 350.0;
                if (fade >= 1)
                {
                    _guideIndex = -1;
                    _guide.Points = new PointCollection();
                }
                else
                {
                    _guide.Opacity = 1 - fade;
                    active = true;
                }
            }
            else
            {
                _guide.Opacity = 1;
                _guide.Points = Collect(stroke.Partial(Math.Min(1, Ease(t))));
                active = true;
                if (t >= 1 && !_guideIsHint) active = false;
            }
        }

        if (_flashStart >= 0)
        {
            var t = (now - _flashStart) / FlashMs;
            if (t >= 1)
            {
                _flash.Points = new PointCollection();
                _flashStart = -1;
            }
            else
            {
                _flash.Opacity = 1 - t;
                active = true;
            }
        }

        if (_replayIndex >= 0)
        {
            var t = (now - _replayStart) / DrawMs;
            var stroke = _strokes[_replayIndex];
            if (t >= 1)
            {
                _settled.Children.Add(Fixed(stroke.Points));
                _overlay.Children.Clear();
                _replayIndex++;
                _replayStart = now;
                if (_replayIndex >= _strokes.Count) _replayIndex = -1;
            }
            else
            {
                _overlay.Children.Clear();
                var line = Fixed(stroke.Partial(t));
                line.Stroke = Kit.B(_mark);
                _overlay.Children.Add(line);
            }
            if (_replayIndex >= 0) active = true;
            else Changed?.Invoke();
        }

        if (_writer.Done && _gliding.Count == 0 && !_finishedRaised && _replayIndex < 0) RaiseFinished();
        if (!active) _tick.Stop();
    }

    private void RaiseFinished()
    {
        if (_finishedRaised) return;
        _finishedRaised = true;
        Finished?.Invoke();
    }

    /// <summary>The drawn stroke moved onto the real one: each of 196 points part of the way, as the phone glides it.</summary>
    private static List<Pt> Blend(StrokeShape from, StrokeShape to, double f)
    {
        const int n = 196;
        var list = new List<Pt>(n);
        for (var i = 0; i < n; i++)
        {
            var t = (double)i / (n - 1);
            var a = from.At(t);
            var b = to.At(t);
            list.Add(new Pt(a.X + (b.X - a.X) * f, a.Y + (b.Y - a.Y) * f));
        }
        return list;
    }
}
