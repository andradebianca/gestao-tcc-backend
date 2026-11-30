package tccapi.termo;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tccapi.aluno.Aluno;
import tccapi.orientador.Orientador;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@SpringBootTest
@Transactional
class ConsultaTermoEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    private MockMvc mvc;
    private Usuario admin;
    private Aluno ana;
    private Aluno intruso;
    private Orientador otto;
    private Tcc tcc;
    private TermoOficial termo;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        admin = new Usuario("x", "Coordenação", "coord.con@teste", null);
        admin.setPerfil(TipoPerfil.ADMINISTRADOR);
        ana = new Aluno("x", "Ana", "ana.con@teste", null, 951, null, null);
        intruso = new Aluno("x", "Intruso", "intruso.con@teste", null, 952, null, null);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.con@teste");
        otto.setSenha("x");
        List.of(admin, ana, intruso, otto).forEach(em::persist);
        tcc = new Tcc("Meu TCC", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, ana, null);
        tcc.definirOrientador(otto);
        em.persist(tcc);
        em.persist(new Tcc("Sem termo", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, intruso, null));

        ModeloTermo modelo =
                new ModeloTermo(TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, "M", "modelo", "h0", admin);
        modelo.adicionarDocumento("Parecer", null, PapelSignatario.ORIENTADOR, true, null);
        modelo.ativar();
        em.persist(modelo);
        termo = new TermoOficial(tcc, ana, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, modelo);
        termo.liberarParaAssinatura(List.of(ana), otto);
        em.persist(termo);
        em.flush();
    }

    @Test
    void soQuemEDoTccOuAdministradorVeOsTermos() throws Exception {
        for (Usuario quem : List.of(ana, otto, admin)) {
            mvc.perform(get("/termos/" + termo.getId()).with(user(quem)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tccTitulo").value("Meu TCC"));
            mvc.perform(get("/termos/tcc/" + tcc.getId()).with(user(quem)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1));
        }
        mvc.perform(get("/termos/" + termo.getId()).with(user(intruso))).andExpect(status().isForbidden());
        mvc.perform(get("/termos/tcc/" + tcc.getId()).with(user(intruso))).andExpect(status().isForbidden());
        mvc.perform(get("/termos").with(user(ana))).andExpect(status().isForbidden());
        mvc.perform(get("/termos/painel").with(user(otto))).andExpect(status().isForbidden());
        mvc.perform(get("/termos/pendentes")).andExpect(status().isUnauthorized());
    }

    @Test
    void pendentesMostraAVezEOsDocumentosQueFaltam() throws Exception {
        mvc.perform(get("/termos/pendentes").with(user(ana)))
                .andExpect(jsonPath("$.length()").value(1));
        // o orientador ainda não está na vez, mas já deve um documento
        mvc.perform(get("/termos/pendentes").with(user(otto)))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/termos/pendentes").with(user(intruso)))
                .andExpect(jsonPath("$.length()").value(0));

        termo.assinar(ana.getId(), "v1", "h1", "ip", "cod-con-1");
        em.flush();

        mvc.perform(get("/termos/pendentes").with(user(ana)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void painelEListaDoAdministrador() throws Exception {
        mvc.perform(get("/termos/painel").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porStatus.PENDENTE_ASSINATURA").value(1))
                .andExpect(jsonPath("$.porStatus.ASSINADO").value(0))
                .andExpect(jsonPath("$.semModelo").value(0))
                .andExpect(jsonPath("$.modelosFaltando[0].modalidade").value("DUPLA"))
                .andExpect(jsonPath("$.tccsSemTermo").value(1));
        mvc.perform(get("/termos").with(user(admin)))
                .andExpect(jsonPath("$.page.totalElements").value(1));
        mvc.perform(get("/termos?status=ASSINADO").with(user(admin)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
        mvc.perform(get("/termos?semModelo=true").with(user(admin)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }
}
