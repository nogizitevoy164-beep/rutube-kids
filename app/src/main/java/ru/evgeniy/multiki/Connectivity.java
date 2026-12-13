package ru.evgeniy.multiki;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;

/** Есть ли сейчас сеть. Без догадок: если система не знает — считаем, что сети нет. */
public final class Connectivity {
    private Connectivity() {}

    public static boolean online(Context c) {
        if (c == null) return false;
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        if (Build.VERSION.SDK_INT >= 23) {
            // activeNetwork на некоторых прошивках может указывать на IMS,
            // хотя рабочий Wi‑Fi/LTE уже подключён. Проверяем все сети.
            Network active = cm.getActiveNetwork();
            if (hasUsableInternet(cm.getNetworkCapabilities(active))) return true;
            for (Network n : cm.getAllNetworks()) {
                if (hasUsableInternet(cm.getNetworkCapabilities(n))) return true;
            }
            return false;
        }
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    static boolean hasUsableInternet(NetworkCapabilities cap) {
        if (cap == null) return false;
        boolean modernPlatform = Build.VERSION.SDK_INT >= 23;
        return isUsableNetwork(
                cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                !modernPlatform || cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED),
                !modernPlatform || cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
    }

    static boolean isUsableNetwork(boolean internet, boolean notRestricted, boolean validated) {
        return internet && notRestricted && validated;
    }
}
