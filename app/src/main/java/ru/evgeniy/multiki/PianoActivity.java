package ru.evgeniy.multiki;

import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/** Детская музыкальная комната: ноты и безопасные синтезированные эффекты. */
public class PianoActivity extends AppCompatActivity {
    private static final int MIN_KEY_CELL_DP = 76;
    private static final String STATE_CHILD_SOUNDS = "piano.child_sounds";
    private int keyHeightDp = 106;
    private KidSoundEngine sound;
    private TextView status;
    private GridLayout pianoKeys;
    private LinearLayout childKeys;
    private GridLayout childAnimalKeys;
    private GridLayout childEffectKeys;
    private MaterialButton pianoMode;
    private MaterialButton childMode;
    private boolean childSounds;
    private int keyColumns;
    private int effectColumns;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        SunTheme.sync(this);
        setContentView(R.layout.activity_piano);
        SunTheme.apply(this);
        ChildChrome.bind(this, ChildChrome.CREATE);
        sound = new KidSoundEngine(this);
        status = findViewById(R.id.piano_status);
        pianoKeys = findViewById(R.id.piano_keys);
        childKeys = findViewById(R.id.child_keys);
        childAnimalKeys = findViewById(R.id.child_animal_keys);
        childEffectKeys = findViewById(R.id.child_effect_keys);
        pianoMode = findViewById(R.id.mode_piano);
        childMode = findViewById(R.id.mode_children);

