# Arquitetura

Este documento descreve como o Smart Home Launcher é organizado, por que cada decisão foi
tomada e quais são os limites reais impostos pelo Android. Ele é atualizado a cada etapa.

## Visão geral

```
┌──────────────────────────────────────────────────────────────────────┐
│ :app  — Activity única (HOME), raiz de navegação, injeção manual      │
├───────────────────────────────┬──────────────────────────────────────┤
│ :feature:launcher             │ :feature:settings                    │
│  tela inicial, widgets,       │  central de configurações,           │
│  gaveta de apps, editor,      │  Home Assistant, descoberta de       │
│  painéis                      │  entidades                           │
├───────────────────────────────┴──────────────────────────────────────┤
│ :core:designsystem — tema, vidro (glass), componentes, AutoSizeText   │
├──────────────────────────────────────────────────────────────────────┤
│ :core:data — repositórios: layout/configurações (DataStore JSON),     │
│              rede, apps instalados, cofre de segredos, Home Assistant │
├───────────────────────────────┬──────────────────────────────────────┤
│ :core:model (JVM puro)        │ :core:homeassistant (JVM puro)       │
│  layout, widgets, temas,      │  cliente WebSocket/REST, estados,    │
│  operações puras              │  reconexão, chamadas de serviço      │
└───────────────────────────────┴──────────────────────────────────────┘
```

Regras de dependência:

- `feature:*` nunca depende de outra `feature:*`. A navegação entre elas acontece em `:app`.
- `core:model` e `core:homeassistant` são Kotlin/JVM puros: não conhecem o Android, então
  rodam e são testados na JVM em milissegundos (inclusive contra um servidor WebSocket falso).
- Os widgets só conhecem a interface `WidgetEnvironment` — não sabem de repositórios nem de
  ViewModels. Por isso o mesmo widget funciona na tela inicial, no editor e nas capturas de teste.

## Padrões

| Tema | Escolha | Motivo |
|---|---|---|
| UI | Jetpack Compose + Material 3 (tematizado) | Animações e layouts livres sem XML; Material só como base de componentes. |
| Estado | MVVM: `ViewModel` + `StateFlow` | Ciclo de vida correto, estado sobrevive a rotação. |
| Injeção | Manual (`AppContainer`) | Poucas dependências; dispensa Hilt/Dagger e seu custo de build. |
| Navegação | Pilha própria (enum/estado) | Poucas telas; dispensa navigation-compose. |
| Persistência | DataStore com JSON (kotlinx.serialization) | Escrita atômica, `Flow` reativo, formato legível e exportável (backup). |
| Rede | OkHttp (WebSocket + HTTP) | Uma biblioteca para os dois protocolos do Home Assistant. |

## Modelo de layout

`LayoutDocument → Profile → Page → Widget`.

- Cada widget guarda **um retângulo por orientação** (`portrait` e `landscape`), em **frações**
  da área útil da tela (0..1). O layout acompanha qualquer resolução e densidade, e girar o
  tablet não embaralha a tela: cada orientação tem sua própria disposição.
- `WidgetSpec` é uma hierarquia selada (relógio, data, conectividade, texto, e nas próximas
  etapas luz, clima, câmera…). Cada tipo tem um nome estável no JSON.
- `WidgetStyle` tem campos opcionais: o que for nulo herda do tema do perfil. A tela fica
  consistente até o usuário decidir personalizar um widget específico.
- Toda edição passa por funções puras (`LayoutOps.kt`), o que simplifica desfazer, testar e
  salvar automaticamente.

### Editor (etapa 3)

- O editor trabalha num **rascunho em memória** (`EditorViewModel`): a tela reflete cada ajuste
  na hora — inclusive durante o arraste de um controle deslizante — sem escrever em disco a cada
  pixel. O rascunho é gravado ~0,6 s depois da última mudança, ao tocar em Concluir, ao apertar
  Início e quando o app vai para segundo plano. A gravação roda no escopo do processo e sempre
  grava o estado mais recente, mesmo se duas gravações terminarem fora de ordem.
- **Desfazer/refazer** (`UndoHistory`) guarda cópias do documento (pequeno e imutável). Ajustes
  seguidos no mesmo controle viram um único passo.
