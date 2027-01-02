using System.Globalization;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.Json.Serialization;

namespace Nihonjo.Core;

// The mock exam of the phone app (core/exam/ExamData.kt): its parts, questions, scoring, pass marks and
// what is kept of a finished test. The finished tests go in the "exam_history" setting in the phone's own
// shape, so they sync; the test in progress stays on this PC.

/// <summary>The parts of a test, named and ordered like the JLPT.</summary>
public enum ExamSection { Vocabulary, Grammar, Reading, Listening }

public static class ExamSections
{
    /// <summary>The parts that are read. Listening needs a voice.</summary>
    public static readonly ExamSection[] Written = [ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading];

    public static readonly ExamSection[] All = [ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading, ExamSection.Listening];

    public static string Label(this ExamSection section) => section.ToString();

    public static string Japanese(this ExamSection section) => section switch
    {
        ExamSection.Vocabulary => "文字・語彙",
        ExamSection.Grammar => "文法",
        ExamSection.Reading => "読解",
        _ => "聴解",
    };

    /// <summary>One kanji for the part.</summary>
    public static string Glyph(this ExamSection section) => section switch
    {
        ExamSection.Vocabulary => "語",
        ExamSection.Grammar => "文",
        ExamSection.Reading => "読",
        _ => "聴",
    };

    /// <summary>The colour of a part: vocabulary red, grammar amber, reading green, listening violet.</summary>
    public static Ui.Tint Tint(this ExamSection section) => section switch
    {
        ExamSection.Vocabulary => Ui.Tint.Kanji,
        ExamSection.Grammar => Ui.Tint.Grammar,
        ExamSection.Reading => Ui.Tint.Sentences,
        _ => Ui.Tint.Dialogue,
    };
}

/// <summary>What a question tests, for its instruction line and the review.</summary>
public enum QuestionKind
{
    WordReading, WordWriting, WordMeaning, MeaningToWord, WordContext, Paraphrase, WordUsage, KanjiReading, KanjiMeaning,
    GrammarCloze, GrammarOrder, GrammarStar, TextGrammar, ReadingQuestion,
    ListenWord, ListenMeaning, ListenSentence, ListenDictation, ListenPassage, ListenNumber, ListenLongShort, ListenCasual,
    ListenTask, ListenPoint, ListenGist, ListenUtterance, ListenReply, ListenIntegrated,
}

public static class QuestionKinds
{
    public static string Instruction(this QuestionKind kind) => kind switch
    {
        QuestionKind.WordReading => "How is the word read?",
        QuestionKind.WordWriting => "Which kanji is used for this word?",
        QuestionKind.WordMeaning => "What does the word mean?",
        QuestionKind.MeaningToWord => "Which word has this meaning?",
        QuestionKind.WordContext => "Which word fits the blank?",
        QuestionKind.Paraphrase => "Which is closest in meaning to the 【marked】 part?",
        QuestionKind.WordUsage => "Which sentence uses the word correctly?",
        QuestionKind.KanjiReading => "Which is a reading of this kanji?",
        QuestionKind.KanjiMeaning => "What does this kanji mean?",
        QuestionKind.GrammarCloze => "Choose what fits the blank",
        QuestionKind.GrammarOrder => "Put the parts in order",
        QuestionKind.GrammarStar => "Which part goes in the ★ place?",
        QuestionKind.TextGrammar => "Which fits the numbered blank in the text?",
        QuestionKind.ReadingQuestion => "Answer from the passage",
        QuestionKind.ListenWord => "Which word did you hear?",
        QuestionKind.ListenMeaning => "What does the word you heard mean?",
        QuestionKind.ListenSentence => "What does the sentence you heard mean?",
        QuestionKind.ListenDictation => "Type the word you heard, in kana",
        QuestionKind.ListenPassage => "Answer from what you heard",
        QuestionKind.ListenNumber => "What did you hear?",
        QuestionKind.ListenLongShort => "Which word did you hear in the sentence?",
        QuestionKind.ListenCasual => "What is the full form of what you heard?",
        QuestionKind.ListenTask => "Listen for what the person will do",
        QuestionKind.ListenPoint => "Listen for the answer to the question you hear",
        QuestionKind.ListenGist => "Listen to the talk, then to the question and the choices",
        QuestionKind.ListenUtterance => "Hear the scene, then pick what the person says",
        QuestionKind.ListenReply => "Listen to the line, then pick the right reply",
        _ => "Listen to everyone, then pick what fits",
    };

