package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h914dp-xxhdpi", application = MultikiApp.class)
public class ScreenRenderTest {
    static final int W = 1080, H = 2400;
    static final File OUT = screenshotDirectory();
    static final String[] COVER_FIXTURES = {
            "mimimishki.jpg", "derevyashki.jpg", "leo_tig.jpg", "katya_ef.jpg"
    };

    private static File screenshotDirectory() {
        File dir = new File(System.getProperty("user.dir", ".")).getAbsoluteFile();
        for (int i = 0; dir != null && i < 5; i++, dir = dir.getParentFile()) {
            if (new File(dir, "app/src/main/assets/covers").isDirectory()) {
                return new File(dir, "app/build/outputs/ui-screenshots");
            }
            if (new File(dir, "src/main/assets/covers").isDirectory()) {
                return new File(dir, "build/outputs/ui-screenshots");
            }
        }
        return new File(System.getProperty("user.dir", "."), "build/outputs/ui-screenshots");
    }

    public static class Host extends androidx.appcompat.app.AppCompatActivity {
        static int themeRes = R.style.Theme_Multiki;
        static boolean forceNight;
        static Binder binder;
        interface Binder { void bind(Host a); }
        @Override protected void onCreate(Bundle b) {
            if (forceNight) {
                Configuration cfg = new Configuration(getResources().getConfiguration());
                cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
                getResources().updateConfiguration(cfg, getDisplayMetricsSafe());
                setTheme(R.style.Theme_Multiki_Night);
            } else {
                setTheme(themeRes);
            }
            super.onCreate(b);
            if (binder != null) binder.bind(this);
        }
        private android.util.DisplayMetrics getDisplayMetricsSafe() {
            return getResources().getDisplayMetrics();
        }
    }

    @Before public void setup() {
        if (!OUT.isDirectory() && !OUT.mkdirs()) {
            throw new IllegalStateException("Cannot create screenshot directory: " + OUT);
        }
        Host.themeRes = R.style.Theme_Multiki;
        Host.forceNight = false;
        Host.binder = null;
        RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
    }

    @After public void reset() {
        Host.binder = null;
    }