- **Encaixe** (`Snapping`): guias nas bordas e centros dos outros widgets e no centro/bordas da
  tela, com prioridade sobre a grade; grade opcional de 6 a 24 colunas com células quadradas.
  O limite de atração é de 10 dp convertidos para frações da tela.
- Durante um gesto, a posição vive só no canvas; ao soltar, vira **um** passo de desfazer.
- No editor os widgets são desenhados exatamente como na tela inicial (mesmo código), com uma
  camada por cima que recebe os toques — a pré-visualização é fiel.

### Persistência

- `files/datastore/layout.json` e `files/datastore/settings.json`.
- Gravação atômica (arquivo temporário + rename) pelo DataStore.
- Arquivo ilegível: uma cópia vai para `datastore/corrompidos/` antes de voltar ao padrão.
- `ignoreUnknownKeys` e valores padrão em todo campo: versões novas e antigas do app abrem o
  mesmo arquivo.
- **Segredos nunca entram nesses arquivos** (ver "Segurança").

## Launcher

- `MainActivity` declara `MAIN + HOME + DEFAULT` (candidata a tela inicial) e `MAIN + LAUNCHER`
  (aparece na lista de apps, para ser aberta antes de virar padrão).
- `launchMode=singleTask`, `clearTaskOnLaunch`, `stateNotNeeded`, `resumeWhilePausing` e
  `configChanges` amplos — o mesmo conjunto usado pelo launcher de referência do Android (Launcher3).
- "Definir como padrão" usa `RoleManager.ROLE_HOME` (Android 10+) e cai para a tela do sistema
  quando a fabricante não oferece o pedido.
- O botão Início com a central aberta fecha painéis e volta à primeira página (`onNewIntent`).
- "Voltar" na tela inicial não faz nada: um launcher nunca se fecha.
- A gaveta de apps usa `LauncherApps` (API oficial para launchers): enxerga perfil de trabalho,
  recebe eventos de instalação/remoção e abre apps com a animação de origem correta.

## Visual

- Tema por perfil: escuro grafite, preto absoluto (OLED), claro ou personalizado, com cor de
  destaque, fonte padrão, opacidade e arredondamento dos cartões.
- Fontes do próprio sistema (fina, leve, média, pesada, condensada, serifada, mono): zero bytes
  de fonte embarcados.
- `AutoSizeText` mede o texto e escolhe o maior tamanho que cabe: é o que permite redimensionar
  um relógio arrastando a borda, em qualquer tela.
- **Glassmorphism:** o Compose não oferece desfoque do que está *atrás* de um elemento. A solução
  adotada (`Backdrop` em `Glass.kt`) é o papel de parede publicar uma versão pré-desfocada de si
  mesmo, e cada cartão desenhar exatamente o recorte que fica atrás dele. O resultado é vidro
  fosco real, em qualquer Android 8+, sem custo de GPU por quadro. (Ativado na etapa 6.)

## Home Assistant (etapa 2)

- **WebSocket** (`/api/websocket`) para tudo que é tempo real: autenticação, `subscribe_entities`
  (estados comprimidos, o mesmo canal que o frontend oficial usa), `call_service`, registros de
  áreas/dispositivos/entidades e eventos personalizados (alertas).
- **REST** apenas onde o WebSocket não serve: imagens e streams de câmera (`/api/camera_proxy*`).
- Reconexão com recuo exponencial e *jitter*, retomada imediata quando a rede volta, e
  ordem de endereços (local/remoto) conforme a rede atual (Wi-Fi/Ethernet → local primeiro).
- Token de acesso de longa duração, cifrado com AES-GCM cuja chave vive no Android Keystore.
  O app não faz backup (`allowBackup=false` e regras de extração vazias): o token nunca sai do
  aparelho.
- `supported_features` com `coalesce_messages` (várias mensagens por quadro); em versões antigas
  sem `subscribe_entities`, o cliente cai para `get_states` + evento `state_changed`.
- Assinaturas feitas por widgets/alertas são **persistentes**: o cliente as refaz a cada reconexão,
  então quem assina não precisa saber que a conexão caiu.
- Token recusado não entra em laço de tentativas: o estado fica em "Acesso negado" até o usuário
  salvar um token novo ou pedir "Tentar agora".
