## D-01 — Linguagem de Programação
- Data: 27/08/2026
- Decisão: Java como linguagem principal de desenvolvimento.
- Alternativas consideradas: Kotlin; uso misto de Java e Kotlin.
- Motivo: Os contratos e testes de base do projeto já estão em Java. Além disso, a linguagem torna as threads, executores e a sincronização explícitos, o que é uma vantagem para a análise e avaliação na camada de tempo real e concorrência.
- Consequências: O código será mais verboso. Exigirá a tradução mental de exemplos da documentação atual do Android (que é focada em Kotlin) e poderá demandar um invólucro futuramente para a interface do runtime de inferência local.
- Decidido por: Gabriel e Luís Otávio, em 27/08.

## D-02 — Tecnologia de Interface
- Data: 15/09/2026
- Decisão: Views com ViewBinding.
- Alternativas consideradas: Jetpack Compose.
- Motivo: O layout em XML é fácil de revisar em pull request e não exige nenhuma configuração adicional ou plugins extras no build. Além disso, é a tecnologia nativa mais alinhada com o uso do Java.
- Consequências: Exigirá mais código e adaptadores manuais para atualizar as listas de eventos que mudam sozinhas.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-03 — Concorrência na Camada de Tempo Real
- Data: 15/09/2026
- Decisão: Thread e ExecutorService em todas as camadas.
- Alternativas consideradas: Corrotinas (Kotlin).
- Motivo: Como o projeto será em Java, usaremos as primitivas nativas. A principal vantagem é a relação um para um entre tarefa e thread, o que torna a tabela de tarefas direta e alinhada à análise de escalonabilidade (Rate Monotonic) exigida na AV2.
- Consequências: O código será mais extenso, o tempo limite exigirá o uso de `Future` com `get`, e o cancelamento das tarefas será mais trabalhoso.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-04 — Persistência dos Eventos Cifrados
- Data: 15/09/2026
- Decisão: SQLiteOpenHelper.
- Alternativas consideradas: Room; Arquivo cifrado em anexação.
- Motivo: Possui zero dependência, funciona igualmente bem em Java e nos dá controle total para cifrar apenas os campos sensíveis individualmente com a nossa própria implementação do `AesGcmVault`, que é exatamente o que a rubrica da disciplina avalia.
- Consequências: O código será mais verboso e não haverá verificação de erros de digitação nas consultas SQL em tempo de compilação.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-05 — Serialização
- Data: 15/09/2026
- Decisão: org.json.
- Alternativas consideradas: Gson; kotlinx.serialization.
- Motivo: A biblioteca já vem embutida no Android e o próprio projeto base de testes já a disponibiliza. Como o objeto JSON da chamada de ferramenta tem poucos campos, bibliotecas baseadas em reflexão não trazem vantagem nesta escala.
- Consequências: A extração e montagem do JSON exigirão manipulação manual das chaves e valores.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-06 — Ambição quanto ao Modelo Local
- Data: 15/09/2026
- Decisão: RuleEngine (obrigatório) e LocalEngine em pelo menos um aparelho da dupla.
- Alternativas consideradas: Apenas RuleEngine.
- Motivo: O LocalEngine é recomendado para que a comparação entre os dois motores exista e o experimento final da AV2 (Lei de Amdahl) tenha uma base de validação cega sobre o que o modelo realmente agregou em desempenho.
- Consequências: Exigirá a implementação de um invólucro para consumir o motor de inferência.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-07 — Nível Mínimo de API
- Data: 15/09/2026
- Decisão: minSdk 26 (Android 8.0).
- Alternativas consideradas: API 24; API 29 ou mais.
- Motivo: É a recomendação oficial do docente. Abaixar para 24 faria o projeto perder a acurácia de velocidade informada pelo sensor de GPS, que é a base para a covariância exigida na semana 2.
- Consequências: Exigirá verificação condicional em tempo de execução para os tipos de serviço em primeiro plano.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-08 — Divisão do Trabalho
- Data: 15/09/2026
- Decisão: Alternado por semana.
- Alternativas consideradas: Divisão por arquivo; Programação em par.
- Motivo: É o arranjo que melhor equilibra a contribuição atribuível no Git e o domínio da base de código. Um integrante implementa e o outro revisa criando os testes adicionais, trocando os papéis na semana seguinte. Isso prepara os dois para a arguição individual.
- Consequências: Exigirá disciplina constante com os prazos semanais para não travar o desenvolvimento do colega nem disfarçar uma divisão por arquivo.
- Decidido por: Gabriel e Luís Otávio, em 15/09.

