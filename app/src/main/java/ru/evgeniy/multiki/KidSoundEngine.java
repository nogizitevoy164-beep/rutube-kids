package ru.evgeniy.multiki;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;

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
        enqueue(new Request(PianoModel.noteFrequency(index), 760, 0, index));
    }

    public void playChildSound(int index) {
        if (index < 0 || index >= PianoModel.CHILD_SOUND_NAMES.length) return;
        enqueue(new Request(190 + index * 36, 620, index + 1, index));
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
            // Треть секунды давала заметную задержку после тапа. Держим
            // небольшой запас относительно системного минимума, но не
            // резервируем длинную очередь PCM перед детским звуком.
            int buffer = Math.max(min * 2, SAMPLE_RATE / 10);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                track = new AudioTrack.Builder()
                        .setAudioAttributes(attrs)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(buffer)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                        .build();
            } else {
                track = new AudioTrack(attrs, format, buffer, AudioTrack.MODE_STREAM, 0);
            }
            // Готовим короткие профили заранее. Синтез в момент тапа давал
            // заметную задержку на недорогих телефонах и делал звук рваным.
            short[][] noteCache = new short[PianoModel.NOTE_FREQUENCIES.length][];
            for (int i = 0; i < noteCache.length; i++) {
                noteCache[i] = synthesizeNote(PianoModel.NOTE_FREQUENCIES[i], 760);
            }
            short[][] childCache = new short[PianoModel.CHILD_SOUND_NAMES.length][];
            for (int i = 0; i < childCache.length; i++) {
                childCache[i] = synthesizeChild(i, 620);
            }
            track.play();
            while (true) {
                Request request;
                synchronized (lock) {
                    while (!closed && pending == null) lock.wait();
                    if (closed) return;
                    request = pending;
                    pending = null;
                }
                short[] pcm;
                if (request.effect == 0 && request.index >= 0 && request.index < noteCache.length) {
                    pcm = noteCache[request.index];
                } else if (request.effect > 0 && request.index >= 0 && request.index < childCache.length) {
                    pcm = childCache[request.index];
                } else {
                    pcm = request.effect == 0
                            ? synthesizeNote(request.frequency, request.durationMs)
                            : synthesizeChild(request.effect - 1, request.durationMs);
                }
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

    private short[] synthesizeNote(double baseFrequency, int durationMs) {
        int samples = SAMPLE_RATE * durationMs / 1000;
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            double t = i / (double) SAMPLE_RATE;
            double p = i / (double) Math.max(1, samples - 1);
            double frequency = baseFrequency;
            double body = Math.sin(2 * Math.PI * frequency * t)
                    + 0.32 * Math.sin(2 * Math.PI * frequency * 2 * t)
                    + 0.14 * Math.sin(2 * Math.PI * frequency * 3 * t)
                    + 0.06 * Math.sin(2 * Math.PI * frequency * 4 * t);
            double wave = body * Math.exp(-1.25 * p);
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.008));
            double release = Math.min(1.0, (samples - i) / (SAMPLE_RATE * 0.20));
            double envelope = Math.max(0, Math.min(attack, release));
            pcm[i] = (short) Math.max(-32767, Math.min(32767, wave * envelope * 9200));
        }
        return pcm;
    }

    /** Отдельные тембровые профили. Это не один тон с разной частотой. */
    private short[] synthesizeChild(int kind, int durationMs) {
        int samples = SAMPLE_RATE * durationMs / 1000;
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            double t = i / (double) SAMPLE_RATE;
            double p = i / (double) Math.max(1, samples - 1);
            double wave;
            switch (kind) {
                case 0: // кот: жалобный подъём и спад
                    wave = voiced(520 - 230 * p + 70 * Math.sin(2 * Math.PI * 4 * t), t, 3, 0.78);
                    break;
                case 1: // пёс: два коротких резких лая
                    wave = (burst(p, .06, .23) + burst(p, .34, .51))
                            * (noise(i) * .55 + Math.signum(Math.sin(2 * Math.PI * 170 * t)) * .85);
                    break;
                case 2: // лягушка: пульсирующее кваканье
                    wave = (Math.sin(2 * Math.PI * 180 * t) + .55 * Math.sin(2 * Math.PI * 360 * t))
                            * (0.2 + .8 * pulse(p, 5));
                    break;
                case 3: // птичка: быстрый щебет
                    wave = Math.sin(2 * Math.PI * (900 + 1500 * p) * t) * (0.25 + .75 * pulse(p, 12));
                    break;
                case 4: // корова: низкий гул с вибрато
                    wave = voiced(92 + 12 * Math.sin(2 * Math.PI * 4 * t), t, 5, 1.0);
                    break;
                case 5: // поросёнок: короткое носовое хрюканье
                    wave = voiced(310 + 120 * Math.sin(2 * Math.PI * 7 * t), t, 6, 0.9) * pulse(p, 4);
                    break;
                case 6: // лев: низкий рычащий тембр
                    wave = voiced(68 + 35 * p, t, 6, 1.0) + noise(i) * .38;
                    break;
                case 7: // слон: трубный восходящий сигнал
                    wave = voiced(170 + 420 * p, t, 3, 1.0) + Math.sin(2 * Math.PI * 520 * t) * .22;
                    break;
                case 8: // колокольчик
                    wave = Math.sin(2 * Math.PI * 880 * t) + .35 * Math.sin(2 * Math.PI * 1760 * t);
                    break;
                case 9: // барабан
                    wave = noise(i) * Math.exp(-10 * p) + Math.sin(2 * Math.PI * 90 * t) * Math.exp(-7 * p);
                    break;
                case 10: // пузырьки
                    wave = Math.sin(2 * Math.PI * (260 + 900 * p) * t) * pulse(p, 9);
                    break;
                default: // ракета
                    wave = noise(i) * .18 + Math.sin(2 * Math.PI * (100 + 700 * p) * t) * (.35 + .65 * p);
                    break;
            }
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.012));
            double release = Math.min(1.0, (samples - i) / (SAMPLE_RATE * 0.16));
            double envelope = Math.max(0, Math.min(attack, release));
            pcm[i] = (short) Math.max(-32767, Math.min(32767, wave * envelope * 10500));
        }
        return pcm;
    }

    private double voiced(double frequency, double t, int harmonics, double strength) {
        double out = 0;
        for (int h = 1; h <= harmonics; h++) out += Math.sin(2 * Math.PI * frequency * h * t) / h;
        return out * strength;
    }

    private double burst(double p, double from, double to) {
        return p >= from && p <= to ? Math.sin((p - from) / (to - from) * Math.PI) : 0;
    }

    private double pulse(double p, int count) {
        return Math.max(0, Math.sin(Math.PI * p * count));
    }

    private double noise(int i) {
        int x = i * 1103515245 + 12345;
        return ((x >>> 16) & 0x7fff) / 16384.0 - 1.0;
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
        final double frequency; final int durationMs; final int effect; final int index;
        Request(double frequency, int durationMs, int effect) {
            this(frequency, durationMs, effect, -1);
        }
        Request(double frequency, int durationMs, int effect, int index) {
            this.frequency = frequency; this.durationMs = durationMs;
            this.effect = effect; this.index = index;
        }
    }
}
