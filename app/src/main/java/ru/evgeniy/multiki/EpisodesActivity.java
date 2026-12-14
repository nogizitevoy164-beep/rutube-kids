package ru.evgeniy.multiki;

import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EpisodesActivity extends AppCompatActivity {
    public static final String EXTRA_PARENT_BROWSE = "parent_browse";
    private boolean parentBrowse;
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Episode> items = new ArrayList<>();
    private final java.util.LinkedHashMap<String, Episode> refreshedSnapshot = new java.util.LinkedHashMap<>();
    private final List<Episode> sorted = new ArrayList<>();
    private final List<EpisodeGroups.Block> blocks = new ArrayList<>();
    private final List<Episode> visible = new ArrayList<>();
    private Adapter adapter;
    private ChipAdapter chipsAdapter;
    private TextView status;
    private View statusPanel;
    private View retryButton;
    private View continueHero;
    private RecyclerView chipsView;
    private RecyclerView grid;
    private ShowItem show;
    private Set<String> officialIds;
    private String listSource;
    private int nextPage = 1;
    private boolean loading;
    private boolean started;
    private boolean hasNext = true;
    private int currentBlock;
    private boolean userPickedBlock;
    private boolean openedToContinue;
    private boolean offlineOnly;
    private boolean loadFailed;
    private boolean ageReviewPending;
    private boolean fullRefreshInProgress;
    private ConnectivityManager connectivityManager;
    private boolean networkCallbackRegistered;
    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(@NonNull Network network) {
                    postConnectivityRefresh();
                }

                @Override public void onLost(@NonNull Network network) {
                    postConnectivityRefresh();
                }

                @Override public void onCapabilitiesChanged(@NonNull Network network,
                                                            @NonNull NetworkCapabilities capabilities) {
                    postConnectivityRefresh();
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SunTheme.sync(this);
        setContentView(R.layout.activity_episodes);
        SunTheme.apply(this);
        parentBrowse = getIntent().getBooleanExtra(EXTRA_PARENT_BROWSE, false);
        Catalog catalog = Catalog.load(this);
        officialIds = catalog.officialChannelIds();
        show = catalog.byId(getIntent().getStringExtra("show_id"));
        if (!parentBrowse && show != null && (!Prefs.isShowAllowed(this, show.id) || Prefs.adsFreeOnly(this))) {
            Toast.makeText(this, Prefs.adsFreeOnly(this) ? R.string.ads_free_blocked : R.string.whitelist_blocked, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        TextView title = findViewById(R.id.title);
        title.setText(show == null ? "" : show.title);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        if (!parentBrowse) {
            title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            Speaker.get(this).speak(show == null ? "" : show.title);
        }
        View next = findViewById(R.id.btn_next);
        if (next != null) next.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            Chime.play();
            Episode e = nextToPlay();
            if (e != null) openEpisode(e);
        });
        status = findViewById(R.id.status);
        statusPanel = findViewById(R.id.status_panel);
        retryButton = findViewById(R.id.btn_retry);
        retryButton.setOnClickListener(v -> retryLoad());
        continueHero = findViewById(R.id.continue_hero);
        chipsView = findViewById(R.id.chips);
        chipsView.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        chipsView.setItemAnimator(null);
        chipsAdapter = new ChipAdapter();
        chipsView.setAdapter(chipsAdapter);
        grid = findViewById(R.id.grid);
        int availableWidth = getResources().getConfiguration().screenWidthDp;
        if (getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            availableWidth -= 250;
        int cols = EpisodeGridPolicy.columns(availableWidth);
        GridLayoutManager lm = new GridLayoutManager(this, cols);
        grid.setLayoutManager(lm);
        // The first page may arrive after cached episodes. Keep the current row
        // fixed while more entries are appended, instead of animating tiles in
        // a way that looks like the video cards jump under the child's finger.
        grid.setItemAnimator(null);
        adapter = new Adapter();
        grid.setAdapter(adapter);
        grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy <= 0 || loading || !hasNext) return;
                int last = lm.findLastVisibleItemPosition();
                if (last >= visible.size() - 3) loadMore();
            }
        });
        if (show == null) {
            showStatus(R.string.empty, false);
            return;
        }
        String reviewedShow = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW);
        if (!parentBrowse && ChildAgePolicy.showNeedsParentReview(this, show)
                && !show.id.equals(reviewedShow)) {
            ageReviewPending = true;
            EpisodeSafety.askIfNeeded(this, show, null, () -> {
                getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, show.id);
                loadInitialEpisodes();
            }, this::finish);
            return;
        }
        loadInitialEpisodes();
    }

    private void loadInitialEpisodes() {
        ageReviewPending = false;
        // Сразу показываем локальный снимок. Полный каталог обновляем не чаще
        // TTL, иначе каждое повторное открытие снова качает те же страницы.
        List<Episode> cached = Recommend.Library.of(this, show.id);
        if (!cached.isEmpty()) {
            items.addAll(Dedup.unique(cached));
            rebuildVisible();
        }
        if (Connectivity.online(this)) {
            long checkedAt = Recommend.Library.fullSnapshotSyncedAt(this, show.id);
            if (EpisodeCachePolicy.isFresh(checkedAt, System.currentTimeMillis())) {
                hasNext = false;
                if (cached.isEmpty()) showStatus(R.string.empty, false);
                else hideStatus();
            } else {
                nextPage = 1;
                listSource = null;
                hasNext = true;
                loadMore();
            }
        } else {
            offlineOnly = true;
            hasNext = false;
            showOfflineStatus();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        registerNetworkCallback();
    }

    @Override protected void onResume() {
        super.onResume();
        rebuildVisible();
        updateNextButton();
        refreshConnectivity();
    }

    @Override protected void onStop() {
        started = false;
        unregisterNetworkCallback();
        super.onStop();
    }

    private void registerNetworkCallback() {
        if (networkCallbackRegistered) return;
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (connectivityManager == null) return;
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
            networkCallbackRegistered = true;
        } catch (RuntimeException ignored) {
            // The screen still checks Connectivity in onResume and on manual retry.
        }
    }

    private void unregisterNetworkCallback() {
        if (!networkCallbackRegistered || connectivityManager == null) return;
        try { connectivityManager.unregisterNetworkCallback(networkCallback); }
        catch (RuntimeException ignored) {}
        networkCallbackRegistered = false;
    }

    private void postConnectivityRefresh() {
        main.post(this::refreshConnectivity);
    }

    private void refreshConnectivity() {
        if (!started || ageReviewPending || show == null || isFinishing() || isDestroyed()) return;
        boolean online = Connectivity.online(this);
        if (!online) {
            if (loading) return;
            offlineOnly = true;
            hasNext = false;
            showOfflineStatus();
            return;
        }
        if (!EpisodesNetworkPolicy.shouldRetry(online, offlineOnly, loading, loadFailed)) return;
        long checkedAt = Recommend.Library.fullSnapshotSyncedAt(this, show.id);
        if (EpisodeCachePolicy.isFresh(checkedAt, System.currentTimeMillis())) {
            offlineOnly = false;
            loadFailed = false;
            hasNext = false;
            if (items.isEmpty()) showStatus(R.string.empty, false);
            else hideStatus();
            return;
        }
        offlineOnly = false;
        loadFailed = false;
        hasNext = true;
        nextPage = 1;
        listSource = null;
        loadMore();
    }

    private void retryLoad() {
        if (ageReviewPending || loading || show == null) return;
        if (!Connectivity.online(this)) {
            offlineOnly = true;
            hasNext = false;
            showOfflineStatus();
            return;
        }
        offlineOnly = false;
        loadFailed = false;
        hasNext = true;
        loadMore();
    }

    private void showOfflineStatus() {
        showStatus(items.isEmpty() ? R.string.offline_title : R.string.offline_cached_episodes, true);
    }

    private void showStatus(int message, boolean canRetry) {
        status.setText(message);
        statusPanel.setVisibility(View.VISIBLE);
        retryButton.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }

    private void hideStatus() {
        statusPanel.setVisibility(View.GONE);
        retryButton.setVisibility(View.GONE);
    }

    private void loadMore() {
        if (loading || !hasNext || show == null || offlineOnly) return;
        if (!Connectivity.online(this)) {
            offlineOnly = true;
            hasNext = false;
            showOfflineStatus();
            return;
        }
        loading = true;
        loadFailed = false;
        if (items.isEmpty()) {
            showStatus(R.string.loading, false);
        }
        final int page = nextPage;
        if (page == 1) {
            refreshedSnapshot.clear();
            fullRefreshInProgress = true;
        }
        final String src = listSource;
        pool.execute(() -> {
            try {
                RutubeApi.Page p;
                Log.i(RutubeApi.TAG, "load " + show.id + " " + show.title + " type=" + show.type
                        + " page=" + page + " src=" + src);
                if (page == 1 || src == null || src.startsWith("tv:") || src.startsWith("empty")) {
                    p = RutubeApi.loadShowPage(show, page, null, officialIds);
                } else if (src.startsWith("channel:")) {
                    String ch = src.substring("channel:".length());
                    p = RutubeApi.channelPage(ch, page, emptyToNull(show.titleFilter));
                } else if (src.startsWith("search:")) {
                    p = RutubeApi.searchOfficial(show.title, officialIds, emptyToNull(show.titleFilter), page);
                } else {
                    p = RutubeApi.loadShowPage(show, page, null, officialIds);
                }
                List<Episode> tagged = new ArrayList<>();
                for (Episode e : p.items) tagged.add(e.withShow(show.id));
                final RutubeApi.Page result = new RutubeApi.Page(tagged, p.hasNext, p.page,
                        p.rawCount, p.filteredOut, p.source, p.responseValid, p.probeComplete);
                main.post(() -> apply(result));
            } catch (Exception e) {
                Log.e(RutubeApi.TAG, "load failed " + (show == null ? "?" : show.id), e);
                main.post(() -> {
                    loading = false;
                    loadFailed = true;
                    if (!Connectivity.online(EpisodesActivity.this)) {
                        offlineOnly = true;
                        hasNext = false;
                        showOfflineStatus();
                    } else {
                        showStatus(R.string.error_network, true);
                    }
                });
            }
        });
    }

    private static String emptyToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s;
    }

    private void apply(RutubeApi.Page p) {
        loading = false;
        loadFailed = false;
        offlineOnly = false;
        if (fullRefreshInProgress) {
            for (Episode episode : p.items) {
                if (episode != null && episode.id != null && !episode.id.isEmpty())
                    refreshedSnapshot.putIfAbsent(episode.id, episode);
            }
        }
        if (p.page == 1 && !p.items.isEmpty()) {
            // Keep cached later pages visible while the complete refreshed catalog
            // is assembled. Nothing is persisted until the final page is validated.
            java.util.LinkedHashMap<String, Episode> visibleSnapshot = new java.util.LinkedHashMap<>();
            for (Episode episode : p.items) {
                if (episode != null && episode.id != null && !episode.id.isEmpty())
                    visibleSnapshot.putIfAbsent(episode.id, episode);
            }
            for (Episode episode : Recommend.Library.of(this, show.id)) {
                if (episode != null && episode.id != null && !episode.id.isEmpty())
                    visibleSnapshot.putIfAbsent(episode.id, episode);
            }
            items.clear();
            items.addAll(visibleSnapshot.values());
        } else {
            items.addAll(p.items);
        }
        List<Episode> uniq = Dedup.unique(items);
        items.clear();
        items.addAll(uniq);
        if (p.page == 1 || listSource == null) listSource = p.source;
        hasNext = p.hasNext;
        nextPage = p.page + 1;
        boolean completeRefresh = fullRefreshInProgress
                && EpisodeCachePolicy.isCompleteSnapshot(p.hasNext, p.responseValid, p.probeComplete);
        if (completeRefresh) {
            List<Episode> complete = new ArrayList<>(refreshedSnapshot.values());
            Recommend.Library.replaceFullSnapshot(this, show.id, complete, System.currentTimeMillis());
            items.clear();
            items.addAll(complete);
            refreshedSnapshot.clear();
            fullRefreshInProgress = false;
        } else if (!p.hasNext) {
            // An unvalidated terminal response must leave the previous durable
            // snapshot and its freshness marker untouched.
            refreshedSnapshot.clear();
            fullRefreshInProgress = false;
        }
        Integer verifiedCount = CatalogProbePolicy.cacheVideoCount(p);
        if (verifiedCount != null) {
            Prefs.setHasVideos(this, show.id, Math.max(verifiedCount, items.size()));
        }
        Log.i(RutubeApi.TAG, "ui " + show.id + " +" + p.items.size() + " total=" + items.size()
                + " raw=" + p.rawCount + " src=" + p.source + " has_next=" + hasNext);
        if (items.isEmpty()) {
            if (hasNext && p.rawCount > 0) {
                showStatus(R.string.loading, false);
                loadMore();
            } else {
                showStatus(R.string.empty, false);
                hasNext = false;
            }
            return;
        }
        rebuildVisible();
        // Подгружаем следующие страницы в фоне, чтобы блоки 13–24 и дальше появились сами.
        if (hasNext) loadMore();
    }

    private void rebuildVisible() {
        if (items.isEmpty()) return;
        List<Episode> previousVisible = new ArrayList<>(visible);
        sorted.clear();
        sorted.addAll(EpisodeGroups.sort(items));
        int prevCount = blocks.size();
        blocks.clear();
        blocks.addAll(EpisodeGroups.blocks(sorted));
        if (!userPickedBlock || currentBlock >= blocks.size()) {
            currentBlock = openedToContinue
                    ? Math.min(currentBlock, Math.max(0, blocks.size() - 1))
                    : EpisodeGroups.startBlock(this, blocks, sorted);
            if (!openedToContinue && !sorted.isEmpty()) {
                openedToContinue = true;
                chipsView.post(() -> chipsView.smoothScrollToPosition(currentBlock));
            }
        }
        if (currentBlock < 0) currentBlock = 0;
        if (currentBlock >= blocks.size()) currentBlock = blocks.size() - 1;
        List<Episode> nextVisible = new ArrayList<>();
        boolean hide = Prefs.hideWatched(this);
        if (currentBlock >= 0 && currentBlock < blocks.size()) {
            for (Episode e : blocks.get(currentBlock).items) {
                if (hide && Prefs.isWatched(this, e.id)) continue;
                nextVisible.add(e);
            }
        }
        visible.clear();
        visible.addAll(nextVisible);
        chipsView.setVisibility(blocks.size() > 1 ? View.VISIBLE : View.GONE);
        chipsAdapter.notifyDataSetChanged();
        DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return previousVisible.size(); }
            @Override public int getNewListSize() { return nextVisible.size(); }
            @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                String oldId = previousVisible.get(oldPosition).id;
                String newId = nextVisible.get(newPosition).id;
                return oldId != null && oldId.equals(newId);
            }
            @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                return sameEpisodeRow(previousVisible.get(oldPosition), nextVisible.get(newPosition));
            }
        }, false).dispatchUpdatesTo(adapter);
        bindHero();
        if (visible.isEmpty() && !items.isEmpty() && hide) {
            showStatus(R.string.all_watched, false);
        } else {
            hideStatus();
        }
        if (blocks.size() != prevCount && currentBlock >= 0) {
            chipsView.scrollToPosition(currentBlock);
        }
        updateNextButton();
    }

    private boolean sameEpisodeRow(Episode before, Episode after) {
        if (before == after) return true;
        if (before == null || after == null) return false;
        if (!java.util.Objects.equals(before.title, after.title)
                || !java.util.Objects.equals(before.thumbnail, after.thumbnail)
                || before.duration != after.duration || before.age != after.age
                || before.season != after.season || before.episode != after.episode
                || !java.util.Objects.equals(before.showId, after.showId)) return false;
        return Prefs.isWatched(this, before.id) == Prefs.isWatched(this, after.id)
                && Prefs.progressPercent(this, before.id) == Prefs.progressPercent(this, after.id)
                && Favorites.isGrown(this, before.id) == Favorites.isGrown(this, after.id);
    }

    private void bindHero() {
        Episode cont = EpisodeGroups.continueEpisode(this, sorted);
        if (cont == null || Prefs.isWatched(this, cont.id) && Prefs.progressPercent(this, cont.id) < 3) {
            // still show first unwatched
        }
        if (cont == null) {
            continueHero.setVisibility(View.GONE);
            return;
        }
        continueHero.setVisibility(View.VISIBLE);
        TextView name = continueHero.findViewById(R.id.name);
        TextView sub = continueHero.findViewById(R.id.subtitle);
        ImageView thumb = continueHero.findViewById(R.id.thumb);
        ProgressBar bar = continueHero.findViewById(R.id.progress);
        name.setText(EpisodeGroups.continueLabel(this, cont, sorted));
        name.setTextColor(getResources().getColor(R.color.text_light));
        sub.setText(cont.title);
        ImageLoader.get().load(thumb, cont.thumbnail);
        int pct = Prefs.progressPercent(this, cont.id);
        bar.setProgress(Math.max(pct, 3));
        final Episode play = cont;
        View.OnClickListener go = v -> openEpisode(play);
        continueHero.setOnClickListener(go);
        continueHero.setOnLongClickListener(v -> { Speaker.get(this).speak(play.title); return true; });
    }

    private void selectBlock(int index) {
        if (index < 0 || index >= blocks.size()) return;
        userPickedBlock = true;
        currentBlock = index;
        rebuildVisible();
        grid.scrollToPosition(0);
        // Если нужный блок ещё не догружен — подгружаем дальше.
        int need = blocks.get(index).to;
        if (hasNext && items.size() < need) loadMore();
    }

    private Episode nextToPlay() {
        if (show != null) {
            for (Episode e : Prefs.continueWatching(this)) {
                if (show.id.equals(e.showId)) return e;
            }
        }
        List<Episode> src = sorted.isEmpty() ? items : sorted;
        for (Episode e : src) if (!Prefs.isWatched(this, e.id)) return e;
        return src.isEmpty() ? null : src.get(0);
    }

    private void updateNextButton() {
        View next = findViewById(R.id.btn_next);
        if (next == null) return;
        Episode e = nextToPlay();
        next.setVisibility(e == null ? View.GONE : View.VISIBLE);
        if (e != null) next.setContentDescription(getString(R.string.next_episode) + ". " + e.title);
    }

    private void openEpisode(Episode e) {
        if (e == null) return;
        boolean sessionGate = WatchTimer.get(this).isExpired() || !AccessGuard.canWatch(this);
        Runnable ageReview = () -> {
            if (parentBrowse) openNow(e);
            else {
                String reviewedShow = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW);
                ShowItem showToReview = show != null && show.id.equals(reviewedShow) ? null : show;
                EpisodeSafety.askIfNeeded(this, showToReview, e, () -> openNow(e));
            }
        };
        if (sessionGate) {
            ParentGate.ask(this, () -> {
                WatchTimer.get(this).reset();
                ageReview.run();
            });
            return;
        }
        ageReview.run();
    }

    private void openNow(Episode e) {
        Speaker.get(this).speak(e.title);
        ArrayList<Episode> copy = new ArrayList<>(sorted.isEmpty() ? items : sorted);
        int idx = EpisodeGroups.indexOf(copy, e);
        if (idx < 0) idx = 0;
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("episodes", copy);
        i.putExtra("index", idx);
        i.putExtra("show_id", show.id);
        i.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, e.id);
        i.putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, show.id);
        if (parentBrowse) i.putExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, true);
        startActivity(i);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }

    class ChipAdapter extends RecyclerView.Adapter<ChipAdapter.H> {
        @NonNull @Override
        public H onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new H(getLayoutInflater().inflate(R.layout.item_season, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull H h, int position) {
            EpisodeGroups.Block b = blocks.get(position);
            boolean sel = position == currentBlock;
            if (b.season > 0) h.chip.setText(String.valueOf(b.season));
            else h.chip.setText(String.valueOf(position + 1));
            if (h.sub != null) {
                h.sub.setText(b.season > 0 ? R.string.season_label : R.string.next_series);
                // «серии» как подпись блока без сезона — коротко:
                if (b.season <= 0) h.sub.setText("блок");
            }
            int on = getResources().getColor(R.color.text_light);
            int off = getResources().getColor(R.color.text);
            int muted = getResources().getColor(R.color.muted);
            h.chip.setTextColor(sel ? on : off);
            if (h.sub != null) h.sub.setTextColor(sel ? on : muted);
            h.itemView.setSelected(sel);
            h.itemView.setOnClickListener(v -> selectBlock(h.getAdapterPosition()));
        }

        @Override public int getItemCount() { return blocks.size(); }

        class H extends RecyclerView.ViewHolder {
            final TextView chip;
            final TextView sub;
            H(View v) {
                super(v);
                chip = v.findViewById(R.id.chip);
                sub = v.findViewById(R.id.chip_sub);
            }
        }
    }

    class Adapter extends RecyclerView.Adapter<Adapter.H> {
        @NonNull @Override
        public H onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new H(getLayoutInflater().inflate(R.layout.item_episode, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull H h, int position) {
            Episode e = visible.get(position);
            h.name.setText(e.title);
            if (h.num != null) {
                EpisodeGroups.Numbers n = EpisodeGroups.numbers(e);
                int ordinal = n.episode > 0 ? n.episode : (position + 1);
                h.num.setText(String.valueOf(ordinal));
                h.num.setVisibility(View.VISIBLE);
            }
            ImageLoader.get().load(h.thumb, e.thumbnail);
            boolean watched = Prefs.isWatched(EpisodesActivity.this, e.id);
            int pct = Prefs.progressPercent(EpisodesActivity.this, e.id);
            h.itemView.setAlpha(watched ? 0.55f : 1f);
            if (h.mark != null) h.mark.setVisibility(watched ? View.VISIBLE : View.GONE);
            if (h.progress != null) {
                if (watched || pct >= 3) {
                    h.progress.setVisibility(View.VISIBLE);
                    h.progress.setProgress(watched ? 100 : pct);
                } else {
                    h.progress.setVisibility(View.GONE);
                }
            }
            h.itemView.setOnClickListener(v -> openEpisode(e));
            if (h.fav != null) {
                h.fav.setVisibility(View.VISIBLE);
                boolean inCollection = Favorites.isGrown(EpisodesActivity.this, e.id);
                h.fav.setAlpha(inCollection ? 1f : 0.82f);
                h.fav.setContentDescription(getString(inCollection
                        ? R.string.in_collection : R.string.add_to_collection));
                if (h.fav instanceof ImageView) {
                    ((ImageView) h.fav).setImageResource(inCollection
                            ? R.drawable.ic_collection_on : R.drawable.ic_add_collection);
                }
                h.fav.setOnClickListener(v -> {
                    Favorites.addByChild(EpisodesActivity.this, e.id, "episode", e.title,
                            e.thumbnail, show == null ? e.showId : show.id);
                    Chime.play();
                    h.fav.setAlpha(1f);
                    h.fav.setContentDescription(getString(R.string.in_collection));
                    if (h.fav instanceof ImageView)
                        ((ImageView) h.fav).setImageResource(R.drawable.ic_collection_on);
                });
                h.fav.setOnLongClickListener(v -> {
                    ParentGate.ask(EpisodesActivity.this, () -> {
                        Favorites.remove(EpisodesActivity.this, e.id);
                        h.fav.setAlpha(0.55f);
                    });
                    return true;
                });
            }
        }

        @Override public int getItemCount() { return visible.size(); }

        class H extends RecyclerView.ViewHolder {
            final ImageView thumb;
            final TextView name;
            final TextView num;
            final ImageView mark;
            final ProgressBar progress;
            final View fav;
            H(View v) {
                super(v);
                thumb = v.findViewById(R.id.thumb);
                name = v.findViewById(R.id.name);
                num = v.findViewById(R.id.ep_num);
                mark = v.findViewById(R.id.watched_mark);
                progress = v.findViewById(R.id.progress);
                fav = v.findViewById(R.id.btn_fav);
                v.setFocusable(true);
            }
        }
    }
}
