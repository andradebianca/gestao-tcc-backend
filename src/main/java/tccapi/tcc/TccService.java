package tccapi.tcc;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tccapi.aluno.Aluno;
import tccapi.aluno.AlunoRepository;
import tccapi.orientador.OrientadorRepository;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.solicitacao.AlunoResumoResponse;
import tccapi.solicitacao.SolicitacaoService;
import tccapi.tarefa.Tarefa;
import tccapi.tarefa.TarefaRepository;
import tccapi.termo.TermoService;
import tccapi.timeline.TimelineService;

@Service
@RequiredArgsConstructor
public class TccService {

    private final TccRepository tccRepository;
    private final TccAlunoRepository tccAlunoRepository;
    private final AlunoRepository alunoRepository;
    private final OrientadorRepository orientadorRepository;
    private final TarefaRepository tarefaRepository;
    private final TermoService termoService;
    private final SolicitacaoService solicitacaoService;
    private final TimelineService timelineService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TccResponse criar(TccRequest request, String loginLogado) {
        Aluno criador = buscarAlunoPorEmail(loginLogado);

        exigirAlunoSemTccAtivo(criador.getId());

        Tcc anterior = null;
        if (request.tccAnteriorId() != null) {
            anterior = tccRepository
                    .findById(request.tccAnteriorId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("TCC anterior não encontrado"));
        }

        // O construtor do Tcc já cuida de popular os campos e adicionar o criador como TccAluno (admin)
        Tcc tcc = new Tcc(
                request.titulo(),
                request.descricao(),
                request.areaPesquisa(),
                request.etapa(),
                request.modalidade(),
                request.aceitaIngresso(),
                criador,
                anterior);

        tccRepository.save(tcc); // CascadeType.ALL salva o TccAluno automaticamente
        solicitacaoService.aoEntrarEmTcc(criador.getId());
        termoService.aoCriarTcc(tcc, criador.getId());

        return TccResponse.from(tcc);
    }

