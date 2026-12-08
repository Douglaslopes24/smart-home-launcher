# Roteiro de implementação

Cada etapa termina com o app compilando, os testes passando e o APK gerado pelo CI.
Marcado = entregue e testado. O que não está marcado ainda não existe no app (e não aparece
na interface — nada de botões sem ação).

## Etapa 0 — Análise e arquitetura ✅
- [x] Análise do repositório (vazio) e decisão de estrutura
- [x] Arquitetura modular, permissões, dependências e limitações documentadas

## Etapa 1 — Fundação ✅
- [x] Projeto Gradle modular (`app`, `core:*`, `feature:*`) com catálogo de versões
- [x] Launcher: candidato a tela inicial (HOME), definir como padrão, botão Início, voltar bloqueado
- [x] Gaveta de apps com busca, perfil de trabalho, informações e desinstalação
- [x] Design system: temas (grafite, OLED, claro, personalizado), vidro, componentes
- [x] Relógio: 7 estilos (digital fino/forte/mono/empilhado/anel, analógico clássico/minimalista),
      12/24 h, segundos, data, animações; tamanho automático
- [x] Data e dia da semana; estado real da rede
- [x] Páginas com deslize lateral e indicador
- [x] Persistência atômica do layout e das configurações
- [x] Configurações: Aparência, Launcher (tela cheia, tela ligada, orientação), Informações
- [x] CI: testes, capturas de tela verificadas, APK debug e release

## Etapa 2 — Integração Home Assistant ✅
- [x] Cliente WebSocket próprio: autenticação, `subscribe_entities` (com retorno a `get_states` +
      `state_changed` em HA antigo), `call_service`, `fire_event`, registros de áreas/dispositivos/entidades
- [x] Assinaturas persistentes (refeitas a cada reconexão) e agrupamento de mensagens (`coalesce_messages`)
- [x] Reconexão automática com recuo exponencial, retomada imediata quando a rede volta,
      endereço local/remoto conforme a rede; 20 testes contra um Home Assistant falso
- [x] Token cifrado (AES-256-GCM, chave no Android Keystore), fora de qualquer backup
- [x] Tela de conexão: endereços, token, testar, estado ao vivo, tentar novamente, apagar dados
- [x] Descoberta de entidades por tipo/área com busca e seleção
- [x] Indicador de conexão (verde/azul/amarelo/vermelho) no widget de conectividade; toque para
      reconectar ou abrir a configuração

## Etapa 3 — Editor visual ✅
- [x] Modo de edição pelo menu da tela inicial; pré-visualização fiel (mesmo desenho da tela real)
- [x] Arrastar, redimensionar por 8 alças, grade opcional (6–24 colunas) e guias de alinhamento
- [x] Configurar (conteúdo e aparência de cada tipo, com prévia ao vivo), duplicar, ocultar/mostrar,
      excluir, trazer para frente/enviar para trás
- [x] Adicionar widgets (catálogo) e páginas; renomear, reordenar, excluir páginas
- [x] Copiar a disposição de retrato para paisagem (e vice-versa)
- [x] Desfazer/refazer, aviso com "Desfazer" ao excluir, salvamento automático
- [x] Modo "visualizar" sem as ferramentas; painéis lateral (paisagem) ou inferior/superior (retrato)

## Etapa 4 — Widgets de dispositivos ✅
- [x] Sensor: qualquer `sensor`/`binary_sensor`, com unidade, casas decimais e estados traduzidos
      pela classe do dispositivo (porta aberta/fechada, movimento…)
- [x] Tempo: condição, temperatura, umidade e previsão diária ou por hora (`weather/subscribe_forecast`,
      com retorno ao atributo `forecast` de versões antigas do HA)
- [x] Iluminação: toque liga/desliga, barra de brilho; controles completos (brilho, temperatura de cor,
      matiz, saturação, atalhos de cor) só quando a lâmpada suporta (`supported_color_modes`).
      Grupos de luz do HA são entidades `light` e funcionam igual
- [x] Climatização: temperatura ambiente e desejada (± respeitando passo, mínimo e máximo), modos,
      ventilador, oscilação e predefinições — conforme `supported_features`
- [x] Interruptor (`switch`, `input_boolean`, `fan`, `automation`, `humidifier`, `siren`), ação
      (cena, script, botão), cortina (abrir/parar/fechar, posição, inclinação), mídia (tocar/pausar,
      faixas, volume, sem som, fonte, ligar/desligar) e alarme (armar nos modos suportados,
      desarmar com teclado ou texto, conforme `code_format`)
- [x] Toque no cartão inteiro; toque longo ou botão de ajuste abre os controles completos
- [x] Editor: catálogo "Do aparelho" / "Home Assistant", escolha de entidade com busca (as marcadas
      na descoberta primeiro), troca de entidade, nome exibido e opções por tipo
- [x] Falhas ao acionar aparecem num aviso; o widget explica quando o HA não está configurado,
      a conexão caiu ou a entidade não existe
