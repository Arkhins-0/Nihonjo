using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The Listening page: pick a level and a drill. Everything is said by the PC's own Japanese voices, a woman's
/// and a man's for the speakers where Windows has both. Where it has none, the page says so plainly and leads
/// to where the voice is added, and nothing starts.
/// </summary>
public sealed partial class ListeningHomePage : PageBase
{
    private int _level = 5;
    private int _count = 10;
    private bool _studied = true;
    private bool _loaded;
    private bool _showSkills;

    public ListeningHomePage(MainWindow main) : base(main) { }

    public override void Shown(object? arg)
    {
        // Coming back from Windows' voice settings may have changed what this PC can say.
        Speaker.Refresh();
        if (!_loaded)
        {
            _loaded = true;
            (_level, _count, _studied) = Listening.Setup(S.Store);
        }
        Listening.Use(S.Course);
        Set(Scroll(Build()));
    }

    private void Change(int? level = null, int? count = null, bool? studied = null)
    {
        _level = level ?? _level;
        _count = count ?? _count;
        _studied = studied ?? _studied;
        Listening.SaveSetup(S.Store, _level, _count, _studied);
        Shown(null);
    }

    private void Start(ListeningDrill drill, ListeningSkill? skill = null) =>
        Main.Push(new ListeningPage(Main, new ListeningConfig(drill, _level, _count, _studied, skill?.Key)));

    private UIElement Build()
    {
        var violet = Theme.Of(Tint.Dialogue);
        var ready = Speaker.Available;
        var items = Listening.Items(S.Course, _level);
        var (done, total) = Listening.Progress(S.Course, S.Store, _level);

        var page = new StackPanel();
        page.Children.Add(Kit.Header("Listening", "聴", "Train your ear", null, Main.Back));

        if (!ready)
        {
            var words = Kit.Column(1,
                Kit.T("No Japanese voice on this PC", 15, 700),
                Kit.Note("Listening is played by a Japanese voice, and Windows has none yet, so nothing here can be played. Add Windows' free Japanese voice, then come back.", 13));
            words.VerticalAlignment = VerticalAlignment.Center;
            var card = Kit.TintCard(Kit.Split(Kit.Row(14, Kit.GlyphTile("音", violet, 40), words), Kit.Pill("Add the voice", Main.OpenSound, violet, 40), 16), violet, 14);
            card.Margin = new Thickness(0, 0, 0, 16);
            page.Children.Add(card);
        }
        else
            page.Children.Add(Kit.Note("You hear it first and read it only after you answer. Replay as often as you like, at the usual speed or slowly.").WithMargin(4, 0, 4, 14));

        var left = new StackPanel();
        left.Children.Add(Hero(done, total, items.Count > 0, ready));
        left.Children.Add(Kit.Section("Set up", "設定"));
        left.Children.Add(SetupCard());
        if (total > 0)
        {
            left.Children.Add(Kit.Section("Your list", "一覧"));
            left.Children.Add(Kit.ListGroup(Kit.ListRow($"N{_level}", $"All N{_level} listening", $"{done} of {total} done", Theme.Block(Tint.Dialogue),
                $"{done}/{total}", onClick: () => Main.Push(new ListeningListPage(Main, _level)))));
        }

        var right = new StackPanel();
        if (items.Count > 0) right.Children.Add(JlptSection(items, ready));
        right.Children.Add(Kit.Section("Sounds and sentences", "音"));
        right.Children.Add(Kit.Note("The sound drills don't depend on what you have studied: they train the ear for the level you picked.").WithMargin(6, 0, 6, 8));
        right.Children.Add(Kit.ListGroup(
            DrillRow(ListeningDrill.Numbers, ready, null, Theme.Block(Tint.Skill)),
            DrillRow(ListeningDrill.LongShort, ready, null, Theme.Block(Tint.Skill)),
            DrillRow(ListeningDrill.Casual, ready, null, Theme.Block(Tint.Skill)),
            DrillRow(ListeningDrill.SentenceMeaning, ready, null, Theme.Block(Tint.Sentences))));

        page.Children.Add(Kit.Cols(28, [5, 6], left, right));
        return page;
    }

