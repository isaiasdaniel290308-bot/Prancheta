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

## Conexão e atraso
- **Cabo primeiro:** com a Ancoragem USB ligada, o app procura o PC na ponta do cabo e usa esse caminho mesmo com o Wi-Fi ligado. O cartão do PC, o aviso ao conectar e o menu de 5 dedos dizem "cabo" ou "Wi-Fi".
- **Quadro na hora:** no modo artista, cada quadro vai para a tela assim que é decodificado. O Artemis força o modo equilibrado, que espera um ciclo da tela. Dá para desligar em Configurações → Desenho.
- **Todos os pontos da caneta:** o Sunshine junta os pontos que chegam em rajada e guarda só o último, e a curva sai em linha quebrada. No traço, cada ponto vai com uma marca que impede isso (`PenPointMark`): a ferramenta alterna entre a verdadeira e "desconhecida". Com a caneta no ar os pontos são juntados de propósito, para o cursor não ficar para trás. Não precisa mudar nada no Sunshine nem no Apollo.
- **Nunca marcar pelos botões:** no Windows, qualquer bit de botão diferente de zero vira "botão lateral apertado". A build 7 fazia isso e o anel da caneta piscava, abria o clique direito e travava o Krita.
