package tccapi.tarefa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tccapi.entrega.Entrega;
import tccapi.entrega.EntregaRepository;
import tccapi.entrega.EntregaService;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.tcc.Tcc;
import tccapi.timeline.AcaoAlteracao;
import tccapi.timeline.AcessoTimeline;
import tccapi.timeline.AlteracaoService;
import tccapi.timeline.EntidadeAlterada;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/**
 * Regras de permissão das tarefas:
 *
 * <ul>
 *   <li>criar, listar, buscar: qualquer membro do TCC (participante ativo ou orientador);
 *   <li>editar e remover: apenas o autor da tarefa.
 * </ul>
 *
 * <p>Entrega, conclusão e devolução ficam no {@link EntregaService}.
 */
@Service
@RequiredArgsConstructor
public class TarefaService {

    private final TarefaRepository tarefaRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoTimeline acesso;
    private final EntregaRepository entregaRepository;
    private final AlteracaoService alteracoes;

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Transactional
    public TarefaResponse criar(Long usuarioId, TarefaRequest request) {
        Tcc tcc = acesso.buscarTcc(request.tccId());
        acesso.exigirMembro(tcc, usuarioId);
        acesso.exigirTccEmAndamento(tcc);

        Usuario autor = usuarioRepository.getReferenceById(usuarioId);
        Tarefa tarefa = new Tarefa(
                tcc,
                autor,
                request.titulo(),
                request.descricao(),
                request.prazoInicial(),
                request.prazoEntrega(),
                request.exigirArquivo(),
                request.arquivoIds());

        tarefaRepository.save(tarefa);
        registrar(tarefa, usuarioId, AcaoAlteracao.CRIADA, "Tarefa \"" + tarefa.getTitulo() + "\" criada.");
        return TarefaResponse.from(tarefa);
    }

