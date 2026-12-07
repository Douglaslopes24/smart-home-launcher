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

## Etapa 2 — Integração Home Assistant
- [ ] Cliente WebSocket próprio: autenticação, `subscribe_entities`, `call_service`, registros
- [ ] Reconexão automática, local/remoto conforme a rede, testes contra servidor falso
- [ ] Token cifrado no Android Keystore
- [ ] Tela de conexão (endereços, token, testar, estado, tentar novamente)
- [ ] Descoberta de entidades por domínio/área com busca e seleção
- [ ] Indicador de conexão no widget de conectividade

## Etapa 3 — Editor visual
- [ ] Modo de edição: arrastar, redimensionar, grade opcional, guias de alinhamento
- [ ] Configurar, duplicar, ocultar, excluir, trazer para frente
- [ ] Adicionar widgets e páginas; desfazer; salvamento automático

## Etapa 4 — Widgets de dispositivos
- [ ] Sensor (temperatura, umidade, qualquer sensor), clima/previsão
- [ ] Iluminação (liga/desliga, brilho, RGB, temperatura de cor, grupos)
- [ ] Climatização (temperatura, modos, ventilador, oscilação)
- [ ] Interruptor, cena, script, automação, cortina, mídia, alarme

## Etapa 5 — Painéis
- [ ] Painel deslizante superior (brilho, tema, papel de parede, conexão HA, rede, aparelho)
- [ ] Controle flutuante lateral configurável com painel de atalhos

## Etapa 6 — Papel de parede
- [ ] Galeria (seletor de fotos), fundos do app, enquadramento, desfoque, brilho, contraste
- [ ] Sobreposição escura, vidro real nos cartões, troca por horário, por perfil

## Etapa 7 — Alertas
- [ ] Alertas do Home Assistant na tela (título, mensagem, imagem, câmera, som, prioridade, botões)
- [ ] Serviço em primeiro plano + notificações; histórico
- [ ] Integração personalizada para Home Assistant (HACS)

## Etapa 8 — Quiosque e segurança
- [ ] PIN, modo bloqueado, Lock Task Mode, suporte a Device Owner

## Etapa 9 — Brilho inteligente
- [ ] Regras por horário, luz ambiente, entidades do HA; modo noturno; tela escura programada

## Etapa 10 — Câmeras
- [ ] MJPEG e HLS via Home Assistant, tela cheia, mosaico, abertura por alerta

## Etapa 11 — Perfis e backup
- [ ] Vários perfis, exportar/importar layouts, proteção contra retenção de imagem (OLED)
