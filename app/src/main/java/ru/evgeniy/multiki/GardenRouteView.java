package ru.evgeniy.multiki;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathEffect;
import android.graphics.DashPathEffect;
import android.util.AttributeSet;
import android.view.View;

/** A quiet illustrated trail that connects the visible story stops in landscape. */
final class GardenRouteView extends View {
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint road = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint center = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int stopCount;

    GardenRouteView(Context context) {
        super(context);
        init();
    }

    GardenRouteView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    void setStopCount(int count) {
        int next = Math.max(0, Math.min(GardenSceneRenderer.LANDSCAPE_MAX_STOPS, count));
        if (next == stopCount) return;
        stopCount = next;
        invalidate();
    }

    private void init() {
        setWillNotDraw(false);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeCap(Paint.Cap.ROUND);
        edge.setStrokeJoin(Paint.Join.ROUND);
        edge.setColor(0x887A684B);
        edge.setStrokeWidth(dp(8));

        road.setStyle(Paint.Style.STROKE);
        road.setStrokeCap(Paint.Cap.ROUND);
        road.setStrokeJoin(Paint.Join.ROUND);
        road.setColor(0xFFF8E8C8);
        road.setStrokeWidth(dp(5));

        center.setStyle(Paint.Style.STROKE);
        center.setStrokeCap(Paint.Cap.ROUND);
        center.setColor(0x997B694A);
        center.setStrokeWidth(dp(1.2f));
        PathEffect dashes = new DashPathEffect(new float[]{dp(2), dp(6)}, 0);
        center.setPathEffect(dashes);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (stopCount < 2 || getWidth() <= 0 || getHeight() <= 0
                || getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float[][] points = GardenSceneRenderer.landscapePositions(
                getContext(), getWidth(), getHeight(), density);
        if (points.length < stopCount) return;

        Path path = new Path();
        path.moveTo(points[0][0] * getWidth(), points[0][1] * getHeight());
        for (int i = 1; i < stopCount; i++) {
            float startX = points[i - 1][0] * getWidth();
            float startY = points[i - 1][1] * getHeight();
            float endX = points[i][0] * getWidth();
            float endY = points[i][1] * getHeight();
            float dx = endX - startX;
            float dy = endY - startY;
            path.cubicTo(startX + dx * .42f, startY + dy * .12f,
                    endX - dx * .42f, endY - dy * .12f, endX, endY);
        }
        canvas.drawPath(path, edge);
        canvas.drawPath(path, road);
        canvas.drawPath(path, center);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
