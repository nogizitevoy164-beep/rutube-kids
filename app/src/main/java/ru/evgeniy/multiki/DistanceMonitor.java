package ru.evgeniy.multiki;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Size;

import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.face.FaceLandmark;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Оценка расстояния по межзрачковому расстоянию на передней камере.
 * Кадры не сохраняются, превью нет, во время рекламы не работает.
 * Без калибровки ошибка часто 20–40%; это не норма СанПиН.
 */
public final class DistanceMonitor {
    public interface Listener {
        /** Called for every valid face-distance estimate, including comfortable distances. */
        default void onDistanceSample(float cm) {}
        void onTooClose(float cm, boolean pause);
        void onComfortable();
    }

    /** Мягкое напоминание и пауза: не обещаем 50 см. */
    public static final float HINT_CM = 28f;
    public static final float PAUSE_CM = 20f;
    private static final float DEFAULT_IOD_MM = 51f;
    private static final float DEFAULT_HFOV_DEG = 76.8f;
    private static final long MIN_FRAME_MS = 500L;

    private final Context app;
    private final LifecycleOwner life;
    private final Listener listener;
    private ProcessCameraProvider provider;
    private FaceDetector detector;
    private ExecutorService exec;
    private final AtomicBoolean running = new AtomicBoolean();
    private long lastFrameAt;
    private long closeSince;
    private boolean hinted;

    public DistanceMonitor(Context c, LifecycleOwner life, Listener listener) {
        this.app = c.getApplicationContext();
        this.life = life;
        this.listener = listener;
    }

    public boolean canStart(Context c) {
        if (!Prefs.distanceEnabled(c)) return false;
        return ContextCompat.checkSelfPermission(c, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void start(Context c) {
        if (running.get()) return;
        if (!canStart(c)) return;
        running.set(true);
        exec = Executors.newSingleThreadExecutor();
        FaceDetectorOptions opt = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.15f)
                .build();
        detector = FaceDetection.getClient(opt);
        ListenableFuture<ProcessCameraProvider> fut = ProcessCameraProvider.getInstance(app);
        fut.addListener(() -> {
            try {
                if (!running.get()) return;
                provider = fut.get();
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(320, 240))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(exec, this::analyze);
                provider.unbindAll();
                provider.bindToLifecycle(life, CameraSelector.DEFAULT_FRONT_CAMERA, analysis);
            } catch (Exception e) {
                stop();
            }
        }, ContextCompat.getMainExecutor(app));
    }

    public void stop() {
        running.set(false);
        hinted = false;
        closeSince = 0;
        try { if (provider != null) provider.unbindAll(); } catch (Exception ignored) {}
        provider = null;
        try { if (detector != null) detector.close(); } catch (Exception ignored) {}
        detector = null;
        if (exec != null) { exec.shutdownNow(); exec = null; }
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private void analyze(@NonNull ImageProxy image) {
        long now = System.currentTimeMillis();
        if (now - lastFrameAt < MIN_FRAME_MS) { image.close(); return; }
        lastFrameAt = now;
        if (detector == null) { image.close(); return; }
        try {
            InputImage in = InputImage.fromMediaImage(image.getImage(), image.getImageInfo().getRotationDegrees());
            int w = in.getWidth();
            detector.process(in)
                    .addOnSuccessListener(faces -> handle(faces, w, now))
                    .addOnCompleteListener(t -> image.close());
        } catch (Exception e) {
            image.close();
        }
    }

    private void handle(List<Face> faces, int widthPx, long now) {
        if (!running.get()) return;
        if (faces == null || faces.isEmpty()) return;
        Face face = faces.get(0);
        float iodPx = iodPixels(face);
        if (iodPx < 4f) return;
        float focal = (widthPx / 2f) / (float) Math.tan(Math.toRadians(DEFAULT_HFOV_DEG / 2f));
        float iodMm = DEFAULT_IOD_MM;
        float cm = (iodMm * focal / iodPx) / 10f;
        cm *= Prefs.distanceScale(app);
        if (cm <= 0 || cm > 200) return;
        if (listener != null) {
            final float sampleCm = cm;
            ContextCompat.getMainExecutor(app).execute(() -> listener.onDistanceSample(sampleCm));
        }
        boolean pause = cm < PAUSE_CM;
        boolean hint = cm < HINT_CM;
        if (hint) {
            if (closeSince == 0) closeSince = now;
            boolean longClose = now - closeSince >= 2500L;
            if (listener != null) {
                final float reportCm = cm;
                final boolean reportPause = pause || longClose;
                ContextCompat.getMainExecutor(app).execute(() ->
                        listener.onTooClose(reportCm, reportPause));
            }
            hinted = true;
        } else if (hinted) {
            closeSince = 0;
            hinted = false;
            if (listener != null) {
                ContextCompat.getMainExecutor(app).execute(listener::onComfortable);
            }
        } else {
            closeSince = 0;
        }
    }

    private static float iodPixels(Face face) {
        FaceLandmark l = face.getLandmark(FaceLandmark.LEFT_EYE);
        FaceLandmark r = face.getLandmark(FaceLandmark.RIGHT_EYE);
        if (l != null && r != null) {
            float dx = l.getPosition().x - r.getPosition().x;
            float dy = l.getPosition().y - r.getPosition().y;
            return (float) Math.hypot(dx, dy);
        }
        return Math.max(8f, face.getBoundingBox().width() * 0.22f);
    }

    /** Оценка на вытянутой руке принимается за ~35 см и сохраняет масштаб. */
    public static void calibrateArm(Context c, float estimatedCm) {
        if (estimatedCm < 8f || estimatedCm > 80f) return;
        Prefs.setDistanceScale(c, 35f / estimatedCm);
    }
}
