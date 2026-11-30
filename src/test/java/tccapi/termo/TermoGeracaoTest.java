package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.persistence.EntityManager;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.orientador.Orientador;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.solicitacao.SolicitacaoRepository;
import tccapi.solicitacao.SolicitacaoRequest;
import tccapi.solicitacao.SolicitacaoService;
import tccapi.solicitacao.TipoSolicitacao;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccRepository;
import tccapi.tcc.TccRequest;
import tccapi.tcc.TccService;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

/** Passa pelos serviços reais de TCC e de solicitação, que é onde o termo é gerado. */
@SpringBootTest
@Transactional
class TermoGeracaoTest {

    @Autowired
    private EntityManager em;

    @Autowired
    private TccService tccService;

    @Autowired
    private SolicitacaoService solicitacaoService;

    @Autowired
    private SolicitacaoRepository solicitacoes;

    @Autowired
    private TermoService termoService;

    @Autowired
    private TermoOficialRepository termos;

    @Autowired
    private TccRepository tccs;

    private Aluno ana;
    private Aluno bruno;
    private Orientador otto;
    private Usuario admin;

    @BeforeEach
    void preparar() {
        ana = new Aluno("x", "Ana", "ana.ger@teste", null, 701, null, null);
        bruno = new Aluno("x", "Bruno", "bruno.ger@teste", null, 702, null, null);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.ger@teste");
        otto.setSenha("x");
        admin = new Usuario("x", "Coordenação", "coord.ger@teste", null);
        admin.setPerfil(TipoPerfil.ADMINISTRADOR);
        List.of(ana, bruno, otto, admin).forEach(em::persist);
    }

    private ModeloTermo modeloAtivo(ModalidadeTcc modalidade) {
        ModeloTermo modelo = new ModeloTermo(
                TipoTermo.COMPROMETIMENTO, modalidade, modalidade.name(), "arq-" + modalidade, "h", admin);
        modelo.ativar();
        em.persist(modelo);
        return modelo;
    }

    private Long criarTcc(ModalidadeTcc modalidade) {
        Long id = tccService
                .criar(new TccRequest("T", null, EtapaTcc.Tcc1, modalidade, null, false, null), ana.getEmail())
                .id();
        proximaRequisicao();
        return id;
    }

    private void convidarEAceitar(Long tccId, TipoSolicitacao tipo, Usuario convidado) {
        Long id = solicitacaoService
                .criar(ana.getId(), new SolicitacaoRequest(tccId, tipo, convidado.getId(), null))
                .id();
        proximaRequisicao();
        solicitacaoService.aceitar(convidado.getId(), id);
        proximaRequisicao();
    }

    private void proximaRequisicao() {
        em.flush();
        em.clear();
    }

    /** Do mais antigo para o mais novo. */
    private List<TermoOficial> termosDo(Long tccId) {
        return termos.findByTccIdOrderByDataEventoDesc(tccId).stream()
                .sorted(Comparator.comparing(TermoOficial::getId))
                .toList();
    }

    private static List<Long> signatarios(TermoOficial termo) {
        return termo.getAssinaturas().stream()
                .map(a -> a.getSignatario().getId())
                .toList();
    }

    @Test
    void tccNovoJaTemTermoIndividualAguardandoOrientadorMesmoSendoDupla() {
        ModeloTermo individual = modeloAtivo(ModalidadeTcc.INDIVIDUAL);
        modeloAtivo(ModalidadeTcc.DUPLA);

        TermoOficial termo = termosDo(criarTcc(ModalidadeTcc.DUPLA)).get(0);

        assertEquals(StatusTermo.AGUARDANDO_ORIENTADOR, termo.getStatus());
        assertEquals(TipoTermo.COMPROMETIMENTO, termo.getTipoTermo());
        assertEquals(individual.getId(), termo.getModelo().getId());
        assertEquals(ana.getId(), termo.getAutor().getId());
    }

