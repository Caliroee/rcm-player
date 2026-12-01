# Progresso entre sessões

**Versão 1.0.0-rc1 · 97% da v1 · 4.4 concluída**

## Feito

- Perfis Auto, Econômico, Equilibrado e Alto, ajuste e limpeza do cache, paralelismo, buffers adaptáveis e grupos Desempenho e Privacidade. Implementação em `7444e47`.
- Build de referência com `assembleDebug` e 37 testes unitários, incluindo 4 testes da política de perfis. Smoke já registrado no POCO com Econômico e retorno para Auto. [Evidências](TESTES.md)
- Backup JSON já exportado e restaurado no POCO. Casos de ida e volta, versão incompatível e arquivo inválido cobertos por `SettingsBackupCodecTest`.
- 4.2 com `assembleDebug` verde e 7 testes de backup aprovados. Uma passada no POCO confirmou Biblioteca, Player e a seleção dos quatro temas. O tema inicial Escuro foi restaurado. As chaves dos recursos pt-BR/en coincidem. [Validação da 4.2](TESTES.md#sub-etapa-42)
- A `1.0.0-rc1` assinada atualizou a 0.3.0 no POCO com o certificado existente. A preferência de grade persistiu, a aba Agradecimentos mostrou os quatro créditos e a amostra H.264 tocou. Build debug e release verdes, com 2 testes de preferências. [Validação da 4.3](TESTES.md#sub-etapa-43) · [Assinatura](ASSINATURA.md)
- 4.4 com `assembleDebug` e APKs de medição verdes. O Baseline Profile existente foi reaproveitado. No POCO, a partida a frio teve mediana de 338,3 ms e a rolagem de 5 mil vídeos sintéticos registrou 0% de quadros lentos pelo GfxInfo em 8 iterações. Passada em debug feita em Biblioteca, Configurações e reprodução H.264. [Validação da 4.4](TESTES.md#sub-etapa-44)

## Falta

- **4.5 → 100%.** Rodar a matriz mínima e o lote enxuto de formatos uma vez, registrar limites e marcar `v1.0.0`. [Roadmap](ROADMAP.md)

## Pendências conhecidas

- A passada conjunta de TalkBack e fonte a 200% em Biblioteca, Player e Configurações no POCO ficou pendente porque o aparelho permaneceu com fonte a 90% e TalkBack desligado. Há evidência anterior de TalkBack no player do POCO e de 200% com pt-BR/en no tablet emulado.
- A mediana histórica até o primeiro quadro no POCO foi de 517,5 ms. O StrictMode registrou acessos a disco durante a passada curta em debug. O Mi Video tem uma abertura histórica de 832 ms, medida em outro cenário. [Medições](TESTES.md)
- A única checagem de 10 mil terminou na preparação. A biblioteca exibiu 10.000 itens antes do teste e a espera pela contagem após reiniciar o app atingiu o limite de 60 s. [Medições](TESTES.md#sub-etapa-44)
- Faltam cenários de foco de áudio, fone desconectado e acesso parcial/revogado. A matriz enxuta prioriza POCO, API 26 e API 34.

## Próximo passo exato

Após receber **continue**, iniciar apenas a **4.5**. Confirmar POCO e emuladores API 26 e 34, com cerca de 2 GB e 2 núcleos em um deles. Rodar o lote reduzido de formatos uma vez e conferir rotação, PiP, áudio com tela bloqueada, foco de áudio, fone desconectado e acesso parcial ou revogado. Atualizar TESTES, README e ROADMAP e publicar a tag `v1.0.0` após o aceite.

## Ideias futuras

As ampliações P1/P2 estão no roadmap. A fase 5 depende de autorização.
