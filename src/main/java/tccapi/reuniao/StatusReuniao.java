package tccapi.reuniao;

/**
 * Ciclo de vida da reunião.
 *
 * <ul>
 *   <li>AGENDADA: proposta por um aluno, aguardando o orientador confirmar ou recusar;
 *   <li>CONFIRMADA: aceita pelo orientador (ou criada por ele);
 *   <li>RECUSADA: o orientador recusou (motivoRecusa);
 *   <li>CANCELADA: algum membro cancelou (motivoCancelamento);
 *   <li>REALIZADA: aconteceu e possui um {@link RegistroReuniao}.
 * </ul>
 */
public enum StatusReuniao {
    AGENDADA,
    CONFIRMADA,
    RECUSADA,
    CANCELADA,
    REALIZADA;
}
