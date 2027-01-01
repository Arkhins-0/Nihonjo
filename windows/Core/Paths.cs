namespace Nihonjo.Core;

/// <summary>Where Nihonjo for Windows keeps its files: %LocalAppData%\Nihonjo\windows, or a test folder given at launch.</summary>
public static class Paths
{
    public static string Root { get; private set; } = "";

    /// <summary>The study data downloaded from a data release: dictionary.db and course.db.</summary>
    public static string Data => Path.Combine(Root, "data");

    /// <summary>The learner's own progress: cards, reviews and settings.</summary>
    public static string User => Path.Combine(Root, "user.db");

    public static void Init(string? folder)
    {
        // Its own folder: %LocalAppData%\Nihonjo itself holds the desktop (Compose) app's files.
        Root = folder ?? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Nihonjo", "windows");
        Directory.CreateDirectory(Root);
        Directory.CreateDirectory(Data);
    }
}

/// <summary>A small log beside the data, for what went wrong where nobody could see it.</summary>
public static class Log
{
    private static readonly object Gate = new();

    public static void Write(string line)
    {
        try
        {
            lock (Gate)
            {
                var file = Path.Combine(Paths.Root.Length > 0 ? Paths.Root : Path.GetTempPath(), "nihonjo.log");
                if (File.Exists(file) && new FileInfo(file).Length > 512_000) File.Delete(file);
                File.AppendAllText(file, $"{DateTime.Now:yyyy-MM-dd HH:mm:ss} {line}{Environment.NewLine}");
            }
        }
        catch
        {
            // Logging never stops the app.
        }
    }
}
