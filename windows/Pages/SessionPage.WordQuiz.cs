using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Nihonjo.Core;
using Nihonjo.Ui;

namespace Nihonjo.Pages;

/// <summary>
/// The word quiz, by the phone app's rule: a word that comes back for review is shown large with one
/// piece of its reading hidden, and that piece is picked among a few. A word with kanji hides the
/// reading of one of its kanji (or the whole reading when the dictionary doesn't split it); a word
/// written in kana hides one of its kana. The pick never grades by itself: the card then turns over and
/// the learner chooses Again, Hard, Good or Easy. A word that comes back in the same session is the
/// plain card. Kanji are always the plain card.
/// </summary>
public sealed partial class SessionPage
{
    /// <summary>A word with a piece hidden, and what to pick for it.</summary>
    private sealed class Pick
    {
        /// <summary>The word as asked (the hidden piece blanked) and as it really is.</summary>
        public List<Ruby> Hidden = [];
        public List<Ruby> Whole = [];
        public string Ask = "";

        /// <summary>Shown under the word from the start: a one-kana word says nothing without it.</summary>
        public string? Meaning;
        public List<string> Choices = [];
        public int Answer;
        public int? Picked;

        /// <summary>The second kind of question: the word in kana with its meaning (or by ear alone), and its kanji writing is picked.</summary>
        public bool PickKanji;

        /// <summary>With [PickKanji]: the word is only said, its kana and meaning come once a kanji is picked.</summary>
        public bool Heard;

        /// <summary>What is said for the word (its kana), for the question and for hearing it again.</summary>
        public string? Say;

        /// <summary>"Fill the chat": a sentence that uses the word, with the word taken out, and the word is picked among others.</summary>
        public bool Chat;

        public List<Ruby> ChatGap = [];
        public List<Ruby> ChatFull = [];
        public string ChatEn = "";

        /// <summary>The choices are written words (kanji), not readings.</summary>
        public bool Written => PickKanji || Chat;
    }

    /// <summary>Out of a hundred questions left for the reading, how many are asked as Fill the chat.</summary>
    private const int ChatShare = 25;

    /// <summary>The words to fill the gap from.</summary>
    private const int ChatChoices = 4;

    /// <summary>The sentences looked through for a short one.</summary>
    private const int ChatSentences = 30;

    /// <summary>Out of a hundred questions about a word written in kanji, how many ask for the kanji.</summary>
    private const int PickKanjiShare = 35;

    /// <summary>Out of a hundred of those, how many are asked by ear alone.</summary>
    private const int HeardShare = 35;

    /// <summary>Fewer words to pick from than this, and the reading is asked as usual.</summary>
    private const int MinKanjiChoices = 4;

    /// <summary>The deck words written with kanji (writing, kana), read once for the session.</summary>
    private List<(string Written, string Kana)>? _writtenWords;

    /// <summary>As many answers as the phone app offers.</summary>
    private const int Answers = 8;
    private const string Blank = "＿";

    private Pick? _question;

    /// <summary>The word's quiz, or null for the plain card.</summary>
    private Pick? BuildQuestion(Entry entry)
    {
        if (entry.Lesson || entry.Asked || entry.Key.Kind != ItemKind.Word) return null;
        try
        {
            if (!long.TryParse(entry.Key.Item, out var id) || S.StudyWord(id) is not { } brief) return null;
            // Now and then the question is turned round, as the phone app does it.
            if (brief.Kanji != null && Random.Shared.Next(100) < PickKanjiShare && KanjiOf(brief) is { } turned) return turned;
            // Now and then the word is filled into a sentence instead.
            if (brief.Kanji != null && Random.Shared.Next(100) < ChatShare && ChatOf(brief) is { } chat) return chat;
            return ReadingOf(brief);
        }
        catch (Exception e)
        {
            Log.Write("word quiz: " + e.Message);
            return null;
        }
    }

    private static List<T> Shuffled<T>(IEnumerable<T> items)
    {
        var list = items.ToList();
        for (var i = list.Count - 1; i > 0; i--)
        {
            var j = Random.Shared.Next(i + 1);
            (list[i], list[j]) = (list[j], list[i]);
        }
        return list;
    }

