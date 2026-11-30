package tccapi.termo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tccapi.shared.arquivos.ArquivoRemoto;
import tccapi.shared.arquivos.ArquivosClient;
import tccapi.shared.arquivos.LinkTemporario;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/**
 * Modelos de termo. Tudo aqui é só do administrador (o coordenador).
 *
 * <p>Fluxo: criar (nasce inativo) → acrescentar os documentos pedidos → ativar.
 */
@Service
@RequiredArgsConstructor
public class ModeloTermoService {

    private static final List<StatusTermo> EM_ABERTO =
            List.of(StatusTermo.AGUARDANDO_ORIENTADOR, StatusTermo.PENDENTE_ASSINATURA);

    private final ModeloTermoRepository modelos;
    private final TermoOficialRepository termos;
    private final UsuarioRepository usuarios;
    private final ArquivosClient arquivos;
    private final ArquivosDoTermo arquivosDoTermo;
    private final AvisosTermo avisos;

    @Transactional
    public ModeloTermoResponse criar(
            Usuario logado, MultipartFile arquivo, TipoTermo tipo, ModalidadeTcc modalidade, String nome) {
        AcessoTermo.exigirAdmin(logado);
        if (tipo != TipoTermo.COMPROMETIMENTO) {
            throw new RegraNegocioException(
                    "Modelo é só do termo de compromisso. Para outros documentos, use POST /termos/documentos.");
        }
        String nomeModelo = exigirTexto(nome, "Informe o nome do modelo.", 255);
        byte[] conteudo = LeituraArquivo.ler(arquivo);
        LeituraArquivo.exigirPdfQuePodeSerAssinado(conteudo);

        ArquivoRemoto remoto = enviar(conteudo, arquivo.getOriginalFilename(), logado);
        ModeloTermo modelo = new ModeloTermo(
                tipo, modalidade, nomeModelo, remoto.id(), remoto.sha256(), usuarios.getReferenceById(logado.getId()));
        return ModeloTermoResponse.de(modelos.save(modelo));
    }

    @Transactional
    public ModeloTermoResponse adicionarDocumento(
            Usuario logado,
            Long modeloId,
            String nome,
            String instrucoes,
            PapelSignatario responsavel,
            boolean obrigatorio,
            MultipartFile arquivo) {
        AcessoTermo.exigirAdmin(logado);
        ModeloTermo modelo = buscar(modeloId);
        String nomeDocumento = exigirTexto(nome, "Informe o nome do documento.", 255);
        if (instrucoes != null && instrucoes.length() > 500) {
            throw new RegraNegocioException("As instruções devem ter no máximo 500 caracteres.");
        }
        String arquivoId = arquivo == null || arquivo.isEmpty()
                ? null
                : enviar(LeituraArquivo.ler(arquivo), arquivo.getOriginalFilename(), logado)
                        .id();

        modelo.adicionarDocumento(nomeDocumento, instrucoes, responsavel, obrigatorio, arquivoId);
        modelos.flush(); // para o documento novo já sair com id
        return ModeloTermoResponse.de(modelo);
    }

    /** O arquivo não é apagado: termos já gerados guardam uma cópia que aponta para ele. */
    @Transactional
    public ModeloTermoResponse removerDocumento(Usuario logado, Long modeloId, Long documentoId) {
        AcessoTermo.exigirAdmin(logado);
        ModeloTermo modelo = buscar(modeloId);
        if (!modelo.getDocumentos().removeIf(d -> d.getId().equals(documentoId))) {
            throw new RecursoNaoEncontradoException("Documento não encontrado neste modelo.");
        }
        return ModeloTermoResponse.de(modelo);
    }

    /** Substitui o modelo ativo e preenche os termos que esperavam um. */
    @Transactional
    public ModeloTermoResponse ativar(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        ModeloTermo modelo = buscar(id);
        modelos.findAllByTipoTermoAndModalidadeAndAtivoTrue(modelo.getTipoTermo(), modelo.getModalidade())
                .forEach(ModeloTermo::desativar);
        modelo.ativar();
        termos.findByModeloIsNullAndPublicacaoIsNullAndTipoTermoAndModalidadeAndStatusIn(
                        modelo.getTipoTermo(), modelo.getModalidade(), EM_ABERTO)
                .forEach(t -> {
                    t.definirModelo(modelo);
                    avisos.avisarVez(t);
                });
        return ModeloTermoResponse.de(modelo);
    }

    @Transactional
    public ModeloTermoResponse desativar(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        ModeloTermo modelo = buscar(id);
        modelo.desativar();
        return ModeloTermoResponse.de(modelo);
    }

    @Transactional(readOnly = true)
    public List<ModeloTermoResponse> listar(Usuario logado) {
        AcessoTermo.exigirAdmin(logado);
        return modelos.findAllByOrderByCriadoEmDesc().stream()
                .map(ModeloTermoResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public ModeloTermoResponse buscarPorId(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        return ModeloTermoResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public LinkTemporario linkDoModelo(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        return arquivos.linkTemporario(buscar(id).getArquivoId());
    }

    @Transactional(readOnly = true)
    public LinkTemporario linkDoDocumento(Usuario logado, Long modeloId, Long documentoId) {
        AcessoTermo.exigirAdmin(logado);
        String arquivoId = buscar(modeloId).getDocumentos().stream()
                .filter(d -> d.getId().equals(documentoId) && d.getArquivoId() != null)
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Documento sem arquivo neste modelo."))
                .getArquivoId();
        return arquivos.linkTemporario(arquivoId);
    }

    private ModeloTermo buscar(Long id) {
        return modelos.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Modelo não encontrado."));
    }

    /** Envia para a API de arquivos e apaga de volta se a transação não for confirmada. */
    private ArquivoRemoto enviar(byte[] conteudo, String nome, Usuario logado) {
        ArquivoRemoto remoto = arquivos.enviarModelo(conteudo, nome, logado.getId());
        arquivosDoTermo.apagarSeNaoConfirmar(remoto.id());
        return remoto;
    }

    private static String exigirTexto(String texto, String mensagem, int maximo) {
        if (texto == null || texto.isBlank() || texto.strip().length() > maximo) {
            throw new RegraNegocioException(mensagem);
        }
        return texto.strip();
    }
}
