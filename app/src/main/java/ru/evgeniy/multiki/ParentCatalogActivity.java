package ru.evgeniy.multiki;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class ParentCatalogActivity extends AppCompatActivity {
    private static final TopicDefinition[] LEARNING_TOPICS = {
            new TopicDefinition("colors", null, R.string.collection_colors),
            new TopicDefinition("count", null, R.string.collection_count),
            new TopicDefinition("letters", null, R.string.collection_letters),
            new TopicDefinition("pdd", "traffic", R.string.collection_pdd)
    };

    private Catalog catalog;
    private RowsAdapter rowsAdapter;
    private TextView title;
    private TextView status;
    private TextView accessSummary;
    private EditText search;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<String> hidden = new HashSet<>();
    private String lastRenderKey = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_catalog);
        setTitle(R.string.parent_catalog_title);
        catalog = Catalog.load(this);
        hidden.addAll(Prefs.knownEmptyShows(this));
        title = findViewById(R.id.title);
        status = findViewById(R.id.status);
        accessSummary = findViewById(R.id.access_summary_body);
        RecyclerView rows = findViewById(R.id.grid);
        rows.setLayoutManager(new LinearLayoutManager(this));
        rows.setItemAnimator(null);
        rowsAdapter = new RowsAdapter();
        View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> finish());
        rows.setAdapter(rowsAdapter);
        search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { refresh(); }
        });
        findViewById(R.id.btn_settings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btn_whitelist_reset).setOnClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(R.string.parent_catalog_reset_title)
                    .setMessage(R.string.parent_catalog_reset_confirm)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.parent_catalog_reset, (dialog, which) -> {
                        Prefs.setAllowedShows(this, new HashSet<>());
                        refresh();
                        android.widget.Toast.makeText(this, R.string.parent_catalog_reset_done,
                                android.widget.Toast.LENGTH_SHORT).show();
                    })
                    .show();
        });
        findViewById(R.id.btn_garden).setOnClickListener(v ->
                startActivity(new Intent(this, GardenActivity.class)));
        refresh();
        probeEmpty();
        rows.post(() -> {
            if (!isFinishing() && Connectivity.online(this)) Warmup.start(this);
        });
        View ritual = findViewById(R.id.btn_ritual);
        if (ritual != null) ritual.setOnClickListener(v -> startActivity(new Intent(this, RitualActivity.class)));
        View gal = findViewById(R.id.btn_creations);
        if (gal != null) gal.setOnClickListener(v -> startActivity(new Intent(this, CreationsActivity.class)));
    }

    @Override protected void onResume() {
        super.onResume();
        hidden.clear();
        hidden.addAll(Prefs.knownEmptyShows(this));
        refresh();
        ImageView ritual = findViewById(R.id.btn_ritual);
        if (ritual != null) {
            int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            boolean evening = h >= 16 || h < 4;
            ritual.setImageResource(evening ? R.drawable.ic_moon : R.drawable.ic_sun);
            ritual.setContentDescription(getString(evening
                    ? R.string.ritual_open_evening : R.string.ritual_open_morning));
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }

    private List<ShowItem> visibleShows(String q) {
        List<ShowItem> remote = catalog.filtered(q);
        List<ShowItem> visible = new ArrayList<>();
        for (ShowItem s : remote) {
            if (hidden.contains(s.id)) continue;
            visible.add(s);
        }
        return visible;
    }

    private void refresh() {
        String q = search.getText() == null ? "" : search.getText().toString();
        boolean searching = q.trim().length() > 0;
        boolean adsFree = Prefs.adsFreeOnly(this);
        String band = Prefs.childAgeBand(this);
        // Это родительский экран, поэтому он не должен превращаться в детскую
        // главную при каждом обновлении каталога.
        title.setText(searching ? R.string.search_results : R.string.parent_catalog_title);
        TextView subtitle = findViewById(R.id.subtitle);
        boolean restricted = Prefs.whitelistConfigured(this);
        List<ShowItem> available = visibleShows("");
        int allowedCount = 0;
        for (ShowItem item : available) {
            if (Prefs.isShowAllowed(this, item.id)) allowedCount++;
        }
        if (subtitle != null) {
            if (restricted) subtitle.setText(getString(R.string.parent_catalog_restricted, allowedCount));
            else subtitle.setText(R.string.parent_catalog_unrestricted);
        }
        if (accessSummary != null) accessSummary.setText(restricted
                ? R.string.parent_catalog_limited_help : R.string.parent_catalog_all_help);
        View resetWhitelist = findViewById(R.id.btn_whitelist_reset);
        if (resetWhitelist != null) resetWhitelist.setVisibility(restricted ? View.VISIBLE : View.GONE);

        List<Row> rows = new ArrayList<>();
        if (searching) {
            List<ShowItem> found = new ArrayList<>();
            if (!adsFree) found.addAll(visibleShows(q));
            String ql = q.trim().toLowerCase();
            if ("на телефоне".contains(ql) || Catalog.localTile().title.toLowerCase().contains(ql)) {
                found.add(0, Catalog.localTile());
            }
            if ("скачать".contains(ql) || "законн".contains(ql) || "бесплатн".contains(ql)) {
                found.add(new ShowItem("free", getString(R.string.free_legal), "free", "", "", "", 0, true, "", "", band));
            }
            if (!found.isEmpty()) rows.add(Row.shows(getString(R.string.search_results), found));
        } else {
            List<Episode> cont = Prefs.continueWatching(this);
            if (adsFree) {
                List<Episode> onlyLocal = new ArrayList<>();
                for (Episode e : cont) if (e.isLocal() || "local".equals(e.showId)) onlyLocal.add(e);
                cont = onlyLocal;
            }
            if (!cont.isEmpty()) rows.add(Row.episodes(getString(R.string.row_continue), cont));

            List<ShowItem> forYou = new ArrayList<>();
            forYou.add(new ShowItem("garden", getString(R.string.garden_title), "garden", "", "", "", 0, true, "", "", band));
            forYou.add(Catalog.localTile());
            forYou.add(new ShowItem("free", getString(R.string.free_legal), "free", "", "", "", 0, true, "", "", band));
            if (!adsFree) {
                List<ShowItem> ranked = Recommend.sortForYou(this, visibleShows(""));
                forYou.addAll(ranked);
            }
            rows.add(Row.shows(getString(R.string.for_you), forYou));

            if (!adsFree) {
                List<ShowItem> age = new ArrayList<>();
                for (ShowItem s : catalog.byAgeBand(band)) {
                    if (!hidden.contains(s.id)) age.add(s);
                }
                if (!age.isEmpty()) rows.add(Row.shows(AgeBand.label(band), age));
                List<ShowItem> all = visibleShows("");
                if (!all.isEmpty()) rows.add(Row.shows(getString(R.string.row_shows), all));
            }

            List<ShowItem> learn = availableLearningTopics(this, catalog, hidden, band);
            if (!learn.isEmpty()) rows.add(Row.shows(getString(R.string.collections), learn));

            rows.add(Row.shows(getString(R.string.on_phone), java.util.Collections.singletonList(Catalog.localTile())));
            rows.add(Row.shows(getString(R.string.free_legal),
                    java.util.Collections.singletonList(
                            new ShowItem("free", getString(R.string.free_legal), "free", "", "", "", 0, true, "", "", band))));
        }
        String renderKey = rowKey(rows);
        if (!renderKey.equals(lastRenderKey)) {
            lastRenderKey = renderKey;
            rowsAdapter.setRows(rows);
        }
        boolean empty = rows.isEmpty();
        status.setVisibility(empty ? View.VISIBLE : View.GONE);
        status.setText(adsFree ? R.string.ads_free_hint : R.string.empty);
    }

    private String rowKey(List<Row> rows) {
        StringBuilder key = new StringBuilder();
        for (Row row : rows) {
            key.append(row.title).append('|');
            if (row.isEpisodes()) {
                for (Episode e : row.episodes) {
                    key.append(e.id).append(':')
                            .append(Prefs.progressPercent(this, e.id)).append(':')
                            .append(Prefs.isWatched(this, e.id)).append(',');
                }
            } else {
                for (ShowItem s : row.shows) {
                    key.append(s.id).append(':')
                            .append(Favorites.isGrown(this, s.id)).append(':')
                            .append(Prefs.isShowAllowed(this, s.id)).append(',');
                }
            }
            key.append(';');
        }
        return key.toString();
    }

    private void probeEmpty() {
        if (!Connectivity.online(this)) return;
        // Главный экран уже проверяет те же каналы и сохраняет их результат
        // с общим TTL. Запрашиваем только записи, у которых кэш отсутствует/устарел.
        final List<ShowItem> toProbe = Prefs.catalogShowsNeedingProbe(
                this, catalog.shows, false);
        if (toProbe.isEmpty()) return;
        final Set<String> official = catalog.officialChannelIds();
        final AtomicInteger remaining = new AtomicInteger(toProbe.size());
        for (final ShowItem s : toProbe) {
            pool.execute(() -> {
                try {
                    RutubeApi.Page p = RutubeApi.loadShowPage(s, 1, null, official);
                    Integer n = CatalogProbePolicy.cacheVideoCount(p);
                    if (!p.items.isEmpty()) {
                        List<Episode> tagged = new ArrayList<>();
                        for (Episode e : Dedup.unique(p.items)) tagged.add(e.withShow(s.id));
                        Recommend.Library.mergeFirstPage(ParentCatalogActivity.this, s.id, tagged);
                    }
                    if (n != null) Prefs.setHasVideos(ParentCatalogActivity.this, s.id, n);
                } catch (Exception e) {
                    android.util.Log.w(RutubeApi.TAG, "probe " + s.id, e);
                } finally {
                    if (remaining.decrementAndGet() == 0) {
                        main.post(() -> {
                            hidden.clear();
                            hidden.addAll(Prefs.knownEmptyShows(ParentCatalogActivity.this));
                            refresh();
                        });
                    }
                }
            });
        }
    }

    private void bindFav(CardsAdapter.CH h, String id, String kind, String title, String thumb, String showId) {
        if (h.fav == null) return;
        h.fav.setVisibility(View.VISIBLE);
        h.fav.setAlpha(Favorites.isGrown(this, id) ? 1f : 0.55f);
        h.fav.setOnClickListener(v -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            Favorites.addByChild(this, id, kind, title, thumb, showId);
            Chime.play();
            Speaker.get(this).speak(title);
            h.fav.setAlpha(1f);
        });
        h.fav.setOnLongClickListener(v -> {
            ParentGate.ask(this, () -> {
                Favorites.remove(this, id);
                h.fav.setAlpha(0.55f);
            });
            return true;
        });
    }

    private void bindAllow(CardsAdapter.CH h, String id) {
        if (h.allow == null) return;
        h.accessStatus.setVisibility(View.VISIBLE);
        h.allow.setVisibility(View.VISIBLE);
        boolean allowed = Prefs.isShowAllowed(this, id);
        h.accessStatus.setText(allowed ? R.string.parent_catalog_allowed : R.string.parent_catalog_hidden);
        h.allow.setText(allowed ? R.string.parent_catalog_action_deny : R.string.parent_catalog_action_allow);
        h.allow.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(allowed ? R.color.accent_soft : R.color.tree_soft)));
        h.allow.setTextColor(getColor(allowed ? R.color.accent_dark : R.color.tree));
        h.allow.setOnClickListener(v -> ParentGate.ask(this, () -> {
            if (!Prefs.whitelistConfigured(this)) {
                Set<String> all = new HashSet<>();
                for (ShowItem s : catalog.shows) if (s != null && s.id != null) all.add(s.id);
                Prefs.setAllowedShows(this, WhitelistPolicy.configureByDenying(all, id));
            } else {
                Prefs.setShowAllowed(this, id, !Prefs.isShowAllowed(this, id));
            }
            refresh();
        }));
    }

    static List<ShowItem> availableLearningTopics(Context context, Catalog catalog,
                                                   Set<String> unavailableShows, String band) {
        List<ShowItem> available = new ArrayList<>();
        if (context == null || catalog == null) return available;

        for (TopicDefinition definition : LEARNING_TOPICS) {
            String[] topics = definition.alias == null
                    ? new String[]{definition.id} : new String[]{definition.id, definition.alias};
            for (String topic : topics) {
                if (!hasCatalogTopic(catalog, topic)
                        || !hasVerifiedVideos(context, catalog, topic, unavailableShows)) continue;
                available.add(new ShowItem("col_" + topic, context.getString(definition.titleRes),
                        "collection", "", "", "", 0, true, "", "", band));
                break;
            }
        }
        return available;
    }

    private static boolean hasVerifiedVideos(Context context, Catalog catalog, String topic,
                                             Set<String> unavailableShows) {
        for (ShowItem show : catalog.byTopic(topic)) {
            if (show == null || show.id == null || !show.official
                    || (unavailableShows != null && unavailableShows.contains(show.id))) continue;
            if (!Recommend.Library.of(context, show.id).isEmpty()) return true;
        }
        return false;
    }

    private static boolean hasCatalogTopic(Catalog catalog, String topic) {
        return topic != null && !catalog.byTopic(topic).isEmpty();
    }

    private static final class TopicDefinition {
        final String id;
        final String alias;
        final int titleRes;

        TopicDefinition(String id, String alias, int titleRes) {
            this.id = id;
            this.alias = alias;
            this.titleRes = titleRes;
        }
    }

    void openShow(ShowItem s) {
        if (s == null) return;
        if ("local".equals(s.type) || "local".equals(s.id)) {
            startActivity(new Intent(this, LocalVideosActivity.class));
            return;
        }
        if ("free".equals(s.type) || "free".equals(s.id)) {
            startActivity(new Intent(this, FreeCatalogActivity.class));
            return;
        }
        if ("garden".equals(s.type) || "garden".equals(s.id)) {
            startActivity(new Intent(this, GardenActivity.class));
            return;
        }
        if ("collection".equals(s.type) || (s.id != null && s.id.startsWith("col_"))) {
            Intent i = new Intent(this, CollectionsActivity.class);
            String topic = s.id != null && s.id.startsWith("col_") ? s.id.substring(4) : s.id;
            i.putExtra(CollectionsActivity.EXTRA_TOPIC, topic);
            startActivity(i);
            return;
        }
        Speaker.get(this).speak(s.title);
        Intent i = new Intent(this, EpisodesActivity.class);
        i.putExtra("show_id", s.id);
        i.putExtra(EpisodesActivity.EXTRA_PARENT_BROWSE, true);
        startActivity(i);
    }

    void openEpisode(Episode e) {
        if (e == null) return;
        if (WatchTimer.get(this).isExpired()) {
            ParentGate.ask(this, () -> {
                WatchTimer.get(this).reset();
                openEpisodeNow(e);
            });
            return;
        }
        openEpisodeNow(e);
    }

    private void openEpisodeNow(Episode e) {
        ArrayList<Episode> list = new ArrayList<>();
        if (e.isLocal() || "local".equals(e.showId)) {
            try { list.addAll(LocalFiles.list(this)); } catch (Exception ignored) {}
            if (list.isEmpty()) list.add(e);
            int idx = 0;
            for (int i = 0; i < list.size(); i++) if (e.id.equals(list.get(i).id)) idx = i;
            Intent i = new Intent(this, LocalPlayerActivity.class);
            i.putExtra("episodes", list);
            i.putExtra("index", idx);
            i.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, e.id);
            startActivity(i);
            return;
        }
        List<Episode> more = Recommend.Library.of(this, e.showId);
        if (!more.isEmpty()) list.addAll(Dedup.unique(more));
        if (list.isEmpty()) list.add(e);
        int idx = 0;
        for (int i = 0; i < list.size(); i++) if (e.id.equals(list.get(i).id)) idx = i;
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("episodes", list);
        i.putExtra("index", idx);
        i.putExtra("show_id", e.showId);
        i.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, e.id);
        i.putExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, true);
        startActivity(i);
    }

    static class Row {
        final String title;
        final List<ShowItem> shows;
        final List<Episode> episodes;
        static Row shows(String title, List<ShowItem> shows) { return new Row(title, shows, null); }
        static Row episodes(String title, List<Episode> eps) { return new Row(title, null, eps); }
        Row(String title, List<ShowItem> shows, List<Episode> episodes) {
            this.title = title;
            this.shows = shows;
            this.episodes = episodes;
        }
        boolean isEpisodes() { return episodes != null; }
    }

    class RowsAdapter extends RecyclerView.Adapter<RowsAdapter.RH> {
        private final List<Row> rows = new ArrayList<>();
        void setRows(List<Row> src) {
            rows.clear();
            rows.addAll(src);
            notifyDataSetChanged();
        }
        @NonNull @Override
        public RH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new RH(getLayoutInflater().inflate(R.layout.item_row, parent, false));
        }
        @Override public void onBindViewHolder(@NonNull RH h, int position) {
            Row row = rows.get(position);
            h.title.setText(row.title);
            h.list.setLayoutManager(new LinearLayoutManager(ParentCatalogActivity.this, LinearLayoutManager.HORIZONTAL, false));
            h.list.setAdapter(new CardsAdapter(row));
            h.list.setNestedScrollingEnabled(false);
        }
        @Override public int getItemCount() { return rows.size(); }
        class RH extends RecyclerView.ViewHolder {
            final TextView title;
            final RecyclerView list;
            RH(View v) {
                super(v);
                title = v.findViewById(R.id.row_title);
                list = v.findViewById(R.id.row_list);
            }
        }
    }

    class CardsAdapter extends RecyclerView.Adapter<CardsAdapter.CH> {
        private final Row row;
        CardsAdapter(Row row) { this.row = row; }
        @NonNull @Override
        public CH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new CH(getLayoutInflater().inflate(R.layout.item_parent_catalog_card, parent, false));
        }
        @Override public void onBindViewHolder(@NonNull CH h, int position) {
            if (row.isEpisodes()) {
                Episode e = row.episodes.get(position);
                if (h.allow != null) h.allow.setVisibility(View.GONE);
                if (h.accessStatus != null) h.accessStatus.setVisibility(View.GONE);
                h.name.setText(e.title);
                if (e.thumbnail != null && !e.thumbnail.isEmpty()) ImageLoader.get().load(h.poster, e.thumbnail);
                else {
                    h.poster.setScaleType(ImageView.ScaleType.CENTER);
                    h.poster.setImageResource(R.drawable.ic_video_placeholder);
                }
                int p = Prefs.progressPercent(ParentCatalogActivity.this, e.id);
                h.progress.setVisibility(p > 0 ? View.VISIBLE : View.GONE);
                h.progress.setProgress(p);
                h.itemView.setOnClickListener(v -> openEpisode(e));
                bindFav(h, e.id, "episode", e.title, e.thumbnail, e.showId);
                return;
            }
            ShowItem s = row.shows.get(position);
            h.name.setText(s.title);
            h.accessStatus.setVisibility(View.GONE);
            if ("local".equals(s.type) || "free".equals(s.type) || "garden".equals(s.type) || "collection".equals(s.type)) {
                h.poster.setScaleType(ImageView.ScaleType.CENTER);
                int ic = R.drawable.ic_video_placeholder;
                if ("free".equals(s.type)) ic = R.drawable.ic_download;
                if ("garden".equals(s.type)) ic = R.drawable.ic_garden;
                if ("collection".equals(s.type)) ic = R.drawable.ic_garden;
                h.poster.setImageResource(ic);
                h.poster.setBackgroundColor(0xFFFFE1C2);
            } else {
                h.poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ImageLoader.get().load(h.poster, s.poster);
            }
            h.progress.setVisibility(View.GONE);
            h.itemView.setOnClickListener(v -> openShow(s));
            if ("garden".equals(s.type) || "local".equals(s.type) || "free".equals(s.type) || "collection".equals(s.type)) {
                if (h.fav != null) h.fav.setVisibility(View.GONE);
                if (h.allow != null) h.allow.setVisibility(View.GONE);
            } else {
                bindFav(h, s.id, "show", s.title, s.poster, s.id);
                bindAllow(h, s.id);
            }
        }
        @Override public int getItemCount() {
            return row.isEpisodes() ? row.episodes.size() : row.shows.size();
        }
        class CH extends RecyclerView.ViewHolder {
            final ImageView poster;
            final TextView name;
            final ProgressBar progress;
            final View fav;
            final TextView accessStatus;
            final com.google.android.material.button.MaterialButton allow;
            CH(View v) {
                super(v);
                poster = v.findViewById(R.id.poster);
                name = v.findViewById(R.id.name);
                progress = v.findViewById(R.id.progress);
                fav = v.findViewById(R.id.btn_fav);
                accessStatus = v.findViewById(R.id.access_status);
                allow = v.findViewById(R.id.btn_allow);
            }
        }
    }
}
