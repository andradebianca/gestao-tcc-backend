package tccapi.solicitacao;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.aluno.AlunoRepository;
import tccapi.orientador.Orientador;
import tccapi.orientador.OrientadorRepository;
import tccapi.shared.exception.AcessoNegadoException;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.PermissaoTcc;
import tccapi.tcc.StatusTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccAluno;
import tccapi.tcc.TccAlunoRepository;
import tccapi.tcc.TccRepository;
import tccapi.termo.TermoService;
import tccapi.usuario.StatusUser;

@Service
@RequiredArgsConstructor
public class SolicitacaoService {

    private static final int MAX_ALUNOS_POR_TCC = 2;

    private final SolicitacaoRepository solicitacaoRepository;
    private final TccRepository tccRepository;
    private final TccAlunoRepository tccAlunoRepository;
    private final AlunoRepository alunoRepository;
    private final OrientadorRepository orientadorRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TermoService termoService;

    @Transactional
    public SolicitacaoResponse criar(Long usuarioId, SolicitacaoRequest req) {
        Solicitacao solicitacao = req.tccId() == null
                ? criarPelaSituacaoDoAluno(usuarioId, req)
                : criarParaTcc(travarTcc(req.tccId()), usuarioId, req);

        return publicarEvento(solicitacaoRepository.save(solicitacao));
    }

    private Solicitacao criarParaTcc(Tcc tcc, Long usuarioId, SolicitacaoRequest req) {
        return switch (req.tipo()) {
            case PARTICIPACAO -> conviteParaAluno(tcc, usuarioId, req);
            case INGRESSO -> pedidoDeIngresso(tcc, usuarioId, req);
            case ORIENTACAO -> conviteParaOrientador(tcc, usuarioId, req);
        };
    }

    /** Sem tccId: usa o TCC em andamento do aluno ou, se não houver, cria a solicitação sem TCC. */
    private Solicitacao criarPelaSituacaoDoAluno(Long usuarioId, SolicitacaoRequest req) {
        if (req.tipo() == TipoSolicitacao.INGRESSO) {
            throw new RegraNegocioException("Informe o TCC em que você quer ingressar.");
        }
        Aluno aluno = alunoRepository
                .findByIdForUpdate(usuarioId)
                .orElseThrow(() -> new AcessoNegadoException("Apenas alunos podem enviar esta solicitação."));

        Optional<TccAluno> vinculo =
                tccAlunoRepository.findFirstByAlunoIdAndDataSaidaIsNullAndTcc_Status(usuarioId, StatusTcc.EM_ANDAMENTO);
        if (vinculo.isPresent()) {
            return criarParaTcc(travarTcc(vinculo.get().getTcc().getId()), usuarioId, req);
        }
        return req.tipo() == TipoSolicitacao.ORIENTACAO ? orientacaoSemTcc(aluno, req) : duplaSemTcc(aluno, req);
    }

    private Solicitacao orientacaoSemTcc(Aluno aluno, SolicitacaoRequest req) {
        Orientador orientador = orientadorDisponivel(aluno.getId(), req.destinatarioId(), true);
        return new Solicitacao(null, aluno, orientador, TipoSolicitacao.ORIENTACAO, req.mensagem());
    }

    private Solicitacao duplaSemTcc(Aluno aluno, SolicitacaoRequest req) {
        Aluno convidado = buscarConvidado(aluno.getId(), req.destinatarioId());
        if (temTccEmAndamento(convidado.getId())) {
            throw new RegraNegocioException("Este aluno já participa de um TCC em andamento.");
        }
        if (solicitacaoRepository.existsBySolicitanteIdAndDestinatarioIdAndTipoAndStatus(
                aluno.getId(), convidado.getId(), TipoSolicitacao.PARTICIPACAO, StatusSolicitacao.PENDENTE)) {
            throw new RegraNegocioException("Você já tem um convite pendente para este aluno.");
        }
        return new Solicitacao(null, aluno, convidado, TipoSolicitacao.PARTICIPACAO, req.mensagem());
    }

