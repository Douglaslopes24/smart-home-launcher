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
  Início; gaveta de apps com busca, perfil de trabalho, informações e desinstalação.
- **Relógio** em 7 estilos (digitais e analógicos), 12/24 h, segundos, data e animações, que se
  ajusta sozinho ao tamanho do widget.
- **Data**, **estado da rede** e rótulos de texto.
- **Temas:** grafite, preto absoluto (OLED), claro e personalizado; cor de destaque, fonte,
  opacidade e arredondamento dos cartões.
- **Páginas** com deslize lateral; layout separado para retrato e paisagem.
- **Tela cheia**, **tela sempre ligada** e **orientação fixa** para painéis de parede.

## Gestos

| Gesto | Ação |
|---|---|
| Deslizar para cima | Gaveta de apps |
| Deslizar para os lados | Trocar de página |
| Toque longo na tela | Menu da tela inicial (apps, configurações) |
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
docs/                 arquitetura e roteiro
```