- HTTP sem TLS é aceito (`usesCleartextTraffic`) porque o endereço local típico é
  `http://IP:8123`; a tela de configuração avisa quando o endereço **remoto** não usa HTTPS.
- Código: `core:homeassistant` (cliente puro JVM, testado contra um servidor falso com
  MockWebServer) e `core:data/HomeAssistantRepository` (rede, token, configurações).

### Widgets de dispositivos (etapa 4)

- **Capacidades vêm do próprio aparelho.** `core:homeassistant/HaDevices.kt` lê
  `supported_color_modes` (luzes) e os bits de `supported_features` (clima, cortina, mídia, alarme,
  tempo) e monta os dados de cada serviço. É JVM puro e testado; a interface só mostra o que o
  aparelho aceita — nada de controle que o HA recusaria.
- **Contrato único.** Os widgets só conhecem `WidgetEnvironment` (estado de uma entidade,
  `callService`, previsão, abrir controles). `HomeWidgetEnvironment` liga isso ao `HomeViewModel`;
  os testes usam um ambiente fixo. O mesmo desenho serve à tela, ao editor e às capturas.
- **Toque no cartão inteiro.** O conteúdo registra as ações em `WidgetTapTarget` e o contêiner
  recebe o gesto, então a área de toque é o cartão todo (com retorno tátil no toque longo).
- **Um comando por gesto.** Controles deslizantes só enviam ao soltar; os botões ± do ar agrupam
  toques seguidos (0,8 s) num único `set_temperature`. O valor escolhido fica na tela até o HA
  confirmar (ou volta ao real se ele não confirmar), sem "pular" de volta durante o envio.
- **Erros visíveis.** Falha em `call_service` (sem conexão, serviço recusado) vira um aviso curto
  na tela inicial, com o nome do aparelho.
- **Previsão do tempo** via `weather/subscribe_forecast` (HA 2023.9+), assinatura persistente; em
  versões anteriores, o atributo `forecast`.

### Painéis (etapa 5)

- **Painel rápido** (`panels/QuickPanel.kt`) recebe um `QuickPanelState` pronto e um
  `QuickPanelActions`, sem acessar o sistema direto — assim é testado por captura de tela.
  O estado vem de `DeviceStatusMonitor` (bateria, economia de energia, Wi-Fi e Bluetooth por
  transmissões do sistema, ativas só enquanto o painel está aberto), `NetworkMonitor` e do HA.
- **O que o Android não deixa um app mudar** (Wi-Fi no 10+, Bluetooth no 13+, economia de energia,
  modo escuro do sistema): o painel mostra o estado real e abre o painel/tela do sistema
  (`SystemScreens`), em vez de fingir um interruptor.
- **Brilho em dois níveis.** Sem permissão, `screenBrightness` da janela (vale enquanto a central
  está na tela; é o caso do painel de parede). Com "Modificar configurações do sistema", o controle
  grava no sistema (`SystemBrightness`), inclusive voltar ao automático. Ao arrastar, a janela
  muda na hora (prévia); ao soltar, grava. Na escala pública do Android (0–255): alguns
  fabricantes usam curva própria.
- **Modo noturno** é da central: troca o tema por preto absoluto e usa um brilho próprio, sem
  alterar o tema salvo do perfil.
- **Seta lateral** (`panels/SideHandle.kt`): um gesto decide tocar, segurar, puxar para dentro
  (atalhos) ou arrastar na vertical (posição, salva ao soltar). A área dela é excluída dos gestos
  do sistema (`systemGestureExclusion`) para o "voltar" por gesto não roubar o arraste.
- **Atalhos** (`SideHandleSettings.shortcuts`) guardam só o id da entidade ou o app
  (pacote, classe e número de série do perfil); entidades são desenhadas com o mesmo widget da
  tela inicial (`SpecView`), com os mesmos toques e controles.

### Papel de parede (etapa 6)

- **Modelo** (`core:model/Wallpaper.kt`): tipo (do tema, do app, foto), enquadramento (zoom e
  ponto de foco: a imagem cobre a tela como "center crop" em torno do foco, então o mesmo ajuste
  serve em retrato e paisagem), desfoque, brilho, contraste e escurecimento. Cada perfil guarda
  o principal e os intervalos por horário (o primeiro intervalo que vale ganha).
