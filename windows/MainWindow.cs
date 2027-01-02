using Microsoft.UI;
using Microsoft.UI.Windowing;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Nihonjo.Core;
using Nihonjo.Pages;
using Nihonjo.Ui;
using Windows.Graphics;
using Windows.System;
using Windows.UI.ViewManagement;

namespace Nihonjo;

/// <summary>
/// The one window. A flat side bar holds the app's five sections, each named by its kanji as on the
/// phone (学 Study, 練 Practice, 書 Library, 歩 Progress, 私 You); the section shown is a solid cell of
/// the accent. Each section keeps its own pile of pages, so leaving a lesson for the dictionary and
/// coming back finds it where it was. Before the study data is on this PC it shows the download instead.
/// </summary>
public sealed partial class MainWindow : Window
{
    private readonly Grid _root = new();
    private readonly Grid _dragStrip = new() { Height = 40, VerticalAlignment = VerticalAlignment.Top };
    private readonly Border _side = new();
    private readonly Grid _host = new();
    private readonly Dictionary<string, List<PageBase>> _stacks = [];
    private readonly UISettings _system = new();
    private string _section = "";
    private PageBase? _shown;
    private bool _wide = true;
    private bool _keysReady;

    public Study? Study { get; private set; }

    /// <summary>The sign-in on this PC. It outlives a reload of the study data.</summary>
    public Account Account { get; } = new(Paths.Root);

    /// <summary>Keeps this PC's progress in step with the account; null before the study data is here.</summary>
    public Sync? Sync { get; private set; }

    private DateTimeOffset _syncAskedAt;

    /// <summary>The sections: key, name, kanji.</summary>
    public static readonly (string Key, string Label, string Glyph)[] Sections =
    [
        ("study", "Study", "学"),
        ("practice", "Practice", "練"),
        ("library", "Library", "書"),
        ("progress", "Progress", "歩"),
        ("you", "You", "私"),
    ];

    public MainWindow()
    {
        Title = "Nihonjo";
        ExtendsContentIntoTitleBar = true;
        var icon = Path.Combine(AppContext.BaseDirectory, "Assets", "icon.ico");
        if (File.Exists(icon)) AppWindow.SetIcon(icon);

        // Sizes in pixels of the screen: 1320 × 860 at the display's scale, never more than 92% of it.
        var area = DisplayArea.GetFromWindowId(AppWindow.Id, DisplayAreaFallback.Primary).WorkArea;
        var scale = GetDpiForWindow(WinRT.Interop.WindowNative.GetWindowHandle(this)) / 96.0;
        if (scale <= 0) scale = 1;
        var w = (int)Math.Min(area.Width * 0.92, 1320 * scale);
        var h = (int)Math.Min(area.Height * 0.92, 860 * scale);
        AppWindow.MoveAndResize(new RectInt32(area.X + (area.Width - w) / 2, area.Y + (area.Height - h) / 2, w, h));
        if (AppWindow.Presenter is OverlappedPresenter presenter)
        {
            presenter.PreferredMinimumWidth = (int)(880 * scale);
            presenter.PreferredMinimumHeight = (int)(600 * scale);
        }

        _root.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        _root.ColumnDefinitions.Add(new ColumnDefinition());
        _root.Children.Add(_side);
        Grid.SetColumn(_host, 1);
        _root.Children.Add(_host);
        // The top of the window drags it, over the side bar and the page alike.
        Grid.SetColumnSpan(_dragStrip, 2);
        _dragStrip.Background = Kit.B(Windows.UI.Color.FromArgb(0, 0, 0, 0));
        _root.Children.Add(_dragStrip);
        Content = _root;
        SetTitleBar(_dragStrip);

        _root.SizeChanged += (_, e) =>
        {
            var wide = e.NewSize.Width >= 1040;
            if (wide == _wide) return;
            _wide = wide;
            DrawSide();
        };
        // Following Windows' own light or dark mode, while the theme is left to it.
        _system.ColorValuesChanged += (_, _) => DispatcherQueue.TryEnqueue(() =>
        {
            if ((Study?.Store.Theme ?? "system") == "system") Restyle();
        });
        // The mouse's back button goes back a page.
        _root.PointerPressed += (_, e) =>
        {
            if (!e.GetCurrentPoint(_root).Properties.IsXButton1Pressed) return;
            e.Handled = true;
            GoBack();
        };

        Account.Changed += () => DispatcherQueue.TryEnqueue(SyncChanged);
        // Coming back to the window after a while: the phone may have studied meanwhile.
        Activated += (_, e) =>
        {
            if (e.WindowActivationState == WindowActivationState.Deactivated) return;
            if (DateTimeOffset.Now - _syncAskedAt > TimeSpan.FromMinutes(10)) RunSync();
        };

        ApplyLook();
        if (StudyData.Ready) Start();
        else ShowSetup();
        Closed += (_, _) =>
        {
            _shown?.Hidden();
            Speaker.Stop();
            Study?.Store.Dispose();
            Study?.Dictionary.Dispose();
        };
    }

