package ru.evgeniy.multiki;

import java.util.ArrayList;
import java.util.List;

/**
 * Раскладка плодов дерева: без наложений, крупные цели, лимит,
 * корзина для «лишних», стадия роста от заботы, не от минут экрана.
 * Чистая геометрия, без Android — удобно тестировать.
 */
public final class TreeLayout {
    public static final int MAX_GROWN = 50;
    public static final int MAX_ON_TREE = 24;
    public static final int MIN_TARGET_DP = 64;
    public static final float GOLDEN = (float) Math.toRadians(137.507764);

    public static final class Slot {
        public final float x;
        public final float y;
        public final float r;      // радиус в пикселях
        public final boolean basket;
        public final int index;
        public final int tree;

        public Slot(float x, float y, float r, boolean basket, int index) {
            this(x, y, r, basket, index, 0);
        }

        public Slot(float x, float y, float r, boolean basket, int index, int tree) {
            this.x = x;
            this.y = y;
            this.r = r;
            this.basket = basket;
            this.index = index;
            this.tree = tree;
        }
    }

    private TreeLayout() {}

    /** 0 саженец … 4 сад. Считается по паузам/творениям/движению. */
    public static int growthStage(int careCount) {
        int n = Math.max(0, careCount);
        if (n <= 0) return 0;
        if (n <= 2) return 1;
        if (n <= 5) return 2;
        if (n <= 10) return 3;
        return 4;
    }

    public static float canopyScale(int careCount, int fruitCount) {
        float care = 0.82f + 0.045f * growthStage(careCount);
        float fruit = 0.06f * Math.min(8, Math.max(0, fruitCount)) / 8f;
        return Math.min(1.25f, care + fruit);
    }

    public static float diameterDp(int onTree) {
        if (onTree <= 6) return 88f;
        if (onTree <= 12) return 80f;
        if (onTree <= 18) return 72f;
        return 68f;
    }

    public static List<Slot> place(int count, float width, float height, float density) {
        int n = Math.max(0, Math.min(count, MAX_GROWN));
        int onTree = Math.min(n, MAX_ON_TREE);
        int inBasket = n - onTree;
        float pad = 8f * density;
        float basketDiam = Math.max(MIN_TARGET_DP, 72f) * density;
        float basketR = basketDiam / 2f;
        float gap = 8f * density;
        float basketTop = height;
        if (inBasket > 0) {
            basketTop = height - pad * 2f - basketDiam;
        }
        float treeAreaH = Math.max(height * 0.55f, basketTop - 8f * density);
        float treeDiam = Math.max(MIN_TARGET_DP, diameterDp(onTree)) * density;
        float treeR = treeDiam / 2f;
        float cx = width * 0.50f;
        float cy = treeAreaH * 0.42f;
        float rx = Math.max(treeR, width * 0.46f - treeR - pad);
        float ry = Math.max(treeR, treeAreaH * 0.36f - treeR);
        List<Slot> out = new ArrayList<>();
        float[] xs = new float[onTree];
        float[] ys = new float[onTree];
        for (int i = 0; i < onTree; i++) {
            float t = (onTree == 1) ? 0f : (i + 0.4f) / onTree;
            float rad = (float) Math.sqrt(t);
            float a = i * GOLDEN;
            xs[i] = cx + rad * rx * (float) Math.cos(a);
            ys[i] = cy + rad * ry * (float) Math.sin(a);
        }
        separate(xs, ys, onTree, treeR, pad, width, treeAreaH, 40);
        for (int i = 0; i < onTree; i++) {
            out.add(new Slot(xs[i], ys[i], treeR, false, i));
        }
        if (inBasket <= 0) return out;
        // Одна линия, при необходимости шире экрана — сад прокручивает корзину.
        float y = (basketTop + height) / 2f;
        if (y + basketR > height - pad) y = height - pad - basketR;
        float startX = pad + basketR;
        for (int j = 0; j < inBasket; j++) {
            float x = startX + j * (basketDiam + gap);
            out.add(new Slot(x, y, basketR, true, onTree + j));
        }
        return out;
    }

