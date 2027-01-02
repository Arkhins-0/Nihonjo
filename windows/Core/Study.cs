namespace Nihonjo.Core;

/// <summary>One thing to study: a card, and whether it is met for the first time (taught before it is asked).</summary>
/// <summary>WithKanji: a word first taught in kana, shown once more as a lesson now that its kanji are learned.</summary>
public sealed record StudyItem(CardKey Key, Card Card, bool IsNew, bool WithKanji = false);

/// <summary>Today's study, worked out from the cards and the settings.</summary>
public sealed record TodayPlan(
    IReadOnlyList<StudyItem> Due,
    IReadOnlyList<StudyItem> NewKanji,
    IReadOnlyList<StudyItem> NewWords,
    int DueLater,
    int KanjiLearned,
    int KanjiInLevel,
    int WordsLearned,
    int WordsInLevel,
    // The next grammar point to learn in the level, or null when every one is learned.
    GrammarPoint? NextGrammar,
    int GrammarLearned,
    int GrammarInLevel,
    int GrammarToday,
    // The course's pace, worked out the way the phone does: one level at a time, to the exam date or at a pace of one's own.
    CoursePlan? Course = null,
    // Reviews have piled up: new kanji and words wait until the pile is down.
    CatchUp? CatchUp = null,
    // New grammar points still to learn today.
    int GrammarLeft = 0,
    // Words taught in kana whose kanji are all learned now: taught once more with them.
    IReadOnlyList<StudyItem>? KanjiAgain = null,
    // Extra days' worth asked for today with "Study more".
    int ExtraBatches = 0,
    // One more day's worth can be added: the level has new material left and nothing holds it back.
    bool CanStudyMore = false,
    // Reading passages for today at the level's pace (before any "Study more").
    int ReadingGoal = 1,
    // How far each level of the course has come, easiest first.
    IReadOnlyList<CourseLevel>? Levels = null,
    // The course starts with kana and some were never started: the phone teaches nothing else until they are.
    bool KanaStage = false)
{
    public int Total => Due.Count + NewKanji.Count + NewWords.Count;
}

/// <summary>How a card reads on a list: the kanji or word, its reading and a short meaning.</summary>
public sealed record CardFace(string Written, string? Reading, string Meaning);

/// <summary>
/// One kanji or word on the Memory page. Now is the chance, in percent, that it is remembered today;
/// Month is what is left of that a month from now with no more reviews. Band: 0 strong, 1 good,
/// 2 fading, 3 weak, by the month figure.
/// </summary>
public sealed record MemoryItem(CardKey Key, Card Card, CardFace Face, int Now, int Month, int Band, DateTimeOffset? Due);

/// <summary>One card due on a day of the Reviews ahead page.</summary>
public sealed record DueCard(CardKey Key, Card Card, CardFace Face, DateTimeOffset Due);

/// <summary>A kanji or word that keeps being answered "Again".</summary>
public sealed record TroubleSpot(CardKey Key, Card Card, CardFace Face, int Misses);

/// <summary>
/// Plans the day the way the phone's course does, in short: reviews that are due, then a few new kanji
/// in the course's order, then new words of the level whose kanji are all learned already. A word with a
/// kanji not learned yet waits, so every word is met with kanji the learner can read. Grammar is learned
/// point by point and never reviewed.
/// </summary>
public sealed class Study(Dictionary dictionary, Course course, UserStore store)
{
    public Dictionary Dictionary { get; } = dictionary;
    public Course Course { get; } = course;
    public UserStore Store { get; } = Attached(store, dictionary);

    private static UserStore Attached(UserStore store, Dictionary dictionary)
    {
        store.Attach(dictionary);
        return store;
    }

    /// <summary>The quiz takes on this many words a day that were learned on their lesson card (the phone's FirstQuizzesPerDay).</summary>
    public const int FirstQuizzesPerDay = 40;

