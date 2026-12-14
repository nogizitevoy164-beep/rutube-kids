package ru.evgeniy.multiki;

import android.content.Intent;
import android.os.Bundle;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import com.google.android.material.button.MaterialButtonToggleGroup;

/** Полный белый список: все разрешённые мультики, не только 4 героя с главной. */
public class AllShowsActivity extends AppCompatActivity {
    private static final String STATE_BAND = "all_shows_band";
    private static final String STATE_QUERY = "all_shows_query";
    private static final String STATE_SORT_AGE = "all_shows_sort_age";
    private static final String STATE_SORT_MODE = "all_shows_sort_mode";
    private final List<ShowItem> items = new ArrayList<>();
    private final List<ShowItem> familyMovies = Arrays.asList(
            new ShowItem("movie_frozen", "Холодное сердце (2013) · Кинопоиск", "movie",
                    "", "", "OFFICIAL", -1, true, "", "", "7-12")
    );
    private String selectedBand = "";
    private String query = "";
    /** 0 — по названию, 1 — возраст, 2 — любимые, 3 — просмотренные. */
    private int sortMode;
    private final Map<String, Integer> progressByShow = new HashMap<>();

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        SunTheme.sync(this);
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            selectedBand = savedInstanceState.getString(STATE_BAND, "");
            query = savedInstanceState.getString(STATE_QUERY, "");
            if (savedInstanceState.containsKey(STATE_SORT_MODE)) {
                sortMode = savedInstanceState.getInt(STATE_SORT_MODE, 0);
            } else {
                sortMode = savedInstanceState.getBoolean(STATE_SORT_AGE, false) ? 1 : 0;
            }
        }
        setContentView(R.layout.activity_all_shows);
        configureAgeCategories();
        TextView title = findViewById(R.id.title);
        title.setText(R.string.more_shows);
        View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> { TapFeedback.bounce(v); finish(); });
        RecyclerView grid = findViewById(R.id.grid);
        int contentWidth = getResources().getConfiguration().screenWidthDp;
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE)
            contentWidth -= 250;
        int columns = Math.max(2, Math.min(5, contentWidth / 190));
        grid.setLayoutManager(new GridLayoutManager(this, columns));
        // Поиск, фильтры и сортировка меняют набор карточек целиком. Анимация
        // RecyclerView в этот момент сдвигает плитки и выглядит как скачок.
        grid.setItemAnimator(null);
        grid.setHasFixedSize(true);
        Adapter adapter = new Adapter();
        grid.setAdapter(adapter);
        reload(selectedBand);
        android.widget.EditText search = findViewById(R.id.search_shows);
        search.setText(query);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int before, int count) {
                query = s == null ? "" : s.toString();
                reload(selectedBand);
                adapter.notifyDataSetChanged();
            }
            public void afterTextChanged(android.text.Editable e) {}
        });
        TextView sort = findViewById(R.id.sort_shows);
        sort.setText(sortLabel());
        sort.setOnClickListener(v -> {
            sortMode = (sortMode + 1) % 4;
            ((TextView) v).setText(sortLabel());
            reload(selectedBand);
            adapter.notifyDataSetChanged();
        });
        View favorites = findViewById(R.id.quick_favorites);
        if (favorites != null) favorites.setOnClickListener(v -> {
            sortMode = 2;
            sort.setText(sortLabel());
            reload(selectedBand);
            adapter.notifyDataSetChanged();
        });
        View continueWatching = findViewById(R.id.quick_continue);
        if (continueWatching != null) continueWatching.setOnClickListener(v -> resumeLatest());
        MaterialButtonToggleGroup categories = findViewById(R.id.category_group);
        categories.check(categoryId(selectedBand));
        categories.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            selectedBand = checkedId == R.id.category_toddlers ? "0-2"
                    : checkedId == R.id.category_preschool ? "3-4"
                    : checkedId == R.id.category_kids ? "5-6"
                    : checkedId == R.id.category_family ? "7-12" : "";
            reload(selectedBand);
            adapter.notifyDataSetChanged();
        });
        findViewById(R.id.open_legal_movies).setOnClickListener(v -> {
            TapFeedback.bounce(v);
            // «Полные фильмы» — это семейная полка, а свободные загрузки
            // остаются отдельным разделом с собственной лицензией.
            selectedBand = "7-12";
            categories.check(R.id.category_family);
        });
        findViewById(R.id.open_free_movies).setOnClickListener(v -> {
            TapFeedback.bounce(v);
            startActivity(new Intent(this, FreeCatalogActivity.class));
        });
        findViewById(R.id.empty_reset).setOnClickListener(v -> {
            query = "";
            selectedBand = "";
            sortMode = 0;
            search.setText("");
            categories.check(R.id.category_all);
            sort.setText(sortLabel());
            reload("");
            adapter.notifyDataSetChanged();
        });
        adapter.notifyDataSetChanged();
        Speaker.get(this).hint(getString(R.string.more_shows));
    }

    private int categoryId(String band) {
        if ("0-2".equals(band)) return R.id.category_toddlers;
        if ("3-4".equals(band)) return R.id.category_preschool;
        if ("5-6".equals(band)) return R.id.category_kids;
        if ("7-12".equals(band)) return R.id.category_family;
        return R.id.category_all;
    }

    private void configureAgeCategories() {
        String childBand = Prefs.childAgeBand(this);
        String[] bands = {AgeBand.A02, AgeBand.A34, AgeBand.A56, AgeBand.A712};
        int[] ids = {R.id.category_toddlers, R.id.category_preschool,
                R.id.category_kids, R.id.category_family};
        for (int i = 0; i < ids.length; i++) {
            View category = findViewById(ids[i]);
            if (category != null) category.setVisibility(
                    ChildAgePolicy.categoryAvailable(bands[i], childBand) ? View.VISIBLE : View.GONE);
        }
        View familyMoviesButton = findViewById(R.id.open_legal_movies);
        if (familyMoviesButton != null) familyMoviesButton.setVisibility(
                ChildAgePolicy.categoryAvailable(AgeBand.A712, childBand) ? View.VISIBLE : View.GONE);
        if (!selectedBand.isEmpty()
                && !ChildAgePolicy.categoryAvailable(selectedBand, childBand)) selectedBand = "";
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(STATE_BAND, selectedBand);
        outState.putString(STATE_QUERY, query);
        outState.putInt(STATE_SORT_MODE, sortMode);
        super.onSaveInstanceState(outState);
    }

    private void reload(String band) {
        items.clear();
        Catalog c = Catalog.load(this);
        String childBand = Prefs.childAgeBand(this);
        for (ShowItem s : c.shows) {
            if (s == null || s.id == null) continue;
            if (Prefs.adsFreeOnly(this)) continue;
            if (!Prefs.isShowAllowed(this, s.id)) continue;
            if (Prefs.knownEmptyShows(this).contains(s.id)) continue;
            if (s.age > c.maxAge) continue;
            if (!ChildAgePolicy.showVisibleToChild(s, childBand)) continue;
            if (!AllShowsFilterPolicy.includeByHistoryMode(sortMode,
                    Favorites.isGrown(this, s.id), hasWatchedEpisode(s.id))) continue;
            boolean bandOk = band == null || band.isEmpty() || band.equals(s.ageBand);
            String q = query.trim().toLowerCase(java.util.Locale.ROOT);
            boolean queryOk = q.isEmpty() || s.title.toLowerCase(java.util.Locale.ROOT).contains(q)
                    || (s.channelName != null && s.channelName.toLowerCase(java.util.Locale.ROOT).contains(q));
            if (bandOk && queryOk) items.add(s);
        }
        if (!Prefs.adsFreeOnly(this) && sortMode < AllShowsFilterPolicy.FAVORITES
                && ChildAgePolicy.categoryAvailable(AgeBand.A712, childBand)
                && "7-12".equals(band)
                && (query.trim().isEmpty() || familyMovies.stream().anyMatch(x ->
                x.title.toLowerCase(java.util.Locale.ROOT).contains(query.trim().toLowerCase(java.util.Locale.ROOT))))) {
            for (ShowItem movie : familyMovies) if (ChildAgePolicy.showVisibleToChild(movie, childBand)
                    && (query.trim().isEmpty() || movie.title.toLowerCase(java.util.Locale.ROOT)
                    .contains(query.trim().toLowerCase(java.util.Locale.ROOT)))) items.add(movie);
        }
        Comparator<ShowItem> byTitle = Comparator.comparing(x -> x.title.toLowerCase(java.util.Locale.ROOT));
        Comparator<ShowItem> cmp;
        if (sortMode == 1) {
            cmp = Comparator.comparingInt((ShowItem x) -> x.age).thenComparing(byTitle);
        } else {
            cmp = byTitle;
        }
        Collections.sort(items, cmp);
        progressByShow.clear();
        for (ShowItem s : items) {
            int best = 0;
            for (Episode e : Recommend.Library.of(this, s.id)) {
                best = Math.max(best, Prefs.progressPercent(this, e.id));
            }
            progressByShow.put(s.id, best);
        }
        View empty = findViewById(R.id.empty_state);
        if (empty != null) empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        TextView emptyText = findViewById(R.id.empty_state_text);
        if (emptyText != null) {
            int message = sortMode == AllShowsFilterPolicy.FAVORITES
                    ? R.string.all_shows_empty_favorites
                    : sortMode == AllShowsFilterPolicy.WATCHED
                    ? R.string.all_shows_empty_watched : R.string.all_shows_empty_default;
            emptyText.setText(message);
        }
        View grid = findViewById(R.id.grid);
        if (grid != null) grid.setVisibility(items.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    }

    private String sortLabel() {
        if (sortMode == 1) return "Возраст";
        if (sortMode == 2) return "Любимые";
        if (sortMode == AllShowsFilterPolicy.WATCHED) return "Просмотренные";
        return "А–Я";
    }

    private void resumeLatest() {
        Catalog catalog = Catalog.load(this);
        List<Episode> ageAllowed = new ArrayList<>();
        for (Episode candidate : Prefs.continueWatching(this)) {
            if (candidate == null) continue;
            ShowItem show = catalog.byId(candidate.showId);
            if (show == null || ChildAgePolicy.showVisibleToChild(this, show)) ageAllowed.add(candidate);
        }
        Episode episode = AllShowsFilterPolicy.firstResumable(
                ageAllowed, Prefs.allowedShows(this), Prefs.whitelistConfigured(this), Prefs.adsFreeOnly(this));
        if (episode == null) {
            android.widget.Toast.makeText(this, R.string.no_continue_episode, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<Episode> one = new ArrayList<>();
        one.add(episode);
        boolean local = episode.isLocal() || "local".equals(episode.showId);
        Intent intent = new Intent(this, local ? LocalPlayerActivity.class : PlayerActivity.class)
                .putExtra("episodes", one).putExtra("index", 0);
        if (!local && episode.showId != null && !episode.showId.isEmpty()) {
            intent.putExtra("show_id", episode.showId);
        }
        startActivity(intent);
    }

    private boolean hasWatchedEpisode(String showId) {
        if (showId == null) return false;
        for (Episode e : Recommend.Library.of(this, showId)) {
            if (e != null && Prefs.isWatched(this, e.id)) return true;
        }
        return false;
    }

    class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = getLayoutInflater().inflate(R.layout.item_home_tile, parent, false);
            return new RecyclerView.ViewHolder(v) {};
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
            ShowItem s = items.get(position);
            ImageView poster = h.itemView.findViewById(R.id.poster);
            TextView name = h.itemView.findViewById(R.id.name);
            h.itemView.setContentDescription("movie_frozen".equals(s.id)
                    ? "Холодное сердце (2013), полнометражный фильм. Откроется официальная страница Кинопоиска; видео не запускается в приложении."
                    : s.title);
            // В каталоге название и возраст — отдельная полезная информация.
            // Общий шаблон главной рассчитан на две строки и обрезал 12+ у
            // длинных полнометражных названий.
            name.setMaxLines(3);
            name.setMinLines(3);
            name.setTextSize(15);
            if ("movie_frozen".equals(s.id)) {
                // У источника не подтверждён возрастной рейтинг. Показываем
                // рекомендацию приложения отдельно и не выдаём её за 0+.
                name.setTextSize(13);
                name.setText("Холодное сердце\nРекомендация: 7–12 лет\nОткроется в Кинопоиске");
            } else {
                name.setText(s.title + "\n" + ageLabel(s));
            }
            if ("movie_frozen".equals(s.id)) {
                poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
                poster.setImageResource(R.drawable.poster_frozen);
            } else if (s.poster != null && !s.poster.isEmpty()) {
                poster.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                ImageLoader.get().load(poster, s.poster);
            } else {
                poster.setImageResource(R.drawable.ic_video_placeholder);
            }
            ProgressBar progress = h.itemView.findViewById(R.id.progress);
            int pct = progressByShow.containsKey(s.id) ? progressByShow.get(s.id) : 0;
            if (progress != null) {
                progress.setVisibility(pct > 0 ? View.VISIBLE : View.GONE);
                progress.setProgress(pct);
            }
            h.itemView.setOnClickListener(v -> {
                TapFeedback.bounce(v);
                Chime.play();
                if ("movie".equals(s.type)) {
                    if ("movie_frozen".equals(s.id)) {
                        // Карточка открывает страницу провайдера; видео в приложении не воспроизводится.
                        ParentGate.ask(AllShowsActivity.this, () -> {
                            new androidx.appcompat.app.AlertDialog.Builder(AllShowsActivity.this)
                                    .setTitle(R.string.frozen_external_title)
                                    .setMessage(R.string.frozen_external_notice)
                                    .setNegativeButton("Отмена", null)
                                    .setPositiveButton(R.string.open_kinopoisk, (d, w) -> {
                                        try {
                                            startActivity(new Intent(Intent.ACTION_VIEW,
                                                    Uri.parse("https://www.kinopoisk.ru/film/493208/")));
                                        } catch (Exception ignored) {
                                            android.widget.Toast.makeText(AllShowsActivity.this,
                                            R.string.frozen_open_failed, android.widget.Toast.LENGTH_SHORT).show();
                                        }
                                    })
                                    .show();
                        });
                        return;
                    }
                    ArrayList<Episode> one = new ArrayList<>();
                    one.add(new Episode(s.rutubeId, s.title, s.poster, 0, s.age, 0, 0, s.id));
                    startActivity(new Intent(AllShowsActivity.this, PlayerActivity.class)
                            .putExtra("episodes", one).putExtra("index", 0).putExtra("show_id", s.id));
                } else {
                    startActivity(new Intent(AllShowsActivity.this, EpisodesActivity.class)
                            .putExtra("show_id", s.id));
                }
            });
        }

        private String ageLabel(ShowItem s) {
            if (s != null && s.age >= 12) return "12+";
            return AgeBand.shortLabel(s == null ? "" : s.ageBand);
        }

        @Override public int getItemCount() { return items.size(); }
    }
}
