namespace Nihonjo.Core;

/// <summary>A written form of a word: [Form] as found, read [Kana].</summary>
public sealed record WordForm(long EntryId, string Form, string Kana, bool IsKana);

/// <summary>
/// A piece of a text being read: a word found in the dictionary (with the form it was found as, which
/// may be its dictionary form, and readings over its kanji) or plain text around it.
/// </summary>
public sealed record ReaderPiece(string Text, int Start, List<Ruby>? Furigana = null, WordForm? Match = null);

/// <summary>
/// Dictionary forms a conjugated word may come from: 食べました → 食べる, 書いて → 書く, 高かった → 高い,
/// 来ない → 来る. Only candidates; the dictionary says which are words. Two steps are followed
/// (書かせられた → 書かせられる → 書く). The same rules as the phone's.
/// </summary>
public static class Deinflection
{
    /// <summary>[Whole] rules hold the whole verb (します → する), so they may match the word itself.</summary>
    private sealed record Rule(string From, string To, bool Whole = false);

    private sealed record Row(string U, string I, string A, string E, string O, string Ta, string Te);

    private static readonly List<Rule> Rules = Build();

    private static List<Rule> Build()
    {
        var rules = new List<Rule>();
        // Polite and plain endings on a stem that ends in る (ichidan): 食べ + ます → 食べる.
        string[] ichidan =
        [
            "ます", "ました", "ません", "ませんでした", "ましょう", "た", "て", "ない", "なかった",
            "なくて", "られる", "させる", "よう", "れば", "ろ", "たい", "たかった", "たくない", "ず", "ずに",
            "ている", "ていた", "てる", "てた", "ちゃう", "ちゃった", "られた", "させた", "られない", "させない",
        ];
        foreach (var ending in ichidan) rules.Add(new Rule(ending, "る"));

        // Godan: each ending row and the forms built on it.
        Row[] rows =
        [
            new("う", "い", "わ", "え", "お", "った", "って"),
            new("く", "き", "か", "け", "こ", "いた", "いて"),
            new("ぐ", "ぎ", "が", "げ", "ご", "いだ", "いで"),
            new("す", "し", "さ", "せ", "そ", "した", "して"),
            new("つ", "ち", "た", "て", "と", "った", "って"),
            new("ぬ", "に", "な", "ね", "の", "んだ", "んで"),
            new("ぶ", "び", "ば", "べ", "ぼ", "んだ", "んで"),
            new("む", "み", "ま", "め", "も", "んだ", "んで"),
            new("る", "り", "ら", "れ", "ろ", "った", "って"),
        ];
        foreach (var r in rows)
        {
            foreach (var ending in new[] { "ます", "ました", "ません", "ませんでした", "ましょう", "たい", "たかった", "たくない", "ながら", "に" })
                rules.Add(new Rule(r.I + ending, r.U));
            foreach (var ending in new[] { "ない", "なかった", "なくて", "れる", "せる", "れた", "せた", "ず", "ずに" })
                rules.Add(new Rule(r.A + ending, r.U));
            foreach (var ending in new[] { "ば", "る", "た", "ない", "ます" }) rules.Add(new Rule(r.E + ending, r.U)); // potential, conditional
            rules.Add(new Rule(r.E, r.U)); // command
            rules.Add(new Rule(r.O + "う", r.U)); // volitional
            rules.Add(new Rule(r.Ta, r.U));
            rules.Add(new Rule(r.Te, r.U));
            rules.Add(new Rule(r.Te + "いる", r.U));
            rules.Add(new Rule(r.Te + "いた", r.U));
            rules.Add(new Rule(r.Te + "る", r.U));
        }
        // 行く is the one く verb with って and った.
        rules.Add(new Rule("った", "く"));
        rules.Add(new Rule("って", "く"));

        // する and 来る, with or without a noun before する (勉強します → 勉強する).
        foreach (var ending in new[]
                 {
                     "します", "しました", "しません", "しませんでした", "しましょう", "した", "して", "しない", "しなかった",
                     "される", "させる", "しよう", "すれば", "しろ", "したい", "している", "していた", "してる", "せず",
                 })
            rules.Add(new Rule(ending, "する", true));
        foreach (var ending in new[] { "ます", "ました", "ません", "た", "て", "ない", "なかった", "られる", "させる", "よう", "れば", "い", "たい" })
            rules.Add(new Rule("来" + ending, "来る", true));
        foreach (var ending in new[] { "きます", "きました", "きません", "きた", "きて", "こない", "こなかった", "こられる", "こよう", "くれば", "こい" })
            rules.Add(new Rule(ending, "くる", true));

        // い-adjectives: 高かった → 高い.
        foreach (var ending in new[] { "かった", "くない", "くなかった", "くて", "く", "ければ", "さ", "そう", "すぎる", "くなる", "くなった" })
            rules.Add(new Rule(ending, "い"));

        // Longest endings first; a stable sort keeps the phone's order among equals.
        return rules.Select((rule, index) => (rule, index)).OrderByDescending(x => x.rule.From.Length).ThenBy(x => x.index)
            .Select(x => x.rule).ToList();
    }

