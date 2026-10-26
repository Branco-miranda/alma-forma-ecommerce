package br.com.loja.service;

import br.com.loja.model.Administrador;
import br.com.loja.repository.AdministradorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
public class AdministradorService {

    private static final Logger log = LoggerFactory.getLogger(AdministradorService.class);

    static final int TAMANHO_MINIMO_SENHA = 8;

    private final AdministradorRepository repository;
    private final PasswordEncoder passwordEncoder;

    public AdministradorService(AdministradorRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Optional<Administrador> buscarPorEmail(String email) {
        return repository.findByEmail(normalizarEmail(email));
    }

    /**
     * Cria o primeiro administrador se ainda não houver nenhum. Se já existir algum, não faz nada:
     * assim as variáveis de ambiente nunca sobrescrevem a senha de um admin já cadastrado.
     *
     * @return true se o administrador foi criado
     */
    @Transactional
    public boolean criarAdministradorInicialSeNecessario(String nome, String email, String senha) {
        if (repository.count() > 0) {
            return false;
        }
        // Falha na subida em vez de deixar a loja sem nenhum administrador capaz de entrar.
        if (email == null || email.isBlank() || senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "Nenhum administrador cadastrado. Defina ADMIN_EMAIL e ADMIN_SENHA para criar o primeiro.");
        }
        if (senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new IllegalStateException(
                    "ADMIN_SENHA deve ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        }

        String emailNormalizado = normalizarEmail(email);
        repository.save(new Administrador(nome, emailNormalizado, passwordEncoder.encode(senha)));
        // A senha nunca é registrada em log.
        log.info("Administrador inicial criado: {}", emailNormalizado);
        return true;
    }

    /** E-mails são comparados sem diferenciar maiúsculas/minúsculas e sem espaços nas pontas. */
    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
