package tccapi.perfil;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tccapi.aluno.AlunoService;
import tccapi.orientador.OrientadorService;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/perfil")
@RequiredArgsConstructor
public class PerfilController {

    private final AlunoService alunoService;
    private final OrientadorService orientadorService;

    @GetMapping
    public Object meuPerfil(@AuthenticationPrincipal Usuario logado) {
        return switch (logado.getPerfil()) {
            case ALUNO -> alunoService.buscarPorId(logado.getId());
            case ORIENTADOR -> orientadorService.buscarPorId(logado.getId());
            case ADMINISTRADOR -> throw new RegraNegocioException("Administrador não possui perfil.");
        };
    }
}