    /// <summary>The question type as the results page names it, with the real paper's name where it has one.</summary>
    public static string PaperName(this QuestionKind kind) => kind switch
    {
        QuestionKind.WordReading => "Kanji reading  漢字読み",
        QuestionKind.WordWriting => "Writing in kanji  表記",
        QuestionKind.WordMeaning => "Word meaning",
        QuestionKind.MeaningToWord => "Meaning to word",
        QuestionKind.WordContext => "Words in context  文脈規定",
        QuestionKind.Paraphrase => "Paraphrase  言い換え類義",
        QuestionKind.WordUsage => "Usage  用法",
        QuestionKind.KanjiReading => "Single kanji: reading",
        QuestionKind.KanjiMeaning => "Single kanji: meaning",
        QuestionKind.GrammarCloze => "Grammar form  文法形式の判断",
        QuestionKind.GrammarOrder or QuestionKind.GrammarStar => "Sentence building  文の組み立て",
        QuestionKind.TextGrammar => "Text grammar  文章の文法",
        QuestionKind.ReadingQuestion => "Reading  読解",
        QuestionKind.ListenWord => "Hearing a word",
        QuestionKind.ListenMeaning => "Hearing a word's meaning",
        QuestionKind.ListenSentence => "Hearing a sentence",
        QuestionKind.ListenDictation => "Dictation",
        QuestionKind.ListenPassage => "Hearing a passage",
        QuestionKind.ListenNumber => "Numbers and times",
        QuestionKind.ListenLongShort => "Long and short sounds",
        QuestionKind.ListenCasual => "Casual speech",
        QuestionKind.ListenTask => "Task  課題理解",
        QuestionKind.ListenPoint => "Key point  ポイント理解",
        QuestionKind.ListenGist => "Gist  概要理解",
        QuestionKind.ListenUtterance => "Utterance  発話表現",
        QuestionKind.ListenReply => "Quick reply  即時応答",
        _ => "Integrated  統合理解",
    };

    /// <summary>The real score report's grade for a question type: A for 67% or more right, C for under 34%.</summary>
    public static string Grade(int correct, int total)
    {
        var percent = total == 0 ? 0 : correct * 100 / total;
        return percent >= 67 ? "A" : percent >= 34 ? "B" : "C";
    }
}

/// <summary>
/// What a listening question plays instead of showing. [Lines] are said one after another (one line each, a
/// conversation names the speaker of each in [Voices]); [Script] is the same as written (furigana markup),
/// shown only after the answer, with its [Translation].
/// </summary>
public sealed class ListeningAudio
{
    public List<string> Lines { get; set; } = [];
    public string Script { get; set; } = "";
    public string? Translation { get; set; }
    public List<string> Voices { get; set; } = [];
    public string? Summary { get; set; }

    /// <summary>What the voice is given, at a level's test speed.</summary>
    public SpeakText ToSpeak(int level) =>
        new(string.Join("\n", Lines), Script, Voices.Count > 0 ? Voices : null, Speech.ListeningRate(level));
}

/// <summary>A passage or a text with blanks, with the questions asked about it.</summary>
public sealed class ExamPassage
{
    public string Id { get; set; } = "";
    public string Title { get; set; } = "";
    public string Kind { get; set; } = "short";
    public string Text { get; set; } = "";
    public string Translation { get; set; } = "";
}

/// <summary>
/// One question. Choice questions have [Choices] and [Answer]; an ordering question has [Parts] (in the right
/// order) with an optional [Prefix] and [Suffix]. Japanese text may hold furigana markup.
/// </summary>
public sealed class ExamQuestion
{
    public string Id { get; set; } = "";
    public ExamSection Section { get; set; }
    public QuestionKind Kind { get; set; }
    public string Prompt { get; set; } = "";
    public bool PromptIsJapanese { get; set; } = true;
    public List<string> Choices { get; set; } = [];
    public bool ChoicesAreJapanese { get; set; } = true;
    public int Answer { get; set; }
    public List<string> Parts { get; set; } = [];
    public string? Prefix { get; set; }
    public string? Suffix { get; set; }
    public ExamPassage? Passage { get; set; }
    public string? Explanation { get; set; }

