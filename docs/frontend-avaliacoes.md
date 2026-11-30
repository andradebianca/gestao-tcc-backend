# Front-end: avaliações e notas

O administrador cadastra as notas que a faculdade exige em cada etapa (ex.: "Nota final TCC1", "Meta 1"), com a data limite. O orientador lança a nota de cada TCC que orienta até essa data, e os alunos do TCC a veem.

- A avaliação vale para todos os TCCs da mesma `etapa` (`Tcc1` ou `Tcc2`).
- A nota é do TCC: numa dupla, os dois alunos veem a mesma.
- O orientador lança e corrige até a `dataLimite` (o dia conta). Depois, `409`. Para reabrir, o admin muda o prazo.
- Avaliação retirada some para alunos e orientadores (`404`); o admin continua vendo.

## Endpoints

| Rota | Quem usa | Retorno |
|---|---|---|
| `POST /avaliacoes` | admin | `201` + avaliação |
| `GET /avaliacoes?etapa=Tcc1` | todos (`etapa` opcional) | lista ordenada pela data limite |
| `GET /avaliacoes/{id}` | todos | avaliação |
| `PUT /avaliacoes/{id}/prazo` | admin | avaliação |
| `POST /avaliacoes/{id}/retirar` | admin | avaliação |
| `GET /avaliacoes/{id}/notas` | admin (todos os TCCs) e orientador (só os dele) | planilha de notas |
| `PUT /avaliacoes/{id}/notas/{tccId}` | orientador do TCC | linha da planilha |
| `GET /avaliacoes/tcc/{tccId}` | alunos do TCC, orientador, admin | notas do TCC |

### Criar (admin)

```json
{ "nome": "Nota final TCC1", "instrucoes": "opcional", "etapa": "Tcc1", "dataLimite": "2026-12-15", "notaMaxima": 10 }
```

`notaMaxima` é opcional (padrão `10`). Data no passado: `409`.

### Mudar prazo (admin)

```json
{ "dataLimite": "2026-12-20" }
```

### Lançar ou corrigir nota (orientador)

```json
{ "nota": 8.5, "comentario": "opcional, até 2000 caracteres" }
```

`409` se: fora do prazo, avaliação retirada, nota fora de `0..notaMaxima` ou com mais de 2 casas, TCC em outra etapa ou que não está em andamento. `403` se não for o orientador do TCC.

## Respostas

**Avaliação**: `id, nome, instrucoes, etapa, dataLimite, prazoEncerrado, notaMaxima, retirada, criadoPorNome, criadoEm, lancadas, pendentes`. `lancadas`/`pendentes` vêm `null` para aluno; para o orientador contam só os TCCs dele.

**Linha da planilha** (`/notas`): `avaliacaoId, tccId, tccTitulo, tccStatus, alunos[], orientadorId, orientadorNome, nota, notaMaxima, comentario, lancadaEm, atualizadaEm`. `nota: null` = pendente.

**Nota do TCC** (`/avaliacoes/tcc/{tccId}`): `avaliacaoId, avaliacaoNome, instrucoes, etapa, dataLimite, prazoEncerrado, notaMaxima, nota, comentario, lancadaPorNome, lancadaEm, atualizadaEm`. `nota: null` = ainda não lançada.

## Eventos SSE

Dados: `{ avaliacaoId, avaliacaoNome, dataLimite, tccId, tccTitulo, pendentes }`.

| Evento | Quem recebe | Quando |
|---|---|---|
| `AVALIACAO_ABERTA` | orientadores com TCC em andamento na etapa | admin cria a avaliação (`pendentes` = TCCs dele) |
| `NOTA_LANCADA` | alunos do TCC | orientador lança ou corrige (`tccId` preenchido) |
| `NOTA_PRAZO_PROXIMO` | orientadores com nota pendente | todo dia às 8h, se faltam até 3 dias |
