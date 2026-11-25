package tccapi.entrega;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EntregaRepository extends JpaRepository<Entrega, Long> {

    List<Entrega> findByTarefaIdOrderByDataEnvioDesc(Long tarefaId);

    List<Entrega> findByTarefaTccId(Long tccId);

    Optional<Entrega> findFirstByTarefaIdOrderByDataEnvioDesc(Long tarefaId);

    @Query("""
    select e from Entrega e
    where e.tarefa.id in :tarefaIds
      and not exists (
        select m.id from Entrega m
        where m.tarefa = e.tarefa
          and (m.dataEnvio > e.dataEnvio
               or (m.dataEnvio = e.dataEnvio and m.id > e.id))
      )
    """)

    List<Entrega> buscarUltimasPorTarefas(@Param("tarefaIds") Collection<Long> tarefaIds);
}