        findViewById(R.id.btn_piano_back).setOnClickListener(v -> finish());
        pianoMode.setOnClickListener(v -> setChildSounds(false));
        childMode.setOnClickListener(v -> setChildSounds(true));
        configureModes();
        configureKeyGrids();
        buildPianoKeys();
        buildChildKeys();
        setChildSounds(state != null && state.getBoolean(STATE_CHILD_SOUNDS, false));
    }

    private void configureModes() {
        pianoMode.setText("Ноты");
        pianoMode.setContentDescription("Режим музыкальных нот");
        pianoMode.setIconResource(R.drawable.ic_music_note);
        pianoMode.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        pianoMode.setIconSize(dp(22));
        pianoMode.setIconPadding(dp(6));
        pianoMode.setIconTint(null);

        childMode.setText(R.string.piano_children_mode_short);
        childMode.setContentDescription("Режим детских звуков: животные и эффекты");
        childMode.setIconResource(R.drawable.ic_paw_print);
        childMode.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        childMode.setIconSize(dp(22));
        childMode.setIconPadding(dp(6));
        childMode.setIconTint(null);
    }

    private void configureKeyGrids() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int heightDp = getResources().getConfiguration().screenHeightDp;
        if (widthDp <= 0) {
            widthDp = Math.round(getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density);
        }
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        boolean compactHeight = heightDp > 0 && heightDp <= 480;
        // Portrait phones always keep four comfortable columns. In landscape,
        // account for the fixed control rail so the keys use the actual free area.
        int contentWidthDp = landscape
                ? Math.max(1, widthDp - (compactHeight ? 160 : 240))
                : Math.max(1, widthDp - 32);
        int maxColumns = landscape ? 6 : (widthDp >= 600 ? 5 : 4);
        keyColumns = Math.max(3, Math.min(maxColumns,
                contentWidthDp / (landscape ? (compactHeight ? 50 : 72) : MIN_KEY_CELL_DP)));
        if (landscape && compactHeight) {
            keyColumns = contentWidthDp >= 300 ? 6 : (contentWidthDp >= 190 ? 4 : 3);
        }
        if (compactHeight) {
            // On a short screen the instrument gets the space; instructions
            // remain implicit in the two clearly labelled modes and the header.
            if (!landscape) {
                findViewById(R.id.piano_intro_card).setVisibility(View.GONE);
                findViewById(R.id.piano_keyboard_hint).setVisibility(View.GONE);
            }
            View bottomNav = findViewById(R.id.bottom_nav);
            if (bottomNav != null) {
                bottomNav.setVisibility(View.GONE);
                LinearLayout.LayoutParams navParams =
                        (LinearLayout.LayoutParams) bottomNav.getLayoutParams();
                navParams.width = 0;
                bottomNav.setLayoutParams(navParams);
            }
        }
        keyHeightDp = compactHeight
                ? (landscape ? (keyColumns >= 6 ? 80 : (keyColumns == 4 ? 60 : 52)) : 94)
                : 106;
        effectColumns = Math.min(keyColumns, 4);
        pianoKeys.setColumnCount(keyColumns);
        childAnimalKeys.setColumnCount(keyColumns);
        childEffectKeys.setColumnCount(effectColumns);
        pianoKeys.setRowCount((PianoModel.NOTE_NAMES.length + keyColumns - 1) / keyColumns);
        childAnimalKeys.setRowCount((8 + keyColumns - 1) / keyColumns);
        childEffectKeys.setRowCount((4 + effectColumns - 1) / effectColumns);
    }

    private void buildPianoKeys() {
        for (int i = 0; i < PianoModel.NOTE_NAMES.length; i++) {
            final int index = i;
            View key = keyTile(PianoModel.NOTE_SHORT[i], PianoModel.NOTE_LATIN[i],
                    R.drawable.ic_music_note, noteColor(i), false,
                    PianoModel.noteAccessibleLabel(i));
            key.setOnClickListener(v -> playNote(index, key));
            pianoKeys.addView(key, keyParams(i, keyColumns));
        }
    }

    private void buildChildKeys() {
        for (int i = 0; i < 8; i++) {
            final int index = i;
            View key = keyTile(PianoModel.childDisplayLabel(i), animalSoundHint(i),
                    animalIcon(i), effectColor(i), true,
                    PianoModel.soundAccessibleLabel(i));
            key.setOnClickListener(v -> playChild(index, key));
            childAnimalKeys.addView(key, keyParams(i, keyColumns));
        }
        for (int i = 8; i < PianoModel.CHILD_SOUND_NAMES.length; i++) {
            final int index = i;
            View key = keyTile(PianoModel.childDisplayLabel(i), animalSoundHint(i),
                    effectIcon(i - 8), effectColor(i), true,
                    PianoModel.soundAccessibleLabel(i));
            key.setOnClickListener(v -> playChild(index, key));
            childEffectKeys.addView(key, keyParams(i - 8, effectColumns));
        }
    }

    private View keyTile(String label, String subtitle, int iconRes, int color,
                         boolean effects, String description) {
        boolean compactLandscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE
                && getResources().getConfiguration().screenHeightDp <= 480;
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        int compactPadding = compactLandscape && keyColumns < 6 ? 2 : 4;
        tile.setPadding(dp(4), dp(compactLandscape ? compactPadding : 7), dp(4),
                dp(compactLandscape ? compactPadding : 6));
        tile.setBackground(tileBackground(color));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setContentDescription(description);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setTag(iconRes);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // The illustration is the main cue for children. Give it a complete,
        // readable badge on both orientations while preserving room for labels.
        int iconSize = compactLandscape ? 34 : 44;
        int iconInset = compactLandscape ? 1 : 3;
        icon.setBackgroundResource(R.drawable.bg_music_icon);
        icon.setPadding(dp(iconInset), dp(iconInset), dp(iconInset), dp(iconInset));
        icon.setElevation(dp(1));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(iconSize), dp(iconSize));
        iconParams.bottomMargin = dp(3);
        tile.addView(icon, iconParams);

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(Color.WHITE);
        title.setTextSize(compactLandscape ? 12 : (effects ? 12 : 14));
        title.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(
                this, R.font.nunito_extrabold));
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        title.setIncludeFontPadding(false);
        tile.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView detail = new TextView(this);
        detail.setText(subtitle);
        detail.setTextColor(0xFFF9F7F1);
        detail.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(
                this, R.font.nunito_semibold));
        detail.setTextSize(10);
        detail.setGravity(Gravity.CENTER);
        detail.setMaxLines(1);
        detail.setIncludeFontPadding(false);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(2);
        tile.addView(detail, detailParams);
        return tile;
    }

    private GradientDrawable tileBackground(int color) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(16));
        background.setStroke(dp(1), darken(color));
        return background;
    }

    private String animalSoundHint(int index) {
        return PianoModel.childSoundHint(index);
    }
    private GridLayout.LayoutParams keyParams(int index, int columns) {
        boolean compactLandscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE
                && getResources().getConfiguration().screenHeightDp <= 480;
        int gap = dp(compactLandscape ? 1 : 4);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(index / columns, compactLandscape ? 1f : 0f),
                GridLayout.spec(index % columns, 1f));
        lp.width = 0;
        lp.height = compactLandscape ? 0 : dp(keyHeightDp);
        lp.setMargins(gap, gap, gap, gap);
        return lp;
    }

    private void playNote(int index, View key) {
        TapFeedback.bounce(key);
        sound.playNote(index);
        status.setText(getString(R.string.piano_playing_note, PianoModel.noteLabel(index)));
    }

    private void playChild(int index, View key) {
        TapFeedback.bounce(key);
        sound.playChildSound(index);
        status.setText(getString(R.string.piano_playing_sound, PianoModel.childDisplayLabel(index)));
    }

    private void setChildSounds(boolean enabled) {
        childSounds = enabled;
        pianoKeys.setVisibility(enabled ? View.GONE : View.VISIBLE);
        childKeys.setVisibility(enabled ? View.VISIBLE : View.GONE);
        pianoMode.setSelected(!enabled);
        childMode.setSelected(enabled);
        pianoMode.setBackgroundTintList(ColorStateList.valueOf(enabled ? getColor(R.color.card) : getColor(R.color.make)));
        childMode.setBackgroundTintList(ColorStateList.valueOf(enabled ? getColor(R.color.make) : getColor(R.color.card)));
        pianoMode.setTextColor(enabled ? getColor(R.color.text) : Color.WHITE);
        childMode.setTextColor(enabled ? Color.WHITE : getColor(R.color.text));
        pianoMode.setIconTint(ColorStateList.valueOf(enabled ? getColor(R.color.muted) : Color.WHITE));
        childMode.setIconTint(ColorStateList.valueOf(enabled ? Color.WHITE : getColor(R.color.muted)));
        status.setText(enabled ? R.string.piano_children_hint : R.string.piano_note_hint);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            String keys = "asdfghjklzxc";
            int index = keys.indexOf(Character.toLowerCase((char) event.getUnicodeChar()));
            if (index >= 0) {
                if (childSounds) {
                    View key = index < 8 ? childAnimalKeys.getChildAt(index)
                            : childEffectKeys.getChildAt(index - 8);
                    playChild(index, key);
                }
                else playNote(index, pianoKeys.getChildAt(index));
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override protected void onStop() {
        if (sound != null) sound.stop();
        super.onStop();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean(STATE_CHILD_SOUNDS, childSounds);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onDestroy() {
        if (sound != null) sound.close();
        super.onDestroy();
    }

    private int noteColor(int index) {
        int[] colors = {0xFF4F83CC, 0xFF5D9BD8, 0xFF45A77A, 0xFF5EAF86,
                0xFFE59B3D, 0xFFE47755, 0xFFB36DC6, 0xFF8A76C7};
        return colors[index % colors.length];
    }

    private int animalIcon(int index) {
        int[] icons = {R.drawable.ic_animal_cat, R.drawable.ic_animal_dog,
                R.drawable.ic_animal_frog, R.drawable.ic_animal_bird,
                R.drawable.ic_animal_cow, R.drawable.ic_animal_pig,
                R.drawable.ic_animal_lion, R.drawable.ic_animal_elephant};
        return icons[index];
    }

    private int effectIcon(int index) {
        int[] icons = {R.drawable.ic_sound_bell, R.drawable.ic_sound_drum,
                R.drawable.ic_sound_bubbles, R.drawable.ic_sound_rocket};
        return icons[index];
    }

    private int effectColor(int index) {
        int[] colors = {0xFFEA6A84, 0xFFE99B45, 0xFF55AA8B, 0xFF5BA9D9,
                0xFFD58A58, 0xFFE17A9B, 0xFF9A72C3, 0xFF6D96B8};
        return colors[index % colors.length];
    }

    private int darken(int color) {
        return Color.rgb((int) (Color.red(color) * .78), (int) (Color.green(color) * .78),
                (int) (Color.blue(color) * .78));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
