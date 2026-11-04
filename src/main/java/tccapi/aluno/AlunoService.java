package tccapi.aluno;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tccapi.cursos.Cursos;
import tccapi.cursos.CursosRepository;
import tccapi.shared.exception.AcessoNegadoException;
import tccapi.shared.exception.RecursoDuplicadoException;
import tccapi.shared.exception.RecursoNaoEncontradoException;
import tccapi.usuario.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class AlunoService {

    private final AlunoRepository alunoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CursosRepository cursosRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public AlunoResponse cadastrar(AlunoRequest request) {

        // o e-mail é único entre todos os usuários, não só entre os alunos
        if (usuarioRepository.existsByEmail(request.email())) {
            throw new RecursoDuplicadoException("E-mail já cadastrado.");
        }

        if (alunoRepository.existsByMatricula(request.matricula())) {
            throw new RecursoDuplicadoException("Matrícula já cadastrada.");
        }

        Cursos curso = cursosRepository
                .findById(request.cursoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Curso não encontrado."));

        String senhaCodificada = passwordEncoder.encode(request.senha());

        Aluno aluno = new Aluno(
                senhaCodificada,
                request.nome(),
                request.email(),
                request.img(),
                request.matricula(),
                curso,
                request.contato());

        alunoRepository.save(aluno);

        return converterParaResponse(aluno);
    }

    @Transactional(readOnly = true)
    public List<AlunoResponse> listarTodos() {

        return alunoRepository.findAll().stream()
                .map(this::converterParaResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AlunoResponse buscarPorId(Long id) {

        return converterParaResponse(buscarEntidade(id));
    }

    @Transactional
    public AlunoResponse atualizar(Long logadoId, Long id, AlunoUpdateRequest request) {

        if (logadoId == null || !logadoId.equals(id)) {
            throw new AcessoNegadoException("Você só pode editar o seu próprio perfil.");
        }

        Aluno aluno = buscarEntidade(id);

        if (!aluno.getEmail().equals(request.email()) && usuarioRepository.existsByEmail(request.email())) {
            throw new RecursoDuplicadoException("E-mail já cadastrado.");
        }

        Cursos curso = cursosRepository
                .findById(request.cursoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Curso não encontrado."));

        aluno.setNome(request.nome());
        aluno.setEmail(request.email());
        aluno.setImg(request.img());
        aluno.setCurso(curso);
        aluno.setContato(request.contato());

        return converterParaResponse(alunoRepository.save(aluno));
    }

    private Aluno buscarEntidade(Long id) {

        return alunoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
    }

    private AlunoResponse converterParaResponse(Aluno aluno) {

        return new AlunoResponse(
                aluno.getId(),
                aluno.getNome(),
                aluno.getMatricula(),
                aluno.getCurso().getNome(),
                aluno.getEmail(),
                aluno.getContato(),
                aluno.getImg(),
                aluno.getStatus());
    }
}
