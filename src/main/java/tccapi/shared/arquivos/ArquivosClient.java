package tccapi.shared.arquivos;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;

/**
 * Cliente da API de arquivos (serviço {@code arquivos}). Ela não confere permissão: quem chama este cliente tem de
 * validar antes se o usuário pode ver aquele arquivo.
 */
@Component
public class ArquivosClient {

    private static final Pattern MENSAGEM = Pattern.compile("\"erro\"\\s*:\\s*\"([^\"]*)\"");

    private final RestClient http;

    public ArquivosClient(
            @Value("${arquivos.url:http://localhost:8090}") String url, @Value("${arquivos.api-key:}") String chave) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder()
                .baseUrl(url)
                .requestFactory(fabrica)
                .defaultHeader("X-API-Key", chave)
                .build();
    }

    /** Modelo de termo (ou arquivo de documento pedido): não pertence a nenhum TCC. */
    public ArquivoRemoto enviarModelo(byte[] conteudo, String nome, Long usuarioId) {
        MultiValueMap<String, Object> form = formulario(conteudo, nome, usuarioId);
        form.add("categoria", "modelo");
        return enviar(form);
    }

    /** Documento de um TCC. {@code categoria} é tcc1 ou tcc2. */
    public ArquivoRemoto enviarDoTcc(byte[] conteudo, String nome, String categoria, Long usuarioId, Long tccId) {
        MultiValueMap<String, Object> form = formulario(conteudo, nome, usuarioId);
        form.add("categoria", categoria);
        form.add("tccId", tccId.toString());
        return enviar(form);
    }

    public ArquivoRemoto info(String id) {
        return chamar(() -> http.get().uri("/arquivos/{id}/info", id).retrieve().body(ArquivoRemoto.class));
    }

    public byte[] baixar(String id) {
        return chamar(() -> http.get().uri("/arquivos/{id}", id).retrieve().body(byte[].class));
    }

    /** Passando o tccId, o serviço recusa se o arquivo for de outro TCC. */
    public LinkTemporario linkTemporarioDoTcc(String id, Long tccId) {
        return chamar(() -> http.get()
                .uri("/arquivos/{id}/url-assinada?tccId={tccId}", id, tccId)
                .retrieve()
                .body(LinkTemporario.class));
    }

    public LinkTemporario linkTemporario(String id) {
        return chamar(() ->
                http.get().uri("/arquivos/{id}/url-assinada", id).retrieve().body(LinkTemporario.class));
    }

    public void apagar(String id) {
        chamar(() -> http.delete().uri("/arquivos/{id}", id).retrieve().toBodilessEntity());
    }

    private ArquivoRemoto enviar(MultiValueMap<String, Object> form) {
        return chamar(() -> http.post()
                .uri("/arquivos")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .body(ArquivoRemoto.class));
    }

    private static MultiValueMap<String, Object> formulario(byte[] conteudo, String nome, Long usuarioId) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(conteudo) {
            @Override
            public String getFilename() {
                return nome;
            }
        });
        form.add("usuarioId", usuarioId.toString());
        return form;
    }

    private interface Chamada<T> {
        T executar();
    }

    private static <T> T chamar(Chamada<T> chamada) {
        try {
            return chamada.executar();
        } catch (HttpClientErrorException.NotFound e) {
            throw new RecursoNaoEncontradoException("Arquivo não encontrado.");
        } catch (HttpClientErrorException e) {
            int status = e.getStatusCode().value();
            if (status == 400 || status == 413) { // problema no arquivo, que quem enviou pode corrigir
                Matcher m = MENSAGEM.matcher(e.getResponseBodyAsString());
                throw new RegraNegocioException(m.find() ? m.group(1) : "Arquivo recusado.");
            }
            throw new ArquivosIndisponivelException("Serviço de arquivos indisponível. Tente novamente.", e);
        } catch (RestClientException e) {
            throw new ArquivosIndisponivelException("Serviço de arquivos indisponível. Tente novamente.", e);
        }
    }
}
