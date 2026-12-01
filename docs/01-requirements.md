# Desconfia — Requisitos

> **Versão:** 0.1 · **Data:** 01/12/2026 · **Status:** rascunho para revisão
> **Base:** [00-idea.md](00-idea.md) · **Próximo documento:** [02-design.md](02-design.md) → [03-todo.md](03-todo.md)

---

## 1. Contexto

| Hoje | Dor |
|---|---|
| A mãe recebe "Oi mãe, troquei de número" ou "Sua encomenda foi taxada" | Não sabe se é golpe; manda print pro Erick e fica esperando ele ver |
| Boleto chega por e-mail ou WhatsApp | Ninguém confere o código do banco nem o código de barras; o boleto adulterado é invisível a olho nu |
| QR de Pix "da loja" | Só dá para saber quem recebe depois de abrir o app do banco, já no meio do pagamento |
| O Erick recebe prints soltos | Analisa na mão, sem histórico, sem saber o que já foi visto |
| Os golpes mudam toda semana | Ninguém treina a família |

## 2. Objetivo

Um web app instalável no celular (PWA) que:

1. recebe conteúdo suspeito de vários jeitos (compartilhar, colar, foto, PDF, QR);
2. roda **detectores independentes** e mostra veredito, sinais grifados e o que fazer, em segundos;
3. **decodifica boleto e Pix** (raio-X) sem depender de IA;
4. usa IA (opcional) para contexto e explicação em linguagem simples;
5. liga os **protegidos** a um **guardião**;
6. ensina com quiz e biblioteca.

**Não é objetivo:** bloquear nada no celular, ler o WhatsApp sozinho, garantir que algo é seguro, substituir o banco ou a polícia, abrir links suspeitos.

## 3. Glossário

| Termo | Significado |
|---|---|
| **Análise** | Um envio (texto e/ou arquivos) e tudo que saiu dele: sinais, achados, pontuação, veredito, explicação |
| **Evidência** | O conteúdo já extraído e normalizado: texto + tokens (URLs, telefones, e-mails, sequências de dígitos, valores) + códigos lidos de imagem (QR, código de barras) |
| **Detector** | Uma checagem independente (ex.: "domínio criado há menos de 30 dias"). Plug-in: entra sem mexer no resto |
| **Sinal** | O que um detector encontrou: código, severidade (INFO, BAIXO, MÉDIO, ALTO, CRÍTICO), confiança (0–1), título, porquê e, se houver, o trecho do texto |
| **Achado** | Um raio-X estruturado (boleto, Pix, link) que o front desenha |
| **Regra de combinação** | Sinais que juntos valem mais (ex.: "número novo" + "pedido de Pix" = CRÍTICO) |
| **Golpômetro** | Pontuação de risco de 0 a 100 |
| **Veredito** | `NO_SIGNS` ("Nenhum sinal de golpe encontrado"), `SUSPICIOUS` ("Suspeito"), `LIKELY_SCAM` ("Golpe provável"), `INCONCLUSIVE` ("Não deu para analisar") |
| **Guardião** | Quem administra e responde os pedidos de ajuda (o Erick) |
| **Protegido** | Quem manda as mensagens para análise (a mãe, outros parentes) |
| **Pedido de ajuda** | Uma análise enviada ao guardião, com a resposta dele |
| **Marca** | Empresa ou órgão (banco, Correios, Receita, loja) com nomes, apelidos, domínios e telefones oficiais |
| **Linha digitável** | Os 47 (cobrança) ou 48 (concessionária/tributo) dígitos do boleto |
| **Fator de vencimento** | 4 dígitos da linha que viram a data de vencimento (recomeçou em 1000 em 22/02/2025) |
| **BR Code** | O conteúdo do QR Code / "Pix copia e cola" (padrão EMV) |
| **RDAP** | Protocolo público que diz, entre outras coisas, quando um domínio foi registrado |

## 4. Atores

| Ator | Pode |
|---|---|
| **Guardião** | Tudo: membros e convites, caixa de pedidos de ajuda, painel, configurações (marcas, detectores, IA, retenção) |
| **Protegido** | Analisar, ver o próprio histórico, pedir ajuda, ver as respostas, jogar o quiz, ler a biblioteca |
| **Claude** | Detector de contexto e redator da explicação (opcional; só recebe o que o guardião permitir) |
| **Serviços externos** | RDAP (registro.br e servidores indicados pela IANA), Google Safe Browsing (opcional), SMTP |

