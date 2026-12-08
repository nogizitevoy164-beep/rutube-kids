package ru.evgeniy.multiki;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.OverScroller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Calendar;

/**
 * Карта приключений: обложки мультфильмов идут по понятному маршруту и не пересекаются.
 */
public class GardenView extends View {
    public interface Listener {
        void onPlay(Favorites.Item item);
        void onConfirm(Favorites.Item item);
        void onRemoveRequest(Favorites.Item item);
        void onDrop(Favorites.Item item, String shape);
    }

    static class Fruit {
        Favorites.Item item;
        TreeLayout.Slot slot;
        boolean bud;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final List<Fruit> fruits = new ArrayList<>();
    private final Map<String, Bitmap> thumbs = new HashMap<>();
    private final Bitmap storybookBackground;
    private Listener listener;
    private int careCount;
    private float treeGrow = 1f;
    private int lastTrees = -1;
    private List<Favorites.Item> grown = new ArrayList<>();
    private List<Favorites.Item> buds = new ArrayList<>();
    private TreeLayout.Orchard orchard;
    private float plantScale = 1f;
    private String plantId;
    private float spark;
    private ValueAnimator plantAnimator;
    private ValueAnimator sparkAnimator;
    private ValueAnimator treeAnimator;
    private Fruit pressed;
    private float pressAnim = 1f;
    private float scroll;
    private float downX, downY, lastX;
    private boolean dragging;
    private final OverScroller scroller;
    private VelocityTracker vt;
    private final int touchSlop;
    private final int longMs = ViewConfiguration.getLongPressTimeout() + 250;
    private final float d;
    private final Runnable longPress = () -> {
        if (pressed != null && !dragging && listener != null) {
            listener.onRemoveRequest(pressed.item);
            pressed = null;
            invalidate();
        }
    };

    public GardenView(Context c) { this(c, null); }
    public GardenView(Context c, AttributeSet a) { this(c, a, 0); }
    public GardenView(Context c, AttributeSet a, int s) {
        super(c, a, s);
        d = getResources().getDisplayMetrics().density;
        storybookBackground = BitmapFactory.decodeResource(getResources(), R.drawable.garden_storybook_bg);
        scroller = new OverScroller(c);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        setClickable(true);
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setListener(Listener l) { listener = l; }
    public void setCareCount(int n) { careCount = Math.max(0, n); invalidate(); describe(); }

    public void setGrown(List<Favorites.Item> items) {
        grown = new ArrayList<>();
        if (items != null) for (Favorites.Item it : items) if (it != null && Favorites.GROWN.equals(it.status)) grown.add(it);
        layoutFruits();
    }

    public void setBuds(List<Favorites.Item> items) {
        buds = items == null ? new ArrayList<>() : new ArrayList<>(items);
        // Подсказок не больше трёх, чтобы не путать ребёнка.
        if (buds.size() > 3) buds = new ArrayList<>(buds.subList(0, 3));
        layoutFruits();
    }

    public void setThumb(String id, Bitmap b) {
        if (id == null) return;
        if (b == null) thumbs.remove(id); else thumbs.put(id, b);
        invalidate();
    }

    public boolean isEmpty() { return grown.isEmpty() && buds.isEmpty(); }
    public int treeCount() { return orchard == null ? 0 : orchard.trees; }

    public void previewDrag(Favorites.Item item, float x, float y) {}
    public void endPreview() {}
    public boolean acceptDrop(float x, float y, Favorites.Item item) {
        if (item == null) return false;
        if (listener != null) listener.onDrop(item, Favorites.APPLE);
        return true;
    }

    /** Анимация посадки: плод вырастает с пружиной, искры, сад прокручивается к нему. */
    public void playPlant(String id) {
        plantId = id;
        Fruit f = find(id);
        if (f != null) scrollToTree(f.slot.tree);
        cancelAnimations();
        plantAnimator = ValueAnimator.ofFloat(0.1f, 1.22f, 0.94f, 1f);
        plantAnimator.setDuration(700);
        plantAnimator.addUpdateListener(v -> { plantScale = (float) v.getAnimatedValue(); invalidate(); });
        plantAnimator.start();
        sparkAnimator = ValueAnimator.ofFloat(1f, 0f);
        sparkAnimator.setDuration(900);
        sparkAnimator.addUpdateListener(v -> { spark = (float) v.getAnimatedValue(); invalidate(); });
        sparkAnimator.start();
    }

    private Fruit find(String id) {
        if (id == null) return null;
        for (Fruit f : fruits) if (f.item != null && id.equals(f.item.id)) return f;
        return null;
    }

    public void scrollToTree(int tree) {
        if (orchard == null) return;
        float target = clampScroll(orchard.treeCenterX(tree) - getWidth() / 2f);
        scroller.forceFinished(true);
        scroller.startScroll((int) scroll, 0, (int) (target - scroll), 0, 450);
        postInvalidateOnAnimation();
    }

    private void layoutFruits() {
        fruits.clear();
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) { invalidate(); describe(); return; }
        List<Favorites.Item> all = new ArrayList<>(grown);
        int grownN = all.size();
        all.addAll(buds);
        orchard = TreeLayout.storyMap(all.size(), w, h, d);
        for (int i = 0; i < orchard.slots.size() && i < all.size(); i++) {
            Fruit f = new Fruit();
            f.item = all.get(i);
            f.slot = orchard.slots.get(i);
            f.bud = i >= grownN || Favorites.BUD.equals(all.get(i).status);
            fruits.add(f);
        }
        scroll = clampScroll(scroll);
        int trees = orchard.trees;
        if (lastTrees >= 0 && trees > lastTrees) {
            if (treeAnimator != null) treeAnimator.cancel();
            treeAnimator = ValueAnimator.ofFloat(0.35f, 1.1f, 1f);
            treeAnimator.setDuration(700);
            treeAnimator.addUpdateListener(v -> { treeGrow = (float) v.getAnimatedValue(); invalidate(); });
            treeAnimator.start();
        } else if (trees <= lastTrees) {
            treeGrow = 1f;
        }
        lastTrees = trees;
        invalidate();
        describe();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        layoutFruits();
    }

