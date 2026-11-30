# Progresso entre sessões

**Versão 0.3.0 · 85% da v1 · 4.1 concluída**

## Feito

- Perfis Auto, Econômico, Equilibrado e Alto, ajuste e limpeza do cache, paralelismo, buffers adaptáveis e grupos Desempenho e Privacidade. Implementação em `7444e47`.
- Build de referência com `assembleDebug` e 37 testes unitários, incluindo 4 testes da política de perfis. Smoke já registrado no POCO com Econômico e retorno para Auto. [Evidências](TESTES.md)
- Backup JSON já exportado e restaurado no POCO. Casos de ida e volta, versão incompatível e arquivo inválido cobertos por `SettingsBackupCodecTest`.
- A 0.3.0 assinada já instalou e atualizou no POCO, com reprodução H.264 e legenda SRT. [Assinatura](ASSINATURA.md)

## Falta

- **4.2 → 89%.** Completar a verificação de acessibilidade, idioma e temas no POCO.
- **4.3 → 93%.** Revisar o release e empacotar e instalar a `v1.0.0-rc1`.
- **4.4 → 97%.** Medir partida e rolagem de 5 mil no POCO com o perfil de abertura existente. Uma passada em debug com LeakCanary/StrictMode. Testar 10 mil uma vez somente se 5 mil passar com folga.
- **4.5 → 100%.** Rodar a matriz mínima e o lote enxuto de formatos uma vez, registrar limites e marcar `v1.0.0`. [Roadmap](ROADMAP.md)

## Pendências conhecidas

- TalkBack foi observado no player do POCO. Fonte a 200% e pt-BR/en foram observados no tablet emulado. A passada conjunta nas telas do POCO falta.
- Mediana no POCO de 237 ms para abrir e 517,5 ms até o primeiro quadro. A rolagem de 5 mil foi medida no emulador, com 42,655% de quadros lentos na mediana. [Medições](TESTES.md)
- Faltam cenários de foco de áudio, fone desconectado e acesso parcial/revogado. A matriz enxuta prioriza POCO, API 26 e API 34.

## Próximo passo exato

Após receber **continue**, iniciar a **4.2** por uma única passada no POCO com TalkBack e fonte a 200% em Biblioteca, Player e Configurações. Conferir rótulos, foco, alternativas aos gestos, pt-BR/en e os quatro temas nessa mesma passada. Reusar a validação do JSON. Aplicar apenas correções necessárias, rodar build e testes da área alterada, publicar os commits, registrar 89% se o aceite passar e parar antes da 4.3.

## Ideias futuras

As ampliações P1/P2 estão no roadmap. A fase 5 depende de autorização.
