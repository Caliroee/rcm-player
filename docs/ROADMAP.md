# Roadmap do RCM Player

**[Segundo ciclo · Fases 6 a 10](ROADMAP_CICLO_2.md)** — Partimos da v1.2.0 Cinema. A primeira tarefa é a 6.1, sobre o cálculo dos saltos consecutivos. O histórico das fases 0 a 5 permanece abaixo.

O RCM Player é um reprodutor de vídeo local para Android, criado por RCM para usar a própria biblioteca no celular, sem anúncios, recomendações ou dependência de conexão. A v1 tem foco em reprodução offline e instalação por APK.

**Versão assinada 1.0.0 · 100% do escopo de aceite da v1.** A fase 4 está concluída. As ampliações opcionais estão na fase 5. [Progresso entre sessões](PROGRESSO.md)

| Fase | Peso na v1 | Estado | Entrega |
| --- | ---: | --- | --- |
| 0 e 1 · Ambiente e análise | 10% | Concluídas | Ambiente Android, observação do Mi Video, medidas exploratórias e arquitetura independente. |
| 2 · Versão 0.1.0 | 40% | Concluída | Biblioteca MediaStore, player e abertura por outros apps. |
| 3 · Versão 0.2.0 | 30% | Implementada | SAF, fontes adicionais, filtros, ocultos, PiP e áudio em segundo plano. |
| 4 · Preparação da v1 | 20% | Concluída na v1.0.0 | Perfis de desempenho, acessibilidade, preferências, benchmarks e APK assinado. |
| 5 · Ampliações | — | Encerrada na v1.1.0 | Biblioteca, player, atalhos e proteção de ocultos. A avaliação de codecs terminou sem incluir a variante `full`. |

[Histórico por versão e código novo](../CHANGELOG.md) · [Arquitetura](ARQUITETURA.md) · [Relatório de testes](TESTES.md)

## Fases 0 a 3