    /// <summary>The item the question is about: "word" (id), "kanji" (character), "grammar" (point id) or empty.</summary>
    public string SourceKind { get; set; } = "";
    public string SourceId { get; set; } = "";
    public ListeningAudio? Audio { get; set; }
    public string? Reading { get; set; }

    /// <summary>The choices are heard and not shown, as in the real test.</summary>
    public bool ChoicesSpoken { get; set; }
    public List<string> ChoicesEn { get; set; } = [];
    public List<string> Reasons { get; set; } = [];
    public string? Skill { get; set; }
    public string? ItemId { get; set; }

    [JsonIgnore]
    public bool IsOrdering => Kind == QuestionKind.GrammarOrder;

    /// <summary>A choice is stored as a one-item list, an ordering as the part indices in the order picked.</summary>
    public bool IsCorrect(IReadOnlyList<int>? response)
    {
        if (response == null) return false;
        if (IsOrdering) return response.SequenceEqual(Enumerable.Range(0, Parts.Count));
        return response.Count == 1 && response[0] == Answer;
    }

    public string? Reason(int choice) =>
        choice >= 0 && choice < Reasons.Count && !string.IsNullOrWhiteSpace(Reasons[choice]) ? Reasons[choice] : null;
}

/// <summary>How a mock exam is put together: a shorter version of the real test's proportions.</summary>
public static class MockShape
{
    public const int Vocabulary = 18;
    public const int Grammar = 12;
    public const int ReadingPassages = 3;
    public const int Total = Vocabulary + Grammar + 6;

    /// <summary>Listening questions, where the PC can speak: at about a third of the real paper's length.</summary>
    public static int Listening(int level) => level switch { 5 or 4 => 10, 3 => 9, _ => 11 };

    /// <summary>The time the Listening part adds: its recordings, played once, and a moment to answer each.</summary>
    public static int ListeningMinutes(int level) => level switch { 5 => 8, 4 => 9, 3 => 11, _ => 14 };

    public static int Minutes(int level) => level switch { 5 => 25, 4 => 30, 3 => 35, 2 => 40, _ => 45 };
}

/// <summary>What to build a test from: a mock exam at a level, with Listening where the PC has a voice.</summary>
public sealed class ExamConfig
{
    public bool Mock { get; set; } = true;
    public int LevelNumber { get; set; }
    public List<ExamSection> Sections { get; set; } = [];
    public int QuestionCount { get; set; }
    public int? Minutes { get; set; }

    [JsonIgnore]
    public string Title => $"N{LevelNumber} mock exam";

    /// <summary>A recording plays once in a mock exam, as in the JLPT.</summary>
    [JsonIgnore]
    public int MaxPlays => 1;

    /// <summary>[listening] adds the Listening part, which only a PC with a Japanese voice can play.</summary>
    public static ExamConfig ForMock(int level, bool listening) => new()
    {
        Mock = true,
        LevelNumber = level,
        Sections = [.. (listening ? ExamSections.All : ExamSections.Written)],
        QuestionCount = MockShape.Total + (listening ? MockShape.Listening(level) : 0),
        Minutes = MockShape.Minutes(level) + (listening ? MockShape.ListeningMinutes(level) : 0),
    };

    public bool Same(ExamConfig other) =>
        other.LevelNumber == LevelNumber && other.Mock == Mock && other.Sections.SequenceEqual(Sections);
}

/// <summary>A built test, ready to take.</summary>
public sealed class Exam
{
    public ExamConfig Config { get; set; } = new();
    public List<ExamQuestion> Questions { get; set; } = [];

