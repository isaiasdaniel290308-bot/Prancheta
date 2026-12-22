package com.limelight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.limelight.nvstream.PenPointMark;
import com.limelight.nvstream.jni.MoonBridge;

import org.junit.Test;

/** Prancheta: pontos seguidos da caneta nunca saem com os mesmos botões, senão o Sunshine os junta. */
public class PenPointMarkTest {
    private static final int REAL_BUTTONS = 0x07;

    @Test
    public void consecutivePointsAlwaysDiffer() {
        PenPointMark mark = new PenPointMark();
        for (byte type : new byte[]{MoonBridge.LI_TOUCH_EVENT_MOVE, MoonBridge.LI_TOUCH_EVENT_HOVER}) {
            byte last = mark.mark(type, (byte) 0);
            for (int i = 0; i < 100; i++) {
                byte now = mark.mark(type, (byte) 0);
                assertNotEquals(last, now);
                last = now;
            }
        }
    }

    @Test
    public void realButtonsAreKept() {
        PenPointMark mark = new PenPointMark();
        for (int i = 0; i < 16; i++) {
            byte buttons = (byte) (i & REAL_BUTTONS);
            assertEquals(buttons, mark.mark(MoonBridge.LI_TOUCH_EVENT_MOVE, buttons) & REAL_BUTTONS);
            assertEquals(buttons, mark.mark(MoonBridge.LI_TOUCH_EVENT_DOWN, buttons));
            assertEquals(buttons, mark.mark(MoonBridge.LI_TOUCH_EVENT_UP, buttons));
        }
    }
}
