# Plano de testes do RCM Player

As fases 0 e 1 cobrem o ambiente e a análise do Mi Video. Este documento descreve os testes do RCM Player e registra os resultados da fase 2. As medições do Mi Video ficam na análise de referência. [Análise de referência](ANALISE_REFERENCIA.md)

## Comparação no POCO X7 Pro

Usar o mesmo aparelho, build de sistema, arquivo de teste, estado da tela e percurso de navegação nos dois apps. Registrar versão de cada app, tamanho da biblioteca, modo de desempenho, taxa de atualização, estado da rede, nível de bateria, economia de energia, temperatura e tipo de partida. Separar biblioteca já indexada de primeira execução com indexação. Alternar a ordem dos apps entre rodadas e buscar pelo menos dez amostras válidas por cenário comparável. Registrar número de amostras, mediana, P95 e faixa de valores. Se uma condição não puder ser reproduzida, registrar a diferença ou deixar o resultado como **A CONFIRMAR**.

| Métrica | Método planejado | Meta inicial no POCO |
| --- | --- | --- |
| Abertura a frio | Conferir se o processo da atividade está ausente antes do lançamento e capturar `adb shell am start -W`. Registrar os tempos retornados, a atividade exibida e o estado do processo. Medir entradas com processo ativo em série separada. No Mi Video, aproveitar partidas a frio naturais. | Mediana abaixo de 600 ms com biblioteca indexada |
| Abertura até biblioteca utilizável | Registrar quando os primeiros itens são navegáveis, em série separada da abertura da atividade. No RCM Player, sinalizar o estado com `ReportDrawnWhen` para Macrobenchmark. | A calibrar após a medição da referência |
| Primeiro quadro de vídeo | Medir, pelo mesmo método externo nos dois apps, o intervalo entre o comando de abertura do arquivo e o primeiro quadro visível. Usar um clipe local cujo quadro inicial seja identificável. No RCM Player, registrar também `onRenderedFirstFrame` como diagnóstico interno. | Mediana abaixo de 500 ms com arquivo de referência fixo |
| Rolagem da biblioteca | Reproduzir o mesmo roteiro na coleção de 5 mil itens. Calcular quadros fora do prazo sobre o total na janela observada, com FrameTimeline ou `dumpsys gfxinfo <pacote> framestats` e o mesmo critério nos dois apps. Registrar cache de miniaturas e P95/P99 quando disponíveis. | Abaixo de 2% de quadros fora do prazo |
| Memória da biblioteca e da reprodução | Capturar `adb shell dumpsys meminfo <pacote>` com a biblioteca estabilizada e após o mesmo trecho de vídeo. Usar `TOTAL PSS` e registrar os processos considerados. | PSS menor que o da referência em condições comparáveis |
| Tamanho do APK e estabilidade | Medir bytes do APK release assinado sem FFmpeg. Registrar ANRs observados nos cenários da matriz e retenções de instâncias em ciclos de rotação, saída e reabertura com LeakCanary no debug. | Aproximadamente 15 MB ou menos, zero ANRs e zero vazamentos observados |

