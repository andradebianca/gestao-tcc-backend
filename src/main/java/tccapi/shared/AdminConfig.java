package tccapi.shared;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import tccapi.usuario.TipoPerfil;
import tccapi.usuario.Usuario;
import tccapi.usuario.UsuarioRepository;

/** Cria o administrador inicial com o e-mail e a senha definidos em ADMIN_EMAIL e ADMIN_PASSWORD. */
@Configuration
public class AdminConfig {

    private static final Logger log = LoggerFactory.getLogger(AdminConfig.class);

    @Bean
    CommandLineRunner criarAdministrador(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            @Value("${admin.email:admin}") String email,
            @Value("${admin.password:}") String senha) {

        return args -> {
            if (usuarioRepository.existsByEmail(email)) {
                log.info("Administrador já cadastrado.");
                return;
            }

            if (senha == null || senha.isBlank()) {
                log.warn("ADMIN_PASSWORD não definida: o administrador inicial não foi criado.");
                return;
            }

            Usuario admin = new Usuario(passwordEncoder.encode(senha), "Administrador", email, null);
            admin.setPerfil(TipoPerfil.ADMINISTRADOR);
            usuarioRepository.save(admin);

            log.info("Administrador criado: {}", email);
        };
    }
}