    [System.Runtime.InteropServices.DllImport("user32.dll")]
    private static extern uint GetDpiForWindow(IntPtr hwnd);

    // ---- The look: light, dark or black, and the accent

    private bool SystemDark()
    {
        var back = _system.GetColorValue(UIColorType.Background);
        return back.R + back.G + back.B < 384;
    }

    /// <summary>Reads the theme and the accent from the settings into the colours every page is drawn with.</summary>
    private void ApplyLook()
    {
        var theme = Study?.Store.Theme ?? "system";
        Theme.Mode = theme is "light" or "dark" or "black" ? theme : SystemDark() ? "dark" : "light";
        Theme.Accent = Theme.AccentOf(Study?.Store.Accent ?? "rose");
        _root.RequestedTheme = Theme.Dark ? ElementTheme.Dark : ElementTheme.Light;
        _root.Background = Kit.B(Theme.Page);
        var bar = AppWindow.TitleBar;
        bar.ButtonBackgroundColor = Colors.Transparent;
        bar.ButtonInactiveBackgroundColor = Colors.Transparent;
        bar.ButtonForegroundColor = Theme.Ink;
        bar.ButtonInactiveForegroundColor = Theme.Faint;
        bar.ButtonHoverBackgroundColor = Theme.Hover;
        bar.ButtonHoverForegroundColor = Theme.Ink;
        bar.ButtonPressedBackgroundColor = Theme.Hover;
        bar.ButtonPressedForegroundColor = Theme.Ink;
    }

    /// <summary>The theme or the accent changed: the side bar and every page are drawn again in the new colours.</summary>
    public void Restyle()
    {
        ApplyLook();
        if (Study == null)
        {
            ShowSetup();
            return;
        }
        DrawSide();
        Furigana.Met = Study?.MetKanji();
        foreach (var page in _stacks.Values.SelectMany(s => s)) page.Shown(null);
    }

    // ---- First run: the study data

    private void ShowSetup()
    {
        _side.Visibility = Visibility.Collapsed;
        var status = Kit.Note("A download of about 32 MB: the dictionary with its kanji, words and sentences, the course, the kana voice and the kanji pictures.", 14);
        var bar = new Border { Child = Kit.Bar(0, Theme.AccentBlock), Visibility = Visibility.Collapsed, Margin = new Thickness(0, 6, 0, 0) };
        var error = new Border { Visibility = Visibility.Collapsed };
        var action = new Border();
        void Offer(string text) => action.Child = Kit.Main(text, Download);
        async void Download()
        {
            action.Child = null;
            bar.Visibility = Visibility.Visible;
            error.Visibility = Visibility.Collapsed;
            try
            {
                await StudyData.Update((line, fraction) => DispatcherQueue.TryEnqueue(() =>
                {
                    status.Text = line;
                    bar.Child = Kit.Bar(fraction, Theme.AccentBlock);
                }));
                Start();
            }
            catch (Exception e)
            {
                Log.Write("setup: " + e);
                bar.Visibility = Visibility.Collapsed;
                error.Child = Kit.TintCard(Kit.Column(2,
                    Kit.T("The download didn't finish", 15, 700),
                    Kit.Note("Check the internet connection and try again. " + e.Message)), Theme.Wrong, 16, 18);
                error.Visibility = Visibility.Visible;
                Offer("Try again");
            }
        }
        Offer("Download study data");

        var words = Kit.Column(10,
            Kit.Eyebrow("First, the study data"),
            Kit.T("Welcome to Nihonjo", 38, 700, Theme.White, tracking: -1.2),
            Kit.T("Study for the JLPT on your PC: kanji with their stroke order, words and their meanings, grammar learned by doing, and reviews spaced out so you remember them.", 15, 500, Theme.White80));
        var panel = Kit.Column(16, Kit.Hero(Theme.AccentBlock, "日", words, padding: 30, artSize: 220), Kit.Card(Kit.Column(12, status, bar, error, action), 24));
        panel.MaxWidth = 620;
        panel.HorizontalAlignment = HorizontalAlignment.Center;
        panel.VerticalAlignment = VerticalAlignment.Center;
        panel.Margin = new Thickness(32, 48, 32, 32);
        _host.Children.Clear();
        _host.Children.Add(panel);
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
            UseVoices();
            Sync?.Close();
            Sync = new Sync(Account, store.Phone, Paths.Root);
            Sync.Changed += () => DispatcherQueue.TryEnqueue(SyncChanged);
            // The account's copy took the place of what was here: every page reads it again.
            store.Phone.Replaced += () => DispatcherQueue.TryEnqueue(Restyle);
        }
        catch (Exception e)
        {
            Log.Write("start: " + e);
            ShowSetup();
            return;
        }
        ApplyLook();
        _side.Visibility = Visibility.Visible;

