package com.limelight.binding.input.artist;

import com.limelight.preferences.PreferenceConfiguration;

/** Atalhos de cada programa de desenho. "custom" usa os ajustes individuais. */
public final class ArtistPresets {
    public static final String PHOTOSHOP = "photoshop";
    public static final String CLIP_STUDIO = "clip";
    public static final String CUSTOM = "custom";

    private ArtistPresets() {}

    public static void apply(PreferenceConfiguration c) {
        switch (c.artistApp) {
            case PHOTOSHOP:
                // Ctrl+Y no Photoshop é "Prova de cores", não refazer
                c.artistRedoShortcut = "ctrl_shift_z";
                c.artistZoomMode = "alt_wheel";
                // O Photoshop não gira a tela com a roda (só com R + arrastar)
                c.artistRotateGesture = false;
                break;
            case CLIP_STUDIO:
                c.artistRedoShortcut = "ctrl_y";
                c.artistZoomMode = "wheel";
                c.artistRotateGesture = true;
                break;
            default:
                break;
        }
    }

    /** Programa de desenho reconhecido pelo nome do app no Sunshine, ou null. */
    public static String presetForAppName(String name) {
        if (name == null) return null;
        String n = name.toLowerCase(java.util.Locale.ROOT).replace(" ", "");
        if (n.contains("photoshop")) return PHOTOSHOP;
        if (n.contains("clipstudio") || n.contains("clippaint") || n.equals("csp")) return CLIP_STUDIO;
        return null;
    }

    public static String next(String app) {
        return PHOTOSHOP.equals(app) ? CLIP_STUDIO : PHOTOSHOP;
    }

    public static String label(String app) {
        switch (app) {
            case PHOTOSHOP: return "Photoshop";
            case CLIP_STUDIO: return "Clip Studio";
            default: return "Personalizado";
        }
    }
}
