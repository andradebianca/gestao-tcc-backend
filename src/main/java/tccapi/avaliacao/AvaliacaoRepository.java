package tccapi.avaliacao;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tccapi.tcc.EtapaTcc;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

    List<Avaliacao> findAllByOrderByDataLimiteAscIdAsc();

    List<Avaliacao> findByRetiradaFalseOrderByDataLimiteAscIdAsc();

    List<Avaliacao> findByRetiradaFalseAndEtapaOrderByDataLimiteAscIdAsc(EtapaTcc etapa);

    List<Avaliacao> findByRetiradaFalseAndDataLimiteBetween(LocalDate inicio, LocalDate fim);
}
