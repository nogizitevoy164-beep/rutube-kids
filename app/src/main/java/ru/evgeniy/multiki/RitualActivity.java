package ru.evgeniy.multiki;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;

/** Утром «Что сегодня создадим?», вечером «Что у тебя сегодня получилось?». */
public class RitualActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        float d = getResources().getDisplayMetrics().density;
        boolean evening = isEvening();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(getColor(R.color.bg));
        int p = (int) (24 * d);
        root.setPadding(p, p, p, p);
        TextView title = new TextView(this);
        title.setText(evening ? R.string.ritual_evening : R.string.ritual_morning);
        title.setTextSize(28);
        title.setTextColor(getColor(R.color.text));
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView body = new TextView(this);
        String line;
        if (evening) {
            int made = Favorites.todayCount(this, "made");
            int moved = Favorites.todayCount(this, "moved");
            line = Praise.evening()
                    + (made > 0 ? " Сегодня есть фото творений: " + made + "." : " Сегодня можно вспомнить, что ты делал руками.")
                    + (moved > 0 ? " Ты двигался. Это старание." : "");
        } else {
            line = Crafts.morningChoice() + " " + Crafts.task(this, null);
        }
        body.setText(line);
        body.setTextSize(22);
        body.setTextColor(getColor(R.color.text));
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, (int) (16 * d), 0, (int) (16 * d));
        root.addView(body);
        Speaker.get(this).speak(title.getText() + ". " + line);
        if (!evening) {
            Button move = new Button(this);
            move.setText(R.string.choice_move);
            move.setTextSize(20);
            move.setOnClickListener(v -> startActivity(new Intent(this, MoveBreakActivity.class)));
            root.addView(move, new LinearLayout.LayoutParams(-1, (int) (72 * d)));
            Button craft = new Button(this);
            craft.setText(R.string.choice_craft);
            craft.setTextSize(20);
            craft.setOnClickListener(v -> startActivity(new Intent(this, CreationsActivity.class)));
            root.addView(craft, new LinearLayout.LayoutParams(-1, (int) (72 * d)));
        } else {
            Button gal = new Button(this);
            gal.setText(R.string.creations_title);
            gal.setTextSize(20);
            gal.setOnClickListener(v -> startActivity(new Intent(this, CreationsActivity.class)));
            root.addView(gal, new LinearLayout.LayoutParams(-1, (int) (72 * d)));
        }
        Button close = new Button(this);
        close.setText(R.string.care_ready);
        close.setTextSize(20);
        close.setOnClickListener(v -> finish());
        root.addView(close, new LinearLayout.LayoutParams(-1, (int) (72 * d)));
        setContentView(root);
    }

    static boolean isEvening() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= 16 || h < 4;
    }
}
