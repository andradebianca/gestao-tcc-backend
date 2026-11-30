package tccapi.orientador;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import tccapi.aluno.Aluno;
import tccapi.shared.exception.AcessoNegadoException;
import tccapi.tcc.TccAlunoRepository;
import tccapi.usuario.TipoPerfil;

@ExtendWith(MockitoExtension.class)
class OrientadorServiceTest {

    private static final List<PerfilAceitacao> SEM_IDEIA = List.of(PerfilAceitacao.SEM_IDEIA, PerfilAceitacao.AMBOS);
    private static final List<PerfilAceitacao> COM_IDEIA = List.of(PerfilAceitacao.COM_IDEIA, PerfilAceitacao.AMBOS);

    @Mock
    private OrientadorRepository orientadorRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TccAlunoRepository tccAlunoRepository;

    @InjectMocks
    private OrientadorService service;

    private final Pageable pagina = Pageable.ofSize(20);

    private Aluno aluno() {
        Aluno aluno = new Aluno("x", "Ana", "ana@teste", null, 1, null, null);
        aluno.setPerfil(TipoPerfil.ALUNO);
        return aluno;
    }

    private void esperar(List<PerfilAceitacao> perfis) {
        when(orientadorRepository.buscarPorPerfil(perfis, pagina)).thenReturn(Page.empty());
    }

    @Test
    void filtraQuemAceitaAlunoSemIdeia() {
        esperar(SEM_IDEIA);

        service.listarQueAceitam(true, pagina);

        verify(orientadorRepository).buscarPorPerfil(SEM_IDEIA, pagina);
    }

    @Test
    void filtraQuemAceitaAlunoComIdeia() {
        esperar(COM_IDEIA);

        service.listarQueAceitam(false, pagina);

        verify(orientadorRepository).buscarPorPerfil(COM_IDEIA, pagina);
    }

    @Test
    void compativeisSeguemASituacaoDoAluno() {
        when(tccAlunoRepository.alunoSemIdeia(null)).thenReturn(false);
        esperar(COM_IDEIA);

        service.listarCompativeis(aluno(), pagina);

        verify(orientadorRepository).buscarPorPerfil(COM_IDEIA, pagina);
    }

    @Test
    void compativeisSoParaAluno() {
        assertThrows(AcessoNegadoException.class, () -> service.listarCompativeis(null, pagina));
    }

    @Test
    void perfilPadraoEhAmbosENuloNaoApaga() {
        Orientador orientador = new Orientador(List.of(), null, null, true, null);
        assertEquals(PerfilAceitacao.AMBOS, orientador.getPerfilAceito());

        orientador.setPerfilAceito(PerfilAceitacao.SEM_IDEIA);
        orientador.setPerfilAceito(null);

        assertEquals(PerfilAceitacao.SEM_IDEIA, orientador.getPerfilAceito());
    }
}