    @Override protected void onDetachedFromWindow() {
        cancelAnimations();
        if (vt != null) { vt.recycle(); vt = null; }
        super.onDetachedFromWindow();
    }

    private void cancelAnimations() {
        if (plantAnimator != null) { plantAnimator.cancel(); plantAnimator = null; }
        if (sparkAnimator != null) { sparkAnimator.cancel(); sparkAnimator = null; }
        if (treeAnimator != null) { treeAnimator.cancel(); treeAnimator = null; }
        plantScale = 1f;
        spark = 0f;
        treeGrow = 1f;
    }

    private void describe() {
        int g = 0, b = 0;
        for (Fruit f : fruits) { if (f.bud) b++; else g++; }
        String t;
        if (g == 0 && b == 0) t = "Карта приключений пуста. Добавь мультфильм кнопкой плюс.";
        else t = "Карта приключений. Мультфильмов: " + g + (b > 0 ? ", новых карточек: " + b : "")
                + ". Нажми на карточку, чтобы смотреть.";
        setContentDescription(t);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.HorizontalScrollView");
        info.setClickable(true);
    }

    private float offsetX() {
        if (orchard == null) return 0f;
        float w = getWidth();
        if (orchard.contentW < w) return (w - orchard.contentW) / 2f;
        return -scroll;
    }

    private float clampScroll(float v) {
        if (orchard == null) return 0f;
        float max = Math.max(0f, orchard.contentW - getWidth());
        return Math.max(0f, Math.min(max, v));
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scroll = clampScroll(scroller.getCurrX());
            postInvalidateOnAnimation();
        }
    }

