package ru.evgeniy.multiki;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Галерея творений: большая кнопка фото без задачки, удаление только взрослым. */
public class CreationsActivity extends AppCompatActivity {
    private static final int LANDSCAPE_NAV_RAIL_DP = 80;
    private static final int LANDSCAPE_ACTION_PANEL_DP = 220;
    private static final int PHOTO_CELL_MIN_WIDTH_DP = 170;
    private static final int MAX_LANDSCAPE_COLUMNS = 5;
    private final CameraHelper camera = new CameraHelper();
    private List<File> files = new ArrayList<>();
    private RecyclerView grid;
    private View empty;
    private android.widget.TextView creationCount;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SunTheme.sync(this);
        setContentView(R.layout.activity_creations);
        SunTheme.apply(this);
        ChildChrome.bind(this, ChildChrome.CREATE);
        findViewById(R.id.btn_photo).setOnClickListener(v -> {
            TapFeedback.bounce(v);
            camera.shoot(this);
        });
        findViewById(R.id.btn_piano).setOnClickListener(v -> {
            TapFeedback.bounce(v);
            startActivity(new Intent(this, PianoActivity.class));
        });
        grid = findViewById(R.id.grid);
        empty = findViewById(R.id.empty);
        creationCount = findViewById(R.id.creation_count);
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int contentWidth = getResources().getConfiguration().screenWidthDp
                - (landscape ? LANDSCAPE_NAV_RAIL_DP + LANDSCAPE_ACTION_PANEL_DP : 0);
        int cols = landscape
                ? Math.max(2, Math.min(MAX_LANDSCAPE_COLUMNS, contentWidth / PHOTO_CELL_MIN_WIDTH_DP))
                : (Device.isTabletOrTv(this) ? 3 : 2);
        grid.setLayoutManager(new GridLayoutManager(this, cols));
        grid.setItemAnimator(null);
        grid.setAdapter(new A());
        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        SunTheme.apply(this);
        reload();
    }

    private void reload() {
        files = Creations.list(this);
        if (empty != null) empty.setVisibility(files.isEmpty() ? View.VISIBLE : View.GONE);
        if (creationCount != null) {
            creationCount.setText(getResources().getQuantityString(
                    R.plurals.creation_count, files.size(), files.size()));
        }
        if (grid != null && grid.getAdapter() != null) grid.getAdapter().notifyDataSetChanged();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (camera.onResult(this, req, res)) {
            Chime.bloom();
            Speaker.get(this).speak(Praise.afterMake());
        }
        reload();
    }

    private void askDelete(File f) {
        ParentGate.ask(this, () -> new AlertDialog.Builder(this)
                .setMessage(R.string.creations_delete)
                .setPositiveButton(R.string.delete, (x, y) -> { f.delete(); reload(); })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    }

    class A extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int t) {
            View item = getLayoutInflater().inflate(R.layout.item_creation_photo, parent, false);
            return new RecyclerView.ViewHolder(item) {};
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int pos) {
            File f = files.get(pos);
            ImageView iv = h.itemView.findViewById(R.id.creation_photo);
            // Child drawings may be portrait, landscape or square. Keep the
            // whole image visible and make a failed decode obvious and stable.
            Glide.with(iv).load(f).override(480).fitCenter()
                    .placeholder(R.drawable.ic_creation_photo)
                    .error(R.drawable.ic_creation_photo)
                    .dontAnimate()
                    .into(iv);
            iv.setOnLongClickListener(v -> { askDelete(f); return true; });
        }

        @Override public int getItemCount() { return files.size(); }
    }
}
