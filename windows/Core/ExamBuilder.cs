using System.Text.Json;
using System.Text.Json.Serialization;

namespace Nihonjo.Core;

// Builds a mock exam from what the app already has (core/exam/ExamBuilder.kt): the JLPT word list, the course's
// grammar quizzes, its written vocabulary questions (exam_vocab_nX.json), the text-grammar texts, the reading
// passages and the JLPT-style listening items. Wrong choices come from the same level and look alike.

internal sealed class ExamVocabItem
{
    public string Id { get; set; } = "";
    public string Sentence { get; set; } = "";
    public List<string> Choices { get; set; } = [];
    public int Answer { get; set; }
    public string En { get; set; } = "";
    public List<string> Reasons { get; set; } = [];
}

internal sealed class ExamUsageItem
{
    public string Id { get; set; } = "";
    public string Word { get; set; } = "";
    public List<string> Choices { get; set; } = [];
    public int Answer { get; set; }
    public string En { get; set; } = "";
    public List<string> Reasons { get; set; } = [];
}

internal sealed class ExamVocabFile
{
    public List<ExamVocabItem> Context { get; set; } = [];
    public List<ExamVocabItem> Paraphrase { get; set; } = [];
    public List<ExamUsageItem> Usage { get; set; } = [];
}

internal sealed class ExamFileQuestion
{
    public string Question { get; set; } = "";
    public List<string> Choices { get; set; } = [];
    public int Answer { get; set; }
    public string Explanation { get; set; } = "";
    public List<string> Reasons { get; set; } = [];
}

internal sealed class ExamFilePassage
{
    public string Id { get; set; } = "";
    public string Title { get; set; } = "";
    public string Kind { get; set; } = "short";
    public string Text { get; set; } = "";
    public string Translation { get; set; } = "";
    public List<ExamFileQuestion> Questions { get; set; } = [];

    public ExamPassage ToPassage() => new() { Id = Id, Title = Title, Kind = Kind, Text = Text, Translation = Translation };
}

internal sealed class ExamPassageFile
{
    public List<ExamFilePassage> Passages { get; set; } = [];
}

internal sealed class ExamListenLine
{
    public string Speaker { get; set; } = "";
    public string Text { get; set; } = "";
    public string En { get; set; } = "";
}

internal sealed class ExamListenWhy
{
    public string? Trap { get; set; }
    public string En { get; set; } = "";
}

internal sealed class ExamListenAsk
{
    public string Question { get; set; } = "";
    public string En { get; set; } = "";
    public List<string> Choices { get; set; } = [];
    public List<string> ChoicesEn { get; set; } = [];
    public int Answer { get; set; }
    public List<ExamListenWhy> Why { get; set; } = [];
    public bool Show { get; set; }
    public List<JsonElement> Pictures { get; set; } = [];
}

internal sealed class ExamListenItem
{
    public string Id { get; set; } = "";
    public string Type { get; set; } = "";
    public string Skill { get; set; } = "";
    public string Situation { get; set; } = "";
    public string SituationEn { get; set; } = "";
    public string Voice { get; set; } = "";
    public List<ExamListenLine> Lines { get; set; } = [];
    public List<ExamListenAsk> Asks { get; set; } = [];
    public JsonElement? Scene { get; set; }

    /// <summary>Asked with pictures the app would have to draw: the PC leaves these items out.</summary>
    public bool HasPictures => (Scene is { ValueKind: JsonValueKind.Object }) || Asks.Any(a => a.Pictures.Count > 0);
}

internal sealed class ExamListenFile
{
    public List<ExamListenItem> Items { get; set; } = [];
}

/// <summary>Builds the mock exam of a level.</summary>
public sealed class ExamBuilder(Study study)
{
    private static readonly JsonSerializerOptions Json = new() { PropertyNameCaseInsensitive = true };
    private static readonly Random Rng = Random.Shared;

    private T? Read<T>(string name) where T : class
    {
        try
        {
            return study.Course.File(name) is { } text ? JsonSerializer.Deserialize<T>(text, Json) : null;
        }
        catch (Exception e)
        {
            Log.Write($"exam: {name}: {e.Message}");
            return null;
        }
    }

