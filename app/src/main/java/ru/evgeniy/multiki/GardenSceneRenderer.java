package ru.evgeniy.multiki;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Places a few tappable story stops along the illustrated trail. */
final class GardenSceneRenderer {
    static final int MAX_STOPS = 3;
    static final int LANDSCAPE_MAX_STOPS = 5;
    private static final float IMAGE_ASPECT = 1664f / 936f;
    private static final int NODE_WIDTH_DP = 92;
    private static final int NODE_HEIGHT_DP = 86;
    private static final float[] SOURCE_X = {0.54f, 0.28f, 0.45f};
    private static final float[] SOURCE_Y = {0.87f, 0.62f, 0.47f};
    private static final float[] LANDSCAPE_X = {0.13f, 0.31f, 0.50f, 0.69f, 0.87f};
    private static final float[] LANDSCAPE_Y = {0.76f, 0.59f, 0.75f, 0.59f, 0.76f};

    interface Listener {
        void onStory(Favorites.Item item);
        void onMoreStories();
    }

    private GardenSceneRenderer() {}

    static float[][] positions(int widthPx, int heightPx, float density) {
        float[][] result = new float[SOURCE_X.length][2];
        if (widthPx <= 0 || heightPx <= 0 || density <= 0) return new float[0][2];

        float viewAspect = widthPx / (float) heightPx;
        float visibleWidth = viewAspect < IMAGE_ASPECT ? viewAspect / IMAGE_ASPECT : 1f;
        float visibleHeight = viewAspect > IMAGE_ASPECT ? IMAGE_ASPECT / viewAspect : 1f;
        float cropLeft = (1f - visibleWidth) / 2f;
        float cropTop = (1f - visibleHeight) / 2f;
        float halfWidth = NODE_WIDTH_DP * density / (2f * widthPx);
        float halfHeight = NODE_HEIGHT_DP * density / (2f * heightPx);

        for (int i = 0; i < SOURCE_X.length; i++) {
            float x = (SOURCE_X[i] - cropLeft) / visibleWidth;
            float y = (SOURCE_Y[i] - cropTop) / visibleHeight;
            result[i][0] = clamp(x, halfWidth, 1f - halfWidth);
            result[i][1] = clamp(y, halfHeight, 1f - halfHeight);
        }
        return result;
    }

    static float[][] landscapePositions(Context context, int widthPx, int heightPx, float density) {
        if (widthPx <= 0 || heightPx <= 0 || density <= 0) return new float[0][2];
        float nodeWidth = context.getResources().getDimension(R.dimen.garden_story_node_width);
        float nodeHeight = context.getResources().getDimension(R.dimen.garden_story_node_height);
        float halfWidth = nodeWidth / (2f * widthPx);
        float halfHeight = nodeHeight / (2f * heightPx);
        float[][] points = new float[LANDSCAPE_X.length][2];
        for (int i = 0; i < LANDSCAPE_X.length; i++) {
            points[i][0] = clamp(LANDSCAPE_X[i], halfWidth, 1f - halfWidth);
            points[i][1] = clamp(LANDSCAPE_Y[i], halfHeight, 1f - halfHeight);
        }
        return points;
    }

