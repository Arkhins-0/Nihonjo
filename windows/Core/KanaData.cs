namespace Nihonjo.Core;

public enum KanaScript { Hiragana, Katakana }

/// <summary>The three kinds of kana the phone's decks hold: the 46 basic ones, those with dakuten or handakuten, and the small ones.</summary>
public enum KanaGroup { Basic, Dakuten, Small }

/// <summary>
/// One kana. [Romaji] is the phone's reading (its Nihon-shiki, with shi, chi, tsu and fu as it spells them);
/// [Alt] the other readings that are right too (は is also "wa" as the particle).
/// </summary>
public sealed record KanaInfo(string Kana, string Romaji, IReadOnlyList<string> Alt, KanaScript Script, KanaGroup Group)
{
    /// <summary>What to show for the reading: a small kana says so.</summary>
    public string Label => Group == KanaGroup.Small ? "small " + Romaji : Romaji;

    /// <summary>The hiragana this kana is (itself, or the hiragana of a katakana).</summary>
    public char Hiragana => Script == KanaScript.Hiragana ? Kana[0] : (char)(Kana[0] - 0x60);

    /// <summary>A short line on how it is read, when there is one worth saying.</summary>
    public string? Note => Hiragana switch
    {
        'は' when Script == KanaScript.Hiragana => "Read \"wa\" when it is the particle は.",
        'へ' when Script == KanaScript.Hiragana => "Read \"e\" when it is the particle へ.",
        'を' when Script == KanaScript.Hiragana => "Read \"o\" in speech; written wo.",
        'ん' => "Read \"m\" before b, p and m.",
        'じ' => "Also written ji; ぢ sounds the same.",
        'ぢ' => "Sounds the same as じ.",
        'づ' => "Sounds the same as ず.",
        'っ' => "A small っ doubles the next sound.",
        'ゃ' or 'ゅ' or 'ょ' => "Small: it joins the kana before it, as きゃ is kya.",
        'ぁ' or 'ぃ' or 'ぅ' or 'ぇ' or 'ぉ' => "Small: used in foreign words.",
        _ => null,
    };
}

/// <summary>A clip of the kana voice: where a kana starts in the recording and where the next one starts.</summary>
public sealed record KanaClip(string Romaji, double StartSec, double? EndSec);

/// <summary>
/// The kana the phone teaches: the same characters in the same order as its Hiragana and Katakana decks
/// (core/japanese/Japanese.kt), the chart's rows, and the clips of the recorded voice (Neural2BKanaVoiceData).
/// </summary>
public static class KanaData
{
    private const string BasicKana = "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもらりるれろやゆよわをん";
    private static readonly string[] BasicRomaji =
    [
        "a", "i", "u", "e", "o", "ka", "ki", "ku", "ke", "ko", "sa", "shi", "su", "se", "so", "ta", "chi", "tsu", "te", "to",
        "na", "ni", "nu", "ne", "no", "ha", "hi", "fu", "he", "ho", "ma", "mi", "mu", "me", "mo", "ra", "ri", "ru", "re", "ro",
        "ya", "yu", "yo", "wa", "wo", "n",
    ];

    private const string DakutenKana = "がぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽ";
    private static readonly string[] DakutenRomaji =
    [
        "ga", "gi", "gu", "ge", "go", "za", "zi", "zu", "ze", "zo", "da", "di", "du", "de", "do", "ba", "bi", "bu", "be", "bo",
        "pa", "pi", "pu", "pe", "po",
    ];

    private const string SmallKana = "ぁぃぅぇぉっゃゅょ";
    private static readonly string[] SmallRomaji = ["a", "i", "u", "e", "o", "tsu", "ya", "yu", "yo"];

    private static readonly Dictionary<char, string[]> Alternatives = new()
    {
        ['は'] = ["wa"],
        ['ん'] = ["m"],
        ['じ'] = ["ji"],
        ['ぢ'] = ["ji", "zi"],
        ['づ'] = ["zu"],
    };

    private static List<KanaInfo> Build(KanaScript script)
    {
        var list = new List<KanaInfo>();
        void Add(string kana, string[] romaji, KanaGroup group)
        {
            for (var i = 0; i < kana.Length; i++)
            {
                var c = kana[i];
                var shown = script == KanaScript.Hiragana ? c : (char)(c + 0x60);
                list.Add(new KanaInfo(shown.ToString(), romaji[i], Alternatives.GetValueOrDefault(c, []), script, group));
            }
        }
        Add(BasicKana, BasicRomaji, KanaGroup.Basic);
        Add(DakutenKana, DakutenRomaji, KanaGroup.Dakuten);
        Add(SmallKana, SmallRomaji, KanaGroup.Small);
        return list;
    }

    /// <summary>The 80 hiragana in the order of the phone's Hiragana deck.</summary>
    public static IReadOnlyList<KanaInfo> Hiragana { get; } = Build(KanaScript.Hiragana);

    /// <summary>The 80 katakana in the order of the phone's Katakana deck.</summary>
    public static IReadOnlyList<KanaInfo> Katakana { get; } = Build(KanaScript.Katakana);

    public static IReadOnlyList<KanaInfo> Of(KanaScript script) => script == KanaScript.Hiragana ? Hiragana : Katakana;

    private static readonly Dictionary<string, KanaInfo> ByKana = Hiragana.Concat(Katakana).ToDictionary(k => k.Kana);

