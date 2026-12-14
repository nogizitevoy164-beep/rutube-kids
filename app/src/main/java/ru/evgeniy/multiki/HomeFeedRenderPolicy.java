package ru.evgeniy.multiki;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable render snapshot for the home feed. */
final class HomeFeedRenderPolicy {
    private HomeFeedRenderPolicy() {}

    static Snapshot snapshot(Episode hero, List<ShowItem> tiles, Set<String> hidden,
                             boolean hasMore, boolean canContinue) {
        List<String> tileKeys = new ArrayList<>();
        if (tiles != null) {
            for (ShowItem item : tiles) {
                if (item == null) {
                    tileKeys.add(null);
                } else {
                    tileKeys.add(join(item.id, item.title, item.poster, item.type));
                }
            }
        }
        List<String> hiddenKeys = new ArrayList<>();
        if (hidden != null) hiddenKeys.addAll(hidden);
        Collections.sort(hiddenKeys);
        String heroKey = hero == null ? null : join(hero.id, hero.title, hero.thumbnail);
        return new Snapshot(heroKey, tileKeys, hiddenKeys, hasMore, canContinue);
    }

    private static String join(String... values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append('|');
            if (value == null) out.append("-1:");
            else out.append(value.length()).append(':').append(value);
        }
        return out.toString();
    }

    static final class Snapshot {
        final String heroKey;
        final List<String> tileKeys;
        final List<String> hiddenKeys;
        final boolean hasMore;
        final boolean canContinue;

        Snapshot(String heroKey, List<String> tileKeys, List<String> hiddenKeys,
                 boolean hasMore, boolean canContinue) {
            this.heroKey = heroKey;
            this.tileKeys = new ArrayList<>(tileKeys);
            this.hiddenKeys = new ArrayList<>(hiddenKeys);
            this.hasMore = hasMore;
            this.canContinue = canContinue;
        }

        boolean sameHero(Snapshot other) {
            return other != null && Objects.equals(heroKey, other.heroKey)
                    && canContinue == other.canContinue;
        }

        boolean sameTiles(Snapshot other) {
            return other != null && tileKeys.equals(other.tileKeys);
        }

        @Override public boolean equals(Object value) {
            if (this == value) return true;
            if (!(value instanceof Snapshot)) return false;
            Snapshot other = (Snapshot) value;
            return hasMore == other.hasMore && canContinue == other.canContinue
                    && Objects.equals(heroKey, other.heroKey)
                    && tileKeys.equals(other.tileKeys)
                    && hiddenKeys.equals(other.hiddenKeys);
        }

        @Override public int hashCode() {
            return Objects.hash(heroKey, tileKeys, hiddenKeys, hasMore, canContinue);
        }
    }
}
