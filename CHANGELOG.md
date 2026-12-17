# Histórico de versões do RCM Player

## 1.2.0 · Cinema

- **Brand Impact** mantém o fundo obsidiana desde a abertura até a biblioteca. O vermelho destaca a marca, a aba ativa e os controles. Miniaturas em carregamento usam fundo neutro.
- A aba **Pastas** exibe a capa do vídeo mais recente de cada pasta. A ordenação alterna entre recentes e nome. O menu permite trocar entre grade e lista sem alterar a visualização dos vídeos.
- **Continuar assistindo** mostra o título, a posição e a resolução do último vídeo em andamento. O destaque exclui vídeos ocultos e desaparece no modo privado.
- A biblioteca acompanha os temas RcM Escuro, RcM Claro e RcM Brand Impact. A abertura clara mantém o contraste das letras mesmo quando o Android está no modo escuro.
- Backups anteriores continuam compatíveis. A nova preferência de exibição das pastas começa em grade.

## 1.1.0

Versão estável que reúne as melhorias da fase 5. [Baixar o APK assinado](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0)

- Nova abertura vetorial de 700 ms com as paletas RcM Escuro, RcM Claro e RcM Brand Impact. [Timeline e arquivo Lottie](docs/SPLASH.md)

### Player, atalho e privacidade

