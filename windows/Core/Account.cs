using System.Net;
using System.Net.Http.Headers;
using System.Net.Sockets;
using System.Reflection;
using System.Runtime.InteropServices.WindowsRuntime;
using System.Text;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
using Windows.Security.Cryptography.DataProtection;

namespace Nihonjo.Core;

/// <summary>Who is signed in, as the website's account page knows them.</summary>
public sealed record UserInfo(string Email, string Name, string? Photo);

/// <summary>Something an account request could not do. [SignedOut]: the sign-in is no longer good.</summary>
public sealed class AccountException(string message, bool offline = false, bool signedOut = false) : Exception(message)
{
    public bool Offline { get; } = offline;

    public bool SignedOut { get; } = signedOut;
}

/// <summary>
/// The Nihonjo account on this PC, the same one as on the phone. Signing in always happens on the website,
/// in the browser: the app starts a small server on this PC only, opens the account page with a one-time
/// code, and the page hands the sign-in back to that server with the same code. Only an answer carrying
/// the code is taken, so no other page can sign this app in to somebody else's account.
///
/// The sign-in itself (a refresh token) is kept for this Windows user only, protected by Windows, and
/// never leaves this PC except to renew itself with Google. Nothing here is ever written to the log.
/// </summary>
public sealed partial class Account
{
    private const string Site = "https://nihonjo.arkhins.com";
    public const string Api = Site + "/api/v2";

#if DEBUG
    // Debug builds only, for tests: a stand-in server on this PC and a made-up sign-in, so a test of the
    // sync never touches a real account. Set NIHONJO_TEST_API=http://localhost:PORT/api/v2 to use it.
    private static readonly string? TestApi =
        Environment.GetEnvironmentVariable("NIHONJO_TEST_API") is { Length: > 0 } api && api.StartsWith("http://localhost:", StringComparison.Ordinal) ? api : null;
#else
    private const string? TestApi = null;
#endif

    private static readonly HttpClient Http = new() { Timeout = TimeSpan.FromSeconds(60) };

    private readonly string _file;
    private string? _refreshToken;
    private string? _idToken;
    private DataInfo? _lastSynced;

    public UserInfo? User { get; private set; }

    public bool SignedIn => _refreshToken != null;

    /// <summary>Signed in, out, or the name changed.</summary>
    public event Action? Changed;

    public Account(string folder)
    {
        _file = Path.Combine(folder, TestApi != null ? "account.test.json" : "account.json");
        Load();
        if (TestApi != null)
        {
            _refreshToken = "test";
            _idToken = "test";
            User ??= new UserInfo("test@example.com", "Test learner", null);
        }
    }

    // ---- Kept on this PC

    private JsonObject ReadFile()
    {
        try
        {
            if (File.Exists(_file) && JsonNode.Parse(File.ReadAllText(_file)) is JsonObject read) return read;
        }
        catch (Exception e)
        {
            Log.Write($"account: could not read the account file: {e.GetType().Name}");
        }
        return new JsonObject();
    }

    private void WriteFile(JsonObject content)
    {
        var temp = _file + ".new";
        File.WriteAllText(temp, content.ToJsonString(), new UTF8Encoding(false));
        File.Move(temp, _file, true);
    }

    private void Load()
    {
        var file = ReadFile();
        if (file["user"] is JsonObject user && user["email"]?.GetValue<string>() is { } email)
            User = new UserInfo(email, user["name"]?.GetValue<string>() ?? "", user["photo"]?.GetValue<string>());
        if (file["key"]?.GetValue<string>() is { Length: > 0 } key) _refreshToken = Unprotect(key);
        if (_refreshToken == null) User = null;
        else _lastSynced = DataInfo.Parse(file["lastSynced"]?.ToJsonString());
    }

    private void Save()
    {
        var file = ReadFile();
        if (_refreshToken != null && Protect(_refreshToken) is { } key) file["key"] = key;
        else file.Remove("key");
        if (User != null) file["user"] = new JsonObject { ["email"] = User.Email, ["name"] = User.Name, ["photo"] = User.Photo };
        else file.Remove("user");
        WriteFile(file);
    }

    /// <summary>What the account held when this PC last synced with it; null before the first sync.</summary>
    public DataInfo? LastSynced
    {
        get => _lastSynced;
        set
        {
            _lastSynced = value;
            var file = ReadFile();
            if (value != null) file["lastSynced"] = value.ToJson();
            else file.Remove("lastSynced");
            WriteFile(file);
        }
    }