## D-09 — Estrutura do Trajeto (Track)
- Data: 07/10/2026
- Decisão: Track como buffer circular de capacidade fixa (padrão de 1024 fixes). Comprimento e velocidade média mantidos por acumuladores.
- Alternativas consideradas: ArrayList com crescimento ilimitado; Deque/LinkedList com descarte manual.
- Motivo: A capacidade 1 exige memória constante e consultas em tempo linear. Com o buffer circular, `addFix`, `getLength` e `getMeanSpeed` são O(1), e `slice` e `getFixes` são O(capacidade). A versão com ArrayList crescia sem limite e não atendia ao critério.
- Consequências: Fixes antigos são descartados ao encher o buffer. O comprimento continua contando a distância dos fixes descartados, mas o `slice` só enxerga o que ainda está guardado. A capacidade padrão pode ser ajustada depois. A sincronização (região crítica) fica para a capacidade 3; até lá, as consultas já devolvem cópias.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-10 — Política para Fixes Inválidos ou Fora de Ordem
- Data: 07/10/2026
- Decisão: O Track rejeita fix nulo e fix com timestamp anterior ao último, lançando InvalidTrackException (fail-fast). Timestamps iguais são aceitos.
- Alternativas consideradas: Ignorar silenciosamente o fix inválido; reordenar os fixes ao inserir.
- Motivo: A reconciliação (capacidade 2) assume sequência cronológica e dt maior ou igual a zero. Ignorar em silêncio esconderia falhas do sensor, e reordenar custaria mais do que O(1) por inserção.
- Consequências: O serviço de aquisição (capacidade 4) deve capturar a exceção sem derrubar a coleta e contar a ocorrência. O reconciliador precisa tratar dt igual a zero.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-11 — Fix com Acurácia de Velocidade e Rumo
- Data: 07/10/2026
- Decisão: Fix passa a guardar `speedAccuracy` (m/s) e `bearing` (graus, em [0, 360)), além da acurácia horizontal. Construtor com 7 parâmetros.
- Alternativas consideradas: Manter só a acurácia horizontal e arbitrar a covariância da velocidade; usar apenas a velocidade escalar, sem rumo.
- Motivo: O critério da capacidade 2 exige covariância montada com a acurácia que o sensor informa, não com valor arbitrado. A acurácia de velocidade é o motivo do minSdk 26 (D-07). O rumo permite decompor a velocidade em componentes leste e norte, mantendo a restrição de reconciliação linear nas medidas.
- Consequências: O FixSource e o leitor de registros precisam preencher os dois campos. O formato GPX não traz a acurácia de velocidade diretamente, então a fonte desses valores nos ensaios reproduzíveis (capacidades 2 e 5) deve ser definida e registrada aqui. O FixTest foi reescrito para o novo construtor.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-12 — Place, Event e GeoMath no Domínio Mínimo
- Data: 07/10/2026
- Decisão: Incluir Place (círculo com centro e raio), Event (tipo, instante, posição e detalhe; tipos GROSS_ERROR, STOP e SPEED_EXCEEDED) e GeoMath com distância pela fórmula de Haversine, todos em Java puro.
- Alternativas consideradas: Deixar Place e Event para semanas posteriores; Place como polígono; distância euclidiana sobre graus.
- Motivo: A proposta declara Fix, Track, Place e Event na capacidade 1, e a ficha aprovada vale como contrato. Haversine sem dependência de Android roda nos testes de unidade na JVM, e a distância euclidiana sobre graus distorce a longitude.
- Consequências: O conjunto de tipos de Event pode mudar com nova entrada neste registro. Place pode ganhar campos (como contagem de visitas) na capacidade 7.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-13 — Estratégia de Testes dos Contratos
- Data: 07/10/2026
- Decisão: Remover ContractsTest e ExampleUnitTest. Os testes passam a ser escritos por capacidade, contra as implementações reais.
- Alternativas consideradas: Manter o ContractsTest falhando como etapa de TDD.
- Motivo: O ContractsTest verificava lambdas criadas dentro do próprio teste, então nunca ficaria verde ao implementar as classes reais, e deixava a integração contínua vermelha na linha principal.
- Consequências: As interfaces FixSource, Reconciler e Agent ficam sem teste próprio até a capacidade correspondente. A bateria de testes de cada capacidade segue o rigor do Anexo D.2.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-14 — Modelo Cinemático da Reconciliação
- Data: 07/10/2026
- Decisão: Restrição de reconciliação pela regra do trapézio, por eixo (leste e norte) e por intervalo: x[k+1] − x[k] − (v[k] + v[k+1])/2 · dt = 0. Variáveis por eixo: posições e componentes da velocidade (velocidade e rumo do Fix decompostos em leste/norte).
- Alternativas consideradas: Restrição só com distância escalar entre fixes (não linear); reconciliar apenas a posição, sem usar a velocidade.
- Motivo: A restrição é linear nas medidas, como o critério da capacidade 2 exige, e usa a velocidade informada pelo sensor, que é mais precisa que a posição.
- Consequências: A regra do trapézio é aproximação, adequada a amostragem de ~1 Hz. A janela precisa de pelo menos 2 fixes. Erros de velocidade só aparecem na restrição quando a posição é precisa em relação a velocidade × dt; isso vai para a seção de limitações do relatório.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-15 — Covariância a partir da Acurácia do Sensor
- Data: 07/10/2026
- Decisão: Covariância diagonal. Desvio da posição por eixo = acurácia horizontal × 0,66 (o Android define a acurácia como raio de 68%). Desvio de cada componente da velocidade = speedAccuracy. Piso de 0,01 para evitar variância nula. Uma razão de otimismo, medida com o aparelho parado, pode multiplicar os desvios.
- Alternativas consideradas: Valor fixo arbitrado para a variância; usar a acurácia diretamente como desvio por eixo.
- Motivo: O critério exige covariância montada com a acurácia que o sensor informa. O fator 0,66 vem do raio de 68% de um erro 2D isotrópico.
- Consequências: Usar speedAccuracy como desvio por componente é aproximação. Erros entre eixos e entre fixes são tratados como independentes. A razão de otimismo vem do NoiseCharacterizer (percentil 68 do erro observado dividido pela acurácia declarada).
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-16 — Detecção de Erro Grosseiro
- Data: 07/10/2026
- Decisão: Resíduo normalizado z = r / sqrt((A V Aᵀ)ᵢᵢ) com limiar 3,5. Ao disparar, identifica o fix culpado testando a remoção de cada um e escolhendo o que mais reduz o qui-quadrado total. Repete até passar no teste, com no máximo 3 remoções por janela e mínimo de 3 fixes restantes.
- Alternativas consideradas: Limiar 3,0; teste global de qui-quadrado sem identificar o fix; identificar o fix pelos resíduos vizinhos.
- Motivo: Em simulação com semente fixa (200 janelas limpas de 30 fixes), o limiar 3,0 gerou alarme falso em ~17% das janelas, e o 3,5 em ~2%, detectando em 100% um salto de 40 m. A remoção com qui-quadrado funciona igual para fixes do meio e das pontas.
- Consequências: Com sensor otimista o teste dispara em fixes bons; a razão de otimismo deve ser calibrada antes. O limiar será revisto na tabela de sensibilidade da capacidade 5, com dados reais.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-17 — Contrato Reconciler com Resíduo
- Data: 07/10/2026
- Decisão: A interface Reconciler ganha o método residual(y, a), que devolve A·y. A implementação é WeightedLeastSquaresReconciler, que também expõe a covariância do resíduo e o qui-quadrado.
- Alternativas consideradas: Calcular o resíduo fora da interface; criar uma interface separada.
- Motivo: Resíduo antes e depois é a evidência central da capacidade 2, e o detector depende dele.
- Consequências: Qualquer nova implementação de Reconciler deve implementar os dois métodos.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-18 — Projeção Local Leste/Norte
- Data: 07/10/2026
- Decisão: Projeção equiretangular em torno do primeiro fix da janela (GeoMath.eastMeters, northMeters e as inversas). Haversine continua para distâncias.
- Alternativas consideradas: Reconciliar em graus; projeção UTM.
- Motivo: Para janelas de poucas centenas de metros a diferença para o Haversine fica abaixo de 0,1 m, e a implementação é simples e testável na JVM.
- Consequências: Não vale para janelas muito extensas ou perto dos polos.
- Decidido por: Gabriel e Luís Otávio, em 07/10.

