using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// Counters, dates and times: the numbers whose sound changes. Pick what to drill, ten questions read or heard, and
/// every reading set out by counter to look at and listen to.
/// </summary>
public sealed class NumbersPage : PageBase
{
    public NumbersPage(MainWindow main) : base(main) { }

    public override void Shown(object? arg) => Set(Scroll(Build()));

    public static Tint TintOf(string kind) => kind switch { "Dates" => Tint.Kanji, "Times" => Tint.Skill, _ => Tint.Words };

    private static string GlyphOf(string kind) => kind switch { "Dates" => "日", "Times" => "時", _ => "個" };

    private void Drill(string title, IReadOnlyList<NumberSet> sets) => Main.Push(new NumberDrillPage(Main, title, sets));

    private UIElement Build()
    {
        var sets = PracticeExtras.NumberSets(S.Course);
        var page = new StackPanel();
        page.Children.Add(Kit.Header("Counters, dates and times", "数", "Numbers that change their sound", null, Main.Back));

        var words = new StackPanel { Spacing = 6 };
        words.Children.Add(Kit.Eyebrow("Drill"));
        var figures = Kit.Row(32,
            Kit.HeroFigure(sets.Count.ToString(), "counters", 36),
            Kit.HeroFigure(sets.Sum(s => s.Items.Count).ToString(), "readings", 36));
        foreach (var child in figures.Children) ((FrameworkElement)child).VerticalAlignment = VerticalAlignment.Bottom;
        figures.Margin = new Thickness(0, 8, 0, 0);
        words.Children.Add(figures);
        var line = Kit.T(Speaker.Available
            ? "Ten questions: pick the reading, and every third one listen and pick what was said."
            : "Ten questions: pick the reading. Listening questions come too once this PC has a Japanese voice.", 14, 600, Theme.White80, lines: 3);
        line.MaxWidth = 600;
        line.Margin = new Thickness(0, 6, 0, 0);
        words.Children.Add(line);
        if (sets.Count > 0)
        {
            var all = Kit.HeroPill("Drill everything", () => Drill("Everything", sets));
            all.Margin = new Thickness(0, 16, 0, 0);
            words.Children.Add(all);
        }
        page.Children.Add(Kit.Hero(Theme.Block(Tint.Skill), "数", words, artSize: 200));

        if (sets.Count == 0)
        {
            var none = Kit.Note("The numbers come with the course data: none are downloaded on this PC yet.", 14);
            none.Margin = new Thickness(0, 16, 0, 0);
            page.Children.Add(none);
            return page;
        }

        page.Children.Add(Kit.Section("Choose a kind", "種類"));
        var kinds = new[] { "Counters", "Dates", "Times" }.Select(kind => (Kind: kind, Sets: sets.Where(s => s.Kind == kind).ToList())).Where(k => k.Sets.Count > 0).ToList();
        page.Children.Add(Kit.Tiles(kinds.Count, 12, [.. kinds.Select(k => (UIElement?)Kit.ColorBlock(GlyphOf(k.Kind), k.Kind,
            string.Join("  ", k.Sets.Select(s => s.Title)), Theme.Block(TintOf(k.Kind)), k.Sets.Sum(s => s.Items.Count).ToString(),
            () => Drill(k.Kind, k.Sets)))]));

        page.Children.Add(Kit.Section("The readings", "読み方"));
        page.Children.Add(Kit.Tiles(2, 16, [.. sets.Select(set => (UIElement?)Readings(set))]));
        return page;
    }

    /// <summary>One counter: what it counts, its rule, and each number with its reading; click one to hear it.</summary>
    private static UIElement Readings(NumberSet set)
    {
        var color = Theme.Of(TintOf(set.Kind));
        var body = new StackPanel { Spacing = 8 };
        body.Children.Add(Kit.Row(10, Kit.J(set.Title, 22, 700, color, wrap: false), Kit.Note(set.Counts, 13)));
        body.Children.Add(Kit.T(set.Rule, 14, 500));
        var chips = new WrapPanel { Spacing = 6, LineSpacing = 6 };
        foreach (var item in set.Items)
        {
            var face = Kit.Column(0, Kit.J(item.Written, 17, 700, wrap: false), Kit.J(item.Reading, 12.5, 500, color, wrap: false));
            face.Margin = new Thickness(10, 5, 10, 6);
            var chip = Kit.Press(face, Theme.Soft(color), () => { if (Speaker.Available) Speaker.Say(Speech.OfWord(item.Reading, item.Written)); }, 10, $"{item.Written}, {item.Reading}");
            chips.Children.Add(chip);
        }
        body.Children.Add(chips);
        var card = Kit.Card(body, 18);
        card.VerticalAlignment = VerticalAlignment.Top;
        return card;
    }
}