    /// <summary>
    /// The word in kana with its meaning (by ear alone now and then, when there is a voice), and its kanji writing to
    /// pick among other words' writings. Null when there are too few to pick from: the reading is asked then.
    /// </summary>
    private Pick? KanjiOf(WordBrief word)
    {
        var written = word.Kanji;
        if (written == null || !written.Any(Japanese.IsKanji)) return null;
        var others = OtherWrittenWords(written, word.Kana);
        if (others.Count < MinKanjiChoices - 1) return null;
        var heard = Speaker.Available && Random.Shared.Next(100) < HeardShare;
        var parts = S.Dictionary.WordFurigana(written, word.Kana);
        var choices = Shuffled(new[] { written }.Concat(others));
        var pick = new Pick
        {
            PickKanji = true,
            Heard = heard,
            Say = word.Kana,
            Whole = parts.Count > 0 ? parts : [new Ruby(written, word.Kana)],
            Hidden = [new Ruby(word.Kana, null)],
            Ask = heard ? "Listen, then pick the kanji" : "Pick the kanji",
            Meaning = heard ? null : word.Meaning,
            Choices = choices,
            Answer = choices.IndexOf(written),
        };
        // Picking the kanji, the reading is the question: it is said at once (by ear whatever the setting says).
        if (Speaker.Available && (heard || S.Store.Speak)) Speaker.Say(word.Kana);
        return pick;
    }

    /// <summary>
    /// Other words to pick the kanji from: those of the learner's decks that look most like [written] first (a kanji in
    /// common, then the same length), so the pick is made by knowing the kanji and not by their number. Only words whose
    /// kanji are all learned, or an unknown kanji would give the wrong ones away. Words read the same way are left out:
    /// both would be right.
    /// </summary>
    private List<string> OtherWrittenWords(string written, string kana)
    {
        var kanji = written.Where(Japanese.IsKanji).ToHashSet();
        var pool = WrittenPool(written, kana).ToList();
        return Shuffled(pool)
            .OrderBy(o => o.Any(kanji.Contains) ? 0 : o.Length == written.Length ? 1 : 2)
            .Take(Answers - 1)
            .ToList();
    }

    /// <summary>The written words of the learner's decks whose kanji are all learned, other than this word and the ones read as it is.</summary>
    private IEnumerable<string> WrittenPool(string written, string kana)
    {
        _writtenWords ??= S.Store.Phone.Words()
            .Where(w => !string.IsNullOrEmpty(w.Kanji) && w.Kanji.Any(Japanese.IsKanji))
            .Select(w => (Written: w.Kanji!, w.Kana))
            .ToList();
        var known = S.ReadableKanjiNow();
        return _writtenWords.Where(w => w.Kana != kana && w.Written != written && !w.Written.Any(c => Japanese.IsKanji(c) && !known.Contains(c.ToString())))
            .Select(w => w.Written).Distinct();
    }

    /// <summary>
    /// Fill the chat, or null when the word has no sentence that fits: only a word written in kanji (a kana word cut out of
    /// a sentence could be a piece of another word), in a short sentence where it stands as a word of its own read as the
    /// card reads it, with three other words that are not in the sentence to choose from.
    /// </summary>
    private Pick? ChatOf(WordBrief word)
    {
        var written = word.Kanji;
        if (written == null || !written.Any(Japanese.IsKanji)) return null;
        var sentences = S.Dictionary.SentencesWith(written, ChatSentences)
            .Where(s => !string.IsNullOrWhiteSpace(s.Translation) && UsesWord(s.Parts, written, word.Kana))
            // A short sentence fits the bubble and leaves one thing to work out.
            .OrderBy(s => s.Text.Length).Take(3).ToList();
        if (sentences.Count == 0) return null;
        var sentence = sentences[Random.Shared.Next(sentences.Count)];
        if (WithGap(sentence.Parts, written) is not { } gap) return null;

        // Words that end as this one does come first: a verb among verbs is a fairer choice.
        var others = Shuffled(WrittenPool(written, word.Kana).Where(w => !sentence.Text.Contains(w)))
            .OrderBy(w => w[^1] == written[^1] ? 0 : 1).Take(ChatChoices - 1).ToList();
        if (others.Count < ChatChoices - 1) return null;

        var parts = S.Dictionary.WordFurigana(written, word.Kana);
        var choices = Shuffled(others.Append(written));
        var pick = new Pick
        {
            Chat = true,
            Whole = parts.Count > 0 ? parts : [new Ruby(written, word.Kana)],
            Hidden = [],
            ChatGap = gap,
            ChatFull = sentence.Parts.ToList(),
            ChatEn = sentence.Translation,
            Ask = "Which word fits the gap?",
            Choices = choices,
            Answer = choices.IndexOf(written),
        };
        return pick;
    }

