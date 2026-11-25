package tccapi.entrega;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import tccapi.usuario.Usuario;

@RestController
@RequiredArgsConstructor
public class EntregaController {

    private final EntregaService entregaService;

    @PostMapping("/tarefas/{tarefaId}/entregas")
    public ResponseEntity<EntregaResponse> enviar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long tarefaId,
            @Valid @RequestBody EntregaRequest request) {
        EntregaResponse criada = entregaService.enviar(logado.getId(), tarefaId, request);
        return ResponseEntity.created(URI.create("/entregas/" + criada.id())).body(criada);
    }

    @GetMapping("/tarefas/{tarefaId}/entregas")
    public ResponseEntity<List<EntregaResponse>> listar(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long tarefaId) {
        return ResponseEntity.ok(entregaService.listarPorTarefa(logado.getId(), tarefaId));
    }

    @PatchMapping("/entregas/{id}/concluir")
    public ResponseEntity<EntregaResponse> concluir(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody EntregaAvaliacaoRequest request) {
        return ResponseEntity.ok(entregaService.concluir(logado.getId(), id, request));
    }

    @PatchMapping("/entregas/{id}/devolver")
    public ResponseEntity<EntregaResponse> devolver(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody EntregaAvaliacaoRequest request) {
        return ResponseEntity.ok(entregaService.devolver(logado.getId(), id, request));
    }

    @GetMapping("/tarefas/{tarefaId}/detalhe")
    public ResponseEntity<TarefaComEntregasResponse> detalhe(
        @AuthenticationPrincipal Usuario logado, @PathVariable Long tarefaId) {
    return ResponseEntity.ok(entregaService.buscarTarefaComEntregas(logado.getId(), tarefaId));
    }   
}
