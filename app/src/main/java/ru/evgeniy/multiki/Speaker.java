package ru.evgeniy.multiki;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Подсказки интерфейса: готовые фразы — проверенные WAV-файлы. Динамические
 * фразы по запросу отдаём локальному XTTS-сервису; системный мужской TTS не
 * используется, поэтому голос не меняется самопроизвольно.
 */
public class Speaker {
    enum Route { XTTS, WAV, SYSTEM, NONE }
    interface TestPlaybackCallback { void onResult(boolean ok, String message); }
    private static final String TAG = "MultikiSpeaker";
    private static Speaker inst;
    private final Context app;
    private final XttsClient xtts = new XttsClient();
    private MediaPlayer player;
    private TextToSpeech fallback;
    private boolean fallbackReady;
    private long requestSerial;
    private static final Map<String, Integer> WAV = new LinkedHashMap<>();
    static {
        WAV.put("подожди чуть-чуть, сейчас начнётся мультик.", R.raw.voice_ad_wait);
        WAV.put("продолжить", R.raw.voice_continue);
        WAV.put("отодвинь телефон чуть-чуть.", R.raw.voice_distance);
        WAV.put("отодвинь телефон чуть-чуть", R.raw.voice_distance);
        WAV.put("дом", R.raw.voice_tab_home);
        WAV.put("творения", R.raw.voice_tab_make);
        WAV.put("скоро закончим смотреть. досмотрим эту серию, и потом пойдём играть.", R.raw.voice_session_warn);
        WAV.put("это последняя серия на сейчас.", R.raw.voice_session_last);
        WAV.put("ты внимательно смотрел. это большое старание. давай теперь сделаем что-нибудь руками или чуть разомнём глазки.", R.raw.voice_session_end);
        WAV.put("ты внимательно смотрел", R.raw.voice_session_end);
        WAV.put("ещё мультики", R.raw.voice_more_shows);
        WAV.put("подождём и отодвинем. мультик на паузе.", R.raw.voice_distance_pause);
        WAV.put("пока нет мультика. попроси взрослого выбрать сериал.", R.raw.voice_play_empty);
    }

    public static synchronized Speaker get(Context c) {
        if (inst == null) inst = new Speaker(c.getApplicationContext());
        return inst;
    }

    private Speaker(Context c) {
        this.app = c;
        fallback = new TextToSpeech(c, status -> {
            fallbackReady = status == TextToSpeech.SUCCESS;
            if (fallbackReady) fallback.setLanguage(new Locale("ru", "RU"));
        });
    }

    public void hint(String text) { speak(text); }

    /** Stops an in-progress hint when a child leaves the activity. */
    public void stop() {
        requestSerial++;
        xtts.cancelPending();
        stopWav();
        if (fallback != null) {
            try { fallback.stop(); } catch (Exception ignored) {}
        }
    }

    public void speak(String text) {
        if (!Prefs.ttsEnabled(app)) {
            stop();
            return;
        }
        if (text == null || text.trim().isEmpty()) return;
        final long request = ++requestSerial;
        xtts.cancelPending();
        stopWav();
        if (fallback != null) {
            try { fallback.stop(); } catch (Exception ignored) {}
        }
        final Integer wavFallback = matchWav(text);
        // Если родитель выбрал XTTS, он должен быть источником всех фраз.
        // Раньше WAV-подсказка проверялась первой и выбранный голос
        // незаметно обходился для части интерфейса.
        if (route(Prefs.xttsEnabled(app), wavFallback != null) == Route.XTTS) {
            xtts.synthesize(Prefs.xttsEndpoint(app), Prefs.xttsSpeaker(app), text, new XttsClient.Callback() {
                @Override public void onAudio(byte[] audio, String contentType) {
                    if (request == requestSerial) playAudio(audio, contentType);
                }
                @Override public void onError(String message) {
                    if (request != requestSerial) return;
                    if (routeAfterXttsFailure(wavFallback != null) == Route.WAV) {
                        android.util.Log.w(TAG, "XTTS недоступен; использую встроенную запись этой подсказки: " + message);
                        playWav(wavFallback);
                        return;
                    }
                    android.util.Log.w(TAG, "XTTS недоступен: " + message);
                }
            });
            return;
        }
        if (wavFallback != null) {
            playWav(wavFallback);
            return;
        }
        speakFallback(text);
    }

    static Route route(boolean xttsEnabled, boolean wavAvailable) {
        if (xttsEnabled) return Route.XTTS;
        return wavAvailable ? Route.WAV : Route.SYSTEM;
    }

    static Route routeAfterXttsFailure(boolean wavAvailable) {
        // Keep the selected voice consistent. A verified bundled recording is
        // a safe fallback; arbitrary system TTS can unexpectedly switch voice.
        return wavAvailable ? Route.WAV : Route.NONE;
    }

