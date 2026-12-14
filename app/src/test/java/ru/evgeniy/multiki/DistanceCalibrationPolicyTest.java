package ru.evgeniy.multiki;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DistanceCalibrationPolicyTest {
    @Test public void acceptsComfortableArmLengthSamples() {
        assertTrue(DistanceCalibrationPolicy.acceptsSample(35f));
        assertTrue(DistanceCalibrationPolicy.acceptsSample(34.6f));
    }

    @Test public void rejectsOutOfRangeAndInvalidSamples() {
        assertFalse(DistanceCalibrationPolicy.acceptsSample(8f));
        assertFalse(DistanceCalibrationPolicy.acceptsSample(80f));
        assertFalse(DistanceCalibrationPolicy.acceptsSample(7.9f));
        assertFalse(DistanceCalibrationPolicy.acceptsSample(80.1f));
        assertFalse(DistanceCalibrationPolicy.acceptsSample(Float.NaN));
        assertFalse(DistanceCalibrationPolicy.acceptsSample(Float.POSITIVE_INFINITY));
    }

    @Test public void liveStatusReportsCurrentFaceDistance() {
        assertTrue(DistanceCalibrationPolicy.liveStatus(35f).contains("35 см"));
        assertTrue(DistanceCalibrationPolicy.liveStatus(35f).contains("Лицо найдено"));
        assertTrue(DistanceCalibrationPolicy.liveStatus(0f).contains("Лицо пока не найдено"));
    }

    @Test public void successfulStatusConfirmsSavedReferenceDistance() {
        assertEquals("Калибровка сохранена: это положение принято примерно за 35 см.",
                DistanceCalibrationPolicy.savedStatus());
    }
}
