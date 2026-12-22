package com.limelight.binding.input.artist;

import android.util.DisplayMetrics;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import com.limelight.binding.input.KeyboardTranslator;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.KeyboardPacket;
import com.limelight.nvstream.input.MouseButtonPacket;
import com.limelight.preferences.PreferenceConfiguration;

/**
 * Prancheta: entrada pensada para desenhar.
 *
 * - A caneta (S Pen) segue o caminho normal do Moonlight (eventos de caneta com pressão e
 *   inclinação, ou mouse se o host não aceitar caneta).
 * - Os dedos nunca chegam ao PC como toque. Eles viram gestos de desenho:
 *     2 dedos tocando  -> desfazer
 *     3 dedos tocando  -> refazer
 *     4 dedos tocando  -> teclado
 *     5 dedos tocando  -> menu do Prancheta
 *     2 dedos arrastando -> mover a tela (Espaço + arrastar)
 *     pinça            -> zoom (roda do mouse, com modificador opcional)
 *     girar 2 dedos    -> girar a tela (Shift + roda)
 * - Rejeição de palma: dedos são ignorados enquanto a caneta está perto ou acabou de sair,
 *   quando o contato é grande demais para ser um dedo, e quando o Android marca o toque como
 *   palma (FLAG_CANCELED).
 */
public class ArtistInputHandler {

    public interface Host {
        NvConnection getConnection();
        /** Envia só os ponteiros de caneta do evento. Retorna false se o host não aceita caneta. */
        boolean sendStylusPointers(View view, MotionEvent event);
        /** Move o cursor para uma posição na view (coordenadas da view). */
        void moveCursor(View view, float x, float y);
        void sendKeyCombo(short[] keys);
        void toggleKeyboard();
        void showMenu();
        /** Aviso curto no topo da tela (ex.: "Desfeito"). */
        void showToast(String text);
    }

    private enum Mode { NONE, PAN, ZOOM, ROTATE, FINISHED }

    // Teclas virtuais do Windows
    private static final short VK_SPACE = (short) KeyboardTranslator.VK_SPACE;
    private static final short VK_CTRL = (short) KeyboardTranslator.VK_LCONTROL;
    private static final short VK_SHIFT = (short) KeyboardTranslator.VK_LSHIFT;
    private static final short VK_ALT = (short) KeyboardTranslator.VK_LMENU;
    private static final short VK_Z = (short) KeyboardTranslator.VK_Z;
    private static final short VK_Y = (short) (KeyboardTranslator.VK_A + ('Y' - 'A'));
    private static final short VK_OEM_PLUS = (short) 0xBB;
    private static final short VK_OEM_MINUS = (short) 0xBD;

    private static final long TAP_MAX_DURATION_MS = 350;
    private static final float TAP_SLOP_DP = 22f;
    private static final float GESTURE_SLOP_DP = 14f;
    private static final float ROTATE_START_DEGREES = 14f;

    private final Host host;
    private final PreferenceConfiguration prefs;
    private final float density;
    private final float xdpi;

    // Estado da caneta
    private boolean stylusHovering;
    private boolean stylusDown;
    private long lastStylusTime = Long.MIN_VALUE / 2;

    // Estado do gesto com dedos
    private boolean gestureActive;
    private boolean rejected;
    private boolean moved;
    private long gestureStartTime;
    private int maxPointers;
    private Mode mode = Mode.NONE;
    private final SparseArray<float[]> downPositions = new SparseArray<>();

    private float startCx, startCy, startSpread, startAngle;
    private int startPointerCount;
    private double zoomAccum, rotateAccum;
    private float lastAngle;
    private short heldModifierKey;
    private byte heldModifierFlag;

    public ArtistInputHandler(Host host, PreferenceConfiguration prefs, DisplayMetrics metrics) {
        this.host = host;
        this.prefs = prefs;
        this.density = metrics.density;
        this.xdpi = metrics.xdpi > 0 ? metrics.xdpi : 160f * metrics.density;
    }

    public boolean isEnabled() {
        return prefs.artistMode;
    }

    private static boolean isStylusTool(int tool) {
        return tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER;
    }

