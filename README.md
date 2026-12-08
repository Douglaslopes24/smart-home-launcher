# Smart Home Launcher

Launcher para Android que transforma a tela inicial em uma central inteligente: relógio,
informações do ambiente, controles do Home Assistant e alertas — tudo em widgets livres, com
visual escuro em vidro fosco, e personalizável pelo próprio usuário.

> **A tela pertence ao usuário.** Cada elemento pode ser escolhido, movido, redimensionado e
> estilizado.

O desenvolvimento é feito em etapas, sempre com o app compilando e funcionando. O que já existe
e o que vem a seguir está em [`docs/ROADMAP.md`](docs/ROADMAP.md); as decisões técnicas, as
permissões e as limitações do Android estão em [`docs/ARQUITETURA.md`](docs/ARQUITETURA.md).

## O que já funciona

- **Launcher de verdade:** pode ser definido como tela inicial padrão; abre no boot e no botão
  Início. Em vez da gaveta com todos os apps do celular, você escolhe os apps que aparecem
  (widget **Apps** e atalhos da seta); a gaveta completa, com busca, perfil de trabalho e
  desinstalação, pode ser religada em Configurações → Launcher.
- **Relógio** em 9 estilos (digitais, neon e analógicos), 12/24 h, segundos, data em três
  formatos, saudação e tempo ao lado da hora, que se ajusta sozinho ao tamanho do widget.
- **Widgets do seu jeito:** simples, padrão ou completo; escolha o que cada um mostra e troque o
  ícone. **Cartão combinado** junta relógio, data, tempo, saudação, sensores e texto.
- **Home Assistant com integração própria** (WebSocket): estados em tempo real, reconexão
  automática, endereço local/remoto conforme a rede, token cifrado no Keystore, teste de conexão
  e descoberta de entidades por tipo e área.
- **Widgets do Home Assistant:** sensores, tempo com previsão, luzes (brilho, temperatura de cor
  e cor), ar-condicionado, interruptores, cenas e scripts, cortinas, mídia e alarme. Cada controle
  segue o que o aparelho realmente suporta.
- **Data**, **estado da rede e da conexão com o HA** e rótulos de texto.
- **Temas:** grafite, preto absoluto (OLED), claro e personalizado; cor de destaque, fonte,
  opacidade e arredondamento dos cartões.
- **Papel de parede:** foto da galeria ou da câmera, ou um dos fundos do app; enquadramento,
  desfoque, brilho, contraste e escurecimento; troca automática por horário. Os cartões ganham
  vidro fosco de verdade sobre o fundo.
- **Perfis e backup:** vários perfis com troca rápida; backup e restauração num arquivo .zip.
- **Proteção para telas OLED:** deslocamento de pixels e protetor de tela.
- **Câmeras em tempo real:** vídeo WebRTC direto da câmera, sem atraso perceptível, nos widgets,
  nos mosaicos e na tela cheia (com som opcional); sem suporte, cai sozinho para HLS ou imagens
  ao vivo (MJPEG). Abertura automática por alertas.
- **Brilho inteligente:** regras por horário, luz ambiente, lâmpadas e sensores do Home
  Assistant, bateria e economia de energia; modo noturno e tela escura programados.
- **Modo bloqueado com PIN** para painéis de parede: protege configurações, edição e apps;
  fixação da central na tela; quiosque integral com Device Owner.
- **Alertas do Home Assistant** na tela: faixa, cartão ou tela cheia, com imagem, câmera, som,
  prioridade e botões que acionam a casa; notificações e conexão em segundo plano opcionais;
  histórico. Integração própria para o Home Assistant via HACS.
- **Painel rápido** (deslize para baixo): conexão com o Home Assistant e "Tentar agora", brilho,
  internet, Wi-Fi, Bluetooth, modo noturno, economia de energia, tela sempre ligada, tema e dados
  do aparelho.
- **Painel da seta lateral:** cabeçalho com hora, data, tempo e estado da conexão; seções com
  nome e formato próprio (cartões, lista, ícones ou grandes), em sequência ou em abas; atalhos para
  dispositivos do Home Assistant, apps, páginas, perfis e ações da central (modo noturno, câmeras,
  bloquear, protetor de tela, painel rápido, editar, configurações, reconectar).
- **Editor visual da tela:** arraste, redimensione, alinhe (guias e grade), configure, duplique,
  oculte, exclua e reordene widgets; adicione, renomeie e reordene páginas; desfazer/refazer e
  salvamento automático.
