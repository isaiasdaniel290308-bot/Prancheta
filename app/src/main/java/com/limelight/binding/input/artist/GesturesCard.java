package com.limelight.binding.input.artist;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.limelight.R;

/** Liga o cartão "Gestos para" (layout pr_gestures_card) às preferências. */
public final class GesturesCard {
    private GesturesCard() {}

    public static void bind(Activity activity) {
        View card = activity.findViewById(R.id.pr_gestures_card);
        if (card == null) return;
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        final RadioGroup group = card.findViewById(R.id.pr_app_group);
        final TextView summary = card.findViewById(R.id.pr_gestures_summary);
        final TextView zoom = card.findViewById(R.id.pr_gestures_zoom);

        String app = prefs.getString("list_artist_app", ArtistPresets.PHOTOSHOP);
        group.setOnCheckedChangeListener(null);
        group.check(ArtistPresets.CLIP_STUDIO.equals(app) ? R.id.pr_app_clip : R.id.pr_app_photoshop);
        update(app, summary, zoom);

        group.setOnCheckedChangeListener((g, id) -> {
            String chosen = id == R.id.pr_app_clip ? ArtistPresets.CLIP_STUDIO : ArtistPresets.PHOTOSHOP;
            prefs.edit().putString("list_artist_app", chosen).apply();
            update(chosen, summary, zoom);
        });
    }

    private static void update(String app, TextView summary, TextView zoom) {
        boolean clip = ArtistPresets.CLIP_STUDIO.equals(app);
        summary.setText("2 dedos  desfazer      3 dedos  refazer\n4 dedos  teclado        5 dedos  menu");
        zoom.setText(clip
                ? "Pinça: zoom (roda) · girar 2 dedos: girar a tela · arrastar com 2 dedos: mover"
                : "Pinça: zoom (Alt + roda) · arrastar com 2 dedos: mover a tela");
    }
}