    private static List<T> Shuffled<T>(IEnumerable<T> items)
    {
        var list = items.ToList();
        for (var i = list.Count - 1; i > 0; i--)
        {
            var j = Rng.Next(i + 1);
            (list[i], list[j]) = (list[j], list[i]);
        }
        return list;
    }

    private static T? TakeFirst<T>(List<T> list) where T : class
    {
        if (list.Count == 0) return null;
        var first = list[0];
        list.RemoveAt(0);
        return first;
    }

    /// <summary>The mock exam of [level] (5 for N5 … 1 for N1); [listening] adds the Listening part.</summary>
    public Exam Build(int level, bool listening)
    {
        var config = ExamConfig.ForMock(level, listening);
        var words = study.Dictionary.DeckWords(level).Where(w => !string.IsNullOrWhiteSpace(w.Meaning)).ToList();
        var vocab = Read<ExamVocabFile>($"course/exam_vocab_n{level}.json") ?? new ExamVocabFile();
        var texts = Read<ExamPassageFile>($"course/text_grammar_n{level}.json")?.Passages ?? [];
        var passages = Read<ExamPassageFile>($"course/reading_n{level}.json")?.Passages ?? [];

        var questions = new List<ExamQuestion>();
        questions.AddRange(Vocabulary(level, words, vocab, MockShape.Vocabulary));
        questions.AddRange(Grammar(level, texts, MockShape.Grammar));
        questions.AddRange(Reading(passages, MockShape.ReadingPassages));
        if (listening && config.Sections.Contains(ExamSection.Listening)) questions.AddRange(Listening(level));
        for (var i = 0; i < questions.Count; i++) questions[i].Id = "q" + i;
        return new Exam { Config = config, Questions = questions };
    }

    // ---- Vocabulary

    private static readonly Dictionary<int, (QuestionKind Kind, int Count)[]> VocabularyParts = new()
    {
        [5] = [(QuestionKind.WordReading, 7), (QuestionKind.WordWriting, 5), (QuestionKind.WordContext, 6), (QuestionKind.Paraphrase, 3)],
        [4] = [(QuestionKind.WordReading, 7), (QuestionKind.WordWriting, 5), (QuestionKind.WordContext, 8), (QuestionKind.Paraphrase, 4), (QuestionKind.WordUsage, 4)],
        [3] = [(QuestionKind.WordReading, 8), (QuestionKind.WordWriting, 6), (QuestionKind.WordContext, 11), (QuestionKind.Paraphrase, 5), (QuestionKind.WordUsage, 5)],
        [2] = [(QuestionKind.WordReading, 5), (QuestionKind.WordWriting, 5), (QuestionKind.WordContext, 10), (QuestionKind.Paraphrase, 5), (QuestionKind.WordUsage, 5)],
        [1] = [(QuestionKind.WordReading, 6), (QuestionKind.WordContext, 7), (QuestionKind.Paraphrase, 6), (QuestionKind.WordUsage, 6)],
    };

    /// <summary>The parts with their counts scaled to [total], each part keeping at least one where there is room.</summary>
    private static List<QuestionKind> Scaled((QuestionKind Kind, int Count)[] parts, int total)
    {
        var full = parts.Sum(p => p.Count);
        if (full == 0 || total <= 0) return [];
        var exact = parts.Select(p => (double)p.Count * total / full).ToList();
        var counts = exact.Select(x => Math.Max(total >= parts.Length ? 1 : 0, (int)x)).ToList();
        // What is left goes to the largest remainders, or is taken back from the largest parts.
        var order = Enumerable.Range(0, exact.Count).OrderByDescending(i => exact[i] - (int)exact[i]).ToList();
        var n = 0;
        while (counts.Sum() < total) { counts[order[n % order.Count]]++; n++; }
        while (counts.Sum() > total) counts[counts.IndexOf(counts.Max())]--;
        return parts.SelectMany((p, i) => Enumerable.Repeat(p.Kind, counts[i])).ToList();
    }

