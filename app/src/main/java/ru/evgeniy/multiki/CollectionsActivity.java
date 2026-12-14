package ru.evgeniy.multiki;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Обучающие подборки только из белого списка и законного бесплатного каталога.
 * ПДД в белом списке нет — раздел честно пустой, чужие ролики не подставляем.
 */
public class CollectionsActivity extends AppCompatActivity {
    public static final String EXTRA_TOPIC = "topic";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_collections);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        String topic = getIntent().getStringExtra(EXTRA_TOPIC);
        if (topic == null) topic = "colors";
        TextView title = findViewById(R.id.title);
        TextView empty = findViewById(R.id.empty);
        title.setText(label(topic));
        Catalog catalog = Catalog.load(this);
        List<ShowItem> items = new ArrayList<>(
                ChildAgePolicy.visibleShows(this, catalog.byTopic(topic)));
        // Законные бесплатные — только если в карточке явно указана та же тема. Сейчас не размечены: не выдумываем.
        if (items.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            if ("traffic".equals(topic) || "pdd".equals(topic)) {
                empty.setText(R.string.collection_pdd_empty);
            } else {
                empty.setText(R.string.collection_empty);
            }
        } else {
            empty.setVisibility(View.GONE);
        }
        RecyclerView list = findViewById(R.id.list);
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
            int widthDp = getResources().getConfiguration().screenWidthDp;
            int columns = Math.max(2, Math.min(4, Math.max(1, widthDp - 260) / 170));
            list.setLayoutManager(new GridLayoutManager(this, columns));
        } else {
            list.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        }
        final String t = topic;
        list.setAdapter(new RecyclerView.Adapter<VH>() {
            @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                return new VH(getLayoutInflater().inflate(R.layout.item_card_show, parent, false));
            }
            @Override public void onBindViewHolder(@NonNull VH h, int position) {
                ShowItem s = items.get(position);
                h.name.setText(s.title);
                ImageLoader.get().load(h.poster, s.poster);
                if (h.progress != null) h.progress.setVisibility(View.GONE);
                if (h.fav != null) h.fav.setVisibility(View.GONE);
                h.itemView.setFocusable(true);
                h.itemView.setOnClickListener(v -> {
                    Speaker.get(CollectionsActivity.this).speak(s.title);
                    Intent i = new Intent(CollectionsActivity.this, EpisodesActivity.class);
                    i.putExtra("show_id", s.id);
                    startActivity(i);
                });
            }
            @Override public int getItemCount() { return items.size(); }
        });
        Speaker.get(this).speak(label(topic));
    }

    static String label(String topic) {
        if ("colors".equals(topic)) return "Цвета";
        if ("count".equals(topic)) return "Счёт";
        if ("letters".equals(topic)) return "Буквы";
        if ("traffic".equals(topic) || "pdd".equals(topic)) return "ПДД";
        return "Подборка";
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView poster;
        final TextView name;
        final ProgressBar progress;
        final View fav;
        VH(View v) {
            super(v);
            poster = v.findViewById(R.id.poster);
            name = v.findViewById(R.id.name);
            progress = v.findViewById(R.id.progress);
            fav = v.findViewById(R.id.btn_fav);
        }
    }
}