- **Cálculos puros** (`WallpaperMath`): recorte, arraste do enquadramento, matriz de cor e
  desfoque de caixa em 3 passadas (≈ gaussiano) — todos testados na JVM.
- **Desenho** (`WallpaperBackground`): sem desfoque, a imagem é desenhada direto, nítida, com
  filtro de cor. Com desfoque, uma cópia a 1/4 da tela é desfocada em segundo plano. O vidro usa
  uma cópia a 1/8, desfocada ~28 dp, já com cor e escurecimento; cada cartão desenha o trecho
  que fica atrás dele. Nada é recalculado por quadro, só quando um ajuste muda.
- **Fotos** (`WallpaperRepository`): o seletor de fotos do sistema dispensa permissão; a foto é
  copiada para `files/wallpapers` (lado maior até 2560 px, orientação EXIF aplicada), então não
  depende de continuar na galeria. A câmera grava num arquivo temporário via `FileProvider`
  (só a pasta `cache/capture`). Nomes de arquivo são validados (nada de caminhos arbitrários).
- **Troca por horário** recalcula o fundo a cada minuto com `derivedStateOf`: a tela só recompõe
  quando o fundo realmente muda.

### Alertas (etapa 7)

- **Dois caminhos de entrada**, unidos pelo id do alerta: o evento `smart_home_launcher_alert`
  (sem instalar nada, mas o HA só deixa assinar eventos personalizados com token de
  administrador) e a entidade de evento da integração HACS (chega como mudança de estado,
  que qualquer usuário recebe). Eventos de entidade com mais de 10 minutos são ignorados, e o
  último visto fica em disco — um alerta velho não reaparece ao reabrir o app.
- **Modelo puro** (`core:model/Alerts.kt`): leitura tolerante (`AlertParser`: números como texto,
  nomes em português ou inglês, limites de texto e de botões), fila por prioridade e etiqueta
  (`AlertQueue`), histórico (`AlertHistory`) e preferências. Tudo testado na JVM.
- **`AlertCenter`** (`core:data`) junta as entradas, filtra pelo nome da central (`targets`),
  mantém a fila e o tempo de cada alerta, grava o histórico e executa os botões (a falha volta
  para a tela). **`AlertNotifier`** (app) decide: central na tela → toca o som do Android
  (notificação ou alarme, este repetindo até o alerta sair); fora da tela → notificação no canal
  da prioridade, com imagem e botões (`AlertActionReceiver`), e tela cheia nos críticos quando
  o Android permite.
- **Em segundo plano**: um launcher costuma ficar vivo, mas o Android pode pausar a rede de
  apps fora da tela. Com a opção ligada, `AlertConnectionService` (serviço em primeiro plano,
  tipo `specialUse`) mantém o processo ativo; só pode ser iniciado com a central visível, então
  é religado sempre que ela volta à tela. Sem reinício automático no boot: como tela inicial
  padrão, a central já abre sozinha.
- **Imagens do HA** (`HomeAssistantRepository.fetchImage`): o token vai só para o próprio
  servidor (mesmo esquema, host e porta), nunca para uma URL de terceiros; até 10 MB, reduzidas.
- **Integração HACS** (`custom_components/smart_home_launcher`): a validação fica em
  `payload.py`, sem dependência do HA (testes rápidos); `test_ha.py` carrega a integração num
  Home Assistant de verdade e confere serviços, entidade, evento, configuração e remoção.

### Quiosque e segurança (etapa 8)

- **PIN** (`core:model/Security.kt`): só o hash PBKDF2-HMAC-SHA256 (sal aleatório, 60 mil
  iterações) é guardado, e no `SecretStore` (cifrado com chave do Keystore). Um PIN tem poucas
  combinações; o que segura tentativa e erro é a espera crescente (`PinPolicy`), gravada também
  no cofre — reiniciar o app não zera a contagem.
- **Regras** (`SecuritySettings.needsPin`): sem PIN, nada é protegido; com o modo bloqueado,
  configurações e edição sempre pedem, apps e telas do Android conforme as opções; liberar e
  sair pedem mesmo durante a liberação temporária. Testadas na JVM.
