package ru.evgeniy.multiki;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Игровое избранное: дерево и домик, крупные цели, тап или перетаскивание, без обязательного текста. */
public class GardenActivity extends AppCompatActivity {
    private GardenView garden;
    private LinearLayout tray;
    private View picker;
    private RecyclerView pickerList;
    private android.widget.TextView story;
    private Catalog catalog;
    private List<Favorites.Item> trayItems = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SunTheme.sync(this);
        setContentView(R.layout.activity_garden);
        SunTheme.apply(this);
        ChildChrome.bind(this, ChildChrome.GARDEN);
        catalog = Catalog.load(this);
        garden = findViewById(R.id.garden);
        tray = findViewById(R.id.tray);
        picker = findViewById(R.id.picker);
        pickerList = findViewById(R.id.picker_list);
        story = findViewById(R.id.story_hint);
        // Подсказка объясняет состояние карты, но не должна перекрывать карточки и
        // перехватывать случайный тап по мультфильму.
        if (story != null) {
            story.setOnClickListener(v -> openStoryAction());
            story.setClickable(true);
            story.setFocusable(true);
        }
        pickerList.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        View emptyHome = findViewById(R.id.btn_empty_home);
        if (emptyHome != null) emptyHome.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            togglePicker(true);
        });
        findViewById(R.id.btn_add).setOnClickListener(v -> togglePicker(true));
        findViewById(R.id.btn_close_picker).setOnClickListener(v -> togglePicker(false));
        garden.setListener(new GardenView.Listener() {
            @Override public void onPlay(Favorites.Item item) {
                Chime.play();
                if (item != null) Speaker.get(GardenActivity.this).speak(item.title);
                play(item);
            }
            @Override public void onConfirm(Favorites.Item item) { confirm(item); }
            @Override public void onRemoveRequest(Favorites.Item item) { askRemove(item); }
            @Override public void onDrop(Favorites.Item item, String shape) {
                if (Favorites.BUD.equals(item.status)) Favorites.confirmBud(GardenActivity.this, item.id);
                Favorites.setShape(GardenActivity.this, item.id, shape);
                garden.playPlant(item.id);
                Chime.bloom();
                reload();
            }
        });
        Favorites.refreshBuds(this, catalog);
        reload();
    }

    private boolean hintSpoken;

    @Override protected void onResume() {
        super.onResume();
        SunTheme.apply(this);
        Favorites.refreshBuds(this, catalog);
        reload();
        updateStory();
        if (!hintSpoken) {
            hintSpoken = true;
            garden.postDelayed(() -> {
                if (garden.isEmpty()) Speaker.get(this).speak(getString(R.string.garden_empty_voice));
                else Speaker.get(this).speak(getString(R.string.garden_hint_voice));
            }, 500);
        }
    }

    private void reload() {
        List<Favorites.Item> all = Favorites.all(this);
        garden.setGrown(all);
        garden.setCareCount(Favorites.careCount(this));
        garden.setBuds(Favorites.buds(this));
        for (Favorites.Item it : all) {
            loadFruitCover(it);
        }
        // 1.4: подсказки-бутоны растут прямо на дереве, нижний лоток не дублирует их.
        trayItems = new ArrayList<>();
        buildTray();
        boolean emptyGarden = garden.isEmpty();
        View empty = findViewById(R.id.garden_empty);
        if (empty != null) empty.setVisibility(emptyGarden ? View.VISIBLE : View.GONE);
        View add = findViewById(R.id.btn_add);
        if (add != null) add.setVisibility(emptyGarden ? View.GONE : View.VISIBLE);
        updateStory();
    }

    private void updateStory() {
        if (story == null) return;
        StoryProgress.State s = StoryProgress.current(this);
        story.setText(s.title + "  ·  › " + s.next);
        story.setContentDescription(s.title + ". " + s.text + " Следующий шаг: " + s.next);
        story.removeCallbacks(hideStory);
        story.setVisibility(garden != null && !garden.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private final Runnable hideStory = () -> {
        if (story != null) story.setVisibility(View.GONE);
    };

    /** Одна понятная кнопка-переход вместо поиска нужного раздела ребёнком. */
    private void openStoryAction() {
        StoryProgress.State s = StoryProgress.current(this);
        Chime.play();
        if (s.chapter == 1) {
            startActivity(new Intent(this, MainActivity.class));
        } else if (s.chapter == 2 || s.chapter == 4) {
            startActivity(new Intent(this, CareActivity.class));
        } else if (s.chapter == 3) {
            startActivity(new Intent(this, RitualActivity.class));
        } else {
            List<Favorites.Item> items = Favorites.grown(this);
            if (!items.isEmpty()) play(items.get(0));
            else startActivity(new Intent(this, MainActivity.class));
        }
    }

    private void buildTray() {
        if (tray == null) return;
        tray.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int size = (int) (72 * d);
        int gap = (int) (12 * d);
        for (final Favorites.Item it : trayItems) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(gap, 0, 0, 0);
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundResource(R.drawable.bg_bud);
            iv.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d));
            iv.setFocusable(true);
            iv.setContentDescription(it.title);
            if (it.thumb != null && !it.thumb.isEmpty()) ImageLoader.get().load(iv, it.thumb);
            else iv.setImageResource(R.drawable.ic_garden);
            iv.setOnLongClickListener(v -> { askRemove(it); return true; });
            iv.setOnTouchListener(new TrayDrag(it));
            tray.addView(iv);
        }
    }

    class TrayDrag implements View.OnTouchListener {
        final Favorites.Item item;
        float downX, downY;
        boolean started;
        TrayDrag(Favorites.Item item) { this.item = item; }

        @Override public boolean onTouch(View v, android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                downX = e.getRawX(); downY = e.getRawY(); started = false;
                return true;
            }
            if (e.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                if (!started && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > 24) {
                    started = true;
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (started) {
                    int[] loc = new int[2];
                    garden.getLocationOnScreen(loc);
                    garden.previewDrag(item, e.getRawX() - loc[0], e.getRawY() - loc[1]);
                    return true;
                }
            }
            if (e.getAction() == android.view.MotionEvent.ACTION_UP || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                if (started) {
                    int[] loc = new int[2];
                    garden.getLocationOnScreen(loc);
                    float x = e.getRawX() - loc[0];
                    float y = e.getRawY() - loc[1];
                    garden.endPreview();
                    if (!garden.acceptDrop(x, y, item)) {
                        // Бросили мимо — просто подтвердим бутон.
                        confirm(item);
                    }
                    return true;
                }
                if (e.getAction() == android.view.MotionEvent.ACTION_UP) confirm(item);
                return true;
            }
            return false;
        }
    }

    private void confirm(Favorites.Item item) {
        if (item == null) return;
        Favorites.confirmBud(this, item.id);
        garden.playPlant(item.id);
        Chime.bloom();
        Speaker.get(this).speak(item.title);
        reload();
    }

    private void askRemove(Favorites.Item item) {
        if (item == null) return;
        ParentGate.ask(this, () -> {
            Favorites.remove(this, item.id);
            Chime.soft();
            reload();
        });
    }

    private void play(Favorites.Item item) {
        if (item == null) return;
        String allowedId = item.showId == null || item.showId.isEmpty() ? item.id : item.showId;
        boolean local = "local".equals(item.kind) || "local".equals(item.showId) || (item.asEpisode() != null && item.asEpisode().isLocal());
        if (!Prefs.isShowAllowed(this, allowedId) || (Prefs.adsFreeOnly(this) && !local)) {
            android.widget.Toast.makeText(this, Prefs.adsFreeOnly(this) ? R.string.ads_free_blocked : R.string.whitelist_blocked, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        Speaker.get(this).speak(item.title);
        if ("episode".equals(item.kind)) {
            Episode e = item.asEpisode();
            ArrayList<Episode> list = new ArrayList<>();
            List<Episode> more = Recommend.Library.of(this, item.showId);
            if (!more.isEmpty()) list.addAll(Dedup.unique(more));
            if (list.isEmpty()) list.add(e);
            int idx = 0;
            for (int i = 0; i < list.size(); i++) if (e.id.equals(list.get(i).id)) idx = i;
            if (e.isLocal() || "local".equals(item.showId)) {
                Intent i = new Intent(this, LocalPlayerActivity.class);
                i.putExtra("episodes", list);
                i.putExtra("index", idx);
                startActivity(i);
                return;
            }
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra("episodes", list);
            i.putExtra("index", idx);
            i.putExtra("show_id", item.showId);
            startActivity(i);
            return;
        }
        Intent i = new Intent(this, EpisodesActivity.class);
        i.putExtra("show_id", allowedId);
        startActivity(i);
    }

    private void togglePicker(boolean show) {
        picker.setVisibility(show ? View.VISIBLE : View.GONE);
        View add = findViewById(R.id.btn_add);
        if (add != null) {
            // Панель выбора перекрывает нижний край сцены: не оставляем
            // кнопку «+» просвечивать под ней и не создаём двойную цель.
            add.setVisibility(show || garden.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (!show) return;
        List<ShowItem> src = new ArrayList<>();
        for (ShowItem s : catalog.shows) {
            if (s == null) continue;
            if ("local".equals(s.type) || "free".equals(s.type)) continue;
            if (Favorites.isGrown(this, s.id)) continue;
            src.add(s);
        }
        pickerList.setAdapter(new PickerAdapter(src));
    }

    class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.H> {
        final List<ShowItem> data;
        PickerAdapter(List<ShowItem> data) { this.data = data; }
        @Override public H onCreateViewHolder(ViewGroup parent, int viewType) {
            return new H(getLayoutInflater().inflate(R.layout.item_garden_picker, parent, false));
        }
        @Override public void onBindViewHolder(H h, int position) {
            ShowItem s = data.get(position);
            ImageView iv = h.poster;
            iv.setContentDescription(s.title);
            h.name.setText(s.title);
            ImageLoader.get().load(iv, s.poster);
            iv.setOnClickListener(v -> {
                Favorites.addByChild(GardenActivity.this, s.id, "show", s.title, s.poster, s.id);
                Chime.play();
                Speaker.get(GardenActivity.this).speak(s.title);
                togglePicker(false);
                reload();
                garden.post(() -> garden.playPlant(s.id));
            });
        }
        @Override public int getItemCount() { return data.size(); }
        class H extends RecyclerView.ViewHolder {
            final ImageView poster;
            final android.widget.TextView name;
            H(View v) { super(v); poster = v.findViewById(R.id.poster); name = v.findViewById(R.id.name); }
        }
    }

    private void loadFruitCover(Favorites.Item it) {
        if (it == null) return;
        String url = it.thumb;
        if (url == null || url.isEmpty()) {
            String sid = (it.showId != null && !it.showId.isEmpty()) ? it.showId : it.id;
            ShowItem s = Catalog.load(this).byId(sid);
            if (s != null && s.poster != null && !s.poster.isEmpty()) url = s.poster;
        }
        if (url != null && !url.isEmpty()) {
            ImageLoader.get().loadBitmap(url, b -> {
                if (b != null) garden.setThumb(it.id, b);
            });
            return;
        }
        String sid = (it.showId != null && !it.showId.isEmpty()) ? it.showId : it.id;
        try (InputStream in = getAssets().open("covers/" + sid + ".jpg")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b != null) garden.setThumb(it.id, b);
        } catch (Exception ignored) {}
    }
}
