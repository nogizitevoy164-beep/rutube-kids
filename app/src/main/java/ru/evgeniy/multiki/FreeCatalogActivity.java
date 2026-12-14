package ru.evgeniy.multiki;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.app.DownloadManager;
import android.app.AlertDialog;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FreeCatalogActivity extends AppCompatActivity {
    private static final String STATE_SOURCE = "free_source_filter";
    private static final String STATE_FORMAT = "free_format_filter";
    private static final String STATE_QUERY = "free_query";
    private final List<FreeFilm> films = new ArrayList<>();
    private final Map<String, Long> jobs = new HashMap<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Adapter adapter;
    private String sourceFilter = "";
    private String formatFilter = "";
    private String titleFilter = "";
    private View emptySources;
    private FreeFilm pendingPlay;
    private final ActivityResultLauncher<String> askVideoPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                FreeFilm film = pendingPlay;
                pendingPlay = null;
                if (granted && film != null) {
                    openDownloadedFilm(film);
                } else if (film != null) {
                    Toast.makeText(this, R.string.video_permission_required, Toast.LENGTH_LONG).show();
                }
            });
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (adapter != null) adapter.refreshDownloadStates();
            if (hasActiveDownloads()) main.postDelayed(this, 1000);
        }
    };

    private boolean hasActiveDownloads() {
        for (Long id : jobs.values()) {
            if (id != null && LegalDownloads.isActive(this, id)) return true;
        }
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_free);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.intro)).setText(FreeFilm.intro(this));
        TextView honesty = findViewById(R.id.honesty);
        honesty.setText(R.string.free_catalog_honesty_link);
        honesty.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Почему список короткий?")
                .setMessage(FreeFilm.honesty(this))
                .setPositiveButton(android.R.string.ok, null)
                .show());
        films.addAll(FreeFilm.all(this));
        for (FreeFilm f : films) {
            long job = LegalDownloads.savedJob(this, f);
            if (job > 0) jobs.put(f.id, job);
        }
        RecyclerView list = findViewById(R.id.list);
        emptySources = findViewById(R.id.empty_sources);
        list.setLayoutManager(new LinearLayoutManager(this));
        // Фильтры и поиск полностью пересобирают выдачу. Без анимации
        // карточки не скачут и не перекрывают кнопку «Скачать».
        list.setItemAnimator(null);
        adapter = new Adapter();
        list.setAdapter(adapter);
        EditText search = findViewById(R.id.free_search);
        titleFilter = savedInstanceState == null ? "" : savedInstanceState.getString(STATE_QUERY, "");
        if (titleFilter == null) titleFilter = "";
        search.setText(titleFilter);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                titleFilter = s == null ? "" : s.toString().trim();
                adapter.notifyDataSetChanged();
                refreshSourceState();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        findViewById(R.id.btn_show_all_sources).setOnClickListener(v -> {
            sourceFilter = "";
            formatFilter = "";
            titleFilter = "";
            ((MaterialButtonToggleGroup) findViewById(R.id.source_group)).check(R.id.source_all);
            ((MaterialButtonToggleGroup) findViewById(R.id.format_group)).check(R.id.format_all);
            search.setText("");
            adapter.notifyDataSetChanged();
            refreshSourceState();
        });
        MaterialButtonToggleGroup sources = findViewById(R.id.source_group);
        String restored = savedInstanceState == null ? "" : savedInstanceState.getString(STATE_SOURCE, "");
        sourceFilter = restored == null ? "" : restored;
        sources.check("Internet Archive".equals(sourceFilter) ? R.id.source_archive
                : "Wikimedia Commons".equals(sourceFilter) ? R.id.source_commons
                : "Blender Video".equals(sourceFilter) ? R.id.source_blender : R.id.source_all);
        sources.addOnButtonCheckedListener((group, checkedId, checked) -> {
            if (!checked) return;
            sourceFilter = checkedId == R.id.source_archive ? "Internet Archive"
                    : checkedId == R.id.source_commons ? "Wikimedia Commons"
                    : checkedId == R.id.source_blender ? "Blender Video" : "";
            adapter.notifyDataSetChanged();
            refreshSourceState();
        });
        MaterialButtonToggleGroup formats = findViewById(R.id.format_group);
        String restoredFormat = savedInstanceState == null ? "" : savedInstanceState.getString(STATE_FORMAT, "");
        formatFilter = restoredFormat == null ? "" : restoredFormat;
        formats.check(formatFilterId(formatFilter));
        formats.addOnButtonCheckedListener((group, checkedId, checked) -> {
            if (!checked) return;
            formatFilter = checkedId == R.id.format_short ? "short"
                    : checkedId == R.id.format_classic ? "classic"
                    : checkedId == R.id.format_silent ? "silent" : "";
            adapter.notifyDataSetChanged();
            refreshSourceState();
        });
        refreshSourceState();
        if (!jobs.isEmpty()) main.post(poll);
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(STATE_SOURCE, sourceFilter);
        outState.putString(STATE_FORMAT, formatFilter);
        outState.putString(STATE_QUERY, titleFilter);
        super.onSaveInstanceState(outState);
    }

    private void refreshSourceState() {
        boolean empty = adapter != null && adapter.getItemCount() == 0;
        RecyclerView list = findViewById(R.id.list);
        if (list != null) list.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (emptySources != null) emptySources.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    @Override protected void onResume() {
        super.onResume();
        // Возобновляем наблюдение после возврата из системного окна или
        // локального плеера, иначе сохранённая загрузка могла застыть на старом статусе.
        if (!jobs.isEmpty()) {
            main.removeCallbacks(poll);
            main.post(poll);
        }
    }

    @Override protected void onDestroy() {
        main.removeCallbacks(poll);
        super.onDestroy();
    }

    private void startDownload(FreeFilm film) {
        if (film == null || film.downloadUrl == null || film.downloadUrl.trim().isEmpty()) {
            Toast.makeText(this, R.string.download_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        ParentGate.ask(this, () -> {
            try {
                long id = LegalDownloads.enqueue(this, film);
                jobs.put(film.id, id);
                Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show();
                main.removeCallbacks(poll);
                main.post(poll);
                if (adapter != null) adapter.refreshDownloadStates();
            } catch (Exception e) {
                Toast.makeText(this, R.string.download_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void requestDownload(FreeFilm film) {
        long partialBytes = LegalDownloads.partialFileBytes(LegalDownloads.partialFile(film));
        if (partialBytes <= 0) {
            startDownload(film);
            return;
        }
        String size = String.format(Locale.getDefault(), "%.1f МБ", partialBytes / 1_000_000.0);
        new AlertDialog.Builder(this)
                .setTitle("Найдена незавершённая загрузка")
                .setMessage("Уже скачано " + size + ". Новая попытка начнётся заново и заменит этот неполный файл. Продолжить?")
                .setNegativeButton("Оставить", null)
                .setPositiveButton("Начать заново", (dialog, which) -> startDownload(film))
                .show();
    }

    private void play(FreeFilm film) {
        if (!LegalDownloads.isDownloaded(this, film)) return;
        Episode episode = film.toPlaybackEpisode(Uri.fromFile(LegalDownloads.targetFile(film)).toString());
        EpisodeSafety.askIfNeeded(this, episode, () -> playApproved(film));
    }

    private void playOnline(FreeFilm film) {
        if (film == null || !film.hasOfficialOnlineStream()) return;
        EpisodeSafety.askIfNeeded(this, film.toEpisode(), () -> openOnlineFilm(film));
    }

    private void playApproved(FreeFilm film) {
        String permission = LocalFiles.permission();
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            pendingPlay = film;
            askVideoPermission.launch(permission);
            return;
        }
        openDownloadedFilm(film);
    }

    static String ratingLabel(int ageRating) {
        return ageRating < 0 ? "не подтверждена" : ageRating + "+";
    }

    private int downloadPercent(long id) {
        if (id <= 0) return -1;
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager == null) return -1;
        Cursor cursor = null;
        try {
            DownloadManager.Query query = new DownloadManager.Query().setFilterById(id);
            cursor = manager.query(query);
            if (cursor == null || !cursor.moveToFirst()) return -1;
            int totalColumn = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
            int receivedColumn = cursor.getColumnIndex(
                    DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
            if (totalColumn < 0 || receivedColumn < 0) return -1;
            long total = cursor.getLong(totalColumn);
            long received = cursor.getLong(receivedColumn);
            if (total <= 0) return -1;
            return (int) Math.max(0, Math.min(100, received * 100L / total));
        } catch (Exception ignored) {
            return -1;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    private void openDownloadedFilm(FreeFilm film) {
        File f = LegalDownloads.targetFile(film);
        openFilmInPlayer(film.toPlaybackEpisode(Uri.fromFile(f).toString()));
    }

    private void openOnlineFilm(FreeFilm film) {
        openFilmInPlayer(film.toPlaybackEpisode(film.streamUrl));
    }

    private void openFilmInPlayer(Episode e) {
        ArrayList<Episode> one = new ArrayList<>();
        one.add(e);
        Intent i = new Intent(this, LocalPlayerActivity.class);
        i.putExtra("episodes", one);
        i.putExtra("index", 0);
        // The parent review happened before opening this local episode. Keep
        // its acknowledgement tied to this exact URI and age mark.
        i.putExtra("age_reviewed_id", e.id);
        startActivity(i);
    }

    class Adapter extends RecyclerView.Adapter<Adapter.H> {
        @NonNull @Override
        public H onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new H(getLayoutInflater().inflate(R.layout.item_free, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull H h, int position) {
            FreeFilm f = visibleFilms().get(position);
            h.name.setText(f.title);
            String age = AgeBand.shortLabel(f.ageBand);
            h.ageRating.setText("Возраст " + age);
            h.ageRating.setContentDescription("Рекомендация приложения: " + age
                    + ". Официальная возрастная отметка: " + ratingLabel(f.ageRating));
            String size = f.bytes > 0 ? String.format(Locale.US, "%.0f МБ", f.bytes / 1_000_000.0) : "";
            h.meta.setText(f.year + " · " + f.language
                    + (size.isEmpty() ? "" : " · " + size));
            // На карточке оставляем только ориентир; полная атрибуция и
            // ссылка открываются отдельным диалогом по нажатию.
            h.license.setText(f.license + " · " + f.sourceName);
            h.license.setContentDescription("Открыть полные сведения о лицензии и источнике для " + f.title);
            h.license.setOnClickListener(v -> showFilmDetails(f));
            h.note.setText(f.note);
            h.details.setOnClickListener(v -> showFilmDetails(f));
            h.details.setContentDescription("Полное описание, возраст и лицензия: " + f.title);
            ImageLoader.get().load(h.poster, f.poster);
            bindDownloadState(h, f);
        }

        /** Refreshes just progress controls; re-binding posters every second made the list flicker. */
        void refreshDownloadStates() {
            RecyclerView list = findViewById(R.id.list);
            if (list == null) return;
            List<FreeFilm> visible = visibleFilms();
            for (int childIndex = 0; childIndex < list.getChildCount(); childIndex++) {
                View child = list.getChildAt(childIndex);
                RecyclerView.ViewHolder holder;
                try { holder = list.getChildViewHolder(child); }
                catch (IllegalArgumentException ignored) { continue; }
                int position = holder.getBindingAdapterPosition();
                if (holder instanceof H && position >= 0 && position < visible.size()) {
                    bindDownloadState((H) holder, visible.get(position));
                }
            }
        }

        private void bindDownloadState(H h, FreeFilm f) {
            h.progress.setVisibility(View.GONE);
            h.status.setVisibility(View.GONE);
            h.status.setText("");
            h.btn.setEnabled(true);
            if (!FreeFilmLicensePolicy.canDownload(f)) {
                h.watchOnline.setVisibility(View.GONE);
                h.watchOnline.setOnClickListener(null);
                h.btn.setText(R.string.free_download_unverified);
                h.btn.setOnClickListener(null);
                h.btn.setEnabled(false);
                h.status.setText(R.string.free_download_unverified_hint);
                h.status.setVisibility(View.VISIBLE);
                return;
            }
            boolean have = LegalDownloads.isDownloaded(FreeCatalogActivity.this, f);
            Long job = jobs.get(f.id);
            String st = job == null ? "" : LegalDownloads.statusText(FreeCatalogActivity.this, f, job);
            h.watchOnline.setVisibility(f.hasOfficialOnlineStream() ? View.VISIBLE : View.GONE);
            if (f.hasOfficialOnlineStream()) {
                h.watchOnline.setText(R.string.watch_online);
                h.watchOnline.setOnClickListener(v -> {
                    if (have) play(f);
                    else playOnline(f);
                });
            } else {
                h.watchOnline.setOnClickListener(null);
            }
            if (have) {
                h.btn.setText(R.string.watch);
                h.status.setText("Файл сохранён на телефоне · можно смотреть без интернета");
                h.status.setVisibility(View.VISIBLE);
                h.btn.setOnClickListener(v -> play(f));
            } else if (st.contains("Скачиваем") || st.contains("Пауза")) {
                h.btn.setText("Скачивается");
                int percent = job == null ? -1 : downloadPercent(job);
                h.status.setText(percent >= 0 ? st + " · " + percent + "%" : st);
                h.status.setVisibility(View.VISIBLE);
                h.progress.setVisibility(View.VISIBLE);
                h.progress.setIndeterminate(percent < 0);
                if (percent >= 0) h.progress.setProgress(percent);
                h.btn.setOnClickListener(null);
                h.btn.setEnabled(false);
            } else if (st.contains("Не получилось")) {
                h.btn.setText(R.string.retry);
                h.status.setText("Не удалось скачать. Проверьте подключение и свободное место.");
                h.status.setVisibility(View.VISIBLE);
                h.btn.setOnClickListener(v -> requestDownload(f));
            } else {
                h.btn.setText(job == null ? R.string.download : R.string.retry);
                if (job != null) {
                    h.status.setText("Статус загрузки недоступен. Можно попробовать ещё раз.");
                    h.status.setVisibility(View.VISIBLE);
                }
                h.btn.setOnClickListener(v -> requestDownload(f));
            }
            // Recycled holders must regain the enabled state after an active download.
            h.btn.setEnabled(have || !(st.contains("Скачиваем") || st.contains("Пауза")));
        }

        @Override public int getItemCount() { return visibleFilms().size(); }

        private List<FreeFilm> visibleFilms() {
            return FreeFilm.filterForCatalog(films, Prefs.childAgeBand(FreeCatalogActivity.this),
                    sourceFilter, titleFilter, formatFilter);
        }

        class H extends RecyclerView.ViewHolder {
            final ImageView poster;
            final TextView name, ageRating, meta, license, note, details, status;
            final android.widget.ProgressBar progress;
            final Button btn, watchOnline;
            H(View v) {
                super(v);
                poster = v.findViewById(R.id.poster);
                name = v.findViewById(R.id.name);
                ageRating = v.findViewById(R.id.age_rating);
                meta = v.findViewById(R.id.meta);
                license = v.findViewById(R.id.license);
                note = v.findViewById(R.id.note);
                details = v.findViewById(R.id.details);
                status = v.findViewById(R.id.download_status);
                progress = v.findViewById(R.id.download_progress);
                btn = v.findViewById(R.id.btn_download);
                watchOnline = v.findViewById(R.id.btn_watch_online);
            }
        }
    }

    private int formatFilterId(String value) {
        if ("short".equals(value)) return R.id.format_short;
        if ("classic".equals(value)) return R.id.format_classic;
        if ("silent".equals(value)) return R.id.format_silent;
        return R.id.format_all;
    }

    private void showFilmDetails(FreeFilm film) {
        TextView details = new TextView(this);
        details.setText("Возраст: рекомендация приложения — " + AgeBand.shortLabel(film.ageBand)
                + ". Официальная возрастная отметка источника: " + ratingLabel(film.ageRating)
                + "\n\nЛицензия: " + film.license + "\n" + film.licenseUrl
                + (film.licenseNote.isEmpty() ? "" : "\n\nУточнение источника:\n" + film.licenseNote)
                + "\n\nПравообладатель: " + film.licensor
                + "\n" + film.attribution
                + (film.posterAttribution.isEmpty() ? "" : "\n\nОбложка: " + film.posterAttribution)
                + (film.note.isEmpty() ? "" : "\n\nО видео:\n" + film.note)
                + "\n\nСтраница фильма:\n" + film.officialPage
                + "\n\nИсточник загрузки:\n" + film.sourcePage);
        details.setAutoLinkMask(Linkify.WEB_URLS);
        details.setMovementMethod(LinkMovementMethod.getInstance());
        int pad = (int) (20 * getResources().getDisplayMetrics().density + 0.5f);
        details.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(details);
        new AlertDialog.Builder(this)
                .setTitle(film.title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
