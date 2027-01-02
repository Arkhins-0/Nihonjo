using System.Globalization;
using System.IO.Compression;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using Microsoft.Data.Sqlite;

namespace Nihonjo.Core;

/// <summary>The kinds of card the phone app keeps, as it numbers them (SrsPracticeType in the Kotlin app).</summary>
public static class PracticeType
{
    public const int KanjiWriting = 0;
    public const int KanjiReading = 1;
    public const int WordCard = 10;
    public const int WordQuiz = 11;
    public const int WordWriting = 12;
    public const int Grammar = 20;

    /// <summary>Review history needs a deck; grammar has none (GrammarReviewManager.GRAMMAR_DECK_ID).</summary>
    public const long GrammarDeck = -20;

    public static bool IsLetter(int type) => type is KanjiWriting or KanjiReading;

    public static bool IsWord(int type) => type is WordCard or WordQuiz or WordWriting;
}

/// <summary>A card as the phone app stores it: its key (a character, a word card's id, a grammar point's id) and kind.</summary>
public sealed record PhoneCard(string Key, int Type, Card Card);

/// <summary>One answer in the review history.</summary>
public sealed record PhoneReview(string Key, int Type, long At, long DurationMs, int Grade, int Mistakes, long DeckId);

public sealed record PhoneDeck(long Id, string Name, long Position);

/// <summary>A word card of a deck. Its id is the key of its memory cards; WordId is the dictionary's.</summary>
public sealed record DeckWord(long Id, long DeckId, string? Kanji, string Kana, string? Meaning, long? WordId);

public sealed record SavedText(string Text, long At, string Translation, string AnnotatedJson);

/// <summary>What a backup says about itself: the three values the account compares copies by.</summary>
public sealed record DataInfo(string DataId, long DataVersion, long? DataTimestamp)
{
    public JsonObject ToJson() => new()
    {
        ["dataId"] = DataId,
        ["dataVersion"] = DataVersion,
        ["dataTimestamp"] = DataTimestamp,
    };

    public static DataInfo? Parse(string? json)
    {
        if (string.IsNullOrWhiteSpace(json)) return null;
        try
        {
            if (JsonNode.Parse(json) is not JsonObject o) return null;
            var id = o["dataId"]?.GetValue<string>();
            if (string.IsNullOrEmpty(id)) return null;
            return new DataInfo(id, o["dataVersion"]?.GetValue<long>() ?? 0, o["dataTimestamp"] is JsonValue t ? t.GetValue<long>() : null);
        }
        catch (Exception)
        {
            return null;
        }
    }
}

public sealed class BackupException(string message) : Exception(message);

/// <summary>
/// The learner's data in the phone app's own format, so the account's copy is the same file on every
/// device: the user database (decks, memory cards, review history, texts read) at the phone's schema
/// version, and the synced settings as a flat JSON file. A backup is both of them in one zip.
///
/// Everything the PC does not use yet (decks made by hand, writing cards, test results, settings of
/// screens it lacks) is kept exactly as it came, so a sync from here never loses what the phone saved.
/// </summary>
public sealed class PhoneStore : IDisposable
{
    /// <summary>The user database's schema version (PRAGMA user_version in UserData.sq). Never raise it by hand.</summary>
    public const long Version = 12;

    private const string InfoEntry = "backup_info.json";
    private const string SettingsEntry = "user_preferences.json";
    private const string DatabaseEntry = "database.sqlite";
    private const string IdKey = "local_data_id";
    private const string TimestampKey = "local_data_timestamp";

    // The tables as UserData.sq creates them.
    private const string Schema = """
        CREATE TABLE IF NOT EXISTS letter_deck (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            name TEXT NOT NULL,
            position INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS letter_deck_entry (
            character TEXT NOT NULL,
            deck_id INTEGER NOT NULL,
            PRIMARY KEY(character, deck_id),
            FOREIGN KEY(deck_id) REFERENCES letter_deck(id) ON UPDATE NO ACTION ON DELETE CASCADE
        );
        CREATE TABLE IF NOT EXISTS vocab_deck (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            title TEXT NOT NULL,
            position INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS vocab_deck_entry (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            deck_id INTEGER NOT NULL,
            kanji_reading TEXT,
            kana_reading TEXT NOT NULL,
            meaning TEXT,
            word_id INTEGER,
            FOREIGN KEY(deck_id) REFERENCES vocab_deck(id) ON UPDATE NO ACTION ON DELETE CASCADE
        );
        CREATE TABLE IF NOT EXISTS fsrs_card (
            key TEXT NOT NULL,
            practice_type INTEGER NOT NULL,
            status INTEGER NOT NULL,
            stability REAL NOT NULL,
            difficulty REAL NOT NULL,
            lapses INTEGER NOT NULL,
            repeats INTEGER NOT NULL,
            last_review INTEGER NOT NULL,
            interval INTEGER NOT NULL,
            PRIMARY KEY(key, practice_type)
        );
        CREATE TABLE IF NOT EXISTS review_history(
            key TEXT NOT NULL,
            practice_type INTEGER NOT NULL,
            timestamp INTEGER NOT NULL,
            duration INTEGER NOT NULL,
            grade INTEGER NOT NULL,
            mistakes INTEGER NOT NULL,
            deck_id INTEGER NOT NULL,
            PRIMARY KEY(key, practice_type, timestamp)
        );
        CREATE TABLE IF NOT EXISTS text_analysis (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            text TEXT NOT NULL,
            timestamp INTEGER NOT NULL,
            translation TEXT NOT NULL,
            annotatedTextJson TEXT NOT NULL
        );
        """;

