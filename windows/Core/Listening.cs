using System.Globalization;
using System.Runtime.CompilerServices;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;

namespace Nihonjo.Core;

// Listening practice, as the phone app has it (core/listening): a recording is heard and never read, the
// answer is picked, and what was said shows only after it. The items are the course's JSON files
// (course/listening_n5.json ... n1, listening_guide.json, listening_sounds.json); the sound drills come
// from the bundled list and from a number reader. The day's dialogue is one of the level's items.

/// <summary>One line of a recording. Speaker is M, F, M2 or F2.</summary>
public sealed class ListeningLine
{
    public string Speaker { get; init; } = "";
    public string Text { get; init; } = "";
    public string En { get; init; } = "";
}

/// <summary>Why a choice is right, or the trap that makes a wrong one tempting.</summary>
public sealed class ListeningWhy
{
    public string? Trap { get; init; }
    public string En { get; init; } = "";
}

/// <summary>A question on a recording. Show marks choices that are printed even where the type's are heard.</summary>
public sealed class ListeningAsk
{
    public string Question { get; init; } = "";
    public string En { get; init; } = "";
    public List<string> Choices { get; init; } = [];
    public List<string> ChoicesEn { get; init; } = [];
    public int Answer { get; init; }
    public List<ListeningWhy> Why { get; init; } = [];
    public bool Show { get; init; }
}

/// <summary>
/// One recording: a situation read by the narrator (empty for a quick reply), the lines of its speakers,
/// and one question, or two for the talks that end the N2 and N1 papers.
/// </summary>
public sealed class ListeningItem
{
    public string Id { get; init; } = "";
    public string Type { get; init; } = "";
    public string Skill { get; init; } = "";
    public string Situation { get; init; } = "";
    public string SituationEn { get; init; } = "";
    public List<ListeningLine> Lines { get; init; } = [];
    public List<ListeningAsk> Asks { get; init; } = [];

    /// <summary>Who says the heard choices of an utterance item (M or F): the person the scene is about.</summary>
    public string Voice { get; init; } = "";
}

/// <summary>The question types of the 聴解 paper, in the paper's order.</summary>
public sealed class ListeningType
{
    public static readonly ListeningType Task = new("task", QKind.Task, false, "課");
    public static readonly ListeningType Point = new("point", QKind.Point, false, "要");
    public static readonly ListeningType Gist = new("gist", QKind.Gist, true, "概");
    public static readonly ListeningType Utterance = new("utterance", QKind.Utterance, true, "発");
    public static readonly ListeningType Reply = new("reply", QKind.Reply, true, "答");
    public static readonly ListeningType Integrated = new("integrated", QKind.Integrated, true, "総");

    public static readonly IReadOnlyList<ListeningType> All = [Task, Point, Gist, Utterance, Reply, Integrated];

    private ListeningType(string key, QKind kind, bool choicesHeard, string glyph)
    {
        Key = key;
        Kind = kind;
        ChoicesHeard = choicesHeard;
        Glyph = glyph;
    }

    public string Key { get; }
    public QKind Kind { get; }

    /// <summary>Whether the choices are heard and not printed, as in the real test.</summary>
    public bool ChoicesHeard { get; }

    public string Glyph { get; }
    public int Order => All.ToList().IndexOf(this);

    private ListeningGuideFile.TypeGuide? Guide => Listening.Guide.Types.FirstOrDefault(t => t.Key == Key);

    /// <summary>The type's name, in English and as the paper prints it.</summary>
    public string Title => Guide?.Title is { Length: > 0 } title ? title : Key;

    /// <summary>How one question of this type goes in the test, step by step.</summary>
    public List<string> Steps => Guide?.Steps ?? [];

    public string Tip => Guide?.Tip ?? "";

    public static ListeningType? Of(string key) => All.FirstOrDefault(t => t.Key == key);

    public static ListeningType? Of(QKind kind) => All.FirstOrDefault(t => t.Kind == kind);

    /// <summary>How many of each type a mock exam asks, by level: the real paper's proportions at about a third of its length.</summary>
    public static List<(ListeningType Type, int Count)> MockShape(int level) => level switch
    {
        5 or 4 => [(Task, 3), (Point, 2), (Utterance, 2), (Reply, 3)],
        3 => [(Task, 2), (Point, 2), (Gist, 1), (Utterance, 2), (Reply, 2)],
        _ => [(Task, 2), (Point, 2), (Gist, 2), (Reply, 4), (Integrated, 1)],
    };
}

/// <summary>What a question asks, for its instruction line.</summary>
public enum QKind { Task, Point, Gist, Utterance, Reply, Integrated, Number, LongShort, Casual, Sentence }

public static class QKindText
{
    public static string Instruction(this QKind kind) => kind switch
    {
        QKind.Task => "Listen for what the person will do",
        QKind.Point => "Listen for the answer to the question you hear",
        QKind.Gist => "Listen to the talk, then to the question and the choices",
        QKind.Utterance => "Hear the scene, then pick what the person says",
        QKind.Reply => "Listen to the line, then pick the right reply",
        QKind.Integrated => "Listen to everyone, then pick what fits",
        QKind.Number => "What did you hear?",
        QKind.LongShort => "Which word did you hear in the sentence?",
        QKind.Casual => "What is the full form of what you heard?",
        _ => "What does the sentence you heard mean?",
    };
}

/// <summary>What an item trains: the one thing its answer turns on.</summary>
public sealed record ListeningSkill(string Key)
{
    /// <summary>In the order of the phone's list.</summary>
    public static readonly string[] Keys =
    [
        "first-action", "conditions", "listen-to-end", "later-wins", "paraphrase", "one-of-many", "positive-negative",
        "topic", "intent", "structure", "who-acts", "happened-or-not", "keigo", "set-reply", "indirect", "intonation",
        "two-speakers", "two-talks", "numbers", "casual-speech", "long-short",
    ];

    private ListeningGuideFile.SkillGuide? Guide => Listening.Guide.Skills.FirstOrDefault(s => s.Key == Key);

    public string Glyph => Guide?.Glyph is { Length: > 0 } glyph ? glyph : "聞";
    public string Title => Guide?.Title is { Length: > 0 } title ? title : Key;
    public string Detail => Guide?.Detail ?? "";
    public int Order => Math.Max(0, Array.IndexOf(Keys, Key));

    public static ListeningSkill? Of(string? key) => key != null && Keys.Contains(key) ? new ListeningSkill(key) : null;
}

/// <summary>files/course/listening_guide.json: how each question type goes, and the listening skills.</summary>
public sealed class ListeningGuideFile
{
    public List<TypeGuide> Types { get; init; } = [];
    public List<SkillGuide> Skills { get; init; } = [];

