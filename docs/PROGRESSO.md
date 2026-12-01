# Progresso entre sessões

**Versão 1.0.0-rc1 · 93% da v1 · 4.3 concluída**

## Feito

- Perfis Auto, Econômico, Equilibrado e Alto, ajuste e limpeza do cache, paralelismo, buffers adaptáveis e grupos Desempenho e Privacidade. Implementação em `7444e47`.
- Build de referência com `assembleDebug` e 37 testes unitários, incluindo 4 testes da política de perfis. Smoke já registrado no POCO com Econômico e retorno para Auto. [Evidências](TESTES.md)
- Backup JSON já exportado e restaurado no POCO. Casos de ida e volta, versão incompatível e arquivo inválido cobertos por `SettingsBackupCodecTest`.
- 4.2 com `assembleDebug` verde e 7 testes de backup aprovados. Uma passada no POCO confirmou Biblioteca, Player e a seleção dos quatro temas. O tema inicial Escuro foi restaurado. As chaves dos recursos pt-BR/en coincidem. [Validação da 4.2](TESTES.md#sub-etapa-42)
- A `1.0.0-rc1` assinada atualizou a 0.3.0 no POCO com o certificado existente. A preferência de grade persistiu, a aba Agradecimentos mostrou os quatro créditos e a amostra H.264 tocou. Build debug e release verdes, com 2 testes de preferências. [Validação da 4.3](TESTES.md#sub-etapa-43) · [Assinatura](ASSINATURA.md)

## Falta

- **4.4 → 97%.** Medir partida e rolagem de 5 mil no POCO com o perfil de abertura existente. Uma passada em debug com LeakCanary/StrictMode. Testar 10 mil uma vez somente se 5 mil passar com folga.
- **4.5 → 100%.** Rodar a matriz mínima e o lote enxuto de formatos uma vez, registrar limites e marcar `v1.0.0`. [Roadmap](ROADMAP.md)

## Pendências conhecidas

- A passada conjunta de TalkBack e fonte a 200% em Biblioteca, Player e Configurações no POCO ficou pendente porque o aparelho permaneceu com fonte a 90% e TalkBack desligado. Há evidência anterior de TalkBack no player do POCO e de 200% com pt-BR/en no tablet emulado.
- Mediana no POCO de 237 ms para abrir e 517,5 ms até o primeiro quadro. A rolagem de 5 mil foi medida no emulador, com 42,655% de quadros lentos na mediana. [Medições](TESTES.md)
- Faltam cenários de foco de áudio, fone desconectado e acesso parcial/revogado. A matriz enxuta prioriza POCO, API 26 e API 34.

## Próximo passo exato

Após receber **continue**, iniciar apenas a **4.4**. Usar o Baseline Profile existente e preparar a pasta sintética de 5 mil itens no POCO. Rodar no Macrobenchmark apenas partida a frio e rolagem, com uma passada em debug para LeakCanary/StrictMode. Reusar as medidas do Mi Video e registrar resultados e limites em TESTES.md. Publicar e registrar 97% ao encerrar, antes da 4.5.

## Ideias futuras

As ampliações P1/P2 estão no roadmap. A fase 5 depende de autorização.
