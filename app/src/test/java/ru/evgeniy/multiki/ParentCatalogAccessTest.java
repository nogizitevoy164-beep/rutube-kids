package ru.evgeniy.multiki;

import android.app.Dialog;
import android.view.View;
import android.widget.TextView;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.Shadows;

import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = MultikiApp.class)
public class ParentCatalogAccessTest {
    @Before public void clearState() {
        Prefs.get(RuntimeEnvironment.getApplication()).edit().clear().commit();
        ShadowDialog.reset();
    }

    @Test public void resetActionExplainsAndRestoresUnrestrictedCatalog() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        ShowItem first = Catalog.load(context).shows.get(0);
        Prefs.setAllowedShows(context, Collections.singleton(first.id));

        ParentCatalogActivity activity = Robolectric.buildActivity(ParentCatalogActivity.class)
                .setup().get();
        TextView subtitle = activity.findViewById(R.id.subtitle);
        TextView help = activity.findViewById(R.id.access_summary_body);
        View reset = activity.findViewById(R.id.btn_whitelist_reset);
        assertEquals("Разрешено мультфильмов: 1", subtitle.getText().toString());
        assertEquals(activity.getString(R.string.parent_catalog_limited_help), help.getText().toString());
        assertEquals(View.VISIBLE, reset.getVisibility());

