package tccapi.termo;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.web.multipart.MultipartFile;
import tccapi.shared.exception.RegraNegocioException;

/** Leitura e conferência dos arquivos que o administrador envia. */
final class LeituraArquivo {

    private LeituraArquivo() {}

    static byte[] ler(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraNegocioException("Envie o arquivo.");
        }
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Recusa já no envio o que falharia na hora de carimbar a assinatura. */
    static void exigirPdfQuePodeSerAssinado(byte[] conteudo) {
        try (PDDocument pdf = Loader.loadPDF(conteudo)) {
            if (pdf.isEncrypted() || pdf.getNumberOfPages() == 0) {
                throw new RegraNegocioException("O arquivo deve ser um PDF sem senha e com pelo menos uma página.");
            }
        } catch (IOException e) {
            throw new RegraNegocioException("O arquivo deve ser um PDF válido e sem senha.");
        }
    }
}