    private List<ExamQuestion> Vocabulary(int level, List<WordBrief> all, ExamVocabFile vocab, int count)
    {
        var kinds = Scaled(VocabularyParts[level], count).Take(count).ToList();
        var contexts = Shuffled(vocab.Context);
        var paraphrases = Shuffled(vocab.Paraphrase);
        var usages = Shuffled(vocab.Usage);
        var withKanji = Shuffled(all.Where(w => !string.IsNullOrWhiteSpace(w.Kanji)));
        var anyWords = Shuffled(all);
        var used = new HashSet<long>();
        var facts = new ExamChoiceFacts(study, all);

        WordBrief? NextWord(bool needKanji)
        {
            var source = needKanji ? withKanji : anyWords;
            while (source.Count > 0)
            {
                var word = source[0];
                source.RemoveAt(0);
                if (used.Add(word.Id)) return word;
            }
            return null;
        }

        ExamQuestion? Meaning() => NextWord(false) is { } w ? WordMeaning(w, all, facts) : null;

        var questions = new List<ExamQuestion>();
        foreach (var kind in kinds)
        {
            ExamQuestion? question = kind switch
            {
                // Written items; when a level has run out of them, a word-meaning question stands in.
                QuestionKind.WordContext => (TakeFirst(contexts) is { } c ? Written(c, QuestionKind.WordContext) : null) ?? Meaning(),
                QuestionKind.Paraphrase => (TakeFirst(paraphrases) is { } p ? Written(p, QuestionKind.Paraphrase) : null) ?? Meaning(),
                QuestionKind.WordUsage => (TakeFirst(usages) is { } u ? Usage(u) : null) ?? Meaning(),
                QuestionKind.WordReading => NextWord(true) is { } w ? WordReading(w, all, facts) : null,
                QuestionKind.WordWriting => NextWord(true) is { } w2 ? WordWriting(w2, all, facts) : null,
                _ => null,
            };
            if (question != null) questions.Add(question);
        }
        // The paper keeps each part together.
        return questions;
    }

    private static ExamQuestion? Written(ExamVocabItem item, QuestionKind kind)
    {
        if (item.Choices.Count < 2 || item.Answer < 0 || item.Answer >= item.Choices.Count) return null;
        return new ExamQuestion
        {
            Section = ExamSection.Vocabulary, Kind = kind, Prompt = item.Sentence, Choices = item.Choices, Answer = item.Answer,
            Explanation = string.IsNullOrWhiteSpace(item.En) ? null : item.En,
            Reasons = item.Reasons.Count == item.Choices.Count ? item.Reasons : [],
        };
    }

    private static ExamQuestion? Usage(ExamUsageItem item)
    {
        if (item.Choices.Count < 2 || item.Answer < 0 || item.Answer >= item.Choices.Count) return null;
        return new ExamQuestion
        {
            Section = ExamSection.Vocabulary, Kind = QuestionKind.WordUsage, Prompt = item.Word, Choices = item.Choices, Answer = item.Answer,
            Explanation = string.IsNullOrWhiteSpace(item.En) ? null : item.En,
            Reasons = item.Reasons.Count == item.Choices.Count ? item.Reasons : [],
        };
    }

    /// <summary>Three wrong answers: alike ones first, then close ones, then any. Null when there aren't three.</summary>
    private static List<string>? PickAlike(IEnumerable<string> candidates, string right, Func<string, bool> alike, Func<string, bool> close)
    {
        var pool = Shuffled(candidates.Where(c => !string.IsNullOrWhiteSpace(c) && c != right).Distinct());
        var picked = pool.Where(alike).Concat(pool.Where(close)).Concat(pool).Distinct().Take(3).ToList();
        return picked.Count == 3 ? picked : null;
    }

    /// <summary>The first sense of a dictionary meaning, short enough for an answer button.</summary>
    public static string? ShortMeaning(string? meaning)
    {
        var first = meaning?.Split(';')[0].Trim();
        if (string.IsNullOrWhiteSpace(first)) return null;
        return first.Length > 60 ? first[..57].TrimEnd(',', ' ') + "…" : first;
    }

