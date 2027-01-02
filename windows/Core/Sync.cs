using System.Buffers.Binary;
using System.Net;
using System.Net.Http.Headers;
using System.Text;

namespace Nihonjo.Core;

/// <summary>Where sync stands, for the side bar and the account page.</summary>
public enum SyncState
{
    /// <summary>Not signed in.</summary>
    Off,
    Checking,
    UpToDate,
    /// <summary>Something was studied here since the last sync.</summary>
    ChangesToUpload,
    Uploading,
    Downloading,
    Merging,
    /// <summary>Both copies changed, or the account's copy is from a newer app: the learner decides.</summary>
    NeedsChoice,
    Failed,
}

/// <summary>How the account's copy and this PC's differ (SyncDataDiffType in the phone app).</summary>
public enum SyncDiff { Equal, LocalNewer, RemoteNewer, Incompatible, RemoteUnsupported }

/// <summary>What to do when both copies changed.</summary>
public enum SyncChoice { KeepBoth, KeepThisDevice, KeepAccount }

/// <summary>
/// Keeps this PC's study data and the account's in step, by the phone app's own rules, since both
/// send the same backup file. The account holds one whole copy; the server keeps whatever was sent
/// last and checks nothing, so every guard is here:
///
/// - the account's copy is always asked about first, and nothing is sent before that answer;
/// - a PC where nothing was studied yet never sends its empty data: it takes the account's copy;
/// - a copy from a newer version of the app is never replaced;
/// - when both sides changed, nothing moves until the learner chooses;
/// - a download is checked before it takes the place of what is here, and what it replaced is kept once;
/// - the PC notes what it synced only after the server said the upload arrived.
/// </summary>
public sealed class Sync
{
    private const int MostBytes = 4_400_000; // the server takes 4.5 MB a request

    private readonly Account _account;
    private readonly PhoneStore _phone;
    private readonly string _folder;
    private SyncState _state = SyncState.Off;

    /// <summary>Why the last sync failed, in words for the learner; null when it didn't.</summary>
    public string? Problem { get; private set; }

    /// <summary>How the copies differ, while a choice is waited for.</summary>
    public SyncDiff Diff { get; private set; }

    /// <summary>The account's copy, as last asked.</summary>
    public DataInfo? Remote { get; private set; }

    /// <summary>When the last sync finished well.</summary>
    public DateTimeOffset? SyncedAt { get; private set; }

    public event Action? Changed;

    public Sync(Account account, PhoneStore phone, string folder)
    {
        _account = account;
        _phone = phone;
        _folder = folder;
        _state = account.SignedIn ? SyncState.UpToDate : SyncState.Off;
        phone.Touched += Touched;
        account.Changed += AccountChanged;
    }

    private void Touched() => Changed?.Invoke();

    private void AccountChanged()
    {
        if (!_account.SignedIn && !Busy) Set(SyncState.Off);
        else
        {
            // Signed in again after a sign-out: the first sync starts from "in step", not from "off".
            if (_account.SignedIn && _state == SyncState.Off) _state = SyncState.UpToDate;
            Changed?.Invoke();
        }
    }

    /// <summary>The window lets go of it (the study data was read again): it stops listening.</summary>
    public void Close()
    {
        _phone.Touched -= Touched;
        _account.Changed -= AccountChanged;
        Changed = null;
    }

    public bool Busy => _state is SyncState.Checking or SyncState.Uploading or SyncState.Downloading or SyncState.Merging;

    public SyncState State
    {
        get
        {
            if (!_account.SignedIn) return SyncState.Off;
            if (_state != SyncState.UpToDate) return _state;
            // In step at the last sync: anything studied since then is waiting to go up.
            return _phone.Info == _account.LastSynced || _phone.IsUntouched ? SyncState.UpToDate : SyncState.ChangesToUpload;
        }
    }

    /// <summary>The state in a few words, as the phone's side bar says it.</summary>
    public string Label => State switch
    {
        SyncState.Off => "Off",
        SyncState.UpToDate => "Up to date",
        SyncState.ChangesToUpload => "Changes to upload",
        SyncState.NeedsChoice => "Needs your choice",
        SyncState.Failed => "Could not sync",
        _ => "Syncing…",
    };

    private void Set(SyncState state, string? problem = null)
    {
        _state = state;
        Problem = problem;
        Changed?.Invoke();
    }

    // ---- The rules

