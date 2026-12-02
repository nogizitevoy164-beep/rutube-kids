package ru.evgeniy.multiki;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

public class WatchTimer {
    public interface Listener { void onTick(long remainingMs, boolean expired); }

    private static WatchTimer inst;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private long usedMs;
    private long limitMs;
    private boolean playing;
    private long playStartedAt;
    private long eyeUsedMs;
    private long eyeStartedAt;

    public static synchronized WatchTimer get(Context c) {
        if (inst == null) inst = new WatchTimer();
        inst.limitMs = Prefs.timerMinutes(c) * 60_000L;
        return inst;
    }

    public void setLimitMinutes(Context c, int minutes) {
        Prefs.setTimerMinutes(c, minutes);
        limitMs = minutes * 60_000L;
        notifyTick();
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
        l.onTick(remainingMs(), isExpired());
    }

    public void removeListener(Listener l) { listeners.remove(l); }

    public synchronized void setPlaying(boolean play) {
        if (play == playing) return;
        boolean was = playing;
        if (was) {
            long now = System.currentTimeMillis();
            usedMs += Math.max(0, now - playStartedAt);
            eyeUsedMs += Math.max(0, now - eyeStartedAt);
        }
        playing = play && !isExpired();
        if (playing) {
            playStartedAt = System.currentTimeMillis();
            eyeStartedAt = playStartedAt;
            handler.post(tick);
        } else {
            handler.removeCallbacks(tick);
        }
        notifyTick();
    }

    public synchronized boolean isExpired() { return remainingMs() <= 0; }

    public synchronized long remainingMs() {
        long used = usedMs;
        if (playing) used += Math.max(0, System.currentTimeMillis() - playStartedAt);
        return Math.max(0, limitMs - used);
    }

    public synchronized void reset() {
        usedMs = 0;
        if (playing) playStartedAt = System.currentTimeMillis();
        notifyTick();
    }

    public synchronized boolean shouldEyeBreak(Context c) {
        int min = Prefs.eyeBreakMinutes(c);
        if (min <= 0) return false;
        long used = eyeUsedMs;
        if (playing) used += Math.max(0, System.currentTimeMillis() - eyeStartedAt);
        return used >= min * 60_000L;
    }

    public synchronized void resetEyeBreak() {
        eyeUsedMs = 0;
        eyeStartedAt = System.currentTimeMillis();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (isExpired()) {
                // Серию не режем: только сообщаем, плеер досмотрит и откроет мягкое окончание.
                notifyTick();
                handler.postDelayed(this, 1000);
                return;
            }
            notifyTick();
            handler.postDelayed(this, 1000);
        }
    };

    private void notifyTick() {
        long rem = remainingMs();
        boolean exp = rem <= 0;
        for (Listener l : new ArrayList<>(listeners)) l.onTick(rem, exp);
    }
}
