package tccapi.termo;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tccapi.shared.arquivos.ArquivoRemoto;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

@Service
@RequiredArgsConstructor
public class AssinaturaTermoService {

    private static final Logger log = LoggerFactory.getLogger(AssinaturaTermoService.class);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final SecureRandom SORTEIO = new SecureRandom();
    private static final int TAMANHO_IP = 45;

    private final TermoOficialRepository termos;
    private final TravaTermo trava;
    private final ConferenciaSenha conferenciaSenha;
    private final ArquivosClient arquivos;
    private final ArquivosDoTermo arquivosDoTermo;
    private final AvisosTermo avisos;
    private final TransactionTemplate transacao;

    /** Sem @Transactional de propósito: a conferência da senha é confirmada à parte. */
    public TermoResponse assinar(Usuario logado, Long termoId, boolean concordo, String senha, String ip) {
        if (!concordo) {
            throw new RegraNegocioException("É preciso confirmar que você leu e concorda com o termo.");
        }
        conferenciaSenha.conferir(logado, senha);
        return transacao.execute(status -> carimbarEGravar(logado, termoId, ip));
    }

    private TermoResponse carimbarEGravar(Usuario logado, Long termoId, String ip) {
        TermoOficial termo = trava.travar(termoId, logado);
        Tcc tcc = termo.getTcc();
        Long tccId = tcc.getId();
        TermoAssinatura vez = termo.exigirVez(logado.getId());

        byte[] atual = baixarConferido(termo);
        String codigo = novoCodigo();
        byte[] carimbado = CarimboPdf.carimbar(
                atual,
                termo.getArquivoAssinado() == null,
                vez.getOrdem(),
                vez.getSignatario().getNome(),
                vez.getPapel(),
                ZonedDateTime.now(FUSO),
                codigo);

        ArquivoRemoto novo = arquivos.enviarDoTcc(
                carimbado,
                "termo-" + termo.getId() + "-assinatura-" + vez.getOrdem() + ".pdf",
                tcc.getEtapa() == EtapaTcc.Tcc1 ? "tcc1" : "tcc2",
                logado.getId(),
                tccId);
        arquivosDoTermo.apagarSeNaoConfirmar(novo.id());
        String sha256 = sha256(carimbado);
        if (!sha256.equals(novo.sha256())) {
            throw new RegraNegocioException("O arquivo chegou diferente ao serviço de arquivos. Tente novamente.");
        }

        String origem = ip == null || ip.length() <= TAMANHO_IP ? ip : ip.substring(0, TAMANHO_IP);
        termo.assinar(logado.getId(), novo.id(), sha256, origem, codigo);
        termos.flush();
        avisos.aoAvancar(termo);
        return TermoResponse.de(termo);
    }

    /** Baixa a versão atual e só a devolve se for deste TCC e idêntica à que foi registrada. */
    private byte[] baixarConferido(TermoOficial termo) {
        boolean original = termo.getArquivoAssinado() == null;
        String id = original ? termo.getArquivoEnviado() : termo.getArquivoAssinado();
        // o original é o do modelo (sem TCC); as versões assinadas têm de ser deste TCC
        Long esperado = original ? null : termo.getTcc().getId();
        ArquivoRemoto info = arquivos.info(id);
        byte[] conteudo = arquivos.baixar(id);
        if (!java.util.Objects.equals(info.tccId(), esperado)
                || !sha256(conteudo).equals(termo.getSha256Atual())) {
            log.error("Arquivo do termo {} não confere com o registro: arquivo={}", termo.getId(), id);
            throw new RegraNegocioException(
                    "O arquivo deste termo não confere com o registrado. A assinatura foi bloqueada.");
        }
        return conteudo;
    }

    private static String novoCodigo() {
        byte[] bytes = new byte[8];
        SORTEIO.nextBytes(bytes);
        String hex = HexFormat.of().withUpperCase().formatHex(bytes);
        return String.join("-", hex.substring(0, 4), hex.substring(4, 8), hex.substring(8, 12), hex.substring(12, 16));
    }

    private static String sha256(byte[] conteudo) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
