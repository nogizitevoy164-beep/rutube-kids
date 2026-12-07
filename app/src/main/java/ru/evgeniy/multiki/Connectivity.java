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

    private static boolean hasUsableInternet(NetworkCapabilities cap) {
        if (cap == null) return false;
        if (!cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false;
        return Build.VERSION.SDK_INT < 23
                || cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED);
    }
}
