<p align="center">
  <img src="app/src/main/res/drawable-nodpi/rcm_original.png" alt="Monograma original RcM" width="148">
</p>

<h1 align="center">RCM Player</h1>

<p align="center">
  <strong>Seus vídeos, suas pastas, direto ao ponto.</strong><br>
  Reprodutor de vídeo offline para Android. Sem anúncios, sem conta e sem recomendações.
</p>

<p align="center">
  <a href="https://github.com/Caliroee/rcm-player/releases/download/v1.2.0/RCM-Player-1.2.0-release.apk"><img src="docs/media/baixar.svg" width="268" alt="Baixar APK assinado do RCM Player v1.2.0"></a><br>
  <sub>Versão estável Cinema · Android 8.0 ou superior · 4,04 MB · Português e inglês</sub>
</p>

<p align="center">
  <a href="#telas">Telas</a> ·
  <a href="#recursos">Recursos</a> ·
  <a href="#instalar">Instalação</a> ·
  <a href="#roadmap">Roadmap</a> ·
  <a href="#desenvolvimento">Compilar</a> ·
  <a href="https://github.com/Caliroee/rcm-player/releases">Versões</a>
</p>

<a id="telas"></a>
## Por dentro do Cinema

Abra uma pasta pela capa ou toque em **Continuar assistindo** para voltar ao último vídeo. A reprodução começa em retrato. Use o botão de rotação para mudar para paisagem, mesmo com a rotação automática do celular desligada.

<p align="center">
  <img src="docs/screenshots/cinema-biblioteca.png" width="40%" alt="Tela inicial do RCM Player com capas de pastas e vídeo em andamento">
  &nbsp;&nbsp;
  <img src="docs/screenshots/cinema-player.png" width="40%" alt="Reprodução em retrato com barra de tempo, controles e botão para girar o vídeo">
  <br>
  <sub>Biblioteca e reprodução na v1.2.0 Cinema · Capturas do emulador com vídeos de demonstração</sub>
</p>

<a id="recursos"></a>
## O que você pode fazer na v1.2.0

| Para quem quer… | Como usar |
| --- | --- |
| **Organizar a coleção** | Alterne entre grade e lista, pesquise por título, marque favoritos e escolha as pastas monitoradas. Em **Itens filtrados**, veja o motivo de cada exclusão e crie exceções. |
| **Rever uma cena** | Toque duas vezes na lateral para avançar ou voltar. Use **Repetição A–B** para rever um trecho ou salve um quadro em PNG. |
| **Assistir com legendas** | Troque a faixa de áudio, carregue legendas externas e ajuste a sincronização em até cinco segundos para cada lado. |
| **Continuar em outro app** | Ative a janela flutuante (PiP) ou escolha ouvir só o áudio em segundo plano. As duas opções são independentes. |
| **Programar uma sessão** | Adicione vídeos à fila, escolha o próximo item e defina um temporizador de sono. |
| **Manter a privacidade** | O modo privado evita gravar histórico e posição. O bloqueio do aparelho pode proteger o acesso aos vídeos ocultos dentro do player. |

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/rcm_original.png" width="72" alt="RcM Escuro">
  &nbsp;&nbsp;
  <img src="app/src/main/res/drawable-nodpi/rcm_light.png" width="72" alt="RcM Claro">
  &nbsp;&nbsp;
  <img src="app/src/main/res/drawable-nodpi/rcm_brand_impact.png" width="72" alt="RcM Brand Impact">
  <br>
  <sub>RcM Escuro · RcM Claro · RcM Brand Impact</sub>
</p>

Em **Configurações → Aparência**, escolha o tema e o ícone da gaveta de apps. O Brand Impact reserva o vermelho para a marca e os controles sobre fundo escuro.

<a id="instalar"></a>
## Como instalar