    /// <summary>What the plays of a question's recording are counted under: questions on one recording share them.</summary>
    public string? AudioKey(ExamQuestion question)
    {
        if (question.Audio is not { } audio) return null;
        var lines = string.Join("\n", audio.Lines);
        return Questions.FirstOrDefault(q => q.Audio is { } a && a.Script == audio.Script && string.Join("\n", a.Lines) == lines)?.Id;
    }
}

/// <summary>The questions of a test in progress, written once when it starts.</summary>
public sealed class SavedExam
{
    public Exam Exam { get; set; } = new();
    public long StartedAt { get; set; }
}

/// <summary>
/// The answers, flags and position of a test in progress; [StartedAt] ties them to their [SavedExam].
/// [Played] counts how often each recording was played, so leaving and coming back can't give a fresh play.
/// </summary>
public sealed class SavedAnswers
{
    public long StartedAt { get; set; }
    public Dictionary<string, List<int>> Answers { get; set; } = [];
    public List<string> Flagged { get; set; } = [];
    public int Current { get; set; }
    public Dictionary<string, int> Played { get; set; } = [];

    /// <summary>Milliseconds spent on each question, by question id.</summary>
    public Dictionary<string, long> Spent { get; set; } = [];
}

/// <summary>One part's score. The JSON key stays "section", the part's name, as on the phone.</summary>
public sealed class SectionScore
{
    [JsonPropertyName("section")]
    public string Section { get; set; } = "";
    public int Correct { get; set; }
    public int Total { get; set; }

    [JsonIgnore]
    public ExamSection? Part => Enum.TryParse<ExamSection>(Section, out var part) ? part : null;

    [JsonIgnore]
    public int Percent => Total == 0 ? 0 : Correct * 100 / Total;
}

/// <summary>One finished test, kept on the Exam page and in backups.</summary>
public sealed class ExamAttempt
{
    public long FinishedAt { get; set; }
    public string Title { get; set; } = "";
    public int LevelNumber { get; set; }
    public bool Mock { get; set; }
    public int Correct { get; set; }
    public int Total { get; set; }
    public bool Passed { get; set; }
    public List<SectionScore> Sections { get; set; } = [];
    public long Seconds { get; set; }

    [JsonIgnore]
    public int Percent => Total == 0 ? 0 : Correct * 100 / Total;

    [JsonIgnore]
    public DateTimeOffset At => DateTimeOffset.FromUnixTimeMilliseconds(FinishedAt).ToLocalTime();
}

/// <summary>
/// Estimated pass marks. The JLPT needs a total score per level and at least 19 of 60 (about a third) in
/// every scored part; this uses the same idea on percentages. An estimate from a shorter test, not the real scale.
/// </summary>
public static class PassMark
{
    public const int SectionMinimum = 32;

    public static int Total(int level, bool mock) => !mock ? 60 : level switch { 5 => 45, 4 => 50, 3 => 53, 2 => 50, _ => 56 };

    /// <summary>
    /// The parts the real test scores, each needing the minimum: N5 and N4 score vocabulary, grammar and reading as
    /// one part; N3 to N1 score vocabulary and grammar as one, and reading by itself. Listening is its own part.
    /// </summary>
    public static List<ExamSection[]> ScoredParts(int level) => level >= 4
        ? [[ExamSection.Vocabulary, ExamSection.Grammar, ExamSection.Reading], [ExamSection.Listening]]
        : [[ExamSection.Vocabulary, ExamSection.Grammar], [ExamSection.Reading], [ExamSection.Listening]];

    /// <summary>The sections of every scored part that came out under the minimum.</summary>
    public static HashSet<ExamSection> UnderMinimum(int level, IReadOnlyList<SectionScore> sections)
    {
        var under = new HashSet<ExamSection>();
        foreach (var part in ScoredParts(level))
        {
            var scores = sections.Where(s => s.Part is { } p && part.Contains(p)).ToList();
            var total = scores.Sum(s => s.Total);
            if (total > 0 && scores.Sum(s => s.Correct) * 100 / total < SectionMinimum) under.UnionWith(part);
        }
        return under;
    }

