using System.Globalization;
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
    private readonly SqliteConnection _db;

    public UserStore(string file)
    {
        _db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = file }.ToString());
        _db.Open();
        Exec("""
             PRAGMA journal_mode = WAL;
             CREATE TABLE IF NOT EXISTS card(
                 kind INTEGER NOT NULL, item TEXT NOT NULL, state INTEGER NOT NULL,
                 stability REAL NOT NULL, difficulty REAL NOT NULL, interval_s INTEGER NOT NULL,
                 last_review INTEGER, reps INTEGER NOT NULL, lapses INTEGER NOT NULL,
                 started INTEGER NOT NULL, PRIMARY KEY(kind, item));
             CREATE TABLE IF NOT EXISTS review(
                 kind INTEGER NOT NULL, item TEXT NOT NULL, at INTEGER NOT NULL, grade INTEGER NOT NULL,
                 duration_ms INTEGER NOT NULL);
             CREATE INDEX IF NOT EXISTS review_at ON review(at);
             CREATE TABLE IF NOT EXISTS setting(key TEXT PRIMARY KEY, value TEXT NOT NULL);
             """);
    }

    public void Dispose() => _db.Dispose();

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
    public int Level { get => GetInt("level", 5); set => Set("level", value); }

    public int NewKanjiPerDay { get => GetInt("new_kanji", 5); set => Set("new_kanji", value); }

    public int NewWordsPerDay { get => GetInt("new_words", 10); set => Set("new_words", value); }

    /// <summary>The hour a study day starts: answers before it count for the day before.</summary>
    public int ResetHour { get => GetInt("reset_hour", 4); set => Set("reset_hour", value); }

    /// <summary>"system", "light" or "dark".</summary>
    public string Theme { get => Get("theme", "system"); set => Set("theme", value); }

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

    // ---- Cards

    private static Card Read(SqliteDataReader r) => new(
        (CardState)r.GetInt32(2), r.GetDouble(3), r.GetDouble(4), TimeSpan.FromSeconds(r.GetInt64(5)),
        r.IsDBNull(6) ? null : DateTimeOffset.FromUnixTimeMilliseconds(r.GetInt64(6)), r.GetInt32(7), r.GetInt32(8));

    public Dictionary<CardKey, Card> Cards() => Query(
            "SELECT kind, item, state, stability, difficulty, interval_s, last_review, reps, lapses FROM card",
            r => (new CardKey((ItemKind)r.GetInt32(0), r.GetString(1)), Read(r)))
        .ToDictionary(x => x.Item1, x => x.Item2);

    public Card? Card(CardKey key) => Query(
            "SELECT kind, item, state, stability, difficulty, interval_s, last_review, reps, lapses FROM card WHERE kind = $k AND item = $i",
            Read, ("$k", (int)key.Kind), ("$i", key.Item))
        .FirstOrDefault();

    /// <summary>When each card was first answered, by study day: the new cards started each day.</summary>
    public int StartedOn(DateOnly day, ItemKind kind) => Query(
        "SELECT COUNT(*) FROM card WHERE kind = $k AND started >= $from AND started < $to",
        r => r.GetInt32(0), ("$k", (int)kind), ("$from", DayStart(day).ToUnixTimeMilliseconds()), ("$to", DayEnd(day).ToUnixTimeMilliseconds())).First();

    public void Save(CardKey key, Card card, Grade grade, TimeSpan duration)
    {
        var now = card.LastReview ?? DateTimeOffset.Now;
        using var tx = _db.BeginTransaction();
        Exec("""
             INSERT INTO card(kind, item, state, stability, difficulty, interval_s, last_review, reps, lapses, started)
             VALUES($k, $i, $s, $st, $d, $iv, $lr, $reps, $lapses, $now)
             ON CONFLICT(kind, item) DO UPDATE SET state = $s, stability = $st, difficulty = $d, interval_s = $iv,
                 last_review = $lr, reps = $reps, lapses = $lapses
             """,
            ("$k", (int)key.Kind), ("$i", key.Item), ("$s", (int)card.State), ("$st", card.Stability), ("$d", card.Difficulty),
            ("$iv", (long)card.Interval.TotalSeconds), ("$lr", card.LastReview?.ToUnixTimeMilliseconds()),
            ("$reps", card.Reps), ("$lapses", card.Lapses), ("$now", now.ToUnixTimeMilliseconds()));
        Exec("INSERT INTO review(kind, item, at, grade, duration_ms) VALUES($k, $i, $at, $g, $ms)",
            ("$k", (int)key.Kind), ("$i", key.Item), ("$at", now.ToUnixTimeMilliseconds()), ("$g", (int)grade),
            ("$ms", (long)Math.Min(duration.TotalMilliseconds, 60_000)));
        tx.Commit();
    }

    // ---- History

    /// <summary>Answers on each study day of the last [days] days, oldest first, today last.</summary>
    public List<(DateOnly Day, int Reviews, TimeSpan Time)> History(int days)
    {
        var today = Today;
        var from = DayStart(today.AddDays(-(days - 1)));
        var rows = Query("SELECT at, duration_ms FROM review WHERE at >= $from",
            r => (At: DateTimeOffset.FromUnixTimeMilliseconds(r.GetInt64(0)), Ms: r.GetInt64(1)), ("$from", from.ToUnixTimeMilliseconds()));
        var byDay = rows.GroupBy(r => StudyDay(r.At)).ToDictionary(g => g.Key, g => (g.Count(), TimeSpan.FromMilliseconds(g.Sum(x => x.Ms))));
        return Enumerable.Range(0, days).Select(i => today.AddDays(i - (days - 1)))
            .Select(d => byDay.TryGetValue(d, out var v) ? (d, v.Item1, v.Item2) : (d, 0, TimeSpan.Zero))
            .ToList();
    }

    /// <summary>Study days in a row up to today (or yesterday, while today is still open).</summary>
    public int Streak()
    {
        var days = Query("SELECT at FROM review ORDER BY at DESC LIMIT 20000",
                r => StudyDay(DateTimeOffset.FromUnixTimeMilliseconds(r.GetInt64(0))))
            .ToHashSet();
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

    public int TotalReviews() => Query("SELECT COUNT(*) FROM review", r => r.GetInt32(0)).First();
}
