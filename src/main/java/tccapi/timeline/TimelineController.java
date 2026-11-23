package tccapi.timeline;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tccapi.usuario.Usuario;

@RestController
@RequiredArgsConstructor
public class TimelineController {

    private final TimelineService service;

    @GetMapping("/tccs/{tccId}/timeline")
    public List<TimelineResponse> listar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long tccId,
            @RequestParam(required = false) TipoEvento tipo) {
        return service.listar(logado.getId(), tccId, tipo);
    }
}