package ru.evgeniy.multiki;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Короткая анимированная разминка: взгляд вдаль, бабочка по кругу и восьмёрке, моргание, ладошки. */
public class EyeBreakView extends View {
    public static final int FAR = 0;
    public static final int CIRCLE = 1;
    public static final int EIGHT = 2;
    public static final int BLINK = 3;
    public static final int PALM = 4;
    public static final int DONE = 5;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int phase = FAR;
    private float phaseT; // 0..1
    private long phaseStart;

    public EyeBreakView(Context c) { super(c); }
    public EyeBreakView(Context c, AttributeSet a) { super(c, a); }

    public void setPhase(int phase) {
        this.phase = phase;
        this.phaseStart = SystemClock.uptimeMillis();
        this.phaseT = 0;
        invalidate();
    }

    public int phase() { return phase; }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (phaseStart == 0) phaseStart = now;
        phaseT = Math.min(1f, (now - phaseStart) / 1000f); // overwritten by activity duration; visual uses clock
        float t = (now - phaseStart) / 1000f;
        drawSky(c, w, h);
        if (phase == PALM) {
            drawPalm(c, w, h, t);
        } else if (phase == FAR) {
            drawFar(c, w, h, t);
            drawFox(c, w, h, false, 0);
        } else if (phase == BLINK) {
            float blink = blinkAmount(t);
            drawFox(c, w, h, true, blink);
        } else if (phase == CIRCLE || phase == EIGHT) {
            drawFox(c, w, h, false, 0);
            drawButterfly(c, w, h, t, phase == EIGHT);
        } else {
            drawFox(c, w, h, false, 0);
        }
        postInvalidateOnAnimation();
    }

    private void drawSky(Canvas c, int w, int h) {
        paint.setStyle(Paint.Style.FILL);
        if (phase == PALM) {
            int dark = Math.min(220, 40 + (int) (180 * Math.min(1f, (SystemClock.uptimeMillis() - phaseStart) / 1500f)));
            paint.setColor(0xFF102018 | (dark << 24)); // will override
            paint.setColor((dark << 24) | 0x00102018);
            c.drawColor(0xFF0D1B12);
            return;
        }
        paint.setColor(0xFFB3E5FC);
        c.drawRect(0, 0, w, h, paint);
        paint.setColor(0xFF81D4FA);
        c.drawRect(0, h * 0.55f, w, h, paint);
        // Дальнее окошко / горизонт
        paint.setColor(0xFFA5D6A7);
        c.drawRect(0, h * 0.72f, w, h, paint);
        // Солнце далеко
        paint.setColor(0xFFFFF59D);
        c.drawCircle(w * 0.82f, h * 0.18f, Math.min(w, h) * 0.07f, paint);
    }

    private void drawFar(Canvas c, int w, int h, float t) {
        // Окно и дерево вдали — ребёнок смотрит «за экран».
        float d = getResources().getDisplayMetrics().density;
        float left = w * 0.58f, top = h * 0.16f, rw = w * 0.32f, rh = h * 0.42f;
        paint.setColor(0xFF6D4C41);
        c.drawRoundRect(new RectF(left, top, left + rw, top + rh), 8, 8, paint);
        paint.setColor(0xFFBBDEFB);
        RectF inner = new RectF(left + 10, top + 10, left + rw - 10, top + rh - 10);
        c.drawRect(inner, paint);
        paint.setColor(0xFF81C784);
        c.drawRect(inner.left, inner.centerY() + 20, inner.right, inner.bottom, paint);
        paint.setColor(0xFF43A047);
        c.drawCircle(inner.centerX() + 20, inner.centerY() - 10, 28 * d, paint);
        paint.setColor(0xFF6D4C41);
        c.drawRect(inner.centerX() + 16, inner.centerY() + 10, inner.centerX() + 24, inner.bottom, paint);
        paint.setStrokeWidth(6 * d);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xFF5D4037);
        c.drawLine(inner.centerX(), inner.top, inner.centerX(), inner.bottom, paint);
        c.drawLine(inner.left, inner.centerY(), inner.right, inner.centerY(), paint);
        paint.setStyle(Paint.Style.FILL);
        // Мягкая стрелка «посмотри туда»
        float pulse = 0.7f + 0.3f * (float) Math.sin(t * 3);
        paint.setColor((((int) (180 * pulse)) << 24) | 0x00FFFFFF);
        Path arrow = new Path();
        float ax = left - 20 * d, ay = top + rh / 2;
        arrow.moveTo(ax, ay);
        arrow.lineTo(ax - 36 * d, ay - 18 * d);
        arrow.lineTo(ax - 36 * d, ay + 18 * d);
        arrow.close();
        c.drawPath(arrow, paint);
    }

    private void drawFox(Canvas c, int w, int h, boolean blinkPhase, float closed) {
        float d = getResources().getDisplayMetrics().density;
        float cx = w * 0.28f;
        float cy = h * 0.62f;
        float s = Math.min(w, h) * 0.18f;
        // Тело
        paint.setColor(0xFFEF6C00);
        c.drawCircle(cx, cy, s, paint);
        paint.setColor(0xFFFFE0B2);
        c.drawCircle(cx, cy + s * 0.15f, s * 0.55f, paint);
        // Уши
        paint.setColor(0xFFEF6C00);
        Path ear = new Path();
        ear.moveTo(cx - s * 0.55f, cy - s * 0.4f);
        ear.lineTo(cx - s * 0.9f, cy - s * 1.25f);
        ear.lineTo(cx - s * 0.15f, cy - s * 0.7f);
        ear.close();
        c.drawPath(ear, paint);
        Path ear2 = new Path();
        ear2.moveTo(cx + s * 0.55f, cy - s * 0.4f);
        ear2.lineTo(cx + s * 0.9f, cy - s * 1.25f);
        ear2.lineTo(cx + s * 0.15f, cy - s * 0.7f);
        ear2.close();
        c.drawPath(ear2, paint);
        // Глаза
        float eyeY = cy - s * 0.18f;
        float eyeR = s * 0.18f;
        drawEye(c, cx - s * 0.32f, eyeY, eyeR, closed);
        drawEye(c, cx + s * 0.32f, eyeY, eyeR, closed);
        // Нос / улыбка
        paint.setColor(0xFF4E342E);
        c.drawCircle(cx, cy + s * 0.12f, s * 0.08f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4 * d);
        paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(cx - s * 0.28f, cy + s * 0.1f, cx + s * 0.28f, cy + s * 0.42f), 20, 140, false, paint);
        paint.setStyle(Paint.Style.FILL);
        if (blinkPhase) {
            // Подсказка моргания — две дуги сверху
            paint.setColor(0xAAFFFFFF);
            float yy = cy - s * 1.15f + 6 * (float) Math.sin(SystemClock.uptimeMillis() / 120.0);
            c.drawCircle(cx - s * 0.2f, yy, 6 * d, paint);
            c.drawCircle(cx + s * 0.2f, yy, 6 * d, paint);
        }
    }

    private void drawEye(Canvas c, float x, float y, float r, float closed) {
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, r, paint);
        paint.setColor(0xFF3E2723);
        float open = 1f - Math.max(0f, Math.min(1f, closed));
        if (open < 0.15f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.35f);
            c.drawLine(x - r, y, x + r, y, paint);
            paint.setStyle(Paint.Style.FILL);
        } else {
            c.drawCircle(x, y, r * 0.45f * open, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(x + r * 0.18f, y - r * 0.18f, r * 0.15f * open, paint);
        }
    }

    private float blinkAmount(float t) {
        // Несколько полных морганий за фазу.
        float cycle = (float) ((t % 0.7f) / 0.7f);
        if (cycle < 0.25f) return cycle / 0.25f;
        if (cycle < 0.5f) return 1f - (cycle - 0.25f) / 0.25f;
        return 0f;
    }

    private void drawButterfly(Canvas c, int w, int h, float t, boolean eight) {
        float cx = w * 0.62f;
        float cy = h * 0.42f;
        float rx = w * 0.18f;
        float ry = h * 0.16f;
        float x, y;
        if (!eight) {
            x = cx + (float) Math.cos(t * 1.3) * rx;
            y = cy + (float) Math.sin(t * 1.3) * ry;
        } else {
            // Лемниската (восьмёрка)
            double a = t * 1.4;
            x = cx + (float) (Math.sin(a) * rx);
            y = cy + (float) (Math.sin(a) * Math.cos(a) * ry * 1.4);
        }
        float d = getResources().getDisplayMetrics().density;
        float flap = 0.7f + 0.3f * (float) Math.sin(t * 18);
        paint.setColor(0xFFAB47BC);
        // Крылья
        c.save();
        c.translate(x, y);
        c.scale(flap, 1f);
        c.drawOval(new RectF(-22 * d, -16 * d, 0, 4 * d), paint);
        c.drawOval(new RectF(0, -16 * d, 22 * d, 4 * d), paint);
        paint.setColor(0xFFCE93D8);
        c.drawOval(new RectF(-18 * d, 0, 0, 16 * d), paint);
        c.drawOval(new RectF(0, 0, 18 * d, 16 * d), paint);
        c.restore();
        paint.setColor(0xFF4A148C);
        c.drawCircle(x, y, 5 * d, paint);
        // Усики
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * d);
        c.drawLine(x, y - 4 * d, x - 8 * d, y - 16 * d, paint);
        c.drawLine(x, y - 4 * d, x + 8 * d, y - 16 * d, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPalm(Canvas c, int w, int h, float t) {
        float d = getResources().getDisplayMetrics().density;
        paint.setColor(0xFFFFCC80);
        float cx = w / 2f;
        float cy = h / 2f;
        float s = Math.min(w, h) * 0.22f;
        // Две ладошки
        drawHand(c, cx - s * 0.7f, cy, s, true);
        drawHand(c, cx + s * 0.7f, cy, s, false);
        paint.setColor(0x66FFFFFF);
        float a = 0.4f + 0.3f * (float) Math.sin(t * 1.5);
        paint.setColor(((int) (a * 255) << 24) | 0x00FFF8E1);
        c.drawCircle(cx, cy, s * 0.35f, paint);
    }

    private void drawHand(Canvas c, float cx, float cy, float s, boolean left) {
        paint.setColor(0xFFFFCC80);
        c.drawCircle(cx, cy, s * 0.55f, paint);
        float dir = left ? -1 : 1;
        for (int i = -2; i <= 2; i++) {
            float x = cx + dir * 4 + i * s * 0.16f;
            RectF f = new RectF(x - s * 0.09f, cy - s * 1.05f, x + s * 0.09f, cy - s * 0.2f);
            c.drawRoundRect(f, 12, 12, paint);
        }
    }
}
