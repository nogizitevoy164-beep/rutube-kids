package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 1.4: сад из нескольких деревьев. Проверяем 0, 5, 20, 50 любимых в портрете и ландшафте. */
public class TreeLayoutTest {
    // RMX3830: 720x1600, density 2. Высота сада без панели и статуса.
    private static final float PW = 720f, PH = 1240f, LW = 1440f, LH = 500f, D = 2f;

    @Test public void stageBoundaries() {
        assertEquals(0, TreeLayout.growthStage(0));
        assertEquals(1, TreeLayout.growthStage(2));
        assertEquals(2, TreeLayout.growthStage(5));
        assertEquals(3, TreeLayout.growthStage(10));
        assertEquals(4, TreeLayout.growthStage(99));
    }

    private void check(int n, float w, float h) {
        TreeLayout.Orchard o = TreeLayout.orchard(n, w, h, D);
        assertEquals(Math.min(n, 50), o.slots.size());
        assertEquals("overlap n=" + n + " " + w + "x" + h, 0, TreeLayout.overlapCount(o.slots, 0.5f));
        assertTrue("min 64dp n=" + n, TreeLayout.diameterAtLeastDp(o.slots, D, 64));
        int[] perTree = new int[TreeLayout.treeCount(n)];
        for (TreeLayout.Slot s : o.slots) {
            perTree[s.tree]++;
            assertFalse(s.basket);
            assertTrue("y in view", s.y - s.r >= 0 && s.y + s.r <= h);
            assertTrue("x in content", s.x - s.r >= 0 && s.x + s.r <= o.contentW + 0.5f);
            // плод держится на своём дереве
            float tx = o.treeCenterX(s.tree);
            assertTrue("own tree", Math.abs(s.x - tx) <= o.treeW / 2f);
        }
        for (int c : perTree) assertTrue("max 6 per tree", c <= TreeLayout.PER_TREE);
    }

    @Test public void zero() {
        for (float[] wh : new float[][]{{PW, PH}, {LW, LH}}) {
            TreeLayout.Orchard o = TreeLayout.orchard(0, wh[0], wh[1], D);
            assertTrue(o.slots.isEmpty());
            assertEquals(0, o.trees);
            assertFalse(o.sapling);
        }
    }

    @Test public void five() { check(5, PW, PH); check(5, LW, LH); assertEquals(1, TreeLayout.treeCount(5)); }
    @Test public void twenty() { check(20, PW, PH); check(20, LW, LH); assertEquals(4, TreeLayout.treeCount(20)); }
    @Test public void fifty() { check(50, PW, PH); check(50, LW, LH); assertEquals(9, TreeLayout.treeCount(50)); }
    @Test public void tabletToo() { check(20, 1600, 2300); check(20, 2560, 1400); }

    @Test public void fullTreeShowsSapling() {
        assertTrue(TreeLayout.orchard(6, PW, PH, D).sapling);
        assertFalse(TreeLayout.orchard(7, PW, PH, D).sapling);
        assertFalse(TreeLayout.orchard(50, PW, PH, D).sapling);
    }

    @Test public void capIgnoresMoreThanMax() {
        assertEquals(50, TreeLayout.orchard(80, PW, PH, D).slots.size());
    }

    @Test public void portraitFruitsAreLarge() {
        List<TreeLayout.Slot> s = TreeLayout.orchard(6, PW, PH, D).slots;
        assertTrue("~80dp+ in portrait", s.get(0).r * 2 >= 80 * D);
    }

    @Test public void canopyGrowsWithCareNotScreenTime() {
        assertTrue(TreeLayout.canopyScale(12, 0) > TreeLayout.canopyScale(0, 0));
    }

    @Test public void emptyGardenHasNoTree() {
        assertEquals(0, TreeLayout.treeCount(0));
        TreeLayout.Orchard o = TreeLayout.orchard(0, PW, PH, D);
        assertEquals(0, o.trees);
        assertTrue(o.slots.isEmpty());
        assertFalse(o.sapling);
    }
}

