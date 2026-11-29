package tccapi.reuniao;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/reunioes")
@RequiredArgsConstructor
public class ReuniaoController {

    private final ReuniaoService reuniaoService;

    @PostMapping
    public ResponseEntity<ReuniaoResponse> criar(
            @AuthenticationPrincipal Usuario logado, @Valid @RequestBody ReuniaoRequest request) {
        ReuniaoResponse criada = reuniaoService.criar(logado.getId(), request);
        return ResponseEntity.created(URI.create("/reunioes/" + criada.id())).body(criada);
    }

    @GetMapping("/tcc/{tccId}")
    public ResponseEntity<List<ReuniaoResponse>> listarPorTcc(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long tccId,
            @RequestParam(required = false) StatusReuniao status) {
        return ResponseEntity.ok(reuniaoService.listarPorTcc(logado.getId(), tccId, status));
    }

    // Reuniões de todos os orientandos
    @GetMapping("/orientador/{orientadorId}")
    public ResponseEntity<List<ReuniaoResponse>> listarPorOrientador(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long orientadorId,
            @RequestParam(required = false) StatusReuniao status) {
        return ResponseEntity.ok(reuniaoService.listarPorOrientador(logado.getId(), orientadorId, status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReuniaoResponse> buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return ResponseEntity.ok(reuniaoService.buscarPorId(logado.getId(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReuniaoResponse> editar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody ReuniaoUpdateRequest request) {
        return ResponseEntity.ok(reuniaoService.editar(logado.getId(), id, request));
    }

    // Exclusão lógica (removido = true)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        reuniaoService.remover(logado.getId(), id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Fluxo de status ----------

    @PatchMapping("/{id}/confirmar")
    public ResponseEntity<ReuniaoResponse> confirmar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return ResponseEntity.ok(reuniaoService.confirmar(logado.getId(), id));
    }

    @PatchMapping("/{id}/recusar")
    public ResponseEntity<ReuniaoResponse> recusar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody MotivoRequest request) {
        return ResponseEntity.ok(reuniaoService.recusar(logado.getId(), id, request));
    }

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<ReuniaoResponse> cancelar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody MotivoRequest request) {
        return ResponseEntity.ok(reuniaoService.cancelar(logado.getId(), id, request));
    }

    // ---------- Registro (ata) ----------

    @PostMapping("/{id}/registro")
    public ResponseEntity<RegistroReuniaoResponse> registrar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody RegistroReuniaoRequest request) {
        RegistroReuniaoResponse criado = reuniaoService.registrar(logado.getId(), id, request);
        return ResponseEntity.created(URI.create("/reunioes/" + id + "/registro")).body(criado);
    }

    @GetMapping("/{id}/registro")
    public ResponseEntity<RegistroReuniaoResponse> buscarRegistro(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return ResponseEntity.ok(reuniaoService.buscarRegistro(logado.getId(), id));
    }

    @PutMapping("/{id}/registro")
    public ResponseEntity<RegistroReuniaoResponse> editarRegistro(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody RegistroReuniaoRequest request) {
        return ResponseEntity.ok(reuniaoService.editarRegistro(logado.getId(), id, request));
    }
}
