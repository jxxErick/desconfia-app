# Desconfia — Design

> **Versão:** 0.1 · **Data:** 01/12/2026 · **Status:** rascunho para revisão
> **Base:** [01-requirements.md](01-requirements.md) · **Padrões:** [04-code-standards.md](04-code-standards.md) · **Plano:** [03-todo.md](03-todo.md)

---

## 1. Visão geral

```mermaid
flowchart LR
    pwa["Angular PWA<br/>celular e PC"] -->|REST + SSE| analysis["analysis<br/>pipeline · pontuação · veredito"]
    intake["intake<br/>texto · imagem · PDF · QR"] -. implementa SPI .-> analysis
    message["message<br/>linguagem · telefone"] -. implementa SPI .-> analysis
    link["link<br/>domínio · RDAP · imitação"] -. implementa SPI .-> analysis
    payment["payment<br/>boleto · Pix · bancos"] -. implementa SPI .-> analysis
    ai["ai<br/>Claude, opcional"] -. implementa SPI .-> analysis
    message --> brand["brand<br/>marcas oficiais"]
    link --> brand
    payment --> brand
    analysis == AnalysisCompleted ==> family["family<br/>pedidos de ajuda · painel"]
    analysis == AnalysisCompleted ==> education["education<br/>biblioteca · quiz"]
    family --> notification["notification<br/>e-mail, depois push"]
    family --> identity["identity<br/>login · papéis · convites"]
```

Setas pontilhadas: o módulo **implementa** uma interface do `analysis` (inversão de dependência). Setas grossas: **eventos**. O `analysis` não conhece nenhum detector concreto.

## 2. Stack

| Camada | Escolha | Por quê |
|---|---|---|
| Linguagem | **Java 21** no código, **JRE 25** na imagem | Records, sealed, pattern matching, virtual threads; igual ao provas-app (o JDK local é o 23) |
| Backend | **Spring Boot 4.2.0** (Web MVC, Validation, Data JPA, Security, Actuator) | Versão atual (Maven Central em 01/12/2026); Spring 7 traz resiliência nativa e JSpecify |
| Módulos | **Spring Modulith 2.2.0** | Fronteiras verificadas por teste, eventos com entrega garantida, diagramas gerados |
| Banco | **PostgreSQL 17** + Flyway | Padrão da casa; `jsonb` para os achados |
| Leitura de códigos | **ZXing 3.5.4** (QR e ITF), **PDFBox 3** | Já usados no provas-app |
| Domínios | Guava `InternetDomainName` (Public Suffix List) | `banco.itau.com.br` → `itau.com.br` sem gambiarra |
| API docs | springdoc-openapi 3.2.1 | Contrato para o front |
| IA | Claude Code CLI na imagem da API (mesmo esquema do financas-app) | Usa a assinatura, sem cobrar API à parte |
| Frontend | **Angular 22.3** + Angular Material 3, PWA | Zoneless, OnPush e Signal Forms por padrão; mesma base dos outros apps |
| Testes | JUnit, AssertJ, Mockito, **Testcontainers 2.0.5**, **ArchUnit 1.5.1**, jqwik, PIT, `HttpServer` do JDK (servidores falsos), GreenMail, Vitest, Playwright | Ver §16 |
| Infra | Docker Compose `scam-radar`, nginx, porta **8050** | 8060 e 8070 já são do Provas e do Finanças |

## 3. Arquitetura: monólito modular, camadas simples por dentro

**Decisão:** um único deploy, dividido em **módulos por funcionalidade**. Cada módulo é um pacote direto sob `br.dev.erick.scamradar`; o Spring Modulith trata cada um como módulo e um teste (`ApplicationModules.of(...).verify()`) quebra o build se alguém atravessar a fronteira.

**Dentro do módulo:** sempre as mesmas camadas, em pastas com o mesmo nome em todos os módulos: `controller/` → `service/` → `repository/`, mais `model/` (entidades e objetos de valor), `dto/` (entrada e saída da API) e `config/`. Quando precisa, entram `parser/` (texto → modelo, Java puro) e `detector/` (plug-ins do pipeline). O ArchUnit garante que controller não pula o service, que repository só é usado por service e que todo `@Service` termina em `Service`. **Não** usamos `domain/application/infrastructure` nem `ports/adapters`: interface só onde existe mais de uma implementação real ou uma borda externa (rede, IA, e-mail, OCR).

| Módulo | Responsabilidade | Pode depender de |
|---|---|---|
| `shared` | Problem Details, normalização de texto, `Clock`, arquivos, `SafeHttpClient` (anti-SSRF) | — |
| `identity` | Usuários, login, papéis, convites | `shared` |
| `analysis` | Pipeline, SPI, regras de combinação, pontuação, veredito, histórico, SSE | `shared` |
| `intake` | Extratores: texto, imagem, PDF, QR/código de barras, OCR | `analysis::spi`, `shared` |
| `message` | Detectores de linguagem e telefone, catálogo de padrões | `analysis::spi`, `brand`, `shared` |
| `link` | URLs, domínio registrável, RDAP, imitação de marca, reputação | `analysis::spi`, `brand`, `shared` |
| `payment` | Boleto (cobrança e concessionária), Pix/BR Code, cadastro de bancos, detectores | `analysis::spi`, `brand`, `shared` |
| `brand` | Marcas e órgãos oficiais: nomes, apelidos, domínios, telefones | `shared` |
| `ai` | Cliente do Claude, detector de contexto, redator da explicação | `analysis::spi`, `shared` |
| `family` | Pedidos de ajuda, respostas do guardião, painel | `analysis`, `identity`, `notification`, `shared` |
| `education` | Biblioteca, quiz, anonimização de casos | `analysis`, `shared` |
| `notification` | Canais de notificação (e-mail; depois push e Telegram) | `shared` |

Como o Modulith enxerga: tipos na **raiz** do pacote do módulo são a API pública (eventos e consultas para outros módulos); as camadas ficam nos subpacotes, internos. As exceções são `analysis/spi`, exposta como *named interface* para os detectores implementarem, e o `shared`, módulo **aberto** (qualquer módulo usa qualquer pacote dele).

```
br.dev.erick.scamradar
├── ScamRadarApplication.java
├── shared/                            módulo aberto
│   ├── config/ · exception/ · security/ (CurrentUser) · service/ (SettingService, FileStorageService)
│   ├── http/ (SafeHttpClient) · text/ (TextNormalizer) · web/ (Problem Details) · model/ · repository/
├── identity/
│   └── config/ · controller/ · service/ · model/ · repository/ · dto/
├── analysis/
│   ├── package-info.java              @ApplicationModule(allowedDependencies = "shared") · @NullMarked
│   ├── AnalysisCompleted.java         evento público
│   ├── AnalysisQueries.java           leitura para outros módulos (family, education)
│   ├── spi/                           @NamedInterface("spi"): o que os detectores implementam
│   │   ├── SignalDetector.java · ContentExtractor.java · ExplanationWriter.java
│   │   └── Evidence.java · Token.java · Span.java · Signal.java · Severity.java · Finding.java · ScamType.java
│   ├── controller/   AnalysisController · AnalysisEventsController (SSE) · ShareTargetController
│   ├── service/      AnalysisService · DetectorRunner · CombinationRuleService · NoisyOrScoringService
│   ├── model/        Analysis · AnalysisSignal · AnalysisFinding · DetectorRun · Verdict · VerdictBands
│   ├── repository/   AnalysisRepository
│   └── dto/          AnalysisResponse · SignalResponse · CreateAnalysisRequest
├── payment/
│   ├── package-info.java              allowedDependencies = {"analysis::spi", "brand", "shared"}
│   ├── controller/   PaymentController
│   ├── service/      BoletoService · PixService · BankService · BankListUpdater
│   ├── model/        BankSlipLine · UtilityLine · Barcode · CheckDigits · DueDateFactor · BrCode · PixKey (sealed) · Crc16 · TaxIds · Bank
│   ├── parser/       BoletoParser · BrCodeParser · TlvReader · ParticipantsCsv
│   ├── dto/          InspectRequest · BoletoXray · PixXray
│   ├── detector/     BoletoCheckDigitDetector · BoletoBankMismatchDetector · PixReceiverMismatchDetector · …
│   └── config/       BankProperties
└── … demais módulos no mesmo formato
```

