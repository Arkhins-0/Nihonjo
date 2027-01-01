using Microsoft.UI;
using Microsoft.UI.Text;
using Microsoft.UI.Windowing;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Media.Imaging;
using Nihonjo.Core;
using Nihonjo.Pages;
using Nihonjo.Ui;
using Windows.Graphics;
using Windows.System;
using Windows.UI;

namespace Nihonjo;

/// <summary>
/// The one window: Mica behind everything, the app's own title bar, and the side navigation of a
/// Windows app (Today, Study, Kanji, Dictionary, Grammar, Settings). Before the study data is on this PC
/// it shows the download instead.
/// </summary>
public sealed partial class MainWindow : Window
{
    private readonly Grid _root = new();
    private readonly Grid _titleBar = new() { Height = 48 };
    private readonly NavigationView _nav = new();
    private readonly Dictionary<string, PageBase> _pages = [];
    private string _section = "";
    private bool _navReady;

    public Study? Study { get; private set; }

    /// <summary>The sections in the navigation: key, name, icon.</summary>
    private static readonly (string Key, string Label, Func<IconElement> Icon)[] Sections =
    [
        ("today", "Today", () => new SymbolIcon(Symbol.Home)),
        ("study", "Study", () => new FontIcon { Glyph = "\uE7BE" }),
        ("kanji", "Kanji", () => Kit.KanjiIcon("漢")),
        ("dictionary", "Dictionary", () => Kit.KanjiIcon("辞")),
        ("grammar", "Grammar", () => Kit.KanjiIcon("文")),
    ];

    public MainWindow()
    {
        Title = "Nihonjo";
        SystemBackdrop = new MicaBackdrop();
        ExtendsContentIntoTitleBar = true;
        AppWindow.TitleBar.PreferredHeightOption = TitleBarHeightOption.Tall;
        AppWindow.TitleBar.ButtonBackgroundColor = Colors.Transparent;
        AppWindow.TitleBar.ButtonInactiveBackgroundColor = Colors.Transparent;
        var icon = Path.Combine(AppContext.BaseDirectory, "Assets", "icon.ico");
        if (File.Exists(icon)) AppWindow.SetIcon(icon);

        // Sizes in pixels of the screen: 1280 × 840 at the display's scale, never more than 90% of it.
        var area = DisplayArea.GetFromWindowId(AppWindow.Id, DisplayAreaFallback.Primary).WorkArea;
        var scale = GetDpiForWindow(WinRT.Interop.WindowNative.GetWindowHandle(this)) / 96.0;
        if (scale <= 0) scale = 1;
        var w = (int)Math.Min(area.Width * 0.9, 1280 * scale);
        var h = (int)Math.Min(area.Height * 0.9, 840 * scale);
        AppWindow.MoveAndResize(new RectInt32(area.X + (area.Width - w) / 2, area.Y + (area.Height - h) / 2, w, h));
        if (AppWindow.Presenter is OverlappedPresenter presenter)
        {
            presenter.PreferredMinimumWidth = (int)(900 * scale);
            presenter.PreferredMinimumHeight = (int)(600 * scale);
        }

        _root.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        _root.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        BuildTitleBar();
        _root.Children.Add(_titleBar);
        Content = _root;
        SetTitleBar(_titleBar);
        Kit.Dark = _root.ActualTheme == ElementTheme.Dark;
        _root.ActualThemeChanged += (_, _) =>
        {
            TitleButtons();
            if (Kit.Dark != (_root.ActualTheme == ElementTheme.Dark)) Rebuild();
        };

        if (StudyData.Ready) Start();
        else ShowSetup();
        Closed += (_, _) =>
        {
            Study?.Store.Dispose();
            Study?.Dictionary.Dispose();
        };
    }

    [System.Runtime.InteropServices.DllImport("user32.dll")]
    private static extern uint GetDpiForWindow(IntPtr hwnd);