- **Páginas** com deslize lateral; layout separado para retrato e paisagem.
- **Tela cheia**, **tela sempre ligada** e **orientação fixa** para painéis de parede.

## Conectar ao Home Assistant

### Pela integração (recomendado)

A integração **Smart Home Launcher** (pasta `custom_components/`, versão 0.2.0 ou mais nova) dá a
cada central um acesso próprio, sem copiar token:

1. **Instale a integração pelo HACS:** HACS → menu ⋮ → *Repositórios personalizados* → adicione
   este repositório com o tipo **Integração** → instale **Smart Home Launcher** → reinicie o
   Home Assistant (2024.12 ou mais novo).
2. Em **Configurações → Dispositivos e serviços → Adicionar integração**, escolha
   **Smart Home Launcher** (uma vez só).
3. Na integração, toque em **Configurar**: aparece um **código de 8 caracteres**, válido por
   10 minutos e de uso único.
4. Na central: **Configurações → Home Assistant → Conectar pela integração**. O Home Assistant da
   rede aparece sozinho na lista (ou digite o endereço); digite o código e o nome da central e
   toque em **Conectar**. Endereço local, remoto e acesso são salvos de uma vez.
5. Em **Descobrir e selecionar entidades**, marque o que pretende usar nos widgets.

O que a integração faz por trás:

- Cria um usuário **Smart Home Launcher** *sem* poder de administrador (só controla e lê a casa,
  não mexe em configuração) e um token exclusivo para cada central.
- Cada central vira um **dispositivo** da integração. **Excluir o dispositivo corta o acesso
  daquela central na hora**; remover a integração apaga o usuário e todos os tokens.
- Código errado tem limite: 5 erros cancelam o código, e mais de 10 tentativas em 10 minutos de
  um mesmo endereço são recusadas.
- Entrega áreas, dispositivos e alertas em tempo real a esse usuário, coisas que o Home Assistant
  normalmente só libera para administradores.
- Se um administrador desativar o usuário Smart Home Launcher, o pareamento é recusado (não cria
  outro por baixo dos panos).

A busca na rede usa o anúncio que o próprio Home Assistant faz (zeroconf). Rede de convidados,
VLAN separada ou roteador que bloqueia multicast escondem o anúncio; nesses casos, digite o
endereço.

### Manual, com token (avançado)

Sem a integração: no Home Assistant, seu perfil → **Segurança** → **Tokens de acesso de longa
duração** → Criar token. Na central, abra **Conexão manual com token (avançado)**, informe os
endereços, cole o token, toque em **Testar** e depois em **Salvar e conectar**. Com um token de
usuário comum, os alertas por evento só chegam com a integração instalada.

## Câmeras em tempo real

O modo **Tempo real** (padrão do widget de câmera) usa WebRTC, o mesmo caminho do painel do
Home Assistant: o vídeo vem direto da câmera para a central, com atraso de fração de segundo.
Precisa de Home Assistant 2024.11 ou mais novo, que já traz o go2rtc, com a câmera vinda de uma
integração que fornece stream (RTSP/ONVIF, Reolink, Tapo, UniFi…), ou de uma integração com
WebRTC nativo (Nest, por exemplo).

- Enquanto o tempo real conecta, a câmera já mostra imagens ao vivo, sem tela preta. O selo
  **TEMPO REAL** (verde) indica o vídeo WebRTC; **AO VIVO** (vermelho), as imagens MJPEG.
- Sem suporte na câmera, ou sem caminho de rede até ela (por exemplo, fora de casa sem servidor
  TURN), fica nas imagens ao vivo e tenta o tempo real de novo a cada 5 minutos.
- No mosaico, até 4 câmeras vão em tempo real; com mais, todas usam imagens ao vivo, porque cada
  vídeo ocupa um decodificador de hardware do tablet.
- Em cada widget, escolha **Tempo real**, **Imagens ao vivo** ou **Foto periódica** (a mais leve).

## Modo bloqueado e quiosque

Em **Configurações → Segurança**: defina um PIN e ligue o **modo bloqueado**. Configurações,
edição da tela e (se marcado) apps e telas do Android passam a pedir o PIN; os controles da
casa continuam livres. No menu do toque longo ficam **Liberar tela**, **Bloquear tela** e
**Retornar ao launcher do Android**.

**Fixar a central na tela** usa o Lock Task Mode do Android:

