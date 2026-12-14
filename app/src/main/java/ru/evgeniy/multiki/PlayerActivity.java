package ru.evgeniy.multiki;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONObject;

import ru.evgeniy.multiki.adlog.AdLogController;
import ru.evgeniy.multiki.adlog.AndroidAdLog;
import ru.evgeniy.multiki.adlog.ShowContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PlayerActivity extends AppCompatActivity implements WatchTimer.Listener {
    private static final String STATE_PLAYBACK_INDEX = "playback.current_index";
    private static final String STATE_PLAYBACK_EPISODE = "playback.current_episode";
    private static final String STATE_PLAYBACK_SHOW = "playback.current_show";
    private long lastRateAt;
    private static final String TAG = "MultikiPlayer";
    private static final long PANEL_HIDE_MS = 5000L;
    private WebView web;
    private boolean secureBridgeAvailable;
    private View rest;
    private View panel;
    private View edge;
    private View rateBar;
    private LinearLayout recsBox;
    private List<Episode> episodes;
    private int index;
    private String showId;
    private Catalog catalog;
    private ShowItem catalogShow;
    private boolean parentBrowse;
    private boolean playing;
    private boolean advertising;
    private boolean muted;
    private final List<Integer> availableQualities = new ArrayList<>();
    private String currentQuality = "auto";
    private boolean customViewVisible;
    private boolean contentStarted;
    private boolean ended;
    private boolean ratedThis;
    private double duration;
    private double time;
    private boolean completeLogged;
    private int pendingSeek;
    private boolean seekSent;
    private boolean seekConfirmed;
    private int seekAttempts;
    private View btnNext;
    private FrameLayout customSlot;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private int lastLoggedSec;
    private boolean launchedEye;
    private boolean eyeThenNext;
    private View tapLock;
    private boolean tapUnlocked;
    private int autoplayed;
    private boolean pendingRest;
    private boolean sessionWarned;
    private boolean finishAfterEpisode;
    private boolean pendingEye;
    /** True only when the activity really left the foreground. Configuration changes
     * must not trigger a resume seek: the WebView keeps its current playback clock. */
    private boolean resumeFromBackground;
    /** Playback state captured before pausing the WebView for a real background transition. */
    private boolean resumePlaybackAfterBackground;
    private boolean resumeAfterConfiguration;
    private boolean waitingPauseEye;
    private int eyePauseTries;
    private View endActions;
    private View sessionWarn;
    private View distanceHint;
    private View adStatus;
    private TextView playerStatus;
    private View meta;
    private AdLogController adLog;
    private DistanceMonitor distance;
    private boolean distanceSpoken;
    private static final int REQ_CARE = 47;
    private final Runnable relock = () -> setTapLocked(true);
    private final Runnable unlockLong = this::unlockTaps;
    private WatchTimer timer;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable hidePanel = this::autoHideOrAdvance;
    private final Runnable retrySeek = this::retrySeekIfNeeded;

    /** A reaction is a one-shot action for the currently loaded episode. */
    static boolean acceptsReaction(boolean alreadyRated, int reaction, boolean up) {
        if (alreadyRated) return false;
        return reaction != (up ? 1 : 2);
    }

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);
        NightMode.apply(this);
        timer = WatchTimer.get(this);
        episodes = (ArrayList<Episode>) getIntent().getSerializableExtra("episodes");
        int launchIndex = getIntent().getIntExtra("index", 0);
        index = launchIndex;
        showId = getIntent().getStringExtra("show_id");
        if (episodes == null) episodes = new ArrayList<>();
        restorePlaybackState(savedInstanceState, launchIndex);
        String restoredShow = savedInstanceState == null ? null
                : savedInstanceState.getString(STATE_PLAYBACK_SHOW);
        if (restoredShow != null && !restoredShow.isEmpty()) showId = restoredShow;
        if ((showId == null || showId.isEmpty()) && index >= 0 && index < episodes.size()) {
            showId = episodes.get(index).showId;
        }
        catalog = Catalog.load(this);
        catalogShow = catalog.byId(showId);
        parentBrowse = getIntent().getBooleanExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, false);
        Episode currentEpisode = index >= 0 && index < episodes.size() ? episodes.get(index) : null;
        if (!ChildPlaybackPolicy.canOpen(this, currentEpisode, parentBrowse)) {
            int message = ChildPlaybackPolicy.blockMessage(this, currentEpisode);
            if (message != 0) Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        String reviewedId = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE);
        String reviewedShowId = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW);
        boolean episodeReviewed = currentEpisode != null && currentEpisode.id != null
                && currentEpisode.id.equals(reviewedId);
        boolean showReviewed = showId != null && showId.equals(reviewedShowId);
        boolean needsShowReview = !parentBrowse && !showReviewed
                && ChildAgePolicy.showNeedsParentReview(this, catalogShow);
        boolean needsEpisodeReview = !parentBrowse && !episodeReviewed
                && EpisodeSafety.requiresParentReview(this, currentEpisode);
        if (needsShowReview || needsEpisodeReview) {
            EpisodeSafety.askIfNeeded(this, needsShowReview ? catalogShow : null,
                    needsEpisodeReview ? currentEpisode : null, () -> {
                if (currentEpisode != null)
                    getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, currentEpisode.id);
                if (showId != null)
                    getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, showId);
                recreate();
            }, this::finish);
            return;
        }
        if (HlsPlaybackPolicy.shouldAutoLaunch(
                Prefs.hlsByDefault(this),
                getIntent().getBooleanExtra("skip_hls_default", false),
                currentEpisode)) {
            Intent hlsIntent = new Intent(this, LocalPlayerActivity.class);
            hlsIntent.putExtra("episodes", new ArrayList<>(episodes));
            hlsIntent.putExtra("index", index);
            hlsIntent.putExtra("rutube_hls", true);
            hlsIntent.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE,
                    currentEpisode == null ? null : currentEpisode.id);
            hlsIntent.putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, showId);
            hlsIntent.putExtra(EpisodeSafety.EXTRA_PARENT_BROWSE, parentBrowse);
            startActivity(hlsIntent);
            finish();
            return;
        }
        web = findViewById(R.id.web);
        rest = findViewById(R.id.rest);
        panel = findViewById(R.id.side_panel);
        edge = findViewById(R.id.edge_hot);
        rateBar = findViewById(R.id.rate_bar);
        recsBox = findViewById(R.id.recs);
        btnNext = findViewById(R.id.btn_next);
        customSlot = findViewById(R.id.custom_video);
        endActions = findViewById(R.id.end_actions);
        sessionWarn = findViewById(R.id.session_warn);
        distanceHint = findViewById(R.id.distance_hint);
        adStatus = findViewById(R.id.ad_status);
        playerStatus = findViewById(R.id.player_status);
        meta = findViewById(R.id.player_meta);
        applyOrientationChrome();
        adLog = AndroidAdLog.create(this);
        distance = new DistanceMonitor(this, this, new DistanceMonitor.Listener() {
            @Override public void onTooClose(float cm, boolean pause) {
                if (advertising) return;
                if (distanceHint != null) distanceHint.setVisibility(View.VISIBLE);
                if (!distanceSpoken) {
                    distanceSpoken = true;
                    Speaker.get(PlayerActivity.this).speak(getString(pause ? R.string.distance_pause : R.string.distance_hint));
                }
                if (pause) {
                    try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
                    timer.setPlaying(false);
                }
            }
            @Override public void onComfortable() {
                if (distanceHint != null) distanceHint.setVisibility(View.GONE);
                distanceSpoken = false;
            }
        });
        if (endActions != null) {
            View el = findViewById(R.id.btn_end_like);
            View ed = findViewById(R.id.btn_end_dislike);
            View en = findViewById(R.id.btn_end_next);
            if (el != null) el.setOnClickListener(v -> { if (!advertising) rate(true); });
            if (ed != null) ed.setOnClickListener(v -> { if (!advertising) rate(false); });
            if (en != null) en.setOnClickListener(v -> { if (!advertising) nextEpisode(); });
        }
        if (btnNext != null) btnNext.setOnClickListener(v -> { if (!advertising) nextEpisode(); });
        findViewById(R.id.btn_back10).setOnClickListener(v -> seekRelative(-10));
        findViewById(R.id.btn_forward10).setOnClickListener(v -> seekRelative(10));
        findViewById(R.id.btn_mute).setOnClickListener(v -> toggleMute());
        findViewById(R.id.btn_quality).setOnClickListener(v -> showQualityDialog());
        bindTapLock();
        setupWeb();
        View.OnClickListener like = v -> rate(true);
        View.OnClickListener dislike = v -> rate(false);
        findViewById(R.id.btn_like).setOnClickListener(like);
        findViewById(R.id.btn_like_bar).setOnClickListener(like);
        findViewById(R.id.btn_dislike).setOnClickListener(dislike);
        findViewById(R.id.btn_dislike_bar).setOnClickListener(dislike);
        edge.setOnClickListener(v -> { if (!advertising) showPanel(false); });
        edge.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN && !advertising) {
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
        else if (secureBridgeAvailable) loadCurrent();
        else setPlayerStatus(getString(R.string.player_bridge_webview_update), true);
    }

    private void setupWeb() {
        web.setLayerType(View.LAYER_TYPE_NONE, null);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                if (m != null) {
                    Log.i(TAG, "console " + m.messageLevel() + " " + m.sourceId() + ":" + m.lineNumber() + " " + m.message());
                }
                return super.onConsoleMessage(m);
            }
            @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, android.os.Message resultMsg) {
                return false;
            }
            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                Log.i(TAG, "onShowCustomView " + (view == null ? "null" : view.getClass().getName()));
                if (customView != null) {
                    if (callback != null) callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCb = callback;
                if (customSlot == null) customSlot = findViewById(R.id.custom_video);
                if (customSlot == null || view == null) {
                    if (callback != null) callback.onCustomViewHidden();
                    customView = null;
                    Log.w(TAG, "custom view skipped: no slot");
                    return;
                }
                hideBlockingChrome();
                customViewVisible = true;
                // Сначала показать слот: SurfaceView в родителе GONE часто остаётся чёрным.
                customSlot.setVisibility(View.VISIBLE);
                customSlot.bringToFront();
                customSlot.setClickable(true);
                if (view.getParent() instanceof ViewGroup) {
                    ((ViewGroup) view.getParent()).removeView(view);
                }
                customSlot.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                // INVISIBLE, не GONE: WebView сохраняет поверхность, пока custom view крепится.
                web.setVisibility(View.INVISIBLE);
            }
            @Override public void onHideCustomView() {
                Log.i(TAG, "onHideCustomView");
                closeCustomView(true);
            }
        });
        web.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {});
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(web, "RutubeNative",
                        Collections.singleton("https://rutube.ru"),
                        (view, message, sourceOrigin, isMainFrame, replyProxy) -> {
                            if (message == null || !PlayerBridgePolicy.isTrustedSource(
                                    sourceOrigin == null ? null : sourceOrigin.toString(), isMainFrame)) {
                                return;
                            }
                            dispatchPlayerMessage(message.getData());
                        });
                secureBridgeAvailable = true;
            }
        } catch (RuntimeException unsupported) {
            Log.e(TAG, "Unable to install origin-checked player bridge", unsupported);
            secureBridgeAvailable = false;
        }
        if (!secureBridgeAvailable)
            Log.e(TAG, "Origin-checked WebMessageListener is not supported by this WebView");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return true;
                boolean block = shouldBlockNavigation(request.getUrl(), request.isForMainFrame());
                if (block) Log.w(TAG, "block nav main=" + request.isForMainFrame() + " " + request.getUrl());
                return block;
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                try {
                    return shouldBlockNavigation(Uri.parse(url), true);
                } catch (Exception e) {
                    return true;
                }
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    Log.e(TAG, "main error " + (request.getUrl()) + " " + (error == null ? "" : error.getErrorCode() + " " + error.getDescription()));
                } else {
                    Log.w(TAG, "frame error " + (request == null ? "" : request.getUrl()) + " " + (error == null ? "" : error.getErrorCode() + " " + error.getDescription()));
                }
            }

            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                int code = response == null ? -1 : response.getStatusCode();
                Uri u = request == null ? null : request.getUrl();
                Log.w(TAG, "http " + code + " main=" + (request != null && request.isForMainFrame()) + " " + u);
            }

            @Override public void onPageFinished(WebView view, String url) {
                Log.i(TAG, "page finished " + url);
            }
        });
    }

    /**
     * The embedded Rutube player can own a separate fullscreen surface. Consume Back
     * once to return to the episode WebView instead of finishing this activity.
     */
    @Override public void onBackPressed() {
        if (PlaybackLifecyclePolicy.shouldConsumeBack(customViewVisible)) {
            closeCustomView(true);
            return;
        }
        super.onBackPressed();
    }

    private void closeCustomView(boolean notifyWebView) {
        if (!customViewVisible) return;
        customViewVisible = false;
        if (customSlot != null && customView != null) customSlot.removeView(customView);
        if (customSlot != null) {
            customSlot.setVisibility(View.GONE);
            customSlot.setClickable(false);
        }
        if (web != null) web.setVisibility(View.VISIBLE);
        WebChromeClient.CustomViewCallback callback = customCb;
        customView = null;
        customCb = null;
        if (notifyWebView && callback != null) callback.onCustomViewHidden();
        if (!advertising) updateNext();
    }

    /** Главный кадр — только официальный embed. Подкадры (плеер, реклама, CDN) не блокируем. */
    static boolean shouldBlockNavigation(Uri u, boolean mainFrame) {
        if (u == null) return mainFrame;
        String scheme = u.getScheme();
        if (scheme != null) {
            String sch = scheme.toLowerCase();
            if ("about".equals(sch) || "javascript".equals(sch) || "data".equals(sch)) return false;
        }
        if (!mainFrame) return false;
        return !isAllowedEmbed(u);
    }

    /** Навигация главного кадра только на официальный embed. Ссылки наружу и логотип не открываются. */
    static boolean isAllowedEmbed(Uri u) {
        if (u == null) return false;
        String s = u.toString();
        if (s.startsWith("about:")) return true;
        if (!"https".equalsIgnoreCase(u.getScheme())) return false;
        String host = u.getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        if (!host.equals("rutube.ru") && !host.equals("www.rutube.ru")) return false;
        String path = u.getPath();
        if (path == null) path = "";
        return path.startsWith("/play/embed");
    }

    private void loadCurrent() {
        if (!secureBridgeAvailable) {
            setPlayerStatus(getString(R.string.player_bridge_webview_update), true);
            return;
        }
        if (index < 0 || index >= episodes.size()) {
            finish();
            return;
        }
        ended = false;
        ratedThis = false;
        setRatingButtonsEnabled(true);
        advertising = false;
        muted = false;
        currentQuality = "auto";
        availableQualities.clear();
        customViewVisible = false;
        contentStarted = false;
        completeLogged = false;
        seekSent = false;
        seekConfirmed = false;
        seekAttempts = 0;
        main.removeCallbacks(retrySeek);
        adVoiced = false;
        duration = episodes.get(index).duration;
        time = 0;
        pendingSeek = Prefs.resumeSeconds(this, episodes.get(index).id);
        playing = false;
        hideChrome(true);
        Episode e = episodes.get(index);
        if (e.showId != null && !e.showId.isEmpty()) showId = e.showId;
        String id = e.id;
        if (adLog != null) {
            String title = e.title;
            ShowItem show = Catalog.load(this).byId(currentShowId());
            adLog.setShow(new ShowContext(currentShowId(),
                    show == null ? currentShowId() : show.title,
                    e.id, title, e.id, show == null ? null : show.age));
        }
        if (endActions != null) endActions.setVisibility(View.GONE);
        Log.i(TAG, "loadCurrent id=" + id + " seek=" + pendingSeek);
        String html = "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1,user-scalable=no'>"
                + "<style>html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}"
                + "iframe{position:fixed;inset:0;width:100%;height:100%;border:0}</style></head><body>"
                + "<iframe id='p' src='https://rutube.ru/play/embed/" + id
                + "?autoplay=true&skinColor=ff7a18&q=auto"
                + "&getPlayOptions=pg_rating,is_adult,is_licensed,duration,title,thumbnail_url,advert"
                + (pendingSeek >= 5 ? ("&t=" + pendingSeek) : "")
                + "' allow='autoplay; fullscreen; encrypted-media' allowfullscreen></iframe>"
                + "<script>"
                + "function send(type,data){try{var f=document.getElementById('p');"
                + "f.contentWindow.postMessage(JSON.stringify({type:type,data:data||{}}),'https://rutube.ru');}catch(e){}}"
                + "window.addEventListener('message',function(ev){"
                + "try{var f=document.getElementById('p');"
                + "if(ev.origin!=='https://rutube.ru'||!f||ev.source!==f.contentWindow)return;"
                + "var m=typeof ev.data==='string'?JSON.parse(ev.data):ev.data;"
                + "if(m&&typeof m.type==='string'&&window.RutubeNative){"
                + "RutubeNative.postMessage(JSON.stringify({type:m.type,data:m.data||{}}));}"
                + "}catch(e){}});"
                + "window.pausePlayer=function(){send('player:pause',{});};"
                + "window.playPlayer=function(){send('player:play',{});};"
                + "window.seekTo=function(t){send('player:setCurrentTime',{time:t});};"
                + "</script></body></html>";
        web.loadDataWithBaseURL("https://rutube.ru/play/embed/", html, "text/html", "utf-8", null);
        lastLoggedSec = 0;
        tapUnlocked = false;
        hideBlockingChrome();
        bindPlayerMeta(e);
        setTapLocked(Prefs.tapLockEnabled(this));
        updateNext();
    }

    private void sendPlayerCommand(String type, String data) {
        if (advertising || web == null) return;
        String safe = data == null ? "{}" : data;
        String js = "send(" + JSONObject.quote(type) + "," + safe + ")";
        try { web.evaluateJavascript(js, null); } catch (Exception ignored) {}
    }

    private void seekRelative(int seconds) {
        sendPlayerCommand("player:relativelySeek", "{time:" + seconds + "}");
    }

    private void toggleMute() {
        muted = !muted;
        sendPlayerCommand(muted ? "player:mute" : "player:unMute", "{}");
        updateMuteButton();
    }

    private void showQualityDialog() {
        if (advertising || availableQualities.isEmpty()) return;
        final String[] values = new String[availableQualities.size() + 1];
        values[0] = "Авто";
        for (int i = 0; i < availableQualities.size(); i++) values[i + 1] = availableQualities.get(i) + "p";
        int checked = 0;
        for (int i = 0; i < values.length; i++) if (values[i].startsWith(currentQuality)) checked = i;
        new AlertDialog.Builder(this).setTitle("Качество")
                .setSingleChoiceItems(values, checked, (dialog, which) -> {
                    String quality = which == 0 ? "auto" : String.valueOf(availableQualities.get(which - 1));
                    currentQuality = quality;
                    sendPlayerCommand("player:changeQuality", "{quality:" + JSONObject.quote(quality) + "}");
                    dialog.dismiss();
                }).show();
    }


    private void bindTapLock() {
        tapLock = findViewById(R.id.tap_lock);
        if (tapLock == null) return;
        tapLock.setOnTouchListener((v, ev) -> {
            if (advertising) return false;
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                main.postDelayed(unlockLong, 3000);
                return true;
            }
            if (ev.getAction() == android.view.MotionEvent.ACTION_UP
                    || ev.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                main.removeCallbacks(unlockLong);
                return true;
            }
            return true;
        });
        setTapLocked(Prefs.tapLockEnabled(this));
    }

    private void hideBlockingChrome() {
        if (tapLock != null) {
            tapLock.setVisibility(View.GONE);
            tapLock.setClickable(false);
        }
        if (btnNext != null) btnNext.setVisibility(View.GONE);
        if (edge != null) edge.setVisibility(View.GONE);
        if (panel != null) panel.setVisibility(View.GONE);
        if (rateBar != null) rateBar.setVisibility(View.GONE);
        main.removeCallbacks(relock);
        main.removeCallbacks(unlockLong);
        if (meta != null) meta.setVisibility(View.GONE);
        if (playerStatus != null) playerStatus.setVisibility(View.GONE);
    }

    private void bindPlayerMeta(Episode e) {
        if (meta == null || e == null) return;
        TextView title = findViewById(R.id.player_meta_title);
        TextView episode = findViewById(R.id.player_meta_episode);
        ShowItem show = Catalog.load(this).byId(e.showId);
        if (title != null) title.setText(show == null ? "Мультик" : show.title);
        if (episode != null) episode.setText(displayEpisodeTitle(e));
        meta.setVisibility(View.VISIBLE);
        main.postDelayed(() -> { if (!advertising && meta != null) meta.setVisibility(View.GONE); }, 4500L);
    }

    /** Локальные файлы не должны показывать ребёнку техническое имя контейнера. */
    private String displayEpisodeTitle(Episode e) {
        if (e == null || e.title == null) return "";
        if (e.isLocal() || "local".equals(e.showId) || LocalFiles.isVideoName(e.title)) {
            return LocalFiles.titleOf(e.title);
        }
        return e.title;
    }

    private void setPlayerStatus(String text, boolean temporary) {
        if (playerStatus == null) return;
        playerStatus.setText(text == null ? "" : text);
        playerStatus.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
        if (temporary && text != null && !text.isEmpty()) {
            main.postDelayed(() -> { if (playerStatus != null) playerStatus.setVisibility(View.GONE); }, 2200L);
        }
    }

    private void updateMuteButton() {
        Button button = findViewById(R.id.btn_mute);
        if (button != null) {
            button.setText("");
            button.setGravity(android.view.Gravity.CENTER);
            button.setCompoundDrawablesWithIntrinsicBounds(null,
                    getDrawable(muted ? R.drawable.ic_volume_off : R.drawable.ic_volume_on), null, null);
            button.setContentDescription(getString(muted ? R.string.unmute_action : R.string.mute_action));
        }
    }

    private void applyPlayOptions(JSONObject data) {
        if (data == null) return;
        if (data.has("duration")) {
            double nd = data.optDouble("duration", duration);
            if (PlayerResumePolicy.shouldAcceptDuration(advertising, nd, duration, pendingSeek)) duration = nd;
        }
        String title = data.optString("title", "");
        if (!title.isEmpty()) {
            TextView ep = findViewById(R.id.player_meta_episode);
            if (ep != null) ep.setText(title);
        }
        int age = data.optInt("pg_rating", -1);
        if (age >= 0) setPlayerStatus("Возраст " + age + "+", true);
    }

    private void setTapLocked(boolean locked) {
        if (tapLock == null) return;
        if (!PlayerOverlayPolicy.allowOurOverlays(advertising, customViewVisible)
                || !Prefs.tapLockEnabled(this) || !contentStarted) {
            tapLock.setVisibility(View.GONE);
            tapLock.setClickable(false);
            tapUnlocked = true;
            return;
        }
        tapUnlocked = !locked;
        tapLock.setVisibility(locked ? View.VISIBLE : View.GONE);
        tapLock.setClickable(locked);
        if (!locked) {
            main.removeCallbacks(relock);
            main.postDelayed(relock, 20000);
        }
    }

    private void unlockTaps() {
        setTapLocked(false);
        Chime.soft();
    }

    private String predictAskedFor;

    /** 1.2: «А что будет дальше?» только голосом, только на паузе контента ближе к концу; на экран ничего не кладём. */
    private void maybeAskPredict() {
        if (advertising || duration <= 60 || time <= 0) return;
        if (time / duration < 0.6 || time / duration > 0.97) return;
        String id = (index >= 0 && index < episodes.size()) ? episodes.get(index).id : null;
        if (id == null || id.equals(predictAskedFor)) return;
        predictAskedFor = id;
        Speaker.get(this).speak("А что будет дальше? Как ты думаешь?");
    }

    private void maybeStartCare(boolean ritual) {
        if (advertising) return;
        timer.setPlaying(false);
        try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
        hideChrome(true);
        if (btnNext != null) btnNext.setVisibility(View.GONE);
        setTapLocked(false);
        if (tapLock != null) tapLock.setVisibility(View.GONE);
        Intent i = new Intent(this, CareActivity.class);
        i.putExtra(CareActivity.EXTRA_SHOW_ID, currentShowId());
        if (index >= 0 && index < episodes.size()) i.putExtra(CareActivity.EXTRA_TITLE, episodes.get(index).title);
        i.putExtra(CareActivity.EXTRA_RITUAL, ritual);
        startActivityForResult(i, REQ_CARE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_CARE) return;
        if (resultCode == Care.RESULT_ANOTHER) {
            autoplayed = 0;
            if (finishAfterEpisode || timer.isExpired() || Prefs.oneEpisode(this)) openSessionEnd();
            else nextEpisode();
        } else {
            finish();
        }
    }

    private void updateNext() {
        if (btnNext == null) return;
        boolean has = false;
        int n = index + 1;
        boolean hide = Prefs.hideWatched(this);
        while (n < episodes.size() && hide && Prefs.isWatched(this, episodes.get(n).id)) n++;
        has = n < episodes.size();
        double progress = duration > 0 ? time / duration : 0;
        boolean restOn = rest != null && rest.getVisibility() == View.VISIBLE;
        boolean paused = contentStarted && !playing && !ended;
        boolean show = PlayerOverlayPolicy.showNext(advertising, customViewVisible, restOn,
                has, ended, paused, contentStarted, progress);
        btnNext.setVisibility(show ? View.VISIBLE : View.GONE);
        btnNext.setClickable(show);
        if (show && n < episodes.size()) {
            Episode nx = episodes.get(n);
            android.widget.TextView title = btnNext.findViewById(R.id.next_title);
            android.widget.ImageView thumb = btnNext.findViewById(R.id.next_thumb);
            if (title != null) title.setText(EpisodeGroups.nextLabel(nx, episodes));
            if (thumb != null && nx.thumbnail != null && !nx.thumbnail.isEmpty()) {
                ImageLoader.get().load(thumb, nx.thumbnail);
            }
        }
        updateEndActions();
    }

    private void updateEndActions() {
        if (endActions == null) return;
        boolean show = ended && !advertising && !customViewVisible
                && (rest == null || rest.getVisibility() != View.VISIBLE);
        endActions.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void openSessionEnd() {
        if (advertising) { pendingRest = true; finishAfterEpisode = true; return; }
        timer.setPlaying(false);
        stopDistance();
        try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
        startActivity(new Intent(this, SessionEndActivity.class));
        finish();
    }

    private void startDistanceIfNeeded() {
        if (distance == null || advertising || !contentStarted) return;
        distance.start(this);
    }

    private void stopDistance() {
        if (distance != null) distance.stop();
        if (distanceHint != null) distanceHint.setVisibility(View.GONE);
    }

    private void maybeStartEyeBreak(boolean thenNext) {
        if (advertising) { pendingEye = true; eyeThenNext = thenNext; return; }
        if (launchedEye) return;
        eyeThenNext = thenNext;
        waitingPauseEye = true;
        eyePauseTries = 0;
        timer.setPlaying(false);
        try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
        hideChrome(true);
        if (btnNext != null) btnNext.setVisibility(View.GONE);
        if (endActions != null) endActions.setVisibility(View.GONE);
        main.postDelayed(this::confirmEyePause, 400);
    }

    private void confirmEyePause() {
        if (!waitingPauseEye || launchedEye) return;
        if (playing && eyePauseTries < 6) {
            eyePauseTries++;
            try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
            main.postDelayed(this::confirmEyePause, 400);
            return;
        }
        waitingPauseEye = false;
        launchedEye = true;
        Intent eye = new Intent(this, EyeBreakActivity.class);
        if (index >= 0 && index < episodes.size()) eye.putExtra("eye_thumb", episodes.get(index).thumbnail);
        startActivity(eye);
    }

    private void rate(boolean up) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastRateAt < 500) return;
        lastRateAt = now;
        String sid = currentShowId();
        if (!acceptsReaction(ratedThis, 0, up)) {
            bumpPanelTimer();
            return;
        }
        if (up) Recommend.like(this, sid);
        else Recommend.dislike(this, sid);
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

    private String currentShowId() {
        if (index >= 0 && index < episodes.size()) {
            String s = episodes.get(index).showId;
            if (s != null && !s.isEmpty()) return s;
        }
        return showId == null ? "" : showId;
    }

    private String currentId() {
        if (index >= 0 && index < episodes.size()) return episodes.get(index).id;
        return "";
    }

    private void showPanel(boolean atEnd) {
        if (advertising) return;
        ended = atEnd || ended;
        panel.setVisibility(View.VISIBLE);
        rateBar.setVisibility(View.VISIBLE);
        edge.setVisibility(View.GONE);
        fillRecs();
        bumpPanelTimer();
    }

    private void hideChrome(boolean full) {
        main.removeCallbacks(hidePanel);
        main.removeCallbacks(relock);
        main.removeCallbacks(unlockLong);
        panel.setVisibility(View.GONE);
        rateBar.setVisibility(View.GONE);
        edge.setVisibility(full || advertising ? View.GONE : View.VISIBLE);
    }

    private void bumpPanelTimer() {
        main.removeCallbacks(hidePanel);
        main.removeCallbacks(relock);
        main.removeCallbacks(unlockLong);
        main.postDelayed(hidePanel, PANEL_HIDE_MS);
    }

    private void autoHideOrAdvance() {
        if (ended) {
            if (finishAfterEpisode || timer.isExpired() || Prefs.oneEpisode(this)) openSessionEnd();
            else nextEpisode();
        } else {
            hideChrome(false);
        }
    }

    private void fillRecs() {
        recsBox.removeAllViews();
        List<Episode> rec = parentBrowse
                ? Recommend.pick(this, currentShowId(), currentId(), 5)
                : Recommend.pickForChild(this, currentShowId(), currentId(), 5);
        if (rec.isEmpty() && index + 1 < episodes.size()) {
            int from = index + 1;
            int to = Math.min(episodes.size(), from + 5);
            rec = new ArrayList<>(episodes.subList(from, to));
        }
        if (!parentBrowse) rec = ChildPlaybackPolicy.filterRecommendations(this, rec);
        String reviewedShowId = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW);
        for (final Episode e : rec) {
            ShowItem targetShow = showForEpisode(e);
            boolean alreadyReviewed = e.showId != null && e.showId.equals(reviewedShowId);
            if (!parentBrowse && !alreadyReviewed && targetShow != null
                    && !ChildAgePolicy.showVisibleToChild(this, targetShow)) continue;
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
        if (!ChildPlaybackPolicy.canOpen(this, e, parentBrowse)) {
            int message = ChildPlaybackPolicy.blockMessage(this, e);
            if (message != 0) Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!parentBrowse && !AccessGuard.canWatch(this)) {
            ParentGate.ask(this, () -> {
                WatchTimer.get(this).reset();
                playRecommendedAfterAccess(e);
            });
            return;
        }
        playRecommendedAfterAccess(e);
    }

    private void playRecommendedAfterAccess(Episode e) {
        if (parentBrowse) {
            playRecommendedNow(e);
            return;
        }
        String reviewedShowId = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW);
        ShowItem targetShow = showForEpisode(e);
        if (e.showId != null && e.showId.equals(reviewedShowId)) targetShow = null;
        EpisodeSafety.askIfNeeded(this, targetShow, e, () -> playRecommendedNow(e));
    }

    private void playRecommendedNow(Episode e) {
        if (!ChildPlaybackPolicy.canOpen(this, e, parentBrowse)) return;
        if (e.isLocal()) {
            ArrayList<Episode> one = new ArrayList<>();
            one.add(e);
            Intent i = new Intent(this, LocalPlayerActivity.class);
            i.putExtra("episodes", one);
            i.putExtra("index", 0);
            i.putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, e.id);
            startActivity(i);
            finish();
            return;
        }
        int found = -1;
        for (int i = 0; i < episodes.size(); i++) {
            if (e.id.equals(episodes.get(i).id)) { found = i; break; }
        }
        if (found >= 0) {
            index = found;
        } else {
            List<Episode> more = Recommend.Library.of(this, e.showId);
            if (!more.isEmpty()) {
                episodes = new ArrayList<>(more);
                found = 0;
                for (int i = 0; i < episodes.size(); i++) {
                    if (e.id.equals(episodes.get(i).id)) { found = i; break; }
                }
                index = found;
            } else {
                episodes.add(e);
                index = episodes.size() - 1;
            }
        }
        getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, e.id);
        if (e.showId != null)
            getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, e.showId);
        showId = e.showId;
        catalogShow = catalog == null ? null : catalog.byId(showId);
        loadCurrent();
    }

    private ShowItem showForEpisode(Episode episode) {
        if (episode == null || catalog == null) return null;
        String id = episode.showId == null || episode.showId.isEmpty() ? showId : episode.showId;
        return catalog.byId(id);
    }

    private void trySeek() {
        // Не сикаем во время рекламы и не раньше старта контента: player:ready часто
        // приходит на преролле, и единственный seek тогда пропадает, а seekSent блокирует повтор.
        if (!PlayerResumePolicy.shouldAttemptSeek(advertising, contentStarted, pendingSeek, seekConfirmed)) {
            return;
        }
        if (seekAttempts >= PlayerResumePolicy.MAX_SEEK_ATTEMPTS) return;
        seekSent = true;
        seekAttempts++;
        final int s = pendingSeek;
        Log.i(TAG, "seek attempt " + seekAttempts + " -> " + s);
        try { web.evaluateJavascript("seekTo(" + s + ")", null); } catch (Exception ignored) {}
        main.removeCallbacks(retrySeek);
        main.postDelayed(retrySeek, 800);
    }

    private void retrySeekIfNeeded() {
        if (seekConfirmed || advertising || pendingSeek < PlayerResumePolicy.MIN_RESUME_SEC) return;
        if (PlayerResumePolicy.isSeekConfirmed(pendingSeek, time)) {
            seekConfirmed = true;
            return;
        }
        trySeek();
    }

    /** После возврата в приложение / сброса часов WebView снова целимся в сохранённое место. */
    private void armResumeSeek() {
        if (advertising || index < 0 || index >= episodes.size()) return;
        double saved = Math.max(time, Prefs.progressTime(this, episodes.get(index).id));
        int resume = (int) Math.floor(saved);
        if (resume < PlayerResumePolicy.MIN_RESUME_SEC) return;
        pendingSeek = Math.max(pendingSeek, resume);
        if (PlayerResumePolicy.isSeekConfirmed(pendingSeek, time)) return;
        seekConfirmed = false;
        seekAttempts = 0;
        main.postDelayed(this::trySeek, 400);
    }

    private void savePos() {
        savePos(false);
    }

    private void savePos(boolean sync) {
        if (index < 0 || index >= episodes.size()) return;
        Episode e = episodes.get(index);
        double saved = Prefs.progressTime(this, e.id);
        boolean outstanding = pendingSeek >= PlayerResumePolicy.MIN_RESUME_SEC && !seekConfirmed;
        if (!PlayerResumePolicy.shouldWriteProgress(advertising, contentStarted, time, saved, outstanding)) {
            return;
        }
        Prefs.saveProgress(this, e.id, time, duration, currentShowId(), e.title, e.thumbnail, sync, e.age);
    }

    private boolean adVoiced;

    private void onAd(boolean start) {
        boolean was = advertising;
        advertising = start;
        if (start) {
            if (adStatus != null) adStatus.setVisibility(View.VISIBLE);
            hideBlockingChrome();
            hideChrome(true);
            if (endActions != null) endActions.setVisibility(View.GONE);
            if (sessionWarn != null) sessionWarn.setVisibility(View.GONE);
            if (distanceHint != null) distanceHint.setVisibility(View.GONE);
            stopDistance();
            // Не озвучиваем рекламу и не перекрываем официальный плеер.
        } else {
            if (adStatus != null) adStatus.setVisibility(View.GONE);
            seekSent = false;
            // После преролла контент может ещё не слать playing — trySeek сам подождёт contentStarted.
            trySeek();
            setTapLocked(Prefs.tapLockEnabled(this) && !tapUnlocked);
            startDistanceIfNeeded();
            if (pendingEye) {
                pendingEye = false;
                maybeStartEyeBreak(eyeThenNext);
            } else if (pendingRest) {
                // Не режем серию: только помечаем последнее, rest — если уже кончилось.
                finishAfterEpisode = true;
                pendingRest = false;
            } else updateNext();
        }
    }

    private void onContentEnded() {
        if (ended) return;
        Episode e = index >= 0 && index < episodes.size() ? episodes.get(index) : null;
        if (e != null && !completeLogged) {
            if (!Prefs.isWatched(this, e.id)) Recommend.completed(this, currentShowId(), e.id);
            completeLogged = true;
        }
        playing = false;
        timer.setPlaying(false);
        ended = true;
        updateEndActions();
        if (SessionEndPolicy.shouldEndNow(finishAfterEpisode || timer.isExpired() || Prefs.oneEpisode(this), true, advertising)) {
            openSessionEnd();
            return;
        }
        autoplayed++;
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

    private void maybeWatchProgress() {
        if (advertising) return;
        savePos(false);
        int sec = (int) Math.floor(time);
        if (sec > lastLoggedSec) {
            WatchLog.addSeconds(this, sec - lastLoggedSec);
            lastLoggedSec = sec;
        }
        boolean outstanding = pendingSeek >= PlayerResumePolicy.MIN_RESUME_SEC && !seekConfirmed;
        if (PlayerResumePolicy.shouldMarkWatched(false, outstanding, time, duration)
                && Recommend.maybeMarkWatched(this, currentShowId(), currentId(), time, duration)) {
            completeLogged = true;
        }
        if (duration > 0 && time / duration >= 0.90) updateNext();
    }

    private void showRest() {
        if (advertising) { pendingRest = true; return; }
        pendingRest = false;
        timer.setPlaying(false);
        try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
        hideChrome(true);
        rest.setVisibility(View.VISIBLE);
        if (tapLock != null) tapLock.setVisibility(View.GONE);
        Speaker.get(this).speak(Care.ritualLine());
        updateNext();
    }

    private void nextEpisode() {
        if (finishAfterEpisode || timer.isExpired() || Prefs.oneEpisode(this)) {
            openSessionEnd();
            return;
        }
        if (!parentBrowse && !AccessGuard.canWatch(this)) {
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
        if (savedEpisode == null) {
            index = PlaybackStatePolicy.resolveIndex(episodes, null,
                    state.getInt(STATE_PLAYBACK_INDEX, launchIndex), launchIndex);
            return;
        }

        if (!PlaybackStatePolicy.contains(episodes, savedEpisode.id)) {
            List<Episode> cached = Recommend.Library.of(this, savedEpisode.showId);
            if (PlaybackStatePolicy.contains(cached, savedEpisode.id)) {
                episodes = new ArrayList<>(cached);
            }
            if (!PlaybackStatePolicy.contains(episodes, savedEpisode.id)) episodes.add(savedEpisode);
        }
        index = PlaybackStatePolicy.resolveIndex(episodes, savedEpisode,
                state.getInt(STATE_PLAYBACK_INDEX, launchIndex), launchIndex);
        if (savedEpisode.showId != null && !savedEpisode.showId.isEmpty()) {
            showId = savedEpisode.showId;
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(STATE_PLAYBACK_INDEX, index);
        outState.putSerializable(STATE_PLAYBACK_EPISODE,
                PlaybackStatePolicy.episodeAt(episodes, index));
        if (showId != null) outState.putString(STATE_PLAYBACK_SHOW, showId);
        super.onSaveInstanceState(outState);
    }

    private void advanceNextEpisode() {
        int next = index + 1;
        boolean hide = Prefs.hideWatched(this);
        while (next < episodes.size() && ((hide && Prefs.isWatched(this, episodes.get(next).id))
                || (!parentBrowse && !ChildPlaybackPolicy.canOpen(this, episodes.get(next), false)))) next++;
        if (next < episodes.size()) {
            final int nextIndex = next;
            final Episode nextEpisode = episodes.get(nextIndex);
            String reviewedShowId = getIntent().getStringExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW);
            ShowItem nextShow = showForEpisode(nextEpisode);
            if (nextEpisode.showId != null && nextEpisode.showId.equals(reviewedShowId)) nextShow = null;
            Runnable advance = () -> {
                index = nextIndex;
                getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_EPISODE, episodes.get(index).id);
                if (episodes.get(index).showId != null) {
                    getIntent().putExtra(EpisodeSafety.EXTRA_REVIEWED_SHOW, episodes.get(index).showId);
                    catalogShow = catalog == null ? null : catalog.byId(episodes.get(index).showId);
                }
                loadCurrent();
            };
            if (parentBrowse) advance.run();
            else EpisodeSafety.askIfNeeded(this, nextShow, nextEpisode, advance);
        } else {
            finish();
        }
    }

    @Override public void onTick(long remainingMs, boolean expired) {
        NightMode.apply(this);
        SessionEndPolicy.Action act = SessionEndPolicy.onTick(remainingMs, advertising, sessionWarned, finishAfterEpisode);
        if (act == SessionEndPolicy.Action.WARN) {
            sessionWarned = true;
            if (sessionWarn != null) sessionWarn.setVisibility(View.VISIBLE);
            Speaker.get(this).speak(getString(R.string.session_warn));
        } else if (act == SessionEndPolicy.Action.MARK_LAST) {
            finishAfterEpisode = true;
            Speaker.get(this).speak(getString(R.string.session_last));
        }
        if (!expired && !advertising && rest.getVisibility() != View.VISIBLE
                && timer.shouldEyeBreak(this)) {
            maybeStartEyeBreak(false);
        }
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyOrientationChrome();
        if (web != null) web.requestLayout();
        if (customSlot != null) customSlot.requestLayout();
    }

    /** Reflow only the overlay controls on rotation; the WebView and its playback clock stay put. */
    private void applyOrientationChrome() {
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int widthDp = getResources().getConfiguration().screenWidthDp;
        boolean sideBySide = landscape && widthDp >= 580;
        LinearLayout stack = findViewById(R.id.end_stack);
        LinearLayout next = findViewById(R.id.btn_next);
        LinearLayout actions = findViewById(R.id.end_actions);
        if (stack == null || next == null || actions == null) return;

        stack.setOrientation(sideBySide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        stack.setGravity(landscape ? Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM : Gravity.BOTTOM);
        stack.setPadding(landscape ? px(12) : 0, landscape ? px(8) : 0,
                landscape ? px(12) : 0, landscape ? px(8) : px(16));

        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(
                sideBySide ? px(350) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (sideBySide) nextParams.setMarginEnd(px(8));
        else if (landscape) nextParams.bottomMargin = px(6);
        next.setLayoutParams(nextParams);
        next.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        next.setBackgroundResource(R.drawable.bg_video_overlay_card);
        next.setPadding(px(8), px(8), px(8), px(8));

        ImageView thumbnail = findViewById(R.id.next_thumb);
        if (thumbnail != null) {
            LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(
                    landscape ? px(104) : ViewGroup.LayoutParams.MATCH_PARENT,
                    landscape ? px(58) : px(116));
            thumbnail.setLayoutParams(thumbParams);
            thumbnail.setScaleType(landscape ? ImageView.ScaleType.CENTER_CROP
                    : ImageView.ScaleType.CENTER_INSIDE);
        }
        if (next.getChildCount() > 1 && next.getChildAt(1) instanceof LinearLayout) {
            LinearLayout details = (LinearLayout) next.getChildAt(1);
            LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                    landscape ? 0 : ViewGroup.LayoutParams.MATCH_PARENT,
                    landscape ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT);
            if (landscape) {
                detailsParams.weight = 1f;
                detailsParams.setMarginStart(px(9));
            } else {
                detailsParams.setMargins(px(8), px(8), px(8), px(4));
            }
            details.setLayoutParams(detailsParams);
        }
        TextView nextKicker = findViewById(R.id.next_kicker);
        if (nextKicker != null) nextKicker.setTextSize(landscape ? 10 : 14);
        TextView nextTitle = findViewById(R.id.next_title);
        if (nextTitle != null) nextTitle.setTextSize(landscape ? 13 : 20);
        ImageView nextPlay = findViewById(R.id.next_play);
        if (nextPlay != null) {
            int size = px(landscape ? 42 : 56);
            LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(size, size);
            if (landscape) playParams.setMarginStart(px(8));
            nextPlay.setLayoutParams(playParams);
            int inset = px(landscape ? 10 : 13);
            nextPlay.setPadding(inset, inset, inset, inset);
        }

        actions.setLayoutParams(new LinearLayout.LayoutParams(
                sideBySide ? ViewGroup.LayoutParams.WRAP_CONTENT : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        actions.setBackgroundResource(landscape ? R.drawable.bg_video_overlay_card : 0);
        actions.setPadding(landscape ? px(5) : px(16),
                landscape ? px(6) : px(4),
                landscape ? px(5) : px(16),
                landscape ? px(6) : px(8));
        for (int i = 0; i < actions.getChildCount(); i++) {
            View child = actions.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) child.getLayoutParams();
                params.setMarginStart(i == 0 ? 0 : px(landscape ? 5 : 12));
                child.setLayoutParams(params);
            }
        }
        int actionSize = px(landscape ? 42 : 56);
        for (int id : new int[]{R.id.btn_end_like, R.id.btn_end_dislike, R.id.btn_end_next}) {
            View action = findViewById(id);
            if (action == null) continue;
            ViewGroup.LayoutParams params = action.getLayoutParams();
            params.width = actionSize;
            params.height = actionSize;
            action.setLayoutParams(params);
            int inset = px(landscape ? 10 : 14);
            action.setPadding(inset, inset, inset, inset);
        }
        for (int id : new int[]{R.id.btn_end_like, R.id.btn_end_dislike, R.id.btn_end_next}) {
            View action = findViewById(id);
            if (action != null && action.getParent() instanceof LinearLayout) {
                LinearLayout group = (LinearLayout) action.getParent();
                View label = group.getChildCount() > 1 ? group.getChildAt(1) : null;
                if (label instanceof TextView) ((TextView) label).setTextSize(landscape ? 9 : 11);
            }
        }

        LinearLayout rateBarLayout = findViewById(R.id.rate_bar);
        if (rateBarLayout != null) {
            ViewGroup.LayoutParams params = rateBarLayout.getLayoutParams();
            params.height = px(landscape ? 48 : 56);
            rateBarLayout.setLayoutParams(params);
            int width = px(landscape ? 56 : 64);
            int height = px(landscape ? 40 : 44);
            for (int id : new int[]{R.id.btn_like_bar, R.id.btn_dislike_bar}) {
                View button = findViewById(id);
                if (button == null) continue;
                ViewGroup.LayoutParams buttonParams = button.getLayoutParams();
                buttonParams.width = width;
                buttonParams.height = height;
                button.setLayoutParams(buttonParams);
            }
        }
        LinearLayout sidePanel = findViewById(R.id.side_panel);
        if (sidePanel != null) {
            ViewGroup.LayoutParams params = sidePanel.getLayoutParams();
            int panelWidthDp = landscape
                    ? Math.max(192, Math.min(232, Math.round(widthDp * 0.32f)))
                    : 260;
            params.width = px(panelWidthDp);
            sidePanel.setLayoutParams(params);
        }
    }

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override protected void onPause() {
        super.onPause();
        stopDistance();
        timer.setPlaying(false);
        resumePlaybackAfterBackground = playing && !advertising;
        // Не ставим плеер на паузу при смене конфигурации: иначе автозапуск зависает на постере.
        if (!isChangingConfigurations()) {
            resumeFromBackground = true;
            if (web != null) {
                try { web.evaluateJavascript("pausePlayer()", null); } catch (Exception ignored) {}
                web.onPause();
            }
        } else resumeAfterConfiguration = true;
        // commit(), не apply(): иначе при убийстве процесса позиция не успевает записаться.
        savePos(true);
    }

    @Override protected void onResume() {
        super.onResume();
        NightMode.apply(this);
        if (web == null) return;
        web.onResume();
        // A configuration change keeps the same WebView/player. Seeking to the
        // stored checkpoint here caused the visible jump back to an old frame.
        boolean restoreAfterBackground = resumeFromBackground;
        resumeFromBackground = false;
        boolean restoreAfterConfiguration = resumeAfterConfiguration;
        resumeAfterConfiguration = false;
        boolean hasLifecycleSnapshot = restoreAfterBackground || restoreAfterConfiguration;
        boolean shouldResumePlayback = PlaybackLifecyclePolicy.shouldResume(
                hasLifecycleSnapshot, resumePlaybackAfterBackground);
        resumePlaybackAfterBackground = false;
        if (restoreAfterBackground) armResumeSeek();
        if (launchedEye) {
            launchedEye = false;
            waitingPauseEye = false;
            timer.resetEyeBreak();
            boolean next = eyeThenNext;
            eyeThenNext = false;
            if (next) { nextEpisode(); return; }
            try { web.evaluateJavascript("playPlayer()", null); } catch (Exception ignored) {}
            if (!advertising && (!timer.isExpired() || finishAfterEpisode)) timer.setPlaying(true);
            startDistanceIfNeeded();
            updateNext();
            return;
        }
        boolean restOn = rest != null && rest.getVisibility() == View.VISIBLE;
        if (!advertising && !restOn) {
            if (timer.isExpired()) finishAfterEpisode = true;
            if (shouldResumePlayback) {
                if (!restoreAfterConfiguration) {
                    try { web.evaluateJavascript("playPlayer()", null); } catch (Exception ignored) {}
                }
                if (playing || finishAfterEpisode || restoreAfterBackground || restoreAfterConfiguration) timer.setPlaying(true);
                startDistanceIfNeeded();
            } else {
                timer.setPlaying(false);
                stopDistance();
            }
        }
    }

    @Override protected void onStop() {
        savePos(true);
        super.onStop();
    }

    @Override protected void onDestroy() {
        main.removeCallbacks(hidePanel);
        main.removeCallbacks(relock);
        main.removeCallbacks(unlockLong);
        main.removeCallbacks(retrySeek);
        stopDistance();
        savePos(true);
        timer.removeListener(this);
        timer.setPlaying(false);
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    private void dispatchPlayerMessage(String payload) {
        if (payload == null || payload.length() > 32768) return;
        try {
            JSONObject message = new JSONObject(payload);
            String type = message.optString("type", "");
            if (!PlayerBridgePolicy.isAllowedEvent(type)) return;
            JSONObject data = message.optJSONObject("data");
            String serialized = data == null ? "{}" : data.toString();
            runOnUiThread(() -> handleEvent(type, serialized));
        } catch (Exception invalidMessage) {
            Log.w(TAG, "Ignored invalid player message", invalidMessage);
        }
    }

    private void handleEvent(String type, String data) {
        if (type == null) return;
        if (adLog != null) {
            try { adLog.onPlayerEvent(type, data == null ? "{}" : data); } catch (Exception ignored) {}
        }
        Log.i(TAG, "event " + type + " " + (data == null ? "" : data));
        JSONObject d = new JSONObject();
        try { if (data != null && !data.isEmpty()) d = new JSONObject(data); } catch (Exception ignored) {}
        switch (type) {
            case "player:ready":
                // Не сикаем на ready: событие часто приходит до или во время преролла.
                // setCurrentTime тогда либо крутит рекламу, либо теряется, а повтор был заблокирован.
                setPlayerStatus(Connectivity.online(this)
                        ? "Плеер готов"
                        : "Нет сети — подключитесь для онлайн-просмотра", !Connectivity.online(this));
                return;
            case "player:init":
                setPlayerStatus("Подключаем видео…", true);
                return;
            case "player:playOptionsLoaded":
            case "player:playOptionLoaded":
                applyPlayOptions(d);
                return;
            case "player:adStart":
                onAd(true);
                return;
            case "player:adEnd":
            case "player:adError":
                onAd(false);
                return;
            case "player:rollState": {
                String st = d.optString("state", "");
                String roll = d.optString("rollState", d.optString("type", ""));
                boolean overlay = roll.toLowerCase().contains("overlay") || roll.toLowerCase().contains("pausebanner");
                if ("play".equals(st) && !overlay) onAd(true);
                else if ("complete".equals(st)) onAd(false);
                return;
            }
            case "player:durationChange":
                if (d.has("duration")) {
                    double nd = d.optDouble("duration", duration);
                    if (PlayerResumePolicy.shouldAcceptDuration(advertising, nd, duration, pendingSeek)) {
                        duration = nd;
                    }
                }
                return;
            case "player:buffering":
                setPlayerStatus("Буферизация…", false);
                return;
            case "player:volumeChange":
                muted = d.optBoolean("muted", muted);
                updateMuteButton();
                return;
            case "player:changeFullscreen":
                setPlayerStatus(d.optBoolean("isFullscreen", false) ? "Полный экран" : "Оконный режим", true);
                return;
            case "player:error":
                setPlayerStatus("Ошибка воспроизведения", false);
                return;
            case "player:qualityList":
                availableQualities.clear();
                org.json.JSONArray list = d.optJSONArray("list");
                if (list != null) for (int i = 0; i < list.length(); i++) {
                    int q = list.optInt(i, 0);
                    if (q > 0 && !availableQualities.contains(q)) availableQualities.add(q);
                }
                java.util.Collections.sort(availableQualities);
                return;
            case "player:currentQuality":
                JSONObject quality = d.optJSONObject("quality");
                if (quality != null) currentQuality = quality.optString("quality", currentQuality);
                return;
            case "player:currentTime":
                if (advertising) return;
                // Rutube может прислать buffering и продолжить воспроизведение
                // без отдельного события ready/play. Сам факт продвижения
                // времени означает, что техническую плашку пора убрать.
                if (PlayerStatusPolicy.clearBufferingOnProgress(false, d.has("time"))) {
                    setPlayerStatus("", false);
                }
                if (d.has("duration")) {
                    double nd = d.optDouble("duration", 0);
                    if (PlayerResumePolicy.shouldAcceptDuration(false, nd, duration, pendingSeek)) {
                        duration = nd;
                    }
                }
                if (d.has("time")) {
                    double nt = d.optDouble("time", time);
                    if (PlayerResumePolicy.isClockReset(contentStarted, seekConfirmed, time, nt)) {
                        pendingSeek = PlayerResumePolicy.pendingAfterReset(pendingSeek, time);
                        seekConfirmed = false;
                        seekAttempts = 0;
                        main.post(this::trySeek);
                        return;
                    }
                    if (!PlayerResumePolicy.shouldAcceptTime(advertising, contentStarted,
                            pendingSeek, seekConfirmed, time, nt)) {
                        return;
                    }
                    time = nt;
                    if (PlayerResumePolicy.isSeekConfirmed(pendingSeek, time)) seekConfirmed = true;
                }
                maybeWatchProgress();
                return;
            case "player:playComplete":
                onContentEnded();
                return;
            case "player:changeState": {
                String state = d.optString("state", "");
                if ("lockScreenOn".equals(state) || "lockScreenOff".equals(state)) return;
                if ("playing".equals(state)) {
                    if (advertising) return;
                    if (timer.isExpired()) finishAfterEpisode = true;
                    playing = true;
                    contentStarted = true;
                    timer.setPlaying(true);
                    trySeek();
                    if (Prefs.tapLockEnabled(this) && !tapUnlocked) setTapLocked(true);
                    updateNext();
                    if (edge.getVisibility() != View.VISIBLE && panel.getVisibility() != View.VISIBLE) {
                        edge.setVisibility(View.VISIBLE);
                    }
                    return;
                }
                if ("paused".equals(state)) {
                    playing = false;
                    timer.setPlaying(false);
                    if (waitingPauseEye) {
                        main.removeCallbacks(this::confirmEyePause);
                        confirmEyePause();
                        return;
                    }
                    maybeAskPredict();
                    updateNext();
                    return;
                }
                if ("stopped".equals(state) || "completed".equals(state)) {
                    onContentEnded();
                }
            }
        }
    }
}