    private static ExamQuestion Choice(QuestionKind kind, string prompt, string right, List<string> wrong, long wordId,
        string? explanation, string reading, string rightReason, Func<string, string?> wrongReason, bool choicesAreJapanese = true)
    {
        var choices = Shuffled(wrong.Append(right));
        var reasons = choices.Select(c => c == right ? rightReason : wrongReason(c) ?? "").ToList();
        return new ExamQuestion
        {
            Section = ExamSection.Vocabulary, Kind = kind, Prompt = prompt, ChoicesAreJapanese = choicesAreJapanese,
            Choices = choices, Answer = choices.IndexOf(right), Explanation = explanation,
            SourceKind = "word", SourceId = wordId.ToString(), Reading = reading,
            Reasons = reasons.Any(r => r.Length > 0) ? reasons : [],
        };
    }

    private static ExamQuestion? WordReading(WordBrief word, List<WordBrief> all, ExamChoiceFacts facts)
    {
        var right = word.Kana;
        var wrong = PickAlike(all.Select(w => w.Kana), right,
            c => c.Length == right.Length && c[0] == right[0], c => Math.Abs(c.Length - right.Length) <= 1);
        if (wrong == null || word.Kanji == null) return null;
        return Choice(QuestionKind.WordReading, word.Kanji, right, wrong, word.Id, null, word.Kana,
            $"{word.Kanji} is read {word.Kana}{facts.MeaningOf(word)}.", facts.Reading);
    }

    private static ExamQuestion? WordWriting(WordBrief word, List<WordBrief> all, ExamChoiceFacts facts)
    {
        if (word.Kanji == null) return null;
        var right = word.Kanji;
        var wrong = WritingChoices(word, all);
        if (wrong == null) return null;
        return Choice(QuestionKind.WordWriting, word.Kana, right, wrong, word.Id, null, word.Kana,
            $"{word.Kana} is written {right}{facts.MeaningOf(word)}.", w => facts.Spelling(w, right));
    }

    private static ExamQuestion? WordMeaning(WordBrief word, List<WordBrief> all, ExamChoiceFacts facts)
    {
        if (ShortMeaning(word.Meaning) is not { } right) return null;
        var wrong = PickAlike(all.Where(w => w.Id != word.Id).Select(w => ShortMeaning(w.Meaning)).OfType<string>(), right, _ => false, _ => true);
        if (wrong == null) return null;
        return Choice(QuestionKind.WordMeaning, word.Kanji ?? word.Kana, right, wrong, word.Id,
            word.Kanji != null ? $"{word.Kanji}（{word.Kana}）" : null, word.Kana,
            $"{facts.Name(word)} means '{right}'.", facts.Meaning, choicesAreJapanese: false);
    }

    /// <summary>
    /// Three wrong spellings for a 表記 question: the word with a kanji swapped for one that looks like it (休む, 体む).
    /// A swap that spells another word read the same way is a right answer too, so it is left out. Other words of the
    /// same length fill in when the word has too few look-alikes.
    /// </summary>
    private static List<string>? WritingChoices(WordBrief word, List<WordBrief> all)
    {
        if (word.Kanji is not { } right) return null;
        var sameReading = all.Where(w => w.Kana == word.Kana && w.Kanji != null).Select(w => w.Kanji!).ToHashSet();
        var swapped = ExamLookalikes.Misspellings(right).Where(m => !sameReading.Contains(m)).Take(3).ToList();
        if (swapped.Count == 3) return swapped;
        var others = PickAlike(
            all.Where(w => w.Kanji != null).Select(w => w.Kanji!).Where(k => k != right && !sameReading.Contains(k) && !swapped.Contains(k)),
            right, k => k.Length == right.Length && k.Any(c => right.Contains(c)), k => k.Length == right.Length);
        if (others == null) return null;
        var both = swapped.Concat(others).Distinct().Take(3).ToList();
        return both.Count == 3 ? both : null;
    }

