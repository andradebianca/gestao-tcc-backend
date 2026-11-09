package tccapi.solicitacao;

import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/solicitacoes")
@RequiredArgsConstructor
public class SolicitacaoController {

    private final SolicitacaoService service;

    @PostMapping
    public ResponseEntity<SolicitacaoResponse> criar(
            @AuthenticationPrincipal Usuario logado, @Valid @RequestBody SolicitacaoRequest request) {
        SolicitacaoResponse response = service.criar(logado.getId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PostMapping("/{id}/aceitar")
    public SolicitacaoResponse aceitar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.aceitar(logado.getId(), id);
    }

    @PostMapping("/{id}/recusar")
    public SolicitacaoResponse recusar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RecusaRequest body) {
        return service.recusar(logado.getId(), id, body == null ? null : body.motivo());
    }

    @PostMapping("/{id}/cancelar")
    public SolicitacaoResponse cancelar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.cancelar(logado.getId(), id);
    }

    @GetMapping("/recebidas")
    public PagedModel<SolicitacaoResponse> recebidas(
            @AuthenticationPrincipal Usuario logado,
            @RequestParam(required = false) StatusSolicitacao status,
            @ParameterObject @PageableDefault(size = 20, sort = "dataCriacao", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        return new PagedModel<>(service.listarRecebidas(logado.getId(), status, pageable));
    }

    @GetMapping("/enviadas")
    public PagedModel<SolicitacaoResponse> enviadas(
            @AuthenticationPrincipal Usuario logado,
            @RequestParam(required = false) StatusSolicitacao status,
            @ParameterObject @PageableDefault(size = 20, sort = "dataCriacao", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        return new PagedModel<>(service.listarEnviadas(logado.getId(), status, pageable));
    }

    @GetMapping("/tcc/{tccId}")
    public PagedModel<SolicitacaoResponse> doTcc(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long tccId,
            @ParameterObject @PageableDefault(size = 20, sort = "dataCriacao", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        return new PagedModel<>(service.listarPorTcc(logado.getId(), tccId, pageable));
    }
}