## D-19 — Leitor de Registros: CSV do GPSLogger
- Data: 11/10/2026
- Decisão: O leitor de registros lê o CSV do GPSLogger (GpsLoggerCsvReader), pelo nome das colunas, e não o GPX. Só entram pontos do provedor "gps"; rumo ou velocidade ausentes viram 0; linhas inválidas ou fora de ordem são descartadas e contadas.
- Alternativas consideradas: Ler o GPX; gravar os trajetos só com o app próprio.
- Motivo: O GPX do GPSLogger não traz acurácia, velocidade nem rumo, e o CSV traz. O Android não informa rumo com o aparelho parado.
- Consequências: O CSV não traz a acurácia de velocidade (ver D-20). A troca do GpxReader do Anexo D por este leitor é permitida desde que registrada.
- Decidido por: Gabriel e Luís Otávio, em 11/10.

## D-20 — Acurácia de Velocidade Estimada
- Data: 11/10/2026
- Decisão: Acurácia de velocidade (speedAccuracy) = desvio-padrão das diferenças de velocidade entre fixes consecutivos nas caminhadas, dividido por raiz de 2 (0,114 m/s).
- Alternativas consideradas: Calibrar com o aparelho parado; valor arbitrado; usar só o app próprio.
- Motivo: Parado, a velocidade vem sempre 0, então a calibração daria zero. A estimativa vem dos dados, e não de um valor arbitrado.
- Consequências: É um limite superior, porque a velocidade verdadeira também varia. Nas janelas gravadas pelo AcquisitionService (capacidade 4), a acurácia lida direto do sensor substitui esta estimativa.
- Decidido por: Gabriel e Luís Otávio, em 11/10.

## D-21 — Razão de Otimismo Medida em Sessão Parada
- Data: 11/10/2026
- Decisão: Razão de otimismo da posição = raio de 68% observado / acurácia declarada média, medida com o aparelho parado ao ar livre (9,5 min, 291 leituras): 0,99. É usada como fator no desvio da posição.
- Alternativas consideradas: Sessão de 1 minuto; assumir razão 1,0 sem medir.
- Motivo: Uma sessão de 1 minuto subestima o erro, porque o erro do GPS varia devagar (autocorrelação 0,99 entre pontos seguidos).
- Consequências: Vale para o ambiente da sessão; em outro ambiente deve ser remedida. Nas caminhadas o qui² por grau de liberdade ficou abaixo de 1 (mediana 0,39), indicando modelo conservador, discutido na seção de limitações do relatório.
- Decidido por: Gabriel e Luís Otávio, em 11/10.

## D-22 — Dados Reais, Taxa de Amostragem e Anonimização
- Data: 11/10/2026
- Decisão: Dados reais em src/test/resources/data: uma sessão parada de ~9,5 min e três caminhadas de ~6 min, com um ponto a cada ~2 s. As evidências usam janelas de 30 fixes. Os arquivos versionados têm a longitude deslocada por constante e horário relativo.
- Alternativas consideradas: Versionar os arquivos originais; intervalo de 1 s.
- Motivo: Com "Manter o GPS entre conexões" ligado, o aparelho entrega um ponto a cada 2 s (sem isso, a cada 8 s); 1 s não foi obtido. O repositório é público e o rastro de deslocamento é dado pessoal sensível (LGPD).
- Consequências: O intervalo de 2 s entra como limitação no relatório. O teste de 30 minutos e a aquisição a 1 Hz ficam para o AcquisitionService (capacidade 4).
  - Decidido por: Gabriel e Luís Otávio, em 11/10.

## D-23 — Primitiva de Exclusão Mútua do Buffer Compartilhado
- Data: 13/10/2026
- Decisão: CircularTrackBuffer protege o Track com um ReentrantLock (lock/unlock em try/finally). Uma única thread escreve (aquisição); várias leem (interface e agente). Toda consulta devolve cópia, e stats() lê todos os contadores sob o mesmo lock.
- Alternativas consideradas: synchronized; ReentrantReadWriteLock; CopyOnWriteArrayList; buffer sem lock (lock-free).
- Motivo: A taxa de escrita é baixa (1 Hz) e as seções críticas são curtas (add é O(1); a cópia é O(capacidade), com 1024 fixes no máximo). O ReadWriteLock acrescentaria complexidade sem ganho nessa escala. O CopyOnWriteArrayList copiaria tudo a cada escrita. A versão sem lock é incorreta (D-24 mostra isso com dados).
- Consequências: O Track nunca deve ser compartilhado diretamente entre threads. O escritor pode esperar o tempo de uma cópia feita por um leitor; esse bloqueio máximo deve ser medido na capacidade 6.
- Decidido por: Gabriel e Luís Otávio, em 13/10.

