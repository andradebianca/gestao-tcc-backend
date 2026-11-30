-- Rodar UMA vez no PostgreSQL antes de publicar a orientação para alunos sem ideia. Pode ser repetido.
-- O ddl-auto=update cria tcc.sem_ideia, mas não altera as restrições das colunas que já existem.
BEGIN;

-- 1. Solicitação de aluno que ainda não tem TCC.
ALTER TABLE solicitacao ALTER COLUMN tcc_id DROP NOT NULL;

-- 2. Perfil de aceitação passa a ser obrigatório, com padrão AMBOS.
UPDATE orientadores SET perfil_aceito = 'AMBOS' WHERE perfil_aceito IS NULL;
ALTER TABLE orientadores ALTER COLUMN perfil_aceito SET DEFAULT 'AMBOS';
ALTER TABLE orientadores ALTER COLUMN perfil_aceito SET NOT NULL;

COMMIT;
