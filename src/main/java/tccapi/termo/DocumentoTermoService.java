package tccapi.termo;

import java.io.IOException;
import java.io.UncheckedIOException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tccapi.shared.arquivos.ArquivoRemoto;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.shared.arquivos.LinkTemporario;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.EtapaTcc;
import tccapi.timeline.AcessoTimeline;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/** Documentos pedidos por um termo. Podem ser substituídos enquanto o termo não estiver ASSINADO. */
@Service
@RequiredArgsConstructor
public class DocumentoTermoService {

    private final TermoService termoService;
    private final TravaTermo trava;
    private final TermoOficialRepository termos;
    private final UsuarioRepository usuarios;
    private final ArquivosClient arquivos;
    private final ArquivosDoTermo arquivosDoTermo;
    private final AvisosTermo avisos;
    private final AcessoTimeline acesso;

    @Transactional
    public TermoResponse enviar(Usuario logado, Long termoId, Long documentoId, MultipartFile arquivo) {
        TermoOficial termo = trava.travar(termoId, logado);
        // confere antes de enviar, para não gravar no serviço de arquivos o que será recusado
        PapelSignatario papel = acesso.ehOrientador(termo.getTcc(), logado.getId())
                ? PapelSignatario.ORIENTADOR
                : PapelSignatario.ALUNO;
        TermoDocumento documento = termo.exigirEnvio(documentoId, papel);
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraNegocioException("Envie o arquivo.");
        }
        String anterior = documento.getArquivoId();

        ArquivoRemoto novo = arquivos.enviarDoTcc(
                ler(arquivo),
                arquivo.getOriginalFilename(),
                termo.getTcc().getEtapa() == EtapaTcc.Tcc1 ? "tcc1" : "tcc2",
                logado.getId(),
                termo.getTcc().getId());
        arquivosDoTermo.apagarSeNaoConfirmar(novo.id());

        termo.enviarDocumento(documentoId, usuarios.getReferenceById(logado.getId()), papel, novo.id());
        termos.flush();
        if (anterior != null) {
            arquivosDoTermo.apagarSeConfirmar(anterior);
        }
        if (termo.getStatus() == StatusTermo.ASSINADO) {
            avisos.aoAvancar(termo);
        }
        return TermoResponse.de(termo);
    }

    /** O arquivo que alguém do TCC enviou. */
    @Transactional(readOnly = true)
    public LinkTemporario linkEnviado(Usuario logado, Long termoId, Long documentoId) {
        TermoOficial termo = termoService.buscarParaLeitura(logado, termoId);
        TermoDocumento documento = documento(termo, documentoId);
        if (documento.getArquivoId() == null) {
            throw new RecursoNaoEncontradoException("Este documento ainda não foi enviado.");
        }
        return arquivos.linkTemporarioDoTcc(
                documento.getArquivoId(), termo.getTcc().getId());
    }

    /** O arquivo em branco que o administrador disponibilizou para preencher. */
    @Transactional(readOnly = true)
    public LinkTemporario linkParaPreencher(Usuario logado, Long termoId, Long documentoId) {
        TermoDocumento documento = documento(termoService.buscarParaLeitura(logado, termoId), documentoId);
        if (documento.getArquivoModeloId() == null) {
            throw new RecursoNaoEncontradoException("Este documento não tem arquivo para preencher.");
        }
        return arquivos.linkTemporario(documento.getArquivoModeloId());
    }

    private static TermoDocumento documento(TermoOficial termo, Long documentoId) {
        return termo.getDocumentos().stream()
                .filter(d -> d.getId().equals(documentoId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Documento não encontrado neste termo."));
    }

    private static byte[] ler(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
