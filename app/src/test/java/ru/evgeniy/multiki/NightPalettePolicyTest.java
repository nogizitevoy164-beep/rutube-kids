package ru.evgeniy.multiki;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NightPalettePolicyTest {
    @Test public void paletteFollowsExplicitToggleOnly() {
        assertFalse(SunTheme.paletteOn(false, true));
        assertFalse(SunTheme.paletteOn(false, false));
        assertTrue(SunTheme.paletteOn(true, false));
        assertTrue(SunTheme.paletteOn(true, true));
    }
}
