package ru.evgeniy.multiki;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class LocalVideosActivity extends AppCompatActivity {
    private final List<Episode> items = new ArrayList<>();
    private Adapter adapter;
    private TextView status;
    private TextView pathLabel;
    private final ActivityResultLauncher<Uri> pickTree =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::onTreePicked);
    private final ActivityResultLauncher<String> askPerm =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> reload());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_local);
        TextView title = findViewById(R.id.title);
        title.setText(R.string.on_phone);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        status = findViewById(R.id.status);
        pathLabel = findViewById(R.id.path_label);
        findViewById(R.id.btn_pick_folder).setOnClickListener(v ->
                ParentGate.ask(this, () -> pickTree.launch(null)));
        RecyclerView grid = findViewById(R.id.grid);
        int width = getResources().getConfiguration().screenWidthDp;
        int columns = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                ? Math.max(2, Math.min(4, width / 220)) : 2;
        grid.setLayoutManager(new GridLayoutManager(this, columns));
        adapter = new Adapter();
        grid.setAdapter(adapter);
        maybeAskPermission();
        reload();
    }

    @Override protected void onResume() {
        super.onResume();
        reload();
    }

    private void maybeAskPermission() {
        // A selected SAF folder is readable without broad media permission, but
        // app downloads live in Movies/Мультики and need this grant to be listed.
        if (!LocalFiles.defaultDir().exists()) return;
        String perm = LocalFiles.permission();
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            askPerm.launch(perm);
        }
    }

    private void onTreePicked(Uri uri) {
        if (uri == null) return;
        if (!LocalFiles.persistTree(this, uri))
            Toast.makeText(this, R.string.folder_permission_failed, Toast.LENGTH_LONG).show();
        reload();
    }

    private void reload() {
        items.clear();
        try {
            items.addAll(LocalFiles.list(this));
        } catch (Exception e) {
            Toast.makeText(this, R.string.error_folder, Toast.LENGTH_SHORT).show();
        }
        if (LocalFiles.hasTree(this)) {
            pathLabel.setText(R.string.local_sources_chosen);
        } else {
            pathLabel.setText(getString(R.string.folder_default, LocalFiles.defaultPathLabel()));
        }
        adapter.notifyDataSetChanged();
        if (items.isEmpty()) {
            status.setVisibility(View.VISIBLE);
            status.setText(R.string.empty_local);
        } else {
            status.setVisibility(View.GONE);
        }
    }

    class Adapter extends RecyclerView.Adapter<Adapter.H> {
        @NonNull @Override
        public H onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new H(getLayoutInflater().inflate(R.layout.item_episode, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull H h, int position) {
            Episode e = items.get(position);
            h.name.setText(e.title);
            h.thumb.setScaleType(ImageView.ScaleType.CENTER);
            h.thumb.setImageResource(R.drawable.ic_video_placeholder);
            h.itemView.setOnClickListener(v -> {
                if (WatchTimer.get(LocalVideosActivity.this).isExpired()) {
                    ParentGate.ask(LocalVideosActivity.this, () -> {
                        WatchTimer.get(LocalVideosActivity.this).reset();
                        open(position);
                    });
                    return;
                }
                open(position);
            });
        }

        private void open(int position) {
            ArrayList<Episode> copy = new ArrayList<>(items);
            Intent i = new Intent(LocalVideosActivity.this, LocalPlayerActivity.class);
            i.putExtra("episodes", copy);
            i.putExtra("index", position);
            startActivity(i);
        }

        @Override public int getItemCount() { return items.size(); }

        class H extends RecyclerView.ViewHolder {
            final ImageView thumb;
            final TextView name;
            H(View v) {
                super(v);
                thumb = v.findViewById(R.id.thumb);
                name = v.findViewById(R.id.name);
            }
        }
    }
}