    /// <summary>
    /// The card a review starts from. A word learned on its lesson card and never asked in the quiz, and a
    /// kanji written on the phone and never seen on a flashcard, start afresh there, without the first
    /// step a minute away: they were learned already.
    /// </summary>
    private StudyItem Review(CardKey key, Card card) =>
        key.Kind == ItemKind.Word && Store.Unquizzed().Contains(key.Item) || key.Kind == ItemKind.Kanji && Store.WrittenOnly().Contains(key.Item)
            ? new StudyItem(key, Card.Started, false)
            : new StudyItem(key, card, false);

    /// <summary>Kanji the learner can read: those with a card, those marked as known and those of skipped levels.</summary>
    private HashSet<string> ReadableKanji(Dictionary<CardKey, Card> cards)
    {
        var readable = cards.Keys.Where(k => k.Kind == ItemKind.Kanji).Select(k => k.Item).ToHashSet();
        readable.UnionWith(Store.KnownKanji());
        return readable;
    }

    /// <summary>The days ahead the Memory page looks: what is left a month from now.</summary>
    /// <summary>
    /// The kanji the learner has started, for course text: a word with any other kanji is written in
    /// kana. Null when the setting says every word shows in its kanji.
    /// </summary>
    public HashSet<char>? MetKanji() => Store.ReadingMode == "always"
        ? null
        : ReadableKanji(Store.Cards()).Where(k => k.Length > 0).Select(k => k[0]).ToHashSet();

    /// <summary>The kanji the learner can read now (started, marked known, or of a skipped level): what course sentences and reading passages are measured against.</summary>
    public HashSet<string> ReadableKanjiNow() => ReadableKanji(Store.Cards());

    public const int MemoryHorizonDays = 30;

    /// <summary>A trouble spot is a card answered "Again" this many times in the last TroubleDays days.</summary>
    public const int TroubleDays = 30;
    public const int MinMisses = 3;

    private readonly Dictionary<CardKey, CardFace> _faces = [];

    /// <summary>Words waiting for a kanji come back with it, at most this many a day ("Now with its kanji").</summary>
    public const int KanjiAgainPerDay = 10;

    /// <summary>A kanji is taught ahead of its theme when it is the last one missing in this many learned words.</summary>
    public const int MinWordsOpened = 2;

    /// <summary>Passages left from levels already learned come on top of the day's, this many a day.</summary>
    public const int ReadingCatchUpPerDay = 2;

    /// <summary>New cards a day once the course has none left to pace: the phone's usual few.</summary>
    private const int UsualNew = 4;

    private ReadingCourse? _reading;

    /// <summary>The course's reading passages: what is read, and which kanji open the next one.</summary>
    public ReadingCourse Reading => _reading ??= new ReadingCourse(this);

    /// <summary>
    /// Days in a row as the phone counts them: a rest day between two study days does not break the run,
    /// and a day of reading, listening or a test counts. Every page shows this one number.
    /// </summary>
    public int Streak()
    {
        try
        {
            return StudyRecord.Of(this).Streak;
        }
        catch (Exception e)
        {
            Log.Write("streak: " + e.Message);
            return Store.Streak();
        }
    }

    /// <summary>The kanji of a level in the order the course teaches them.</summary>
    public List<string> KanjiOf(int level)
    {
        var order = Course.KanjiOrder(level);
        return order.Count > 0 ? order : Dictionary.KanjiOfLevel(level);
    }

    private static bool Unmet(string? written, HashSet<string> known) =>
        written != null && written.Any(c => Japanese.IsKanji(c) && !known.Contains(c.ToString()));

    /// <summary>
    /// A word as a lesson and the quiz show it now: in kana while any kanji of it isn't learned yet
    /// (午後 as ごご), the way the phone teaches the course's words.
    /// </summary>
    public WordBrief? StudyWord(long id)
    {
        var word = Word(id);
        return word?.Kanji != null && Unmet(word.Kanji, ReadableKanjiNow()) ? word with { Kanji = null } : word;
    }

