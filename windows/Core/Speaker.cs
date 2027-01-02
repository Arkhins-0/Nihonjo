using System.ComponentModel;
using System.Diagnostics;
using System.Text;
using Windows.Media.Core;
using Windows.Media.Playback;
using Windows.Media.SpeechSynthesis;

namespace Nihonjo.Core;

/// <summary>
/// What to say. [Kana] is what the voice is given: a sentence as written, kanji and all, so the voice
/// finds where each word starts and gives it its own pitch; a single word in katakana, so it is read
/// sound by sound. [Display] is the text as written. [Voices] makes it a conversation: the speaker of
/// each line of [Kana] (N, M, F, M2, F2). [LevelRate] slows the voice to a JLPT level's test speed.
/// The same rules as the phone app.
/// </summary>
public sealed record SpeakText(string Kana, string Display, IReadOnlyList<string>? Voices = null, double LevelRate = 1)
{
    private const string SentenceEnds = "。！？!?\n";

    public bool IsBlank => string.IsNullOrWhiteSpace(Kana);

    /// <summary>The same words for the voice: a play button shows its stop sign for its own text only.</summary>
    public bool Same(SpeakText? other) => other != null && other.Kana == Kana && other.Display == Display;

    /// <summary>What to say, piece by piece: one sentence each, with its speaker and their pitch in a conversation.</summary>
    public List<Utterance> Utterances()
    {
        if (Voices is not { Count: > 0 } voices) return SentencesOf(Kana).Select(s => new Utterance(s)).ToList();
        var all = new List<Utterance>();
        var lines = Kana.Split('\n');
        for (var index = 0; index < lines.Length; index++)
        {
            var voice = index < voices.Count ? voices[index] : null;
            var turn = index > 0 && voice != (index - 1 < voices.Count ? voices[index - 1] : null);
            var part = 0;
            foreach (var sentence in SentencesOf(lines[index]))
                all.Add(new Utterance(sentence, Pitch(voice), turn && part++ == 0, index, voice));
        }
        return all;
    }

    // Where one voice plays everyone: men lower, women higher, the narrator as it is.
    private static double Pitch(string? speaker) => speaker switch
    {
        "M" => 0.78,
        "F" => 1.12,
        "M2" => 0.66,
        "F2" => 1.3,
        _ => 1,
    };

    private static List<string> SentencesOf(string text)
    {
        var sentences = new List<string>();
        var sentence = new StringBuilder();
        foreach (var c in text)
        {
            sentence.Append(c);
            if (!SentenceEnds.Contains(c)) continue;
            sentences.Add(sentence.ToString());
            sentence.Clear();
        }
        sentences.Add(sentence.ToString());
        return sentences.Select(s => s.Trim()).Where(s => s.Length > 0).ToList();
    }
}

/// <summary>One thing for the voice to say. [AfterPause] marks a change of speaker; [Line] is its line of a conversation.</summary>
public sealed record Utterance(string Text, double Pitch = 1, bool AfterPause = false, int Line = 0, string? Speaker = null);

/// <summary>Builds what the voice is given from a word, course text with readings, or a kanji's readings.</summary>
public static class Speech
{
    /// <summary>A word by its kana reading, given in katakana: a lone hiragana word can be guessed wrong (むいか as "muka").</summary>
    public static SpeakText OfWord(string kana, string? written = null) => new(Katakana(kana), written ?? kana);

    private static string Katakana(string text) =>
        string.Concat(text.Select(c => c is >= 'ぁ' and <= 'ゖ' ? (char)(c + ('ァ' - 'ぁ')) : c));

    /// <summary>Course text in furigana markup, 私[わたし]は学生[がくせい]です。</summary>
    public static SpeakText OfMarkup(string markup) => OfParts(Japanese.ParseMarkup(markup));

