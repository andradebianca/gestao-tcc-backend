package tccapi.termo;

import org.springframework.security.access.AccessDeniedException;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

/** Regras de acesso dos termos. */
final class AcessoTermo {

    private AcessoTermo() {}

    /** Verifica pelo perfil do usuário (o mesmo valor que define o papel ROLE_*). */
    static void exigirAdmin(Usuario logado) {
        if (logado.getPerfil() != TipoPerfil.ADMINISTRADOR) {
            throw new AccessDeniedException("Apenas o administrador pode fazer esta ação.");
        }
    }
}
