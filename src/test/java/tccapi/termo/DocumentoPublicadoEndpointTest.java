package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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
import tccapi.shared.arquivos.ArquivoRemoto;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.tcc.TccRequest;
import tccapi.tcc.TccService;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@SpringBootTest
@RecordApplicationEvents
@Transactional
class DocumentoPublicadoEndpointTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private EntityManager em;

    @Autowired
    private TermoOficialRepository termos;

    @Autowired
    private DocumentoPublicadoRepository publicacoes;

    @Autowired
    private TccService tccService;

    @Autowired
    private AlertaVencidos alerta;

    @Autowired
    private ApplicationEvents eventos;

    @MockitoBean
    private ArquivosClient arquivos;

    private MockMvc mvc;
    private Usuario admin;
    private Aluno ana;
    private Aluno caio;
    private Orientador otto;
    private Tcc comOrientador;
    private Tcc semOrientador;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();
        admin = new Usuario("x", "Coordenação", "coord.doc@teste", null);
        admin.setPerfil(TipoPerfil.ADMINISTRADOR);
        ana = new Aluno("x", "Ana", "ana.doc@teste", null, 971, null, null);
        caio = new Aluno("x", "Caio", "caio.doc@teste", null, 972, null, null);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.doc@teste");
        otto.setSenha("x");
        List.of(admin, ana, caio, otto).forEach(em::persist);
        comOrientador = new Tcc("Com", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, ana, null);
        comOrientador.definirOrientador(otto);
        em.persist(comOrientador);
        semOrientador = new Tcc("Sem", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, caio, null);
        em.persist(semOrientador);
        em.flush();

        when(arquivos.enviarModelo(any(), any(), any()))
                .thenAnswer(i -> new ArquivoRemoto(UUID.randomUUID().toString(), "a", "application/pdf", "h", null));
        when(arquivos.enviarDoTcc(any(), any(), any(), any(), any()))
                .thenReturn(new ArquivoRemoto("enviado", "ata.docx", "x", "h", comOrientador.getId()));
    }

    private static MockMultipartFile pdf() throws IOException {
        try (PDDocument doc = new PDDocument();
                ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(saida);
            return new MockMultipartFile("arquivo", "d.pdf", "application/pdf", saida.toByteArray());
        }
    }

    private ResultActions publicar(Usuario quem, String finalidade, String responsavel, LocalDate validade)
            throws Exception {
        var pedido = multipart("/termos/documentos")
                .file(pdf())
                .param("nome", "Ata")
                .param("finalidade", finalidade)
                .param("dataValidade", validade.toString());
        if (responsavel != null) {
            pedido.param("responsavel", responsavel);
        }
        return mvc.perform(pedido.with(user(quem)));
    }

    private DocumentoPublicado publicado(String finalidade, String responsavel) throws Exception {
        publicar(admin, finalidade, responsavel, DocumentoPublicado.hoje().plusDays(10))
                .andExpect(status().isCreated());
        return publicacoes.findAllByOrderByIdDesc().get(0);
    }

    private TermoOficial termoDo(Tcc tcc, DocumentoPublicado documento) {
        return termos.findByPublicacaoIdOrderByDataEventoDesc(documento.getId()).stream()
                .filter(t -> t.getTcc().getId().equals(tcc.getId()))
                .max(Comparator.comparing(TermoOficial::getId))
                .orElseThrow();
    }

    private ResultActions enviar(TermoOficial termo, Usuario quem) throws Exception {
        return mvc.perform(multipart("/termos/" + termo.getId() + "/documentos/"
                        + termo.getDocumentos().get(0).getId())
                .file(new MockMultipartFile("arquivo", "ata.docx", "x", "x".getBytes()))
                .with(user(quem)));
    }

    @Test
    void soOAdministradorPublicaComDataValidaEResponsavelNoEnvio() throws Exception {
        LocalDate amanha = DocumentoPublicado.hoje().plusDays(1);
        publicar(ana, "ASSINATURA", null, amanha).andExpect(status().isForbidden());
        publicar(admin, "ENVIO", null, amanha).andExpect(status().isConflict());
        publicar(admin, "ASSINATURA", null, DocumentoPublicado.hoje().minusDays(1))
                .andExpect(status().isConflict());
        assertTrue(publicacoes.findAll().isEmpty());
    }

    @Test
    void paraAssinarChegaATodosEEsperaOrientadorOndeFalta() throws Exception {
        DocumentoPublicado documento = publicado("ASSINATURA", null);

        assertEquals(
                StatusTermo.PENDENTE_ASSINATURA,
                termoDo(comOrientador, documento).getStatus());
        assertEquals(
                StatusTermo.AGUARDANDO_ORIENTADOR,
                termoDo(semOrientador, documento).getStatus());
        mvc.perform(get("/termos/pendentes").with(user(ana)))
                .andExpect(jsonPath("$[0].titulo").value("Ata"))
                .andExpect(jsonPath("$[0].tipoTermo").value("ACOMPANHAMENTO"))
                .andExpect(jsonPath("$[0].finalidade").value("ASSINATURA"))
                .andExpect(jsonPath("$[0].vencido").value(false))
                .andExpect(jsonPath("$[0].vezDeId").value(ana.getId()));
    }

    @Test
    void paraEnviarPeloAlunoNaoEsperaOrientadorEConcluiNoEnvio() throws Exception {
        DocumentoPublicado documento = publicado("ENVIO", "ALUNO");
        TermoOficial termo = termoDo(semOrientador, documento);

        assertEquals(StatusTermo.PENDENTE_ASSINATURA, termo.getStatus());
        assertTrue(termo.getAssinaturas().isEmpty());
        mvc.perform(get("/termos/pendentes").with(user(caio)))
                .andExpect(jsonPath("$.length()").value(1));
        enviar(termo, ana).andExpect(status().isForbidden()); // é de outro TCC
        enviar(termo, caio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSINADO"));
        mvc.perform(get("/termos/documentos/" + documento.getId()).with(user(admin)))
                .andExpect(jsonPath("$.concluidos").value(1))
                .andExpect(jsonPath("$.pendentes").value(1));
    }

    @Test
    void depoisDaValidadeAlertaMasContinuaAceitando() throws Exception {
        DocumentoPublicado documento = publicado("ENVIO", "ALUNO");
        documento.alterarValidade(DocumentoPublicado.hoje().minusDays(1));
        em.flush();

        mvc.perform(get("/termos/pendentes").with(user(ana)))
                .andExpect(jsonPath("$[0].vencido").value(true));
        mvc.perform(get("/termos/painel").with(user(admin)))
                .andExpect(jsonPath("$.vencidos").value(2));
        mvc.perform(get("/termos?vencidos=true").with(user(admin)))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        eventos.clear();
        alerta.avisar();
        // um aluno em cada TCC deve o envio
        assertEquals(
                List.of(ana.getId(), caio.getId()),
                eventos.stream(TermoAviso.class)
                        .filter(a -> a.evento() == TipoEvento.TERMO_VENCIDO)
                        .map(TermoAviso::destinatarioId)
                        .sorted()
                        .toList());

        enviar(termoDo(comOrientador, documento), ana)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSINADO"))
                .andExpect(jsonPath("$.vencido").value(false));

        mvc.perform(put("/termos/documentos/" + documento.getId() + "/validade")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dataValidade\":\""
                                + DocumentoPublicado.hoje().plusDays(5) + "\"}")
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vencido").value(false));
    }

    @Test
    void retirarCancelaSoOQueEstaEmAberto() throws Exception {
        DocumentoPublicado documento = publicado("ENVIO", "ALUNO");
        enviar(termoDo(comOrientador, documento), ana).andExpect(status().isOk());

        mvc.perform(post("/termos/documentos/" + documento.getId() + "/retirar").with(user(admin)))
                .andExpect(status().isOk());

        assertEquals(StatusTermo.ASSINADO, termoDo(comOrientador, documento).getStatus());
        assertEquals(StatusTermo.CANCELADO, termoDo(semOrientador, documento).getStatus());
    }

    @Test
    void tccNovoRecebeOCompromissoEOsDocumentosDentroDaValidade() throws Exception {
        publicado("ASSINATURA", null);
        publicado("ENVIO", "ALUNO").alterarValidade(DocumentoPublicado.hoje().minusDays(1));
        Aluno nova = new Aluno("x", "Nova", "nova.doc@teste", null, 973, null, null);
        em.persist(nova);
        em.flush();

        Long tccId = tccService
                .criar(
                        new TccRequest("N", null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, null, false, null),
                        nova.getEmail())
                .id();

        List<TipoTermo> tipos = termos.findByTccIdOrderByDataEventoDesc(tccId).stream()
                .map(TermoOficial::getTipoTermo)
                .sorted()
                .toList();
        assertEquals(List.of(TipoTermo.ACOMPANHAMENTO, TipoTermo.COMPROMETIMENTO), tipos);
    }
}