    static void render(Context context, FrameLayout container, List<Favorites.Item> items,
                       Catalog catalog, Listener listener) {
        if (context == null || container == null) return;
        if (container.getWidth() <= 0 || container.getHeight() <= 0) {
            container.post(() -> render(context, container, items, catalog, listener));
            return;
        }

        List<Favorites.Item> safeItems = items == null ? new ArrayList<>() : items;
        String renderKey = renderKey(context, container, safeItems);
        if (renderKey.equals(container.getTag())) return;
        container.removeAllViews();
        boolean landscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int stopLimit = landscape ? LANDSCAPE_MAX_STOPS : MAX_STOPS;
        int visibleItems = safeItems.size() > stopLimit ? stopLimit - 1 : safeItems.size();
        if (landscape) {
            GardenRouteView route = new GardenRouteView(context);
            route.setStopCount(Math.min(safeItems.size(), stopLimit));
            container.addView(route, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
        }
        float density = context.getResources().getDisplayMetrics().density;
        float[][] points = landscape
                ? landscapePositions(context, container.getWidth(), container.getHeight(), density)
                : positions(container.getWidth(), container.getHeight(), density);
        int width = context.getResources().getDimensionPixelSize(R.dimen.garden_story_node_width);
        int height = context.getResources().getDimensionPixelSize(R.dimen.garden_story_node_height);

        for (int i = 0; i < visibleItems; i++) {
            Favorites.Item item = safeItems.get(i);
            View node = LayoutInflater.from(context).inflate(R.layout.item_garden_story_node,
                    container, false);
            bindStory(context, node, item, catalog);
            node.setOnClickListener(v -> {
                if (listener != null) listener.onStory(item);
            });
            place(container, node, points[i][0], points[i][1], width, height);
        }

        if (safeItems.size() > stopLimit) {
            int hiddenCount = safeItems.size() - visibleItems;
            View more = LayoutInflater.from(context).inflate(R.layout.item_garden_story_node,
                    container, false);
            ImageView poster = more.findViewById(R.id.story_poster);
            poster.setImageResource(R.drawable.ic_garden_add);
            poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
            poster.setLayoutParams(new FrameLayout.LayoutParams(dp(context, 42), dp(context, 42),
                    Gravity.CENTER));
            poster.setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
            poster.setBackgroundResource(R.drawable.bg_parent_icon);
            TextView badge = more.findViewById(R.id.story_badge);
            badge.setVisibility(View.GONE);
            TextView title = more.findViewById(R.id.story_name);
            title.setText(context.getString(R.string.garden_map_more, hiddenCount));
            more.setContentDescription(context.getString(R.string.garden_map_more, hiddenCount));
            more.setOnClickListener(v -> {
                if (listener != null) listener.onMoreStories();
            });
            place(container, more, points[visibleItems][0], points[visibleItems][1], width, height);
        }
        container.setTag(renderKey);
    }

    private static String renderKey(Context context, FrameLayout container, List<Favorites.Item> items) {
        StringBuilder key = new StringBuilder()
                .append(context.getResources().getConfiguration().orientation).append(':')
                .append(container.getWidth()).append('x').append(container.getHeight());
        for (Favorites.Item item : items) {
            String id = item == null || item.id == null ? "" : item.id;
            String showId = item == null || item.showId == null || item.showId.isEmpty()
                    ? id : item.showId;
            key.append('|').append(id).append(':')
                    .append(item == null || item.title == null ? "" : item.title).append(':')
                    .append(item == null || item.status == null ? "" : item.status).append(':')
                    .append(item == null || item.thumb == null ? "" : item.thumb).append(':')
                    .append(Math.max(0, Recommend.statsOf(context, showId).completes));
        }
        return key.toString();
    }

    private static void bindStory(Context context, View node, Favorites.Item item, Catalog catalog) {
        String title = item == null || item.title == null ? "" : item.title.trim();
        String id = item == null || item.id == null ? "" : item.id;
        String showId = item == null || item.showId == null || item.showId.isEmpty()
                ? id : item.showId;
        int completed = Math.max(0, Recommend.statsOf(context, showId).completes);
        ImageView poster = node.findViewById(R.id.story_poster);
        TextView badge = node.findViewById(R.id.story_badge);
        TextView name = node.findViewById(R.id.story_name);

        name.setText(title);
        boolean suggested = item != null && Favorites.BUD.equals(item.status);
        if (suggested) {
            badge.setText("+");
            badge.setBackgroundResource(R.drawable.bg_garden_story_badge_add);
            badge.setTextColor(context.getColor(R.color.text_light));
            badge.setVisibility(View.VISIBLE);
        } else if (completed > 0) {
            badge.setText(completed > 99 ? "99+" : String.valueOf(completed));
            badge.setBackgroundResource(R.drawable.bg_garden_story_badge_progress);
            badge.setTextColor(context.getColor(R.color.text_light));
            badge.setVisibility(View.VISIBLE);
        } else {
            badge.setVisibility(View.GONE);
        }

        String description = context.getString(R.string.garden_map_completed, title, completed);
        node.setContentDescription(description);
        node.setFocusable(true);
        node.setClickable(true);
        ShowItem show = catalog == null ? null : catalog.byId(showId);
        String catalogPoster = show == null ? "" : show.poster;
        String thumb = GardenActivity.LayoutPolicy.poster(item == null ? "" : item.thumb,
                catalogPoster);
        if (!thumb.isEmpty()) ImageLoader.get().load(poster, thumb);
        else poster.setImageResource(R.drawable.ic_video_placeholder);
    }

    private static void place(FrameLayout parent, View child, float x, float y, int width, int height) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, height,
                Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = Math.max(0, Math.round(x * parent.getWidth() - width / 2f));
        lp.topMargin = Math.max(0, Math.round(y * parent.getHeight() - height / 2f));
        parent.addView(child, lp);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
