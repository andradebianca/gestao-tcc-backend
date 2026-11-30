package tccapi.tcc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import java.nio.file.Files;
import java.nio.file.Path;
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
import tccapi.orientador.Orientador;
import tccapi.reuniao.Reuniao;
import tccapi.solicitacao.Solicitacao;
import tccapi.solicitacao.TipoSolicitacao;
import tccapi.tarefa.Tarefa;
import tccapi.termo.TermoOficial;
import tccapi.termo.TermoOficialRepository;
import tccapi.usuario.Usuario;

/** Criador e líder, e o que o líder libera ao outro integrante. */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class TccLiderPermissoesTest {

    private static final String TODAS =
            "\"EDITAR_TCC\",\"GERENCIAR_ORIENTADOR\",\"GERENCIAR_REUNIOES\",\"ENVIAR_ENTREGAS\"";

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private TermoOficialRepository termos;

    @Autowired
    private ApplicationEvents eventos;

    private MockMvc mvc;
    private Aluno ana;
    private Aluno bia;
    private Orientador otto;
    /** Ana criou e lidera; Bia entrou depois. */
    private Tcc tcc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        ana = aluno("Ana", 601);
        bia = aluno("Bia", 602);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.lid@teste");
        otto.setSenha("x");
        em.persist(otto);
        tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.DUPLA, false, ana, null);
        em.persist(tcc);
        em.persist(tcc.adicionarIntegrante(bia));
        em.flush();
    }

    private Aluno aluno(String nome, int matricula) {
        Aluno aluno = new Aluno("x", nome, nome + ".lid@teste", null, matricula, null, null);
        em.persist(aluno);
        return aluno;
    }

    private ResultActions chamar(Usuario quem, MockHttpServletRequestBuilder requisicao) throws Exception {
        return mvc.perform(requisicao.with(user(quem)));
    }

    private ResultActions json(Usuario quem, MockHttpServletRequestBuilder requisicao, String corpo)
            throws Exception {
        return chamar(quem, requisicao.contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions permissoes(Usuario quem, Usuario alvo, String lista) throws Exception {
        return json(
                quem,
                put("/tccs/" + tcc.getId() + "/integrantes/" + alvo.getId() + "/permissoes"),
                "{\"permissoes\":[" + lista + "]}");
    }

    private ResultActions editar(Usuario quem) throws Exception {
        return json(quem, put("/tccs/" + tcc.getId()), "{\"titulo\":\"Novo\",\"modalidade\":\"DUPLA\"}");
    }

    private ResultActions convidarOrientador(Usuario quem) throws Exception {
        return json(
                quem,
                post("/solicitacoes"),
                "{\"tccId\":" + tcc.getId() + ",\"tipo\":\"ORIENTACAO\",\"destinatarioId\":" + otto.getId() + "}");
    }

    private ResultActions marcarReuniao(Usuario quem) throws Exception {
        return json(
                quem,
                post("/reunioes"),
                "{\"tccId\":" + tcc.getId() + ",\"titulo\":\"R\",\"localOuLink\":\"sala\",\"dataHora\":\""
                        + LocalDateTime.now().plusDays(2).withNano(0) + "\"}");
    }

    private Reuniao reuniaoDe(Usuario autor) {
        Reuniao reuniao =
                new Reuniao(tcc, autor, "R", null, LocalDateTime.now().plusDays(1), "sala", false);
        em.persist(reuniao);
        return reuniao;
    }

    private Tarefa tarefa() {
        Tarefa tarefa =
                new Tarefa(tcc, otto, "Cap", null, null, LocalDateTime.now().plusDays(3), false, null);
        em.persist(tarefa);
        return tarefa;
    }

    private ResultActions enviarEntrega(Usuario quem, Tarefa tarefa) throws Exception {
        return json(quem, post("/tarefas/" + tarefa.getId() + "/entregas"), "{}");
    }

    private ResultActions sair(Usuario quem) throws Exception {
        return chamar(quem, delete("/tccs/" + tcc.getId() + "/participacao"));
    }

    /** O líder atual convida e o aluno aceita. */
    private void voltar(Aluno quem, Aluno lider) throws Exception {
        Solicitacao convite = new Solicitacao(tcc, lider, quem, TipoSolicitacao.PARTICIPACAO, null);
        em.persist(convite);
        chamar(quem, post("/solicitacoes/" + convite.getId() + "/aceitar")).andExpect(status().isOk());
    }

    private List<PermissoesAviso> avisos() {
        return eventos.stream(PermissoesAviso.class).toList();
    }

    private static String falta(PermissaoTcc p) {
        return "Falta a permissão " + p + " (" + p.getDescricao() + "). Peça ao líder do TCC.";
    }

    // ---------- resposta e rota de permissões ----------

    @Test
    void respostaTrazCriadorLiderEPermissoes() throws Exception {
        permissoes(ana, bia, "\"ENVIAR_ENTREGAS\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criadorId").value(ana.getId()))
                .andExpect(jsonPath("$.liderId").value(ana.getId()))
                .andExpect(jsonPath("$.participantes[0].permissoes.length()").value(4))
                .andExpect(jsonPath("$.participantes[1].permissoes.length()").value(1))
                .andExpect(jsonPath("$.participantes[1].permissoes[0]").value("ENVIAR_ENTREGAS"));
    }

    @Test
    void soOLiderAlteraPermissoesEAvisaQuemFoiAfetado() throws Exception {
        permissoes(bia, ana, "").andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
        permissoes(otto, bia, "").andExpect(status().is4xxClientError());
        permissoes(ana, otto, "").andExpect(status().isNotFound());
        permissoes(ana, ana, "").andExpect(status().isConflict());
        permissoes(ana, bia, "\"INVENTADA\"").andExpect(status().isBadRequest());
        json(ana, put("/tccs/" + tcc.getId() + "/integrantes/" + bia.getId() + "/permissoes"), "{}")
                .andExpect(status().isBadRequest());
        permissoes(ana, bia, TODAS).andExpect(status().isOk()); // já tinha todas: nada muda
        assertEquals(0, avisos().size());

        permissoes(ana, bia, "").andExpect(status().isOk());
        assertEquals(1, avisos().size());
        assertEquals(bia.getId(), avisos().get(0).destinatarioId());
        assertEquals(ana.getId(), avisos().get(0).dados().liderId());
        assertEquals(List.of(), avisos().get(0).dados().permissoes());

        tcc.setStatus(StatusTcc.APROVADO);
        permissoes(ana, bia, TODAS).andExpect(status().isConflict());
    }

    // ---------- cada permissão, com e sem ----------

    @Test
    void editarTcc() throws Exception {
        editar(bia).andExpect(status().isOk());
        permissoes(ana, bia, "\"ENVIAR_ENTREGAS\"");
        editar(bia)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value(falta(PermissaoTcc.EDITAR_TCC)));
        editar(ana).andExpect(status().isOk());
    }

    @Test
    void gerenciarOrientador() throws Exception {
        permissoes(ana, bia, "");
        convidarOrientador(bia)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value(falta(PermissaoTcc.GERENCIAR_ORIENTADOR)));

        permissoes(ana, bia, "\"GERENCIAR_ORIENTADOR\"");
        convidarOrientador(bia).andExpect(status().isCreated());
        Solicitacao convite = em.createQuery("select s from Solicitacao s where s.tcc = :tcc", Solicitacao.class)
                .setParameter("tcc", tcc)
                .getSingleResult();

        // perdendo a permissão, não cancela nem o convite que enviou
        permissoes(ana, bia, "");
        chamar(bia, post("/solicitacoes/" + convite.getId() + "/cancelar"))
                .andExpect(status().isForbidden());
        permissoes(ana, bia, "\"GERENCIAR_ORIENTADOR\"");
        chamar(bia, post("/solicitacoes/" + convite.getId() + "/cancelar")).andExpect(status().isOk());
    }

    @Test
    void gerenciarReunioes() throws Exception {
        tcc.definirOrientador(otto);
        Reuniao daBia = reuniaoDe(bia);
        Reuniao daAna = reuniaoDe(ana);
        String edicao = "{\"titulo\":\"R2\",\"localOuLink\":\"sala\",\"dataHora\":\""
                + LocalDateTime.now().plusDays(4).withNano(0) + "\"}";
        String motivo = "{\"motivo\":\"x\"}";

        permissoes(ana, bia, "");
        marcarReuniao(bia)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value(falta(PermissaoTcc.GERENCIAR_REUNIOES)));
        json(bia, put("/reunioes/" + daBia.getId()), edicao).andExpect(status().isForbidden());
        json(bia, patch("/reunioes/" + daBia.getId() + "/cancelar"), motivo).andExpect(status().isForbidden());
        chamar(bia, delete("/reunioes/" + daBia.getId())).andExpect(status().isForbidden());
        chamar(bia, get("/reunioes/" + daBia.getId())).andExpect(status().isOk()); // ver continua
        marcarReuniao(otto).andExpect(status().isCreated()); // o orientador não depende disso

        permissoes(ana, bia, "\"GERENCIAR_REUNIOES\"");
        marcarReuniao(bia).andExpect(status().isCreated());
        json(bia, put("/reunioes/" + daBia.getId()), edicao).andExpect(status().isOk());
        // editar e excluir seguem só do autor; cancelar vale para qualquer reunião
        json(bia, put("/reunioes/" + daAna.getId()), edicao).andExpect(status().isForbidden());
        chamar(bia, delete("/reunioes/" + daAna.getId())).andExpect(status().isForbidden());
        json(bia, patch("/reunioes/" + daAna.getId() + "/cancelar"), motivo).andExpect(status().isOk());
        chamar(bia, delete("/reunioes/" + daBia.getId())).andExpect(status().isNoContent());
    }

    @Test
    void enviarEntregas() throws Exception {
        Tarefa tarefa = tarefa();
        permissoes(ana, bia, "");
        enviarEntrega(bia, tarefa)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value(falta(PermissaoTcc.ENVIAR_ENTREGAS)));

        permissoes(ana, bia, "\"ENVIAR_ENTREGAS\"");
        enviarEntrega(bia, tarefa).andExpect(status().isCreated());
    }

    @Test
    void acoesSoDoLiderNaoPodemSerLiberadas() throws Exception {
        json(bia, put("/tccs/" + tcc.getId()), "{\"titulo\":\"X\",\"modalidade\":\"INDIVIDUAL\"}")
                .andExpect(status().isForbidden());
        assertEquals("T", tcc.getTitulo());
        chamar(bia, patch("/tccs/" + tcc.getId() + "/vaga-aberta?valor=false"))
                .andExpect(status().isForbidden());
        json(
                        bia,
                        post("/solicitacoes"),
                        "{\"tccId\":" + tcc.getId() + ",\"tipo\":\"PARTICIPACAO\",\"destinatarioId\":1}")
                .andExpect(status().isForbidden());
    }

    @Test
    void emTccEncerradoSoOLiderContinuaPodendo() throws Exception {
        tcc.setStatus(StatusTcc.CANCELADO);
        editar(bia)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem")
                        .value("Em um TCC que não está em andamento, só o líder pode fazer isso."));
        convidarOrientador(bia).andExpect(status().isForbidden());
        editar(ana).andExpect(status().isOk()).andExpect(jsonPath("$.participantes[1].permissoes.length()").value(0));
        chamar(bia, get("/tccs/" + tcc.getId() + "/timeline")).andExpect(status().isOk());
    }

    // ---------- liderança, saída e volta ----------

    @Test
    void liderSaiOOutroAssumeComTudoEOCriadorVoltaSemRetomarALideranca() throws Exception {
        permissoes(ana, bia, "");
        sair(ana).andExpect(status().isNoContent());

        assertEquals(2, avisos().size());
        assertEquals(bia.getId(), avisos().get(1).destinatarioId());
        assertEquals(bia.getId(), avisos().get(1).dados().liderId());
        assertEquals(4, avisos().get(1).dados().permissoes().size());

        voltar(ana, bia);
        chamar(ana, get("/tccs/" + tcc.getId()))
                .andExpect(jsonPath("$.criadorId").value(ana.getId()))
                .andExpect(jsonPath("$.liderId").value(bia.getId()))
                .andExpect(jsonPath("$.participantes[0].id").value(bia.getId()))
                .andExpect(jsonPath("$.participantes[1].id").value(ana.getId()))
                .andExpect(jsonPath("$.participantes[1].permissoes.length()").value(4));
        permissoes(ana, bia, "").andExpect(status().isForbidden());
        permissoes(bia, ana, "").andExpect(status().isOk());
    }

    @Test
    void quemSaiEVoltaRecomecaComOPadrao() throws Exception {
        permissoes(ana, bia, "");
        sair(bia).andExpect(status().isNoContent());
        assertEquals(1, avisos().size()); // a líder não mudou: sem aviso novo

        voltar(bia, ana);
        chamar(bia, get("/tccs/" + tcc.getId()))
                .andExpect(jsonPath("$.participantes[1].permissoes.length()").value(4));
    }

    @Test
    void semLiderGravadoValeOIntegranteMaisAntigo() throws Exception {
        tcc.setAlunoResponsavel(null);
        chamar(bia, get("/tccs/" + tcc.getId())).andExpect(jsonPath("$.liderId").value(ana.getId()));
        permissoes(bia, ana, "").andExpect(status().isForbidden());
        sair(ana).andExpect(status().isNoContent());
        assertEquals(bia.getId(), tcc.getAlunoResponsavel().getId());
        assertEquals(ana.getId(), tcc.getCriador().getId());
    }

    @Test
    void listaDeVagasMostraONomeDoLider() throws Exception {
        sair(ana).andExpect(status().isNoContent());
        tcc.abrirVaga();
        Aluno caio = aluno("Caio", 603);

        chamar(caio, get("/tccs/com-vaga-aberta"))
                .andExpect(jsonPath("$[?(@.id == " + tcc.getId() + ")].criadorNome").value("Bia"));
        json(
                        caio,
                        post("/solicitacoes"),
                        "{\"tccId\":" + tcc.getId() + ",\"tipo\":\"INGRESSO\",\"destinatarioId\":" + ana.getId() + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.destinatarioId").value(bia.getId()));
    }

    // ---------- termo ----------

    @Test
    void liderAssinaPrimeiroMesmoNaoSendoOCriador() throws Exception {
        tcc.definirOrientador(otto);
        sair(ana).andExpect(status().isNoContent());
        voltar(ana, bia);

        TermoOficial vigente = termos.findByTccIdOrderByDataEventoDesc(tcc.getId()).stream()
                .filter(t -> !t.getAssinaturas().isEmpty() && t.proximaAssinatura().isPresent())
                .findFirst()
                .orElseThrow();
        assertEquals(
                List.of(bia.getId(), ana.getId(), otto.getId()),
                vigente.getAssinaturas().stream()
                        .map(a -> a.getSignatario().getId())
                        .toList());
        assertNull(vigente.getTermoAnterior());
    }

    // ---------- script do banco ----------

    @Test
    void scriptRestauraOCriadorEPreencheOLider() throws Exception {
        // estado deixado pela versão anterior: o criador foi trocado quando saiu
        sair(ana).andExpect(status().isNoContent());
        em.flush();
        em.createNativeQuery("update tcc set criador_id = ?1, aluno_responsavel_id = null where id = ?2")
                .setParameter(1, bia.getId())
                .setParameter(2, tcc.getId())
                .executeUpdate();

        String script = Files.readString(Path.of("db/tcc-01-lider-permissoes.sql"))
                .replaceAll("(?m)^--.*$", "");
        for (String comando : script.split(";")) {
            // as colunas já existem no banco de teste; ALTER encerraria a transação do teste
            String sql = comando.strip();
            if (sql.startsWith("UPDATE")) {
                em.createNativeQuery(sql).executeUpdate();
            }
        }
        // os nomes das colunas do ALTER são os que o Hibernate usa
        java.util.regex.Matcher colunas =
                java.util.regex.Pattern.compile("ADD COLUMN IF NOT EXISTS (\\w+)").matcher(script);
        int encontradas = 0;
        while (colunas.find()) {
            em.createNativeQuery("select " + colunas.group(1) + " from tcc_aluno").getResultList();
            encontradas++;
        }
        assertEquals(PermissaoTcc.values().length, encontradas);
        em.clear();

        Tcc depois = em.find(Tcc.class, tcc.getId());
        assertEquals(ana.getId(), depois.getCriador().getId());
        assertEquals(bia.getId(), depois.getAlunoResponsavel().getId());
    }
}
