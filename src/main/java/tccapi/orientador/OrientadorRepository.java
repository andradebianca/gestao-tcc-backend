package tccapi.orientador;

import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrientadorRepository extends JpaRepository<Orientador, Long> {
    boolean existsByEmail(String email);

    /** Só orientadores ativos que estão aceitando orientandos. */
    @Query(
            """
            select o from Orientador o
            where o.perfilAceito in :perfis
              and o.status = tccapi.usuario.StatusUser.ATIVO
              and (o.aceitaOrientados is null or o.aceitaOrientados = true)""")
    Page<Orientador> buscarPorPerfil(@Param("perfis") Collection<PerfilAceitacao> perfis, Pageable pageable);
}
