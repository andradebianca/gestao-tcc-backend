package tccapi.termo;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.tcc.TccRepository;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.Usuario;

/** Toda mudança num termo pedida por um usuário passa por aqui. */
@Component
@RequiredArgsConstructor
public class TravaTermo {

    private final TermoOficialRepository termos;
    private final TccRepository tccRepository;
    private final AcessoTimeline acesso;

    /**
     * Trava o TCC e depois o termo (a mesma ordem de quem aceita convites, para a troca de alunos não passar no
     * meio) e confere que o usuário é do TCC e que o TCC está em andamento.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public TermoOficial travar(Long termoId, Usuario logado) {
        Long tccId = termos.buscarTccId(termoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Termo não encontrado."));
        var tcc = tccRepository.findByIdForUpdate(tccId).orElseThrow();
        TermoOficial termo = termos.findByIdForUpdate(termoId).orElseThrow();
        acesso.exigirMembro(tcc, logado.getId());
        acesso.exigirTccEmAndamento(tcc);
        return termo;
    }
}
