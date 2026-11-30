package tccapi.avaliacao;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tccapi.tcc.EtapaTcc;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/avaliacoes")
@RequiredArgsConstructor
public class AvaliacaoController {

    private final AvaliacaoService service;

    /** Administrador: cadastra uma nota exigida, com prazo, para uma etapa. */
    @PostMapping
    public ResponseEntity<AvaliacaoResponse> criar(
            @AuthenticationPrincipal Usuario logado, @Valid @RequestBody AvaliacaoRequest request) {
        AvaliacaoResponse response = service.criar(logado, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public List<AvaliacaoResponse> listar(
            @AuthenticationPrincipal Usuario logado, @RequestParam(required = false) EtapaTcc etapa) {
        return service.listar(logado, etapa);
    }

    @GetMapping("/{id}")
    public AvaliacaoResponse buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.buscarPorId(logado, id);
    }

    @PutMapping("/{id}/prazo")
    public AvaliacaoResponse alterarPrazo(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody AlterarPrazoRequest request) {
        return service.alterarPrazo(logado, id, request.dataLimite());
    }

    @PostMapping("/{id}/retirar")
    public AvaliacaoResponse retirar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.retirar(logado, id);
    }

    /** Administrador: todos os TCCs da etapa. Orientador: só os que orienta. */
    @GetMapping("/{id}/notas")
    public List<NotaTccResponse> notas(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.notasDaAvaliacao(logado, id);
    }

    /** Orientador: lança ou corrige a nota de um TCC que orienta. */
    @PutMapping("/{id}/notas/{tccId}")
    public NotaTccResponse lancarNota(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @PathVariable Long tccId,
            @Valid @RequestBody LancarNotaRequest request) {
        return service.lancarNota(logado, id, tccId, request);
    }

    /** Alunos do TCC, o orientador e o administrador: as notas do TCC. */
    @GetMapping("/tcc/{tccId}")
    public List<NotaDoTccResponse> notasDoTcc(@AuthenticationPrincipal Usuario logado, @PathVariable Long tccId) {
        return service.notasDoTcc(logado, tccId);
    }
}