## D-24 — Método do Teste de Corrida
- Data: 13/10/2026
- Decisão: Teste de corrida com 1 escritor e 4 leitores concorrentes, buffer de 64 fixes e 30.000 escritas, executado 10 vezes e registrado uma a uma. As leituras são verificadas contra invariantes conhecidas (cópia contígua, contadores coerentes, contadores monotônicos). O mesmo teste roda também numa versão sem lock, que deve ser flagrada.
- Alternativas consideradas: Vários escritores; teste de uma execução só; testar apenas a versão com lock.
- Motivo: O escritor é único por projeto, então a corrida relevante é escrita contra leituras. Rodar o teste na versão sem lock mostra que ele detecta o defeito, e um teste que nunca falha não prova nada. O escritor cede a vez periodicamente para garantir a intercalação mesmo em máquina de poucos núcleos.
- Consequências: O teste não prova ausência de corrida em geral; só que, nessas condições, 10 execuções não encontraram violação, enquanto a versão sem lock foi flagrada em todas. Vale como limitação no relatório.
- Decidido por: Gabriel e Luís Otávio, em 13/10.

## D-25 — Estrutura da Aquisição em Tempo Real
- Data: 13/10/2026
- Decisão: O callback do GPS (HandlerThread) converte cada Location em Fix e o põe numa fila. Uma tarefa periódica de 1 s, agendada com scheduleAtFixedRate numa thread própria, esvazia a fila, entrega ao CircularTrackBuffer e mede o intervalo entre ciclos e o tempo de cada ciclo. É a única thread que escreve no buffer. A fonte de localização é o LocationManager da plataforma.
- Alternativas consideradas: Escrever no buffer direto no callback; FusedLocationProviderClient (Google Play Services); scheduleWithFixedDelay.
- Motivo: Uma tarefa periódica de fato, com período e prazo, é o que a análise de escalonabilidade (capacidade 6) exige, e mantém o escritor único (D-23). A fila impede perder fixes entre ciclos. A API da plataforma evita dependência de serviço externo. scheduleAtFixedRate mantém o período fixo.
- Consequências: O GPS pode entregar a cada 1 a 2 s (o aparelho entregou a cada 2 s com o GPSLogger), então alguns ciclos não têm fix novo; isso é contado. A tarefa nunca propaga exceção, porque o executor cancelaria a tarefa periódica em silêncio. Fixes fora de ordem são descartados e contados (D-10).
- Decidido por: Gabriel e Luís Otávio, em 13/10.

## D-26 — Serviço em Primeiro Plano, Permissões e Energia
- Data: 13/10/2026
- Decisão: Serviço em primeiro plano do tipo location, com wake lock parcial (limite de 3 h), iniciado a partir da tela visível, com START_NOT_STICKY. Permissões na ordem: localização precisa (fine e coarse juntas), notificações (Android 13+), serviço. Não se pede ACCESS_BACKGROUND_LOCATION.
- Alternativas consideradas: Pedir localização em segundo plano; serviço sem wake lock; START_STICKY.
- Motivo: Um serviço do tipo location iniciado com a tela visível continua com acesso à localização com a tela bloqueada, e a permissão em segundo plano exige o usuário ir às configurações. O wake lock mantém a CPU ligada para o período fixo. Pedir fine e coarse juntas é exigência a partir do Android 12.
- Consequências: Se o teste de 30 minutos falhar em algum fabricante, o primeiro ajuste é a otimização de bateria e o segundo, adicionar a permissão em segundo plano. O wake lock consome bateria (medida na capacidade 6).
- Decidido por: Gabriel e Luís Otávio, em 13/10.

## D-27 — Registro de Aquisição sem Coordenadas
- Data: 13/10/2026
- Decisão: O registro dos ciclos (um CSV por sessão, uma linha por ciclo) tem número do ciclo, hora, intervalo, tempo do ciclo, fixes novos, descartados, acurácias, tamanho do buffer e total, mas nenhuma coordenada. Fica no armazenamento externo do app.
- Alternativas consideradas: Gravar latitude e longitude no registro; registrar só na tela.
- Motivo: O registro só precisa provar continuidade e medir jitter. Coordenadas em claro no disco violam o requisito de segurança e privacidade (a persistência cifrada é da capacidade 9).
- Consequências: O registro não serve como base de dados de trajetos. Os trajetos para a capacidade 7 virão da persistência cifrada ou do GPSLogger. As acurácias de cada ciclo documentam a incerteza informada pelo sensor.
- Decidido por: Gabriel e Luís Otávio, em 13/10.

## D-28 — Injeção de Falhas Determinística
- Data: 19/10/2026
- Decisão: FaultInjector aplica, nesta ordem, perda, ruído gaussiano (posição e velocidade) e saltos de posição. Cada tipo usa sua própria sequência pseudoaleatória derivada da semente (java.util.Random). Os saltos caem em fixes sorteados, com margem de 3 fixes nas pontas e espaçamento mínimo de 5. O primeiro e o último fix nunca são descartados pela perda.
- Alternativas consideradas: Uma única sequência aleatória para todas as falhas; falhas em posições fixas.
- Motivo: Com sequências separadas, ligar ou desligar um tipo de falha não muda o que os outros sorteiam, e a mesma semente reproduz o mesmo ensaio em qualquer máquina. Os saltos sorteados evitam resultado dependente de um índice escolhido a dedo.
- Consequências: Registro curto demais para os saltos pedidos lança exceção. Os índices dos saltos valem para a lista já degradada. O teste verifica que a mesma semente dá resultado idêntico.
- Decidido por: Gabriel e Luís Otávio, em 19/10.

