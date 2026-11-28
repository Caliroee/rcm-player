# RCM Player

Reprodutor Android para arquivos de vídeo locais, com biblioteca por pastas e interface em português e inglês. O APK padrão funciona offline e usa os decodificadores disponíveis no Android.

## Compilar

Abra o projeto no Android Studio Rabbit 2 ou versão compatível com AGP 9.5. No **SDK Manager**, selecione **Android SDK Platform 37.2**, **Android SDK Build-Tools 37.0.0** e **Android SDK Platform-Tools**. Use o JDK integrado ao Studio para o Gradle ou configure um JDK compatível, a partir do 17. A primeira sincronização baixa o Gradle Wrapper e as dependências de compilação.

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

O APK de teste fica em `app/build/outputs/apk/debug/app-debug.apk`. A variante de teste usa `com.rcm.player.debug` e a variante release usa `com.rcm.player`, o que permite instalar as duas no mesmo aparelho. O Android 8.0 (API 26) é o mínimo suportado.

## Instalar no aparelho

Conecte o aparelho desbloqueado por USB, autorize a depuração no próprio telefone e use o `adb` da pasta `platform-tools` do SDK. No HyperOS, habilite **Instalar via USB** nas Opções do desenvolvedor se o aparelho solicitar essa permissão.

```powershell
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Abra o RCM Player e conceda acesso aos vídeos para indexar a biblioteca. No Android 14 ou posterior, o acesso parcial mostra a seleção concedida e a tela da biblioteca permite pedir acesso mais amplo. A opção de abrir arquivo também funciona com uma concessão individual do seletor do sistema.

## Abrir pelo gerenciador de arquivos

Em um gerenciador de arquivos ou galeria, escolha um vídeo, use **Abrir com** e selecione **RCM Player**. Quando o seletor do Android oferecer a opção **Sempre**, ela fixa a escolha para aquele tipo de abertura. Se outro app já abrir o vídeo diretamente, consulte **Abrir por padrão** nas configurações desse app e redefina a associação quando o aparelho oferecer essa opção. A tela de configurações do RCM Player inclui ajuda para esse fluxo.

## Uso e permissões

- A biblioteca lê o índice de vídeos do Android. Pastas, lista ou grade, busca e recentes usam o catálogo local. Posição e escolhas por vídeo ficam no aparelho.
- Use o menu do player para escolher faixas e legendas. A busca automática de uma legenda externa usa os arquivos vizinhos que a origem permite ler. A escolha manual pelo seletor cobre as demais origens.
- As permissões de mídia dão acesso à biblioteca. O controle de volume por gesto usa o volume de mídia do Android e o player usa `WAKE_LOCK` durante a reprodução. As permissões de serviço são da sessão de mídia.
- O manifesto do app exclui `INTERNET` e desabilita o backup automático. A arte original do ícone é usada também na tela Sobre.
- SAF para pastas, vídeos ocultos, tela de filtros, PiP e reprodução só de áudio em segundo plano estão previstos para a fase 3.

## Projeto

- [Arquitetura e fases](docs/ARQUITETURA.md)
- [Análise do Mi Video no POCO](docs/ANALISE_REFERENCIA.md)
- [Proposta do scanner e dos filtros](docs/FILTROS.md)
- [Plano de testes](docs/TESTES.md)