    // Windows keeps the key that locks the sign-in; only this Windows user on this PC can open it.
    private static string? Protect(string text)
    {
        try
        {
            var provider = new DataProtectionProvider("LOCAL=user");
            var locked = provider.ProtectAsync(Encoding.UTF8.GetBytes(text).AsBuffer()).AsTask().GetAwaiter().GetResult();
            return Convert.ToBase64String(locked.ToArray());
        }
        catch (Exception e)
        {
            Log.Write($"account: the sign-in could not be kept for next time: {e.GetType().Name}");
            return null;
        }
    }

    private static string? Unprotect(string locked)
    {
        try
        {
            var provider = new DataProtectionProvider();
            var open = provider.UnprotectAsync(Convert.FromBase64String(locked).AsBuffer()).AsTask().GetAwaiter().GetResult();
            return Encoding.UTF8.GetString(open.ToArray());
        }
        catch (Exception e)
        {
            Log.Write($"account: the kept sign-in could not be opened: {e.GetType().Name}");
            return null;
        }
    }

    // ---- Signing in and out

    private CancellationTokenSource? _signingIn;

    public bool SigningIn => _signingIn != null;

    public void CancelSignIn() => _signingIn?.Cancel();

    /// <summary>
    /// Opens the website's account page and waits for it to hand the sign-in back. Gives null when signed
    /// in, or a line saying why not. [opened] is told once the browser has been asked to open the page.
    /// </summary>
    public async Task<string?> SignIn(Action? opened = null)
    {
        if (_signingIn != null) return "A sign-in is already waiting in your browser.";
        var cancel = new CancellationTokenSource(TimeSpan.FromMinutes(10));
        _signingIn = cancel;
        Changed?.Invoke();
        HttpListener? listener = null;
        try
        {
            var state = Convert.ToHexString(System.Security.Cryptography.RandomNumberGenerator.GetBytes(16)).ToLowerInvariant();
            int port;
            (listener, port) = Listen();
            await Windows.System.Launcher.LaunchUriAsync(new Uri($"{Site}/account?callbackPort={port}&state={state}"));
            opened?.Invoke();

            while (true)
            {
                var context = await listener.GetContextAsync().WaitAsync(cancel.Token);
                var response = context.Response;
                // Only the Nihonjo website may read the answer.
                response.Headers["Access-Control-Allow-Origin"] = Site;
                if (context.Request.HttpMethod == "OPTIONS")
                {
                    response.Headers["Access-Control-Allow-Methods"] = "POST";
                    response.Headers["Access-Control-Allow-Headers"] = "Content-Type";
                    response.Headers["Access-Control-Allow-Private-Network"] = "true";
                    response.StatusCode = 204;
                    response.Close();
                    continue;
                }
                string body;
                using (var reader = new StreamReader(context.Request.InputStream, Encoding.UTF8))
                    body = await reader.ReadToEndAsync(cancel.Token);
                JsonObject? answer = null;
                try
                {
                    answer = JsonNode.Parse(body) as JsonObject;
                }
                catch (Exception)
                {
                    // Not the website's answer.
                }
                var refresh = answer?["refreshToken"]?.GetValue<string>();
                var id = answer?["idToken"]?.GetValue<string>();
                // An answer without this sign-in's own code is refused, and the wait goes on: a stray
                // request can't spoil a real sign-in in progress.
                if (context.Request.HttpMethod != "POST" || string.IsNullOrEmpty(refresh) || string.IsNullOrEmpty(id) ||
                    answer?["state"]?.GetValue<string>() != state)
                {
                    response.StatusCode = 400;
                    response.Close();
                    continue;
                }
                response.StatusCode = 200;
                response.Close();

                _refreshToken = refresh;
                _idToken = id;
                Save();
                break;
            }

            try
            {
                await RefreshUser();
            }
            catch (AccountException e) when (!e.SignedOut)
            {
                // Signed in all the same; the name comes with the next request that works.
                User ??= new UserInfo("", "", null);
                Save();
            }
            return SignedIn ? null : "That sign-in was not accepted. Try again.";
        }
        catch (OperationCanceledException)
        {
            return "Sign-in was stopped before the browser answered.";
        }
        catch (Exception e)
        {
            Log.Write($"account: sign-in failed: {e.GetType().Name}: {e.Message}");
            return "Sign-in could not start on this PC. Try again.";
        }
        finally
        {
            try
            {
                listener?.Close();
            }
            catch (Exception)
            {
                // Already closed.
            }
            _signingIn = null;
            cancel.Dispose();
            Changed?.Invoke();
        }
    }

    /// <summary>A server on this PC only, on a free port, for the website's one answer.</summary>
    private static (HttpListener, int) Listen()
    {
        for (var attempt = 0; attempt < 5; attempt++)
        {
            var probe = new TcpListener(IPAddress.Loopback, 0);
            probe.Start();
            var port = ((IPEndPoint)probe.LocalEndpoint).Port;
            probe.Stop();
            var listener = new HttpListener();
            listener.Prefixes.Add($"http://localhost:{port}/");
            try
            {
                listener.Start();
                return (listener, port);
            }
            catch (HttpListenerException)
            {
                listener.Close();
            }
        }
        throw new InvalidOperationException("No free port for the sign-in answer.");
    }