## D-29 — Método da Tabela de Sensibilidade
- Data: 19/10/2026
- Decisão: A sensibilidade é medida sobre as 17 janelas disjuntas de 30 fixes dos três trajetos reais, com 6 sementes por janela (semente da tentativa k = 20261019 + k). "Detectado" significa que o fix com salto está entre os removidos; "alarme falso" é a remoção de qualquer outro fix. Varia-se um tipo de degradação por vez.
- Alternativas consideradas: Dados sintéticos; uma só semente; variar vários tipos de falha ao mesmo tempo.
- Motivo: Dados reais mostram o comportamento no limite real do sensor. Variar um tipo por vez isola o efeito, e a semente declarada torna a tabela reproduzível.
- Consequências: Com 102 tentativas por linha, as taxas têm resolução de cerca de 1 a 5 pontos percentuais. A tabela vale para o limiar 3,5 e a calibração de acurácia atual (D-16, D-21). O detector não enxerga ruído de velocidade, e isso entra nas limitações.
- Decidido por: Gabriel e Luís Otávio, em 19/10.

## D-30 — Ensaio Reprodutível no Aplicativo
- Data: 19/10/2026
- Decisão: Uma tela de ensaio reproduz de forma acelerada um registro real anonimizado (res/raw), com semente fixa 20261019, janelas de 30 fixes e quatro falhas pré-definidas. Mostra resíduo antes e depois, qui² e detecção por janela. A lógica fica em ReplayEngine, sem Android, e é a mesma usada nos testes.
- Alternativas consideradas: Só testes de unidade sem tela; ensaio com parâmetros livres digitados na hora.
- Motivo: A demonstração da AV1 exige reprodução acelerada com injeção de falha e números na tela. Falhas pré-definidas e semente fixa tornam a demonstração repetível diante da turma.
- Consequências: O registro embutido é o da caminhada gravada com o GPSLogger, com longitude deslocada e horário relativo (D-22). A pausa entre janelas na tela é só visual.
- Decidido por: Gabriel e Luís Otávio, em 19/10.

## D-31 — Instrumentação das Tarefas
- Data: 18/11/2026
- Decisão: Profiler registra o tempo de cada execução de tarefa e guarda as últimas 2048 amostras por tarefa; contagem, média, desvio (método de Welford), mínimo e máximo valem para todas as amostras, e os percentis valem para a janela. O Ci de projeto é o máximo medido.
- Alternativas consideradas: Guardar todas as amostras; usar a mediana como Ci.
- Motivo: Memória constante, como o resto do sistema. O máximo é conservador, e a análise de escalonabilidade precisa do pior caso, não do típico.
- Consequências: Os percentis só enxergam as últimas 2048 execuções. O Ci máximo pode ser inflado por um evento raro, o que deixa a conclusão de escalonabilidade pessimista.
- Decidido por: Gabriel e Luís Otávio, em 18/11.

## D-32 — Análise de Escalonabilidade
- Data: 18/11/2026
- Decisão: Prioridade fixa com atribuição Rate Monotonic (período menor, prioridade maior; empate pela ordem de declaração). Tempo de resposta por iteração (Burns e Wellings), com bloqueio B e jitter J, e prazo igual ao período. B é o maior tempo medido com o lock do buffer tomado. O teste de utilização de Liu e Layland é reportado, mas tratado como suficiente, não necessário.
- Alternativas consideradas: Só o teste de utilização; análise por Earliest Deadline First.
- Motivo: O teste de utilização é pessimista e pode reprovar conjuntos escalonáveis; o tempo de resposta usa os Ci medidos. A disciplina e o roteiro pedem prioridade fixa.
- Consequências: A tela do app roda na thread principal e é tratada, de forma conservadora, como tarefa periódica de menor prioridade que compete pela CPU. O analisador exige prazo menor ou igual ao período.
- Decidido por: Gabriel e Luís Otávio, em 18/11.

## D-33 — Ensaio de Prazo sob Carga
- Data: 18/11/2026
- Decisão: A mesma tarefa periódica de aquisição roda numa JVM com tantas threads de carga quantos forem os processadores (no mínimo 2), com período e prazo de 100 ms por 60 ciclos, depois de um aquecimento descartado. Resposta = fim da execução menos a liberação prevista; prazo perdido = resposta maior que o período.
- Alternativas consideradas: Medir só no aparelho; período de 1 s.
- Motivo: Reproduzível por qualquer integrante com o Gradle, e o período menor dá mais ciclos em poucos segundos.
- Consequências: Uma JVM de uso geral não dá garantia de tempo real, então o resultado vale como evidência de folga sob carga, não como prova de tempo real rígido. Os números do aparelho vêm da tela Desempenho e do registro de 30 minutos.
- Decidido por: Gabriel e Luís Otávio, em 18/11.

## D-34 — Agente como Código e Motor Substituível
- Data: 22/11/2026
- Decisão: O agente (AgentLoop) é código nosso: percebe (AgentContext), decide (motor atrás da interface InferenceEngine), valida (OutputValidator), age (ToolRegistry) e reconfigura a camada 1. O RuleEngine determinístico é obrigatório e é o recuo seguro; o motor com modelo é opcional. Ambos devolvem texto que passa pelo mesmo validador.
- Alternativas consideradas: Deixar o modelo executar ações diretamente; agente embutido no motor.
- Motivo: Um modelo compacto erra o formato, então a validação e o recuo têm de ser nossos. O sistema precisa continuar funcionando sem o modelo (degradação graciosa).
- Consequências: O modelo só influencia o sistema por ferramentas do catálogo. Trocar ou remover o motor não exige mudar o agente.
- Decidido por: Gabriel e Luís Otávio, em 22/11.