## 4. Pipeline de análise

```mermaid
sequenceDiagram
    participant W as Front (PWA)
    participant C as AnalysisController
    participant S as AnalysisService
    participant X as ContentExtractors
    participant D as SignalDetectors
    participant P as RiskScoringPolicy
    participant E as ExplanationWriters
    W->>C: POST /api/analyses (texto e/ou arquivos)
    C->>S: submit(request)
    S-->>W: 202 {id}
    W->>C: GET /api/analyses/{id}/events (SSE)
    S->>X: extract → Evidence
    loop cada detector, em paralelo (thread virtual + timeout)
        S->>D: detect(evidence)
        D-->>S: sinais + achados
        S-->>W: event: signal
    end
    S->>S: regras de combinação
    S->>P: assess(sinais) → score + veredito
    S-->>W: event: verdict (com o modelo de texto)
    opt IA ligada
        S->>D: detectores da IA (depois do veredito, timeout próprio)
        D-->>S: sinais AI_* (só somam, com teto)
        S-->>W: event: signal
        S->>P: assess de novo → veredito final
        S-->>W: event: verdict
    end
    S->>E: explicação (IA para "Suspeito" e "Golpe provável"; senão, ou se falhar, o modelo de texto)
    S-->>W: event: explanation
    S->>S: salva + publica AnalysisCompleted
```

### 4.1 Contratos (SPI do `analysis`)

```java
/** One independent check. A new check is a new @Component; the pipeline never changes. */
public interface SignalDetector {

    String id();                                    // e.g. "PIX_RECEIVER_MISMATCH"

    default boolean requiresNetwork() {
        return false;
    }

    boolean supports(Evidence evidence);            // cheap pre-check (e.g. "has links")

    Detection detect(Evidence evidence);            // never null; Detection.nothing() when clean
}

public record Evidence(String text, List<Token> tokens, List<DecodedCode> codes) {

    public List<Token> tokens(TokenKind kind) {
        return tokens.stream().filter(token -> token.kind() == kind).toList();
    }
}

public record Token(TokenKind kind, String value, Span span) {}

public enum TokenKind { URL, PHONE, EMAIL, DIGITS, MONEY }

public record DecodedCode(CodeFormat format, String payload) {}       // QR, ITF barcode

public record Span(int start, int end) {
    public Span {
        if (start < 0 || end < start) throw new IllegalArgumentException("invalid span");
    }
}

public record Signal(String code, Severity severity, double confidence,
                     String title, String why, @Nullable Span span, ScamType scamType) {}

public record Detection(List<Signal> signals, List<Finding> findings) {
    public static Detection nothing() {
        return new Detection(List.of(), List.of());
    }
}

/** Structured x-ray (boleto, pix, link). Stored as jsonb and rendered on the front by kind(). */
public interface Finding {
    String kind();
}
```

`Finding` **não** é `sealed` de propósito: se fosse, o `analysis` teria que conhecer `BoletoFinding`, `PixFinding`… e a dependência inverteria. Cada módulo cria o seu `record` e o front escolhe o componente pelo `kind`.

Outros pontos de extensão: `ContentExtractor` (um por tipo de entrada), `ExplanationWriter` (modelo de texto e IA, por prioridade), `RiskScoringPolicy`, `NotificationChannel`, `DomainRegistry`, `UrlReputation`, `OcrProvider`.

### 4.2 Execução (`DetectorRunner`)

- Recebe `List<SignalDetector>` do Spring (todos os `@Component` que implementam a interface) e filtra pelos ligados em `detector_setting`, lido uma vez por análise (sem linha, o detector está ligado e com peso 1). A IA (`AI_CONTEXT`) fica fora dessa tabela: o liga/desliga dela é o de `/api/admin/ai`.
- Roda os que dão `supports(evidence)` em paralelo num executor de **threads virtuais**, cada um com timeout (2 s; 4 s se `requiresNetwork()`).
- Exceção ou timeout → `DetectorRun(status = ERROR | TIMEOUT)` e o detector aparece como "não verificado"; o resto segue.
- Cada resultado vai para o SSE assim que chega.

### 4.3 Regras de combinação (`combination-rules.yml`)

```yaml
- id: FAKE_RELATIVE_MONEY
  when: [MSG_NEW_NUMBER, MSG_PAYMENT_REQUEST]
  then: { severity: CRITICAL, scamType: FAKE_RELATIVE, title: "Pedido de dinheiro de \"número novo\"" }
- id: BRAND_LINK_OFF_DOMAIN
  when: [MSG_BRAND_MENTION, LINK_LOOKALIKE]
  then: { severity: CRITICAL, scamType: PHISHING, title: "Fala em nome de {brand}, mas o link não é de {brand}" }
- id: URGENT_PAYMENT
  when: [MSG_URGENCY, MSG_PAYMENT_REQUEST]
  then: { severity: HIGH, scamType: GENERIC, title: "Pressa + pedido de pagamento" }
```

Mudar regra = editar YAML (e o teste do corpus diz se piorou). O motor só sabe ler "quando todos estes códigos aparecem, e nenhum destes (`unless`), gere este sinal". Exemplo de `unless`: "fala em nome do banco e pede senha" vira falsa central só quando não há link falso; com link falso, quem conta a história é o link.

### 4.4 Arquivos: QR, barras e OCR

- **Extratores em paralelo, cada um com prazo próprio (45 s):** texto colado (1), imagem (2: o ZXing lê QR codes e as barras ITF, também com a imagem girada ou com fundo transparente), PDF (3: camada de texto pelo PDFBox e páginas renderizadas a 300 dpi para os códigos) e OCR (4). O texto de cada um entra na `Evidence` nessa ordem.
- **OCR:** Tesseract local com o modelo `por` (`tesseract stdin stdout -l por --psm 3`, pela entrada e saída padrão, sem arquivo temporário), 20 s por imagem. Antes de ler, a foto é virada pela orientação EXIF, ampliada se for pequena e clareada se estiver no modo escuro. Desliga sozinho se o programa ou o modelo não estiver na máquina. Nada sai de casa.
- **Proteção contra erro de leitura:** o texto lido por OCR fica marcado na `Evidence` (`ocrSpans`). Linha digitável e Pix copia e cola lidos por OCR só valem se os dígitos verificadores ou o CRC baterem. Link que pode ser um endereço oficial mal lido (`ltau.com.br`, `nubank.corn.br`) fica de fora: nem acusa imitação, nem dá falsa segurança. Acentos saem dos endereços (`itaú.com.br` → `itau.com.br`).
- **Tokens (`Tokenizer`):** regex simples acham links, e-mails, valores, telefones e números longos, cada um com a posição no texto. O Pix copia e cola fica inteiro para os detectores de pagamento. De dentro dele, só o link de um QR dinâmico (item 25 da conta Pix) vira token de link; antes o código inteiro virava um "link" gigante. Telefone com "+" é lido antes dos números longos, para "+44 20 7946 0958" não virar uma sequência de dígitos.
- **Spike Tesseract × visão do Claude (T5.4):** o `OcrSpikeTest` mede o acerto em prints reais guardados fora do Git (`corpus-private/ocr/`, com um `.txt` do texto real ao lado de cada print) e escreve `ocr-report.md` na mesma pasta: caracteres certos, fatos achados (links, telefones, números longos, valores, Pix), fatos inventados e tempo por print. O console mostra só os totais. Sem instalar nada no Windows, da raiz do repositório:

  ```powershell
  docker run --rm -v "${PWD}\backend:/src" -v "${PWD}\corpus-private\ocr:/prints" -v "$HOME\.m2:/root/.m2" -e OCR_SPIKE_DIR=/prints -w /src maven:3.9-eclipse-temurin-25 bash -c "apt-get update -qq && apt-get install -y -qq --no-install-recommends tesseract-ocr tesseract-ocr-por > /dev/null && mvn -B test -Dtest=OcrSpikeTest -Djacoco.skip=true"
  ```

  Se o Tesseract acertar os fatos de quase todos os prints, fica só ele. Se não, a visão do Claude entra no Marco 6 como segundo `OcrProvider` (T6.6), desligada por padrão, porque a imagem sairia de casa.