    // ---- Grammar

    private List<ExamQuestion> Grammar(int level, List<ExamFilePassage> texts, int count)
    {
        var points = study.Course.Grammar(level);
        // 文章の文法: the blanks of one text, last on the paper.
        var text = Shuffled(texts.Where(t => t.Questions.Count > 0)).FirstOrDefault(t => t.Questions.Count <= count / 2);
        var textQuestions = text?.Questions.Select(q => new ExamQuestion
        {
            Section = ExamSection.Grammar, Kind = QuestionKind.TextGrammar, Prompt = q.Question, Choices = q.Choices, Answer = q.Answer,
            Passage = text.ToPassage(), Explanation = q.Explanation, Reasons = q.Reasons,
        }).ToList() ?? [];
        var left = count - textQuestions.Count;
        var orderShare = Math.Min(3, left / 2);
        var clozes = Shuffled(points.SelectMany(p => p.Quiz.Where(q => !q.IsOrdering).Select(q => (Point: p, Quiz: q))));
        var orders = Shuffled(points.SelectMany(p => p.Quiz.Where(q => q.IsOrdering).Select(q => (Point: p, Quiz: q))));
        var picked = new HashSet<string>();

        // One question per grammar point where possible, so a test covers more of the level.
        List<(GrammarPoint Point, GrammarQuiz Quiz)> Spread(List<(GrammarPoint Point, GrammarQuiz Quiz)> from, int n) =>
            from.Where(x => picked.Add(x.Point.Id)).Concat(from).Distinct().Take(n).ToList();

        var orderItems = Spread(orders, orderShare);
        var clozeItems = Spread(clozes, left - orderItems.Count);

        var questions = new List<ExamQuestion>();
        foreach (var (point, quiz) in clozeItems.Concat(orderItems))
        {
            var explanation = string.Join("\n", new[]
            {
                string.IsNullOrWhiteSpace(quiz.En) ? null : quiz.En,
                !string.IsNullOrWhiteSpace(quiz.Why) && quiz.Reasons.Count == 0 ? quiz.Why : null,
                $"{Japanese.Plain(point.Pattern)}: {point.Meaning}",
            }.OfType<string>());
            if (quiz.IsOrdering && quiz.Parts.Count == 4 && quiz.Parts.Distinct().Count() == 4)
            {
                // The real 文の組み立て: four parts to order in the head, and only the ★ one to pick.
                var star = Rng.Next(2) == 0 ? 1 : 2;
                var choices = Shuffled(quiz.Parts);
                var blanks = string.Join(" ", Enumerable.Range(0, 4).Select(i => i == star ? "＿★＿" : "＿＿＿"));
                var sentence = (quiz.Prefix ?? "") + string.Concat(quiz.Parts) + (quiz.Suffix ?? "");
                questions.Add(new ExamQuestion
                {
                    Section = ExamSection.Grammar, Kind = QuestionKind.GrammarStar,
                    Prompt = string.Join(" ", new[] { string.IsNullOrWhiteSpace(quiz.Prefix) ? null : quiz.Prefix, blanks, string.IsNullOrWhiteSpace(quiz.Suffix) ? null : quiz.Suffix }.OfType<string>()),
                    Choices = choices, Answer = choices.IndexOf(quiz.Parts[star]),
                    Parts = quiz.Parts, Prefix = quiz.Prefix, Suffix = quiz.Suffix,
                    Explanation = sentence + "\n" + explanation, SourceKind = "grammar", SourceId = point.Id,
                });
            }
            else if (quiz.IsOrdering)
            {
                questions.Add(new ExamQuestion
                {
                    Section = ExamSection.Grammar, Kind = QuestionKind.GrammarOrder, Parts = quiz.Parts, Prefix = quiz.Prefix, Suffix = quiz.Suffix,
                    Explanation = explanation, SourceKind = "grammar", SourceId = point.Id,
                });
            }
            else
            {
                questions.Add(new ExamQuestion
                {
                    Section = ExamSection.Grammar, Kind = QuestionKind.GrammarCloze, Prompt = quiz.Sentence ?? "",
                    Choices = quiz.Choices, Answer = quiz.Answer, Explanation = explanation,
                    SourceKind = "grammar", SourceId = point.Id, Reasons = quiz.Reasons,
                });
            }
        }
        questions.AddRange(textQuestions);
        return questions;
    }