    /// <summary>
    /// Compares the three descriptions: this PC's data now ([local]), what the account held at the last
    /// sync ([cached]) and what it holds now ([remote]). The first rule that fits wins, as on the phone.
    /// </summary>
    public static SyncDiff Compare(DataInfo local, DataInfo? cached, DataInfo remote)
    {
        if (remote == local) return SyncDiff.Equal;
        if (remote.DataVersion > PhoneStore.Version) return SyncDiff.RemoteUnsupported;
        var sameData = remote.DataId == local.DataId;
        var bothTimed = remote.DataTimestamp != null && local.DataTimestamp != null;
        if (sameData && cached == local && bothTimed && remote.DataTimestamp > local.DataTimestamp) return SyncDiff.RemoteNewer;
        if (cached != null && cached != remote) return SyncDiff.Incompatible;
        if (sameData && bothTimed && local.DataTimestamp > remote.DataTimestamp) return SyncDiff.LocalNewer;
        return SyncDiff.Incompatible;
    }

    /// <summary>
    /// A sync: asks the account what it holds, then uploads, downloads, does nothing, or stops for a
    /// choice. Safe to call any time; it does nothing while signed out or while one is running.
    /// </summary>
    public async Task Run()
    {
        if (!_account.SignedIn || Busy) return;
        Set(SyncState.Checking);
        try
        {
            var remote = await GetInfo();
            Remote = remote;
            var local = _phone.Info;
            if (remote == null)
            {
                // Nothing in the account yet. A PC with nothing studied has nothing worth sending either.
                if (_phone.IsUntouched) Done();
                else await Upload();
                return;
            }

            var diff = Compare(local, _account.LastSynced, remote);
            if (local.DataTimestamp == null && diff != SyncDiff.RemoteUnsupported)
            {
                // Nothing of its own here (a new PC): the account's copy comes without asking.
                await Download();
                return;
            }
            switch (diff)
            {
                case SyncDiff.Equal:
                    _account.LastSynced = remote;
                    Done();
                    break;
                case SyncDiff.LocalNewer:
                    await Upload();
                    break;
                case SyncDiff.RemoteNewer:
                    await Download();
                    break;
                default:
                    Diff = diff;
                    Set(SyncState.NeedsChoice);
                    break;
            }
        }
        catch (Exception e)
        {
            Fail(e);
        }
    }

    /// <summary>The learner's answer when both copies changed.</summary>
    public async Task Resolve(SyncChoice choice)
    {
        if (!_account.SignedIn || Busy) return;
        try
        {
            // The account's copy may have changed while the question was open: look again first.
            Set(SyncState.Checking);
            Remote = await GetInfo();
            if (Remote is { } remote && remote.DataVersion > PhoneStore.Version)
            {
                // A copy from a newer app is never replaced or read from here.
                Diff = SyncDiff.RemoteUnsupported;
                Set(SyncState.NeedsChoice);
                return;
            }
            switch (choice)
            {
                case SyncChoice.KeepThisDevice:
                    if (_phone.IsUntouched) _phone.Touch();
                    await Upload();
                    break;
                case SyncChoice.KeepAccount:
                    if (Remote == null) Done();
                    else await Download();
                    break;
                default:
                    if (Remote == null) await Upload();
                    else await Merge();
                    break;
            }
        }
        catch (Exception e)
        {
            Fail(e);
        }
    }

    private void Done()
    {
        SyncedAt = DateTimeOffset.Now;
        Set(SyncState.UpToDate);
    }

    private void Fail(Exception e)
    {
        var problem = e switch
        {
            AccountException or BackupException => e.Message,
            _ => "Something went wrong while syncing. Your data on this PC is unchanged.",
        };
        if (e is not (AccountException or BackupException)) Log.Write($"sync: {e.GetType().Name}: {e.Message}");
        if (e is AccountException { SignedOut: true }) Set(SyncState.Off, problem);
        else Set(SyncState.Failed, problem);
    }

    // ---- Talking to the account

    private async Task<DataInfo?> GetInfo()
    {
        using var response = await _account.Send(HttpMethod.Get, "/sync/info");
        if (response.StatusCode == HttpStatusCode.NoContent) return null;
        if (!response.IsSuccessStatusCode) throw new AccountException($"The account could not be read ({(int)response.StatusCode}). Try again in a moment.");
        return DataInfo.Parse(await response.Content.ReadAsStringAsync())
               ?? throw new AccountException("The account's answer could not be read. Try again in a moment.");
    }

    private string Temp(string name) => Path.Combine(_folder, name);

    private async Task Upload()
    {
        Set(SyncState.Uploading);
        var zip = Temp("sync_backup.zip");
        try
        {
            // Described before it is packed: anything studied while it travels shows as a change afterwards.
            var info = _phone.Info;
            if (info.DataTimestamp == null) throw new BackupException("There is nothing on this PC to send yet.");
            _phone.Export(zip);
            var data = await File.ReadAllBytesAsync(zip);
            if (data.Length > MostBytes)
                throw new BackupException("Your study data is too large to sync from this PC. Sync from your phone instead.");

            using var response = await _account.Send(HttpMethod.Post, "/sync/update", () => Form(info.ToJson().ToJsonString(), data));
            if (!response.IsSuccessStatusCode)
                throw new AccountException($"The account did not take the upload ({(int)response.StatusCode}). Your data on this PC is unchanged.");
            // Only now: the server has it.
            _account.LastSynced = info;
            Remote = info;
            Done();
        }
        finally
        {
            Delete(zip);
        }
    }

