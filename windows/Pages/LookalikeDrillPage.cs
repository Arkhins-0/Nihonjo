using System.Text.RegularExpressions;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;
using Windows.UI;

namespace Nihonjo.Pages;

/// <summary>
/// The which-one questions of a look-alike set, one at a time, with why each choice is right or wrong. A wrong pick
/// goes into the mix-ups notebook under the pattern that belonged there.
/// </summary>
public sealed class LookalikeDrillPage : DrillPage
{
    private readonly LookalikeGroup _group;
    private int _index;
    private int _right;
    private int? _picked;

    public LookalikeDrillPage(MainWindow main, LookalikeGroup group)
        : base(main, Japanese.Plain(group.Title), "似", Theme.Block(Tint.Grammar)) => _group = group;

    private LookalikeDrill? Item => _group.Drill.ElementAtOrDefault(_index);

    protected override (int Done, int Total) Progress() => (Math.Min(_index, _group.Drill.Count), _group.Drill.Count);

    protected override IEnumerable<(string Label, string Value, Color Color)> Figures() =>
    [
        ("Questions left", Math.Max(0, _group.Drill.Count - _index - (_picked != null ? 1 : 0)).ToString(), Theme.Primary),
        ("Right", _right.ToString(), Theme.Of(Tint.Sentences)),
    ];

    protected override IEnumerable<(string Key, string What)> KeyHelp =>
        [("1 to 8", "Pick a pattern"), ("Space", "Next question"), ("Esc", "Leave")];

    protected override void Pick(int index)
    {
        if (Item is not { } item || _picked != null || index >= item.Choices.Count) return;
        _picked = index;
        if (index == item.Answer) _right++;
        else
        {
            var member = _group.Members.ElementAtOrDefault(item.Answer);
            if (member != null)
                new MixUpNotebook(S.Store.Phone).Record(member.Point, _group.Jlpt, item.Choices[index], item.Choices[item.Answer], item.Ja,
                    item.Reasons.ElementAtOrDefault(index), item.Why);
        }
        if (Speaker.Available && S.Store.Speak) Speaker.Say(Speech.OfMarkup(Fill(item, item.Answer)));
        Redraw();
    }

    protected override void Primary()
    {
        if (Item == null)
        {
            Main.Back();
            return;
        }
        if (_picked == null) return;
        _index++;
        _picked = null;
        Redraw();
    }

    private static string Fill(LookalikeDrill item, int choice) => Regex.Replace(item.Ja, "＿+", item.Choices.ElementAtOrDefault(choice) ?? "");

    protected override FrameworkElement? Footer()
    {
        if (Item == null)
        {
            var again = Kit.Pill("Try them again", () => { _index = 0; _right = 0; _picked = null; Redraw(); }, height: 48);
            var leave = Carry("Back", Main.Back);
            return Kit.Row(12, again, leave);
        }
        return _picked == null ? null : Carry(_index == _group.Drill.Count - 1 ? "See how it went" : "Next", Primary);
    }

    protected override UIElement Body()
    {
        if (Item is not { } item)
            return Score("Look-alikes", _right, _group.Drill.Count,
                _right == _group.Drill.Count ? "Every one. These won't catch you out." : "The ones you missed are in Mix-ups on the Practice page, with their reasons.",
                "似", Theme.Block(Tint.Grammar));

        var page = new StackPanel { Spacing = 12 };
        var answered = _picked != null;
        var sentence = answered
            ? Furigana.Markup(Fill(item, item.Answer), 30, S.Store.Readings, null, Japanese.Plain(item.Choices[item.Answer]), Theme.Of(Tint.Sentences))
            : Furigana.Markup(item.Ja, 30, S.Store.Readings);
        page.Children.Add(Kit.Card(Kit.Column(10, Kit.Eyebrow($"Question {_index + 1} of {_group.Drill.Count}", Theme.Of(Tint.Grammar)), sentence), 26, 26));

        var choices = new List<UIElement?>();
        for (var i = 0; i < item.Choices.Count; i++)
        {
            var at = i;
            var look = _picked == null ? 0 : i == item.Answer ? 2 : i == _picked ? 3 : 4;
            choices.Add(Kit.Choice(Furigana.Markup(item.Choices[i], 22, S.Store.Readings), look, () => Pick(at), LookalikeGroupPage.MemberColor(i),
                Japanese.Plain(item.Choices[i]), (i + 1).ToString()));
        }
        page.Children.Add(Kit.Tiles(item.Choices.Count > 2 ? 2 : 1, 10, [.. choices]));

        if (answered)
        {
            if (_picked != item.Answer && item.Reasons.ElementAtOrDefault(_picked!.Value) is { Length: > 0 } miss)
                page.Children.Add(Kit.SoftNote(miss, Theme.Wrong, Japanese.Plain(item.Choices[_picked.Value])));
            var why = item.Why ?? item.Reasons.ElementAtOrDefault(item.Answer);
            if (!string.IsNullOrWhiteSpace(why))
                page.Children.Add(Kit.SoftNote(why, Theme.Right, Japanese.Plain(item.Choices[item.Answer])));
            if (!string.IsNullOrWhiteSpace(item.En)) page.Children.Add(Kit.Note(item.En, 14));
            if (item.Words.Count > 0)
                page.Children.Add(Kit.Note(string.Join("   ", item.Words.Select(w => $"{w.W} {w.R} {w.En}")), 12.5, Theme.Faint));
        }
        return page;
    }
}