    /// <summary>Text with its readings: the voice gets it as written; only readings a voice is known to get wrong go in katakana.</summary>
    public static SpeakText OfParts(IReadOnlyList<Ruby> parts)
    {
        var display = string.Concat(parts.Select(p => p.Text));
        if (parts.All(p => p.Reading == null)) return new SpeakText(SpokenKana(parts), display);
        var spoken = string.Concat(parts.Select(p => p.Reading != null && IsReadingTrap(p.Text, p.Reading) ? Katakana(p.Reading) : p.Text));
        return new SpeakText(spoken, display);
    }

    /// <summary>A kanji's readings said one after another, without the dots and dashes that mark okurigana.</summary>
    public static SpeakText OfReadings(IEnumerable<string> on, IEnumerable<string> kun)
    {
        var readings = string.Join("、", on.Concat(kun)
            .Select(r => string.Concat(r.Where(c => c is not ('.' or '-' or '．' or '－'))))
            .Where(r => !string.IsNullOrWhiteSpace(r))
            .Distinct());
        return new SpeakText(readings, readings);
    }

    /// <summary>
    /// Whatever a page holds: markup when it has readings in [ ], a word when it is kana only with no
    /// break in it, else a sentence as written.
    /// </summary>
    public static SpeakText Of(string text)
    {
        if (text.Contains('[')) return OfMarkup(text);
        var word = text.Length <= 14 && text.All(c => Japanese.IsKana(c) || c == 'ー');
        return word ? OfWord(text) : OfParts([new Ruby(text, null)]);
    }

    /// <summary>A conversation: each line's speaker (N, M, F, M2, F2) and its text in markup.</summary>
    public static SpeakText OfLines(IReadOnlyList<(string Speaker, string Markup)> lines, double levelRate = 1)
    {
        var spoken = lines.Select(l => OfMarkup(l.Markup)).ToList();
        return new SpeakText(
            string.Join("\n", spoken.Select(s => s.Kana.Replace('\n', ' '))),
            string.Join("\n", spoken.Select(s => s.Display)),
            lines.Select(l => l.Speaker).ToList(), levelRate);
    }

    /// <summary>How much slower the voice reads a level's listening, so it comes near the real test.</summary>
    public static double ListeningRate(int level) => level switch
    {
        5 => 0.72,
        4 => 0.80,
        3 => 0.88,
        2 => 0.96,
        _ => 1,
    };

    // Days of the month read their own way (ついたち, ふつか… はつか), which voices often read as numbers.
    private static readonly string[] DayReadings =
        ["ついたち", "ふつか", "みっか", "よっか", "いつか", "むいか", "なのか", "ようか", "ここのか", "とおか", "はつか"];

    // Words written alike with two common readings, where the course means the less usual one.
    private static readonly Dictionary<string, string> LessUsualReadings = new()
    {
        ["明日"] = "あす", ["今日"] = "こんにち", ["一日"] = "いちにち", ["昨日"] = "さくじつ", ["何"] = "なん",
        ["大人"] = "たいじん", ["上手"] = "うわて", ["生物"] = "なまもの", ["人気"] = "ひとけ", ["一行"] = "いちぎょう",
    };

    private static bool IsReadingTrap(string text, string reading) =>
        text.Any(char.IsDigit) ||
        (text.Contains('日') && DayReadings.Any(d => reading.EndsWith(d, StringComparison.Ordinal))) ||
        (LessUsualReadings.TryGetValue(text, out var less) && less == reading);

    private const char KanjiMark = '漢';
    private const string ParticlesBeforeWa = "でにとへら";

    private static readonly string[] KanaNouns =
    [
        "わたし", "わたくし", "あなた", "ぼく", "おれ", "かれ", "かのじょ", "みんな", "これ", "それ", "あれ",
        "どれ", "ここ", "そこ", "あそこ", "どこ", "きょう", "あした", "きのう", "いま", "こんど", "ぜんぶ",
    ];

    private static bool IsHiragana(char? c) => c is >= 'ぁ' and <= 'ゖ';

    private static bool IsWordLetter(char? c) =>
        c != null && (IsHiragana(c) || c is >= 'ァ' and <= 'ヺ' || c == 'ー' || c == KanjiMark || c is >= '一' and <= '鿿' || c == '々');

    private static bool EndsPhrase(char? c) => !IsHiragana(c);