    /// <summary>The sentence with the word taken out and the gap in its place, or null where that would cut through a part that has a reading.</summary>
    private static List<Ruby>? WithGap(IReadOnlyList<Ruby> parts, string word, string gap = "＿＿")
    {
        var text = string.Concat(parts.Select(p => p.Text));
        var start = text.IndexOf(word, StringComparison.Ordinal);
        if (start < 0 || word.Length == 0) return null;
        var end = start + word.Length;
        var result = new List<Ruby>();
        var at = 0;
        var placed = false;
        foreach (var part in parts)
        {
            var partEnd = at + part.Text.Length;
            if (partEnd <= start || at >= end) result.Add(part);
            else
            {
                if (at < start)
                {
                    if (part.Reading != null) return null;
                    result.Add(new Ruby(part.Text[..(start - at)], null));
                }
                if (!placed)
                {
                    result.Add(new Ruby(gap, null));
                    placed = true;
                }
                if (partEnd > end)
                {
                    if (part.Reading != null) return null;
                    result.Add(new Ruby(part.Text[(end - at)..], null));
                }
            }
            at = partEnd;
        }
        return result;
    }

    /// <summary>
    /// Whether the sentence has the written word as a word of its own read as the kana says: it never cuts through a part
    /// that has a reading. 人 read ひと passes; the 人 inside 大人 (おとな) does not.
    /// </summary>
    private static bool UsesWord(IReadOnlyList<Ruby> parts, string written, string kana)
    {
        var text = string.Concat(parts.Select(p => p.Text));
        var from = text.IndexOf(written, StringComparison.Ordinal);
        while (from >= 0)
        {
            if (ReadingBetween(parts, from, from + written.Length) == kana) return true;
            from = text.IndexOf(written, from + 1, StringComparison.Ordinal);
        }
        return false;
    }

    /// <summary>How the text from start to end is read, or null where that cuts through a part with a reading.</summary>
    private static string? ReadingBetween(IReadOnlyList<Ruby> parts, int start, int end)
    {
        var result = new System.Text.StringBuilder();
        var at = 0;
        foreach (var part in parts)
        {
            var partEnd = at + part.Text.Length;
            var from = Math.Max(start, at);
            var to = Math.Min(end, partEnd);
            if (from < to)
            {
                if (part.Reading == null) result.Append(part.Text, from - at, to - from);
                else if (from == at && to == partEnd) result.Append(part.Reading);
                else return null;
            }
            at = partEnd;
        }
        return result.ToString();
    }

    private Pick? ReadingOf(WordBrief word)
    {
        var pick = new Pick();
        string answer;
        var parts = word.Kanji != null ? S.Dictionary.WordFurigana(word.Kanji, word.Kana) : [];
        var read = Enumerable.Range(0, parts.Count).Where(i => parts[i].Reading != null).ToList();
        if (read.Count > 0)
        {
            // One of the word's kanji, its reading to pick; the other readings stay.
            var at = read[Random.Shared.Next(read.Count)];
            answer = parts[at].Reading!;
            pick.Whole = parts;
            pick.Hidden = parts.Select((p, i) => i == at ? new Ruby(p.Text, new string(Blank[0], Math.Max(1, answer.Length))) : p).ToList();
            pick.Ask = $"How is {parts[at].Text} read here?";
        }
        else if (word.Kanji != null && word.Kanji != word.Kana)
        {
            // The dictionary doesn't split this word's reading: the whole of it is picked.
            answer = word.Kana;
            pick.Whole = [new Ruby(word.Kanji, word.Kana)];
            pick.Hidden = [new Ruby(word.Kanji, null)];
            pick.Ask = "How is it read?";
        }
        else
        {
            // A word written in kana: one of its kana is hidden.
            if (word.Kana.Length == 0) return null;
            answer = word.Kana[Random.Shared.Next(word.Kana.Length)].ToString();
            pick.Whole = [new Ruby(word.Kana, null)];
            pick.Hidden = [new Ruby(word.Kana.Replace(answer, Blank), null)];
            pick.Ask = "Which kana is missing?";
            if (word.Kana.Length == 1) pick.Meaning = word.Meaning;
        }

        // Other words' readings of the same length, and one kana shorter, as the phone app takes them.
        var others = S.Dictionary.KanaReadingsOfLength(answer.Length, Answers);
        if (answer.Length > 1) others.AddRange(S.Dictionary.KanaReadingsOfLength(answer.Length - 1, Answers));
        var choices = Shuffled(new[] { answer }.Concat(Shuffled(others)).Distinct().Take(Answers));
        if (choices.Count < 2) return null;
        pick.Choices = choices;
        pick.Answer = choices.IndexOf(answer);
        return pick;
    }

