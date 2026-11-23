package tccapi.timeline;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tccapi.entrega.EntregaRepository;
import tccapi.reuniao.RegistroReuniaoRepository;
import tccapi.tcc.Tcc;

@Service
@RequiredArgsConstructor
public class TimelineService {

    private final TimelineRepository repository;
    private final AcessoTimeline acesso;
    private final EntregaRepository entregas;
    private final RegistroReuniaoRepository registrosDeReuniao;

    /**
     * Apaga tudo o que o TCC tem na linha do tempo, inclusive o que já estava removido. Os termos são tratados
     * antes pelo TermoService.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoExcluirTcc(Long tccId) {
        // entregas e atas apontam para tarefa e reunião: saem primeiro
        entregas.deleteAll(entregas.findByTarefaTccId(tccId));
        registrosDeReuniao.deleteAll(registrosDeReuniao.findByReuniaoTccId(tccId));
        repository.deleteAll(repository.findByTccId(tccId));
    }

    @Transactional(readOnly = true)
    public List<TimelineResponse> listar(Long usuarioId, Long tccId, TipoEvento tipo) {
        Tcc tcc = acesso.buscarTcc(tccId);
        acesso.exigirMembro(tcc, usuarioId);

        List<Timeline> registros = tipo == null
                ? repository.findByTccIdAndRemovidoFalseOrderByDataEventoDesc(tccId)
                : repository.findByTccIdAndTipoAndRemovidoFalseOrderByDataEventoDesc(tccId, tipo);

        return registros.stream().map(TimelineResponse::from).toList();
    }
}