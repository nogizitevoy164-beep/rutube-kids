package ru.evgeniy.multiki;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * Проверка сада на 0/5/20/50 любимых. Принимает только от adb shell (permission DUMP).
 * Данные пишутся в отдельный профиль «dbg» и удаляются целиком по DEBUG_CLEAR.
 */
public class DebugSeedReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if ("ru.evgeniy.multiki.DEBUG_CLEAR".equals(a)) {
            Prefs.debugExit(c);
            Log.i("MultikiDebug", "cleared, profile=" + Prefs.profileId(c));
            return;
        }
        if (!"ru.evgeniy.multiki.DEBUG_SEED".equals(a)) return;
        int n = Math.max(0, Math.min(50, i.getIntExtra("n", 0)));
        Prefs.debugEnter(c);
        try {
            List<ShowItem> shows = Catalog.load(c).shows;
            JSONArray items = new JSONArray();
            for (int k = 0; k < n && !shows.isEmpty(); k++) {
                ShowItem s = shows.get(k % shows.size());
                JSONObject o = new JSONObject();
                o.put("id", k < shows.size() ? s.id : s.id + "_dbg" + k);
                o.put("kind", "show");
                o.put("title", s.title);
                o.put("thumb", s.poster == null ? "" : s.poster);
                o.put("showId", s.id);
                o.put("shape", Favorites.APPLE);
                o.put("status", Favorites.GROWN);
                o.put("source", "child");
                o.put("at", System.currentTimeMillis() - k);
                items.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("items", items);
            Prefs.setFavoritesJson(c, root);
            Log.i("MultikiDebug", "seeded " + n + " in profile " + Prefs.profileId(c));
        } catch (Exception e) {
            Log.w("MultikiDebug", "seed failed", e);
        }
    }
}
