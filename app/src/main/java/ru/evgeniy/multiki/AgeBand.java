package ru.evgeniy.multiki;

public class AgeBand {
    public static final String A02 = "0-2";
    public static final String A34 = "3-4";
    public static final String A56 = "5-6";
    public static final String A712 = "7-12";

    /** Returns the age ordering index, or -1 when the band is missing/unknown. */
    public static int order(String band) {
        if (A02.equals(band)) return 0;
        if (A34.equals(band)) return 1;
        if (A56.equals(band)) return 2;
        if (A712.equals(band)) return 3;
        return -1;
    }

    public static boolean isKnown(String band) {
        return order(band) >= 0;
    }

    /** A child may see recommendations for their band and any younger band. */
    public static boolean isAtMost(String recommendedBand, String childBand) {
        int recommended = order(recommendedBand);
        int child = order(childBand);
        return recommended >= 0 && child >= 0 && recommended <= child;
    }

    public static String normalize(String band, int age) {
        if (A02.equals(band) || A34.equals(band) || A56.equals(band) || A712.equals(band)) return band;
        return age >= 6 ? A56 : A34;
    }

    public static String label(String band) {
        if (A02.equals(band)) return "Для 0–2 лет";
        if (A712.equals(band)) return "Для 7–12 лет";
        if (A56.equals(band)) return "Для 5–6 лет";
        return "Для 3–4 лет";
    }

    public static String shortLabel(String band) {
        if (A02.equals(band)) return "0–2 года";
        if (A712.equals(band)) return "7–12 лет";
        if (A56.equals(band)) return "5–6 лет";
        return "3–4 года";
    }
}
