package ru.evgeniy.multiki;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import com.google.android.material.button.MaterialButtonToggleGroup;

/** Полный белый список: все разрешённые мультики, не только 4 героя с главной. */
public class AllShowsActivity extends AppCompatActivity {
    private final List<ShowItem> items = new ArrayList<>();
    private final List<ShowItem> allItems = new ArrayList<>();
    private String selectedBand = "";

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        SunTheme.sync(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_all_shows);
        TextView title = findViewById(R.id.title);
        title.setText(R.string.more_shows);
        View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> { TapFeedback.bounce(v); finish(); });
        RecyclerView grid = findViewById(R.id.grid);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        Adapter adapter = new Adapter();
        grid.setAdapter(adapter);
        reload("");
        MaterialButtonToggleGroup categories = findViewById(R.id.category_group);
        categories.check(R.id.category_all);
        categories.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            selectedBand = checkedId == R.id.category_toddlers ? "0-2"
                    : checkedId == R.id.category_preschool ? "3-4"
                    : checkedId == R.id.category_kids ? "5-6" : "";
            reload(selectedBand);
            adapter.notifyDataSetChanged();
        });
        adapter.notifyDataSetChanged();
        Speaker.get(this).hint(getString(R.string.more_shows));
    }

    private void reload(String band) {
        items.clear();
        allItems.clear();
        Catalog c = Catalog.load(this);
        for (ShowItem s : c.shows) {
            if (s == null || s.id == null) continue;
            if (Prefs.knownEmptyShows(this).contains(s.id)) continue;
            if (s.age > c.maxAge) continue;
            allItems.add(s);
            if (band == null || band.isEmpty() || band.equals(s.ageBand)) items.add(s);
        }
    }

    class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = getLayoutInflater().inflate(R.layout.item_home_tile, parent, false);
            return new RecyclerView.ViewHolder(v) {};
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
            ShowItem s = items.get(position);
            ImageView poster = h.itemView.findViewById(R.id.poster);
            TextView name = h.itemView.findViewById(R.id.name);
            h.itemView.setContentDescription(s.title);
            name.setText(s.title);
            if (s.poster != null && !s.poster.isEmpty()) {
                poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ImageLoader.get().load(poster, s.poster);
            } else {
                poster.setImageResource(R.drawable.ic_local);
            }
            h.itemView.setOnClickListener(v -> {
                TapFeedback.bounce(v);
                Chime.play();
                startActivity(new Intent(AllShowsActivity.this, EpisodesActivity.class)
                        .putExtra("show", s.id));
            });
        }

        @Override public int getItemCount() { return items.size(); }
    }
}
