# Desconfia 🛡️

[![CI](https://github.com/jxxErick/desconfia-app/actions/workflows/ci.yml/badge.svg)](https://github.com/jxxErick/desconfia-app/actions/workflows/ci.yml)

> Raio-X de golpes para a família. Cole (ou compartilhe do WhatsApp) a mensagem, o boleto, o Pix ou o print: o Desconfia mostra **o que é suspeito, por quê e o que fazer**, e chama o guardião quando alguém da família fica na dúvida.

**Status:** todos os marcos do [plano](docs/03-todo.md) estão prontos (06/12/2026). Faltam dois passos que dependem do mundo real: o teste num Android de verdade, com o túnel HTTPS (T4.7), e medir o OCR em 20 prints reais, o que decide se a visão do Claude entra como segunda leitura (T6.6). O Backlog é opcional.

## O que ele faz

- **Mensagens:** 38 detectores e as regras de combinação dão uma nota de 0 a 100 (o Golpômetro, que sobe ao vivo) e um veredito: nenhum sinal de golpe, "Suspeito" ou "Golpe provável". O texto vem grifado nos trechos que pesaram, com o porquê e o que fazer em cada tipo de golpe.
- **Boleto e Pix:** confere a linha digitável (banco, valor, vencimento e dígitos, inclusive de contas de consumo) e o Pix copia e cola (quem recebe, cidade, valor e CRC). Avisa quando o valor ou quem recebe não bate com o que a mensagem diz, e quando a linha não bate com o código de barras (no PDF ou na foto).
- **Links:** idade do site pelo RDAP, imitação de marca, punycode, encurtador, domínio de risco, IP, `http`, hospedagem gratuita e gov.br falso, com o Google Safe Browsing como opção. **Nunca abre o link.**
- **Print, PDF e QR:** câmera, galeria ou compartilhamento do WhatsApp. O QR e o código de barras saem pelo ZXing, o texto do PDF pelo PDFBox e o do print pelo Tesseract, que roda no próprio servidor.
- **IA (opcional):** o Claude procura sinais que as regras não pegam, mas só consegue subir o alerta, e escreve a explicação dos alertas em linguagem simples. Sem ela, o resto funciona igual.
- **Família:** o guardião convida os protegidos. Quem fica na dúvida toca em "Perguntar pro guardião", e a partir de "Suspeito" o pedido sai sozinho (dá para desligar por pessoa). O guardião responde com um toque, e os dois recebem aviso por e-mail. O app se instala no Android e recebe o compartilhamento do WhatsApp; tem letra grande, alto contraste e "Ouvir explicação".
- **Escola anti-golpe:** biblioteca com 12 golpes, o quiz "Golpe ou não?" e casos reais da família que viram carta, mascarados e aprovados pelo guardião.
- **Painel e ajustes:** golpes evitados no mês, análises por veredito, tipos de golpe e marcas mais imitadas; liga/desliga e peso de cada detector; por quanto tempo guardar as mensagens.

## Privacidade

- Roda no seu computador com Docker Compose, e os dados ficam no seu Postgres.
- Nenhum link enviado recebe `GET`, e um teste com servidor-armadilha garante isso. Para saber a idade do site, só o nome do domínio sai (RDAP). O Safe Browsing manda o link ao Google e só entra com chave.
- Para a IA vai só o texto, nunca os arquivos, com CPF, contas, telefones, o nome dos e-mails e os códigos Pix escondidos. A tela avisa quando a IA leu, e o guardião pode desligá-la.
- Os logs não levam o texto da mensagem, a chave Pix, o CPF nem o e-mail.
- A retenção apaga o texto, os prints e os PDFs depois do prazo escolhido (de 30 dias a 1 ano); ficam o veredito e os sinais.

## Qualidade

- Um corpus de 115 mensagens sintéticas (67 golpes e 48 legítimas) roda no CI. O build falha se o recall de golpe ficar abaixo de 90%, se o falso positivo passar de 10% ou se o tipo de golpe certo ficar abaixo de 85%. Hoje: recall 100%, falso positivo 4,2% e tipo certo 100%. O relatório, com os erros e a precisão de cada detector, sai no resumo de cada execução.
- Testes de arquitetura (ArchUnit e Spring Modulith), de propriedade (jqwik) e de mutação (PIT no boleto e no Pix: 95%), Testcontainers com Postgres, Error Prone e NullAway.

## Como rodar

Precisa do Docker.

```bash
cp .env.example .env    # preencha pelo menos o DB_PASSWORD; cada opção vem explicada no arquivo
docker compose up -d
```

Abra http://localhost:8050: o primeiro acesso cria a conta do guardião, e daí é convidar a família. E-mail, IA e Safe Browsing ficam desligados até você preencher o `.env`. A IA aceita o token do `claude setup-token` (assinatura Pro ou Max) ou uma chave de API. O serviço `backup` faz um dump diário do banco e copia os arquivos para `./backups`.

No celular, instalar o app e receber o compartilhamento pede HTTPS, ou seja, um túnel até o seu computador.

Testes: `cd backend && ./mvnw verify` (o Testcontainers usa o Docker) e `cd frontend && npm ci && npm test`.

## Documentos

| Documento | Conteúdo |
|---|---|
| [00-idea.md](docs/00-idea.md) | A ideia, o problema em números, concorrentes, alternativas e o que falta decidir |
| [01-requirements.md](docs/01-requirements.md) | Requisitos funcionais e não funcionais (MoSCoW) |
| [02-design.md](docs/02-design.md) | Arquitetura (monólito modular), pipeline de detectores, boleto/Pix, dados, API, front |
| [03-todo.md](docs/03-todo.md) | Plano em marcos, cada um termina usável |
| [04-code-standards.md](docs/04-code-standards.md) | SOLID e clean code aplicados a este projeto, testes, git e fontes da pesquisa |

**Stack:** Java 21 (roda no JRE 25) · Spring Boot 4.2 · Spring Modulith 2.2 · PostgreSQL 17 · Angular 22 (PWA) · Tesseract · Docker Compose (`scam-radar`, porta 8050).
