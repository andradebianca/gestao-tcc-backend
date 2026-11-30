package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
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

/** PDFBox e regras reais; só a API de arquivos é substituída por um mapa em memória. */
@SpringBootTest
@Transactional
class AssinaturaTermoEndpointTest {

    private static final String SENHA = "senha-certa";

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private TermoOficialRepository termos;

    @MockitoBean
    private ArquivosClient arquivos;

    private final Map<String, byte[]> disco = new HashMap<>();
    private final Map<String, Long> donos = new HashMap<>();

    private MockMvc mvc;
    private Aluno ana;
    private Aluno intruso;
    private Orientador otto;
    private TermoOficial termo;

    @BeforeEach
    void preparar() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        ana = new Aluno(encoder.encode(SENHA), "Ana Conceição 李", "ana.ass@teste", null, 801, null, null);
        intruso = new Aluno(encoder.encode(SENHA), "Intruso", "intruso.ass@teste", null, 802, null, null);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto Orientador");
        otto.setEmail("otto.ass@teste");
        otto.setSenha(encoder.encode(SENHA));
        List.of(ana, intruso, otto).forEach(em::persist);
        Tcc tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, ana, null);
        tcc.definirOrientador(otto);
        em.persist(tcc);

        byte[] original = pdf();
        disco.put("modelo", original);
        ModeloTermo modelo =
                new ModeloTermo(TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, "M", "modelo", sha(original), ana);
        em.persist(modelo);
        termo = new TermoOficial(tcc, ana, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, modelo);
        termo.liberarParaAssinatura(List.of(ana), otto);
        termos.saveAndFlush(termo);

        when(arquivos.baixar(any())).thenAnswer(i -> disco.get(i.<String>getArgument(0)));
        when(arquivos.info(any())).thenAnswer(i -> {
            String id = i.getArgument(0);
            return new ArquivoRemoto(id, id, "application/pdf", sha(disco.get(id)), donos.get(id));
        });
        when(arquivos.enviarDoTcc(any(), any(), any(), any(), any())).thenAnswer(i -> {
            String id = UUID.randomUUID().toString();
            byte[] conteudo = i.getArgument(0);
            disco.put(id, conteudo);
            donos.put(id, i.getArgument(4));
            return new ArquivoRemoto(id, id, "application/pdf", sha(conteudo), i.getArgument(4));
        });
    }

    private static byte[] pdf() throws IOException {
        try (PDDocument doc = new PDDocument();
                ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(saida);
            return saida.toByteArray();
        }
    }

    private static String sha(byte[] conteudo) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
    }

    private ResultActions assinar(Usuario quem, boolean concordo, String senha) throws Exception {
        return mvc.perform(post("/termos/" + termo.getId() + "/assinar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"concordo\":" + concordo + ",\"senha\":\"" + senha + "\"}")
                .with(user(quem)));
    }

    @Test
    void alunoEOrientadorAssinamOMesmoArquivoEmSequencia() throws Exception {
        assinar(otto, true, SENHA).andExpect(status().isForbidden());
        assinar(ana, true, SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE_ASSINATURA"))
                .andExpect(jsonPath("$.vezDeId").value(otto.getId()));
        assinar(otto, true, SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSINADO"));

        TermoAssinatura primeira = termo.getAssinaturas().get(0);
        TermoAssinatura segunda = termo.getAssinaturas().get(1);
        assertEquals(primeira.getSha256Depois(), segunda.getSha256Antes());
        assertEquals(sha(disco.get(termo.getArquivoAssinado())), termo.getSha256Atual());
        assertNotNull(primeira.getIp());

        try (PDDocument finalizado = Loader.loadPDF(disco.get(termo.getArquivoAssinado()))) {
            assertEquals(2, finalizado.getNumberOfPages()); // o original e uma única página de assinaturas
            String texto = new PDFTextStripper().getText(finalizado);
            assertTrue(texto.contains("Ana Conceição ?"), texto);
            assertTrue(texto.contains("Otto Orientador"), texto);
            assertTrue(texto.contains(primeira.getCodigo()), texto);
            assertTrue(texto.contains(segunda.getCodigo()), texto);
        }
    }

    @Test
    void quemNaoEDoTccNaoAssina() throws Exception {
        assinar(intruso, true, SENHA).andExpect(status().isForbidden());
    }

    @Test
    void semConcordanciaNaoAssina() throws Exception {
        assinar(ana, false, SENHA).andExpect(status().isConflict());
        assertNull(termo.getArquivoAssinado());
    }

    @Test
    void quintaSenhaErradaBloqueiaAteACerta() throws Exception {
        for (int i = 0; i < 4; i++) {
            assinar(ana, true, "errada").andExpect(status().isConflict());
        }
        assinar(ana, true, "errada").andExpect(status().isTooManyRequests());
        assinar(ana, true, SENHA).andExpect(status().isTooManyRequests());
        assertNull(termo.getArquivoAssinado());
    }

    @Test
    void arquivoAdulteradoBloqueiaAAssinatura() throws Exception {
        disco.put("modelo", "outro conteudo".getBytes());

        assinar(ana, true, SENHA).andExpect(status().isConflict());

        assertNull(termo.getArquivoAssinado());
    }

    @Test
    void versaoAssinadaDeOutroTccBloqueiaAAssinatura() throws Exception {
        assinar(ana, true, SENHA).andExpect(status().isOk());
        donos.put(termo.getArquivoAssinado(), -1L);

        assinar(otto, true, SENHA).andExpect(status().isConflict());

        assertEquals(StatusTermo.PENDENTE_ASSINATURA, termo.getStatus());
    }
}
