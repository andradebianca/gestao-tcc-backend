package tccapi.timeline;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.StatusTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccAlunoRepository;
import tccapi.tcc.TccRepository;

/**
 * Regras de acesso compartilhadas por todos os registros da timeline.
 *
 * <p>"Membro" do TCC = aluno participante ativo ou o orientador do TCC. Só membros veem e criam registros.
 */
@Component
@RequiredArgsConstructor
public class AcessoTimeline {

    private final TccRepository tccRepository;
    private final TccAlunoRepository tccAlunoRepository;

    public Tcc buscarTcc(Long tccId) {
        return tccRepository
                .findById(tccId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("TCC não encontrado."));
    }

    public boolean ehParticipante(Tcc tcc, Long usuarioId) {
        return tccAlunoRepository.existsByTccIdAndAlunoIdAndDataSaidaIsNull(tcc.getId(), usuarioId);
    }

    public boolean ehOrientador(Tcc tcc, Long usuarioId) {
        return tcc.temOrientador() && tcc.getOrientador().getId().equals(usuarioId);
    }

    public void exigirMembro(Tcc tcc, Long usuarioId) {
        if (!ehParticipante(tcc, usuarioId) && !ehOrientador(tcc, usuarioId)) {
            throw new AccessDeniedException("Apenas participantes e o orientador do TCC têm acesso à timeline.");
        }
    }

    public void exigirParticipante(Tcc tcc, Long usuarioId) {
        if (!ehParticipante(tcc, usuarioId)) {
            throw new AccessDeniedException("Apenas alunos participantes do TCC podem fazer esta ação.");
        }
    }

    public void exigirOrientador(Tcc tcc, Long usuarioId) {
        if (!ehOrientador(tcc, usuarioId)) {
            throw new AccessDeniedException("Apenas o orientador do TCC pode fazer esta ação.");
        }
    }

     public void exigirTccEmAndamento(Tcc tcc) {
        if (tcc.getStatus() != StatusTcc.EM_ANDAMENTO) {
            throw new RegraNegocioException("Só é possível alterar a timeline de um TCC em andamento.");
        }
    }
}
