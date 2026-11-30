package tccapi.termo;

import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tccapi.shared.arquivos.LinkTemporario;
import tccapi.tcc.ModalidadeTcc;
import tccapi.usuario.Usuario;

/** Fica fora de /tccs/**, que está liberado sem login no SecurityConfig. */
@RestController
@RequestMapping("/termos/modelos")
@RequiredArgsConstructor
public class ModeloTermoController {

    private final ModeloTermoService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ModeloTermoResponse> criar(
            @AuthenticationPrincipal Usuario logado,
            @RequestPart("arquivo") MultipartFile arquivo,
            @RequestParam("tipoTermo") TipoTermo tipoTermo,
            @RequestParam("modalidade") ModalidadeTcc modalidade,
            @RequestParam("nome") String nome) {
        ModeloTermoResponse response = service.criar(logado, arquivo, tipoTermo, modalidade, nome);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public List<ModeloTermoResponse> listar(@AuthenticationPrincipal Usuario logado) {
        return service.listar(logado);
    }

    @GetMapping("/{id}")
    public ModeloTermoResponse buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.buscarPorId(logado, id);
    }

    @PostMapping("/{id}/ativar")
    public ModeloTermoResponse ativar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.ativar(logado, id);
    }

    @PostMapping("/{id}/desativar")
    public ModeloTermoResponse desativar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.desativar(logado, id);
    }

    @GetMapping("/{id}/arquivo")
    public LinkTemporario arquivo(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.linkDoModelo(logado, id);
    }

    @PostMapping(value = "/{id}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ModeloTermoResponse adicionarDocumento(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @RequestParam("nome") String nome,
            @RequestParam(value = "instrucoes", required = false) String instrucoes,
            @RequestParam("responsavel") PapelSignatario responsavel,
            @RequestParam(value = "obrigatorio", defaultValue = "true") boolean obrigatorio,
            @RequestPart(value = "arquivo", required = false) MultipartFile arquivo) {
        return service.adicionarDocumento(logado, id, nome, instrucoes, responsavel, obrigatorio, arquivo);
    }

    @DeleteMapping("/{id}/documentos/{documentoId}")
    public ModeloTermoResponse removerDocumento(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long id, @PathVariable Long documentoId) {
        return service.removerDocumento(logado, id, documentoId);
    }

    @GetMapping("/{id}/documentos/{documentoId}/arquivo")
    public LinkTemporario arquivoDoDocumento(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long id, @PathVariable Long documentoId) {
        return service.linkDoDocumento(logado, id, documentoId);
    }
}
