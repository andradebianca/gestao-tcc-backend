-- Rodar UMA vez no PostgreSQL antes de publicar a separação entre criador e líder.
-- Pode ser repetido sem efeito. Faça backup antes: o passo 2 altera o criador de TCCs existentes.
--
-- Antes de rodar, veja os TCCs que o passo 2 vai corrigir (criador sobrescrito quando ele saiu):
--   SELECT t.id, t.titulo, t.criador_id AS criador_atual, v.aluno_id AS criador_original
--     FROM tcc t JOIN tcc_aluno v ON v.tcc_id = t.id
--    WHERE v.administrador AND v.aluno_id <> t.criador_id;
BEGIN;

-- 1. Permissões no vínculo. Quem já participa começa com todas, como era antes.
ALTER TABLE tcc_aluno ADD COLUMN IF NOT EXISTS pode_editar_tcc boolean DEFAULT true NOT NULL;
ALTER TABLE tcc_aluno ADD COLUMN IF NOT EXISTS pode_gerenciar_orientador boolean DEFAULT true NOT NULL;
ALTER TABLE tcc_aluno ADD COLUMN IF NOT EXISTS pode_gerenciar_reunioes boolean DEFAULT true NOT NULL;
ALTER TABLE tcc_aluno ADD COLUMN IF NOT EXISTS pode_enviar_entregas boolean DEFAULT true NOT NULL;

-- 2. Restaura o criador original: só o vínculo dele nasce com administrador = true.
--    TCC sem esse vínculo, ou com mais de um aluno marcado, fica como está.
UPDATE tcc
   SET criador_id = (SELECT MIN(v.aluno_id) FROM tcc_aluno v WHERE v.tcc_id = tcc.id AND v.administrador)
 WHERE (SELECT COUNT(DISTINCT v.aluno_id) FROM tcc_aluno v WHERE v.tcc_id = tcc.id AND v.administrador) = 1
   AND criador_id <> (SELECT MIN(v.aluno_id) FROM tcc_aluno v WHERE v.tcc_id = tcc.id AND v.administrador);

-- 3. TCC sem líder gravado: assume o integrante ativo mais antigo.
UPDATE tcc
   SET aluno_responsavel_id = (SELECT v.aluno_id FROM tcc_aluno v
                                WHERE v.tcc_id = tcc.id AND v.data_saida IS NULL
                                ORDER BY v.data_entrada, v.id LIMIT 1)
 WHERE aluno_responsavel_id IS NULL;

COMMIT;