    public static bool Passed(int level, bool mock, IReadOnlyList<SectionScore> sections)
    {
        var correct = sections.Sum(s => s.Correct);
        var total = sections.Sum(s => s.Total);
        if (total == 0) return false;
        return correct * 100 / total >= Total(level, mock) && UnderMinimum(level, sections).Count == 0;
    }
}

/// <summary>
/// The real JLPT's scale: every scored part is out of 60, except that N5 and N4 score vocabulary, grammar and
/// reading together out of 120. A level is passed with its total out of 180 and at least 19 in each part
/// (38 in the joined part of N5 and N4).
/// </summary>
public static class JlptScale
{
    public const int Max = 180;
    public const int PartMinimumOf60 = 19;

    public static int PassTotal(int level) => level switch { 5 => 80, 4 => 90, 3 => 95, 2 => 90, _ => 100 };
    public static int PartMax(ExamSection[] part) => 60 * (part.Length == 3 ? 2 : 1);
    public static int PartMinimum(ExamSection[] part) => PartMinimumOf60 * (part.Length == 3 ? 2 : 1);
}

/// <summary>One scored part of the prediction; [Points] is null when no mock exam had it (Listening without a voice).</summary>
public sealed record PredictedPart(ExamSection[] Sections, int? Points, int Max, int Minimum)
{
    public string Label => Sections.Length == 3 ? "Vocabulary, grammar and reading"
        : Sections.Length == 2 ? "Vocabulary and grammar"
        : Sections[0].Label();

    public bool UnderMinimum => Points is { } p && p < Minimum;
}

public enum PassChance { Likely, Borderline, NotYet }

/// <summary>
/// Where the learner stands for one level, from its last few mock exams on the JLPT's own scale. A part no mock had
/// (Listening) is left out of [Total]; [Needed] is then the pass total less what that part could add at most.
/// </summary>
public sealed record PassPrediction(int Level, List<PredictedPart> Parts, int Mocks)
{
    private const int Margin = 15;
    private const int PartMargin = 6;

    public int Total => Parts.Sum(p => p.Points ?? 0);
    public List<PredictedPart> Untested => Parts.Where(p => p.Points == null).ToList();
    public int PassTotal => JlptScale.PassTotal(Level);
    public int Needed => Math.Max(0, PassTotal - Untested.Sum(p => p.Max) * PassTotal / JlptScale.Max);
    public int TestedMax => Parts.Where(p => p.Points != null).Sum(p => p.Max);

    public PassChance Chance =>
        Parts.Any(p => p.UnderMinimum) || Total < Needed ? PassChance.NotYet
        : Total >= Needed + Margin * TestedMax / JlptScale.Max && !Parts.Any(p => p.Points is { } points && points < p.Minimum + PartMargin) ? PassChance.Likely
        : PassChance.Borderline;

    public string ChanceLabel => Chance switch { PassChance.Likely => "Likely to pass", PassChance.Borderline => "Borderline", _ => "Not yet" };
}

public static class PassPredictor
{
    /// <summary>How many of the latest mock exams of a level count, the newest weighing most.</summary>
    public const int Window = 3;

    /// <summary>Predictions for each level with at least one finished mock exam, lowest level first (N5 to N1).</summary>
    public static List<PassPrediction> Predict(IReadOnlyList<ExamAttempt> attempts) =>
        [.. new[] { 5, 4, 3, 2, 1 }.Select(level => Predict(level, attempts)).OfType<PassPrediction>()];

    /// <summary>[attempts] are newest first, as the history keeps them.</summary>
    public static PassPrediction? Predict(int level, IReadOnlyList<ExamAttempt> attempts)
    {
        var mocks = attempts.Where(a => a.Mock && a.LevelNumber == level).Take(Window).ToList();
        if (mocks.Count == 0) return null;
        var parts = new List<PredictedPart>();
        foreach (var part in PassMark.ScoredParts(level))
        {
            double correct = 0, total = 0;
            for (var index = 0; index < mocks.Count; index++)
            {
                var weight = Window - index;
                foreach (var score in mocks[index].Sections.Where(s => s.Part is { } p && part.Contains(p)))
                {
                    correct += score.Correct * weight;
                    total += score.Total * weight;
                }
            }
            var max = JlptScale.PartMax(part);
            parts.Add(new PredictedPart(part, total == 0 ? null : (int)Math.Round(correct / total * max, MidpointRounding.AwayFromZero), max, JlptScale.PartMinimum(part)));
        }
        return new PassPrediction(level, parts, mocks.Count);
    }
}