        reset.performClick();
        Dialog confirm = ShadowDialog.getLatestDialog();
        assertNotNull("reset must ask before removing all restrictions", confirm);
        ((AlertDialog) confirm).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        assertTrue(Prefs.allowedShows(activity).isEmpty());
        assertFalse(Prefs.whitelistConfigured(activity));
        assertEquals(activity.getString(R.string.parent_catalog_unrestricted), subtitle.getText().toString());
        assertEquals(activity.getString(R.string.parent_catalog_all_help), help.getText().toString());
        assertEquals(View.GONE, reset.getVisibility());
        activity.finish();
    }

    @Test public void emptyConfiguredAllowListBlocksEverythingUntilParentResetsIt() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        String showId = Catalog.load(context).shows.get(0).id;
        Prefs.setAllowedShows(context, Collections.emptySet());

        assertTrue(Prefs.whitelistConfigured(context));
        assertFalse(Prefs.isShowAllowed(context, showId));

        Prefs.clearAllowedShows(context);
        assertFalse(Prefs.whitelistConfigured(context));
        assertTrue(Prefs.isShowAllowed(context, showId));
    }

    @Test public void cardShowsReadableAccessStatusAndActionAndFirstDenyKeepsOthersAllowed() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Catalog catalog = Catalog.load(context);
        assertTrue("test requires at least two catalog shows", catalog.shows.size() >= 2);
        ShowItem denied = catalog.shows.get(0);
        ShowItem remaining = catalog.shows.get(1);
        assertEquals("search fixture should match the first show", 1,
                catalog.filtered(denied.title).size());

        ParentCatalogActivity activity = Robolectric.buildActivity(ParentCatalogActivity.class)
                .setup().get();
        assertFalse("test should exercise the RUTUBE catalog", Prefs.adsFreeOnly(activity));
        ((android.widget.EditText) activity.findViewById(R.id.search)).setText(denied.title);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue("search should create a catalog row",
                ((androidx.recyclerview.widget.RecyclerView) activity.findViewById(R.id.grid))
                        .getAdapter().getItemCount() > 0);
        RecyclerViewLookup lookup = firstCatalogCard(activity);
        TextView state = lookup.item.findViewById(R.id.access_status);
        com.google.android.material.button.MaterialButton action = lookup.item.findViewById(R.id.btn_allow);
        assertEquals(activity.getString(R.string.parent_catalog_allowed), state.getText().toString());
        assertEquals(activity.getString(R.string.parent_catalog_action_deny), action.getText().toString());

        action.performClick();
        Dialog gate = ShadowDialog.getLatestDialog();
        assertNotNull("changing child access remains protected by ParentGate", gate);
        AlertDialog alert = (AlertDialog) gate;
        EditText answer = (EditText) alert.findViewById(android.R.id.edit);
        if (answer == null) {
            android.view.View content = alert.findViewById(android.R.id.content);
            answer = findEditText(content);
        }
        assertNotNull(answer);
        activity.getSharedPreferences("parent_gate", android.content.Context.MODE_PRIVATE)
                .edit().putLong("last_ok_ms", System.currentTimeMillis()).commit();
        alert.dismiss();
        action.performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        assertTrue(Prefs.whitelistConfigured(activity));
        assertFalse(Prefs.isShowAllowed(activity, denied.id));
        assertTrue("first deny must leave other shows allowed", Prefs.isShowAllowed(activity, remaining.id));
        RecyclerViewLookup deniedCard = findCatalogCard(activity, denied.id);
        assertEquals(activity.getString(R.string.parent_catalog_hidden),
                ((TextView) deniedCard.item.findViewById(R.id.access_status)).getText().toString());
        assertEquals(activity.getString(R.string.parent_catalog_action_allow),
                ((com.google.android.material.button.MaterialButton)
                        deniedCard.item.findViewById(R.id.btn_allow)).getText().toString());
        activity.finish();

        Prefs.setAllowedShows(context, new HashSet<>(Collections.singleton(remaining.id)));
        ParentCatalogActivity restricted = Robolectric.buildActivity(ParentCatalogActivity.class)
                .setup().get();
        ((android.widget.EditText) restricted.findViewById(R.id.search)).setText(denied.title);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        RecyclerViewLookup hiddenCard = findCatalogCard(restricted, denied.id);
        TextView hiddenState = hiddenCard.item.findViewById(R.id.access_status);
        com.google.android.material.button.MaterialButton allow = hiddenCard.item.findViewById(R.id.btn_allow);
        assertEquals(restricted.getString(R.string.parent_catalog_hidden), hiddenState.getText().toString());
        assertEquals(restricted.getString(R.string.parent_catalog_action_allow), allow.getText().toString());
        restricted.finish();
    }

    private static RecyclerViewLookup firstCatalogCard(ParentCatalogActivity activity) {
        return findCatalogCard(activity, Catalog.load(activity).shows.get(0).id);
    }

    private static RecyclerViewLookup findCatalogCard(ParentCatalogActivity activity, String id) {
        androidx.recyclerview.widget.RecyclerView rows = activity.findViewById(R.id.grid);
        androidx.recyclerview.widget.RecyclerView.Adapter rowsAdapter = rows.getAdapter();
        assertNotNull("catalog rows should be bound", rowsAdapter);
        for (int i = 0; i < rowsAdapter.getItemCount(); i++) {
            androidx.recyclerview.widget.RecyclerView.ViewHolder rowHolder =
                    rowsAdapter.onCreateViewHolder(rows, rowsAdapter.getItemViewType(i));
            rowsAdapter.onBindViewHolder(rowHolder, i);
            ViewGroup row = (ViewGroup) rowHolder.itemView;
            androidx.recyclerview.widget.RecyclerView cards = row.findViewById(R.id.row_list);
            if (cards == null) continue;
            androidx.recyclerview.widget.RecyclerView.Adapter cardsAdapter = cards.getAdapter();
            if (cardsAdapter == null) continue;
            for (int j = 0; j < cardsAdapter.getItemCount(); j++) {
                androidx.recyclerview.widget.RecyclerView.ViewHolder cardHolder =
                        cardsAdapter.onCreateViewHolder(cards, cardsAdapter.getItemViewType(j));
                cardsAdapter.onBindViewHolder(cardHolder, j);
                View card = cardHolder.itemView;
                TextView name = card.findViewById(R.id.name);
                for (ShowItem show : Catalog.load(activity).shows) {
                    if (show.id.equals(id) && name != null && show.title.contentEquals(name.getText())) {
                        TextView state = card.findViewById(R.id.access_status);
                        if (state != null && state.getVisibility() == View.VISIBLE) return new RecyclerViewLookup(card);
                    }
                }
            }
        }
        throw new AssertionError("catalog card not found: " + id);
    }

    private static EditText findEditText(View view) {
        if (view instanceof EditText) return (EditText) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText found = findEditText(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class RecyclerViewLookup {
        final View item;
        RecyclerViewLookup(View item) { this.item = item; }
    }
}