        if (!_keysReady)
        {
            _keysReady = true;
            // Ctrl 1–5 go to a section, Ctrl F searches the dictionary, Ctrl , opens the settings,
            // Esc and Alt ← go back a page.
            var keys = new[] { VirtualKey.Number1, VirtualKey.Number2, VirtualKey.Number3, VirtualKey.Number4, VirtualKey.Number5 };
            for (var i = 0; i < Sections.Length; i++)
            {
                var key = Sections[i].Key;
                _root.KeyboardAccelerators.Add(Accel(keys[i], VirtualKeyModifiers.Control, () => Open(key)));
                // Alt does the same: some programs take Ctrl 1–5 for the whole PC, and then they never arrive here.
                _root.KeyboardAccelerators.Add(Accel(keys[i], VirtualKeyModifiers.Menu, () => Open(key)));
            }
            _root.KeyboardAccelerators.Add(Accel(VirtualKey.F, VirtualKeyModifiers.Control, () => Open("library", "search")));
            _root.KeyboardAccelerators.Add(Accel((VirtualKey)188, VirtualKeyModifiers.Control, () => Open("you")));
            _root.KeyboardAccelerators.Add(Accel(VirtualKey.Left, VirtualKeyModifiers.Menu, GoBack));
            _root.KeyboardAccelerators.Add(Accel(VirtualKey.Escape, VirtualKeyModifiers.None, GoBack));
            _root.KeyboardAcceleratorPlacementMode = KeyboardAcceleratorPlacementMode.Hidden;
        }
        Open("study");
        try
        {
            if (Study is { } study)
            {
                if (Changelog.ShowAfterUpdate(study.Store)) Push(new WhatsNewPage(this));
                // The answer is kept; the Study page shows its notice the next time it is drawn.
                _ = StudyData.CheckQuiet(study.Store);
            }
        }
        catch (Exception e)
        {
            Log.Write("start notices: " + e.Message);
        }
        RunSync();
    }

    /// <summary>The speed and the voices chosen in the settings go to the speaker.</summary>
    public void UseVoices()
    {
        if (Study?.Store is not { } store) return;
        Speaker.Rate = store.SpeechSlow ? 0.75 : 1;
        Speaker.Woman = store.VoiceWoman.Length > 0 ? store.VoiceWoman : null;
        Speaker.Man = store.VoiceMan.Length > 0 ? store.VoiceMan : null;
    }

    /// <summary>The Sound page of the settings: the voices, and adding the Japanese voice to Windows.</summary>
    public void OpenSound()
    {
        if (Study == null) return;
        Open("you", "first");
        Push(new SettingsGroupPage(this, "sound"));
    }

    // ---- The account

    /// <summary>A sync now, if signed in and none is running. What it finds shows in the side bar and on the account page.</summary>
    public async void RunSync()
    {
        if (Sync is not { } sync || !Account.SignedIn) return;
        _syncAskedAt = DateTimeOffset.Now;
        try
        {
            await sync.Run();
        }
        catch (Exception e)
        {
            Log.Write($"sync: {e.GetType().Name}: {e.Message}");
        }
    }

    /// <summary>The sync moved on, or the sign-in changed: the side bar's line and the pages that show it follow.</summary>
    private void SyncChanged()
    {
        if (Study == null) return;
        DrawSide();
        if (_shown is AccountPage or YouPage) _shown.Shown(null);
    }

    /// <summary>The account page, in the You section.</summary>
    public void OpenAccount()
    {
        if (Study == null || _shown is AccountPage) return;
        Open("you");
        if (_shown is not AccountPage) Push(new AccountPage(this));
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

    private List<PageBase> Stack(string key)
    {
        if (!_stacks.TryGetValue(key, out var stack)) _stacks[key] = stack = [];
        if (stack.Count == 0)
            stack.Add(key switch
            {
                "practice" => new PracticePage(this),
                "library" => new LibraryPage(this),
                "progress" => new ProgressPage(this),
                "you" => new YouPage(this),
                _ => new StudyHomePage(this),
            });
        return stack;
    }

    /// <summary>
    /// Opens a section where it was left. Pressing the section already shown, or giving it something to
    /// show ([arg]: for the Library "search", "kanji", "grammar" or "dictionary"), goes to its first page.
    /// </summary>
    public void Open(string key, object? arg = null)
    {
        if (Study == null) return;
        if (Sections.All(s => s.Key != key)) key = "study";
        var stack = Stack(key);
        if ((key == _section || arg != null) && stack.Count > 1) stack.RemoveRange(1, stack.Count - 1);
        _section = key;
        Show(stack[^1], arg);
    }

    /// <summary>Puts a page over the one shown, in the same section: a lesson, a kanji, a settings group.</summary>
    public void Push(PageBase page)
    {
        if (Study == null || _section.Length == 0) return;
        Stack(_section).Add(page);
        Show(page, null);
    }

    /// <summary>Leaves the page shown for the one under it.</summary>
    public void Back()
    {
        if (_section.Length == 0) return;
        var stack = Stack(_section);
        if (stack.Count <= 1) return;
        stack.RemoveAt(stack.Count - 1);
        Show(stack[^1], null);
    }

    /// <summary>Esc, Alt ← and the mouse's back button: the page may use it itself (to close an answer), else it goes back.</summary>
    private void GoBack()
    {
        if (_shown != null && _shown.Escape()) return;
        Back();
    }

    private void Show(PageBase page, object? arg)
    {
        if (_shown != null && !ReferenceEquals(_shown, page)) _shown.Hidden();
        _shown = page;
        _host.Children.Clear();
        _host.Children.Add(page);
        DrawSide();
        Furigana.Met = Study?.MetKanji();
        page.Shown(arg);
    }

    /// <summary>After the study data was updated, or the progress was replaced: everything is read again.</summary>
    public void Reload()
    {
        var section = _section;
        _shown?.Hidden();
        _shown = null;
        Study?.Store.Dispose();
        Study?.Dictionary.Dispose();
        Study = null;
        _stacks.Clear();
        _section = "";
        Start();
        if (Study != null && section.Length > 0 && section != "study") Open(section);
    }

    // ---- The side bar

    private void DrawSide()
    {
        _side.Background = Kit.B(Theme.Side);
        _side.Width = _wide ? 232 : 84;
        var panel = new Grid { Margin = _wide ? new Thickness(14, 18, 14, 14) : new Thickness(10, 18, 10, 12) };
        panel.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        panel.RowDefinitions.Add(new RowDefinition());
        panel.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

        var brand = Kit.Row(8, Kit.J("日本", _wide ? 22 : 20, 700, Theme.Primary, wrap: false));
        if (_wide) brand.Children.Add(Kit.T("Nihonjo", 20, 700, Theme.Ink, wrap: false));
        foreach (var child in brand.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
        brand.Margin = _wide ? new Thickness(10, 4, 0, 26) : new Thickness(0, 4, 0, 22);
        brand.HorizontalAlignment = _wide ? HorizontalAlignment.Left : HorizontalAlignment.Center;
        brand.IsHitTestVisible = false;
        panel.Children.Add(brand);

        var rows = new StackPanel { Spacing = 4 };
        for (var i = 0; i < Sections.Length; i++) rows.Children.Add(SideRow(i));
        Grid.SetRow(rows, 1);
        panel.Children.Add(rows);

        var foot = SideFoot();
        Grid.SetRow(foot, 2);
        panel.Children.Add(foot);
        _side.Child = panel;
    }

    private Button SideRow(int index)
    {
        var (key, label, glyph) = Sections[index];
        var picked = key == _section;
        var ink = picked ? Theme.White : Theme.Muted;
        var kanji = Kit.J(glyph, _wide ? 22 : 24, picked ? 700 : 500, ink, wrap: false);
        kanji.VerticalAlignment = VerticalAlignment.Center;
        FrameworkElement content;
        if (_wide)
        {
            var grid = new Grid { ColumnSpacing = 14, Margin = new Thickness(14, 0, 14, 0) };
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            grid.Children.Add(kanji);
            var name = Kit.T(label, 15, picked ? 700 : 600, picked ? Theme.White : Theme.Ink, wrap: false);
            name.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(name, 1);
            grid.Children.Add(name);
            var hint = Kit.T($"Ctrl {index + 1}", 11, 600, picked ? Theme.White80 : Theme.Faint, wrap: false);
            hint.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(hint, 2);
            grid.Children.Add(hint);
            content = grid;
        }
        else
        {
            var name = Kit.T(label, 11, picked ? 700 : 600, ink, wrap: false);
            name.HorizontalAlignment = HorizontalAlignment.Center;
            kanji.HorizontalAlignment = HorizontalAlignment.Center;
            var stack = Kit.Column(0, kanji, name);
            stack.VerticalAlignment = VerticalAlignment.Center;
            content = stack;
        }
        var button = Kit.Press(content, picked ? Theme.AccentBlock : Windows.UI.Color.FromArgb(0, 0, 0, 0), () => Open(key), 16, label);
        button.Height = _wide ? 50 : 62;
        ToolTipService.SetToolTip(button, $"{label} (Ctrl {index + 1})");
        return button;
    }

    /// <summary>The foot of the side bar: the streak, and the way into the dictionary search.</summary>
    private FrameworkElement SideFoot()
    {
        var foot = new StackPanel { Spacing = 6 };
        var streak = Study?.Streak() ?? 0;
        if (streak > 0)
        {
            var flame = Kit.Flame(_wide ? 18 : 20, Theme.C(0xF06A1D));
            var line = _wide
                ? Kit.Row(8, flame, Kit.T(Kit.Count(streak, "day") + " in a row", 13, 600, Theme.Muted, wrap: false))
                : Kit.Column(0, flame, Kit.T(streak.ToString(), 12, 700, Theme.Muted, wrap: false));
            foreach (var child in line.Children)
            {
                ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
                ((FrameworkElement)child).HorizontalAlignment = _wide ? HorizontalAlignment.Left : HorizontalAlignment.Center;
            }
            line.Margin = _wide ? new Thickness(14, 0, 0, 6) : new Thickness(0, 0, 0, 6);
            line.HorizontalAlignment = _wide ? HorizontalAlignment.Left : HorizontalAlignment.Center;
            ToolTipService.SetToolTip(line, Kit.Count(streak, "study day") + " in a row");
            foot.Children.Add(line);
        }
        foot.Children.Add(SyncRow());
        var icon = Kit.Icon(Kit.SearchIcon, 15, Theme.Muted);
        icon.VerticalAlignment = VerticalAlignment.Center;
        FrameworkElement content;
        if (_wide)
        {
            var grid = Kit.Split(Kit.Row(12, icon, Kit.T("Search", 14, 600, Theme.Muted, wrap: false)), Kit.T("Ctrl F", 11, 600, Theme.Faint, wrap: false));
            grid.Margin = new Thickness(16, 0, 14, 0);
            grid.VerticalAlignment = VerticalAlignment.Center;
            content = grid;
        }
        else
        {
            icon.HorizontalAlignment = HorizontalAlignment.Center;
            content = icon;
        }
        var search = Kit.Press(content, Theme.Card, () => Open("library", "search"), 22, "Search the dictionary");
        search.Height = 44;
        ToolTipService.SetToolTip(search, "Search the dictionary (Ctrl F)");
        foot.Children.Add(search);
        return foot;
    }

    /// <summary>The colour that says how the sync stands: green in step, amber waiting, red when it needs the learner.</summary>
    public static Windows.UI.Color SyncColor(SyncState state) => state switch
    {
        SyncState.UpToDate => Theme.Right,
        SyncState.ChangesToUpload => Theme.Due,
        SyncState.NeedsChoice or SyncState.Failed => Theme.Wrong,
        SyncState.Off => Theme.Faint,
        _ => Theme.Of(Tint.Skill),
    };

    /// <summary>The sync line at the foot of the side bar: its kanji, a dot in the state's colour, and the state in words. It opens the account page.</summary>
    private FrameworkElement SyncRow()
    {
        var state = Sync?.State ?? SyncState.Off;
        var label = Sync?.Label ?? "Off";
        // The side bar is narrow: the longer states in a word or two.
        var brief = state switch
        {
            SyncState.ChangesToUpload => "To upload",
            SyncState.NeedsChoice => "Choose",
            SyncState.Failed => "Failed",
            _ => label,
        };
        var glyph = Kit.J("同", _wide ? 15 : 18, 700, Theme.Muted, wrap: false);
        glyph.VerticalAlignment = VerticalAlignment.Center;
        var dot = new Border
        {
            Width = 8, Height = 8, CornerRadius = new CornerRadius(4),
            Background = Kit.B(SyncColor(state)),
            VerticalAlignment = VerticalAlignment.Center,
            Visibility = state == SyncState.Off ? Visibility.Collapsed : Visibility.Visible,
        };
        FrameworkElement content;
        if (_wide)
        {
            var words = Kit.T(brief, 11.5, 600, state == SyncState.Off ? Theme.Faint : Theme.Muted, wrap: false);
            words.VerticalAlignment = VerticalAlignment.Center;
            var grid = Kit.Split(Kit.Row(12, glyph, Kit.T("Sync", 14, 600, Theme.Muted, wrap: false)), Kit.Row(6, dot, words));
            foreach (var child in grid.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Center;
            grid.Margin = new Thickness(16, 0, 14, 0);
            grid.VerticalAlignment = VerticalAlignment.Center;
            content = grid;
        }
        else
        {
            glyph.HorizontalAlignment = HorizontalAlignment.Center;
            dot.HorizontalAlignment = HorizontalAlignment.Center;
            var stack = Kit.Column(3, glyph, dot);
            stack.VerticalAlignment = VerticalAlignment.Center;
            content = stack;
        }
        var row = Kit.Press(content, Windows.UI.Color.FromArgb(0, 0, 0, 0), OpenAccount, 12, "Sync: " + label);
        row.Height = _wide ? 40 : 48;
        ToolTipService.SetToolTip(row, Account.SignedIn ? "Sync: " + label : "Sign in to sync with your phone");
        return row;
    }
}

/// <summary>
/// A page of the window. It draws itself each time it is shown, so what it shows is always current;
/// where it was scrolled to is kept across that.
/// </summary>
public abstract partial class PageBase(MainWindow main) : Grid
{
    private ScrollViewer? _scroll;
    private double _offset;

    protected MainWindow Main { get; } = main;
    protected Study S => Main.Study!;

    /// <summary>The page is shown, or must draw itself again (a setting changed): build everything from the data as it is now.</summary>
    public virtual void Shown(object? arg) { }

    /// <summary>Another page takes its place: stop clocks and sound.</summary>
    public virtual void Hidden()
    {
        if (_scroll is { IsLoaded: true }) _offset = _scroll.VerticalOffset;
    }

    /// <summary>Esc was pressed. True when the page used it itself; false goes back a page.</summary>
    public virtual bool Escape() => false;

    /// <summary>The page's content, in place of what it showed.</summary>
    protected void Set(UIElement content)
    {
        Children.Clear();
        Children.Add(content);
    }

    /// <summary>The next content starts at its top: it is something else, not the same list drawn again.</summary>
    protected void ScrollToTop()
    {
        _scroll = null;
        _offset = 0;
    }

    /// <summary>
    /// The usual page frame: content in the middle of the page, as wide as [maxWidth] at most, scrolling
    /// when it is taller than the window. Its top leaves room for the window's own buttons.
    /// </summary>
    protected ScrollViewer Scroll(UIElement content, double maxWidth = 1120)
    {
        if (_scroll is { IsLoaded: true }) _offset = _scroll.VerticalOffset;
        var holder = new Grid { MaxWidth = maxWidth, Padding = new Thickness(40, 10, 40, 40), HorizontalAlignment = HorizontalAlignment.Center };
        holder.Children.Add(content);
        var scroll = new ScrollViewer
        {
            Content = holder,
            // Scrolled content stops under the window's own buttons and never runs behind them.
            Margin = new Thickness(0, 34, 0, 0),
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
        };
        scroll.SizeChanged += (_, e) => holder.Width = Math.Max(0, Math.Min(maxWidth, e.NewSize.Width));
        var offset = _offset;
        if (offset > 0) scroll.Loaded += (_, _) => scroll.ChangeView(null, offset, null, true);
        _scroll = scroll;
        return scroll;
    }
}
