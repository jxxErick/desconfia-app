# Desconfia — Plano de tarefas

> **Versão:** 0.1 · **Data:** 01/12/2026
> **Base:** [01-requirements.md](01-requirements.md) · [02-design.md](02-design.md) · [04-code-standards.md](04-code-standards.md)
>
> Legenda: `[ ]` a fazer · `[~]` em andamento · `[x]` feito · **(RFxx)** = requisito atendido
> Cada marco termina com algo **usável**. Um commit por passo, **direto na `master`** (decisão do Erick em 01/12/2026), com push a cada commit.
> **MVP = Marcos 0–4:** a mãe já compartilha uma mensagem do WhatsApp, vê o veredito e o Erick responde.
> O **Marco 1** vem cedo de propósito: o raio-X de boleto e Pix é o coração determinístico e o que mais exercita testes.

---

## Marco 0 — Fundação
*Pronto quando:* `docker compose up -d` sobe o Desconfia vazio na porta 8050, com login, e `mvn verify` roda os testes de arquitetura.

- [x] **T0.1** Repo **público** `desconfia-app` (decisão do Erick em 01/12/2026), `.gitignore` cobrindo `.env`, backups, uploads e chaves, `README.md`, commits direto na `master`
- [x] **T0.2** Backend Spring Boot 4.2 (Web, Validation, Data JPA, Flyway, Security, Actuator) + Spring Modulith 2.2, pacote `br.dev.erick.scamradar`, código em Java 21 (o JDK local é o 23) rodando no JRE 25 da imagem, threads virtuais ligadas
- [x] **T0.3** Esqueleto dos 12 módulos (`package-info.java` com `@ApplicationModule`, `@NamedInterface("spi")` no `analysis/spi`, `@NullMarked`), `ModularityTest` com `verify()` e `Documenter` gerando os diagramas em `docs/modules/`
- [x] **T0.4** ArchUnit: controller não acessa repository; sem ciclos; `payment` e `analysis.spi` sem Spring/JPA; sufixos `*Controller`, `*Repository`, `*Detector`; entidades em `model`; injeção só por construtor; sem `System.out`
- [x] **T0.5** Qualidade: Spotless (palantir-java-format) e JaCoCo com metas; (S) Error Prone + NullAway se compilar limpo com Java 25
- [x] **T0.6** `shared/`: Problem Details em pt-BR, `TextNormalizer` (sem acento e caixa), `Clock` injetável, `FileStore` (volume `/data`), `SafeHttpClient` (anti-SSRF) com testes
- [x] **T0.7** `identity/`: setup do guardião no 1º acesso, login, logout, CSRF, remember-me, limite de tentativas **(RF31 parte)**
- [x] **T0.8** Front Angular 22.3 (standalone, zoneless, Material 3, Atkinson Hyperlegible, claro/escuro), shell responsivo (sidebar no PC, barra inferior no celular), login, tela "Analisar" vazia
- [x] **T0.9** Dockerfiles, `docker-compose.yml` (`name: scam-radar`, porta 8050), nginx (SSE sem buffer, CSP), `.env.example`, serviço `backup` **(RF45)**
- [x] **T0.10** CI no GitHub Actions: `mvn -B verify` + `npm test` + `ng build`

## Marco 1 — Raio-X de boleto e Pix
*Pronto quando:* colo uma linha digitável ou um Pix copia e cola e vejo banco, valor, vencimento, recebedor e DVs; mudar um dígito vira alerta vermelho.

