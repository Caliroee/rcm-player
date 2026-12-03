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

## Fase 4 · Candidata 0.3.0 em 30/11/2026

`assembleDebug`, `testDebugUnitTest` e `assembleRelease` passaram. Os 37 testes unitários incluem 15 novos casos de política de desempenho, backup, privacidade do diagnóstico e seleção de faixas. Nas duas variantes, os APKs inspecionados preservaram a ausência de `INTERNET` e `ACCESS_NETWORK_STATE`. O APK de distribuição foi assinado e verificado localmente. [Assinatura e sideload](ASSINATURA.md)

| Artefato | Tamanho | Verificação |
| --- | ---: | --- |
| APK debug | 21.854.647 bytes | Assinatura de debug válida. |
| APK release assinado | 3.449.399 bytes | Esquemas V2 e V3 válidos, ABIs `arm64-v8a`, `armeabi-v7a`, `x86` e `x86_64`. |

SHA-256 do APK release `ef32768bfc1fe28d74f58d86a423d01efcc69077d6aa1b65b012a0b0ab005868`.

| Verificação | Resultado |
| --- | --- |
| POCO · Preferências | O perfil Econômico foi selecionado, e o backup JSON trouxe a escolha de volta para Auto. No POCO, Auto exibiu o perfil ativo Equilibrado. |
| POCO · Reprodução | O WebM de fases anteriores foi complementado por amostras sintéticas H.264/AAC horizontais e verticais. A amostra horizontal abriu em `PLAYING` no APK debug pelo `ACTION_VIEW`. |
| POCO · Legenda externa | O menu detectou o SRT adjacente. A validação revelou que o Media3 atribuía um ID de sessão à faixa exibida no menu. Depois da correção, a faixa ficou selecionada, o texto apareceu e a seleção permaneceu após reabrir o vídeo. [Código do Media3](https://github.com/androidx/media/blob/1.11.1/libraries/session/src/main/java/androidx/media3/session/MediaSessionStub.java#L2159) |
| POCO · Release assinado | A instalação de `com.rcm.player` por sideload passou. A permissão de mídia foi concedida ao pacote de distribuição. A amostra sintética horizontal tocou na sessão Media3. |
| POCO · Áudio em segundo plano | Com a opção ativa, o vídeo vertical manteve a sessão em `PLAYING` após voltar à tela inicial. A amostra horizontal conservou a reprodução e o serviço em primeiro plano com o display em repouso. O teste durou alguns segundos e usou a política de bateria já configurada no aparelho. |
| POCO · TalkBack | Com a exploração por toque ativa, a amostra H.264 manteve controles visíveis por mais de seis segundos enquanto tocava. O indicador de foco do TalkBack apareceu no botão Voltar. A verificação foi visual, sem avaliação completa da fala e da ordem de navegação. |
| API 26 · Aparelho de entrada | Instalação, abertura e H.264 via `ACTION_VIEW` passaram em x86_64 com cerca de 2 GiB e 2 núcleos. O teste revelou uma falha em métodos padrão do Media3 com a delegação do controle de buffer. A correção usa uma subclasse de `DefaultLoadControl` e a reprodução foi confirmada após recompilar. |
| API 30 · Aparelho de entrada | Instalação, abertura e H.264 via `ACTION_VIEW` passaram em x86_64 com cerca de 2 GiB e 2 núcleos. |
| API 34 · Tablet | Instalação, abertura e H.264 via `ACTION_VIEW` passaram. Confirmei rótulos de navegação em inglês e português com fonte a 200%, em uma janela de tablet. A imagem AOSP usada não inclui TalkBack. |
| API 37 · Android 17 | O APK assinado instalou e abriu em um AVD novo. O decodificador H.264 padrão desse ambiente falhou. A ação de decodificação por software reproduziu a mesma amostra com áudio e vídeo. O teste de PiP ficou inconclusivo nessa execução por falta de uma hierarquia acessível na automação. |

### Primeiro quadro no POCO

Medições exploratórias no APK debug com o mesmo MP4 sintético H.264/AAC, partindo de uma nova instância do processo. O intervalo começa no marcador do pedido e termina no callback de primeiro quadro do Media3.

| Preparação da fila | Amostras em ms | Mediana |
| --- | --- | ---: |
| Após conexão à sessão | 868,8 · 985,0 · 857,5 | 868,8 ms |
| Em paralelo à conexão | 672,2 · 980,1 · 835,1 | 835,1 ms |

Os intervalos das duas amostras em debug se sobrepõem. Uma coleta no release anterior ao novo perfil registrou 650,7 ms. A primeira compilação assinada com o perfil registrou 696,8, 451,2 e 467,1 ms. Após a correção de seleção de faixas, o **APK entregue** registrou **517,5, 517,0 e 546,8 ms**, mediana de **517,5 ms**. A meta inicial de 500 ms permanece em aberto.

### Referência histórica no POCO

| Medida | RCM Player 0.3.0 | Mi Video observado na fase 1 |
| --- | ---: | ---: |
| Abertura a frio pelo launcher | 237 ms de mediana, com 3 partidas `-S -W` no release assinado, 263 / 237 / 236 ms | 832 ms em uma abertura |
| PSS na biblioteca | 122.481 kB no release | 580.286 kB |
| PSS durante a reprodução | 115.658 kB no release com H.264 sintético | 655.125 kB |
| Primeiro quadro desde o pedido | 517,5 ms de mediana em 3 aberturas no release assinado | Sem medida equivalente |

O release assinado antes de empacotar o perfil gerado nesta fase registrou 663, 305 e 308 ms na abertura. A primeira compilação com o perfil registrou 380, 289 e 270 ms. As três aberturas do APK entregue ficaram abaixo da meta inicial de 600 ms. Os valores do Mi Video são históricos e vêm de outro conjunto de mídia e telas. Um comparativo direto exige a mesma biblioteca, o mesmo arquivo, a mesma tela e condições térmicas equivalentes.

### Macrobenchmark e Baseline Profile

As primeiras tentativas de iniciar a instância Android 17 destinada à coleta ficaram offline. Os benchmarks usaram um AVD Android 14 descartável com dois núcleos. Cada cenário de partida a frio teve oito iterações. A coluna TTID registra o tempo até a primeira exibição no emulador.

| Compilação no AVD | Mínimo | Mediana | Máximo |
| --- | ---: | ---: | ---: |
| Sem pré-compilação | 2.263,4 ms | 3.762,5 ms | 5.477,7 ms |
| Com Baseline Profile | 1.467,0 ms | 1.788,2 ms | 4.148,0 ms |
| Primeiro quadro do H.264 | 1.868,9 ms | 2.542,2 ms | 2.938,2 ms |

A jornada de abertura gerou 17.408 regras em cada arquivo de perfil. O APK assinado foi verificado com `assets/dexopt/baseline.prof` de 10.859 bytes. As regras de reprodução tiveram coleta no emulador, mas a transferência do perfil bruto excedeu o limite de caminho daquela execução no Windows. O perfil empacotado cobre a abertura. [Comandos e metodologia](../benchmark/README.md)

### Rolagem de 5 mil vídeos

O APK de benchmark indexou 5.000 MP4 sintéticos por SAF no AVD Android 14. A rolagem usou o perfil Auto com Econômico em uso. As oito iterações concluíram. A contagem mediana foi de 289 quadros por iteração, entre 282 e 330.

| Medida | Resultado |
| --- | --- |
| Quadros lentos pelo GfxInfo | Mínimo 33,96%, mediana 42,655%, máximo 54,33%. |
| Duração de CPU por quadro | P50 44,939 ms, P95 66,255 ms, P99 83,719 ms. |
| Excesso de prazo por quadro | P50 44,416 ms, P95 74,538 ms, P99 102,162 ms. |

O resultado descreve a rolagem nesse emulador. A meta de menos de 2% de quadros lentos em um teste controlado no POCO segue sem confirmação. A execução com 10 mil vídeos permanece na matriz.

### Limites da validação

- A matriz de codecs e contêineres ainda precisa de amostras dedicadas de HEVC, Dolby Vision, AV1, 4K60, VFR e MKV com várias faixas. A validação de legendas externas nesta fase se concentrou em SRT.
- A validação de armazenamento em SD e OTG requer volumes físicos e concessão manual no modo avançado. A revogação e a revalidação do acesso parcial ainda exigem um teste dedicado.
- PiP em APIs 26–30, postura dobrável, Bluetooth com fones e interrupções de chamada ficam na matriz restante. O teste de áudio no POCO usou a política de bateria configurada e durou alguns segundos.
- A inspeção estática e os testes de fábrica de perfis cobrem a política de recursos. A matriz restante inclui uma sessão prolongada de reprodução e rolagem sob observação de ANR e LeakCanary.

As capturas brutas, amostras sintéticas, traces e logs de dispositivo ficam no ambiente local. [Roadmap](ROADMAP.md)

## Sub-etapa 4.2

- `assembleDebug` verde e 7 testes de `SettingsBackupCodecTest` passaram. A exportação e restauração no POCO foram reaproveitadas da validação anterior.
- Uma passada na 0.3.0 instalada confirmou Biblioteca em pt-BR, seleção de Claro, Escuro, Preto AMOLED e Cor dinâmica, e restauração do tema Escuro. O player reproduziu H.264 e expôs os rótulos da posição, reprodução, opções e saltos.
- Os recursos de texto e plurais de pt-BR e inglês têm as mesmas chaves. A verificação visual anterior em inglês com fonte a 200% foi feita no tablet emulado.
- A passada desta sessão usou fonte a 90% e TalkBack desligado. O uso conjunto de TalkBack e fonte a 200% nas três telas do POCO permanece como pendência de validação. [Progresso](PROGRESSO.md)

## Sub-etapa 4.3

- Builds `assembleDebug` e `assembleRelease` verdes. Os 2 testes de `AppSettingsTest` passaram.
- O APK `1.0.0-rc1` com R8 e redução de recursos teve assinatura V2 e V3 verificada. O manifesto release mantém o backup automático desativado e os APKs foram verificados sem `INTERNET` e `ACCESS_NETWORK_STATE`. As atividades de entrada são exportadas, e o serviço de agendamento do WorkManager exige `BIND_JOB_SERVICE`.
- No mesmo smoke no POCO, o Android aceitou a atualização sobre a 0.3.0. A escolha de grade persistiu após abrir novamente o app e foi restaurada para lista, o estado anterior ao teste.
- Em **Sobre**, a aba **Agradecimentos** exibiu os quatro créditos e o acesso a **Licenças** ficou disponível. A amostra H.264 foi reproduzida na candidata.
- O APK assinado tem 3.453.495 bytes. SHA-256 `c62a68cf0f62e7983825ae0ae4d618449208ff54b190c2548adc01dc2164203f`. [Assinatura e guarda da chave](ASSINATURA.md)

## Sub-etapa 4.4

No POCO com Android 16, a variante `benchmarkRelease` usou um pacote próprio e o Baseline Profile de abertura já empacotado. A candidata assinada continuou instalada. A biblioteca de teste continha somente 5.000 MP4 sintéticos de 313.910 bytes, acessíveis por SAF em `Movies/_teste_player/RCM_BENCHMARK_5000`. A contagem foi conferida antes da execução. [Comandos e metodologia](../benchmark/README.md)

| Cenário | Resultado no POCO | Meta |
| --- | --- | --- |
| Partida a frio com perfil, 8 iterações | TTID de 311,1 ms a 386,0 ms, mediana de 338,3 ms | Abaixo de 600 ms · atingida |
| Rolagem de 5 mil vídeos, 8 iterações | 0% de quadros lentos pelo GfxInfo em cada iteração, com mediana de 309 quadros. CPU P95 de 7,1 ms e P99 de prazo em −4,0 ms | Abaixo de 2% · atingida |

A checagem complementar com 10 mil vídeos teve uma execução. A biblioteca exibiu os 10.000 itens antes do teste. Após reiniciar o processo, a preparação do Macrobenchmark atingiu o limite de 60 s de espera pela contagem. A rolagem de 10 mil ficou sem medição.

Após a publicação da v1, as duas pastas sintéticas de benchmark foram removidas do POCO com autorização. O aparelho registrou cerca de 4,5 GiB a mais de espaço livre. O índice de mídia do Android ficou sem registros dessas pastas, e a biblioteca voltou a exibir as pastas sem indicador de carregamento.

O Mi Video registrou 832 ms em uma abertura na fase 1, com outra biblioteca e outro método. O valor foi reaproveitado como referência histórica de partida. Uma comparação direta de rolagem exige a mesma biblioteca e metodologia. [Análise de referência](ANALISE_REFERENCIA.md)

A passada em debug percorreu Biblioteca, Configurações e a reprodução de um H.264 sintético. A sessão confirmou o estado de reprodução e o controle Pausar. O StrictMode registrou 35 avisos de leitura e 5 de escrita em disco no processo, incluindo chamadas que passam pela biblioteca e pelo player. O LeakCanary monitorou objetos ao sair do player. A passada curta ficou sem relatório de vazamento confirmado ou exceção fatal no log do processo.

## Sub-etapa 4.5

Em 1 de dezembro de 2026, `assembleDebug` e `assembleRelease` passaram. O APK `1.0.0` (versionCode 5) tem 3.453.495 bytes, assinatura V2 e V3, Baseline Profile empacotado e suporte a ARM e x86 em 32 e 64 bits. A inspeção do APK confirmou as permissões offline. [Assinatura e guarda da chave](ASSINATURA.md)

SHA-256 do [APK publicado no GitHub](https://github.com/Caliroee/rcm-player/releases/tag/v1.0.0), conferido após o download: `ad053db19a4ffc1bd92e5bc5ae077549cd11463e8c4d77831f23727914004ba1`.

| Ambiente | Aceite observado |
| --- | --- |
| POCO X7 Pro · Android 16 · ARM64 | A v1 assinada atualizou a RC1. Os nove vídeos reproduziram. Na troca de paisagem para retrato, a posição pausada permaneceu em 128.979 ms. A janela PiP mostrou o vídeo em reprodução. Ao desconectar o fone Bluetooth com o vídeo tocando, o Android registrou a mudança de rota e o player pausou na posição atual. |
| Android 8 · API 26 · x86_64 · cerca de 2 GB e 2 núcleos | Instalação, abertura, permissão legada e reprodução H.264 via `ACTION_VIEW` passaram. O vídeo chegou ao fim em 22 s. |
| Android 14 · API 34 · x86_64 | Na seleção parcial, só o vídeo vertical escolhido apareceu. Após revogar a permissão, o app voltou à tela de acesso. Durante o bloqueio da tela, a sessão H.264 continuou em reprodução e avançou. A variante debug tomou o foco de áudio e a versão assinada pausou. |

| Amostra no POCO | Resultado nesta configuração |
| --- | --- |
| H.264 com AAC · MP4 | Reprodução confirmada com imagem e áudio. Usada em rotação, PiP e desconexão Bluetooth. |
| HEVC Main e Main 10 · MP4 | As duas amostras, de 8 e 10 bits, apresentaram quadros com decodificador do aparelho. |
| VP9 · WebM e AV1 · MP4 | As duas amostras apresentaram quadros com decodificador do aparelho. |
| 4K60 · MP4 H.264 | Clipe de 3.840 × 2.160 a 60 fps apresentou quadros. A passada confirma reprodução, e o desempenho sustentado depende do clipe e do aparelho. |
| Vertical · MP4 H.264 com AAC | Apresentou quadros com orientação vertical. |
| MKV · H.264, duas faixas AAC e SRT embutido | Apresentou quadros. A amostra incluiu SRT externo ao lado do vídeo. A seleção de cada faixa ficou fora desta passada. |
| AVI · MPEG-4 Parte 2 | Apresentou quadros com o decodificador Android. O resultado cobre a combinação testada de contêiner e codec. |

O fechamento do PiP no POCO ficou inconclusivo nesta passada. O fechamento foi observado anteriormente no Android 17 emulado. TalkBack com fonte a 200% no POCO, PiP nas APIs 26–30 e áudio prolongado sob restrições de bateria seguem no checklist complementar. Os clipes e registros brutos permanecem no ambiente de teste. [Próximas etapas](ROADMAP.md)

## Sub-etapa 5.2

- `assembleDebug` e os quatro testes focados de busca e preferências passaram. A versão de teste atualizou a instalação no POCO com migração do banco Room da versão 2 para a 3.
- Os três arquivos de identidade no projeto coincidem byte a byte com os PNGs fornecidos. Os três cabeçalhos mostraram artes distintas ao trocar de tema no POCO. O RcM Claro mostrou a arte de fundo branco.
- No Android 14 emulado, um H.264 sintético apareceu em Recentes após tocar. Foi marcado como favorito e continuou em Favoritos após a limpeza confirmada de Recentes. Em modo privado, uma nova reprodução deixou Recentes vazio. O favorito persistiu após reiniciar o app e saiu da aba quando foi removido.
- O LeakCanary da edição debug no POCO registrou 0 vazamentos classificados como código do app e 1 retenção conhecida de biblioteca. O campo estático `android.content.res.ResourcesImpl.mAppContext` reteve um `SystemJobService` já destruído, com 1.029 bytes retidos. O diagnóstico vale para a análise observada. [Referência do LeakCanary](https://chromium.googlesource.com/external/github.com/square/leakcanary/%2B/d4f89097f44b9e6fe2d3a0ad83b6ead9f8690db3%5E1..d4f89097f44b9e6fe2d3a0ad83b6ead9f8690db3/)

## Sub-etapa 5.3

- `assembleDebug` e os três testes de validação de nome passaram. Na edição de teste do POCO, os detalhes do H.264 mostraram caminho, tamanho, duração, resolução, bitrate e as faixas AVC e AAC. A taxa de quadros depende dos metadados disponíveis e ficou ausente nessa amostra.
- Na API 34 emulada, a aprovação de escrita do MediaStore permitiu renomear uma amostra no armazenamento. A seleção de duas amostras abriu o compartilhamento do Android. A lixeira recebeu as duas após a confirmação do sistema.
- No MediaStore, Android 11 ou superior usa a lixeira do sistema. Nas versões anteriores, a exclusão tem confirmação explícita. Pastas SAF precisam de acesso de escrita e das capacidades do provedor. A lixeira SAF exige Android 17 ou posterior e suporte do provedor. As rotas legadas de escrita e os provedores SAF ficaram fora desta passada. [MediaStore](https://developer.android.com/training/data-storage/shared/media) · [DocumentsContract](https://developer.android.com/reference/android/provider/DocumentsContract)
- A passada curta em debug no POCO ficou sem novo relatório de vazamento no log filtrado.

Na publicação da prévia `v1.1.0-dev`, o APK de 3.556.007 bytes passou na verificação de assinatura V2 e V3 com a mesma chave da v1.0.0. No Android 14 emulado, a prévia atualizou a v1.0.0, abriu a biblioteca com a nova aba Favoritos e reproduziu a amostra H.264. [APK e checksum da prévia](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0-dev)

## Sub-etapa 5.4

- `assembleDebug` e os três testes de `PlaybackSegmentTest` passaram. Os casos cobrem a distância mínima de 250 ms, o limite da duração e a saída do trecho.
- Na edição de teste do POCO, um clipe H.264 voltou ao ponto A de um trecho de cerca de três segundos. Pelo seletor do Android, um segundo clipe entrou na fila, iniciou a reprodução e o primeiro foi removido da fila. A prévia apareceu durante o arraste e sumiu ao soltar.
- O log filtrado da edição debug ficou sem exceção fatal ou novo relatório do LeakCanary durante a passada. O comando **Tocar a seguir** com três ou mais vídeos e a prévia em outros codecs e perfis ficaram fora da checagem física.

## Sub-etapa 5.5

- `assembleDebug` e sete testes focados passaram. A conversão de 200% equivale a 602 mB de ganho-alvo. Os testes também cobrem os limites do atraso, o início e o fim da reprodução e a regressão básica da repetição A–B. [LoudnessEnhancer](https://developer.android.com/reference/android/media/audiofx/LoudnessEnhancer)
- No POCO, as três artes foram selecionadas na aba **Ícone do aplicativo**. O Android anunciou um atalho por vez. O atalho Brand Impact abriu o app e o ícone Escuro foi restaurado na edição de teste. O HyperOS voltou à tela inicial durante a troca. As três artes originais continuam no projeto e os arquivos da gaveta usam margens para a zona segura adaptativa. [Ícones adaptativos](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive)
- O clipe multifaixa sintético aceitou 125% e voltou a 100%. O ajuste de +2,5 s permaneceu aplicado ao reabrir o painel de legendas. O clipe voltou a tocar e o log filtrado ficou sem exceção fatal. A passada conferiu o estado do ajuste e a reprodução. A precisão visual dos tempos e o ganho em outras saídas ficam no checklist.
- Os 14 registros no LeakCanary correspondem a uma única assinatura de biblioteca, `ResourcesImpl.mAppContext` do sistema. A mesma referência reteve 11 instâncias de `SystemJobService` e 3 de `PlaybackService`. O 14º registro foi a terceira ocorrência de `PlaybackService`. A leitura após o teste permaneceu em 14 registros e zero assinaturas classificadas como vazamento do app. Na versão debug, a análise e os alertas continuam ativos e a gaveta exibe apenas o ícone do player. [Rastro conhecido no LeakCanary](https://github.com/square/leakcanary/blob/v2.14/shark-android/src/main/java/shark/AndroidReferenceMatchers.kt#L1435-L1454)

O APK de distribuição `1.1.0-dev.2` tem 3.666.879 bytes e código de versão 7. O `apksigner` validou os esquemas V2 e V3 e confirmou o certificado da prévia anterior. A compilação de distribuição, a compilação debug e os sete testes focados passaram na publicação. [APK e SHA-256 da prévia](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0-dev.2)

## Sub-etapa 5.6

- `assembleDebug` e nove testes focados passaram, incluindo a classificação de erros. O POCO mostrou `ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED` e seus detalhes ao abrir uma amostra sintética sem contêiner. O teste de decodificação por software com um codec realmente indisponível fica para a matriz de compatibilidade.
- No POCO, **K** pausou, **L** avançou 10 s e **J** recuou 10 s. Eventos de mídia do Android iniciaram, pausaram, avançaram e retrocederam. O teste usou os eventos do Android enviados por ADB. Fones e controles físicos ficam no checklist.
- **Salvar quadro** gravou um PNG válido de 1.830 × 1.220 na pasta de testes, a partir de um H.264 sintético. A captura usa a superfície do vídeo com até 1.920 pixels no maior lado e o seletor de destino do Android. [PixelCopy](https://developer.android.com/reference/android/view/PixelCopy)
- A checagem encontrou o `PlaybackService` iniciado mesmo após voltar do player. Depois da correção, o serviço saiu da lista de serviços ativos ao voltar de uma reprodução H.264. O log filtrado ficou sem exceção fatal.
- Os 16 registros iniciais do LeakCanary tinham uma única assinatura de biblioteca no campo `ResourcesImpl.mAppContext` do HyperOS. Eram 12 ocorrências de `SystemJobService` e 4 de `PlaybackService`. A leitura final registrou mais uma do agendador, totalizando 17, e zero assinaturas classificadas como vazamento do app. A correção atua no ciclo de vida do player. A referência do fabricante pode continuar sendo registrada pelo diagnóstico. [Rastro conhecido no LeakCanary](https://github.com/square/leakcanary/blob/v2.14/shark-android/src/main/java/shark/AndroidReferenceMatchers.kt#L1435-L1454)

## Sub-etapa 5.6.1

Galaxy J7 Prime2 (SM-G611MT), Android 9 (API 28), ABI principal `armeabi-v7a` e 2,75 GiB de RAM detectados pelo sistema. Instalação da edição debug da 5.6 por USB concluída. A biblioteca exibiu a pasta sintética e o MediaStore retornou quatro amostras na consulta. A busca por nome ficou inconclusiva porque a automação não conseguiu uma hierarquia estável na tela de busca.

| Amostra | Observação no J7 |
| --- | --- |
| H.264 em MP4 | Reprodução com imagem e SRT externo visível. |
| H.264 em MKV multifaixa | Quadros apresentados. |
| HEVC de 8 bits | Quadros apresentados. |
| HEVC Main 10 | Sem imagem. Exibiu `ERROR_CODE_DECODING_FAILED` e a opção de tentar por software. |
| AV1 em MP4 | A sessão entrou em reprodução e nenhum quadro foi apresentado na janela de teste. |

A tecla **K** pausou o H.264. Os eventos de mídia do Android reproduziram e pausaram. **Salvar quadro** produziu um PNG válido de 1.620 × 1.080 em `Movies/_teste_player/RCM_J7_561`. Ao voltar, o serviço saiu da lista de serviços ativos. O log filtrado ficou sem exceção fatal.

## Sub-etapa 5.7

- `assembleDebug` e 22 testes focados passaram. Eles cobrem o padrão de retrato, a leitura das escolhas de orientação, o estado do bloqueio e as regras existentes dos filtros.
- No POCO, um H.264 largo abriu em retrato. O botão no topo alternou para paisagem e voltou a retrato com a posição preservada. Uma abertura nova começa em retrato e a escolha manual vale para a sessão. Em telas grandes ou janelas em que o Android controla a orientação, o sistema pode manter o layout vigente. [Orientação no Android](https://developer.android.com/about/versions/16/behavior-changes-16#adaptive-layouts)
- O Android registrou **Continuar assistindo** como atalho do ícone ativo. A ação foi acionada por ADB e retomou o clipe sintético a partir da posição salva. O atalho considera vídeos visíveis com posição de retomada e abre Recentes quando a retomada não fica disponível.
- A confirmação do Android ativou **Proteger vídeos ocultos** e autorizou **Mostrar vídeos ocultos** no POCO. Depois de ir para segundo plano e reabrir o app, a proteção continuou ligada e a exibição voltou a ficar desativada. A edição debug manteve a proteção ativada após a passada. O log filtrado ficou sem exceções fatais. O Android 8 e o Android 9 usam a confirmação de credencial do sistema e ficam no checklist físico deste fluxo. [Confirmação de credencial](https://developer.android.com/reference/android/app/KeyguardManager#createConfirmDeviceCredentialIntent(java.lang.CharSequence,%20java.lang.CharSequence))

## Sub-etapa 5.8 e versão estável

- A composição Lottie tem 6.791 bytes, canvas de 512 × 512 e 84 frames a 120 fps. Ela é amostrada pelo relógio de quadros do Android. No POCO, a gravação da edição debug mostrou o Chevron, o monograma e a faísca. O aplicativo abriu a biblioteca e reproduziu o H.264 sintético. O log filtrado ficou sem falhas de renderização. A abertura física foi verificada no tema Escuro, e as outras paletas seguem o mapa de propriedades. A validação do J7 da 5.6.1 é anterior à inclusão desta abertura. [Especificação da animação](SPLASH.md)
- `assembleDebug`, `assembleRelease` e quatro testes focados passaram. O APK de distribuição tem 4.027.231 bytes, código de versão 8, está alinhado para páginas nativas de 16 KiB, e as assinaturas V2 e V3 coincidem com o certificado da prévia. O manifesto do APK está sem a permissão de rede. [Versão estável e SHA-256](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0)
- Na avaliação da variante `full`, a extensão oficial do Media3 usa FFmpeg para decodificar áudio, com decodificadores selecionáveis como AC-3 e DTS. A compilação upstream usa NDK, CMake e Ninja para gerar as bibliotecas de cada ABI. O NDK está ausente no ambiente de publicação. A distribuição do binário exigiria preparar o código-fonte correspondente e os avisos de licença segundo a configuração adotada. A variante ficou no backlog e as medidas de tamanho e compatibilidade dessa variante ficaram pendentes. O APK estável usa os decodificadores da edição principal. [Build da extensão Media3](https://github.com/androidx/media/tree/1.11.1/libraries/decoder_ffmpeg) · [Licença e distribuição do FFmpeg](https://ffmpeg.org/legal.html)

**— RcM**
