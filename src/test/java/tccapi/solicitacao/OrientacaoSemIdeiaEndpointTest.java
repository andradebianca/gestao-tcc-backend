package tccapi.solicitacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tccapi.aluno.Aluno;
import tccapi.orientador.Orientador;
import tccapi.orientador.PerfilAceitacao;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

/** O caminho de quem ainda não tem TCC, com as consultas rodando no banco. */
@SpringBootTest
@Transactional
class OrientacaoSemIdeiaEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private SolicitacaoRepository solicitacoes;

    private MockMvc mvc;
    private Aluno ana;
    private Aluno bia;
    private Orientador semIdeia;
    private Orientador comIdeia;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        ana = aluno("Ana", 801);
        bia = aluno("Bia", 802);
        semIdeia = orientador("Sara", PerfilAceitacao.SEM_IDEIA);
        comIdeia = orientador("Caio", PerfilAceitacao.COM_IDEIA);
        em.flush();
    }

    private Aluno aluno(String nome, int matricula) {
        Aluno aluno = new Aluno("x", nome, nome + ".sem@teste", null, matricula, null, null);
        em.persist(aluno);
        return aluno;
    }

    private Orientador orientador(String nome, PerfilAceitacao perfil) {
        Orientador o = new Orientador(List.of(), perfil, null, true, null);
        o.setNome(nome);
        o.setEmail(nome + ".sem@teste");
        o.setSenha("x");
        em.persist(o);
        return o;
    }

    private ResultActions solicitar(Usuario quem, TipoSolicitacao tipo, Usuario para) throws Exception {
        return mvc.perform(post("/solicitacoes")
                .with(user(quem))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"" + tipo + "\",\"destinatarioId\":" + para.getId() + "}"));
    }

    private Long ultimaDe(Aluno aluno) {
        return solicitacoes.findAll().stream()
                .filter(s -> s.getSolicitante().getId().equals(aluno.getId()))
                .mapToLong(Solicitacao::getId)
                .max()
                .orElseThrow();
    }

    private ResultActions aceitar(Usuario quem, Long id) throws Exception {
        return mvc.perform(post("/solicitacoes/" + id + "/aceitar").with(user(quem)));
    }

    private Tcc tccDa(Long solicitacaoId) {
        return solicitacoes.findById(solicitacaoId).orElseThrow().getTcc();
    }

    @Test
    void listasECompativeisFiltramPorPerfil() throws Exception {
        mvc.perform(get("/orientador/aceitam-sem-ideia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.nome == 'Sara')]").exists())
                .andExpect(jsonPath("$.content[?(@.nome == 'Caio')]").doesNotExist());
        mvc.perform(get("/orientador/aceitam-com-ideia"))
                .andExpect(jsonPath("$.content[?(@.nome == 'Caio')]").exists())
                .andExpect(jsonPath("$.content[?(@.nome == 'Sara')]").doesNotExist());
        mvc.perform(get("/orientador/compativeis").with(user(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.nome == 'Sara')]").exists())
                .andExpect(jsonPath("$.content[?(@.nome == 'Caio')]").doesNotExist());
        mvc.perform(get("/orientador/compativeis")).andExpect(status().isUnauthorized());
    }

    @Test
    void orientadorAlteraOProprioPerfil() throws Exception {
        mvc.perform(patch("/orientador/perfil-aceitacao?valor=AMBOS").with(user(comIdeia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfilAceito").value("AMBOS"));
        mvc.perform(patch("/orientador/perfil-aceitacao?valor=AMBOS").with(user(ana)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aceiteDeOrientacaoSemTccCriaOTcc() throws Exception {
        solicitar(ana, TipoSolicitacao.ORIENTACAO, comIdeia).andExpect(status().isConflict());
        solicitar(ana, TipoSolicitacao.ORIENTACAO, semIdeia)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tccId").isEmpty());
        solicitar(ana, TipoSolicitacao.ORIENTACAO, semIdeia).andExpect(status().isConflict());
        Long id = ultimaDe(ana);

        mvc.perform(get("/solicitacoes/recebidas").with(user(semIdeia)))
                .andExpect(jsonPath("$.content[0].id").value(id));
        mvc.perform(post("/solicitacoes/" + id + "/recusar").with(user(semIdeia)))
                .andExpect(status().isBadRequest());
        aceitar(semIdeia, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tccId").isNumber());

        assertEquals(semIdeia.getId(), tccDa(id).getOrientador().getId());
        mvc.perform(get("/tccs/" + tccDa(id).getId()).with(user(ana)))
                .andExpect(jsonPath("$.semIdeia").value(true));
    }

    @Test
    void aceiteDeDuplaSemTccCriaOTccECancelaOQueFicou() throws Exception {
        solicitar(bia, TipoSolicitacao.ORIENTACAO, semIdeia).andExpect(status().isCreated());
        Long orientacaoDaBia = ultimaDe(bia);
        solicitar(ana, TipoSolicitacao.PARTICIPACAO, bia).andExpect(status().isCreated());
        Long convite = ultimaDe(ana);

        aceitar(bia, convite).andExpect(status().isOk());

        Tcc tcc = tccDa(convite);
        assertEquals(ModalidadeTcc.DUPLA, tcc.getModalidade());
        assertEquals(2, tcc.participantesAtivos().size());
        assertEquals(
                StatusSolicitacao.CANCELADA,
                solicitacoes.findById(orientacaoDaBia).orElseThrow().getStatus());

        // a dupla continua sem ideia e pede orientação pelo TCC criado
        solicitar(bia, TipoSolicitacao.ORIENTACAO, semIdeia)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tccId").value(tcc.getId()));
    }
}