    public static boolean isTouchScreenEvent(MotionEvent event) {
        return (event.getSource() & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN;
    }

    /**
     * Retorna true se o evento foi consumido aqui. Retorna false para deixar o Moonlight
     * tratar o evento normalmente (caneta sozinha).
     */
    public boolean handle(View view, MotionEvent event) {
        int count = event.getPointerCount();
        boolean hasStylus = false, hasFinger = false;
        for (int i = 0; i < count; i++) {
            int tool = event.getToolType(i);
            if (isStylusTool(tool)) hasStylus = true;
            else if (tool == MotionEvent.TOOL_TYPE_FINGER || tool == MotionEvent.TOOL_TYPE_UNKNOWN) hasFinger = true;
            else return false; // mouse etc.: caminho normal
        }

        if (hasStylus) {
            trackStylus(event);
            if (hasFinger) {
                // Caneta e palma no mesmo evento: a palma some, a caneta segue.
                abortGesture();
                host.sendStylusPointers(view, event);
                return true;
            }
            return false; // só caneta: caminho normal do Moonlight
        }

        if (!hasFinger) {
            return false;
        }

        handleFingers(view, event);
        return true;
    }

    private void trackStylus(MotionEvent event) {
        lastStylusTime = event.getEventTime();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_HOVER_ENTER:
            case MotionEvent.ACTION_HOVER_MOVE:
                stylusHovering = true;
                break;
            case MotionEvent.ACTION_HOVER_EXIT:
                stylusHovering = false;
                break;
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                stylusDown = true;
                stylusHovering = false;
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                stylusDown = false;
                break;
            case MotionEvent.ACTION_POINTER_UP:
                // A caneta subiu com a palma ainda na tela
                if (isStylusTool(event.getToolType(event.getActionIndex()))) {
                    stylusDown = false;
                }
                break;
        }
    }

    private boolean stylusNear(long now) {
        if (!prefs.artistPalmRejection) return false;
        if (stylusDown || stylusHovering) return true;
        return now - lastStylusTime < prefs.artistStylusGraceMs;
    }

    private boolean looksLikePalm(MotionEvent event, int index) {
        if (prefs.artistPalmSizeMm <= 0) return false;
        float majorPx = event.getTouchMajor(index);
        if (majorPx <= 0) return false;
        float majorMm = majorPx / xdpi * 25.4f;
        return majorMm >= prefs.artistPalmSizeMm;
    }

