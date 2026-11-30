package tccapi.termo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tccapi.tcc.ModalidadeTcc;

public interface ModeloTermoRepository extends JpaRepository<ModeloTermo, Long> {

    /** O modelo em uso. "First" para nunca estourar se duas ativações simultâneas deixarem dois ativos. */
    Optional<ModeloTermo> findFirstByTipoTermoAndModalidadeAndAtivoTrueOrderByIdDesc(
            TipoTermo tipoTermo, ModalidadeTcc modalidade);

    List<ModeloTermo> findAllByTipoTermoAndModalidadeAndAtivoTrue(TipoTermo tipoTermo, ModalidadeTcc modalidade);

    List<ModeloTermo> findAllByOrderByCriadoEmDesc();
}
