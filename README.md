# RCM Player

**Reprodutor de vídeo local para Android, offline e sem anúncios.**

[**Baixar o RCM Player v1.2.0 Cinema**](https://github.com/Caliroee/rcm-player/releases/download/v1.2.0/RCM-Player-1.2.0-release.apk) · [Histórico de lançamentos](https://github.com/Caliroee/rcm-player/releases)

Criei o RCM Player porque o Mi Video mostrava anúncios demais, inclusive entre os vídeos da minha própria biblioteca. Quis ter meu próprio reprodutor de vídeo no celular, com acesso rápido às pastas e controle sobre o que aparece na tela. O resultado é um app independente, com interface própria e a assinatura RCM.

## Estado do projeto

O **RCM Player 1.0.0** concluiu **100% do escopo de aceite da v1**. O APK assinado de 3,45 MB atualizou a RC1 no POCO X7 Pro e foi validado também no Android 8 e no Android 14 emulados. [Validação e limites](docs/TESTES.md#sub-etapa-45) · [Histórico da v1](CHANGELOG.md#100)

| Etapa | Peso estimado | Estado |
| --- | ---: | --- |
| Fases 0 e 1 — ambiente e análise de referência | 10% | Concluídas |
| Fase 2 — MVP da biblioteca e do player | 40% | Concluída |
| Fase 3 — pastas adicionais, filtros e reprodução em segundo plano | 30% | Implementada |
| Fase 4 — desempenho, acessibilidade e APK assinado | 20% | Concluída na v1.0.0 |

## O que mudou da 0.1.0 para a 0.2.0

| Área | 0.1.0 | 0.2.0 |
| --- | --- | --- |
| Biblioteca | Catálogo local pelo MediaStore, com pastas, busca e recentes. | Pastas escolhidas pelo seletor do Android, modo avançado opcional e deduplicação entre fontes. |
| Organização | A biblioteca listava os vídeos indexados pelo Android. | Controle de pastas e subpastas, opção de mostrar ocultos, perfis de filtro, motivos de exclusão e exceções por vídeo. |
| Reprodução fora do player | Reprodução em primeiro plano. | Janela flutuante manual ou automática e opção independente de continuar só com o áudio. |
| Validação | 4 testes unitários. | 22 testes unitários, incluindo 18 de filtros, com atualização do app validada no POCO. |

[Notas da 0.2.0 com trechos de código](CHANGELOG.md#020) · [Diff completo entre as versões](https://github.com/Caliroee/rcm-player/compare/v0.1.0...v0.2.0) · [Roadmap até a v1 e além](docs/ROADMAP.md)

## Telas do MVP

Capturas do RCM Player em um emulador, com vídeo sintético de demonstração.

| Biblioteca | Player |
| --- | --- |
| <img src="docs/screenshots/biblioteca.png" alt="Biblioteca de vídeos locais do RCM Player" width="270"> | <img src="docs/screenshots/player.png" alt="Controles de reprodução do RCM Player" width="270"> |

O emulador usou o decodificador de software para reproduzir este WebM de demonstração.

## Como o projeto foi feito

1. **Preparação do ambiente.** Conferi o Android Studio, o JDK e o SDK Android. Autorizei a depuração USB e usei o POCO X7 Pro como primeiro aparelho de teste.
2. **Observação da referência.** Usei o Mi Video no aparelho para documentar a biblioteca, os gestos e os controles, além de medir tempos de abertura e memória. Essa etapa identificou o que fazia sentido preservar como comportamento, como retomar um vídeo, e o que dispensar, como anúncios, recomendações e conteúdo online.
3. **Biblioteca local.** Criei o projeto com Gradle Wrapper, Kotlin e Jetpack Compose. O MediaStore fornece os vídeos aos quais o app tem acesso, o Room guarda o índice e o progresso, e o Paging 3 carrega a lista em partes. A interface apresenta pastas, busca, recentes, lista ou grade. A varredura é incremental nas versões compatíveis do Android e as miniaturas usam cache local.
4. **Player e integrações.** O Media3 ExoPlayer roda em um único `MediaSessionService`, controlado pela interface via `MediaController`. A implementação inclui retomada, navegação na fila da pasta, controles de velocidade, gestos, proporção, orientação, temporizador e seleção de faixas e legendas. Outros apps podem enviar vídeos locais pelo `ACTION_VIEW`.
5. **Validação do MVP.** Instalei o APK debug no POCO e verifiquei busca, miniaturas, Recentes, reprodução, retomada, mudança para paisagem e abertura via `content://` e `file://`. Quatro testes unitários passaram. O build release de verificação ficou em cerca de **3,1 MB** após a redução com R8. [Resultados e método de testes](docs/TESTES.md)
6. **Fontes e filtros.** Ampliei o catálogo com pastas escolhidas no seletor do Android e acesso avançado opcional. O Room migra o índice e preserva o histórico, o scanner reaproveita metadados dos arquivos conhecidos e a tela **Itens filtrados** mostra os motivos e permite escolher exceções. O WorkManager agenda atualizações locais. [Regras e perfis](docs/FILTROS.md)
7. **Reprodução fora da tela do player.** Acrescentei a janela flutuante e o áudio em segundo plano. Ambos usam a sessão existente. Quando só o áudio continua tocando, o player desativa a faixa de vídeo e volta a exibi-la na posição atual ao reabrir a tela.

## Evolução das versões

### O que mudou

| Versão | Entrega |
| --- | --- |
| `0.1.0` | Biblioteca por pastas, busca, Recentes e player com gestos, retomada, faixas e legendas. |
| `0.2.0` | Pastas adicionais pelo seletor do Android, filtros explicáveis, vídeos ocultos, PiP e áudio em segundo plano. |
| `0.3.0` | Perfis de desempenho, cache de miniaturas configurável, backup JSON e revisão de acessibilidade e idioma. |
| `1.0.0` | Primeira versão estável assinada. Inclui Baseline Profile, agradecimentos e validação no POCO e nos Androids 8 e 14 emulados. |
| `1.1.0-dev` | Três temas RcM com logotipos correspondentes, favoritos persistentes, limpeza de Recentes e gestão de arquivos pela biblioteca. |
| `1.1.0-dev.2` | Repetição A–B, fila, prévia de quadros, sincronização de legendas, reforço de volume e três ícones RcM para a gaveta. |
| `1.1.0` | Abertura vetorial, orientação inicial em retrato, botão de rotação, atalho de retomada, proteção dos ocultos e exportação de quadros. |
| `1.2.0` | Biblioteca Cinema, capas de pastas, retomada em destaque, abertura clara corrigida e Brand Impact com fundo obsidiana. |

O Macrobenchmark da v1 no POCO registrou mediana de 338,3 ms na partida a frio e 0% de quadros lentos pelo GfxInfo na rolagem de 5 mil vídeos sintéticos. [Relatório de desempenho](docs/TESTES.md#sub-etapa-44) · [Histórico completo](CHANGELOG.md) · [Comparar v1.0.0 e v1.1.0](https://github.com/Caliroee/rcm-player/compare/v1.0.0...v1.1.0)

### O que mudou na v1.2.0 Cinema

A aba **Pastas** usa a capa do vídeo mais recente e permite alternar entre grade e lista. **Continuar assistindo** exibe o último vídeo em andamento, exceto itens ocultos. O destaque fica desativado no modo privado.

O **Brand Impact** mantém o fundo obsidiana da abertura à biblioteca e reserva o vermelho para a marca, a navegação e os controles. A abertura do **RcM Claro** respeita a escolha mesmo com o sistema em modo escuro. [Comparar com a v1.1.0](https://github.com/Caliroee/rcm-player/compare/v1.1.0...v1.2.0)

### O que a v1.1.0 inclui

A v1.1.0 reúne as melhorias da fase 5 e a abertura vetorial adaptada às três paletas RcM. **Configurações → Aparência → Tema** oferece RcM Escuro, RcM Claro e RcM Brand Impact. O logotipo da biblioteca e da tela Sobre acompanha a escolha. No menu de cada vídeo, você pode adicioná-lo a **Favoritos**. Em **Recentes**, você pode limpar o histórico e as posições salvas. [Especificação da abertura](docs/SPLASH.md)

Mantenha um vídeo pressionado ou abra seu menu para selecionar itens. **Ações da seleção** abre o compartilhamento e mostra as opções de renomeação e lixeira disponíveis para a fonte. O menu do vídeo abre os detalhes do arquivo e das faixas. A escrita em pastas SAF e no Android 8–10 segue no checklist de validação. [Notas da prévia](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0-dev.2) · [Validação da 5.3](docs/TESTES.md#sub-etapa-53)

Abra **Opções do player → Repetição A–B** para marcar o início e o fim de um trecho. Em **Fila de reprodução**, você pode escolher o vídeo, adicionar arquivos locais, mover um item para tocar a seguir ou removê-lo da fila. A fila vale para a sessão atual de reprodução. Ao arrastar a barra, a prévia de quadros requer Android 8.1 ou posterior e perfil efetivo Equilibrado ou Alto. [Validação da 5.4](docs/TESTES.md#sub-etapa-54)

Durante a reprodução, **Legendas → Sincronizar legendas** ajusta o tempo da faixa selecionada em até 5 s para cada lado. **Faixas de áudio → Reforço de volume** oferece até 200% em saídas compatíveis e avisa sobre distorção. **Configurações → Aparência → Ícone do aplicativo** tem prévias das três artes RcM para a gaveta de apps. A escolha do ícone é independente do tema interno. [Validação da 5.5](docs/TESTES.md#sub-etapa-55)

O HyperOS pode voltar à tela inicial ao aplicar o ícone. Nesse caso, reabra o RCM Player pelo ícone escolhido na gaveta.

A 5.6 acrescentou ações para erros de codec, exportação de quadros em PNG e atalhos **Espaço/K** e **J/L**. [Validação da 5.6 no POCO](docs/TESTES.md#sub-etapa-56)

O Galaxy J7 Prime2 com Android 9 e ARM de 32 bits recebeu a edição de teste da 5.6. A passada confirmou reprodução H.264, legenda SRT, gravação PNG e comandos de mídia. [Matriz e limites dos codecs no J7](docs/TESTES.md#sub-etapa-561)

A 5.7 abre novos vídeos em retrato. O ícone de rotação no topo alterna com paisagem, e o menu **Orientação** oferece o modo automático do Android. Mantenha o ícone do app pressionado para usar **Continuar assistindo**. Em **Configurações → Filtros da biblioteca**, você pode proteger os vídeos ocultos com o bloqueio de tela ou a biometria do dispositivo. [Validação da 5.7](docs/TESTES.md#sub-etapa-57)

### Compatibilidade de codecs

A edição estável usa os decodificadores do Media3 e do aparelho. A avaliação da 5.8 registrou os requisitos de uma edição opcional com FFmpeg de áudio, que fica no backlog. [Avaliação e limites](docs/TESTES.md#sub-etapa-58-e-versão-estável)

## Stack

Kotlin, Gradle Kotlin DSL, Jetpack Compose com Material 3, Media3 ExoPlayer, Room, Paging 3, Preferences DataStore, WorkManager e Coroutines. O projeto usa `minSdk 26`, `compileSdk 37.2` e `targetSdk 37`, com recursos de interface em português do Brasil e inglês. [Arquitetura](docs/ARQUITETURA.md)

## Compilar

Clone o repositório e abra a pasta no Android Studio Rabbit 2 ou uma versão compatível com AGP 9.5.

```sh
git clone https://github.com/Caliroee/rcm-player.git
cd rcm-player
```

No **SDK Manager**, instale **Android SDK Platform 37.2**, **Android SDK Build-Tools 37.0.0** e **Android SDK Platform-Tools**. Use o JDK integrado do Studio ou um JDK compatível a partir do 17. A primeira sincronização baixa o Gradle Wrapper e as dependências de compilação.

No Windows, rode o comando no PowerShell.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat assembleDebug testDebugUnitTest
```

No macOS ou Linux, use o wrapper do shell.

```sh
./gradlew assembleDebug testDebugUnitTest
```

O APK compilado fica em `app/build/outputs/apk/debug/app-debug.apk`. O pacote de teste é `com.rcm.player.debug` e o pacote release é `com.rcm.player`, para que as duas versões possam coexistir. O Android 8.0 (API 26) é o mínimo suportado.

## Instalar no aparelho

No celular, abra o APK baixado em **Downloads** e siga a tela de instalação do Android.

O APK assinado da v1.2.0 tem código de versão 9 e usa o mesmo certificado de distribuição da v1.1.0. Instale-o sobre a edição de distribuição atual para preservar os dados.

SHA-256 do APK da v1.2.0 `4ba6610157e3f190a0d83cd07bdc46e40ae036e5d5bebcadb7f91d2d83d3193b`

Para instalar pelo computador, conecte o aparelho desbloqueado por USB, autorize a depuração no próprio telefone e use o `adb` da pasta `platform-tools` do SDK. No HyperOS, habilite **Instalar via USB** nas Opções do desenvolvedor se o aparelho solicitar essa permissão.

```powershell
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Para instalar ou atualizar o pacote de distribuição, use `adb install -r` com o APK release assinado. Uma atualização por cima usa o mesmo certificado da instalação anterior. [Assinar, instalar e guardar a chave](docs/ASSINATURA.md)

Abra o RCM Player e conceda acesso aos vídeos para indexar a biblioteca. No Android 14 ou posterior, o acesso parcial mostra a seleção concedida e a tela da biblioteca permite pedir acesso mais amplo. A opção de abrir arquivo também funciona com uma concessão individual do seletor do sistema.

## Abrir pelo gerenciador de arquivos

Em um gerenciador de arquivos ou galeria, escolha um vídeo, use **Abrir com** e selecione **RCM Player**. Quando o seletor do Android oferecer a opção **Sempre**, ela fixa a escolha para aquele tipo de abertura. Se outro app já abrir o vídeo diretamente, consulte **Abrir por padrão** nas configurações desse app e redefina a associação quando o aparelho oferecer essa opção. A tela de configurações do RCM Player inclui ajuda para esse fluxo.

## Uso, privacidade e referências

- Em **Configurações → Pastas monitoradas**, escolha pastas adicionais ou controle sua inclusão e recursão. O modo avançado exige uma concessão manual no Android e começa desligado.
- Em **Filtros da biblioteca**, escolha um perfil ou edite os limites. Use **Mostrar vídeos ocultos** para incluir itens escondidos. Pastas com ponto ou `.nomedia` dependem da fonte e do acesso concedido. Em **Itens filtrados**, veja os motivos e defina exceções por vídeo.
- Em **PiP e segundo plano**, habilite separadamente a janela flutuante ao sair e a reprodução só de áudio. A janela flutuante também pode ser aberta pelo botão do player nos aparelhos compatíveis.
- **Desempenho** mostra o perfil ativo e permite ajustar ou limpar o cache de miniaturas. **Backup de preferências** exporta ou restaura um documento JSON pelo seletor local. **Privacidade** permite exportar o horário e o código técnico das falhas de reprodução registradas localmente.
- Use o menu do player para escolher faixas e legendas. A busca automática de uma legenda externa usa os arquivos vizinhos que a origem permite ler. A escolha manual pelo seletor cobre as demais origens.
- As permissões de mídia dão acesso à biblioteca. O controle de volume por gesto usa o volume de mídia do Android e o player usa `WAKE_LOCK` durante a reprodução. As permissões de serviço são da sessão de mídia.
- O manifesto exclui `INTERNET` e desabilita o backup automático. A tela **Sobre** mostra o ícone original e inclui os avisos das dependências para consulta offline.
- As capturas brutas do aparelho e os diagnósticos ficam na cópia local. Os relatórios publicados preservam os métodos e resultados relevantes para o projeto.

## Documentação

- [Assinatura, sideload e armazenamento da chave](docs/ASSINATURA.md)
- [Macrobenchmark e Baseline Profile](benchmark/README.md)
- [Histórico de versões e código novo](CHANGELOG.md)
- [Segundo ciclo · 24 subetapas de navegação, marcadores, iluminação, áudio e aceite](docs/ROADMAP_CICLO_2.md)
- [Histórico e critérios de entrega das fases 0 a 5](docs/ROADMAP.md)
- [Arquitetura e fases](docs/ARQUITETURA.md)
- [Análise do Mi Video no POCO](docs/ANALISE_REFERENCIA.md)
- [Scanner e filtros](docs/FILTROS.md)
- [Plano e resultados de testes](docs/TESTES.md)

**✦ Designed & Built by RcM ✦**
