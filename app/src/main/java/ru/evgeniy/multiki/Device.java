package ru.evgeniy.multiki;

import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;

public class Device {
    public static boolean isTv(Context c) {
        UiModeManager ui = (UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
        return ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
    }

    public static boolean isTablet(Context c) {
        return c.getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    public static boolean isTabletOrTv(Context c) {
        return isTablet(c) || isTv(c);
    }
}
