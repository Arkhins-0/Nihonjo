using Windows.Media.Core;
using Windows.Media.Playback;

namespace Nihonjo.Core;

/// <summary>
/// The recorded kana voice, as the phone plays it: one file (ja-JP-Neural2-B.opus, from the audio pack)
/// holding every sound one after the other, played as a clip from its start to where the next one starts.
/// A kana or combination with no clip, a missing file, or a Windows that cannot play .opus is spoken by the
/// Japanese voice instead; with neither there is silence. Nothing here ever throws.
/// </summary>
public static class KanaVoice
{
    public const string FileName = "ja-JP-Neural2-B.opus";

    public static string RecordingFile => Path.Combine(StudyData.AudioFolder, FileName);

    /// <summary>The recording is on this PC and Windows has not failed to play it.</summary>
    public static bool Recorded => !_failed && File.Exists(RecordingFile);

    /// <summary>There is some sound to give: the recording or a Japanese voice.</summary>
    public static bool CanSpeak => Recorded || Speaker.Available;

    private static MediaPlayer? _player;
    private static TaskCompletionSource<bool>? _opened;
    private static bool _failed;
    private static int _turn;

    /// <summary>Plays the sound of [kana] (a hiragana or katakana, or a combination such as きゃ).</summary>
    public static async void Play(string kana)
    {
        var turn = ++_turn;
        try
        {
            if (string.IsNullOrWhiteSpace(kana)) return;
            Speaker.Stop();
            if (KanaData.Find(kana) is { } info && KanaData.Clips.TryGetValue(info.Romaji, out var clip) && Recorded && await Clip(clip, turn)) return;
            if (turn != _turn) return;
            // No recording of it, or none this PC can play: the voice says it, read sound by sound.
            if (Speaker.Available) Speaker.Say(Speech.OfWord(kana));
        }
        catch (Exception e)
        {
            Log.Write("kana voice: " + e.Message);
        }
    }

    /// <summary>Stops a clip being played.</summary>
    public static void Stop()
    {
        _turn++;
        try
        {
            _player?.Pause();
        }
        catch
        {
            // Nothing was playing.
        }
    }

    /// <summary>Plays [clip] of the recording. False when the file cannot be played, so the caller can use the voice.</summary>
    private static async Task<bool> Clip(KanaClip clip, int turn)
    {
        if (!await Open()) return false;
        if (turn != _turn) return true;
        var player = _player!;
        player.Pause();
        player.PlaybackSession.Position = TimeSpan.FromSeconds(clip.StartSec);
        player.Play();
        // Up to where the next sound starts; the last sound runs to the end of the file.
        if (clip.EndSec is { } end)
        {
            await Task.Delay(TimeSpan.FromSeconds(Math.Max(0.1, end - clip.StartSec)));
            if (turn == _turn) player.Pause();
        }
        return true;
    }

    /// <summary>Opens the recording once. False when Windows has no codec for it (or the file is damaged).</summary>
    private static async Task<bool> Open()
    {
        if (_failed) return false;
        if (_player == null)
        {
            var opened = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
            _opened = opened;
            var player = new MediaPlayer { AutoPlay = false };
            player.MediaOpened += (_, _) => opened.TrySetResult(true);
            player.MediaFailed += (_, e) =>
            {
                Log.Write($"kana voice cannot be played: {e.ErrorMessage}");
                _failed = true;
                opened.TrySetResult(false);
            };
#if DEBUG
            // A test with a stand-in voice makes no sound.
            if (Environment.GetEnvironmentVariable("NIHONJO_TEST_VOICE") == "1") player.Volume = 0;
#endif
            _player = player;
            player.Source = MediaSource.CreateFromUri(new Uri(RecordingFile));
        }
        var done = await Task.WhenAny(_opened!.Task, Task.Delay(TimeSpan.FromSeconds(4)));
        if (done != _opened.Task)
        {
            _failed = true;
            return false;
        }
        return _opened.Task.Result;
    }
}
