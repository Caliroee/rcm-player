# Filtros da biblioteca

A fase 3 amplia o scanner do MediaStore com pastas SAF, modo avançado, ocultos e a tela **Itens filtrados**. Em **Configurações → Filtros da biblioteca** é possível escolher o perfil, editar limites e incluir Status e Stories. Os filtros alteram a visibilidade na biblioteca. As exceções por vídeo ficam no banco local.

## Perfis

| Perfil | Duração mínima | Tamanho mínimo | Resolução mínima | Regras de relevância |
| --- | ---: | ---: | ---: | --- |
| Padrão | 3 s | 200 kB | Desligada | Regras de caminho, nome e tipo |
| Rigoroso | 10 s | 1 MB | 480 px no lado menor | Mesmas regras, com limiares mais altos |
| Mostrar tudo | Desligada | Desligado | Desligada | Ignora regras de relevância e conserva os controles de acesso e visibilidade |
| Personalizado | Editável | Editável | Editável | Editável por pasta ou padrão glob |

Os limiares iniciais do perfil Rigoroso são propostas. Cada limiar aceita `0` para desligar e inclui a igualdade. Tamanhos em bytes seguem a unidade decimal exibida, com 200 kB equivalentes a 200.000 bytes. Medir a resolução pelo menor lado mantém o mesmo critério para vídeos em retrato e paisagem. Alterar um valor parte de uma cópia do perfil ativo no Personalizado.

## Ordem das decisões

