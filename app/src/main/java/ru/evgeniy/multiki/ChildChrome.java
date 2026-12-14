package ru.evgeniy.multiki;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Общая навигация Дом/Сад/Творения в нижней панели и альбомной боковой рейке. */
public final class ChildChrome {
    public static final int HOME = 0, GARDEN = 1, CREATE = 2;
    private ChildChrome() {}

    public static void bind(AppCompatActivity a, int tab) {
        View home = a.findViewById(R.id.nav_home);
        View tree = a.findViewById(R.id.nav_tree);
        View make = a.findViewById(R.id.nav_make);
        View lock = a.findViewById(R.id.btn_parent);
        mark(home, a.findViewById(R.id.nav_home_icon), a.findViewById(R.id.nav_home_label),
                tab == HOME, a.getColor(R.color.accent), R.drawable.bg_nav_home);
        mark(tree, a.findViewById(R.id.nav_tree_icon), a.findViewById(R.id.nav_tree_label),
                tab == GARDEN, a.getColor(R.color.tree), R.drawable.bg_nav_garden);
        mark(make, a.findViewById(R.id.nav_make_icon), a.findViewById(R.id.nav_make_label),
                tab == CREATE, a.getColor(R.color.make), R.drawable.bg_nav_make);
        if (home != null) home.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            if (tab == HOME) {
                View tiles = a.findViewById(R.id.tiles);
                if (tiles instanceof androidx.recyclerview.widget.RecyclerView)
                    ((androidx.recyclerview.widget.RecyclerView) tiles).smoothScrollToPosition(0);
                else go(a, MainActivity.class);
            } else go(a, MainActivity.class);
        });
        if (tree != null) tree.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            if (tab != GARDEN) {
                Chime.play();
                go(a, GardenActivity.class);
            }
        });
        if (make != null) make.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            if (tab != CREATE) {
                Chime.play();
                go(a, CreationsActivity.class);
            }
        });
        if (lock != null) lock.setOnClickListener(v -> {
            TapFeedback.bounce(v);
            ParentGate.ask(a, () -> a.startActivity(new Intent(a, ParentHubActivity.class)));
        });
    }

    private static void mark(View item, View icon, View label, boolean on, int color,
                             int backgroundResource) {
        if (item != null) item.setSelected(on);
        if (item != null) item.setBackgroundResource(backgroundResource);
        int muted = item != null ? item.getContext().getColor(R.color.muted) : 0xFF7A5E52;
        int use = on ? color : muted;
        if (icon instanceof ImageView) {
            icon.setSelected(on);
        } else if (icon instanceof TextView) {
            ((TextView) icon).setTextColor(use);
        }
        if (label instanceof TextView) ((TextView) label).setTextColor(use);
    }

    private static void go(Activity a, Class<?> cls) {
        if (cls.isInstance(a)) return;
        Intent i = new Intent(a, cls);
        i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        a.startActivity(i);
        if (!(a instanceof MainActivity)) a.finish();
    }
}