    public TodayPlan Plan()
    {
        var today = Store.Today;
        var end = Store.DayEnd(today);
        var cards = Store.Cards();
        var course = Store.Course();

        var learnedKanji = cards.Keys.Where(k => k.Kind == ItemKind.Kanji).Select(k => k.Item).ToHashSet();
        var learnedWords = cards.Keys.Where(k => k.Kind == ItemKind.Word).Select(k => k.Item).ToHashSet();
        var known = ReadableKanji(cards);
        var unquizzed = Store.Unquizzed();
        var grammarLearned = Store.GrammarLearned();

        // How far each level of the course has come.
        var levels = course.Levels.Select(l =>
        {
            var kanji = KanjiOf(l);
            var words = DeckWords(l);
            var points = Course.Grammar(l);
            var (read, passages) = Reading.Counts(l);
            return new CourseLevel(l, kanji.Count(learnedKanji.Contains), kanji.Count,
                words.Count(w => learnedWords.Contains(w.Id.ToString())), words.Count,
                points.Count(p => grammarLearned.ContainsKey(p.Id)), points.Count, Math.Min(read, passages), passages);
        }).ToList();

        // The level learned today is the first with anything not started, its passages included. What was
        // started today still counts towards it, so the level and the pace hold through the day.
        var kanjiToday = Store.StartedOn(today, ItemKind.Kanji);
        var wordsToday = Store.StartedOn(today, ItemKind.Word);
        var grammarToday = Store.GrammarOn(today);
        var todayLevel = levels.FirstOrDefault(l => l.Unfinished)?.Level;
        var remaining = levels.Select(l =>
        {
            var on = l.Level == todayLevel;
            return new LevelWork(l.Level,
                l.KanjiTotal - l.KanjiLearned + (on ? kanjiToday : 0),
                l.VocabTotal - l.VocabLearned + (on ? wordsToday : 0),
                l.GrammarTotal - l.GrammarLearned + (on ? grammarToday : 0),
                l.ReadingTotal - l.ReadingDone);
        }).ToList();
        var plan = course.Pace is { } pace
            ? CoursePlanner.PlanOwnPace(course, pace, remaining, today)
            : CoursePlanner.Plan(course, remaining, today);
        var level = plan.CurrentLevel;
        Store.FollowLevel(level);
        var current = levels.First(l => l.Level == level);

        // Each "Study more" today adds one more day's worth on top of the plan.
        var extra = Store.ExtraBatches();
        var dayShare = 1 + extra;

        // A word with a kanji not learned yet is no review until every kanji of it is: the phone teaches
        // such a word in kana and keeps it out of the quiz, so it must not pile up here either.
        bool Waits(CardKey key) => key.Kind == ItemKind.Word && Unmet(Face(key).Written, known);

        var dueNow = cards.Where(c => c.Value.Due is { } due && due < end && !Waits(c.Key)).OrderBy(c => c.Value.Due).ToList();
        // Words coming to the quiz for the first time have a pace of their own, the oldest first.
        var firstQuizzes = Math.Max(0, FirstQuizzesPerDay * dayShare - Store.FirstQuizzesOn(today));
        var dueAll = new List<StudyItem>();
        foreach (var (key, card) in dueNow)
        {
            if (key.Kind == ItemKind.Word && unquizzed.Contains(key.Item))
            {
                if (firstQuizzes <= 0) continue;
                firstQuizzes--;
            }
            dueAll.Add(Review(key, card));
        }
        // A kanji written on the phone comes to its first flashcard from the day after: asking for it
        // straight after writing it tests nothing.
        foreach (var kanji in Store.WrittenOnly())
            if (Store.FirstWritten(kanji) is { } day && day < today)
                dueAll.Add(new StudyItem(new CardKey(ItemKind.Kanji, kanji), Card.Started, false));
        // The rest wait for tomorrow, so a day away never becomes a wall.
        var due = dueAll.Take(Math.Max(1, Store.MostReviews)).ToList();

        // Nothing new on exam day and after it, nor while the kana stage runs.
        var kanaStage = new KanaStore(Store).InStage();
        var holdNew = plan.ExamReached || kanaStage;
        // Reviews before new cards: when reviews have piled up (back after days away, or a pace too fast
        // to keep), new cards wait until the pile is down. Grammar is never reviewed, so it adds none.
        var resumesBelow = CoursePlanner.CatchUpAt(plan.KanjiPerDay * (course.Writes ? 2 : 1) + plan.VocabPerDay);
        var catchUp = !holdNew && dueNow.Count >= resumesBelow;
        var hold = holdNew || catchUp;
        static int Paced(int perDay) => perDay > 0 ? perDay : UsualNew;

        // New kanji, from the level learned now. First those that open a reading passage, then those that
        // are the last kanji missing in several words learned in kana (the one that opens the most first),
        // then the rest in the order of their themes.
        var order = KanjiOf(level);
        var fresh = order.Where(k => !learnedKanji.Contains(k)).ToList();
        var met = known.Where(k => k.Length == 1).Select(k => k[0]).ToHashSet();
        var first = Reading.KanjiFirst(level, met).Where(fresh.Contains).ToList();
        var opens = CoursePlanner.WordsOpenedBy(
            learnedWords.Select(id => Face(new CardKey(ItemKind.Word, id)).Written).Where(w => Unmet(w, known)), known);
        int Opened(string kanji) => kanji.Length == 1 ? opens.GetValueOrDefault(kanji[0]) : 0;
        var openers = fresh.Where(k => !first.Contains(k) && Opened(k) >= MinWordsOpened).OrderByDescending(Opened).ToList();
        var taken = first.Concat(openers).ToHashSet();
        var kanjiBudget = hold ? 0 : Paced(plan.KanjiPerDay) * dayShare;
        var newKanji = first.Concat(openers).Concat(fresh.Where(k => !taken.Contains(k)))
            .Take(Math.Max(0, kanjiBudget - kanjiToday))
            .Select(k => new StudyItem(new CardKey(ItemKind.Kanji, k), Card.Fresh, true))
            .ToList();

        // New words follow the kanji. First the words the kanji open (all their kanji learned or new today,
        // those with the newest kanji first), then words written in kana only, then the rest: those are
        // taught in kana until their kanji are learned, then taught once more with them.
        var readable = known.Concat(newKanji.Select(k => k.Key.Item)).ToHashSet();
        var place = new Dictionary<char, int>();
        for (var i = 0; i < order.Count; i++)
            if (order[i].Length == 1) place.TryAdd(order[i][0], i);
        var deck = DeckWords(level);
        int Rank(WordBrief w) => w.Kanji == null || !w.Kanji.Any(Japanese.IsKanji) ? 1 : Unmet(w.Kanji, readable) ? 2 : 0;
        int Newest(WordBrief w) => Rank(w) == 0 ? w.Kanji!.Where(Japanese.IsKanji).Max(c => place.GetValueOrDefault(c, -1)) : -1;
        var wordBudget = hold ? 0 : Paced(plan.VocabPerDay) * dayShare;
        var newWords = deck
            .Where(w => !learnedWords.Contains(w.Id.ToString()))
            .OrderBy(Rank).ThenByDescending(Newest)
            .Take(Math.Max(0, wordBudget - wordsToday))
            .Select(w => new StudyItem(new CardKey(ItemKind.Word, w.Id.ToString()), Card.Fresh, true))
            .ToList();

        // Words first learned in kana whose kanji are all learned now come back without waiting for their
        // next review: taught once more with their kanji, and from then on shown in kanji.
        var kanaTaught = Store.KanaTaught();
        var again = new List<StudyItem>();
        if (kanaTaught.Count > 0)
        {
            var retaught = Store.KanjiRetaught();
            foreach (var word in deck)
            {
                if (again.Count >= KanjiAgainPerDay) break;
                if (word.Kanji == null || Unmet(word.Kanji, known)) continue;
                var name = word.Kanji + "|" + word.Kana;
                if (!kanaTaught.Contains(name) || retaught.Contains(name)) continue;
                var key = new CardKey(ItemKind.Word, word.Id.ToString());
                if (cards.TryGetValue(key, out var card)) again.Add(new StudyItem(key, card, false, WithKanji: true));
            }
        }

        var grammar = Course.Grammar(level);
        var grammarLeftInLevel = current.GrammarTotal - current.GrammarLearned;
        var grammarLeft = hold ? 0 : Math.Clamp(plan.GrammarPerDay * dayShare - grammarToday, 0, grammarLeftInLevel);

        // What one more "Study more" would add: a day of the level, as far as it still has new material.
        var moreKanji = Math.Max(0, Math.Min(plan.KanjiPerDay, current.KanjiTotal - current.KanjiLearned));
        var moreWords = Math.Max(0, Math.Min(plan.VocabPerDay, current.VocabTotal - current.VocabLearned));
        var moreGrammar = Math.Max(0, Math.Min(plan.GrammarPerDay, grammarLeftInLevel - Math.Max(0, plan.GrammarPerDay * dayShare - grammarToday)));

        // Reading keeps pace with the level; passages left from levels already learned come on top.
        var backlog = levels.Where(l => l.Level > level).Sum(l => Math.Max(0, l.ReadingTotal - l.ReadingDone));
        var readingGoal = Math.Max(1, Math.Min(plan.ReadingPerDay + Math.Min(ReadingCatchUpPerDay, backlog), course.MaxReading ?? int.MaxValue));

        return new TodayPlan(
            due, newKanji, newWords,
            DueLater: dueAll.Count - due.Count,
            KanjiLearned: current.KanjiLearned,
            KanjiInLevel: current.KanjiTotal,
            WordsLearned: current.VocabLearned,
            WordsInLevel: current.VocabTotal,
            NextGrammar: grammar.FirstOrDefault(p => !grammarLearned.ContainsKey(p.Id)),
            GrammarLearned: current.GrammarLearned,
            GrammarInLevel: current.GrammarTotal,
            GrammarToday: grammarToday,
            Course: plan,
            CatchUp: catchUp ? new CatchUp(dueNow.Count, resumesBelow) : null,
            GrammarLeft: grammarLeft,
            KanjiAgain: again,
            ExtraBatches: extra,
            CanStudyMore: !hold && moreKanji + moreWords + moreGrammar > 0,
            ReadingGoal: readingGoal,
            Levels: levels,
            KanaStage: kanaStage);
    }

