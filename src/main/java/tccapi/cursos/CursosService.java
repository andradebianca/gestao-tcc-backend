package tccapi.cursos;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tccapi.shared.exception.RecursoDuplicadoException;
import tccapi.shared.exception.RecursoNaoEncontradoException;

@Service
@RequiredArgsConstructor
public class CursosService {

    private final CursosRepository cursosRepository;

    public CursosResponse cadastrarCurso(CursosRequest request) {

        if (cursosRepository.existsByNome(request.nome())) {
            throw new RecursoDuplicadoException("Curso já cadastrado.");
        }

        Cursos curso = new Cursos(request.nome());
        curso = cursosRepository.save(curso);
        return new CursosResponse(curso.getId(), curso.getNome());
    }

    public List<CursosResponse> listarCursos() {
        return cursosRepository.findAll().stream()
                .map(u -> new CursosResponse(u.getId(), u.getNome()))
                .toList();
    }

    public CursosResponse atualizar(Long id, CursosRequest request) {
        Cursos curso = cursosRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Curso não encontrado com o ID: " + id));

        curso.setNome(request.nome());

        Cursos cursoAtualizado = cursosRepository.save(curso);

        return new CursosResponse(cursoAtualizado.getId(), cursoAtualizado.getNome());
    }

    public void deletarCurso(Long id) {
        if (!cursosRepository.existsById(id)) {
            throw new RecursoNaoEncontradoException("Curso não encontrado com o ID" + id);
        }

        cursosRepository.deleteById(id);
    }
}