- [x] **T1.1** `payment/model`: `BankSlipLine` (47) ↔ `Barcode` (44), `CheckDigits` (módulos 10 e 11), `DueDateFactor` (virada de 22/02/2025), valores em `BigDecimal`, testes com linhas conferidas à mão **(RF15)**
- [x] **T1.2** Concessionária/tributo (48): segmento, identificador de valor (módulo 10 × 11), DV por bloco **(RF16)**
- [x] **T1.3** `BankService`: carga do `ParticipantesSTR.csv` do BCB (cópia no classpath + atualização semanal pelo `BankListUpdater`) **(RF15)**
- [x] **T1.4** `payment/parser` + `model`: `TlvReader` (aninhado), `Crc16` (CCITT-FALSE), `BrCode`, `PixKey` selado (CPF, CNPJ numérico e alfanumérico, telefone, e-mail, aleatória) **(RF19)**
- [x] **T1.5** Testes de propriedade (jqwik): boleto válido gerado sempre passa; trocar 1 dígito nos campos 1–3 sempre falha (no campo 5 o DV geral tem um ponto cego, documentado em teste); CRC pega qualquer troca de 1 caractere; `parse(format(x)) == x`
- [x] **T1.6** PIT em `payment` (meta ≥ 80%; deu 95%, roda toda semana no CI)
- [x] **T1.7** `POST /api/payment/boleto/inspect` e `POST /api/payment/pix/inspect`
- [x] **T1.8** Front: `BoletoXrayComponent` (linha em blocos coloridos), `PixXrayComponent` ("você pagaria R$ X para NOME em CIDADE"), detecção do tipo ao colar **(RF01 parte)**

## Marco 2 — Pipeline de análise + mensagens
*Pronto quando:* colo "Oi mãe, troquei de número… me faz um Pix?" e vejo o Golpômetro subir ao vivo até "Golpe provável", com os trechos grifados e o que fazer.

- [x] **T2.1** `analysis.spi` (records e interfaces) + `SignalDetectorContract`, o teste abstrato que todo detector herda **(RNF05)**
- [x] **T2.2** `intake`: `PlainTextExtractor`; a tokenização (URL, telefone, e-mail, dígitos, valores, com spans) fica no `analysis.spi.Tokenizer` para os detectores e os testes de contrato usarem
- [x] **T2.3** `DetectorRunner`: paralelo em threads virtuais, timeout por detector, falha vira "não verificado" **(RF07)**
- [x] **T2.4** `message`: `message-patterns.yml` + detectores (código/senha, pedido de dados, número novo, urgência, marca citada, dinheiro fácil, prêmio, falsa central, pedido de pagamento, número estrangeiro) **(RF08)**
- [x] **T2.5** `brand`: tabela + carga inicial (bancos, gov.br, Receita, Detran, INSS, Correios, varejo, concessionárias) **(RF42 parte)**
- [x] **T2.6** `combination-rules.yml` + `CombinationRuleEngine` **(RF09)**
- [x] **T2.7** `NoisyOrScoringPolicy` + `VerdictBands` + propriedade "sinal novo nunca baixa o score" **(RF10)**
- [x] **T2.8** Detectores de boleto e Pix plugados no pipeline (DV, banco, valor, recebedor, chave pessoal, CRC) **(RF17, RF20)**
- [x] **T2.9** `TemplateExplanationWriter` + "o que fazer" por tipo de golpe **(RF12)**
- [x] **T2.10** Flyway V3 (`analysis`, `analysis_signal`, `analysis_finding`, `detector_run`), histórico e apagar **(RF14)**
- [x] **T2.11** SSE `GET /api/analyses/{id}/events` **(RF13)**
- [x] **T2.12** Front: Golpômetro, texto grifado, cards de sinal, `FindingHostComponent`, histórico **(RF11)**
- [x] **T2.13** Corpus inicial (69 mensagens sintéticas, golpes e legítimas) + `CorpusBenchmarkTest` com relatório de precisão e recall (1ª medida: recall 95%, falso positivo 0%; os 2 que escapavam dependiam do link e o Marco 3 pegou: recall 100%, falso positivo 0%)

## Marco 3 — Links
*Pronto quando:* um link `itau-seguranca-app.com` registrado há 3 dias vira "Golpe provável: fala em nome do Itaú, mas o link não é do Itaú".

- [x] **T3.1** Extração e normalização de URL + domínio registrável pela Public Suffix List (Guava); nome internacional vira punycode **(RF21)**
- [x] **T3.2** `DomainRegistry` por RDAP (registro.br + bootstrap da IANA), cache de 7 dias em `domain_info`, `@Retryable`/`@ConcurrencyLimit`; nos testes um registro falso com o `HttpServer` do JDK no lugar do WireMock (sem dependência a mais) **(RF22)**
- [x] **T3.3** Detectores: domínio novo, imitação de marca (nome + Damerau-Levenshtein), punycode, encurtador, TLD de risco, IP, `http`, hospedagem gratuita, gov.br falso **(RF23, RF24)**
- [x] **T3.4** (S) `UrlReputation` com Google Safe Browsing (chave opcional) **(RF25)**
- [x] **T3.5** `LinkXrayComponent` (barra de endereço com o final grifado, idade do domínio, "parece Nubank, mas não é" + site oficial)
- [x] **T3.6** Teste com servidor-armadilha garantindo que nenhuma URL do usuário recebe `GET` **(RF27)**

