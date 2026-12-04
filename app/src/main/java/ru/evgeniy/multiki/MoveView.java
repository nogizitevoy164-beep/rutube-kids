package ru.evgeniy.multiki;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Простой мишка показывает движение. Мягкие цвета, без мигания. */
public class MoveView extends View {
    public static final int REACH = 0, HOP = 1, TURN = 2, MARCH = 3, DANCE = 4, BREATH = 5, DONE = 6;
    private int mode = REACH;
    private long t0 = System.currentTimeMillis();
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint limb = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MoveView(Context c, AttributeSet a) {
        super(c, a);
        body.setColor(Color.parseColor("#C98A4B"));
        face.setColor(Color.parseColor("#3A2A1A"));
        limb.setColor(Color.parseColor("#C98A4B"));
        limb.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setMode(int m) { mode = m; t0 = System.currentTimeMillis(); invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float t = (System.currentTimeMillis() - t0) / 1000f;
        float s = Math.min(w, h) / 6f;
        float cx = w / 2f, cy = h / 2f;
        float wave = (float) Math.sin(t * Math.PI * (mode == BREATH ? 0.25 : 1.0));
        float dy = 0, armUp = 0.3f, legA = 0, rot = 0, scale = 1;
        switch (mode) {
            case REACH: armUp = 0.5f + 0.5f * Math.abs(wave); dy = -s * 0.2f * Math.abs(wave); break;
            case HOP: dy = -s * 0.8f * Math.abs(wave); armUp = 0.6f; break;
            // Не вращаем персонажа на 360°: на телефоне он выглядит перевёрнутым.
            // Показываем безопасное покачивание корпуса.
            case TURN: rot = 12f * wave; break;
            case MARCH: legA = wave; armUp = 0.2f; break;
            case DANCE: rot = 12f * wave; armUp = 0.5f + 0.5f * wave; dy = -s * 0.2f * Math.abs(wave); break;
            case BREATH: scale = 1f + 0.06f * wave; armUp = 0.2f; break;
            default: armUp = 1f;
        }
        limb.setStrokeWidth(s * 0.35f);
        c.save();
        c.translate(cx, cy + dy);
        c.rotate(rot);
        c.scale(scale, scale);
        float ay = -s * armUp * 1.6f;
        c.drawLine(-s * 0.6f, -s * 0.2f, -s * 1.4f, ay, limb);
        c.drawLine(s * 0.6f, -s * 0.2f, s * 1.4f, ay, limb);
        c.drawLine(-s * 0.35f, s * 0.8f, -s * 0.5f, s * (1.8f - 0.4f * Math.max(0, legA)), limb);
        c.drawLine(s * 0.35f, s * 0.8f, s * 0.5f, s * (1.8f - 0.4f * Math.max(0, -legA)), limb);
        c.drawOval(-s * 0.8f, -s * 0.5f, s * 0.8f, s * 1.0f, body);
        c.drawCircle(0, -s * 1.1f, s * 0.7f, body);
        c.drawCircle(-s * 0.55f, -s * 1.65f, s * 0.25f, body);
        c.drawCircle(s * 0.55f, -s * 1.65f, s * 0.25f, body);
        c.drawCircle(-s * 0.25f, -s * 1.2f, s * 0.08f, face);
        c.drawCircle(s * 0.25f, -s * 1.2f, s * 0.08f, face);
        c.drawCircle(0, -s * 0.95f, s * 0.1f, face);
        c.restore();
        if (mode != DONE) postInvalidateOnAnimation();
    }
}
