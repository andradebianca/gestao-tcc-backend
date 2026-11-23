package tccapi.timeline;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tccapi.tcc.Tcc;
import tccapi.usuario.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class AlteracaoService {

    private final TimelineRepository repository;
    private final UsuarioRepository usuarios;

    /** Exige a transação de quem chama: a mudança e o histórico são salvos juntos ou nenhum dos dois. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(
            Tcc tcc, Long autorId, EntidadeAlterada entidade, Long entidadeId, AcaoAlteracao acao, String descricao) {
        repository.save(
                new Alteracao(tcc, usuarios.getReferenceById(autorId), entidade, entidadeId, acao, descricao));
    }
}