## Marco 4 — Modo família + celular
*Pronto quando:* no Android da mãe, ela compartilha a mensagem do WhatsApp, vê o veredito e toca "Perguntar pro Erick"; chega e-mail para você, você responde "É golpe" e ela vê a resposta.

- [x] **T4.1** Convites de uso único (hash SHA-256, 7 dias) e papel `PROTECTED`; link para copiar ou mandar pelo WhatsApp **(RF31)**
- [x] **T4.2** `family`: pedido de ajuda manual e automático (≥ Suspeito, configurável) **(RF32)**
- [x] **T4.3** Caixa do guardião com respostas rápidas + nota; resposta visível para o protegido **(RF33)**
- [x] **T4.4** `notification`: `NotificationChannel` + `EmailChannel` (GreenMail nos testes), acionados por `@ApplicationModuleListener` **(RF34)**
- [x] **T4.5** Registro de publicação de eventos do Modulith (entrega garantida, reenvio ao reiniciar) **(RNF07)**
- [x] **T4.6** PWA: manifest, service worker, ícones, `share_target` por GET para `/compartilhar` (sem exceção de CSRF nem spike do cookie; arquivos compartilhados no Marco 5) **(RF04)**
- [ ] **T4.7** Túnel HTTPS conforme a decisão de hospedagem + teste num Android de verdade (**fica com o Erick**: o navegador embutido usado nos testes não registra service worker, então a instalação e o compartilhamento precisam do celular)
- [x] **T4.8** Acessibilidade: letra grande, alto contraste, "Ouvir explicação" **(RF40, RNF03)**

## Marco 5 — Arquivos: print, PDF e QR
*Pronto quando:* mando o PDF de um boleto adulterado (linha ≠ código de barras) e recebo CRÍTICO; mando o print de um QR e vejo quem recebe.

- [x] **T5.1** Upload seguro (tipo pelos bytes, 10 MB, PDF até 5 páginas) **(RF02, RNF04)**
- [x] **T5.2** `ImageExtractor` e `PdfExtractor`: ZXing (QR + ITF) e PDFBox (texto + página renderizada) **(RF03)**
- [x] **T5.3** `BOLETO_BARCODE_MISMATCH` **(RF18)**
- [~] **T5.4** (S) `OcrProvider`: spike Tesseract local × visão do Claude, decidido pelo acerto em 20 prints reais **(RF05)**. Tesseract no ar com as proteções contra erro de leitura (§4.4 do design); falta o Erick medir 20 prints reais com o `OcrSpikeTest` e decidir se a visão do Claude entra (T6.6)
- [x] **T5.5** Front: câmera e galeria (`<input capture>`), prévia do arquivo **(RF02)**
- [x] **T5.6** Compartilhar prints e PDFs do WhatsApp e da galeria: `share_target` por `POST` multipart, recebido pelo service worker **(RF04)**

## Marco 6 — IA
*Pronto quando:* mensagens que os detectores não pegam ganham sinais da IA, a explicação vem em linguagem simples, e sem token tudo continua funcionando.

