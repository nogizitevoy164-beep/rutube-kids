package ru.evgeniy.multiki;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Зарядка / танцевальная пауза ~60 с: TTS + анимация. Дерево растёт за движение. */
public class MoveBreakActivity extends AppCompatActivity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private MoveView scene;
    private TextView caption;
    private Button done;
    private int step;
    private boolean paused;
    private final int[] modes = {MoveView.REACH, MoveView.HOP, MoveView.TURN, MoveView.MARCH, MoveView.DANCE, MoveView.BREATH, MoveView.DONE};
    // Короткая полноценная зарядка: 45 секунд, без длинного зависания на одном упражнении.
    private final int[] seconds = {7, 8, 7, 8, 10, 5, 0};
    private final String[] lines = {
            "Тянемся к солнышку! Ручки вверх, высоко-высоко.",
            "Прыгаем как зайчик. Прыг, прыг!",
            "Покружись медленно, как листик.",
            "Шагаем на месте, коленки высоко. Раз-два, раз-два.",
            "Танцуем! Двигайся, как хочешь.",
            "Теперь тихо. Вдох носиком, выдох. Ещё раз.",
            ""
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        float d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFFE8F5E9);
        scene = new MoveView(this, null);
        root.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        caption = new TextView(this);
        caption.setTextSize(24);
        caption.setTextColor(getColor(R.color.text));
        caption.setGravity(Gravity.CENTER);
        bottom.addView(caption);
        done = new Button(this);
        done.setText(R.string.move_done);
        done.setTextSize(22);
        done.setVisibility(android.view.View.GONE);
        done.setOnClickListener(v -> finishOk());
        bottom.addView(done, new LinearLayout.LayoutParams((int) (240 * d), (int) (72 * d)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.bottomMargin = (int) (24 * d);
        root.addView(bottom, lp);
        TextView skip = new TextView(this);
        skip.setText(R.string.eye_skip_parent);
        skip.setTextSize(12);
        skip.setPadding((int) (12 * d), (int) (12 * d), (int) (12 * d), (int) (12 * d));
        skip.setOnLongClickListener(v -> { ParentGate.ask(this, this::finish); return true; });
        root.addView(skip, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
        setContentView(root);
        run();
    }

    private void run() {
        if (isFinishing() || paused) return;
        scene.setMode(modes[step]);
        if (modes[step] == MoveView.DONE) {
            String p = Praise.afterMove();
            caption.setText(p);
            Speaker.get(this).speak(p);
            done.setVisibility(android.view.View.VISIBLE);
            Favorites.recordMove(this);
            Chime.bloom();
            return;
        }
        caption.setText(lines[step]);
        Speaker.get(this).speak(lines[step]);
        main.postDelayed(() -> { if (!paused) { step++; run(); } }, seconds[step] * 1000L);
    }

    private void finishOk() { setResult(RESULT_OK); finish(); }

    @Override protected void onPause() {
        paused = true;
        main.removeCallbacksAndMessages(null);
        Speaker.get(this).stop();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (paused && !isFinishing()) {
            paused = false;
            main.postDelayed(this::run, 250);
        }
    }

    @Override protected void onDestroy() { main.removeCallbacksAndMessages(null); Speaker.get(this).stop(); super.onDestroy(); }
}