/// <summary>A test being taken: its questions and what the learner has answered so far.</summary>
public sealed class InProgressExam
{
    public Exam Exam { get; init; } = new();
    public Dictionary<string, List<int>> Answers { get; init; } = [];
    public HashSet<string> Flagged { get; init; } = [];
    public int Current { get; init; }
    public long StartedAt { get; init; }
    public Dictionary<string, int> Played { get; init; } = [];
    public Dictionary<string, long> Spent { get; init; } = [];

    public int Answered => Exam.Questions.Count(q => Answers.TryGetValue(q.Id, out var a) && a.Count > 0);

    /// <summary>Seconds left on the clock, counted from when the test started (it runs while the page is closed).</summary>
    public int SecondsLeft(long now) =>
        Exam.Config.Minutes is { } minutes ? Math.Max(0, minutes * 60 - (int)((now - StartedAt) / 1000)) : int.MaxValue;
}

/// <summary>
/// What is kept of tests. Finished ones are in the phone's "exam_history" (its JSON, newest first, at most 50) and
/// sync. The test in progress is this PC's own, so it can be resumed after the app was closed.
/// </summary>
public static class ExamRecords
{
    public const int MaxAttempts = 50;
    private const string HistoryKey = "exam_history";
    private const string InProgressKey = "exam_in_progress";
    private const string AnswersKey = "exam_in_progress_answers";

