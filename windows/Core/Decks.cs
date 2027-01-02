using System.Text.Json.Nodes;
using System.Text.RegularExpressions;

namespace Nihonjo.Core;

public enum DeckKind { Letters, Words }

/// <summary>What a deck's item is now: never started, started and not back today, waiting for review, or well remembered.</summary>
public enum DeckState { New, Learning, Due, Done }

/// <summary>
/// One kanji (or kana) or word card of a deck. [Key] is the character or the word card's id. [Ref] is the
/// card the PC's study keeps it under (null for kana and words the dictionary does not hold), [Memory] its
/// memory card. [CanStudy] is false for kana (studied on the Kana pages) and for words typed by hand on
/// the phone, which have no dictionary entry to study from.
/// </summary>
public sealed record DeckItem(string Key, string Written, string? Reading, string Meaning, DeckState State, int Position,
    long EntryId, long? WordId, bool CanStudy, CardKey? Ref, Card? Memory);

/// <summary>A deck with every item and where it stands today.</summary>
public sealed record DeckInfo(long Id, DeckKind Kind, string Name, bool Course, bool Locked, int? Level, IReadOnlyList<DeckItem> Items)
{
    public int Size => Items.Count;
    public int New => Items.Count(i => i.State == DeckState.New);
    public int NewToStudy => Items.Count(i => i.State == DeckState.New && i.CanStudy);
    public int Due => Items.Count(i => i.State == DeckState.Due);
    public int Learning => Items.Count(i => i.State == DeckState.Learning);
    public int Done => Items.Count(i => i.State == DeckState.Done);
    public int Started => Items.Count(i => i.State != DeckState.New);
    public int NotStudiable => Items.Count(i => !i.CanStudy);
}

/// <summary>One own deck's share of today: the reviews due in it and the new cards it is allowed, ready for a session.</summary>
public sealed record DeckPart(DeckKind Kind, long DeckId, string Title, string Detail, string Glyph, IReadOnlyList<StudyItem> Items, int New, int Due)
{
    public bool Words => Kind == DeckKind.Words;
}

/// <summary>
/// The learner's decks, kanji and words, as the phone keeps them (letter_deck, vocab_deck and their
/// entries): what is in each, where each item stands, studying a deck, making, changing and deleting
/// one's own, and the day's share of the own decks (the phone's CourseManager rule).
/// </summary>
public sealed class Decks(Study study)
{
    /// <summary>New cards a day when the course paces none (the phone's usual few).</summary>
    public const int UsualNew = 4;

    private UserStore Store => study.Store;

    private PhoneStore Phone => Store.Phone;

    private static readonly Regex LevelName = new(@"^JLPT N([1-5]) (Kanji|Vocab)$", RegexOptions.Compiled);

    /// <summary>"JLPT N5 Kanji" is level 5; any other name has none.</summary>
    public static int? LevelOf(string name) => LevelName.Match(name) is { Success: true } m ? int.Parse(m.Groups[1].Value) : null;

    /// <summary>The ids of the decks the course keeps (its levels' decks and the kana decks).</summary>
    public HashSet<long> CourseIds(DeckKind kind)
    {
        var ids = new HashSet<long>();
        if (Phone.Object("course_settings") is not { } course) return ids;

        void Add(JsonNode? node)
        {
            if (node is JsonValue value && value.TryGetValue<long>(out var id)) ids.Add(id);
        }

        void Take(JsonNode? node)
        {
            if (node is JsonObject map) foreach (var (_, value) in map) Add(value);
            else if (node is JsonArray list) foreach (var value in list) Add(value);
        }

        if (kind == DeckKind.Letters)
        {
            Take(course["letterDeckIds"]);
            Take(course["kanaDeckIds"]);
        }
        else Take(course["vocabDeckIds"]);
        return ids;
    }

    private static DeckState StateOf(Card card, DateTimeOffset end) =>
        card.LastReview == null ? DeckState.New
        : card.Due is { } due && due < end ? DeckState.Due
        : card.State is CardState.Learning or CardState.Relearning ? DeckState.Learning
        : DeckState.Done;

