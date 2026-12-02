package ru.evgeniy.multiki;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

public class DistanceSettingsActivity extends AppCompatActivity {
    private static final int REQ = 71;
    private SwitchCompat sw;
    private TextView status;
    private float lastCm;

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        SunTheme.sync(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_distance);
        sw = findViewById(R.id.sw_distance);
        status = findViewById(R.id.cal_status);
        sw.setChecked(Prefs.distanceEnabled(this)
                && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED);
        sw.setOnCheckedChangeListener((b, on) -> {
            if (on) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                        != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ);
                    return;
                }
                Prefs.setDistanceEnabled(this, true);
            } else {
                Prefs.setDistanceEnabled(this, false);
            }
        });
        findViewById(R.id.btn_calibrate).setOnClickListener(v -> {
            if (!Prefs.distanceEnabled(this)) {
                Toast.makeText(this, R.string.distance_row_off, Toast.LENGTH_SHORT).show();
                return;
            }
            if (lastCm > 8 && lastCm < 80) {
                DistanceMonitor.calibrateArm(this, lastCm);
                status.setText("Калибровка сохранена. Оценка около 35 см на вытянутой руке.");
            } else {
                status.setText("Включите опцию, вытяните руку с телефоном и нажмите ещё раз через пару секунд.");
            }
        });
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ) return;
        boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        Prefs.setDistanceEnabled(this, ok);
        sw.setChecked(ok);
        if (!ok) Toast.makeText(this, R.string.distance_row_off, Toast.LENGTH_SHORT).show();
    }
}