    /// <summary>
    /// All in kana, a voice can't see that は and へ are particles and says "ha" and "he": where the
    /// text shows a particle it is given as it sounds, わ and え. は inside kana words is left alone.
    /// </summary>
    private static string SpokenKana(IReadOnlyList<Ruby> parts)
    {
        var spoken = new StringBuilder();
        for (var index = 0; index < parts.Count; index++)
        {
            var part = parts[index];
            if (part.Reading != null)
            {
                spoken.Append(part.Reading);
                continue;
            }
            var text = part.Text;
            var afterKanji = index > 0 && parts[index - 1].Reading != null;
            var beforeKanji = index + 1 < parts.Count && parts[index + 1].Reading != null;
            for (var i = 0; i < text.Length; i++)
            {
                var c = text[i];
                char? prev = i == 0 ? (afterKanji ? KanjiMark : null) : text[i - 1];
                char? next = i == text.Length - 1 ? (beforeKanji ? KanjiMark : null) : text[i + 1];
                if (c == 'は' && IsTopicWa(spoken, prev, next)) spoken.Append('わ');
                else if (c == 'へ' && prev != null && !IsHiragana(prev) && IsWordLetter(prev) && (EndsPhrase(next) || next == 'の')) spoken.Append('え');
                else spoken.Append(c);
            }
        }
        return spoken.ToString();
    }

    private static bool IsTopicWa(StringBuilder before, char? prev, char? next)
    {
        if (prev == null) return false;
        if (!IsHiragana(prev)) return IsWordLetter(prev);
        var said = before.ToString();
        if (KanaNouns.Any(n => said.EndsWith(n, StringComparison.Ordinal))) return true;
        return ParticlesBeforeWa.Contains(prev.Value) && (EndsPhrase(next) || next == 'な');
    }
}

/// <summary>A Japanese voice of this PC the learner can pick, for the women or for the men.</summary>
public sealed record VoiceChoice(string Id, string Name, bool Woman);

/// <summary>
/// Says Japanese aloud with the Japanese voices of Windows (Haruka, Ayumi, Sayaka and Ichiro come with
/// Windows' Japanese speech pack). A conversation gives each speaker a voice of their own where the PC
/// has one, and tells them apart by pitch where it doesn't. Where the PC has no Japanese voice nothing
/// is said, the play buttons take no room, and the app offers to add the speech pack.
/// </summary>
public static class Speaker
{
    /// <summary>The gap when the speaker changes in a conversation.</summary>
    private const int TurnPause = 350;

    // The Windows parts that hold the Japanese voices.
    private const string VoicePack = "Language.TextToSpeech~~~ja-JP~0.0.1.0";
    private const string LanguageBasics = "Language.Basic~~~ja-JP~0.0.1.0";

    private static List<VoiceInformation> _women = [];
    private static List<VoiceInformation> _men = [];
    private static SpeechSynthesizer? _synth;
    private static MediaPlayer? _player;
    private static TaskCompletionSource<bool>? _ended;
    private static int _turn;

    /// <summary>The speed chosen in the settings: 1 as the voice speaks, 0.75 slow.</summary>
    public static double Rate { get; set; } = 1;

    /// <summary>The voices chosen in the settings, by their id; null for the app's own pick.</summary>
    public static string? Woman { get; set; }

    public static string? Man { get; set; }

    /// <summary>What is being said right now; null when silent.</summary>
    public static SpeakText? Speaking { get; private set; }

    /// <summary>The line of a conversation being said; null otherwise.</summary>
    public static int? SpeakingLine { get; private set; }

    /// <summary>Something started or stopped being said, or the PC's voices changed.</summary>
    public static event Action? Changed;

    static Speaker() => Refresh();