- **Ambiente e análise.** Inventário de ferramentas e validação inicial pelo USB. Mapeamento do que foi observado no app de referência e das medidas disponíveis. A documentação descreve comportamento e mantém as capturas brutas na cópia local. [Análise de referência](ANALISE_REFERENCIA.md)
- **0.1.0, biblioteca.** Pastas, todos os vídeos, recentes, busca, ordenação por nome, data, duração e tamanho, lista e grade. Miniaturas e progresso são locais. O catálogo usa MediaStore, Room e Paging 3.
- **0.1.0, player.** Uma sessão de mídia com retomada, controle de velocidade, gestos, temporizador, proporção, orientação e escolha de áudio e legendas. Recebe vídeos de outros apps por `ACTION_VIEW` com URI local.
- **0.2.0, catálogo.** Pastas SAF com concessão persistente, modo avançado por adesão, recursão, exclusões, deduplicação e atualização em segundo plano. Perfis de filtro controlam relevância. Ocultos e Status têm opções próprias. A tela **Itens filtrados** explica as decisões e guarda exceções por vídeo. [Regras de filtro](FILTROS.md)
- **0.2.0, ciclo de vida.** PiP manual e automático em aparelhos compatíveis e reprodução independente de áudio em segundo plano. Descoberta de legendas externas ampliada às fontes permitidas. O relatório registra as combinações testadas no POCO e em emulador. [Resultados da fase 3](TESTES.md#execução-da-fase-3-em-29112026)

## Fase 4 · Preparação da v1

A 0.3.0 reúne os perfis de desempenho, o backup JSON, o diagnóstico local, a revisão inicial de acessibilidade e a assinatura de distribuição. A fase fecha em uma sub-etapa por sessão, reaproveitando a evidência disponível. [Resultados da fase 4](TESTES.md) · [Assinatura](ASSINATURA.md)

| Sub-etapa | Meta da v1 | Estado e aceite restante |
| --- | ---: | --- |
| 4.1 · Desempenho e preferências | 85% | Concluída na 0.3.0. |
| 4.2 · Backup, acessibilidade e idioma | 89% | Encerrada. Backup, temas e rótulos verificados. TalkBack com fonte a 200% nas três telas do POCO segue pendente. |
| 4.3 · Release assinado | 93% | Concluída. `v1.0.0-rc1` instalada sobre a 0.3.0 no POCO, com preferência preservada, reprodução e aba Agradecimentos conferidas. |
| 4.4 · Medição essencial | 97% | Concluída. Partida e rolagem de 5 mil atingiram as metas no POCO. A passada em debug registrou os avisos do StrictMode. |
| 4.5 · Compatibilidade e aceite | 100% | Concluída. Release `v1.0.0` confirmado no POCO, Android 8 e Android 14. [Resultados](TESTES.md#sub-etapa-45) |

### 1. Desempenho e uso de recursos

- Os perfis **Auto, Econômico, Equilibrado e Alto** ajustam cache, miniaturas, paralelismo e buffer. Auto combina a classe de memória, a indicação de pouca RAM, os núcleos e a classe de desempenho de mídia. A economia do Android aplica temporariamente Econômico.
- Configurações exibe o perfil em uso, o limite de disco e a ação para limpar miniaturas. A geração de miniaturas e a leitura dos metadados ocorrem fora da thread principal.
- A 4.4 confirmou partida a frio e rolagem de 5 mil vídeos no POCO. O primeiro quadro e as medidas do Mi Video ficaram como referência histórica. [Medições](TESTES.md#sub-etapa-44)
- Comparar a memória com a referência em condições equivalentes. Usar StrictMode e ferramenta de detecção de vazamentos em debug. Registrar versões, amostras, procedimento e resultados reproduzíveis.

| Métrica | Meta inicial |
| --- | --- |
| Abertura a frio no POCO | Abaixo de 600 ms |
| Primeiro quadro no POCO | Abaixo de 500 ms |
| Rolagem de uma biblioteca com 5 mil itens | Menos de 2% de quadros lentos |
| Memória em cenários equivalentes | Menor que a referência observada |
| APK release sem FFmpeg | Até cerca de 15 MB |
| Estabilidade dos cenários exercitados | Zero ANRs e vazamentos detectados |

As metas serão confrontadas com os benchmarks. Os tempos exploratórios em debug ficam registrados no [relatório de testes](TESTES.md).

### 2. Compatibilidade, reprodução e permissões

- A matriz final usou o POCO e emuladores das APIs 26 e 34. O Android 8 emulado rodou com cerca de 2 GB e dois núcleos. A API 30, tablets e dobráveis permanecem no checklist opcional.
- A seleção parcial e a revogação passaram na API 34. O POCO confirmou rotação, entrada em PiP e pausa após desconectar o fone. O áudio com tela bloqueada e a perda de foco passaram na API 34.
- O lote de nove clipes passou no POCO, de H.264 a AV1, incluindo AVI com MPEG-4 Parte 2. A compatibilidade de cada arquivo depende do contêiner, das faixas e dos decodificadores do aparelho. [Resultados por amostra](TESTES.md#sub-etapa-45)
- A validação de SAF com SD e OTG, PiP nas APIs 26–30 e áudio prolongado sob restrições do HyperOS permanece no checklist complementar.

### 3. Acessibilidade, idioma e preferências

- O TalkBack foi observado no player do POCO. A navegação em português e inglês foi verificada no tablet emulado com fonte a 200%, e os recursos de texto pt-BR/en têm as mesmas chaves. A validação conjunta de foco, contraste e alternativas aos gestos com fonte a 200% no POCO continua na matriz.
- Configurações ganhou Desempenho e a exportação de diagnóstico em Privacidade, além dos grupos Áudio e Vídeo. A matriz de aparência inclui claro, escuro, preto AMOLED e cores dinâmicas.
- O backup em JSON local versionado foi exportado e restaurado no POCO. O seletor da nova instalação permite conceder novamente as pastas SAF. O backup automático do Android continua desativado.

### 4. Distribuição e aceite

- Os APKs debug e release foram gerados. O release com R8 foi assinado localmente, instalado no POCO e atualizado com o mesmo certificado. [Como guardar a chave](ASSINATURA.md)
- Conferir permissões e componentes do manifesto final, ausência de acesso à internet, licenças locais e funcionamento por sideload. Atualizar o README com instruções de build, instalação e escolha de player padrão.
- Publicar as medições comparáveis, os resultados da matriz e as limitações conhecidas. A v1 será marcada quando os fluxos essenciais, a atualização e o APK assinado passarem pelos testes definidos.

## Fase 5 · Ampliações

A versão assinada `v1.1.0` encerra este ciclo da fase 5. A edição principal inclui a abertura vetorial nas três paletas RcM. O teste de compatibilidade no Galaxy J7 Prime2 está registrado na 5.6.1. [APK e notas de lançamento](https://github.com/Caliroee/rcm-player/releases/tag/v1.1.0)

| Sub-etapa | Área | Entrega ou escopo previsto |
| --- | --- | --- |
| 5.1 | Identidade RcM | Concluída na versão de teste. RcM Escuro, RcM Claro e RcM Brand Impact em Aparência, preferência persistente e crédito em Sobre. |
| 5.2 · P1 | Favoritos e histórico | Concluída na versão de teste. Favoritos persistentes, limpeza de Recentes, modo privado verificado e artes RcM por tema. [Validação](TESTES.md#sub-etapa-52) |
| 5.3 · P1 | Gestão de arquivos | Concluída na versão de teste. Seleção múltipla, compartilhamento, renomeação, lixeira ou exclusão conforme a fonte e detalhes de arquivo e faixas. [Validação](TESTES.md#sub-etapa-53) |
| 5.4 · P1 | Controles do player | Repetição A–B, fila da sessão e prévia na barra em aparelhos compatíveis. [Validação](TESTES.md#sub-etapa-54) |
| 5.5 · P1 | Áudio, legendas e ícone | Sincronização de legendas, reforço de volume com aviso de distorção e seletor do ícone adaptativo RcM. [Validação](TESTES.md#sub-etapa-55) |
| 5.6 · P1 | Player e POCO | Ações para erros de codecs, exportação de quadro, teclado e comandos de mídia pela sessão. [Validação](TESTES.md#sub-etapa-56) |
| 5.6.1 · P1 | Galaxy J7 | Passada realizada no J7 Prime2 com Android 9 e ARM de 32 bits. Instalação, reprodução H.264, legenda, PNG e controles confirmados. Busca inconclusiva. [Matriz](TESTES.md#sub-etapa-561) |
| 5.7 · P2 | Acesso rápido, privacidade e orientação | Atalho **Continuar assistindo**, autenticação do Android para mostrar ocultos e player em retrato com botão para girar. [Validação](TESTES.md#sub-etapa-57) |
| 5.8 · P2 | Codecs adicionais | Avaliação técnica da extensão de áudio FFmpeg concluída. A variante `full` fica no backlog com compilação, tamanho e matriz física pendentes. [Avaliação](TESTES.md#sub-etapa-58-e-versão-estável) |

Streaming e legendas online estão fora do escopo da v1. Uma eventual variante com rede seria avaliada separadamente.

**— RcM**
