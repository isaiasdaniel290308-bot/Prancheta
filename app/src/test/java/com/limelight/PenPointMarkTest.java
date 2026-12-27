package com.limelight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.limelight.nvstream.PenPointMark;
import com.limelight.nvstream.jni.MoonBridge;

import org.junit.Test;

/** Prancheta: os pontos do traço chegam todos ao PC e nada aperta o botão lateral sozinho. */
public class PenPointMarkTest {

    /** Imita o Sunshine/Apollo no Windows: junta pontos em rajada e aplica as regras de botão e ferramenta. */
    private static class Host {
        int received = 0;
        boolean barrel = false, everBarrel = false, eraser = false;
        private byte[] waiting = null;

        void packet(byte event, byte tool, byte buttons) {
            byte[] p = {event, tool, buttons};
            if (waiting != null) {
                boolean movable = waiting[0] == MoonBridge.LI_TOUCH_EVENT_MOVE || waiting[0] == MoonBridge.LI_TOUCH_EVENT_HOVER;
                boolean same = movable && waiting[0] == event && waiting[2] == buttons && waiting[1] == tool;
                if (!same) {
                    inject(waiting);
                }
            }
            waiting = p;
        }

        void flush() {
            if (waiting != null) {
                inject(waiting);
            }
            waiting = null;
        }

        private void inject(byte[] p) {
            received++;
            barrel = p[2] != 0;               // if (pen.penButtons) PEN_FLAG_BARREL
            everBarrel |= barrel;
            if (p[1] == MoonBridge.LI_TOOL_TYPE_PEN) eraser = false;
            if (p[1] == MoonBridge.LI_TOOL_TYPE_ERASER) eraser = true;
        }
    }

    private static void send(PenPointMark mark, Host host, byte event, byte tool, int buttons) {
        host.packet(event, mark.tool(event, tool), (byte) buttons);
    }

    @Test
    public void everyStrokePointArrivesAndNoButtonIsPressed() {
        PenPointMark mark = new PenPointMark();
        Host host = new Host();
        send(mark, host, MoonBridge.LI_TOUCH_EVENT_DOWN, MoonBridge.LI_TOOL_TYPE_PEN, 0);
        for (int i = 0; i < 500; i++) {
            send(mark, host, MoonBridge.LI_TOUCH_EVENT_MOVE, MoonBridge.LI_TOOL_TYPE_PEN, 0);
        }
        send(mark, host, MoonBridge.LI_TOUCH_EVENT_UP, MoonBridge.LI_TOOL_TYPE_PEN, 0);
        host.flush();
        assertEquals(502, host.received);
        assertFalse(host.everBarrel);
        assertFalse(host.eraser);
    }

    @Test
    public void hoverIsMergedSoTheCursorDoesNotFallBehind() {
        PenPointMark mark = new PenPointMark();
        Host host = new Host();
        for (int i = 0; i < 500; i++) {
            send(mark, host, MoonBridge.LI_TOUCH_EVENT_HOVER, MoonBridge.LI_TOOL_TYPE_PEN, 0);
        }
        host.flush();
        assertEquals(1, host.received);
        assertFalse(host.everBarrel);
    }

    @Test
    public void eraserStaysEraserAndSideButtonStaysPressed() {
        PenPointMark mark = new PenPointMark();
        Host host = new Host();
        send(mark, host, MoonBridge.LI_TOUCH_EVENT_DOWN, MoonBridge.LI_TOOL_TYPE_ERASER, MoonBridge.LI_PEN_BUTTON_PRIMARY);
        for (int i = 0; i < 50; i++) {
            send(mark, host, MoonBridge.LI_TOUCH_EVENT_MOVE, MoonBridge.LI_TOOL_TYPE_ERASER, MoonBridge.LI_PEN_BUTTON_PRIMARY);
            host.flush();
            assertTrue(host.eraser);
            assertTrue(host.barrel);
        }
    }

    @Test
    public void everyNewStrokeStartsTheSameWay() {
        PenPointMark mark = new PenPointMark();
        for (int s = 1; s < 6; s++) {
            assertEquals(MoonBridge.LI_TOOL_TYPE_PEN, mark.tool(MoonBridge.LI_TOUCH_EVENT_DOWN, MoonBridge.LI_TOOL_TYPE_PEN));
            for (int i = 0; i < s; i++) {
                assertEquals(i % 2 == 0 ? MoonBridge.LI_TOOL_TYPE_UNKNOWN : MoonBridge.LI_TOOL_TYPE_PEN,
                        mark.tool(MoonBridge.LI_TOUCH_EVENT_MOVE, MoonBridge.LI_TOOL_TYPE_PEN));
            }
        }
    }
}
