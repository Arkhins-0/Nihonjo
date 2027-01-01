using Microsoft.UI.Xaml;

namespace Nihonjo;

public partial class App : Application
{
    private MainWindow? _window;

    public App()
    {
        InitializeComponent();
        UnhandledException += (_, e) =>
        {
            e.Handled = true;
            Core.Log.Write("unhandled: " + e.Exception);
        };
    }

    protected override void OnLaunched(LaunchActivatedEventArgs args)
    {
        // --data <folder> (or NIHONJO_DATA) keeps everything in that folder: a test run never touches the real data.
        var argv = Environment.GetCommandLineArgs();
        var at = Array.IndexOf(argv, "--data");
        var folder = at >= 0 && at + 1 < argv.Length ? argv[at + 1] : Environment.GetEnvironmentVariable("NIHONJO_DATA");
        Core.Paths.Init(folder);
        _window = new MainWindow();
        _window.Activate();
    }
}
