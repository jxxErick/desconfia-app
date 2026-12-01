# Desconfia — Padrões de código

> **Versão:** 0.1 · **Data:** 01/12/2026 · Vale para backend e frontend.
> Baseado na pesquisa (fontes no fim), nas suas preferências (camadas simples, código em inglês, UI em pt-BR) e no que funcionou nos outros apps.

---

## 1. Arquitetura em uma página

- **Monólito modular:** 1 módulo = 1 funcionalidade = 1 pacote direto sob `br.dev.erick.scamradar`.
- **Dentro do módulo:** sempre as mesmas pastas: `controller/ → service/ → repository/`, `model/`, `dto/`, `config/`; quando precisa, `parser/` (texto → modelo) e `detector/`. `@Service` termina em `Service`, `@RestController` em `Controller`, repositório em `Repository`; tudo checado pelo ArchUnit.
- **Fronteiras verificadas no build:** Spring Modulith (`ApplicationModules.verify()`) + ArchUnit.
- **Módulos conversam por:** (1) API pública (tipos na raiz do pacote do módulo), (2) SPI (`analysis::spi`), (3) eventos (`@ApplicationModuleListener`).
- **Por que não hexagonal completa:** no customer-api ela ficou bagunçada. Ficamos com o ganho dela (bordas externas atrás de interfaces) sem a cerimônia (ports e adapters em todo lugar).

## 2. SOLID no Desconfia

### S — Responsabilidade única
Uma classe, um motivo para mudar.

```java
final class BoletoLineParser {                     // text -> value object
    BoletoLine parse(String raw) { ... }
}

final class CheckDigits {                          // math only
    static int mod10(String digits) { ... }
    static int mod11(String digits) { ... }
}

@Service
class BoletoInspector {                            // assembles the x-ray
    BoletoFinding inspect(BoletoLine line) { ... }
}
```
❌ Um `BoletoService` que lê o PDF, valida DV, consulta o banco, salva e manda e-mail.

### O — Aberto para extensão, fechado para modificação
Comportamento novo entra como **classe nova**, não como `if` novo.

```java
@Component
final class PixReceiverMismatchDetector implements SignalDetector { ... }   // new file, nothing else changes

@Service
class DetectorRunner {
    private final List<SignalDetector> detectors;  // Spring injects every implementation
    ...
}
```
❌ `switch (type) { case "pix" -> ...; case "boleto" -> ... }` dentro do pipeline. Também vale para dados: padrões de texto e regras de combinação ficam em YAML.

### L — Substituição de Liskov
Qualquer implementação tem que poder entrar no lugar da outra sem surpresa. Aqui isso vira **teste de contrato**:

```java
abstract class SignalDetectorContract {

    protected abstract SignalDetector detector();

    @Test
    void neverThrowsOnEmptyEvidence() {
        assertThatCode(() -> detector().detect(Evidence.empty())).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")
    void keepsSpansInsideTheText(String text) {
        var detection = detector().detect(Evidence.of(text));
        assertThat(detection.signals())
                .extracting(Signal::span)
                .filteredOn(Objects::nonNull)
                .allSatisfy(span -> assertThat(span.end()).isLessThanOrEqualTo(text.length()));
    }

    @ParameterizedTest
    @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")
    void isDeterministic(String text) {
        assertThat(detector().detect(Evidence.of(text))).isEqualTo(detector().detect(Evidence.of(text)));
    }
}

class PixReceiverMismatchDetectorTest extends SignalDetectorContract { ... }
```
O mesmo vale para `NotificationChannel` e `DomainRegistry`: o fake dos testes e o real cumprem o mesmo contrato.

### I — Segregação de interfaces
Interfaces pequenas, do tamanho de quem usa.

```java
public interface DomainRegistry { Optional<DomainInfo> lookup(RegistrableDomain domain); }
public interface UrlReputation { Reputation check(URI url); }
```
❌ Um `LinkService` com 15 métodos que todo teste precisa mockar inteiro. No front: componente de apresentação recebe só os `input()` de que precisa, não o objeto inteiro da análise.

### D — Inversão de dependência
Quem tem a regra importante define a abstração; os detalhes dependem dela.

