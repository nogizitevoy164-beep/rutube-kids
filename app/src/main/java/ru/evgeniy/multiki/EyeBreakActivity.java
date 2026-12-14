package ru.evgeniy.multiki;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.OnBackPressedCallback;

/**
 * Разминка для глаз 30–60 с. Это не медицинская рекомендация и не лечение.
 * Источники интервала и «взгляда вдаль» — правило 20-20-20 и гигиенические нормы;
 * упражнения с бабочкой и ладошками сделаны как игровая пауза, а не как назначенная гимнастика врача.
 */
public class EyeBreakActivity extends AppCompatActivity {
    public static final String EXTRA_AUTO = "auto";

    private final Handler main = new Handler(Looper.getMainLooper());
    private EyeBreakView scene;
    private TextView caption;
    private Button done;
    private int step;
    private final int[] phases = {
            EyeBreakView.FAR, EyeBreakView.CIRCLE, EyeBreakView.EIGHT,
            EyeBreakView.BLINK, EyeBreakView.PALM, EyeBreakView.DONE
    };
    // Секунды фаз: вдаль, круг, восьмёрка, моргание, ладошки. Итого ~50 с.
    private final int[] seconds = {8, 12, 12, 8, 10, 0};
    private final String[] lines = {
            "Посмотри вдаль. Найди дерево, окно или стену далеко-далеко. Голову не верти, только глазки.",
            "Следи глазками за бабочкой. Она летит по кругу.",
            "А теперь бабочка рисует восьмёрку. Следи за ней глазками.",
            "Поморгай быстро-быстро, как я.",
            "Закрой глазки ладошками и посиди тихо.",
            "Ты постарался! Можно смотреть дальше."
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                // Назад во время разминки — только через родителя.
                ParentGate.ask(EyeBreakActivity.this, EyeBreakActivity.this::finishOk);
            }
        });
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_eye_break);
        scene = findViewById(R.id.scene);
        ImageView poster = findViewById(R.id.poster_backdrop);
        String thumb = getIntent().getStringExtra("eye_thumb");
        if (poster != null && thumb != null && !thumb.isEmpty()) ImageLoader.get().load(poster, thumb);
        caption = findViewById(R.id.caption);
        done = findViewById(R.id.btn_done);
        done.setVisibility(View.GONE);
        done.setOnClickListener(v -> finishOk());
        View skip = findViewById(R.id.btn_skip);
        skip.setOnLongClickListener(v -> {
            ParentGate.ask(this, this::finishOk);
            return true;
        });
        skip.setOnClickListener(v -> ParentGate.ask(this, this::finishOk));
        WatchTimer.get(this).setPlaying(false);
        go(0);
    }

    private void go(int i) {
        step = i;
        if (i >= phases.length) { finishOk(); return; }
        int phase = phases[i];
        scene.setPhase(phase);
        caption.setText(i == phases.length - 1 ? lines[i] : "");
        // Для дошкольников текст не обязателен: озвучка несёт инструкцию.
        if (i == phases.length - 1) {
            caption.setVisibility(View.VISIBLE);
            done.setVisibility(View.VISIBLE);
        } else {
            caption.setVisibility(View.GONE);
            done.setVisibility(View.GONE);
        }
        Speaker.get(this).speak(lines[i]);
        main.removeCallbacksAndMessages(null);
        if (phase == EyeBreakView.DONE) return;
        main.postDelayed(() -> go(i + 1), seconds[i] * 1000L);
    }

    private void finishOk() {
        main.removeCallbacksAndMessages(null);
        Care.rewardPause(this);
        WatchTimer.get(this).resetEyeBreak();
        setResult(RESULT_OK);
        finish();
    }

    @Override protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
