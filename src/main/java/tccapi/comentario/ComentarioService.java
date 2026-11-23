package tccapi.comentario;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tccapi.notificacao.TipoEvento;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tarefa.TarefaRepository;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccAlunoRepository;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class ComentarioService {

    private final ComentarioRepository comentarioRepository;
    private final AcessoTimeline acesso;
    private final UsuarioRepository usuarioRepository;
    private final TarefaRepository tarefaRepository;
    private final TccAlunoRepository tccAlunoRepository;
    private final ApplicationEventPublisher eventos;

    @Transactional
    public ComentarioResponse criar(Long usuarioId, ComentarioRequest request) {
        Tcc tcc = acesso.buscarTcc(request.tccId());
        acesso.exigirMembro(tcc, usuarioId);
        acesso.exigirTccEmAndamento(tcc);
        validarTarefa(request.tarefaId(), tcc);

        Usuario autor = usuarioRepository.getReferenceById(usuarioId);
        Comentario comentario = new Comentario(
                tcc, autor, request.texto(), request.arquivo(), request.tarefaId());
        comentarioRepository.save(comentario);
        ComentarioResponse criado = ComentarioResponse.from(comentario);
        avisarMembros(tcc, TipoEvento.COMENTARIO_CRIADO, criado);
        return criado;
    }

    /** Comentários do TCC, do mais recente para o mais antigo (removidos não aparecem). */
    @Transactional(readOnly = true)
    public List<ComentarioResponse> listarPorTcc(Long usuarioId, Long tccId) {
        Tcc tcc = acesso.buscarTcc(tccId);
        acesso.exigirMembro(tcc, usuarioId);

        return comentarioRepository.findByTccIdAndRemovidoFalseOrderByDataEventoDesc(tccId).stream()
                .map(ComentarioResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComentarioResponse buscarPorId(Long usuarioId, Long id) {
        Comentario comentario = buscarEntidade(id);
        acesso.exigirMembro(comentario.getTcc(), usuarioId);
        return ComentarioResponse.from(comentario);
    }

    @Transactional
    public ComentarioResponse editar(Long usuarioId, Long id, ComentarioUpdateRequest request) {
        Comentario comentario = buscarEntidade(id);
        acesso.exigirMembro(comentario.getTcc(), usuarioId);
        exigirAutor(comentario, usuarioId);
        acesso.exigirTccEmAndamento(comentario.getTcc());

        comentario.editar(request.texto());
        ComentarioResponse editado = ComentarioResponse.from(comentario);
        avisarMembros(comentario.getTcc(), TipoEvento.COMENTARIO_EDITADO, editado);
        return editado;
    }

    /** Exclusão lógica (removido = true), para manter o histórico do TCC. */
    @Transactional
    public void remover(Long usuarioId, Long id) {
        Comentario comentario = buscarEntidade(id);
        acesso.exigirMembro(comentario.getTcc(), usuarioId);
        exigirAutor(comentario, usuarioId);
        comentario.remover();
        avisarMembros(
                comentario.getTcc(),
                TipoEvento.COMENTARIO_REMOVIDO,
                new ComentarioAviso.Removido(
                        comentario.getId(), comentario.getTcc().getId(), comentario.getTarefaId()));
    }

    // ---------- Helpers ----------

    /** Integrantes ativos e orientador, inclusive o autor, para manter as outras abas dele atualizadas. */
    private void avisarMembros(Tcc tcc, TipoEvento evento, Object dados) {
        Set<Long> membros = new LinkedHashSet<>();
        tccAlunoRepository.findByTccIdAndDataSaidaIsNull(tcc.getId())
                .forEach(v -> membros.add(v.getAluno().getId()));
        if (tcc.temOrientador()) {
            membros.add(tcc.getOrientador().getId());
        }
        membros.forEach(id -> eventos.publishEvent(new ComentarioAviso(id, evento, dados)));
    }

    private void validarTarefa(Long tarefaId, Tcc tcc) {
        if (tarefaId == null) {
            return;
        }
        tarefaRepository.findByIdAndRemovidoFalse(tarefaId)
                .filter(t -> t.getTcc().getId().equals(tcc.getId()))
                .orElseThrow(() -> new RegraNegocioException("Tarefa não encontrada neste TCC."));
    }

    private void exigirAutor(Comentario comentario, Long usuarioId) {
        if (!comentario.ehAutor(usuarioId)) {
            throw new AccessDeniedException("Apenas o autor pode alterar ou remover o comentário.");
        }
    }

    private Comentario buscarEntidade(Long id) {
        return comentarioRepository
                .findByIdAndRemovidoFalse(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Comentário não encontrado."));
    }
}