    private void speakFallback(String text) {
        if (fallbackReady && fallback != null) {
            try { fallback.speak(text, TextToSpeech.QUEUE_FLUSH, null, "multiki-hint"); }
            catch (Exception ignored) {}
        }
    }

    private Integer matchWav(String text) {
        String n = normalize(text);
        Integer exact = WAV.get(n);
        if (exact != null) return exact;
        for (Map.Entry<String, Integer> e : WAV.entrySet()) {
            if (n.equals(e.getKey()) || n.startsWith(e.getKey()) || e.getKey().startsWith(n)) return e.getValue();
        }
        return null;
    }

    private static String normalize(String text) {
        return text.trim().toLowerCase(new Locale("ru", "RU")).replaceAll("\\s+", " ");
    }

    private void playWav(int raw) {
        try {
            stopWav();
            player = MediaPlayer.create(app, raw);
            if (player == null) return;
            player.setOnCompletionListener(mp -> stopWav());
            player.start();
        } catch (Exception ignored) {}
    }

    private void playAudio(byte[] audio, String contentType) {
        playAudio(audio, contentType, null);
    }

    /** Plays the audio already returned by XTTS diagnostics without another synthesis request. */
    public void playTestAudio(byte[] audio, String contentType, TestPlaybackCallback callback) {
        requestSerial++;
        xtts.cancelPending();
        stopWav();
        playAudio(audio, contentType, callback);
    }

    private void playAudio(byte[] audio, String contentType, TestPlaybackCallback callback) {
        if (audio == null || audio.length < 16) {
            if (callback != null) callback.onResult(false, "XTTS не вернул аудио для проверки");
            return;
        }
        java.io.File dir = new java.io.File(app.getCacheDir(), "xtts");
        if (!dir.exists() && !dir.mkdirs()) {
            if (callback != null) callback.onResult(false, "Не удалось сохранить аудио XTTS во временный кэш");
            return;
        }
        String ext = isWav(audio, contentType) ? ".wav" : ".mp3";
        java.io.File file = new java.io.File(dir, "last_audio" + ext);
        java.io.File other = new java.io.File(dir, "last_audio" + (".wav".equals(ext) ? ".mp3" : ".wav"));
        if (other.exists()) other.delete();
        java.util.concurrent.atomic.AtomicBoolean resultReported =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
            out.write(audio);
            stopWav();
            player = new MediaPlayer();
            player.setDataSource(file.getAbsolutePath());
            player.setOnPreparedListener(mp -> {
                if (mp != player) return;
                try {
                    mp.start();
                    if (callback != null) new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        if (mp != player) return;
                        boolean active;
                        try { active = mp.isPlaying(); } catch (Exception ignored) { active = false; }
                        reportTestPlayback(resultReported, callback, active,
                                active ? "XTTS воспроизводит тестовый голос"
                                        : "XTTS ответил, но звук не начал воспроизводиться");
                    }, 300L);
                } catch (Exception e) {
                    reportTestPlayback(resultReported, callback, false,
                            "XTTS ответил, но аудио не удалось запустить");
                    stopWav();
                }
            });
            player.setOnCompletionListener(mp -> {
                if (mp == player) {
                    reportTestPlayback(resultReported, callback, true,
                            "XTTS воспроизвёл тестовый голос");
                    stopWav();
                }
            });
            player.setOnErrorListener((mp, what, extra) -> {
                if (mp == player) stopWav();
                reportTestPlayback(resultReported, callback, false,
                        "XTTS ответил, но Android не смог воспроизвести полученное аудио");
                return true;
            });
            player.prepareAsync();
        } catch (Exception e) {
            stopWav();
            reportTestPlayback(resultReported, callback, false,
                    "XTTS ответил, но аудио не удалось подготовить к воспроизведению");
        }
    }

    static boolean reportTestPlayback(java.util.concurrent.atomic.AtomicBoolean reported,
                                      TestPlaybackCallback callback, boolean ok, String message) {
        if (callback == null || !reported.compareAndSet(false, true)) return false;
        callback.onResult(ok, message);
        return true;
    }

    private static boolean isWav(byte[] audio, String contentType) {
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("wav")) return true;
        return audio.length >= 12 && audio[0] == 'R' && audio[1] == 'I'
                && audio[2] == 'F' && audio[3] == 'F'
                && audio[8] == 'W' && audio[9] == 'A' && audio[10] == 'V' && audio[11] == 'E';
    }

    private void stopWav() {
        if (player == null) return;
        try { player.stop(); } catch (Exception ignored) {}
        try { player.release(); } catch (Exception ignored) {}
        player = null;
    }
}