Na referência, iniciar a atividade de interesse, observar a interface e coletar diagnósticos sem encerrar processos à força, limpar dados, mudar configurações, conceder permissões ou acionar anúncios, login e ofertas. Uma atividade já em primeiro plano pode apenas receber a intenção de abertura e essa amostra fica fora da série de partida. Capturas brutas e diagnósticos do aparelho ficam guardados localmente, fora da publicação. Os relatórios registram os dados necessários para repetir o cenário. [Diagnósticos com dumpsys](https://developer.android.com/tools/dumpsys)

Na fase 4, executar Macrobenchmark do RCM Player em aparelho físico com uma variante semelhante ao release e habilitada para profiling. Repetir os cenários com o Baseline Profile aplicado e sem o perfil para medir seu efeito. Nos emuladores, verificar compatibilidade e reproduzir regressões. [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview) · [Métricas do Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics) · [Primeiro quadro no Media3](https://developer.android.com/reference/androidx/media3/exoplayer/analytics/AnalyticsListener)

## Arquivos de teste

Gerar arquivos sintéticos com FFmpeg, quando disponível, e enviá-los exclusivamente para `/sdcard/Movies/_teste_player/` e subpastas. Antes do envio, conferir os nomes no destino e escolher nomes que preservem qualquer conteúdo presente. Para liberar espaço, pedir autorização antes de excluir arquivos, incluindo os gerados. Usar nos emuladores a coleção sintética maior para validar 10 mil itens ou mais. Enviar a coleção de 5 mil itens para a medição no POCO quando houver espaço e condições para a comparação.

| Conjunto | Casos |
| --- | --- |
| Reprodução comum | MP4 H.264/AAC, HEVC em 8 e 10 bits, WebM VP9/AV1, AVI, vertical, 4K a 60 fps e taxa de quadros variável |
| Faixas e legendas | MKV com duas faixas de áudio e legendas embutidas. Pares lado a lado com `.srt`, `.ass`, `.ssa` e `.vtt`, arquivo de nome diferente para seleção manual e texto com acentos |
| Triagem | Vídeo abaixo de 3 s, vídeo abaixo de 100 KB, arquivos nos limites efetivos de duração e tamanho, áudio em `.mp4` ou `.3gp`, e vídeo com extensão ou MIME inesperado |
| Pastas e nomes | Subpastas `.pasta`, com `.nomedia`, `.Statuses` e nomes que pareçam cache ou temporário. Arquivos `.trashed-…` e `.pending-…`, gravação de tela legítima, acentos, emoji e nomes longos |
| Identidade e mudanças | Mesmo vídeo visível em mais de uma fonte, arquivos diferentes com nome/tamanho/data iguais, remoção ou renomeação durante a varredura, cartão ejetado e acesso SAF revogado |

Registrar separadamente se o arquivo aparece na biblioteca, se tem faixa de vídeo, se abre e quais faixas são reproduzidas, indicando o motivo quando houver erro ou filtro. A compatibilidade do codec depende também do decodificador do aparelho. [Formatos do Media3](https://developer.android.com/media/media3/exoplayer/supported-formats)

## Dispositivos e cenários

| Ambiente | Verificações planejadas |
| --- | --- |
| POCO X7 Pro físico | Reprodução e decodificação OEM, rotação sem reiniciar o vídeo, intent de outro app, PiP por botão e ao sair, fechamento do PiP, áudio com tela bloqueada, retorno ao vídeo, chamada ou perda de foco, fone desconectado, comandos Bluetooth e economia de bateria. Verificar comportamento sob as restrições do HyperOS em sessões conduzidas pelo usuário. |
| Android 8, API 26 | Instalação, permissão legada, reprodução, fallback das miniaturas, PiP compatível com `onUserLeaveHint` e abertura externa |
| Android 11, API 30 | Scoped storage, `GENERATION_MODIFIED`, remoções no índice, limites de seleção SAF e visibilidade de mídias em armazenamento removível quando disponível |
| Android 14, API 34 | Permissão para vídeos total, parcial e negada, ampliação solicitada pelo usuário, retorno ao app após mudança de permissão e atualização do conteúdo visível |
| Android 17, API 37 | Reprodução e áudio em segundo plano com o target API 37, edge-to-edge, rotas de intenção, PiP e comportamento de orientação em telas grandes |
| Aparelho ou imagem de 32 bits | Instalação e reprodução da variante padrão em uma ABI de 32 bits, conforme disponibilidade. O POCO físico cobre `arm64-v8a`. |
| Emulador com cerca de 2 GB de RAM e 2 núcleos | Perfil econômico, limite de concorrência e cache, reescaneamento em biblioteca grande, interação durante resultados progressivos, morte de processo e recuperação da posição |
| Tablet e dobrável | Mudança de tamanho e postura da janela, redimensionamento, controles em área segura, texto ampliado a 200%, TalkBack, idiomas pt-BR e inglês, e gestos com alternativas acessíveis por controle |

Executar testes unitários para cada regra do filtro, precedência entre perfil e exceções, reconciliação de fontes e preferências de reprodução. Validar Flow com Turbine onde houver transições assíncronas, e cobrir com testes de UI ou instrumentados a navegação da biblioteca, busca, permissões e reprodução por intent. Usar StrictMode e LeakCanary no debug. Depurar o RCM Player com `adb logcat --pid=<PID>` e anexar aos relatórios apenas trechos pertinentes sem caminhos de mídia pessoais.

## Critérios planejados por fase

| Fase | Evidência de aceite |
| --- | --- |
| 0 e 1 | Inventário do ambiente, análise observacional, mapa de telas quando acessível, baseline disponível e lacunas identificadas como **A CONFIRMAR**. Aprovação do usuário antes de iniciar a implementação. |
| 2 | `gradlew.bat assembleDebug` e `gradlew.bat testDebugUnitTest` com sucesso. APK debug instalado no POCO após confirmação do ambiente, teste de abertura com `adb shell am start -W` e smoke test de biblioteca, retomada, player e vídeo recebido de outro app. |
| 3 | Compilar, repetir testes e instalar a atualização debug. Validar PiP, áudio em segundo plano, SAF, ocultos, filtros explicáveis e resultados progressivos. Executar casos de mudança e revogação de acesso com dados sintéticos. |
| 4 | Compilar e executar a matriz, medições, testes instrumentados e Macrobenchmark. Verificar APK release assinado com `apksigner verify --print-certs`, medir o tamanho do arquivo e verificar o manifesto empacotado. Conferir ausência de `INTERNET`, `allowBackup=false`, componentes exportados estritamente necessários e permissões de armazenamento coerentes com cada versão. Registrar resultados e limitações. |
| 5, se aprovada | Repetir os testes de regressão relevantes e publicar as diferenças de tamanho e de compatibilidade para qualquer variante opcional. |

Na instalação de teste, usar `adb install -r` para atualizar a mesma variante assinada. Exercitar primeiro os fluxos de permissão no app e usar `adb shell pm grant` apenas no pacote de testes do RCM Player quando necessário para preparar um cenário automatizado. Guardar a chave release e sua senha fora do Git. Validar a continuidade de atualização com o mesmo identificador e certificado. [Assinatura do app](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)

## Execução da fase 2 em 28/11/2026

`assembleDebug`, `testDebugUnitTest` e `assembleRelease` foram concluídos com sucesso. Os quatro testes unitários cobriram normalização de busca e validação de preferências. O APK debug foi verificado por `apksigner`, instalado no POCO e aberto por ADB.

| Verificação | Resultado |
| --- | --- |
| Biblioteca | Pastas e contagens do MediaStore foram exibidas com acesso a vídeos. A busca durante a digitação mostrou miniatura, duração, resolução e tamanho. |
| Reprodução | Um MP4 local aberto a partir da busca iniciou a reprodução e respondeu ao deslizamento horizontal. |
| Retomada externa | O `ACTION_VIEW` via `content://` retomou perto de 21 s, após o seek para cerca de 20 s na sessão anterior. O título veio do MediaStore. Toque duplo no centro pausou em cerca de 22 s. |
| Recentes | O vídeo apareceu em Recentes com barra de progresso depois de sair do player. |
| Orientação | Ao selecionar Paisagem durante reprodução, a atividade manteve a mesma instância e a sessão permaneceu em `PLAYING`. |
| Entrada externa `file://` | O mesmo MP4 abriu e tocou com acesso de vídeo concedido. A posição é guardada pelo URI, de modo que a abertura pelo caminho começou em uma sessão de progresso distinta da entrada do MediaStore. |
| Entrada externa HTTPS | O Android recusou a resolução do `ACTION_VIEW` para o pacote do RCM Player quando a entrada era HTTPS. |
| Manifestos | As duas variantes foram verificadas sem `INTERNET` ou `ACCESS_NETWORK_STATE`, com `allowBackup=false` e apenas as duas atividades de entrada exportadas. |
| Tamanho e ABIs | Debug com 19.038.877 bytes. Release de verificação com R8 e recursos reduzidos, sem assinatura de distribuição, com 3.102.606 bytes. Os APKs incluíram `arm64-v8a`, `armeabi-v7a`, `x86` e `x86_64`. |

| Medida exploratória no POCO | RCM Player debug | Mi Video observado |
| --- | ---: | ---: |
| Uma abertura a frio pelo launcher | 1.198 ms | 832 ms |
| Memória PSS na biblioteca | 190.857 kB | 580.286 kB |
| Memória PSS durante o mesmo MP4 | 205.834 kB | 655.125 kB |

A amostra do RCM Player usa o build debug. A abertura ocorreu antes da concessão da biblioteca e as telas de memória correspondem a Pastas no RCM Player e Todos os vídeos no Mi Video. A comparação de desempenho controlada, incluindo primeiro quadro, permanece na fase 4.

A fila de reprodução de itens do MediaStore na versão 0.1.0 segue a pasta do vídeo escolhido. O seletor de acesso parcial, a matriz de faixas e legendas, as demais versões do Android e os controles de acessibilidade ainda exigem validação dedicada.

## Execução da fase 3 em 29/11/2026

`assembleDebug`, `testDebugUnitTest` e `assembleRelease` passaram. Os 22 testes incluem 18 novos casos de filtros. Uma verificação em SQLite com registros sintéticos confirmou a migração Room 1→2, a preservação do progresso, a deduplicação quando duas fontes leem o mesmo vídeo e a remoção da fonte revogada das consultas.

| Verificação | Resultado |
| --- | --- |
| Atualização no POCO | O APK debug 0.2.0 foi instalado sobre 0.1.0. Duas aberturas a frio feitas após instalações registraram 1.093 ms e 1.182 ms, em condições exploratórias. |
| SAF e recursão | A pasta sintética foi selecionada no seletor do Android e permaneceu autorizada após reinstalar o APK debug. Com a recursão ligada, o contador de vídeos elegíveis passou de dois para três. |
| Deduplicação | Um WebM presente no MediaStore e na pasta SAF apareceu uma única vez na busca do POCO. |
| Ocultos | No POCO, a busca encontrou o WebM em uma pasta com ponto e o WebM sob `.nomedia` ao ligar a opção. Os dois apresentaram o selo **Oculto** e desapareceram da busca quando a opção voltou a ficar desligada. |
| Filtros | Um WebM de 1,36 s apareceu com os motivos dos limiares do perfil Padrão e saiu da lista de filtrados após selecionar **Sempre mostrar**. |
| PiP manual | O Android registrou a janela fixada no POCO. No emulador API 37, os controles do sistema retomaram e pausaram a reprodução e fechar a janela encerrou o item. |
| PiP automático | No emulador API 37, pressionar Home com a opção ativa abriu a janela. Fechar o PiP interrompeu a reprodução inclusive com áudio em segundo plano habilitado. |
| Áudio em segundo plano | No emulador API 37, a sessão continuou em reprodução ao sair do app e com a tela em repouso. A notificação retornou à mesma atividade com a reprodução avançada para a posição atual. A amostra usou o decodificador de software depois de falhar no decodificador VP8 do emulador. |
| Atualização agendada | O Android registrou o agendamento do WorkManager para o RCM Player. A execução periódica depende da janela de agendamento e da bateria. |
| APKs | Debug de cerca de 19,9 MB com assinatura verificada. Release de verificação de cerca de 3,27 MB, sem assinatura de distribuição. Os dois APKs foram inspecionados e não incluem `INTERNET` nem `ACCESS_NETWORK_STATE`. |

Os arquivos usados no POCO são sintéticos e ficam em `Movies/_teste_player`. Capturas brutas e hierarquias da interface são mantidas localmente. A validação com restrições de bateria do HyperOS, o acesso avançado com concessão manual, a montagem de SD/OTG e a compatibilidade de PiP nas APIs 26–30 ainda estão em aberto. O comparativo de desempenho controlado permanece na fase 4.