    /// <summary>Fill the chat: the sentence with its word missing and its English under it; whole again once the word is picked.</summary>
    private UIElement ChatBubble(Pick pick)
    {
        var color = Theme.Of(Tint.Words);
        var line = Furigana.Build(_revealed ? pick.ChatFull : pick.ChatGap, 24, S.Store.Readings, null, _revealed ? pick.Whole.Sum(p => p.Text.Length) > 0 ? string.Concat(pick.Whole.Select(p => p.Text)) : null : null, color);
        var head = Kit.Split(Kit.Eyebrow(_revealed ? "The sentence" : "Fill the gap", color),
            _revealed ? Kit.Play(Speech.OfParts(pick.ChatFull), color, 34) : null);
        var body = Kit.Column(8, head, line, Kit.Note(pick.ChatEn, 14));
        return Kit.TintCard(body, color, 18, 18);
    }

    /// <summary>A number key: an answer while the quiz is open, a grade once the card is turned over.</summary>
    private void Digit(int index)
    {
        if (_twin != null && !_revealed)
        {
            TwinChoose(index);
            return;
        }
        if (_question != null && !_revealed)
        {
            if (index < _question.Choices.Count) Choose(_question, index);
            return;
        }
        if (index < 4) Answer((Grade)(index + 1));
    }

    private void Choose(Pick pick, int index)
    {
        if (_revealed || pick.Picked != null) return;
        pick.Picked = index;
        Reveal();
        // In a chat the whole line is what is said once the word is picked, not the word again.
        if (pick.Chat && Speaker.Available && S.Store.Speak) Speaker.Say(Speech.OfParts(pick.ChatFull));
    }

    /// <summary>The word large over the answers; once answered, the whole reading, the right answer in green and a wrong pick in red.</summary>
    private UIElement QuestionCard(Entry entry, Pick pick)
    {
        var body = new StackPanel { Spacing = 16 };
        var state = entry.Card.State == CardState.Review ? "Review" : "Learning";
        var tags = Kit.Row(8, Kit.Chip("Word", Theme.Block(Tint.Words), solid: true), Kit.Chip(state));
        tags.HorizontalAlignment = HorizontalAlignment.Center;
        body.Children.Add(tags);

        if (pick.Chat) body.Children.Add(ChatBubble(pick));
        var shown = _revealed ? pick.Whole : pick.Hidden;
        if (pick.Chat && !_revealed) shown = [];
        if (pick.Heard && !_revealed)
        {
            // By ear the word itself stays hidden until a kanji is picked.
            var prompt = Kit.T("What word is this?", 22, 600, Theme.Muted);
            prompt.HorizontalAlignment = HorizontalAlignment.Center;
            body.Children.Add(prompt);
            shown = [];
        }
        var letters = shown.Sum(p => p.Text.Length);
        // A word in kana runs longer than in kanji, so the kanji question is set smaller to stay on one line.
        var size = pick.Written ? (letters > 6 ? 40 : 52) : letters > 6 ? 44 : letters > 4 ? 56 : 76;
        if (shown.Count > 0)
        {
            var front = Furigana.Build(shown, size, true, markColor: Theme.Of(Tint.Words), room: pick.Whole.Any(p => p.Reading != null));
            front.HorizontalAlignment = HorizontalAlignment.Center;
            body.Children.Add(front);
        }
        if (pick.PickKanji && pick.Say != null && Speaker.Available)
        {
            var play = Kit.Play(pick.Say, Theme.Block(Tint.Words), 44);
            play.HorizontalAlignment = HorizontalAlignment.Center;
            body.Children.Add(play);
        }
        if (pick.Meaning != null && !_revealed)
        {
            var meaning = Kit.T(pick.Meaning, 16, 600, Theme.Muted, lines: 2);
            meaning.HorizontalAlignment = HorizontalAlignment.Center;
            meaning.TextAlignment = TextAlignment.Center;
            body.Children.Add(meaning);
        }

        var ask = Kit.Note(pick.Ask, 14);
        ask.HorizontalAlignment = HorizontalAlignment.Center;
        body.Children.Add(ask);

        var choices = new List<UIElement?>();
        for (var i = 0; i < pick.Choices.Count; i++)
        {
            var at = i;
            var look = !_revealed ? 0 : i == pick.Answer ? 2 : i == pick.Picked ? 3 : 4;
            choices.Add(Kit.Choice(Kit.J(pick.Choices[i], pick.Written ? 26 : 21, 500, wrap: false), look, () => Choose(pick, at), Theme.Of(Tint.Words), pick.Choices[i], (i + 1).ToString()));
        }
        // Written words run longer than readings of the same length of sound: two to a row when any is long.
        var wide = pick.Written && pick.Choices.Any(c => c.Length > 3);
        body.Children.Add(Kit.Tiles(pick.Choices.Count > 4 && !wide ? 4 : 2, 10, [.. choices]));
        return Kit.Card(body, 26, 28);
    }
}