    /// <summary>Forgets the sign-in on this PC. The learner's data stays here; the account keeps its copy.</summary>
    public void SignOut()
    {
        _refreshToken = null;
        _idToken = null;
        _lastSynced = null;
        User = null;
        var file = ReadFile();
        file.Remove("key");
        file.Remove("user");
        file.Remove("lastSynced");
        WriteFile(file);
        Changed?.Invoke();
    }

    // ---- Requests

    [GeneratedRegex("apiKey:\\s*\"([^\"]+)\"")]
    private static partial Regex ApiKeyPattern();

    private static string? _apiKey;

    /// <summary>The website's public Firebase key, read from the site's own config, built into the app: it is not written here.</summary>
    private static string ApiKey()
    {
        if (_apiKey != null) return _apiKey;
        using var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("firebase-config.js");
        if (stream == null) return _apiKey = "";
        using var reader = new StreamReader(stream);
        var match = ApiKeyPattern().Match(reader.ReadToEnd());
        return _apiKey = match.Success ? match.Groups[1].Value : "";
    }

    // Google refuses the refresh token for good when the account was deleted or disabled, or its sign-ins were revoked.
    private static readonly string[] PermanentRefreshErrors = ["USER_NOT_FOUND", "USER_DISABLED", "INVALID_REFRESH_TOKEN", "TOKEN_EXPIRED"];

    private async Task Renew()
    {
        if (_refreshToken == null) throw new AccountException("Not signed in.", signedOut: true);
        if (TestApi != null)
        {
            _idToken = "test";
            return;
        }
        JsonObject? body;
        try
        {
            using var content = new FormUrlEncodedContent(new Dictionary<string, string>
            {
                ["grant_type"] = "refresh_token",
                ["refresh_token"] = _refreshToken,
            });
            using var response = await Http.PostAsync($"https://securetoken.googleapis.com/v1/token?key={ApiKey()}", content);
            body = JsonNode.Parse(await response.Content.ReadAsStringAsync()) as JsonObject;
        }
        catch (Exception e) when (e is HttpRequestException or TaskCanceledException)
        {
            throw new AccountException("No connection. Check the internet and try again.", offline: true);
        }
        var error = (body?["error"] as JsonObject)?["message"]?.GetValue<string>();
        if (error != null && PermanentRefreshErrors.Any(p => error.StartsWith(p, StringComparison.Ordinal)))
        {
            SignOut();
            throw new AccountException("Your sign-in is no longer valid. Sign in again.", signedOut: true);
        }
        _idToken = body?["id_token"]?.GetValue<string>() ?? throw new AccountException("The sign-in could not be renewed. Try again in a moment.");
    }

    /// <summary>
    /// A request to the Nihonjo website as the signed-in user. A refused sign-in is renewed once and the
    /// request sent again; the caller reads the status and the body.
    /// </summary>
    public async Task<HttpResponseMessage> Send(HttpMethod method, string path, Func<HttpContent>? content = null)
    {
        if (_refreshToken == null) throw new AccountException("Not signed in.", signedOut: true);
        for (var attempt = 0; ; attempt++)
        {
            if (_idToken == null) await Renew();
            using var request = new HttpRequestMessage(method, (TestApi ?? Api) + path);
            request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", _idToken);
            if (content != null) request.Content = content();
            HttpResponseMessage response;
            try
            {
                response = await Http.SendAsync(request, HttpCompletionOption.ResponseHeadersRead);
            }
            catch (Exception e) when (e is HttpRequestException or TaskCanceledException)
            {
                throw new AccountException("No connection. Check the internet and try again.", offline: true);
            }
            if (response.StatusCode != HttpStatusCode.Unauthorized) return response;
            response.Dispose();
            _idToken = null;
            if (attempt >= 1)
            {
                SignOut();
                throw new AccountException("Your sign-in is no longer valid. Sign in again.", signedOut: true);
            }
        }
    }

    /// <summary>Asks the website who is signed in: the email and the chosen name.</summary>
    public async Task RefreshUser()
    {
        using var response = await Send(HttpMethod.Get, "/user/info");
        if (!response.IsSuccessStatusCode) throw new AccountException($"The account could not be read ({(int)response.StatusCode}).");
        if (JsonNode.Parse(await response.Content.ReadAsStringAsync()) is not JsonObject info) return;
        User = new UserInfo(info["email"]?.GetValue<string>() ?? "", info["name"]?.GetValue<string>() ?? "", info["photo"]?.GetValue<string>());
        Save();
        Changed?.Invoke();
    }
}
