using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.ApplicationModel.DataTransfer;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Read anything, as the phone's Read: paste or type Japanese text, then read it with readings over its
/// kanji words and pick any word (kana words and particles too) to see what it means. Readings come from
/// the dictionary, so a word with several readings shows its most common one. A text can be saved to come
/// back to (the phone's text list, kept in the same table, so an account carries it between devices).
/// Nothing is sent anywhere: the words are found in the dictionary on this PC.
/// </summary>
public sealed partial class ReaderPage(MainWindow main) : PageBase(main)
{
    private const string Example = "今日は朝から雨が降っています。駅まで歩いて行きましたが、傘を忘れてしまいました。" +
                                   "コンビニで新しい傘を買って、電車に乗りました。";

    private const string NoReadings = "[]";

    private WordSplitter? _splitter;
    private string _text = "";
    private TextBox? _box;
    private bool _started;
    private bool _furigana = true;

    private bool _reading;
    private bool _busy;
    private string? _problem;
    private int _generation;
    private List<ReaderPiece> _pieces = [];
    private bool _saved;

    private readonly List<(Border Cell, int Start)> _cells = [];
    private Border? _wordHost;
    private int _pickStart = -1;
    private int _pickLength;

    private SavedText? _confirm;

    public override void Shown(object? arg)
    {
        if (!_started)
        {
            _started = true;
            _furigana = S.Store.Readings;
        }
        _splitter ??= new WordSplitter(S.Dictionary);
        // A saved text to open, when the page is pushed with one.
        if (arg is SavedText saved && !_reading) Open(saved);
        else Render();
    }

    public override void Hidden()
    {
        base.Hidden();
        Speaker.Stop();
    }

    public override bool Escape()
    {
        if (!_reading) return false;
        ToInput();
        return true;
    }

    private void Render()
    {
        if (!_reading) Set(Scroll(InputView()));
        else if (_busy || _problem != null) Set(Scroll(WaitingView()));
        else Set(ReadingView());
    }

    private void ToInput()
    {
        _generation++;
        _reading = false;
        _busy = false;
        _problem = null;
        _pickStart = -1;
        Speaker.Stop();
        ScrollToTop();
        Render();
    }

    // ---- Reading a text

    private void Open(SavedText saved)
    {
        _text = saved.Text;
        Start(saved.Text, true);
    }

    private async void Start(string text, bool alreadySaved = false)
    {
        var generation = ++_generation;
        _text = text;
        _reading = true;
        _busy = true;
        _problem = null;
        _pickStart = -1;
        _saved = alreadySaved || Saved().Any(t => t.Text == text);
        ScrollToTop();
        Render();
        var splitter = _splitter!;
        try
        {
            var pieces = await Task.Run(() => splitter.Read(text));
            if (generation != _generation) return;
            _pieces = pieces;
            _busy = false;
        }
        catch (Exception e)
        {
            Log.Write("reader: " + e.Message);
            if (generation != _generation) return;
            _busy = false;
            _problem = "This text could not be read. Try a shorter piece.";
        }
        Render();
    }

    private List<SavedText> Saved()
    {
        try
        {
            return S.Store.Phone.Texts().OrderByDescending(t => t.At).ToList();
        }
        catch (Exception e)
        {
            Log.Write("reader: saved texts: " + e.Message);
            return [];
        }
    }

    private void Save()
    {
        if (_saved) return;
        try
        {
            S.Store.Phone.AddText(_text, DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(), "", NoReadings);
            S.Store.Phone.Touch();
            _saved = true;
        }
        catch (Exception e)
        {
            Log.Write("reader: save: " + e.Message);
        }
        Render();
    }

    private void Delete(SavedText text)
    {
        try
        {
            S.Store.Phone.DeleteText(text.Text, text.At);
            S.Store.Phone.Touch();
        }
        catch (Exception e)
        {
            Log.Write("reader: delete: " + e.Message);
        }
        _confirm = null;
        Render();
    }

    // ---- The box to write in, and the texts kept

    private UIElement InputView()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Read", "読", "Paste any Japanese text", back: Main.Back));