## D-35 — Catálogo de Ferramentas e Validação de Saída
- Data: 22/11/2026
- Decisão: Cinco ferramentas com esquema (emitir_alerta, ajustar_limiar, ajustar_periodo_amostragem, declarar_evidencia_insuficiente, nenhuma_acao). A saída do motor é lida extraindo o trecho entre a primeira chave de abertura e a última de fechamento, e rejeitada se o JSON for malformado, tiver campo não previsto, ferramenta desconhecida, ou argumento ausente, a mais, de tipo errado ou fora da faixa. O JSON é lido por um leitor próprio (MiniJson).
- Alternativas consideradas: org.json (como sugerido na decisão D-05); biblioteca baseada em reflexão.
- Motivo: Um leitor próprio e mínimo roda igual na JVM dos testes e no Android, sem acrescentar dependência ao teste.
- Consequências: Os argumentos fora da faixa são recusados e nunca aplicados. Isso altera a escolha da D-05 para a chamada de ferramenta, e fica registrado aqui.
- Decidido por: Gabriel e Luís Otávio, em 22/11.

## D-36 — Abstenção e Corroboração
- Data: 22/11/2026
- Decisão: O RuleEngine tem quatro saídas. Abstém-se com janela curta, silêncio do GPS ou acurácia muito ruim, e com erro grosseiro de evidência fraca (z abaixo de 1,3 vezes o limiar). O agente converte em abstenção qualquer alerta de erro grosseiro que o detector não confirmou. A abstenção é por limiar, não por predição conforme.
- Alternativas consideradas: Alertar sempre que o detector remover um fix; abstenção calibrada por predição conforme (Angelopoulos e Bates).
- Motivo: Para dado de localização, a resposta certa à dúvida é abster-se, não alertar com evidência fraca. A predição conforme dá garantia de cobertura, mas está fora do escopo da disciplina.
- Consequências: O relatório deve dizer que é abstenção por limiar, uma aproximação. Saltos de 15 a 20 m, com evidência fraca, levam à abstenção.
- Decidido por: Gabriel e Luís Otávio, em 22/11.

## D-37 — Orçamento de Latência e Limite do Cancelamento
- Data: 22/11/2026
- Decisão: O motor principal tem 500 ms por decisão, numa thread própria. Se estourar, a decisão sai do RuleEngine. Enquanto uma chamada anterior ainda executa, o motor é tratado como ocupado e não é chamado de novo.
- Alternativas consideradas: Cancelar a inferência; esperar sem limite.
- Motivo: Future.cancel não interrompe uma chamada nativa em execução, então não dá para garantir o cancelamento. Marcar o motor como ocupado evita empilhar chamadas.
- Consequências: A inferência que estourou continua gastando CPU até terminar. Esse é o limite reconhecido no relatório.
- Decidido por: Gabriel e Luís Otávio, em 22/11.