## 5. Requisitos funcionais

Prioridade: **M** = Must (MVP) · **S** = Should · **C** = Could (backlog).

### Entrada

| ID | Requisito | Prior. |
|---|---|---|
| RF01 | Colar texto livre (mensagem, link, linha digitável, Pix copia e cola), com detecção do tipo enquanto cola ("Parece um boleto") | M |
| RF02 | Enviar imagem (print, foto) e PDF: JPG, PNG, WebP ou PDF até 10 MB | M |
| RF03 | Ler QR Code e código de barras de imagem e PDF (Pix e boleto) | M |
| RF04 | Compartilhar direto do WhatsApp ou da galeria para o app (PWA Share Target, Android) | S |
| RF05 | Ler o texto de prints (OCR) | S |
| RF06 | Ler QR pela câmera ao vivo | C |

### Análise

| ID | Requisito | Prior. |
|---|---|---|
| RF07 | Pipeline de detectores independentes; detector com erro ou lento (timeout) não derruba a análise e aparece como "não verificado" | M |
| RF08 | Detectores de mensagem: pedido de senha ou código (CRÍTICO), urgência/ameaça, "troquei de número", marca ou autoridade citada, dinheiro fácil, pedido de pagamento, número estrangeiro | M |
| RF09 | Regras de combinação declarativas (ex.: "número novo" + "pedido de Pix" = CRÍTICO) | M |
| RF10 | Golpômetro 0–100 e veredito. CRÍTICO com confiança alta força "Golpe provável". **Nunca exibe "seguro"**: no máximo "Nenhum sinal de golpe encontrado" | M |
| RF11 | Trechos da mensagem grifados, cada um com o motivo | M |
| RF12 | "O que fazer agora" conforme o tipo de golpe | M |
| RF13 | Resultado ao vivo: cada detector aparece quando termina | S |
| RF14 | Histórico de análises por pessoa; apagar uma análise | M |

### Boleto e Pix (raio-X)

| ID | Requisito | Prior. |
|---|---|---|
| RF15 | Boleto de cobrança (47/44 dígitos): banco (cadastro do BCB), moeda, vencimento (com a virada do fator em 22/02/2025), valor e DVs (dos campos e geral), em visual segmentado | M |
| RF16 | Boleto de concessionária/tributo (48 dígitos): segmento, valor e DVs (módulo 10 ou 11, conforme o identificador de valor) | M |
| RF17 | Alertas de boleto: DV inválido; banco do código ≠ banco citado ou do logo; valor da linha ≠ valor citado; vencido | M |
| RF18 | Código de barras da imagem/PDF ≠ linha digitável impressa → CRÍTICO (boleto adulterado) | S |
| RF19 | Pix: recebedor, cidade, valor, tipo de chave (CPF, CNPJ numérico ou alfanumérico, telefone, e-mail, aleatória), txid, estático ou dinâmico, CRC16 | M |
| RF20 | Alertas de Pix: CRC inválido; recebedor ≠ marca citada; chave de pessoa física cobrando em nome de empresa; valor ≠ citado; QR dinâmico de domínio desconhecido | M |

### Links

| ID | Requisito | Prior. |
|---|---|---|
| RF21 | Extrair e normalizar URLs (inclusive sem `http`) e achar o domínio registrável pela Public Suffix List | M |
| RF22 | Idade do domínio por RDAP (registro.br para `.br`; bootstrap da IANA para o resto), com cache | M |
| RF23 | Domínio que imita marca: nome da marca em domínio não oficial, distância de edição pequena, punycode/homóglifos | M |
| RF24 | Encurtador, TLD de risco, IP no lugar de domínio, `http` sem TLS, hospedagem gratuita, gov.br falso | M |
| RF25 | Reputação no Google Safe Browsing (chave opcional) | S |
| RF26 | Expandir encurtador só com `HEAD`, sem abrir a página final | C |
| RF27 | **Nunca** abrir (GET) a página de um link suspeito | M |

### IA