1. No celular, [baixe o APK assinado da v1.2.0](https://github.com/Caliroee/rcm-player/releases/download/v1.2.0/RCM-Player-1.2.0-release.apk). Na [página da versão](https://github.com/Caliroee/rcm-player/releases/tag/v1.2.0), o arquivo fica em **Assets** e termina em `.apk`.
2. Abra **Downloads** e toque em `RCM-Player-1.2.0-release.apk`.
3. Se o Android pedir, autorize a instalação por essa fonte, volte e toque em **Instalar**. Você pode revogar essa autorização depois.
4. Abra o **RCM Player**. Conceda acesso aos vídeos para montar a biblioteca ou use o seletor de arquivos para abrir um vídeo individual. No Android 14 ou superior, a biblioteca respeita a seleção parcial.
5. Para incluir outras pastas, acesse **Configurações → Pastas monitoradas** e escolha uma pasta pelo seletor do Android.

**Já usa a v1.1.0 de distribuição?** Instale por cima para manter histórico, favoritos e preferências. A v1.2.0 usa o mesmo certificado. A versão de testes tem um pacote separado.

**Quer abrir vídeos sempre com o RCM Player?** Na galeria ou no gerenciador de arquivos, escolha **Abrir com → RCM Player → Sempre**, quando disponível. Se outro app abrir diretamente, limpe a associação em **Abrir por padrão** nas configurações desse app.

<details>
<summary><strong>Conferir a integridade do APK e instalar via USB</strong></summary>

O pacote de distribuição é `com.rcm.player`, versão `1.2.0`, código `9`. O SHA-256 do arquivo publicado é

```text
4ba6610157e3f190a0d83cd07bdc46e40ae036e5d5bebcadb7f91d2d83d3193b
```

No PowerShell, abra a pasta do download e compare o resultado com o valor acima.

```powershell
Get-FileHash .\RCM-Player-1.2.0-release.apk -Algorithm SHA256
```

Com as Platform-Tools no PATH e a depuração USB autorizada no telefone, use os comandos abaixo. No HyperOS, o aparelho também pode pedir **Instalar via USB**.

```powershell
adb devices
adb install -r .\RCM-Player-1.2.0-release.apk
```

</details>

<details>
<summary><strong>Privacidade, permissões e compatibilidade</strong></summary>

- O app funciona sem a permissão `INTERNET`, anúncios ou coleta de uso. O backup automático do Android fica desativado. Você pode exportar as preferências em JSON e os diagnósticos locais pelo próprio app.
- O acesso amplo a arquivos é opcional e começa desligado. Pastas com ponto ou `.nomedia` dependem da origem e da permissão concedida. Ocultar um vídeo no app mantém o arquivo original no lugar.
- A sessão de mídia gerencia os controles em segundo plano. O gesto de volume usa o volume de mídia do Android. O player usa `WAKE_LOCK` durante a reprodução.
- A prévia de quadros exige Android 8.1 ou superior e perfil Equilibrado ou Alto. PiP depende do suporte do aparelho.
- O player usa Media3 e os decodificadores disponíveis no dispositivo. DTS e AC-3 dependem desse suporte. A distribuição atual não inclui a extensão de áudio FFmpeg. [Avaliação de codecs](docs/TESTES.md#sub-etapa-58-e-versão-estável)

</details>

<a id="roadmap"></a>
## Roadmap do segundo ciclo

**17 de 24 subetapas implementadas em desenvolvimento (71%).** A versão publicada continua sendo a **v1.2.0 Cinema**. Os recursos abaixo estão em preparação para uma próxima versão.

![17 subetapas implementadas, uma próxima e seis planejadas](docs/media/ciclo-2.svg)

| Fase | Progresso | Entrega |
| --- | ---: | --- |
| [6 · Navegação precisa](docs/ROADMAP_CICLO_2.md#fase-6) | **6/6** | Saltos acumulados, ajuste fino pela barra, prévia ampliada, resposta tátil opcional e salto para um horário. |
| [7 · Marcadores e capítulos](docs/ROADMAP_CICLO_2.md#fase-7) | **7/7** | Salvar cenas com título e nota, rever por miniatura e navegar pelos capítulos disponíveis no arquivo. |
| [8 · Cinema Imersivo](docs/ROADMAP_CICLO_2.md#fase-8) | **4/5** | As cores da cena iluminam as áreas livres ao redor do vídeo. O efeito é opcional e a intensidade vai de 0 a 100%. |
| [9 · Áudio](docs/ROADMAP_CICLO_2.md#fase-9) | **0/3** | Avaliar a equalização e oferecer os perfis compatíveis com o aparelho. |
| [10 · Validação e distribuição](docs/ROADMAP_CICLO_2.md#fase-10) | **0/3** | Testar acessibilidade e reprodução no POCO e no J7, verificar a atualização e preparar o APK assinado. |

**Próxima etapa · 8.5** — Verificar a suspensão e a retomada do efeito em pausa, PiP, segundo plano e economia de bateria. A medição de desempenho da 8.1 no POCO continua pendente. O percentual conta subetapas com entrega funcional, sem estimar o tempo restante.

[Ver as 24 subetapas e critérios de aceite](docs/ROADMAP_CICLO_2.md) · [Primeiro ciclo concluído](docs/ROADMAP.md)

## Como o projeto começou

Criei o RCM Player porque o Mi Video mostrava anúncios demais quando eu só queria assistir aos vídeos do meu celular. Queria escolher uma pasta, dar play e voltar depois de onde parei. Foi assim que nasceu meu próprio reprodutor independente para Android.

| Versão | Principal mudança |
| --- | --- |
| **1.0.0** | Primeira versão estável assinada, com biblioteca local, filtros, PiP e reprodução em segundo plano. |
| **1.1.0** | Temas e ícones RcM, favoritos, fila, repetição A–B, proteção de ocultos e abertura vetorial. |
| **1.2.0 Cinema** | Capas de pastas, retomada em destaque e ajustes na abertura do tema Claro e nas cores do Brand Impact. |

[Histórico desde o MVP](CHANGELOG.md) · [Comparar 1.1.0 e 1.2.0](https://github.com/Caliroee/rcm-player/compare/v1.1.0...v1.2.0)

<a id="desenvolvimento"></a>
## Para desenvolvedores

Kotlin · Jetpack Compose · Material 3 · Media3 ExoPlayer · Room · Paging 3 · DataStore · WorkManager · Coroutines

<details>
<summary><strong>Compilar e executar os testes unitários</strong></summary>

Clone o repositório e abra a pasta no Android Studio compatível com AGP 9.5.

```sh
git clone https://github.com/Caliroee/rcm-player.git
cd rcm-player
```

Use o JDK integrado ao Studio ou um JDK compatível a partir do 17. No SDK Manager, instale a plataforma Android 37.2, Build-Tools 37.0.0 e Platform-Tools. O projeto usa `minSdk 26` e `targetSdk 37`. A primeira sincronização baixa as dependências.

**Windows · PowerShell**

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
.\gradlew.bat assembleDebug testDebugUnitTest
```

**Linux e macOS**

```sh
./gradlew assembleDebug testDebugUnitTest
```

O APK de teste fica em `app/build/outputs/apk/debug/app-debug.apk`. O pacote `com.rcm.player.debug` pode coexistir com o de distribuição. Consulte o [guia de assinatura](docs/ASSINATURA.md) para preparar sua própria chave.

</details>

[Arquitetura](docs/ARQUITETURA.md) · [Filtros da biblioteca](docs/FILTROS.md) · [Abertura vetorial](docs/SPLASH.md) · [Testes e medições](docs/TESTES.md) · [Análise de referência](docs/ANALISE_REFERENCIA.md)

Os avisos das bibliotecas utilizadas estão disponíveis offline em **Sobre**. Para [relatar um problema](https://github.com/Caliroee/rcm-player/issues), inclua a versão do app, o Android e os passos para reproduzir. Preserve seus vídeos e dados pessoais.

---

<p align="center"><strong>✦ Designed &amp; Built by RcM ✦</strong></p>
