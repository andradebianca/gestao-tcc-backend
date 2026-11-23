package tccapi.comentario;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/comentarios")
@RequiredArgsConstructor
public class ComentarioController {

    private final ComentarioService comentarioService;

    @PostMapping
    public ResponseEntity<ComentarioResponse> criar(
            @AuthenticationPrincipal Usuario logado, @Valid @RequestBody ComentarioRequest request) {
        ComentarioResponse criado = comentarioService.criar(logado.getId(), request);
        return ResponseEntity.created(URI.create("/comentarios/" + criado.id())).body(criado);
    }

    @GetMapping("/tcc/{tccId}")
    public ResponseEntity<List<ComentarioResponse>> listarPorTcc(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long tccId) {
        return ResponseEntity.ok(comentarioService.listarPorTcc(logado.getId(), tccId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ComentarioResponse> buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return ResponseEntity.ok(comentarioService.buscarPorId(logado.getId(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ComentarioResponse> editar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody ComentarioUpdateRequest request) {
        return ResponseEntity.ok(comentarioService.editar(logado.getId(), id, request));
    }

    // Exclusão lógica (removido = true)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        comentarioService.remover(logado.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
