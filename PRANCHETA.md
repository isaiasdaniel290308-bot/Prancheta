# Prancheta

Fork do [Artemis](https://github.com/ClassicOldSong/moonlight-android) (Moonlight para Android) para usar o tablet como mesa digitalizadora com Sunshine/Apollo.

## O que muda
- **Modo artista** (ligado por padrão): os dedos nunca chegam ao PC como toque; viram gestos.
- **Rejeição de palma**: dedos ignorados enquanto a S Pen está perto da tela e por um tempo depois que ela sai; contatos grandes (palma) ignorados; toques que o Android marca como palma ignorados; se caneta e palma estão juntas, só a caneta passa.
- **Programa de desenho**: Photoshop (padrão) ou Clip Studio, trocável no menu de 5 dedos durante a transmissão.
- **Gestos**:
  - 2 dedos tocando: desfazer (Ctrl+Z)
  - 3 dedos tocando: refazer (Photoshop: Ctrl+Shift+Z · Clip Studio: Ctrl+Y)
  - 4 dedos: teclado · 5 dedos: menu
  - arrastar com 2 dedos: mover a tela (Espaço + arrastar)
  - pinça: zoom (Photoshop: Alt+roda · Clip Studio: roda)
  - girar 2 dedos: girar a tela (só no Clip Studio, Shift + roda)
- Instala ao lado do Artemis (ID `com.limelight.prancheta`).

Ajustes em Configurações → **Prancheta · desenho**.

A caneta usa os eventos de caneta do Sunshine (pressão e inclinação). Em hosts sem suporte a caneta, ela vira mouse.

## Interface
Visual "nanquim e papel": preto e branco, sem cor de destaque (a cor fica para o desenho). Fontes Bricolage Grotesque e Geist (licença OFL, em `licenses/`).
- Início com cartões de PC e a escolha "Gestos para".
- Programas em cartões; o aberto fica em destaque. Photoshop e Clip Studio trocam os gestos sozinhos.
- Menu de 5 dedos como painel lateral; aviso "Desfeito"/"Refeito" no topo.
