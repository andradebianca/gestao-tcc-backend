package tccapi.solicitacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import tccapi.aluno.Aluno;
import tccapi.aluno.AlunoRepository;
import tccapi.orientador.Orientador;
import tccapi.orientador.OrientadorRepository;
import tccapi.orientador.PerfilAceitacao;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.StatusTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccAluno;
import tccapi.tcc.TccAlunoRepository;
import tccapi.tcc.TccRepository;
import tccapi.termo.TermoService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SolicitacaoServiceTest {

    private static final Long ALUNO = 1L;
    private static final Long ORIENTADOR = 2L;
    private static final Long SOLICITACAO = 3L;
    private static final Long TCC = 4L;

    @Mock
    private SolicitacaoRepository solicitacaoRepository;

    @Mock
    private TccRepository tccRepository;

    @Mock
    private TccAlunoRepository tccAlunoRepository;

    @Mock
    private AlunoRepository alunoRepository;

    @Mock
    private OrientadorRepository orientadorRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private TermoService termoService;

    @InjectMocks
    private SolicitacaoService service;

    private Aluno aluno;
    private Orientador orientador;

    @BeforeEach
    void preparar() {
        aluno = new Aluno("x", "Ana", "ana@teste", null, 1, null, null);
        ReflectionTestUtils.setField(aluno, "id", ALUNO);
        orientador = new Orientador(null, PerfilAceitacao.AMBOS, null, true, null);
        ReflectionTestUtils.setField(orientador, "id", ORIENTADOR);

        when(alunoRepository.findByIdForUpdate(ALUNO)).thenReturn(Optional.of(aluno));
        when(alunoRepository.findById(ALUNO)).thenReturn(Optional.of(aluno));
        when(orientadorRepository.findById(ORIENTADOR)).thenReturn(Optional.of(orientador));
        when(solicitacaoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private SolicitacaoResponse solicitarOrientacao() {
        return service.criar(ALUNO, new SolicitacaoRequest(null, TipoSolicitacao.ORIENTACAO, ORIENTADOR, null));
    }

    private void comTcc(boolean semIdeia) {
        Tcc tcc = semIdeia
                ? Tcc.semIdeia(aluno, ModalidadeTcc.INDIVIDUAL)
                : new Tcc("Tema", null, null, null, ModalidadeTcc.INDIVIDUAL, false, aluno, null);
        ReflectionTestUtils.setField(tcc, "id", TCC);
        when(tccAlunoRepository.findFirstByAlunoIdAndDataSaidaIsNullAndTcc_Status(ALUNO, StatusTcc.EM_ANDAMENTO))
                .thenReturn(Optional.of(new TccAluno(tcc, aluno, true)));
        when(tccRepository.findByIdForUpdate(TCC)).thenReturn(Optional.of(tcc));
    }

    private Solicitacao pendente() {
        Solicitacao s = new Solicitacao(null, aluno, orientador, TipoSolicitacao.ORIENTACAO, null);
        when(solicitacaoRepository.buscarSolicitanteId(SOLICITACAO)).thenReturn(Optional.of(ALUNO));
        when(solicitacaoRepository.findById(SOLICITACAO)).thenReturn(Optional.of(s));
        return s;
    }

    // ---------- 3a: perfil do orientador ----------

    @Test
    void alunoSemIdeiaERejeitadoPorOrientadorComIdeia() {
        orientador.setPerfilAceito(PerfilAceitacao.COM_IDEIA);

        PerfilIncompativelException erro = assertThrows(PerfilIncompativelException.class, this::solicitarOrientacao);

        assertEquals("Este orientador só aceita alunos que já têm uma ideia de TCC.", erro.getMessage());
        verify(solicitacaoRepository, never()).save(any());
    }

    @Test
    void alunoComIdeiaERejeitadoPorOrientadorSemIdeia() {
        comTcc(false);
        orientador.setPerfilAceito(PerfilAceitacao.SEM_IDEIA);

        assertThrows(PerfilIncompativelException.class, this::solicitarOrientacao);
        verify(solicitacaoRepository, never()).save(any());
    }

    @Test
    void tccSemIdeiaContaComoAlunoSemIdeia() {
        comTcc(true);
        orientador.setPerfilAceito(PerfilAceitacao.SEM_IDEIA);

        assertEquals(TCC, solicitarOrientacao().tccId());
    }

    @Test
    void alunoSemTccSolicitaSemTcc() {
        SolicitacaoResponse resposta = solicitarOrientacao();

        assertNull(resposta.tccId());
        assertEquals(StatusSolicitacao.PENDENTE, resposta.status());
    }

    // ---------- 3b: pendência duplicada ----------

    @Test
    void naoPermiteDuasPendentesParaOMesmoOrientador() {
        when(solicitacaoRepository.existsBySolicitanteIdAndDestinatarioIdAndTipoAndStatus(
                        ALUNO, ORIENTADOR, TipoSolicitacao.ORIENTACAO, StatusSolicitacao.PENDENTE))
                .thenReturn(true);

        RegraNegocioException erro = assertThrows(RegraNegocioException.class, this::solicitarOrientacao);

        assertEquals("Você já tem uma solicitação pendente para este orientador.", erro.getMessage());
        verify(solicitacaoRepository, never()).save(any());
    }

    // ---------- 3c: resposta do orientador ----------

    @Test
    void aceitarCriaOTccComOVinculo() {
        Solicitacao s = pendente();

        service.aceitar(ORIENTADOR, SOLICITACAO);

        assertEquals(StatusSolicitacao.ACEITA, s.getStatus());
        assertNotNull(s.getDataResposta());
        assertEquals(orientador, s.getTcc().getOrientador());
        assertEquals(true, s.getTcc().isSemIdeia());
        assertEquals(true, s.getTcc().ehIntegrante(ALUNO));
        verify(tccRepository).save(s.getTcc());
        verify(termoService).aoCriarTcc(s.getTcc(), ORIENTADOR);
    }

    @Test
    void recusarExigeMotivo() {
        Solicitacao s = pendente();

        assertThrows(MotivoObrigatorioException.class, () -> service.recusar(ORIENTADOR, SOLICITACAO, " "));
        assertThrows(MotivoObrigatorioException.class, () -> service.recusar(ORIENTADOR, SOLICITACAO, null));
        assertEquals(StatusSolicitacao.PENDENTE, s.getStatus());
    }

    @Test
    void recusarGuardaMotivoEData() {
        Solicitacao s = pendente();

        service.recusar(ORIENTADOR, SOLICITACAO, "Sem vagas");

        assertEquals(StatusSolicitacao.RECUSADA, s.getStatus());
        assertEquals("Sem vagas", s.getMotivoRejeicao());
        assertNotNull(s.getDataResposta());
        assertNull(s.getTcc());
    }
}