    /// <summary>Looks again for Japanese voices, for example after the speech pack was added.</summary>
    public static void Refresh()
    {
        try
        {
            var voices = SpeechSynthesizer.AllVoices
                .Where(v => v.Language.StartsWith("ja", StringComparison.OrdinalIgnoreCase))
                // A natural voice first when the PC has one.
                .OrderByDescending(v => v.DisplayName.Contains("Natural", StringComparison.OrdinalIgnoreCase))
                .ToList();
#if DEBUG
            // Tests of the speaking code on a PC with no Japanese voice: any voice stands in.
            if (voices.Count == 0 && Environment.GetEnvironmentVariable("NIHONJO_TEST_VOICE") == "1")
                voices = SpeechSynthesizer.AllVoices.ToList();
#endif
            _women = voices.Where(v => v.Gender == VoiceGender.Female).ToList();
            _men = voices.Where(v => v.Gender == VoiceGender.Male).ToList();
        }
        catch (Exception e)
        {
            Log.Write("voices: " + e.Message);
            _women = [];
            _men = [];
        }
    }

    /// <summary>True when Windows has a Japanese voice.</summary>
    public static bool Available => _women.Count + _men.Count > 0;

    /// <summary>The voices to pick from, the women's first.</summary>
    public static IReadOnlyList<VoiceChoice> Voices =>
        _women.Select(v => new VoiceChoice(v.Id, Short(v), true)).Concat(_men.Select(v => new VoiceChoice(v.Id, Short(v), false))).ToList();

    // "Microsoft Haruka" as "Haruka".
    private static string Short(VoiceInformation voice) =>
        voice.DisplayName.Replace("Microsoft ", "", StringComparison.OrdinalIgnoreCase).Replace(" Desktop", "", StringComparison.OrdinalIgnoreCase).Trim();

    private static VoiceInformation? Picked(List<VoiceInformation> voices, string? id) =>
        voices.FirstOrDefault(v => v.Id == id) ?? voices.FirstOrDefault();

    /// <summary>The voices in use, by name: the women's, then the men's.</summary>
    public static string VoiceName =>
        string.Join(" · ", new[] { Picked(_women, Woman), Picked(_men, Man) }.Where(v => v != null).Select(v => Short(v!)));

    /// <summary>The voice of a speaker (F, M, F2, M2, N or none) and the pitch it speaks at.</summary>
    private static (VoiceInformation Voice, double Pitch) Cast(string? speaker, double pitch)
    {
        var woman = Picked(_women, Woman);
        var man = Picked(_men, Man);
        switch (speaker)
        {
            case "M":
                return man != null ? (man, 1) : (woman!, pitch);
            case "M2":
                if (_men.FirstOrDefault(v => v != man) is { } otherMan) return (otherMan, 1);
                return man != null ? (man, 0.85) : (woman!, pitch);
            case "F2":
                if (_women.FirstOrDefault(v => v != woman) is { } otherWoman) return (otherWoman, 1);
                return woman != null ? (woman, 1.16) : (man!, pitch);
            default:
                return woman != null ? (woman, 1) : (man!, speaker == "F" ? pitch : 1);
        }
    }

    /// <summary>Says plain Japanese or course text with readings. Anything being said stops first.</summary>
    public static void Say(string text) => Say(Speech.Of(text));

    public static async void Say(SpeakText text, double? rate = null) => await SayAndWait(text, rate);

    /// <summary>Stops if [text] is being said, says it otherwise.</summary>
    public static void Toggle(SpeakText text)
    {
        if (text.Same(Speaking)) Stop();
        else Say(text);
    }

    /// <summary>Says [text] and returns when it has ended or was cut off, or at once when there is no voice.</summary>
    public static async Task SayAndWait(SpeakText text, double? rate = null)
    {
        if (text.IsBlank || !Available) return;
        var turn = ++_turn;
        Silence();
        Speaking = text;
        SpeakingLine = null;
        Changed?.Invoke();
        try
        {
            // The chosen speed, slowed further to the JLPT level's test speed.
            var factor = (rate ?? Rate) * text.LevelRate;
            foreach (var utterance in text.Utterances())
            {
                if (turn != _turn) break;
                if (utterance.AfterPause)
                {
                    await Task.Delay(TurnPause);
                    if (turn != _turn) break;
                }
                if (text.Voices is { Count: > 0 } && SpeakingLine != utterance.Line)
                {
                    SpeakingLine = utterance.Line;
                    Changed?.Invoke();
                }
                await Utter(utterance, factor, turn);
            }
        }
        catch (Exception e)
        {
            Log.Write("speak: " + e.Message);
        }
        finally
        {
            if (turn == _turn)
            {
                Speaking = null;
                SpeakingLine = null;
                Changed?.Invoke();
            }
        }
    }

