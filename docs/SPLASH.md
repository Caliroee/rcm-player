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
| `BG_Canvas → Fill` | `#121212` | `#F8F7F5` | `#FA124E` |
| `Letter_R → Fill` | `#FFFFFF` | `#121212` | `#121212` |
| `Letter_C_Play → Fill` | `#FA124E` | `#FA124E` | `#121212` |
| `Letter_M → Fill` | `#FFFFFF` | `#121212` | `#121212` |
| `Sparkle_Neon → Fill` | `#04EC18` | `#04EC18` | `#04EC18` |

O Android mostra a janela nativa antes de o processo carregar o tema salvo. O primeiro trecho da animação preserva o Chevron central e interpola as cores da janela inicial escura até a paleta escolhida. A abertura animada roda ao iniciar a biblioteca pelo ícone. Ela é dispensada com animações desativadas, no modo de economia de bateria ou se o asset e o tema demorarem mais de 300 ms para carregar. [SplashScreen do Android](https://developer.android.com/develop/ui/views/launch/splash-screen) · [Propriedades dinâmicas no Lottie Compose](https://github.com/airbnb/lottie/blob/master/android-compose.md#dynamic-properties)

**— RcM**
