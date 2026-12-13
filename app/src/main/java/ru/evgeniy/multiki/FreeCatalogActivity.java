package ru.evgeniy.multiki;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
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
            adapter.notifyDataSetChanged();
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
        honesty.setText("Почему каталог небольшой · нажмите для подробностей");
        honesty.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.free_legal)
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
            MaterialButtonToggleGroup group = findViewById(R.id.source_group);
            group.check(R.id.source_all);
            refreshSourceState();
        });
        MaterialButtonToggleGroup sources = findViewById(R.id.source_group);
        String restored = savedInstanceState == null ? "" : savedInstanceState.getString(STATE_SOURCE, "");
        sourceFilter = restored == null ? "" : restored;
        sources.check("Internet Archive".equals(sourceFilter) ? R.id.source_archive
                : "Wikimedia Commons".equals(sourceFilter) ? R.id.source_commons : R.id.source_all);
        sources.addOnButtonCheckedListener((group, checkedId, checked) -> {
            if (!checked) return;
            sourceFilter = checkedId == R.id.source_archive ? "Internet Archive"
                    : checkedId == R.id.source_commons ? "Wikimedia Commons" : "";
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
                adapter.notifyDataSetChanged();
            } catch (Exception e) {
                Toast.makeText(this, R.string.download_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void play(FreeFilm film) {
        if (!LegalDownloads.isDownloaded(this, film)) return;
        String permission = LocalFiles.permission();
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            pendingPlay = film;
            askVideoPermission.launch(permission);
            return;
        }
        openDownloadedFilm(film);
    }

    private void openDownloadedFilm(FreeFilm film) {
        File f = LegalDownloads.targetFile(film);
        Episode e = new Episode(Uri.fromFile(f).toString(), film.title, film.poster,
                film.durationSec, 0, 0, 0, "local");
        ArrayList<Episode> one = new ArrayList<>();
        one.add(e);
        Intent i = new Intent(this, LocalPlayerActivity.class);
        i.putExtra("episodes", one);
        i.putExtra("index", 0);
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
            String size = f.bytes > 0 ? String.format(Locale.US, "%.0f МБ", f.bytes / 1_000_000.0) : "";
            h.meta.setText(f.year + " · " + f.language + " · " + AgeBand.shortLabel(f.ageBand)
                    + (size.isEmpty() ? "" : " · " + size));
            // На карточке оставляем только ориентир; полная атрибуция и
            // ссылка открываются отдельным диалогом по нажатию.
            h.license.setText(f.license + " · " + f.sourceName);
            h.license.setOnClickListener(v -> new AlertDialog.Builder(FreeCatalogActivity.this)
                    .setTitle(f.title)
                    .setMessage(f.license + "\n\n" + f.attribution + "\n\nИсточник:\n" + f.sourcePage)
                    .setPositiveButton(android.R.string.ok, null)
                    .show());
            h.note.setText(f.note);
            ImageLoader.get().load(h.poster, f.poster);
            boolean have = LegalDownloads.isDownloaded(FreeCatalogActivity.this, f);
            Long job = jobs.get(f.id);
            String st = job == null ? "" : LegalDownloads.statusText(FreeCatalogActivity.this, f, job);
            if (have) {
                h.btn.setText(R.string.watch);
                h.btn.setOnClickListener(v -> play(f));
            } else if (st.contains("Скачиваем") || st.contains("Пауза")) {
                h.btn.setText(st);
                h.btn.setOnClickListener(null);
            } else if (st.contains("Не получилось")) {
                h.btn.setText(R.string.retry);
                h.btn.setOnClickListener(v -> startDownload(f));
            } else {
                h.btn.setText(R.string.download);
                h.btn.setOnClickListener(v -> startDownload(f));
            }
        }

        @Override public int getItemCount() { return visibleFilms().size(); }

        private List<FreeFilm> visibleFilms() {
            return FreeFilm.filterForCatalog(films, Prefs.childAgeBand(FreeCatalogActivity.this),
                    sourceFilter, titleFilter, formatFilter);
        }

        class H extends RecyclerView.ViewHolder {
            final ImageView poster;
            final TextView name, meta, license, note;
            final Button btn;
            H(View v) {
                super(v);
                poster = v.findViewById(R.id.poster);
                name = v.findViewById(R.id.name);
                meta = v.findViewById(R.id.meta);
                license = v.findViewById(R.id.license);
                note = v.findViewById(R.id.note);
                btn = v.findViewById(R.id.btn_download);
            }
        }
    }

    private int formatFilterId(String value) {
        if ("short".equals(value)) return R.id.format_short;
        if ("classic".equals(value)) return R.id.format_classic;
        if ("silent".equals(value)) return R.id.format_silent;
        return R.id.format_all;
    }
}