- [x] Capa do que está tocando no widget de mídia (entregue na etapa 11)

## Etapa 5 — Painéis ✅
- [x] Painel rápido ao deslizar para baixo (ou pelo menu): conexão com o Home Assistant (verde,
      animado ao conectar, amarelo/vermelho desconectado, "Tentar agora"), brilho com prévia ao
      arrastar, internet, Wi-Fi, Bluetooth, modo noturno, economia de energia, tela sempre ligada,
      tema, dados do aparelho (modelo, Android, bateria, armazenamento, IP), editar tela e configurações
- [x] Brilho da central (só a janela, sem permissão) ou do aparelho todo (com a permissão
      "Modificar configurações do sistema"), com volta ao automático
- [x] Modo noturno da central: preto absoluto e brilho próprio, sem perder o tema escolhido
- [x] Seta lateral: lado, posição (arrastando pela borda ou no controle), tamanho, opacidade,
      aparência (aba, linha, ícone), animação do painel, ações ao tocar e ao segurar
- [x] Painel de atalhos: entidades do HA (com o widget do seu tipo: luz, ar, cena, mídia…) e apps;
      adicionar, reordenar e remover dentro do próprio painel
- [x] Papel de parede no painel rápido (entregue na etapa 6)

## Etapa 6 — Papel de parede ✅
- [x] Foto da galeria (seletor de fotos do sistema, sem permissão de armazenamento) ou tirada na
      hora com o app de câmera; copiada reduzida e na orientação certa para o armazenamento do app
- [x] 8 fundos desenhados pelo app (escalam para qualquer tela)
- [x] Enquadramento (arrastar e pinçar na prévia, zoom até 4×), desfoque, brilho, contraste e
      sobreposição escura, com prévia ao vivo e gravação automática
- [x] Vidro real nos cartões: cada cartão mostra o trecho desfocado do fundo que está atrás dele
- [x] Fundo por perfil e troca por horário (intervalos, inclusive atravessando a meia-noite)
- [x] Fotos que deixaram de ser usadas são apagadas ao sair da central

## Etapa 7 — Alertas ✅
- [x] Alertas do Home Assistant na tela: título, mensagem, ícone, imagem, câmera (imagem
      atualizada a cada 2 s), som, prioridade, duração, estilo (faixa, cartão, tela cheia),
      animação, cor, até 4 botões (serviço do HA, abrir algo, fechar), etiqueta e centrais de destino
- [x] Abrir junto com o alerta: controles de uma entidade, câmera, página ou painel
- [x] Fila por prioridade; alertas com a mesma etiqueta se substituem; o HA pode apagá-los
- [x] Aparência personalizável (estilo, posição, animação, tempo, sons, críticos em tela cheia)
      e alerta de teste
- [x] Fora da tela: notificação por prioridade (com botões e imagem), críticos em tela cheia
      quando o Android permite, conexão em segundo plano opcional (serviço em primeiro plano)
- [x] Histórico dos 200 últimos alertas, com o que aconteceu com cada um
- [x] Integração "Smart Home Launcher" para o Home Assistant (HACS): ações `send_alert` e
      `clear_alert` com validação, entidade de evento que funciona com qualquer usuário;
      testada num Home Assistant real (pytest-homeassistant-custom-component), também no CI
- [x] Câmera ao vivo no alerta (entregue na etapa 10)

## Etapa 8 — Quiosque e segurança ✅
- [x] PIN de 4 a 8 dígitos, guardado só como hash (PBKDF2) no cofre cifrado; espera crescente
      após 5 erros (30 s dobrando até 15 min), que não zera ao fechar o app
- [x] Modo bloqueado: configurações, edição da tela e, se marcado, gaveta de apps e telas do
      Android pedem o PIN; controles da casa, atalhos e alertas continuam livres; liberação
      temporária de 5 minutos
- [x] Liberar tela, bloquear tela, acessar configurações e retornar ao launcher do Android,
      pelo menu do toque longo e pelo painel rápido
- [x] Fixar a central na tela (Lock Task) enquanto bloqueada: com Device Owner, fixação total e
      tela inicial permanente, com escolha de barra de status, menu de energia e notificações;
      sem Device Owner, a fixação do Android (pede confirmação, pode ser desfeita) — dito na tela
- [x] Device Owner: passo a passo e comando prontos na seção Segurança; desfazer pelo app

## Etapa 9 — Brilho inteligente ✅
- [x] Regras do usuário, em ordem (a primeira que vale decide): condições de horário, entidade
      do HA ligada/desligada, valor de sensor do HA, luz ambiente (sensor do aparelho), bateria
      fraca e economia de energia; ações de brilho fixo, seguir a luz ambiente (curva
      logarítmica), modo noturno e tela escura
- [x] Os exemplos da especificação: luz do quarto acesa → 70%; apagada depois das 22h → 10%;
      luz ambiente ajustando o brilho
- [x] Ajuste manual durante uma regra vale até a próxima regra; tela escura acende com um
      toque (tempo configurável) e com alertas
