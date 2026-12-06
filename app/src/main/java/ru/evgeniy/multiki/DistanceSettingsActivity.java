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
    private DistanceMonitor monitor;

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
                startCalibrationMonitor();
            } else {
                Prefs.setDistanceEnabled(this, false);
                stopCalibrationMonitor();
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
        if (Math.abs(Prefs.distanceScale(this) - 1f) > 0.02f) {
            status.setText("Калибровка уже сохранена. Оценка будет уточняться по лицу во время просмотра.");
        } else {
            status.setText("Калибровка ещё не выполнена. Включите опцию, держите телефон на вытянутой руке и нажмите кнопку.");
        }
    }

    private void startCalibrationMonitor() {
        if (monitor != null) return;
        monitor = new DistanceMonitor(this, this, new DistanceMonitor.Listener() {
            @Override public void onTooClose(float cm, boolean pause) {
                lastCm = cm;
                status.setText(String.format(java.util.Locale.US, "Сейчас примерно %.0f см. Отодвиньте телефон и нажмите калибровку.", cm));
            }
            @Override public void onComfortable() {
                if (lastCm <= 0) status.setText("Камера видит лицо. Держите телефон на расстоянии вытянутой руки.");
            }
        });
        monitor.start(this);
        status.setText("Камера включена только на этом экране и ничего не сохраняет…");
    }

    private void stopCalibrationMonitor() {
        if (monitor != null) monitor.stop();
        monitor = null;
    }

    @Override protected void onResume() {
        super.onResume();
        if (Prefs.distanceEnabled(this) && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCalibrationMonitor();
    }

    @Override protected void onDestroy() {
        stopCalibrationMonitor();
        super.onDestroy();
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