    private static async Task Utter(Utterance utterance, double factor, int turn)
    {
        var (voice, pitch) = Cast(utterance.Speaker, utterance.Pitch);
        _synth ??= new SpeechSynthesizer();
        _synth.Voice = voice;
        _synth.Options.SpeakingRate = Math.Clamp(factor, 0.5, 3);
        _synth.Options.AudioPitch = Math.Clamp(pitch, 0.4, 1.8);
        var stream = await _synth.SynthesizeTextToStreamAsync(utterance.Text);
        // Something newer was asked for while this was made.
        if (turn != _turn) return;
        if (_player == null)
        {
            _player = new MediaPlayer();
            _player.MediaEnded += (_, _) => _ended?.TrySetResult(true);
            _player.MediaFailed += (_, _) => _ended?.TrySetResult(false);
#if DEBUG
            // A test with a stand-in voice makes no sound.
            if (Environment.GetEnvironmentVariable("NIHONJO_TEST_VOICE") == "1") _player.Volume = 0;
#endif
        }
        var ended = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
        _ended = ended;
        _player.Source = MediaSource.CreateFromStream(stream, stream.ContentType);
        _player.Play();
        await ended.Task;
    }

    private static void Silence()
    {
        try
        {
            _player?.Pause();
        }
        catch
        {
            // Nothing was playing.
        }
        _ended?.TrySetResult(false);
    }

    /// <summary>Stops whatever is being said.</summary>
    public static void Stop()
    {
        _turn++;
        Silence();
        if (Speaking == null) return;
        Speaking = null;
        SpeakingLine = null;
        Changed?.Invoke();
    }

    /// <summary>True while Windows is adding the Japanese voices.</summary>
    public static bool Installing { get; private set; }

    /// <summary>
    /// Asks Windows to add its Japanese speech pack (Windows shows its own question first, as it changes
    /// the PC). Gives null when a Japanese voice is there afterwards, else a line saying what to do.
    /// </summary>
    public static async Task<string?> InstallVoice()
    {
        if (Installing) return null;
        Installing = true;
        Changed?.Invoke();
        try
        {
            int code;
            try
            {
                var command = $"$ErrorActionPreference='Stop'; Add-WindowsCapability -Online -Name '{LanguageBasics}' | Out-Null; " +
                              $"Add-WindowsCapability -Online -Name '{VoicePack}' | Out-Null";
                using var process = Process.Start(new ProcessStartInfo("powershell.exe", $"-NoProfile -WindowStyle Hidden -Command \"{command}\"")
                {
                    UseShellExecute = true,
                    Verb = "runas",
                    WindowStyle = ProcessWindowStyle.Hidden,
                });
                if (process == null) return "Windows could not start adding the voice. Add it in Windows settings, under Time and language, Speech.";
                await process.WaitForExitAsync();
                code = process.ExitCode;
            }
            catch (Win32Exception)
            {
                return "Windows was not allowed to add the voice. Try again and answer Yes, or add it in Windows settings, under Time and language, Speech.";
            }
            catch (Exception e)
            {
                Log.Write("voice install: " + e.Message);
                return "Windows could not start adding the voice. Add it in Windows settings, under Time and language, Speech.";
            }
            // Windows takes a moment to show a new voice to apps.
            for (var attempt = 0; attempt < 8; attempt++)
            {
                Refresh();
                if (Available) return null;
                await Task.Delay(1500);
            }
            return code == 0
                ? "The Japanese voice was added. Close Nihonjo and open it again to hear it."
                : "Windows could not add the voice (it needs the internet). Try again, or add it in Windows settings, under Time and language, Speech.";
        }
        finally
        {
            Installing = false;
            Changed?.Invoke();
        }
    }
}
