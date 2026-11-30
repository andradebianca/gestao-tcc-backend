package tccapi.termo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;

/**
 * Escreve as assinaturas numa página própria no fim do PDF, para nunca cobrir o texto do termo. A primeira
 * assinatura cria a página; as seguintes escrevem nela, cada uma no espaço da sua ordem.
 *
 * <p>É um registro visual de assinatura eletrônica, não uma assinatura digital com certificado.
 */
final class CarimboPdf {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm:ss (O)");
    private static final float MARGEM = 56;
    private static final float TOPO = PDRectangle.A4.getHeight() - MARGEM;
    private static final float ALTURA_BLOCO = 86;
    private static final int MAXIMO_NOME = 70;

    private CarimboPdf() {}

    static byte[] carimbar(
            byte[] original,
            boolean primeira,
            int ordem,
            String nome,
            PapelSignatario papel,
            ZonedDateTime quando,
            String codigo) {
        try (PDDocument pdf = Loader.loadPDF(original);
                ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            if (primeira) {
                pdf.addPage(new PDPage(PDRectangle.A4));
            }
            PDPage pagina = pdf.getPage(pdf.getNumberOfPages() - 1);
            PDFont normal = new PDType1Font(FontName.HELVETICA);
            PDFont negrito = new PDType1Font(FontName.HELVETICA_BOLD);

            try (PDPageContentStream conteudo =
                    new PDPageContentStream(pdf, pagina, PDPageContentStream.AppendMode.APPEND, true, true)) {
                if (primeira) {
                    escrever(conteudo, negrito, 14, TOPO, "Registro de assinaturas eletrônicas");
                }
                float y = TOPO - 40 - (ordem - 1) * ALTURA_BLOCO;
                String exibido = nome.length() > MAXIMO_NOME ? nome.substring(0, MAXIMO_NOME) + "..." : nome;
                escrever(conteudo, negrito, 11, y, ordem + ". " + legivel(negrito, exibido));
                escrever(
                        conteudo,
                        normal,
                        10,
                        y - 16,
                        "Papel: " + (papel == PapelSignatario.ALUNO ? "Aluno(a)" : "Orientador(a)"));
                escrever(conteudo, normal, 10, y - 30, "Assinado em " + DATA.format(quando));
                escrever(conteudo, normal, 10, y - 44, "Código de verificação: " + codigo);
            }
            pdf.save(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void escrever(PDPageContentStream conteudo, PDFont fonte, float tamanho, float y, String texto)
            throws IOException {
        conteudo.beginText();
        conteudo.setFont(fonte, tamanho);
        conteudo.newLineAtOffset(MARGEM, y);
        conteudo.showText(texto);
        conteudo.endText();
    }

    /** A fonte padrão do PDF não tem todos os caracteres; o que faltar vira "?" em vez de impedir a assinatura. */
    private static String legivel(PDFont fonte, String texto) {
        StringBuilder resultado = new StringBuilder();
        texto.codePoints().forEach(c -> {
            String letra = Character.toString(c);
            try {
                fonte.encode(letra);
                resultado.append(letra);
            } catch (IOException | IllegalArgumentException e) {
                resultado.append('?');
            }
        });
        return resultado.toString();
    }
}