    private void BuildTitleBar()
    {
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(16, 0, 0, 0), VerticalAlignment = VerticalAlignment.Center };
        var icon = Path.Combine(AppContext.BaseDirectory, "Assets", "icon.ico");
        if (File.Exists(icon)) row.Children.Add(new Image { Width = 18, Height = 18, Source = new BitmapImage(new Uri(icon)) });
        row.Children.Add(new TextBlock { Text = "Nihonjo", FontSize = 12, VerticalAlignment = VerticalAlignment.Center });
        row.Children.Add(new TextBlock { Text = "日本語", FontSize = 12, FontFamily = Kit.JapaneseFont, Opacity = 0.55, VerticalAlignment = VerticalAlignment.Center });
        _titleBar.Children.Add(row);
    }

    /// <summary>The caption buttons in ink of the theme shown.</summary>
    private void TitleButtons()
    {
        var dark = _root.ActualTheme == ElementTheme.Dark;
        AppWindow.TitleBar.ButtonForegroundColor = dark ? Colors.White : Colors.Black;
        AppWindow.TitleBar.ButtonHoverBackgroundColor = dark ? Color.FromArgb(0x18, 255, 255, 255) : Color.FromArgb(0x10, 0, 0, 0);
        AppWindow.TitleBar.ButtonHoverForegroundColor = dark ? Colors.White : Colors.Black;
    }

    public void ApplyTheme(string theme)
    {
        _root.RequestedTheme = theme switch { "light" => ElementTheme.Light, "dark" => ElementTheme.Dark, _ => ElementTheme.Default };
        TitleButtons();
        if (Kit.Dark != (_root.ActualTheme == ElementTheme.Dark)) Rebuild();
    }

    /// <summary>The theme changed: every page is drawn again in its colours, on the section shown.</summary>
    private void Rebuild()
    {
        Kit.Dark = _root.ActualTheme == ElementTheme.Dark;
        if (Study == null || _section.Length == 0) return;
        var section = _section;
        _pages.Clear();
        _section = "";
        Open(section);
    }

    // ---- First run: the study data

    private void ShowSetup()
    {
        var status = Kit.Caption("A 24 MB download: the dictionary with its kanji, words and sentences, and the course.");
        var bar = new ProgressBar { Minimum = 0, Maximum = 1, Value = 0, Visibility = Visibility.Collapsed, Margin = new Thickness(0, 8, 0, 0) };
        var error = new InfoBar { Severity = InfoBarSeverity.Error, IsClosable = false, Title = "The download didn't finish" };
        Button? download = null;
        download = Kit.Accent("Download study data", async (_, _) =>
        {
            download!.IsEnabled = false;
            bar.Visibility = Visibility.Visible;
            error.IsOpen = false;
            try
            {
                await StudyData.Update((line, fraction) => DispatcherQueue.TryEnqueue(() =>
                {
                    status.Text = line;
                    bar.Value = fraction;
                }));
                Start();
            }
            catch (Exception e)
            {
                Log.Write("setup: " + e);
                error.Message = "Check the internet connection and try again. " + e.Message;
                error.IsOpen = true;
                download.IsEnabled = true;
                download.Content = "Try again";
            }
        });
        download.HorizontalAlignment = HorizontalAlignment.Left;
        download.Margin = new Thickness(0, 12, 0, 0);

        var panel = Kit.Column(6,
            new TextBlock { Text = "日本語", FontFamily = Kit.MinchoFont, FontSize = 64, Foreground = Kit.B(Kit.Rose) },
            Kit.Title("Welcome to Nihonjo"),
            Kit.T("Study for the JLPT on your PC: kanji with their stroke order, words and their meanings, grammar with real examples, and reviews spaced out so you remember them.", 15, brush: Kit.Muted),
            Kit.Section("First, the study data"),
            status, bar, download, error);
        var card = Kit.Card(panel, 32);
        card.MaxWidth = 560;
        card.HorizontalAlignment = HorizontalAlignment.Center;
        card.VerticalAlignment = VerticalAlignment.Center;
        card.Margin = new Thickness(24);
        Show(card);
    }

    private void Show(UIElement element)
    {
        if (_root.Children.Count > 1) _root.Children.RemoveAt(1);
        Grid.SetRow((FrameworkElement)element, 1);
        _root.Children.Add(element);
    }

    // ---- The app

    private void Start()
    {
        try
        {
            var dictionary = new Dictionary(StudyData.DictionaryFile);
            var course = new Course(StudyData.CourseFile);
            var store = new UserStore(Paths.User);
            Study = new Study(dictionary, course, store);
        }
        catch (Exception e)
        {
            Log.Write("start: " + e);
            ShowSetup();
            return;
        }
        ApplyTheme(Study.Store.Theme);

        _nav.PaneDisplayMode = NavigationViewPaneDisplayMode.Left;
        _nav.IsBackButtonVisible = NavigationViewBackButtonVisible.Collapsed;
        _nav.IsSettingsVisible = true;
        _nav.OpenPaneLength = 220;
        _nav.IsPaneToggleButtonVisible = true;
        _nav.MenuItems.Clear();
        foreach (var (key, label, iconOf) in Sections)
        {
            var item = new NavigationViewItem { Content = label, Icon = iconOf(), Tag = key };
            ToolTipService.SetToolTip(item, $"{label} (Ctrl {Array.FindIndex(Sections, s => s.Key == key) + 1})");
            _nav.MenuItems.Add(item);
        }
        if (!_navReady)
        {
            _navReady = true;
            _nav.SelectionChanged += (_, e) =>
            {
                var key = e.IsSettingsSelected ? "settings" : (e.SelectedItem as NavigationViewItem)?.Tag as string;
                if (key != null && key != _section) Open(key);
            };
        }
        Show(_nav);

        // Ctrl 1–5 go to a section, Ctrl , to settings, Ctrl F to search the dictionary.
        var keys = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5 };
        for (var i = 0; i < Sections.Length; i++)
        {
            var key = Sections[i].Key;
            _root.KeyboardAccelerators.Add(Accel(keys[i], VirtualKeyModifiers.Control, () => Open(key)));
        }
        _root.KeyboardAccelerators.Add(Accel((VirtualKey)188, VirtualKeyModifiers.Control, () => Open("settings")));
        _root.KeyboardAccelerators.Add(Accel(VirtualKey.F, VirtualKeyModifiers.Control, () => Open("dictionary", "")));
        Open("today");
    }

    public static KeyboardAccelerator Accel(VirtualKey key, VirtualKeyModifiers modifiers, Action action)
    {
        var accel = new KeyboardAccelerator { Key = key, Modifiers = modifiers };
        accel.Invoked += (_, e) =>
        {
            e.Handled = true;
            action();
        };
        return accel;
    }

    /// <summary>Opens a section, with something to show in it: a kanji, a word id or a search.</summary>
    public void Open(string key, object? arg = null)
    {
        if (Study == null) return;
        if (!_pages.TryGetValue(key, out var page))
        {
            page = key switch
            {
                "study" => new StudyPage(this),
                "kanji" => new KanjiPage(this),
                "dictionary" => new DictionaryPage(this),
                "grammar" => new GrammarPage(this),
                "settings" => new SettingsPage(this),
                _ => new TodayPage(this),
            };
            _pages[key] = page;
        }
        _section = key;
        _nav.Content = page;
        object? selected = key == "settings" ? _nav.SettingsItem : _nav.MenuItems.OfType<NavigationViewItem>().FirstOrDefault(i => (string)i.Tag == key);
        if (_nav.SelectedItem != selected) _nav.SelectedItem = selected;
        page.Shown(arg);
    }

    /// <summary>After the study data was updated: the pages read it again.</summary>
    public void Reload()
    {
        Study?.Store.Dispose();
        Study?.Dictionary.Dispose();
        Study = null;
        _pages.Clear();
        _root.KeyboardAccelerators.Clear();
        _section = "";
        Start();
    }
}

/// <summary>A section of the window. It is made once and told each time it is shown.</summary>
public abstract partial class PageBase(MainWindow main) : Grid
{
    protected MainWindow Main { get; } = main;
    protected Study S => Main.Study!;

    public virtual void Shown(object? arg) { }

    /// <summary>The usual page frame: a title, and content that scrolls below it.</summary>
    protected static ScrollViewer Scroll(UIElement content, double maxWidth = 1040)
    {
        var holder = new Grid { MaxWidth = maxWidth, Padding = new Thickness(36, 20, 36, 36), HorizontalAlignment = HorizontalAlignment.Left };
        holder.Children.Add(content);
        var scroll = new ScrollViewer
        {
            Content = holder,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
        };
        // The content is as wide as what shows (up to the most), left-aligned as in Windows Settings.
        scroll.SizeChanged += (_, e) => holder.Width = Math.Max(0, Math.Min(maxWidth, e.NewSize.Width));
        return scroll;
    }
}
