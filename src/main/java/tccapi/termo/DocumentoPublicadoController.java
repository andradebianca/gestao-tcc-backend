package tccapi.termo;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tccapi.shared.arquivos.LinkTemporario;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/termos/documentos")
@RequiredArgsConstructor
public class DocumentoPublicadoController {

    private final DocumentoPublicadoService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentoPublicadoResponse> publicar(
            @AuthenticationPrincipal Usuario logado,
            @RequestParam("nome") String nome,
            @RequestParam(value = "instrucoes", required = false) String instrucoes,
            @RequestParam("finalidade") FinalidadeDocumento finalidade,
            @RequestParam(value = "responsavel", required = false) PapelSignatario responsavel,
            @RequestParam("dataValidade") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataValidade,
            @RequestPart("arquivo") MultipartFile arquivo,
            @RequestPart(value = "arquivoDupla", required = false) MultipartFile arquivoDupla) {
        DocumentoPublicadoResponse response = service.publicar(
                logado, nome, instrucoes, finalidade, responsavel, dataValidade, arquivo, arquivoDupla);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public List<DocumentoPublicadoResponse> listar(@AuthenticationPrincipal Usuario logado) {
        return service.listar(logado);
    }

    @GetMapping("/{id}")
    public DocumentoPublicadoResponse buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.buscarPorId(logado, id);
    }

    @GetMapping("/{id}/termos")
    public List<TermoResponse> termos(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.termosDe(logado, id);
    }

    @PutMapping("/{id}/validade")
    public DocumentoPublicadoResponse alterarValidade(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody AlterarValidadeRequest request) {
        return service.alterarValidade(logado, id, request.dataValidade());
    }

    @PostMapping("/{id}/retirar")
    public DocumentoPublicadoResponse retirar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.retirar(logado, id);
    }

    @GetMapping("/{id}/arquivo")
    public LinkTemporario arquivo(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean dupla) {
        return service.link(logado, id, dupla);
    }
}
