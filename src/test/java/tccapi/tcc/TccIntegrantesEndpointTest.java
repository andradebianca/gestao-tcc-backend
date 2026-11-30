package tccapi.tcc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tccapi.aluno.Aluno;
import tccapi.cursos.Cursos;
import tccapi.notificacao.Notificador;
import tccapi.notificacao.SolicitacaoListener;
import tccapi.notificacao.TipoEvento;
import tccapi.orientador.Orientador;
import tccapi.reuniao.Reuniao;
import tccapi.solicitacao.Solicitacao;
import tccapi.solicitacao.SolicitacaoAviso;
import tccapi.solicitacao.SolicitacaoResponse;
import tccapi.solicitacao.StatusSolicitacao;
import tccapi.solicitacao.TipoSolicitacao;
import tccapi.tarefa.Tarefa;
import tccapi.termo.ModeloTermo;
import tccapi.termo.StatusTermo;
import tccapi.termo.TermoOficial;
import tccapi.termo.TermoOficialRepository;
import tccapi.termo.TipoTermo;
import tccapi.usuario.Usuario;

/** Permissões dos integrantes, saída da dupla, modalidade, vaga e participantes. */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class TccIntegrantesEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private TermoOficialRepository termos;

    @Autowired
    private ApplicationEvents eventos;

    private MockMvc mvc;
    private Cursos curso;
    private Aluno ana;
    private Aluno bia;
    private Aluno caio;
    private Orientador otto;
    /** Dupla formada: Ana (criadora) e Bia. */
    private Tcc dupla;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        curso = new Cursos("Computação");
        em.persist(curso);
        ana = aluno("Ana", 801);
        bia = aluno("Bia", 802);
        caio = aluno("Caio", 803);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.int@teste");
        otto.setSenha("x");
        em.persist(otto);
        dupla = tcc(ana, ModalidadeTcc.DUPLA);
        em.persist(dupla.adicionarIntegrante(bia));
        em.flush();
    }

    private Aluno aluno(String nome, int matricula) {
        Aluno aluno = new Aluno("x", nome, nome + ".int@teste", "img-" + nome, matricula, curso, null);
        em.persist(aluno);
        return aluno;
    }

    private Tcc tcc(Aluno criador, ModalidadeTcc modalidade) {
        Tcc tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, modalidade, false, criador, null);
        em.persist(tcc);
        return tcc;
    }

    private Solicitacao solicitacao(Tcc tcc, Usuario de, Usuario para, TipoSolicitacao tipo) {
        Solicitacao s = new Solicitacao(tcc, de, para, tipo, null);
        em.persist(s);
        return s;
    }

    private ResultActions chamar(Usuario quem, MockHttpServletRequestBuilder requisicao) throws Exception {
        return mvc.perform(requisicao.with(user(quem)));
    }

    private ResultActions json(Usuario quem, MockHttpServletRequestBuilder requisicao, String corpo)
            throws Exception {
        return chamar(quem, requisicao.contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions editar(Usuario quem, Tcc tcc, String modalidade) throws Exception {
        String campo = modalidade == null ? "" : ",\"modalidade\":\"" + modalidade + "\"";
        return json(quem, put("/tccs/" + tcc.getId()), "{\"titulo\":\"Novo\"" + campo + "}");
    }

    private ResultActions vaga(Usuario quem, Tcc tcc, boolean aberta) throws Exception {
        return chamar(quem, patch("/tccs/" + tcc.getId() + "/vaga-aberta?valor=" + aberta));
    }

    private ResultActions convidar(Usuario quem, Tcc tcc, TipoSolicitacao tipo, Usuario para) throws Exception {
        return json(
                quem,
                post("/solicitacoes"),
                "{\"tccId\":" + tcc.getId() + ",\"tipo\":\"" + tipo + "\",\"destinatarioId\":" + para.getId() + "}");
    }

    private ResultActions responder(Usuario quem, Solicitacao s, String acao) throws Exception {
        return chamar(quem, post("/solicitacoes/" + s.getId() + "/" + acao));
    }

    private ResultActions sair(Usuario quem, Tcc tcc) throws Exception {
        return chamar(quem, delete("/tccs/" + tcc.getId() + "/participacao"));
    }

    private List<SolicitacaoAviso> avisos() {
        return eventos.stream(SolicitacaoAviso.class).toList();
    }

    // ---------- permissões e participantes ----------

    @Test
    void respostaTrazOsIntegrantesAtivos() throws Exception {
        chamar(caio, get("/tccs/" + dupla.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantes.length()").value(2))
                .andExpect(jsonPath("$.participantes[1].id").value(bia.getId()))
                .andExpect(jsonPath("$.participantes[1].nome").value("Bia"))
                .andExpect(jsonPath("$.participantes[1].curso").value("Computação"))
                .andExpect(jsonPath("$.participantes[1].img").value("img-Bia"));
    }

    @Test
    void parceiroComecaComAsPermissoesEForaDoTccRecebe403ComMensagem() throws Exception {
        editar(bia, dupla, null).andExpect(status().isOk()).andExpect(jsonPath("$.titulo").value("Novo"));
        chamar(bia, get("/solicitacoes/tcc/" + dupla.getId())).andExpect(status().isOk());
        convidar(bia, dupla, TipoSolicitacao.ORIENTACAO, otto)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.solicitanteId").value(bia.getId()));

        editar(caio, dupla, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").exists());
        vaga(caio, dupla, false).andExpect(status().isForbidden());
        chamar(caio, get("/solicitacoes/tcc/" + dupla.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").exists());
        convidar(caio, dupla, TipoSolicitacao.ORIENTACAO, otto).andExpect(status().isForbidden());
        chamar(caio, delete("/tccs/" + dupla.getId())).andExpect(status().isForbidden());
        sair(caio, dupla).andExpect(status().isForbidden());
    }

    @Test
    void liderConvidaParaADupla() throws Exception {
        Aluno dani = aluno("Dani", 804);
        Tcc semDupla = tcc(caio, ModalidadeTcc.DUPLA);
        convidar(caio, semDupla, TipoSolicitacao.PARTICIPACAO, dani)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.solicitanteId").value(caio.getId()));
    }

    @Test
    void soOAutorCancelaPedidoDeIngressoEOAvisoVaiAoLider() throws Exception {
        Solicitacao convite = solicitacao(dupla, ana, otto, TipoSolicitacao.ORIENTACAO);
        Solicitacao pedido = solicitacao(dupla, caio, ana, TipoSolicitacao.INGRESSO);

        responder(caio, convite, "cancelar").andExpect(status().isForbidden());
        responder(bia, pedido, "cancelar").andExpect(status().isForbidden());
        responder(ana, pedido, "cancelar").andExpect(status().isForbidden());
        responder(bia, convite, "cancelar").andExpect(status().isOk());
        responder(caio, pedido, "cancelar").andExpect(status().isOk());
        assertEquals(ana.getId(), avisos().get(1).destinatarioId());
    }

    // ---------- pedidos de ingresso ----------

    @Test
    void pedidoDeIngressoVaiParaOLider() throws Exception {
        Tcc aberto = tcc(caio, ModalidadeTcc.DUPLA);
        aberto.abrirVaga();
        Aluno dani = aluno("Dani", 804);
        Aluno edu = aluno("Edu", 805);

        convidar(dani, aberto, TipoSolicitacao.INGRESSO, caio).andExpect(status().isCreated());
        assertEquals(caio.getId(), avisos().get(0).destinatarioId());
        chamar(caio, get("/solicitacoes/recebidas?status=PENDENTE"))
                .andExpect(jsonPath("$.content.length()").value(1));
        chamar(dani, get("/solicitacoes/recebidas")).andExpect(jsonPath("$.content.length()").value(0));

        // na dupla, o pedido é só da Ana, a líder
        Solicitacao pedido = solicitacao(dupla, edu, ana, TipoSolicitacao.INGRESSO);
        chamar(bia, get("/solicitacoes/recebidas")).andExpect(jsonPath("$.content.length()").value(0));
        chamar(ana, get("/solicitacoes/recebidas"))
                .andExpect(jsonPath("$.content[0].id").value(pedido.getId()));
        responder(bia, pedido, "recusar")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Somente o líder do TCC pode fazer isso."));
        responder(edu, pedido, "recusar").andExpect(status().isForbidden());
        responder(ana, pedido, "recusar").andExpect(status().isOk());
    }

    @Test
    void quemJaParticipaDeTccNaoEntraEmOutro() throws Exception {
        Aluno dani = aluno("Dani", 804);
        Tcc outro = tcc(dani, ModalidadeTcc.DUPLA);
        Solicitacao deQuemJaTemTcc = solicitacao(outro, bia, dani, TipoSolicitacao.INGRESSO);
        responder(dani, deQuemJaTemTcc, "aceitar").andExpect(status().isConflict());
    }

    @Test
    void novoLiderAceitaPedidoGravadoParaOAnterior() throws Exception {
        // Ana sai, Bia assume, e um pedido antigo ainda gravado para a Ana é respondido pela Bia
        sair(ana, dupla).andExpect(status().isNoContent());
        Solicitacao pedido = solicitacao(dupla, caio, ana, TipoSolicitacao.INGRESSO);

        responder(ana, pedido, "aceitar").andExpect(status().isForbidden());
        responder(bia, pedido, "aceitar").andExpect(status().isOk());
        chamar(bia, get("/tccs/" + dupla.getId()))
                .andExpect(jsonPath("$.participantes.length()").value(2))
                .andExpect(jsonPath("$.participantes[1].id").value(caio.getId()));
    }

    @Test
    void avisoDeSolicitacaoChegaAoDestinatario() {
        Notificador notificador = mock(Notificador.class);
        SolicitacaoResponse dados = SolicitacaoResponse.de(solicitacao(dupla, caio, ana, TipoSolicitacao.INGRESSO));

        new SolicitacaoListener(notificador).aoMudar(new SolicitacaoAviso(ana.getId(), dados));

        verify(notificador).enviar(ana.getId(), TipoEvento.SOLICITACAO_RECEBIDA, dados);
        verifyNoMoreInteractions(notificador);
    }

    // ---------- sair ----------

    @Test
    void criadorSaiParceiroAssumeEOQueEraDeleECancelado() throws Exception {
        Solicitacao daAna = solicitacao(dupla, ana, otto, TipoSolicitacao.ORIENTACAO);
        TermoOficial antes = new TermoOficial(dupla, ana, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.DUPLA, null);
        termos.saveAndFlush(antes);

        sair(ana, dupla).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        Tcc depois = em.find(Tcc.class, dupla.getId());
        assertEquals(ana.getId(), depois.getCriador().getId());
        assertEquals(bia.getId(), depois.getAlunoResponsavel().getId());
        assertEquals(ModalidadeTcc.DUPLA, depois.getModalidade());
        assertEquals(false, depois.isAceitaIngresso());
        assertEquals(
                StatusSolicitacao.CANCELADA,
                em.find(Solicitacao.class, daAna.getId()).getStatus());
        assertEquals(StatusTermo.CANCELADO, termos.findById(antes.getId()).orElseThrow().getStatus());
        TermoOficial novo = termos.findByTccIdOrderByDataEventoDesc(dupla.getId()).get(0);
        assertEquals(ModalidadeTcc.INDIVIDUAL, novo.getModalidade());
        assertEquals(StatusTermo.AGUARDANDO_ORIENTADOR, novo.getStatus());
        chamar(bia, get("/tccs/" + dupla.getId()))
                .andExpect(jsonPath("$.criadorId").value(ana.getId()))
                .andExpect(jsonPath("$.liderId").value(bia.getId()))
                .andExpect(jsonPath("$.participantes.length()").value(1));
    }

    @Test
    void quemSaiuPerdeOAcessoEPodeCriarOutroTcc() throws Exception {
        dupla.definirOrientador(otto);
        Tarefa tarefa = new Tarefa(
                dupla, bia, "Cap", null, null, LocalDateTime.now().plusDays(3), false, null);
        em.persist(tarefa);
        Reuniao reuniao =
                new Reuniao(dupla, bia, "R", null, LocalDateTime.now().plusDays(1), "sala", false);
        em.persist(reuniao);

        sair(bia, dupla).andExpect(status().isNoContent());

        chamar(bia, get("/tccs/" + dupla.getId() + "/timeline")).andExpect(status().isForbidden());
        chamar(bia, get("/termos/tcc/" + dupla.getId())).andExpect(status().isForbidden());
        chamar(bia, get("/tarefas/tcc/" + dupla.getId())).andExpect(status().isForbidden());
        chamar(bia, get("/reunioes/tcc/" + dupla.getId())).andExpect(status().isForbidden());
        chamar(bia, delete("/tarefas/" + tarefa.getId())).andExpect(status().isForbidden());
        chamar(bia, delete("/reunioes/" + reuniao.getId())).andExpect(status().isForbidden());
        chamar(bia, get("/solicitacoes/tcc/" + dupla.getId())).andExpect(status().isForbidden());
        editar(bia, dupla, null).andExpect(status().isForbidden());
        json(
                        bia,
                        post("/tccs"),
                        "{\"titulo\":\"Outro\",\"etapa\":\"Tcc1\",\"modalidade\":\"INDIVIDUAL\",\"aceitaIngresso\":false}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participantes[0].id").value(bia.getId()));
    }

    @Test
    void unicoIntegranteNaoSaiETccEncerradoNaoDeixaSair() throws Exception {
        Tcc sozinho = tcc(caio, ModalidadeTcc.INDIVIDUAL);
        sair(caio, sozinho).andExpect(status().isConflict()).andExpect(jsonPath("$.erro").exists());

        dupla.setStatus(StatusTcc.APROVADO);
        sair(bia, dupla).andExpect(status().isConflict());
    }

    // ---------- excluir ----------

    @Test
    void duplaNaoExcluiMasDepoisQueUmSaiOOutroExclui() throws Exception {
        chamar(ana, delete("/tccs/" + dupla.getId())).andExpect(status().isConflict());
        sair(bia, dupla).andExpect(status().isNoContent());
        em.flush();
        em.clear();
        chamar(ana, delete("/tccs/" + dupla.getId())).andExpect(status().isNoContent());
        chamar(ana, get("/tccs/" + dupla.getId())).andExpect(status().isNotFound());
    }

    @Test
    void termoAssinadoContinuaBloqueandoAExclusao() throws Exception {
        Tcc sozinho = tcc(caio, ModalidadeTcc.INDIVIDUAL);
        sozinho.definirOrientador(otto);
        ModeloTermo modelo =
                new ModeloTermo(TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, "M", "modelo", "h0", caio);
        modelo.ativar();
        em.persist(modelo);
        TermoOficial termo =
                new TermoOficial(sozinho, caio, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, modelo);
        termo.liberarParaAssinatura(List.of(caio), otto);
        termo.assinar(caio.getId(), "arq", "h1", "ip", "COD-INT-1");
        termos.saveAndFlush(termo);

        chamar(caio, delete("/tccs/" + sozinho.getId())).andExpect(status().isConflict());
    }

    // ---------- modalidade e vaga ----------

    @Test
    void semModalidadeNaoMudaECadaTrocaRespeitaOsIntegrantes() throws Exception {
        editar(ana, dupla, null).andExpect(jsonPath("$.modalidade").value("DUPLA"));
        editar(ana, dupla, "INDIVIDUAL").andExpect(status().isConflict());

        Tcc sozinho = tcc(caio, ModalidadeTcc.INDIVIDUAL);
        TermoOficial termo =
                new TermoOficial(sozinho, caio, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, null);
        termos.saveAndFlush(termo);
        editar(caio, sozinho, "DUPLA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modalidade").value("DUPLA"))
                .andExpect(jsonPath("$.aceitaIngresso").value(false));
        // o modelo segue o número de alunos: nada muda no termo
        assertEquals(StatusTermo.AGUARDANDO_ORIENTADOR, termo.getStatus());
        assertEquals(1, termos.findByTccIdOrderByDataEventoDesc(sozinho.getId()).size());
    }

    @Test
    void virarIndividualFechaAVagaECancelaConvitesEPedidos() throws Exception {
        Tcc sozinho = tcc(caio, ModalidadeTcc.DUPLA);
        sozinho.abrirVaga();
        Aluno dani = aluno("Dani", 804);
        Solicitacao convite = solicitacao(sozinho, caio, dani, TipoSolicitacao.PARTICIPACAO);
        Solicitacao pedido = solicitacao(sozinho, dani, caio, TipoSolicitacao.INGRESSO);
        Solicitacao orientacao = solicitacao(sozinho, caio, otto, TipoSolicitacao.ORIENTACAO);

        editar(caio, sozinho, "INDIVIDUAL")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modalidade").value("INDIVIDUAL"))
                .andExpect(jsonPath("$.aceitaIngresso").value(false));

        assertEquals(StatusSolicitacao.CANCELADA, convite.getStatus());
        assertEquals(StatusSolicitacao.CANCELADA, pedido.getStatus());
        assertEquals(StatusSolicitacao.PENDENTE, orientacao.getStatus());
    }

    @Test
    void abreEFechaVagaSoQuandoCabeOutroAluno() throws Exception {
        vaga(ana, dupla, true).andExpect(status().isConflict()); // dupla completa

        Tcc sozinho = tcc(caio, ModalidadeTcc.DUPLA);
        vaga(caio, sozinho, true).andExpect(status().isOk()).andExpect(jsonPath("$.aceitaIngresso").value(true));
        vaga(caio, sozinho, false).andExpect(jsonPath("$.aceitaIngresso").value(false));

        sozinho.alterarModalidade(ModalidadeTcc.INDIVIDUAL);
        vaga(caio, sozinho, true).andExpect(status().isConflict());
        sozinho.alterarModalidade(ModalidadeTcc.DUPLA);
        sozinho.setStatus(StatusTcc.CANCELADO);
        vaga(caio, sozinho, true).andExpect(status().isConflict());
        editar(caio, sozinho, "INDIVIDUAL").andExpect(status().isConflict());
        editar(caio, sozinho, "DUPLA").andExpect(status().isOk()); // sem troca, a edição segue valendo
    }

    // ---------- cadastro de aluno ----------

    @Test
    void cadastroDeAlunoRespondeComMensagemEmVezDe500() throws Exception {
        cadastrar("Ana.int@teste", 899, curso.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("E-mail já cadastrado."));
        cadastrar("otto.int@teste", 899, curso.getId()).andExpect(status().isBadRequest());
        cadastrar("novo.int@teste", 801, curso.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Matrícula já cadastrada."));
        cadastrar("novo.int@teste", 899, 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Curso não encontrado."));
    }

    private ResultActions cadastrar(String email, int matricula, Long cursoId) throws Exception {
        return mvc.perform(post("/alunos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senha\":\"12345678\",\"nome\":\"N\",\"email\":\"" + email + "\",\"matricula\":"
                        + matricula + ",\"cursoId\":" + cursoId + "}"));
    }
}
