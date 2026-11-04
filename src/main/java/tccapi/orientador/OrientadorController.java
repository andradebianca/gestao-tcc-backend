package tccapi.orientador;

import jakarta.validation.Valid;
import tccapi.tcc.TccResumoResponse;
import tccapi.tcc.TccService;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/orientador")
public class OrientadorController {

    private final OrientadorService orientadorService;
    private final TccService tccService;

    public OrientadorController(OrientadorService orientadorService, TccService tccService) {
    this.orientadorService = orientadorService;
    this.tccService = tccService;
    }

    @PostMapping
    public ResponseEntity<OrientadorResponse> criar(@Valid @RequestBody OrientadorRequest req) {
        OrientadorResponse criado = orientadorService.criar(req);
        return ResponseEntity.created(URI.create("/orientador/" + criado.id())).body(criado);
    }

    @GetMapping("/{id}/tccs")
    public ResponseEntity<List<TccResumoResponse>> listarTccs(@PathVariable Long id) {
    return ResponseEntity.ok(tccService.listarPorOrientador(id));
    }

    @GetMapping
    public List<OrientadorResponse> listar() {
        return orientadorService.listar();
    }

    @GetMapping("/aceitam-sem-ideia")
    public PagedModel<OrientadorResponse> aceitamSemIdeia(
            @ParameterObject @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        return new PagedModel<>(orientadorService.listarQueAceitam(true, pageable));
    }

    @GetMapping("/aceitam-com-ideia")
    public PagedModel<OrientadorResponse> aceitamComIdeia(
            @ParameterObject @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        return new PagedModel<>(orientadorService.listarQueAceitam(false, pageable));
    }

    @GetMapping("/compativeis")
    public PagedModel<OrientadorResponse> compativeis(
            @AuthenticationPrincipal Usuario logado,
            @ParameterObject @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        return new PagedModel<>(orientadorService.listarCompativeis(logado, pageable));
    }

    // O orientador logado altera o próprio perfil de aceitação
    @PatchMapping("/perfil-aceitacao")
    public OrientadorResponse alterarPerfilAceitacao(
            @AuthenticationPrincipal Usuario logado, @RequestParam PerfilAceitacao valor) {
        return orientadorService.alterarPerfilAceitacao(logado, valor);
    }

    @GetMapping("/{id}")
    public OrientadorResponse buscar(@PathVariable Long id) {
        return orientadorService.buscarPorId(id);
    }

    /** O próprio orientador ou um administrador. */
    @PreAuthorize("hasRole('ADMINISTRADOR') or (hasRole('ORIENTADOR') and #id == authentication.principal.id)")
    @PutMapping("/{id}")
    public OrientadorResponse atualizar(@PathVariable Long id, @Valid @RequestBody OrientadorRequest req) {
        return orientadorService.atualizar(id, req);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void inativar(@PathVariable Long id) {
        orientadorService.inativar(id);
    }

    
}
