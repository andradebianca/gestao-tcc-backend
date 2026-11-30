package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tccapi.aluno.Aluno;
import tccapi.orientador.Orientador;
import tccapi.tcc.EtapaTcc;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;

@SpringBootTest
@Transactional
class TermoPersistenciaTest {

    @Autowired
    private EntityManager em;

    @Autowired
    private TermoOficialRepository termos;

    @Autowired
    private ModeloTermoRepository modelos;

    @Test
    void salvaERecarregaTermoComAssinaturasEDocumentos() {
        Aluno aluno = new Aluno("x", "Ana", "ana@teste", null, 123, null, null);
        em.persist(aluno);
        Orientador orientador = new Orientador(List.of(), null, null, true, null);
        orientador.setNome("Otto");
        orientador.setEmail("otto@teste");
        orientador.setSenha("x");
        em.persist(orientador);
        Tcc tcc = new Tcc("T", null, null, EtapaTcc.Tcc1, ModalidadeTcc.INDIVIDUAL, false, aluno, null);
        em.persist(tcc);

        ModeloTermo modelo =
                new ModeloTermo(TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, "Individual", "arq", "h0", aluno);
        modelo.adicionarDocumento("RG", "Frente e verso", PapelSignatario.ALUNO, true, null);
        modelo.ativar();
        modelos.save(modelo);

        TermoOficial termo = new TermoOficial(tcc, aluno, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL, modelo);
        termo.liberarParaAssinatura(List.of(aluno), orientador);
        termo.assinar(aluno.getId(), "arq1", "h1", "127.0.0.1", "cod1");
        termos.saveAndFlush(termo);
        em.clear();

        TermoOficial salvo = termos.findByIdForUpdate(termo.getId()).orElseThrow();
        TermoDocumento documento = salvo.getDocumentos().get(0);
        salvo.enviarDocumento(documento.getId(), em.find(Aluno.class, aluno.getId()), PapelSignatario.ALUNO, "doc");
        salvo.assinar(orientador.getId(), "arq2", "h2", "127.0.0.1", "cod2");
        termos.flush();

        assertEquals(StatusTermo.ASSINADO, salvo.getStatus());
        assertEquals(2, salvo.getAssinaturas().size());
        assertEquals(1, termos.findByTccIdOrderByDataEventoDesc(tcc.getId()).size());
        assertEquals(
                modelo.getId(),
                modelos.findFirstByTipoTermoAndModalidadeAndAtivoTrueOrderByIdDesc(
                                TipoTermo.COMPROMETIMENTO, ModalidadeTcc.INDIVIDUAL)
                        .orElseThrow()
                        .getId());
    }
}