    /// <summary>[text] itself first, then every dictionary form it may come from, most likely first.</summary>
    public static List<string> Candidates(string text)
    {
        var found = new List<string> { text };
        var seen = new HashSet<string> { text };
        var frontier = new List<string> { text };
        for (var step = 0; step < 2; step++)
        {
            var next = new List<string>();
            foreach (var word in frontier)
                foreach (var rule in Rules)
                {
                    if (!word.EndsWith(rule.From, StringComparison.Ordinal) || !(word.Length > rule.From.Length || rule.Whole)) continue;
                    var basis = word[..^rule.From.Length] + rule.To;
                    if (!seen.Add(basis)) continue;
                    found.Add(basis);
                    next.Add(basis);
                }
            frontier = next;
        }
        return found;
    }
}

/// <summary>
/// Reads Japanese text the way the phone's Read does: from each kanji or katakana word it takes the
/// longest piece the dictionary knows, undoing verb and adjective endings (書いて is 書く), and puts the
/// dictionary's reading over its kanji. Hiragana between words stays plain, but any spot can be looked
/// up with <see cref="LookUp"/>, so kana words and particles can be picked too. Readings come from the
/// dictionary, not the sentence, so a word with several readings shows its most common one.
/// </summary>
public sealed class WordSplitter(Dictionary dictionary)
{
    private const int MaxWordLength = 10;
    private const string Particles = "はをのへもにとでが";

    /// <summary>The text as pieces, in order, covering all of it.</summary>
    public List<ReaderPiece> Read(string text)
    {
        // Every stretch that might be a word, from each place a word can start, and the forms it may come from.
        var spans = new Dictionary<int, List<string>>();
        for (var i = 0; i < text.Length; i++)
            if (IsWordStart(text, i)) spans[i] = SpansFrom(text, i);
        var found = dictionary.FindWordForms(spans.Values.SelectMany(s => s).SelectMany(Deinflection.Candidates).Distinct());

        var pieces = new List<ReaderPiece>();
        var plain = new System.Text.StringBuilder();
        var plainStart = 0;
        void FlushPlain()
        {
            if (plain.Length > 0) pieces.Add(new ReaderPiece(plain.ToString(), plainStart));
            plain.Clear();
        }

        var at = 0;
        while (at < text.Length)
        {
            (string Surface, WordForm Form)? match = null;
            if (spans.TryGetValue(at, out var options))
                foreach (var span in options)
                    if (BestMatch(span, found) is { } form)
                    {
                        match = (span, form);
                        break;
                    }
            if (match == null)
            {
                if (plain.Length == 0) plainStart = at;
                plain.Append(text[at]);
                at++;
                continue;
            }
            FlushPlain();
            var (surface, word) = match.Value;
            pieces.Add(new ReaderPiece(surface, at, FuriganaFor(surface, word), word));
            at += surface.Length;
        }
        FlushPlain();
        return pieces;
    }

    /// <summary>
    /// The word starting at [at]: the longest stretch from there that is a word or a form of one, and what it
    /// was found as. Null when nothing there is in the dictionary.
    /// </summary>
    public (string Span, WordForm Form)? LookUp(string text, int at)
    {
        if (at < 0 || at >= text.Length || !IsJapanese(text[at])) return null;
        var spans = SpansFrom(text, at);
        var found = dictionary.FindWordForms(spans.SelectMany(Deinflection.Candidates).Distinct());
        foreach (var span in spans)
            foreach (var form in Deinflection.Candidates(span))
                if (found.TryGetValue(form, out var words) && words.Count > 0) return (span, words[0]);
        return null;
    }

    /// <summary>The best word for [span], or null: the span itself first, then its dictionary forms.</summary>
    private static WordForm? BestMatch(string span, Dictionary<string, List<WordForm>> found)
    {
        var kanjiRun = span.TakeWhile(IsKanji).Count();
        // 今日は and 日本では are words or nearly, but in a text the は and では are particles.
        if (kanjiRun > 0 && span.Length > kanjiRun)
        {
            var tail = span[kanjiRun..];
            if (tail.Length <= 2 && tail.All(c => Particles.Contains(c))) return null;
        }
        foreach (var form in Deinflection.Candidates(span))
            if (found.TryGetValue(form, out var words) && words.Count > 0)
            {
                var first = words[0];
                // A kanji word must be found as one: kana alone (の, は) don't make a kanji word.
                return kanjiRun == 0 || !first.IsKana || first.Form == span ? first : null;
            }
        return null;
    }