- [x] **T6.1** `ai`: `ClaudeCodeClient` (mesmo esquema do Finanças), timeout, `@ConcurrencyLimit(1)`, limite diário
- [x] **T6.2** `AiContextDetector` com schema, trecho literal obrigatório e teto p ≤ 0,5 **(RF28)**. Roda depois do primeiro veredito (duas fases), com o texto mascarado (CPF, contas, telefones, nome dos e-mails, Pix)
- [x] **T6.3** `AiExplanationWriter` com plano B no modelo de texto **(RF29)**. Só para "Suspeito" e "Golpe provável", com a resposta conferida pelo `ExplanationCheck`
- [x] **T6.4** Defesa contra prompt injection + mensagens "que tentam mandar na IA" no corpus. Regra fixa `MSG_AI_INSTRUCTIONS` e tags com nome aleatório
- [x] **T6.5** Liga/desliga e aviso "analisado também pela IA" **(RF30)**. Página "Ajustes da família" (menu da conta, só guardião), "A IA também está lendo…" e marca "IA" nos cartões
- [ ] **T6.6** (se o spike do OCR pedir) Visão do Claude como segundo `OcrProvider`, desligada por padrão: a imagem sairia de casa **(RF05)**. Espera o Erick medir os 20 prints reais (T5.4)

## Marco 7 — Escola anti-golpe
*Pronto quando:* a mãe joga 10 cartas do "Golpe ou não?" e entende cada uma.

- [x] **T7.1** Biblioteca `scam_type` (carga com ~12 golpes) ligada aos sinais **(RF37)**. 12 golpes no `scam-types.yml` (entraram falso aviso do governo e empréstimo falso, com detectores e casos no corpus); aba "Aprender" e link do resultado para o golpe dele
- [x] **T7.2** Quiz de deslizar, com botões e teclado como alternativa, e sequência de acertos **(RF38)**. "Golpe ou não?" em `/aprender/quiz`: 26 cartas do catálogo (`education/quiz-cards.yml`, 14 golpes e 12 mensagens normais, uma para cada golpe da biblioteca), e um teste confere que o app dá a mesma resposta em cada carta. Arrastar para a esquerda é golpe e para a direita não é; os botões grandes e as setas fazem o mesmo. Depois da resposta: "Acertou!" ou "Quase!", o golpe, o porquê, "Ouvir" e o link para a biblioteca. Sequência e recorde por membro, também na aba "Aprender"
- [x] **T7.3** Caso real → carta: `PiiMasker` (telefone, CPF/CNPJ, chave, e-mail, valores, nomes) + aprovação do guardião **(RF39)**. Resultado Suspeito ou Golpe provável vira rascunho já mascarado (o link fica só com o site; nomes comuns em `education/person-names.yml`, e os que também são palavra, como Rosa e Graças, só com maiúscula fora do começo da frase). O guardião revisa em "Aprender › Casos reais": edita texto, resposta e porquê, põe no quiz ou descarta; a aprovação é recusada enquanto sobrar telefone, CPF/CNPJ, e-mail ou Pix. No quiz, a carta vem com o selo "Caso real da família"

## Marco 8 — Painel e afinação
*Pronto quando:* o painel mostra os golpes evitados no mês e o benchmark do corpus roda no CI com metas.