    /// <summary>How a card reads on a list. Kept once read, as lists ask for the same cards again and again.</summary>
    /// <summary>The words of a level's course deck: the learner's own deck (the same one as on the phone), else the dictionary's list.</summary>
    public List<WordBrief> DeckWords(int level)
    {
        var own = Store.CourseWords(level);
        return own.Count > 0 ? own : Dictionary.DeckWords(level);
    }

    /// <summary>
    /// A word for study, as its deck writes it: the deck's own kanji, kana and meaning, as the phone shows
    /// a card. A word in no deck is as the dictionary has it.
    /// </summary>
    public WordBrief? Word(long id)
    {
        var brief = Dictionary.Brief(id);
        if (Store.DeckEntry(id) is not { } entry) return brief;
        return new WordBrief(id, string.IsNullOrEmpty(entry.Kanji) ? null : entry.Kanji, entry.Kana,
            string.IsNullOrWhiteSpace(entry.Meaning) ? brief?.Meaning ?? "" : entry.Meaning!);
    }

    public CardFace Face(CardKey key)
    {
        if (_faces.TryGetValue(key, out var face)) return face;
        if (key.Kind == ItemKind.Kanji)
        {
            var info = Dictionary.Kanji(key.Item);
            var reading = info?.Kun.FirstOrDefault() ?? info?.On.FirstOrDefault();
            face = new CardFace(key.Item, reading, string.Join(", ", info?.Meanings.Take(3) ?? []));
        }
        else
        {
            var brief = long.TryParse(key.Item, out var id) ? Word(id) : null;
            face = brief == null
                ? new CardFace("?", null, "No longer in the dictionary")
                : new CardFace(brief.Kanji ?? brief.Kana, brief.Kanji != null ? brief.Kana : null, brief.Meaning);
        }
        _faces[key] = face;
        return face;
    }

