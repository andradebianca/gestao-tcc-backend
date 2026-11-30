package tccapi.termo;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.usuario.Usuario;

/**
 * Confere a senha de quem vai assinar, contando as erradas.
 *
 * <p>Tem de ser chamado fora de uma transação: o erro de senha precisa ficar gravado mesmo que a assinatura não
 * aconteça.
 */
@Component
@RequiredArgsConstructor
public class ConferenciaSenha {

    private final TentativaSenhaRepository tentativas;
    private final PasswordEncoder passwordEncoder;

    @Transactional(noRollbackFor = {RegraNegocioException.class, MuitasTentativasException.class})
    public void conferir(Usuario usuario, String senha) {
        // uma conferência por vez: sem isto, pedidos simultâneos escapariam da contagem
        tentativas.travarUsuario(usuario.getId());
        TentativaSenha tentativa =
                tentativas.findById(usuario.getId()).orElseGet(() -> new TentativaSenha(usuario.getId()));

        LocalDateTime agora = LocalDateTime.now();
        if (tentativa.estaBloqueado(agora)) {
            throw new MuitasTentativasException();
        }
        if (passwordEncoder.matches(senha, usuario.getSenha())) {
            tentativa.limpar();
            tentativas.save(tentativa);
            return;
        }
        tentativa.registrarFalha(agora);
        tentativas.save(tentativa);
        if (tentativa.estaBloqueado(agora)) {
            throw new MuitasTentativasException();
        }
        // não é 401: o front trataria como sessão expirada
        throw new RegraNegocioException("Senha incorreta.");
    }
}
