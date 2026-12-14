package ru.evgeniy.multiki;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Истории на интерактивной дорожке и отдельный список выбранных мультфильмов. */
public class GardenActivity extends AppCompatActivity {
    /**
     * Геометрия коллекции не зависит от количества мультфильмов. Карточка имеет
     * горизонтальную компоновку (постер + подписи), поэтому ей нужен нижний
     * предел ширины. Это не даёт сетке сжать карточки так, что название и кнопка
     * начинают пересекаться или обрезаться.
     */
    static final class LayoutPolicy {
        private static final int MIN_CARD_WIDTH_DP = 320;
        private static final int CARD_HORIZONTAL_MARGIN_DP = 8;
        private static final int LIST_HORIZONTAL_PADDING_DP = 24;
        private static final int MAX_COLUMNS = 3;

        private LayoutPolicy() {}

        static int columns(int widthDp, int orientation) {
            if (orientation != Configuration.ORIENTATION_LANDSCAPE || widthDp <= 0) return 1;
            int available = Math.max(0, widthDp - LIST_HORIZONTAL_PADDING_DP);
            int columnWidth = MIN_CARD_WIDTH_DP + CARD_HORIZONTAL_MARGIN_DP;
            return Math.max(1, Math.min(MAX_COLUMNS, available / columnWidth));
        }

        static int compareItems(Favorites.Item a, Favorites.Item b) {
            boolean ag = a != null && Favorites.GROWN.equals(a.status);
            boolean bg = b != null && Favorites.GROWN.equals(b.status);
            if (ag != bg) return ag ? -1 : 1;

            long aa = a == null ? 0L : a.addedAt;
            long ba = b == null ? 0L : b.addedAt;
            if (aa != ba) return Long.compare(ba, aa);

            String at = a == null || a.title == null ? "" : a.title.trim();
            String bt = b == null || b.title == null ? "" : b.title.trim();
            int title = at.compareToIgnoreCase(bt);
            if (title != 0) return title;

            String ai = a == null || a.id == null ? "" : a.id;
            String bi = b == null || b.id == null ? "" : b.id;
            return ai.compareTo(bi);
        }

        static String title(String value) {
            if (value == null) return "";
            return value.trim();
        }

        static String poster(String savedThumb, String catalogPoster) {
            String saved = savedThumb == null ? "" : savedThumb.trim();
            String catalog = catalogPoster == null ? "" : catalogPoster.trim();
            if (catalog.startsWith("file:///android_asset/covers/")) return catalog;
            return saved.isEmpty() ? catalog : saved;
        }
    }

    private Catalog catalog;
    private RecyclerView collectionList;
    private GardenAdapter adapter;
    private TextView summary;
    private TextView sectionTitle;
    private TextView storyTitle;
    private TextView storyNext;
    private View storyCard;
    private View empty;
    private View collectionEmpty;
    private android.widget.FrameLayout mapNodes;
    private View gardenScene;
    private MaterialButton collectionToggle;
    private boolean collectionMode;
    private final List<Favorites.Item> visibleItems = new ArrayList<>();
    private BottomSheetDialog pickerDialog;

    @Override protected void onCreate(Bundle savedInstanceState) {
        SunTheme.sync(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_garden);
        SunTheme.apply(this);

        catalog = Catalog.load(this);
        ChildChrome.bind(this, ChildChrome.GARDEN);
        collectionList = findViewById(R.id.garden);
        summary = findViewById(R.id.garden_summary);
        sectionTitle = findViewById(R.id.garden_section_title);
        storyTitle = findViewById(R.id.story_title);
        storyNext = findViewById(R.id.story_next);
        storyCard = findViewById(R.id.story_card);
        empty = findViewById(R.id.garden_empty);
        collectionEmpty = findViewById(R.id.garden_collection_empty);
        gardenScene = findViewById(R.id.garden_scene);
        mapNodes = findViewById(R.id.garden_map_nodes);
        collectionToggle = findViewById(R.id.btn_collection);

        collectionList.setLayoutManager(new LinearLayoutManager(this));
        collectionList.setItemAnimator(null);
        collectionList.setHasFixedSize(true);
        collectionList.setVisibility(View.GONE);
        adapter = new GardenAdapter();
        collectionList.setAdapter(adapter);
        adaptLayout(this);

        findViewById(R.id.btn_add).setOnClickListener(v -> openPicker());
        findViewById(R.id.btn_story_next).setOnClickListener(v -> openStoryAction());
        collectionToggle.setOnClickListener(v -> setCollectionMode(!collectionMode));
        mapNodes.addOnLayoutChangeListener((v, left, top, right, bottom,
                                             oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop)
                updateMapNodes();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        SunTheme.apply(this);
        Favorites.refreshBuds(this, catalog);
        reload();
    }

    @Override public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        adaptLayout(this);
        reload();
    }

