package tccapi.shared.arquivos;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;

/** Só roda contra uma instância de teste da API de arquivos (nunca a de produção). */
@EnabledIfEnvironmentVariable(named = "ARQUIVOS_TESTE_URL", matches = ".+")
class ArquivosClientTest {

    private final ArquivosClient client =
            new ArquivosClient(System.getenv("ARQUIVOS_TESTE_URL"), System.getenv("ARQUIVOS_TESTE_KEY"));

    @Test
    void enviaBaixaAssinaLinkEApaga() throws Exception {
        byte[] conteudo = "%PDF-1.4 teste".getBytes();

        ArquivoRemoto arquivo = client.enviarModelo(conteudo, "Termo de Compromisso.pdf", 1L);

        assertEquals(
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo)), arquivo.sha256());
        assertArrayEquals(conteudo, client.baixar(arquivo.id()));
        assertNotNull(client.linkTemporario(arquivo.id()).urlTemporaria());
        assertNotNull(client.linkTemporario(arquivo.id()).expiraEm());
        client.apagar(arquivo.id());
        assertThrows(RecursoNaoEncontradoException.class, () -> client.baixar(arquivo.id()));
    }

    @Test
    void recusaDoServicoViraRegraDeNegocio() {
        assertThrows(RegraNegocioException.class, () -> client.enviarModelo("texto".getBytes(), "a.pdf", 1L));
    }

    @Test
    void chaveErradaViraIndisponivel() {
        ArquivosClient semChave = new ArquivosClient(System.getenv("ARQUIVOS_TESTE_URL"), "errada");

        assertThrows(
                ArquivosIndisponivelException.class, () -> semChave.baixar("00000000-0000-0000-0000-000000000000"));
    }
}
