package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tccapi.aluno.Aluno;
import tccapi.orientador.Orientador;
import tccapi.shared.arquivos.ArquivoRemoto;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

@SpringBootTest
@Transactional
class RecusaEDocumentosEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private TermoOficialRepository termos;

    @MockitoBean
    private ArquivosClient arquivos;

    private MockMvc mvc;
    private Aluno ana;
    private Aluno intruso;
    private Orientador otto;
    private TermoOficial termo;
    private Long documentoDaAna;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        ana = new Aluno("x", "Ana", "ana.rec@teste", null, 901, null, null);
        intruso = new Aluno("x", "Intruso", "intruso.rec@teste", null, 902, null, null);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.rec@teste");
        otto.setSenha("x");
        List.of(ana, intruso, otto).forEach(em::persist);
        Tcc tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, ana, null);
        tcc.definirOrientador(otto);
        em.persist(tcc);

        ModeloTermo modelo =
                new ModeloTermo(TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, "M", "modelo", "h0", ana);
        modelo.adicionarDocumento("RG", null, PapelSignatario.ALUNO, true, null);
        modelo.ativar();
        em.persist(modelo);
        termo = new TermoOficial(tcc, ana, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, modelo);
        termo.liberarParaAssinatura(List.of(ana), otto);
        termos.saveAndFlush(termo);
        documentoDaAna = termo.getDocumentos().get(0).getId();

        when(arquivos.enviarDoTcc(any(), any(), any(), any(), any()))
                .thenReturn(new ArquivoRemoto("doc-1", "rg.pdf", "application/pdf", "h", tcc.getId()))
                .thenReturn(new ArquivoRemoto("doc-2", "rg.pdf", "application/pdf", "h", tcc.getId()));
    }

    private ResultActions recusar(Usuario quem, String motivo) throws Exception {
        return mvc.perform(post("/termos/" + termo.getId() + "/recusar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"" + motivo + "\"}")
                .with(user(quem)));
    }

    private ResultActions reabrir(Usuario quem) throws Exception {
        return mvc.perform(post("/termos/" + termo.getId() + "/reabrir").with(user(quem)));
    }

    private ResultActions enviar(Usuario quem) throws Exception {
        return mvc.perform(multipart("/termos/" + termo.getId() + "/documentos/" + documentoDaAna)
                .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "x".getBytes()))
                .with(user(quem)));
    }

    @Test
    void recusaPedeMotivoEVezEReaberturaSoAconteceUmaVez() throws Exception {
        reabrir(ana).andExpect(status().isConflict()); // ainda não foi recusado
        recusar(ana, " ").andExpect(status().isBadRequest());
        recusar(otto, "fora da vez").andExpect(status().isForbidden());
        recusar(ana, "Nome errado")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECUSADO"))
                .andExpect(jsonPath("$.motivoEncerramento").value("Nome errado"));

        reabrir(intruso).andExpect(status().isForbidden());
        reabrir(otto)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE_ASSINATURA"))
                .andExpect(jsonPath("$.termoAnteriorId").value(termo.getId()))
                .andExpect(jsonPath("$.vezDeId").value(ana.getId()))
                .andExpect(jsonPath("$.assinaturas[0].status").value("PENDENTE"))
                .andExpect(jsonPath("$.documentos[0].enviado").value(false));
        reabrir(ana).andExpect(status().isConflict());

        assertEquals(StatusTermo.RECUSADO, termo.getStatus());
        assertEquals(
                2,
                termos.findByTccIdOrderByDataEventoDesc(termo.getTcc().getId()).size());
    }

    @Test
    void soOResponsavelEnviaEPodeSubstituirAntesDeConcluir() throws Exception {
        enviar(otto).andExpect(status().isForbidden());
        enviar(intruso).andExpect(status().isForbidden());
        verify(arquivos, never()).enviarDoTcc(any(), any(), any(), any(), any());

        enviar(ana)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentos[0].enviado").value(true));
        enviar(ana).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDENTE_ASSINATURA"));

        assertEquals("doc-2", termo.getDocumentos().get(0).getArquivoId());
    }

    @Test
    void ultimoDocumentoConcluiOTermoJaAssinadoEDepoisNaoSeTroca() throws Exception {
        termo.assinar(ana.getId(), "v1", "h1", "ip", "cod-rec-1");
        termo.assinar(otto.getId(), "v2", "h2", "ip", "cod-rec-2");
        assertEquals(StatusTermo.PENDENTE_ASSINATURA, termo.getStatus());

        enviar(ana).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ASSINADO"));
        enviar(ana).andExpect(status().isConflict());

        assertTrue(termo.getDataEncerramento() != null);
    }
}