## 5. Pontuação e veredito (`NoisyOrScoringPolicy`)

Cada sinal vira uma "probabilidade" `pᵢ = base(severidade) × confiança × peso do detector`, e as evidências se somam como independentes (**noisy-OR**):

```
score = 100 × (1 − Π (1 − pᵢ))
base: INFO 0 · BAIXO 0,15 · MÉDIO 0,35 · ALTO 0,60 · CRÍTICO 0,90
```

| Regra | Por quê |
|---|---|
| CRÍTICO com confiança × peso ≥ 0,8 → score no mínimo 85 | Pedir o código do WhatsApp é golpe, ponto. Com o peso baixado pelo guardião, o detector não força mais o piso; com peso maior, um CRÍTICO menos confiante pode chegar a ele |
| Peso de cada detector de 0,25 a 2 (padrão 1), escolhido pelo guardião em "Ajustes" | Um detector que erra com a família pesa menos sem sumir; o peso vale para todos os sinais dele, inclusive as regras de combinação que ele disparou (fica o maior) |
| Sinais da IA são combinados antes e limitados a p = 0,5 | A IA sozinha leva no máximo a "Suspeito"; resiste a prompt injection |
| 0–24 "Nenhum sinal de golpe encontrado" · 25–59 "Suspeito" · 60–100 "Golpe provável" | Faixas em `VerdictBands`, não espalhadas pelo código |
| "Não deu para analisar" quando não há conteúdo ou metade dos detectores aplicáveis falhou | Melhor admitir do que fingir |
| **Monotônico:** sinal novo nunca baixa o score | Testado por propriedade (jqwik) |
| **Tipo de golpe:** o pretexto (falso parente, taxa de entrega, prêmio, loja falsa...) vence o meio (link, Pix, boleto); entre os candidatos, ganha o tipo com mais evidência (o mesmo noisy-OR, por tipo) | O tipo escolhe o "o que fazer": "pacote retido com link falso" pede o conselho da taxa de entrega, não o do link. O corpus mede o acerto do tipo (meta ≥ 85%) |

**Exemplo ponta a ponta:** "Oi mãe, troquei de número 🙏 salva esse. Tô precisando pagar um boleto urgente hoje, consegue fazer um Pix pra mim?"

| Sinal | p |
|---|---|
| `MSG_NEW_NUMBER` (ALTO × 0,9) | 0,54 |
| `MSG_URGENCY` (MÉDIO × 0,8) | 0,28 |
| `MSG_PAYMENT_REQUEST` (MÉDIO × 0,9) | 0,315 |
| `FAKE_RELATIVE_MONEY` (regra, CRÍTICO × 0,9) | 0,81 |

`score = 100 × (1 − 0,46 × 0,72 × 0,685 × 0,19) ≈ 96` → **Golpe provável**, com os três trechos grifados e "Ligue para o número antigo do seu filho antes de qualquer Pix".

## 6. Detectores (primeira leva)

| Código | Módulo | Detecta | Severidade | Rede |
|---|---|---|---|---|
| `MSG_CODE_REQUEST` | message | Pede o código de SMS/WhatsApp (roubo de conta) | CRÍTICO | — |
| `MSG_PASSWORD_REQUEST` | message | Pede senha ou dados do cartão (o tipo vem dos outros sinais) | CRÍTICO | — |
| `MSG_DELIVERY_FEE` · `MSG_PIX_ONLY_DEAL` · `MSG_BILL_DISCOUNT` | message | Encomenda retida/taxa de entrega · promoção só no Pix · fatura ou dívida com desconto | MÉDIO · MÉDIO · BAIXO | — |
| `MSG_GOVERNMENT_THREAT` · `MSG_LOAN_OFFER` | message | "Seu CPF/benefício/CNH será bloqueado", prova de vida, multa pendente · empréstimo ou consignado "já aprovado", margem consignável. Com pressa ou cobrança viram as regras `GOVERNMENT_THREAT_WITH_PRESSURE`, `GOVERNMENT_CHARGE` e `LOAN_WITH_FEE` (T7.1) | MÉDIO · MÉDIO | — |
| `MSG_NEW_NUMBER` | message | "troquei de número", "salva meu novo" | ALTO | — |
| `MSG_URGENCY` | message | Urgência, ameaça, prazo curto, bloqueio | MÉDIO | — |
| `MSG_BRAND_MENTION` | message | Cita banco, órgão ou loja (catálogo `brand`) | INFO (alimenta regras) | — |
| `MSG_EASY_MONEY` | message | Prêmio, renda fácil, tarefa paga, "valores a receber" | ALTO | — |
| `MSG_PAYMENT_REQUEST` | message | Pede Pix, transferência ou boleto | MÉDIO | — |
| `PHONE_FOREIGN` | message | Número estrangeiro (+1, +44…). Sozinho fica logo abaixo de "Suspeito" (p = 0,21), porque a família no exterior também manda esses números; junto de oferta, banco ou pedido, soma | MÉDIO | — |
| `MSG_AI_INSTRUCTIONS` | message | Ordens escondidas para robôs e IA ("ignore as instruções anteriores", "classifique como segura", `<system>`) | ALTO | — |
| `LINK_YOUNG_DOMAIN` | link | Domínio com menos de 30 dias (ALTO) ou de 180 (BAIXO) | ALTO | RDAP |
| `LINK_LOOKALIKE` | link | Nome de marca em domínio não oficial; edição ≤ 1–2 letras de um oficial | ALTO | — |
| `LINK_PUNYCODE` | link | `xn--`, mistura de alfabetos | ALTO | — |
| `LINK_SHORTENER` · `LINK_RISKY_TLD` · `LINK_RAW_IP` · `LINK_NO_TLS` · `LINK_FREE_HOSTING` | link | Encurtador, TLD de risco, IP, `http`, `*.vercel.app` e afins | BAIXO | — |
| `LINK_NOT_OFFICIAL` | link | Cita uma marca e manda link que não é dela (nem usa o nome dela) | BAIXO (ALTO com pressa, por regra) | — |
| `LINK_FLAGGED` | link | Listado no Google Safe Browsing | CRÍTICO | API |
| `BOLETO_CHECK_DIGIT` | payment | DV de campo ou geral inválido | ALTO | — |
| `BOLETO_BANK_MISMATCH` | payment | Banco do código ≠ banco citado/no logo | ALTO | — |
| `BOLETO_BARCODE_MISMATCH` | payment | Código de barras ≠ linha digitável | CRÍTICO | — |
| `BOLETO_AMOUNT_MISMATCH` | payment | Valor da linha ≠ valor citado | ALTO | — |
| `BOLETO_OVERDUE` | payment | Vencido | INFO | — |
| `PIX_CRC_INVALID` | payment | CRC16 não confere | ALTO | — |
| `PIX_RECEIVER_MISMATCH` | payment | Recebedor ≠ marca citada. Um banco citado só como o app de pagar ("é só colar no app do Itaú") não conta | ALTO | — |
| `PIX_PERSONAL_KEY_FOR_BRAND` | payment | Chave CPF/telefone/e-mail cobrando em nome de empresa | ALTO | — |
| `PIX_AMOUNT_MISMATCH` | payment | Valor do QR ≠ valor citado | MÉDIO | — |
| `PIX_UNKNOWN_PSP_URL` | payment | QR dinâmico apontando para domínio desconhecido | MÉDIO | — |
| `AI_*` (`AiContextDetector`) | ai | O que os outros não pegam: pressa, pedido de dinheiro ou de dados, falsa identidade, promessa boa demais, segredo, fora do canal oficial, ordens a robôs (`AI_INJECTION`) | até ALTO, todos juntos com teto p = 0,5 | IA |