- O player abre cada vídeo iniciado pelo app ou pelo Android em retrato. O ícone na barra superior alterna entre retrato e paisagem. A opção **Automática pelo sistema** está no menu **Orientação**.
- O atalho **Continuar assistindo** no ícone do app retoma o vídeo visível iniciado mais recentemente, quando existe uma posição para retomar. Sem um vídeo disponível, abre **Recentes**.
- **Configurações → Filtros da biblioteca → Proteger vídeos ocultos** usa a biometria ou o bloqueio de tela do Android. A biblioteca volta a esconder os itens protegidos ao ir para segundo plano. [Validação da 5.7](docs/TESTES.md#sub-etapa-57)

### Compatibilidade e controles

- O player diferencia limites de codec, falhas do decodificador, problemas de áudio e contêiner ilegível. Na tela de erro, é possível consultar detalhes, tentar por software quando aplicável e encaminhar URLs `content://` a outro app de vídeo pelo Android.
- **Opções do player → Salvar quadro** exporta a imagem do vídeo em PNG pelo seletor de arquivos. O teclado aceita **Espaço/K** para reproduzir ou pausar e **J/L** para retroceder ou avançar.
- Fechar o player encerra o serviço de reprodução. No encerramento, ele libera e descarta as referências ao player, à sessão e ao marcador A–B. O LeakCanary continua acompanhando o serviço na edição debug. [Validação da 5.6](docs/TESTES.md#sub-etapa-56)
- A edição de teste foi validada em um Galaxy J7 Prime2 com Android 9 e ARM de 32 bits. A matriz registra os resultados de H.264, MKV, HEVC de 8 e 10 bits e AV1. [Validação da 5.6.1](docs/TESTES.md#sub-etapa-561)

## 1.1.0-dev.2

Prévia assinada das etapas 5.1 a 5.5. As novidades desta publicação são as etapas 5.4 e 5.5. [Baixar no GitHub](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0-dev.2) · [Comparar com a prévia anterior](https://github.com/Caliroee/rcm-player/compare/v1.1.0-dev...v1.1.0-dev.2)

- O menu do player ganhou **Repetição A–B**, com pontos para repetir um trecho do vídeo, e **Fila de reprodução**, com adição de arquivos locais, escolha do vídeo, opção de tocar a seguir e remoção da fila.
- Arrastar a barra de progresso mostra uma prévia do quadro quando o Android 8.1 ou posterior consegue extraí-lo. O perfil Econômico e a economia de bateria mantêm apenas a indicação de tempo. [Validação da 5.4](docs/TESTES.md#sub-etapa-54)
- O player permite adiantar ou atrasar as legendas em até 5 s, em passos de 0,25 s, e reforçar o volume até 200% em saídas compatíveis. Os ajustes valem durante a sessão. [Validação da 5.5](docs/TESTES.md#sub-etapa-55)
- **Configurações → Aparência → Ícone do aplicativo** troca o ícone da gaveta entre RcM Escuro, RcM Claro e RcM Brand Impact. As artes têm enquadramento para a máscara adaptativa do Android e a escolha é independente do tema interno.

## 1.1.0-dev

Prévia assinada das etapas 5.1 a 5.3. [Baixar no GitHub](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0-dev) · [Comparar com a v1.0.0](https://github.com/Caliroee/rcm-player/compare/v1.0.0...v1.1.0-dev)

- **Configurações → Aparência → Tema** ganhou RcM Escuro, RcM Claro e RcM Brand Impact. O RcM Escuro é o padrão quando ainda não há tema escolhido. As preferências salvas e os backups existentes continuam válidos.
- Os temas conectam as cores oficiais RcM à biblioteca, às configurações e ao player. Brand Impact usa o cabeçalho crimson e superfícies Obsidian para leitura. A seção Sobre inclui o crédito a RcM.
- O logotipo da biblioteca e da tela Sobre muda com o tema RcM. No RcM Claro, o ícone de filme da tela inicial ganhou fundo branco, contorno Obsidian e traço crimson.
- A aba **Favoritos** guarda os vídeos marcados pelo menu de cada item. **Recentes → Mais opções → Limpar histórico** remove o histórico e zera as posições salvas após confirmação. Favoritos e preferências de faixas ficam disponíveis. [Validação da 5.2](docs/TESTES.md#sub-etapa-52)
- A biblioteca ganhou seleção múltipla, compartilhamento pelo Android, renomeação individual, lixeira ou exclusão confirmada conforme a fonte e detalhes de arquivo e faixas. [Validação da 5.3](docs/TESTES.md#sub-etapa-53)

## 1.0.0

**Versão assinada · Sub-etapa 4.5 concluída · 100% do escopo de aceite da v1**

- O APK com R8 e redução de recursos atualizou a RC1 no POCO com a chave de distribuição existente. O Baseline Profile de abertura está no APK de 3,45 MB.
- Nove vídeos sintéticos reproduziram no POCO, incluindo HEVC Main 10, AV1, 4K60 e AVI com MPEG-4 Parte 2. A reprodução básica passou também no Android 8 e no Android 14 emulados.
- O aceite verificou rotação, PiP, desconexão Bluetooth, áudio com tela bloqueada, perda de foco e acesso parcial ou revogado. [Matriz e limitações](docs/TESTES.md#sub-etapa-45)

## 1.0.0-rc1

**Candidata assinada · Sub-etapa 4.4 concluída · 97% da v1**

- **Sobre → Agradecimentos** recebeu uma aba em português e inglês com os créditos a Wilson, Lorraine, Gabriel e Renato, incluindo o incentivo à criação do app e a autoria do logo.
- O APK com R8 foi assinado com o certificado existente e instalado sobre a 0.3.0 no POCO. A preferência de grade foi preservada, e a amostra H.264 tocou após a atualização. [Validação da 4.3](docs/TESTES.md#sub-etapa-43)
- A variante de medição ganhou um pacote próprio. No POCO, a partida a frio com perfil teve mediana de 338,3 ms, e a rolagem de 5 mil vídeos registrou 0% de quadros lentos pelo GfxInfo. [Validação da 4.4](docs/TESTES.md#sub-etapa-44)

## 0.3.0

**Prévia 0.3.0 · Sub-etapa 4.2 encerrada · 89% da v1**

- Perfis Auto, Econômico, Equilibrado e Alto ajustam miniaturas, limites de cache, concorrência e buffers de vídeos locais. O modo de economia do Android aplica temporariamente o perfil Econômico.
- Exportação e restauração de preferências em JSON validado e versionado. A exportação do diagnóstico local usa apenas horário UTC e código técnico da falha de reprodução.
- Controles do player preservados durante exploração por toque, barra de progresso com rótulos em português e inglês e layout que se ajusta a fontes maiores.
- Corrigida a seleção de faixas de áudio e legendas entre o serviço Media3 e a interface. A legenda SRT sintética permaneceu selecionada depois de reabrir o vídeo no POCO.
- Módulo de Macrobenchmark para medir partida a frio, primeiro quadro e rolagem com biblioteca sintética. A distribuição assinada inclui o Baseline Profile de abertura. StrictMode e LeakCanary ficam disponíveis em debug.
- A verificação da 4.2 confirmou os quatro temas, os rótulos do player em português e os sete testes de backup JSON. A passada com TalkBack e fonte a 200% nas três telas do POCO ficou como pendência de validação.

[Resultados e limitações](docs/TESTES.md) · [Distribuição assinada](docs/ASSINATURA.md)

## 0.2.0

**29 de novembro de 2026 · Prévia de desenvolvimento**

A 0.2.0 amplia a biblioteca local com pastas escolhidas pelo usuário, filtros explicáveis e vídeos ocultos. A reprodução ganha janela flutuante e um modo independente de áudio em segundo plano. O app continua offline e sem anúncios.

[Comparar todo o código de 0.1.0 e 0.2.0](https://github.com/Caliroee/rcm-player/compare/v0.1.0...v0.2.0)

### Biblioteca e scanner

- **Pastas monitoradas.** Em **Configurações → Pastas monitoradas**, o seletor do Android concede acesso de leitura persistente a pastas específicas via Storage Access Framework (SAF). A tela mostra a contagem de vídeos elegíveis e permite controlar a recursão, desativar pastas ou excluir subpastas. O modo avançado começa desligado e depende de autorização manual do Android.
- **Catálogo unificado.** O MediaStore, as árvores SAF e o armazenamento compartilhado autorizado usam o mesmo índice. O repositório busca correspondência pelo caminho quando disponível e usa nome, tamanho e data como alternativa em correspondências inequívocas. A migração Room 1→2 preserva o progresso de reprodução.
- **Ocultos e filtros.** O perfil Padrão usa 3 segundos e 200 kB como limites iniciais. Também estão disponíveis Rigoroso, Mostrar tudo e Personalizado. **Itens filtrados** informa os motivos e permite salvar **Sempre mostrar**, **Sempre esconder** ou **Usar regra do perfil**. Vídeos em caminhos iniciados por ponto ou em pastas com `.nomedia` dependem da fonte autorizada e da opção de exibição. Status e Stories têm uma opção própria, desligada por padrão.
- **Atualização.** O scanner reaproveita metadados quando URI, tamanho e data continuam válidos. A atualização manual, a observação do MediaStore e o trabalho periódico do WorkManager mantêm o índice atualizado. O Android define quando pode executar a tarefa periódica.

### Player

- **Picture-in-Picture (PiP).** O botão do player abre uma janela flutuante em aparelhos compatíveis. A entrada automática ao sair do app é opcional. Os controles disponíveis variam conforme o limite de ações do aparelho e a fila. Fechar a janela encerra a reprodução.
- **Áudio em segundo plano.** Em **Configurações → PiP e segundo plano**, a opção de continuar só o áudio mantém a mesma sessão, desativa a trilha de vídeo e permite voltar ao player pela notificação na posição atual. PiP automático e áudio em segundo plano começam desligados.
- **Legendas vizinhas.** A descoberta automática passa a procurar legendas com o mesmo nome-base também nas pastas autorizadas, conforme o acesso oferecido pela origem.

### Código novo no checkout 0.2.0

**Fontes em lotes.** O catálogo usa esse contrato para receber registros aos poucos das três fontes. [Interface `VideoSource`](app/src/main/java/com/rcm/player/data/VideoSource.kt) · [Implementação SAF](app/src/main/java/com/rcm/player/data/DocumentTreeVideoSource.kt)

```kotlin
internal interface VideoSource {
    suspend fun read(scope: SourceScope, onBatch: suspend (List<VideoRecord>) -> Unit)
}
```

**Filtros e migração.** O [`FilterPipeline`](app/src/main/java/com/rcm/player/data/filter/FilterPipeline.kt) decide a visibilidade e os motivos a partir das regras e dos metadados disponíveis. O [`CatalogScanner`](app/src/main/java/com/rcm/player/data/CatalogScanner.kt) aplica a decisão e enriquece itens que exigem inspeção. A [migração do banco](app/src/main/java/com/rcm/player/data/VideoDatabase.kt) e as [consultas do catálogo](app/src/main/java/com/rcm/player/data/CatalogQueries.kt) cuidam dos registros persistidos e da deduplicação. As [telas de configuração](app/src/main/java/com/rcm/player/ui/CatalogSettings.kt) expõem essas escolhas, com cobertura em [18 testes de filtros](app/src/test/java/com/rcm/player/data/filter/FilterPipelineTest.kt).

**Reprodução em segundo plano.** Na seleção de faixas, o [`PlaybackService`](app/src/main/java/com/rcm/player/player/PlaybackService.kt) usa a disponibilidade da saída de vídeo para desativar vídeo e texto quando apropriado. A [implementação do PiP](app/src/main/java/com/rcm/player/player/PlayerPictureInPicture.kt) gerencia a janela e as ações do sistema.

```kotlin
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !videoOutputAvailable)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !videoOutputAvailable || activeChoices.text == CaptionsOff)
```

### Validação e pontos em aberto

O app foi atualizado por cima da 0.1.0 no POCO. Nele foram verificados SAF, recursão, deduplicação, ocultos, exceções de filtro e PiP manual. No emulador Android 17, o PiP automático e o áudio com a tela apagada passaram pelos testes. Os 22 testes unitários passaram, e o APK release de verificação ficou em cerca de **3,27 MB**. A validação com restrições de bateria do HyperOS, as APIs 26–30 e o acesso avançado com SD ou OTG seguem no plano de testes. A assinatura do APK de distribuição entra na fase 4. [Relatório de testes](docs/TESTES.md) · [Roadmap](docs/ROADMAP.md)

## 0.1.0

Primeiro MVP instalável. Incluiu biblioteca de vídeos do MediaStore com pastas, busca, recentes, ordenação, lista e grade. O player Media3 já oferecia retomada, gestos, velocidade, faixas de áudio e legendas, mudança de proporção e orientação, temporizador e abertura por outros apps. Quatro testes unitários passaram, e a compilação release de verificação ficou em cerca de **3,1 MB**. [Código da 0.1.0](https://github.com/Caliroee/rcm-player/tree/v0.1.0)

**— RcM**
