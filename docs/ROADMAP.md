# Roadmap do RCM Player

O RCM Player é um reprodutor de vídeo local para Android, criado por RCM para usar a própria biblioteca no celular, sem anúncios, recomendações ou dependência de conexão. A v1 tem foco em reprodução offline e instalação por APK.

**Candidata assinada 1.0.0-rc1 · 93% do escopo estimado da v1.** A 4.3 está concluída. Os recursos opcionais ficam fora do cálculo. [Progresso entre sessões](PROGRESSO.md)

| Fase | Peso na v1 | Estado | Entrega |
| --- | ---: | --- | --- |
| 0 e 1 · Ambiente e análise | 10% | Concluídas | Ambiente Android, observação do Mi Video, medidas exploratórias e arquitetura independente. |
| 2 · Versão 0.1.0 | 40% | Concluída | Biblioteca MediaStore, player e abertura por outros apps. |
| 3 · Versão 0.2.0 | 30% | Implementada | SAF, fontes adicionais, filtros, ocultos, PiP e áudio em segundo plano. |
| 4 · Preparação da v1 | 20% | 4.3 concluída · próxima 4.4 | Perfis de desempenho, acessibilidade, preferências, benchmarks e APK assinado. |
| 5 · Ampliações | — | Em avaliação | Melhorias de biblioteca e player, atalhos, proteção de ocultos e variante opcional com codecs extras. |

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
| 4.4 · Medição essencial | 97% | Perfil de abertura disponível. Falta rolagem de 5 mil no POCO e uma passada em debug com LeakCanary/StrictMode. |
| 4.5 · Compatibilidade e aceite | 100% | Completar a matriz enxuta e marcar `v1.0.0`. |

### 1. Desempenho e uso de recursos

- Os perfis **Auto, Econômico, Equilibrado e Alto** ajustam cache, miniaturas, paralelismo e buffer. Auto combina a classe de memória, a indicação de pouca RAM, os núcleos e a classe de desempenho de mídia. A economia do Android aplica temporariamente Econômico.
- Configurações exibe o perfil em uso, o limite de disco e a ação para limpar miniaturas. A geração de miniaturas e a leitura dos metadados ocorrem fora da thread principal.
- A partida e o primeiro quadro foram medidos nos ambientes registrados no relatório. O perfil de abertura está no APK. A 4.4 se concentra na partida e na rolagem de 5 mil vídeos no POCO. Rodar 10 mil uma vez somente se 5 mil passar com folga. Reutilizar a referência do Mi Video e fazer no máximo uma nova coleta se a comparabilidade exigir.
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

- O POCO e emuladores nas APIs 26, 30, 34 e 37 passaram pela instalação, abertura e reprodução H.264, com decodificação por software na API 37 emulada. O aceite da 4.5 usa POCO, API 26 e API 34, com cerca de 2 GB e dois núcleos em um emulador. API 30, tablet e dobrável ficam no checklist opcional.
- Validar a seleção parcial de mídia, a revogação de acesso, a migração mantendo histórico e preferências, o SAF em SD e OTG e o modo avançado com autorização manual.
- Exercitar rotação, retomada após morte do processo, PiP nas APIs 26–30, áudio com tela bloqueada, mudança de foco de áudio, desconexão de fone e economia de bateria. Verificar o áudio sob as restrições do HyperOS.
- Rodar uma vez o lote enxuto de aproximadamente dez amostras de H.264, HEVC de 8 e 10 bits, VP9, AV1, 4K60, vídeo vertical, AVI e MKV com múltiplas faixas. Registrar as limitações observadas por formato e aparelho.

### 3. Acessibilidade, idioma e preferências

- O TalkBack foi observado no player do POCO. A navegação em português e inglês foi verificada no tablet emulado com fonte a 200%, e os recursos de texto pt-BR/en têm as mesmas chaves. A validação conjunta de foco, contraste e alternativas aos gestos com fonte a 200% no POCO continua na matriz.
- Configurações ganhou Desempenho e a exportação de diagnóstico em Privacidade, além dos grupos Áudio e Vídeo. A matriz de aparência inclui claro, escuro, preto AMOLED e cores dinâmicas.
- O backup em JSON local versionado foi exportado e restaurado no POCO. O seletor da nova instalação permite conceder novamente as pastas SAF. O backup automático do Android continua desativado.

### 4. Distribuição e aceite

- Os APKs debug e release foram gerados. O release com R8 foi assinado localmente, instalado no POCO e atualizado com o mesmo certificado. [Como guardar a chave](ASSINATURA.md)
- Conferir permissões e componentes do manifesto final, ausência de acesso à internet, licenças locais e funcionamento por sideload. Atualizar o README com instruções de build, instalação e escolha de player padrão.
- Publicar as medições comparáveis, os resultados da matriz e as limitações conhecidas. A v1 será marcada quando os fluxos essenciais, a atualização e o APK assinado passarem pelos testes definidos.

## Melhorias em avaliação

Os itens abaixo são candidatos para a etapa seguinte. A ordem depende dos resultados da v1 e do custo em desempenho, tamanho e manutenção.

| Prioridade | Área | Candidatos |
| --- | --- | --- |
| P1 · Importante | Biblioteca | Seleção múltipla, compartilhamento, renomeação e lixeira com as confirmações do Android. Favoritos, limpeza de histórico, revisão do modo privado e detalhes de arquivo com caminho, tamanho, FPS, bitrate, codecs e faixas. |
| P1 · Importante | Player | Repetição A–B, fila simples, atraso de legenda, reforço de volume com aviso de distorção e prévia na barra em aparelhos compatíveis. |
| P1 · Importante | Compatibilidade | Mensagens com ações para codecs indisponíveis, captura de quadro e ampliação dos testes de teclas de mídia, teclado, controle remoto e Bluetooth. |
| P2 · Opcional | Acesso rápido e privacidade | Atalho **Continuar assistindo** e proteção de **Mostrar vídeos ocultos** por biometria ou PIN. |
| P2 · Opcional | Codecs adicionais | Avaliar uma variante `full` com a extensão FFmpeg do Media3. Documentar compilação, licenças, peso e formatos reais antes de distribuir. |

Streaming e legendas online estão fora do escopo da v1. Uma eventual variante com rede seria avaliada separadamente.

**— RCM**
