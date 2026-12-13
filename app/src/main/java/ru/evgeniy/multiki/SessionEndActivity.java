package ru.evgeniy.multiki;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

/** После последней серии сеанса: сад, разминка глаз или «пойти играть». */
public class SessionEndActivity extends AppCompatActivity {
    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        SunTheme.sync(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_session_end);
        ImageView sun = findViewById(R.id.sun);
        if (sun != null) sun.setImageResource(R.drawable.ic_reward_sun);
        TextView title = findViewById(R.id.title);
        TextView text = findViewById(R.id.text);
        StoryProgress.State story = StoryProgress.current(this);
        title.setText(story.title);
        text.setText(story.text + "\n\n" + Praise.afterWatch());
        findViewById(R.id.btn_garden).setOnClickListener(v -> {
            Chime.play();
            startActivity(new Intent(this, GardenActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });
        findViewById(R.id.btn_eyes).setOnClickListener(v -> {
            Chime.play();
            startActivity(new Intent(this, EyeBreakActivity.class));
            finish();
        });
        findViewById(R.id.btn_play).setOnClickListener(v -> {
            Chime.play();
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
        Speaker.get(this).hint(text.getText().toString());
    }
}