    // ---- Reading

    /// <summary>[count] passages with all their questions; the part ends with one notice to search, as every level's real paper does.</summary>
    private static List<ExamQuestion> Reading(List<ExamFilePassage> passages, int count)
    {
        var shuffled = Shuffled(passages);
        var notice = shuffled.FirstOrDefault(p => p.Kind == "notice");
        var texts = shuffled.Where(p => p.Kind != "notice").ToList();
        var ordered = texts.Take(count - (notice != null ? 1 : 0)).ToList();
        if (notice != null) ordered.Add(notice);
        var questions = new List<ExamQuestion>();
        foreach (var passage in ordered)
        {
            var shown = passage.ToPassage();
            foreach (var q in passage.Questions)
                questions.Add(new ExamQuestion
                {
                    Section = ExamSection.Reading, Kind = QuestionKind.ReadingQuestion, Prompt = q.Question, Choices = q.Choices, Answer = q.Answer,
                    Passage = shown, Explanation = q.Explanation, Reasons = q.Reasons,
                });
        }
        return questions;
    }

    // ---- Listening

    private sealed record ListenType(string Key, QuestionKind Kind, bool ChoicesHeard);

    private static readonly ListenType Task = new("task", QuestionKind.ListenTask, false);
    private static readonly ListenType Point = new("point", QuestionKind.ListenPoint, false);
    private static readonly ListenType Gist = new("gist", QuestionKind.ListenGist, true);
    private static readonly ListenType Utterance = new("utterance", QuestionKind.ListenUtterance, true);
    private static readonly ListenType Reply = new("reply", QuestionKind.ListenReply, true);
    private static readonly ListenType Integrated = new("integrated", QuestionKind.ListenIntegrated, true);
    private static readonly ListenType[] ListenTypes = [Task, Point, Gist, Utterance, Reply, Integrated];

    /// <summary>How many of each type a mock exam asks, by level: the real paper's proportions at about a third of its length.</summary>
    private static (ListenType Type, int Count)[] MockListening(int level) => level switch
    {
        5 or 4 => [(Task, 3), (Point, 2), (Utterance, 2), (Reply, 3)],
        3 => [(Task, 2), (Point, 2), (Gist, 1), (Utterance, 2), (Reply, 2)],
        _ => [(Task, 2), (Point, 2), (Gist, 2), (Reply, 4), (Integrated, 1)],
    };

    /// <summary>
    /// The Listening part, made of the level's JLPT-style items in the real paper's order. The first item written for
    /// each type is kept back as that type's worked example; items with pictures are left out, as the PC draws none.
    /// </summary>
    private List<ExamQuestion> Listening(int level)
    {
        var items = Read<ExamListenFile>($"course/listening_n{level}.json")?.Items ?? [];
        var examples = items.GroupBy(i => i.Type).Select(g => g.First().Id).ToHashSet();
        var askable = items.Where(i => !examples.Contains(i.Id) && !i.HasPictures).ToList();
        var byType = askable.GroupBy(i => i.Type).ToDictionary(g => g.Key, g => g.ToList());
        var questions = new List<ExamQuestion>();
        foreach (var (type, count) in MockListening(level))
            foreach (var item in Shuffled(byType.GetValueOrDefault(type.Key) ?? []).Take(count))
                questions.AddRange(ToQuestions(item));
        return questions;
    }

    private static string Narrator => "N";
    private static readonly string[] ChoiceNumbers = ["いち", "に", "さん", "よん"];

    private static string SpeakerLabel(string voice) => voice switch { "M" => "男：", "F" => "女：", "M2" => "男2：", "F2" => "女2：", _ => "" };

