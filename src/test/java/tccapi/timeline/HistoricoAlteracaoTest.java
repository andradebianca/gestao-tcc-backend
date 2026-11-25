package tccapi.timeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.entrega.EntregaAvaliacaoRequest;
import tccapi.entrega.EntregaRequest;
import tccapi.entrega.EntregaService;
import tccapi.orientador.Orientador;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tarefa.TarefaRequest;
import tccapi.tarefa.TarefaService;
import tccapi.tarefa.TarefaUpdateRequest;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;

@SpringBootTest
@Transactional
class HistoricoAlteracaoTest {

    @Autowired
    private EntityManager em;

    @Autowired
    private TarefaService tarefas;

    @Autowired
    private EntregaService entregas;

    @Autowired
    private TimelineService timeline;

    @Autowired
    private TimelineRepository repository;

    @Test
    void registraMudancasDeTarefaEEntrega() {
        Aluno aluno = new Aluno("x", "Ana", "ana@teste", null, 123, null, null);
        em.persist(aluno);
        Orientador orientador = new Orientador(List.of(), null, null, true, null);
        orientador.setNome("Otto");
        orientador.setEmail("otto@teste");
        orientador.setSenha("x");
        em.persist(orientador);
        Tcc tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, aluno, null);
        tcc.definirOrientador(orientador);
        em.persist(tcc);
        LocalDateTime prazo = LocalDateTime.now().plusDays(5);

        Long tarefaId = tarefas.criar(
                        orientador.getId(),
                        new TarefaRequest(tcc.getId(), "Capítulo 1", null, null, prazo, false, null))
                .id();
        TarefaUpdateRequest edicao = new TarefaUpdateRequest("Capítulo 1", null, null, prazo.plusDays(1), null);
        tarefas.editar(orientador.getId(), tarefaId, edicao);
        tarefas.editar(orientador.getId(), tarefaId, edicao); // sem mudança: não registra
        Long primeira = entregas.enviar(aluno.getId(), tarefaId, new EntregaRequest(null, null))
                .id();
        entregas.devolver(orientador.getId(), primeira, new EntregaAvaliacaoRequest("Ajustar"));
        Long segunda = entregas.enviar(aluno.getId(), tarefaId, new EntregaRequest(null, null))
                .id();
        entregas.concluir(orientador.getId(), segunda, new EntregaAvaliacaoRequest(null));
        tarefas.remover(orientador.getId(), tarefaId);
        em.flush();
        em.clear();

        List<TimelineResponse> registros = timeline.listar(aluno.getId(), tcc.getId(), TipoEvento.ALTERACAO);
        List<AcaoAlteracao> acoes = registros.stream()
                .sorted((a, b) -> a.id().compareTo(b.id()))
                .map(r -> ((AlteracaoResponse) r.detalhes()).acao())
                .toList();

        assertEquals(
                List.of(
                        AcaoAlteracao.CRIADA,
                        AcaoAlteracao.EDITADA,
                        AcaoAlteracao.ENVIADA,
                        AcaoAlteracao.DEVOLVIDA,
                        AcaoAlteracao.ENVIADA,
                        AcaoAlteracao.APROVADA,
                        AcaoAlteracao.REMOVIDA),
                acoes);
        assertTrue(registros.stream()
                .anyMatch(r -> ((AlteracaoResponse) r.detalhes()).descricao().contains("prazo de entrega de")));
        Timeline registro = repository.findById(registros.get(0).id()).orElseThrow();
        assertThrows(RegraNegocioException.class, registro::remover);
    }
}
