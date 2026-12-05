# Classificação TRL do PersonalTracker, nível a nível

Escala usada: TRL 1 a 9 (NASA/DoD). Cada nível é julgado pela pergunta "isto já foi demonstrado, e onde está a prova?".
Itens marcados **[CONFIRMAR]** dependem de um fato que só a dupla pode atestar; confirmar antes de entregar.

**Nível declarado: TRL 4** (componentes integrados e validados em laboratório). O TRL 5 está parcialmente atendido; o que falta está na última coluna.

| TRL | Definição | Situação | Prova no repositório | O que falta |
|---|---|---|---|---|
| 1 | Princípios básicos observados | **Atingido** | Restrição cinemática trapezoidal, mínimos quadrados ponderados, qui-quadrado e a relação r68 = 1,51σ (σ = 0,66 · acurácia) em `docs/PROPOSAL.md` e `docs/DECISIONS.md`; razão de otimismo ≈ 0,99 medida em dado estático | - |
| 2 | Conceito da tecnologia formulado | **Atingido** | Arquitetura em camadas (aquisição, reconciliação, agente, segurança, frota, aprendizado) em `docs/PROPOSAL.md`; decisões D-01 a D-08 | - |
| 3 | Prova de conceito experimental | **Atingido** | Reconciliação e detecção de erro grosseiro sobre dado estático e caminhadas reais, com falhas injetadas de forma determinística (evidências das capacidades 2 e 5) | - |
| 4 | Validação dos componentes em laboratório | **Atingido** (nível atual) | Suíte de testes automatizados (338 aprovados na última execução completa) sobre dados reais gravados; ensaio cego da capacidade 10; análise de escalonabilidade; cifra com adulteração detectada; frota com deriva de relógio corrigida em teste | - |
| 5 | Validação em ambiente relevante | **Parcial** | O aplicativo roda em aparelho real (Android 12, depuração USB) com GPS real [CONFIRMAR: tela de desempenho e aquisição no aparelho] | Aquisição contínua em campo com o agente no laço; **modelo real** no aparelho (hoje só o `SimulatedModelEngine`); frota em **dois aparelhos físicos** (hoje emulador); evento térmico real, não simulado por `dumpsys battery` |
| 6 | Protótipo demonstrado em ambiente relevante | Não atingido | - | Todo o item 5, mais uma execução longa (horas) com registro de falhas, reinícios e consumo de bateria |
| 7 | Protótipo demonstrado em ambiente operacional | Não atingido | - | Uso real por pessoas fora da dupla, em rotina, com dados que a dupla não escolheu |
| 8 | Sistema completo e qualificado | Não atingido | - | Distribuição, atualização de modelo e versões de Android além de 8 a 14; revisão de segurança independente |
| 9 | Sistema provado em operação | Não atingido | - | Operação contínua com usuários reais |

## Por que 4 e não 5

O TRL 5 exige validar a tecnologia **integrada** em condições parecidas com as reais. Hoje há três lacunas objetivas: o modelo de linguagem é simulado (o ensaio cego mede o arcabouço, não um modelo), a frota só foi exercitada em emulador, e o ciclo térmico foi provocado por comando e não por aquecimento real. Declarar 5 seria contar como validado o que ainda não foi.

## O que fecha o 5 (em ordem de custo)

1. Rodar o aplicativo no aparelho real por uma caminhada completa com o agente ligado e guardar o log. É barato e já está ao alcance.
2. Repetir o ensaio de Amdahl no aparelho (a classe `AmdahlExperiment` é a mesma) e comparar com o computador.
3. Colocar um modelo real atrás de `InferenceEngine` e repetir o ensaio cego sem mudar o protocolo.
4. Frota em dois aparelhos físicos na mesma rede.
