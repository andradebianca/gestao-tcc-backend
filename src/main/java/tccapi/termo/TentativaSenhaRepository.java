package tccapi.termo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TentativaSenhaRepository extends JpaRepository<TentativaSenha, Long> {

    /** Trava a linha do usuário até o fim da transação (a de tentativa pode ainda nem existir). */
    @Query(value = "select id from usuario where id = :id for update", nativeQuery = true)
    Long travarUsuario(@Param("id") Long id);
}
