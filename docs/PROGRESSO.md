# Progresso entre sessões

**v1.2.0 Cinema · Segundo ciclo em desenvolvimento · 17/24**

## Feito

- O desenvolvimento local chegou à 8.4 com navegação precisa, marcadores, capítulos e intensidade do Cinema Imersivo. O APK publicado permanece na v1.2.0. [Evidências e limites](ROADMAP_CICLO_2.md)

- A v1.2.0 Cinema (código 9) atualizou a v1.1.0 no POCO e abriu com o mesmo certificado de distribuição. O SHA-256 do APK instalado confere com o da entrega. Os 23 testes focados passaram. A abertura e a biblioteca do Brand Impact mantiveram o fundo obsidiana no emulador Android 17. [Mudanças](../CHANGELOG.md)

- Perfis Auto, Econômico, Equilibrado e Alto, ajuste e limpeza do cache, paralelismo, buffers adaptáveis e grupos Desempenho e Privacidade. Implementação na `v0.3.0`.
- Build de referência com `assembleDebug` e 37 testes unitários, incluindo 4 testes da política de perfis. Smoke já registrado no POCO com Econômico e retorno para Auto. [Evidências](TESTES.md)
- Backup JSON já exportado e restaurado no POCO. Casos de ida e volta, versão incompatível e arquivo inválido cobertos por `SettingsBackupCodecTest`.
- 4.2 com `assembleDebug` verde e 7 testes de backup aprovados. Uma passada no POCO confirmou Biblioteca, Player e a seleção dos quatro temas. O tema inicial Escuro foi restaurado. As chaves dos recursos pt-BR/en coincidem. [Validação da 4.2](TESTES.md#sub-etapa-42)
- A `1.0.0-rc1` assinada atualizou a 0.3.0 no POCO com o certificado existente. A preferência de grade persistiu, a aba Agradecimentos mostrou os quatro créditos e a amostra H.264 tocou. Build debug e release verdes, com 2 testes de preferências. [Validação da 4.3](TESTES.md#sub-etapa-43) · [Assinatura](ASSINATURA.md)
- 4.4 com `assembleDebug` e APKs de medição verdes. O Baseline Profile existente foi reaproveitado. No POCO, a partida a frio teve mediana de 338,3 ms e a rolagem de 5 mil vídeos sintéticos registrou 0% de quadros lentos pelo GfxInfo em 8 iterações. Passada em debug feita em Biblioteca, Configurações e reprodução H.264. [Validação da 4.4](TESTES.md#sub-etapa-44)
- 4.5 com builds debug e release verdes e APK assinado instalado sobre a RC1. Nove amostras passaram no POCO. Android 8 e 14 emulados reproduziram H.264. Rotação, entrada em PiP, desconexão Bluetooth, tela bloqueada, perda de foco e revogação foram confirmadas na matriz. [Validação da 4.5](TESTES.md#sub-etapa-45)
- As duas pastas com os 15 mil clipes sintéticos de benchmark foram removidas do POCO. O índice do Android ficou sem registros dessas pastas e o carregamento da biblioteca terminou. [Registro da limpeza](TESTES.md#sub-etapa-44)
- O seletor de Aparência ganhou RcM Escuro, RcM Claro e RcM Brand Impact. RcM Escuro é o padrão quando ainda não há uma preferência salva. A compilação debug e os 10 testes de preferências e backup passaram. No POCO, a versão de teste alternou os três temas e reproduziu uma amostra H.264. [Histórico](../CHANGELOG.md#110-dev)
- A biblioteca e a tela Sobre usam o logotipo correspondente ao tema. A 5.2 adicionou favoritos persistentes e limpeza de Recentes. O teste no emulador confirmou que o modo privado não grava novas entradas e que os favoritos permanecem após limpar o histórico e reiniciar. [Validação da 5.2](TESTES.md#sub-etapa-52)
- A 5.3 adicionou seleção múltipla, compartilhamento, renomeação, lixeira e detalhes. Teste de MediaStore com clipes sintéticos na API 34 e detalhes H.264 no POCO. [Validação da 5.3](TESTES.md#sub-etapa-53)
- A prévia assinada das etapas 5.1 a 5.5 está disponível no GitHub. [APK e notas da prévia](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0-dev.2)
- A 5.4 adicionou repetição A–B, fila de reprodução e prévia na barra. Build debug verde, 3 testes focados e uma passada no POCO com os três controles. [Validação da 5.4](TESTES.md#sub-etapa-54)
- A 5.5 adicionou sincronização de legendas, reforço de volume e seletor com os três ícones adaptativos RcM. Build debug, sete testes e uma passada no POCO. [Validação da 5.5](TESTES.md#sub-etapa-55)
- A 5.6 adicionou tratamento de erro do player, exportação de quadro, atalhos e limpeza das referências de reprodução. [Validação da 5.6](TESTES.md#sub-etapa-56)
- A 5.6.1 verificou instalação, reprodução, legenda SRT, exportação PNG, teclas e encerramento no Galaxy J7 Prime2 com Android 9 e ARM de 32 bits. [Matriz do J7](TESTES.md#sub-etapa-561)
- A 5.7 acrescentou o atalho **Continuar assistindo**, a proteção opcional dos vídeos ocultos e o botão retrato/paisagem com início em retrato. [Validação da 5.7](TESTES.md#sub-etapa-57)
- A 5.8 registrou a avaliação da variante FFmpeg. A v1.1.0 assinada inclui a abertura vetorial de 700 ms nas três paletas e foi verificada no POCO. [Relatório](TESTES.md#sub-etapa-58-e-versão-estável) · [APK](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0)

## Falta

- Concluir o ciclo de vida do Cinema Imersivo, avaliar a equalização e validar a próxima distribuição. A medição da 8.1 no POCO segue pendente.

## Pendências conhecidas

- A passada conjunta de TalkBack e fonte a 200% em Biblioteca, Player e Configurações no POCO ficou pendente porque o aparelho permaneceu com fonte a 90% e TalkBack desligado. Há evidência anterior de TalkBack no player do POCO e de 200% com pt-BR/en no tablet emulado.
- A mediana histórica até o primeiro quadro no POCO foi de 517,5 ms. O StrictMode registrou acessos a disco durante a passada curta em debug. O Mi Video tem uma abertura histórica de 832 ms, medida em outro cenário. [Medições](TESTES.md)
- A única checagem de 10 mil terminou na preparação. A biblioteca exibiu 10.000 itens antes do teste e a espera pela contagem após reiniciar o app atingiu o limite de 60 s. [Medições](TESTES.md#sub-etapa-44)
- O fechamento do PiP no POCO ficou inconclusivo nesta passada. Há verificação anterior de fechamento no Android 17 emulado. A checagem complementar de PiP nas APIs 26–30 e de áudio prolongado sob restrições de bateria continua registrada no roadmap.
- O vermelho do Brand Impact foi conferido pelo token `#FA124E` no código. A comparação numérica pela captura com perfil ICC do POCO ficou inconclusiva.
- Na 5.2, o LeakCanary registrou no POCO zero vazamentos classificados como código do app e uma retenção de 1.029 bytes ligada ao Android do fabricante. [Diagnóstico](TESTES.md#sub-etapa-52)
- Na 5.5, as 14 ocorrências do LeakCanary apontaram para `ResourcesImpl.mAppContext` do fabricante, com zero assinaturas classificadas como vazamento do app. A precisão visual das legendas e o ganho em outras saídas ficam no checklist. [Diagnóstico](TESTES.md#sub-etapa-55)
- Na 5.6, o serviço que permanecia iniciado após sair do player passou a encerrar no POCO. O LeakCanary registrou 17 ocorrências acumuladas da mesma referência do HyperOS, com zero assinaturas classificadas como vazamento do app. [Validação](TESTES.md#sub-etapa-56)
- No J7, HEVC Main 10 retornou erro e AV1 ficou em reprodução sem quadros. A busca por nome ficou inconclusiva na automação. [Matriz do J7](TESTES.md#sub-etapa-561)
- Em gestão de arquivos, as rotas de escrita do Android 8–10 e de provedores SAF ficaram fora da passada física. A edição depende das permissões concedidas pelo Android e das capacidades do provedor.

## Próximo passo exato

Retomar a [8.5 do segundo ciclo](ROADMAP_CICLO_2.md#fase-8) na versão de desenvolvimento. Verificar pausa, PiP, segundo plano, economia de bateria e saída do player.

## Ideias futuras

Novas ideias ficam fora da subetapa em curso. [Plano completo do segundo ciclo](ROADMAP_CICLO_2.md)

**— RcM**