    /// <summary>
    /// The furigana over [surface]: the dictionary form's readings over the kanji the two share, the rest
    /// plain (食べました takes た over 食 from 食べる).
    /// </summary>
    private static List<Ruby>? FuriganaFor(string surface, WordForm form)
    {
        if (!surface.Any(IsKanji)) return null;
        var written = form.Form;
        // The kanji part and its kana: the kana after the last kanji are the same in both.
        var lastKanji = written.ToList().FindLastIndex(IsKanji);
        if (lastKanji < 0) return null;
        var okurigana = written[(lastKanji + 1)..];
        var stemReading = okurigana.Length > 0 && form.Kana.EndsWith(okurigana, StringComparison.Ordinal) ? form.Kana[..^okurigana.Length] : form.Kana;
        var stem = written[..(lastKanji + 1)];
        if (!surface.StartsWith(stem, StringComparison.Ordinal)) return null;
        // 来る is read こ, き or く by what follows: 来ない, 来ます, 来れば.
        if (written == "来る")
        {
            var reading = surface.Length > 1
                ? surface[1] switch { 'な' or 'よ' or 'さ' or 'ら' or 'い' => "こ", 'ま' or 'た' or 'て' => "き", _ => "く" }
                : "く";
            var result = new List<Ruby> { new("来", reading) };
            if (surface.Length > 1) result.Add(new Ruby(surface[1..], null));
            return result;
        }
        var compounds = SplitReading(stem, stemReading);
        var rest = surface[stem.Length..];
        if (rest.Length > 0) compounds.Add(new Ruby(rest, null));
        return compounds;
    }

    /// <summary>
    /// The stem's reading split where kana sit between its kanji (取り扱い: と + り + あつか + い), so each
    /// kanji part gets its own reading; the whole stem over one reading otherwise.
    /// </summary>
    private static List<Ruby> SplitReading(string stem, string reading)
    {
        var parts = new List<(string Text, bool Kanji)>();
        foreach (var c in stem)
        {
            var kanji = IsKanji(c);
            if (parts.Count > 0 && parts[^1].Kanji == kanji) parts[^1] = (parts[^1].Text + c, kanji);
            else parts.Add((c.ToString(), kanji));
        }
        if (parts.Count == 1) return [new Ruby(stem, reading)];
        // Find each kana part in the reading, in order, and give the kanji the reading between.
        var result = new List<Ruby>();
        var at = 0;
        for (var index = 0; index < parts.Count; index++)
        {
            var (text, kanji) = parts[index];
            if (!kanji)
            {
                result.Add(new Ruby(text, null));
                at += text.Length;
                continue;
            }
            var end = index + 1 >= parts.Count
                ? reading.Length
                : at + 1 <= reading.Length ? reading.IndexOf(parts[index + 1].Text, at + 1, StringComparison.Ordinal) : -1;
            if (end <= at) return [new Ruby(stem, reading)];
            result.Add(new Ruby(text, reading[at..end]));
            at = end;
        }
        return result;
    }

    /// <summary>Stretches from [start] that might be a word, longest first, never across punctuation or spaces.</summary>
    private static List<string> SpansFrom(string text, int start)
    {
        var end = start;
        while (end < text.Length && end - start < MaxWordLength && IsJapanese(text[end])) end++;
        var spans = new List<string>();
        for (var to = end; to > start; to--) spans.Add(text[start..to]);
        return spans;
    }

    /// <summary>A word can start at a kanji, or at katakana that doesn't follow katakana.</summary>
    private static bool IsWordStart(string text, int at)
    {
        var c = text[at];
        return IsKanji(c) || (IsKatakana(c) && (at == 0 || !IsKatakana(text[at - 1])));
    }

    public static bool IsKanji(char c) => c is >= '一' and <= '\u9FFF' or >= '\u3400' and <= '\u4DBF' or '々' or '〆';

    public static bool IsKatakana(char c) => c is >= 'ァ' and <= 'ヺ' or 'ー';

    public static bool IsHiragana(char c) => c is >= 'ぁ' and <= 'ゖ';

    /// <summary>A letter a word can be made of: kanji, katakana or hiragana (not punctuation, spaces or Latin).</summary>
    public static bool IsJapanese(char c) => IsKanji(c) || IsKatakana(c) || IsHiragana(c);
}
