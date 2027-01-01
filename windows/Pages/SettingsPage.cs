using System.Reflection;
using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>Settings in the Windows way: groups of rows, each with what it does and its control on the right.</summary>
public sealed partial class SettingsPage : PageBase
{
    public SettingsPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        Children.Clear();
        Children.Add(Scroll(Build(), 880));
    }

    private UIElement Build()
    {
        var store = S.Store;
        var page = new StackPanel { Spacing = 4 };
        page.Children.Add(Kit.Title("Settings"));

        page.Children.Add(Kit.Section("Study"));
        var level = new ComboBox { MinWidth = 140 };
        foreach (var l in new[] { 5, 4, 3, 2, 1 }) level.Items.Add(Kit.Level(l));
        level.SelectedIndex = 5 - store.Level;
        level.SelectionChanged += (_, _) => store.Level = 5 - level.SelectedIndex;
        page.Children.Add(Row("\uE7BE", "JLPT level", "The kanji, words and grammar studied, from N5 (first) to N1.", level));

        page.Children.Add(Row("\uE8D2", "New kanji a day", "Taught in the course's order, each before it is asked.",
            Number(store.NewKanjiPerDay, 0, 50, v => store.NewKanjiPerDay = v)));
        page.Children.Add(Row("\uE8C1", "New words a day", "Only words whose kanji are all learned, so every word can be read.",
            Number(store.NewWordsPerDay, 0, 100, v => store.NewWordsPerDay = v)));

        var reset = new ComboBox { MinWidth = 140 };
        for (var h = 0; h <= 8; h++) reset.Items.Add(h == 0 ? "Midnight" : $"{h}:00");
        reset.SelectedIndex = Math.Clamp(store.ResetHour, 0, 8);
        reset.SelectionChanged += (_, _) => store.ResetHour = reset.SelectedIndex;
        page.Children.Add(Row("\uE823", "New day starts at", "Studying past midnight still counts for the day before, until this hour.", reset));

        page.Children.Add(Kit.Section("Appearance"));
        var theme = new ComboBox { MinWidth = 140 };
        var themes = new[] { ("system", "Use Windows setting"), ("light", "Light"), ("dark", "Dark") };
        foreach (var (_, label) in themes) theme.Items.Add(label);
        theme.SelectedIndex = Math.Max(0, Array.FindIndex(themes, t => t.Item1 == store.Theme));
        theme.SelectionChanged += (_, _) =>
        {
            store.Theme = themes[theme.SelectedIndex].Item1;
            Main.ApplyTheme(store.Theme);
        };
        page.Children.Add(Row("\uE790", "Theme", "Light or dark, or as Windows is set.", theme));

        page.Children.Add(Kit.Section("Study data"));
        var installed = StudyData.Installed();
        var status = Kit.Caption(string.Join(" · ", installed.Select(kv => $"{Capital(kv.Key)} v{kv.Value}")));
        var progress = new ProgressBar { Minimum = 0, Maximum = 1, Width = 180, Visibility = Visibility.Collapsed };
        Button? update = null;
        update = Kit.Plain("Check for updates", async (_, _) =>
        {
            update!.IsEnabled = false;
            progress.Visibility = Visibility.Visible;
            try
            {
                var count = await StudyData.Update((line, fraction) => DispatcherQueue.TryEnqueue(() =>
                {
                    status.Text = line;
                    progress.Value = fraction;
                }));
                if (count > 0) Main.Reload();
                else
                {
                    status.Text = "The study data is up to date.";
                    progress.Visibility = Visibility.Collapsed;
                    update.IsEnabled = true;
                }
            }
            catch (Exception e)
            {
                Log.Write("update: " + e);
                status.Text = "Couldn't update: " + e.Message;
                progress.Visibility = Visibility.Collapsed;
                update.IsEnabled = true;
            }
        });
        var dataText = Kit.Column(0, new TextBlock { Text = "Dictionary and course", FontWeight = FontWeights.SemiBold }, status);
        page.Children.Add(RowOf("\uE896", dataText, Kit.Row(10, progress, update)));

        var open = Kit.Plain("Open folder", (_, _) =>
        {
            try { System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(Paths.Root) { UseShellExecute = true }); }
            catch (Exception e) { Log.Write("open folder: " + e.Message); }
        });
        page.Children.Add(Row("\uE8B7", "Where your progress is kept", Paths.Root, open));

        page.Children.Add(Kit.Section("About"));
        var version = Assembly.GetExecutingAssembly().GetName().Version;
        var site = new HyperlinkButton { Content = "nihonjo site", NavigateUri = new Uri("https://github.com/Arkhins-0/Nihonjo") };
        page.Children.Add(Row("\uE946", $"Nihonjo for Windows {version?.ToString(3)}",
            "The dictionary, the course and FSRS memory model of the phone app, made for the PC.", site));
        return page;
    }

    private static string Capital(string s) => s.Length == 0 ? s : char.ToUpperInvariant(s[0]) + s[1..];

    private static NumberBox Number(int value, int min, int max, Action<int> set)
    {
        var box = new NumberBox { Value = value, Minimum = min, Maximum = max, SpinButtonPlacementMode = NumberBoxSpinButtonPlacementMode.Inline, MinWidth = 140 };
        box.ValueChanged += (_, e) =>
        {
            if (!double.IsNaN(e.NewValue)) set((int)Math.Clamp(e.NewValue, min, max));
        };
        return box;
    }

    private static Border Row(string glyph, string title, string description, UIElement control) =>
        RowOf(glyph, Kit.Column(0, new TextBlock { Text = title }, Kit.Caption(description)), control);

    /// <summary>A settings row as Windows draws one: icon, the words, and the control at the right edge.</summary>
    private static Border RowOf(string glyph, UIElement text, UIElement control)
    {
        var grid = new Grid { ColumnSpacing = 16, MinHeight = 44 };
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        grid.ColumnDefinitions.Add(new ColumnDefinition());
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var icon = Kit.Icon(glyph, 18);
        icon.VerticalAlignment = VerticalAlignment.Center;
        grid.Children.Add(icon);
        ((FrameworkElement)text).VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn((FrameworkElement)text, 1);
        grid.Children.Add(text);
        ((FrameworkElement)control).VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn((FrameworkElement)control, 2);
        grid.Children.Add(control);
        var card = Kit.Card(grid, 14);
        card.Padding = new Thickness(16, 10, 16, 10);
        card.CornerRadius = new CornerRadius(6);
        return card;
    }
}
