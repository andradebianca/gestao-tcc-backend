package tccapi.tcc;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional; // <- Certifique-se de importar o Optional
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TccRepository extends JpaRepository<Tcc, Long> {

    // Adicione esta linha para corrigir o erro:
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tcc t where t.id = :id")
    Optional<Tcc> findByIdForUpdate(@Param("id") Long id);

    List<Tcc> findByCriadorId(Long criadorId);

    List<Tcc> findByOrientadorId(Long orientadorId);

    List<Tcc> findByStatus(StatusTcc status);

    List<Tcc> findByEtapa(EtapaTcc etapa);

    List<Tcc> findByEtapaAndStatusOrderByTituloAsc(EtapaTcc etapa, StatusTcc status);

    List<Tcc> findByOrientadorIdAndStatus(Long orientadorId, StatusTcc status);

    List<Long> findTccIdsByOrientadorId(@Param("orientadorId") Long orientadorId);

    boolean existsByTccAnteriorId(Long tccAnteriorId);

    @Query(
            """
    SELECT t FROM Tcc t
    WHERE t.aceitaIngresso = true
      AND t.status = :emAndamento
      AND t.modalidade = :dupla
      AND (SELECT COUNT(ta) FROM TccAluno ta
           WHERE ta.tcc = t AND ta.dataSaida IS NULL) < 2
    ORDER BY t.dataInicio DESC
""")
    List<Tcc> buscarComVagaAberta(@Param("emAndamento") StatusTcc emAndamento, @Param("dupla") ModalidadeTcc dupla);

    List<Tcc> findByOrientadorIdOrderByTituloAsc(Long orientadorId);
}
