package tccapi.tcc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.comentario.Comentario;
import tccapi.entrega.Entrega;
import tccapi.orientador.Orientador;
import tccapi.reuniao.RegistroReuniao;
import tccapi.reuniao.Reuniao;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.solicitacao.Solicitacao;
import tccapi.solicitacao.TipoSolicitacao;
import tccapi.tarefa.Tarefa;
import tccapi.timeline.AcaoAlteracao;
import tccapi.timeline.Alteracao;
import tccapi.timeline.EntidadeAlterada;

/** Excluir um TCC leva junto tudo que depende dele, sem estourar chave estrangeira. */
@SpringBootTest
@Transactional
class ExclusaoTccTest {

    @Autowired
    private EntityManager em;

    @Autowired
    private TccService service;

    private Aluno ana;
    private Orientador otto;
    private Tcc tcc;

    @BeforeEach
    void preparar() {
        ana = new Aluno("x", "Ana", "ana.exc@teste", null, 701, null, null);
        em.persist(ana);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.exc@teste");
        otto.setSenha("x");
        em.persist(otto);
        tcc = novoTcc(null);
    }

    private Tcc novoTcc(Tcc anterior) {
        Tcc novo = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, ana, anterior);
        em.persist(novo);
        return novo;
    }

    private Tarefa tarefa() {
        Tarefa tarefa = new Tarefa(
                tcc, ana, "Cap 1", null, null, LocalDateTime.now().plusDays(3), false, List.of("arq-1"));
        em.persist(tarefa);
        return tarefa;
    }

    private void excluir() {
        Long id = tcc.getId();
        em.flush();
        em.clear();
        assertDoesNotThrow(() -> {
            service.remover(id, ana.getEmail());
            em.flush();
        });
        em.clear();
        assertNull(em.find(Tcc.class, id));
    }

    @Test
    void comSolicitacao() {
        em.persist(new Solicitacao(tcc, ana, otto, TipoSolicitacao.ORIENTACAO, null));
        excluir();
    }

    @Test
    void comTarefa() {
        tarefa();
        excluir();
    }

    @Test
    void comEntrega() {
        em.persist(new Entrega(tarefa(), null, List.of("arq-2")));
        excluir();
    }

    @Test
    void comComentario() {
        em.persist(new Comentario(tcc, ana, "oi"));
        excluir();
    }

    @Test
    void comReuniaoEAta() {
        Reuniao reuniao =
                new Reuniao(tcc, ana, "R", null, LocalDateTime.now().plusDays(1), "sala", true);
        em.persist(reuniao);
        ReflectionTestUtils.setField(reuniao, "dataHora", LocalDateTime.now().minusDays(1));
        em.persist(new RegistroReuniao(reuniao, ana, "ata", null, null, true, true, null, null));
        excluir();
    }

    @Test
    void comAlteracao() {
        em.persist(new Alteracao(tcc, ana, EntidadeAlterada.TAREFA, 1L, AcaoAlteracao.CRIADA, "criada"));
        excluir();
    }

    @Test
    void bloqueadaQuandoOutroTccApontaParaEle() {
        novoTcc(tcc);
        em.flush();
        RegraNegocioException erro =
                assertThrows(RegraNegocioException.class, () -> service.remover(tcc.getId(), ana.getEmail()));
        assertEquals(
                "Este TCC é o anterior de outro TCC e não pode ser excluído.", erro.getMessage());
    }
}
