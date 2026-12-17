# Abertura vetorial do RCM Player

[Abrir o JSON Lottie](../app/src/main/res/raw/rcm_startup.json)

| Propriedade | Valor |
| --- | --- |
| Composição | `RcM · Startup` |
| Canvas | 512 × 512 |
| Timeline | 0–84 frames a 120 fps, 700 ms |
| Transição para a biblioteca | 105 ms depois da timeline, na escala padrão do Android |
| Geometria | Contornos vetoriais do monograma reinterpretado. Letras com âncoras individuais, máscaras vetoriais em R e M e margem de pelo menos 15% para a marca estabilizada. |
| Integração | Lottie Compose 6.7.1, progresso contínuo com `useCompositionFrameRate = false`. O compositor acompanha o relógio de quadros do Android. |

## Coreografia

| Janela | Movimento |
| --- | --- |
| 0–120 ms | Chevron central em 82%. A janela inicial do Android usa o mesmo desenho vetorial e enquadramento. |
| 120–320 ms | Pulso de 82% a 104% e volta a 100%. O Chevron se desloca até sua posição final durante a expansão. |
| 240–520 ms | R e M deslizam 14 unidades para fora. As máscaras abrem junto com a opacidade. |
| 480–700 ms | A faísca gira de 45° a 0°, cresce até 118% e estabiliza em 100%. |

## KeyPaths para Jetpack Compose

Cada linha usa `LottieProperty.COLOR` no preenchimento `Fill`. O arquivo preserva as cinco camadas em todos os temas.

| KeyPath | RcM Escuro | RcM Claro | RcM Brand Impact |
| --- | --- | --- | --- |
| `BG_Canvas → Fill` | `#121212` | `#F8F7F5` | `#121212` |
| `Letter_R → Fill` | `#FFFFFF` | `#121212` | `#FA124E` |
| `Letter_C_Play → Fill` | `#FA124E` | `#FA124E` | `#04EC18` |
| `Letter_M → Fill` | `#FFFFFF` | `#121212` | `#FA124E` |
| `Sparkle_Neon → Fill` | `#04EC18` | `#04EC18` | `#04EC18` |

No Brand Impact, o chevron passa do vermelho da janela nativa ao verde nos primeiros 120 ms. O fundo obsidiana se mantém até a biblioteca.

RcM Claro e Claro usam o fundo fixo `#F8F7F5` na animação, mesmo com o Android em modo escuro. Sistema e Dinâmico acompanham o modo do aparelho. No Android 12 ou superior, o app registra a paleta da janela nativa para as próximas aberturas. Antes de esse registro ocorrer, e no Android 8 a 11, a janela nativa começa com o fundo escuro padrão. A biblioteca aguarda o tema salvo antes de desenhar seu primeiro quadro.

A animação roda ao iniciar a biblioteca pelo ícone. Ela é dispensada com animações desativadas, no modo de economia de bateria ou se o carregamento da composição exceder 300 ms. [Tema persistente da abertura](https://developer.android.com/reference/android/window/SplashScreen#setSplashScreenTheme(int)) · [Propriedades dinâmicas no Lottie Compose](https://github.com/airbnb/lottie/blob/master/android-compose.md#dynamic-properties)

**— RcM**
