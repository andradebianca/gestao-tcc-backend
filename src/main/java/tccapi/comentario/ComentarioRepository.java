package tccapi.comentario;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComentarioRepository extends JpaRepository<Comentario, Long> {

    List<Comentario> findByTccIdAndRemovidoFalseOrderByDataEventoDesc(Long tccId);

    Optional<Comentario> findByIdAndRemovidoFalse(Long id);

    List<Comentario> findByTarefaIdAndRemovidoFalseOrderByIdAsc(Long tarefaId);
}