    private FrameworkElement Hero(int done, int total, bool hasItems, bool ready)
    {
        var fraction = total > 0 ? (double)done / total : 0;
        var number = Kit.T(done.ToString(), 56, 700, Theme.White, wrap: false, tracking: -1.5);
        number.LineHeight = 60;
        var words = Kit.Column(0, Kit.Eyebrow(Listening.SpeedLabel(_level)), number,
            Kit.T($"of {total} recordings done", 16, 600, Theme.White80, wrap: false));
        var ring = new Ring(fraction, Theme.White, Color.FromArgb(0x3D, 255, 255, 255), 88, 9,
            Kit.T($"{(int)(fraction * 100)}%", 19, 700, Theme.White, wrap: false));
        ring.VerticalAlignment = VerticalAlignment.Top;
        var body = new StackPanel();
        body.Children.Add(Kit.Split(words, ring, 16));
        if (ready && hasItems)
        {
            var pill = Kit.HeroPill("Continue", () => Start(ListeningDrill.JlptMix));
            pill.Margin = new Thickness(0, 18, 0, 0);
            body.Children.Add(pill);
        }
        else if (total > 0)
        {
            var pill = Kit.HeroPill("See the list", () => Main.Push(new ListeningListPage(Main, _level)));
            pill.Margin = new Thickness(0, 18, 0, 0);
            body.Children.Add(pill);
        }
        return Kit.Hero(Theme.Block(Tint.Dialogue), "聴", body, artSize: 190);
    }

    private FrameworkElement SetupCard()
    {
        var column = Kit.Column(10);
        column.Children.Add(Kit.Eyebrow("Level", Theme.Faint));
        var levels = new[] { "N5", "N4", "N3", "N2", "N1" };
        column.Children.Add(new PillTabs(levels, 5 - _level, i => Change(level: 5 - i), i => Theme.Of(Theme.Level(5 - i)), 38));
        column.Children.Add(Kit.Eyebrow("Questions", Theme.Faint).WithMargin(0, 6, 0, 0));
        column.Children.Add(new PillTabs(["10", "20"], _count == 20 ? 1 : 0, i => Change(count: i == 1 ? 20 : 10), null, 38));
        column.Children.Add(Kit.Eyebrow("Sentences from", Theme.Faint).WithMargin(0, 6, 0, 0));
        column.Children.Add(new PillTabs(["What I've studied", "JLPT syllabus"], _studied ? 0 : 1, i => Change(studied: i == 0), null, 38));
        column.Children.Add(Kit.Note(_studied
            ? "Only grammar points you have learned. Used by the sentence drill."
            : "Every grammar point of the level, learned or not. Used by the sentence drill."));
        return Kit.Card(column, 20);
    }

    /// <summary>The JLPT questions: the full paper as one block, each question type a row, and the skills to train one at a time.</summary>
    private FrameworkElement JlptSection(List<ListeningItem> items, bool ready)
    {
        var violet = Theme.Block(Tint.Dialogue);
        var askable = Listening.Askable(items);
        var counts = askable.GroupBy(i => i.Type).ToDictionary(g => g.Key, g => g.Count());
        var written = items.Select(i => i.Type).ToHashSet();
        var skills = Listening.SkillCounts(items);

        var column = new StackPanel();
        column.Children.Add(Kit.Section("JLPT questions", "聴解"));
        column.Children.Add(Kit.Note("Written like the real paper, with a reason for every choice after you answer. " +
            (ready ? "A woman's voice plays the women, a man's the men, where Windows has both." : "They need a Japanese voice on this PC.")).WithMargin(6, 0, 6, 10));

        var mixCount = counts.Values.Sum();
        column.Children.Add(ColorBlock(ListeningDrill.JlptMix, mixCount, ready));

        var rows = ListeningDrill.All.Where(d => d.Jlpt && d != ListeningDrill.JlptMix)
            // A type the level's paper has, but with nothing written for it yet, is left out.
            .Where(d => written.Contains(d.Type!.Key) || !d.OpensAt(_level))
            .Select(d => DrillRow(d, ready, counts.GetValueOrDefault(d.Type!.Key), violet))
            .ToList();
        if (skills.Count > 0)
            rows.Add(Kit.ListRow("技", "Train a skill",
                $"One thing the paper tests at a time: {skills.Count} skills at N{_level} · " + (_showSkills ? "press to hide" : "press to show"),
                Theme.Block(Tint.Skill), locked: !ready, onClick: ready ? () => { _showSkills = !_showSkills; Shown(null); } : null));
        var group = Kit.ListGroup([.. rows]);
        group.Margin = new Thickness(0, 12, 0, 0);
        column.Children.Add(group);

        if (skills.Count > 0 && _showSkills && ready)
        {
            var list = Kit.ListGroup(skills.Select(x => (UIElement?)Kit.ListRow(x.Skill.Glyph, x.Skill.Title, x.Skill.Detail, Theme.Block(Tint.Skill),
                x.Count.ToString(), onClick: () => Start(ListeningDrill.JlptMix, x.Skill))).ToArray());
            list.Margin = new Thickness(0, 12, 0, 0);
            column.Children.Add(list);
        }
        return column;
    }