    @Test public void renderAllScreens() throws Exception {
        renderHome("01_home");
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-xhdpi");
        try { renderHome("01_home_land"); }
        finally { RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi"); }
        renderFolder("02_show_folder");
        renderFolderAt("02_show_folder_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderGarden(true, "03_garden");
        renderGardenAt(true, "03_garden_phone", 720, 1600, "w360dp-h800dp-xhdpi");
        renderGardenAt(true, "03_garden_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderCreations("08_empty_creations");
        renderCreationsAt("08_empty_creations_land", 1600, 720, "w800dp-h360dp-xhdpi");
        copy("08_empty_creations", "04_creations");
        renderPianoRoom("16_music_notes_phone", false, 720, 1600, "w360dp-h800dp-xhdpi");
        renderPianoRoom("17_music_sounds_phone", true, 720, 1600, "w360dp-h800dp-xhdpi");
        renderPianoRoom("18_music_sounds_land", true, 1600, 720, "w800dp-h360dp-xhdpi");
        renderPlayerNext("05_player_overlay");
        renderHlsPanel("15_hls_panel");
        renderParent("06_parent");
        renderParentAt("06_parent_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderGarden(false, "07_empty_garden");
        renderGardenAt(false, "07_empty_garden_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderOffline("09_offline");
        renderAllShows("11_all_shows");
        renderAllShowsAt("11_all_shows_phone", 720, 1600, "w360dp-h800dp-xhdpi");
        renderAllShowsAt("11_all_shows_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderParentCatalog("19_parent_catalog");
        renderParentCatalogAt("19_parent_catalog_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderFreeCatalog("20_free_catalog_phone", 720, 1600, "w360dp-h800dp-xhdpi");
        renderFreeCatalog("20_free_catalog_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderSettings("21_settings_phone", 720, 1600, "w360dp-h800dp-xhdpi");
        renderSettings("21_settings_land", 1600, 720, "w800dp-h360dp-xhdpi");
        renderSessionEnd("12_session_end");
        renderDistance("13_distance");
        renderPlayerEnd("14_player_end");
        // RMX3830 / Realme C51: 720×1600, типичный бакет 360×800 dp (xhdpi).
        renderPlayerEndAt("14_player_end_phone", 720, 1600, "w360dp-h800dp-xhdpi");
        renderPlayerEndAt("14_player_end_land", 1600, 720, "w800dp-h360dp-xhdpi");
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-night-xxhdpi")
    public void renderNightHome() throws Exception {
        Host.forceNight = true;
        Host.themeRes = R.style.Theme_Multiki_Night;
        renderHome("10_night_home");
    }

    private void renderHome(String name) throws Exception {
        if (Host.themeRes == 0) Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_main);
            ChildChrome.bind(a, ChildChrome.HOME);
            View offline = a.findViewById(R.id.offline);
            if (offline != null) offline.setVisibility(View.GONE);
            RecyclerView rv = a.findViewById(R.id.tiles);
            int spans = a.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 4 : 2;
            GridLayoutManager glm = new GridLayoutManager(a, spans);
            glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override public int getSpanSize(int p) { return p < 2 ? spans : 1; }
            });
            rv.setLayoutManager(glm);
            rv.setAdapter(new HomeAdapter(a, Arrays.asList(
                    new Row(0, "mimimishki.jpg", "Продолжить: серия 12", "Ми-ми-мишки"),
                    new Row(1, "", "Герои", ""),
                    new Row(2, "derevyashki.jpg", "Деревяшки", ""),
                    new Row(2, "leo_tig.jpg", "Лео и Тиг", ""),
                    new Row(2, "katya_ef.jpg", "Катя и Эф", ""),
                    new Row(2, "mimimishki.jpg", "Ми-ми-мишки", "")
            )));
        };
        boolean landscape = RuntimeEnvironment.getApplication().getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        snap(name, landscape ? 1600 : W, landscape ? 720 : H);
    }

    private void renderOffline(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_main);
            ChildChrome.bind(a, ChildChrome.HOME);
            View offline = a.findViewById(R.id.offline);
            View tiles = a.findViewById(R.id.tiles);
            if (offline != null) offline.setVisibility(View.VISIBLE);
            // Офлайн-сообщение не должно скрывать локальный каталог: ребёнок
            // продолжает видеть уже сохранённые карточки и может открыть их.
            if (tiles != null) tiles.setVisibility(View.VISIBLE);
            RecyclerView rv = a.findViewById(R.id.tiles);
            int spans = a.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 4 : 2;
            GridLayoutManager glm = new GridLayoutManager(a, spans);
            glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override public int getSpanSize(int position) { return position < 2 ? spans : 1; }
            });
            rv.setLayoutManager(glm);
            rv.setAdapter(new HomeAdapter(a, Arrays.asList(
                    new Row(0, "mimimishki.jpg", "Продолжить: серия 12", "Ми-ми-мишки"),
                    new Row(1, "", "Герои", ""),
                    new Row(2, "derevyashki.jpg", "Деревяшки", ""),
                    new Row(2, "leo_tig.jpg", "Лео и Тиг", ""),
                    new Row(2, "katya_ef.jpg", "Катя и Эф", ""),
                    new Row(2, "mimimishki.jpg", "Ми-ми-мишки", "")
            )));
        };
        snap(name);
    }

    private void renderFolder(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_episodes);
            TextView title = a.findViewById(R.id.title);
            if (title != null) title.setText("Ми-ми-мишки");
            View cont = a.findViewById(R.id.continue_hero);
            if (cont != null) cont.setVisibility(View.GONE);
            RecyclerView chips = a.findViewById(R.id.chips);
            chips.setVisibility(View.VISIBLE);
            chips.setLayoutManager(new LinearLayoutManager(a, LinearLayoutManager.HORIZONTAL, false));
            chips.setAdapter(new SeasonAdapter(5, 4));
            RecyclerView grid = a.findViewById(R.id.grid);
            grid.setLayoutManager(new GridLayoutManager(a, 3));
            grid.setAdapter(new EpisodeAdapter());
        };
        snap(name);
    }

    private void renderFolderAt(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            Host.themeRes = R.style.Theme_Multiki;
            Host.binder = a -> {
                a.setContentView(R.layout.activity_episodes);
                TextView title = a.findViewById(R.id.title);
                if (title != null) title.setText("Ми-ми-мишки");
                View cont = a.findViewById(R.id.continue_hero);
                if (cont != null) cont.setVisibility(View.VISIBLE);
                RecyclerView chips = a.findViewById(R.id.chips);
                chips.setVisibility(View.VISIBLE);
                chips.setLayoutManager(new LinearLayoutManager(a, LinearLayoutManager.HORIZONTAL, false));
                chips.setAdapter(new SeasonAdapter(5, 4));
                RecyclerView grid = a.findViewById(R.id.grid);
                grid.setLayoutManager(new GridLayoutManager(a, 3));
                grid.setAdapter(new EpisodeAdapter());
                View next = a.findViewById(R.id.btn_next);
                if (next != null) next.setVisibility(View.VISIBLE);
            };
            snap(name, w, h);
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderGarden(boolean fill, String name) throws Exception {
        renderGardenAt(fill, name, W, H, "w411dp-h914dp-xxhdpi");
    }

    private void renderGardenAt(boolean fill, String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_garden);
            ChildChrome.bind(a, ChildChrome.GARDEN);
            RecyclerView list = a.findViewById(R.id.garden);
            list.setLayoutManager(new LinearLayoutManager(a));
            list.setAdapter(new GardenFixtureAdapter(a, fill ? 12 : 0));
            GardenActivity.adaptLayout(a);
            View empty = a.findViewById(R.id.garden_empty);
            if (empty != null) empty.setVisibility(fill ? View.GONE : View.VISIBLE);
            View add = a.findViewById(R.id.btn_add);
            if (add != null) add.setVisibility(View.VISIBLE);
            View story = a.findViewById(R.id.story_card);
            if (story != null) story.setVisibility(GardenActivity.LayoutPolicy.storyVisible(
                    a.getResources().getConfiguration().orientation) ? View.VISIBLE : View.GONE);
            View section = a.findViewById(R.id.garden_section_title);
            if (section != null) section.setVisibility(fill ? View.VISIBLE : View.GONE);
            TextView summary = a.findViewById(R.id.garden_summary);
            if (summary != null) summary.setText(fill
                    ? "12 историй · просмотрено серий: 34"
                    : "Историй: 0 · просмотрено серий: 0");
            TextView storyTitle = a.findViewById(R.id.story_title);
            if (storyTitle != null) storyTitle.setText(fill
                    ? "Глава 2 · Тёплая история" : "Глава 1 · Первое открытие");
            TextView storyText = a.findViewById(R.id.story_next);
            if (storyText != null) storyText.setText(fill
                    ? "Можно посмотреть мультфильм, творить или отдохнуть."
                    : "Выбери мультфильм и добавь его в коллекцию.");
            View storyAction = a.findViewById(R.id.btn_story_next);
            if (storyAction instanceof com.google.android.material.button.MaterialButton) {
                ((com.google.android.material.button.MaterialButton) storyAction)
                        .setText(fill ? "Продолжить" : "Выбрать историю");
            }
        };
        try {
            snap(name, w, h);
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderCreations(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_creations);
            ChildChrome.bind(a, ChildChrome.CREATE);
            View empty = a.findViewById(R.id.empty);
            if (empty != null) empty.setVisibility(View.VISIBLE);
        };
        snap(name);
    }

    private void renderCreationsAt(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            Host.themeRes = R.style.Theme_Multiki;
            Host.binder = a -> {
                a.setContentView(R.layout.activity_creations);
                ChildChrome.bind(a, ChildChrome.CREATE);
                View empty = a.findViewById(R.id.empty);
                if (empty != null) empty.setVisibility(View.VISIBLE);
            };
            snap(name, w, h);
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderPianoRoom(String name, boolean childSounds, int w, int h,
                                 String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            PianoActivity activity = Robolectric.buildActivity(PianoActivity.class).setup().get();
            if (childSounds) activity.findViewById(R.id.mode_children).performClick();
            save(activity, name, w, h);
            activity.finish();
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderParent(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki_Parent;
        // Реальный кабинет — строки собирает ParentHubActivity
        ParentHubActivity a = Robolectric.buildActivity(ParentHubActivity.class).setup().get();
        save(a, name);
        a.finish();
    }

    private void renderParentAt(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            Host.themeRes = R.style.Theme_Multiki_Parent;
            ParentHubActivity activity = Robolectric.buildActivity(ParentHubActivity.class).setup().get();
            save(activity, name, w, h);
            activity.finish();
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderPlayerNext(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki_Player;
        Host.binder = a -> {
            FrameLayout root = new FrameLayout(a);
            root.setBackgroundColor(Color.parseColor("#0B0A10"));
            View close = LayoutInflater.from(a).inflate(R.layout.view_next_episode, root, false);
            close.setVisibility(View.VISIBLE);
            ImageView thumb = close.findViewById(R.id.next_thumb);
            if (thumb != null) bindCover(thumb, "mimimishki.jpg");
            TextView t = close.findViewById(R.id.next_title);
            if (t != null) t.setText("Следующая: серия 2");
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = android.view.Gravity.BOTTOM;
            root.addView(close, lp);
            a.setContentView(root);
        };
        snap(name);
    }

    private void renderHlsPanel(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki_Player;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_player);
            View panel = a.findViewById(R.id.side_panel);
            if (panel != null) panel.setVisibility(View.VISIBLE);
            View action = a.findViewById(R.id.btn_open_hls);
            if (action != null) action.setVisibility(View.VISIBLE);
        };
        snap(name);
    }

    private void renderAllShows(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_all_shows);
            TextView title = a.findViewById(R.id.title);
            if (title != null) title.setText(R.string.more_shows);
            RecyclerView grid = a.findViewById(R.id.grid);
            grid.setLayoutManager(new GridLayoutManager(a, 2));
            grid.setAdapter(new HomeAdapter(a, Arrays.asList(
                    new Row(2, "derevyashki.jpg", "Деревяшки", ""),
                    new Row(2, "leo_tig.jpg", "Лео и Тиг", ""),
                    new Row(2, "katya_ef.jpg", "Катя и Эф", ""),
                    new Row(2, "mimimishki.jpg", "Ми-ми-мишки", ""),
                    new Row(2, "chetvero_kube.jpg", "Четверо в Кубе", ""),
                    new Row(2, "shmyak.jpg", "Шмяк", "")
            )));
        };
        snap(name);
    }

    private void renderAllShowsAt(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            Host.themeRes = R.style.Theme_Multiki;
            Host.binder = a -> {
                a.setContentView(R.layout.activity_all_shows);
                TextView title = a.findViewById(R.id.title);
                if (title != null) title.setText(R.string.more_shows);
                RecyclerView grid = a.findViewById(R.id.grid);
                grid.setLayoutManager(new GridLayoutManager(a, 2));
                grid.setAdapter(new HomeAdapter(a, Arrays.asList(
                        new Row(2, "derevyashki.jpg", "Деревяшки", ""),
                        new Row(2, "leo_tig.jpg", "Лео и Тиг", ""),
                        new Row(2, "katya_ef.jpg", "Катя и Эф", ""),
                        new Row(2, "mimimishki.jpg", "Ми-ми-мишки", ""),
                        new Row(2, "chetvero_kube.jpg", "Четверо в Кубе", ""),
                        new Row(2, "shmyak.jpg", "Шмяк", "")
                )));
            };
            snap(name, w, h);
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderSessionEnd(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki;
        Host.binder = a -> a.setContentView(R.layout.activity_session_end);
        snap(name);
    }

    private void renderDistance(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki_Parent;
        DistanceSettingsActivity a = Robolectric.buildActivity(DistanceSettingsActivity.class).setup().get();
        save(a, name);
        a.finish();
    }

    private void renderParentCatalog(String name) throws Exception {
        Host.themeRes = R.style.Theme_Multiki_Parent;
        ParentCatalogActivity activity = Robolectric.buildActivity(ParentCatalogActivity.class)
                .setup().get();
        save(activity, name);
        activity.finish();
    }

    private void renderParentCatalogAt(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            Host.themeRes = R.style.Theme_Multiki_Parent;
            ParentCatalogActivity activity = Robolectric.buildActivity(ParentCatalogActivity.class).setup().get();
            save(activity, name, w, h);
            activity.finish();
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderFreeCatalog(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            FreeCatalogActivity activity = Robolectric.buildActivity(FreeCatalogActivity.class)
                    .setup().get();
            save(activity, name, w, h);
            activity.finish();
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderSettings(String name, int w, int h, String qualifiers) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        try {
            SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class)
                    .setup().get();
            save(activity, name, w, h);
            activity.finish();
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void renderPlayerEnd(String name) throws Exception {
        renderPlayerEndAt(name, W, H, null);
    }

    private void renderPlayerEndAt(String name, int w, int h, String qualifiers) throws Exception {
        if (qualifiers != null) RuntimeEnvironment.setQualifiers(qualifiers);
        Host.themeRes = R.style.Theme_Multiki_Player;
        Host.binder = a -> {
            a.setContentView(R.layout.activity_player);
            View end = a.findViewById(R.id.end_actions);
            if (end != null) end.setVisibility(View.VISIBLE);
            View rest = a.findViewById(R.id.rest);
            if (rest != null) rest.setVisibility(View.GONE);
            View next = a.findViewById(R.id.btn_next);
            if (next != null) next.setVisibility(View.VISIBLE);
        };
        try {
            snap(name, w, h);
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h914dp-xxhdpi");
        }
    }

    private void snap(String name) throws Exception {
        snap(name, W, H);
    }

    private void snap(String name, int w, int h) throws Exception {
        Host a = Robolectric.buildActivity(Host.class).setup().get();
        save(a, name, w, h);
        a.finish();
    }

    private void save(Activity a, String name) throws Exception {
        save(a, name, W, H);
    }

    private void save(Activity a, String name, int w, int h) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        layoutDeep(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        if (!OUT.isDirectory() && !OUT.mkdirs()) {
            throw new IllegalStateException("Cannot create screenshot directory: " + OUT);
        }
        File f = new File(OUT, name + ".png");
        try (FileOutputStream out = new FileOutputStream(f)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        bmp.recycle();
        if (f.length() < 1000) throw new AssertionError("empty shot " + name + " size " + f.length());
    }

    private static void layoutDeep(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) layoutDeep(g.getChildAt(i));
        }
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, v.getMeasuredWidth()), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Math.max(1, v.getMeasuredHeight()), View.MeasureSpec.EXACTLY));
        v.layout(v.getLeft(), v.getTop(), v.getRight(), v.getBottom());
    }

    private static void bindCover(ImageView iv, String file) {
        try (InputStream input = iv.getContext().getAssets().open("covers/" + file)) {
            Bitmap bitmap = BitmapFactory.decodeStream(input);
            if (bitmap == null) throw new AssertionError("Invalid screenshot cover: " + file);
            iv.setImageBitmap(bitmap);
        } catch (Exception e) {
            throw new AssertionError("Missing screenshot cover in app assets: " + file, e);
        }
    }

    static class Row {
        final int type; final String cover; final String a; final String b;
        Row(int type, String cover, String a, String b) { this.type = type; this.cover = cover; this.a = a; this.b = b; }
    }

    static class HomeAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final Activity a; final List<Row> rows;
        HomeAdapter(Activity a, List<Row> rows) { this.a = a; this.rows = rows; }
        @Override public int getItemViewType(int p) { return rows.get(p).type; }
        @Override public int getItemCount() { return rows.size(); }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int t) {
            int res = t == 0 ? R.layout.item_home_hero : t == 1 ? R.layout.item_home_section
                    : t == 3 ? R.layout.item_home_more : R.layout.item_home_tile;
            return new RecyclerView.ViewHolder(LayoutInflater.from(p.getContext()).inflate(res, p, false)) {};
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            Row r = rows.get(p);
            if (r.type == 0) {
                TextView lab = h.itemView.findViewById(R.id.hero_label);
                TextView title = h.itemView.findViewById(R.id.hero_title);
                if (lab != null) lab.setText(r.a);
                if (title != null) title.setText(r.b);
                ImageView poster = h.itemView.findViewById(R.id.play_poster);
                if (poster != null) bindCover(poster, r.cover);
            } else if (r.type == 1) {
                TextView t = h.itemView instanceof TextView ? (TextView) h.itemView : null;
                if (t != null) t.setText(r.a);
            } else if (r.type == 3) {
                // подпись уже в разметке
            } else {
                TextView t = h.itemView.findViewById(R.id.name);
                if (t != null) t.setText(r.a);
                ImageView poster = h.itemView.findViewById(R.id.poster);
                if (poster != null) bindCover(poster, r.cover);
            }
        }
    }

    static class SeasonAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final int n, sel;
        SeasonAdapter(int n, int sel) { this.n = n; this.sel = sel; }
        @Override public int getItemCount() { return n; }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int t) {
            return new RecyclerView.ViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_season, p, false)) {};
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            TextView chip = h.itemView.findViewById(R.id.chip);
            TextView sub = h.itemView.findViewById(R.id.chip_sub);
            if (chip != null) chip.setText(String.valueOf(p + 1));
            if (sub != null) sub.setText("сезон");
            boolean on = p == sel;
            h.itemView.setSelected(on);
            if (chip != null) chip.setTextColor(h.itemView.getResources().getColor(on ? R.color.text_light : R.color.text));
            if (sub != null) sub.setTextColor(h.itemView.getResources().getColor(on ? R.color.text_light : R.color.muted));
        }
    }

    static class EpisodeAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemCount() { return 12; }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int t) {
            return new RecyclerView.ViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_episode, p, false)) {};
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            TextView num = h.itemView.findViewById(R.id.ep_num);
            if (num != null) { num.setText(String.valueOf(p + 1)); num.setVisibility(View.VISIBLE); }
            TextView title = h.itemView.findViewById(R.id.name);
            if (title != null) title.setText("Ми-ми-мишки, серия " + (p + 1) + ".");
            View collection = h.itemView.findViewById(R.id.btn_fav);
            if (collection != null) collection.setVisibility(View.VISIBLE);
            ImageView thumb = h.itemView.findViewById(R.id.thumb);
            if (thumb != null) bindCover(thumb, "mimimishki.jpg");
        }
    }

    static class GardenFixtureAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final Activity activity;
        final int count;
        GardenFixtureAdapter(Activity activity, int count) { this.activity = activity; this.count = count; }
        @Override public int getItemCount() { return count; }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
            return new RecyclerView.ViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_garden_collection, parent, false)) {};
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            TextView name = holder.itemView.findViewById(R.id.name);
            TextView status = holder.itemView.findViewById(R.id.status);
            TextView action = holder.itemView.findViewById(R.id.btn_action);
            ImageView poster = holder.itemView.findViewById(R.id.poster);
            if (name != null) name.setText(new String[]{"Ми-ми-мишки", "Деревяшки", "Лео и Тиг", "Катя и Эф"}[position % 4]);
            if (status != null) status.setText(position % 3 == 0 ? "Просмотрено серий: 4" : "В коллекции · 0+");
            if (action != null) {
                action.setText(R.string.garden_open_action);
                action.setTextColor(activity.getColor(R.color.tree));
            }
            if (poster != null) bindCover(poster, COVER_FIXTURES[position % COVER_FIXTURES.length]);
        }
    }

    private static void copy(String from, String to) throws Exception {
        java.nio.file.Files.copy(new File(OUT, from + ".png").toPath(), new File(OUT, to + ".png").toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
}
