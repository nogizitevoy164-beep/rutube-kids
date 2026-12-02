package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EpisodeGroupsBlocksTest {
    @Test public void blockSizeIsTwelve() {
        assertEquals(12, EpisodeGroups.BLOCK);
    }

    @Test public void plainListSplitIntoTwelves() {
        List<Episode> list = eps(25, 0);
        List<EpisodeGroups.Block> blocks = EpisodeGroups.blocks(list);
        assertEquals(3, blocks.size());
        assertEquals(12, blocks.get(0).items.size());
        assertEquals(12, blocks.get(1).items.size());
        assertEquals(1, blocks.get(2).items.size());
        assertEquals(0, blocks.get(0).season);
    }

    @Test public void seasonsArePictogramsAndSplitByTwelve() {
        List<Episode> list = new ArrayList<>();
        for (int i = 1; i <= 5; i++) list.add(ep("s1-" + i, "S1E" + i, 1, i));
        for (int i = 1; i <= 20; i++) list.add(ep("s2-" + i, "S2E" + i, 2, i));
        List<EpisodeGroups.Block> blocks = EpisodeGroups.blocks(list);
        assertEquals(3, blocks.size());
        assertEquals(1, blocks.get(0).season);
        assertEquals(5, blocks.get(0).items.size());
        assertEquals(2, blocks.get(1).season);
        assertEquals(12, blocks.get(1).items.size());
        assertEquals(2, blocks.get(2).season);
        assertEquals(8, blocks.get(2).items.size());
        assertTrue(blocks.get(2).title.contains("13"));
    }

    @Test public void nextLabelMentionsSeries() {
        List<Episode> list = new ArrayList<>();
        list.add(ep("a", "Первая", 1, 1));
        list.add(ep("b", "Вторая", 1, 2));
        String label = EpisodeGroups.nextLabel(list.get(1), list);
        assertTrue(label.toLowerCase().contains("2") || label.toLowerCase().contains("серия"));
    }

    private static List<Episode> eps(int n, int season) {
        List<Episode> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) list.add(ep("id" + i, "Серия " + i, season, i));
        return list;
    }

    private static Episode ep(String id, String title, int season, int num) {
        return new Episode(id, title, "", 60, 0, season, num, "show");
    }
}
