package ru.evgeniy.multiki;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Deterministic ranking with a bounded, explicitly scheduled discovery slot. */
final class RecommendationPolicy {
    private RecommendationPolicy() {}

    static final class Candidate<T> {
        final T value;
        final String id;
        final String title;
        final double score;

        Candidate(T value, String id, String title, double score) {
            this.value = value;
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.score = Double.isFinite(score) ? score : 0.0;
        }
    }

    static double score(double alpha, double beta, String childBand, String showBand, boolean calm) {
        double a = Math.max(0.05, Double.isFinite(alpha) ? alpha : 1.0);
        double b = Math.max(0.05, Double.isFinite(beta) ? beta : 1.0);
        double score = a / (a + b);
        boolean young = AgeBand.A02.equals(childBand) || AgeBand.A34.equals(childBand);
        if (young && !calm) score -= 0.40;
        if (young && calm) score += 0.12;
        if (young && AgeBand.A56.equals(showBand)) score -= 0.20;
        return score;
    }

    /**
     * Sorts by score with stable id/title tie breaks. Positions 0–2 are never
     * displaced; for catalogs of at least five items, position 3 is a daily
     * discovery slot selected deterministically from the remaining catalog.
     */
    static <T> List<T> rank(List<Candidate<T>> candidates, String cycleKey) {
        List<Candidate<T>> ordered = new ArrayList<>();
        if (candidates != null) {
            for (Candidate<T> c : candidates) if (c != null) ordered.add(c);
        }
        Collections.sort(ordered, new Comparator<Candidate<T>>() {
            @Override public int compare(Candidate<T> a, Candidate<T> b) {
                int byScore = Double.compare(b.score, a.score);
                if (byScore != 0) return byScore;
                int byId = a.id.compareToIgnoreCase(b.id);
                if (byId != 0) return byId;
                return a.title.compareToIgnoreCase(b.title);
            }
        });

        if (ordered.size() > 4) {
            StringBuilder fingerprint = new StringBuilder(cycleKey == null ? "" : cycleKey);
            for (Candidate<T> c : ordered) fingerprint.append('\u001f').append(c.id);
            int tailSize = ordered.size() - 4;
            int selected = 4 + Math.floorMod(fingerprint.toString().hashCode(), tailSize);
            Candidate<T> discovery = ordered.remove(selected);
            ordered.add(3, discovery);
        }

        List<T> result = new ArrayList<>(ordered.size());
        for (Candidate<T> c : ordered) result.add(c.value);
        return result;
    }
}
