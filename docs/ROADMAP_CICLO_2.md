# RCM Player · Segundo ciclo

**Base publicada [v1.2.0 Cinema](https://github.com/Caliroee/rcm-player/releases/tag/v1.2.0) · 0 de 24 subetapas concluídas · Próxima 6.1**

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

A v1.2.0 já oferece toque duplo lateral, intervalo configurável, gesto horizontal e prévia em aparelhos compatíveis. Evoluir [PlayerGestures](../app/src/main/java/com/rcm/player/player/PlayerGestures.kt) e [SeekFramePreview](../app/src/main/java/com/rcm/player/player/SeekFramePreview.kt) sem substituir o player.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 6.1 | Calcular saltos consecutivos em Kotlin puro. O primeiro toque duplo inicia a sequência. Cada toque adicional no mesmo lado soma um intervalo. | Testar com relógio simulado. Com passo de 10 s, dois, três e quatro toques produzem +10, +20 e +30 s. Cobrir recuo, outro intervalo, troca de lado, expiração e limites do vídeo. Sem alterar a tela. |
| 6.2 | Ligar o cálculo ao gesto e mostrar o deslocamento acumulado sobre o vídeo. | O indicador mostra o salto real mesmo no fim do vídeo. Trocar de vídeo limpa a sequência. Centro, bloqueio, bordas do sistema e pressão para 2× continuam funcionando. |
| 6.3 | Ao arrastar a partir da barra e subir o dedo, reduzir gradualmente a velocidade da busca. | O mesmo movimento horizontal percorre menos tempo no modo fino. Mudar de faixa de precisão não desloca a posição. Soltar confirma e cancelar preserva a reprodução anterior. |
| 6.4 | Ampliar a prévia com horário de destino e diferença em relação ao ponto inicial. | A última posição prevalece ao arrastar rápido. Sem miniatura disponível ou no perfil econômico, mostrar apenas os tempos. Não prometer o quadro exato com a prévia por quadro-chave. |
| 6.5 | Oferecer resposta tátil opcional nos saltos e mudanças de precisão. | Desligar a opção ou a vibração do sistema silencia o efeito. Não vibrar a cada movimento. A preferência sobrevive à reabertura. |
| 6.6 | Adicionar **Ir para o tempo** ao menu, com minutos, segundos e horas opcionais. | Digitar 12:34 leva ao ponto solicitado em vídeo navegável. Entrada inválida, duração desconhecida ou fora do limite não altera a posição. Operável com TalkBack. |

<a id="fase-7"></a>
## 7 · Marcadores Inteligentes e capítulos

Um favorito identifica um vídeo inteiro. Um marcador guarda um instante escolhido pelo usuário. Um capítulo vem do arquivo e é somente leitura.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 7.1 | Criar a persistência local de marcadores no Room com identificador do vídeo, posição, título e nota opcionais. | Testar migração a partir do banco da v1.2.0 sem recriar tabelas de histórico ou perder favoritos. Dois vídeos de mesmo nome permanecem separados. |
| 7.2 | Salvar a posição com um toque, listar marcadores do vídeo e tocar para voltar ao ponto. | Reabrir o vídeo mantém a lista em ordem. Em modo privado não exibir nem gravar marcadores. Não revelar itens ocultos bloqueados nem persistir acesso temporário indevido. |
| 7.3 | Editar título e nota e remover um marcador com confirmação. | A alteração persiste. Cancelar a remoção mantém o item. Nenhuma operação modifica o vídeo, o histórico ou os favoritos. |
| 7.4 | Desenhar marcas na barra e oferecer ações de marcador anterior e seguinte. | Marcas próximas continuam selecionáveis pela lista. Não confundir com anterior/próximo da fila. Respeitar os limites da repetição A–B. |
| 7.5 | Carregar miniaturas sob demanda na lista reaproveitando a extração de prévias. | A chave distingue posições do mesmo vídeo. Cancelar ao sair, respeitar o perfil econômico e evitar gravar imagens de vídeos protegidos em disco. |
| 7.6 | **Viabilidade de capítulos.** Verificar o que a versão atual do Media3 expõe em uma amostra com capítulos conhecidos e outra sem capítulos. | Registrar horários e títulos disponíveis por formato. Se o acesso exigir novo motor ou analisador pesado, adiar 7.7 e manter os marcadores pessoais. |
| 7.7 | Se 7.6 passar, listar **Capítulos do arquivo** separadamente dos marcadores. | Tocar no capítulo navega ao início. Não oferecer edição. Ocultar a seção quando não houver capítulos legíveis. |

<a id="fase-8"></a>
## 8 · Modo Cinema Imersivo

O caso principal é um vídeo horizontal visto com o celular em pé. O brilho ocupa só as faixas livres. Nenhum filtro deve alterar a imagem original.

| Etapa | Entrega pequena | Critério de conclusão |
| --- | --- | --- |
| 8.1 | **Viabilidade de cor.** Comparar efeito desligado e amostragem reduzida das bordas do mesmo clipe. Partir de [VideoFrameCapture](../app/src/main/java/com/rcm/player/player/VideoFrameCapture.kt), sem salvar imagens. | Medir custo e fluidez em dois trechos equivalentes no POCO. No máximo uma leitura pendente. Se houver engasgos recorrentes, retenção ou necessidade de outro decodificador, adiar o efeito. |
| 8.2 | Desenhar gradientes apenas no espaço livre, conforme proporção, rotação e zoom. | Uma cena azul ilumina as faixas sem cobrir vídeo, legendas ou controles. Sem espaço livre, parar a amostragem. |
| 8.3 | Suavizar a mudança entre cores e limitar a frequência por perfil. | Um corte entre cenas claras e escuras não provoca flashes. Falha de leitura retorna ao preto. Não extrair uma imagem por quadro da tela. |
| 8.4 | Adicionar opção desligada por padrão, intensidade de 0 a 100% e preto absoluto no AMOLED. | Ao reabrir, a escolha permanece. Intensidade zero e AMOLED mantêm as faixas pretas sem amostragem. A paleta da biblioteca permanece intacta. |
| 8.5 | Suspender o efeito em pausa, PiP, segundo plano, economia de bateria e saída do player. | Confirmar que o trabalho cessa e retorna uma única vez quando aplicável. Validar no J7 ou registrar a limitação e manter o recurso desativado no perfil econômico. |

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
