package tccapi.autenticacao;

import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class AlunoLoginResponse extends LoginResponse {
    private Long tccId;
}
