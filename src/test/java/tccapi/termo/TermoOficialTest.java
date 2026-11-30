package tccapi.termo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import tccapi.shared.exception.RegraNegocioException;
import tccapi.tcc.ModalidadeTcc;
import tccapi.tcc.Tcc;
import tccapi.usuario.Usuario;

class TermoOficialTest {

    private final Usuario ana = usuario(1L);
    private final Usuario bruno = usuario(2L);
    private final Usuario orientador = usuario(3L);

    private static Usuario usuario(Long id) {
        Usuario u = mock(Usuario.class);
        when(u.getId()).thenReturn(id);
        return u;
    }

    private ModeloTermo modelo() {
        return new ModeloTermo(TipoTermo.COMPROMETIMENTO, ModalidadeTcc.DUPLA, "Dupla", "arq-modelo", "hash0", ana);
    }

    private TermoOficial termo(ModeloTermo modelo) {
        return new TermoOficial(mock(Tcc.class), ana, TipoTermo.COMPROMETIMENTO, ModalidadeTcc.DUPLA, modelo);
    }

    private TermoOficial liberado() {
        TermoOficial termo = termo(modelo());
        termo.liberarParaAssinatura(List.of(ana, bruno), orientador);
        return termo;
    }

    private void assinar(TermoOficial termo, Usuario quem, int versao) {
        termo.assinar(quem.getId(), "arq" + versao, "hash" + versao, "127.0.0.1", "cod" + versao);
    }

    @Test
    void nasceAguardandoOrientadorSemFilaDeAssinatura() {
        TermoOficial termo = termo(modelo());

        assertEquals(StatusTermo.AGUARDANDO_ORIENTADOR, termo.getStatus());
        assertTrue(termo.getAssinaturas().isEmpty());
        assertThrows(RegraNegocioException.class, () -> termo.exigirVez(1L));
    }

    @Test
    void alunosAssinamAntesDoOrientadorSobreOMesmoArquivo() {
        TermoOficial termo = liberado();

        assertThrows(AccessDeniedException.class, () -> assinar(termo, orientador, 1));
        assertThrows(AccessDeniedException.class, () -> assinar(termo, bruno, 1));
        assinar(termo, ana, 1);
        assertThrows(AccessDeniedException.class, () -> assinar(termo, ana, 2));
        assinar(termo, bruno, 2);
        assertEquals(StatusTermo.PENDENTE_ASSINATURA, termo.getStatus());
        assinar(termo, orientador, 3);

        assertEquals(StatusTermo.ASSINADO, termo.getStatus());
        assertEquals("arq-modelo", termo.getArquivoEnviado());
        assertEquals("arq3", termo.getArquivoAssinado());
        assertEquals("hash1", termo.getAssinaturas().get(1).getSha256Antes());
        assertEquals("hash2", termo.getAssinaturas().get(1).getSha256Depois());
    }

    @Test
    void semModeloNinguemAssinaAteUmSerDefinido() {
        TermoOficial termo = termo(null);
        termo.liberarParaAssinatura(List.of(ana), orientador);

        assertThrows(RegraNegocioException.class, () -> assinar(termo, ana, 1));
        termo.definirModelo(modelo());
        assinar(termo, ana, 1);

        assertEquals("hash0", termo.getAssinaturas().get(0).getSha256Antes());
    }

    @Test
    void documentoObrigatorioSeguraOStatusAssinado() {
        ModeloTermo modelo = modelo();
        modelo.adicionarDocumento("RG", null, PapelSignatario.ALUNO, true, null);
        modelo.adicionarDocumento("Extra", null, PapelSignatario.ALUNO, false, null);
        TermoOficial termo = termo(modelo);
        termo.liberarParaAssinatura(List.of(ana), orientador);

        assinar(termo, ana, 1);
        assinar(termo, orientador, 2);

        assertEquals(StatusTermo.PENDENTE_ASSINATURA, termo.getStatus());
        assertTrue(termo.proximaAssinatura().isEmpty());
        assertTrue(termo.getDocumentos().get(0).estaFaltando());
        assertFalse(termo.getDocumentos().get(1).estaFaltando());
    }

    @Test
    void recusaExigeMotivoEReaberturaZeraAsAssinaturas() {
        TermoOficial termo = liberado();
        assinar(termo, ana, 1);

        assertThrows(RegraNegocioException.class, () -> termo.recusar(2L, "  ", "ip"));
        termo.recusar(2L, "Nome errado", "ip");

        assertEquals(StatusTermo.RECUSADO, termo.getStatus());
        assertEquals("Nome errado", termo.getMotivoEncerramento());
        assertThrows(RegraNegocioException.class, () -> assinar(termo, orientador, 2));

        TermoOficial novo = termo.reabrir(orientador, ModalidadeTcc.DUPLA, modelo());

        assertEquals(termo, novo.getTermoAnterior());
        assertEquals(StatusTermo.AGUARDANDO_ORIENTADOR, novo.getStatus());
        assertTrue(novo.getAssinaturas().isEmpty());
        assertNull(novo.getArquivoAssinado());
    }

    @Test
    void termoAssinadoPodeSerCanceladoMasNaoDuasVezes() {
        TermoOficial termo = liberado();
        assinar(termo, ana, 1);
        assinar(termo, bruno, 2);
        assinar(termo, orientador, 3);

        termo.cancelar("Um aluno saiu do TCC");

        assertEquals(StatusTermo.CANCELADO, termo.getStatus());
        assertEquals("arq3", termo.getArquivoAssinado());
        assertThrows(RegraNegocioException.class, () -> termo.cancelar("de novo"));
        assertThrows(RegraNegocioException.class, () -> termo.reabrir(ana, ModalidadeTcc.DUPLA, null));
    }

    @Test
    void quintaSenhaErradaBloqueiaPorQuinzeMinutos() {
        TentativaSenha tentativa = new TentativaSenha(1L);
        LocalDateTime agora = LocalDateTime.now();

        for (int i = 0; i < 4; i++) {
            tentativa.registrarFalha(agora);
        }
        assertFalse(tentativa.estaBloqueado(agora));
        tentativa.registrarFalha(agora);

        assertTrue(tentativa.estaBloqueado(agora.plusMinutes(14)));
        assertFalse(tentativa.estaBloqueado(agora.plusMinutes(15)));
    }
}
