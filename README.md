# Desconfia 🛡️

> Raio-X de golpes para a família. Cole (ou compartilhe do WhatsApp) a mensagem, o boleto, o Pix ou o print: o Desconfia mostra **o que é suspeito, por quê e o que fazer**, e chama o guardião quando alguém da família fica na dúvida.

**Status:** em construção (02/12/2026). Prontos: Marco 0 (login, casca, Docker e CI), Marco 1 (raio-X de boleto e Pix), Marco 2 (pipeline de detectores, Golpômetro, mensagem grifada, resultado ao vivo e histórico), Marco 3 (raio-X de link: idade do site por RDAP, imitação de marca, encurtador, IP, gov falso e Safe Browsing opcional, sem nunca abrir o link) e Marco 4 (família: convites, "Perguntar pro guardião", pedido automático quando suspeito, respostas de um toque, avisos por e-mail, letra grande e alto contraste, app instalável que recebe o compartilhamento do Android; falta o teste num celular de verdade). Seguindo os marcos do [03-todo](docs/03-todo.md).

| Documento | Conteúdo |
|---|---|
| [00-idea.md](docs/00-idea.md) | A ideia, o problema em números, concorrentes, alternativas e o que falta decidir |
| [01-requirements.md](docs/01-requirements.md) | Requisitos funcionais e não funcionais (MoSCoW) |
| [02-design.md](docs/02-design.md) | Arquitetura (monólito modular), pipeline de detectores, boleto/Pix, dados, API, front |
| [03-todo.md](docs/03-todo.md) | Plano em marcos, cada um termina usável |
| [04-code-standards.md](docs/04-code-standards.md) | SOLID e clean code aplicados a este projeto, testes, git e fontes da pesquisa |

**Stack:** Java 21 (roda no JRE 25) · Spring Boot 4.2 · Spring Modulith 2.2 · PostgreSQL 17 · Angular 22 (PWA) · Docker Compose (`scam-radar`, porta 8050).