    public sealed class TypeGuide
    {
        public string Key { get; init; } = "";
        public string Title { get; init; } = "";
        public List<string> Steps { get; init; } = [];
        public string Tip { get; init; } = "";
    }

    public sealed class SkillGuide
    {
        public string Key { get; init; } = "";
        public string Glyph { get; init; } = "";
        public string Title { get; init; } = "";
        public string Detail { get; init; } = "";
    }
}

/// <summary>Words that differ by a long vowel, a small っ or an ん, with a sentence either fits: the frame has ＿＿ where the word goes.</summary>
public sealed class SoundSet
{
    public string Id { get; init; } = "";
    public int Level { get; init; }
    public string Kind { get; init; } = "long";
    public string Frame { get; init; } = "";
    public string En { get; init; } = "";
    public List<SoundWord> Words { get; init; } = [];
}

public sealed class SoundWord
{
    public string Text { get; init; } = "";
    public string En { get; init; } = "";
}

/// <summary>A sentence with a spoken contraction, its full form, and three other forms it isn't.</summary>
public sealed class CasualItem
{
    public string Id { get; init; } = "";
    public int Level { get; init; }
    public string Rule { get; init; } = "";
    public string Sentence { get; init; } = "";
    public string En { get; init; } = "";
    public string Full { get; init; } = "";
    public List<string> Wrong { get; init; } = [];
}

public sealed class ListeningSounds
{
    public List<SoundSet> Pairs { get; init; } = [];
    public List<CasualItem> Casual { get; init; } = [];
}

/// <summary>What the voice is given for a question: its lines in order, one utterance each, and who says each.</summary>
public sealed record ListenAudio(List<string> Lines, string Script, string? Translation = null, List<string>? Voices = null, string? Summary = null)
{
    public List<string> VoiceList => Voices ?? [];

    /// <summary>The device's voice reads at the level's test speed.</summary>
    public SpeakText ToSpeak(int level) =>
        new(string.Join("\n", Lines), Script, Voices is { Count: > 0 } ? Voices : null, Speech.ListeningRate(level));

    /// <summary>The script as a conversation, or null when it isn't one (a sentence, a word).</summary>
    public List<ConversationLine>? Conversation()
    {
        if (VoiceList.Count == 0) return null;
        var japanese = Script.Split('\n');
        if (japanese.Length > VoiceList.Count) return null;
        var english = (Translation ?? "").Split('\n');
        if (english.Length != japanese.Length) english = [];
        var lines = new List<ConversationLine>();
        for (var index = 0; index < japanese.Length; index++)
        {
            if (string.IsNullOrWhiteSpace(japanese[index])) continue;
            var en = index < english.Length ? Listening.WithoutEnglishLabel(english[index]) : null;
            lines.Add(new ConversationLine(index, VoiceList[index], Listening.WithoutLabel(japanese[index]), string.IsNullOrWhiteSpace(en) ? null : en));
        }
        return lines.Count > 0 ? lines : null;
    }
}

/// <summary>One line of a conversation: its place in the recording, who says it (N, M, F, M2, F2), what, and what it means.</summary>
public sealed record ConversationLine(int Index, string Voice, string Japanese, string? English);

/// <summary>One question to ask.</summary>
public sealed class ListeningQuestion
{
    public string Id { get; set; } = "";
    public QKind Kind { get; init; }
    public string Prompt { get; init; } = "";
    public List<string> Choices { get; init; } = [];
    public int Answer { get; init; }
    public ListenAudio? Audio { get; init; }

    /// <summary>The choices are said in the recording and only numbered on screen until the answer.</summary>
    public bool ChoicesSpoken { get; init; }

    public List<string> ChoicesEn { get; init; } = [];
    public List<string> Reasons { get; init; } = [];
    public string Skill { get; init; } = "";
    public string? ItemId { get; init; }
    public string? Explanation { get; init; }

    /// <summary>Choices in English (a meaning) rather than Japanese.</summary>
    public bool ChoicesAreJapanese { get; init; } = true;
}

/// <summary>
/// The listening drills. The JLPT ones ask the question types of the real paper from the bundled items; the
/// sound drills train the ear for spoken Japanese whatever has been studied; the sentence drill asks what a
/// course sentence means.
/// </summary>
public sealed class ListeningDrill
{
    public static readonly ListeningDrill JlptMix = new("mix", "JLPT mix", "聴", "Every question type of this level's paper, in the paper's order", 5, null, true, false);
    public static readonly ListeningDrill Task = new("task", "Task", "課", "課題理解: hear a conversation and pick what the person does next", 5, ListeningType.Task, true, false);
    public static readonly ListeningDrill Point = new("point", "Key point", "点", "ポイント理解: hear the question first, then listen for that one detail", 5, ListeningType.Point, true, false);
    public static readonly ListeningDrill Gist = new("gist", "Gist", "概", "概要理解: a talk with nothing to read; the question comes after it", 3, ListeningType.Gist, true, false);
    public static readonly ListeningDrill Utterance = new("utterance", "Utterance", "発", "発話表現: hear the scene, then pick what the person says", 5, ListeningType.Utterance, true, false);
    public static readonly ListeningDrill Reply = new("reply", "Quick reply", "応", "即時応答: hear one line and pick the right reply out of three", 5, ListeningType.Reply, true, false);
    public static readonly ListeningDrill Integrated = new("integrated", "Integrated", "統", "統合理解: a long talk with three speakers, or two linked talks", 2, ListeningType.Integrated, true, false);
    public static readonly ListeningDrill Numbers = new("numbers", "Numbers and times", "数", "Prices, times, dates and counts", 5, null, false, false);
    public static readonly ListeningDrill LongShort = new("longshort", "Long or short?", "長", "おばさん or おばあさん: hear the difference in a sentence", 5, null, false, false);
    public static readonly ListeningDrill Casual = new("casual", "Casual speech", "略", "食べちゃった is 食べてしまった: pick the full form", 4, null, false, false);
    public static readonly ListeningDrill SentenceMeaning = new("sentence", "Sentence meaning", "文", "Hear a course sentence and pick what it means", 5, null, false, true);

    public static readonly IReadOnlyList<ListeningDrill> All =
        [JlptMix, Task, Point, Gist, Utterance, Reply, Integrated, Numbers, LongShort, Casual, SentenceMeaning];

    private ListeningDrill(string key, string title, string glyph, string detail, int fromLevel, ListeningType? type, bool jlpt, bool usesPool)
    {
        Key = key;
        Title = title;
        Glyph = glyph;
        Detail = detail;
        FromLevel = fromLevel;
        Type = type;
        Jlpt = jlpt;
        UsesPool = usesPool;
    }