    /// <summary>Every deck of a kind, the course's first (easiest level first), then the learner's own as the phone lists them.</summary>
    public List<DeckInfo> All(DeckKind kind)
    {
        var cards = Store.Cards();
        var today = Store.Today;
        var end = Store.DayEnd(today);
        var courseIds = CourseIds(kind);
        var current = Store.Level;
        var list = new List<DeckInfo>();

        if (kind == DeckKind.Letters)
        {
            var kana = new KanaStore(Store);
            var kanaCards = kana.CardsOf();
            var kanaStarted = kana.Started();
            var written = Store.WrittenOnly();
            var entries = Phone.Letters().GroupBy(l => l.DeckId).ToDictionary(g => g.Key, g => g.Select(l => l.Character).ToList());
            foreach (var deck in Phone.LetterDecks())
            {
                var level = LevelOf(deck.Name);
                var characters = entries.GetValueOrDefault(deck.Id) ?? [];
                if (level is { } n && characters.Count > 0)
                {
                    // A level's deck is taught in the course's order.
                    var order = study.KanjiOf(n).Select((k, i) => (k, i)).ToDictionary(x => x.k, x => x.i);
                    characters = characters.OrderBy(c => order.GetValueOrDefault(c, int.MaxValue)).ToList();
                }
                var items = characters.Select((c, i) =>
                {
                    var isKana = c.Length > 0 && c.All(Japanese.IsKana);
                    var key = isKana ? null : new CardKey(ItemKind.Kanji, c);
                    Card? memory = null;
                    DeckState state;
                    if (isKana)
                    {
                        if (kanaCards.TryGetValue(c, out var kc)) { memory = kc; state = StateOf(kc, end); }
                        else state = kanaStarted.Contains(c) ? DeckState.Done : DeckState.New;
                    }
                    else if (written.Contains(c))
                        state = Store.FirstWritten(c) is { } day && day < today ? DeckState.Due : DeckState.Learning;
                    else if (cards.TryGetValue(key!, out var card)) { memory = card; state = StateOf(card, end); }
                    else state = DeckState.New;
                    return new DeckItem(c, c, null, "", state, i, 0, null, !isKana, key, memory);
                }).ToList();
                list.Add(new DeckInfo(deck.Id, kind, deck.Name, courseIds.Contains(deck.Id) || level != null, level is { } l && l < current, level, items));
            }
        }
        else
        {
            var known = study.ReadableKanjiNow();
            var byDeck = Phone.Words().GroupBy(w => w.DeckId).ToDictionary(g => g.Key, g => g.OrderBy(w => w.Id).ToList());
            foreach (var deck in Phone.WordDecks())
            {
                var level = LevelOf(deck.Name);
                var course = courseIds.Contains(deck.Id) || level != null;
                var items = (byDeck.GetValueOrDefault(deck.Id) ?? []).Select((w, i) =>
                {
                    var meaning = string.IsNullOrWhiteSpace(w.Meaning) && w.WordId is { } id ? study.Dictionary.Brief(id)?.Meaning ?? "" : w.Meaning ?? "";
                    var written = string.IsNullOrEmpty(w.Kanji) ? null : w.Kanji;
                    var key = w.WordId is { } wid ? new CardKey(ItemKind.Word, wid.ToString(System.Globalization.CultureInfo.InvariantCulture)) : null;
                    Card? memory = null;
                    var state = DeckState.New;
                    if (key != null && cards.TryGetValue(key, out var card))
                    {
                        memory = card;
                        state = StateOf(card, end);
                        // A course word waits for its kanji: it is no review until they are learned.
                        if (state == DeckState.Due && course && written != null && written.Any(ch => Japanese.IsKanji(ch) && !known.Contains(ch.ToString())))
                            state = DeckState.Done;
                    }
                    return new DeckItem(w.Id.ToString(System.Globalization.CultureInfo.InvariantCulture), written ?? w.Kana, written != null ? w.Kana : null,
                        meaning, state, i, w.Id, w.WordId, key != null, key, memory);
                }).ToList();
                list.Add(new DeckInfo(deck.Id, kind, deck.Name, course, level is { } l && l < current, level, items));
            }
        }

        // Course decks first, the easiest level first; own decks keep the phone's order.
        return list.Select((d, i) => (d, i))
            .OrderBy(x => x.d.Course ? 0 : 1)
            .ThenByDescending(x => x.d.Course ? x.d.Level ?? 0 : 0)
            .ThenBy(x => x.i)
            .Select(x => x.d)
            .ToList();
    }

    public DeckInfo? Find(DeckKind kind, long id) => All(kind).FirstOrDefault(d => d.Id == id);

    // ---- Study

