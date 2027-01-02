using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.System;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The frame of a drill page, laid out as a study session is: a top bar with how far through it is, the question in the
/// middle, a side column with the figures and the keys, and a fixed bar at the bottom for what to do next. The keys 1 to 8
/// pick an answer, Space and Enter carry on, Esc leaves.
/// </summary>
public abstract class DrillPage : PageBase
{
    private readonly string _title;
    private readonly string _glyph;
    private readonly Color _color;

    /// <summary>Holds the keyboard focus, so Space and the numbers never press a button by chance.</summary>
    private readonly ContentControl _anchor = new()
    {
        IsTabStop = true,
        UseSystemFocusVisuals = false,
        HorizontalContentAlignment = HorizontalAlignment.Stretch,
        VerticalContentAlignment = VerticalAlignment.Stretch,
    };

    protected DrillPage(MainWindow main, string title, string glyph, Color color) : base(main)
    {
        _title = title;
        _glyph = glyph;
        _color = color;
        Children.Add(_anchor);
        Loaded += (_, _) => TakeFocus();
        KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        OnKey(VirtualKey.Space, Primary);
        OnKey(VirtualKey.Enter, Primary);
        var top = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5, VirtualKey.Number6, VirtualKey.Number7, VirtualKey.Number8 };
        var pad = new[] { VirtualKey.NumberPad1, VirtualKey.NumberPad2, VirtualKey.NumberPad3, VirtualKey.NumberPad4, VirtualKey.NumberPad5, VirtualKey.NumberPad6, VirtualKey.NumberPad7, VirtualKey.NumberPad8 };
        for (var i = 0; i < top.Length; i++)
        {
            var index = i;
            OnKey(top[i], () => Pick(index));
            OnKey(pad[i], () => Pick(index));
        }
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

    /// <summary>The question, answers and what is shown once one is picked.</summary>
    protected abstract UIElement Body();

    /// <summary>What sits in the bar at the bottom, or null for nothing.</summary>
    protected abstract FrameworkElement? Footer();

    /// <summary>How many questions are answered and how many there are.</summary>
    protected abstract (int Done, int Total) Progress();

    /// <summary>The figures of the side column: label, value, colour.</summary>
    protected abstract IEnumerable<(string Label, string Value, Color Color)> Figures();

    /// <summary>A key 1 to 8 (index 0 to 7).</summary>
    protected virtual void Pick(int index) { }

    /// <summary>Space or Enter.</summary>
    protected virtual void Primary() { }

    /// <summary>True while questions are being asked (Esc ends it).</summary>
    protected virtual bool Active => true;

    protected virtual IEnumerable<(string Key, string What)> KeyHelp => [("1 to 8", "Pick an answer"), ("Space", "Next"), ("Esc", "Leave")];

    public override void Shown(object? arg) => Redraw();

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Stop();
    }

    public override bool Escape() => false;

    protected void TakeFocus()
    {
        if (!_anchor.Focus(FocusState.Programmatic))
            DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () => _anchor.Focus(FocusState.Programmatic));
    }

    protected void Redraw()
    {
        var layout = new Grid();
        layout.ColumnDefinitions.Add(new ColumnDefinition());
        layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(264) });

        var column = new Grid();
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.RowDefinitions.Add(new RowDefinition());
        column.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        column.Children.Add(TopBar());
        var holder = new Grid { MaxWidth = 820, Padding = new Thickness(40, 8, 40, 24) };
        holder.Children.Add(Body());
        var scroll = new ScrollViewer { Content = holder, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        Grid.SetRow(scroll, 1);
        column.Children.Add(scroll);
        if (Footer() is { } footer)
        {
            footer.MaxWidth = 740;
            var bar = new Border { Child = footer, Padding = new Thickness(40, 12, 40, 20) };
            Grid.SetRow(bar, 2);
            column.Children.Add(bar);
        }
        layout.Children.Add(column);
        var rail = Rail();
        Grid.SetColumn(rail, 1);
        layout.Children.Add(rail);
        _anchor.Content = layout;
        TakeFocus();
    }

    private Grid TopBar()
    {
        var (done, total) = Progress();
        var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(40, 44, 40, 14), MaxWidth = 740 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.Children.Add(Kit.IconButton(Kit.BackIcon, Main.Back, "Back"));
        var tile = Kit.GlyphTile(_glyph, _color, 44);
        Grid.SetColumn(tile, 1);
        grid.Children.Add(tile);
        var words = Kit.Column(5, Kit.T(_title, 17, 700, lines: 1), Kit.Bar(total == 0 ? 1 : (double)done / total, _color, height: 6));
        words.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(words, 2);
        grid.Children.Add(words);
        var count = Kit.T(done < total ? $"{done} / {total}" : "Done", 15, 700, Theme.Muted, wrap: false);
        count.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(count, 3);
        grid.Children.Add(count);
        return grid;
    }

    private Border Rail()
    {
        var panel = new StackPanel();
        panel.Children.Add(Kit.Eyebrow("Drill", Theme.Faint));
        var figures = Kit.Tiles(2, 14, [.. Figures().Select(f => (UIElement?)Kit.Figure(f.Value, f.Label, f.Color))]);
        figures.Margin = new Thickness(0, 12, 0, 0);
        panel.Children.Add(figures);

        var keys = Kit.Eyebrow("Keys", Theme.Faint);
        keys.Margin = new Thickness(0, 28, 0, 10);
        panel.Children.Add(keys);
        foreach (var (key, what) in KeyHelp)
        {
            var row = new Grid { ColumnSpacing = 10, Margin = new Thickness(0, 0, 0, 8) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(78) });
            row.ColumnDefinitions.Add(new ColumnDefinition());
            row.Children.Add(Kit.Key(key));
            var text = Kit.Note(what, 12.5);
            text.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(text, 1);
            row.Children.Add(text);
            panel.Children.Add(row);
        }
        return new Border { Child = panel, Padding = new Thickness(24, 56, 24, 24), Background = Kit.B(Theme.Side) };
    }

    /// <summary>The bar's one main button, centred, with its key.</summary>
    protected static Button Carry(string text, Action action)
    {
        var button = Kit.Main(text, action, "Space", 52);
        button.HorizontalAlignment = HorizontalAlignment.Center;
        return button;
    }

    /// <summary>A result block: what was scored, with what to say about it.</summary>
    protected UIElement Score(string eyebrow, int right, int total, string line, string art, Color color)
    {
        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow(eyebrow));
        words.Children.Add(Kit.T($"{right} of {total} right", 34, 700, Theme.White, tracking: -1));
        words.Children.Add(Kit.T(line, 14.5, 600, Theme.White80, lines: 3));
        var hero = Kit.Hero(color, art, words, padding: 30, artSize: 210);
        hero.Margin = new Thickness(0, 40, 0, 0);
        hero.VerticalAlignment = VerticalAlignment.Top;
        return hero;
    }
}