    public string Key { get; }
    public string Title { get; }
    public string Glyph { get; }
    public string Detail { get; }

    /// <summary>The easiest level the drill opens at (a level number: 3 is N3).</summary>
    public int FromLevel { get; }

    public ListeningType? Type { get; }
    public bool Jlpt { get; }
    public bool UsesPool { get; }

    /// <summary>Casual speech waits for N4, where plain forms are taught.</summary>
    public bool OpensAt(int level) => level <= FromLevel;
}

/// <summary>One listening session to build.</summary>
public sealed record ListeningConfig(
    ListeningDrill Drill,
    int Level,
    int QuestionCount,
    bool Studied = true,
    string? Skill = null,
    string? ItemId = null,
    bool DayDialogue = false)
{
    /// <summary>The drill's name, or the skill's when the session trains one.</summary>
    public string Name => ListeningSkill.Of(Skill)?.Title ?? Drill.Title;

    public string Title => $"N{Level} · {Name}";
}

/// <summary>An answer to a question: a choice picked (-1 for "I don't know") and whether it was right.</summary>
public sealed record ListeningResponse(int Choice, bool Correct);

/// <summary>The day's dialogue: one two-person conversation from the level's listening items.</summary>
public sealed record DayDialogue(ListeningItem Item, int Level, string About, bool DoneToday);

public static partial class Listening
{
    private static readonly JsonSerializerOptions Json = new() { PropertyNameCaseInsensitive = true };

    /// <summary>The listening guide in use: set whenever the listening files are read.</summary>
    public static ListeningGuideFile Guide { get; private set; } = new();

    private sealed class ItemsFile
    {
        public List<ListeningItem> Items { get; init; } = [];
    }

    private sealed class Cache
    {
        public Dictionary<int, List<ListeningItem>> Items { get; } = [];
        public ListeningSounds? Sounds { get; set; }
        public bool GuideRead { get; set; }
    }

    private static readonly ConditionalWeakTable<Course, Cache> Caches = [];

    private static Cache CacheOf(Course course)
    {
        var cache = Caches.GetValue(course, _ => new Cache());
        if (cache.GuideRead) return cache;
        cache.GuideRead = true;
        try
        {
            if (course.File("course/listening_guide.json") is { } text)
                Guide = JsonSerializer.Deserialize<ListeningGuideFile>(text, Json) ?? new ListeningGuideFile();
        }
        catch (Exception e)
        {
            Log.Write("listening guide: " + e.Message);
        }
        return cache;
    }

    /// <summary>Makes sure the guide (type names, steps, skills) is read: call before showing a title or a step.</summary>
    public static void Use(Course course) => CacheOf(course);

    /// <summary>The JLPT-style listening items of a level (5 for N5 ... 1 for N1); empty when none are bundled.</summary>
    public static List<ListeningItem> Items(Course course, int level)
    {
        var cache = CacheOf(course);
        if (cache.Items.TryGetValue(level, out var cached)) return cached;
        var list = new List<ListeningItem>();
        try
        {
            if (course.File($"course/listening_n{level}.json") is { } text)
                list = JsonSerializer.Deserialize<ItemsFile>(text, Json)?.Items ?? [];
        }
        catch (Exception e)
        {
            Log.Write($"listening n{level}: {e.Message}");
        }
        cache.Items[level] = list;
        return list;
    }

    public static ListeningSounds Sounds(Course course)
    {
        var cache = CacheOf(course);
        if (cache.Sounds != null) return cache.Sounds;
        var sounds = new ListeningSounds();
        try
        {
            if (course.File("course/listening_sounds.json") is { } text)
                sounds = JsonSerializer.Deserialize<ListeningSounds>(text, Json) ?? sounds;
        }
        catch (Exception e)
        {
            Log.Write("listening sounds: " + e.Message);
        }
        cache.Sounds = sounds;
        return sounds;
    }

    /// <summary>The items that are asked: the first written for each type is kept back as that type's worked example.</summary>
    public static List<ListeningItem> Askable(List<ListeningItem> items)
    {
        var examples = items.DistinctBy(i => i.Type).Select(i => i.Id).ToHashSet();
        return items.Where(i => !examples.Contains(i.Id)).ToList();
    }

    /// <summary>One worked example for each question type the level has: the first item written for it.</summary>
    public static Dictionary<ListeningType, List<ListeningQuestion>> Examples(List<ListeningItem> items)
    {
        var result = new Dictionary<ListeningType, List<ListeningQuestion>>();
        foreach (var item in items.DistinctBy(i => i.Type))
        {
            if (ListeningType.Of(item.Type) is not { } type) continue;
            var questions = ToQuestions(item);
            for (var i = 0; i < questions.Count; i++) questions[i].Id = "example" + i;
            if (questions.Count > 0) result[type] = questions;
        }
        return result;
    }

    /// <summary>The skills the askable items train and how many items each has, in the phone's order.</summary>
    public static List<(ListeningSkill Skill, int Count)> SkillCounts(List<ListeningItem> items) =>
        Askable(items).GroupBy(i => i.Skill)
            .Select(g => (Skill: ListeningSkill.Of(g.Key), Count: g.Count()))
            .Where(x => x.Skill != null)
            .Select(x => (x.Skill!, x.Count))
            .OrderBy(x => x.Item1.Order)
            .ToList();

    // ---- Script text

    private static readonly Regex JapaneseLabel = JapaneseLabelPattern();
    private static readonly Regex EnglishLabel = EnglishLabelPattern();

    [GeneratedRegex("^[男女]2?：")]
    private static partial Regex JapaneseLabelPattern();

    [GeneratedRegex("^(Man|Woman)( 2)?: ")]
    private static partial Regex EnglishLabelPattern();

    /// <summary>The speaker marks the script lines start with (男：), taken off for a bubble.</summary>
    public static string WithoutLabel(string line) => JapaneseLabel.Replace(line, "");

    public static string WithoutEnglishLabel(string line) => EnglishLabel.Replace(line, "");

    private static string Label(string voice) => voice switch { "M" => "男：", "F" => "女：", "M2" => "男2：", "F2" => "女2：", _ => "" };

    private static string LabelEn(string voice) => voice switch { "M" => "Man: ", "F" => "Woman: ", "M2" => "Man 2: ", "F2" => "Woman 2: ", _ => "" };

    private static readonly string[] ChoiceNumbers = ["いち", "に", "さん", "よん"];

    /// <summary>Kana for the voice: a line break inside a line would be taken for the next speaker.</summary>
    private static string Said(string markup) => Speech.OfMarkup(markup).Kana.Replace('\n', ' ');