    /// <summary>Reviews due on each of the next [days] study days, today first (anything overdue counts as today).</summary>
    public List<int> Forecast(int days)
    {
        var today = Store.Today;
        var counts = new int[days];
        foreach (var card in Store.Cards().Values)
        {
            if (card.Due is not { } due) continue;
            var offset = Math.Max(0, Store.StudyDay(due).DayNumber - today.DayNumber);
            if (offset < days) counts[offset]++;
        }
        return counts.ToList();
    }

    /// <summary>The cards due on each study day from today on, the soonest first in a day. Anything overdue is today's.</summary>
    public Dictionary<DateOnly, List<DueCard>> DueByDay()
    {
        var today = Store.Today;
        var days = new Dictionary<DateOnly, List<DueCard>>();
        foreach (var (key, card) in Store.Cards())
        {
            if (card.Due is not { } due) continue;
            var day = Store.StudyDay(due);
            if (day < today) day = today;
            if (!days.TryGetValue(day, out var list)) days[day] = list = [];
            list.Add(new DueCard(key, card, Face(key), due));
        }
        foreach (var list in days.Values) list.Sort((a, b) => a.Due.CompareTo(b.Due));
        return days;
    }

    /// <summary>0 strong (90 % or more), 1 good (75 to 89), 2 fading (50 to 74), 3 weak (under 50).</summary>
    public static int Band(int percent) => percent >= 90 ? 0 : percent >= 75 ? 1 : percent >= 50 ? 2 : 3;