- **Sem Device Owner** é a "fixação de app": o Android pede confirmação e a pessoa consegue
  desfazer (Voltar + Recentes). Evita saídas acidentais, não é bloqueio total.
- **Com Device Owner** a fixação é total e a central vira a tela inicial permanente. Num aparelho
  dedicado e **sem contas**, com depuração USB, rode o comando mostrado na seção Segurança
  (`adb shell dpm set-device-owner <pacote>/br.smarthome.launcher.kiosk.KioskAdminReceiver`).
  Para desfazer: **Deixar de ser Device Owner**, na mesma seção.

## Alertas do Home Assistant

**Com a integração (recomendado, funciona com qualquer usuário):** no HACS, adicione este
repositório como *repositório personalizado* do tipo **Integração**, instale **Smart Home
Launcher**, reinicie o Home Assistant e adicione a integração em **Configurações → Dispositivos e
serviços**. Nas automações, use a ação `smart_home_launcher.send_alert`:

```yaml
action: smart_home_launcher.send_alert
data:
  title: Porta aberta
  message: A porta da frente está aberta há 5 minutos
  priority: high            # low, normal, high, critical
  camera: camera.entrada    # imagem da câmera no alerta
  actions:
    - title: Trancar
      service: lock.lock
      data:
        entity_id: lock.porta_frente
```

**Sem a integração:** dispare o evento `smart_home_launcher_alert` com os mesmos campos em
`event_data` — nesse caso, o token configurado na central precisa ser de um administrador.
Centrais conectadas pela integração recebem os alertas pelo comando próprio dela
(`smart_home_launcher/subscribe_alerts`), sem precisar de administrador.

Para apagar um alerta, use `smart_home_launcher.clear_alert` (ou `clear: true`) com a mesma
`tag`. Com `targets`, só as centrais com esses nomes mostram o alerta (o nome fica em
**Configurações → Alertas**, onde também estão aparência, histórico, alerta de teste e a opção de
manter a conexão com o app fechado).

## Editar a tela

Toque longo na tela → **Editar tela inicial**.

- **Tocar** num widget seleciona; **arrastar** move; as **alças** redimensionam; **dois toques**
  abrem a configuração.
- **Widget → Home Assistant:** escolha o tipo e depois a entidade (com busca; as marcadas na
  descoberta aparecem primeiro). Na configuração do widget dá para trocar a entidade e o nome exibido.
- Barra inferior: **Widget** (adicionar), **Páginas** (criar, renomear, reordenar, excluir) e
  **Grade** (encaixe e guias). Com um widget selecionado: configurar, duplicar, ocultar,
  frente/trás e excluir.
- Topo: **desfazer**, **refazer**, **visualizar** (esconde as ferramentas) e **Concluir**.
- Tudo é salvo sozinho. Retrato e paisagem têm disposições próprias; em **Páginas** dá para
  copiar uma para a outra.

### Apps escolhidos (sem gaveta)

A central não mostra a gaveta com todos os apps do aparelho: adicione o widget **Apps** e escolha
quais aparecem e em que ordem. Os ícones se ajustam ao tamanho do widget, com ou sem nome e
colunas automáticas ou fixas. App desinstalado aparece apagado, com o nome salvo. No modo
bloqueado, abrir um app pede o PIN (se marcado em Segurança). Para voltar a ter a gaveta
completa: **Configurações → Launcher → Gaveta com todos os apps**.

### Painel da seta lateral

Toque na seta (ou arraste-a para dentro) e use **Personalizar**:

- **Painel:** cabeçalho com hora, data e conexão (e o tempo de uma entidade `weather`), largura
  (estreito, médio ou largo), **seções em abas** e **fechar ao abrir** (depois de um app, uma
  página, um perfil ou uma ação; tocar em dispositivos mantém o painel aberto).
- **Seções:** crie quantas quiser ("Favoritos", "Sala", "Cenas"…), dê nome, escolha o formato
  (**Cartões** com o widget de cada dispositivo, **Lista** compacta, **Ícones** redondos ou
  **Grandes**) e reordene seções e itens.
- **Itens:** dispositivos do Home Assistant (toque aciona, toque longo abre os controles), apps,
  páginas, perfis e ações da central. Página ou perfil que não existe mais aparece apagado.
- **Seta:** lado, tamanho, aparência, opacidade, posição, animação e o que fazem o toque e o
  toque longo.

Os atalhos que você já tinha viram a primeira seção, sem perder nada.

### Personalizar cada widget

Na configuração de um widget, a seção **O que mostrar** tem:

- **Nível de detalhe:** *Simples* (ícone, nome e estado, em letras maiores), *Padrão* (com
  botões e barras) ou *Completo* (mais detalhes, como última mudança, temperatura de cor,
  ventilação do ar e vento ou sensação térmica do tempo).
- **Cada parte uma a uma:** ícone, nome, estado, botões, barra ou previsão e detalhes extras.
  Nome e estado não somem os dois ao mesmo tempo.
- **Trocar o ícone:** cerca de 60 ícones em grupos (luz, clima, cômodos, aparelhos, segurança e
  área externa), ou o padrão, que muda com o estado.

**Relógio:** nove estilos (incluindo *Neon* e *Hora e minuto em cores*), segundos, data em três
formatos, saudação ("Bom dia"…), tempo ao lado da hora (ícone e temperatura de uma entidade
`weather`) e alinhamento.

**Cartão combinado:** vários itens num cartão só (relógio, data, saudação com nome, tempo,
entidades e texto), um embaixo do outro ou lado a lado, cada um pequeno, médio ou grande, com ou
sem ícones. Entidades no cartão respondem ao toque (ligar/desligar, executar ou abrir os controles).

## Gestos

| Gesto | Ação |
|---|---|
| Deslizar para cima | Gaveta de apps (só com ela ligada em Configurações → Launcher) |
| Deslizar para baixo | Painel rápido |
| Tocar / segurar a seta lateral | Ações escolhidas (padrão: atalhos / painel rápido) |
| Arrastar a seta para dentro | Painel de atalhos |
| Arrastar a seta ao longo da borda | Muda a posição dela |
| Deslizar para os lados | Trocar de página |
| Toque longo na tela | Menu da tela inicial (apps, editar, configurações) |
| Toque em luz, interruptor, cena ou script | Aciona (liga/desliga, executa) |
| Toque longo na luz (ou botão de ajuste) | Brilho, temperatura de cor e cor |
| Toque em ar-condicionado, cortina, mídia ou alarme | Controles completos (modos, posição, volume, teclado…) |
| Botão Início | Fecha o que estiver aberto e volta à primeira página |

## Instalar

Baixe o APK em **Actions → última execução → Artifacts** (`smart-home-launcher-apk`), ou nas
Releases quando houver uma tag `v*`. No celular, permita "instalar apps desconhecidos" para o
navegador ou gerenciador de arquivos. Depois, em **Configurações → Launcher → Definir como
launcher padrão**.

- `smart-home-launcher-debug.apk` instala ao lado do release (id `br.smarthome.launcher.debug`).
- O release do CI é assinado com uma chave de debug gerada a cada execução, salvo se você
  configurar uma chave própria (abaixo). Por isso, para atualizar entre builds do CI pode ser
  preciso desinstalar antes.

## Compilar

Requer JDK 17+ e Android SDK (plataforma 35).

```bash
./gradlew assembleDebug                 # app/build/outputs/apk/debug/
./gradlew assembleRelease               # app/build/outputs/apk/release/
./gradlew :core:model:test :core:homeassistant:test testDebugUnitTest   # testes
./gradlew verifyPaparazziDebug          # compara as capturas de tela com as de referência
./gradlew recordPaparazziDebug          # regrava as capturas após mudanças visuais intencionais
```

Abra a pasta no Android Studio (Ladybug ou mais novo) para editar e depurar.

### Assinatura própria

Defina `SHL_KEYSTORE_PATH`, `SHL_KEYSTORE_PASSWORD`, `SHL_KEY_ALIAS` e `SHL_KEY_PASSWORD` ao
compilar. No GitHub, crie os secrets `SHL_KEYSTORE_BASE64` (o `.jks` em base64),
`SHL_KEYSTORE_PASSWORD`, `SHL_KEY_ALIAS` e `SHL_KEY_PASSWORD` — o workflow usa-os sozinho.

## Estrutura

```
app/                  Activity (HOME), navegação, injeção de dependências
core/model/           modelo do layout e operações puras (JVM)
core/homeassistant/   cliente do Home Assistant (JVM)
core/designsystem/    tema, vidro, componentes
core/data/            persistência, rede, apps instalados, segredos
feature/launcher/     tela inicial, widgets, gaveta
feature/settings/     central de configurações
custom_components/    integração para o Home Assistant (HACS)
integration_tests/    testes da integração (pytest; num Home Assistant real se disponível)
docs/                 arquitetura e roteiro
```