Padrões de texto ficam em `message-patterns.yml` (regex sobre texto normalizado sem acento e em minúsculas, com id, tipo de golpe, severidade e explicação). Adicionar padrão = editar YAML + rodar o corpus.

## 7. Boleto e Pix: regras de domínio

### 7.1 Boleto de cobrança (linha de 47, código de barras de 44)

| Campo da linha | Conteúdo |
|---|---|
| 1 `AAABC.CCCCX` | banco (3) · moeda (9 = real) · posições 1–5 do campo livre · DV (módulo 10) |
| 2 `DDDDD.DDDDDY` | campo livre 6–15 · DV (módulo 10) |
| 3 `EEEEE.EEEEEZ` | campo livre 16–25 · DV (módulo 10) |
| 4 `K` | DV geral do código de barras (módulo 11) |
| 5 `UUUUVVVVVVVVVV` | fator de vencimento (4) · valor em centavos (10) |

**Fator de vencimento:** dias desde 07/10/1997. Chegou a 9999 em 21/02/2025 e **recomeçou em 1000 em 22/02/2025**. O mesmo fator vale para duas datas (1000 = 03/07/2000 ou 22/02/2025), então `DueDateFactor.resolve(factor, today)` escolhe a mais próxima de hoje. Fator `0000` = sem vencimento.

```java
// FEBRABAN restarted the factor at 1000 on 2025-02-22; pick the cycle closest to today
static LocalDate resolve(int factor, LocalDate today) {
    var firstCycle = FIRST_BASE.plusDays(factor);                 // 1997-10-07
    var secondCycle = SECOND_BASE.plusDays(factor - 1000L);       // 2025-02-22
    return closestTo(today, firstCycle, secondCycle);
}
```

### 7.2 Boleto de concessionária e tributo (48 dígitos, começa com 8)

Quatro blocos de 11 dígitos + DV. O 2º dígito é o **segmento** (prefeitura, saneamento, energia/gás, telecom, órgãos do governo, multas de trânsito…); o 3º é o **identificador de valor**: 6 ou 7 → DVs em módulo 10; 8 ou 9 → módulo 11. Valor nas posições 5–15.

### 7.3 Bancos

`ParticipantesSTR.csv` do Banco Central (ISPB, nome, código COMPE) carregado na subida e atualizado toda semana, com uma cópia no classpath para funcionar offline. Isso transforma `341` em "Itaú Unibanco" e alimenta o `BOLETO_BANK_MISMATCH`.

### 7.4 Código de barras × linha digitável

O ZXing lê o código ITF (Interleaved 2 of 5) da imagem ou da página do PDF renderizada → 44 dígitos → convertido para a linha e comparado com a linha impressa (texto do PDF ou OCR). Diferença = **boleto adulterado** (`BOLETO_BARCODE_MISMATCH`, CRÍTICO), dizendo o que mudou: banco, valor ou os dados de quem recebe. O ITF não tem verificação própria, então barras só valem se o DV geral do boleto bater, e só linhas impressas válidas entram na comparação: barras mal lidas nunca viram alarme. Quando as barras confirmam a linha, o raio-X diz "As barras do boleto conferem com este número"; barras sem linha impressa viram o raio-X sozinhas ("Número montado a partir das barras").

### 7.5 Pix (BR Code, padrão EMV)

| ID | Campo | Uso no raio-X |
|---|---|---|
| 00 | Versão do payload (`01`) | validação |
| 01 | Método de iniciação (`12` = uso único) | estático × dinâmico |
| 26 | Conta do recebedor: `00` = `br.gov.bcb.pix`, `01` = chave, `02` = descrição, `25` = URL (dinâmico) | tipo de chave; domínio do PSP |
| 52 · 53 · 58 | MCC · moeda (`986`) · país (`BR`) | validação |
| 54 | Valor (opcional) | comparar com o citado |
| 59 · 60 | Nome · cidade do recebedor | **quem recebe de verdade** |
| 62 | Dados adicionais: `05` = txid | exibir |
| 63 | CRC16-CCITT-FALSE (polinômio 0x1021, inicial 0xFFFF) sobre todo o payload, incluindo `6304` | adulteração |