    public static readonly (string Label, string Detail)[] Bands =
    [
        ("Strong", "90 % or more"),
        ("Good", "75 to 89 %"),
        ("Fading", "50 to 74 %"),
        ("Weak", "under 50 %"),
    ];

    /// <summary>How many cards are in each memory band a month from now: strong, good, fading, weak.</summary>
    public (int Strong, int Good, int Fading, int Weak) Memory()
    {
        var later = DateTimeOffset.Now.AddDays(MemoryHorizonDays);
        var counts = new int[4];
        foreach (var card in Store.Cards().Values)
        {
            if (Fsrs.Retrievability(card, later) is not { } r) continue;
            counts[Band((int)Math.Round(r * 100))]++;
        }
        return (counts[0], counts[1], counts[2], counts[3]);
    }

    /// <summary>Every kanji and word studied, with how well it is held today and in a month; the weakest first.</summary>
    public List<MemoryItem> MemoryItems()
    {
        var now = DateTimeOffset.Now;
        var later = now.AddDays(MemoryHorizonDays);
        var items = new List<MemoryItem>();
        foreach (var (key, card) in Store.Cards())
        {
            if (Fsrs.Retrievability(card, now) is not { } today || Fsrs.Retrievability(card, later) is not { } month) continue;
            var percent = (int)Math.Round(month * 100);
            items.Add(new MemoryItem(key, card, Face(key), (int)Math.Round(today * 100), percent, Band(percent), card.Due));
        }
        return items.OrderBy(i => i.Month).ThenBy(i => i.Now).ToList();
    }