        var box = Kit.Field("A news story, a message, song lyrics, a page of a book…", 300);
        box.AcceptsReturn = true;
        box.TextWrapping = TextWrapping.Wrap;
        box.CornerRadius = new CornerRadius(18);
        box.Padding = new Thickness(22, 18, 22, 18);
        box.FontFamily = Kit.JapaneseFont;
        box.FontSize = 19;
        box.VerticalContentAlignment = VerticalAlignment.Top;
        ScrollViewer.SetVerticalScrollBarVisibility(box, ScrollBarVisibility.Auto);
        box.Text = _text;
        var count = Kit.Note(Counted(_text), 13);
        box.TextChanged += (_, _) =>
        {
            _text = box.Text;
            count.Text = Counted(_text);
        };
        _box = box;

        var actions = Kit.Row(10,
            Kit.Main("Read it", ReadTyped),
            Kit.Pill("Paste", Paste),
            Kit.Pill("Try an example", () => box.Text = Example),
            Kit.Pill("Clear", () => box.Text = ""));
        actions.Margin = new Thickness(0, 14, 0, 10);

        var left = Kit.Column(0,
            box,
            actions,
            count,
            Kit.Gap(14),
            Kit.Note("Furigana go over the kanji words and every word can be picked for its meaning. Readings come from " +
                     "the dictionary, so a word with more than one shows its most common one. The words are found on this PC; " +
                     "the text is not sent anywhere.", 13));

        var right = new StackPanel();
        right.Children.Add(Kit.Section("Saved texts", "保存"));
        right.Children.Add(SavedList());

