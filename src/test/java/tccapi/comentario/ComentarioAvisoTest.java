package tccapi.comentario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.notificacao.TipoEvento;
import tccapi.orientador.Orientador;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;

/** Quem recebe os eventos SSE de comentário, e com quais dados. */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class ComentarioAvisoTest {

    @Autowired
    private ComentarioService servico;

    @Autowired
    private EntityManager em;

    @Autowired
    private ApplicationEvents eventos;

    private Aluno ana;
    private Aluno bia;
    private Aluno caio;
    private Orientador otto;
    private Tcc tcc;

    @BeforeEach
    void preparar() {
        ana = aluno("Ana", 701);
        bia = aluno("Bia", 702);
        caio = aluno("Caio", 703);
        otto = new Orientador(List.of(), null, null, true, null);
        otto.setNome("Otto");
        otto.setEmail("otto.com@teste");
        otto.setSenha("x");
        em.persist(otto);
        tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.DUPLA, false, ana, null);
        tcc.definirOrientador(otto);
        em.persist(tcc);
        em.persist(tcc.adicionarIntegrante(bia));
        em.flush();
    }

    private Aluno aluno(String nome, int matricula) {
        Aluno aluno = new Aluno("x", nome, nome + ".com@teste", null, matricula, null, null);
        em.persist(aluno);
        return aluno;
    }

    private ComentarioResponse comentar() {
        return servico.criar(ana.getId(), new ComentarioRequest(tcc.getId(), "oi", null, null));
    }

    private List<ComentarioAviso> avisos(TipoEvento evento) {
        return eventos.stream(ComentarioAviso.class).filter(a -> a.evento() == evento).toList();
    }

    private Set<Long> destinatarios(TipoEvento evento) {
        return avisos(evento).stream().map(ComentarioAviso::destinatarioId).collect(Collectors.toSet());
    }

    private Set<Long> membros() {
        return Set.of(ana.getId(), bia.getId(), otto.getId());
    }

    @Test
    void criarAvisaTodosOsMembros() {
        ComentarioResponse criado = comentar();

        assertEquals(membros(), destinatarios(TipoEvento.COMENTARIO_CRIADO));
        assertEquals(3, avisos(TipoEvento.COMENTARIO_CRIADO).size());
        assertEquals(criado, avisos(TipoEvento.COMENTARIO_CRIADO).get(0).dados());
    }

    @Test
    void editarAvisaComOTextoNovo() {
        ComentarioResponse criado = comentar();

        ComentarioResponse editado =
                servico.editar(ana.getId(), criado.id(), new ComentarioUpdateRequest("novo"));

        assertEquals(membros(), destinatarios(TipoEvento.COMENTARIO_EDITADO));
        assertEquals(editado, avisos(TipoEvento.COMENTARIO_EDITADO).get(0).dados());
    }

    @Test
    void removerAvisaSemOTexto() {
        ComentarioResponse criado = comentar();

        servico.remover(ana.getId(), criado.id());

        assertEquals(membros(), destinatarios(TipoEvento.COMENTARIO_REMOVIDO));
        assertEquals(
                new ComentarioAviso.Removido(criado.id(), tcc.getId(), null),
                avisos(TipoEvento.COMENTARIO_REMOVIDO).get(0).dados());
    }

    @Test
    void quemNaoEhMembroNaoGeraAviso() {
        assertThrows(
                AccessDeniedException.class,
                () -> servico.criar(caio.getId(), new ComentarioRequest(tcc.getId(), "oi", null, null)));

        assertEquals(0, eventos.stream(ComentarioAviso.class).count());
    }
}