/// <summary>Ten questions on counters, dates and times: pick the reading, or pick what was said.</summary>
public sealed class NumberDrillPage : DrillPage
{
    private readonly string _name;
    private readonly IReadOnlyList<NumberSet> _sets;
    private List<NumberQuestion> _questions;
    private int _index;
    private int _right;
    private int? _picked;
    private bool _asked;

    public NumberDrillPage(MainWindow main, string title, IReadOnlyList<NumberSet> sets)
        : base(main, title, "数", Theme.Block(Tint.Skill))
    {
        _name = title;
        _sets = sets;
        _questions = PracticeExtras.Questions(sets, 10, Speaker.Available);
    }

    private NumberQuestion? Question => _questions.ElementAtOrDefault(_index);

    private static SpeakText Spoken(NumberQuestion q) => Speech.OfWord(q.Item.Reading, q.Item.Written);

    public override void Shown(object? arg)
    {
        base.Shown(arg);
        if (_asked) return;
        _asked = true;
        Ask();
    }

    /// <summary>A heard question is said as it appears.</summary>
    private void Ask()
    {
        if (Question is { Heard: true } q && Speaker.Available) Speaker.Say(Spoken(q));
    }

    protected override (int Done, int Total) Progress() => (Math.Min(_index, _questions.Count), _questions.Count);

    protected override IEnumerable<(string Label, string Value, Color Color)> Figures() =>
    [
        ("Questions left", Math.Max(0, _questions.Count - _index - (_picked != null ? 1 : 0)).ToString(), Theme.Primary),
        ("Right", _right.ToString(), Theme.Of(Tint.Sentences)),
    ];

    protected override IEnumerable<(string Key, string What)> KeyHelp =>
        [("1 to 4", "Pick an answer"), ("Space", "Next question"), ("Esc", "Leave")];

    protected override void Pick(int index)
    {
        if (Question is not { } q || _picked != null || index >= q.Choices.Count) return;
        _picked = index;
        if (index == q.Answer) _right++;
        if (!q.Heard && Speaker.Available) Speaker.Say(Spoken(q));
        Redraw();
    }

    protected override void Primary()
    {
        if (Question == null)
        {
            Main.Back();
            return;
        }
        if (_picked == null) return;
        _index++;
        _picked = null;
        Redraw();
        Ask();
    }

    protected override FrameworkElement? Footer()
    {
        if (Question == null)
        {
            var more = Kit.Pill("Ten more", () =>
            {
                _questions = PracticeExtras.Questions(_sets, 10, Speaker.Available);
                _index = 0;
                _right = 0;
                _picked = null;
                Redraw();
                Ask();
            }, height: 48);
            return Kit.Row(12, more, Carry("Back to the list", Main.Back));
        }
        return _picked == null ? null : Carry(_index == _questions.Count - 1 ? "See how it went" : "Next", Primary);
    }

    protected override UIElement Body()
    {
        if (Question is not { } q)
            return Score("Your score", _right, _questions.Count,
                _right == _questions.Count ? "Every one. These won't catch you out." : "The readings are on the list page: the ones with a small っ are the ones to watch.",
                "数", Theme.Block(Tint.Skill));

        var color = Theme.Of(NumbersPage.TintOf(q.Set.Kind));
        var page = new StackPanel { Spacing = 12 };
        var face = Kit.Column(6, Kit.Eyebrow($"Question {_index + 1} of {_questions.Count}", color),
            Kit.T(q.Heard ? "Which one was said?" : "How is it read?", 14, 600, Theme.Muted));
        if (!q.Heard || _picked != null) face.Children.Add(Kit.J(q.Item.Written, 56, 700, color, wrap: false));
        face.Children.Add(Kit.Note(q.Set.Counts, 13));
        var say = q.Heard || _picked != null ? Kit.Play(Spoken(q), color, 48) : null;
        page.Children.Add(Kit.Card(Kit.Split(face, say), 26, 26));

        var choices = new List<UIElement?>();
        for (var i = 0; i < q.Choices.Count; i++)
        {
            var at = i;
            var look = _picked == null ? 0 : i == q.Answer ? 2 : i == _picked ? 3 : 4;
            choices.Add(Kit.Choice(Kit.J(q.Choices[i], 24, 500, wrap: false), look, () => Pick(at), color, q.Choices[i], (i + 1).ToString()));
        }
        page.Children.Add(Kit.Tiles(2, 10, [.. choices]));

        if (_picked != null)
        {
            var also = q.Item.Also.Count > 0 ? $" (also {string.Join(", ", q.Item.Also)})" : "";
            page.Children.Add(Kit.SoftNote($"{q.Item.Written} is {q.Item.Reading}{also}. {q.Set.Rule}", _picked == q.Answer ? Theme.Right : Theme.Wrong));
        }
        return page;
    }
}