    private void handleFingers(View view, MotionEvent event) {
        int action = event.getActionMasked();
        long now = event.getEventTime();

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                resetGesture();
                gestureActive = true;
                gestureStartTime = now;
                maxPointers = 1;
                rememberDown(event, 0);
                if (stylusNear(now) || looksLikePalm(event, 0)) {
                    rejected = true;
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (!gestureActive) {
                    // Começou no meio (ex.: depois da caneta): ignora até soltar tudo
                    gestureActive = true;
                    rejected = true;
                }
                int idx = event.getActionIndex();
                rememberDown(event, idx);
                maxPointers = Math.max(maxPointers, event.getPointerCount());
                if (stylusNear(now) || looksLikePalm(event, idx)) {
                    rejected = true;
                    endMode(view);
                }
                if (mode == Mode.PAN || mode == Mode.ZOOM || mode == Mode.ROTATE) {
                    // Mudou o número de dedos no meio do gesto: encerra para não dar salto
                    endMode(view);
                    mode = Mode.FINISHED;
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!gestureActive || rejected) break;
                for (int i = 0; i < event.getPointerCount(); i++) {
                    if (looksLikePalm(event, i)) {
                        rejected = true;
                        endMode(view);
                        return;
                    }
                }
                if (stylusNear(now) && mode == Mode.NONE) {
                    rejected = true;
                    return;
                }
                updateMoved(event);
                processMotion(view, event);
                break;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                if (!gestureActive) break;
                if ((event.getFlags() & MotionEvent.FLAG_CANCELED) != 0) {
                    rejected = true;
                }
                if (mode == Mode.PAN || mode == Mode.ZOOM || mode == Mode.ROTATE) {
                    endMode(view);
                    mode = Mode.FINISHED;
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                if (!gestureActive) break;
                boolean canceled = (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0;
                boolean hadMode = mode != Mode.NONE;
                endMode(view);
                if (!rejected && !canceled && !moved && !hadMode
                        && now - gestureStartTime <= TAP_MAX_DURATION_MS) {
                    fireTap(view, maxPointers);
                }
                resetGesture();
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                endMode(view);
                resetGesture();
                break;
            }
        }
    }

    private void rememberDown(MotionEvent event, int index) {
        downPositions.put(event.getPointerId(index), new float[]{event.getX(index), event.getY(index)});
    }

    private void updateMoved(MotionEvent event) {
        if (moved) return;
        float slop = TAP_SLOP_DP * density;
        for (int i = 0; i < event.getPointerCount(); i++) {
            float[] p = downPositions.get(event.getPointerId(i));
            if (p == null) continue;
            if (Math.hypot(event.getX(i) - p[0], event.getY(i) - p[1]) > slop) {
                moved = true;
                return;
            }
        }
    }

    // ----- Gestos contínuos -----

    private void processMotion(View view, MotionEvent event) {
        int count = event.getPointerCount();
        float cx = 0, cy = 0;
        for (int i = 0; i < count; i++) { cx += event.getX(i); cy += event.getY(i); }
        cx /= count; cy /= count;

        float spread = 0;
        for (int i = 0; i < count; i++) spread += (float) Math.hypot(event.getX(i) - cx, event.getY(i) - cy);
        spread /= count;

        float angle = count >= 2
                ? (float) Math.toDegrees(Math.atan2(event.getY(1) - event.getY(0), event.getX(1) - event.getX(0)))
                : 0;

        if (mode == Mode.FINISHED) return;

        if (mode == Mode.NONE) {
            if (startPointerCount != count) {
                // Base para medir o gesto
                startPointerCount = count;
                startCx = cx; startCy = cy; startSpread = spread; startAngle = angle;
                return;
            }

            float slop = GESTURE_SLOP_DP * density;
            float panDist = (float) Math.hypot(cx - startCx, cy - startCy);
            float spreadDelta = Math.abs(spread - startSpread);
            float angleDelta = Math.abs(normalizeAngle(angle - startAngle));

            if (count == 1) {
                if (prefs.artistOneFingerPan && panDist > slop) startPan(view, cx, cy);
                return;
            }
            if (count != 2) return; // 3+ dedos só servem para toque

            if (prefs.artistRotateGesture && angleDelta > ROTATE_START_DEGREES
                    && spreadDelta < slop * 2 && panDist < slop * 3) {
                startRotate(view, cx, cy, angle);
            } else if (spreadDelta > slop && spreadDelta > panDist * 0.6f) {
                startZoom(view, cx, cy, spread);
            } else if (panDist > slop) {
                startPan(view, cx, cy);
            }
            return;
        }

        switch (mode) {
            case PAN:
                host.moveCursor(view, cx, cy);
                break;
            case ZOOM:
                updateZoom(spread);
                break;
            case ROTATE:
                updateRotate(angle);
                break;
            default:
                break;
        }
    }

    private static float normalizeAngle(float a) {
        while (a > 180) a -= 360;
        while (a < -180) a += 360;
        return a;
    }

    private void startPan(View view, float cx, float cy) {
        NvConnection conn = host.getConnection();
        mode = Mode.PAN;
        host.moveCursor(view, cx, cy);
        conn.sendKeyboardInput(VK_SPACE, KeyboardPacket.KEY_DOWN, (byte) 0, (byte) 0);
        conn.sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
    }

    private void startZoom(View view, float cx, float cy, float spread) {
        mode = Mode.ZOOM;
        zoomAccum = 0;
        startSpread = Math.max(spread, 1f);
        host.moveCursor(view, cx, cy);
        switch (prefs.artistZoomMode) {
            case "ctrl_wheel":
                holdModifier(VK_CTRL, KeyboardPacket.MODIFIER_CTRL);
                break;
            case "alt_wheel":
                holdModifier(VK_ALT, KeyboardPacket.MODIFIER_ALT);
                break;
            default:
                break;
        }
    }

    private void updateZoom(float spread) {
        // Cada "passo" de zoom corresponde a uma variação fixa na escala da pinça
        double step = Math.log(1.0 + prefs.artistZoomStepPercent / 100.0);
        double total = Math.log(Math.max(spread, 1f) / startSpread);
        int wanted = (int) (total / step);
        int done = (int) zoomAccum;
        int diff = wanted - done;
        if (diff == 0) return;
        zoomAccum = wanted;

        NvConnection conn = host.getConnection();
        boolean in = diff > 0;
        for (int i = 0; i < Math.abs(diff); i++) {
            if ("keys".equals(prefs.artistZoomMode)) {
                tapKey(conn, VK_CTRL, KeyboardPacket.MODIFIER_CTRL, in ? VK_OEM_PLUS : VK_OEM_MINUS);
            } else {
                short amount = (short) (in ? 120 : -120);
                if (prefs.artistInvertZoom) amount = (short) -amount;
                conn.sendMouseHighResScroll(amount);
            }
        }
    }

    private void startRotate(View view, float cx, float cy, float angle) {
        mode = Mode.ROTATE;
        rotateAccum = 0;
        lastAngle = angle;
        host.moveCursor(view, cx, cy);
        holdModifier(VK_SHIFT, KeyboardPacket.MODIFIER_SHIFT);
    }

    private void updateRotate(float angle) {
        rotateAccum += normalizeAngle(angle - lastAngle);
        lastAngle = angle;
        float stepDeg = 15f;
        NvConnection conn = host.getConnection();
        while (Math.abs(rotateAccum) >= stepDeg) {
            boolean cw = rotateAccum > 0;
            rotateAccum -= cw ? stepDeg : -stepDeg;
            short amount = (short) (cw ? -120 : 120);
            if (prefs.artistInvertRotate) amount = (short) -amount;
            conn.sendMouseHighResScroll(amount);
        }
    }

    private void holdModifier(short key, byte flag) {
        heldModifierKey = key;
        heldModifierFlag = flag;
        host.getConnection().sendKeyboardInput(key, KeyboardPacket.KEY_DOWN, (byte) 0, (byte) 0);
    }

    private void releaseModifier() {
        if (heldModifierKey != 0 && host.getConnection() != null) {
            host.getConnection().sendKeyboardInput(heldModifierKey, KeyboardPacket.KEY_UP, (byte) 0, (byte) 0);
            heldModifierKey = 0;
            heldModifierFlag = 0;
        }
    }

    private static void tapKey(NvConnection conn, short modKey, byte modFlag, short key) {
        conn.sendKeyboardInput(modKey, KeyboardPacket.KEY_DOWN, (byte) 0, (byte) 0);
        conn.sendKeyboardInput(key, KeyboardPacket.KEY_DOWN, modFlag, (byte) 0);
        conn.sendKeyboardInput(key, KeyboardPacket.KEY_UP, modFlag, (byte) 0);
        conn.sendKeyboardInput(modKey, KeyboardPacket.KEY_UP, (byte) 0, (byte) 0);
    }

    private void endMode(View view) {
        NvConnection conn = host.getConnection();
        if (conn == null) {
            heldModifierKey = 0;
            if (mode != Mode.NONE) mode = Mode.FINISHED;
            return;
        }
        if (mode == Mode.PAN) {
            conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
            conn.sendKeyboardInput(VK_SPACE, KeyboardPacket.KEY_UP, (byte) 0, (byte) 0);
        }
        releaseModifier();
        if (mode != Mode.NONE) mode = Mode.FINISHED;
    }

    /** Chamado quando a caneta aparece no meio de um gesto. */
    private void abortGesture() {
        if (gestureActive) {
            endMode(null);
            rejected = true;
        }
    }

    private void resetGesture() {
        gestureActive = false;
        rejected = false;
        moved = false;
        maxPointers = 0;
        mode = Mode.NONE;
        startPointerCount = 0;
        downPositions.clear();
    }

    // ----- Toques -----

    private void fireTap(View view, int fingers) {
        switch (fingers) {
            case 2:
                host.sendKeyCombo(new short[]{VK_CTRL, VK_Z});
                feedback(view);
                if (prefs.artistToast) host.showToast("Desfeito");
                break;
            case 3:
                if ("ctrl_shift_z".equals(prefs.artistRedoShortcut)) {
                    host.sendKeyCombo(new short[]{VK_CTRL, VK_SHIFT, VK_Z});
                } else {
                    host.sendKeyCombo(new short[]{VK_CTRL, VK_Y});
                }
                feedback(view);
                if (prefs.artistToast) host.showToast("Refeito");
                break;
            case 4:
                host.toggleKeyboard();
                break;
            case 5:
                host.showMenu();
                break;
            default:
                break;
        }
    }

    private void feedback(View view) {
        if (prefs.artistHaptics && view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    /** Solta tudo que estiver pressionado (ex.: ao perder o foco). */
    public void reset() {
        endMode(null);
        resetGesture();
        stylusDown = false;
        stylusHovering = false;
    }
}