## D-38 — Cifra em Repouso e Chave
- Data: 24/11/2026
- Decisão: AES-256-GCM, com o IV gerado pela própria cifra a cada cifragem (12 bytes) e tag de 128 bits, formato [tamanho do IV][IV][cifrado + tag]. A chave fica no Android Keystore. Cada campo sensível leva um AAD com tipo, instante e nome do campo.
- Alternativas consideradas: Biblioteca que cifra o banco inteiro; IV derivado de contador; chave guardada em arquivo.
- Motivo: A rubrica avalia a nossa implementação de AES-GCM (D-04). O IV aleatório é exigido pelo Keystore e evita a reutilização de IV, que destrói o GCM. O AAD impede trocar blobs entre linhas ou colunas.
- Consequências: Perder a chave (desinstalar o app) torna os dados ilegíveis, por projeto. Com IV de 96 bits aleatório, o risco de colisão é desprezível para o volume de eventos.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-39 — O que Fica em Claro
- Data: 24/11/2026
- Decisão: Tipo e instante do evento ficam em claro; latitude, longitude e detalhe, cifrados. O registro de aquisição não grava coordenadas.
- Alternativas consideradas: Cifrar tudo; guardar a posição em claro.
- Motivo: Tipo e instante permitem listar e ordenar sem decifrar. A posição é o dado sensível.
- Consequências: Quem tem o banco vê que houve eventos e quando, não onde. Declarado no modelo de ameaça.
- Decidido por: Gabriel e Luís Otávio, em 24/11.
## D-40 — Malha Térmica
- Data: 24/11/2026
- Decisão: Quatro níveis pela temperatura do aparelho (normal, 38 °C, 42 °C, 45 °C), com histerese de 2 °C. Cada nível impõe um período mínimo (1000, 2000, 5000 ms); no crítico a aquisição é pausada. O período efetivo é o maior entre o pedido do agente e o mínimo térmico.
- Alternativas consideradas: Controle proporcional contínuo; limite único sem histerese.
- Motivo: Níveis discretos são auditáveis e a histerese impede oscilar na fronteira (testado: 100 leituras em torno de 38 °C geram uma só mudança).
- Consequências: Os limites são valores de projeto, não calibrados por aparelho. A temperatura vem da bateria.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-41 — Frota: Hub, Transporte e Fusão
- Data: 24/11/2026
- Decisão: Um nó é o hub (escuta); os demais iniciam as trocas, assim só o hub precisa ser alcançável. Transporte: HTTP mínimo sobre socket, corpo cifrado com AES-GCM e chave derivada de uma senha de pareamento (PBKDF2, 100 mil iterações). Deriva de relógio no formato NTP (menor atraso entre as rodadas). Fusão por janela temporal de 5 s e tolerância de 2 células de posição, sem tolerância bizantina.
- Alternativas consideradas: Descoberta por multicast; servidor em todos os nós; fusão por consenso 3f+1.
- Motivo: Funciona com um emulador (que não aceita conexões de fora), é simples de testar e atende ao critério. O consenso bizantino está fora do escopo (Figura 15).
- Consequências: Um nó pareado pode forjar observações. O hub é ponto único de falha e referência de relógio.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-42 — Permissão de Rede e Limite à Rede Local
- Data: 24/11/2026
- Decisão: O aplicativo passa a declarar INTERNET, exigida por sockets. O cliente da frota só conecta a endereços da rede local (127/8, 10/8, 172.16/12, 192.168/16, 169.254/16) e recusa nomes de host. Os quadros levam a posição quantizada em células de ~110 m.
- Alternativas consideradas: Não ter a frota; permitir qualquer endereço.
- Motivo: A capacidade 9 exige cooperação entre nós. A restrição à rede local e a minimização mantêm a garantia de que nenhum dado pessoal sai da rede local.
- Consequências: O argumento "o manifesto não declara internet" deixa de valer; vale a inspeção de tráfego e a busca no código.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-43 — Malha térmica dentro do serviço
- Data: 24/11/2026
- Decisão: o AcquisitionService lê a temperatura da bateria (BatteryManager.EXTRA_TEMPERATURE, décimos de °C) a cada 10 s numa thread própria e passa ao ThermalMonitor. O período efetivo é o maior entre o pedido (agente/tela) e o mínimo do nível (38/42/45 °C → 2000/5000 ms/pausa, histerese de 2 °C). Quando muda, o serviço cancela a tarefa, refaz o requestLocationUpdates e reagenda. Em nível crítico, GPS e tarefa ficam parados até esfriar.
- Motivo: a temperatura é a grandeza física que fecha a malha; ler a cada 10 s custa pouco e a térmica varia devagar. Histerese evita oscilar na fronteira.
- Alternativas: ler a temperatura da CPU (exige APIs/permissões instáveis entre fabricantes); reagir no ciclo de 1 s (custo sem ganho).
- Limite conhecido: é a temperatura da bateria, não da CPU; no emulador é simulada com dumpsys battery. A lógica de decisão é Java puro, testada em JVM; a integração foi verificada só por compilação/execução no Android.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-44 — Telas de segurança e frota finas, lógica em classes puras
- Data: 24/11/2026
- Decisão: SecurityActivity e FleetActivity só ligam botões a classes testadas (SecurityDemo, FleetReport, HostPort, FleetNode). Keystore, SQLite e sockets rodam em ExecutorService, nunca na thread de interface. O banco events.db fica fora do backup, pois a chave do Keystore não é copiada e o arquivo restaurado seria ilegível.
- Motivo: o que importa para a nota (cifra, adulteração detectada, fusão com correção de relógio) fica coberto por testes de JVM; a tela só exibe.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-45 — Permissão INTERNET e política de rede
- Data: 24/11/2026
- Decisão: INTERNET entra no manifesto porque a frota usa sockets. O argumento de privacidade passa a ser: apenas o pacote fleet abre sockets; NodeClient recusa qualquer endereço fora de 127/8, 10/8, 172.16/12, 192.168/16 e 169.254/16; o tráfego é cifrado com AES-256-GCM (chave PBKDF2 100 mil iterações da senha de pareamento); não há serviço em nuvem.
- Motivo: a permissão sozinha não impede envio para a internet; a barreira real é a lista de endereços aplicada no cliente e a inspeção do tráfego.
- Demonstração: emuladores com adb forward tcp:9000 tcp:8080; o deslocamento de relógio digitado na tela é simulado (rotulado como tal), pois emuladores compartilham o relógio do PC.
- Decidido por: Gabriel e Luís Otávio, em 24/11.

## D-46 — Aprendizado online de lugares sob memória constante
- Data: 28/11/2026
- Decisão: parada = permanência de pelo menos 120 s a até 40 m da âncora (dois fixes distantes seguidos encerram; um salto isolado é ignorado). Lugar = parada a até 75 m de um lugar conhecido; memória de 16 lugares com centro (média móvel), visitas, tempo, dias distintos; cheia, substitui o menos visitado. Previsão do próximo lugar por contadores de transição [período do dia x origem x destino] = 4 x 16 x 16 inteiros, com recuo para todos os períodos e abstenção abaixo de 2 observações.
- Motivo: nenhuma estrutura cresce com os dados (critério de memória constante); a abstenção evita chute com pouca evidência.
- Alternativas: guardar o histórico de paradas e recalcular (viola memória constante); cadeia de Markov de ordem 2 (precisa de muito mais dados do que temos).
- Decidido por: Gabriel e Luís Otávio, em 28/11.

## D-47 — Validação em dados retidos e ajuste da data de congelamento
- Data: 28/11/2026
- Decisão: o modelo é treinado, congelado e só então pontuado no dia retido; paradas em lugar desconhecido contam como erro (destino desconhecido). Retidos = 30% dos dias mais recentes (mínimo 1), como na proposta. Reportam-se três esquemas: retido, sequencial (só passado) e um dia de fora (declarado como usando dias futuros no treino). Métrica: acerto quando prevê, cobertura e acerto contando abstenção como erro, ao lado de uma base (lugar mais visitado).
- Ajuste em relação à PROPOSAL: a data de congelamento prevista (20/10/2026) passou antes de haver dados suficientes; o congelamento passa a ser em (25/11/2026), antes de olhar qualquer resultado nos dias retidos. A lista de dias de treino e retidos é commitada nessa data.
- Limitação: amostra pequena (poucos dias), então a métrica tem incerteza grande; isso é dito no relatório.
- Decidido por: Gabriel e Luís Otávio, em 28/11.

