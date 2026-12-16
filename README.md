<div align="center">

# TCC ON

**API REST para gestão de Trabalhos de Conclusão de Curso**

Centraliza em um só lugar a orientação entre alunos, orientadores e coordenação: do pedido de orientação à nota final.

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-JWT-6DB33F?logo=springsecurity&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-316192?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)
![OpenAPI](https://img.shields.io/badge/OpenAPI-Swagger-85EA2D?logo=swagger&logoColor=black)

Projeto da disciplina de **Programação Orientada a Objetos II** · **Universidade Vila Velha** · 2026

</div>

<!-- Sugestão: adicionar um print do Swagger UI ou do front-end aqui.
![Swagger UI](docs/img/swagger.png) -->

---

## Índice

- [Sobre o projeto](#sobre-o-projeto)
- [Funcionalidades](#funcionalidades)
- [Destaques técnicos](#destaques-técnicos)
- [Tecnologias](#tecnologias)
- [Como executar](#como-executar)
- [Configuração](#configuração)
- [Documentação da API](#documentação-da-api)
- [Arquitetura](#arquitetura)
- [Testes e qualidade](#testes-e-qualidade)
- [Deploy](#deploy)
- [Equipe](#equipe)

---

## Sobre o projeto

Hoje o acompanhamento de TCC costuma ficar espalhado entre e-mail, WhatsApp, planilhas e papel. O **TCC ON** reúne tudo numa plataforma única: quem orienta quem, em que pé está cada trabalho e o histórico completo do processo.

O princípio que guia o projeto é que **a ferramenta só será adotada se reduzir o trabalho de quem a usa**, sem criar retrabalho.

### Como o problema foi levantado

Antes de escrever código, o grupo mapeou o processo atual e entrevistou **9 stakeholders**: 4 professores orientadores, 2 coordenadores de curso, 1 membro da equipe administrativa e 2 alunos. Os problemas mais recorrentes foram:

- informações dispersas em várias ferramentas, sem registro institucional;
- pouca visibilidade, para orientadores e coordenação, sobre o andamento de cada aluno;
- dificuldade do aluno em encontrar um orientador com afinidade ao tema;
- falta de evidências formais das orientações realizadas;
- controle manual de vínculos aluno–orientador, prazos e cobranças.

### Perfis de usuário

| Perfil | O que faz na plataforma |
|---|---|
| **Aluno** | Cria o TCC (sozinho ou em dupla), procura orientador, envia entregas, agenda reuniões, assina termos e acompanha as notas |
| **Orientador** | Aceita orientandos, cria tarefas, revisa entregas, registra reuniões e lança notas |
| **Administrador / Coordenação** | Cadastra cursos, avaliações e modelos de termo, publica documentos e acompanha o andamento de todos os TCCs |

---

## Funcionalidades

| Módulo | O que entrega |
|---|---|
| **Autenticação** | Login com JWT (token de 8 h) e controle de acesso por perfil |
| **Alunos, orientadores e cursos** | Cadastro, edição e consulta; perfil do usuário logado |
| **TCC** | Criação individual ou em dupla, líder do grupo, permissões por integrante, saída do TCC e troca de modalidade |
| **Solicitações** | Pedido de orientação, convite de dupla e pedido de ingresso, com aceite, recusa (com motivo) e cancelamento |
| **Busca de orientador** | Orientadores que aceitam alunos **com ideia**, **sem ideia** ou ambos, e lista compatível com a situação do aluno |
| **Tarefas e entregas** | Tarefas com prazo e anexos; entregas do aluno com conclusão ou devolução pelo orientador |
| **Comentários** | Comentários na timeline do TCC |
| **Reuniões** | Agendamento, confirmação, recusa, cancelamento e registro (ata) da reunião |
| **Avaliações e notas** | Avaliações por etapa (TCC 1 / TCC 2) com prazo; o orientador lança as notas e os alunos acompanham |
| **Termos de compromisso** | Geração a partir de modelos, assinatura eletrônica com conferência de senha, carimbo no PDF, recusa e reabertura |
| **Documentos publicados** | A coordenação publica um documento para todos os TCCs, para ser assinado ou baixado, preenchido e reenviado (como uma ata), com prazo de validade |
| **Timeline e histórico** | Linha do tempo do TCC e histórico de alterações de tarefas e entregas |
| **Notificações em tempo real** | Eventos via **Server-Sent Events** (`GET /eventos`) |

---

## Destaques técnicos

- **Organização por funcionalidade** (*package-by-feature*): cada domínio (`tcc`, `tarefa`, `termo`...) tem controller, service, repository, entidades e DTOs no mesmo pacote.
- **Autenticação stateless com JWT** (Spring Security + `java-jwt`), com a geração e a validação do token isoladas no `TokenService`.
- **DTOs de entrada e saída** (`Request` / `Response`, como *records*) para não expor as entidades JPA.
- **Tratamento centralizado de erros** no `GlobalExceptionHandler`, com exceções de domínio (`RegraNegocioException`, `RecursoNaoEncontradoException`, `AcessoNegadoException`...).
- **Eventos de domínio**: os services publicam avisos e *listeners* transformam esses avisos em notificações SSE, sem acoplar os módulos.
- **Geração e carimbo de PDF** com Apache PDFBox para os termos assinados.
- **Integração com um serviço externo de arquivos** (`ArquivosClient`) para upload e links temporários.
- **Perfis de configuração** (`dev` com H2 em memória, `prod` com PostgreSQL) e configuração sensível por variáveis de ambiente.

---

## Tecnologias

| Tecnologia | Versão | Uso |
|---|---|---|
| Java | 17 | Linguagem |
| Spring Boot | 4.1.1 | Framework da API (Web MVC, Data JPA, Security, Validation) |
| java-jwt (Auth0) | 4.4.0 | Tokens JWT |
| PostgreSQL | – | Banco de produção |
| H2 | – | Banco em memória para desenvolvimento e testes |
| springdoc-openapi | 2.8.5 | Swagger UI |
| Apache PDFBox | 3.0.5 | Geração e carimbo de PDFs |
| Lombok | 1.18.38 | Redução de código repetitivo |
| JUnit 5 + Spring Boot Test | – | Testes |
| JaCoCo · Checkstyle · Spotless | – | Cobertura, análise estática e formatação |
| Docker / Docker Compose | – | Empacotamento e deploy |

---

## Como executar

**Pré-requisitos:** JDK 17 e Git. Não é preciso instalar o Maven, porque o projeto inclui o *wrapper*.

```bash
git clone https://github.com/andradebianca/gestao-tcc-backend.git
cd gestao-tcc-backend

# Sobe em modo desenvolvimento (H2 em memória)
./mvnw spring-boot:run
```

No Windows, use `mvnw.cmd`. A API sobe em **http://localhost:8080**.

No perfil `dev`:

- o banco é recriado a cada execução;
- um administrador é criado automaticamente, com login `admin` e senha `admin` (só em desenvolvimento);
- os módulos de termos e anexos dependem do **serviço de arquivos** em `http://localhost:8090`. Sem ele, o restante da API funciona normalmente.

---

## Configuração

Toda configuração sensível vem de variáveis de ambiente. Copie o modelo e preencha:

```bash
cp .env.example .env
```

| Variável | Para que serve |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` (padrão) ou `prod` |
| `JWT_SECRET` | Chave de assinatura dos tokens (obrigatória em produção) |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Conexão com o PostgreSQL |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Administrador criado na primeira execução (sem senha, ele não é criado) |
| `JWT_EXPIRATION_HOURS` | Validade do token em horas (padrão: 8) |
| `ARQUIVOS_URL`, `ARQUIVOS_API_KEY` | Endereço e chave do serviço de arquivos |

### Scripts de banco

A pasta [`db/`](db/) tem scripts SQL para atualizar um banco PostgreSQL **já existente** quando uma mudança de modelo não é aplicada pelo `ddl-auto=update`. Cada script explica no topo quando deve ser rodado.

---

## Documentação da API

Com a aplicação rodando, a documentação interativa fica em:

**http://localhost:8080/swagger-ui/index.html**

Para testar rotas protegidas, faça login em `POST /auth/login`, copie o token e use o botão **Authorize** do Swagger.

Guias de integração para o front-end estão em [`docs/`](docs/):

- [Avaliações e notas](docs/frontend-avaliacoes.md)
- [Orientação para aluno sem ideia](docs/frontend-orientacao-sem-ideia.md)

---

## Arquitetura

```
src/main/java/tccapi/
├── autenticacao/   # Login e tokens JWT
├── usuario/        # Usuário base, perfis e status
├── aluno/          # Alunos
├── orientador/     # Orientadores e perfil de aceitação
├── administrador/  # Administradores
├── cursos/         # Cursos
├── perfil/         # Dados do usuário logado
├── tcc/            # TCC, integrantes, líder e permissões
├── solicitacao/    # Pedidos de orientação, convites e ingressos
├── tarefa/         # Tarefas do orientador
├── entrega/        # Entregas dos alunos
├── comentario/     # Comentários da timeline
├── reuniao/        # Reuniões e registros (atas)
├── avaliacao/      # Avaliações e notas
├── termo/          # Termos de compromisso, modelos e documentos publicados
├── timeline/       # Linha do tempo e histórico de alterações
├── notificacao/    # Eventos de domínio e SSE
└── shared/         # Segurança, exceções, OpenAPI e cliente de arquivos
```

Fluxo de uma requisição:

```
Cliente ──► SecurityFilter (JWT) ──► Controller ──► Service ──► Repository ──► Banco
                                                      │
                                                      └─► evento ──► Listener ──► SSE
```

---

## Testes e qualidade

```bash
./mvnw test                  # roda os testes (unitários e de endpoint, com H2)
./mvnw spotless:apply        # formata o código
./mvnw checkstyle:check      # análise estática
```

O relatório de cobertura do JaCoCo é gerado em `target/site/jacoco/index.html`.

---

## Deploy

A API roda em container Docker, conectada a um PostgreSQL e ao serviço de arquivos.

```bash
cp .env.example .env   # preencha as variáveis
docker compose up -d --build
```

O `docker-compose.yml` espera uma rede Docker externa chamada `banco_default`, onde ficam o banco e o serviço de arquivos. Ajuste esse nome ao seu ambiente.

---

## Equipe

<!-- Conferir responsabilidades e links antes de publicar. -->

| Nome | Responsabilidade | Contato |
|---|---|---|
| Bianca Andrade | Back-end | [GitHub](https://github.com/andradebianca) · [LinkedIn](https://www.linkedin.com/in/andradebianca/) |
| Guilherme Suave | Front-end e back-end | [GitHub](https://github.com/GGSuave) |
| David Évora | Back-end | <!-- link do GitHub --> |
| João Pedro | Back-end | <!-- link do GitHub --> |

## Licença

Projeto acadêmico, sem fins comerciais.
