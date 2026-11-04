package tccapi.orientador;

import java.time.LocalDateTime;
import java.util.List;
import tccapi.usuario.StatusUser;

public record OrientadorResponse(
        Long id,
        String nome,
        String email,
        String img,
        StatusUser status,
        List<String> areasAtuacao,
        PerfilAceitacao perfilAceito,
        String descricao,
        Boolean aceitaOrientados,
        String contato,
        LocalDateTime criadoEm) {
    public static OrientadorResponse from(Orientador o) {
        return new OrientadorResponse(
                o.getId(),
                o.getNome(),
                o.getEmail(),
                o.getImg(),
                o.getStatus(),
                o.getAreasAtuacao(),
                o.getPerfilAceito(),
                o.getDescricao(),
                o.getAceitaOrientados(),
                o.getContato(),
                o.getCriadoEm());
    }
}