- **Tela inicial**: toda entrada protegida passa por `guarded(ação) { … }` — gestos, menu,
  painel rápido, gaveta, editor, "Personalizar" dos atalhos e o aviso de HA não configurado.
- **Fixação** (`KioskManager` + `MainActivity`): entra em Lock Task quando bloqueada e com a
  opção ligada, sai ao liberar. Com Device Owner, aplica `setLockTaskPackages`,
  `setLockTaskFeatures` (Início e tela de bloqueio sempre; status, energia e notificações
  conforme a escolha) e a tela inicial permanente; refixa ao voltar à tela. Sem Device Owner,
  o Android pede confirmação: pedimos uma vez por bloqueio, sem insistir se a pessoa recusar.

### Brilho inteligente (etapa 9)

- **Regras puras** (`core:model/Brightness.kt`): condições (horário, entidade, valor de sensor,
  luz ambiente, bateria, economia de energia) e ações (brilho, seguir luz ambiente, modo
  noturno, tela escura). `BrightnessRules.evaluate` escolhe a primeira regra ligada cujas
  condições valem; sem dado (HA desconectado, aparelho sem sensor), a condição não vale.
  `effective` junta modo noturno manual > regra (com ajuste manual e tela escura acordada) >
  brilho manual. Testado na JVM, inclusive os exemplos da especificação.
- **Motor** (`BrightnessEngine`): combina minuto do dia, estados só das entidades usadas, sensor
  de luz (média móvel, avisa só mudanças de ~10%), bateria e economia de energia. Tudo
  `WhileSubscribed`: fora da tela, o sensor é desligado e nada é calculado.
- **Aplicação**: as regras agem no brilho da janela da central (funciona sem permissão); o modo
  noturno da regra troca o tema por preto absoluto. A tela escura cobre a tela inicial com preto
  (alertas por cima), e um toque ou um alerta acende por um tempo configurável.

### Câmeras (etapa 10)

- **MJPEG** (`MjpegReader`, JVM e testado; `CameraRepository.live`): lê o multipart do
  `/api/camera_proxy_stream` com ou sem Content-Length, decodifica reduzido e limita a ~8 quadros
  por segundo; reconecta com recuo até 15 s. É o modo dos widgets, do mosaico e dos alertas — o HA
  gera MJPEG para qualquer câmera.
- **HLS** (`camera/stream` pelo WebSocket): o HA devolve um endereço com token próprio; o
  ExoPlayer toca numa `SurfaceView` (sem a biblioteca de interface do media3), mudo por padrão,
  pausado fora da tela. Falhou ou não há stream → MJPEG, avisando na tela.
- **WebRTC** (etapa 13): ver abaixo.
- Imagens e vídeo só correm com a central na tela (`repeatOnLifecycle(STARTED)`).

### Widgets personalizáveis e cartão combinado (etapa 14)

- **Um ponto só para todos os widgets**: `WidgetStyle` ganhou `detail` (simples/padrão/completo),
  `parts` (escolha avulsa; null = as do nível) e `icon` (chave do `IconCatalog`). O
  `WidgetContainer` resolve isso uma vez em `ResolvedWidgetStyle`, e o `DeviceTile`, usado pela
  maioria dos widgets de dispositivo, aplica: esconde ícone, nome, estado, botões (`trailing`) ou
  rodapé, troca o ícone e mostra a linha de detalhes (`info`). Sensor, clima, mídia e tempo têm
  layout próprio e leem as mesmas escolhas. Esmaecido (indisponível, sem conexão) sempre mostra o
  motivo.
- **Padrão = visual de antes**: layouts antigos abrem iguais (campos novos com valor padrão; as
  opções antigas `showIcon` do sensor e `showBrightness` da luz continuam valendo e são ligadas
  junto pelo editor).
- `WidgetCatalog.parts(kind)` diz que partes cada tipo oferece (o editor só mostra essas);
  `IconCatalog` grava chaves estáveis (uma chave desconhecida volta ao ícone padrão).