    private static int Paced(int perDay) => perDay > 0 ? perDay : UsualNew;

    /// <summary>How many new cards one press of "Learn" takes: the course's day for that kind.</summary>
    public int Batch(DeckKind kind, TodayPlan plan) =>
        Paced(plan.Course is { } course ? kind == DeckKind.Letters ? course.KanjiPerDay : course.VocabPerDay : 0);

    private StudyItem Ask(DeckItem item)
    {
        var key = item.Ref!;
        var card = item.Memory ?? Card.Fresh;
        // Learned one way and never asked in this one: it starts afresh there, as the course does.
        if (key.Kind == ItemKind.Word && Store.Unquizzed().Contains(key.Item) || key.Kind == ItemKind.Kanji && Store.WrittenOnly().Contains(key.Item))
            card = Card.Started;
        return new StudyItem(key, card, false);
    }

    /// <summary>Up to [count] cards of the deck not started, in the deck's order. A deck of a level not reached yet gives none.</summary>
    public List<StudyItem> NewItems(DeckInfo deck, int count) => deck.Locked
        ? []
        : deck.Items.Where(i => i.State == DeckState.New && i.CanStudy).Take(Math.Max(0, count))
            .Select(i => new StudyItem(i.Ref!, Card.Fresh, true)).ToList();

    /// <summary>Every card of the deck waiting for review (the day's most at the most).</summary>
    public List<StudyItem> DueItems(DeckInfo deck) => deck.Items.Where(i => i.State == DeckState.Due && i.CanStudy)
        .OrderBy(i => i.Memory?.Due).Take(Math.Max(1, Store.MostReviews)).Select(Ask).ToList();

    /// <summary>The given items practised again: cards never started are taught, the others asked (a refresher).</summary>
    public List<StudyItem> Practice(IEnumerable<DeckItem> items) => items.Where(i => i.CanStudy && i.Ref != null)
        .Select(i => i.State == DeckState.New ? new StudyItem(i.Ref!, Card.Fresh, true) : Ask(i)).ToList();

    // ---- Changing decks

    private void Changed()
    {
        Store.DecksChanged();
        Phone.Touch();
    }

    public long CreateLetters(string name, IEnumerable<string> characters)
    {
        var id = Phone.CreateLetterDeck(name.Trim(), characters);
        Changed();
        return id;
    }

    public long CreateWords(string name, IEnumerable<WordBrief> words)
    {
        var id = Phone.CreateWordDeck(name.Trim(), words.Select(w => (w.Kanji, w.Kana, (string?)w.Meaning, (long?)w.Id)));
        Changed();
        return id;
    }

    public void SaveLetters(long id, string name, IEnumerable<string> add, IEnumerable<string> remove)
    {
        Phone.Together(() =>
        {
            Phone.RenameLetterDeck(id, name.Trim());
            foreach (var c in add) Phone.AddLetter(id, c);
            foreach (var c in remove) Phone.RemoveLetter(id, c);
        });
        Changed();
    }

    public void SaveWords(long id, string name, IEnumerable<WordBrief> add, IEnumerable<long> removeEntries)
    {
        Phone.Together(() =>
        {
            Phone.RenameWordDeck(id, name.Trim());
            foreach (var w in add) Phone.AddWord(id, w.Kanji, w.Kana, w.Meaning, w.Id);
            foreach (var entry in removeEntries) Phone.RemoveWord(entry);
        });
        Changed();
    }

    /// <summary>Deletes one of the learner's own decks. The course's decks can't be deleted.</summary>
    public bool Delete(DeckInfo deck)
    {
        if (deck.Course) return false;
        if (deck.Kind == DeckKind.Letters) Phone.DeleteLetterDeck(deck.Id);
        else Phone.DeleteWordDeck(deck.Id);
        Changed();
        return true;
    }

    /// <summary>
    /// Which of the typed or pasted characters can go in a kanji deck: those the dictionary has strokes for
    /// (and a reading, for kanji), as the phone checks. Spaces and repeats are dropped.
    /// </summary>
    public (List<string> Known, List<string> Unknown) CheckLetters(string input)
    {
        var known = new List<string>();
        var unknown = new List<string>();
        var seen = new HashSet<string>();
        foreach (var rune in input.EnumerateRunes())
        {
            var text = rune.ToString();
            if (char.IsWhiteSpace(text[0]) || !seen.Add(text)) continue;
            KanjiInfo? info = null;
            try
            {
                info = study.Dictionary.Kanji(text);
            }
            catch (Exception e)
            {
                Log.Write("decks: letter check: " + e.Message);
            }
            var ok = info != null && info.Strokes.Count > 0 && (text.All(Japanese.IsKana) || info.On.Count + info.Kun.Count > 0);
            (ok ? known : unknown).Add(text);
        }
        return (known, unknown);
    }

