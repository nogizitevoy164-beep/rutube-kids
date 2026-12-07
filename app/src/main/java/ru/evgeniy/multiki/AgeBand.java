package ru.evgeniy.multiki;

public class AgeBand {
    public static final String A02 = "0-2";
    public static final String A34 = "3-4";
    public static final String A56 = "5-6";
    public static final String A712 = "7-12";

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