    private static string SpeakerLabelEn(string voice) => voice switch { "M" => "Man: ", "F" => "Woman: ", "M2" => "Man 2: ", "F2" => "Woman 2: ", _ => "" };

    /// <summary>Kana for the voice: a line break inside a line would be taken for the next speaker.</summary>
    private static string Said(string markup) => Speech.OfMarkup(markup).Kana.Replace('\n', ' ');

    /// <summary>
    /// An item as questions to ask. Everything heard in the test is in the recording, in the test's order: the situation,
    /// the conversation, the question, and the choices where they are spoken. An item with two questions gives two
    /// questions on one recording.
    /// </summary>
    private static List<ExamQuestion> ToQuestions(ExamListenItem item)
    {
        var type = ListenTypes.FirstOrDefault(t => t.Key == item.Type);
        if (type == null || (item.Lines.Count == 0 && type != Utterance) || item.Asks.Count == 0) return [];

        var spoken = new List<(string Voice, string Japanese, string English)>();
        if (!string.IsNullOrWhiteSpace(item.Situation)) spoken.Add((Narrator, item.Situation, item.SituationEn));
        foreach (var line in item.Lines) spoken.Add((line.Speaker, line.Text, line.En));
        // Said after the talk: again for a task or a key point, for the first time for a gist.
        foreach (var ask in item.Asks)
            if (!string.IsNullOrWhiteSpace(ask.Question)) spoken.Add((Narrator, ask.Question, ask.En));

        var voices = spoken.Select(s => s.Voice).ToList();
        var kana = spoken.Select(s => Said(s.Japanese)).ToList();

        var heard = type.ChoicesHeard && item.Asks.Count == 1 && !item.Asks[0].Show;
        if (heard)
        {
            // A reply is given by the other person, an utterance by the person in the scene; other choices by the narrator.
            var voice = type == Utterance ? (string.IsNullOrWhiteSpace(item.Voice) ? "F" : item.Voice)
                : type != Reply ? Narrator
                : item.Lines[0].Speaker.StartsWith('M') ? "F" : "M";
            for (var index = 0; index < item.Asks[0].Choices.Count; index++)
            {
                voices.Add(voice);
                kana.Add($"{(index < ChoiceNumbers.Length ? ChoiceNumbers[index] : "")}。{Said(item.Asks[0].Choices[index])}");
            }
        }

        var audio = new ListeningAudio
        {
            Lines = kana,
            Script = string.Join("\n", spoken.Select(s => SpeakerLabel(s.Voice) + s.Japanese)),
            Translation = string.Join("\n", spoken.Select(s => SpeakerLabelEn(s.Voice) + s.English)),
            Voices = voices,
            Summary = !string.IsNullOrWhiteSpace(item.Situation) ? item.Situation : item.Lines.FirstOrDefault()?.Text ?? "",
        };

        return item.Asks.Select((ask, index) => new ExamQuestion
        {
            Section = ExamSection.Listening,
            Kind = type.Kind,
            // Two questions on one recording say which one this is; otherwise nothing is shown.
            Prompt = item.Asks.Count > 1 ? $"質問[しつもん]{index + 1}" : "",
            Choices = ask.Choices,
            Answer = ask.Answer,
            Audio = audio,
            ChoicesSpoken = heard,
            ChoicesEn = ask.ChoicesEn,
            Reasons = ask.Why.Select(w => w.En).ToList(),
            Skill = item.Skill,
            ItemId = item.Id,
        }).ToList();
    }
}

/// <summary>
/// What a wrong choice really is, for the reasons under each choice: the word a reading belongs to, the word a
/// meaning is, or the kanji a look-alike spelling swaps in (体む has 体 'body' where 休む has 休 'rest').
/// </summary>
internal sealed class ExamChoiceFacts
{
    private readonly Study _study;
    private readonly Dictionary<string, WordBrief> _byKana;
    private readonly Dictionary<string, WordBrief> _byWriting;
    private readonly Dictionary<string, WordBrief> _byMeaning;
    private readonly Dictionary<string, string?> _kanjiMeanings = [];

