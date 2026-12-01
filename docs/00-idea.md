# Desconfia — A ideia

> **Versão:** 0.1 · **Data:** 01/12/2026 · **Status:** proposta para aprovação
> **Próximos documentos:** [01-requirements.md](01-requirements.md) → [02-design.md](02-design.md) → [03-todo.md](03-todo.md) · Padrões: [04-code-standards.md](04-code-standards.md)

---

## 1. Em uma frase

Um **raio-X de golpes para a família**: a mãe compartilha a mensagem suspeita do WhatsApp (ou o boleto, o Pix, o print) e em segundos vê o **Golpômetro**, **os trechos suspeitos grifados na própria mensagem** e o que fazer agora. Se ficar na dúvida, um toque em **"Perguntar pro Erick"** e o caso chega para você já analisado.

## 2. O problema

| Dado | Fonte |
|---|---|
| ~34 bilhões de tentativas de golpe contra brasileiros em um ano (mar/2025–fev/2026); 16,5 milhões perderam dinheiro; ~R$ 21,2 bi de prejuízo (média de R$ 1.287 por vítima) | GASA, *O Estado dos Golpes no Brasil 2026* |
| **40% das vítimas só perceberam o golpe depois que outra pessoa ou instituição avisou** | idem |
| 24 milhões de vítimas de golpes com Pix ou boleto falso | Datafolha / Fórum Brasileiro de Segurança Pública |

O dado dos 40% é o coração da ideia: **golpe se desmonta quando alguém de confiança olha junto**. O Desconfia faz esse "olhar junto" acontecer na hora, primeiro com a máquina e depois com você.

Golpes que ele precisa entender (todos bem brasileiros):

- **Falso parente / número novo:** "Oi mãe, troquei de número, salva esse… consegue me fazer um Pix?"
- **Boleto adulterado:** o PDF tem o logo do banco certo, mas a linha digitável foi trocada para outro banco (os 3 primeiros dígitos entregam).
- **QR de Pix "da loja"** que, decodificado, paga uma pessoa física em outra cidade.
- **Falsa central do banco, taxa dos Correios, "valores a receber", emprego de curtir vídeos.**
- **Clonagem de WhatsApp:** "me passa o código de 6 dígitos que chegou por SMS".

## 3. Como funciona

```
 1. MANDA                         2. RAIO-X (em paralelo, ao vivo)          3. DECIDE COM AJUDA
 ─────────────────────            ─────────────────────────────────         ─────────────────────────
 compartilhar do WhatsApp   ──►   mensagem: urgência, "número novo",   ──►  Golpômetro 0–100
 colar texto / Pix / linha        pedido de código, marca citada            trechos grifados + porquê
 foto, print, PDF, QR             links: domínio novo? imita marca?         "o que fazer agora"
                                  boleto: DVs, banco, código de barras      🔊 ouvir a explicação
                                  Pix: quem recebe de verdade, CRC          🙋 perguntar pro guardião
                                  IA (opcional): contexto + explicação
```

E uma **Escola anti-golpe**: quiz "Golpe ou não?" de deslizar cartas (com casos reais da própria família, anonimizados) e uma biblioteca de golpes.

## 4. O que já existe e por que o Desconfia é diferente

| Ferramenta | O que faz | O que não faz |
|---|---|---|
| GolpeZero (app brasileiro) | IA analisa mensagens e links colados | Não decodifica boleto nem Pix; sem modo família; a IA é o único juiz |
| Norton Genie / Bitdefender Scamio | IA anti-golpe para texto, print e link (o Scamio até no WhatsApp) | Pensados para EUA/Europa: não entendem boleto, Pix, gov.br nem os golpes daqui |
| Verificador da NordVPN | Checa um link | Só link |
| Anjo da Guarda (2022) | Cruzava o código de barras do boleto com a descrição | Só boleto; notícia antiga |
| App do banco | Mostra o beneficiário na hora de pagar | Só no fim; não explica a mensagem que levou até ali |

**Diferenciais:**

1. **Raio-X determinístico de boleto e Pix**: matemática, não opinião. Dígitos verificadores (módulo 10/11), CRC16 do BR Code, banco pelo cadastro oficial do Banco Central, recebedor real do QR.
2. **Explicável:** cada sinal aponta o trecho e o motivo. A IA é *um* detector entre ~25, com teto, nunca o juiz único.
3. **Modo família:** protegidos ↔ guardião, com respostas de um toque ("É golpe", "Pode seguir", "Me liga").
4. **Educação com casos reais** da própria família, anonimizados.
5. **Privacidade:** roda na sua casa; links suspeitos **nunca são abertos** (só a consulta pública do domínio); o texto só vai para a IA se ela estiver ligada.

## 5. Por que é um ótimo projeto para SOLID e clean code

Não é um CRUD com outra roupa:

| Princípio | Onde aparece de verdade |
|---|---|
| **S**ingle responsibility | Parser da linha digitável ≠ validador de DV ≠ quem monta o raio-X ≠ controller |
| **O**pen/closed | Detector novo = classe nova; o pipeline recebe `List<SignalDetector>` e nunca muda. Regras de combinação e padrões de texto ficam em YAML |
| **L**iskov | Todo detector passa num **teste de contrato** comum (não lança exceção, trecho dentro do texto, determinístico) |
| **I**nterface segregation | `DomainRegistry`, `UrlReputation`, `OcrProvider`, `NotificationChannel`: interfaces pequenas, uma coisa cada |
| **D**ependency inversion | O módulo de análise depende da abstração `SignalDetector`; boleto, Pix, links e IA dependem dele, nunca o contrário (verificado por teste) |