```java
// payment depends on analysis::spi; analysis never imports payment
@ApplicationModule(allowedDependencies = {"analysis::spi", "brand", "shared"})
package br.dev.erick.scamradar.payment;
```
Toda borda externa (RDAP, Safe Browsing, Claude, OCR, SMTP) fica atrás de uma interface do módulo que usa, então os testes rodam sem rede, com fakes.

## 3. Clean code no dia a dia

1. **Nomes que contam a intenção:** `isOverdue(today)`, não `check()`; nada de `data`, `info`, `manager`, `util` genéricos. Código em inglês, texto ao usuário em pt-BR.
2. **Funções pequenas que fazem uma coisa** (alvo ~20 linhas) e um nível de abstração por função.
3. **Sem parâmetro booleano de controle:** `notify(user, Channel.EMAIL)` em vez de `notify(user, true)`.
4. **Guard clauses** no lugar de `if` aninhado; retorno cedo.
5. **Imutável por padrão:** `record`, `List.copyOf`, campos `final`. Entidade JPA muda só por método com nome de negócio (`helpRequest.answer(SCAM, note)`), nunca por setter solto.
6. **Sem número mágico:** `CRITICAL_FLOOR = 85`, faixas em `VerdictBands`, limites em `@ConfigurationProperties`.
7. **`null`:** pacotes `@NullMarked` (JSpecify); `Optional` só em retorno; coleção vazia em vez de `null`.
8. **Exceções:** de negócio (`InvalidBoletoLineException`) viram Problem Details em pt-BR num `@RestControllerAdvice`; nunca `catch (Exception e) {}`. No pipeline, falha de detector vira `DetectorRun.ERROR` + log.
9. **Comentário:** curto, em inglês, só o *porquê* (`// FEBRABAN restarted the factor at 1000 on 2025-02-22`). Se precisa explicar *o quê*, renomeie ou extraia.
10. **Log sem dado pessoal:** nunca o texto da mensagem, chave Pix, CPF ou e-mail; logue ids e códigos de sinal.
11. **Sem código morto**, sem `TODO` órfão, sem `System.out`.
12. **Classes coesas** (alerta acima de ~200 linhas) e Lei de Deméter: `analysis.verdict()`, não `analysis.getScore().getBand().getLabel()`.

## 4. Java

Código em **Java 21** (LTS; o JDK local é o 23), rodando no **JRE 25** da imagem Docker, como no provas-app.

- `record` para DTO, value object, evento e configuração; validação no construtor compacto.
- `sealed` + `switch` com pattern matching para hierarquias fechadas **dentro** de um módulo, sem `default`, para o compilador avisar quando faltar um caso:

```java
public sealed interface PixKey permits Cpf, Cnpj, Phone, Email, RandomKey {}

String label(PixKey key) {
    return switch (key) {
        case Cpf cpf -> "CPF (pessoa física)";
        case Cnpj cnpj -> "CNPJ (empresa)";
        case Phone phone -> "Telefone";
        case Email email -> "E-mail";
        case RandomKey randomKey -> "Chave aleatória";
    };
}
```
- `var` só quando o tipo é óbvio pelo lado direito.
- Text blocks para prompts e SQL longos.
- `Stream.toList()`; stream sem efeito colateral.
- Threads virtuais ligadas (`spring.threads.virtual.enabled=true`).
- Nada de recurso em *preview*.

## 5. Spring Boot 4 / Spring 7

- Injeção **só por construtor** (classe com um construtor dispensa `@Autowired`).
- Controller magro: `@Valid` em DTO `record`, chama um serviço, devolve DTO. Nunca devolve entidade JPA.
- `@Transactional` no serviço; `readOnly = true` nas leituras.
- Configuração em `@ConfigurationProperties` com `record` + `@Validated` (`scamradar.detectors.timeout`, `scamradar.ai.daily-limit`).
- Clientes HTTP: interfaces `@HttpExchange` sobre `RestClient` (registradas com `@ImportHttpServices`), timeouts explícitos; resiliência com `@Retryable` e `@ConcurrencyLimit` do próprio Spring 7 (`@EnableResilientMethods`), sem biblioteca extra.
- Erros: `ProblemDetail` com `title` e `detail` em pt-BR e `type` estável.
- Eventos entre módulos: `@ApplicationModuleListener`.
- Jackson 3: use wrapper (`Boolean`, `Integer`) em DTO de entrada quando o campo puder faltar (o gotcha do cartao-app).
- Flyway: uma migration por mudança; nunca editar migration já aplicada.

