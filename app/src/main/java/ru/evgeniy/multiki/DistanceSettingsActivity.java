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
        android.view.View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> finish());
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
            if (DistanceCalibrationPolicy.acceptsSample(lastCm)) {
                DistanceMonitor.calibrateArm(this, lastCm);
                status.setText(DistanceCalibrationPolicy.savedStatus());
            } else {
                status.setText(lastCm > 0
                        ? "Для калибровки нужен устойчивый замер от 8 до 80 см. Держите телефон на вытянутой руке и попробуйте снова."
                        : "Ждём замер лица. Включите камеру, удерживайте телефон на вытянутой руке и попробуйте снова.");
            }
        });
        if (Math.abs(Prefs.distanceScale(this) - 1f) > 0.02f) {
            status.setText("Калибровка уже сохранена. Включите измерение, чтобы увидеть текущую оценку расстояния.");
        } else {
            status.setText("Калибровка ещё не выполнена. Включите измерение и дождитесь оценки лица около 35 см.");
        }
    }

    private void startCalibrationMonitor() {
        if (monitor != null) return;
        monitor = new DistanceMonitor(this, this, new DistanceMonitor.Listener() {
            @Override public void onDistanceSample(float cm) {
                lastCm = cm;
                status.setText(DistanceCalibrationPolicy.liveStatus(cm));
            }
            @Override public void onTooClose(float cm, boolean pause) {
                lastCm = cm;
                status.setText(DistanceCalibrationPolicy.liveStatus(cm)
                        + " Для комфортной дистанции немного отодвиньте телефон.");
            }
            @Override public void onComfortable() {
                if (lastCm <= 0) status.setText(DistanceCalibrationPolicy.liveStatus(0f));
            }
        });
        monitor.start(this);
        status.setText("Камера включена только на этом экране. Наведите её на лицо и дождитесь замера…");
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