- **Relógio**: `ClockFrame` junta saudação, data (`DateStyle`) e tempo (`WeatherChip`) em volta de
  qualquer estilo, analógico ou digital, com o alinhamento escolhido.
- **Cartão combinado** (`StackSpec`, tipo `stack`): lista ordenada de `StackItem` (relógio, data,
  saudação, tempo, entidade, texto), cada um com peso conforme o tamanho e teto de fonte por
  tamanho (a hierarquia não depende do comprimento do texto). Entidades respondem ao toque
  conforme o domínio.

### Painel da seta lateral (etapa 16)

- **Seções** (`ShortcutSection`: nome, formato, itens) em `SideHandleSettings.sections`. Enquanto
  for null, `effectiveSections` mostra os atalhos antigos como uma seção só; a primeira edição
  grava as seções e esvazia a lista antiga (sem duplicar). As operações são puras e testadas.
- **Novos atalhos**: `PageShortcut`, `ProfileShortcut` e `ActionShortcut` (`PanelAction`), além de
  entidades e apps. A tela inicial entrega um `SidePanelHost` (páginas, perfis, modo noturno e a
  execução das ações), então o painel continua testável por captura de tela, com um host de teste.
- **Formatos**: cartões (o widget de cada dispositivo; tempo, clima, mídia e câmera na linha
  toda), grandes, lista (toque aciona, toque longo abre os controles) e ícones (4 por linha).
  Itens fora do formato de widget passam por um `ItemView` comum (título, estado, ícone ou app,
  ativo, ausente, toques).
- **Proteções**: trocar de perfil, editar e abrir configurações pedem o PIN como no resto da
  central; abrir app também (etapa 15). O protetor de tela pelo atalho tem estado próprio
  (`manualSaver`), porque o toque que o aciona zeraria o contador de inatividade.

### Apps escolhidos no lugar da gaveta (etapa 15)

- `LauncherBehavior.appDrawerEnabled` (padrão desligado) controla todas as entradas da gaveta:
  deslizar para cima, puxador, "Todos os apps" no menu e a ação "Abrir apps" da seta (que, sem a
  gaveta, abre os atalhos e some das opções).
- Widget **Apps** (`AppsSpec`, tipo `apps`): lista ordenada de `AppShortcut` (o mesmo atalho do
  painel lateral, achado de novo pelo pacote/classe/perfil a cada abertura). `AppGrid.columns`
  escolhe a grade que dá a maior célula para a quantidade e o formato do widget.
- Abrir um app pelo widget ou pelos atalhos passa por `guarded(ProtectedAction.APPS)`: com o modo
  bloqueado e essa proteção marcada, pede o PIN (os atalhos da seta também passaram a pedir).

### Câmeras em tempo real (etapa 13)

- **Sem biblioteca nova**: o vídeo WebRTC é tocado pelo WebView do sistema (Chromium, com
  decodificação por hardware) numa página própria (`assets/webrtc_camera.html`), carregada com
  origem HTTPS fictícia e sem nenhuma navegação ou recurso externo. A ponte JavaScript ↔ Kotlin
  só enfileira eventos; cada sessão tem um número, e eventos de sessões antigas são descartados.
- **Sinalização pelo WebSocket já autenticado** (`HaWebRtc`, JVM e testado):
  `camera/capabilities` (a câmera anuncia `web_rtc`) → `camera/webrtc/get_client_config`
  (servidores ICE) → `camera/webrtc/offer`, assinatura **de uma vez só**
  (`HaConnection.subscribeOnce`: não é refeita ao reconectar, porque a oferta antiga não vale de
  novo) que devolve sessão, resposta e candidatos → candidatos locais em `camera/webrtc/candidate`
  (`WebRtcCall` guarda os que chegam antes da sessão) → `unsubscribe_events` encerra.
- **Sem tela preta e sem travar**: o MJPEG fica por cima até o primeiro quadro WebRTC. Sem
  imagem em 12 s, ou a conexão "failed"/"closed" (ou "disconnected" por mais de 6 s), a sessão
  recomeça; duas falhas sem nunca tocar → MJPEG, com nova tentativa a cada 5 min. Tela cheia:
  WebRTC → HLS → MJPEG, com troca manual entre os disponíveis e som opcional.