    @Transactional(readOnly = true)
    public List<TccResponse> listar() {
        return tccRepository.findAll().stream().map(TccResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TccResponse buscarPorId(Long id) {
        return TccResponse.from(buscarEntidade(id));
    }

    @Transactional
    public TccResponse atualizar(Long id, TccUpdateRequest request, String loginLogado) {
        Tcc tcc = travar(id);
        Long alunoId = buscarAlunoPorEmail(loginLogado).getId();
        boolean trocaModalidade = request.modalidade() != null && request.modalidade() != tcc.getModalidade();
        // confere tudo antes de mudar qualquer coisa
        tcc.exigirPermissao(alunoId, PermissaoTcc.EDITAR_TCC);
        if (trocaModalidade) {
            tcc.exigirLider(alunoId);
        }

        tcc.atualizarInfoTcc(request.titulo(), request.descricao(), request.areaPesquisa());
        if (trocaModalidade) {
            tcc.alterarModalidade(request.modalidade());
            if (request.modalidade() == ModalidadeTcc.INDIVIDUAL) {
                solicitacaoService.aoTornarIndividual(tcc.getId());
            }
        }
        return TccResponse.from(tcc);
    }

    @Transactional
    public TccResponse alterarVagaAberta(Long id, boolean aberta, String loginLogado) {
        Tcc tcc = travar(id);
        tcc.exigirLider(buscarAlunoPorEmail(loginLogado).getId());

        if (aberta) {
            tcc.abrirVaga();
        } else {
            tcc.fecharVaga();
        }

        return TccResponse.from(tcc);
    }

    /** O líder define o que o outro integrante pode fazer. */
    @Transactional
    public TccResponse alterarPermissoes(Long id, Long alunoId, Set<PermissaoTcc> permissoes, String loginLogado) {
        Tcc tcc = travar(id);
        tcc.exigirLider(buscarAlunoPorEmail(loginLogado).getId());

        if (tcc.definirPermissoes(alunoId, permissoes)) {
            eventPublisher.publishEvent(PermissoesAviso.de(tcc, alunoId));
        }
        return TccResponse.from(tcc);
    }

    /** O aluno logado deixa a dupla; o TCC continua com o outro integrante. */
    @Transactional
    public void sair(Long id, String loginLogado) {
        Tcc tcc = travar(id);
        Aluno aluno = buscarAlunoPorEmail(loginLogado);
        tcc.exigirIntegrante(aluno.getId());
        tcc.exigirEmAndamento();

        Aluno novoLider = tcc.retirarIntegrante(aluno.getId());
        if (novoLider != null) {
            eventPublisher.publishEvent(PermissoesAviso.de(tcc, novoLider.getId()));
        }
        solicitacaoService.aoSairDoTcc(tcc.getId(), aluno.getId());
        termoService.aoMudarAlunos(tcc, aluno.getId(), "Um aluno saiu do TCC.");
    }

    /** Só o único integrante exclui; havendo dupla, quem não quer continuar sai. */
    @Transactional
    public void remover(Long id, String loginLogado) {
        Tcc tcc = travar(id);
        tcc.exigirIntegrante(buscarAlunoPorEmail(loginLogado).getId());

        if (tcc.participantesAtivos().size() > 1) {
            throw new RegraNegocioException("Um TCC em dupla não pode ser excluído. Saia do TCC.");
        }
        if (tccRepository.existsByTccAnteriorId(id)) {
            throw new RegraNegocioException("Este TCC é o anterior de outro TCC e não pode ser excluído.");
        }

        // os termos primeiro: é ali que a assinatura bloqueia a exclusão
        termoService.aoExcluirTcc(tcc);
        solicitacaoService.aoExcluirTcc(tcc.getId());
        timelineService.aoExcluirTcc(tcc.getId());
        tccRepository.delete(tcc);
    }

    // ---------- Listagens para convite e ingresso ----------

    /** Todos os alunos sem TCC ativo (exceto o logado), para o front exibir na hora de convidar. */
    @Transactional(readOnly = true)
    public List<AlunoResumoResponse> listarAlunosSemTcc(String loginLogado) {
        Aluno logado = buscarAlunoPorEmail(loginLogado);

        return alunoRepository.buscarSemTccAtivo(logado.getId(), StatusTcc.EM_ANDAMENTO).stream()
                .map(AlunoResumoResponse::from)
                .toList();
    }

    /** TCCs em dupla com vaga aberta, para o aluno sem TCC pedir ingresso. */
    @Transactional(readOnly = true)
    public List<TccVagaResponse> listarTccsComVagaAberta(String loginLogado) {
        Aluno logado = buscarAlunoPorEmail(loginLogado);

        exigirAlunoSemTccAtivo(logado.getId());

        return tccRepository.buscarComVagaAberta(StatusTcc.EM_ANDAMENTO, ModalidadeTcc.DUPLA).stream()
                .map(TccVagaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TccResumoResponse> listarPorOrientador(Long orientadorId) {
    if (!orientadorRepository.existsById(orientadorId)) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Orientador não encontrado");
    }

    List<Tcc> tccs = tccRepository.findByOrientadorIdOrderByTituloAsc(orientadorId);
    if (tccs.isEmpty()) {
        return List.of();
    }

    // uma query só para as tarefas de todos os TCCs do orientador
    Map<Long, List<Tarefa>> tarefasPorTcc = tarefaRepository
            .findByTccIdInAndRemovidoFalse(tccs.stream().map(Tcc::getId).toList())
            .stream()
            .collect(Collectors.groupingBy(t -> t.getTcc().getId()));

    return tccs.stream()
            .map(t -> TccResumoResponse.from(t, tarefasPorTcc.getOrDefault(t.getId(), List.of())))
            .toList();
    }

    // ---------- Helpers ----------

    private boolean alunoTemTccAtivo(Long alunoId) {
        return tccAlunoRepository.existsByAlunoIdAndDataSaidaIsNullAndTcc_Status(alunoId, StatusTcc.EM_ANDAMENTO);
    }

    private void exigirAlunoSemTccAtivo(Long alunoId) {
        if (alunoTemTccAtivo(alunoId)) {
            throw new RegraNegocioException("Você já participa de um TCC em andamento");
        }
    }

    /** Trava o TCC para duas mudanças de integrantes ou de vaga não passarem juntas. */
    private Tcc travar(Long id) {
        return tccRepository
                .findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("TCC não encontrado"));
    }

    private Tcc buscarEntidade(Long id) {
        return tccRepository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("TCC não encontrado"));
    }

    private Aluno buscarAlunoPorEmail(String email) {
        return alunoRepository
                .findByEmail(email)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado"));
    }
}