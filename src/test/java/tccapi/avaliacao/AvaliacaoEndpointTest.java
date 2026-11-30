package tccapi.avaliacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tccapi.aluno.Aluno;
import tccapi.notificacao.TipoEvento;
import tccapi.orientador.Orientador;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@SpringBootTest
@RecordApplicationEvents
@Transactional
class AvaliacaoEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private AvaliacaoRepository avaliacoes;

    @Autowired
    private AvaliacaoService service;

    @Autowired
    private ApplicationEvents eventos;

    private MockMvc mvc;
    private Usuario admin;
    private Aluno ana;
    private Aluno bia;
    private Aluno caio;
    private Orientador otto;
    private Orientador olga;
    private Tcc tccOtto;
    private Tcc tccOlga;
    private Tcc tcc2Otto;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        admin = new Usuario("x", "Coordenação", "coord.av@teste", null);
        admin.setPerfil(TipoPerfil.ADMINISTRADOR);
        ana = new Aluno("x", "Ana", "ana.av@teste", null, 981, null, null);
        bia = new Aluno("x", "Bia", "bia.av@teste", null, 982, null, null);
        caio = new Aluno("x", "Caio", "caio.av@teste", null, 983, null, null);
        otto = orientador("Otto", "otto.av@teste");
        olga = orientador("Olga", "olga.av@teste");
        List.of(admin, ana, bia, caio, otto, olga).forEach(em::persist);

        tccOtto = new Tcc("Dupla do Otto", null, null, EtapaTcc.Tcc1, ModalidadeTcc.DUPLA, false, ana, null);
        tccOtto.adicionarIntegrante(bia);
        tccOtto.definirOrientador(otto);
        tccOlga = new Tcc("Individual da Olga", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, caio, null);
        tccOlga.definirOrientador(olga);
        Aluno davi = new Aluno("x", "Davi", "davi.av@teste", null, 984, null, null);
        em.persist(davi);
        tcc2Otto = new Tcc("TCC2 do Otto", null, null, EtapaTcc.Tcc2, ModalidadeTcc.INDIVIDUAL, false, davi, null);
        tcc2Otto.definirOrientador(otto);
        List.of(tccOtto, tccOlga, tcc2Otto).forEach(em::persist);
        em.flush();
    }

    private static Orientador orientador(String nome, String email) {
        Orientador o = new Orientador(List.of(), null, null, true, null);
        o.setNome(nome);
        o.setEmail(email);
        o.setSenha("x");
        return o;
    }

    private ResultActions criar(Usuario quem, String etapa, LocalDate limite, String notaMaxima) throws Exception {
        String max = notaMaxima == null ? "" : ", \"notaMaxima\": " + notaMaxima;
        return mvc.perform(post("/avaliacoes")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"Nota final\", \"etapa\": \"" + etapa + "\", \"dataLimite\": \"" + limite + "\""
                        + max + "}")
                .with(user(quem)));
    }

    private Avaliacao criada(String etapa) throws Exception {
        criar(admin, etapa, Avaliacao.hoje().plusDays(10), null).andExpect(status().isCreated());
        return avaliacoes.findAllByOrderByDataLimiteAscIdAsc().get(0);
    }

    private ResultActions lancar(Usuario quem, Avaliacao a, Tcc tcc, String nota) throws Exception {
        return mvc.perform(put("/avaliacoes/" + a.getId() + "/notas/" + tcc.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\": " + nota + ", \"comentario\": \"Bom trabalho\"}")
                .with(user(quem)));
    }

    @Test
    void soOAdministradorCriaComDataValidaEAvisaOsOrientadoresDaEtapa() throws Exception {
        LocalDate amanha = Avaliacao.hoje().plusDays(1);
        criar(otto, "Tcc1", amanha, null).andExpect(status().isForbidden());
        criar(admin, "Tcc1", Avaliacao.hoje().minusDays(1), null).andExpect(status().isConflict());
        criar(admin, "Tcc1", amanha, "0").andExpect(status().isBadRequest());
        assertTrue(avaliacoes.findAll().isEmpty());

        criar(admin, "Tcc1", amanha, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notaMaxima").value(10))
                .andExpect(jsonPath("$.pendentes").value(2))
                .andExpect(jsonPath("$.lancadas").value(0));

        List<Long> avisados = eventos.stream(AvaliacaoAviso.class)
                .filter(a -> a.evento() == TipoEvento.AVALIACAO_ABERTA)
                .map(AvaliacaoAviso::destinatarioId)
                .toList();
        assertEquals(List.of(otto.getId(), olga.getId()).stream().sorted().toList(),
                avisados.stream().sorted().toList());
    }

    @Test
    void orientadorLancaNotaDoSeuTccEOsAlunosVeem() throws Exception {
        Avaliacao a = criada("Tcc1");

        lancar(olga, a, tccOtto, "8").andExpect(status().isForbidden());
        lancar(otto, a, tccOtto, "11").andExpect(status().isConflict());
        lancar(otto, a, tccOtto, "8.555").andExpect(status().isConflict());
        lancar(otto, a, tcc2Otto, "8").andExpect(status().isConflict()); // etapa diferente

        lancar(otto, a, tccOtto, "8.5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value(8.5))
                .andExpect(jsonPath("$.alunos.length()").value(2));
        lancar(otto, a, tccOtto, "9")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value(9))
                .andExpect(jsonPath("$.atualizadaEm").isNotEmpty());

        for (Aluno aluno : List.of(ana, bia)) {
            mvc.perform(get("/avaliacoes/tcc/" + tccOtto.getId()).with(user(aluno)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].nota").value(9))
                    .andExpect(jsonPath("$[0].comentario").value("Bom trabalho"))
                    .andExpect(jsonPath("$[0].lancadaPorNome").value("Otto"));
        }
        mvc.perform(get("/avaliacoes/tcc/" + tccOtto.getId()).with(user(caio))).andExpect(status().isForbidden());
        mvc.perform(get("/avaliacoes/tcc/" + tccOlga.getId()).with(user(caio)))
                .andExpect(jsonPath("$[0].nota").isEmpty());

        long avisosAlunos = eventos.stream(AvaliacaoAviso.class)
                .filter(x -> x.evento() == TipoEvento.NOTA_LANCADA)
                .count();
        assertEquals(4, avisosAlunos); // 2 lançamentos x 2 alunos
    }

    @Test
    void planilhaMostraTodosParaOAdminESoOsDoOrientadorParaEle() throws Exception {
        Avaliacao a = criada("Tcc1");
        lancar(otto, a, tccOtto, "7").andExpect(status().isOk());

        mvc.perform(get("/avaliacoes/" + a.getId() + "/notas").with(user(admin)))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/avaliacoes/" + a.getId() + "/notas").with(user(otto)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tccId").value(tccOtto.getId()))
                .andExpect(jsonPath("$[0].nota").value(7));
        mvc.perform(get("/avaliacoes/" + a.getId() + "/notas").with(user(ana))).andExpect(status().isForbidden());
        mvc.perform(get("/avaliacoes/" + a.getId()).with(user(admin)))
                .andExpect(jsonPath("$.lancadas").value(1))
                .andExpect(jsonPath("$.pendentes").value(1));
        mvc.perform(get("/avaliacoes/" + a.getId()).with(user(ana)))
                .andExpect(jsonPath("$.lancadas").isEmpty());
    }

    @Test
    void prazoEncerradoTravaOLancamentoEAdiarReabre() throws Exception {
        Avaliacao a = criada("Tcc1");
        em.createQuery("update Avaliacao a set a.dataLimite = :d where a.id = :id")
                .setParameter("d", Avaliacao.hoje().minusDays(1))
                .setParameter("id", a.getId())
                .executeUpdate();
        em.clear();

        lancar(otto, a, tccOtto, "8").andExpect(status().isConflict());
        mvc.perform(put("/avaliacoes/" + a.getId() + "/prazo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dataLimite\": \"" + Avaliacao.hoje().plusDays(2) + "\"}")
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prazoEncerrado").value(false));
        lancar(otto, a, tccOtto, "8").andExpect(status().isOk());
    }

    @Test
    void retiradaSomeParaQuemNaoEAdmin() throws Exception {
        Avaliacao a = criada("Tcc1");
        mvc.perform(post("/avaliacoes/" + a.getId() + "/retirar").with(user(otto))).andExpect(status().isForbidden());
        mvc.perform(post("/avaliacoes/" + a.getId() + "/retirar").with(user(admin)))
                .andExpect(jsonPath("$.retirada").value(true));

        mvc.perform(get("/avaliacoes").with(user(otto))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/avaliacoes").with(user(admin))).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/avaliacoes/" + a.getId()).with(user(ana))).andExpect(status().isNotFound());
        lancar(otto, a, tccOtto, "8").andExpect(status().isConflict());
    }

    @Test
    void lembreteAvisaSoQuemTemNotaPendentePertoDoPrazo() throws Exception {
        Avaliacao a = criada("Tcc1");
        em.createQuery("update Avaliacao a set a.dataLimite = :d where a.id = :id")
                .setParameter("d", Avaliacao.hoje().plusDays(2))
                .setParameter("id", a.getId())
                .executeUpdate();
        em.clear();
        lancar(otto, a, tccOtto, "8").andExpect(status().isOk());

        service.lembrarPrazos(LembretePrazoNotas.DIAS);

        List<Long> lembrados = eventos.stream(AvaliacaoAviso.class)
                .filter(x -> x.evento() == TipoEvento.NOTA_PRAZO_PROXIMO)
                .map(AvaliacaoAviso::destinatarioId)
                .toList();
        assertEquals(List.of(olga.getId()), lembrados);
    }
}
