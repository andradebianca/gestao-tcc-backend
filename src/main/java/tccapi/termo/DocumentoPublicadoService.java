package tccapi.termo;

import java.time.LocalDate;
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
import tccapi.tcc.StatusTcc;
import tccapi.tcc.TccRepository;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/** Documentos que o administrador publica ao longo do TCC. Tudo aqui é só dele. */
@Service
@RequiredArgsConstructor
public class DocumentoPublicadoService {

    private static final List<StatusTermo> EM_ABERTO =
            List.of(StatusTermo.AGUARDANDO_ORIENTADOR, StatusTermo.PENDENTE_ASSINATURA);

    private final DocumentoPublicadoRepository documentos;
    private final TermoOficialRepository termos;
    private final TccRepository tccRepository;
    private final UsuarioRepository usuarios;
    private final TermoService termoService;
    private final ArquivosClient arquivos;
    private final ArquivosDoTermo arquivosDoTermo;

    /** Publica e já cria o termo em todos os TCCs em andamento. */
    @Transactional
    public DocumentoPublicadoResponse publicar(
            Usuario logado,
            String nome,
            String instrucoes,
            FinalidadeDocumento finalidade,
            PapelSignatario responsavel,
            LocalDate dataValidade,
            MultipartFile arquivo,
            MultipartFile arquivoDupla) {
        AcessoTermo.exigirAdmin(logado);
        if (nome == null || nome.isBlank() || nome.length() > 255) {
            throw new RegraNegocioException("Informe o nome do documento.");
        }
        if (instrucoes != null && instrucoes.length() > 500) {
            throw new RegraNegocioException("As instruções devem ter no máximo 500 caracteres.");
        }
        exigirDataFutura(dataValidade);
        byte[] conteudo = LeituraArquivo.ler(arquivo);
        byte[] conteudoDupla = arquivoDupla == null || arquivoDupla.isEmpty() ? null : LeituraArquivo.ler(arquivoDupla);
        if (finalidade == FinalidadeDocumento.ASSINATURA) {
            LeituraArquivo.exigirPdfQuePodeSerAssinado(conteudo);
            if (conteudoDupla != null) {
                LeituraArquivo.exigirPdfQuePodeSerAssinado(conteudoDupla);
            }
        } else if (responsavel == null) {
            throw new RegraNegocioException("Informe quem envia o documento: ALUNO ou ORIENTADOR.");
        }

        ArquivoRemoto principal = enviar(conteudo, arquivo.getOriginalFilename(), logado);
        DocumentoPublicado documento = new DocumentoPublicado(
                nome.strip(),
                instrucoes,
                finalidade,
                responsavel,
                dataValidade,
                principal.id(),
                principal.sha256(),
                usuarios.getReferenceById(logado.getId()));
        if (conteudoDupla != null) {
            ArquivoRemoto dupla = enviar(conteudoDupla, arquivoDupla.getOriginalFilename(), logado);
            documento.definirArquivoDupla(dupla.id(), dupla.sha256());
        }
        documentos.save(documento);

        for (Long tccId : termos.idsDeTccPorStatus(StatusTcc.EM_ANDAMENTO)) {
            // trava o TCC para um convite aceito ao mesmo tempo não passar no meio
            termoService.criarDeDocumento(
                    tccRepository.findByIdForUpdate(tccId).orElseThrow(), documento, logado.getId());
        }
        return resposta(documento);
    }

    @Transactional(readOnly = true)
    public List<DocumentoPublicadoResponse> listar(Usuario logado) {
        AcessoTermo.exigirAdmin(logado);
        return documentos.findAllByOrderByIdDesc().stream().map(this::resposta).toList();
    }

    @Transactional(readOnly = true)
    public DocumentoPublicadoResponse buscarPorId(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        return resposta(buscar(id));
    }

    /** Quem já assinou ou enviou este documento e o que falta. */
    @Transactional(readOnly = true)
    public List<TermoResponse> termosDe(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        buscar(id);
        return termos.findByPublicacaoIdOrderByDataEventoDesc(id).stream()
                .map(TermoResponse::de)
                .toList();
    }

    @Transactional
    public DocumentoPublicadoResponse alterarValidade(Usuario logado, Long id, LocalDate novaData) {
        AcessoTermo.exigirAdmin(logado);
        exigirDataFutura(novaData);
        DocumentoPublicado documento = buscar(id);
        documento.alterarValidade(novaData);
        return resposta(documento);
    }

    /** Cancela o que está em aberto; o que já foi assinado, enviado ou recusado fica como está. */
    @Transactional
    public DocumentoPublicadoResponse retirar(Usuario logado, Long id) {
        AcessoTermo.exigirAdmin(logado);
        DocumentoPublicado documento = buscar(id);
        documento.retirar();
        for (Long tccId : termos.idsDeTccDoDocumento(id, EM_ABERTO)) {
            // trava antes de carregar os termos, para não competir com uma assinatura em andamento
            tccRepository.findByIdForUpdate(tccId).orElseThrow();
            termos.findByTccIdAndPublicacaoIdAndStatusIn(tccId, id, EM_ABERTO)
                    .forEach(t -> t.cancelar("Documento retirado pelo administrador."));
        }
        termos.flush();
        return resposta(documento);
    }

    @Transactional(readOnly = true)
    public LinkTemporario link(Usuario logado, Long id, boolean dupla) {
        AcessoTermo.exigirAdmin(logado);
        DocumentoPublicado documento = buscar(id);
        if (dupla && documento.getArquivoDuplaId() == null) {
            throw new RecursoNaoEncontradoException("Este documento não tem arquivo próprio para dupla.");
        }
        return arquivos.linkTemporario(dupla ? documento.getArquivoDuplaId() : documento.getArquivoId());
    }

    private DocumentoPublicado buscar(Long id) {
        return documentos
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Documento não encontrado."));
    }

    private ArquivoRemoto enviar(byte[] conteudo, String nome, Usuario logado) {
        ArquivoRemoto remoto = arquivos.enviarModelo(conteudo, nome, logado.getId());
        arquivosDoTermo.apagarSeNaoConfirmar(remoto.id());
        return remoto;
    }

    private DocumentoPublicadoResponse resposta(DocumentoPublicado d) {
        return new DocumentoPublicadoResponse(
                d.getId(),
                d.getNome(),
                d.getInstrucoes(),
                d.getFinalidade(),
                d.getResponsavel(),
                d.getDataValidade(),
                d.venceu(),
                d.isRetirado(),
                d.getArquivoDuplaId() != null,
                d.getCriadoPor().getNome(),
                d.getCriadoEm(),
                termos.countByPublicacaoIdAndStatusIn(d.getId(), EM_ABERTO),
                termos.countByPublicacaoIdAndStatusIn(d.getId(), List.of(StatusTermo.ASSINADO)),
                termos.countByPublicacaoIdAndStatusIn(d.getId(), List.of(StatusTermo.RECUSADO)));
    }

    private static void exigirDataFutura(LocalDate data) {
        if (data == null || data.isBefore(DocumentoPublicado.hoje())) {
            throw new RegraNegocioException("A data de validade não pode ser anterior a hoje.");
        }
    }
}
