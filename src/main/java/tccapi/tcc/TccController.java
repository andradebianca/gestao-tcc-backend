package tccapi.tcc;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tccapi.solicitacao.AlunoResumoResponse;

@RestController
@RequestMapping("/tccs")
@RequiredArgsConstructor
public class TccController {

    private final TccService tccService;

    // Criar TCC (o dono é o aluno logado)
    @PreAuthorize("hasRole('ALUNO')")
    @PostMapping
    public ResponseEntity<TccResponse> criar(
            @Valid @RequestBody TccRequest request, Authentication authentication) {

        TccResponse tcc = tccService.criar(request, authentication.getName());

        return ResponseEntity.status(HttpStatus.CREATED).body(tcc);
    }

    @GetMapping
    public ResponseEntity<List<TccResponse>> listar() {
        return ResponseEntity.ok(tccService.listar());
    }

    @PreAuthorize("hasRole('ALUNO')")
    @GetMapping("/com-vaga-aberta")
    public ResponseEntity<List<TccVagaResponse>> listarComVagaAberta(Authentication authentication) {
        return ResponseEntity.ok(tccService.listarTccsComVagaAberta(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TccResponse> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(tccService.buscarPorId(id));
    }

    // Dados gerais exigem EDITAR_TCC; a modalidade, ser o líder
    @PreAuthorize("hasRole('ALUNO')")
    @PutMapping("/{id}")
    public ResponseEntity<TccResponse> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody TccUpdateRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(tccService.atualizar(id, request, authentication.getName()));
    }

    // Abrir ou fechar a vaga para pedidos de ingresso
    @PreAuthorize("hasRole('ALUNO')")
    @PatchMapping("/{id}/vaga-aberta")
    public ResponseEntity<TccResponse> alterarVagaAberta(
            @PathVariable Long id, @RequestParam boolean valor, Authentication authentication) {

        return ResponseEntity.ok(tccService.alterarVagaAberta(id, valor, authentication.getName()));
    }

    // O líder define as permissões do outro integrante
    @PreAuthorize("hasRole('ALUNO')")
    @PutMapping("/{id}/integrantes/{alunoId}/permissoes")
    public ResponseEntity<TccResponse> alterarPermissoes(
            @PathVariable Long id,
            @PathVariable Long alunoId,
            @Valid @RequestBody PermissoesRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                tccService.alterarPermissoes(id, alunoId, request.permissoes(), authentication.getName()));
    }

    // O aluno logado sai da dupla
    @PreAuthorize("hasRole('ALUNO')")
    @DeleteMapping("/{id}/participacao")
    public ResponseEntity<Void> sair(@PathVariable Long id, Authentication authentication) {
        tccService.sair(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ALUNO')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id, Authentication authentication) {
        tccService.remover(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ALUNO')")
    @GetMapping("/alunos-sem-tcc")
    public List<AlunoResumoResponse> alunosSemTcc(Authentication auth) {
        return tccService.listarAlunosSemTcc(auth.getName());
    }
}