    private FrameworkElement ColorBlock(ListeningDrill drill, int count, bool ready)
    {
        var block = Kit.ColorBlock(drill.Glyph, drill.Title, drill.Detail, Theme.Block(Tint.Dialogue), count > 0 ? count.ToString() : null,
            ready ? () => Start(drill) : null, 132);
        if (!ready) block.Opacity = 0.45;
        return block;
    }

    /// <summary>A drill as a row: its kanji tile, its name and what it asks, and how many items it has.</summary>
    private UIElement DrillRow(ListeningDrill drill, bool ready, int? count, Color color)
    {
        var opens = drill.OpensAt(_level);
        var open = opens && ready;
        return Kit.ListRow(drill.Glyph, drill.Title, drill.Detail, color, open && count is > 0 ? count.ToString() : null,
            locked: !open, onClick: open ? () => Start(drill) : null,
            trailing: !opens ? Kit.Chip("From N" + drill.FromLevel) : null);
    }
}

/// <summary>Every listening item of a level in order, ticked once heard through, opened one at a time.</summary>
public sealed partial class ListeningListPage : PageBase
{
    private readonly int _level;

    public ListeningListPage(MainWindow main, int level) : base(main) => _level = level;

    public override void Shown(object? arg)
    {
        Listening.Use(S.Course);
        Set(Scroll(Build(), 900));
    }

    private static string SituationOf(ListeningItem item) =>
        new[] { item.SituationEn, item.Lines.FirstOrDefault()?.En ?? "", Japanese.Plain(item.Situation) }.FirstOrDefault(t => t.Length > 0) ?? "Listening";

    private UIElement Build()
    {
        var items = Listening.Items(S.Course, _level);
        var done = Listening.DoneIds(S.Store);
        var count = items.Count(i => done.Contains(i.Id));
        var page = new StackPanel();
        page.Children.Add(Kit.Header($"N{_level} listening", "聴", $"{count} of {items.Count} done", null, Main.Back));
        if (items.Count == 0)
        {
            page.Children.Add(Kit.Note($"No listening for N{_level} in this version yet."));
            return page;
        }

        var figures = Kit.Row(34, Kit.HeroFigure(count.ToString(), "Done", 36), Kit.HeroFigure((items.Count - count).ToString(), "To go", 36), Kit.HeroFigure(items.Count.ToString(), "In all", 36));
        var bar = Kit.Bar(items.Count > 0 ? (double)count / items.Count : 0, Theme.White, Color.FromArgb(0x40, 255, 255, 255), 8);
        bar.Margin = new Thickness(0, 18, 0, 0);
        page.Children.Add(Kit.Hero(Theme.Block(Tint.Dialogue), "聴", Kit.Column(0, figures, bar), artSize: 150));
        page.Children.Add(Kit.Note("A recording counts as done once you have answered all its questions. Open one to hear it again.").WithMargin(6, 14, 6, 0));

        // One group for each run of the same kind, in the list's order.
        var runs = new List<List<ListeningItem>>();
        foreach (var item in items)
        {
            if (runs.Count > 0 && runs[^1][0].Type == item.Type) runs[^1].Add(item);
            else runs.Add([item]);
        }
        foreach (var run in runs)
        {
            var type = ListeningType.Of(run[0].Type);
            page.Children.Add(Kit.Section(type?.Title ?? run[0].Type, ""));
            page.Children.Add(Kit.ListGroup(run.Select(item => (UIElement?)Kit.ListRow(type?.Glyph ?? "聴", SituationOf(item), null, Theme.Block(Tint.Dialogue),
                done: done.Contains(item.Id),
                onClick: () => Main.Push(new ListeningPage(Main, new ListeningConfig(ListeningDrill.Point, _level, 1, true, null, item.Id))))).ToArray()));
        }
        return page;
    }
}