    /// <summary>The kana with this character, or null for anything else (a kanji, a combination, ー).</summary>
    public static KanaInfo? Find(string kana) => ByKana.GetValueOrDefault(kana);

    public static bool IsKana(string text) => ByKana.ContainsKey(text);

    // ---- The chart

    /// <summary>The gojūon as the chart lays it out: a row of five vowel places, with a gap where the kana has no sound.</summary>
    public static IReadOnlyList<string?[]> ChartRows(KanaScript script)
    {
        var rows = "あいうえお かきくけこ さしすせそ たちつてと なにぬねの はひふへほ まみむめも らりるれろ".Split(' ')
            .Select(row => row.Select(c => (string?)c.ToString()).ToArray()).ToList();
        rows.Add(["や", null, "ゆ", null, "よ"]);
        rows.Add(["わ", null, null, null, "を"]);
        rows.Add(["ん", null, null, null, null]);
        return rows.Select(r => r.Select(c => c == null ? null : Convert(c, script)).ToArray()).ToList();
    }

    /// <summary>Dakuten and handakuten: each row is a plain row's kana with the marks.</summary>
    public static IReadOnlyList<string?[]> DakutenRows(KanaScript script) =>
        "がぎぐげご ざじずぜぞ だぢづでど ばびぶべぼ ぱぴぷぺぽ".Split(' ')
            .Select(row => row.Select(c => (string?)Convert(c, script)).ToArray()).ToList();

    /// <summary>The small kana: the vowels, then っ and the three for combinations.</summary>
    public static IReadOnlyList<string?[]> SmallRows(KanaScript script) =>
    [
        "ぁぃぅぇぉ".Select(c => (string?)Convert(c, script)).ToArray(),
        new string?[] { "っ", "ゃ", "ゅ", "ょ", null }.Select(c => c == null ? null : Convert(c, script)).ToArray(),
    ];

    private static string Convert(char c, KanaScript script) => (script == KanaScript.Hiragana ? c : (char)(c + 0x60)).ToString();

    private static string Convert(string c, KanaScript script) => string.Concat(c.Select(ch => Convert(ch, script)));

    /// <summary>Combinations of a kana with a small ゃ, ゅ or ょ: the chart's rows of (combination, reading).</summary>
    public static IReadOnlyList<(string Kana, string Romaji)[]> CombinationRows(KanaScript script)
    {
        (string Start, string Romaji)[] rows =
        [
            ("き", "ky"), ("し", "sh"), ("ち", "ch"), ("に", "ny"), ("ひ", "hy"), ("み", "my"),
            ("り", "ry"), ("ぎ", "gy"), ("じ", "j"), ("び", "by"), ("ぴ", "py"),
        ];
        var small = new[] { "ゃ", "ゅ", "ょ" };
        var vowels = new[] { "a", "u", "o" };
        return rows.Select(r => Enumerable.Range(0, 3)
            .Select(i => (Convert(r.Start + small[i], script), r.Romaji + vowels[i])).ToArray()).ToList();
    }

    // ---- The voice

    private static readonly (string Romaji, double Start)[] Times =
    [
        ("a", 0.240873), ("i", 0.924801), ("u", 1.674406), ("e", 2.454126), ("o", 3.188186),
        ("ka", 3.887367), ("ki", 4.613996), ("ku", 5.374655), ("ke", 6.103286), ("ko", 6.851934),
        ("sa", 7.592576), ("shi", 8.409283), ("su", 9.221987), ("se", 10.114760), ("so", 10.889431),
        ("ta", 11.732161), ("chi", 12.494768), ("tsu", 13.302766), ("te", 14.115632), ("to", 14.808826),
        ("na", 15.536930), ("ni", 16.374133), ("nu", 17.177514), ("ne", 18.033937), ("no", 18.881935),
        ("ha", 19.742415), ("hi", 20.457931), ("fu", 21.217443), ("he", 22.042293), ("ho", 22.718091),
        ("ma", 23.470585), ("mi", 24.282410), ("mu", 25.073976), ("me", 25.875672), ("mo", 26.641190),
        ("ra", 27.418285), ("ri", 28.192486), ("ru", 28.982605), ("re", 29.795878), ("ro", 30.571526),
        ("ya", 31.383351), ("yu", 32.232801), ("yo", 33.046074), ("wa", 33.873818), ("wo", 34.682749),
        ("n", 35.407748), ("ga", 36.164584), ("gi", 36.950361), ("gu", 37.742279), ("ge", 38.569748),
        ("go", 39.372878), ("za", 40.185744), ("zi", 41.003477), ("zu", 41.821210), ("ze", 42.702220),
        ("zo", 43.554026), ("da", 44.400964), ("di", 45.228432), ("du", 46.055900), ("de", 46.893103),
        ("do", 47.710836), ("ba", 48.518834), ("bi", 49.331700), ("bu", 50.076421), ("be", 50.860082),
        ("bo", 51.643743), ("pa", 52.427404), ("pi", 53.157523), ("pu", 53.863305), ("pe", 54.603158),
        ("po", 55.357615)
    ];

    /// <summary>The clip of each sound in the recording, by reading, as the phone cuts it: from its start to the next one's.</summary>
    public static IReadOnlyDictionary<string, KanaClip> Clips { get; } = Times
        .Select((t, i) => new KanaClip(t.Romaji, t.Start, i + 1 < Times.Length ? Times[i + 1].Start : null))
        .ToDictionary(c => c.Romaji);
}
