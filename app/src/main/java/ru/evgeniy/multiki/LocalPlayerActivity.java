package ru.evgeniy.multiki;

import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local files and verified free videos in Media3/ExoPlayer. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class LocalPlayerActivity extends AppCompatActivity implements WatchTimer.Listener {
    private static final String STATE_PLAYBACK_INDEX = "playback.current_index";
    private static final String STATE_PLAYBACK_EPISODE = "playback.current_episode";
    private long lastRateAt;
    private static final long PANEL_HIDE_MS = 5000L;
    private static final int REQ_CARE = 47;
    private PlayerView playerView;
    private ExoPlayer player;
    private View rest;
    private View panel;
    private View edge;
    private View meta;
    private View rateBar;
    private View tapLock;
    private LinearLayout recsBox;
    private Button btnNext;
    private List<Episode> episodes;
    private int index;
    private boolean playing;
    private boolean ended;
    /** 0 — нет реакции, 1 — лайк, 2 — дизлайк. Защищает от повторного начисления. */
    private int reaction;
    /** All reaction entry points share one one-shot state for the current episode. */
    private boolean ratedThis;
    private boolean completeLogged;
    private boolean launchedEye;
    private boolean eyeThenNext;
    private boolean tapUnlocked;
    private int lastLoggedSec;
    private int autoplayed;
    private boolean foreground;
    private boolean hasResumed;
    private boolean forceRutubeHls;
    private boolean directHlsPlayback;
    private boolean hlsFallbackHandled;
    private int loadGeneration;
    private final ExecutorService resolver = Executors.newSingleThreadExecutor();
    /** True only when playback was active before onPause paused the player. */
    private boolean resumePlaybackAfterBackground;
    private boolean pausedForBackground;
    private WatchTimer timer;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable hidePanel = this::autoHideOrAdvance;
    private final Runnable poll = this::pollProgress;
    private final Runnable relock = () -> setTapLocked(true);
    private final Runnable unlockLong = this::unlockTaps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_local_player);
        timer = WatchTimer.get(this);
        episodes = (ArrayList<Episode>) getIntent().getSerializableExtra("episodes");
        int launchIndex = getIntent().getIntExtra("index", 0);
        index = launchIndex;
        if (episodes == null) episodes = new ArrayList<>();
        forceRutubeHls = getIntent().getBooleanExtra("rutube_hls", false);
        restorePlaybackState(savedInstanceState, launchIndex);
        Episode currentEpisode = index >= 0 && index < episodes.size() ? episodes.get(index) : null;
        String reviewedId = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE);
        boolean parentBrowse = getIntent().getBooleanExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, false);
        if (!parentBrowse && EpisodeSafety.requiresParentReview(this, currentEpisode)
                && (reviewedId == null || !reviewedId.equals(currentEpisode.id))) {
            EpisodeSafety.askIfNeeded(this, currentEpisode, () -> {
                getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, currentEpisode.id);
                recreate();
            }, this::finish);
            return;
        }
        // Older app versions could route RUTUBE IDs here for direct HLS playback.
        // Keep old intents safe and send those videos through the documented player.
        if (PlaybackRoutePolicy.shouldUseRutubeEmbed(currentEpisode) && !forceRutubeHls) {
            openRutubeEmbed(currentEpisode);
            return;
        }
        NightMode.apply(this);
        playerView = findViewById(R.id.player_view);
        DefaultRenderersFactory rf = new DefaultRenderersFactory(this)
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF);
        player = new ExoPlayer.Builder(this, rf).build();
        playerView.setPlayer(player);
        playerView.setUseController(true);
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                playing = false;
                timer.setPlaying(false);
                if (directHlsPlayback) fallbackToOfficialRutube();
                else Toast.makeText(LocalPlayerActivity.this, R.string.error_play, Toast.LENGTH_LONG).show();
            }
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_ENDED) onContentEnded();
            }
            @Override public void onIsPlayingChanged(boolean isPlaying) {
                playing = isPlaying;
                if (!timer.isExpired()) timer.setPlaying(isPlaying);
                main.removeCallbacks(poll);
                if (isPlaying) main.postDelayed(poll, 1000);
            }
        });
        btnNext = findViewById(R.id.btn_next);
        if (btnNext != null) btnNext.setOnClickListener(v -> nextEpisode());
        rest = findViewById(R.id.rest);
        panel = findViewById(R.id.side_panel);
        edge = findViewById(R.id.edge_hot);
        meta = findViewById(R.id.player_meta);
        rateBar = findViewById(R.id.rate_bar);
        recsBox = findViewById(R.id.recs);
        bindTapLock();
        View.OnClickListener like = v -> rate(true);
        View.OnClickListener dislike = v -> rate(false);
        findViewById(R.id.btn_like).setOnClickListener(like);
        findViewById(R.id.btn_like_bar).setOnClickListener(like);
        findViewById(R.id.btn_dislike).setOnClickListener(dislike);
        findViewById(R.id.btn_dislike_bar).setOnClickListener(dislike);
        edge.setOnClickListener(v -> showPanel(false));
        edge.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                showPanel(false);
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_unlock).setOnClickListener(v ->
                ParentGate.ask(this, () -> {
                    timer.reset();
                    rest.setVisibility(View.GONE);
                    loadCurrent();
                }));
        timer.addListener(this);
        if (timer.isExpired()) showRest();
        else loadCurrent();
    }

    private void bindTapLock() {
        tapLock = findViewById(R.id.tap_lock);
        if (tapLock == null) return;
        tapLock.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                main.postDelayed(unlockLong, 3000);
                return true;
            }
            if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                main.removeCallbacks(unlockLong);
                return true;
            }
            return true;
        });
        setTapLocked(true);
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean landscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE;
        resizeRestOverlay(landscape);
        int panelWidth = px(landscape ? 232 : 260);
        if (panel != null) {
            ViewGroup.LayoutParams params = panel.getLayoutParams();
            params.width = panelWidth;
            panel.setLayoutParams(params);
        }
        if (edge != null) {
            ViewGroup.LayoutParams params = edge.getLayoutParams();
            params.width = px(landscape ? 24 : 28);
            edge.setLayoutParams(params);
        }
        if (rateBar != null) {
            ViewGroup.LayoutParams params = rateBar.getLayoutParams();
            params.height = px(landscape ? 48 : 56);
            rateBar.setLayoutParams(params);
        }
        resizeAction(R.id.btn_like_bar, landscape ? 56 : 72, landscape ? 40 : 48);
        resizeAction(R.id.btn_dislike_bar, landscape ? 56 : 72, landscape ? 40 : 48);
        View next = findViewById(R.id.btn_next);
        if (next != null) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) next.getLayoutParams();
            params.height = px(landscape ? 48 : 56);
            params.setMargins(px(landscape ? 10 : 16), px(landscape ? 10 : 16),
                    px(landscape ? 10 : 16), px(landscape ? 10 : 16));
            next.setLayoutParams(params);
            if (next instanceof Button) ((Button) next).setTextSize(landscape ? 13 : 16);
        }
        if (playerView != null) playerView.requestLayout();
    }

    private void resizeRestOverlay(boolean landscape) {
        if (rest == null) return;
        int padding = px(landscape ? 18 : 32);
        rest.setPadding(padding, padding, padding, padding);
        TextView title = findViewById(R.id.rest_title_text);
        if (title != null) title.setTextSize(landscape ? 28 : 36);
        TextView body = findViewById(R.id.rest_body_text);
        if (body != null) {
            body.setTextSize(landscape ? 16 : 20);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) body.getLayoutParams();
            params.topMargin = px(landscape ? 10 : 16);
            body.setLayoutParams(params);
        }
        Button unlock = findViewById(R.id.btn_unlock);
        if (unlock != null) {
            unlock.setTextSize(landscape ? 20 : 26);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) unlock.getLayoutParams();
            params.topMargin = px(landscape ? 16 : 28);
            unlock.setLayoutParams(params);
        }
    }

    private void resizeAction(int id, int widthDp, int heightDp) {
        View action = findViewById(id);
        if (action == null) return;
        ViewGroup.LayoutParams params = action.getLayoutParams();
        params.width = px(widthDp);
        params.height = px(heightDp);
        action.setLayoutParams(params);
    }

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void setTapLocked(boolean locked) {
        if (tapLock == null) return;
        if (!Prefs.tapLockEnabled(this)) {
            tapLock.setVisibility(View.GONE);
            tapUnlocked = true;
            return;
        }
        tapUnlocked = !locked;
        tapLock.setVisibility(locked ? View.VISIBLE : View.GONE);
        if (!locked) {
            main.removeCallbacks(relock);
            main.postDelayed(relock, 20000);
        }
    }

    private void unlockTaps() {
        setTapLocked(false);
        Chime.soft();
    }

    private void loadCurrent() {
        if (index < 0 || index >= episodes.size()) {
            finish();
            return;
        }
        ended = false;
        completeLogged = false;
        reaction = 0;
        ratedThis = false;
        setRatingButtonsEnabled(true);
        playing = false;
        hideChrome();
        Episode e = episodes.get(index);
        final int generation = ++loadGeneration;
        player.stop();
        timer.setPlaying(false);
        main.removeCallbacks(poll);
        if (forceRutubeHls && HlsPlaybackPolicy.supportsRutubeHls(e)) {
            resolver.execute(() -> {
                try {
                    Uri manifest = RutubeHlsResolver.resolve(e.id);
                    main.post(() -> {
                        if (!isDestroyed() && !isFinishing() && generation == loadGeneration)
                            playResolved(e, manifest, true);
                    });
                } catch (Exception error) {
                    main.post(() -> {
                        if (!isDestroyed() && !isFinishing() && generation == loadGeneration)
                            fallbackToOfficialRutube();
                    });
                }
            });
            return;
        }
        if (PlaybackRoutePolicy.shouldUseRutubeEmbed(e)) {
            openRutubeEmbed(e);
            return;
        }
        playResolved(e, Uri.parse(e.id), false);
    }

    private void playResolved(Episode e, Uri uri, boolean hls) {
        try {
            player.stop();
            directHlsPlayback = hls;
            if (hls) {
                androidx.media3.datasource.DefaultHttpDataSource.Factory http =
                        new androidx.media3.datasource.DefaultHttpDataSource.Factory()
                                .setUserAgent(RutubeApi.UA)
                                .setDefaultRequestProperties(java.util.Collections.singletonMap(
                                        "Referer", "https://rutube.ru/"));
                player.setMediaSource(new androidx.media3.exoplayer.hls.HlsMediaSource.Factory(http)
                        .createMediaSource(MediaItem.fromUri(uri)));
            } else if (FreeMovieMediaCache.shouldCache(uri)) {
                player.setMediaSource(new androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(
                        FreeMovieMediaCache.dataSource(this))
                        .createMediaSource(MediaItem.fromUri(uri)));
            } else player.setMediaItem(MediaItem.fromUri(uri));
            int resume = Prefs.resumeSeconds(this, e.id);
            player.prepare();
            if (resume >= 5) player.seekTo(resume * 1000L);
            player.setPlayWhenReady(foreground && !timer.isExpired());
            bindPlayerMeta(e);
            lastLoggedSec = resume >= 5 ? resume : 0;
            tapUnlocked = false;
            setTapLocked(true);
            updateNext();
            edge.setVisibility(View.VISIBLE);
            main.removeCallbacks(poll);
            main.postDelayed(poll, 1000);
        } catch (Exception ex) {
            if (hls) fallbackToOfficialRutube();
            else Toast.makeText(this, R.string.error_play, Toast.LENGTH_SHORT).show();
        }
    }

    private void fallbackToOfficialRutube() {
        if (isFinishing() || hlsFallbackHandled) return;
        hlsFallbackHandled = true;
        directHlsPlayback = false;
        boolean parentBrowse = getIntent().getBooleanExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, false);
        if (!HlsPlaybackPolicy.shouldFallbackToOfficial(parentBrowse)) {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(R.string.hls_fallback_title)
                    .setMessage(R.string.hls_fallback_child)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> finish())
                    .setOnCancelListener(dialog -> finish())
                    .show();
            return;
        }
        Toast.makeText(this, R.string.hls_fallback, Toast.LENGTH_LONG).show();
        if (index < 0 || index >= episodes.size()) {
            finish();
            return;
        }
        Episode episode = episodes.get(index);
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("episodes", new ArrayList<>(episodes));
        intent.putExtra("index", index);
        intent.putExtra("show_id", episode.showId);
        intent.putExtra("skip_hls_default", true);
        intent.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, episode.id);
        intent.putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, episode.showId);
        intent.putExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, true);
        startActivity(intent);
        finish();
    }

    private void openRutubeEmbed(Episode episode) {
        if (isFinishing() || episode == null) return;
        if (index < 0 || index >= episodes.size()) {
            finish();
            return;
        }
        android.content.Intent intent = new android.content.Intent(this, PlayerActivity.class);
        intent.putExtra("episodes", new ArrayList<>(episodes));
        intent.putExtra("index", index);
        intent.putExtra("show_id", episode.showId);
        intent.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, episode.id);
        startActivity(intent);
        finish();
    }

    private void bindPlayerMeta(Episode e) {
        if (meta == null || e == null) return;
        TextView title = findViewById(R.id.player_meta_title);
        TextView episode = findViewById(R.id.player_meta_episode);
        ShowItem show = Catalog.load(this).byId(e.showId);
        if (title != null) title.setText(show == null ? "Мультик" : show.title);
        if (episode != null) episode.setText(e.title == null ? "" : e.title);
        meta.setVisibility(View.VISIBLE);
        main.postDelayed(() -> { if (meta != null) meta.setVisibility(View.GONE); }, 4500L);
    }

    private void pollProgress() {
        if (player != null && player.isPlaying()) {
            long pos = player.getCurrentPosition();
            long dur = player.getDuration();
            int sec = (int) (pos / 1000);
            if (sec > lastLoggedSec) {
                WatchLog.addSeconds(this, sec - lastLoggedSec);
                lastLoggedSec = sec;
            }
            if (index >= 0 && index < episodes.size()) {
                Prefs.saveProgress(this, episodes.get(index).id, pos / 1000.0, dur > 0 ? dur / 1000.0 : 0,
                        episodes.get(index).showId, episodes.get(index).title, episodes.get(index).thumbnail,
                        false, episodes.get(index).age);
                if (Recommend.maybeMarkWatched(this, episodes.get(index).showId, episodes.get(index).id,
                        pos / 1000.0, dur > 0 ? dur / 1000.0 : 0)) {
                    completeLogged = true;
                }
            }
        }
        if (playing && !ended) main.postDelayed(poll, 1000);
    }

    private void rate(boolean up) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastRateAt < 500) return;
        lastRateAt = now;
        if (index < 0 || index >= episodes.size()) return;
        int next = up ? 1 : 2;
        if (!PlayerActivity.acceptsReaction(ratedThis, reaction, up)) {
            TextView sameHint = findViewById(R.id.rate_hint);
            if (sameHint != null) sameHint.setText(up ? R.string.liked : R.string.disliked);
            bumpPanelTimer();
            return;
        }
        String sid = episodes.get(index).showId;
        if (up) Recommend.like(this, sid);
        else Recommend.dislike(this, sid);
        reaction = next;
        ratedThis = true;
        setRatingButtonsEnabled(false);
        TextView hint = findViewById(R.id.rate_hint);
        if (hint != null) hint.setText(up ? R.string.liked : R.string.disliked);
        bumpPanelTimer();
    }

    private void setRatingButtonsEnabled(boolean enabled) {
        int[] ids = {R.id.btn_like, R.id.btn_like_bar, R.id.btn_dislike, R.id.btn_dislike_bar};
        for (int id : ids) {
            View button = findViewById(id);
            if (button != null) {
                button.setEnabled(enabled);
                button.setAlpha(enabled ? 1f : 0.55f);
            }
        }
    }

    private void showPanel(boolean atEnd) {
        ended = atEnd || ended;
        panel.setVisibility(View.VISIBLE);
        rateBar.setVisibility(View.VISIBLE);
        edge.setVisibility(View.GONE);
        fillRecs();
        bumpPanelTimer();
    }

    private void hideChrome() {
        main.removeCallbacks(hidePanel);
        panel.setVisibility(View.GONE);
        rateBar.setVisibility(View.GONE);
        edge.setVisibility(View.VISIBLE);
    }

    private void bumpPanelTimer() {
        main.removeCallbacks(hidePanel);
        main.postDelayed(hidePanel, PANEL_HIDE_MS);
    }

    private void autoHideOrAdvance() {
        if (ended) {
            if (!timer.isExpired()) nextOrCare();
            else showRest();
        } else {
            hideChrome();
        }
    }

    private void fillRecs() {
        recsBox.removeAllViews();
        List<Episode> rec = Recommend.pickForChild(this, "local",
                index >= 0 && index < episodes.size() ? episodes.get(index).id : "", 5);
        if (rec.isEmpty() && index + 1 < episodes.size()) {
            rec = new ArrayList<>(episodes.subList(index + 1, Math.min(episodes.size(), index + 6)));
        }
        rec = ChildPlaybackPolicy.filterRecommendations(this, rec);
        for (final Episode e : rec) {
            View row = getLayoutInflater().inflate(R.layout.item_rec, recsBox, false);
            TextView name = row.findViewById(R.id.name);
            ImageView thumb = row.findViewById(R.id.thumb);
            name.setText(e.title);
            if (e.thumbnail != null && !e.thumbnail.isEmpty()) ImageLoader.get().load(thumb, e.thumbnail);
            else thumb.setImageResource(R.drawable.ic_video_placeholder);
            row.setOnClickListener(v -> playRecommended(e));
            recsBox.addView(row);
        }
    }

    private void playRecommended(Episode e) {
        if (e == null) return;
        if (!ChildPlaybackPolicy.canOpen(this, e, false)) {
            int message = ChildPlaybackPolicy.blockMessage(this, e);
            if (message != 0) Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!AccessGuard.canWatch(this)) {
            ParentGate.ask(this, () -> {
                timer.reset();
                playRecommendedAfterAccess(e);
            });
            return;
        }
        playRecommendedAfterAccess(e);
    }

    private void playRecommendedAfterAccess(Episode e) {
        EpisodeSafety.askIfNeeded(this, e, () -> {
            getIntent().putExtra("age_reviewed_id", e.id);
            int found = -1;
            for (int i = 0; i < episodes.size(); i++) if (e.id.equals(episodes.get(i).id)) found = i;
            if (found >= 0) index = found;
            else { episodes.add(e); index = episodes.size() - 1; }
            loadCurrent();
        });
    }

    private void onContentEnded() {
        if (ended) return;
        ended = true;
        playing = false;
        timer.setPlaying(false);
        if (index >= 0 && index < episodes.size() && !completeLogged) {
            Recommend.completed(this, episodes.get(index).showId, episodes.get(index).id);
            completeLogged = true;
        }
        if (timer.isExpired() || Prefs.oneEpisode(this)) { showRest(); return; }
        autoplayed++;
        nextOrCare();
    }

    private void nextOrCare() {
        if (Prefs.careBreaksEnabled(this) && autoplayed >= Care.autoplayMax(this)) {
            maybeStartCare(false);
            return;
        }
        if (Prefs.eyeBreakBetween(this)) {
            maybeStartEyeBreak(true);
            return;
        }
        showPanel(true);
        updateNext();
    }

    private void showRest() {
        timer.setPlaying(false);
        try { if (player != null) player.pause(); } catch (Exception ignored) {}
        hideChrome();
        rest.setVisibility(View.VISIBLE);
        if (tapLock != null) tapLock.setVisibility(View.GONE);
        Speaker.get(this).speak(Care.ritualLine());
        updateNext();
    }

    private void updateNext() {
        if (btnNext == null) return;
        int n = index + 1;
        boolean hide = Prefs.hideWatched(this);
        while (n < episodes.size() && hide && Prefs.isWatched(this, episodes.get(n).id)) n++;
        boolean show = ended && n < episodes.size() && (rest == null || rest.getVisibility() != View.VISIBLE);
        btnNext.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) btnNext.setText(EpisodeGroups.nextLabel(episodes.get(n), episodes));
    }

    private void maybeStartEyeBreak(boolean thenNext) {
        if (launchedEye) return;
        launchedEye = true;
        eyeThenNext = thenNext;
        timer.setPlaying(false);
        try { if (player != null) player.pause(); } catch (Exception ignored) {}
        if (btnNext != null) btnNext.setVisibility(View.GONE);
        Intent eye = new Intent(this, EyeBreakActivity.class);
        if (index >= 0 && index < episodes.size()) eye.putExtra("eye_thumb", episodes.get(index).thumbnail);
        startActivity(eye);
    }

    private void maybeStartCare(boolean ritual) {
        timer.setPlaying(false);
        try { if (player != null) player.pause(); } catch (Exception ignored) {}
        hideChrome();
        Intent i = new Intent(this, CareActivity.class);
        if (index >= 0 && index < episodes.size()) {
            i.putExtra(CareActivity.EXTRA_SHOW_ID, episodes.get(index).showId);
            i.putExtra(CareActivity.EXTRA_TITLE, episodes.get(index).title);
        }
        i.putExtra(CareActivity.EXTRA_RITUAL, ritual);
        startActivityForResult(i, REQ_CARE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_CARE) return;
        if (resultCode == Care.RESULT_ANOTHER) {
            autoplayed = 0;
            if (!timer.isExpired()) nextEpisode();
            else showRest();
        } else {
            finish();
        }
    }

    private void nextEpisode() {
        if (Prefs.oneEpisode(this) || timer.isExpired()) { showRest(); return; }
        if (!AccessGuard.canWatch(this)) {
            ParentGate.ask(this, () -> {
                timer.reset();
                advanceNextEpisode();
            });
            return;
        }
        advanceNextEpisode();
    }

    private void restorePlaybackState(Bundle state, int launchIndex) {
        if (state == null) return;
        Episode savedEpisode = (Episode) state.getSerializable(STATE_PLAYBACK_EPISODE);
        if (savedEpisode != null && !PlaybackStatePolicy.contains(episodes, savedEpisode.id)) {
            episodes.add(savedEpisode);
        }
        index = PlaybackStatePolicy.resolveIndex(episodes, savedEpisode,
                state.getInt(STATE_PLAYBACK_INDEX, launchIndex), launchIndex);
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(STATE_PLAYBACK_INDEX, index);
        outState.putSerializable(STATE_PLAYBACK_EPISODE,
                PlaybackStatePolicy.episodeAt(episodes, index));
        super.onSaveInstanceState(outState);
    }

    private void advanceNextEpisode() {
        int next = index + 1;
        boolean hide = Prefs.hideWatched(this);
        while (next < episodes.size() && ((hide && Prefs.isWatched(this, episodes.get(next).id))
                || !ChildPlaybackPolicy.canOpen(this, episodes.get(next), false))) next++;
        if (next < episodes.size()) {
            final int nextIndex = next;
            EpisodeSafety.askIfNeeded(this, episodes.get(nextIndex), () -> {
                index = nextIndex;
                getIntent().putExtra("age_reviewed_id", episodes.get(index).id);
                updateNext();
                loadCurrent();
            });
        } else {
            finish();
        }
    }

    @Override public void onTick(long remainingMs, boolean expired) {
        NightMode.apply(this);
        if (expired && rest.getVisibility() != View.VISIBLE) showRest();
        else if (!expired && rest.getVisibility() != View.VISIBLE && timer.shouldEyeBreak(this)) {
            maybeStartEyeBreak(false);
        }
    }

    @Override protected void onPause() {
        foreground = false;
        pausedForBackground = true;
        resumePlaybackAfterBackground = playing;
        super.onPause();
        timer.setPlaying(false);
        try { if (player != null) player.pause(); } catch (Exception ignored) {}
        pollProgress();
    }

    @Override protected void onResume() {
        super.onResume();
        NightMode.apply(this);
        foreground = true;
        if (player == null || rest == null) return;
        boolean firstResume = !hasResumed;
        hasResumed = true;
        boolean restoreAfterBackground = pausedForBackground;
        pausedForBackground = false;
        if (firstResume && !timer.isExpired() && rest.getVisibility() != View.VISIBLE) {
            player.play();
            timer.setPlaying(true);
            return;
        }
        boolean shouldResumePlayback = PlaybackLifecyclePolicy.shouldResume(
                restoreAfterBackground, resumePlaybackAfterBackground);
        resumePlaybackAfterBackground = false;
        if (launchedEye) {
            launchedEye = false;
            timer.resetEyeBreak();
            boolean next = eyeThenNext;
            eyeThenNext = false;
            if (next) { nextEpisode(); return; }
            try { if (player != null) player.play(); timer.setPlaying(true); } catch (Exception ignored) {}
            updateNext();
            return;
        }
        if (shouldResumePlayback && !timer.isExpired() && rest.getVisibility() != View.VISIBLE) {
            try { if (player != null) player.play(); timer.setPlaying(true); } catch (Exception ignored) {}
        } else if (restoreAfterBackground) {
            timer.setPlaying(false);
        }
    }

    @Override protected void onDestroy() {
        main.removeCallbacks(hidePanel);
        main.removeCallbacks(poll);
        main.removeCallbacks(relock);
        main.removeCallbacks(unlockLong);
        timer.removeListener(this);
        timer.setPlaying(false);
        if (playerView != null) playerView.setPlayer(null);
        if (player != null) { player.release(); player = null; }
        resolver.shutdownNow();
        super.onDestroy();
    }
}