    // ---- The own decks in the day

    /// <summary>
    /// Today's share of the learner's own decks, as the phone works it out (CourseManager): each deck
    /// offers its reviews that are due, cut to what is left of the day's reviews after the course's, and the
    /// new cards it is allowed. The new cards of all own decks together are one day's worth of the course's
    /// pace (none while reviews have piled up, more after "Study more"), counted from the cards already
    /// started today in any of them. Cards the course teaches or reviews today are not offered again, and
    /// decks named after a level not reached yet get no new cards. Cards of kana and words with no
    /// dictionary entry are left out: this app studies those elsewhere or not at all.
    /// </summary>
    public List<DeckPart> OwnToday(TodayPlan plan)
    {
        var parts = new List<DeckPart>();
        var inCourse = plan.Due.Concat(plan.NewKanji).Concat(plan.NewWords).Concat(plan.KanjiAgain ?? Array.Empty<StudyItem>()).Select(i => i.Key).ToHashSet();
        var dayShare = 1 + plan.ExtraBatches;
        var catchUp = plan.CatchUp != null;
        var dueLeft = Math.Max(0, Store.MostReviews - plan.Due.Count);
        var today = Store.Today;
        long from = Store.DayStart(today).ToUnixTimeMilliseconds(), to = Store.DayEnd(today).ToUnixTimeMilliseconds();
        var first = Store.FirstAnswerTimes();

        foreach (var kind in new[] { DeckKind.Letters, DeckKind.Words })
        {
            var own = All(kind).Where(d => !d.Course).ToList();
            if (own.Count == 0) continue;
            var perDay = Paced(plan.Course is { } course ? kind == DeckKind.Letters ? course.KanjiPerDay : course.VocabPerDay : 0) * dayShare;
            var open = own.Where(d => !d.Locked).ToList();
            var startedToday = open.Sum(d => d.Items.Count(i => i.Ref != null && first.TryGetValue(i.Ref, out var at) && at >= from && at < to));
            var budget = catchUp ? 0 : Math.Max(0, perDay - startedToday);

            var taken = new HashSet<CardKey>();
            var due = new Dictionary<long, List<StudyItem>>();
            var left = dueLeft;
            foreach (var deck in own)
            {
                var items = new List<StudyItem>();
                foreach (var item in deck.Items.Where(i => i.State == DeckState.Due && i.CanStudy && i.Ref != null).OrderBy(i => i.Memory?.Due))
                {
                    if (left <= 0) break;
                    if (inCourse.Contains(item.Ref!) || !taken.Add(item.Ref!)) continue;
                    items.Add(Ask(item));
                    left--;
                }
                due[deck.Id] = items;
            }
            var fresh = new Dictionary<long, List<StudyItem>>();
            foreach (var deck in open)
            {
                var items = new List<StudyItem>();
                foreach (var item in deck.Items.Where(i => i.State == DeckState.New && i.CanStudy && i.Ref != null))
                {
                    if (budget <= 0) break;
                    if (inCourse.Contains(item.Ref!) || !taken.Add(item.Ref!)) continue;
                    items.Add(new StudyItem(item.Ref!, Card.Fresh, true));
                    budget--;
                }
                fresh[deck.Id] = items;
            }

            foreach (var deck in own)
            {
                var reviews = due.GetValueOrDefault(deck.Id) ?? [];
                var added = fresh.GetValueOrDefault(deck.Id) ?? [];
                if (reviews.Count + added.Count == 0) continue;
                var detail = string.Join(" · ", new[]
                {
                    added.Count > 0 ? $"{added.Count} new" : null,
                    reviews.Count > 0 ? $"{reviews.Count} to review" : null,
                }.OfType<string>());
                parts.Add(new DeckPart(kind, deck.Id, deck.Name, detail, kind == DeckKind.Letters ? "字" : "語", reviews.Concat(added).ToList(), added.Count, reviews.Count));
            }
        }
        return parts;
    }
}