    private static readonly string[] Tables =
        ["letter_deck", "letter_deck_entry", "vocab_deck", "vocab_deck_entry", "fsrs_card", "review_history", "text_analysis"];

    private readonly string _folder;
    private SqliteConnection _db = null!;
    private JsonObject _settings = new();

    /// <summary>The data changed in a way the account should hear about: the local timestamp moved.</summary>
    public event Action? Touched;

    /// <summary>The whole store was replaced (a download or a merge): anything read from it before is stale.</summary>
    public event Action? Replaced;

    public string DatabaseFile => Path.Combine(_folder, "user_data.sqlite");

    private string SettingsFile => Path.Combine(_folder, "user_preferences.json");

    public PhoneStore(string folder)
    {
        _folder = folder;
        Directory.CreateDirectory(folder);
        Open();
        LoadSettings();
    }

    public void Dispose() => _db.Dispose();

    private void Open()
    {
        // Not pooled, so closing really lets go of the file: it is zipped and swapped while closed.
        _db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = DatabaseFile, Pooling = false }.ToString());
        _db.Open();
        Exec("PRAGMA journal_mode = DELETE");
        Exec("PRAGMA foreign_keys = ON");
        var version = Query("PRAGMA user_version", r => r.GetInt64(0)).First();
        if (version == 0)
        {
            Exec(Schema);
            Exec($"PRAGMA user_version = {Version}");
        }
        else if (version != Version)
        {
            throw new BackupException($"The study data on this PC is version {version}; this app reads version {Version}.");
        }
    }

    // ---- SQL

    private void Exec(string sql, params (string, object?)[] args)
    {
        using var command = _db.CreateCommand();
        command.CommandText = sql;
        foreach (var (name, value) in args) command.Parameters.AddWithValue(name, value ?? DBNull.Value);
        command.ExecuteNonQuery();
    }

    private List<T> Query<T>(string sql, Func<SqliteDataReader, T> row, params (string, object?)[] args) => Query(_db, sql, row, args);

    private static List<T> Query<T>(SqliteConnection db, string sql, Func<SqliteDataReader, T> row, params (string, object?)[] args)
    {
        using var command = db.CreateCommand();
        command.CommandText = sql;
        foreach (var (name, value) in args) command.Parameters.AddWithValue(name, value ?? DBNull.Value);
        using var reader = command.ExecuteReader();
        var list = new List<T>();
        while (reader.Read()) list.Add(row(reader));
        return list;
    }

    /// <summary>Several writes as one: all of them, or none.</summary>
    public void Together(Action writes)
    {
        using var transaction = _db.BeginTransaction();
        writes();
        transaction.Commit();
    }

    // ---- Memory cards

    private static Card ReadCard(SqliteDataReader r, int from) => new(
        (CardState)r.GetInt32(from), r.GetDouble(from + 1), r.GetDouble(from + 2),
        TimeSpan.FromMilliseconds(r.GetInt64(from + 6)), DateTimeOffset.FromUnixTimeMilliseconds(r.GetInt64(from + 5)),
        r.GetInt32(from + 4), r.GetInt32(from + 3));

    public List<PhoneCard> Cards() => Query(
        "SELECT key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval FROM fsrs_card",
        r => new PhoneCard(r.GetString(0), r.GetInt32(1), ReadCard(r, 2)));

    /// <summary>Saves a card that has been answered at least once (the phone keeps no card before its first answer).</summary>
    public void Upsert(string key, int type, Card card)
    {
        if (card.LastReview is not { } last) return;
        Exec("""
             INSERT OR REPLACE INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
             VALUES($k, $t, $s, $st, $d, $l, $r, $lr, $i)
             """,
            ("$k", key), ("$t", type), ("$s", (int)card.State), ("$st", card.Stability), ("$d", card.Difficulty),
            ("$l", card.Lapses), ("$r", card.Reps), ("$lr", last.ToUnixTimeMilliseconds()), ("$i", (long)card.Interval.TotalMilliseconds));
    }

    // ---- Review history

    public void AddReview(PhoneReview review) => Exec(
        """
        INSERT OR REPLACE INTO review_history(key, practice_type, timestamp, duration, grade, mistakes, deck_id)
        VALUES($k, $t, $at, $d, $g, $m, $deck)
        """,
        ("$k", review.Key), ("$t", review.Type), ("$at", review.At), ("$d", review.DurationMs), ("$g", review.Grade),
        ("$m", review.Mistakes), ("$deck", review.DeckId));

    private void AddReviewIfMissing(PhoneReview review) => Exec(
        """
        INSERT OR IGNORE INTO review_history(key, practice_type, timestamp, duration, grade, mistakes, deck_id)
        VALUES($k, $t, $at, $d, $g, $m, $deck)
        """,
        ("$k", review.Key), ("$t", review.Type), ("$at", review.At), ("$d", review.DurationMs), ("$g", review.Grade),
        ("$m", review.Mistakes), ("$deck", review.DeckId));

    public List<PhoneReview> Reviews(long fromMs = 0) => Query(
        "SELECT key, practice_type, timestamp, duration, grade, mistakes, deck_id FROM review_history WHERE timestamp >= $from ORDER BY timestamp",
        r => new PhoneReview(r.GetString(0), r.GetInt32(1), r.GetInt64(2), r.GetInt64(3), r.GetInt32(4), r.GetInt32(5), r.GetInt64(6)),
        ("$from", fromMs));

    /// <summary>When each card was first answered.</summary>
    public Dictionary<(string Key, int Type), long> FirstReviews() => Query(
            "SELECT key, practice_type, MIN(timestamp) FROM review_history GROUP BY key, practice_type",
            r => (r.GetString(0), r.GetInt32(1), r.GetInt64(2)))
        .ToDictionary(x => (x.Item1, x.Item2), x => x.Item3);

    // ---- Decks

    public List<PhoneDeck> LetterDecks() => Query("SELECT id, name, position FROM letter_deck ORDER BY position DESC, id",
        r => new PhoneDeck(r.GetInt64(0), r.GetString(1), r.GetInt64(2)));

    public List<(string Character, long DeckId)> Letters() => Query("SELECT character, deck_id FROM letter_deck_entry",
        r => (r.GetString(0), r.GetInt64(1)));

    public List<PhoneDeck> WordDecks() => Query("SELECT id, title, position FROM vocab_deck ORDER BY position DESC, id",
        r => new PhoneDeck(r.GetInt64(0), r.GetString(1), r.GetInt64(2)));

    public List<DeckWord> Words() => Query("SELECT id, deck_id, kanji_reading, kana_reading, meaning, word_id FROM vocab_deck_entry",
        r => new DeckWord(r.GetInt64(0), r.GetInt64(1), r.IsDBNull(2) ? null : r.GetString(2), r.GetString(3),
            r.IsDBNull(4) ? null : r.GetString(4), r.IsDBNull(5) ? null : r.GetInt64(5)));

    private long LastId() => Query("SELECT last_insert_rowid()", r => r.GetInt64(0)).First();

    /// <summary>A new kanji (or kana) deck at the top of the list, holding [characters]. Gives its id.</summary>
    public long CreateLetterDeck(string name, IEnumerable<string> characters)
    {
        long id = 0;
        Together(() =>
        {
            var top = Query("SELECT COALESCE(MAX(position), 0) FROM letter_deck", r => r.GetInt64(0)).First();
            Exec("INSERT INTO letter_deck(name, position) VALUES($n, $p)", ("$n", name), ("$p", top + 1));
            id = LastId();
            foreach (var character in characters.Distinct())
                Exec("INSERT OR IGNORE INTO letter_deck_entry(character, deck_id) VALUES($c, $d)", ("$c", character), ("$d", id));
        });
        return id;
    }

    /// <summary>A new word deck at the top of the list. Gives its id.</summary>
    public long CreateWordDeck(string title, IEnumerable<(string? Kanji, string Kana, string? Meaning, long? WordId)> words)
    {
        long id = 0;
        Together(() =>
        {
            var top = Query("SELECT COALESCE(MAX(position), 0) FROM vocab_deck", r => r.GetInt64(0)).First();
            Exec("INSERT INTO vocab_deck(title, position) VALUES($n, $p)", ("$n", title), ("$p", top + 1));
            id = LastId();
            foreach (var word in words) AddWord(id, word.Kanji, word.Kana, word.Meaning, word.WordId);
        });
        return id;
    }

    public long AddWord(long deckId, string? kanji, string kana, string? meaning, long? wordId)
    {
        Exec("INSERT INTO vocab_deck_entry(deck_id, kanji_reading, kana_reading, meaning, word_id) VALUES($d, $kj, $kn, $m, $w)",
            ("$d", deckId), ("$kj", kanji), ("$kn", kana), ("$m", meaning), ("$w", wordId));
        return LastId();
    }

    public void RenameLetterDeck(long id, string name) => Exec("UPDATE letter_deck SET name = $n WHERE id = $d", ("$n", name), ("$d", id));

    public void RenameWordDeck(long id, string title) => Exec("UPDATE vocab_deck SET title = $n WHERE id = $d", ("$n", title), ("$d", id));

    public void AddLetter(long deckId, string character) =>
        Exec("INSERT OR IGNORE INTO letter_deck_entry(character, deck_id) VALUES($c, $d)", ("$c", character), ("$d", deckId));

    public void RemoveLetter(long deckId, string character) =>
        Exec("DELETE FROM letter_deck_entry WHERE deck_id = $d AND character = $c", ("$d", deckId), ("$c", character));

    /// <summary>Removes a word card from its deck. Its memory cards and history stay, as on the phone.</summary>
    public void RemoveWord(long entryId) => Exec("DELETE FROM vocab_deck_entry WHERE id = $i", ("$i", entryId));

    /// <summary>Deletes a kanji deck and its entries. Memory cards and history stay, as on the phone.</summary>
    public void DeleteLetterDeck(long id) => Together(() =>
    {
        Exec("DELETE FROM letter_deck_entry WHERE deck_id = $d", ("$d", id));
        Exec("DELETE FROM letter_deck WHERE id = $d", ("$d", id));
    });

    /// <summary>Deletes a word deck and its cards. Memory cards and history stay, as on the phone.</summary>
    public void DeleteWordDeck(long id) => Together(() =>
    {
        Exec("DELETE FROM vocab_deck_entry WHERE deck_id = $d", ("$d", id));
        Exec("DELETE FROM vocab_deck WHERE id = $d", ("$d", id));
    });

    public List<SavedText> Texts() => Query("SELECT text, timestamp, translation, annotatedTextJson FROM text_analysis",
        r => new SavedText(r.GetString(0), r.GetInt64(1), r.GetString(2), r.GetString(3)));

    public void AddText(string text, long at, string translation, string annotatedJson) => Exec(
        "INSERT INTO text_analysis(text, timestamp, translation, annotatedTextJson) VALUES($t, $at, $tr, $j)",
        ("$t", text), ("$at", at), ("$tr", translation), ("$j", annotatedJson));

    public void DeleteText(string text, long at) => Exec(
        "DELETE FROM text_analysis WHERE text = $t AND timestamp = $at", ("$t", text), ("$at", at));

    // ---- Settings (the phone's preferences that travel with a backup)

    private void LoadSettings()
    {
        _settings = new JsonObject();
        if (File.Exists(SettingsFile))
        {
            try
            {
                if (JsonNode.Parse(File.ReadAllText(SettingsFile)) is JsonObject read) _settings = read;
            }
            catch (Exception e)
            {
                Log.Write($"settings: could not read {SettingsFile}: {e.Message}");
            }
        }
        // A copy's identity: made once, kept for good. The timestamp stays empty until something is
        // studied, so a PC that has nothing yet takes the account's copy instead of replacing it.
        if (Text(IdKey) is not { Length: > 0 })
        {
            _settings[IdKey] = Guid.NewGuid().ToString();
            SaveSettings();
        }
    }

    private void SaveSettings()
    {
        var temp = SettingsFile + ".new";
        File.WriteAllText(temp, _settings.ToJsonString(), new UTF8Encoding(false));
        File.Move(temp, SettingsFile, true);
    }

    public bool Has(string key) => _settings[key] != null;

    public string? Text(string key)
    {
        if (_settings[key] is not JsonValue value) return null;
        return value.TryGetValue<string>(out var text) ? text : value.ToJsonString();
    }

    public long? Number(string key) =>
        _settings[key] is JsonValue value && value.TryGetValue<long>(out var number) ? number : null;

    public bool? Flag(string key) =>
        _settings[key] is JsonValue value && value.TryGetValue<bool>(out var flag) ? flag : null;

    /// <summary>A setting kept as JSON in a string (course settings, course progress...), parsed; null when unset or unreadable.</summary>
    public JsonObject? Object(string key)
    {
        try
        {
            return Text(key) is { } text ? JsonNode.Parse(text) as JsonObject : null;
        }
        catch (JsonException)
        {
            return null;
        }
    }

    public JsonArray? Array(string key)
    {
        try
        {
            return Text(key) is { } text ? JsonNode.Parse(text) as JsonArray : null;
        }
        catch (JsonException)
        {
            return null;
        }
    }

    /// <summary>
    /// Sets a setting; null clears it (an unset setting is at its default on every device).
    /// [syncs]: the phone counts a change of this setting as a change of the data, so the account hears of it.
    /// </summary>
    public void Set(string key, JsonNode? value, bool syncs = false)
    {
        if (value == null) _settings.Remove(key);
        else _settings[key] = value;
        SaveSettings();
        if (syncs) Touch();
    }

    public void SetObject(string key, JsonNode value, bool syncs = false) => Set(key, value.ToJsonString(), syncs);

    // ---- What this copy is

    public DataInfo Info => new(Text(IdKey)!, Version, Number(TimestampKey));

    /// <summary>Marks the data as changed now. Everything studied and every synced setting calls this.</summary>
    public void Touch()
    {
        _settings[TimestampKey] = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
        SaveSettings();
        Touched?.Invoke();
    }

    /// <summary>True when nothing was ever studied or set here: such a copy is never sent to the account.</summary>
    public bool IsUntouched => Number(TimestampKey) == null;

    // ---- Backups

    /// <summary>Writes the whole store to a backup zip, as the phone app does.</summary>
    public void Export(string zipFile)
    {
        _db.Close();
        try
        {
            if (File.Exists(zipFile)) File.Delete(zipFile);
            using var zip = ZipFile.Open(zipFile, ZipArchiveMode.Create);
            var info = new JsonObject
            {
                ["databaseVersion"] = Version,
                ["backupCreateTimestamp"] = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
                ["userDatabaseFileName"] = DatabaseEntry,
            };
            WriteEntry(zip, InfoEntry, info.ToJsonString());
            WriteEntry(zip, SettingsEntry, _settings.ToJsonString());
            zip.CreateEntryFromFile(DatabaseFile, DatabaseEntry, CompressionLevel.Optimal);
        }
        finally
        {
            Open();
        }
    }

    private static void WriteEntry(ZipArchive zip, string name, string text)
    {
        using var stream = zip.CreateEntry(name, CompressionLevel.Optimal).Open();
        var bytes = new UTF8Encoding(false).GetBytes(text);
        stream.Write(bytes, 0, bytes.Length);
    }

    private static string ReadEntry(ZipArchive zip, string name)
    {
        var entry = zip.GetEntry(name) ?? throw new BackupException($"The backup has no {name}.");
        using var reader = new StreamReader(entry.Open(), Encoding.UTF8);
        return reader.ReadToEnd();
    }

    /// <summary>
    /// Replaces everything here with a backup. The backup's database is unpacked beside the live one and
    /// checked first (a real SQLite file, this app's schema version, every table, no damage); only then are
    /// the files swapped, the database before the settings. What was here is kept once, as "before" files.
    /// </summary>
    public void Import(string zipFile)
    {
        var staged = DatabaseFile + ".incoming";
        JsonObject settings;
        using (var zip = ZipFile.OpenRead(zipFile))
        {
            if (JsonNode.Parse(ReadEntry(zip, InfoEntry)) is not JsonObject info) throw new BackupException("The backup's description can't be read.");
            var version = info["databaseVersion"]?.GetValue<long>() ?? 0;
            if (version > Version)
                throw new BackupException("This backup was made by a newer version of Nihonjo. Update Nihonjo on this PC, then sync again.");
            if (version < Version)
                throw new BackupException("This backup was made by an older version of Nihonjo. Open Nihonjo on your phone, update it and sync there once, then sync here again.");
            var name = info["userDatabaseFileName"]?.GetValue<string>() ?? DatabaseEntry;
            settings = JsonNode.Parse(ReadEntry(zip, SettingsEntry)) as JsonObject ?? throw new BackupException("The backup's settings can't be read.");
            var entry = zip.GetEntry(name) ?? throw new BackupException("The backup has no database.");
            if (File.Exists(staged)) File.Delete(staged);
            entry.ExtractToFile(staged);
        }

        try
        {
            Check(staged);
        }
        catch
        {
            File.Delete(staged);
            throw;
        }

        _db.Close();
        try
        {
            var before = DatabaseFile + ".before";
            if (File.Exists(DatabaseFile)) File.Move(DatabaseFile, before, true);
            foreach (var extra in new[] { "-wal", "-shm", "-journal" })
                if (File.Exists(DatabaseFile + extra)) File.Delete(DatabaseFile + extra);
            File.Move(staged, DatabaseFile, true);
            if (File.Exists(SettingsFile)) File.Copy(SettingsFile, SettingsFile + ".before", true);
        }
        finally
        {
            Open();
        }

        // Settings the backup doesn't hold were at their default there, so they are not kept from here.
        // The copy's identity comes with it; a backup without one gets a new one, as on the phone.
        if (settings[IdKey] is not JsonValue) settings[IdKey] = Guid.NewGuid().ToString();
        if (settings[TimestampKey] is not JsonValue) settings[TimestampKey] = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
        _settings = settings;
        SaveSettings();
        Replaced?.Invoke();
    }

    /// <summary>Refuses a file that is not a sound user database of this app's version.</summary>
    private static void Check(string file)
    {
        var header = new byte[16];
        using (var stream = File.OpenRead(file))
        {
            if (stream.Read(header, 0, 16) != 16 || Encoding.ASCII.GetString(header, 0, 15) != "SQLite format 3")
                throw new BackupException("The backup's database is not a database file.");
        }
        using var db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file, Pooling = false }.ToString());
        db.Open();
        var version = Query(db, "PRAGMA user_version", r => r.GetInt64(0)).First();
        if (version != Version) throw new BackupException($"The backup's database is version {version}; this app reads version {Version}.");
        var tables = Query(db, "SELECT name FROM sqlite_master WHERE type = 'table'", r => r.GetString(0)).ToHashSet();
        foreach (var table in Tables)
            if (!tables.Contains(table)) throw new BackupException($"The backup's database has no {table} table.");
        var sound = Query(db, "PRAGMA integrity_check", r => r.GetString(0)).FirstOrDefault();
        if (sound != "ok") throw new BackupException("The backup's database is damaged.");
    }

    /// <summary>Puts back what [Import] replaced last, if it is still there. Used when a merge fails half-way.</summary>
    public bool Restore()
    {
        var before = DatabaseFile + ".before";
        if (!File.Exists(before)) return false;
        _db.Close();
        try
        {
            File.Move(before, DatabaseFile, true);
            if (File.Exists(SettingsFile + ".before")) File.Move(SettingsFile + ".before", SettingsFile, true);
        }
        finally
        {
            Open();
        }
        LoadSettings();
        Replaced?.Invoke();
        return true;
    }

    // ---- "Keep both": joining this PC's copy with the account's

    /// <summary>Everything a merge joins, read before the account's copy replaces this one.</summary>
    public sealed record Snapshot(
        List<PhoneDeck> LetterDecks,
        List<(string Character, long DeckId)> Letters,
        List<PhoneDeck> WordDecks,
        List<DeckWord> Words,
        List<PhoneCard> Cards,
        List<PhoneReview> Reviews,
        List<SavedText> Texts,
        JsonObject Settings);

    public Snapshot Read() => new(LetterDecks(), Letters(), WordDecks(), Words(), Cards(), Reviews(), Texts(), (JsonObject)_settings.DeepClone());

    /// <summary>
    /// Joins [mine] (this PC's data from before) into what is here now (the account's copy), the way the
    /// phone's "Keep both" does: decks with the same name become one deck holding the cards of both, every
    /// review from each side is kept, and each card keeps the memory of its latest review. Reading scores,
    /// test results, mix-ups, saved sentences, study days and kanji marked as known are joined; other
    /// settings stay as the account has them.
    /// </summary>
    public void Merge(Snapshot mine)
    {
        var letterIds = new Dictionary<long, long>();
        var wordIds = new Dictionary<long, long>();
        Together(() =>
        {
            var letterByName = new Dictionary<string, long>();
            foreach (var deck in LetterDecks()) letterByName.TryAdd(deck.Name, deck.Id);
            foreach (var deck in mine.LetterDecks)
            {
                if (!letterByName.TryGetValue(deck.Name, out var id))
                {
                    Exec("INSERT INTO letter_deck(name) VALUES($n)", ("$n", deck.Name));
                    id = LastId();
                    letterByName[deck.Name] = id;
                }
                letterIds[deck.Id] = id;
            }
            foreach (var (character, deckId) in mine.Letters)
                if (letterIds.TryGetValue(deckId, out var id))
                    Exec("INSERT OR IGNORE INTO letter_deck_entry(character, deck_id) VALUES($c, $d)", ("$c", character), ("$d", id));

            var wordByTitle = new Dictionary<string, long>();
            foreach (var deck in WordDecks()) wordByTitle.TryAdd(deck.Name, deck.Id);
            foreach (var deck in mine.WordDecks)
            {
                if (!wordByTitle.TryGetValue(deck.Name, out var id))
                {
                    Exec("INSERT INTO vocab_deck(title) VALUES($n)", ("$n", deck.Name));
                    id = LastId();
                    wordByTitle[deck.Name] = id;
                }
                wordIds[deck.Id] = id;
            }
            // A word card is added only when the deck doesn't hold that word yet. The cards of this PC get
            // new ids in the joined deck, so its memory cards and reviews are moved to those ids.
            var held = new Dictionary<(long, string?, string, long?), long>();
            foreach (var word in Words()) held.TryAdd((word.DeckId, word.Kanji, word.Kana, word.WordId), word.Id);
            var cardIds = new Dictionary<long, long>();
            foreach (var word in mine.Words)
            {
                if (!wordIds.TryGetValue(word.DeckId, out var deckId)) continue;
                var key = (deckId, word.Kanji, word.Kana, word.WordId);
                if (!held.TryGetValue(key, out var id))
                {
                    id = AddWord(deckId, word.Kanji, word.Kana, word.Meaning, word.WordId);
                    held[key] = id;
                }
                cardIds[word.Id] = id;
            }

            string KeyHere(string key, int type) =>
                PracticeType.IsWord(type) && long.TryParse(key, NumberStyles.Integer, CultureInfo.InvariantCulture, out var card) &&
                cardIds.TryGetValue(card, out var now)
                    ? now.ToString(CultureInfo.InvariantCulture)
                    : key;

            foreach (var review in mine.Reviews)
            {
                var deckId = PracticeType.IsLetter(review.Type) ? letterIds.GetValueOrDefault(review.DeckId, review.DeckId)
                    : PracticeType.IsWord(review.Type) ? wordIds.GetValueOrDefault(review.DeckId, review.DeckId)
                    : review.DeckId;
                AddReviewIfMissing(review with { Key = KeyHere(review.Key, review.Type), DeckId = deckId });
            }

            var account = Cards().ToDictionary(c => (c.Key, c.Type), c => c.Card);
            foreach (var card in mine.Cards)
            {
                var key = KeyHere(card.Key, card.Type);
                if (!account.TryGetValue((key, card.Type), out var other) || card.Card.LastReview > other.LastReview)
                    Upsert(key, card.Type, card.Card);
            }

            var texts = Texts().Select(t => (t.Text, t.At)).ToHashSet();
            foreach (var text in mine.Texts)
                if (texts.Add((text.Text, text.At)))
                    Exec("INSERT INTO text_analysis(text, timestamp, translation, annotatedTextJson) VALUES($t, $at, $tr, $j)",
                        ("$t", text.Text), ("$at", text.At), ("$tr", text.Translation), ("$j", text.AnnotatedJson));
        });

        MergeSettings(mine.Settings, letterIds, wordIds);
        SaveSettings();
        Replaced?.Invoke();
    }

    private static JsonObject? Parsed(JsonObject settings, string key)
    {
        try
        {
            return settings[key] is JsonValue value && value.TryGetValue<string>(out var text) ? JsonNode.Parse(text) as JsonObject : null;
        }
        catch (JsonException)
        {
            return null;
        }
    }

    private static JsonArray? ParsedList(JsonObject settings, string key)
    {
        try
        {
            return settings[key] is JsonValue value && value.TryGetValue<string>(out var text) ? JsonNode.Parse(text) as JsonArray : null;
        }
        catch (JsonException)
        {
            return null;
        }
    }

    private static IEnumerable<string> Strings(JsonNode? list) =>
        list is JsonArray array ? array.Select(n => n?.GetValue<string>()).OfType<string>() : [];

    private static JsonArray Union(JsonNode? a, JsonNode? b) =>
        new(Strings(a).Concat(Strings(b)).Distinct().Select(s => (JsonNode)JsonValue.Create(s)!).ToArray());

    private static long Long(JsonNode? node) => node is JsonValue value && value.TryGetValue<long>(out var number) ? number : 0;

    private void MergeSettings(JsonObject mine, Dictionary<long, long> letterIds, Dictionary<long, long> wordIds)
    {
        // A course only on this PC comes along, pointing at its decks' ids in the joined data.
        if (Object("course_settings") == null && Parsed(mine, "course_settings") is { } course)
        {
            void Remap(string name, Dictionary<long, long> ids)
            {
                if (course[name] is not JsonObject map) return;
                foreach (var (level, id) in map.ToList()) map[level] = ids.GetValueOrDefault(Long(id), Long(id));
            }

            Remap("letterDeckIds", letterIds);
            Remap("vocabDeckIds", wordIds);
            if (course["kanaDeckIds"] is JsonArray kana)
                course["kanaDeckIds"] = new JsonArray(kana.Select(id => (JsonNode)JsonValue.Create(letterIds.GetValueOrDefault(Long(id), Long(id)))).ToArray());
            _settings["course_settings"] = course.ToJsonString();
        }

        if (Parsed(mine, "course_progress") is { } myProgress)
        {
            var progress = Object("course_progress") ?? new JsonObject();
            var scores = progress["readingScores"] as JsonObject ?? new JsonObject();
            if (myProgress["readingScores"] is JsonObject myScores)
                foreach (var (id, score) in myScores)
                    scores[id] = Math.Max(Long(score), Long(scores[id]));
            progress["readingScores"] = scores.DeepClone();
            foreach (var name in new[] { "kanaTaughtWords", "kanjiRetaughtWords", "listeningDone" })
                progress[name] = Union(progress[name], myProgress[name]);
            _settings["course_progress"] = progress.ToJsonString();
        }

        if (Parsed(mine, "exam_history") is { } myExams && myExams["attempts"] is JsonArray myAttempts)
        {
            var exams = Object("exam_history") ?? new JsonObject();
            var all = (exams["attempts"] as JsonArray ?? []).Concat(myAttempts).OfType<JsonObject>()
                .GroupBy(a => (Long(a["finishedAt"]), a["title"]?.GetValue<string>() ?? ""))
                .Select(g => g.First())
                .OrderByDescending(a => Long(a["finishedAt"]))
                .Take(50)
                .Select(a => a.DeepClone())
                .ToArray();
            _settings["exam_history"] = new JsonObject { ["attempts"] = new JsonArray(all) }.ToJsonString();
        }

        if (Parsed(mine, "confusion_notes") is { } myNotes && myNotes["entries"] is JsonArray myEntries)
        {
            // One note per mix-up: the point, what was picked and what was right. The phone works this key
            // out and never saves it, so it is built here the same way.
            static string NoteKey(JsonObject note)
            {
                static string Part(JsonNode? node) => node is JsonValue value && value.TryGetValue<string>(out var text) ? text : "";
                return Part(note["pointId"]) + "|" + Part(note["picked"]) + "|" + Part(note["answer"]);
            }
            var notes = new Dictionary<string, JsonObject>();
            foreach (var entry in (Object("confusion_notes")?["entries"] as JsonArray ?? []).OfType<JsonObject>())
                notes[NoteKey(entry)] = (JsonObject)entry.DeepClone();
            foreach (var entry in myEntries.OfType<JsonObject>())
            {
                var key = NoteKey(entry);
                if (notes.TryGetValue(key, out var theirs))
                {
                    theirs["count"] = Math.Max(Long(theirs["count"]), Long(entry["count"]));
                    theirs["lastAt"] = Math.Max(Long(theirs["lastAt"]), Long(entry["lastAt"]));
                }
                else
                {
                    notes[key] = (JsonObject)entry.DeepClone();
                }
            }
            var sorted = notes.Values.OrderByDescending(n => Long(n["lastAt"])).Select(n => (JsonNode)n).ToArray();
            _settings["confusion_notes"] = new JsonObject { ["entries"] = new JsonArray(sorted) }.ToJsonString();
        }

        if (Parsed(mine, "reader_sentences") is { } myBook && myBook["byWord"] is JsonObject myWords)
        {
            var book = Object("reader_sentences") ?? new JsonObject();
            var words = book["byWord"] as JsonObject ?? new JsonObject();
            foreach (var (word, saved) in myWords)
                if (words[word] == null || Long(saved?["savedAt"]) > Long(words[word]?["savedAt"]))
                    words[word] = saved?.DeepClone();
            _settings["reader_sentences"] = new JsonObject { ["byWord"] = words.DeepClone() }.ToJsonString();
        }

        if (ParsedList(mine, "other_study_days") is { } myDays)
        {
            var days = Strings(Array("other_study_days")).Concat(Strings(myDays)).Distinct().OrderBy(d => d, StringComparer.Ordinal).TakeLast(800);
            _settings["other_study_days"] = new JsonArray(days.Select(d => (JsonNode)JsonValue.Create(d)!).ToArray()).ToJsonString();
        }

        // Kanji marked as known on either side. Words marked as known are kept by card id, which a merge
        // renumbers, so those stay as the account has them.
        if (Parsed(mine, "known_items") is { } myKnown)
        {
            var known = Object("known_items") ?? new JsonObject();
            known["letters"] = Union(known["letters"], myKnown["letters"]);
            _settings["known_items"] = known.ToJsonString();
        }
    }
}