    /** Tarefas do TCC ordenadas pelo prazo de entrega, opcionalmente filtradas por status. */
    @Transactional(readOnly = true)
    public List<TarefaResponse> listarPorTcc(Long usuarioId, Long tccId, StatusTarefa status) {
        Tcc tcc = acesso.buscarTcc(tccId);
        acesso.exigirMembro(tcc, usuarioId);

        List<Tarefa> tarefas = status == null
                ? tarefaRepository.findByTccIdAndRemovidoFalseOrderByPrazoEntregaAsc(tccId)
                : tarefaRepository.findByTccIdAndStatusAndRemovidoFalseOrderByPrazoEntregaAsc(tccId, status);

        return tarefas.stream().map(TarefaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TarefaResponse buscarPorId(Long usuarioId, Long id) {
        Tarefa tarefa = buscarEntidade(id);
        acesso.exigirMembro(tarefa.getTcc(), usuarioId);
        return TarefaResponse.from(tarefa);
    }

    @Transactional
    public TarefaResponse editar(Long usuarioId, Long id, TarefaUpdateRequest request) {
        Tarefa tarefa = buscarEntidade(id);
        acesso.exigirMembro(tarefa.getTcc(), usuarioId);
        exigirAutor(tarefa, usuarioId);
        acesso.exigirTccEmAndamento(tarefa.getTcc());

        String titulo = tarefa.getTitulo();
        String descricao = tarefa.getDescricao();
        LocalDateTime inicio = tarefa.getPrazoInicial();
        LocalDateTime entrega = tarefa.getPrazoEntrega();
        List<String> arquivos = List.copyOf(tarefa.getArquivoIds());

        tarefa.editar(
                request.titulo(),
                request.descricao(),
                request.prazoInicial(),
                request.prazoEntrega(),
                request.arquivoIds());

        List<String> mudancas = new ArrayList<>();
        if (!titulo.equals(tarefa.getTitulo())) {
            mudancas.add("título (era \"" + titulo + "\")");
        }
        if (!Objects.equals(descricao, tarefa.getDescricao())) {
            mudancas.add("descrição");
        }
        if (!inicio.equals(tarefa.getPrazoInicial())) {
            mudancas.add("prazo inicial de " + DATA_HORA.format(inicio) + " para "
                    + DATA_HORA.format(tarefa.getPrazoInicial()));
        }
        if (!entrega.equals(tarefa.getPrazoEntrega())) {
            mudancas.add("prazo de entrega de " + DATA_HORA.format(entrega) + " para "
                    + DATA_HORA.format(tarefa.getPrazoEntrega()));
        }
        if (!arquivos.equals(tarefa.getArquivoIds())) {
            mudancas.add("arquivos");
        }
        if (!mudancas.isEmpty()) {
            registrar(
                    tarefa,
                    usuarioId,
                    AcaoAlteracao.EDITADA,
                    "Tarefa \"" + tarefa.getTitulo() + "\" editada: " + String.join(", ", mudancas) + ".");
        }
        return TarefaResponse.from(tarefa);
    }

    /** Exclusão lógica (removido = true), para manter o histórico do TCC. */
    @Transactional
    public void remover(Long usuarioId, Long id) {
        Tarefa tarefa = buscarEntidade(id);
        acesso.exigirMembro(tarefa.getTcc(), usuarioId);
        exigirAutor(tarefa, usuarioId);
        tarefa.remover();
        registrar(tarefa, usuarioId, AcaoAlteracao.REMOVIDA, "Tarefa \"" + tarefa.getTitulo() + "\" removida.");
    }

    // ---------- Helpers ----------

    private void registrar(Tarefa tarefa, Long usuarioId, AcaoAlteracao acao, String descricao) {
        alteracoes.registrar(
                tarefa.getTcc(), usuarioId, EntidadeAlterada.TAREFA, tarefa.getId(), acao, descricao);
    }

    private void exigirAutor(Tarefa tarefa, Long usuarioId) {
        if (!tarefa.ehAutor(usuarioId)) {
            throw new AccessDeniedException("Apenas o autor pode alterar ou remover a tarefa.");
        }
    }

    private Tarefa buscarEntidade(Long id) {
        return tarefaRepository
                .findByIdAndRemovidoFalse(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Tarefa não encontrada."));
    }

    @Transactional(readOnly = true)
public List<TarefaOrientadorResponse> listarPorOrientador(
        Long logadoId, Long orientadorId, StatusTarefa status, LocalDate de, LocalDate ate) {

    // org.springframework.security.access.AccessDeniedException -> 403
    if (!logadoId.equals(orientadorId)) {
        throw new AccessDeniedException("Acesso permitido apenas ao próprio orientador");
    }

    if (de != null && ate != null && de.isAfter(ate)) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "'de' não pode ser posterior a 'ate'");
    }

    // limites padrão evitam parâmetro de data nulo (dá erro no PostgreSQL)
    List<Tarefa> tarefas = tarefaRepository.buscarPorOrientador(
            orientadorId,
            status,
            (de != null ? de : LocalDate.of(1900, 1, 1)).atStartOfDay(),
            (ate != null ? ate : LocalDate.of(9999, 12, 31)).atTime(23, 59, 59));

    if (tarefas.isEmpty()) {
        return List.of();
    }

    Map<Long, Entrega> ultimas = entregaRepository
            .buscarUltimasPorTarefas(tarefas.stream().map(Tarefa::getId).toList())
            .stream()
            .collect(Collectors.toMap(e -> e.getTarefa().getId(), Function.identity()));

    return tarefas.stream()
            .map(t -> {
                Entrega e = ultimas.get(t.getId());
                return new TarefaOrientadorResponse(
                        TarefaResponse.from(t),
                        t.getTcc().getTitulo(),
                        t.isExigirArquivo(),
                        e != null && e.isDevolvida(),
                        e != null ? e.getId() : null,
                        e != null ? e.getDataEnvio() : null);
            })
            .toList();
}
}