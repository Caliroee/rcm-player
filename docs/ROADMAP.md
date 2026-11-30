# Roadmap do RCM Player

O RCM Player é um reprodutor de vídeo local para Android, criado por RCM para usar a própria biblioteca no celular, sem anúncios, recomendações ou dependência de conexão. A v1 tem foco em reprodução offline e instalação por APK.

**Versão atual 0.2.0 · 80% do escopo estimado da v1 implementado.** A estimativa soma os pesos abaixo. Os resultados de desempenho e a compatibilidade da v1 serão avaliados na fase 4. Os recursos opcionais ficam fora desse cálculo.

| Fase | Peso na v1 | Estado | Entrega |
| --- | ---: | --- | --- |
| 0 e 1 · Ambiente e análise | 10% | Concluídas | Ambiente Android, observação do Mi Video, medidas exploratórias e arquitetura independente. |
| 2 · Versão 0.1.0 | 40% | Concluída | Biblioteca MediaStore, player e abertura por outros apps. |
| 3 · Versão 0.2.0 | 30% | Implementada | SAF, fontes adicionais, filtros, ocultos, PiP e áudio em segundo plano. |
| 4 · Preparação da v1 | 20% | Planejada | Desempenho, acessibilidade, preferências e distribuição. |
| 5 · Ampliações | — | Em avaliação | Melhorias de biblioteca e player, atalhos, proteção de ocultos e variante opcional com codecs extras. |

[Histórico por versão e código novo](../CHANGELOG.md) · [Arquitetura](ARQUITETURA.md) · [Relatório de testes](TESTES.md)

## Fases 0 a 3

- **Ambiente e análise.** Inventário de ferramentas e validação inicial pelo USB. Mapeamento do que foi observado no app de referência e das medidas disponíveis. A documentação descreve comportamento e mantém as capturas brutas na cópia local. [Análise de referência](ANALISE_REFERENCIA.md)
- **0.1.0, biblioteca.** Pastas, todos os vídeos, recentes, busca, ordenação por nome, data, duração e tamanho, lista e grade. Miniaturas e progresso são locais. O catálogo usa MediaStore, Room e Paging 3.
- **0.1.0, player.** Uma sessão de mídia com retomada, controle de velocidade, gestos, temporizador, proporção, orientação e escolha de áudio e legendas. Recebe vídeos de outros apps por `ACTION_VIEW` com URI local.
- **0.2.0, catálogo.** Pastas SAF com concessão persistente, modo avançado por adesão, recursão, exclusões, deduplicação e atualização em segundo plano. Perfis de filtro controlam relevância. Ocultos e Status têm opções próprias. A tela **Itens filtrados** explica as decisões e guarda exceções por vídeo. [Regras de filtro](FILTROS.md)
- **0.2.0, ciclo de vida.** PiP manual e automático em aparelhos compatíveis e reprodução independente de áudio em segundo plano. Descoberta de legendas externas ampliada às fontes permitidas. O relatório registra as combinações testadas no POCO e em emulador. [Resultados da fase 3](TESTES.md#execução-da-fase-3-em-29112026)

## Fase 4 · Preparação da v1

### 1. Desempenho e uso de recursos

- Implementar perfis **Auto, Econômico, Equilibrado e Alto**. O modo Auto deve combinar classe de memória, indicação de pouca RAM, núcleos disponíveis e classe de desempenho de mídia quando disponível. Respeitar a economia de bateria.
- Calibrar os limites de memória e disco das miniaturas, o paralelismo do scanner e os buffers para arquivos locais. Expor tamanho do cache e limpeza em Configurações. Manter a geração de miniaturas fora da thread principal.
- Medir abertura a frio, primeiro quadro, memória e rolagem com Macrobenchmark e gerar Baseline Profile para os fluxos mais usados. Exercitar a biblioteca paginada com 5 mil e 10 mil vídeos sintéticos e verificar atualização incremental com mudanças no catálogo.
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

- Cobrir o POCO e emuladores Android nas APIs 26, 30, 34 e na versão estável usada para a entrega. Incluir um perfil próximo de 2 GB de RAM e dois núcleos em uma imagem compatível, além de tablet e dobrável.
- Validar a seleção parcial de mídia, a revogação de acesso, a migração mantendo histórico e preferências, o SAF em SD e OTG e o modo avançado com autorização manual.
- Exercitar rotação, retomada após morte do processo, PiP nas APIs 26–30, áudio com tela bloqueada, mudança de foco de áudio, desconexão de fone e economia de bateria. Verificar o áudio sob as restrições do HyperOS.
- Testar amostras de H.264, HEVC de 8 e 10 bits, VP9, AV1, 4K60, VFR, vídeo vertical, AVI e MKV com múltiplas faixas. Verificar legendas embutidas e externas SRT, ASS/SSA e WebVTT, incluindo estilos, descoberta e seleção manual. Registrar as limitações observadas por formato e aparelho.

### 3. Acessibilidade, idioma e preferências

- Revisar navegação por TalkBack, ordem do foco, rótulos, contraste, alvos de toque e alternativas aos gestos. Conferir a interface com fonte a 200%, janelas grandes e tradução pt-BR e inglês.
- Completar os grupos de preferências previstos para a v1, com destaque para Desempenho e Privacidade. Validar claro, escuro, preto AMOLED e cores dinâmicas.
- Implementar exportação e restauração de preferências em JSON local versionado. Validar entradas e indicar as pastas SAF que precisam de nova concessão após a restauração. Manter o backup automático do Android desativado.

### 4. Distribuição e aceite

- Gerar APK debug para testes e APK release com R8 e redução de recursos. Assinar o release com chave local, verificar o certificado e testar atualização preservando os dados. Documentar como guardar a chave e a senha fora do Git.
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
