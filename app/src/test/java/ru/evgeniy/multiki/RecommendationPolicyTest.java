package ru.evgeniy.multiki;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RecommendationPolicyTest {
    @Test public void sameCatalogAndCycleAlwaysProduceSameOrderRegardlessOfInputOrder() {
        List<RecommendationPolicy.Candidate<String>> forward = candidates("a", "b", "c", "d", "e", "f", "g");
        List<RecommendationPolicy.Candidate<String>> reverse = new ArrayList<>(forward);
        Collections.reverse(reverse);

        List<String> expected = RecommendationPolicy.rank(forward, "2026-12-13");
        assertEquals(expected, RecommendationPolicy.rank(forward, "2026-12-13"));
        assertEquals(expected, RecommendationPolicy.rank(reverse, "2026-12-13"));
    }

    @Test public void dailyDiscoveryChangesOnlyTheDedicatedFourthSlot() {
        List<RecommendationPolicy.Candidate<String>> items = candidates("a", "b", "c", "d", "e", "f", "g", "h");
        List<String> baseline = RecommendationPolicy.rank(items, "day-0");
        Set<String> fourthPlaceAcrossCycles = new HashSet<>();
        for (int day = 0; day < 40; day++) {
            List<String> order = RecommendationPolicy.rank(items, "day-" + day);
            assertEquals(baseline.subList(0, 3), order.subList(0, 3));
            assertEquals(order.get(3), RecommendationPolicy.rank(items, "day-" + day).get(3));
            fourthPlaceAcrossCycles.add(order.get(3));
        }
        assertTrue("discovery slot should rotate through lower-ranked items", fourthPlaceAcrossCycles.size() > 1);
    }

    @Test public void rankingRetainsExactlyTheAlreadyFilteredWhitelistSet() {
        Set<String> whitelist = new HashSet<>(Arrays.asList("allowed-a", "allowed-c", "allowed-e"));
        List<RecommendationPolicy.Candidate<String>> filtered = new ArrayList<>();
        for (String id : Arrays.asList("allowed-a", "blocked-b", "allowed-c", "blocked-d", "allowed-e")) {
            if (WhitelistPolicy.allowed(whitelist, id)) {
                filtered.add(new RecommendationPolicy.Candidate<>(id, id, id, 0.5));
            }
        }

        assertEquals(whitelist, new HashSet<>(RecommendationPolicy.rank(filtered, "cycle")));
        assertEquals(3, RecommendationPolicy.rank(filtered, "cycle").size());
    }

    @Test public void childAgeSuitabilityRemainsPartOfTheStableScore() {
        double calmForToddler = RecommendationPolicy.score(1, 1, AgeBand.A02, AgeBand.A02, true);
        double fastForToddler = RecommendationPolicy.score(1, 1, AgeBand.A02, AgeBand.A02, false);
        double olderBandForToddler = RecommendationPolicy.score(1, 1, AgeBand.A34, AgeBand.A56, true);

        assertTrue(calmForToddler > fastForToddler);
        assertTrue(calmForToddler > olderBandForToddler);
    }

    private static List<RecommendationPolicy.Candidate<String>> candidates(String... ids) {
        List<RecommendationPolicy.Candidate<String>> out = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) {
            out.add(new RecommendationPolicy.Candidate<>(ids[i], ids[i], ids[i], 1.0 - i * 0.05));
        }
        return out;
    }
}