    public ExamChoiceFacts(Study study, List<WordBrief> words)
    {
        _study = study;
        _byKana = words.GroupBy(w => w.Kana).ToDictionary(g => g.Key, g => g.First());
        _byWriting = words.Where(w => w.Kanji != null).GroupBy(w => w.Kanji!).ToDictionary(g => g.Key, g => g.First());
        _byMeaning = words.Select(w => (Key: ExamBuilder.ShortMeaning(w.Meaning), Word: w)).Where(x => x.Key != null)
            .GroupBy(x => x.Key!).ToDictionary(g => g.Key, g => g.First().Word);
    }

    /// <summary>傘（かさ）, or the kana alone for a word without kanji.</summary>
    public string Name(WordBrief word) => word.Kanji is { } k ? $"{k}（{word.Kana}）" : word.Kana;

    /// <summary>" 'umbrella'" to follow a word, or nothing.</summary>
    public string MeaningOf(WordBrief word) => ExamBuilder.ShortMeaning(word.Meaning) is { } m ? $" '{m}'" : "";

    public string? Reading(string kana) => _byKana.TryGetValue(kana, out var w) ? $"{kana} is the reading of {Name(w)}{MeaningOf(w)}." : null;

    public string? Spelling(string written, string right) =>
        _byWriting.TryGetValue(written, out var w) ? $"{written} is {Name(w)}{MeaningOf(w)}." : Swapped(written, right);

    public string? Meaning(string meaning) => _byMeaning.TryGetValue(meaning, out var w) ? $"'{meaning}' is {Name(w)}." : null;

    private string KanjiMeaning(string character)
    {
        if (!_kanjiMeanings.TryGetValue(character, out var meaning))
            _kanjiMeanings[character] = meaning = ExamBuilder.ShortMeaning(_study.Dictionary.Kanji(character)?.Meanings.FirstOrDefault());
        return meaning == null ? "" : $" '{meaning}'";
    }

    /// <summary>A spelling one kanji away from the right one: which kanji was swapped for which.</summary>
    private string? Swapped(string written, string right)
    {
        if (written.Length != right.Length) return null;
        var differs = Enumerable.Range(0, written.Length).Where(i => written[i] != right[i]).ToList();
        if (differs.Count != 1) return null;
        var wrong = written[differs[0]].ToString();
        var correct = right[differs[0]].ToString();
        var wrongMeaning = KanjiMeaning(wrong);
        return $"{wrong}{(wrongMeaning.Length > 0 ? " means" + wrongMeaning : "")}; this word is written with {correct}{KanjiMeaning(correct)}.";
    }
}

/// <summary>Kanji that look alike, for the wrong spellings of a 表記 question (休む, 体む).</summary>
internal static class ExamLookalikes
{
    private static readonly Lazy<Dictionary<char, string>> Map = new(() =>
        ExamLookalikeData.Entries.SelectMany(e => e.Split(' ')).Where(e => e.Length >= 2)
            .GroupBy(e => e[0]).ToDictionary(g => g.Key, g => g.First()[1..]));

    private static string Of(char kanji) => Map.Value.GetValueOrDefault(kanji, "");

    /// <summary>
    /// The word with one kanji swapped for a look-alike: 時間 gives 時問, 待間, 時聞... Turns go round the kanji of the
    /// word, closest look-alike first, so the first few don't all change the same one.
    /// </summary>
    public static List<string> Misspellings(string word)
    {
        var positions = Enumerable.Range(0, word.Length).Where(i => Of(word[i]).Length > 0).OrderBy(_ => Random.Shared.Next()).ToList();
        if (positions.Count == 0) return [];
        var longest = positions.Max(i => Of(word[i]).Length);
        var result = new List<string>();
        for (var rank = 0; rank < longest; rank++)
            foreach (var position in positions)
            {
                var alike = Of(word[position]);
                if (rank >= alike.Length) continue;
                result.Add(word[..position] + alike[rank] + word[(position + 1)..]);
            }
        return result.Distinct().Where(r => r != word).ToList();
    }
}
