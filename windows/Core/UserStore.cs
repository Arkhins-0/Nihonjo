using System.Globalization;
using System.Text.Json.Nodes;
using Microsoft.Data.Sqlite;

namespace Nihonjo.Core;

public enum ItemKind { Kanji, Word }

public sealed record CardKey(ItemKind Kind, string Item);

/// <summary>
/// The learner's progress on this PC: a card per kanji and word studied, every answer, and the settings.
/// One SQLite file, user.db, beside the study data.
/// </summary>
public sealed class UserStore : IDisposable
{
    // This PC's own settings and the best score of each grammar lesson. Everything that is studied is
    // kept in [Phone], in the phone app's format, so the account's copy is the same on every device.
    private readonly SqliteConnection _db;

    /// <summary>The learner's data as the phone app keeps it: decks, memory cards, reviews and the synced settings.</summary>
    public PhoneStore Phone { get; }

    private Dictionary? _dictionary;

    public UserStore(string file)
    {
        _db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file }.ToString());
        _db.Open();
        Exec("""
             PRAGMA journal_mode = WAL;
             CREATE TABLE IF NOT EXISTS setting(key TEXT PRIMARY KEY, value TEXT NOT NULL);
             CREATE TABLE IF NOT EXISTS grammar(
                 id TEXT PRIMARY KEY, learned INTEGER NOT NULL, plays INTEGER NOT NULL, right INTEGER NOT NULL,
                 total INTEGER NOT NULL);
             """);
        Phone = new PhoneStore(Path.GetDirectoryName(file)!);
        Phone.Replaced += Replaced;
    }

    public void Dispose()
    {
        Phone.Dispose();
        _db.Dispose();
    }

    private void Exec(string sql, params (string, object?)[] args)
    {
        using var command = _db.CreateCommand();
        command.CommandText = sql;
        foreach (var (name, value) in args) command.Parameters.AddWithValue(name, value ?? DBNull.Value);
        command.ExecuteNonQuery();
    }

    private List<T> Query<T>(string sql, Func<SqliteDataReader, T> row, params (string, object?)[] args)
    {
        using var command = _db.CreateCommand();
        command.CommandText = sql;
        foreach (var (name, value) in args) command.Parameters.AddWithValue(name, value ?? DBNull.Value);
        using var reader = command.ExecuteReader();
        var list = new List<T>();
        while (reader.Read()) list.Add(row(reader));
        return list;
    }

    // ---- Settings

    public string Get(string key, string fallback) =>
        Query("SELECT value FROM setting WHERE key = $k", r => r.GetString(0), ("$k", key)).FirstOrDefault() ?? fallback;

    public int GetInt(string key, int fallback) =>
        int.TryParse(Get(key, ""), NumberStyles.Integer, CultureInfo.InvariantCulture, out var v) ? v : fallback;

    public void Set(string key, object value) =>
        Exec("INSERT INTO setting(key, value) VALUES($k, $v) ON CONFLICT(key) DO UPDATE SET value = $v",
            ("$k", key), ("$v", Convert.ToString(value, CultureInfo.InvariantCulture)));

    /// <summary>The JLPT level studied: 5 for N5 … 1 for N1.</summary>
    public int Level
    {
        get => Math.Clamp(GetInt("level", 5), 1, 5);
        set
        {
            Set("level", value);
            EnsureCourse(value, byLearner: true);
        }
    }

    /// <summary>The hour a study day starts: answers before it count for the day before.</summary>
    public int ResetHour
    {
        // The phone keeps it as seconds of the day, and a change of it counts as a change of the data.
        get => Phone.Number("daily_reset_time") is { } seconds ? (int)Math.Clamp(seconds / 3600, 0, 23) : GetInt("reset_hour", 4);
        set
        {
            Set("reset_hour", value);
            Phone.Set("daily_reset_time", value * 3600, syncs: true);
            Forget();
        }
    }

    /// <summary>"system", "light", "dark" or "black" (pure black pages).</summary>
    public string Theme
    {
        get => Phone.Text("theme") switch
        {
            "Light" => "light",
            "Dark" => "dark",
            "Amoled" => "black",
            "System" => "system",
            _ => Get("theme", "system"),
        };
        set
        {
            Set("theme", value);
            Phone.Set("theme", value switch { "light" => "Light", "dark" => "Dark", "black" => "Amoled", _ => "System" });
        }
    }

    /// <summary>The accent colour's key: "rose", "indigo"…</summary>
    public string Accent
    {
        get => Phone.Text("accent_color") ?? Get("accent", "rose");
        set
        {
            Set("accent", value);
            Phone.Set("accent_color", value);
        }
    }

    /// <summary>
    /// Readings over kanji in course text, as the phone app has it: "known" (a word with a kanji not
    /// learned yet is written in kana, the rest keep their readings), "always" (every word in its kanji,
    /// each with its reading) or "never" (no readings).
    /// </summary>
    public string ReadingMode
    {
        get
        {
            var mode = Phone.Text("furigana_mode") ?? Get("reading_mode", GetInt("readings", 1) == 1 ? "known" : "never");
            return mode is "always" or "never" ? mode : "known";
        }
        set
        {
            Set("reading_mode", value);
            Phone.Set("furigana_mode", value);
        }
    }

    /// <summary>Readings shown over the kanji in course sentences.</summary>
    public bool Readings => ReadingMode != "never";

    /// <summary>Japanese read aloud when a card's answer shows.</summary>
    public bool Speak { get => GetInt("speak", 1) == 1; set => Set("speak", value ? 1 : 0); }

    /// <summary>The voice speaks slowly (three quarters of its speed). A setting of this PC, like its voices.</summary>
    public bool SpeechSlow { get => GetInt("speech_slow", 0) == 1; set => Set("speech_slow", value ? 1 : 0); }

    /// <summary>The Windows voices chosen for the women and for the men; empty for the app's own pick.</summary>
    public string VoiceWoman { get => Get("voice_woman", ""); set => Set("voice_woman", value); }

    public string VoiceMan { get => Get("voice_man", ""); set => Set("voice_man", value); }

    /// <summary>The Study page's note about the missing Japanese voice was put away.</summary>
    public bool VoiceNoteHidden { get => GetInt("voice_note_hidden", 0) == 1; set => Set("voice_note_hidden", value ? 1 : 0); }

    /// <summary>The most reviews asked in a day; the rest wait for tomorrow.</summary>
    public int MostReviews { get => GetInt("most_reviews", 150); set => Set("most_reviews", value); }

    // ---- Study days

    public DateOnly StudyDay(DateTimeOffset at)
    {
        var local = at.ToLocalTime();
        var day = DateOnly.FromDateTime(local.DateTime);
        return local.Hour < ResetHour ? day.AddDays(-1) : day;
    }

    public DateOnly Today => StudyDay(DateTimeOffset.Now);

    /// <summary>When a study day ends: the reset hour of the next calendar day, local time.</summary>
    public DateTimeOffset DayEnd(DateOnly day) =>
        new DateTimeOffset(day.AddDays(1).ToDateTime(new TimeOnly(ResetHour, 0)), TimeZoneInfo.Local.GetUtcOffset(day.AddDays(1).ToDateTime(new TimeOnly(ResetHour, 0))));

    public DateTimeOffset DayStart(DateOnly day) => DayEnd(day.AddDays(-1));

    // ---- The course's decks
    //
    // The phone keeps a deck of kanji and a deck of words for each level of the course ("JLPT N5 Kanji",
    // "JLPT N5 Vocab"), and the course settings say which decks they are. A word's memory cards are
    // keyed by its card in the deck, not by its dictionary id, so the PC needs the same decks.

    private static string KanjiDeckName(int level) => $"JLPT N{level} Kanji";

    private static string WordDeckName(int level) => $"JLPT N{level} Vocab";

    /// <summary>Gives the store the dictionary it fills the course's decks from. Called once, before anything is read.</summary>
    public void Attach(Dictionary dictionary)
    {
        _dictionary = dictionary;
        if (GetInt("level", -1) is < 1 or > 5) Set("level", CourseLevel());
        EnsureCourse(Level, byLearner: false);
        MoveOldData();
    }

    /// <summary>The first level of the course that still has kanji or words to start; N5 with no course.</summary>
    private int CourseLevel()
    {
        if (Phone.Object("course_settings") is not { } course) return 5;
        var target = (int)Math.Clamp(Number(course["targetLevel"], 5), 1, 5);
        var start = (int)Math.Clamp(Number(course["startLevel"], 5), target, 5);
        Load();
        var letters = Phone.Letters().GroupBy(l => l.DeckId).ToDictionary(g => g.Key, g => g.Select(l => l.Character).ToList());
        var kanji = _view!.Keys.Where(k => k.Kind == ItemKind.Kanji).Select(k => k.Item).ToHashSet();
        var words = _view.Keys.Where(k => k.Kind == ItemKind.Word).Select(k => k.Item).ToHashSet();
        for (var level = start; level >= target; level--)
        {
            var name = level.ToString(CultureInfo.InvariantCulture);
            var letterDeck = Number((course["letterDeckIds"] as JsonObject)?[name], -1);
            var wordDeck = Number((course["vocabDeckIds"] as JsonObject)?[name], -1);
            if (letters.GetValueOrDefault(letterDeck) is { } characters && characters.Any(c => !kanji.Contains(c))) return level;
            if (_words!.Any(w => w.DeckId == wordDeck && w.WordId is { } id && !words.Contains(id.ToString(CultureInfo.InvariantCulture)))) return level;
        }
        return target;
    }

    private static long Number(JsonNode? node, long fallback) =>
        node is JsonValue value && value.TryGetValue<long>(out var number) ? number : fallback;

    /// <summary>
    /// Makes sure the level has its two decks and that the course holds it. Decks are found by name before
    /// any is made, as the phone does. Nothing here counts as a change of the data, unless the learner
    /// chose a level the course didn't reach ([byLearner]): then the course is widened to it.
    /// </summary>
    private void EnsureCourse(int level, bool byLearner)
    {
        if (_dictionary == null) return;
        var course = Phone.Object("course_settings");
        var widened = false;
        int start, target;
        if (course == null)
        {
            start = target = level;
            course = new JsonObject
            {
                ["targetLevel"] = level,
                // No exam date on the PC yet: the course runs at a pace of its own, as the phone offers.
                ["examDate"] = DateOnly.FromDateTime(DateTime.Today).AddYears(1).ToString("yyyy-MM-dd", CultureInfo.InvariantCulture),
                ["kanjiWriting"] = false,
                ["letterDeckIds"] = new JsonObject(),
                ["vocabDeckIds"] = new JsonObject(),
                ["reviewDays"] = 30,
                ["kanaFirst"] = false,
                ["kanaDeckIds"] = new JsonArray(),
                ["startLevel"] = level,
                ["ownPace"] = "steady",
                ["learnByWriting"] = false,
                ["ownDeadline"] = false,
            };
        }
        else
        {
            target = (int)Math.Clamp(Number(course["targetLevel"], 5), 1, 5);
            start = (int)Math.Clamp(Number(course["startLevel"], 5), target, 5);
            if (level < target)
            {
                target = level;
                course["targetLevel"] = level;
                widened = true;
            }
            if (level > start)
            {
                start = level;
                course["startLevel"] = level;
                widened = true;
            }
        }

        var letterIds = course["letterDeckIds"] as JsonObject ?? new JsonObject();
        var wordIds = course["vocabDeckIds"] as JsonObject ?? new JsonObject();
        var letterDecks = Phone.LetterDecks();
        var wordDecks = Phone.WordDecks();
        var changed = false;
        for (var l = start; l >= target; l--)
        {
            var name = l.ToString(CultureInfo.InvariantCulture);
            if (!letterDecks.Any(d => d.Id == Number(letterIds[name], -1)))
            {
                var id = letterDecks.Where(d => d.Name == KanjiDeckName(l)).Select(d => (long?)d.Id).Min()
                         ?? Phone.CreateLetterDeck(KanjiDeckName(l), _dictionary.KanjiOfLevel(l));
                letterIds[name] = id;
                changed = true;
            }
            if (!wordDecks.Any(d => d.Id == Number(wordIds[name], -1)))
            {
                var id = wordDecks.Where(d => d.Name == WordDeckName(l)).Select(d => (long?)d.Id).Min()
                         ?? Phone.CreateWordDeck(WordDeckName(l), _dictionary.DeckWords(l).Select(w => (w.Kanji, w.Kana, (string?)w.Meaning, (long?)w.Id)));
                wordIds[name] = id;
                changed = true;
            }
        }
        if (!changed && !widened && Phone.Has("course_settings")) return;
        if (letterIds.Parent == null) course["letterDeckIds"] = letterIds;
        if (wordIds.Parent == null) course["vocabDeckIds"] = wordIds;
        Phone.SetObject("course_settings", course, syncs: byLearner && widened);
        ForgetAll();
    }

    /// <summary>
    /// Once: the cards and answers this PC kept in its own format before it shared the phone's. A kanji
    /// card becomes a flashcard; a word's card becomes both its lesson card and its quiz card.
    /// </summary>
    private void MoveOldData()
    {
        if (Get("moved_to_phone_format", "") == "1") return;
        var hasOld = Query("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('card', 'review')", r => r.GetString(0)).Count == 2;
        if (hasOld)
        {
            var cards = Query("SELECT kind, item, state, stability, difficulty, interval_s, last_review, reps, lapses FROM card WHERE last_review IS NOT NULL",
                r => (Kind: r.GetInt32(0), Item: r.GetString(1), Card: new Card((CardState)r.GetInt32(2), r.GetDouble(3), r.GetDouble(4),
                    TimeSpan.FromSeconds(r.GetInt64(5)), DateTimeOffset.FromUnixTimeMilliseconds(r.GetInt64(6)), r.GetInt32(7), r.GetInt32(8))));
            var reviews = Query("SELECT kind, item, at, grade, duration_ms FROM review",
                r => (Kind: r.GetInt32(0), Item: r.GetString(1), At: r.GetInt64(2), Grade: r.GetInt32(3), Ms: r.GetInt64(4)));
            var learned = Query("SELECT id, learned FROM grammar", r => (Id: r.GetString(0), At: r.GetInt64(1)));
            if (cards.Count + reviews.Count + learned.Count > 0)
            {
                Load();
                Phone.Together(() =>
                {
                    foreach (var (kind, item, card) in cards)
                    {
                        if (kind == (int)ItemKind.Kanji)
                        {
                            Phone.Upsert(item, PracticeType.KanjiReading, card);
                        }
                        else if (long.TryParse(item, NumberStyles.Integer, CultureInfo.InvariantCulture, out var id) && EntryOf(id) is { } entry)
                        {
                            var key = entry.Id.ToString(CultureInfo.InvariantCulture);
                            Phone.Upsert(key, PracticeType.WordCard, card);
                            Phone.Upsert(key, PracticeType.WordQuiz, card);
                        }
                    }
                    foreach (var (kind, item, at, grade, ms) in reviews)
                    {
                        if (kind == (int)ItemKind.Kanji)
                        {
                            Phone.AddReview(new PhoneReview(item, PracticeType.KanjiReading, at, ms, grade, grade == 1 ? 1 : 0, LetterDeckOf(item)));
                        }
                        else if (long.TryParse(item, NumberStyles.Integer, CultureInfo.InvariantCulture, out var id) && EntryOf(id) is { } entry)
                        {
                            Phone.AddReview(new PhoneReview(entry.Id.ToString(CultureInfo.InvariantCulture), PracticeType.WordQuiz, at, ms, grade,
                                grade == 1 ? 1 : 0, entry.DeckId));
                        }
                    }
                    foreach (var (id, at) in learned)
                    {
                        var card = Fsrs.Schedule(Nihonjo.Core.Card.Fresh, DateTimeOffset.FromUnixTimeMilliseconds(at))[Grade.Good];
                        Phone.Upsert(id, PracticeType.Grammar, card);
                        Phone.AddReview(new PhoneReview(id, PracticeType.Grammar, at, 0, (int)Grade.Good, 0, PracticeType.GrammarDeck));
                    }
                });
                Phone.Touch();
                ForgetAll();
            }
        }
        Set("moved_to_phone_format", "1");
    }

    // ---- The course as the learner set it

    private string TodayText => Today.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

    private static string? TextOf(JsonNode? node) => node is JsonValue value && value.TryGetValue<string>(out var text) ? text : null;

    /// <summary>What the learner chose for the course: the level aimed for, the exam date or a pace of their own, and the rest.</summary>
    public CourseSettings Course() =>
        CourseSettings.Parse(Phone.Object("course_settings"))
        ?? new CourseSettings(Level, DateOnly.FromDateTime(DateTime.Today).AddYears(1), CourseSettings.DefaultReviewDays, Level,
            CoursePace.Of("steady"), false, false, false, null, null, null);

    /// <summary>
    /// Changes what the learner chose for the course. Every key the phone keeps and this PC doesn't know
    /// stays as it is. The levels now in the course get their decks, and the change counts as a change of the data.
    /// </summary>
    public void ChangeCourse(Action<JsonObject> change)
    {
        if (Phone.Object("course_settings") is not { } course) return;
        change(course);
        Phone.SetObject("course_settings", course, syncs: true);
        if (CourseSettings.Parse(course) is { } settings) EnsureCourse(settings.TargetLevel, byLearner: false);
        ForgetAll();
        Set("level", CourseLevel());
    }

    /// <summary>The plan is at this level now: what the pages call the level studied.</summary>
    public void FollowLevel(int level)
    {
        if (GetInt("level", -1) != level) Set("level", level);
    }

    /// <summary>Extra days' worth asked for today with "Study more"; a new day starts from none.</summary>
    public int ExtraBatches() =>
        Phone.Object("course_progress") is { } progress && TextOf(progress["extraDate"]) == TodayText
            ? (int)Math.Max(0, Number(progress["extraBatches"], 0))
            : 0;

    /// <summary>The day's passages: the paced number, or as many as "Study more" asked for today.</summary>
    public int ReadingGoal(int paced)
    {
        if (Phone.Object("course_progress") is not { } progress || TextOf(progress["extraDate"]) != TodayText) return paced;
        var goal = (int)Number(progress["readingGoal"], 0);
        return goal > 0 ? Math.Max(goal, paced) : paced + (int)Number(progress["extraBatches"], 0);
    }

    /// <summary>
    /// Today's plan is done and the learner wants more: one more day's worth of the level (kanji, words,
    /// grammar, a passage and a dialogue), kept the way the phone keeps it. The sentences open again too.
    /// </summary>
    public void StudyMore(int pacedReadingGoal)
    {
        var today = TodayText;
        var progress = Phone.Object("course_progress") ?? new JsonObject();
        var sameDay = TextOf(progress["extraDate"]) == today;
        var count = sameDay ? (int)Number(progress["extraBatches"], 0) + 1 : 1;
        var reads = TextOf(progress["lastReadingDate"]) == today ? (int)Number(progress["readingCountToday"], 0) : 0;
        var readingGoal = Math.Max(reads, ReadingGoal(pacedReadingGoal)) + 1;
        var dialogues = TextOf(progress["dialogueDate"]) == today ? (int)Math.Max(1, Number(progress["dialogueCountToday"], 0)) : 0;
        var dialogueGoal = sameDay && Number(progress["dialogueGoal"], 0) > 0 ? (int)Number(progress["dialogueGoal"], 0) : 1;
        progress["extraDate"] = today;
        progress["extraBatches"] = count;
        progress["readingGoal"] = readingGoal;
        progress["dialogueGoal"] = Math.Max(dialogues, dialogueGoal) + 1;
        if (TextOf(progress["sentencesDate"]) == today) progress.Remove("sentencesDate");
        Phone.SetObject("course_progress", progress, syncs: true);
    }

    // A course word with a kanji not learned yet is taught in kana (午後 as ごご). Once its kanji are
    // learned it is taught once more with them. The phone keeps both lists as "午後|ごご".

    private HashSet<string> WordList(string name)
    {
        var set = new HashSet<string>();
        if (Phone.Object("course_progress")?[name] is JsonArray list)
            foreach (var node in list)
                if (TextOf(node) is { } text) set.Add(text);
        return set;
    }

    private void AddToWordList(string name, string kanji, string kana)
    {
        var key = kanji + "|" + kana;
        var progress = Phone.Object("course_progress") ?? new JsonObject();
        if (progress[name] is not JsonArray list)
        {
            list = new JsonArray();
            progress[name] = list;
        }
        if (list.Any(node => TextOf(node) == key)) return;
        list.Add(JsonValue.Create(key));
        Phone.SetObject("course_progress", progress, syncs: true);
    }

    /// <summary>Words taught in kana so far.</summary>
    public HashSet<string> KanaTaught() => WordList("kanaTaughtWords");

    /// <summary>Of those, the words taught again with their kanji.</summary>
    public HashSet<string> KanjiRetaught() => WordList("kanjiRetaughtWords");

    /// <summary>The word was shown in kana: once its kanji are learned, it is taught again with them.</summary>
    public void MarkTaughtInKana(string kanji, string kana) => AddToWordList("kanaTaughtWords", kanji, kana);

    /// <summary>The word was taught again with its kanji: from now on it is just shown in kanji.</summary>
    public void MarkTaughtWithKanji(string kanji, string kana) => AddToWordList("kanjiRetaughtWords", kanji, kana);

    // ---- Cards
    //
    // The pages see one card per kanji and one per word. Behind them the phone keeps a card for each way
    // of practising: a kanji has a flashcard (and a writing card when the course writes), a word has its
    // lesson flashcard and, from its first quiz on, a quiz card that takes over.

    private Dictionary<CardKey, Card>? _view;
    private HashSet<string>? _unquizzed;
    private HashSet<string>? _written;
    private Dictionary<long, DeckWord>? _entryOfWord;
    private List<PhoneReview>? _reviews;
    private Dictionary<(string Key, int Type), long>? _first;

    // Kept until decks change: the word cards of every deck, and where each kanji is.
    private List<DeckWord>? _words;
    private Dictionary<long, long>? _wordOfEntry;
    private Dictionary<long, DeckWord>? _courseEntry;
    private Dictionary<string, long>? _letterDeck;

    /// <summary>Answers were saved straight to [Phone] (kana, by KanaStore): forget the cards and reviews read before.</summary>
    public void CardsChanged() => Forget();

    /// <summary>Forgets what was read: cards and reviews changed.</summary>
    private void Forget()
    {
        _view = null;
        _reviews = null;
        _first = null;
    }

    /// <summary>The account's copy took this one's place: the course carries on from where that copy is.</summary>
    private void Replaced()
    {
        ForgetAll();
        if (_dictionary == null) return;
        var level = CourseLevel();
        Set("level", level);
        EnsureCourse(level, byLearner: false);
    }

    /// <summary>A deck was made, changed or deleted: forget what was read, decks included.</summary>
    public void DecksChanged() => ForgetAll();

    /// <summary>When each kanji and word was first answered (Unix milliseconds), for the decks page's daily count.</summary>
    public Dictionary<CardKey, long> FirstAnswerTimes() => FirstAnswers();

    /// <summary>Forgets everything read, decks too: the data was replaced or a deck was made.</summary>
    private void ForgetAll()
    {
        Forget();
        _words = null;
    }

    private static bool IsKanji(string key) => key.Length == 1 && Japanese.IsKanji(key[0]);

    private void Load()
    {
        if (_words == null)
        {
            _words = Phone.Words();
            _wordOfEntry = _words.Where(w => w.WordId != null).ToDictionary(w => w.Id, w => w.WordId!.Value);
            // A word in several decks: the course's deck is the one its cards belong to.
            var courseDecks = Phone.WordDecks().Where(d => d.Name.StartsWith("JLPT ", StringComparison.Ordinal)).Select(d => d.Id).ToHashSet();
            _courseEntry = [];
            foreach (var word in _words.Where(w => w.WordId != null).OrderBy(w => courseDecks.Contains(w.DeckId) ? 0 : 1).ThenBy(w => w.Id))
                _courseEntry.TryAdd(word.WordId!.Value, word);
            var letterNames = Phone.LetterDecks().ToDictionary(d => d.Id, d => d.Name);
            _letterDeck = [];
            foreach (var (character, deckId) in Phone.Letters()
                         .OrderBy(l => letterNames.GetValueOrDefault(l.DeckId, "").StartsWith("JLPT ", StringComparison.Ordinal) ? 0 : 1).ThenBy(l => l.DeckId))
                _letterDeck.TryAdd(character, deckId);
            _view = null;
        }
        if (_view != null) return;

        var cards = Phone.Cards();
        var view = new Dictionary<CardKey, Card>();
        var written = new HashSet<string>();
        var unquizzed = new HashSet<string>();
        var entries = new Dictionary<long, DeckWord>();
        var byId = _words.ToDictionary(w => w.Id);
        // Kana cards are left to the phone for now: the PC has no kana practice yet.
        foreach (var card in cards.Where(c => c.Type == PracticeType.KanjiReading && IsKanji(c.Key)))
            view[new CardKey(ItemKind.Kanji, card.Key)] = card.Card;
        // A kanji written on the phone and not yet seen on a flashcard: it is learned, and its first flashcard is to come.
        foreach (var card in cards.Where(c => c.Type == PracticeType.KanjiWriting && IsKanji(c.Key)))
            if (view.TryAdd(new CardKey(ItemKind.Kanji, card.Key), Nihonjo.Core.Card.Fresh)) written.Add(card.Key);
        foreach (var type in new[] { PracticeType.WordQuiz, PracticeType.WordCard })
        {
            foreach (var card in cards.Where(c => c.Type == type))
            {
                if (!long.TryParse(card.Key, NumberStyles.Integer, CultureInfo.InvariantCulture, out var entry) ||
                    !_wordOfEntry!.TryGetValue(entry, out var word)) continue;
                var item = word.ToString(CultureInfo.InvariantCulture);
                if (!view.TryAdd(new CardKey(ItemKind.Word, item), card.Card)) continue;
                entries[word] = byId[entry];
                if (type == PracticeType.WordCard) unquizzed.Add(item);
            }
        }
        _view = view;
        _written = written;
        _unquizzed = unquizzed;
        _entryOfWord = entries;
    }

    /// <summary>The word as its deck writes it (the card studied, else the course's); null for a word in no deck.</summary>
    public DeckWord? DeckEntry(long wordId)
    {
        Load();
        return _entryOfWord!.GetValueOrDefault(wordId) ?? _courseEntry!.GetValueOrDefault(wordId);
    }

    /// <summary>The words of the course's deck for a level, in the deck's order, as the deck writes them.</summary>
    public List<WordBrief> CourseWords(int level)
    {
        Load();
        var deck = Phone.WordDecks().Where(d => d.Name == WordDeckName(level)).OrderBy(d => d.Id).FirstOrDefault();
        if (deck == null) return [];
        return _words!.Where(w => w.DeckId == deck.Id && w.WordId != null).OrderBy(w => w.Id)
            .Select(w => new WordBrief(w.WordId!.Value, string.IsNullOrEmpty(w.Kanji) ? null : w.Kanji, w.Kana, w.Meaning ?? ""))
            .DistinctBy(w => w.Id)
            .ToList();
    }

    /// <summary>The word's card in a deck: the one its memory cards are on, else the course's, else a new one in the level's deck.</summary>
    private DeckWord? EntryOf(long wordId)
    {
        Load();
        if (_entryOfWord!.TryGetValue(wordId, out var studied)) return studied;
        if (_courseEntry!.TryGetValue(wordId, out var entry)) return entry;
        if (_dictionary?.Brief(wordId) is not { } brief) return null;
        var deck = Phone.WordDecks().FirstOrDefault(d => d.Name == WordDeckName(Level)) ?? Phone.WordDecks().FirstOrDefault();
        if (deck == null) return null;
        var id = Phone.AddWord(deck.Id, brief.Kanji, brief.Kana, brief.Meaning, wordId);
        ForgetAll();
        Load();
        return _courseEntry!.GetValueOrDefault(wordId) ?? new DeckWord(id, deck.Id, brief.Kanji, brief.Kana, brief.Meaning, wordId);
    }

    private long LetterDeckOf(string character)
    {
        Load();
        return _letterDeck!.GetValueOrDefault(character, 0);
    }

    public Dictionary<CardKey, Card> Cards()
    {
        Load();
        return new Dictionary<CardKey, Card>(_view!);
    }

    public Card? Card(CardKey key)
    {
        Load();
        return _view!.GetValueOrDefault(key);
    }

    /// <summary>Words learned on their lesson card that were never asked in the quiz: the quiz starts them afresh.</summary>
    public HashSet<string> Unquizzed()
    {
        Load();
        return _unquizzed!;
    }

    /// <summary>Kanji written on the phone that have no flashcard yet.</summary>
    public HashSet<string> WrittenOnly()
    {
        Load();
        return _written!;
    }

    /// <summary>Kanji the learner marked as known on the phone, and those of the levels the course skips.</summary>
    public HashSet<string> KnownKanji()
    {
        var known = new HashSet<string>();
        if (Phone.Object("known_items")?["letters"] is JsonArray letters)
            foreach (var letter in letters)
                if (letter is JsonValue value && value.TryGetValue<string>(out var text)) known.Add(text);
        if (_dictionary != null && Phone.Object("course_settings") is { } course)
        {
            var start = (int)Math.Clamp(Number(course["startLevel"], 5), 1, 5);
            for (var level = 5; level > start; level--) known.UnionWith(_dictionary.KanjiOfLevel(level));
        }
        return known;
    }

    private List<PhoneReview> AllReviews() => _reviews ??= Phone.Reviews();

    private Dictionary<(string Key, int Type), long> First() => _first ??= Phone.FirstReviews();

    /// <summary>The card a review row belongs to, as the pages know it; null for kana, writing of unknown words and grammar.</summary>
    private CardKey? KeyOf(string key, int type)
    {
        if (PracticeType.IsLetter(type)) return IsKanji(key) ? new CardKey(ItemKind.Kanji, key) : null;
        if (!PracticeType.IsWord(type)) return null;
        Load();
        return long.TryParse(key, NumberStyles.Integer, CultureInfo.InvariantCulture, out var entry) && _wordOfEntry!.TryGetValue(entry, out var word)
            ? new CardKey(ItemKind.Word, word.ToString(CultureInfo.InvariantCulture))
            : null;
    }

    /// <summary>When each kanji and word was first answered, in any kind of practice.</summary>
    private Dictionary<CardKey, long> FirstAnswers()
    {
        var first = new Dictionary<CardKey, long>();
        foreach (var ((key, type), at) in First())
        {
            if (KeyOf(key, type) is not { } card) continue;
            if (!first.TryGetValue(card, out var before) || at < before) first[card] = at;
        }
        return first;
    }

    /// <summary>New cards started on a study day: the kanji or words first answered on it.</summary>
    public int StartedOn(DateOnly day, ItemKind kind)
    {
        long from = DayStart(day).ToUnixTimeMilliseconds(), to = DayEnd(day).ToUnixTimeMilliseconds();
        return FirstAnswers().Count(f => f.Key.Kind == kind && f.Value >= from && f.Value < to);
    }

    /// <summary>Words whose first quiz was today: the quiz takes on a limited number of new words a day.</summary>
    public int FirstQuizzesOn(DateOnly day)
    {
        long from = DayStart(day).ToUnixTimeMilliseconds(), to = DayEnd(day).ToUnixTimeMilliseconds();
        return First().Count(f => f.Key.Type == PracticeType.WordQuiz && f.Value >= from && f.Value < to);
    }

    /// <summary>The study day a kanji was first written on the phone; null when it never was.</summary>
    public DateOnly? FirstWritten(string kanji) =>
        First().TryGetValue((kanji, PracticeType.KanjiWriting), out var at) ? StudyDay(DateTimeOffset.FromUnixTimeMilliseconds(at)) : null;

    /// <summary>
    /// Saves an answer. [lesson]: the card was met as new in this session, so the answer goes to the word's
    /// lesson card; any other answer on a word goes to its quiz card, as the phone reviews words in the quiz.
    /// </summary>
    public void Save(CardKey key, Card card, Grade grade, TimeSpan duration, bool lesson = false)
    {
        Load();
        var now = card.LastReview ?? DateTimeOffset.Now;
        string id;
        int type;
        long deck;
        if (key.Kind == ItemKind.Kanji)
        {
            id = key.Item;
            type = PracticeType.KanjiReading;
            deck = LetterDeckOf(key.Item);
        }
        else
        {
            if (!long.TryParse(key.Item, NumberStyles.Integer, CultureInfo.InvariantCulture, out var word) || EntryOf(word) is not { } entry) return;
            id = entry.Id.ToString(CultureInfo.InvariantCulture);
            deck = entry.DeckId;
            type = lesson || !_view!.ContainsKey(key) ? PracticeType.WordCard : PracticeType.WordQuiz;
        }
        Phone.Together(() =>
        {
            Phone.Upsert(id, type, card);
            Phone.AddReview(new PhoneReview(id, type, now.ToUnixTimeMilliseconds(), (long)Math.Min(duration.TotalMilliseconds, 60_000),
                (int)grade, grade == Grade.Again ? 1 : 0, deck));
        });
        Forget();
        Phone.Touch();
    }

    // ---- History

    private static TimeSpan Time(PhoneReview review) => TimeSpan.FromMilliseconds(Math.Clamp(review.DurationMs, 0, 60_000));

    private static DateTimeOffset At(PhoneReview review) => DateTimeOffset.FromUnixTimeMilliseconds(review.At);

    /// <summary>Answers on each study day of the last [days] days, oldest first, today last.</summary>
    public List<(DateOnly Day, int Reviews, TimeSpan Time)> History(int days)
    {
        var today = Today;
        var from = DayStart(today.AddDays(-(days - 1))).ToUnixTimeMilliseconds();
        var byDay = AllReviews().Where(r => r.At >= from).GroupBy(r => StudyDay(At(r)))
            .ToDictionary(g => g.Key, g => (g.Count(), TimeSpan.FromMilliseconds(g.Sum(x => Time(x).TotalMilliseconds))));
        return Enumerable.Range(0, days).Select(i => today.AddDays(i - (days - 1)))
            .Select(d => byDay.TryGetValue(d, out var v) ? (d, v.Item1, v.Item2) : (d, 0, TimeSpan.Zero))
            .ToList();
    }

    /// <summary>The days something was studied: days with answers, and days the phone noted for tests and listening.</summary>
    private HashSet<DateOnly> StudyDays()
    {
        var days = AllReviews().Select(r => StudyDay(At(r))).ToHashSet();
        if (Phone.Array("other_study_days") is { } others)
            foreach (var other in others)
                if (other is JsonValue value && value.TryGetValue<string>(out var text) &&
                    DateOnly.TryParseExact(text, "yyyy-MM-dd", CultureInfo.InvariantCulture, DateTimeStyles.None, out var day))
                    days.Add(day);
        return days;
    }

    /// <summary>Study days in a row up to today (or yesterday, while today is still open).</summary>
    public int Streak()
    {
        var days = StudyDays();
        var day = Today;
        if (!days.Contains(day)) day = day.AddDays(-1);
        var streak = 0;
        while (days.Contains(day))
        {
            streak++;
            day = day.AddDays(-1);
        }
        return streak;
    }

    public int TotalReviews() => AllReviews().Count;

    /// <summary>Every answer since [from]: when, on what kind of card, the grade given and how long it took.</summary>
    public List<(DateTimeOffset At, ItemKind Kind, Grade Grade, TimeSpan Time)> Reviews(DateTimeOffset from)
    {
        var since = from.ToUnixTimeMilliseconds();
        return AllReviews().Where(r => r.At >= since)
            .Select(r => (At(r), PracticeType.IsLetter(r.Type) ? ItemKind.Kanji : ItemKind.Word, (Grade)Math.Clamp(r.Grade, 1, 4), Time(r)))
            .ToList();
    }

    /// <summary>How many times each card was answered "Again" since [from].</summary>
    public Dictionary<CardKey, int> Misses(DateTimeOffset from)
    {
        var since = from.ToUnixTimeMilliseconds();
        var misses = new Dictionary<CardKey, int>();
        foreach (var review in AllReviews())
        {
            if (review.At < since || review.Grade != (int)Grade.Again || KeyOf(review.Key, review.Type) is not { } key) continue;
            misses[key] = misses.GetValueOrDefault(key) + 1;
        }
        return misses;
    }

    /// <summary>A card's answers, oldest first: when and with which grade.</summary>
    public List<(DateTimeOffset At, Grade Grade)> ReviewsOf(CardKey key) => AllReviews()
        .Where(r => KeyOf(r.Key, r.Type) == key)
        .Select(r => (At(r), (Grade)Math.Clamp(r.Grade, 1, 4)))
        .ToList();

    /// <summary>The study day each card was first answered on: how the learner's kanji and words grew.</summary>
    public List<(DateOnly Day, ItemKind Kind)> Started() => FirstAnswers()
        .OrderBy(f => f.Value)
        .Select(f => (StudyDay(DateTimeOffset.FromUnixTimeMilliseconds(f.Value)), f.Key.Kind))
        .ToList();

    /// <summary>The first study day with an answer, or null before any.</summary>
    public DateOnly? FirstDay() => AllReviews().Count == 0 ? null : StudyDay(DateTimeOffset.FromUnixTimeMilliseconds(AllReviews().Min(r => r.At)));

    /// <summary>The longest run of study days in a row, ever.</summary>
    public int BestStreak()
    {
        int best = 0, run = 0;
        DateOnly? before = null;
        foreach (var day in StudyDays().OrderBy(d => d))
        {
            run = before is { } b && day.DayNumber == b.DayNumber + 1 ? run + 1 : 1;
            best = Math.Max(best, run);
            before = day;
        }
        return best;
    }

    // ---- Grammar: learned, never reviewed
    //
    // As on the phone, a point's card (keyed by the point's id) marks it learned; its next-review date is never used.

    /// <summary>The grammar points whose lesson was finished, with when.</summary>
    public Dictionary<string, DateTimeOffset> GrammarLearned()
    {
        var first = First();
        var learned = new Dictionary<string, DateTimeOffset>();
        foreach (var card in Phone.Cards().Where(c => c.Type == PracticeType.Grammar))
        {
            var at = first.TryGetValue((card.Key, PracticeType.Grammar), out var ms)
                ? DateTimeOffset.FromUnixTimeMilliseconds(ms)
                : card.Card.LastReview ?? DateTimeOffset.Now;
            learned[card.Key] = at;
        }
        return learned;
    }

    /// <summary>A point's lesson was played to the end: it is learned, and its best score is kept.</summary>
    public void GrammarDone(string id, int right, int total)
    {
        var now = DateTimeOffset.Now;
        Exec(
            """
            INSERT INTO grammar(id, learned, plays, right, total) VALUES($id, $now, 1, $right, $total)
            ON CONFLICT(id) DO UPDATE SET plays = plays + 1,
                right = CASE WHEN $right * total >= right * $total THEN $right ELSE right END,
                total = CASE WHEN $right * total >= right * $total THEN $total ELSE total END
            """,
            ("$id", id), ("$now", now.ToUnixTimeMilliseconds()), ("$right", right), ("$total", Math.Max(1, total)));

        var existing = Phone.Cards().FirstOrDefault(c => c.Type == PracticeType.Grammar && c.Key == id)?.Card;
        var grade = right >= total ? Grade.Good : Grade.Again;
        var card = Fsrs.Schedule(existing ?? Nihonjo.Core.Card.Fresh, now)[grade];
        Phone.Together(() =>
        {
            Phone.Upsert(id, PracticeType.Grammar, card);
            Phone.AddReview(new PhoneReview(id, PracticeType.Grammar, now.ToUnixTimeMilliseconds(), 0, (int)grade,
                Math.Max(0, total - right), PracticeType.GrammarDeck));
        });
        if (existing == null)
        {
            // New points started today count against the day's share on the phone too.
            var today = Today.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);
            var progress = Phone.Object("course_progress") ?? new JsonObject();
            var count = progress["grammarNewDate"] is JsonValue date && date.TryGetValue<string>(out var on) && on == today
                ? Number(progress["grammarNewCount"], 0) + 1
                : 1;
            progress["grammarNewDate"] = today;
            progress["grammarNewCount"] = count;
            Phone.SetObject("course_progress", progress);
        }
        Forget();
        Phone.Touch();
    }

    /// <summary>Grammar points first finished on a study day.</summary>
    public int GrammarOn(DateOnly day)
    {
        long from = DayStart(day).ToUnixTimeMilliseconds(), to = DayEnd(day).ToUnixTimeMilliseconds();
        return First().Count(f => f.Key.Type == PracticeType.Grammar && f.Value >= from && f.Value < to);
    }
}
