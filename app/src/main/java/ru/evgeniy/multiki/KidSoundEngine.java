package ru.evgeniy.multiki;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Локальный синтез коротких звуков. Записи и микрофон не используются. */
public final class KidSoundEngine implements AutoCloseable {
    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "kid-sounds");
        t.setDaemon(true);
        return t;
    });
    private final Object lock = new Object();
    private AudioTrack active;
    private int generation;
    private boolean closed;

    public void playNote(int index) {
        if (index < 0 || index >= PianoModel.NOTE_FREQUENCIES.length) return;
        final double frequency = PianoModel.noteFrequency(index);
        submit(frequency, 680, 0);
    }

    public void playChildSound(int index) {
        if (index < 0 || index >= PianoModel.CHILD_SOUND_NAMES.length) return;
        submit(190 + index * 44, 500, index + 1);
    }

    private void submit(double frequency, int durationMs, int effect) {
        final int requestGeneration;
        synchronized (lock) {
            if (closed) return;
            generation++;
            requestGeneration = generation;
            stopActiveLocked();
        }
        worker.execute(() -> playTone(frequency, durationMs, effect, requestGeneration));
    }

    private void playTone(double baseFrequency, int durationMs, int effect, int myGeneration) {
        synchronized (lock) {
            if (closed) return;
        }
        short[] pcm = synthesize(baseFrequency, durationMs, effect);
        AudioTrack track = null;
        try {
            synchronized (lock) {
                if (closed || myGeneration != generation) return;
                int min = AudioTrack.getMinBufferSize(SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack(AudioManager.STREAM_MUSIC, SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(min, pcm.length * 2), AudioTrack.MODE_STATIC);
                active = track;
            }
            track.write(pcm, 0, pcm.length);
            track.play();
            try {
                Thread.sleep(durationMs + 70L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        } catch (Exception ignored) {
            // Звук — необязательная функция: отсутствие аудиовыхода не ломает экран.
        } finally {
            synchronized (lock) {
                if (active == track) {
                    active = null;
                    if (track != null) track.release();
                }
            }
        }
    }

    private short[] synthesize(double baseFrequency, int durationMs, int effect) {
        int samples = SAMPLE_RATE * durationMs / 1000;
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            double t = i / (double) SAMPLE_RATE;
            double progress = i / (double) Math.max(1, samples - 1);
            double frequency = baseFrequency;
            double wave;
            if (effect == 0) {
                wave = Math.sin(2 * Math.PI * frequency * t)
                        + 0.34 * Math.sin(2 * Math.PI * frequency * 2 * t)
                        + 0.16 * Math.sin(2 * Math.PI * frequency * 3 * t);
            } else {
                // Весёлые эффекты — это короткие синтезированные «похожие» тембры,
                // а не голоса или скачанные записи животных.
                double glide = 1.0 + 0.55 * Math.sin(Math.PI * progress);
                if (effect == 2 || effect == 4) glide = 0.72 + 0.52 * progress;
                if (effect == 5) glide = 1.3 - 0.55 * progress;
                frequency *= glide;
                wave = effect == 3 || effect == 6
                        ? Math.signum(Math.sin(2 * Math.PI * frequency * t)) * 0.65
                        : Math.sin(2 * Math.PI * frequency * t)
                        + 0.22 * Math.sin(2 * Math.PI * frequency * 2 * t);
            }
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.012));
            double release = Math.min(1.0, (samples - i) / (SAMPLE_RATE * 0.18));
            double envelope = Math.max(0, Math.min(attack, release))
                    * Math.exp(-1.6 * progress);
            pcm[i] = (short) Math.max(-32767, Math.min(32767, wave * envelope * 10500));
        }
        return pcm;
    }

    public void stop() {
        synchronized (lock) {
            generation++;
            stopActiveLocked();
        }
    }

    private void stopActiveLocked() {
        if (active != null) {
            try { active.stop(); } catch (Exception ignored) {}
            try { active.release(); } catch (Exception ignored) {}
            active = null;
        }
    }

    @Override public void close() {
        synchronized (lock) {
            if (closed) return;
            closed = true;
            generation++;
            stopActiveLocked();
        }
        worker.shutdownNow();
    }
}