    /// <summary>
    /// The forgetting curve: the average chance (0 to 1) that the kanji, and the words, are still
    /// remembered on each of the next 30 days with no more reviews, today first. A kind with no cards is missing.
    /// </summary>
    public Dictionary<ItemKind, List<double>> Curve()
    {
        var now = DateTimeOffset.Now;
        var result = new Dictionary<ItemKind, List<double>>();
        foreach (var group in Store.Cards().Where(c => c.Value.LastReview != null && c.Value.Stability > 0).GroupBy(c => c.Key.Kind))
        {
            var cards = group.Select(c => c.Value).ToList();
            result[group.Key] = Enumerable.Range(0, MemoryHorizonDays + 1)
                .Select(day => cards.Average(c => Fsrs.Retrievability(c, now.AddDays(day)) ?? 0))
                .ToList();
        }
        return result;
    }

    /// <summary>The cards answered "Again" at least MinMisses times in the last TroubleDays days, the most missed first.</summary>
    public List<TroubleSpot> TroubleSpots()
    {
        var cards = Store.Cards();
        return Store.Misses(DateTimeOffset.Now.AddDays(-TroubleDays))
            .Where(m => m.Value >= MinMisses && cards.ContainsKey(m.Key))
            .OrderByDescending(m => m.Value)
            .Select(m => new TroubleSpot(m.Key, cards[m.Key], Face(m.Key), m.Value))
            .ToList();
    }

    /// <summary>The weakest cards, to review ahead of their day: up to [most], the least held in a month first.</summary>
    public List<StudyItem> Weakest(int most = 40) =>
        MemoryItems().Take(most).Select(i => Review(i.Key, i.Card)).ToList();

    // ---- Charts

    private List<(int Level, HashSet<string> Kanji, HashSet<string> Words, List<string> Grammar)>? _levelSets;

    /// <summary>What each level holds, N5 first: its kanji, its deck's words and its grammar points. Read once.</summary>
    private List<(int Level, HashSet<string> Kanji, HashSet<string> Words, List<string> Grammar)> LevelSets()
    {
        if (_levelSets != null) return _levelSets;
        var sets = new List<(int Level, HashSet<string> Kanji, HashSet<string> Words, List<string> Grammar)>();
        for (var level = 5; level >= 1; level--)
        {
            var order = Course.KanjiOrder(level);
            if (order.Count == 0) order = Dictionary.KanjiOfLevel(level);
            var words = DeckWords(level).Select(w => w.Id.ToString()).ToHashSet();
            var grammar = Course.Grammar(level).Select(p => p.Id).ToList();
            sets.Add((level, order.ToHashSet(), words, grammar));
        }
        _levelSets = sets;
        return sets;
    }

    /// <summary>How much of each level is started (kanji, words) or learned (grammar), N5 first.</summary>
    public List<LevelProgress> Levels()
    {
        var cards = Store.Cards();
        var kanji = cards.Keys.Where(k => k.Kind == ItemKind.Kanji).Select(k => k.Item).ToHashSet();
        var words = cards.Keys.Where(k => k.Kind == ItemKind.Word).Select(k => k.Item).ToHashSet();
        var learned = Store.GrammarLearned();
        return LevelSets().Select(s => new LevelProgress(
            s.Level,
            s.Kanji.Count(kanji.Contains), s.Kanji.Count,
            s.Words.Count(words.Contains), s.Words.Count,
            s.Grammar.Count(learned.ContainsKey), s.Grammar.Count)).ToList();
    }

    /// <summary>The size of each part in the whole course (every level), so parts of very different sizes can share a chart as a share of their own.</summary>
    public Dictionary<ChartPart, int> CourseTotals()
    {
        var sets = LevelSets();
        return new Dictionary<ChartPart, int>
        {
            [ChartPart.Kanji] = sets.Sum(s => s.Kanji.Count),
            [ChartPart.Words] = sets.Sum(s => s.Words.Count),
            [ChartPart.Grammar] = sets.Sum(s => s.Grammar.Count),
        };
    }