    private static void separate(float[] xs, float[] ys, int n, float r,
                                 float pad, float width, float height, int rounds) {
        float min = r * 2f + 2f;
        float min2 = min * min;
        for (int round = 0; round < rounds; round++) {
            boolean moved = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    float dx = xs[i] - xs[j];
                    float dy = ys[i] - ys[j];
                    float d2 = dx * dx + dy * dy;
                    if (d2 >= min2) continue;
                    moved = true;
                    if (d2 < 0.01f) { dx = 1f; dy = 0f; d2 = 1f; }
                    float d = (float) Math.sqrt(d2);
                    float push = (min - d) * 0.5f / d;
                    xs[i] += dx * push;
                    ys[i] += dy * push;
                    xs[j] -= dx * push;
                    ys[j] -= dy * push;
                }
            }
            for (int i = 0; i < n; i++) {
                xs[i] = clamp(xs[i], pad + r, width - pad - r);
                ys[i] = clamp(ys[i], pad + r, height - pad - r);
            }
            if (!moved) break;
        }
    }

    private static float clamp(float v, float lo, float hi) {
        if (hi < lo) return (lo + hi) / 2f;
        return Math.max(lo, Math.min(hi, v));
    }

        /** Минимальный зазор между кругами; касание допустимо с погрешностью. */
    public static int overlapCount(List<Slot> slots, float slackPx) {
        int n = 0;
        for (int i = 0; i < slots.size(); i++) {
            for (int j = i + 1; j < slots.size(); j++) {
                Slot a = slots.get(i);
                Slot b = slots.get(j);
                float dx = a.x - b.x, dy = a.y - b.y;
                float min = a.r + b.r - slackPx;
                if (dx * dx + dy * dy < min * min) n++;
            }
        }
        return n;
    }

    public static boolean diameterAtLeastDp(List<Slot> slots, float density, float minDp) {
        float minPx = minDp * density;
        for (Slot s : slots) if (s.r * 2f + 0.5f < minPx) return false;
        return true;
    }

    public static int onTreeCount(List<Slot> slots) {
        int n = 0;
        for (Slot s : slots) if (!s.basket) n++;
        return n;
    }

    public static float basketExtent(List<Slot> slots) {
        float max = 0f;
        for (Slot s : slots) if (s.basket) max = Math.max(max, s.x + s.r);
        return max;
    }

    public static int basketCount(List<Slot> slots) {
        return slots.size() - onTreeCount(slots);
    }

    // ===== 1.4: сад из нескольких деревьев =====
    /** На одном дереве не больше 6 плодов — дальше вырастает следующее дерево. */
    public static final int PER_TREE = 6;

    public static final class Orchard {
        public final List<Slot> slots;
        public final int trees;          // деревья с плодами
        public final boolean sapling;    // молодое дерево «следующее» в конце
        public final float treeW;
        public final float contentW;
        public final float canopyCy;
        public final float canopyRx;
        public final float canopyRy;
        public final float groundY;
        public final boolean landscape;

        Orchard(List<Slot> slots, int trees, boolean sapling, float treeW, float contentW,
                float cy, float rx, float ry, float groundY, boolean landscape) {
            this.slots = slots; this.trees = trees; this.sapling = sapling; this.treeW = treeW;
            this.contentW = contentW; this.canopyCy = cy; this.canopyRx = rx; this.canopyRy = ry;
            this.groundY = groundY; this.landscape = landscape;
        }

        public float treeCenterX(int tree) { return treeW * (tree + 0.5f); }
    }

    // Фиксированные слоты: шесть крупных плодов вокруг кроны. Без случайности —
    // одинаково предсказуемо на телефоне и планшете, без наложений.
    private static final float[][] PORTRAIT = {
            {-1f, -0.50f}, {0f, -0.90f}, {1f, -0.50f},
            {-1f, 0.35f}, {0f, 0.80f}, {1f, 0.35f}};
    private static final float[][] LANDSCAPE = {
            {-1f, -0.55f}, {0f, -0.85f}, {1f, -0.55f},
            {-1f, 0.55f}, {0f, 0.85f}, {1f, 0.55f}};

    public static int treeCount(int count) {
        int n = Math.max(0, Math.min(count, MAX_GROWN));
        return n == 0 ? 0 : (n + PER_TREE - 1) / PER_TREE;
    }

    public static Orchard orchard(int count, float width, float height, float density) {
        int n = Math.max(0, Math.min(count, MAX_GROWN));
        boolean land = width > height * 1.3f;
        float treeW = land ? Math.min(width * 0.5f, height * 1.3f) : width * 0.72f;
        float cy = height * (land ? 0.42f : 0.34f);
        float rx = treeW * 0.29f;
        float ry = height * (land ? 0.25f : 0.16f);
        float gap = 10f * density;
        float diam;
        // Плод должен быть различим и удобен для ребёнка: в портрете не меньше
        // 80dp, в ландшафте не меньше 64dp. Геометрия слотов заранее учитывает
        // этот размер, поэтому увеличение не создаёт перекрытий.
        float preferred = land ? 64f * density : 80f * density;
        diam = Math.max(preferred,
                Math.min(Math.min(96f * density, 0.78f * rx), 0.78f * ry) - gap);
        float r = diam / 2f;
        float[][] pat = land ? LANDSCAPE : PORTRAIT;
        int trees = treeCount(n);
        boolean sapling = n > 0 && n % PER_TREE == 0 && n < MAX_GROWN;
        List<Slot> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int tree = i / PER_TREE;
            int k = i % PER_TREE;
            float tx = treeW * (tree + 0.5f);
            float x = tx + pat[k][0] * rx;
            float y = cy + pat[k][1] * ry;
            y = clamp(y, r + 4f * density, height - r - 4f * density);
            out.add(new Slot(x, y, r, false, i, tree));
        }
        float contentW = trees == 0 ? width : treeW * trees + (sapling ? treeW * 0.6f : 0f);
        // В портретной сцене земля начинается выше, иначе ствол растягивается
        // до нижней навигации и дерево теряет естественные пропорции.
        return new Orchard(out, trees, sapling, treeW, contentW, cy, rx, ry, height * (land ? 0.78f : 0.58f), land);
    }

    /** Карта приключений: карточки идут по маршруту, а не висят на искусственном дереве. */
    public static Orchard storyMap(int count, float width, float height, float density) {
        int n = Math.max(0, Math.min(count, MAX_GROWN));
        if (n == 0) return new Orchard(new ArrayList<>(), 0, false, width, width,
                height * .35f, 0, 0, height * .78f, false);
        float tile = Math.max(92f * density, Math.min(132f * density, width * .30f));
        float gap = 14f * density;
        float top = Math.max(108f * density, height * .22f);
        float bottom = Math.min(height * .58f, top + 142f * density);
        int columns = Math.max(1, (int) Math.ceil(n / 2f));
        float contentW = Math.max(width, columns * (tile + gap) + gap);
        float r = tile * .38f;
        List<Slot> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int col = i / 2;
            int row = i % 2;
            float x = gap + tile / 2f + col * (tile + gap);
            float y = row == 0 ? top : bottom;
            out.add(new Slot(x, y, r, false, i, col));
        }
        return new Orchard(out, columns, false, tile + gap, contentW,
                top, tile / 2f, tile / 2f, height * .78f, false);
    }
}