    /// <summary>The upload as the server reads it: the description as "info", the backup as "data".</summary>
    private static HttpContent Form(string info, byte[] data)
    {
        var boundary = "nihonjo" + Guid.NewGuid().ToString("N");
        using var body = new MemoryStream();
        void Text(string text)
        {
            var bytes = Encoding.UTF8.GetBytes(text);
            body.Write(bytes, 0, bytes.Length);
        }

        Text($"--{boundary}\r\nContent-Disposition: form-data; name=\"info\"\r\n\r\n{info}\r\n");
        Text($"--{boundary}\r\nContent-Disposition: form-data; name=\"data\"; filename=\"data.zip\"\r\nContent-Type: application/zip\r\n\r\n");
        body.Write(data, 0, data.Length);
        Text($"\r\n--{boundary}--\r\n");
        var content = new ByteArrayContent(body.ToArray());
        content.Headers.ContentType = MediaTypeHeaderValue.Parse($"multipart/form-data; boundary={boundary}");
        return content;
    }

    /// <summary>Fetches the account's copy to a file and says what it is; null when the account holds none.</summary>
    private async Task<DataInfo?> Fetch(string zip)
    {
        using var response = await _account.Send(HttpMethod.Get, "/sync/get");
        if (response.StatusCode is HttpStatusCode.NotFound or HttpStatusCode.NoContent) return null;
        if (!response.IsSuccessStatusCode) throw new AccountException($"The account's copy could not be fetched ({(int)response.StatusCode}). Try again in a moment.");
        var body = await response.Content.ReadAsByteArrayAsync();
        // int32 and int16, big-endian: the length of the description; the description; then the backup.
        if (body.Length < 6) throw new BackupException("The account's copy arrived incomplete. Try again.");
        var length = BinaryPrimitives.ReadInt16BigEndian(body.AsSpan(4, 2));
        if (length <= 0 || 6 + length >= body.Length) throw new BackupException("The account's copy arrived incomplete. Try again.");
        var info = DataInfo.Parse(Encoding.UTF8.GetString(body, 6, length)) ?? throw new BackupException("The account's copy could not be read.");
        if (info.DataVersion > PhoneStore.Version)
            throw new BackupException("The account's copy was made by a newer version of Nihonjo. Update Nihonjo on this PC, then sync again.");
        await File.WriteAllBytesAsync(zip, body.AsMemory(6 + length));
        return info;
    }

    private async Task Download()
    {
        Set(SyncState.Downloading);
        var zip = Temp("sync_download.zip");
        try
        {
            if (await Fetch(zip) is not { } info)
            {
                Remote = null;
                Done();
                return;
            }
            _phone.Import(zip);
            // What is here now is the account's copy, under the description the account gave for it.
            _account.LastSynced = info;
            Remote = info;
            Done();
        }
        finally
        {
            Delete(zip);
        }
    }

    /// <summary>
    /// "Keep both": this PC's data is saved to a file, the account's copy takes its place, this PC's is
    /// joined into it, and the result is sent so every device gets it. If joining fails, the saved file
    /// is put back, so a failed merge leaves this PC as it was.
    /// </summary>
    private async Task Merge()
    {
        Set(SyncState.Merging);
        var safety = Temp("sync_merge_safety.zip");
        var zip = Temp("sync_download.zip");
        try
        {
            _phone.Export(safety);
            var mine = _phone.Read();
            if (await Fetch(zip) is not { } info)
            {
                await Upload();
                return;
            }
            _phone.Import(zip);
            try
            {
                _phone.Merge(mine);
            }
            catch (Exception e)
            {
                Log.Write($"sync: joining failed, putting this PC's data back: {e.GetType().Name}: {e.Message}");
                _phone.Import(safety);
                throw new BackupException("The two copies could not be joined. Your data on this PC is as it was.");
            }
            _account.LastSynced = info;
            // The joined data is new: it goes up so the account and every device have it.
            _phone.Touch();
            await Upload();
        }
        finally
        {
            Delete(zip);
            Delete(safety);
        }
    }

    private static void Delete(string file)
    {
        try
        {
            if (File.Exists(file)) File.Delete(file);
        }
        catch (Exception)
        {
            // Left for the next sync to overwrite.
        }
    }
}