    // ================= Рисование =================

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (orchard == null) layoutFruits();
        if (orchard == null) return;
        boolean night = SunTheme.nightPalette(getContext());
        drawSky(c, w, h, night);
        drawStorybookBackground(c, w, h, night);
        float ox = offsetX();
        c.save();
        c.translate(ox, 0);
        if (storybookBackground == null) drawHills(c, w, h, night);
        if (isEmpty() || orchard.trees == 0) {
            // Луг уже нарисован; «Пока пусто» — оверлей, без ямы и без дерева.
            c.restore();
            return;
        }
        drawStoryMap(c, w, h, night);
        drawFruitLayer(c);
        if (spark > 0.02f) drawSpark(c);
        c.restore();
        if (orchard.trees > 1 || orchard.sapling) drawDots(c, w, h);
    }

    private void drawStoryMap(Canvas c, int w, int h, boolean night) {
        float left = 20 * d;
        float right = Math.max(w, orchard.contentW) - 20 * d;
        float y = orchard.canopyCy + (Math.min(h * .58f, orchard.canopyCy + 142 * d) - orchard.canopyCy) / 2f;
        paint.setColor(night ? 0x663B315C : 0x66FFFFFF);
        paint.setStrokeWidth(18 * d);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        Path route = new Path();
        route.moveTo(left, y);
        route.cubicTo((left + right) * .32f, y - 34 * d, (left + right) * .65f, y + 34 * d, right, y);
        c.drawPath(route, paint);
        paint.setStyle(Paint.Style.FILL);
        for (int col = 0; col < orchard.trees; col++) {
            float x = orchard.treeCenterX(col);
            paint.setColor(col % 2 == 0 ? (night ? 0xFF9B83D1 : 0xFFFFB74D) : (night ? 0xFF6FCB7A : 0xFF6FB6E9));
            c.drawCircle(x, y, 8 * d, paint);
            paint.setColor(0x55FFFFFF);
            c.drawCircle(x - 2 * d, y - 2 * d, 3 * d, paint);
        }
    }

    /** Слой дерева: за ним можно менять фон, не затрагивая интерактивные плоды. */
    private void drawOrchard(Canvas c, int h, boolean night) {
        int stage = TreeLayout.growthStage(careCount);
        for (int t = 0; t < orchard.trees; t++) {
            float g = (t == orchard.trees - 1) ? treeGrow : 1f;
            drawTree(c, orchard.treeCenterX(t), h, stage, g, night, t % 3);
        }
    }

    /** Интерактивный слой: обложка, стебелёк и лист перед плодом. */
    private void drawFruitLayer(Canvas c) {
        for (Fruit f : fruits) drawFruit(c, f);
        for (Fruit f : fruits) drawFruitForeground(c, f);
    }

    private void drawSky(Canvas c, int w, int h, boolean night) {
        int month = Calendar.getInstance().get(Calendar.MONTH);
        boolean winter = month == Calendar.DECEMBER || month <= Calendar.FEBRUARY;
        boolean autumn = month >= Calendar.SEPTEMBER && month <= Calendar.NOVEMBER;
        int top = night ? 0xFF1A1630 : (winter ? 0xFFB7D7EA : autumn ? 0xFFF2D4A8 : 0xFF8ECFF5);
        int bot = night ? 0xFF2A2450 : (winter ? 0xFFEAF4FA : autumn ? 0xFFFFF0D8 : 0xFFE8F6FF);
        paint.setShader(new LinearGradient(0, 0, 0, h, top, bot, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        if (night) {
            paint.setColor(0x66F5C16C);
            c.drawCircle(w - 64 * d, 58 * d, 36 * d, paint);
            paint.setColor(0xFFF5C16C);
            c.drawCircle(w - 64 * d, 58 * d, 22 * d, paint);
        } else {
            paint.setColor(0x55FFF59D);
            c.drawCircle(w - 60 * d, 56 * d, 44 * d, paint);
            paint.setColor(0xFFFFE082);
            c.drawCircle(w - 60 * d, 56 * d, 28 * d, paint);
            float t = (SystemClock.uptimeMillis() % 90000L) / 90000f;
            drawCloud(c, (t * (w + 200 * d)) - 100 * d, 70 * d, 1f);
            drawCloud(c, ((t + 0.5f) % 1f) * (w + 200 * d) - 100 * d, 130 * d, 0.7f);
            postInvalidateDelayed(250);
        }
    }

    private void drawStorybookBackground(Canvas c, int w, int h, boolean night) {
        if (storybookBackground == null) return;
        float scale = Math.max(w / (float) storybookBackground.getWidth(), h / (float) storybookBackground.getHeight());
        float dw = storybookBackground.getWidth() * scale;
        float dh = storybookBackground.getHeight() * scale;
        float left = (w - dw) / 2f;
        float top = (h - dh) / 2f;
        c.drawBitmap(storybookBackground, null, new RectF(left, top, left + dw, top + dh), imgPaint);
        // Иллюстрация остаётся узнаваемой, но не светит ребёнку в глаза ночью.
        // Затемнение лежит только поверх фона, поэтому карточки и маршрут
        // продолжают рисоваться своими контрастными цветами.
        if (night) {
            paint.setColor(0x66302855);
            c.drawRect(0, 0, w, h, paint);
        }
    }

    private void drawGardenLife(Canvas c, int w, int h, boolean night) {
        int count = Math.min(5, careCount / 2);
        if (count <= 0) return;
        float y = orchard.groundY - 38 * d;
        for (int i = 0; i < count; i++) {
            float x = 56 * d + i * 74 * d;
            paint.setColor(night ? 0xFFFFD166 : 0xFFFFB74D);
            c.drawCircle(x, y + (i % 2) * 8 * d, 4 * d, paint);
            paint.setColor(night ? 0xFFFFF3B0 : 0xFFFFE082);
            c.drawCircle(x + 7 * d, y + (i % 2) * 8 * d, 3 * d, paint);
            c.drawCircle(x - 7 * d, y + (i % 2) * 8 * d, 3 * d, paint);
        }
    }

    private void drawCloud(Canvas c, float x, float y, float s) {
        paint.setColor(0xEEFFFFFF);
        c.drawCircle(x, y, 22 * d * s, paint);
        c.drawCircle(x + 24 * d * s, y - 10 * d * s, 26 * d * s, paint);
        c.drawCircle(x + 52 * d * s, y, 20 * d * s, paint);
        c.drawRect(x, y, x + 52 * d * s, y + 18 * d * s, paint);
    }

    private void drawHills(Canvas c, int w, int h, boolean night) {
        float gy = orchard.groundY;
        float right = Math.max(w, orchard.contentW) + w;
        float left = -w;
        Path back = new Path();
        back.moveTo(left, gy - 30 * d);
        for (float x = left; x <= right; x += 220 * d) {
            back.quadTo(x + 110 * d, gy - 80 * d, x + 220 * d, gy - 30 * d);
        }
        back.lineTo(right, h);
        back.lineTo(left, h);
        back.close();
        paint.setColor(night ? 0xFF2F5A38 : 0xFFA5D6A7);
        c.drawPath(back, paint);
        paint.setShader(new LinearGradient(0, gy - 10 * d, 0, h,
                night ? 0xFF3D7A46 : 0xFF7CB342,
                night ? 0xFF245030 : 0xFF558B2F, Shader.TileMode.CLAMP));
        Path front = new Path();
        front.moveTo(left, gy);
        for (float x = left; x <= right; x += 300 * d) {
            front.quadTo(x + 150 * d, gy - 24 * d, x + 300 * d, gy);
        }
        front.lineTo(right, h);
        front.lineTo(left, h);
        front.close();
        c.drawPath(front, paint);
        paint.setShader(null);
        // Заборчик позади деревьев
        paint.setColor(night ? 0x996E4C32 : 0xB396704A);
        paint.setStrokeWidth(3 * d);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float fy = gy - 36 * d;
        c.drawLine(left, fy + 10 * d, right, fy + 10 * d, paint);
        paint.setStyle(Paint.Style.FILL);
        for (float x = left; x <= right; x += 18 * d) {
            c.drawRect(x, fy, x + 3.5f * d, fy + 28 * d, paint);
        }
        // Тропинка только если есть дерево, иначе чистый луг.
        if (!isEmpty() && orchard.trees > 0) {
            paint.setColor(night ? 0x665C4630 : 0x8CB49660);
            for (int t = 0; t < orchard.trees; t++) {
                float tx = orchard.treeCenterX(t);
                c.drawOval(new RectF(tx - 70 * d, gy - 6 * d, tx + 90 * d, gy + 22 * d), paint);
            }
        }
    }

    private void drawEmptyPlot(Canvas c, int w, int h) {
        float gy = orchard.groundY;
        float cx = w / 2f - offsetX();
        paint.setColor(0xC0805C36);
        c.drawOval(new RectF(cx - 48 * d, gy - 8 * d, cx + 48 * d, gy + 16 * d), paint);
        paint.setColor(0xFF5A3C24);
        c.drawCircle(cx, gy + 2 * d, 6 * d, paint);
    }

    private void drawTree(Canvas c, float tx, int h, int stage, float grow, boolean night, int kind) {
        if (kind == 1) { drawPine(c, tx, stage, grow, night); return; }
        if (kind == 2) { drawPalm(c, tx, stage, grow, night); return; }
        float cy = orchard.canopyCy;
        // Яблоня не должна закрывать карточки мультфильмов: крона компактная,
        // но поднята выше, чтобы хорошо читался силуэт дерева.
        float rx = orchard.canopyRx * (0.86f + 0.02f * stage) * grow;
        float ry = orchard.canopyRy * (0.88f + 0.02f * stage) * grow;
        cy -= orchard.canopyRy * 0.12f;
        float base = orchard.groundY + 6 * d;
        float trunkW = Math.max(14 * d, rx * 0.15f) * (0.6f + 0.4f * grow);
        paint.setColor(0x33000000);
        c.drawOval(new RectF(tx - rx * 0.7f, base - 8 * d, tx + rx * 0.7f, base + 10 * d), paint);
        // Ствол
        paint.setShader(new LinearGradient(tx - trunkW, 0, tx + trunkW, 0, 0xFF8D6E63, 0xFF5D4037, Shader.TileMode.CLAMP));
        Path trunk = new Path();
        float crownBase = cy + ry * 0.62f;
        trunk.moveTo(tx - trunkW * 1.1f, base + 4 * d);
        trunk.cubicTo(tx - trunkW * 0.6f, crownBase + ry * 0.18f, tx - trunkW * 0.5f, crownBase + ry * 0.05f, tx - trunkW * 0.35f, crownBase);
        trunk.lineTo(tx + trunkW * 0.35f, crownBase);
        trunk.cubicTo(tx + trunkW * 0.5f, crownBase + ry * 0.05f, tx + trunkW * 0.6f, crownBase + ry * 0.18f, tx + trunkW * 1.1f, base + 4 * d);
        trunk.close();
        c.drawPath(trunk, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0xFF6D4C41);
        paint.setStrokeWidth(trunkW * 0.42f);
        c.drawLine(tx, crownBase, tx - rx * 0.55f, cy + ry * 0.10f, paint);
        c.drawLine(tx, crownBase, tx + rx * 0.55f, cy + ry * 0.06f, paint);
        paint.setStyle(Paint.Style.FILL);
        // Корни и прожилки коры дают стволу естественную опору на земле.
        paint.setColor(0xFF6D4C41);
        Path root = new Path();
        root.moveTo(tx - trunkW * 0.25f, base);
        root.quadTo(tx - rx * 0.26f, base - 2 * d, tx - rx * 0.48f, base + 7 * d);
        root.quadTo(tx - rx * 0.20f, base + 4 * d, tx, base + 2 * d);
        root.quadTo(tx + rx * 0.24f, base + 5 * d, tx + rx * 0.48f, base + 7 * d);
        root.quadTo(tx + trunkW * 0.24f, base - 2 * d, tx - trunkW * 0.25f, base);
        c.drawPath(root, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f * d, trunkW * 0.08f));
        paint.setColor(0x66805A42);
        c.drawLine(tx - trunkW * 0.25f, base - 8 * d, tx - trunkW * 0.10f, crownBase + 4 * d, paint);
        c.drawLine(tx + trunkW * 0.28f, base - 5 * d, tx + trunkW * 0.12f, crownBase + 7 * d, paint);
        paint.setStyle(Paint.Style.FILL);
        // Крона собирается из живых ярусов, а не из одного большого овала:
        // так читаются отдельные ветви и дерево не превращается в «зелёный шар».
        int deep = night ? 0xFF1E5A28 : 0xFF22682C;
        int mid = night ? 0xFF2E7A3A : 0xFF2E8A38;
        int lite = night ? 0xFF4C9A52 : 0xFF5FBE5A;
        paint.setColor(deep);
        c.drawOval(new RectF(tx - rx * 0.78f, cy - ry * 0.94f, tx + rx * 0.78f, cy + ry * 0.84f), paint);
        paint.setColor(mid);
        c.drawOval(new RectF(tx - rx * 0.58f, cy - ry * 0.98f, tx + rx * 0.58f, cy - ry * 0.18f), paint);
        c.drawOval(new RectF(tx - rx * 0.92f, cy - ry * 0.38f, tx - rx * 0.08f, cy + ry * 0.46f), paint);
        c.drawOval(new RectF(tx + rx * 0.08f, cy - ry * 0.38f, tx + rx * 0.92f, cy + ry * 0.46f), paint);
        c.drawOval(new RectF(tx - rx * 0.62f, cy + ry * 0.12f, tx + rx * 0.62f, cy + ry * 0.72f), paint);
        // Листья поверх силуэта
        float leafR = Math.min(rx, ry) * 0.16f;
        int[] cols = {mid, lite, night ? 0xFF3D8A44 : 0xFF43A047, night ? 0xFF6AAA66 : 0xFF81C784};
        for (int i = 0; i < 18; i++) {
            double a = i * 0.7 + i * 0.13;
            float rad = (float) Math.sqrt((i % 7) / 6.5f);
            float lx = tx + (float) Math.cos(a) * rx * rad * 0.92f;
            float ly = cy + (float) Math.sin(a) * ry * rad * 0.92f;
            paint.setColor(cols[i % cols.length]);
            c.drawOval(new RectF(lx - leafR, ly - leafR * 0.65f, lx + leafR, ly + leafR * 0.65f), paint);
        }
        paint.setColor(0x33FFFFFF);
        c.drawCircle(tx - rx * 0.35f, cy - ry * 0.55f, Math.min(rx, ry) * 0.16f, paint);
        // Маленькие красные яблочки на листве делают дерево узнаваемым,
        // не путая их с крупными ягодами-обложками мультфильмов.
        for (int i = 0; i < 5; i++) {
            double a = i * 2.4 + 0.35;
            float px = tx + (float) Math.cos(a) * rx * 0.60f;
            float py = cy + (float) Math.sin(a) * ry * 0.52f;
            paint.setColor(0xFFE95D58);
            c.drawCircle(px, py, 4.2f * d, paint);
            paint.setColor(0xFF558B45);
            c.drawOval(new RectF(px + 1 * d, py - 6 * d, px + 5 * d, py - 3 * d), paint);
        }
    }

    private void drawPine(Canvas c, float tx, int stage, float grow, boolean night) {
        float base = orchard.groundY;
        // Ёлка должна быть компактной и широкой: высокая тонкая «палка»
        // визуально ломает сцену и оставляет плоды висеть над кроной.
        float height = orchard.canopyRy * 1.18f * grow;
        float half = orchard.canopyRx * 0.68f * grow;
        float trunkW = Math.max(12 * d, half * 0.12f);
        paint.setColor(0xFF76513A);
        c.drawRoundRect(new RectF(tx - trunkW, base - height * 0.16f, tx + trunkW, base + 8 * d), 6 * d, 6 * d, paint);
        int dark = night ? 0xFF234A38 : 0xFF245B3A;
        int mid = night ? 0xFF376E4B : 0xFF34764A;
        int light = night ? 0xFF5D8B5D : 0xFF5D9E67;
        // Неровные ярусы ветвей с округлыми концами, без треугольников.
        for (int i = 0; i < 5; i++) {
            float y = base - height * (0.24f + i * 0.145f);
            float w = half * (0.48f + i * 0.13f);
            Path branch = new Path();
            branch.moveTo(tx, y - height * 0.16f);
            branch.cubicTo(tx - w * 0.42f, y - height * 0.07f, tx - w * 0.82f, y + height * 0.02f, tx - w, y + height * 0.09f);
            branch.quadTo(tx - w * 0.70f, y + height * 0.19f, tx, y + height * 0.10f);
            branch.cubicTo(tx + w * 0.70f, y + height * 0.19f, tx + w * 0.82f, y + height * 0.02f, tx + w, y + height * 0.09f);
            branch.quadTo(tx + w * 0.42f, y - height * 0.07f, tx, y - height * 0.16f);
            branch.close();
            paint.setColor(i % 2 == 0 ? dark : mid);
            c.drawPath(branch, paint);
            paint.setColor(light);
            c.drawOval(new RectF(tx - w * 0.48f, y - height * 0.02f, tx - w * 0.12f, y + height * 0.05f), paint);
        }
    }

    private void drawPalm(Canvas c, float tx, int stage, float grow, boolean night) {
        float base = orchard.groundY;
        float height = orchard.canopyRy * 1.08f * grow;
        float trunkW = Math.max(15 * d, orchard.canopyRx * 0.105f);
        paint.setColor(0xFF9A6A3A);
        Path trunk = new Path();
        float top = base - height;
        trunk.moveTo(tx - trunkW, base);
        trunk.cubicTo(tx - trunkW * 1.25f, base - height * 0.35f, tx + trunkW * 0.75f, top + height * 0.25f, tx + trunkW * 0.22f, top);
        trunk.lineTo(tx - trunkW * 0.22f, top);
        trunk.cubicTo(tx - trunkW * 0.75f, top + height * 0.25f, tx - trunkW * 1.25f, base - height * 0.35f, tx + trunkW, base);
        trunk.close();
        c.drawPath(trunk, paint);
        paint.setColor(0x55805A35);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * d);
        for (int i = 1; i < 5; i++) c.drawLine(tx - trunkW, base - i * height * 0.18f, tx + trunkW * 0.5f, base - i * height * 0.18f + 3 * d, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(night ? 0xFF527A45 : 0xFF4E934B);
        for (int i = 0; i < 9; i++) {
            double a = -Math.PI * 0.98 + i * Math.PI * 0.96 / 8.0;
            Path leaf = new Path();
            leaf.moveTo(tx, top);
            float length = orchard.canopyRx * (0.45f + (i % 3) * 0.08f);
            float ex = tx + (float) Math.cos(a) * length;
            float ey = top + (float) Math.sin(a) * height * 0.30f - 6 * d;
            leaf.cubicTo(tx + (ex - tx) * 0.42f, top + (ey - top) * 0.18f - 8 * d,
                    tx + (ex - tx) * 0.78f, ey - 8 * d, ex, ey);
            leaf.cubicTo(tx + (ex - tx) * 0.72f, ey + 4 * d, tx + (ex - tx) * 0.32f, top + 8 * d, tx, top);
            c.drawPath(leaf, paint);
        }
        paint.setColor(0xFFFFB74D);
        c.drawCircle(tx + orchard.canopyRx * 0.16f, top + 7 * d, 5 * d, paint);
    }

    private void drawSapling(Canvas c, float x, int h) {
        float base = orchard.groundY + 4 * d;
        paint.setColor(0xC0805C36);
        c.drawOval(new RectF(x - 28 * d, base - 6 * d, x + 28 * d, base + 10 * d), paint);
        paint.setColor(0xFF6D4C41);
        Path st = new Path();
        st.moveTo(x - 5 * d, base);
        st.lineTo(x, base - 56 * d);
        st.lineTo(x + 5 * d, base);
        st.close();
        c.drawPath(st, paint);
        paint.setColor(0xFF66BB6A);
        c.drawOval(new RectF(x - 26 * d, base - 78 * d, x + 4 * d, base - 50 * d), paint);
        paint.setColor(0xFF43A047);
        c.drawOval(new RectF(x - 4 * d, base - 88 * d, x + 28 * d, base - 56 * d), paint);
        paint.setColor(0xFF81C784);
        c.drawCircle(x, base - 96 * d, 14 * d, paint);
        // Искорки появления
        paint.setColor(0xCCF5C16C);
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3.0 + SystemClock.uptimeMillis() / 400.0;
            c.drawCircle(x + (float) Math.cos(a) * 36 * d, base - 70 * d + (float) Math.sin(a) * 22 * d, 3.5f * d, paint);
        }
        postInvalidateDelayed(80);
    }

    private void drawFlowers(Canvas c, int h) {
        int flowers = Math.min(18, careCount);
        if (flowers <= 0) return;
        float y = orchard.groundY + (h - orchard.groundY) * 0.45f;
        float span = Math.max(getWidth(), orchard.contentW);
        for (int i = 0; i < flowers; i++) {
            float x = (i + 0.5f) * span / Math.max(1, flowers);
            int col = (i % 3 == 0) ? 0xFFF06292 : (i % 3 == 1 ? 0xFFFFB74D : 0xFFBA68C8);
            paint.setColor(col);
            for (int k = 0; k < 5; k++) {
                double a = k * Math.PI * 2 / 5;
                c.drawCircle(x + (float) Math.cos(a) * 5 * d, y + (float) Math.sin(a) * 5 * d, 4 * d, paint);
            }
            paint.setColor(0xFFFFF176);
            c.drawCircle(x, y, 3.5f * d, paint);
        }
    }

    private void drawFruit(Canvas c, Fruit f) {
        TreeLayout.Slot s = f.slot;
        float scale = 1f;
        if (plantId != null && f.item != null && plantId.equals(f.item.id)) scale = plantScale;
        if (f == pressed) scale *= pressAnim;
        float sway = (float) Math.sin(SystemClock.uptimeMillis() / 900.0 + s.index) * 2f * d;
        float x = s.x + sway * 0.4f, y = s.y;
        if (f.bud) {
            scale *= 1f + 0.05f * (float) Math.sin(SystemClock.uptimeMillis() / 300.0 + s.index);
        }
        float r = s.r * scale * 0.58f;
        float cardW = Math.max(92 * d, r * 2.55f);
        float cardH = Math.max(104 * d, r * 2.85f);
        // Карточка маршрута: постер сверху, подпись снизу. Круглый постер
        // остаётся узнаваемым, но сам элемент больше не выглядит ягодой.
        paint.setColor(0x33000000);
        c.drawRoundRect(new RectF(x - cardW / 2 + 2 * d, y - cardH / 2 + 4 * d,
                x + cardW / 2 + 2 * d, y + cardH / 2 + 4 * d), 18 * d, 18 * d, paint);
        paint.setColor(0xFFFFF8E6);
        c.drawRoundRect(new RectF(x - cardW / 2, y - cardH / 2,
                x + cardW / 2, y + cardH / 2), 18 * d, 18 * d, paint);
        Bitmap bm = (f.item != null) ? thumbs.get(f.item.id) : null;
        float posterY = y - cardH * 0.16f;
        float posterR = Math.min(r, cardW * 0.34f);
        drawCover(c, bm, x, posterY, posterR, f.bud ? 0.85f : 1f);
        if (f.item != null && f.item.title != null) {
            String label = f.item.title.replaceAll("\\s+", " ").trim();
            paint.setColor(0xFF3B3028);
            paint.setTextSize(10.5f * d);
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            String[] lines = labelLines(label, 14);
            if (lines.length == 1) {
                c.drawText(lines[0], x, y + cardH * 0.36f, paint);
            } else {
                c.drawText(lines[0], x, y + cardH * 0.29f, paint);
                c.drawText(lines[1], x, y + cardH * 0.43f, paint);
            }
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTypeface(null);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * d);
        paint.setColor(0x66FFFFFF);
        c.drawArc(new RectF(x - r + 3 * d, y - r + 3 * d, x + r - 3 * d, y + r - 3 * d), 210, 90, false, paint);
        paint.setStyle(Paint.Style.FILL);
        boolean watched = f.item != null && Prefs.isWatched(getContext(), f.item.id);
        if (watched) {
            // Просмотренный плод остаётся на дереве, но получает спокойную
            // золотую отметку и не выглядит непросмотренной рекомендацией.
            paint.setColor(0xFFFFD166);
            c.drawCircle(x + cardW * 0.34f, y - cardH * 0.34f, 9 * d, paint);
            paint.setColor(0xFF5C8E42);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2 * d, r * 0.10f));
            Path check = new Path();
            check.moveTo(x + cardW * 0.27f, y - cardH * 0.34f);
            check.lineTo(x + cardW * 0.33f, y - cardH * 0.30f);
            check.lineTo(x + cardW * 0.43f, y - cardH * 0.40f);
            c.drawPath(check, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        if (f.bud && !watched) {
            // Метка «ещё не подтверждён»
            paint.setColor(0xFFFF7A18);
            c.drawCircle(x + cardW * 0.34f, y - cardH * 0.34f, 8 * d, paint);
        }
        postInvalidateDelayed(200);
    }

    /** Две короткие строки читаются лучше, чем одно агрессивное усечение названия. */
    private String[] labelLines(String value, int max) {
        if (value == null || value.isEmpty()) return new String[]{""};
        if (value.length() <= max) return new String[]{value};
        int split = value.lastIndexOf(' ', max);
        if (split <= 0) split = max;
        String first = value.substring(0, split).trim();
        String rest = value.substring(split).trim();
        if (rest.length() > max) rest = rest.substring(0, Math.max(1, max - 1)).trim() + "…";
        return new String[]{first, rest};
    }

    private void drawFruitForeground(Canvas c, Fruit f) {
        if (f == null || f.slot == null) return;
        // На карте карточка уже сама является узлом маршрута — стебелёк не нужен.
        return;
    }

    private void drawCover(Canvas c, Bitmap bm, float x, float y, float rr, float alpha) {
        if (bm == null) {
            paint.setColor(0xFFFFF3E0);
            c.drawCircle(x, y, rr, paint);
            // Векторная «плей», не глиф шрифта — не превратиться в палочку.
            paint.setColor(0xFFFF6B1A);
            Path tri = new Path();
            tri.moveTo(x - rr * 0.18f, y - rr * 0.32f);
            tri.lineTo(x + rr * 0.38f, y);
            tri.lineTo(x - rr * 0.18f, y + rr * 0.32f);
            tri.close();
            c.drawPath(tri, paint);
            return;
        }
        c.save();
        Path clip = new Path();
        clip.addCircle(x, y, rr, Path.Direction.CW);
        c.clipPath(clip);
        float bw = bm.getWidth(), bh = bm.getHeight();
        float sc = Math.max(2 * rr / bw, 2 * rr / bh);
        float dw = bw * sc, dh = bh * sc;
        imgPaint.setAlpha((int) (255 * alpha));
        c.drawBitmap(bm, null, new RectF(x - dw / 2, y - dh / 2, x + dw / 2, y + dh / 2), imgPaint);
        c.restore();
    }

    private void drawSpark(Canvas c) {
        Fruit t = find(plantId);
        if (t == null) return;
        float prog = 1f - spark;
        paint.setColor(((int) (spark * 255) << 24) | 0x00FFEB3B);
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5;
            float rr = t.slot.r * (1.1f + prog * 0.9f);
            c.drawCircle(t.slot.x + (float) Math.cos(a) * rr, t.slot.y + (float) Math.sin(a) * rr, 5 * d * spark + 2 * d, paint);
        }
    }

    private void drawDots(Canvas c, int w, int h) {
        int n = orchard.trees;
        float r = 5 * d, gap = 16 * d;
        float total = (n - 1) * gap;
        float x0 = w / 2f - total / 2f;
        float y = 14 * d;
        int cur = Math.round((scroll + w / 2f) / orchard.treeW - 0.5f);
        for (int i = 0; i < n; i++) {
            paint.setColor(i == cur ? 0xFFFF7A18 : 0x88FFFFFF);
            c.drawCircle(x0 + i * gap, y, i == cur ? r * 1.3f : r, paint);
        }
    }

    // ================= Касания =================

    private Fruit hit(float x, float y) {
        float cx = x - offsetX();
        Fruit best = null;
        float bestD = Float.MAX_VALUE;
        for (Fruit f : fruits) {
            float dx = cx - f.slot.x, dy = y - f.slot.y;
            float lim = f.slot.r * 1.1f;
            float d2 = dx * dx + dy * dy;
            if (d2 <= lim * lim && d2 < bestD) { best = f; bestD = d2; }
        }
        return best;
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(ev);
        float x = ev.getX(), y = ev.getY();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                scroller.forceFinished(true);
                downX = lastX = x; downY = y; dragging = false;
                pressed = hit(x, y);
                if (pressed != null) {
                    animatePress(0.9f);
                    getHandler().postDelayed(longPress, longMs);
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(x - downX) > touchSlop) {
                    dragging = true;
                    getHandler().removeCallbacks(longPress);
                    if (pressed != null) { pressed = null; animatePress(1f); }
                }
                if (dragging) {
                    scroll = clampScroll(scroll - (x - lastX));
                    invalidate();
                }
                lastX = x;
                return true;
            case MotionEvent.ACTION_UP: {
                getHandler().removeCallbacks(longPress);
                if (dragging) {
                    vt.computeCurrentVelocity(1000);
                    snapWithVelocity(vt.getXVelocity());
                } else {
                    Fruit f = pressed;
                    if (f != null && hit(x, y) == f && listener != null) {
                        if (f.bud) listener.onConfirm(f.item); else listener.onPlay(f.item);
                        performClick();
                    }
                }
                pressed = null;
                animatePress(1f);
                vt.recycle(); vt = null;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                getHandler().removeCallbacks(longPress);
                pressed = null;
                animatePress(1f);
                if (vt != null) { vt.recycle(); vt = null; }
                return true;
        }
        return super.onTouchEvent(ev);
    }

    private void snapWithVelocity(float vx) {
        if (orchard == null || orchard.contentW <= getWidth()) return;
        float tree = (scroll + getWidth() / 2f) / orchard.treeW - 0.5f;
        int target = Math.round(tree);
        if (vx < -800) target = (int) Math.ceil(tree);
        else if (vx > 800) target = (int) Math.floor(tree);
        int maxT = orchard.trees - 1 + (orchard.sapling ? 1 : 0);
        target = Math.max(0, Math.min(maxT, target));
        scrollToTree(target);
    }

    private void animatePress(float to) {
        ValueAnimator a = ValueAnimator.ofFloat(pressAnim, to);
        a.setDuration(110);
        a.addUpdateListener(v -> { pressAnim = (float) v.getAnimatedValue(); invalidate(); });
        a.start();
    }

    @Override public boolean performClick() { return super.performClick(); }
}
