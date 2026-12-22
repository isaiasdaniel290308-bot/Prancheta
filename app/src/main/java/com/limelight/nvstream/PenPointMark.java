package com.limelight.nvstream;

import com.limelight.nvstream.jni.MoonBridge;

/**
 * Prancheta: impede o Sunshine de juntar pontos da caneta.
 *
 * Quando vários pontos esperam na fila (rede em rajada, PC ocupado), o Sunshine funde os
 * seguidos num só e guarda apenas o último (input.cpp, batch de SS_PEN_PACKET). O traço perde
 * o meio e a curva sai em linha quebrada. Ele só para de juntar quando os botões da caneta
 * mudam de um ponto para o outro, então aqui um bit de botão que não existe (0x40) alterna a
 * cada ponto. O Sunshine e o Apollo só leem os bits 0x01, 0x02 e 0x04: o bit extra não aperta
 * nada no PC.
 */
public class PenPointMark {
    static final byte MARK = 0x40;

    private boolean on = false;

    public byte mark(byte eventType, byte penButtons) {
        // tocar, levantar e cancelar o Sunshine já não junta
        if (eventType != MoonBridge.LI_TOUCH_EVENT_MOVE && eventType != MoonBridge.LI_TOUCH_EVENT_HOVER) {
            return penButtons;
        }
        on = !on;
        return on ? (byte) (penButtons | MARK) : penButtons;
    }
}