- O WebView nunca fica com o toque (o toque abre a tela cheia, como antes) e é destruído ao sair
  da tela; fora dela (`repeatOnLifecycle(STARTED)`) a sessão é encerrada.
- **Testes**: sinalização contra o servidor falso (JVM); fila de candidatos (JVM); e a página do
  player num Chromium de verdade (`tools/webrtc_page_test.js`, com Playwright), com um segundo
  RTCPeerConnection fazendo o papel da câmera: o vídeo precisa chegar e tocar.

### Perfis, backup e OLED (etapa 11)

- **Perfis** (`Profiles.kt`): operações puras sobre o documento; duplicar gera ids novos para
  páginas e widgets (nada compartilhado); o último perfil nunca é removido.
- **Backup** (`BackupCodec` + `BackupRepository`): `backup.json` versionado (versão mais nova é
  recusada com explicação) + `wallpapers/*.jpg`, gravado pelo seletor de arquivos do Android
  (sem permissão de armazenamento). Na leitura, só nomes esperados são aceitos, com limites de
  quantidade e tamanho (contra arquivos malformados ou "bombas" de zip); nada é gravado antes de
  o usuário ver o resumo e confirmar. Token e PIN ficam no cofre e não entram; ao restaurar,
  `merge` mantém o que é do aparelho.
- **OLED**: `PixelShift` percorre 9 posições (±3 dp) a cada N minutos — recompõe só quando o
  deslocamento muda; o protetor de tela usa a última interação observada na passagem inicial
  dos toques (sem consumir nada) e não liga com câmeras, editor, PIN ou alertas na tela.

### Conexão própria pela integração (etapa 12)

- **Pareamento** (`custom_components/.../pairing.py`, `pair_view.py`, `access.py`): **Configurar**
  na integração gera um código (alfabeto sem 0/O/1/I/L, comparado em tempo constante, uso
  único, 10 min, cancelado após 5 erros). `POST /api/smart_home_launcher/pair` é a única rota
  sem autenticação; tem limite por endereço (10 em 10 min) e só responde com um código ativo.
  Em troca do código, a integração cria (uma vez) o usuário **Smart Home Launcher** no grupo de
  usuários comuns — nunca administrador, nunca dono (recusa parear antes da configuração
  inicial do HA) — e um token de longa duração por central (`device_id` estável, gerado no
  aparelho e guardado no cofre, fora dos backups). Parear de novo substitui o token anterior.
- **Revogação**: cada central é um dispositivo; `async_remove_config_entry_device` apaga o token
  dela; remover a integração apaga o usuário e todos os tokens. Usuário desativado por um
  administrador é respeitado (o pareamento é recusado com explicação).
- **Comandos próprios** (`websocket.py`, só para administradores ou o usuário da integração):
  `smart_home_launcher/registry` (áreas, dispositivos e entidades num comando só) e
  `smart_home_launcher/subscribe_alerts` (o `subscribe_events` do HA recusa eventos
  personalizados a quem não é administrador). No app, `HaConnection.fetchRegistry` tenta o
  comando próprio e cai para os `config/*_registry/list`; `AlertCenter` assina os dois caminhos
  de alerta e descarta repetições pelo id.
- **App**: `HaPairing` (`core:homeassistant`, JVM) faz a troca e traduz cada recusa numa
  mensagem; `HaDiscovery` (`core:data`) busca `_home-assistant._tcp` com `NsdManager` só com a
  tela aberta, resolvendo um serviço por vez (antes do Android 14 o sistema recusa resoluções
  simultâneas) e preferindo o IP anunciado (não depende de DNS `.local`). O endereço que
  respondeu ao pareamento é salvo; o outro (local ou remoto) vem do que o próprio HA tem
  configurado.

## Permissões