    @Test
    void semModeloAtivoOTccECriadoDoMesmoJeito() {
        TermoOficial termo = termosDo(criarTcc(ModalidadeTcc.INDIVIDUAL)).get(0);

        assertNull(termo.getModelo());
        assertEquals(StatusTermo.AGUARDANDO_ORIENTADOR, termo.getStatus());
    }

    @Test
    void parceiroEntrandoTrocaPeloTermoDeDuplaEOrientadorLibera() {
        modeloAtivo(ModalidadeTcc.INDIVIDUAL);
        ModeloTermo dupla = modeloAtivo(ModalidadeTcc.DUPLA);
        Long tccId = criarTcc(ModalidadeTcc.DUPLA);

        convidarEAceitar(tccId, TipoSolicitacao.PARTICIPACAO, bruno);
        convidarEAceitar(tccId, TipoSolicitacao.ORIENTACAO, otto);

        List<TermoOficial> historico = termosDo(tccId);
        assertEquals(2, historico.size());
        assertEquals(StatusTermo.CANCELADO, historico.get(0).getStatus());
        TermoOficial atual = historico.get(1);
        assertEquals(StatusTermo.PENDENTE_ASSINATURA, atual.getStatus());
        assertEquals(dupla.getId(), atual.getModelo().getId());
        assertEquals(List.of(ana.getId(), bruno.getId(), otto.getId()), signatarios(atual));
    }

    @Test
    void parceiroEntrandoDepoisDeAssinaturaCancelaSemPerderAEvidencia() {
        modeloAtivo(ModalidadeTcc.INDIVIDUAL);
        Long tccId = criarTcc(ModalidadeTcc.DUPLA);
        convidarEAceitar(tccId, TipoSolicitacao.ORIENTACAO, otto);
        termosDo(tccId).get(0).assinar(ana.getId(), "v1", "h1", "ip", "cod-ger-1");
        proximaRequisicao();

        convidarEAceitar(tccId, TipoSolicitacao.PARTICIPACAO, bruno);

        List<TermoOficial> historico = termosDo(tccId);
        assertEquals(StatusTermo.CANCELADO, historico.get(0).getStatus());
        assertEquals(
                StatusAssinatura.ASSINADA,
                historico.get(0).getAssinaturas().get(0).getStatus());
        assertEquals(StatusTermo.PENDENTE_ASSINATURA, historico.get(1).getStatus());
        assertEquals(List.of(ana.getId(), bruno.getId(), otto.getId()), signatarios(historico.get(1)));
        assertThrows(RegraNegocioException.class, () -> tccService.remover(tccId, ana.getEmail()));
    }

    @Test
    void tccSemAssinaturaPodeSerExcluidoComOsTermos() {
        modeloAtivo(ModalidadeTcc.INDIVIDUAL);
        Long tccId = criarTcc(ModalidadeTcc.INDIVIDUAL);
        convidarEAceitar(tccId, TipoSolicitacao.ORIENTACAO, otto);
        TermoOficial recusado = termosDo(tccId).get(0);
        recusado.recusar(ana.getId(), "Erro no texto", "ip");
        termos.save(recusado.reabrir(em.getReference(Aluno.class, ana.getId()), ModalidadeTcc.INDIVIDUAL, null));
        // a exclusão de TCC com solicitações já era barrada pelo banco antes deste módulo
        solicitacoes.deleteAll();
        proximaRequisicao();

        tccService.remover(tccId, ana.getEmail());
        proximaRequisicao();

        assertEquals(0, termosDo(tccId).size());
        assertEquals(false, tccs.existsById(tccId));
    }

    @Test
    void administradorGeraOsTermosDosTccsAntigosUmaVezSo() {
        Tcc antigo = new Tcc("Antigo", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, ana, null);
        antigo.definirOrientador(otto);
        em.persist(antigo);
        proximaRequisicao();

        assertThrows(AccessDeniedException.class, () -> termoService.gerarPendentes(ana));
        assertEquals(1, termoService.gerarPendentes(admin));
        proximaRequisicao();
        assertEquals(0, termoService.gerarPendentes(admin));

        assertEquals(
                StatusTermo.PENDENTE_ASSINATURA, termosDo(antigo.getId()).get(0).getStatus());
    }
}
