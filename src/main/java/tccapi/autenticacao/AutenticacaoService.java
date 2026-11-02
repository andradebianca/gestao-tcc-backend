package tccapi.autenticacao;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import tccapi.aluno.Aluno;
import tccapi.tcc.TccAlunoRepository;
import tccapi.usuario.Usuario;

@Service
@RequiredArgsConstructor
public class AutenticacaoService {

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final TccAlunoRepository tccAlunoRepository;

    public LoginResponse autenticar(LoginRequest dados) {
        Authentication authentication = realizarAutenticacao(dados.getEmail(), dados.getSenha());
        Usuario usuario = (Usuario) authentication.getPrincipal();

        String token = tokenService.gerarToken(usuario);

        if (usuario instanceof Aluno) {
            Long tccId = tccAlunoRepository
                    .findTccAtivoByAlunoId(usuario.getId())
                    .map(ta -> ta.getTcc().getId())
                    .orElse(null);

            return AlunoLoginResponse.builder()
                    .token(token)
                    .id(usuario.getId())
                    .nome(usuario.getNome())
                    .tipoPerfil(usuario.getPerfil())
                    .img(usuario.getImg())
                    .tccId(tccId)
                    .build();
        }

        return LoginResponse.builder()
                .token(token)
                .id(usuario.getId())
                .nome(usuario.getNome())
                .tipoPerfil(usuario.getPerfil())
                .img(usuario.getImg())
                .build();
    }

    private Authentication realizarAutenticacao(String email, String senha) {
        return authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, senha));
    }
}