| ID | Requisito | Prior. |
|---|---|---|
| RF28 | Detector de contexto com IA: tipo de golpe, sinais com trecho literal e confiança, **com teto** (sozinha leva no máximo a "Suspeito") | S |
| RF29 | Explicação em linguagem simples, "como se explicasse para a mãe", com plano B por modelo de texto quando a IA estiver fora | S |
| RF30 | Ligar/desligar a IA e escolher o que é enviado; aviso na tela quando o texto passou pela IA | S |

### Família

| ID | Requisito | Prior. |
|---|---|---|
| RF31 | Setup do guardião no 1º acesso; login; convite de uso único para protegidos (link válido por 7 dias) | M |
| RF32 | "Perguntar pro guardião" em qualquer análise; envio automático quando o veredito for "Suspeito" ou pior (configurável por protegido) | M |
| RF33 | Caixa de pedidos do guardião com respostas rápidas (É golpe · Pode seguir · Me liga) e nota; o protegido vê a resposta | M |
| RF34 | Notificação por e-mail ao guardião (e ao protegido, se ele quiser) | M |
| RF35 | Notificação push (Web Push) | C |
| RF36 | Bot do Telegram para encaminhar mensagens | C |

### Educação

| ID | Requisito | Prior. |
|---|---|---|
| RF37 | Biblioteca de golpes (como funciona, sinais, o que fazer), ligada aos sinais do resultado | S |
| RF38 | Quiz "Golpe ou não?" com cartas de deslizar (e botões como alternativa), explicação depois de cada resposta e sequência de acertos | S |
| RF39 | Caso real vira carta só depois de anonimizado e aprovado pelo guardião | S |
| RF40 | "Ouvir explicação" (leitura em voz alta) | S |

### Painel e configurações

| ID | Requisito | Prior. |
|---|---|---|
| RF41 | Painel do guardião: análises por veredito e mês, tipos de golpe, marcas mais imitadas, golpes evitados (pedidos respondidos "É golpe") | S |
| RF42 | Cadastro de marcas oficiais (nomes, apelidos, domínios, telefones) com carga inicial | S |
| RF43 | Detectores: ligar/desligar e ajustar peso | S |
| RF44 | Retenção: conteúdo bruto apagado após N dias (padrão 90); sinais e metadados ficam | M |
| RF45 | Backup diário do banco (mesmo padrão dos outros apps) | M |

## 6. Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF01 | **Privacidade:** dados na casa do Erick. Terceiros recebem só o mínimo: domínio (RDAP), URL (Safe Browsing, se ligado), texto ou imagem (IA, se ligada). Nenhum dado pessoal em log |
| RNF02 | **Desempenho:** veredito sem IA em menos de 3 s (p95) para texto; timeout por detector de 2 s (4 s se usa rede); a IA chega depois, sem travar a tela |
| RNF03 | **Acessibilidade:** fonte grande opcional, alto contraste, WCAG AA, veredito anunciado para leitor de tela, linguagem simples |
| RNF04 | **Segurança:** proteção contra SSRF em toda chamada para endereço vindo do usuário; upload checado pelos bytes e com limites; CSRF; sessão segura; limite de tentativas de login |
| RNF05 | **Extensibilidade:** detector novo = classe nova + teste, sem alterar o pipeline (garantido pelo teste de contrato) |
| RNF06 | **Qualidade:** ArchUnit e Spring Modulith `verify()` no build; cobertura ≥ 90% em `payment` e `analysis`; mutação ≥ 80% nos parsers |
| RNF07 | **Confiabilidade:** falha parcial vira "não verificado"; eventos entre módulos com registro de publicação (entrega garantida, reenvio ao reiniciar) |
| RNF08 | **Observabilidade:** Actuator e métricas por detector (latência, erros, acertos no corpus) |
| RNF09 | **Idioma:** UI e mensagens em pt-BR; código em inglês |
| RNF10 | **Instalação:** `docker compose up -d` sobe tudo; HTTPS para o celular |

## 7. Riscos de expectativa (para deixar claro na própria tela)

- O app **reduz** o risco, não zera: "Nenhum sinal encontrado" não quer dizer "pode pagar". Na dúvida, o botão de ajuda está sempre lá.
- Boleto: o raio-X confere a matemática e o banco; quem confirma o **beneficiário** é o app do banco, na hora de pagar. A tela diz isso.
- Pix dinâmico: o recebedor real aparece no app do banco; o Desconfia mostra o que o QR declara e de onde ele vem.
