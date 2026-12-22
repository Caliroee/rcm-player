# RCM Player · Segundo ciclo

**Base publicada [v1.2.0 Cinema](https://github.com/Caliroee/rcm-player/releases/tag/v1.2.0) · 17 de 24 subetapas com entrega funcional · Medição da 8.1 pendente no POCO · Próxima 8.5**

Este roteiro acompanha o desenvolvimento local até a etapa 8.4. O código e o APK da versão estável ainda não incluem essas entregas.

O objetivo é encontrar uma cena com precisão, voltar a ela depois e personalizar a reprodução sem sobrecarregar o celular. A numeração continua o [primeiro roadmap](ROADMAP.md). A versão de distribuição será definida depois do aceite.

| Fase | Entrega | Subetapas |
| --- | --- | ---: |
| [6](#fase-6) | Navegação precisa e salto para um horário | 6 |
| [7](#fase-7) | Marcadores pessoais e capítulos do arquivo | 7 |
| [8](#fase-8) | Iluminação ambiente opcional | 5 |
| [9](#fase-9) | Perfis de equalização de áudio | 3 |
| [10](#fase-10) | Aceite e preparação da distribuição | 3 |

## Como trabalhar em sessões curtas

- **Um pedido, uma linha da tabela.** Ler [PROGRESSO.md](PROGRESSO.md), a linha atual e apenas os trechos de código necessários. Parar após a entrega e aguardar “continue”. Ao receber “salvar”, registrar o trabalho parcial e o próximo passo.
- Para código, compilar o debug, executar só os testes afetados e, quando houver interação, fazer no máximo uma verificação curta por subetapa com vídeo sintético. Para documentação, conferir links e diferenças. Reservar a suíte completa para 10.3.
- Após duas tentativas sem êxito, registrar a limitação. Parar o fluxo afetado diante de falha crítica, perda de dados ou regressão essencial. Não ampliar o escopo para tentar fazer um recurso opcional funcionar em todos os aparelhos.
- Ao fechar cada linha, marcar o resultado, anotar evidência e pendência em poucas palavras, atualizar o contador e o próximo passo. Commit pequeno com autoria **RcM**. Publicação, envio ao remoto e instalação dependem de autorização.
- Uma avaliação pode terminar com “adiado”. Marcar as linhas dependentes como “dispensadas” com o motivo, sem contar a funcionalidade como entregue. O contador mede trabalho concluído, não uma promessa de compatibilidade.

**Restrições comuns.** Android 8+ (API 26), Media3 e uma única sessão, funcionamento offline, sem anúncios ou coleta. Preservar os três temas RcM, os ícones e a abertura. Novos controles precisam de rótulos pt-BR/en, alternativa acessível aos gestos e suporte a fonte ampliada. Não publicar mídia pessoal, diagnósticos brutos ou chaves.

<a id="fase-6"></a>
## 6 · Seek Inteligente

A v1.2.0 já oferece toque duplo lateral, intervalo configurável, gesto horizontal e prévia em aparelhos compatíveis. Evoluir PlayerGestures e SeekFramePreview sem substituir o player.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 6.1 · Concluída | Cálculo dos saltos com janela inicial de 400 ms entre toques. Com passo de 10 s, dois, três e quatro toques no mesmo lado produzem +10, +20 e +30 s. | Debug compilado e 7 testes locais aprovados com tempos simulados. Incluem recuo, outro intervalo, troca de lado, expiração, reinício e limites do vídeo. Sem alteração de tela. |
| 6.2 · Concluída | Gestos laterais com indicador de deslocamento limitado à duração. A sequência reinicia por vídeo. | Debug compilado e 8 testes aprovados, incluindo reinício simulado. No emulador Android 17 com H.264 sintético, quatro toques avançaram 30 s e três recuaram 20 s. O indicador mostrou +6,282 s no fim. Centro, borda, bloqueio e 2× conferidos. Sem teste físico. |
| 6.3 · Concluída | Busca fina na barra. Subir o dedo reduz a sensibilidade de 100% a 10% sem deslocar o tempo. Soltar confirma. | Debug compilado e 6 testes locais aprovados. No emulador Android 17, mover 115 px avançou 60,212 s a 100% e 6,021 s a 10%. Cancelar manteve a posição em 146,080 s no clipe pausado. Sem teste físico. |
| 6.4 · Concluída | Prévia ampliada com destino e diferença desde o início do arraste. A imagem usa um quadro-chave aproximado. Os tempos independem da imagem. | Debug e 9 testes passaram. No emulador Android 17, inverter o arraste mostrou 01:23 e −89,009 s, com destino em 83,250 s. No Econômico, apenas 02:27 e +47,123 s. Sem teste físico. |
| 6.5 · Concluída | Resposta tátil opcional nos saltos e mudanças de precisão. Desligada por padrão em Gestos. Usa a [resposta tátil do Android](https://developer.android.com/develop/ui/views/haptics/haptic-feedback) e integra o backup local. | Debug e 29 testes passaram. No emulador Android 17, a opção iniciou desligada, permaneceu ligada após reabrir e pôde ser desativada. Pulso físico e silêncio com resposta tátil do sistema desativada pendentes no aparelho. |
| 6.6 · Concluída | Ir para o tempo no menu, com minutos, segundos e horas opcionais. Verifica formato, duração e permissão de busca antes de saltar. | Debug e 6 testes passaram. No emulador Android 17, 12:34 foi recusado no clipe de 5 min sem alterar a posição. 02:34 levou a 154 s em pausa. Foco, rótulos e erro conferidos na árvore de acessibilidade. TalkBack ativo e aparelho físico pendentes. |

<a id="fase-7"></a>
## 7 · Marcadores Inteligentes e capítulos

Um favorito identifica um vídeo inteiro. Um marcador guarda um instante escolhido pelo usuário. Um capítulo vem do arquivo e é somente leitura.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 7.1 · Concluída | Marcadores no Room por caminho completo ou URI, ordenados por posição, com título e nota opcionais. A migração 3 → 4 adiciona apenas uma tabela e um índice. | Debug, 2 testes locais e 2 testes de migração no emulador Android 17 passaram. Banco sintético criado pelo esquema da v1.2.0 preservou histórico, faixas, proporção e favoritos após reabertura. Vídeos homônimos ficaram separados. Sem teste físico. |
| 7.2 · Concluída | **Salvar marcador** na barra superior e **Opções do player → Marcadores** para voltar a um ponto. O controle de acesso bloqueia leitura e gravação em modo privado, em ocultos bloqueados e para vídeos com acesso apenas temporário. | Build debug, 2 testes locais e 4 instrumentados passaram. No emulador Android 17, os pontos reapareceram em ordem e o salto voltou a 172,259 s em pausa. No modo privado, o botão e a lista sumiram. Sem teste físico. |
| 7.3 · Concluída | Em **Marcadores → Editar**, salvar título e nota ou excluir com confirmação. As operações alteram somente o marcador escolhido e revalidam o acesso ao vídeo. | Build debug, 2 testes locais e 5 instrumentados passaram. Persistência, isolamento de marcadores no mesmo instante, histórico e favoritos verificados. No emulador Android 17, cancelar preservou o item e confirmar o removeu sem mudar a posição. H.264 por software. Sem teste físico. |
| 7.4 · Concluída | Marcas na barra e saltos entre marcadores separados dos botões da fila. A lista mostra milissegundos para pontos no mesmo segundo. Com repetição A–B, os saltos incluem A e excluem B. | Build debug e 14 testes locais passaram. No emulador Android 17, os dois botões mantiveram a pausa, a lista permitiu selecionar 00:03,149 e 00:03,408 separadamente e o ponto B ficou bloqueado. H.264 por software. Sem teste físico. |
| 7.5 · Concluída | Miniaturas sob demanda para marcadores visíveis e acessíveis. Cache de até dez imagens em memória por vídeo e posição, limitado à lista. Sair cancela as solicitações e descarta leituras em andamento. API 26 e perfil Econômico mantêm a lista em texto. | Build debug e 14 testes locais passaram. No emulador Android 17 com H.264 por software, oito miniaturas conferidas durante a rolagem. Tocar em 00:54 levou a 54,193 s em pausa. Sem teste físico. |
| 7.6 · Concluída | **Capítulos viáveis com Media3 1.11.1.** ExoPlayer e MediaController receberam títulos e intervalos nas amostras MP4 e MKV. | Build debug e quatro testes instrumentados passaram no emulador Android 17. Nenhum capítulo nos dois controles. |
| 7.7 · Concluída | **Opções do player → Capítulos do arquivo** lista os capítulos legíveis em ordem, sem edição e separados dos marcadores. Tocar no título ou horário leva ao início do capítulo. | Build debug, 8 testes locais e 4 instrumentados passaram. No emulador Android 17, cada amostra com capítulos mostrou três itens. Saltos para 1,250 s no MP4 e 3,500 s no MKV preservaram a pausa. A opção sumiu nos dois arquivos sem capítulos. Sem teste físico. |

### 7.6 e 7.7 · Leitura e navegação por capítulos

O teste usou uma sessão local isolada e quatro arquivos sintéticos de cinco segundos com H.264 e AAC. O FFmpeg gerou os pares e confirmou os capítulos antes do teste. Os dois leitores retornaram os mesmos dados.

| Formato | Capítulos lidos em segundos | Arquivo de controle |
| --- | --- | --- |
| MP4 | Início 0–1,250 · Cena 2 1,250–3,500 · Fim 3,500–5 | Nenhum |
| MKV | Início 0–1,250 · Cena 2 1,250–3,500 · Fim 3,500–5 | Nenhum |

O player lê as entradas `Chapter` de `Format.metadata` em `currentTracks` ([notas do Media3](https://developer.android.com/jetpack/androidx/releases/media3)). Cada faixa trouxe três entradas. O player desconta o deslocamento da janela, agrupa cópias com mesmo início e título e ignora capítulos ocultos ou sem início válido. Capítulos sem título recebem um número. A verificação da interface usou os quatro arquivos via `ACTION_VIEW` e a opção de decodificação por software no emulador.

<a id="fase-8"></a>
## 8 · Modo Cinema Imersivo

O caso principal é um vídeo horizontal visto com o celular em pé. O brilho ocupa só as faixas livres. Nenhum filtro deve alterar a imagem original.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 8.1 · Funcional no emulador | Amostragem das bordas com PixelCopy na superfície existente. Uma grade reutilizável de 32 × 18 em memória, no máximo uma cópia pendente e nenhum quadro salvo. Ainda sem efeito visual no player. | Build debug e 2 testes locais passaram. No teste instrumentado, o mesmo clipe terminou sem e com amostragem. As quatro bordas mudaram conforme as duas cenas. O leitor recusou pedidos simultâneos e descartou o resultado após fechar. Desempenho no POCO pendente. |
| 8.2 · Concluída | Gradientes nas faixas livres, atrás do vídeo, das legendas e dos controles. O zoom ajusta a região lida e a amostragem para quando o vídeo ocupa a tela. Prévia somente em debug até a opção da 8.4. | Build debug, 7 testes locais e 1 instrumentado passaram. No emulador Android 17 com decodificação por software, conferidos retrato, paisagem, Ajustar, Cortar, Original, pinça, legenda e controles. Sem teste físico. |
| 8.3 · Concluída | Transições de 400 ms a partir da cor visível. Cada borda confirma mudanças bruscas na leitura seguinte. Limites iniciais de 4 leituras/s no Equilibrado e 5 no Alto. Automático segue o perfil efetivo. Econômico não faz leituras. | Build debug, 16 testes locais e 2 instrumentados passaram no emulador Android 17. Cortes entre branco e preto passaram por tons intermediários. A falha de leitura fez o brilho voltar ao preto. Prévia apenas em debug, sem medição no POCO. |
| 8.4 · Concluída | **Configurações → Vídeo → Cinema Imersivo**. Desligado por padrão, intensidade de 0 a 100% com valor inicial de 50%. DataStore e backup JSON preservam a escolha. Intensidade zero e AMOLED impedem a amostragem sem alterar a paleta da biblioteca. | Build debug e 21 testes locais passaram. No emulador Android 17, 75% persistiu após reiniciar o processo. Faixas pretas em 0% e em AMOLED com 100%. Ao voltar para RcM Escuro, a iluminação voltou. Sem teste físico. |
| 8.5 | Suspender o efeito em pausa, PiP, segundo plano, economia de bateria e saída do player. | Confirmar que o trabalho cessa e retorna uma única vez quando aplicável. Validar no J7 ou registrar a limitação e manter o recurso desativado no perfil econômico. |

**Pendência da 8.1 no POCO.** Comparar dois trechos equivalentes do mesmo clipe, com a mesma orientação, perfil e decodificador. Medir custo, fluidez da interface e quadros descartados com a amostragem desligada e ligada. Verificar retenção ao sair. Se houver engasgos recorrentes, retenção ou necessidade de outro decodificador, adiar o efeito. A verificação funcional no emulador Android 17 usou decodificação por software e intervalo de 250 ms apenas para o teste.

<a id="fase-9"></a>
## 9 · Equalização opcional

O reforço de volume já existe. O objetivo aqui é ajustar o equilíbrio entre frequências usando os recursos disponíveis na saída de áudio.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 9.1 | **Viabilidade de áudio.** Consultar bandas e perfis fornecidos pelo Android na sessão do Media3. | Criar e liberar o efeito em teste isolado. Se não houver suporte ou perfis utilizáveis, manter o áudio original e dispensar os controles incompatíveis. |
| 9.2 | Oferecer **Desligado** e os perfis disponíveis no aparelho. Persistir a escolha compatível. | A opção padrão preserva o som original. Selecionar um perfil não altera o volume do sistema. Um perfil ausente volta a Desligado. |
| 9.3 | Integrar o ciclo de vida do efeito à sessão e ao reforço de volume existente. | Verificar uma troca de saída, pausa ao desconectar fones, retomada e encerramento. Evitar efeitos duplicados e desativar combinações que provoquem distorção. |

<a id="fase-10"></a>
## 10 · Aceite e distribuição

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 10.1 | Verificar navegação, marcadores e acessibilidade em uma passada no POCO. | Conferir fonte ampliada, TalkBack, retrato/paisagem, modo privado, fila e A–B. Registrar o que não foi possível testar. |
| 10.2 | Comparar reprodução no POCO e no J7 com o mesmo H.264 sintético. | Conferir PiP onde disponível, áudio em segundo plano e retorno à biblioteca. Separar travamentos da UI, quadros de vídeo descartados e retenções. Não comparar debug com release. |
| 10.3 | Fechar a versão candidata, revisar documentação e preparar APK assinado. | Suíte unitária e builds debug/release, certificado igual ao da v1.2.0, código maior que 9, sem INTERNET ou LeakCanary na distribuição. Com autorização, testar atualização preservando dados e publicar o mesmo APK verificado. |

## Referências e limites

O [repositório do VLC](https://github.com/videolan/vlc) orienta o comportamento de [ir para o tempo](https://github.com/videolan/vlc/blob/master/modules/gui/qt/dialogs/gototime/gototime.cpp), [marcadores](https://github.com/videolan/vlc/blob/master/modules/gui/qt/dialogs/bookmarks/bookmarks.cpp), [capítulos](https://github.com/videolan/vlc/blob/master/include/vlc_player.h#L1153-L1208) e [equalização](https://github.com/videolan/vlc/blob/master/modules/audio_filter/equalizer.c). Implementação própria em Kotlin e Compose sobre Media3. Sem incorporar código, interface, marca, predefinições ou binários do VLC.

Consultar [PixelCopy](https://developer.android.com/reference/android/view/PixelCopy) e [Equalizer](https://developer.android.com/reference/android/media/audiofx/Equalizer) nas avaliações. Troca de motor, codecs extras, rede e correções de diagnóstico fora destas entregas permanecem em trilhas separadas.

**— RcM**
