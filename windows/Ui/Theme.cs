using Windows.UI;

namespace Nihonjo.Ui;

/// <summary>One colour for each kind of study, so a part is known by its colour anywhere in the app.</summary>
public enum Tint { Kanji, Words, Sentences, Grammar, Dialogue, Skill, Neutral, Accent }

/// <summary>
/// An accent the app can be drawn in. Each is named after a traditional Japanese colour and has a deep
/// shade (white text sits on it) and a bright one for dark pages. The same ten as the phone app.
/// </summary>
public sealed record AccentColor(string Key, string Title, string Glyph, uint Light, uint Dark);

/// <summary>
/// The colours of the page shown: warm paper, near-black or pure black, with the learner's accent.
/// Everything is flat colour. Pages are built again when the theme or the accent changes, so these
/// are read while building and never kept.
/// </summary>
public static class Theme
{
    public static readonly AccentColor[] Accents =
    [
        new("rose", "Rose", "紅", 0xC2102F, 0xFF4F6D),
        new("vermilion", "Vermilion", "朱", 0xC22A12, 0xFF6B52),
        new("persimmon", "Persimmon", "柿", 0xB45300, 0xFF9F45),
        new("gold", "Gold", "金", 0x8A6500, 0xF2C14B),
        new("bamboo", "Bamboo", "竹", 0x2C7A2B, 0x7FD672),
        new("ocean", "Ocean", "海", 0x00716B, 0x4FDAD2),
        new("sky", "Sky", "空", 0x0062A8, 0x6BB8FF),
        new("indigo", "Indigo", "藍", 0x4A52C9, 0xA5ABFF),
        new("wisteria", "Wisteria", "藤", 0x7C4997, 0xD9A3FF),
        new("sakura", "Sakura", "桜", 0xB5247C, 0xFF8AC9),
    ];

    /// <summary>"light", "dark" or "black" (pure black pages, for OLED screens).</summary>
    public static string Mode { get; set; } = "dark";

    public static AccentColor Accent { get; set; } = Accents[0];

    public static AccentColor AccentOf(string key) => Accents.FirstOrDefault(a => a.Key == key) ?? Accents[0];

    public static bool Dark => Mode != "light";

    public static Color C(uint rgb) => Color.FromArgb(255, (byte)(rgb >> 16), (byte)(rgb >> 8), (byte)rgb);

    private static Color Pick(uint light, uint dark, uint black) => C(Mode == "light" ? light : Mode == "black" ? black : dark);

    // ---- The page and what sits on it

    public static Color Page => Pick(0xFFF8F9, 0x121013, 0x000000);

    /// <summary>The side bar: a step quieter than a card.</summary>
    public static Color Side => Pick(0xFBF1F4, 0x1A171B, 0x0A0A0B);

    /// <summary>A plain card: a step off the page, visible on pure black too.</summary>
    public static Color Card => Pick(0xF5EBEE, 0x1F1B20, 0x18181B);

    /// <summary>Something set into a card: a chip, a field, a key.</summary>
    public static Color CardHigh => Pick(0xE9DFE3, 0x343035, 0x26262B);

    /// <summary>A locked or empty thing.</summary>
    public static Color CardLow => Pick(0xFBF1F4, 0x1A171B, 0x0F0F11);

    public static Color Ink => Pick(0x201A1D, 0xEDE5EA, 0xEDE5EA);
    public static Color Muted => Pick(0x514349, 0xD4C2CA, 0xD4C2CA);
    public static Color Faint => Pick(0x837379, 0x9C8D94, 0x9C8D94);
    public static Color Line => Pick(0xD5C2C8, 0x4F4349, 0x26262B);

    /// <summary>What a row or card gains under the pointer.</summary>
    public static Color Hover => Dark ? Color.FromArgb(0x14, 255, 255, 255) : Color.FromArgb(0x0D, 0, 0, 0);

    public static Color White => Color.FromArgb(255, 255, 255, 255);

    /// <summary>White text a little quieter, on a solid block.</summary>
    public static Color White80 => Color.FromArgb(0xD2, 255, 255, 255);

    /// <summary>The dark words on a white pill.</summary>
    public static Color PillInk => C(0x1E1A1C);

    // ---- The accent

    /// <summary>The accent as text and marks on the page: deep on paper, bright on dark.</summary>
    public static Color Primary => C(Dark ? Accent.Dark : Accent.Light);

    /// <summary>The accent deep enough for white text on it in every theme: the fill of an accent block.</summary>
    public static Color AccentBlock => Dark && Accent.Key == "rose" ? C(0xB4002E) : C(Accent.Light);

    // ---- Study colours

    private static (uint Light, uint Dark) Shades(Tint tint) => tint switch
    {
        Tint.Kanji => (0xE8304F, 0xFF5A75),
        Tint.Words => (0x1A8FE0, 0x4DB3FF),
        Tint.Sentences => (0x23A55A, 0x4FD483),
        Tint.Grammar => (0xE09400, 0xFFC24A),
        Tint.Dialogue => (0x8A5CF6, 0xA98BFF),
        Tint.Skill => (0x0FA9A2, 0x3FD9D2),
        Tint.Neutral => (0x6E5F66, 0xB4A4AC),
        _ => (Accent.Light, Accent.Dark),
    };

    /// <summary>A study colour as text and marks on the page.</summary>
    public static Color Of(Tint tint) => tint == Tint.Accent ? Primary : C(Dark ? Shades(tint).Dark : Shades(tint).Light);

    /// <summary>A study colour as the fill of a solid block with white text on it.</summary>
    public static Color Block(Tint tint) => tint == Tint.Accent ? AccentBlock : Mix(C(Shades(tint).Light), C(0x000000), 0.08);

    /// <summary>A colour faintly over the page: the fill of a tinted card.</summary>
    public static Color Soft(Color color) => Mix(Page, color, Dark ? 0.22 : 0.13);

    public static Color Soft(Tint tint) => Soft(Of(tint));

    public static Color Mix(Color a, Color b, double t) => Color.FromArgb(
        255,
        (byte)Math.Round(a.R + (b.R - a.R) * t),
        (byte)Math.Round(a.G + (b.G - a.G) * t),
        (byte)Math.Round(a.B + (b.B - a.B) * t));

    public static Color Alpha(Color color, double alpha) => Color.FromArgb((byte)Math.Round(255 * alpha), color.R, color.G, color.B);

    /// <summary>N5 green, N4 blue, N3 violet, N2 amber, N1 red.</summary>
    public static Tint Level(int level) => level switch
    {
        5 => Tint.Sentences,
        4 => Tint.Words,
        3 => Tint.Dialogue,
        2 => Tint.Grammar,
        _ => Tint.Kanji,
    };

    // ---- Answers

    public static Color Right => C(Dark ? 0x4CD06Au : 0x2E9E49u);
    public static Color Wrong => C(0xE5484D);
    public static Color Due => C(Dark ? 0xFFC768u : 0xE5A100u);

    /// <summary>Again, Hard, Good, Easy: solid, with white text.</summary>
    public static Color Grade(int grade) => grade switch
    {
        1 => C(0xE5484D),
        2 => C(0xE09400),
        3 => C(0x23A55A),
        _ => C(0x1A8FE0),
    };

    // ---- Memory bands

    /// <summary>Strong, Good, Fading, Weak, by what is left in a month: green, blue, amber, red.</summary>
    public static Tint Band(int band) => band switch
    {
        0 => Tint.Sentences,
        1 => Tint.Words,
        2 => Tint.Grammar,
        _ => Tint.Kanji,
    };
}