    static void adaptLayout(AppCompatActivity activity) {
        RecyclerView list = activity.findViewById(R.id.garden);
        if (list == null) return;
        Configuration configuration = activity.getResources().getConfiguration();
        boolean landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE;
        int widthDp = configuration.screenWidthDp;

        TextView summary = activity.findViewById(R.id.garden_summary);
        if (summary != null) summary.setVisibility(View.VISIBLE);
        TextView section = activity.findViewById(R.id.garden_section_title);
        if (section != null) section.setVisibility(View.VISIBLE);

        View add = activity.findViewById(R.id.btn_add);
        if (add != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) add.getLayoutParams();
            int margin = activity.getResources().getDimensionPixelSize(
                    R.dimen.garden_land_button_margin);
            if (landscape) {
                lp.height = activity.getResources().getDimensionPixelSize(
                        R.dimen.garden_land_button_height);
                lp.topMargin = margin;
                lp.bottomMargin = margin;
            } else {
                lp.height = dp(activity, 44);
                lp.topMargin = dp(activity, 2);
                lp.bottomMargin = dp(activity, 4);
            }
            add.setLayoutParams(lp);
            if (add instanceof MaterialButton)
                ((MaterialButton) add).setMinHeight(lp.height);
        }

        if (landscape) {
            int contentWidth = Math.max(0, widthDp - 72 - 250);
            list.setLayoutManager(new GridLayoutManager(activity,
                    LayoutPolicy.columns(contentWidth, configuration.orientation)));
        } else {
            list.setLayoutManager(new LinearLayoutManager(activity));
        }
    }

    private static int dp(AppCompatActivity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private void reload() {
        List<Favorites.Item> items = new ArrayList<>();
        for (Favorites.Item item : Favorites.all(this)) {
            if (item == null) continue;
            String showId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
            ShowItem show = catalog.byId(showId);
            if (show == null || ChildAgePolicy.showVisibleToChild(this, show)) items.add(item);
        }
        Collections.sort(items, LayoutPolicy::compareItems);
        visibleItems.clear();
        visibleItems.addAll(items);
        adapter.setItems(items);

        int watchedEpisodes = 0;
        int chosenStories = 0;
        int suggestedStories = 0;
        Set<String> countedShows = new HashSet<>();
        for (Favorites.Item item : items) {
            if (Favorites.GROWN.equals(item.status)) chosenStories++;
            else if (Favorites.BUD.equals(item.status)) suggestedStories++;
            String showId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
            if (showId != null && countedShows.add(showId)) {
                watchedEpisodes += Math.max(0, Recommend.statsOf(this, showId).completes);
            }
        }
        summary.setText(getString(R.string.garden_summary_format,
                chosenStories, suggestedStories, watchedEpisodes));

        empty.setVisibility(items.isEmpty() && !collectionMode ? View.VISIBLE : View.GONE);
        collectionEmpty.setVisibility(items.isEmpty() && collectionMode ? View.VISIBLE : View.GONE);
        storyCard.setVisibility(View.VISIBLE);
        collectionList.setVisibility(!items.isEmpty() && collectionMode ? View.VISIBLE : View.GONE);
        gardenScene.setVisibility(collectionMode ? View.GONE : View.VISIBLE);
        sectionTitle.setText(collectionMode ? R.string.garden_section : R.string.garden_path_title);
        collectionToggle.setText(collectionMode ? getString(R.string.garden_show_map)
                : getString(R.string.garden_my_stories_count, items.size()));
        collectionToggle.setContentDescription(collectionMode
                ? getString(R.string.garden_show_map)
                : getString(R.string.garden_my_stories_count, items.size()));
        updateMapNodes();
        updateStory();
    }

    private void setCollectionMode(boolean showCollection) {
        collectionMode = showCollection;
        reload();
    }

    private void updateMapNodes() {
        if (mapNodes == null || mapNodes.getWidth() <= 0 || mapNodes.getHeight() <= 0) return;
        GardenSceneRenderer.render(this, mapNodes, visibleItems, catalog,
                new GardenSceneRenderer.Listener() {
            @Override public void onStory(Favorites.Item item) { openItem(item); }
            @Override public void onMoreStories() { setCollectionMode(true); }
        });
    }

    private void updateStory() {
        StoryProgress.State s = StoryProgress.current(this);
        storyTitle.setText(s.title);
        storyNext.setText(s.text);
        MaterialButton next = findViewById(R.id.btn_story_next);
        next.setText(s.next);
        next.setContentDescription(s.next);
    }

    /** Путь продолжает знакомый сюжет, но не мешает пользоваться коллекцией. */
    private void openStoryAction() {
        StoryProgress.State s = StoryProgress.current(this);
        Chime.play();
        if (s.chapter == 1) {
            openPicker();
        } else if (s.chapter == 2 || s.chapter == 4) {
            startActivity(new Intent(this, CareActivity.class));
        } else if (s.chapter == 3) {
            startActivity(new Intent(this, RitualActivity.class));
        } else {
            List<Favorites.Item> items = Favorites.grown(this);
            if (!items.isEmpty()) openItem(items.get(0));
            else openPicker();
        }
    }

    private void openPicker() {
        if (pickerDialog != null && pickerDialog.isShowing()) return;
        View sheet = getLayoutInflater().inflate(R.layout.sheet_garden_picker, null, false);
        RecyclerView list = sheet.findViewById(R.id.picker_list);
        TextView pickerCount = sheet.findViewById(R.id.picker_count);
        TextView noResults = sheet.findViewById(R.id.picker_empty);
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int pickerColumns = landscape
                ? Math.max(2, Math.min(5, (getResources().getConfiguration().screenWidthDp - 32) / 176))
                : 2;
        list.setLayoutManager(new GridLayoutManager(this, pickerColumns));
        list.setItemAnimator(null);

        List<ShowItem> available = new ArrayList<>();
        for (ShowItem s : catalog.shows) {
            if (s == null || s.id == null) continue;
            if ("local".equals(s.type) || "free".equals(s.type) || "garden".equals(s.type)
                    || "collection".equals(s.type) || "movie".equals(s.type)) continue;
            if (Favorites.contains(this, s.id)) continue;
            if (!Prefs.isShowAllowed(this, s.id)) continue;
            if (!ChildAgePolicy.showVisibleToChild(this, s)) continue;
            if (Prefs.adsFreeOnly(this)) continue;
            available.add(s);
        }

        PickerAdapter pickerAdapter = new PickerAdapter(available, item -> addToCollection(item));
        list.setAdapter(pickerAdapter);
        updatePickerCount(pickerCount, noResults, available.size(), "");

        EditText search = sheet.findViewById(R.id.picker_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s == null ? "" : s.toString();
                pickerAdapter.filter(query);
                updatePickerCount(pickerCount, noResults, pickerAdapter.getItemCount(), query);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        pickerDialog = new BottomSheetDialog(this);
        pickerDialog.setContentView(sheet);
        sheet.findViewById(R.id.btn_close_picker).setOnClickListener(v -> pickerDialog.dismiss());
        pickerDialog.setOnShowListener(dialog -> {
            View bottomSheet = pickerDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                ViewGroup.LayoutParams lp = bottomSheet.getLayoutParams();
                boolean landscapeDialog = getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE;
                lp.height = (int) (getResources().getDisplayMetrics().heightPixels
                        * (landscapeDialog ? 0.9f : 0.82f));
                bottomSheet.setLayoutParams(lp);
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        pickerDialog.show();
    }

    private void updatePickerCount(TextView count, TextView emptyView, int amount, String query) {
        count.setText(getString(R.string.garden_picker_count, amount));
        boolean noItems = amount == 0;
        emptyView.setText(query == null || query.trim().isEmpty()
                ? R.string.garden_picker_empty : R.string.garden_picker_no_results);
        emptyView.setVisibility(noItems ? View.VISIBLE : View.GONE);
    }

    private void addToCollection(ShowItem show) {
        if (show == null) return;
        Favorites.Item added = Favorites.addByChild(this, show.id, "show", show.title, show.poster, show.id);
        if (added == null) return;
        Chime.bloom();
        if (pickerDialog != null) pickerDialog.dismiss();
        collectionMode = false;
        reload();
    }

    private void openItem(Favorites.Item item) {
        if (item == null) return;
        Chime.play();
        if (Favorites.BUD.equals(item.status)) {
            if (!Favorites.confirmBud(this, item.id)) {
                reload();
                return;
            }
            Chime.bloom();
            Toast.makeText(this, R.string.garden_added, Toast.LENGTH_SHORT).show();
            reload();
            return;
        }
        play(item);
    }

    private void showItemMenu(Favorites.Item item, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(Menu.NONE, 1, 1, R.string.garden_remove);
        menu.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == 1) {
                ParentGate.ask(this, () -> {
                    Favorites.remove(this, item.id);
                    Chime.soft();
                    reload();
                });
                return true;
            }
            return false;
        });
        menu.show();
    }

    private void play(Favorites.Item item) {
        String allowedId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
        boolean local = "local".equals(item.kind) || "local".equals(item.showId)
                || (item.asEpisode() != null && item.asEpisode().isLocal());
        if (!Prefs.isShowAllowed(this, allowedId) || (Prefs.adsFreeOnly(this) && !local)) {
            Toast.makeText(this, Prefs.adsFreeOnly(this) ? R.string.ads_free_blocked : R.string.whitelist_blocked,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Speaker.get(this).speak(item.title);
        if ("episode".equals(item.kind)) {
            Episode episode = item.asEpisode();
            ArrayList<Episode> list = new ArrayList<>();
            List<Episode> more = Recommend.Library.of(this, item.showId);
            if (!more.isEmpty()) list.addAll(Dedup.unique(more));
            if (list.isEmpty()) list.add(episode);
            int index = 0;
            for (int i = 0; i < list.size(); i++) {
                if (episode.id.equals(list.get(i).id)) index = i;
            }
            if (episode.isLocal() || "local".equals(item.showId)) {
                startActivity(new Intent(this, LocalPlayerActivity.class)
                        .putExtra("episodes", list).putExtra("index", index));
                return;
            }
            startActivity(new Intent(this, PlayerActivity.class)
                    .putExtra("episodes", list).putExtra("index", index).putExtra("show_id", item.showId));
            return;
        }
        startActivity(new Intent(this, EpisodesActivity.class).putExtra("show_id", allowedId));
    }

    private String cover(Favorites.Item item) {
        String showId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
        ShowItem show = catalog.byId(showId);
        return LayoutPolicy.poster(item.thumb, show == null ? "" : show.poster);
    }

    private String ageLabel(Favorites.Item item) {
        String showId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
        ShowItem show = catalog.byId(showId);
        if (show == null) return "0+";
        if (show.age >= 12) return "12+";
        return show.age >= 6 ? "6+" : "0+";
    }

    private final class GardenAdapter extends RecyclerView.Adapter<GardenAdapter.Holder> {
        private final List<Favorites.Item> data = new ArrayList<>();

        void setItems(List<Favorites.Item> items) {
            List<Favorites.Item> next = items == null
                    ? new ArrayList<>() : new ArrayList<>(items);
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override public int getOldListSize() { return data.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return sameId(data.get(oldItemPosition), next.get(newItemPosition));
                }
                @Override public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    Favorites.Item old = data.get(oldItemPosition);
                    Favorites.Item now = next.get(newItemPosition);
                    return equal(old.title, now.title) && equal(old.thumb, now.thumb)
                            && equal(old.status, now.status) && equal(old.showId, now.showId);
                }
            }, true);
            data.clear();
            data.addAll(next);
            diff.dispatchUpdatesTo(this);
        }

        private boolean sameId(Favorites.Item a, Favorites.Item b) { return equal(a.id, b.id); }
        private boolean equal(String a, String b) { return a == null ? b == null : a.equals(b); }

        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(getLayoutInflater().inflate(R.layout.item_garden_collection, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Holder h, int position) {
            Favorites.Item item = data.get(position);
            boolean suggested = Favorites.BUD.equals(item.status);
            String title = LayoutPolicy.title(item.title);
            h.name.setText(title);
            h.view.setContentDescription(title + ". " + getString(suggested
                    ? R.string.garden_add_action : R.string.garden_open_action));

            String showId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
            int completed = Math.max(0, Recommend.statsOf(GardenActivity.this, showId).completes);
            if (suggested) {
                h.status.setText(R.string.garden_suggested);
            } else if (completed > 0) {
                h.status.setText(getString(R.string.garden_progress_format, completed));
            } else {
                h.status.setText(getString(R.string.garden_in_collection, ageLabel(item)));
            }

            h.action.setText(suggested ? R.string.garden_add_action : R.string.garden_open_action);
            h.action.setTextColor(getColor(R.color.tree));
            h.action.setOnClickListener(v -> openItem(item));
            h.view.setOnClickListener(v -> openItem(item));
            h.more.setContentDescription(getString(R.string.garden_item_options) + ": " + title);
            h.more.setOnClickListener(v -> showItemMenu(item, v));

            h.poster.setImageResource(R.drawable.ic_video_placeholder);
            String url = cover(item);
            if (!url.isEmpty()) ImageLoader.get().load(h.poster, url);
        }

        @Override public int getItemCount() { return data.size(); }

        final class Holder extends RecyclerView.ViewHolder {
            final View view;
            final ImageView poster;
            final TextView name;
            final TextView status;
            final MaterialButton action;
            final View more;
            Holder(View view) {
                super(view);
                this.view = view;
                poster = view.findViewById(R.id.poster);
                name = view.findViewById(R.id.name);
                status = view.findViewById(R.id.status);
                action = view.findViewById(R.id.btn_action);
                more = view.findViewById(R.id.btn_more);
            }
        }
    }

    private interface OnPick { void pick(ShowItem item); }

    private final class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.Holder> {
        private final List<ShowItem> all;
        private final List<ShowItem> filtered = new ArrayList<>();
        private final OnPick onPick;

        PickerAdapter(List<ShowItem> all, OnPick onPick) {
            this.all = new ArrayList<>(all);
            this.filtered.addAll(all);
            this.onPick = onPick;
        }

        void filter(String query) {
            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            filtered.clear();
            for (ShowItem item : all) {
                if (q.isEmpty() || (item.title != null && item.title.toLowerCase(Locale.ROOT).contains(q))) {
                    filtered.add(item);
                }
            }
            notifyDataSetChanged();
        }

        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(getLayoutInflater().inflate(R.layout.item_garden_picker, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Holder h, int position) {
            ShowItem show = filtered.get(position);
            h.name.setText(show.title);
            h.age.setText(show.age >= 12 ? "12+" : show.age >= 6 ? "6+" : "0+");
            h.view.setContentDescription(show.title + ", " + h.age.getText().toString());
            h.poster.setImageResource(R.drawable.ic_video_placeholder);
            if (show.poster != null && !show.poster.isEmpty()) ImageLoader.get().load(h.poster, show.poster);
            h.view.setOnClickListener(v -> onPick.pick(show));
        }

        @Override public int getItemCount() { return filtered.size(); }

        final class Holder extends RecyclerView.ViewHolder {
            final View view;
            final ImageView poster;
            final TextView name;
            final TextView age;
            Holder(View view) {
                super(view);
                this.view = view;
                poster = view.findViewById(R.id.poster);
                name = view.findViewById(R.id.name);
                age = view.findViewById(R.id.age);
            }
        }
    }
}
