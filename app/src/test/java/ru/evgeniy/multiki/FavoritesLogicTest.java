package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FavoritesLogicTest {
    private static Favorites.Item grown(String id) {
        Favorites.Item it = new Favorites.Item();
        it.id = id;
        it.kind = "show";
        it.title = "T" + id;
        it.thumb = "http://example/" + id;
        it.showId = id;
        it.shape = Favorites.APPLE;
        it.status = Favorites.GROWN;
        it.source = "child";
        it.addedAt = 1;
        return it;
    }

    private static Favorites.Item bud(String id) {
        Favorites.Item it = grown(id);
        it.status = Favorites.BUD;
        it.source = "auto";
        return it;
    }

    @Test public void addAndIdempotent() {
        List<Favorites.Item> list = new ArrayList<>();
        Favorites.Item a = Favorites.addToList(list, "s1", "show", "Лунтик", "t", "s1");
        assertNotNull(a);
        assertEquals(1, list.size());
        Favorites.Item again = Favorites.addToList(list, "s1", "show", "Лунтик", "t2", "s1");
        assertNotNull(again);
        assertEquals(1, list.size());
        assertEquals(Favorites.GROWN, again.status);
        assertEquals("t2", again.thumb);
    }

    @Test public void rejectsEmptyId() {
        List<Favorites.Item> list = new ArrayList<>();
        assertNull(Favorites.addToList(list, "", "show", "x", "", "x"));
        assertNull(Favorites.addToList(list, null, "show", "x", "", "x"));
        assertTrue(list.isEmpty());
    }

    @Test public void capAtFifty() {
        List<Favorites.Item> list = new ArrayList<>();
        for (int i = 0; i < Favorites.MAX_GROWN; i++) {
            assertNotNull("i=" + i, Favorites.addToList(list, "id" + i, "show", "n", "t", "id" + i));
        }
        assertEquals(50, Favorites.grownCount(list));
        assertNull(Favorites.addToList(list, "overflow", "show", "n", "t", "overflow"));
        assertEquals(50, list.size());
        // уже посаженный можно «подтвердить» повторно даже на лимите
        assertNotNull(Favorites.addToList(list, "id0", "show", "n", "t", "id0"));
        assertEquals(50, list.size());
    }

    @Test public void confirmBudAndRemove() {
        List<Favorites.Item> list = new ArrayList<>();
        list.add(bud("b1"));
        assertTrue(Favorites.confirmInList(list, "b1"));
        assertEquals(Favorites.GROWN, list.get(0).status);
        assertEquals("child", list.get(0).source);
        assertFalse(Favorites.confirmInList(list, "missing"));
        assertTrue(Favorites.removeFromList(list, "b1"));
        assertTrue(list.isEmpty());
        assertFalse(Favorites.removeFromList(list, "b1"));
    }

    @Test public void confirmBudRespectsCap() {
        List<Favorites.Item> list = new ArrayList<>();
        for (int i = 0; i < Favorites.MAX_GROWN; i++) list.add(grown("g" + i));
        list.add(bud("extra"));
        assertFalse(Favorites.confirmInList(list, "extra"));
        assertEquals(Favorites.BUD, list.get(list.size() - 1).status);
    }

    @Test public void twoProfilesAreSeparateLists() {
        List<Favorites.Item> p1 = new ArrayList<>();
        List<Favorites.Item> p2 = new ArrayList<>();
        Favorites.addToList(p1, "s1", "show", "A", "", "s1");
        Favorites.addToList(p2, "s2", "show", "B", "", "s2");
        assertEquals(1, Favorites.grownCount(p1));
        assertEquals(1, Favorites.grownCount(p2));
        assertFalse(p1.get(0).id.equals(p2.get(0).id));
        Favorites.removeFromList(p1, "s1");
        assertEquals(0, Favorites.grownCount(p1));
        assertEquals(1, Favorites.grownCount(p2));
    }
}
