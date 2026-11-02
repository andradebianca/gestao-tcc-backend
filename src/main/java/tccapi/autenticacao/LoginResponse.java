package tccapi.autenticacao;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import tccapi.usuario.TipoPerfil;

@Getter
@SuperBuilder
@NoArgsConstructor
public class LoginResponse {
    private String token;
    private Long id;
    private String nome;
    private TipoPerfil tipoPerfil;
    private String img;
}
