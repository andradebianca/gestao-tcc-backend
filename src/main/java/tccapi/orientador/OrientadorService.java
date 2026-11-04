package tccapi.orientador;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tccapi.shared.exception.AcessoNegadoException;
import tccapi.tcc.TccAlunoRepository;
import tccapi.usuario.StatusUser;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;

@Service
public class OrientadorService {

    private final OrientadorRepository orientadorRepository;
    private final PasswordEncoder passwordEncoder;
    private final TccAlunoRepository tccAlunoRepository;

    public OrientadorService(
            OrientadorRepository orientadorRepository,
            PasswordEncoder passwordEncoder,
            TccAlunoRepository tccAlunoRepository) {
        this.orientadorRepository = orientadorRepository;
        this.passwordEncoder = passwordEncoder;
        this.tccAlunoRepository = tccAlunoRepository;
    }

    @Transactional
    public OrientadorResponse criar(OrientadorRequest req) {
        if (orientadorRepository.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email já em uso");
        }

        Orientador o = new Orientador(
                req.areasAtuacao(), req.perfilAceito(), req.descricao(), req.aceitaOrientados(), req.contato());

        o.setSenha(passwordEncoder.encode(req.senha()));
        o.setStatus(StatusUser.ATIVO);
        preencherDadosUsuario(o, req);

        return OrientadorResponse.from(orientadorRepository.save(o));
    }

    @Transactional(readOnly = true)
    public List<OrientadorResponse> listar() {
        return orientadorRepository.findAll().stream()
                .map(OrientadorResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrientadorResponse buscarPorId(Long id) {
        return OrientadorResponse.from(buscarEntidade(id));
    }

    @Transactional
    public OrientadorResponse atualizar(Long id, OrientadorRequest req) {
        Orientador o = buscarEntidade(id);

        if (!o.getEmail().equals(req.email()) && orientadorRepository.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email já em uso");
        }

        // a senha é ignorada na atualização
        preencherDadosUsuario(o, req);
        o.setAreasAtuacao(req.areasAtuacao());
        o.setPerfilAceito(req.perfilAceito());
        o.setDescricao(req.descricao());
        o.setAceitaOrientados(req.aceitaOrientados());
        o.setContato(req.contato());

        return OrientadorResponse.from(orientadorRepository.save(o));
    }

    @Transactional
    public void inativar(Long id) {
        Orientador o = buscarEntidade(id);
        o.setStatus(StatusUser.INATIVO);
        orientadorRepository.save(o);
    }

    @Transactional
    public OrientadorResponse alterarPerfilAceitacao(Usuario logado, PerfilAceitacao perfil) {
        exigirPerfil(logado, TipoPerfil.ORIENTADOR, "Somente orientadores têm perfil de aceitação.");
        Orientador o = buscarEntidade(logado.getId());
        o.setPerfilAceito(perfil);
        return OrientadorResponse.from(o);
    }

    @Transactional(readOnly = true)
    public Page<OrientadorResponse> listarQueAceitam(boolean alunoSemIdeia, Pageable pageable) {
        List<PerfilAceitacao> perfis = List.of(
                alunoSemIdeia ? PerfilAceitacao.SEM_IDEIA : PerfilAceitacao.COM_IDEIA, PerfilAceitacao.AMBOS);
        return orientadorRepository.buscarPorPerfil(perfis, pageable).map(OrientadorResponse::from);
    }

    /** Pela situação do aluno logado. */
    @Transactional(readOnly = true)
    public Page<OrientadorResponse> listarCompativeis(Usuario logado, Pageable pageable) {
        exigirPerfil(logado, TipoPerfil.ALUNO, "Somente alunos têm orientadores compatíveis.");
        return listarQueAceitam(tccAlunoRepository.alunoSemIdeia(logado.getId()), pageable);
    }

    private void exigirPerfil(Usuario logado, TipoPerfil perfil, String mensagem) {
        if (logado == null || logado.getPerfil() != perfil) {
            throw new AcessoNegadoException(mensagem);
        }
    }

    // campos herdados de Usuario
    private void preencherDadosUsuario(Orientador o, OrientadorRequest req) {
        o.setNome(req.nome());
        o.setEmail(req.email());
        o.setImg(req.img());
    }

    private Orientador buscarEntidade(Long id) {
        return orientadorRepository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Orientador não encontrado"));
    }
}