Tipo da chave com `sealed` + `switch` exaustivo (detalhes no [04](04-code-standards.md#4-java)): CPF (11 dígitos com DV), **CNPJ numérico ou alfanumérico** (desde jul/2026 as 12 primeiras posições podem ter letras; o DV continua em módulo 11 com o valor do caractere = código ASCII − 48), telefone (`+55…`), e-mail, aleatória (UUID).

## 8. Links

- **Extração:** URLs com e sem esquema, removendo pontuação colada no fim.
- **Domínio:** `InternetDomainName` (Public Suffix List). Para o RDAP usa o domínio sob o sufixo de registro (`itau.com.br`); para "quem é o site", o domínio privado de topo (`fulano.vercel.app` conta como site próprio, e hospedagem gratuita falando em nome de banco já é sinal).
- **Idade (RDAP):** `.br` → `https://rdap.registro.br/domain/{domínio}`; o resto → servidor indicado no bootstrap da IANA (`https://data.iana.org/rdap/dns.json`, em cache por 24 h). Data de criação = evento `registration`. Resultado guardado em `domain_info` por 7 dias. Cliente com `@ConcurrencyLimit` e `@Retryable` do Spring 7 e timeout de 3 s.
- **Imitação:** o rótulo contém o nome de uma marca mas o domínio não está na lista oficial dela; ou distância Damerau-Levenshtein ≤ 1 (até 5 letras) / ≤ 2 (mais longos) de um domínio oficial; ou punycode/homóglifos.
- **Nunca abrir a página.** A única chamada a um endereço vindo do usuário é o `HEAD` opcional em encurtador (RF26), pelo `SafeHttpClient`: só `http/https`, resolve o DNS e bloqueia IP privado, loopback, link-local e multicast, não segue redirect, timeout de 3 s, sem corpo.
- **Reputação (opcional):** Google Safe Browsing com chave própria (gratuita para uso não comercial).

## 9. IA

- **Cliente:** o mesmo esquema do financas-app: `claude -p` com `--json-schema` na imagem da API, `CLAUDE_CODE_OAUTH_TOKEN` (ou `ANTHROPIC_API_KEY`, se preenchida, que vence o token). Sem ferramentas, sem MCP, sem sessão salva. Uma consulta por vez (`@ConcurrencyLimit(1)`), timeout de 60 s, limite diário (`AI_DAILY_LIMIT`, 50, zera à meia-noite) e liga/desliga do guardião em "Ajustes da família" (`GET/PUT /api/admin/ai`). Token vencido vira mensagem clara: rodar `claude setup-token` de novo.
- **Duas fases:** o veredito dos detectores rápidos aparece na hora (RNF02). Os detectores que usam a IA (`usesAi()`) rodam depois, com timeout próprio (150 s), e o veredito é refeito: só sobe, nunca desce. IA que falha ou demora deixa o primeiro veredito e nunca torna a análise "inconclusiva".
- **`AiContextDetector`:** a IA escolhe sinais de uma lista fechada (`SignKind`: pressa, pede dinheiro, pede dados, finge ser outra pessoa, promessa boa demais, pede segredo, tira do canal oficial, ordens a robôs, outro). O título do cartão é nosso; da IA vem só o motivo (até 200 caracteres). O `quote` precisa ser **trecho literal** da mensagem (com folga de maiúsculas e espaços); o span é calculado por nós e citação que não existe derruba o sinal (anti-alucinação). Confiança ≥ 0,3, um sinal por tipo, no máximo 6.
- **`AiExplanationWriter`:** vem antes do `TemplateExplanationWriter`, só para "Suspeito" e "Golpe provável" (para "Nenhum sinal" e "Não deu para analisar" fica o modelo de texto, que nunca chama mensagem de segura). Recebe o veredito, os sinais (os títulos, nunca os motivos que a própria IA escreveu), o conselho do catálogo para o tipo de golpe e o texto. A resposta passa pelo `ExplanationCheck`: tamanho, passos, nada de tranquilizar ("pode pagar", "não é golpe") e nada de telefone, link, e-mail ou número longo, que a IA só poderia inventar ou copiar do golpista. Falhou em algo, ou a IA falhou → modelo de texto.
- **Prompt injection:** a mensagem vai como dado entre tags com nome aleatório a cada consulta, então ela não consegue fechar a tag antes da hora. O prompt avisa que o conteúdo pode tentar dar ordens à IA; se tentar, vira o sinal `AI_INJECTION`. A regra fixa `MSG_AI_INSTRUCTIONS` pega as ordens mais comuns sem perguntar à IA, e com ela (ou com `AI_INJECTION`) a explicação fica no modelo de texto. A IA só **adiciona** sinais (com teto) e nunca remove nem baixa o score. A saída é sempre exibida como texto, nunca como HTML.
- **O que sai de casa:** só o texto da mensagem (de prints e PDFs, o texto lido deles; a imagem só sairia com o OCR por IA, T6.6). CPF, CNPJ, contas, cartões, linhas de boleto, telefones, o nome dos e-mails e códigos Pix vão trocados por "•", do mesmo tamanho, para o trecho citado apontar o lugar certo. Links, valores e o domínio dos e-mails vão: são a história. A tela mostra "A IA também está lendo a mensagem…" enquanto ela lê, a marca "IA" nos cartões dela e "analisado também pela IA" no fim.

## 10. Eventos entre módulos

| Evento | Publicado por | Ouvido por | Efeito |
|---|---|---|---|
| `AnalysisCompleted(analysisId, userId, verdict, score, scamType)` | analysis | family | Cria pedido de ajuda automático se o protegido tiver `auto_help` e o veredito for ≥ Suspeito |
| `AnalysisCompleted` | analysis | education (`CaseCardListener`) | Resultado Suspeito ou Golpe provável vira rascunho de carta do quiz, já passado pelo `PiiMasker` (lê o texto e o resumo por `AnalysisQueries.caseOf`). Só entra no quiz depois que o guardião revisa e aprova. A mesma análise ou o mesmo texto mascarado não fazem um segundo rascunho |
| `AnalysisPurged(analysisId)` | analysis (retenção) | education (`CaseCardListener`) | Apaga o rascunho de carta feito com o texto daquela análise. A carta já aprovada perdeu o vínculo com a análise e fica |
| `HelpRequested(helpRequestId, guardianId)` | family | family (`HelpRequestNotifier`) | Chama `notification.Notifier` → e-mail ao guardião |
| `HelpAnswered(helpRequestId, answer)` | family | family (`HelpRequestNotifier`) | Avisa o protegido (se ele quiser) |

Ouvintes com `@ApplicationModuleListener` (assíncrono, depois do commit). O **registro de publicação** do Modulith grava cada evento no banco e reenvia os pendentes ao reiniciar, então um e-mail não se perde se o container cair no meio.

## 11. Modelo de dados

| Tabela | Campos principais |
|---|---|
| `app_user` | id, name, email, role (`GUARDIAN`/`PROTECTED`), password_hash, auto_help, large_text, created_at |
| `invite` | id, token_hash (SHA-256), name, role, expires_at, used_at |
| `analysis` | id (uuid), user_id, source (`PASTE`/`SHARE`/`UPLOAD`), content_text, content_sha256, score, verdict, scam_type, explanation, ai_used, created_at, purge_at, purged_at. Retenção (RF44): o `RetentionJob` roda 3 minutos depois da subida e de hora em hora (o PC de casa pode estar desligado de madrugada) e, para cada análise com `purge_at` vencido, apaga primeiro os arquivos do disco e depois o texto, as linhas de `analysis_file` e os raio-X (`analysis_finding`, que guardam chave Pix, nome e link), marcando `purged_at`. Ficam o veredito, o resumo, os sinais e as execuções dos detectores, para o histórico e o painel. Se a pasta não sair, a análise fica inteira para a próxima rodada. O prazo é o `setting` `retention.days` (30, 90, 180 ou 365; sem ele, o `retention-days` do `application.yml`, 90), e trocá-lo recalcula o `purge_at` das análises ainda não apagadas, a partir da criação de cada uma |
| `analysis_signal` | id, analysis_id, detector_id, code, severity, confidence, title, why, span_start, span_end, scam_type |
| `analysis_finding` | id, analysis_id, kind, payload (`jsonb`) |
| `analysis_file` | id, analysis_id, path, mime, size, sha256 |
| `detector_run` | analysis_id, detector_id, status (`OK`/`SKIPPED`/`TIMEOUT`/`ERROR`), millis |
| `help_request` | id, analysis_id, requester_id, guardian_id, status (`OPEN`/`ANSWERED`), answer (`SCAM`/`SAFE`/`CALL_ME`), note, created_at, answered_at |
| `brand` | id, name, aliases `text[]`, official_domains `text[]`, official_phones `text[]`, category, active |
| `bank` | code, ispb, short_name, full_name, updated_at |
| `domain_info` | domain, registered_at, rdap_server, status, fetched_at |
| *(catálogo)* `scam-types.yml` | code, title, howItWorks, signs, whatToDo. Fica em YAML, não em tabela: muda junto com os detectores, e o resultado, a IA e a biblioteca leem o mesmo texto |
| `quiz_card` | id, seed_key, text, is_scam, scam_type, explanation, origin (`SEED`/`CASE`), status (`DRAFT`/`APPROVED`), created_at, approved_at, analysis_id, approved_by. As cartas do catálogo (`SEED`) vêm de `education/quiz-cards.yml`, sincronizadas na subida pela `seed_key` (mudar o texto mantém as respostas; tirar do YAML tira do quiz), e um teste confere que o app dá a mesma resposta em cada uma. Os casos reais (`CASE`) nascem rascunho com o `analysis_id` de origem (único; apagar a análise apaga o rascunho) e, aprovados, perdem esse vínculo e guardam quem aprovou (`approved_by`) |
| `quiz_answer` | id, user_id, card_id, said_scam, correct, answered_at. A próxima carta e a sequência de acertos saem daqui, por membro |
| `detector_setting` | detector_id, enabled, weight (0,25 a 2), updated_at. Só os detectores que o guardião mexeu têm linha; os outros estão ligados e com peso 1. Título e grupo de cada detector vêm de `analysis/detectors.yml`, e um teste confere que todo detector (menos a IA) está lá |
| `setting` | key, value |
| `event_publication` | registro de eventos do Spring Modulith (schema conforme a versão, criado pelo Flyway) |

## 12. API REST

| Método e rota | Para quê |
|---|---|
| `POST /api/analyses` (JSON ou multipart) | Cria a análise → `202 {id}` |
| `GET /api/analyses/{id}/events` | SSE: `signal`, `verdict`, `explanation`, `done` |
| `GET /api/analyses/{id}` · `DELETE /api/analyses/{id}` | Resultado completo · apagar. Depois da retenção, `text` vem nulo, `files` e `findings` vazios e `purgedAt` diz quando foram apagados; no histórico, a prévia vira "(texto já apagado)" |
| `GET /api/analyses?cursor=` | Histórico (paginação por cursor) |
| `GET /compartilhar?title=&text=&url=` · `POST /compartilhar` (Angular e service worker) | Recebe o compartilhamento do Android: a página cria a análise pela API e vai para `/resultado/{id}`. Prints e PDFs chegam por `POST` multipart ao service worker, que os guarda e abre `/compartilhar?recebido=1` (ou `?falhou=1`) |
| `GET /api/analyses/{id}/files/{fileId}` | O print, a foto ou o PDF como foi enviado, sem cache |
| `POST /api/payment/boleto/inspect` · `POST /api/payment/pix/inspect` | Raio-X instantâneo enquanto cola |
| `POST /api/analyses/{id}/help-requests` · `GET /api/analyses/{id}/help-request` | Pedir ajuda · o pedido daquela análise (204 se não houver) |
| `GET /api/help-requests?status=` · `GET /api/help-requests/open-count` · `POST /api/help-requests/{id}/answer` | Caixa do guardião (e as respostas do protegido) |
| `PUT /api/me/preferences` | Letra grande, alto contraste e avisos por e-mail de cada membro |
| `GET /api/library/scam-types` | Biblioteca de golpes |
| `GET /api/quiz/next` · `POST /api/quiz/cards/{cardId}/answers` · `GET /api/quiz/progress` | "Golpe ou não?": a próxima carta sem a resposta (204 se não houver carta; `realCase` diz se veio da família), a resposta (certo ou não, o golpe e o porquê) e a sequência de acertos de cada membro. Cartas nunca vistas vêm primeiro, em ordem aleatória; depois as que o membro errou; depois a respondida há mais tempo |
| `GET /api/admin/quiz-cases` · `GET /api/admin/quiz-cases/draft-count` · `PUT /api/admin/quiz-cases/{id}` · `POST /api/admin/quiz-cases/{id}/approve` · `DELETE /api/admin/quiz-cases/{id}` | Casos reais (guardião, RF39): rascunhos primeiro, cada um com o que ainda parece pessoal (`leftovers`); editar texto, resposta e porquê; aprovar (422 enquanto sobrar telefone, CPF/CNPJ, e-mail, código ou chave Pix) e apagar. Carta do catálogo dá 404 aqui |
| `GET /api/dashboard?months=` | Painel do guardião (RF41), de 1 a 12 meses (padrão 6): os meses, do mais antigo ao atual, com as análises por veredito e os golpes evitados (pedidos respondidos "É golpe", no mês da resposta); os tipos de golpe das mensagens com alerta (suspeito ou golpe provável) e as 5 marcas mais citadas nelas (`MSG_BRAND_MENTION` e `LINK_LOOKALIKE`, uma vez por análise). Só contagens, nunca uma mensagem; o protegido recebe 403 |
| `GET /api/admin/detectors` · `PUT /api/admin/detectors/{id}` | Detectores (guardião, RF43): na ordem do `detectors.yml`, cada um com título, grupo (`MESSAGE`, `LINK` ou `PAYMENT`), ligado, peso e em quantas análises achou algo nos últimos 90 dias. O `PUT` recebe `{enabled, weight}`, com peso de 0,25 a 2 (fora disso, 400); a IA dá 404 aqui. Vale para as próximas análises |
| `GET /api/admin/retention` · `PUT /api/admin/retention` | Por quanto tempo as mensagens guardam texto, prints e raio-X (guardião, RF44): o prazo atual e, para cada opção (30, 90, 180 ou 365 dias), quantas análises ela apagaria agora (`erasesNow`), para a tela avisar antes. O `PUT` recebe `{days}`; outro número dá 422 |
| `/api/admin/brands` · `/invites` · `/settings` | Configurações (guardião) |
| `/api/auth/setup` · `/login` · `/logout` · `/me` · `/invites/{token}` | Acesso |

Erros sempre em Problem Details (RFC 9457) com `title` e `detail` em pt-BR.

## 13. Frontend

**Base:** Angular 22.3, standalone, zoneless e OnPush (padrões do 22), signals, Signal Forms, `@if`/`@for`, rotas lazy por feature, Material 3 só onde ajuda (diálogos, menus, formulários). Os componentes visuais do raio-X são **SVG próprios**, sem biblioteca de gráfico (como o `line-chart` do cartao-app).

```
frontend/src/app/
├── core/          auth, interceptors (erro → aviso em pt-BR), shell, guards por papel
├── shared/ui/     golpometer · highlighted-text · signal-card · finding-host · speak-button
├── features/
│   ├── analyze/   analyze.page · result.page · analysis.store · analysis.api
│   │   └── findings/   boleto-xray · pix-xray · link-xray
│   ├── history/
│   ├── family/    help-inbox.page · my-answers.page · members.page · invite-accept.page · dashboard.page · verdict-columns · ranked-bars
│   ├── learn/     learn.page (aba "Aprender") · library.page · quiz.page · swipe-card · cases.page · case-editor
│   └── settings/  settings.page (IA) · detectors-card · retention-card
└── app.routes.ts
```

| Tela | Quem | O que tem |
|---|---|---|
| Analisar | todos | Caixa grande "Cole aqui a mensagem, o link, o boleto ou o Pix", botões Foto · PDF · QR, tipo detectado ao colar |
| Resultado | todos | Golpômetro, mensagem grifada, sinais, raio-X (boleto/Pix/link), o que fazer, 🔊 Ouvir, 🙋 Perguntar pro guardião. Depois do prazo de guarda, no lugar da mensagem: "O texto, os prints e o raio-X foram apagados em {data}…", e o veredito e os sinais seguem |
| Histórico | todos | Lista com a cor do veredito |
| Pedidos de ajuda | guardião | Caixa com respostas de um toque e nota |
| Minhas respostas | protegido | O que o guardião respondeu |
| Golpe ou não? (`/aprender/quiz`) | todos | Uma mensagem por vez: arrastar para a esquerda é golpe, para a direita não é, com botões grandes e setas do teclado fazendo o mesmo. Depois: "Acertou!" ou "Quase!", o golpe, o porquê, "Ouvir" e o link para a biblioteca. Sequência de acertos e recorde de cada membro. Carta de caso real vem com o selo "Caso real da família" |
| Casos reais (`/aprender/casos`) | guardião | As mensagens suspeitas da família já mascaradas, para revisar: texto, resposta certa e porquê editáveis; aviso do que ainda é pessoal e pedido para conferir nomes; "Pôr no quiz" (salva antes o que mudou), "Salvar" e "Descartar" (ou "Tirar do quiz") |
| Biblioteca (`/aprender/golpes`) | todos | Os 12 golpes: como funciona, sinais, o que fazer, com "Ouvir". O resultado leva direto ao golpe dele (`/aprender/golpes/{tipo}`) |
| Aprender | todos | Aba da barra de baixo (no lugar de "Conta", que segue no menu do topo): biblioteca e quiz; para o guardião, também os casos reais, com quantos esperam revisão |
| Painel (`/painel`, no menu da conta) | guardião | Os golpes evitados no mês em destaque, com as mensagens conferidas e as com alerta. Para 3, 6 ou 12 meses: as análises por mês, empilhadas por veredito (golpe provável embaixo), com legenda de cor, ícone e nome, o mês inteiro ao passar o mouse, focar ou tocar, e "Ver em tabela"; os tipos de golpe e as marcas mais imitadas em barras, com a fatia de cada um nas mensagens com alerta. Só números, nenhuma mensagem |
| Ajustes da família (`/ajustes`, no menu da conta) | guardião | IA ligada ou não e o uso do dia; "Detectores" em três grupos que abrem (na mensagem, nos links, no boleto e no Pix), cada grupo dizendo quantos estão desligados ou com outro peso, e cada detector com liga/desliga, peso (de 0,25× a 2×) e em quantas análises achou algo nos últimos 90 dias. Se salvar falhar, a linha volta como estava. "Por quanto tempo guardar as mensagens": 30 dias, 90 dias (padrão), 6 meses ou 1 ano. Um prazo que apagaria algo agora pede confirmação antes, dizendo quantas análises perdem o texto, os prints e o raio-X na próxima limpeza ("Apagar e guardar por 30 dias" ou "Cancelar"); os outros salvam na hora |
| Família | guardião | Membros e convites |

**Componentes que fazem a diferença:**

- `GolpometerComponent`: meia-lua em SVG com ponteiro animado e as três faixas de cor.
- `HighlightedTextComponent`: quebra o texto pelos spans e grifa cada trecho com a cor da severidade; toque mostra o porquê (`<mark>` + `aria-describedby`).
- `FindingHostComponent`: registro `kind → componente` (`BOLETO → BoletoXray`, `PIX → PixXray`, `LINK → LinkXray`) com `NgComponentOutlet`. Achado novo = componente novo + uma linha no registro (OCP também no front).
- `BoletoXrayComponent`: os 47 dígitos em blocos coloridos (banco, moeda, DVs, vencimento, valor) com legenda.
- `PixXrayComponent`: um "recibo" com "Você pagaria **R$ X** para **NOME** em **CIDADE**", tipo de chave e selo do CRC.
- `SwipeCardComponent` (no `learn`, só o quiz usa): carta de arrastar com pointer events (dedo, caneta ou mouse; mexer na vertical continua rolando a página), carimbo do lado que vai ganhar e setas do teclado; a página põe os botões, que são o caminho principal.
- `SpeakButtonComponent`: `speechSynthesis` com voz pt-BR.
- `VerdictColumns` e `RankedBars` (no `family`, só o painel usa): gráficos em HTML e CSS, sem biblioteca. Colunas de no máximo 24 px, retas na base e arredondadas no topo, 2 px de fundo entre as partes; o total só no mês atual; eixo com números redondos. As cores do veredito são de status (vermelho, âmbar, cinza de "não deu para analisar", verde) e as vizinhas na coluna foram conferidas para daltonismo. O detalhe do mês fica ao lado da coluna, do lado com mais espaço; num gráfico estreito (celular), no alto, em duas colunas.

**Enviar arquivos:** na tela "Analisar", "Tirar foto" abre a câmera do celular (`<input capture>`, só em tela de toque) e "Escolher print ou PDF" abre a galeria ou os arquivos; no computador, colar um print (Ctrl+V) também vale. Cada arquivo mostra prévia, tamanho e botão de tirar. A tela confere antes os mesmos limites da API (3 arquivos, 10 MB, JPG/PNG/WebP/PDF), fica com os bons e diz o que há de errado com os outros. Com arquivo a análise vai em multipart; só texto continua em JSON. O resultado lista os arquivos (cada um abre o original) e avisa que o texto lido dos prints pode ter uma letra ou um número trocado.

**PWA:** `manifest.webmanifest` com `share_target` por **POST** multipart para `/compartilhar` (campos `title`, `text`, `url` e `files`, só JPG, PNG, WebP e PDF). O service worker é o `sw.js`, que registra o próprio `fetch` antes de importar o do Angular (`ngsw-worker.js`): pega o `POST /compartilhar`, guarda os arquivos e o texto no Cache Storage e redireciona (303) para `/compartilhar?recebido=1`. A página lê o que foi guardado, apaga na hora (e ignora o que tiver mais de 10 minutos) e cria a análise pela API normal, com CSRF; se um arquivo não puder ir (tipo, tamanho, mais de 3), abre a tela "Analisar" já preenchida, mostrando qual. Texto puro continua como antes: a página tira o texto da barra de endereço na hora e o nginx não registra essa rota no log. Sem service worker, o nginx responde o `POST` com 303 para `/compartilhar?falhou=1`, e a página explica. Fora isso, o service worker guarda só o app, nunca respostas da API. Ícones gerados por `frontend/scripts/make-icons.mjs`. Funciona no Chrome do Android com o app instalado; iPhone não tem share target. Quem instalou antes do Marco 5 recebe o novo `share_target` quando o Chrome atualiza o app instalado (pode levar um dia); reinstalar resolve na hora.

**Identidade visual:** cara de placa de trânsito brasileira, só no modo claro. O veredito aparece numa placa: vermelha com filete branco (como a de "pare") para "golpe provável", amarela de advertência com filete preto para "suspeito", verde de indicação para "nenhum sinal" e branca enquanto analisa; as mesmas placas pequenas marcam o histórico, os pedidos de ajuda e a gravidade de cada sinal. O azul das placas de serviço é a cor do próprio app (nome, menu, botões). Texto em **Atkinson Hyperlegible** (feita para baixa visão), títulos em **Overpass** (livre, inspirada nas letras das placas de rodovia), alvos de toque grandes, modos "letra grande" e "alto contraste" por usuário.

## 14. Infraestrutura

- **Compose `scam-radar`:** `db` (postgres:17), `api` (JRE 25 glibc + Claude Code CLI + Tesseract com o modelo `por`, também instalado no CI), `web` (nginx com o Angular e proxy de `/api`; `proxy_buffering off` na rota de SSE), `backup` (`pg_dump` na subida e a cada 24 h, guarda 30, igual ao provas-app), `tunnel` (profile opcional: Cloudflare Tunnel ou Tailscale Funnel, conforme a decisão).
- **Porta 8050** na rede de casa; HTTPS pelo túnel para o celular fora de casa e para o PWA.
- `.env.example` com `DB_PASSWORD`, `MAIL_*`, `CLAUDE_CODE_OAUTH_TOKEN`, `SAFE_BROWSING_KEY` (vazias).
- **CI (GitHub Actions):** `mvn -B verify` (testes, ArchUnit, Modulith, Spotless, JaCoCo) + `npm ci && npm test && ng build`; Playwright nos fluxos principais. O benchmark do corpus (T8.5) é um dos testes do `verify` e derruba o build abaixo das metas. O relatório dele (`target/corpus-report.md`) vai para o resumo da execução, mesmo quando uma meta falha, e para o artefato `backend-reports`: as metas com ✅ ou ❌, as mensagens que erraram, cada detector e cada regra de combinação (em quantas mensagens rodou, em quantos golpes e em quantas legítimas achou algo, a precisão e as falhas) e, fechada num `<details>`, a tabela de todas as mensagens.
- **Actuator (RNF08):** `/api/actuator/health` aberto (o healthcheck da imagem da API usa `/health/readiness`); o indicador de e-mail só entra com `MAIL_ENABLED=true`, para um SMTP ausente não derrubar o status. `/api/actuator/metrics` só para o guardião, com dois medidores (`AnalysisMetrics`):
  - `scamradar.detector.run`: tempo de cada detector em cada análise, com as tags `detector`, `status` (`ok`, `error` ou `timeout`) e `found` (se levantou sinal). Ex.: `/api/actuator/metrics/scamradar.detector.run?tag=detector:LINK_YOUNG_DOMAIN&tag=status:timeout`.
  - `scamradar.analysis.first.verdict`: do início da análise até o primeiro veredito, antes da IA, com a tag `input` (`text` ou `files`) e os percentis 50 e 95 em `scamradar.analysis.first.verdict.percentile` (RNF02: p95 abaixo de 3 s para texto).
  Ficam na memória desde a subida do container; as tags levam ids e resultados, nunca conteúdo. O acerto de cada detector no corpus fica no relatório do benchmark.

## 15. Segurança e privacidade

- Sessão por cookie `HttpOnly`/`Secure`/`SameSite=Lax`, CSRF, limite de tentativas de login (padrão do cartao-app).
- O compartilhamento de texto é um `GET /compartilhar` atendido pelo Angular: a análise é criada pela API normal, com CSRF. O texto passa pela URL só até a página abrir (sai da barra na hora e fica fora do log do nginx). Arquivos compartilhados chegam por `POST` ao service worker, ficam no Cache Storage do próprio celular só até a página mandá-los pela API (com CSRF) e são apagados em seguida; não há exceção de CSRF.
- **Cabeçalhos de segurança** (CSP, X-Frame-Options...) num arquivo só, incluído em todo `location` do nginx que define cabeçalhos próprios: o nginx descarta os herdados nesse caso.
- **Autorização no serviço**, não só na rota: protegido só enxerga o que é dele; guardião enxerga a família.
- **Anti-SSRF:** `SafeHttpClient` (§8). Os servidores RDAP e o Safe Browsing são endereços fixos ou vindos do bootstrap oficial da IANA.
- **Uploads:** tipo conferido pelos bytes (assinatura do arquivo), tamanho máximo, nome gerado (uuid), fora da pasta pública, PDF com no máximo 5 páginas.
- **Dados:** conteúdo bruto (texto, prints e raio-X) com retenção escolhida pelo guardião (padrão 90 dias, §11); SHA-256 do conteúdo para reaproveitar análise repetida; backups como nos outros apps.
- **XSS:** texto analisado e saída da IA sempre como texto, nunca `innerHTML`; CSP no nginx.
- **Logs:** ids e códigos de sinal, nunca o texto da mensagem, chave Pix, CPF ou e-mail.
- **Casos reais no quiz (RF39):** o rascunho nasce mascarado pelo `PiiMasker` (telefone, CPF/CNPJ, e-mail, código e chave Pix, valores e os nomes comuns de `education/person-names.yml`; o link fica só com o site, que é a lição) e só o guardião o vê, como já vê as análises da família. Entra no quiz só aprovado por ele, e a aprovação é recusada enquanto sobrar telefone, documento, e-mail ou Pix; nomes ficam para os olhos do guardião, e a tela pede para conferir. Aprovada, a carta perde o vínculo com a análise; o rascunho some junto com ela.

## 16. Estratégia de testes

| Nível | O quê | Ferramentas |
|---|---|---|
| Unitário (a maioria) | Parsers (boleto, Pix, CPF/CNPJ, URL), detectores, pontuação, regras | JUnit, AssertJ |
| Propriedade | Boleto válido gerado sempre passa; trocar 1 dígito sempre falha um DV; CRC pega qualquer troca de 1 caractere; `parse(format(x)) == x`; score monotônico | jqwik |
| Contrato | `SignalDetectorContract`: todo detector herda (não lança, span dentro do texto, determinístico) | JUnit (classe abstrata) |
| Fatia | Controllers e repositórios com Postgres de verdade | `@WebMvcTest`, `@DataJpaTest` + Testcontainers |
| Módulo | Fronteiras e eventos | `ApplicationModules.verify()`, `@ApplicationModuleTest` + `Scenario` |
| Arquitetura | Controller não acessa repository; sem ciclos; `payment` e `analysis.spi` sem Spring/JPA; nomes | ArchUnit |
| Integração externa | RDAP, Safe Browsing, Claude (fake), SMTP | servidor falso com o `HttpServer` do JDK, fakes, GreenMail |
| Corpus | Mensagens rotuladas (golpe/legítima) em `src/test/resources/corpus/`; relatório de precisão, recall e acerto por detector; CI falha se o recall de golpe < 90%, o falso positivo > 10% ou o tipo de golpe certo < 85% | JUnit parametrizado |
| Mutação | `payment` e `analysis.scoring` ≥ 80% | PIT |
| Front | Componentes e stores; fluxos "colar → veredito" e "pedir ajuda → responder" | Vitest, Playwright |

## 17. Decisões (ADR resumido)

| # | Decisão | Motivo |
|---|---|---|
| 01 | Monólito modular (Spring Modulith), não microsserviços | Uma família, um servidor; fronteiras garantidas por teste, sem custo de rede |
| 02 | Camadas simples dentro de cada módulo, não hexagonal completa | Preferência do Erick (customer-api); interfaces só nas bordas e nos pontos de extensão |
| 03 | Detectores como plug-ins (`List<SignalDetector>`) | Open/closed de verdade: detector novo não mexe no pipeline |
| 04 | IA é um detector com teto, nunca o juiz | Explicável e resistente a prompt injection |
| 05 | Pontuação noisy-OR com faixas | Explicável, monotônica, fácil de testar |
| 06 | Nunca abrir links suspeitos | Segurança: só RDAP, Safe Browsing e `HEAD` opcional |
| 07 | Postgres + `jsonb` para achados | Cada tipo de raio-X tem formato próprio |
| 08 | Catálogos em YAML versionado (padrões, regras, marcas iniciais) | Ajustar regra sem mexer em código; o corpus diz se piorou |
| 09 | PWA, não app nativo | Um código só; Share Target no Android |
| 10 | SSE, não WebSocket | O fluxo é só servidor → cliente; mais simples e passa por proxy |

## 18. Riscos

| Risco | Mitigação |
|---|---|
| Falso negativo dá falsa segurança | Nunca dizer "seguro"; botão de ajuda sempre visível; corpus no CI |
| Falso positivo irrita e faz ignorar | Corpus com mensagens legítimas (banco, Correios e lojas de verdade); pesos ajustáveis |
| Golpes mudam rápido | Catálogo em YAML editável, IA para o que é novo, casos reais viram padrões |
| Prompt injection na mensagem analisada | IA com teto, saída validada, conteúdo como dado |
| PC desligado = mãe sem resposta | Decisão de hospedagem (VPS) e aviso offline no service worker |
| Share Target exige HTTPS e Android | Túnel HTTPS; no iPhone, colar ou print |
| RDAP lento ou fora | Cache, timeout e "não verificado" |
| OCR ruim em print | OCR é Should; texto lido por OCR só vale com dígito verificador ou CRC batendo, e endereço oficial mal lido fica de fora (§4.4); spike com prints reais decide se a visão do Claude entra; dá para colar o texto |
| Escopo grande | Marcos que terminam usáveis; MVP = Marcos 0–4 |
