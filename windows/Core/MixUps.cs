using System.Text.Json.Nodes;

namespace Nihonjo.Core;

/// <summary>
/// One mix-up: Picked was chosen where Answer belonged, in a question on grammar point PointId. The same
/// mix-up again adds to Count and keeps the newest sentence and reasons. The phone app's shape (ConfusionNotes).
/// </summary>
public sealed record Confusion(
    string PointId,
    int LevelNumber,
    string Picked,
    string Answer,
    string Sentence,
    string? Reason,
    string? Why,
    int Count,
    long LastAt)
{
    /// <summary>What makes two mix-ups the same one.</summary>
    public string Key => $"{PointId}|{Picked}|{Answer}";
}

/// <summary>
/// The confusion notebook: the wrong choices the learner picks in grammar questions, with their reasons. It is the
/// phone's preference "confusion_notes" ({"entries": [...]}), kept in the phone's format and synced with the account.
/// Entries this code does not know keep whatever fields they have.
/// </summary>
public sealed class MixUpNotebook(PhoneStore phone)
{
    private const string PreferenceKey = "confusion_notes";
    private const int MaxEntries = 150;

    private JsonArray Raw() => phone.Object(PreferenceKey)?["entries"] as JsonArray ?? [];

    private static string S(JsonNode? node) => node is JsonValue v && v.TryGetValue<string>(out var s) ? s : "";

    private static long L(JsonNode? node) =>
        node is JsonValue v && v.TryGetValue<long>(out var n) ? n : node is JsonValue d && d.TryGetValue<double>(out var f) ? (long)f : 0;

    private static Confusion Read(JsonObject e) => new(
        S(e["pointId"]), (int)L(e["levelNumber"]), S(e["picked"]), S(e["answer"]), S(e["sentence"]),
        e["reason"] is { } r ? S(r) : null, e["why"] is { } w ? S(w) : null, (int)Math.Max(1, e["count"] == null ? 1 : L(e["count"])), L(e["lastAt"]));

    /// <summary>Most repeated first, then the latest.</summary>
    public List<Confusion> Entries() => Raw().OfType<JsonObject>().Select(Read)
        .OrderByDescending(c => c.Count).ThenByDescending(c => c.LastAt).ToList();

    public int Count => Raw().OfType<JsonObject>().Count();

    private void Save(IEnumerable<JsonObject> entries)
    {
        var all = phone.Object(PreferenceKey) ?? new JsonObject();
        all["entries"] = new JsonArray(entries.Select(e => e.DeepClone()).ToArray());
        phone.SetObject(PreferenceKey, all, syncs: true);
    }

    /// <summary>A wrong pick: [picked] was chosen where [answer] belonged. Nothing happens for a right pick or a blank one.</summary>
    public void Record(string pointId, int level, string picked, string answer, string sentence, string? reason, string? why)
    {
        if (picked == answer || string.IsNullOrWhiteSpace(picked)) return;
        try
        {
            var now = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            var fresh = new Confusion(pointId, level, picked, answer, sentence, reason, why, 1, now);
            var old = Raw().OfType<JsonObject>().ToList();
            var existing = old.FirstOrDefault(e => Read(e).Key == fresh.Key);
            var count = existing == null ? 1 : Read(existing).Count + 1;
            var updated = new JsonObject
            {
                ["pointId"] = pointId,
                ["levelNumber"] = level,
                ["picked"] = picked,
                ["answer"] = answer,
                ["sentence"] = sentence,
            };
            if (reason != null) updated["reason"] = reason;
            if (why != null) updated["why"] = why;
            updated["count"] = count;
            updated["lastAt"] = now;
            var kept = new[] { updated }.Concat(old.Where(e => Read(e).Key != fresh.Key))
                .OrderByDescending(e => L(e["lastAt"])).Take(MaxEntries);
            Save(kept);
        }
        catch (Exception e)
        {
            Log.Write("mix-ups: " + e.Message);
        }
    }

    /// <summary>Forgets a mix-up the learner has sorted out.</summary>
    public void Remove(string key) =>
        Save(Raw().OfType<JsonObject>().Where(e => Read(e).Key != key).Select(e => (JsonObject)e.DeepClone()));
}