- [x] Modelos prontos (noite, luz ambiente, madrugada escura, bateria fraca) e editor de regras
- [x] Roda só com a central na tela (sensor de luz desligado fora dela)

## Etapa 10 — Câmeras ✅
- [x] Ao vivo em MJPEG pelo proxy do Home Assistant (qualquer câmera; as sem MJPEG próprio viram
      imagens seguidas geradas pelo HA), com reconexão automática e só com a central na tela
- [x] Tela cheia com vídeo HLS (ExoPlayer) quando a câmera tem stream; volta sozinha para MJPEG
      se não houver ou falhar; som opcional; setas entre as câmeras do mosaico
- [x] Widget de câmera (ao vivo ou imagem a cada N s, enquadramento, nome), redimensionável no editor
- [x] Central de câmeras: "Todas" e mosaicos do usuário (câmeras em ordem, colunas automáticas ou fixas)
- [x] Alertas: câmera ao vivo dentro do alerta; `open: camera.x` abre em tela cheia;
      `open: panel:cameras` abre a central
- [x] Atalho de câmera no painel lateral; seta pode abrir as câmeras
- [x] WebRTC — feito na etapa 13, pelo WebView do sistema (sem biblioteca nativa)
      com a latência de alguns segundos (HLS) ou menos de 1 s (MJPEG)
- [x] Vídeo ao vivo da câmera no alerta (pendência da etapa 7)

## Etapa 11 — Perfis, backup e OLED ✅
- [x] Vários perfis (páginas, tema e fundos próprios): criar, duplicar, renomear, reordenar,
      excluir e trocar — inclusive pelo painel rápido
- [x] Backup em .zip (configuração + fotos dos fundos) no lugar que o usuário escolher;
      restauração com resumo antes de confirmar; token do HA e PIN nunca entram no arquivo;
      segurança, nome da central e brilho do aparelho todo continuam os do aparelho
- [x] Proteção OLED: deslocamento de 3 dp em ciclo e protetor de tela (relógio que muda de lugar)
- [x] Capa do que está tocando no widget de mídia (pendência da etapa 4)

## Etapa 12 — Conexão própria pela integração ✅
- [x] Integração 0.2.0: código de pareamento (8 caracteres, 10 min, uso único, trava após 5 erros,
      limite por endereço) em **Configurar**; usuário próprio sem administrador e um token por
      central; cada central é um dispositivo (excluir = cortar o acesso)
- [x] Comandos próprios para esse usuário: registro (áreas/dispositivos/entidades) e alertas em
      tempo real; o app usa os dois e cai para os comandos padrão do HA sem a integração
- [x] Central encontra o Home Assistant na rede (zeroconf) e salva endereço local, remoto e
      token de uma vez; token manual continua como opção avançada
- [x] Testes: pareamento completo num Home Assistant real (pytest), cliente com servidor falso
      (JVM) e captura de tela da seção

## Etapa 13 — Câmeras em tempo real ✅
- [x] Vídeo WebRTC (sinalização do HA 2024.11+ / go2rtc) nos widgets, mosaicos (até 4) e tela cheia
- [x] Sem dependência nova: WebView do sistema; imagens ao vivo por cima enquanto conecta
- [x] Queda automática para MJPEG (e nova tentativa a cada 5 min); tela cheia WebRTC → HLS → MJPEG
- [x] Modo por widget: tempo real, imagens ao vivo ou foto periódica
- [x] Testes: sinalização e fila de candidatos (JVM) e página do player num Chromium real

## Etapa 14 — Widgets personalizáveis e cartão combinado ✅
- [x] Nível de detalhe por widget (simples, padrão, completo) e cada parte uma a uma
- [x] Trocar ou tirar o ícone (catálogo com ~60 ícones em grupos)
- [x] Relógio: estilos Neon e "hora e minuto em cores", formatos de data, saudação, tempo ao lado
      da hora e alinhamento
- [x] Cartão combinado: relógio, data, saudação, tempo, entidades e texto, vertical ou lado a lado
- [x] Testes: modelo (JVM) e capturas de tela de cada novidade

## Etapa 15 — Apps escolhidos no lugar da gaveta ✅
- [x] Gaveta com todos os apps desligada por padrão (religável em Configurações → Launcher)
- [x] Widget Apps: apps escolhidos e ordenados, grade automática ou fixa, com ou sem nome
- [x] Abrir app pelo widget ou pelos atalhos respeita o PIN do modo bloqueado
- [x] Testes: modelo (JVM) e captura de tela

## Etapa 16 — Painel da seta lateral ✅
- [x] Cabeçalho com hora, data, tempo e conexão; largura do painel
- [x] Seções com nome e formato (cartões, lista, ícones, grandes), em sequência ou em abas
- [x] Atalhos de páginas, perfis e ações da central, além de dispositivos e apps
- [x] Atalhos antigos migram para a primeira seção sem perda
- [x] Testes: modelo (JVM) e capturas de tela (seções, abas e personalização)