    /// <summary>Every kanji and word studied, with what is left of it a month from now in percent: the Memory charts' dots and averages.</summary>
    public List<(ItemKind Kind, int Month)> MemoryScores()
    {
        var later = DateTimeOffset.Now.AddDays(MemoryHorizonDays);
        var list = new List<(ItemKind Kind, int Month)>();
        foreach (var (key, card) in Store.Cards())
        {
            if (Fsrs.Retrievability(card, later) is not { } month) continue;
            list.Add((key.Kind, (int)Math.Round(month * 100)));
        }
        return list;
    }

    /// <summary>
    /// The whole record day by day, by study day, so any range can be cut from it: answers, right answers,
    /// study time, items first met and reviews due. Days with nothing on them are missing from the maps.
    /// </summary>
    public ChartTimeline Timeline()
    {
        var today = Store.Today;
        var reviews = new Dictionary<DateOnly, int>();
        var right = new Dictionary<DateOnly, int>();
        var millis = new Dictionary<DateOnly, long>();
        foreach (var r in Store.Reviews(DateTimeOffset.FromUnixTimeMilliseconds(0)))
        {
            var day = Store.StudyDay(r.At);
            reviews[day] = reviews.GetValueOrDefault(day) + 1;
            if (r.Grade != Grade.Again) right[day] = right.GetValueOrDefault(day) + 1;
            millis[day] = millis.GetValueOrDefault(day) + (long)r.Time.TotalMilliseconds;
        }

        var started = new Dictionary<ChartPart, Dictionary<DateOnly, int>>
        {
            [ChartPart.Kanji] = new(),
            [ChartPart.Words] = new(),
            [ChartPart.Grammar] = new(),
        };
        foreach (var (day, kind) in Store.Started())
        {
            var perDay = started[kind == ItemKind.Kanji ? ChartPart.Kanji : ChartPart.Words];
            perDay[day] = perDay.GetValueOrDefault(day) + 1;
        }
        foreach (var at in Store.GrammarLearned().Values)
        {
            var day = Store.StudyDay(at);
            var perDay = started[ChartPart.Grammar];
            perDay[day] = perDay.GetValueOrDefault(day) + 1;
        }

        var due = new Dictionary<ChartPart, Dictionary<DateOnly, int>>
        {
            [ChartPart.Kanji] = new(),
            [ChartPart.Words] = new(),
            [ChartPart.Grammar] = new(),
        };
        var lastDue = today;
        foreach (var (key, card) in Store.Cards())
        {
            if (card.Due is not { } at) continue;
            var day = Store.StudyDay(at);
            if (day < today) day = today;
            var perDay = due[key.Kind == ItemKind.Kanji ? ChartPart.Kanji : ChartPart.Words];
            perDay[day] = perDay.GetValueOrDefault(day) + 1;
            if (day > lastDue) lastDue = day;
        }

        DateOnly? first = reviews.Count == 0 ? null : reviews.Keys.Min();
        return new ChartTimeline(today, first, lastDue, reviews, right, millis, started, due);
    }
}

/// <summary>The kinds of card the charts tell apart. Grammar is learned, never reviewed, so it has no memory.</summary>
public enum ChartPart { Kanji, Words, Grammar }

/// <summary>How much of one level is done: kanji and words started, grammar points learned, each of the level's total.</summary>
public sealed record LevelProgress(int Level, int KanjiDone, int KanjiTotal, int WordsDone, int WordsTotal, int GrammarDone, int GrammarTotal);

/// <summary>
/// The whole record for the charts, kept per study day so any range can be cut from it. Days with nothing
/// on them are missing from the maps. Due counts are from today on, anything overdue counting as today.
/// </summary>
public sealed record ChartTimeline(
    DateOnly Today,
    DateOnly? FirstDay,
    DateOnly LastDueDay,
    Dictionary<DateOnly, int> Reviews,
    Dictionary<DateOnly, int> Right,
    Dictionary<DateOnly, long> Millis,
    Dictionary<ChartPart, Dictionary<DateOnly, int>> Started,
    Dictionary<ChartPart, Dictionary<DateOnly, int>> Due);
