package tccapi.termo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tccapi.shared.arquivos.LinkTemporario;
import tccapi.usuario.Usuario;

@RestController
@RequestMapping("/termos")
@RequiredArgsConstructor
public class TermoController {

    private final TermoService service;
    private final AssinaturaTermoService assinatura;
    private final DocumentoTermoService documentos;
    private final ConsultaTermoService consultas;

    /** Painel do administrador: lista de todos os termos. */
    @GetMapping
    public PagedModel<TermoResponse> listar(
            @AuthenticationPrincipal Usuario logado,
            @RequestParam(required = false) StatusTermo status,
            @RequestParam(defaultValue = "false") boolean semModelo,
            @RequestParam(defaultValue = "false") boolean vencidos,
            @ParameterObject @PageableDefault(size = 20, sort = "dataEvento", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        return new PagedModel<>(consultas.listar(logado, status, semModelo, vencidos, pageable));
    }

    @GetMapping("/painel")
    public PainelTermosResponse painel(@AuthenticationPrincipal Usuario logado) {
        return consultas.painel(logado);
    }

    @GetMapping("/pendentes")
    public List<TermoResponse> esperandoPorMim(@AuthenticationPrincipal Usuario logado) {
        return consultas.esperandoPorMim(logado);
    }

    @GetMapping("/tcc/{tccId}")
    public List<TermoResponse> doTcc(@AuthenticationPrincipal Usuario logado, @PathVariable Long tccId) {
        return consultas.doTcc(logado, tccId);
    }

    @GetMapping("/{id}")
    public TermoResponse buscar(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return consultas.buscar(logado, id);
    }

    /** Gera o termo dos TCCs em andamento que ainda não têm um. Pode ser chamado mais de uma vez. */
    @PostMapping("/gerar-pendentes")
    public Map<String, Integer> gerarPendentes(@AuthenticationPrincipal Usuario logado) {
        return Map.of("gerados", service.gerarPendentes(logado));
    }

    /** Link temporário da versão atual do arquivo, para ler antes de assinar. */
    @GetMapping("/{id}/arquivo")
    public LinkTemporario arquivo(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.linkDoArquivo(logado, id);
    }

    @PostMapping("/{id}/assinar")
    public TermoResponse assinar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody AssinarTermoRequest request,
            HttpServletRequest http) {
        // com server.forward-headers-strategy=framework, vem do X-Forwarded-For quando houver
        return assinatura.assinar(logado, id, request.concordo(), request.senha(), http.getRemoteAddr());
    }

    @PostMapping("/{id}/recusar")
    public TermoResponse recusar(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @Valid @RequestBody RecusarTermoRequest request,
            HttpServletRequest http) {
        return service.recusar(logado, id, request.motivo(), http.getRemoteAddr());
    }

    /** Devolve o termo novo, que substitui o recusado informado no caminho. */
    @PostMapping("/{id}/reabrir")
    public TermoResponse reabrir(@AuthenticationPrincipal Usuario logado, @PathVariable Long id) {
        return service.reabrir(logado, id);
    }

    @PostMapping(value = "/{id}/documentos/{documentoId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TermoResponse enviarDocumento(
            @AuthenticationPrincipal Usuario logado,
            @PathVariable Long id,
            @PathVariable Long documentoId,
            @RequestPart("arquivo") MultipartFile arquivo) {
        return documentos.enviar(logado, id, documentoId, arquivo);
    }

    @GetMapping("/{id}/documentos/{documentoId}/arquivo")
    public LinkTemporario documentoEnviado(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long id, @PathVariable Long documentoId) {
        return documentos.linkEnviado(logado, id, documentoId);
    }

    @GetMapping("/{id}/documentos/{documentoId}/modelo")
    public LinkTemporario documentoParaPreencher(
            @AuthenticationPrincipal Usuario logado, @PathVariable Long id, @PathVariable Long documentoId) {
        return documentos.linkParaPreencher(logado, id, documentoId);
    }
}
