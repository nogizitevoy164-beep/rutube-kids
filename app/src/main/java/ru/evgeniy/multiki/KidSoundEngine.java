package ru.evgeniy.multiki;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Постоянный низколатентный аудиопоток для детского инструмента. */
public final class KidSoundEngine implements AutoCloseable {
    private static final int SAMPLE_RATE = 44100;
    private final Object lock = new Object();
    private Thread worker;
    private AudioTrack track;
    private Request pending;
    private boolean closed;

    public KidSoundEngine() {
        worker = new Thread(this::run, "kid-sounds");
        worker.setDaemon(true);
        worker.start();
    }

    public void playNote(int index) {
        if (index < 0 || index >= PianoModel.NOTE_FREQUENCIES.length) return;
        enqueue(new Request(PianoModel.noteFrequency(index), 760, 0));
    }

    public void playChildSound(int index) {
        if (index < 0 || index >= PianoModel.CHILD_SOUND_NAMES.length) return;
        enqueue(new Request(190 + index * 36, 520, index + 1));
    }

    private void enqueue(Request request) {
        synchronized (lock) {
            if (closed) return;
            pending = request; // последний тап заменяет устаревший, откликаемся сразу.
            if (track != null) {
                try { track.pause(); track.flush(); track.play(); } catch (Exception ignored) {}
            }
            lock.notifyAll();
        }
    }

    private void run() {
        try {
            int min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            track = new AudioTrack(attrs, format, Math.max(min * 2, SAMPLE_RATE / 3),
                    AudioTrack.MODE_STREAM, 0);
            track.play();
            while (true) {
                Request request;
                synchronized (lock) {
                    while (!closed && pending == null) lock.wait();
                    if (closed) return;
                    request = pending;
                    pending = null;
                }
                short[] pcm = synthesize(request.frequency, request.durationMs, request.effect);
                int offset = 0;
                while (offset < pcm.length) {
                    synchronized (lock) {
                        if (closed || pending != null) break;
                    }
                    int count = Math.min(1024, pcm.length - offset);
                    int written = track.write(pcm, offset, count, AudioTrack.WRITE_BLOCKING);
                    if (written <= 0) break;
                    offset += written;
                }
            }
        } catch (Exception ignored) {
            // На устройстве без рабочего аудиовыхода музыкальный экран всё равно доступен.
        } finally {
            synchronized (lock) {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) {}
                    try { track.release(); } catch (Exception ignored) {}
                    track = null;
                }
            }
        }
    }

    private short[] synthesize(double baseFrequency, int durationMs, int effect) {
        int samples = SAMPLE_RATE * durationMs / 1000;
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            double t = i / (double) SAMPLE_RATE;
            double p = i / (double) Math.max(1, samples - 1);
            double frequency = baseFrequency;
            double wave;
            if (effect == 0) {
                double body = Math.sin(2 * Math.PI * frequency * t)
                        + 0.32 * Math.sin(2 * Math.PI * frequency * 2 * t)
                        + 0.14 * Math.sin(2 * Math.PI * frequency * 3 * t)
                        + 0.06 * Math.sin(2 * Math.PI * frequency * 4 * t);
                wave = body * Math.exp(-1.25 * p);
            } else {
                double glide = effect == 5 ? 1.28 - 0.52 * p : 0.78 + 0.5 * p;
                if (effect == 9) glide = 1.0;
                frequency *= glide;
                wave = (effect == 4 || effect == 7 || effect == 12)
                        ? Math.signum(Math.sin(2 * Math.PI * frequency * t)) * 0.64
                        : Math.sin(2 * Math.PI * frequency * t)
                        + 0.24 * Math.sin(2 * Math.PI * frequency * 2 * t);
                if (effect == 11) wave += 0.25 * Math.sin(2 * Math.PI * frequency * 5 * t);
            }
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.008));
            double release = Math.min(1.0, (samples - i) / (SAMPLE_RATE * 0.20));
            double envelope = Math.max(0, Math.min(attack, release));
            pcm[i] = (short) Math.max(-32767, Math.min(32767, wave * envelope * 9200));
        }
        return pcm;
    }

    public void stop() {
        synchronized (lock) {
            pending = null;
            if (track != null) {
                try { track.pause(); track.flush(); } catch (Exception ignored) {}
            }
        }
    }

    @Override public void close() {
        synchronized (lock) {
            if (closed) return;
            closed = true;
            pending = null;
            lock.notifyAll();
        }
        try { worker.join(300); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }

    private static final class Request {
        final double frequency; final int durationMs; final int effect;
        Request(double frequency, int durationMs, int effect) {
            this.frequency = frequency; this.durationMs = durationMs; this.effect = effect;
        }
    }
}
