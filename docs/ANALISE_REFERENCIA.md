# Análise clean-room do Mi Video

Observações no POCO X7 Pro em 27/11/2026. A análise usa a interface do app em execução e os registros de pacote expostos pelo Android. Capturas brutas e diagnósticos do aparelho são guardados localmente, fora da publicação. **A CONFIRMAR** identifica comportamento que ainda precisa de observação.

## Ambiente verificado

| Componente | Resultado |
| --- | --- |
| Aparelho de referência | POCO X7 Pro com Android 16 (API 36), HyperOS e ABI `arm64-v8a`. A observação por ADB via USB foi concluída. |
| Android Studio e JDK | Rabbit 2 e JDK integrado compatível com Gradle Wrapper 9.6.0. |
| Android SDK e emulador | SDK para API 37 e imagem de emulador x86_64 disponíveis na inspeção inicial. As APIs 26, 30 e 34 fazem parte da matriz de validação. |
| Ferramentas opcionais | A observação usou ADB. O projeto usa o Gradle Wrapper e a instalação de plataformas pode ser feita pelo SDK Manager do Studio. |

A compilação adotou Android SDK 37.2, Build-Tools 37.0.0 e target API 37. [Arquitetura](ARQUITETURA.md) · [Índice oficial do SDK Manager](https://dl.google.com/android/repository/repository2-3.xml) · [Configuração do SDK do Android 17](https://developer.android.com/about/versions/17/setup-sdk)

## Pacote e abertura externa

- Pacote observado `com.miui.videoplayer`, versão `2026113002 (MiVideo-GP)`, `versionCode=2026113062`, `minSdk=24`, `targetSdk=36`.
- Entre as permissões declaradas pelo pacote estão `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_AUDIO`, `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` e `SYSTEM_ALERT_WINDOW`.
- O sistema lista o Mi Video entre os candidatos para `ACTION_VIEW` com MIME `video/mp4` e URI `content://` ou `file://`. A resolução genérica, e a resolução com cada um desses esquemas de teste, retornaram `ResolverActivity`. A consulta sem URI exibiu outros candidatos e omitiu o Mi Video. Nenhum handler foi fixado durante o teste.
- Entre os tipos declarados, constam MP4, MPEG, 3GPP/3GPP2, M4V, Matroska, WebM, QuickTime, AVI, FLV, MPEG-TS/PS, WMV/ASF e VOB. A atividade também tem filtros com esquemas de rede e esquemas próprios. O registro indica roteamento pelo Android. Reprodução, faixas, legendas e origem da fila para intents reais seguem **A CONFIRMAR**.

## Mapa de telas e navegação

| Entrada ou superfície | Comportamento observado |
| --- | --- |
| Ícone do app, tarefa já aberta | Retomou **Perfil**. Essa tela mostra atalhos de downloads, aparência, avaliação e feedback, além das abas Favoritos, Curtidas e Histórico. |
| Ícone do app, processo ausente | Abriu diretamente em **Momentos**, com vídeo vertical em andamento e ações de busca, curtida, salvamento, áudio e compartilhamento. |
| Navegação inferior | Cinco destinos visíveis, **Local**, **Tendências**, **Momentos**, **Downloads** e **Perfil**. **Momentos** exibia um indicador vermelho. |
| Local → Todos os vídeos | Indicador central durante o carregamento. A lista exibe miniatura com duração e selo de novo, nome, resolução, tamanho e menu por item. |
| Local → Busca | A lupa abre uma tela própria com campo focado e teclado aberto. Ao digitar, aparecem a contagem e uma grade de três colunas com miniaturas e duração. |
| Local → Apresentação e pastas | O controle da direita oferece Todos os vídeos ou Pastas, e lista ou grade. Em Todos os vídeos estão visíveis Data, Nome, Tamanho e Duração como chaves de ordenação. Em Pastas há contagem por grupo, expansão de miniaturas na própria linha e abertura de conteúdo pela linha. |
| Perfil → Configurações | O controle superior direito abre notificações push, recomendações personalizadas, ajustes de reprodução, gerenciador de ocultos, limpeza de cache e termos. Os ajustes incluem PiP automático e reprodução em segundo plano para Momentos. |
| Pasta local → Player → Miniplayer | Abrir um MP4 iniciou a reprodução em retrato. Voltar levou à biblioteca com miniplayer, capa, título e ações de fechar, reproduzir e avançar. Tocar no miniplayer devolveu o vídeo perto do ponto da pausa anterior. |

## Player local

| Aspecto | Estado |
| --- | --- |
| Barra superior | Voltar à esquerda e título truncado no restante da linha. |
| Área inferior | Uma linha de atalhos tem ícones de captura, janela pequena, ajuste horizontal da imagem, volume, repetição A–B e menu. Abaixo há progresso com tempo atual e total. Na base aparecem cadeado, anterior, play/pause, próximo, velocidade e ícone de orientação. Os botões de salto fixo não apareceram nesta tela. |
| Menu | A folha inferior lista playlist, compartilhar, legendas, faixa de áudio, transmissão, detalhes e reprodução em segundo plano. Inclui volume, brilho, quatro ícones de modo de reprodução e ajuste de recorte. Os ícones indicam repetição da lista, repetição de um, aleatório e parada no final, com efeitos **A CONFIRMAR**. |
| Estado dos controles e gestos | Toque simples revelou a sobreposição, que desapareceu alguns segundos depois quando o vídeo tocava. Toque duplo no centro pausou o vídeo. O deslizamento horizontal mostrou uma prévia de tempo atual e total com indicador de progresso. Pressionar e segurar mostrou reprodução a 2× durante o gesto. Bloqueio, rotação, toques duplos laterais, deslizamentos verticais e pinça **A CONFIRMAR**. |
| Velocidade, áudio e legendas | A lista de velocidades exibiu 0,5×, 1×, 1,25×, 1,5× e 2×. O painel de legendas oferecia seleção local, busca online, três pontos de tamanho e cinco cores. Seleção de faixa alternativa, formatos de legendas, proporções disponíveis e aceleração com pitch preservado **A CONFIRMAR**. |
| PiP e áudio em segundo plano | O botão abriu PiP do sistema sobre a biblioteca, confirmado por `mode=pinned` na atividade. Tocar na janela mostrou configurações, fechar, expandir, play/pause e próximo. Fechar encerrou a tarefa PiP. Entrada automática e comportamento com a tela bloqueada **A CONFIRMAR**. O menu oferece ação de reprodução em segundo plano, cujo efeito sobre a decodificação de vídeo também está **A CONFIRMAR**. |
| Abertura por outro app, posição inicial e fila | Um `ACTION_VIEW` enviado pelo ADB com MIME `video/mp4`, URI do MediaStore e concessão de leitura abriu a atividade de reprodução. Nessa entrada, o título foi o ID numérico do item. Anterior, próximo e atalho PiP ficaram ausentes nos controles da amostra. Posição inicial exata, conteúdo da fila e reprodução real via `file://` **A CONFIRMAR**. |

## MANTER, MELHORAR e ELIMINAR

| Decisão | Evidência e aplicação no RCM Player |
| --- | --- |
| **MANTER** | Biblioteca local, agrupamento por pasta com contagem, busca, ordenação, miniaturas informativas, retomada na sessão do miniplayer e sobreposição do player acessível por toque. A persistência da posição após morte do processo segue **A CONFIRMAR**. |
| **MELHORAR** | A abertura a frio caiu em Momentos. No RCM Player, a Biblioteca por pastas será a entrada normal pelo ícone. Busca, recentes e ajustes ficam disponíveis sem passar por um perfil. A abertura externa usa nome exibível do arquivo e, para URI MediaStore, fila com os vídeos acessíveis da pasta. |
| **ELIMINAR** | O feed de Momentos apareceu na abertura a frio, acompanhado de vídeo vertical, hashtags, contagens e ações sociais. Eliminar feed, reprodução online automática e indicador de novidades desse destino. |
| **ELIMINAR** | A aba Tendências, a aba Downloads e o cartão Downloads de Perfil foram vistos. Não há evidência sobre o conteúdo dessas abas em profundidade. O RCM Player mantém vídeos da pasta de downloads que forem acessíveis como parte da biblioteca local. |
| **ELIMINAR** | Curtidas sociais, atalhos de avaliação do app e feedback externo foram vistos em Perfil. Favoritos e histórico do RCM Player serão locais. |
| **ELIMINAR** | Em Todos os vídeos apareceram dois anúncios rotulados com botão de obtenção. Um ficou acima do primeiro vídeo. O outro foi intercalado depois de quatro vídeos. Os espaços exibiram variações de uma mesma campanha ao voltar à biblioteca. |
| **ELIMINAR** | Em Configurações, entradas para conteúdo popular, notificações de eventos e de atualizações e recomendações personalizadas. |
| **ELIMINAR** | Busca online de legendas e transmissão em rede oferecidas pelo menu do player. A seleção de legendas locais é um requisito do RCM Player. |
| **ELIMINAR** | Pedidos de login, assinatura, intersticial ou ofertas adicionais seguem **A CONFIRMAR**. O cartão Downloads foi observado como atalho. |

## Baseline inicial

| Medida | Mi Video no POCO | Observação |
| --- | --- | --- |
| Abertura a quente | `TotalTime=347 ms` e `248 ms`, `WaitTime=353 ms` e `255 ms` | Duas execuções `HOT` com processo existente e tarefa trazida à frente. Os destinos foram Perfil e a tarefa retomada antes de selecionar Local. |
| Abertura a frio | `TotalTime=832 ms`, `WaitTime=841 ms` | Uma execução `COLD`, com processo ausente na consulta anterior. O destino foi Momentos. |
| Memória em Perfil | PSS 387.135 kB, RSS 390.442 kB | Uma amostra `dumpsys meminfo`, aproximadamente dois segundos após trazer Perfil à frente. |
| Rolagem da biblioteca | 370 frames adicionais de UI e 0 janky na diferença entre dois snapshots de `gfxinfo` | Quatro gestos alternados em 3,254 s. Amostra exploratória com anúncios visíveis. |
| Reprodução local | 15 frames adicionais de UI e 3 janky na diferença entre dois snapshots de `gfxinfo` | Janela de 8,077 s, que incluiu a entrada na atividade. A leitura de UI independe de frames renderizados ou descartados pelo decodificador. |
| Memória na biblioteca | PSS 580.286 kB, RSS 714.442 kB | Uma amostra de Todos os vídeos com anúncios, após carregar. |
| Memória em reprodução local | PSS 655.125 kB, RSS 804.554 kB | Uma amostra após abrir um MP4 local com resolução indicada de 360p. |
| Primeiro quadro local | **A CONFIRMAR** | Medir da mesma forma nos dois apps usando um clipe de teste. |

As aberturas foram medidas em estados diferentes da tarefa. As amostras de desempenho são exploratórias. A comparação com o RCM Player seguirá o roteiro em [TESTES.md](TESTES.md), com o mesmo acervo de teste, entradas equivalentes e repetições. [ADB](https://developer.android.com/tools/adb) · [dumpsys](https://developer.android.com/tools/dumpsys)

**— RcM**
