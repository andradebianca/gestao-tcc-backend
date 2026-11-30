-- Rodar UMA vez no PostgreSQL antes de publicar o módulo de termos.
-- O ddl-auto=update cria as tabelas novas, mas não atualiza o CHECK da coluna registro_timeline.tipo,
-- que sem isto recusa o valor TERMO (e o cadastro de TCC passaria a falhar a partir da etapa 3).
BEGIN;
ALTER TABLE registro_timeline DROP CONSTRAINT IF EXISTS registro_timeline_tipo_check;
ALTER TABLE registro_timeline ADD CONSTRAINT registro_timeline_tipo_check
    CHECK (tipo IN ('COMENTARIO', 'REUNIAO', 'ARQUIVO', 'TAREFA', 'ALTERACAO', 'TERMO'));
COMMIT;