## D-48 — Dados reais fora do repositório
- Data: 28/11/2026
- Decisão: os CSVs do GPSLogger ficam em dados_gpslogger/ (no .gitignore). A evidência usa só identificadores de lugar, sem coordenadas. No emulador os CSVs entram com adb push na pasta de arquivos do app.
- Motivo: localização pessoal em repositório público; LGPD citada na própria PROPOSAL.
- Decidido por: Gabriel e Luís Otávio, em 28/11.

## D-49 — Padrão recorrente por rota (corredor) e previsão de posição
- Data: 04/12/2026
- Decisão: com os dados disponíveis, o padrão recorrente é a rota: quatro caminhadas (9/10, 10/10 x2, 25/11) percorrem o mesmo corredor de ~0,5 km, nos dois sentidos, com 87% a 100% de sobreposição em células de 15 m. O modelo aprende, online, para onde o deslocamento segue: contexto = célula atual + célula anterior distinta (direção), destino a 30 s, tabela fixa de 1024 contextos x 3 destinos. Previsão só com pelo menos 2 observações; senão, abstenção.
- Validação: treino nos dias mais antigos, modelo congelado, teste no dia retido mais recente (25/11). Métrica: erro em metros da posição prevista, contra duas bases físicas nas mesmas amostras: velocidade constante dos últimos ~5 s e permanecer parado.
- Motivo: a previsão de lugares exige paradas longas repetidas em vários dias, que não foram gravadas (só 3 paradas de 2 min ou mais em 6 dias); a rota já se repete nos dados. Os dois modelos foram mantidos: lugares (com demonstração sintética rotulada) e rota (com dados reais).
- Limitação: o dia retido é uma caminhada; as previsões dentro dela são correlacionadas, e há poucos dias de treino. A vantagem sobre a velocidade constante aparece em 30 e 45 s; em 20 s os dois empatam. O dia de veículo em outra cidade (27/11) gera abstenção total, como esperado.
- Decidido por: Gabriel e Luís Otávio, em 04/12.

## D-50 — As quatro métricas do ensaio cego
- Data: 04/12/2026
- Decisão: Acurácia entre as decisões tomadas, taxa de abstenção, taxa de saída inválida do motor principal e latência da decisão (mediana e p95), iguais para os dois motores. Recall de salto e falso alarme aparecem como detalhe da acurácia.
- Alternativas consideradas: F1 ou acurácia contando abstenção como erro; custo de energia por decisão.
- Motivo: A abstenção é uma saída legítima do agente (capacidade 8); contá-la como erro esconderia a diferença entre "errou" e "recusou decidir". Separar acurácia de abstenção é a forma padrão de avaliar um classificador com opção de rejeição. A saída inválida e a latência são o que muda quando se troca o motor; as duas primeiras são o que o usuário sente.
- Consequências: A acurácia, sozinha, pode subir se o motor se abstiver mais; por isso as duas são sempre lidas juntas. A latência medida no computador não vale para o aparelho.
- Decidido por: Gabriel e Luís Otávio, em 04/12.

## D-51 — Protocolo do ensaio cego
- Data: 04/12/2026
- Decisão: Avaliar só em dias retidos (a regra de 30% da capacidade 7), com os limiares do RuleEngine congelados antes. Verdade de terreno separada do contexto que o motor recebe, ordem dos ensaios embaralhada por semente, motores sob rótulos anônimos sorteados e revelados após a pontuação, mais um controle negativo (motor que nunca age).
- Alternativas consideradas: Validação cruzada sobre todos os dias; avaliar nas caminhadas de desenvolvimento.
- Motivo: Os limiares foram ajustados nas caminhadas de outubro, então só dados que nenhum ajuste viu são cegos. O controle negativo prova que o protocolo distingue um motor ruim de um bom.
- Consequências: Os dias retidos têm poucos fixes (janelas com passo 15, 50% de sobreposição), então os ensaios vizinhos não são independentes e o intervalo de confiança real é maior que o número sugere. Janelas "sem falha" são reais e podem ter erro natural, que conta como falso alarme. Sem a pasta dados_gpslogger/, o teste roda nas caminhadas de desenvolvimento e marca a evidência como NÃO CEGA.
- Decidido por: Gabriel e Luís Otávio, em 04/12.

## D-52 — Experimento de Amdahl
- Data: 04/12/2026
- Decisão: Carga = ciclo do agente (reconciliação da janela + decisão) sobre janelas independentes; p = 1, 2, 4 e 8 fios; cinco repetições por configuração depois de aquecimento; speedup com média e desvio; fração paralelizável estimada por Karp-Flatt no maior p que não passa do número de núcleos.
- Alternativas consideradas: Medir só o RuleEngine (rápido demais para ter fração serial mensurável); simular o prefill de um modelo.
- Motivo: É a única carga real e disponível. Simular o prefill seria inventar o resultado.
- Consequências: Mede o pipeline atual, não a inferência de um modelo. O prefill, que o enunciado aponta como a principal fração serial da inferência, só poderá ser medido com um modelo real, pelo mesmo arcabouço (AmdahlExperiment.Workload). Os números dependem do computador (núcleos visíveis, carga de fundo) e variam entre execuções; por isso se reporta o desvio.
- Decidido por: Gabriel e Luís Otávio, em 04/12.

## D-53 — Nível TRL declarado
- Data: 04/12/2026
- Decisão: TRL 4, com o 5 parcialmente atendido. Justificativa nível a nível em docs/TRL.md.
- Alternativas consideradas: Declarar TRL 5.
- Motivo: O modelo é simulado, a frota só rodou em emulador e o evento térmico foi provocado por comando. Declarar 5 contaria como validado o que não foi.
- Consequências: A resposta à pergunta "o modelo agregou alguma coisa?" é "não medido": o ensaio cego mede o arcabouço (validador, recuo, métricas). O que fecha o TRL 5 está listado em docs/TRL.md.
- Decidido por: Gabriel e Luís Otávio, em 04/12.