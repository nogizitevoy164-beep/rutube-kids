package ru.evgeniy.multiki;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/** Короткий приятный звук без файлов: подтверждение «посадили» любимый мульт. */
public class Chime {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void play() {
        play(new int[]{523, 659, 784}, 110);
    }

    public static void bloom() {
        play(new int[]{392, 523, 659, 784}, 90);
    }

    public static void soft() {
        play(new int[]{440, 554}, 120);
    }

    private static void play(int[] hz, int msEach) {
        new Thread(() -> {
            try {
                int sample = 22050;
                int total = 0;
                int gap = (int) (sample * 0.02);
                int nEach = sample * msEach / 1000;
                total = hz.length * nEach + (hz.length - 1) * gap;
                short[] pcm = new short[total];
                int o = 0;
                for (int i = 0; i < hz.length; i++) {
                    double step = 2 * Math.PI * hz[i] / sample;
                    for (int s = 0; s < nEach; s++) {
                        double env = 1.0;
                        if (s < 200) env = s / 200.0;
                        int tail = nEach - s;
                        if (tail < 400) env *= tail / 400.0;
                        pcm[o++] = (short) (Math.sin(step * s) * 0.28 * env * 32767);
                    }
                    if (i < hz.length - 1) o += gap;
                }
                int min = AudioTrack.getMinBufferSize(sample,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, sample,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(min, total * 2), AudioTrack.MODE_STATIC);
                t.write(pcm, 0, pcm.length);
                t.play();
                long wait = total * 1000L / sample + 80;
                try { Thread.sleep(wait); } catch (InterruptedException ignored) {}
                t.release();
            } catch (Exception ignored) {}
        }, "chime").start();
    }
}
