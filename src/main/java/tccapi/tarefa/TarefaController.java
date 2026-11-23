package tccapi.tarefa;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/tarefas")
@RequiredArgsConstructor
public class TarefaController {

    private final TarefaService tarefaService;

    @PostMapping
    public ResponseEntity<TarefaResponse> criar(
            @AuthenticationPrincipal Usuario logado, @Valid @RequestBody TarefaRequest request) {
        TarefaResponse criada = tarefaService.criar(logado.getId(), request);
        return ResponseEntity.created(URI.create("/tarefas/" + criada.id())).body(criada);
    }

    @GetMapping("/tcc/{tccId}")
    public ResponseEntity<List<TarefaResponse>> listarPorTcc(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long tccId,
            @RequestParam(required = false) StatusTarefa status) {
        return ResponseEntity.ok(tarefaService.listarPorTcc(logado.getId(), tccId, status));
    }

    // Tarefas de todos os orientandos
    @GetMapping("/orientador/{orientadorId}")
    public ResponseEntity<List<TarefaOrientadorResponse>> listarPorOrientador(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long orientadorId,
            @RequestParam(required = false) StatusTarefa status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return ResponseEntity.ok(
                tarefaService.listarPorOrientador(logado.getId(), orientadorId, status, de, ate));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TarefaResponse> buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return ResponseEntity.ok(tarefaService.buscarPorId(logado.getId(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TarefaResponse> editar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody TarefaUpdateRequest request) {
        return ResponseEntity.ok(tarefaService.editar(logado.getId(), id, request));
    }

    // Exclusão lógica (removido = true)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        tarefaService.remover(logado.getId(), id);
        return ResponseEntity.noContent().build();
    }
}