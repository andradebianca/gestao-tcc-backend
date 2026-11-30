# Front-end: orientação para aluno sem ideia

## Mudanças que quebram o comportamento atual

1. **`tccId` e `tccTitulo` podem vir `null`** em qualquer solicitação (listas, respostas e eventos SSE).
2. **Recusar uma orientação exige motivo.** `POST /solicitacoes/{id}/recusar` com `{ "motivo": "..." }` (máx. 500). Sem motivo: `400`. Para convite de dupla e pedido de ingresso continua opcional. A resposta traz o texto em `motivoRejeicao`.
3. **Convite de orientação agora valida o perfil do orientador** (e se ele está ativo), inclusive no fluxo que já existia. Pode voltar `409`.

## Campos novos ou alterados

| Onde | Campo | Observação |
|---|---|---|
| Orientador (request) | `perfilAceito` | Mesmo nome e valores (`COM_IDEIA`, `SEM_IDEIA`, `AMBOS`). Agora opcional: omitido no cadastro vira `AMBOS`; omitido na edição mantém o atual. |
| Orientador (response) | `perfilAceito` | Nunca é `null`. |
| TCC (response) | `semIdeia` | `true` = TCC ainda sem tema. |

## Endpoints novos

Os três `GET` aceitam `page`, `size` (padrão 20) e `sort` (padrão `nome`).

| Rota | Quem usa | Retorno |
|---|---|---|
| `GET /orientador/aceitam-sem-ideia` | público | página de orientadores |
| `GET /orientador/aceitam-com-ideia` | público | página de orientadores |
| `GET /orientador/compativeis` | aluno logado | página filtrada pela situação do aluno |
| `PATCH /orientador/perfil-aceitacao?valor=SEM_IDEIA` | orientador logado | orientador atualizado |

As listas só trazem orientadores ativos e aceitando orientandos. Formato:

```json
{ "content": [], "page": { "size": 20, "number": 0, "totalElements": 0, "totalPages": 0 } }
```

## `POST /solicitacoes`: `tccId` agora é opcional

```json
{ "tipo": "ORIENTACAO", "destinatarioId": 8, "mensagem": "opcional" }
```

| `tipo` | Sem `tccId`, aluno **sem** TCC | Sem `tccId`, aluno **com** TCC em andamento |
|---|---|---|
| `ORIENTACAO` | pede orientação sem TCC | usa o TCC dele |
| `PARTICIPACAO` | convida para dupla sem TCC | usa o TCC dele |
| `INGRESSO` | `409`: `tccId` é obrigatório | `409`: `tccId` é obrigatório |

Aceitar, recusar e cancelar usam as mesmas rotas de antes. Para listar quem pode ser convidado para dupla, use o já existente `GET /tccs/alunos-sem-tcc`.

## O que acontece no aceite

- **Orientação sem TCC:** nasce um TCC individual, com o orientador, título `Tema a definir`, etapa `Tcc1` e `semIdeia: true`.
- **Dupla sem TCC:** nasce um TCC em dupla, sem orientador, também sem ideia. Quem convidou é o líder.
- A resposta da solicitação passa a trazer o `tccId`. Atualize o `tccId` guardado do login (quem não fez o aceite recebe `SOLICITACAO_ACEITA` por SSE).
- Quando um aluno passa a ter TCC (criando, entrando ou por aceite), as solicitações pendentes **sem TCC** dele são canceladas, sem evento SSE. Recarregue as listas.

## Situação do aluno

- **Sem ideia:** não tem TCC em andamento, ou o TCC tem `semIdeia: true`.
- **Com ideia:** tem TCC em andamento com `semIdeia: false`.
- Para definir o tema: `PUT /tccs/{id}` com um `titulo` diferente de `Tema a definir`.

## Erros

| Status | Corpo | Exemplos |
|---|---|---|
| `409` | `{ "erro": "..." }` | perfil incompatível; "Você já tem uma solicitação pendente para este orientador."; aluno já tem TCC |
| `400` | `{ "erro": "..." }` | recusa de orientação sem motivo |
| `403` | `{ "timestamp", "status", "mensagem" }` | perfil de usuário errado |

Mensagens de perfil incompatível:

- "Este orientador só aceita alunos que já têm uma ideia de TCC."
- "Este orientador só aceita alunos que ainda não têm uma ideia de TCC."

## Telas a ajustar

- [ ] Cadastro/edição do orientador: seletor de perfil de aceitação (ou usar o `PATCH`).
- [ ] Busca de orientadores: usar `/orientador/compativeis` para o aluno logado.
- [ ] Aluno sem TCC: botões "pedir orientação" e "convidar para dupla" sem exigir TCC.
- [ ] Listas de solicitações: tratar `tccId`/`tccTitulo` nulos (ex.: mostrar "Sem TCC").
- [ ] Modal de recusa de orientação: motivo obrigatório.
- [ ] Tela do TCC: indicar `semIdeia` e oferecer "definir tema".
- [ ] TCC individual criado pelo aceite: para chamar uma dupla depois, o líder precisa mudar a modalidade para `DUPLA` antes de convidar.