    /** Valida o orientador escolhido para um aluno com ou sem ideia. */
    private Orientador orientadorDisponivel(Long alunoId, Long orientadorId, boolean alunoSemIdeia) {
        if (orientadorId == null) {
            throw new RegraNegocioException("Informe o orientador que será convidado.");
        }
        Orientador orientador = orientadorRepository
                .findById(orientadorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orientador não encontrado."));

        if (orientador.getStatus() == StatusUser.INATIVO || Boolean.FALSE.equals(orientador.getAceitaOrientados())) {
            throw new RegraNegocioException("Este orientador não está aceitando orientandos.");
        }
        if (!orientador.getPerfilAceito().aceita(alunoSemIdeia)) {
            throw new PerfilIncompativelException(alunoSemIdeia);
        }
        if (solicitacaoRepository.existsBySolicitanteIdAndDestinatarioIdAndTipoAndStatus(
                alunoId, orientadorId, TipoSolicitacao.ORIENTACAO, StatusSolicitacao.PENDENTE)) {
            throw new RegraNegocioException("Você já tem uma solicitação pendente para este orientador.");
        }
        return orientador;
    }

    private Aluno buscarConvidado(Long usuarioId, Long convidadoId) {
        if (convidadoId == null) {
            throw new RegraNegocioException("Informe o aluno que será convidado.");
        }
        Aluno convidado = alunoRepository
                .findById(convidadoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno convidado não encontrado."));
        if (convidado.getId().equals(usuarioId)) {
            throw new RegraNegocioException("Você não pode convidar a si mesmo.");
        }
        return convidado;
    }

    private Solicitacao conviteParaAluno(Tcc tcc, Long usuarioId, SolicitacaoRequest req) {
        tcc.exigirLider(usuarioId);
        Aluno remetente = buscarAluno(usuarioId);
        exigirDupla(tcc);
        exigirVagaLivre(tcc);

        Aluno convidado = buscarConvidado(usuarioId, req.destinatarioId());

        if (jaParticipa(tcc, convidado.getId())) {
            throw new RegraNegocioException("Este aluno já participa do TCC.");
        }
        if (solicitacaoRepository.existsByTccIdAndTipoAndStatus(
                tcc.getId(), TipoSolicitacao.PARTICIPACAO, StatusSolicitacao.PENDENTE)) {
            throw new RegraNegocioException("Já existe um convite de dupla pendente para este TCC.");
        }

        return new Solicitacao(tcc, remetente, convidado, TipoSolicitacao.PARTICIPACAO, req.mensagem());
    }

    private Solicitacao pedidoDeIngresso(Tcc tcc, Long usuarioId, SolicitacaoRequest req) {
        exigirDupla(tcc);
        if (!tcc.isAceitaIngresso()) {
            throw new RegraNegocioException("Este TCC não está com a vaga aberta.");
        }
        exigirVagaLivre(tcc);

        Aluno aluno = alunoRepository
                .findById(usuarioId)
                .orElseThrow(() -> new AcessoNegadoException("Apenas alunos podem pedir ingresso em um TCC."));

        if (jaParticipa(tcc, aluno.getId())) {
            throw new RegraNegocioException("Você já participa deste TCC.");
        }
        if (solicitacaoRepository.existsByTccIdAndTipoAndSolicitanteIdAndStatus(
                tcc.getId(), TipoSolicitacao.INGRESSO, aluno.getId(), StatusSolicitacao.PENDENTE)) {
            throw new RegraNegocioException("Você já tem um pedido pendente para este TCC.");
        }

        Aluno lider = tcc.lider();
        if (lider == null) {
            throw new RegraNegocioException("Este TCC não tem integrantes para responder o pedido.");
        }
        return new Solicitacao(tcc, aluno, lider, TipoSolicitacao.INGRESSO, req.mensagem());
    }

    private Solicitacao conviteParaOrientador(Tcc tcc, Long usuarioId, SolicitacaoRequest req) {
        tcc.exigirPermissao(usuarioId, PermissaoTcc.GERENCIAR_ORIENTADOR);
        Aluno remetente = buscarAluno(usuarioId);
        if (tcc.temOrientador()) {
            throw new RegraNegocioException("Este TCC já possui orientador.");
        }
        Orientador orientador = orientadorDisponivel(usuarioId, req.destinatarioId(), tcc.isSemIdeia());

        if (solicitacaoRepository.existsByTccIdAndTipoAndStatus(
                tcc.getId(), TipoSolicitacao.ORIENTACAO, StatusSolicitacao.PENDENTE)) {
            throw new RegraNegocioException("Já existe um convite de orientação pendente para este TCC.");
        }

        return new Solicitacao(tcc, remetente, orientador, TipoSolicitacao.ORIENTACAO, req.mensagem());
    }

    @Transactional
    public SolicitacaoResponse aceitar(Long usuarioId, Long solicitacaoId) {
        Tcc tcc = travar(solicitacaoId);
        Solicitacao s = buscar(solicitacaoId);
        exigirPodeResponder(s, usuarioId);

        s.aceitar();

        if (s.getTcc() == null) {
            criarTccDoAceite(s, usuarioId);
            return publicarEvento(s);
        }

        switch (s.getTipo()) {
            case PARTICIPACAO -> entrarNoTcc(tcc, s.getDestinatario().getId(), usuarioId);
            case INGRESSO -> entrarNoTcc(tcc, s.getSolicitante().getId(), usuarioId);
            case ORIENTACAO -> {
                if (tcc.temOrientador()) {
                    throw new RegraNegocioException("Este TCC já possui orientador.");
                }
                Orientador orientador = orientadorRepository
                        .findById(s.getDestinatario().getId())
                        .orElseThrow(() -> new RecursoNaoEncontradoException("Orientador não encontrado."));
                tcc.definirOrientador(orientador);
                termoService.aoDefinirOrientador(tcc, usuarioId);
                cancelarPendentes(tcc.getId(), List.of(TipoSolicitacao.ORIENTACAO));
            }
        }
        return publicarEvento(s);
    }

    @Transactional
    public SolicitacaoResponse recusar(Long usuarioId, Long solicitacaoId, String motivo) {
        travar(solicitacaoId);
        Solicitacao s = buscar(solicitacaoId);
        exigirPodeResponder(s, usuarioId);
        if (s.getTipo() == TipoSolicitacao.ORIENTACAO && (motivo == null || motivo.isBlank())) {
            throw new MotivoObrigatorioException();
        }
        s.recusar(motivo);
        return publicarEvento(s);
    }

    @Transactional
    public SolicitacaoResponse cancelar(Long usuarioId, Long solicitacaoId) {
        travar(solicitacaoId);
        Solicitacao s = buscar(solicitacaoId);
        exigirPodeCancelar(s, usuarioId);
        s.cancelar();
        return publicarEvento(s);
    }

    /** Aceite de uma solicitação sem TCC: o vínculo nasce junto com um TCC ainda sem tema. */
    private void criarTccDoAceite(Solicitacao s, Long quemAceitou) {
        Aluno solicitante = buscarAluno(s.getSolicitante().getId());
        exigirSemTccEmAndamento(solicitante.getId());

        boolean dupla = s.getTipo() == TipoSolicitacao.PARTICIPACAO;
        Tcc tcc = Tcc.semIdeia(solicitante, dupla ? ModalidadeTcc.DUPLA : ModalidadeTcc.INDIVIDUAL);
        Aluno convidado = null;
        if (dupla) {
            convidado = alunoRepository
                    .findByIdForUpdate(s.getDestinatario().getId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
            exigirSemTccEmAndamento(convidado.getId());
            tcc.adicionarIntegrante(convidado);
        } else {
            Orientador orientador = orientadorRepository
                    .findById(s.getDestinatario().getId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Orientador não encontrado."));
            tcc.definirOrientador(orientador);
        }

        tccRepository.save(tcc);
        s.vincular(tcc);
        termoService.aoCriarTcc(tcc, quemAceitou);

        aoEntrarEmTcc(solicitante.getId());
        if (convidado != null) {
            aoEntrarEmTcc(convidado.getId());
        }
    }

    /** Quem passa a ter TCC deixa de ter pedidos de aluno sem TCC. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoEntrarEmTcc(Long alunoId) {
        solicitacaoRepository.buscarPendentesSemTcc(alunoId).forEach(Solicitacao::cancelar);
    }

    private void entrarNoTcc(Tcc tcc, Long alunoId, Long quemAceitou) {
        long ocupadas = tccAlunoRepository.countByTccIdAndDataSaidaIsNull(tcc.getId());
        if (ocupadas >= MAX_ALUNOS_POR_TCC) {
            throw new RegraNegocioException("O TCC já possui dupla completa.");
        }
        Aluno aluno = alunoRepository
                .findById(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));

        exigirSemTccEmAndamento(alunoId);

        tccAlunoRepository.save(tcc.adicionarIntegrante(aluno));
        aoEntrarEmTcc(alunoId);
        termoService.aoMudarAlunos(tcc, quemAceitou, "Um aluno entrou no TCC.");

        if (ocupadas + 1 >= MAX_ALUNOS_POR_TCC) {
            tcc.fecharVaga();
            cancelarPendentes(tcc.getId(), List.of(TipoSolicitacao.PARTICIPACAO, TipoSolicitacao.INGRESSO));
        }
    }

    /** Cancela o que ficou pendente em nome de quem saiu. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void aoSairDoTcc(Long tccId, Long alunoId) {
        solicitacaoRepository
                .findByTccIdAndSolicitanteIdAndStatus(tccId, alunoId, StatusSolicitacao.PENDENTE)
                .forEach(Solicitacao::cancelar);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void aoTornarIndividual(Long tccId) {
        cancelarPendentes(tccId, List.of(TipoSolicitacao.PARTICIPACAO, TipoSolicitacao.INGRESSO));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void aoExcluirTcc(Long tccId) {
        solicitacaoRepository.deleteAll(solicitacaoRepository.findByTccId(tccId));
    }

    private void cancelarPendentes(Long tccId, List<TipoSolicitacao> tipos) {
        solicitacaoRepository
                .findByTccIdAndTipoInAndStatus(tccId, tipos, StatusSolicitacao.PENDENTE)
                .forEach(s -> s.cancelar());
    }

    @Transactional(readOnly = true)
    public Page<SolicitacaoResponse> listarRecebidas(Long usuarioId, StatusSolicitacao status, Pageable pageable) {
        List<StatusSolicitacao> filtro = status == null ? Arrays.asList(StatusSolicitacao.values()) : List.of(status);
        List<Long> tccsLiderados = tccAlunoRepository.findByAlunoIdAndDataSaidaIsNull(usuarioId).stream()
                .map(TccAluno::getTcc)
                .filter(t -> t.ehLider(usuarioId))
                .map(Tcc::getId)
                .toList();
        return solicitacaoRepository
                .buscarRecebidas(usuarioId, tccsLiderados, filtro, pageable)
                .map(SolicitacaoResponse::de);
    }

    @Transactional(readOnly = true)
    public Page<SolicitacaoResponse> listarEnviadas(Long usuarioId, StatusSolicitacao status, Pageable pageable) {
        Page<Solicitacao> page = (status == null)
                ? solicitacaoRepository.findBySolicitanteId(usuarioId, pageable)
                : solicitacaoRepository.findBySolicitanteIdAndStatus(usuarioId, status, pageable);
        return page.map(SolicitacaoResponse::de);
    }

    @Transactional(readOnly = true)
    public Page<SolicitacaoResponse> listarPorTcc(Long usuarioId, Long tccId, Pageable pageable) {
        Tcc tcc = tccRepository
                .findById(tccId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("TCC não encontrado."));
        tcc.exigirIntegrante(usuarioId);
        return solicitacaoRepository.findByTccId(tccId, pageable).map(SolicitacaoResponse::de);
    }

    private Solicitacao buscar(Long id) {
        return solicitacaoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Solicitação não encontrada."));
    }

    private SolicitacaoResponse publicarEvento(Solicitacao s) {
        SolicitacaoResponse response = SolicitacaoResponse.de(s);
        // o pedido de ingresso é do líder atual, que pode não ser o destinatário gravado
        Aluno lider = s.getTipo() == TipoSolicitacao.INGRESSO ? s.getTcc().lider() : null;
        Long destinatarioId =
                lider != null ? lider.getId() : s.getDestinatario().getId();
        eventPublisher.publishEvent(new SolicitacaoAviso(destinatarioId, response));
        return response;
    }

    private Aluno buscarAluno(Long id) {
        return alunoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
    }

    /** Pedido de ingresso é respondido pelo líder; os convites, só por quem foi convidado. */
    private void exigirPodeResponder(Solicitacao s, Long usuarioId) {
        if (s.getTipo() == TipoSolicitacao.INGRESSO) {
            s.getTcc().exigirLider(usuarioId);
        } else if (!s.getDestinatario().getId().equals(usuarioId)) {
            throw new AcessoNegadoException("Somente o destinatário pode responder esta solicitação.");
        }
    }

    /** Pedido de ingresso, só quem pediu cancela; os convites do TCC seguem a permissão de quem convida. */
    private void exigirPodeCancelar(Solicitacao s, Long usuarioId) {
        if (s.getTcc() == null) {
            if (!s.getSolicitante().getId().equals(usuarioId)) {
                throw new AcessoNegadoException("Somente quem enviou a solicitação pode cancelá-la.");
            }
            return;
        }
        switch (s.getTipo()) {
            case INGRESSO -> {
                if (!s.getSolicitante().getId().equals(usuarioId)) {
                    throw new AcessoNegadoException("Somente quem pediu o ingresso pode cancelar o pedido.");
                }
            }
            case PARTICIPACAO -> s.getTcc().exigirLider(usuarioId);
            case ORIENTACAO -> s.getTcc().exigirPermissao(usuarioId, PermissaoTcc.GERENCIAR_ORIENTADOR);
        }
    }

    /**
     * Trava o TCC da solicitação ou, se ela não tiver um, o aluno que a enviou.
     *
     * @return o TCC travado, ou null.
     */
    private Tcc travar(Long solicitacaoId) {
        Optional<Long> tccId = solicitacaoRepository.buscarTccId(solicitacaoId);
        if (tccId.isPresent()) {
            return travarTcc(tccId.get());
        }
        Long alunoId = solicitacaoRepository
                .buscarSolicitanteId(solicitacaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Solicitação não encontrada."));
        alunoRepository.findByIdForUpdate(alunoId);
        return null;
    }

    private Tcc travarTcc(Long tccId) {
        return tccRepository
                .findByIdForUpdate(tccId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("TCC não encontrado."));
    }

    private boolean temTccEmAndamento(Long alunoId) {
        return tccAlunoRepository.existsByAlunoIdAndDataSaidaIsNullAndTcc_Status(alunoId, StatusTcc.EM_ANDAMENTO);
    }

    private void exigirSemTccEmAndamento(Long alunoId) {
        if (temTccEmAndamento(alunoId)) {
            throw new RegraNegocioException("Este aluno já participa de um TCC em andamento.");
        }
    }

    private void exigirDupla(Tcc tcc) {
        if (tcc.getModalidade() != ModalidadeTcc.DUPLA) {
            throw new RegraNegocioException("Este TCC é individual.");
        }
    }

    private void exigirVagaLivre(Tcc tcc) {
        if (tccAlunoRepository.countByTccIdAndDataSaidaIsNull(tcc.getId()) >= MAX_ALUNOS_POR_TCC) {
            throw new RegraNegocioException("O TCC já possui dupla completa.");
        }
    }

    private boolean jaParticipa(Tcc tcc, Long alunoId) {
        return tccAlunoRepository.existsByTccIdAndAlunoIdAndDataSaidaIsNull(tcc.getId(), alunoId);
    }
}
