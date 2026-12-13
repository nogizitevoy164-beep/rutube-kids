package ru.evgeniy.multiki;

import java.util.Locale;

/** Rules and user-facing status for the manual arm-length calibration flow. */
final class DistanceCalibrationPolicy {
    private static final float MIN_SAMPLE_CM = 8f;
    private static final float MAX_SAMPLE_CM = 80f;

    private DistanceCalibrationPolicy() {}

    static boolean acceptsSample(float cm) {
        return Float.isFinite(cm) && cm > MIN_SAMPLE_CM && cm < MAX_SAMPLE_CM;
    }

    static String liveStatus(float cm) {
        if (!Float.isFinite(cm) || cm <= 0f) {
            return "Лицо пока не найдено. Держите его в кадре передней камеры.";
        }
        return String.format(Locale.getDefault(),
                "Лицо найдено · сейчас около %.0f см. Удерживайте телефон на вытянутой руке и нажмите «Калибровка».",
                cm);
    }

    static String savedStatus() {
        return "Калибровка сохранена: это положение принято примерно за 35 см.";
    }
}
