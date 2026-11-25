package tccapi.entrega;

import java.util.List;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional; 
import lombok.RequiredArgsConstructor;
import tccapi.comentario.ComentarioRepository;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.tarefa.Tarefa;
import tccapi.tarefa.TarefaRepository;
import tccapi.tarefa.TarefaResponse;
import tccapi.tcc.PermissaoTcc;
import tccapi.timeline.AcaoAlteracao;
import tccapi.timeline.AcessoTimeline;
import tccapi.timeline.AlteracaoService;
import tccapi.timeline.EntidadeAlterada;
import tccapi.usuario.UsuarioRepository;
import tccapi.comentario.ComentarioResponse;

@Service
@RequiredArgsConstructor
public class EntregaService {

    private final EntregaRepository entregaRepository;
    private final TarefaRepository tarefaRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoTimeline acesso;
    private final ComentarioRepository comentarioRepository;
    private final AlteracaoService alteracoes;

    @Transactional
    public EntregaResponse enviar(Long usuarioId, Long tarefaId, EntregaRequest request) {
        Tarefa tarefa = buscarTarefa(tarefaId);
        acesso.exigirParticipante(tarefa.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(tarefa.getTcc());
        tarefa.getTcc().exigirPermissao(usuarioId, PermissaoTcc.ENVIAR_ENTREGAS);

        tarefa.entregar();// valida status PENDENTE e muda para ENTREGUE
        Entrega entrega = new Entrega(tarefa, request.observacao(), request.arquivoIds());

        entregaRepository.save(entrega);
        registrar(entrega, usuarioId, AcaoAlteracao.ENVIADA, "enviada");
        return EntregaResponse.from(entrega);
    }

    @Transactional(readOnly = true)
    public List<EntregaResponse> listarPorTarefa(Long usuarioId, Long tarefaId) {
        Tarefa tarefa = buscarTarefa(tarefaId);
        acesso.exigirMembro(tarefa.getTcc(), usuarioId);

        return entregaRepository.findByTarefaIdOrderByDataEnvioDesc(tarefaId).stream()
                .map(EntregaResponse::from)
                .toList();
    }

    @Transactional
    public EntregaResponse concluir(Long usuarioId, Long entregaId, EntregaAvaliacaoRequest request) {
        Entrega entrega = buscarEntidade(entregaId);
        Tarefa tarefa = entrega.getTarefa();
        acesso.exigirOrientador(tarefa.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(tarefa.getTcc());

        entrega.aprovar(usuarioRepository.getReferenceById(usuarioId), request.feedback());
        tarefa.concluir();
        registrar(entrega, usuarioId, AcaoAlteracao.APROVADA, "aprovada");
        return EntregaResponse.from(entrega);
    }

    @Transactional
    public EntregaResponse devolver(Long usuarioId, Long entregaId, EntregaAvaliacaoRequest request) {
        Entrega entrega = buscarEntidade(entregaId);
        Tarefa tarefa = entrega.getTarefa();
        acesso.exigirOrientador(tarefa.getTcc(), usuarioId);
        acesso.exigirTccEmAndamento(tarefa.getTcc());

        entrega.devolver(usuarioRepository.getReferenceById(usuarioId), request.feedback());
        tarefa.devolver();
        registrar(entrega, usuarioId, AcaoAlteracao.DEVOLVIDA, "devolvida");
        return EntregaResponse.from(entrega);
    }

    private void registrar(Entrega entrega, Long usuarioId, AcaoAlteracao acao, String verbo) {
        Tarefa tarefa = entrega.getTarefa();
        alteracoes.registrar(
                tarefa.getTcc(),
                usuarioId,
                EntidadeAlterada.ENTREGA,
                entrega.getId(),
                acao,
                "Entrega da tarefa \"" + tarefa.getTitulo() + "\" " + verbo + ".");
    }

    private Tarefa buscarTarefa(Long id) {
        return tarefaRepository
                .findByIdAndRemovidoFalse(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Tarefa não encontrada."));
    }

    private Entrega buscarEntidade(Long id) {
        return entregaRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega não encontrada."));
    }

        @Transactional(readOnly = true)
    public TarefaComEntregasResponse buscarTarefaComEntregas(Long usuarioId, Long tarefaId) {
        Tarefa tarefa = buscarTarefa(tarefaId);
        acesso.exigirMembro(tarefa.getTcc(), usuarioId);

        List<EntregaResponse> entregas = entregaRepository
                .findByTarefaIdOrderByDataEnvioDesc(tarefaId)
                .stream()
                .map(EntregaResponse::from)
                .toList();

        List<ComentarioResponse> comentarios = comentarioRepository
                .findByTarefaIdAndRemovidoFalseOrderByIdAsc(tarefaId)
                .stream()
                .map(ComentarioResponse::from)
                .toList();

        return new TarefaComEntregasResponse(
                TarefaResponse.from(tarefa),
                entregas.isEmpty() ? null : entregas,
                comentarios);
    }
}