## 6. Angular 22

- Standalone, zoneless e OnPush (padrões do 22): não religar o zone.js.
- Estado com signals (`signal`, `computed`); `effect` só para integrar com o mundo de fora. Um *store* por feature (`analysis.store.ts`), sem NgRx.
- `input()`, `output()`, `model()` e `inject()`; nada de decorators `@Input()` em código novo.
- Signal Forms (estável no 22) nos formulários.
- `@if`/`@for` com `track`; lógica fora do template (`computed`).
- Páginas (falam com a API) separadas de componentes de apresentação (só inputs e outputs).
- API tipada com interfaces que espelham os `record`s; (S) geradas do OpenAPI do springdoc.
- Rotas lazy por feature; guards por papel.
- Acessibilidade: `angular-eslint` com as regras de a11y de template, contraste AA, tudo operável por teclado.
- TypeScript `strict`, sem `any`.

## 7. Testes

- **Pirâmide:** muitos unitários (parsers, detectores, pontuação, sem Spring, em milissegundos), alguns de fatia (`@WebMvcTest`, `@DataJpaTest` com Testcontainers), poucos de módulo (`@ApplicationModuleTest` + `Scenario` para eventos) e e2e (Playwright) só nos fluxos principais.
- **Nome conta o comportamento:** `rejectsLineWhenFieldCheckDigitIsWrong()`; `@DisplayName` em pt-BR quando ajudar.
- Arrange / Act / Assert, um comportamento por teste, AssertJ.
- Mock só em borda (rede, IA, e-mail), de preferência fake (`InMemoryDomainRegistry`). Nunca mockar value object.
- Banco de verdade (Testcontainers + Postgres), não H2.
- Builders de dados de teste: `aBoleto().bank("341").amount("150.00").build()`.
- **Especiais deste projeto:** contrato dos detectores, propriedades nos parsers (jqwik), mutação (PIT ≥ 80% em `payment` e `analysis.scoring`), corpus com precisão e recall.
- **Cobertura (JaCoCo):** ≥ 90% em `payment` e `analysis`, ≥ 75% no geral. Cobertura é piso, não objetivo; quem mede a qualidade do teste é a mutação.

## 8. Git e PR (o seu padrão)

- Conventional commits com descrição curta em inglês: `feat: add boleto due date factor rollover`.
- Neste projeto os commits vão **direto na `master`** (decisão do Erick em 01/12/2026): um commit por passo do [03-todo](03-todo.md), com push.
- Repo **público** (decisão do Erick em 01/12/2026): nada confidencial é versionado. `.env`, backups, uploads, chaves e mensagens reais ficam no `.gitignore`; o corpus dos testes é sintético. Sem trailer de coautoria do Claude.
- PR pequeno, com o que muda, como testar e print quando for tela.

## 9. Definition of Done

- [ ] Testes passando (`mvn verify` e `npm test`), inclusive ArchUnit e Modulith
- [ ] Detector novo herda o `SignalDetectorContract`
- [ ] Nenhum dado pessoal em log; textos de UI em pt-BR
- [ ] Spotless aplicado; sem warning novo do compilador (e do NullAway, se ligado)
- [ ] Migration Flyway quando mexer no banco; RF marcado no 03-todo
- [ ] Tela nova testada com 360 px de largura e com letra grande

## 10. Ferramentas no build

| Ferramenta | Para quê | Quando roda |
|---|---|---|
| Spotless (palantir-java-format) + Prettier | Formatação | `mvn verify` / pre-commit |
| ArchUnit 1.5 + Spring Modulith 2.2 `verify()` | Fronteiras e regras de arquitetura | `mvn verify` |
| JaCoCo | Cobertura mínima | `mvn verify` |
| PIT | Qualidade dos testes (mutação) | Sob demanda + CI semanal |
| Error Prone + NullAway (S) | Bugs comuns e null-safety com JSpecify | Compilação |
| Dependabot | Dependências | Semanal |
| Testcontainers 2 · `HttpServer` do JDK · GreenMail | Integrações reais e simuladas | Testes |

## 11. Referências da pesquisa