- [x] **T8.1** Painel do guardião **(RF41)**. "Painel da família" no menu da conta (`/painel`, só guardião): golpes evitados no mês em destaque (pedidos respondidos "É golpe"), mensagens conferidas e com alerta; para 3, 6 ou 12 meses, as análises por mês empilhadas por veredito (com tabela), os tipos de golpe e as marcas mais imitadas nas mensagens com alerta. Só números, nenhuma mensagem
- [x] **T8.2** Detectores: ligar/desligar e peso **(RF43)**. Card "Detectores" em "Ajustes da família": os 38 detectores (a IA segue com o liga/desliga dela) em três grupos que abrem (na mensagem, nos links, no boleto e no Pix), cada um com liga/desliga, peso de 0,25× a 2× e em quantas análises achou algo nos últimos 90 dias. O peso multiplica a probabilidade do sinal no noisy-OR e também conta para o piso do CRÍTICO (confiança × peso ≥ 0,8). Vale para as próximas análises
- [x] **T8.3** Retenção: job que limpa o conteúdo bruto **(RF44)**. Também apaga os rascunhos de carta (`quiz_card` `CASE`/`DRAFT`) das análises que limpar, porque eles guardam o texto (mascarado); as cartas já aprovadas ficam. O job roda 3 minutos depois da subida e de hora em hora: apaga do disco os prints e PDFs e, no banco, o texto e os raio-X (`purged_at` marca quando); o veredito, os sinais e o painel seguem iguais. Em "Ajustes", "Por quanto tempo guardar as mensagens" (30 dias, 90 dias, 6 meses ou 1 ano), com confirmação quando o prazo novo apagaria algo na hora. O resultado de uma análise apagada diz o que saiu e quando
- [x] **T8.4** Métricas por detector (Actuator/Micrometer) **(RNF08)**. `/api/actuator/metrics`, só para o guardião: `scamradar.detector.run` (tempo de cada detector, com o detector, como terminou e se achou algo) e `scamradar.analysis.first.verdict` (até o primeiro veredito, com p50 e p95; no dev, 0,65 s para texto). `/api/actuator/health` segue aberto e agora fica UP sem servidor de e-mail, que só conta com `MAIL_ENABLED=true`
- [x] **T8.5** Benchmark no CI: recall de golpe ≥ 90%, falso positivo ≤ 10%. O `CorpusBenchmarkTest` (115 mensagens sintéticas, todos os detectores com peso 1, sem a IA) derruba o `mvn verify` abaixo das metas, que também pedem o tipo de golpe certo em ≥ 85% dos golpes pegos. O CI põe o relatório no resumo da execução, mesmo quando falha: as metas, os erros, a tabela por detector e por regra (rodou, achou em golpe, achou em legítima, precisão, falhas) e as mensagens, que abrem num clique. Com as 96 primeiras mensagens deu recall 100%, falso positivo 0% e tipo certo 100%, mas a tabela mostrou que nenhuma trazia linha de boleto, Pix copia e cola ou telefone. Em 06/12 entraram 19 com esses códigos, escritas antes de rodar (10 golpes e 9 legítimas). Elas já pegaram um erro no teste de contrato dos detectores: os de valor diferente (boleto e Pix) quebravam quando a mensagem traz o código sem citar valor. Na análise isso não acontecia, porque eles só rodam com valor no texto, mas o contrato pede que nenhum detector quebre; foi corrigido. Ficam de fora só as barras do boleto, que pedem imagem, e o Safe Browsing, sem chave nos testes. Com elas: recall 100%, falso positivo 6,3% (3 de 48), tipo certo 100%. Os 3 alarmes falsos foram um Pix de presente pedido no grupo da família, que o pedido de dinheiro sozinho leva a "Suspeito" (de propósito: o conselho é confirmar); o Pix de uma rifa com "é só colar no app do Itaú", que vira "Golpe provável" porque o banco citado não é quem recebe; e o telefone de um hotel nos EUA, que o número estrangeiro sozinho leva a "Suspeito". Também apareceram 2 falhas de leitura: "+44 20 7946 0958", com espaços, vira uma sequência de dígitos e não um telefone; e o Pix copia e cola dinâmico inteiro vira um "link" (`000201…br.gov.bcb.pix…liberaencomenda.top/…`) que os detectores de link examinam, tanto que no golpe dos Correios apareceu "Imita site do governo" por causa do `gov.bcb`
- [x] **T8.6** Afinação pelo corpus ampliado (06/12). Telefone com "+" é lido antes dos números longos, então "+44 20 7946 0958" vira telefone. O Pix copia e cola fica inteiro para os detectores de pagamento e só o link de um QR dinâmico vira link. Um banco citado só como o app de pagar ("é só colar no app do Itaú") não conta para "quem recebe o Pix não é quem a mensagem diz". Número estrangeiro sozinho caiu de 0,7 para 0,6 de confiança: fica em 21, logo abaixo de "Suspeito", e soma com oferta, banco ou pedido. Resultado: recall 100%, falso positivo 4,2% (2 de 48), tipo certo 100%. Os 2 alarmes que sobraram são pedidos de Pix legítimos, que viram "Suspeito" de propósito, porque o conselho é confirmar por outro caminho antes de pagar

## Backlog (Could)

- Web Push **(RF35)** · bot do Telegram **(RF36)** · QR pela câmera ao vivo **(RF06)** · expandir encurtador com `HEAD` **(RF26)**
- Atalho do iPhone (app Atalhos → `POST` na API) para quem não tem Android
- "Golpe de treino": o guardião manda um golpe simulado, com consentimento, para ver se a família desconfia
- Links oficiais de denúncia por tipo de golpe
