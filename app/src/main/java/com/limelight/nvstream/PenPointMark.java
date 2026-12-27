package com.limelight.nvstream;

import com.limelight.nvstream.jni.MoonBridge;

/**
 * Prancheta: impede o Sunshine e o Apollo de juntar os pontos do traço.
 *
 * Quando vários pontos esperam na fila (rede em rajada, PC ocupado), o PC funde os seguidos num
 * só e guarda apenas o último (input.cpp, batch de SS_PEN_PACKET). O traço perde o meio e a
 * curva sai em linha quebrada. Ele só para de juntar quando os botões ou a ferramenta mudam de
 * um ponto para o outro.
 *
 * Os botões NÃO podem ser usados para isso: no Windows qualquer bit diferente de zero vira
 * "botão lateral apertado" (platform/windows/input.cpp: if (pen.penButtons) PEN_FLAG_BARREL).
 * A build 7 fazia isso: o anel da caneta piscava, o clique direito disparava sozinho e o
 * programa de desenho travava.
 *
 * Aqui a ferramenta alterna entre a verdadeira e "desconhecida", que os dois tratam como "deixe
 * a ferramenta como está". A caneta continua caneta e a borracha continua borracha.
 */
public class PenPointMark {
    private boolean on = false;

    /** Ferramenta a mandar neste ponto. */
    public byte tool(byte eventType, byte toolType) {
        // Tocar e levantar o PC já não junta. No ar só importa a posição mais nova, então ali
        // juntar é bom: evita fila e o cursor não fica para trás.
        if (eventType != MoonBridge.LI_TOUCH_EVENT_MOVE) {
            on = false;
            return toolType;
        }
        on = !on;
        return on ? MoonBridge.LI_TOOL_TYPE_UNKNOWN : toolType;
    }
}