| Permissão | Quando | Por quê |
|---|---|---|
| `INTERNET` | sempre | Home Assistant. |
| `ACCESS_NETWORK_STATE` | sempre | Estado da rede e escolha de endereço local/remoto. |
| `REQUEST_DELETE_PACKAGES` | sempre | "Desinstalar" na gaveta (o sistema pede confirmação). |
| `<queries>` MAIN/LAUNCHER | sempre | Visibilidade dos apps no Android 11+ (obrigatório para launchers). |
| `POST_NOTIFICATIONS` (concedida pelo usuário, Android 13+) | alertas | Alertas como notificação com a central fora da tela. |
| `USE_FULL_SCREEN_INTENT` (o usuário permite no Android 14+) | alertas | Alertas críticos abrem a central por cima de outros apps. |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` | alertas, opcional | Manter a conexão com o HA com outro app na frente (notificação fixa). |
| `ACCESS_WIFI_STATE` | sempre (normal, sem pedido) | Painel rápido: saber se o Wi-Fi está ligado. |
| `BLUETOOTH` (até Android 11) | sempre (normal, sem pedido) | Painel rápido: saber se o Bluetooth está ligado. |
| `WRITE_SETTINGS` (concedida pelo usuário) | opcional | Brilho do aparelho todo; sem ela, o brilho vale só com a central visível. |
| `SYSTEM_ALERT_WINDOW` | não usada | A seta lateral existe só na central; por cima de outros apps exigiria esta permissão. |
| Device Owner (via `adb`, receptor `KioskAdminReceiver`) | opcional | Modo quiosque integral: Lock Task sem confirmação e tela inicial permanente. |

Não pedimos localização nem armazenamento: papéis de parede usam o seletor de fotos do sistema
e o nome da rede Wi-Fi (que exigiria localização) não é exibido.

## Dependências

| Biblioteca | Uso |
|---|---|
| Compose BOM, UI, Foundation, Material 3 | Interface. |
| material-icons-extended | Ícones (o R8 remove os não usados no release). |
| activity-compose, lifecycle-viewmodel/runtime-compose | Activity, ViewModels, coleta segura de fluxos. |
| datastore | Persistência atômica. |
| kotlinx-serialization-json, kotlinx-coroutines | JSON e concorrência. |
| androidx.exifinterface | Orientação das fotos de papel de parede (inclusive HEIF), com correções que o framework antigo não tem. |
| okhttp | WebSocket e HTTP do Home Assistant. |
| media3-exoplayer(-hls) | Vídeo HLS das câmeras em tela cheia (sem media3-ui). |
| Paparazzi (só testes) | Capturas de tela renderizadas na JVM, verificadas no CI. |

## Limitações reais do Android (e o que fazemos)

- **Wi-Fi e Bluetooth:** desde o Android 10 (Wi-Fi) e 13 (Bluetooth), apps comuns não podem
  ligá-los/desligá-los. O painel abre os painéis rápidos do próprio sistema.
- **Brilho:** o brilho da janela funciona sempre que a central está visível (caso típico de
  painel de parede). Mudar o brilho do sistema exige a permissão especial `WRITE_SETTINGS`.
- **Economia de energia / modo noturno do sistema:** não podem ser alternados por apps comuns;
  oferecemos atalho para as telas do sistema e modos próprios da central.
- **Bloqueio de tela:** sem Device Owner, o Lock Task Mode é a "fixação de tela" do Android, que
  o usuário consegue desfazer. Bloqueio integral só com provisionamento Device Owner.
- **Alertas em segundo plano:** dependem de serviço em primeiro plano; algumas fabricantes
  encerram apps agressivamente — o app orienta a desativar a otimização de bateria.
- **Login OAuth do Home Assistant:** exige uma página pública que declare o `redirect_uri` do app.
  Por isso a conexão usa o pareamento por código da integração (token de longa duração criado
  pela própria integração) ou, sem ela, um token criado no perfil do usuário.
- **Descoberta na rede:** depende de multicast (mDNS). Rede de convidados, VLANs e alguns
  roteadores bloqueiam; aí o endereço é digitado.
- **Certificados autoassinados:** não aceitos nesta versão; use HTTP na rede local ou HTTPS válido.
- **WebRTC fora de casa:** o vídeo vai direto da câmera para a central; fora da rede local isso
  depende de um servidor TURN/STUN configurado no Home Assistant. Sem caminho, a câmera fica nas
  imagens ao vivo (MJPEG), que passam pelo próprio HA.
- **WebView desatualizado:** o tempo real usa o WebView do sistema; aparelhos sem atualizações do
  "Android System WebView" podem não ter WebRTC — aí também cai para MJPEG.