        page.Children.Add(Kit.Cols(36, [3.0, 2.0], left, right));
        return page;
    }

    private static string Counted(string text) =>
        text.Trim().Length == 0 ? "Paste or type some Japanese first" : Kit.Count(text.Trim().Length, "character");

    private void ReadTyped()
    {
        var text = (_box?.Text ?? _text).Trim();
        if (text.Length == 0) return;
        Start(text);
    }

    private async void Paste()
    {
        try
        {
            var content = Clipboard.GetContent();
            if (!content.Contains(StandardDataFormats.Text)) return;
            var text = await content.GetTextAsync();
            if (_box != null && !_reading) _box.Text = text;
        }
        catch (Exception e)
        {
            Log.Write("reader: paste: " + e.Message);
        }
    }

    private UIElement SavedList()
    {
        var saved = Saved();
        if (saved.Count == 0)
            return Kit.Note("Nothing saved yet. Read a text and save it to keep it here.", 14);
        var rows = new List<UIElement?>();
        foreach (var item in saved)
        {
            var line = item.Text.Split('\n', StringSplitOptions.RemoveEmptyEntries).FirstOrDefault()?.Trim() ?? item.Text.Trim();
            var title = line.Length > 34 ? line[..34] + "…" : line;
            var detail = Kit.Date(DateTimeOffset.FromUnixTimeMilliseconds(item.At)) + " · " + Kit.Count(item.Text.Trim().Length, "character");
            var row = Kit.ListRow("読", title, detail, Theme.Of(Tint.Sentences), onClick: () => Open(item));
            var grid = new Grid { ColumnSpacing = 6 };
            grid.ColumnDefinitions.Add(new ColumnDefinition());
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
            grid.Children.Add(row);
            var remove = Kit.IconButton("\uE74D", () =>
            {
                _confirm = item;
                Render();
            }, "Delete this text", Color.FromArgb(0, 0, 0, 0), Theme.Muted, 36);
            remove.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(remove, 1);
            grid.Children.Add(remove);
            rows.Add(grid);
            if (_confirm is { } asked && asked.Text == item.Text && asked.At == item.At)
            {
                var ask = Kit.Row(10,
                    Kit.T("Delete this text?", 13.5, 600, Theme.Muted, wrap: false),
                    Kit.Pill("Delete", () => Delete(item), Theme.Wrong, 34),
                    Kit.Pill("Keep", () =>
                    {
                        _confirm = null;
                        Render();
                    }, height: 34));
                ask.Margin = new Thickness(60, 0, 8, 10);
                rows.Add(ask);
            }
        }
        // Each text and its question stay together under one hairline: the question is not a row of its own.
        return Kit.ListGroup(Group(rows));
    }

    /// <summary>The rows of a list as one row each (a text and its open question share one).</summary>
    private static UIElement Group(List<UIElement?> rows)
    {
        var all = new StackPanel();
        UIElement? previous = null;
        foreach (var row in rows)
        {
            if (row == null) continue;
            var isQuestion = row is StackPanel;
            if (previous != null && !isQuestion)
                all.Children.Add(new Border { Height = 1, Background = Kit.B(Theme.Line), Opacity = 0.55, Margin = new Thickness(8, 0, 8, 0) });
            all.Children.Add(row);
            previous = row;
        }
        return all;
    }

    // ---- The text being read

    private UIElement WaitingView()
    {
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Read", "読", _problem == null ? "Reading the text" : "Read", back: ToInput));
        page.Children.Add(_problem == null
            ? Kit.Note("Finding the words…", 15)
            : Kit.SoftNote(_problem, Theme.Of(Tint.Kanji)));
        return page;
    }

    private UIElement ReadingView()
    {
        var tint = Theme.Of(Tint.Words);
        var tools = Kit.Row(10,
            Kit.FuriganaChip(_furigana, () =>
            {
                _furigana = !_furigana;
                _pickStart = -1;
                Render();
            }, tint),
            Kit.Play(Speech.Of(_text), Theme.Of(Tint.Sentences), 36),
            _saved
                ? Kit.Chip("Saved", Theme.Of(Tint.Sentences))
                : Kit.Pill("Save text", Save, height: 36));
        foreach (var child in tools.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Bottom;
        tools.Margin = new Thickness(0, 0, 0, 6);
        var header = Kit.Header("Read", "読", "Click a word to see what it means", back: ToInput, trailing: tools);

        _cells.Clear();
        _wordHost = new Border();
        ShowWord(null, null);

        var text = new StackPanel { Spacing = 18 };
        foreach (var paragraph in Paragraphs()) text.Children.Add(paragraph);
        var left = new ScrollViewer
        {
            Content = Kit.Card(text, 26),
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
            Padding = new Thickness(0, 0, 12, 0),
        };
        var right = new ScrollViewer
        {
            Content = _wordHost,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollMode = ScrollMode.Disabled,
            Padding = new Thickness(0, 0, 12, 0),
        };
        var body = Kit.Cols(24, [3.0, 2.0], left, right);
        Grid.SetRow(body, 1);

        var holder = new Grid { MaxWidth = 1120, Padding = new Thickness(40, 10, 40, 28), HorizontalAlignment = HorizontalAlignment.Center };
        holder.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        holder.RowDefinitions.Add(new RowDefinition());
        holder.Children.Add(header);
        holder.Children.Add(body);
        var frame = new Grid { Margin = new Thickness(0, 34, 0, 0) };
        frame.SizeChanged += (_, e) => holder.Width = Math.Max(0, Math.Min(1120, e.NewSize.Width));
        frame.Children.Add(holder);
        return frame;
    }

    /// <summary>The text paragraph by paragraph: each word found with its readings over it, the rest letter by letter so any of it can be picked.</summary>
    private IEnumerable<UIElement> Paragraphs()
    {
        var current = NewParagraph();
        var any = false;
        foreach (var piece in _pieces)
        {
            if (piece.Match != null)
            {
                current.Children.Add(Cell(piece.Text, piece.Start, piece));
                any = true;
                continue;
            }
            for (var i = 0; i < piece.Text.Length; i++)
            {
                var letter = piece.Text[i];
                if (letter == '\n')
                {
                    if (any) yield return current;
                    current = NewParagraph();
                    any = false;
                    continue;
                }
                if (letter == '\r') continue;
                current.Children.Add(Cell(letter.ToString(), piece.Start + i, null));
                any = true;
            }
        }
        if (any) yield return current;
    }

    private static WrapPanel NewParagraph() => new() { LineSpacing = 6 };

    private Border Cell(string text, int start, ReaderPiece? piece)
    {
        var parts = piece?.Furigana ?? [new Ruby(text, null)];
        var cell = new Border
        {
            Child = Furigana.Build(parts, 24, _furigana, Theme.Ink, weight: 500, room: _furigana),
            Background = Kit.B(Color.FromArgb(0, 0, 0, 0)),
            CornerRadius = new CornerRadius(6),
            Padding = new Thickness(1, 0, 1, 0),
        };
        _cells.Add((cell, start));
        if (text.Any(WordSplitter.IsJapanese))
            cell.Tapped += (_, _) => Pick(start, piece);
        return cell;
    }

    // ---- The picked word

    private void Pick(int start, ReaderPiece? piece)
    {
        WordForm? form = piece?.Match;
        var length = piece?.Text.Length ?? 1;
        string surface = piece?.Text ?? _text.Substring(start, 1);
        try
        {
            if (form == null && _splitter!.LookUp(_text, start) is { } found)
            {
                form = found.Form;
                length = found.Span.Length;
                surface = found.Span;
            }
        }
        catch (Exception e)
        {
            Log.Write("reader: look up: " + e.Message);
        }
        _pickStart = start;
        _pickLength = length;
        var soft = Kit.B(Theme.Soft(Tint.Words));
        var none = Kit.B(Color.FromArgb(0, 0, 0, 0));
        foreach (var (cell, at) in _cells)
            cell.Background = at >= start && at < start + length ? soft : none;
        ShowWord(surface, form);
    }

    private void ShowWord(string? surface, WordForm? form)
    {
        if (_wordHost == null) return;
        var tint = Theme.Of(Tint.Words);
        if (surface == null)
        {
            _wordHost.Child = Kit.SoftNote("Click any word in the text, kana words and particles too, to see what it means.", tint);
            return;
        }
        if (form == null)
        {
            _wordHost.Child = Kit.Card(Kit.Column(6,
                Kit.J(surface, 30, 700),
                Kit.Note("Not in the dictionary", 14)), 22);
            return;
        }

        WordInfo? info = null;
        try
        {
            info = S.Dictionary.Word(form.EntryId);
        }
        catch (Exception e)
        {
            Log.Write("reader: word: " + e.Message);
        }
        var written = form.IsKana ? null : form.Form;
        var panel = new StackPanel { Spacing = 14 };

        var title = new StackPanel();
        if (written != null) title.Children.Add(Kit.J(form.Kana, 15, 500, Theme.Muted, wrap: false));
        title.Children.Add(Kit.J(written ?? form.Kana, 36, 700, wrap: false));
        var top = Kit.Split(title, Kit.Play(Speech.OfWord(form.Kana, written), tint, 40), 12);
        panel.Children.Add(top);

        if (surface != form.Form) panel.Children.Add(Kit.Note($"{surface} is a form of {form.Form}", 13.5));
        var others = info?.Readings.Where(r => r != form.Kana).Take(4).ToList();
        if (others is { Count: > 0 }) panel.Children.Add(Kit.Note("Also read " + string.Join("、", others), 13.5));

        if (info != null && info.Senses.Count > 0)
        {
            var senses = new StackPanel { Spacing = 8 };
            var number = 0;
            foreach (var sense in info.Senses.Take(6))
            {
                number++;
                var row = new Grid { ColumnSpacing = 10 };
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(20) });
                row.ColumnDefinitions.Add(new ColumnDefinition());
                var n = Kit.T(number.ToString(), 14, 700, tint, wrap: false);
                var words = new StackPanel { Spacing = 1 };
                words.Children.Add(Kit.T(string.Join("; ", sense.Glosses.Take(5)), 15, 600));
                if (sense.PartsOfSpeech.Count > 0)
                    words.Children.Add(Kit.Note(string.Join(", ", sense.PartsOfSpeech.Take(3)), 12));
                Grid.SetColumn(words, 1);
                row.Children.Add(n);
                row.Children.Add(words);
                senses.Children.Add(row);
            }
            panel.Children.Add(senses);
        }

        var kanji = (written ?? "").Where(Japanese.IsKanji).Distinct().Select(c => c.ToString()).ToList();
        if (kanji.Count > 0)
        {
            var rows = new List<UIElement?>();
            foreach (var k in kanji)
            {
                KanjiInfo? detail = null;
                try
                {
                    detail = S.Dictionary.Kanji(k);
                }
                catch (Exception e)
                {
                    Log.Write("reader: kanji: " + e.Message);
                }
                var means = detail == null ? "" : string.Join(", ", detail.Meanings.Take(3));
                var reads = detail == null ? null : string.Join("、", detail.On.Concat(detail.Kun).Take(4));
                var at = k;
                rows.Add(Kit.ListRow(k, means.Length > 0 ? means : k, reads, Theme.Of(Tint.Kanji), onClick: () => Main.Push(new KanjiDetailPage(Main, at))));
            }
            panel.Children.Add(Kit.ListGroup(rows.ToArray()));
        }

        var id = form.EntryId;
        panel.Children.Add(Kit.Pill("Word details", () => Main.Push(new WordDetailPage(Main, id)), tint, 40, icon: Kit.ArrowIcon));
        _wordHost.Child = Kit.Card(panel, 22);
    }
}