Também tem regra de negócio de verdade para testar bonito: a **virada do fator de vencimento do boleto em 22/02/2025**, boleto de concessionária com módulo 10 *ou* 11, **CNPJ alfanumérico** nas chaves Pix, TLV aninhado do BR Code, Public Suffix List para domínios `.com.br`.

## 6. O que a pesquisa trouxe (resumo; detalhes e links no [04](04-code-standards.md#11-referências-da-pesquisa))

- **Versões conferidas hoje** no Maven Central e no npm: Spring Boot **4.2.0**, Spring Modulith **2.2.0**, ArchUnit **1.5.1**, Testcontainers **2.0.5**, ZXing **3.5.4**, springdoc **3.2.1**, Angular **22.3.0** (ainda não existe Angular 23).
- **Arquitetura:** o que mais aparece hoje nos projetos de referência é o **monólito modular organizado por funcionalidade**, com o Spring Modulith verificando as fronteiras num teste. Dentro de cada módulo ficam **as camadas simples que você curtiu** (`controller/service/model/repository/dto`). A hexagonal do customer-api não se repete; fica só o que ela tinha de bom: serviços externos atrás de interfaces.
- **Projetos de referência estudados:** `ddd-by-examples/library` (monólito modular), Spring PetClinic e forks com Modulith, `abchau/spring-petclinic` (a mesma app em camadas, hexagonal e clean, ótimo para comparar), `cer/modular-monolith-examples`.
- **Spring 7 / Boot 4:** `@Retryable` e `@ConcurrencyLimit` nativos, null-safety com JSpecify, grupos de clientes HTTP (`@ImportHttpServices`), Problem Details.
- **Angular 22:** zoneless e OnPush por padrão, **Signal Forms estável**, Vitest.
- **Testes:** ArchUnit + `ApplicationModules.verify()`, Testcontainers, testes de contrato, testes de propriedade nos parsers, teste de mutação (PIT) e um **corpus de mensagens reais** que mede precisão e recall no CI.

## 7. Alternativas que considerei

| Ideia | Resumo | Por que ficou atrás |
|---|---|---|
| **Linha da Vida** | Exames de vários laboratórios num gráfico só: PDF → IA extrai → biomarcadores no tempo com faixa de referência, "mapa do corpo" e resumo de 1 página para a consulta | Muito útil para os pais, mas o núcleo é extração por IA (parecido com o provas-app) e dado de saúde é sensível |
| **Gincana** | Caça ao tesouro com QR codes espalhados e placar ao vivo no projetor, para a mãe usar na escola | Criativo e divertido, mas de uso esporádico |
| **Prontuário da Casa** | QR colado em cada eletrodoméstico: garantia, manual, manutenção ("filtro vence em 7 dias"), "a garantia acaba em 30 dias, teste tudo" e "consertar ou trocar?" | Útil, mas corre o risco de parecer um "todo com recorrência" |

O Desconfia ganhou porque é **útil toda semana**, protege a família, tem **domínio rico** (não é CRUD) e front criativo. E não achei nada no Brasil que junte raio-X de boleto/Pix com modo família.

## 8. O que preciso de você

1. **Aprovar a ideia** (ou trocar por uma das alternativas).
2. **Nome:** "Desconfia" (repo `desconfia-app`, compose `scam-radar`, pacote `br.dev.erick.scamradar`, porta 8050)?
3. **Onde roda:** PC de casa + túnel HTTPS (Tailscale Funnel ou Cloudflare Tunnel; o PC precisa estar ligado) **ou** uma VPS (sempre no ar). PWA e "compartilhar do WhatsApp" exigem HTTPS.
4. **IA:** mesmo esquema do Finanças (Claude Code CLI na imagem da API, com o token da assinatura)?
5. **O celular da mãe é Android?** O "compartilhar para o app" só existe no Android; no iPhone fica colar ou mandar print.

## Fontes

- Golpes no Brasil: [GASA 2026 (ES Hoje)](https://eshoje.com.br/brasil/2026/08/brasileiros-sofreram-cerca-de-34-bilhoes-de-tentativas-de-golpes-digitais-em-um-ano-aponta-estudo/) · [Sicoob](https://www.sicoob.com.br/web/sicoobcentralscrs/noticias/-/asset_publisher/xAioIawpOI5S/content/id/325352746) · [Fast Company Brasil (Datafolha/FBSP)](https://fastcompanybrasil.com/money/golpes-com-pix-e-boletos-falsos-atingem-24-milhoes-no-brasil/)
- Concorrentes: [GolpeZero](https://apps.apple.com/br/app/golpezero/id6754057548) · [Norton Genie](https://us.norton.com/products/genie-scam-detector) · [Bitdefender Scamio](https://www.bitdefender.com/en-sa/consumer/scamio) · [NordVPN](https://nordvpn.com/pt-br/scam-checker/) · [Anjo da Guarda (Baguete)](https://www.baguete.com.br/noticias/focado-em-ciberseguranca-aplicativo-brasileiro-busca-evitar-golpe-do-boleto-falso) · [Tom's Guide (comparativo)](https://www.tomsguide.com/computing/online-security/i-tried-3-ai-powered-scam-detectors-to-help-keep-me-safe-online-and-theres-a-clear-winner)
- Boleto adulterado: [Santander](https://www.santander.com.br/blog/boleto-falso) · [Idec](https://idec.org.br/idec-na-imprensa/nova-versao-do-golpe-do-boleto-faz-mais-vitimas)
