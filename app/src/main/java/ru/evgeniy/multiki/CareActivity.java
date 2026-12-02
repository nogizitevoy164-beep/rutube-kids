package ru.evgeniy.multiki;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** После 1–2 серий: похвала за старание, эмоции, выбор из двух, задание руками. */
public class CareActivity extends AppCompatActivity {
    public static final String EXTRA_SHOW_ID = "show_id";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_RITUAL = "ritual";

    private static final int ST_EMOTION_HERO = 0, ST_EMOTION_YOU = 1, ST_PREDICT = 2, ST_CHOICE = 3, ST_CRAFT = 4;
    private int step = ST_EMOTION_HERO;
    private String showId;
    private String spoken;
    private final CameraHelper camera = new CameraHelper();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_care);
        boolean ritual = getIntent().getBooleanExtra(EXTRA_RITUAL, false);
        showId = getIntent().getStringExtra(EXTRA_SHOW_ID);
        String question = ritual ? Care.ritualLine() : Care.question(this, showId);
        String praise = Praise.afterWatch();
        String play = Crafts.task(this, showId);
        String parent = Care.parentHint(this, showId);
        TextView q = findViewById(R.id.question);
        TextView pr = findViewById(R.id.praise);
        TextView idea = findViewById(R.id.play_idea);
        TextView hint = findViewById(R.id.parent_hint);
        TextView craft = findViewById(R.id.craft_task);
        q.setText(question);
        pr.setText(praise);
        idea.setText("");
        craft.setText(play);
        hint.setText(parent);
        TextView head = findViewById(R.id.care_title);
        if (ritual) head.setText(R.string.care_ritual_title);
        else head.setText(R.string.care_title);
        View another = findViewById(R.id.btn_another);
        if (ritual) another.setVisibility(View.GONE);
        spoken = praise + " " + question;
        Speaker.get(this).speak(spoken);
        findViewById(R.id.btn_speak).setOnClickListener(v -> Speaker.get(this).speak(spoken));
        findViewById(R.id.btn_another).setOnClickListener(v -> {
            setResult(Care.RESULT_ANOTHER);
            finish();
        });
        View playBtn = findViewById(R.id.btn_play);
        playBtn.setVisibility(View.GONE);
        findViewById(R.id.btn_move).setOnClickListener(v -> startMove());
        findViewById(R.id.btn_craft).setOnClickListener(v -> showCraft());
        findViewById(R.id.btn_photo).setOnClickListener(v -> camera.shoot(this));
        findViewById(R.id.btn_ready).setOnClickListener(v -> {
            Care.rewardPause(this);
            setResult(Care.RESULT_PLAY);
            finish();
        });
        findViewById(R.id.btn_predict_ok).setOnClickListener(v -> go(ST_CHOICE));
        int[] ids = {R.id.e_joy, R.id.e_calm, R.id.e_sad, R.id.e_mad, R.id.e_wow};
        for (int id : ids) findViewById(id).setOnClickListener(v -> onEmotion());
        go(ritual ? ST_CHOICE : ST_EMOTION_HERO);
    }

    private void onEmotion() {
        Chime.soft();
        if (step == ST_EMOTION_HERO) go(ST_EMOTION_YOU);
        else go(ST_PREDICT);
    }

    private void go(int s) {
        step = s;
        boolean emo = s == ST_EMOTION_HERO || s == ST_EMOTION_YOU;
        boolean pred = s == ST_PREDICT;
        boolean ch = s == ST_CHOICE;
        boolean cr = s == ST_CRAFT;
        findViewById(R.id.emotions).setVisibility(emo ? View.VISIBLE : View.GONE);
        TextView ep = findViewById(R.id.emotion_prompt);
        ep.setVisibility(emo || pred ? View.VISIBLE : View.GONE);
        if (s == ST_EMOTION_HERO) ep.setText(R.string.emotion_hero);
        if (s == ST_EMOTION_YOU) ep.setText(R.string.emotion_you);
        if (pred) ep.setText(R.string.predict_ask);
        findViewById(R.id.btn_predict_ok).setVisibility(pred ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_move).setVisibility(ch ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_craft).setVisibility(ch ? View.VISIBLE : View.GONE);
        findViewById(R.id.craft_task).setVisibility(cr ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_photo).setVisibility(cr ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_ready).setVisibility(cr ? View.VISIBLE : View.GONE);
        if (ch) {
            spoken = getString(R.string.choice_title);
            ((TextView) findViewById(R.id.question)).setText(spoken);
        }
        if (emo) spoken = ep.getText().toString();
        if (pred) spoken = getString(R.string.predict_ask);
        if (cr) spoken = ((TextView) findViewById(R.id.craft_task)).getText().toString();
        Speaker.get(this).speak(spoken);
    }

    private void startMove() {
        Speaker.get(this).speak(Praise.afterChoice());
        startActivityForResult(new Intent(this, MoveBreakActivity.class), 88);
    }

    private void showCraft() {
        Speaker.get(this).speak(Praise.afterChoice());
        go(ST_CRAFT);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (camera.onResult(this, req, res)) {
            Chime.bloom();
            Speaker.get(this).speak(Praise.afterMake());
            return;
        }
        if (req == 88) {
            Care.rewardPause(this);
            setResult(Care.RESULT_PLAY);
            finish();
        }
    }
}
