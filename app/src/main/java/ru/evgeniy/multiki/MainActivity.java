package ru.evgeniy.multiki;

import android.content.Intent;
import android.content.res.Configuration;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.annotation.SuppressLint;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

/** Главный экран ребёнка: одна кнопка Play, до 4 героев и «Ещё мультики». */
public class MainActivity extends AppCompatActivity {
    private Catalog catalog;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean probeRunning = new AtomicBoolean(false);
    private final Set<String> hidden = new HashSet<>();
    private final List<ShowItem> tiles = new ArrayList<>();
    private TilesAdapter adapter;
    private HomeFeedRenderPolicy.Snapshot renderSnapshot;
    private Boolean lastOffline;
    private Boolean lastNightPalette;
    private Boolean lastAdsFree;
    private Set<String> lastAllowedShows = new HashSet<>();
    private ConnectivityManager connectivityManager;
    private boolean networkCallbackRegistered;
    private final Runnable networkRefresh = () -> {
        boolean wasOffline = Boolean.TRUE.equals(lastOffline);
        boolean online = Connectivity.online(this);
        showOffline(!online);
        if (online && wasOffline) {
            probeEmpty(true);
            Warmup.start(this);
        }
    };
    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(@NonNull Network network) { postNetworkRefresh(); }
                @Override public void onLost(@NonNull Network network) { postNetworkRefresh(); }
                @Override public void onCapabilitiesChanged(@NonNull Network network,
                        @NonNull NetworkCapabilities capabilities) { postNetworkRefresh(); }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // AppCompatDelegate меняет режим не на всех старых конфигурациях
        // одинаково. Назначаем тему до создания окна, чтобы переключатель
        // «Спокойной ночи» был виден сразу после возврата из кабинета.
        boolean nightPalette = Prefs.nightPalette(this);
        setTheme(nightPalette ? R.style.Theme_Multiki_Night : R.style.Theme_Multiki);
        getDelegate().setLocalNightMode(nightPalette
                ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        SunTheme.sync(this);
        setContentView(R.layout.activity_main);
        SunTheme.apply(this);
        catalog = Catalog.load(this);
        lastNightPalette = SunTheme.nightPalette(this);
        lastAdsFree = Prefs.adsFreeOnly(this);
        lastAllowedShows = Prefs.allowedShows(this);
        hidden.addAll(Prefs.knownEmptyShows(this));
        ChildChrome.bind(this, ChildChrome.HOME);
        View retry = findViewById(R.id.btn_offline_retry);
        if (retry != null) retry.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            if (!Connectivity.online(this)) {
                showOffline(true);
                return;
            }
            showOffline(false);
            probeEmpty(true);
            Warmup.start(this);
        });
        RecyclerView grid = findViewById(R.id.tiles);
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        int spans = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                ? Math.max(2, Math.min(4, (screenWidthDp - 100) / 170)) : 2;
        GridLayoutManager glm = new GridLayoutManager(this, spans);
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) { return position < 2 ? spans : 1; }
        });
        grid.setLayoutManager(glm);
        // Каталог обновляется только при реальном изменении данных. Если
        // обновление всё же произошло, стандартный ItemAnimator не должен
        // сдвигать карточки и создавать эффект «прыжка» на детском экране.
        grid.setItemAnimator(null);
        grid.setHasFixedSize(true);
        adapter = new TilesAdapter();
        grid.setAdapter(adapter);
        handleDebugIntent(getIntent());
        refresh();
        probeEmpty();
        grid.post(() -> {
            if (!isFinishing() && Connectivity.online(this)) Warmup.start(this);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        boolean night = SunTheme.nightPalette(this);
        // Родительский кабинет меняет тему у уже существующей MainActivity.
        // Без пересоздания старая палитра оставалась на экране до следующего
        // полного запуска приложения.
        if (lastNightPalette != null && lastNightPalette != night) {
            lastNightPalette = night;
            recreate();
            return;
        }
        lastNightPalette = night;
        SunTheme.apply(this);
        updateOfflineState(true);
        // Возврат из плеера/настроек не должен заново собирать и перерисовывать
        // главную. Синхронизируем скрытые карточки только если набор реально изменился.
        Set<String> latestHidden = Prefs.knownEmptyShows(this);
        boolean adsFreeChanged = lastAdsFree == null || lastAdsFree != Prefs.adsFreeOnly(this);
        Set<String> latestAllowed = Prefs.allowedShows(this);
        boolean whitelistChanged = !lastAllowedShows.equals(latestAllowed);
        if (!hidden.equals(latestHidden) || adsFreeChanged || whitelistChanged) {
            hidden.clear();
            hidden.addAll(latestHidden);
            lastAdsFree = Prefs.adsFreeOnly(this);
            lastAllowedShows = latestAllowed;
            refresh();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (connectivityManager == null || networkCallbackRegistered) return;
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
            networkCallbackRegistered = true;
        } catch (RuntimeException ignored) {
            // Manual retry and onResume remain available on older system WebViews.
        }
    }

    @Override protected void onStop() {
        main.removeCallbacks(networkRefresh);
        if (networkCallbackRegistered && connectivityManager != null) {
            try { connectivityManager.unregisterNetworkCallback(networkCallback); }
            catch (RuntimeException ignored) {}
            networkCallbackRegistered = false;
        }
        super.onStop();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }

    private void showOffline(boolean off) {
        if (lastOffline != null && lastOffline == off) return;
        lastOffline = off;
        View o = findViewById(R.id.offline);
        View tiles = findViewById(R.id.tiles);
        if (o != null) o.setVisibility(off ? View.VISIBLE : View.GONE);
        // Офлайн не должен превращать главный экран в пустой экран: каталог
        // остаётся видимым из локального кэша, а сообщение становится подсказкой.
        if (tiles != null) tiles.setVisibility(View.VISIBLE);
    }

    private void updateOfflineState(boolean retryOnReconnect) {
        boolean wasOffline = Boolean.TRUE.equals(lastOffline);
        boolean online = Connectivity.online(this);
        showOffline(!online);
        if (retryOnReconnect && online && wasOffline) {
            probeEmpty(true);
            Warmup.start(this);
        }
    }

    private void postNetworkRefresh() {
        main.removeCallbacks(networkRefresh);
        main.postDelayed(networkRefresh, 350L);
    }

    private Episode hero;

    private void refresh() {
        java.util.Set<String> childHidden = effectiveHidden();
        List<ShowItem> nextTiles = new ArrayList<>();
        for (ShowItem s : HomePlay.tiles(this, catalog, childHidden)) {
            if (s != null && !"garden".equals(s.type)) nextTiles.add(s);
        }
        Episode nextHero = HomePlay.playTarget(this, catalog, childHidden);
        boolean hasMore = HomePlay.hasMore(this, catalog, childHidden, nextTiles);
        boolean canContinue = nextHero != null && Prefs.resumeSeconds(this, nextHero.id) >= 5;
        HomeFeedRenderPolicy.Snapshot nextSnapshot = HomeFeedRenderPolicy.snapshot(
                nextHero, nextTiles, childHidden, hasMore, canContinue);
        HomeFeedRenderPolicy.Snapshot previousSnapshot = renderSnapshot;
        List<ShowItem> previousTiles = new ArrayList<>(tiles);
        tiles.clear();
        tiles.addAll(nextTiles);
        hero = nextHero;
        renderSnapshot = nextSnapshot;
        if (adapter != null && !nextSnapshot.equals(previousSnapshot)) {
            if (previousSnapshot == null || !nextSnapshot.sameHero(previousSnapshot)) {
                adapter.notifyItemChanged(0);
            }
            if (previousSnapshot == null) {
                if (!nextTiles.isEmpty()) adapter.notifyItemRangeInserted(2, nextTiles.size());
            } else {
                DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                    @Override public int getOldListSize() { return previousTiles.size(); }
                    @Override public int getNewListSize() { return nextTiles.size(); }
                    @Override public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                        ShowItem oldItem = previousTiles.get(oldItemPosition);
                        ShowItem newItem = nextTiles.get(newItemPosition);
                        return oldItem == newItem || oldItem != null && newItem != null
                                && java.util.Objects.equals(oldItem.id, newItem.id);
                    }
                    @Override public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                        return nextSnapshot.tileKeys.get(newItemPosition)
                                .equals(previousSnapshot.tileKeys.get(oldItemPosition));
                    }
                }, true);
                diff.dispatchUpdatesTo(adapter);
            }
        }
        View more = findViewById(R.id.btn_more_shows);
        if (more != null) {
            int visibility = hasMore ? View.VISIBLE : View.GONE;
            if (more.getVisibility() != visibility) more.setVisibility(visibility);
            more.setOnClickListener(v -> {
                TapFeedback.bounce(v);
                Chime.play();
                Speaker.get(this).speak(getString(R.string.more_shows));
                startActivity(new Intent(this, AllShowsActivity.class));
            });
        }
    }

    /** Только с adb: заполнить тестовый профиль сада, не трогая любимые ребёнка. */
    private void handleDebugIntent(Intent i) {
        if (i == null) return;
        if (i.hasExtra("debug_clear")) {
            Prefs.debugExit(this);
            return;
        }
        if (i.hasExtra("debug_seed")) {
            Prefs.debugEnter(this);
            android.content.Intent b = new android.content.Intent("ru.evgeniy.multiki.DEBUG_SEED");
            b.setPackage(getPackageName());
            b.putExtra("n", i.getIntExtra("debug_seed", 0));
            sendBroadcast(b);
        }
    }

    private void playMain() {
        // Продолжение должно использовать тот же набор ограничений, что и
        // карточки. Иначе после настройки белого списка кнопка Play могла
        // открыть запрещённый ранее сохранённый сериал.
        Episode e = HomePlay.playTarget(this, catalog, effectiveHidden());
        if (e != null) {
            Speaker.get(this).speak(e.title);
            openEpisode(e);
            return;
        }
        ShowItem firstShow = HomePlay.firstBrowsableShow(tiles);
        if (firstShow != null) {
            // На чистой установке серии ещё могли не попасть в кэш. Вместо
            // пустого нажатия открываем сериал и даём выбрать доступную серию.
            startActivity(new Intent(this, EpisodesActivity.class)
                    .putExtra("show_id", firstShow.id));
            return;
        }
        if (!tiles.isEmpty() && "garden".equals(tiles.get(0).type) && tiles.size() == 1) {
            startActivity(new Intent(this, GardenActivity.class));
            return;
        }
        if (!tiles.isEmpty() && ("local".equals(tiles.get(0).type) || "local".equals(tiles.get(0).id))) {
            startActivity(new Intent(this, LocalVideosActivity.class));
            return;
        }
        Speaker.get(this).speak(getString(R.string.play_empty));
    }

    private java.util.Set<String> effectiveHidden() {
        java.util.Set<String> out = new java.util.HashSet<>(hidden);
        if (Prefs.whitelistConfigured(this)) {
            for (ShowItem s : catalog.shows) {
                if (!Prefs.isShowAllowed(this, s.id)
                        || !ChildAgePolicy.showVisibleToChild(this, s)) out.add(s.id);
            }
        } else {
            for (ShowItem s : catalog.shows) {
                if (!ChildAgePolicy.showVisibleToChild(this, s)) out.add(s.id);
            }
        }
        return out;
    }

    private void onTile(ShowItem s) {
        if (s == null) return;
        if ("free".equals(s.type) || "free".equals(s.id)) {
            startActivity(new Intent(this, FreeCatalogActivity.class));
            return;
        }
        if ("local".equals(s.type) || "local".equals(s.id)) {
            startActivity(new Intent(this, LocalVideosActivity.class));
            return;
        }
        if ("garden".equals(s.type) || "garden".equals(s.id)) {
            startActivity(new Intent(this, GardenActivity.class));
            return;
        }
        // 1.4: карточка героя открывает папку серий. Большая «Продолжить» — сразу смотреть.
        Speaker.get(this).speak(s.title);
        Intent i = new Intent(this, EpisodesActivity.class);
        i.putExtra("show_id", s.id);
        startActivity(i);
    }

    private void openEpisode(Episode e) {
        if (e == null) return;
        int blockedMessage = ChildPlaybackPolicy.blockMessage(this, e);
        if (blockedMessage != 0 && !ChildPlaybackPolicy.canOpen(this, e, false)) {
            android.widget.Toast.makeText(this, blockedMessage, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        ShowItem show = catalog == null ? null : catalog.byId(e.showId);
        String reviewedShowId = show == null ? null : show.id;
        Runnable ageReview = () -> EpisodeSafety.askIfNeeded(this, show, e,
                () -> openEpisodeNow(e, reviewedShowId));
        if (WatchTimer.get(this).isExpired() || !AccessGuard.canWatch(this)) {
            ParentGate.ask(this, () -> {
                WatchTimer.get(this).reset();
                ageReview.run();
            });
            return;
        }
        ageReview.run();
    }

    private void openEpisodeNow(Episode e, String reviewedShowId) {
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
        i.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, e.id);
        i.putExtra("show_id", e.showId);
        if (reviewedShowId != null)
            i.putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, reviewedShowId);
        startActivity(i);
    }

    private void probeEmpty() { probeEmpty(false); }

    private void probeEmpty(boolean force) {
        // В офлайне не заменяем рабочий кэш пустыми результатами и не создаём
        // лишних сетевых задач при каждом входе на главный экран.
        if (!Connectivity.online(this)) return;
        // Проверка каналов имеет TTL в Prefs. Запрашиваем только отсутствующие
        // или устаревшие записи; восстановление сети принудительно обновляет весь каталог.
        List<ShowItem> toProbe = Prefs.catalogShowsNeedingProbe(this, catalog.shows, force);
        if (toProbe.isEmpty() || !probeRunning.compareAndSet(false, true)) return;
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
                        Recommend.Library.mergeFirstPage(MainActivity.this, s.id, tagged);
                    }
                    if (n != null) Prefs.setHasVideos(MainActivity.this, s.id, n);
                } catch (Exception e) {
                    android.util.Log.w(RutubeApi.TAG, "probe " + s.id, e);
                } finally {
                    // Не обновляем RecyclerView после каждого канала: это
                    // вызывало каскадные перерисовки и визуальные скачки.
                    if (remaining.decrementAndGet() == 0) {
                        probeRunning.set(false);
                        main.post(() -> {
                            Set<String> latest = Prefs.knownEmptyShows(MainActivity.this);
                            if (!hidden.equals(latest)) {
                                hidden.clear();
                                hidden.addAll(latest);
                                refresh();
                            }
                        });
                    }
                }
            });
        }
    }

    /** Позиция 0 — большая карточка «Продолжить», 1 — заголовок «Герои», дальше герои. */
    class TilesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        static final int T_HERO = 0, T_SECTION = 1, T_TILE = 2, T_MORE = 3;

        boolean isMore(int position) {
            return HomePlay.hasMore(MainActivity.this, catalog, hidden, tiles)
                    && position == 2 + tiles.size();
        }

        @Override public int getItemViewType(int position) {
            if (position == 0) return T_HERO;
            if (position == 1) return T_SECTION;
            if (isMore(position)) return T_MORE;
            return T_TILE;
        }

        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int res = viewType == T_HERO ? R.layout.item_home_hero
                    : viewType == T_SECTION ? R.layout.item_home_section
                    : viewType == T_MORE ? R.layout.item_home_more
                    : R.layout.item_home_tile;
            View v = getLayoutInflater().inflate(res, parent, false);
            return new RecyclerView.ViewHolder(v) {};
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
            View v = h.itemView;
            if (position == 0) {
                ImageView poster = v.findViewById(R.id.play_poster);
                TextView label = v.findViewById(R.id.hero_label);
                TextView title = v.findViewById(R.id.hero_title);
                boolean cont = hero != null && Prefs.resumeSeconds(MainActivity.this, hero.id) >= 5;
                label.setText(cont ? R.string.home_continue : R.string.home_start);
                String posterUrl = null;
                if (hero != null) {
                    title.setText(displayTitle(hero));
                    posterUrl = hero.thumbnail;
                } else if (!tiles.isEmpty() && tiles.get(0).poster != null && !tiles.get(0).poster.isEmpty()) {
                    title.setText(tiles.get(0).title);
                    posterUrl = tiles.get(0).poster;
                } else {
                    title.setText("");
                }
                String posterKey = posterUrl == null ? "" : posterUrl;
                if (!posterKey.equals(poster.getTag())) {
                    poster.setTag(posterKey);
                    if (posterKey.isEmpty()) poster.setImageResource(R.drawable.ic_video_placeholder);
                    else ImageLoader.get().load(poster, posterKey);
                }
                String desc = hero != null ? getString(R.string.play_now) + ". " + displayTitle(hero) : getString(R.string.play_now);
                v.setContentDescription(desc);
                pressable(v, () -> { Chime.play(); playMain(); });
                return;
            }
            if (position == 1) return;
            if (getItemViewType(position) == T_MORE) {
                v.setContentDescription(getString(R.string.more_shows));
                pressable(v, () -> {
                    Chime.play();
                    startActivity(new Intent(MainActivity.this, AllShowsActivity.class));
                });
                return;
            }
            ShowItem s = tiles.get(position - 2);
            ImageView poster = v.findViewById(R.id.poster);
            TextView name = v.findViewById(R.id.name);
            v.setContentDescription(s.title);
            name.setText(s.title);
            if (s.poster != null && !s.poster.isEmpty()) {
                // Показываем всю обложку: centerCrop слишком сильно увеличивал
                // вертикальные постеры и обрезал персонажей на главной.
                poster.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            }
            String posterUrl = s.poster == null || s.poster.isEmpty() ? "" : s.poster;
            if (!posterUrl.equals(poster.getTag())) {
                poster.setTag(posterUrl);
                if (posterUrl.isEmpty()) poster.setImageResource("free".equals(s.type)
                        ? R.drawable.ic_free_catalog : R.drawable.ic_video_placeholder);
                else ImageLoader.get().load(poster, posterUrl);
            }
            pressable(v, () -> { Chime.play(); onTile(s); });
        }

        @Override public int getItemCount() { return 2 + tiles.size(); }

        private String displayTitle(Episode e) {
            if (e == null) return "";
            if (e.isLocal() || LocalFiles.isVideoName(e.title)) return LocalFiles.titleOf(e.title);
            return e.title == null ? "" : e.title;
        }
    }

    /** Нажатие: карточка мягко вдавливается под пальцем и пружинит обратно. */
    @SuppressLint("ClickableViewAccessibility")
    private void pressable(View v, Runnable action) {
        v.setOnTouchListener((view, ev) -> {
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.985f).scaleY(0.985f).setDuration(70).start();
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
                    break;
            }
            return false;
        });
        v.setOnClickListener(x -> action.run());
    }
}