1. Aplicar escopo de acesso e pastas monitoradas. Uma fonte desativada, volume indisponível, pasta excluída ou item sem permissão fica fora do índice visível. Quando a consulta informar `IS_PENDING` ou `IS_TRASHED`, respeitar o estado do provedor. Um escopo que mudou é revalidado ao voltar ao app. [MediaStore](https://developer.android.com/training/data-storage/shared/media) · [Acesso parcial no Android 14](https://developer.android.com/about/versions/14/changes/partial-photo-video-access)
2. Aplicar a fonte opcional de Status/Stories. Pastas reconhecidas, como `WhatsApp/Media/.Statuses`, ficam fora por padrão. Ativar a fonte inclui os itens reconhecidos que forem acessíveis, mesmo quando o ponto inicial fizer parte do nome padrão da pasta. Outros sinais de ocultação, como `.nomedia` ou outro segmento iniciado por ponto, seguem a política de ocultos.
3. Aplicar visibilidade de ocultos. Um arquivo ou pasta com nome iniciado por `.` ou sob uma pasta com `.nomedia` é oculto. Uma flag por vídeo representa a ocultação feita no app. Com **Mostrar vídeos ocultos** ligado, os itens elegíveis por essas regras reaparecem com selo **Oculto**. Arquivos omitidos pelo MediaStore podem ser encontrados em uma árvore SAF quando o provedor os expõe ou pelo modo avançado nos caminhos permitidos pelo Android. [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) · [Acesso a todos os arquivos](https://developer.android.com/training/data-storage/manage-all-files)
4. Selecionar candidatos pelo MIME `video/*` ou pela extensão final. Admitir `mp4`, `m4v`, `mkv`, `webm`, `mov`, `avi`, `3gp`, `3g2`, `ts`, `m2ts`, `mts`, `mpg`, `mpeg`, `flv`, `wmv` e `ogv`. Confirmar vídeo por largura e altura positivas vindas do índice ou pela presença de `METADATA_KEY_HAS_VIDEO` na inspeção. `video/*` e extensão são pistas para investigação. Áudio com extensão de vídeo e ausência confirmada de faixa de vídeo ficam de fora. [Colunas do MediaStore](https://developer.android.com/reference/android/provider/MediaStore.MediaColumns) · [MediaMetadataRetriever](https://developer.android.com/reference/android/media/MediaMetadataRetriever#METADATA_KEY_HAS_VIDEO)
5. Aplicar as exceções por item e as regras do perfil. **Sempre mostrar** remove a ocultação manual e ignora regras de relevância do perfil. A fonte, o escopo, a ocultação no sistema de arquivos e a confirmação da faixa de vídeo continuam valendo. **Sempre esconder** substitui a exceção anterior pela flag de ocultação manual. **Usar regra do perfil** remove a escolha persistida. Uma mudança de perfil conserva as escolhas por vídeo.

Os testes de acesso e os filtros baratos podem encerrar a decisão antes da inspeção da faixa. Se **Sempre mostrar** liberar um candidato antes barrado, o scanner confirma a faixa antes de incluí-lo. A falta de um campo de metadados difere de um valor abaixo do mínimo. Um candidato com faixa confirmada pode aparecer com duração ou resolução desconhecida e sem o selo correspondente. Uma tentativa inconclusiva de confirmar a faixa recebe motivo próprio e pode ser refeita manualmente na tela de itens filtrados.

## Motivos exibidos

A tela **Itens filtrados** guarda o motivo principal e os demais motivos conhecidos em ordem estável. A ordem abaixo resolve coincidências dentro de cada grupo. O motivo principal tem texto em recursos de idioma e pode incluir o valor recebido, a regra aplicada e o limiar. O controle de ocultos também vale para nomes e miniaturas nessa tela. Grupos fora do escopo podem ser explicados pela configuração da fonte, sem abrir ou enumerar arquivos em áreas inacessíveis.

| Código | Regra |
| --- | --- |
| `STATUS_SOURCE_DISABLED` | Status ou Story em fonte opcional desativada |
| `MANUALLY_HIDDEN` | Flag **Sempre esconder** no banco local |
| `NOMEDIA_ANCESTOR` | `.nomedia` encontrado na pasta do arquivo ou em uma pasta ancestral acessível |
| `DOT_NAME` | Nome de pasta ou arquivo começa com `.` fora da exceção da fonte de Status |
| `TYPE_UNRECOGNIZED` | MIME e extensão fora da lista de candidatos |
| `NO_VIDEO_TRACK` | Arquivo legível com ausência confirmada de faixa de vídeo |
| `VIDEO_TRACK_UNCONFIRMED` | Inspeção inconclusiva após erro de leitura ou metadados indisponíveis |
| `CUSTOM_EXCLUSION` | Pasta ou padrão glob selecionado no perfil Personalizado |
| `TRASH_OR_PENDING_PATH` | Segmento `.Trash*`, `.trashBin`, `LOST.DIR` ou nome de arquivo com prefixo `.trashed-` ou `.pending-` |
| `CACHE_OR_TEMP_PATH` | Segmento `.thumbnails`, `.cache`, `cache`, `temp` ou `tmp` |
| `OEM_THEME_OR_WALLPAPER` | Subpastas identificadas como recursos do fabricante, como `MIUI/theme` e `MIUI/wallpaper` |
| `MESSENGER_ANIMATION` | Pasta `WhatsApp Animated Gifs` ou `.webm` em área reconhecida de stickers do Telegram |
| `APP_OR_GAME_ASSET` | Subpasta com contexto reconhecido de recursos de apps ou jogos, como `Android/obb` quando legível |
| `MOTION_PHOTO_CLIP` | Arquivo separado com indício explícito de Live/Motion Photo no nome ou contexto e duração inferior a 3 s |
| `BELOW_MIN_DURATION` | Duração conhecida inferior ao limiar ativo |
| `BELOW_MIN_SIZE` | Tamanho conhecido inferior ao limiar ativo |
| `BELOW_MIN_RESOLUTION` | Menor lado conhecido abaixo do limiar ativo |

As regras de caminho ignoram diferenças de maiúsculas e minúsculas. Use caminhos relativos à fonte e `/` como separador. `*` corresponde a zero ou mais caracteres do segmento, `**` em um segmento próprio percorre níveis de pasta e `?` corresponde a um caractere. O segmento `cache` preserva uma pasta chamada `Cacheados`. `Android/media` pode conter vídeos do usuário e recebe classificação por subpasta.

Gravações de tela identificadas por contexto conhecido ficam fora das heurísticas de animação, clipes de Motion Photo e recursos de apps. Seguem os limiares que o usuário ativar e as exclusões que cadastrar. Para clipes curtos sem sinais de Motion Photo, a duração só aciona o limiar do perfil. Suporte à reprodução é avaliado separadamente. O app pode listar um arquivo com faixa de vídeo reconhecida e informar que aquele contêiner, perfil ou codec depende do aparelho. MOV, AVI, 3G2, M2TS/MTS, FLV, WMV e OGV entram na matriz de confirmação de compatibilidade. [Formatos do ExoPlayer](https://developer.android.com/media/media3/exoplayer/supported-formats)

## Varredura e deduplicação

**Pastas monitoradas** mostra a contagem de vídeos distintos que passam pelos filtros, respeitando a opção recursiva. Pastas conhecidas continuam acessíveis na configuração quando desativadas, com indicação do estado. No Android 11+, o seletor de pastas restringe as raízes internas e de cartões SD considerados confiáveis, além de `Download`, `Android/data` e `Android/obb`. Cartão SD e OTG dependem dos diretórios disponibilizados pelo provedor. [Restrições do seletor de pastas](https://developer.android.com/training/data-storage/shared/documents-files#access-restrictions)

1. A interface `VideoSource` fornece lotes de candidatos e informa a origem de cada URI. O MediaStore fornece o índice padrão. SAF percorre filhos de cada diretório autorizado com `DocumentsContract` e `ContentResolver.query`, consultando ID, nome, MIME, tamanho e data. O modo avançado percorre o sistema de arquivos autorizado, sem revisitar diretórios por links ou sair das raízes monitoradas. Quando detectado em árvore acessível, `.nomedia` é avaliado antes dos filhos e herdado pelos descendentes. [Contrato de documentos](https://developer.android.com/reference/android/provider/DocumentsContract) · [Arquivos de mídia compartilhados](https://developer.android.com/training/data-storage/shared/media)
2. Unir referências ao mesmo arquivo por identidade conhecida da fonte ou por caminho canônico quando resolvível e comprovadamente no mesmo volume. Sem caminho canônico, comparar nome completo normalizado, tamanho e data normalizada na precisão fornecida por ambos. Só unir uma correspondência inequívoca e entre fontes compatíveis. Campos ausentes, caminhos conhecidos distintos ou múltiplas correspondências mantêm as entradas separadas. Guardar as URIs de origem e selecionar a melhor via ainda autorizada para abrir o vídeo. Assim, revogar acesso em uma fonte preserva a referência de outra.
3. No primeiro estágio, avaliar regras de caminho, nome, tipo e tamanho e aproveitar duração e dimensões já fornecidas pelo índice. Fazer leituras e gravações em lotes fora da thread principal. Publicar no Room os itens já decididos e o progresso dos lotes pelo fluxo de dados. O progresso indica descoberta e verificação quando o total ainda é desconhecido.
4. No segundo estágio, enriquecer apenas os metadados necessários que faltam com `MediaMetadataRetriever`. Liberar o recurso ao fim de cada item, limitar concorrência conforme o perfil de desempenho e cancelar trabalho ao interromper a varredura. Preferir guardar resultados independentes do perfil de filtro. A chave do cache de metadados é `(uri, tamanho, data de modificação)` com a versão do leitor. Em fontes sem dados confiáveis de modificação, usar o sinal de mudança do provedor quando disponível e reavaliar em atualização manual. Erros temporários admitem nova tentativa. Uma mudança de perfil reaplica regras aos metadados existentes.
5. No MediaStore API 30 ou superior, manter versão e geração por volume e consultar `GENERATION_MODIFIED` com limite superior capturado no começo do lote. Avançar o ponto de sincronização junto da persistência dos resultados. Usar `ContentObserver` com agregação de eventos para atualização incremental. Reconciliar IDs para detectar remoções, com enumeração leve em API 26–29, ao mudar o escopo ou quando a versão do índice mudar. Uma fonte temporariamente indisponível e um arquivo removido geram estados diferentes. O scanner também é acionado na abertura, por atualização manual e por trabalho único do WorkManager sujeito a orçamento de execução do Android. [MediaStore](https://developer.android.com/reference/android/provider/MediaStore) · [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager)

## Testes de aceitação

O `FilterPipelineTest` cobre as regras puras em 18 testes, incluindo controles negativos, perfis, limites, ocultos, motivos e exceções. O teste de integração no dispositivo usa mídia sintética para exercitar as permissões e a leitura de arquivos.

| Área | Casos unitários e de integração planejados |
| --- | --- |
| Tipo e faixa | Cada extensão candidata em maiúscula e minúscula, MIME de vídeo com extensão ausente, MIME genérico com extensão da lista, extensão dupla, MP4/3GP com só áudio e falha temporária da inspeção |
| Limiares | Valores imediatamente abaixo, iguais e acima dos critérios de duração, tamanho e resolução, `0` para desligar, metadado desconhecido, vídeo em retrato e mudança de perfil |
| Caminho e nome | Teste positivo e caso vizinho legítimo por regra de cache, temporário, lixeira, pendência, tema, papel de parede, GIFs, sticker, recursos de app e Motion Photo. Gravação de tela e vídeo curto comum são casos de controle |
| Glob e pastas | Segmentos, prefixos, `*`, `**` e `?`, nomes com acentos e emoji, raiz desativada, subpasta excluída e profundidade recursiva ligada ou desligada |
| Ocultos e Status | `.nomedia` herdado, pasta e arquivo iniciados por `.`, `.Statuses` ligado e desligado, oculto marcado no banco, origem inacessível e combinação de sinais |
| Exceções | Mostrar item abaixo do mínimo, esconder item elegível, limpar escolha, persistir após reinício, alternar perfis e respeitar falta de acesso, origem desativada e ausência de faixa |
| Mesclagem | Mesmo arquivo por caminhos equivalentes, dois volumes, URI alternativa disponível, empate pelo fallback, data ausente, capacidade de leitura revogada e caminho distinto conhecido |
| Incremental e cache | Item igual reaproveita metadados, edição de tamanho/data invalida, mudança de versão ou geração exige reconciliação, remoção, acesso parcial e reinserção de volume, cancelamento e repetição de lote |

Executar a mesma lista de casos físicos no POCO com MediaStore, uma árvore SAF e o modo avançado habilitado explicitamente. Verificar os resultados e motivos com miniaturas e dados de teste no diretório autorizado para fixtures.

**— RcM**