    private static readonly JsonSerializerOptions Json = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        PropertyNameCaseInsensitive = true,
        Converters = { new JsonStringEnumConverter() },
    };

    public static long Now() => DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();

    // ---- History

    /// <summary>The finished tests, newest first.</summary>
    public static List<ExamAttempt> History(UserStore store)
    {
        var list = new List<ExamAttempt>();
        try
        {
            if (store.Phone.Object(HistoryKey)?["attempts"] is not JsonArray attempts) return list;
            foreach (var node in attempts)
            {
                if (node == null) continue;
                try
                {
                    if (node.Deserialize<ExamAttempt>(Json) is { } attempt) list.Add(attempt);
                }
                catch (JsonException e)
                {
                    Log.Write("exam history: " + e.Message);
                }
            }
        }
        catch (Exception e)
        {
            Log.Write("exam history: " + e.Message);
        }
        return list;
    }

    /// <summary>A finished test goes first; the history keeps 50. The day counts as a study day, as on the phone.</summary>
    public static void Save(UserStore store, ExamAttempt attempt)
    {
        var obj = store.Phone.Object(HistoryKey) ?? new JsonObject();
        var kept = new List<JsonNode?> { JsonSerializer.SerializeToNode(attempt, Json) };
        if (obj["attempts"] is JsonArray old) kept.AddRange(old.Select(n => n?.DeepClone()));
        obj["attempts"] = new JsonArray([.. kept.Where(n => n != null).Take(MaxAttempts)]);
        store.Phone.SetObject(HistoryKey, obj, syncs: true);
        MarkStudiedToday(store);
    }

    private static void MarkStudiedToday(UserStore store)
    {
        var today = store.Today.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);
        var days = (store.Phone.Array("other_study_days") ?? []).Select(n => n?.GetValue<string>()).OfType<string>().ToList();
        if (days.Contains(today)) return;
        days.Add(today);
        store.Phone.SetObject("other_study_days", new JsonArray([.. days.TakeLast(800).Select(d => (JsonNode)JsonValue.Create(d)!)]), syncs: true);
    }

    // ---- The test in progress

    public static InProgressExam? InProgress(UserStore store)
    {
        try
        {
            var text = store.Get(InProgressKey, "");
            if (text.Length == 0) return null;
            var saved = JsonSerializer.Deserialize<SavedExam>(text, Json);
            if (saved == null || saved.Exam.Questions.Count == 0) return null;
            SavedAnswers? answers = null;
            var answerText = store.Get(AnswersKey, "");
            if (answerText.Length > 0) answers = JsonSerializer.Deserialize<SavedAnswers>(answerText, Json);
            if (answers != null && answers.StartedAt != saved.StartedAt) answers = null;
            return new InProgressExam
            {
                Exam = saved.Exam,
                StartedAt = saved.StartedAt,
                Answers = answers?.Answers ?? [],
                Flagged = [.. answers?.Flagged ?? []],
                Current = Math.Clamp(answers?.Current ?? 0, 0, saved.Exam.Questions.Count - 1),
                Played = answers?.Played ?? [],
                Spent = answers?.Spent ?? [],
            };
        }
        catch (Exception e)
        {
            Log.Write("exam in progress: " + e.Message);
            return null;
        }
    }

    /// <summary>A new test: its questions are written once here.</summary>
    public static void Start(UserStore store, Exam exam, long startedAt)
    {
        store.Set(AnswersKey, "");
        store.Set(InProgressKey, JsonSerializer.Serialize(new SavedExam { Exam = exam, StartedAt = startedAt }, Json));
    }

    /// <summary>What each answer writes: only the answers, flags and position.</summary>
    public static void SaveAnswers(UserStore store, SavedAnswers answers) =>
        store.Set(AnswersKey, JsonSerializer.Serialize(answers, Json));

    public static void ClearInProgress(UserStore store)
    {
        store.Set(AnswersKey, "");
        store.Set(InProgressKey, "");
    }

    // ---- Pacing, for the lines of the result

    /// <summary>About how long each kind of question takes, relative to a vocabulary question.</summary>
    public static double Weight(ExamQuestion question) =>
        question.Section == ExamSection.Reading ? 4.5
        : question.Kind == QuestionKind.TextGrammar ? 1.6
        : question.Kind == QuestionKind.WordUsage ? 1.4
        : question.Section == ExamSection.Grammar ? 1.3
        : 1.0;

    /// <summary>
    /// Seconds each written section may take: the minutes divided by weight (a reading question takes longer than a
    /// word question). Listening gets no share: its recordings set the pace.
    /// </summary>
    public static Dictionary<ExamSection, long> Budget(Exam exam)
    {
        var shares = new Dictionary<ExamSection, double>();
        if (exam.Config.Minutes is not { } minutes) return [];
        var hasListening = exam.Questions.Any(q => q.Section == ExamSection.Listening);
        var listeningSeconds = hasListening ? MockShape.ListeningMinutes(exam.Config.LevelNumber) * 60.0 : 0;
        var written = exam.Questions.Where(q => q.Section != ExamSection.Listening).ToList();
        var total = written.Sum(Weight);
        var seconds = minutes * 60.0 - listeningSeconds;
        if (total <= 0 || seconds <= 0) return [];
        foreach (var question in written)
            shares[question.Section] = shares.GetValueOrDefault(question.Section) + seconds * Weight(question) / total;
        return shares.ToDictionary(s => s.Key, s => (long)s.Value);
    }

    /// <summary>Seconds spent per section, from milliseconds per question id.</summary>
    public static Dictionary<ExamSection, long> Spent(Exam exam, IReadOnlyDictionary<string, long> spent) =>
        exam.Questions.GroupBy(q => q.Section).ToDictionary(g => g.Key, g => g.Sum(q => spent.GetValueOrDefault(q.Id)) / 1000);

    /// <summary>"2 min 5 s", "40 s".</summary>
    public static string Duration(long seconds) =>
        seconds < 60 ? $"{seconds} s" : seconds % 60 == 0 ? $"{seconds / 60} min" : $"{seconds / 60} min {seconds % 60} s";

    /// <summary>"3 min over", "1 min under", or "on time" within half a minute.</summary>
    public static string Against(long spent, long budget)
    {
        var difference = spent - budget;
        static long Round(long s) => s < 60 ? s : (s + 15) / 30 * 30;
        return Math.Abs(difference) < 30 ? "on time"
            : difference > 0 ? $"{Duration(Round(difference))} over"
            : $"{Duration(Round(-difference))} under";
    }
}
