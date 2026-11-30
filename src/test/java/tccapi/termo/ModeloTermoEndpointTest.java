package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tccapi.aluno.Aluno;
import tccapi.shared.arquivos.ArquivoRemoto;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@SpringBootTest
@Transactional
class ModeloTermoEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private ModeloTermoRepository modelos;

    @Autowired
    private TermoOficialRepository termos;

    @MockitoBean
    private ArquivosClient arquivos;

    private MockMvc mvc;
    private Usuario admin;
    private Aluno aluno;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        admin = new Usuario("x", "Coordenação", "coord@teste", null);
        admin.setPerfil(TipoPerfil.ADMINISTRADOR);
        em.persist(admin);
        aluno = new Aluno("x", "Ana", "ana.modelo@teste", null, 456, null, null);
        em.persist(aluno);
        when(arquivos.enviarModelo(any(), any(), any()))
                .thenReturn(new ArquivoRemoto("arq-1", "m.pdf", "application/pdf", "hash", null));
    }

    private static MockMultipartFile pdf() throws IOException {
        try (PDDocument doc = new PDDocument();
                ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(saida);
            return new MockMultipartFile("arquivo", "m.pdf", "application/pdf", saida.toByteArray());
        }
    }

    private Long criar() throws Exception {
        mvc.perform(multipart("/termos/modelos")
                        .file(pdf())
                        .param("tipoTermo", "COMPROMETIMENTO")
                        .param("modalidade", "INDIVIDUAL")
                        .param("nome", "Individual")
                        .with(user(admin)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ativo").value(false));
        return modelos.findAllByOrderByCriadoEmDesc().get(0).getId();
    }

    @Test
    void soOAdministradorAcessa() throws Exception {
        mvc.perform(get("/termos/modelos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/termos/modelos").with(user(aluno))).andExpect(status().isForbidden());
        mvc.perform(multipart("/termos/modelos")
                        .file(pdf())
                        .param("tipoTermo", "COMPROMETIMENTO")
                        .param("modalidade", "INDIVIDUAL")
                        .param("nome", "Individual")
                        .with(user(aluno)))
                .andExpect(status().isForbidden());
        verify(arquivos, never()).enviarModelo(any(), any(), any());
    }

    @Test
    void arquivoQueNaoEPdfERecusadoSemSerEnviado() throws Exception {
        mvc.perform(multipart("/termos/modelos")
                        .file(new MockMultipartFile("arquivo", "m.pdf", "application/pdf", "oi".getBytes()))
                        .param("tipoTermo", "COMPROMETIMENTO")
                        .param("modalidade", "INDIVIDUAL")
                        .param("nome", "Individual")
                        .with(user(admin)))
                .andExpect(status().isConflict());
        verify(arquivos, never()).enviarModelo(any(), any(), any());
    }

    @Test
    void ativarSubstituiOAnteriorEPreencheTermosQueEsperavam() throws Exception {
        Tcc tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, aluno, null);
        em.persist(tcc);
        TermoOficial esperando =
                new TermoOficial(tcc, aluno, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, null);
        termos.save(esperando);

        Long primeiro = criar();
        mvc.perform(multipart("/termos/modelos/" + primeiro + "/documentos")
                        .param("nome", "RG")
                        .param("responsavel", "ALUNO")
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentos[0].id").isNumber());
        mvc.perform(post("/termos/modelos/" + primeiro + "/ativar").with(user(admin)))
                .andExpect(status().isOk());

        assertEquals(primeiro, esperando.getModelo().getId());
        assertEquals(
                List.of("RG"),
                esperando.getDocumentos().stream().map(TermoDocumento::getNome).toList());

        Long segundo = criar();
        mvc.perform(post("/termos/modelos/" + segundo + "/ativar").with(user(admin)))
                .andExpect(status().isOk());

        assertTrue(modelos.findById(segundo).orElseThrow().isAtivo());
        assertTrue(!modelos.findById(primeiro).orElseThrow().isAtivo());
        assertEquals(primeiro, esperando.getModelo().getId());
    }
}