**Versões** (consultadas em 01/12/2026 no Maven Central e no npm): Spring Boot 4.2.0, Spring Modulith 2.2.0, ArchUnit 1.5.1, Testcontainers 2.0.5, ZXing 3.5.4, springdoc 3.2.1, Angular 22.3.0.

**Arquitetura e Spring**
- [Spring Modulith — fundamentos (módulos, internos, named interfaces)](https://docs.spring.io/spring-modulith/reference/2.0.3/fundamentals.html)
- [Migrando para monólito modular com Spring Modulith (JetBrains)](https://blog.jetbrains.com/idea/2026/02/migrating-to-modular-monolith-using-spring-modulith-and-intellij-idea/)
- [Feature-based modular code organization in Java (ELCA)](https://medium.com/elca-it/feature-based-modular-code-organization-in-java-e4b611d6c103)
- [Package by layer × package by feature (e onde entram clean e hexagonal)](https://jshingler.github.io/blog/2025/10/25/package-by-feature-vs-clean-architecture)
- [ArchUnit — guia do usuário](https://www.archunit.org/userguide/html/000_Index.html) · [Introdução (Baeldung)](https://www.baeldung.com/java-archunit-intro)
- [Resiliência nativa no Spring 7: @Retryable, @ConcurrencyLimit](https://spring.io/blog/2025/09/09/core-spring-resilience-features/) · [Referência](https://docs.spring.io/spring-framework/reference/core/resilience.html)
- [Spring 7 e null-safety com JSpecify (heise)](https://heise.de/-11078745)
- [Spring Boot 4: tudo que mudou, inclusive @ImportHttpServices (Dan Vega)](https://www.danvega.dev/blog/2025/11/24/spring-boot-4-is-here)
- [Spring Boot 4.2 (blog do Spring)](https://spring.io/blog/2026/09/25/spring-boot-4-2-0-M2-available-now/) · [Spring 7 e Boot 4 com o time do Spring (InfoQ)](https://infoq.com/articles/spring-team-spring-7-boot-4)

**Projetos de referência**
- [ddd-by-examples/library](https://github.com/ddd-by-examples/library): monólito modular com DDD e testes de arquitetura
- [Spring PetClinic (comunidade)](https://spring-petclinic.github.io) · [fork com Spring Modulith](https://github.com/KirinDev/spring-petclinic-modulith)
- [abchau/spring-petclinic](https://github.com/abchau/spring-petclinic): a mesma app em camadas, hexagonal, DDD, clean e onion
- [cer/modular-monolith-examples](https://github.com/cer/modular-monolith-examples-customers-and-orders/blob/main/README.adoc)

**Angular**
- [Angular v22 (InfoQ)](https://infoq.com/news/2026/08/angular-v22-released) · [Angular 21 sem zone.js (heise)](https://heise.de/-11086368)
- [Web Share Target API (Chrome)](https://developer.chrome.com/docs/capabilities/web-apis/web-share-target) · [Status no Safari (WebKit bug 194593)](https://bugs.webkit.org/show_bug.cgi?id=194593)

**Domínio**
- [Manual do BR Code (Banco Central)](https://www.bcb.gov.br/content/estabilidadefinanceira/spb_docs/ManualBRCode.pdf)
- [Participantes do STR, códigos dos bancos (BCB, CSV)](https://www.bcb.gov.br/content/estabilidadefinanceira/str1/ParticipantesSTR.csv)
- [Fator de vencimento a partir de 22/02/2025 (manual Santander)](https://cms.santander.com.br/sites/WPS/documentos/arq-cobranca-barras-port-jul22/25-05-06_134319_codigo-de+barras-santander-abril-2025-v36-ptbr.pdf) · [O "bug do milênio" dos boletos (Baguete)](https://www.baguete.com.br/noticias/boletos-tem-repeteco-do-bug-do-milenio)
- [RDAP, respostas JSON (RFC 9083)](https://www.rfc-editor.org/rfc/rfc9083.html) · RDAP do registro.br (`https://rdap.registro.br/domain/…`) · [Bootstrap da IANA](https://data.iana.org/rdap/dns.json)
- [Cartilha de golpes do CERT.br](https://cartilha.cert.br/fasciculos/golpes-evite-fraudes/fasciculo-golpes-evite-fraudes.pdf)
