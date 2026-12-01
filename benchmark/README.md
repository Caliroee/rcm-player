# Benchmarks do RCM Player

O módulo `:benchmark` usa Macrobenchmark 1.5.0 para medir o app com uma variante de release, sem o custo de um binário depurável. Os APKs de teste e o receiver usado pelo ProfileInstaller ficam nas variantes de benchmark e geração de perfil. Os relatórios e traces ficam na pasta de build ignorada pelo Git.

## Preparar o dispositivo

Use um dispositivo de teste autorizado, com a tela desbloqueada. A geração sem root usa Android 13 ou posterior. Para tempos comparáveis, use um aparelho físico e mantenha iguais a taxa de atualização, a temperatura, o estado de bateria, a versão do sistema, o conjunto de vídeos e o perfil de desempenho. Resultados de emulador servem para verificar a execução.

Os comandos abaixo usam PowerShell. Troque o serial pelo dispositivo que deseja medir. A variante `benchmarkRelease` usa o pacote `com.rcm.player.benchmarktarget` e a assinatura de debug. Ela pode ser instalada junto com a versão de distribuição. A variante `nonMinifiedRelease`, usada para gerar perfis, ainda usa `com.rcm.player` com assinatura de debug. Gere perfis em um dispositivo de teste dedicado.

```powershell
$rcmAdb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
$env:ANDROID_SERIAL = 'emulator-5580'
.\gradlew.bat :app:installBenchmarkRelease
```

Para reproduzir o vídeo no benchmark, conceda acesso aos vídeos à variante de teste pelo aplicativo. Para preparar a amostra, use um clipe sintético MP4 em H.264 ou WebM decodificável no dispositivo. O vídeo deve ter pelo menos 3 s e 200 kB.

```powershell
.\benchmark\prepare-library.ps1 -Adb $rcmAdb -Serial $env:ANDROID_SERIAL -Clip 'caminho/clip-sintetico.mp4'
```

Para a rolagem, use `-Count 5000` ou `-Count 10000` no mesmo script. A cópia e a indexação ocorrem antes da medição e podem levar alguns minutos. Para limitar o armazenamento, prefira uma amostra curta próxima de 200 kB. Se o MediaStore ainda não enxergar todos os arquivos, adicione somente a pasta `RCM_BENCHMARK_5000` ou `RCM_BENCHMARK_10000` em **Configurações → Pastas monitoradas** pelo seletor do Android. Aguarde que a contagem correta apareça na biblioteca. Use a ordem por nome crescente. O script grava em `Movies/_teste_player` e preserva arquivos existentes.

## Gerar o Baseline Profile

O teste de partida a frio pode rodar com o catálogo vazio. Adicione o argumento `rcmBenchmarkVideo=mp4` ou `webm` para registrar a abertura do player e `rcmBenchmarkLibrarySize=5000` ou `10000` para incluir a rolagem. Só a jornada de abertura contribui para o Startup Profile.

```powershell
.\gradlew.bat :app:generateReleaseBaselineProfile '-Pandroid.testInstrumentationRunnerArguments.rcmBenchmarkVideo=mp4'
```

O Gradle copia os perfis de texto para `app/src/release/generated/baselineProfiles`. O R8 adapta as regras no build release. Para conferir o empacotamento, verifique `assets/dexopt/baseline.prof` na lista de arquivos do APK e preserve a associação com o commit que gerou o perfil.

No Windows, prefira um caminho curto para o projeto e um nome curto para o AVD, como `Bench34`. Confira no log se os perfis de todas as jornadas foram copiados. Um aviso `Failed to pull` pode excluir uma jornada do perfil consolidado mesmo quando a tarefa Gradle termina com sucesso.

Se o checkout já estiver em um caminho comprido, defina um diretório de build curto para o módulo de benchmark. Use um diretório próprio para a execução e mantenha o mesmo argumento ao recuperar os resultados.

```powershell
$rcmBenchmarkDir = Join-Path $env:TEMP 'rcm-bench'
.\gradlew.bat :app:generateReleaseBaselineProfile "-PrcmBenchmarkBuildDir=$rcmBenchmarkDir" '-Pandroid.testInstrumentationRunnerArguments.rcmBenchmarkVideo=mp4'
```

## Rodar e ler as medições

Na medição essencial da v1, selecione apenas a partida com perfil e a rolagem de 5 mil vídeos.

```powershell
.\gradlew.bat :benchmark:connectedBenchmarkReleaseAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.rcm.player.benchmark.PlayerBenchmarks#startupWithBaselineProfile,com.rcm.player.benchmark.PlayerBenchmarks#scrollFiveThousandVideos' '-Pandroid.testInstrumentationRunnerArguments.rcmBenchmarkLibrarySize=5000'
```

A jornada `scrollTenThousandVideos` usa uma iteração de checagem. Rode-a somente se a rolagem de 5 mil estiver abaixo da meta com folga. O conjunto completo de jornadas também pode ser executado em um dispositivo dedicado.

```powershell
.\gradlew.bat :benchmark:connectedBenchmarkReleaseAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.rcm.player.benchmark.PlayerBenchmarks' '-Pandroid.testInstrumentationRunnerArguments.rcmBenchmarkVideo=mp4' '-Pandroid.testInstrumentationRunnerArguments.rcmBenchmarkLibrarySize=5000'
```

Em emulador, a execução de fumaça pode precisar de `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`. Os testes de mídia e biblioteca usam argumentos explícitos para indicar o cenário preparado. O teste de partida com perfil exige um APK com perfil instalado.

| Jornada | Medida | Leitura |
| --- | --- | --- |
| Partida a frio | `timeToInitialDisplayMs` | Compare mínimo, mediana e máximo entre as compilações sem perfil e com perfil no mesmo dispositivo. |
| Primeiro quadro | `firstVideoFrameMs` | Tempo entre o recebimento do pedido no player e o callback de quadro renderizado do Media3. Um trace sem os dois eventos falha. |
| Rolagem de 5 mil e 10 mil vídeos | `frameDurationCpuMs`, `frameOverrunMs`, `gfxFrameJankPercent` | Compare os percentis, a contagem de frames e a porcentagem de frames lentos. `frameOverrunMs` requer API 31 ou superior. |

Use os JSONs e traces do Gradle em `benchmark/build/outputs/connected_android_test_additional_output`. Compare conjuntos iguais de vídeos e registre a origem usada. Os resultados de rolagem representam a paginação, a composição e as miniaturas da pasta sintética. Os vídeos duplicam um clipe conhecido para fixar codec e metadados durante a medição.

[Guia de Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile) · [Métricas do Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics)

**— RcM**