    /// <summary>A word's reading, as its markup gives it: おばさん, or 食[た]べる as たべる.</summary>
    public static string ReadingOf(string markup) => string.Concat(Japanese.ParseMarkup(markup).Select(p => p.Reading ?? p.Text));

    /// <summary>
    /// The item as questions to ask. Everything heard in the test is in the recording, in the test's order: the
    /// situation, the conversation, the question, and the choices where they are spoken. Nothing but written
    /// choices is shown before the answer. An item with two questions gives two questions on one recording.
    /// </summary>
    public static List<ListeningQuestion> ToQuestions(ListeningItem item)
    {
        if (ListeningType.Of(item.Type) is not { } type) return [];
        // An utterance item has no conversation: the scene, then what the person could say.
        if ((item.Lines.Count == 0 && type != ListeningType.Utterance) || item.Asks.Count == 0) return [];

        var spoken = new List<(string Voice, string Japanese, string English)>();
        if (!string.IsNullOrWhiteSpace(item.Situation)) spoken.Add(("N", item.Situation, item.SituationEn));
        foreach (var line in item.Lines) spoken.Add((line.Speaker, line.Text, line.En));
        // Said after the talk: again for a task or a key point, for the first time for a gist.
        foreach (var ask in item.Asks)
            if (!string.IsNullOrWhiteSpace(ask.Question)) spoken.Add(("N", ask.Question, ask.En));

        var voices = spoken.Select(s => s.Voice).ToList();
        var kana = spoken.Select(s => Said(s.Japanese)).ToList();

        var heard = type.ChoicesHeard && item.Asks.Count == 1 && !item.Asks[0].Show;
        if (heard)
        {
            // A reply is given by the other person, an utterance by the person in the scene; other choices are read by the narrator.
            var voice = type == ListeningType.Utterance ? (item.Voice.Length > 0 ? item.Voice : "F")
                : type != ListeningType.Reply ? "N"
                : item.Lines[0].Speaker.StartsWith('M') ? "F" : "M";
            for (var i = 0; i < item.Asks[0].Choices.Count; i++)
            {
                voices.Add(voice);
                kana.Add((i < ChoiceNumbers.Length ? ChoiceNumbers[i] : "") + "。" + Said(item.Asks[0].Choices[i]));
            }
        }

        var audio = new ListenAudio(
            kana,
            string.Join("\n", spoken.Select(s => Label(s.Voice) + s.Japanese)),
            string.Join("\n", spoken.Select(s => LabelEn(s.Voice) + s.English)),
            voices,
            item.Situation.Length > 0 ? item.Situation : item.Lines.FirstOrDefault()?.Text ?? "");

        return item.Asks.Select((ask, index) => new ListeningQuestion
        {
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

    // ---- Building a session

    private static List<T> Shuffled<T>(IEnumerable<T> items) => items.OrderBy(_ => Random.Shared.Next()).ToList();

    /// <summary>
    /// Builds a session. Where this PC has no Japanese voice nothing can be heard, so nothing is built
    /// (voice: false), the day's dialogue's chosen item included.
    /// </summary>
    public static List<ListeningQuestion> Build(Course course, ListeningConfig config, bool voice, Func<HashSet<string>>? studiedGrammar = null)
    {
        var level = config.Level;
        var count = config.QuestionCount;
        List<ListeningQuestion> questions;
        if (config.ItemId != null)
            // One chosen item (the day's dialogue): any of the level's, worked examples included.
            questions = !voice ? [] : Items(course, level).Where(i => i.Id == config.ItemId).SelectMany(ToQuestions).ToList();
        else if (config.Drill == ListeningDrill.JlptMix)
        {
            var items = Playable(course, level, voice);
            questions = config.Skill == null
                ? Mix(items, level, count)
                : Shuffled(items.Where(i => i.Skill == config.Skill)).Take(count).SelectMany(ToQuestions).ToList();
        }
        else if (config.Drill.Type is { } type)
            questions = Shuffled(Playable(course, level, voice).Where(i => i.Type == type.Key)).Take(count).SelectMany(ToQuestions).ToList();
        else if (!voice) questions = [];
        else if (config.Drill == ListeningDrill.Numbers)
        {
            var kinds = Enum.GetValues<NumberKind>();
            questions = Shuffled(Enumerable.Range(0, count).Select(i => Number(level, kinds[i % kinds.Length])));
        }
        else if (config.Drill == ListeningDrill.LongShort) questions = LongShort(Sounds(course).Pairs, level, count);
        else if (config.Drill == ListeningDrill.Casual) questions = Casual(Sounds(course).Casual, level, count);
        else questions = Sentences(course, config, count, studiedGrammar?.Invoke());

        for (var i = 0; i < questions.Count; i++) questions[i].Id = "l" + i;
        return questions;
    }

    /// <summary>The JLPT-style items that can be heard here: all of them where the PC has a voice, none otherwise.</summary>
    private static List<ListeningItem> Playable(Course course, int level, bool voice) =>
        voice ? Askable(Items(course, level)) : [];

    /// <summary>
    /// About [count] questions in the proportions and order of the level's real paper: tasks, key points,
    /// gist, quick replies, integrated talks.
    /// </summary>
    private static List<ListeningQuestion> Mix(List<ListeningItem> items, int level, int count)
    {
        var shape = ListeningType.MockShape(level);
        var total = shape.Sum(s => s.Count);
        var byType = items.GroupBy(i => i.Type).ToDictionary(g => g.Key, g => g.ToList());
        var picked = new List<ListeningItem>();
        foreach (var (type, share) in shape)
        {
            var wanted = Math.Max(1, (share * count + total / 2) / total);
            picked.AddRange(Shuffled(byType.GetValueOrDefault(type.Key) ?? []).Take(wanted));
        }
        return picked.SelectMany(ToQuestions).ToList();
    }

    // ---- The day's dialogue and what listening saves

    /// <summary>The level's two-person "key point" conversations, the ones a dialogue a day goes round.</summary>
    public static List<ListeningItem> Talks(Course course, int level) =>
        Items(course, level).Where(i => i.Type == "point" && i.Lines.Select(l => l.Speaker).Distinct().Count() >= 2).ToList();

    private static long Int(JsonNode? node)
    {
        if (node is not JsonValue value) return 0;
        if (value.TryGetValue<long>(out var whole)) return whole;
        if (value.TryGetValue<double>(out var real)) return (long)real;
        return 0;
    }

    private static string? Text(JsonNode? node) => node is JsonValue value && value.TryGetValue<string>(out var text) ? text : null;

    private static string DayText(DateOnly day) => day.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

    private static int DialoguesToday(JsonObject progress, string today) =>
        Text(progress["dialogueDate"]) == today ? (int)Math.Max(1, Int(progress["dialogueCountToday"])) : 0;

    /// <summary>One dialogue a day, or as many as "Study more" asked for today.</summary>
    private static int DialogueGoalToday(JsonObject progress, string today) =>
        Text(progress["extraDate"]) == today && Int(progress["dialogueGoal"]) > 0 ? (int)Int(progress["dialogueGoal"]) : 1;

    /// <summary>
    /// A conversation a day, going round the level's two-person conversations in order. Null when the level has none.
    /// It is done for today once the day's goal of dialogues has been answered through.
    /// </summary>
    public static DayDialogue? DialogueToday(Course course, UserStore store)
    {
        Use(course);
        var level = store.Level;
        var talks = Talks(course, level);
        if (talks.Count == 0) return null;
        var progress = store.Phone.Object("course_progress") ?? new JsonObject();
        var today = DayText(store.Today);
        var next = (int)(Int(progress["dialogueNext"]) % talks.Count);
        if (next < 0) next += talks.Count;
        var item = talks[next];
        var done = DialoguesToday(progress, today) >= DialogueGoalToday(progress, today);
        return new DayDialogue(item, level, item.SituationEn.Length > 0 ? item.SituationEn : "A conversation", done);
    }

    /// <summary>The config that plays the day's dialogue as a listening session.</summary>
    public static ListeningConfig ConfigOf(DayDialogue dialogue) =>
        new(ListeningDrill.Point, dialogue.Level, 1, true, null, dialogue.Item.Id, true);

    /// <summary>Ids of the listening items finished so far (course_progress.listeningDone).</summary>
    public static HashSet<string> DoneIds(UserStore store) =>
        (store.Phone.Object("course_progress")?["listeningDone"] as JsonArray)?
            .Select(Text).OfType<string>().ToHashSet() ?? [];

    /// <summary>How many of the level's listening items are done, and how many there are.</summary>
    public static (int Done, int Total) Progress(Course course, UserStore store, int level)
    {
        var done = DoneIds(store);
        var items = Items(course, level);
        return (items.Count(i => done.Contains(i.Id)), items.Count);
    }

    /// <summary>Every question of these items was asked, so they show as done on the level's list. Syncs.</summary>
    public static void MarkListeningDone(UserStore store, IEnumerable<string> ids)
    {
        var fresh = ids.Distinct().ToList();
        if (fresh.Count == 0) return;
        var progress = store.Phone.Object("course_progress") ?? new JsonObject();
        var list = progress["listeningDone"] as JsonArray ?? [];
        var have = list.Select(Text).OfType<string>().ToHashSet();
        var added = false;
        foreach (var id in fresh)
            if (have.Add(id))
            {
                list.Add(id);
                added = true;
            }
        if (!added) return;
        progress["listeningDone"] = list;
        store.Phone.SetObject("course_progress", progress, syncs: true);
    }

    /// <summary>The day's dialogue was answered through: it counts as done, and the next one comes up next time. Syncs.</summary>
    public static void MarkDialogueDone(UserStore store)
    {
        var progress = store.Phone.Object("course_progress") ?? new JsonObject();
        var today = DayText(store.Today);
        progress["dialogueDate"] = today;
        progress["dialogueCountToday"] = DialoguesToday(progress, today) + 1;
        progress["dialogueNext"] = Int(progress["dialogueNext"]) + 1;
        store.Phone.SetObject("course_progress", progress, syncs: true);
    }

    /// <summary>Notes today as studied: listening keeps the streak going as card reviews do. Once a day is enough. Syncs.</summary>
    public static void MarkStudiedToday(UserStore store)
    {
        var today = DayText(store.Today);
        var days = (store.Phone.Array("other_study_days") ?? []).Select(Text).OfType<string>().ToList();
        if (days.Contains(today)) return;
        days.Add(today);
        var kept = new JsonArray(days.TakeLast(800).Select(d => (JsonNode)JsonValue.Create(d)!).ToArray());
        store.Phone.Set("other_study_days", kept.ToJsonString(), syncs: true);
    }

    /// <summary>
    /// A session was answered through: today counts as studied, the recordings asked show as done, and the day's
    /// dialogue moves on when that is what was played. What the phone does when the last question is left.
    /// </summary>
    public static void Finish(UserStore store, IEnumerable<string> itemIds, bool dayDialogue)
    {
        MarkStudiedToday(store);
        MarkListeningDone(store, itemIds);
        if (dayDialogue) MarkDialogueDone(store);
    }

    /// <summary>The question types whose worked example has been shown (listening_seen, kept on this device only).</summary>
    public static HashSet<string> Seen(UserStore store) =>
        (store.Phone.Object("listening_seen")?["types"] as JsonArray)?.Select(Text).OfType<string>().ToHashSet() ?? [];

    public static void SaveSeen(UserStore store, IEnumerable<string> types) =>
        store.Phone.SetObject("listening_seen", new JsonObject { ["types"] = new JsonArray(types.Select(t => (JsonNode)JsonValue.Create(t)!).ToArray()) });

    /// <summary>What the Listening page was last set to: level, questions and where sentences come from (listening_setup, this device only).</summary>
    public static (int Level, int Count, bool Studied) Setup(UserStore store)
    {
        var o = store.Phone.Object("listening_setup");
        var level = o == null ? 5 : (int)Int(o["levelNumber"]);
        var count = o == null ? 10 : (int)Int(o["questionCount"]);
        var studied = Text(o?["pool"]) != "Syllabus";
        return (level is >= 1 and <= 5 ? level : 5, count > 0 ? count : 10, studied);
    }

    public static void SaveSetup(UserStore store, int level, int count, bool studied) =>
        store.Phone.SetObject("listening_setup", new JsonObject { ["levelNumber"] = level, ["questionCount"] = count, ["pool"] = studied ? "Studied" : "Syllabus" });

    /// <summary>How fast a level's listening is spoken, as the real test does it.</summary>
    public static string SpeedLabel(int level) => $"N{level} · " + level switch
    {
        5 => "slow",
        4 => "a little slow",
        3 => "near natural",
        _ => "natural",
    };

    // ---- Sentences from the course

    private static List<string> PickAlike(IEnumerable<string> candidates, string right, Func<string, bool> alike, Func<string, bool> close)
    {
        var pool = Shuffled(candidates.Where(c => !string.IsNullOrWhiteSpace(c) && c != right).Distinct());
        var picked = pool.Where(alike).Concat(pool.Where(close)).Concat(pool).Distinct().Take(3).ToList();
        return picked.Count == 3 ? picked : [];
    }

    private static List<ListeningQuestion> Sentences(Course course, ListeningConfig config, int count, HashSet<string>? studied)
    {
        var all = course.Grammar(config.Level);
        var points = config.Studied ? all.Where(p => studied != null && studied.Contains(p.Id)).ToList() : all;
        var translations = all.SelectMany(p => p.Examples.Select(e => e.En.Trim())).ToList();
        var examples = Shuffled(points.SelectMany(p => p.Examples.Select(e => (Point: p, Example: e))));
        // One sentence per grammar point first, so a session covers more of the level.
        var seen = new HashSet<string>();
        var spread = examples.Where(e => seen.Add(e.Point.Id)).Concat(examples).Distinct().ToList();
        var result = new List<ListeningQuestion>();
        foreach (var (point, example) in spread)
        {
            if (result.Count >= count) break;
            var right = example.En.Trim();
            if (right.Length == 0) continue;
            var wrong = PickAlike(translations, right, t => Math.Abs(t.Length - right.Length) <= 6, t => Math.Abs(t.Length - right.Length) <= 15);
            if (wrong.Count == 0) continue;
            var choices = Shuffled(wrong.Append(right));
            result.Add(new ListeningQuestion
            {
                Kind = QKind.Sentence,
                Choices = choices,
                ChoicesAreJapanese = false,
                Answer = choices.IndexOf(right),
                Audio = new ListenAudio([Speech.OfMarkup(example.Ja).Kana], example.Ja, right),
                Explanation = $"{Japanese.Plain(point.Pattern)}: {point.Meaning}",
            });
        }
        return result;
    }

    // ---- Sound drills

    private const string SoundBlank = "＿＿";

    private static List<ListeningQuestion> LongShort(List<SoundSet> sets, int level, int count)
    {
        // A set can be asked once for each of its words before any repeats.
        var targets = Shuffled(sets.Where(s => s.Level >= level).SelectMany(s => Enumerable.Range(0, s.Words.Count).Select(i => (Set: s, Index: i))));
        return targets.Take(count).Select(t =>
        {
            var word = t.Set.Words[t.Index];
            var sentence = t.Set.Frame.Replace(SoundBlank, word.Text);
            return new ListeningQuestion
            {
                Kind = QKind.LongShort,
                Choices = t.Set.Words.Select(w => ReadingOf(w.Text)).ToList(),
                Answer = t.Index,
                Audio = new ListenAudio([Speech.OfMarkup(sentence).Kana], sentence, t.Set.En.Replace(SoundBlank, word.En)),
                Explanation = string.Join("\n", t.Set.Words.Select(w => $"{ReadingOf(w.Text)}: {w.En}")),
            };
        }).ToList();
    }

    private static List<ListeningQuestion> Casual(List<CasualItem> items, int level, int count) =>
        Shuffled(items.Where(i => i.Level >= level)).Take(count).Select(item =>
        {
            var choices = Shuffled(item.Wrong.Append(item.Full));
            return new ListeningQuestion
            {
                Kind = QKind.Casual,
                Choices = choices,
                Answer = choices.IndexOf(item.Full),
                Audio = new ListenAudio([Speech.OfMarkup(item.Sentence).Kana], item.Sentence, item.En),
                Explanation = item.Rule,
            };
        }).ToList();

    // ---- Numbers and times

    private enum NumberKind { Price, Time, Date, Count }

    private sealed record Spoken(string Written, string Kana, string En);

    private static readonly Dictionary<char, string> ConfusableDigits = new()
    {
        ['1'] = "78", ['2'] = "5", ['3'] = "1", ['4'] = "7", ['5'] = "2", ['6'] = "8", ['7'] = "14", ['8'] = "16", ['9'] = "6",
    };

    private static readonly Dictionary<int, int[]> ConfusableHours = new()
    {
        [1] = [7, 8], [7] = [1, 8], [8] = [1, 7], [4] = [9], [9] = [4, 6], [2] = [5], [5] = [2], [6] = [9],
    };

    private static readonly Dictionary<int, int[]> ConfusableDays = new()
    {
        [4] = [8], [8] = [4], [2] = [20], [20] = [2], [5] = [6], [6] = [5], [7] = [9], [9] = [7],
        [14] = [24, 4], [24] = [14, 4], [1] = [11], [17] = [11, 27], [19] = [9, 29],
    };

    private static readonly Dictionary<int, int[]> ConfusableMonths = new()
    {
        [1] = [7], [7] = [1, 4], [4] = [7], [9] = [6], [6] = [9], [2] = [5], [5] = [2],
    };

    private static readonly Dictionary<int, int[]> ConfusableCounts = new()
    {
        [1] = [8, 7], [8] = [1, 6, 4], [6] = [8, 3], [4] = [8, 7], [3] = [6, 4], [7] = [1, 4], [2] = [5], [5] = [2], [10] = [9, 4],
    };

    private static readonly string[] MonthNames =
        ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];

    private static readonly JapaneseNumbers.Counter[] BeginnerCounters =
    [
        JapaneseNumbers.Counter.Things, JapaneseNumbers.Counter.People, JapaneseNumbers.Counter.Long, JapaneseNumbers.Counter.Flat,
        JapaneseNumbers.Counter.Small, JapaneseNumbers.Counter.Books, JapaneseNumbers.Counter.Machines,
    ];

    private static string Grouped(int number) => number.ToString("N0", CultureInfo.InvariantCulture);

    private static ListeningQuestion Number(int level, NumberKind kind)
    {
        var beginner = level == 5;
        var (right, others) = kind switch
        {
            NumberKind.Price => Price(beginner),
            NumberKind.Time => Time(beginner),
            NumberKind.Date => Date(),
            _ => Count(beginner),
        };
        // The answers that sound most like the right one come first: three of the first five are offered.
        var wrong = Shuffled(others.Where(o => o.Kana != right.Kana).DistinctBy(o => o.Written).Take(5)).Take(3).ToList();
        var choices = Shuffled(wrong.Append(right));
        return new ListeningQuestion
        {
            Kind = QKind.Number,
            Choices = choices.Select(c => c.Written).ToList(),
            Answer = choices.IndexOf(right),
            Audio = new ListenAudio([right.Kana], $"{right.Written}（{right.Kana}）", right.En),
            Explanation = string.Join("\n", wrong.Select(w => $"{w.Written}（{w.Kana}）")),
        };
    }

    private static (Spoken, List<Spoken>) Price(bool beginner)
    {
        static Spoken Say(int amount) => new($"{Grouped(amount)}円", JapaneseNumbers.Yen(amount), $"{Grouped(amount)} yen");
        var amount = beginner ? Random.Shared.Next(1, 1000) * 10 : Random.Shared.Next(1, 1000) * 100;
        var step = beginner ? 10 : 100;
        // Close amounts: one digit changed, two digits swapped, or ten times more or less.
        var digits = (amount / step).ToString(CultureInfo.InvariantCulture);
        var near = new List<int>();
        void Add(int value)
        {
            if (!near.Contains(value)) near.Add(value);
        }
        for (var i = 0; i < digits.Length; i++)
        {
            if (ConfusableDigits.TryGetValue(digits[i], out var others))
                foreach (var other in others)
                    Add(int.Parse(digits.Remove(i, 1).Insert(i, other.ToString()), CultureInfo.InvariantCulture) * step);
            if (i + 1 < digits.Length && digits[i] != digits[i + 1] && digits[i + 1] != '0')
                Add(int.Parse(digits[..i] + digits[i + 1] + digits[i] + digits[(i + 2)..], CultureInfo.InvariantCulture) * step);
        }
        Add(amount * 10);
        if (amount % (step * 10) == 0) Add(amount / 10);
        while (near.Count < 4) Add(Random.Shared.Next(1, 1000) * step);
        return (Say(amount), near.Where(n => n != amount && n > 0).Select(Say).ToList());
    }

    private static (Spoken, List<Spoken>) Time(bool beginner)
    {
        static Spoken Say(int hour, int minute) => new(
            minute switch { 0 => $"{hour}時", 30 => $"{hour}時半", _ => $"{hour}時{minute}分" },
            JapaneseNumbers.Time(hour, minute),
            $"{hour}:{minute:00}");
        var hour = Random.Shared.Next(1, 13);
        int minute;
        if (beginner) minute = new[] { 0, 30, 5, 10, 15, 20, 40, 45, 50 }[Random.Shared.Next(9)];
        else minute = Random.Shared.Next(4) == 0 ? new[] { 0, 30 }[Random.Shared.Next(2)] : Random.Shared.Next(1, 60);
        var near = new List<Spoken>();
        // Hours that sound alike (いちじ / しちじ, よじ / くじ), and the hours either side.
        var hours = (ConfusableHours.GetValueOrDefault(hour) ?? []).Concat([hour % 12 + 1, (hour + 10) % 12 + 1]);
        foreach (var h in hours) near.Add(Say(h, minute));
        // The same hour with minutes that sound alike (じゅうごふん / ごじゅっぷん), or with and without 半.
        foreach (var m in new[] { minute == 30 ? 0 : 30, minute % 10 * 10 + minute / 10, (minute + 10) % 60 })
            if (m is >= 0 and <= 59) near.Add(Say(hour, m));
        return (Say(hour, minute), near);
    }

    private static (Spoken, List<Spoken>) Date()
    {
        static Spoken Say(int month, int day) => new($"{month}月{day}日", JapaneseNumbers.Date(month, day), $"{day} {MonthNames[month - 1]}");
        var month = Random.Shared.Next(1, 13);
        var day = Random.Shared.Next(1, 29);
        var near = new List<Spoken>();
        // Days that sound alike: よっか / ようか, ふつか / はつか, むいか / いつか, なのか / ここのか.
        foreach (var d in (ConfusableDays.GetValueOrDefault(day) ?? []).Concat([day % 28 + 1, (day + 9) % 28 + 1])) near.Add(Say(month, d));
        foreach (var m in (ConfusableMonths.GetValueOrDefault(month) ?? []).Concat([month % 12 + 1])) near.Add(Say(m, day));
        return (Say(month, day), near);
    }

    private static (Spoken, List<Spoken>) Count(bool beginner)
    {
        var counters = beginner
            ? BeginnerCounters
            : Enum.GetValues<JapaneseNumbers.Counter>().Where(c => c != JapaneseNumbers.Counter.Minutes).ToArray();
        var counter = counters[Random.Shared.Next(counters.Length)];
        var highest = beginner || counter == JapaneseNumbers.Counter.Things ? 10 : 20;
        Spoken Say(int n) => new(JapaneseNumbers.Written(n, counter), JapaneseNumbers.Count(n, counter), $"{n} ({JapaneseNumbers.Counts(counter)})");
        var number = Random.Shared.Next(1, highest + 1);
        // Numbers that sound alike with a counter (いっぽん / はっぽん / ろっぽん, よっつ / やっつ), then neighbours.
        var near = (ConfusableCounts.GetValueOrDefault(number) ?? [])
            .Concat([number + 1, number - 1, number + 2, number - 2, number + 3, number - 3])
            .Where(n => n >= 1 && n <= highest);
        return (Say(number), near.Select(Say).ToList());
    }
}

/// <summary>
/// How numbers are said in Japanese, in kana: plain numbers, prices, clock times, dates and counts with
/// the common counters, with their sound changes (いっぽん, さんびゃく, ようか, はつか).
/// </summary>
public static class JapaneseNumbers
{
    private static readonly string[] Ones = ["", "いち", "に", "さん", "よん", "ご", "ろく", "なな", "はち", "きゅう"];

    private static string BelowTenThousand(int number)
    {
        var n = number;
        var text = new System.Text.StringBuilder();
        var thousands = n / 1000;
        n %= 1000;
        if (thousands > 0)
            text.Append(thousands switch { 1 => "せん", 3 => "さんぜん", 8 => "はっせん", _ => Ones[thousands] + "せん" });
        var hundreds = n / 100;
        n %= 100;
        if (hundreds > 0)
            text.Append(hundreds switch { 1 => "ひゃく", 3 => "さんびゃく", 6 => "ろっぴゃく", 8 => "はっぴゃく", _ => Ones[hundreds] + "ひゃく" });
        var tens = n / 10;
        n %= 10;
        if (tens > 0) text.Append(tens == 1 ? "じゅう" : Ones[tens] + "じゅう");
        return text.Append(Ones[n]).ToString();
    }

    /// <summary>0 to 99,999,999 as it is said: 3,600 さんぜんろっぴゃく, 10,000 いちまん.</summary>
    public static string Read(int number)
    {
        if (number == 0) return "ゼロ";
        var tenThousands = number / 10_000;
        var rest = number % 10_000;
        return (tenThousands > 0 ? BelowTenThousand(tenThousands) + "まん" : "") + BelowTenThousand(rest);
    }

    /// <summary>いち→いっ, ろく→ろっ, はち→はっ, じゅう→じゅっ, ひゃく→ひゃっ, for the endings named in [which].</summary>
    private static string Doubled(string reading, params int[] which)
    {
        (string Full, string Short, int Key)[] changes =
            [("いち", "いっ", 1), ("ろく", "ろっ", 6), ("はち", "はっ", 8), ("じゅう", "じゅっ", 10), ("ひゃく", "ひゃっ", 100)];
        foreach (var (full, shorter, key) in changes)
            if (which.Contains(key) && reading.EndsWith(full, StringComparison.Ordinal))
                return reading[..^full.Length] + shorter;
        return reading;
    }

    /// <summary>A number whose last digit is 4, 7 or 9 said the way a counter wants it (よ, しち, く).</summary>
    private static string WithLast(int number, string? four = null, string? seven = null, string? nine = null)
    {
        var reading = Read(number);
        return (number % 10) switch
        {
            4 when four != null => reading[..^2] + four,
            7 when seven != null => reading[..^2] + seven,
            9 when nine != null => reading[..^3] + nine,
            _ => reading,
        };
    }

    /// <summary>A price: 4円 よえん, 3,600円 さんぜんろっぴゃくえん.</summary>
    public static string Yen(int amount) => WithLast(amount, four: "よ") + "えん";

    /// <summary>An hour on the clock: 4時 よじ, 7時 しちじ, 9時 くじ.</summary>
    public static string Hour(int hour) => WithLast(hour, "よ", "しち", "く") + "じ";

    /// <summary>A clock time: 4:30 よじはん, 9:05 くじごふん, 7:00 しちじ.</summary>
    public static string Time(int hour, int minute) => Hour(hour) + minute switch
    {
        0 => "",
        30 => "はん",
        _ => Count(minute, Counter.Minutes),
    };

    /// <summary>A month: 4月 しがつ, 7月 しちがつ, 9月 くがつ.</summary>
    public static string Month(int month) => month switch { 4 => "し", 7 => "しち", 9 => "く", _ => Read(month) } + "がつ";

    private static readonly Dictionary<int, string> SpecialDays = new()
    {
        [1] = "ついたち", [2] = "ふつか", [3] = "みっか", [4] = "よっか", [5] = "いつか", [6] = "むいか", [7] = "なのか",
        [8] = "ようか", [9] = "ここのか", [10] = "とおか", [14] = "じゅうよっか", [20] = "はつか", [24] = "にじゅうよっか",
    };

    /// <summary>A day of the month: 1日 ついたち, 8日 ようか, 20日 はつか, 17日 じゅうしちにち.</summary>
    public static string DayOfMonth(int day) =>
        SpecialDays.TryGetValue(day, out var special) ? special : WithLast(day, seven: "しち", nine: "く") + "にち";

    /// <summary>A date: 9月20日 くがつはつか.</summary>
    public static string Date(int month, int day) => Month(month) + DayOfMonth(day);

    /// <summary>The counters the drill uses, each with what it counts.</summary>
    public enum Counter { Things, People, Long, Flat, Small, Books, Machines, Cups, Animals, Age, Floors, Times, Minutes }

    private static (string Written, string Reading, string Counts) Info(Counter counter) => counter switch
    {
        Counter.Things => ("つ", "つ", "things"),
        Counter.People => ("人", "にん", "people"),
        Counter.Long => ("本", "ほん", "long things: bottles, pens, umbrellas"),
        Counter.Flat => ("枚", "まい", "flat things: tickets, shirts, sheets"),
        Counter.Small => ("個", "こ", "small things: apples, eggs"),
        Counter.Books => ("冊", "さつ", "books and notebooks"),
        Counter.Machines => ("台", "だい", "machines and cars"),
        Counter.Cups => ("杯", "はい", "cups and glasses"),
        Counter.Animals => ("匹", "ひき", "small animals"),
        Counter.Age => ("歳", "さい", "years of age"),
        Counter.Floors => ("階", "かい", "floors"),
        Counter.Times => ("回", "かい", "times"),
        _ => ("分", "ふん", "minutes"),
    };

    public static string Counts(Counter counter) => Info(counter).Counts;

    private static readonly string[] NativeCounts =
        ["", "ひとつ", "ふたつ", "みっつ", "よっつ", "いつつ", "むっつ", "ななつ", "やっつ", "ここのつ", "とお"];

    private static string Voiced(string reading, string row) => row["はひふへほ".IndexOf(reading[0])] + reading[1..];

    /// <summary>A count: 8本 はっぽん, 3階 さんがい, 2人 ふたり, 20歳 はたち, 4つ よっつ. [number] is 1 to 9,999.</summary>
    public static string Count(int number, Counter counter)
    {
        var last = number % 10;
        var reading = Read(number);
        var baseReading = Info(counter).Reading;
        switch (counter)
        {
            case Counter.Things:
                return number <= 10 ? NativeCounts[number] : reading;
            case Counter.People:
                if (number == 1) return "ひとり";
                if (number == 2) return "ふたり";
                return last == 4 ? reading[..^2] + "よにん" : reading + "にん";
            case Counter.Long or Counter.Animals or Counter.Cups or Counter.Minutes:
            {
                // ほん, ひき, はい: いっぽん, さんぼん, ろっぽん, はっぽん, じゅっぽん; ふん: さんぷん, よんぷん.
                var onlyThree = counter != Counter.Minutes;
                var p = Voiced(baseReading, "ぱぴぷぺぽ");
                var b = onlyThree ? Voiced(baseReading, "ばびぶべぼ") : p;
                if (last is 1 or 6 or 8) return Doubled(reading, 1, 6, 8) + p;
                if (last == 0 && number % 100 != 0) return Doubled(reading, 10) + p;
                if (last == 0 && number % 1000 != 0) return Doubled(reading, 100) + p;
                if (last == 0) return reading + b;
                if (last == 3) return reading + b;
                if (last == 4 && counter == Counter.Minutes) return reading + p;
                return reading + baseReading;
            }
            case Counter.Small or Counter.Floors or Counter.Times:
                // か-row: いっこ, ろっこ, はっこ, じゅっこ; 三階 さんがい.
                return last == 3 && counter == Counter.Floors ? reading + "がい" : Doubled(reading, 1, 6, 8, 10, 100) + baseReading;
            case Counter.Books or Counter.Age:
                // さ-row: いっさつ, はっさい, じゅっさつ; 二十歳 はたち.
                return counter == Counter.Age && number == 20 ? "はたち" : Doubled(reading, 1, 8, 10) + baseReading;
            default:
                return reading + baseReading;
        }
    }

    /// <summary>How a count is written: 8本, 2人, 4つ.</summary>
    public static string Written(int number, Counter counter) => $"{number}{Info(counter).Written}";
}
