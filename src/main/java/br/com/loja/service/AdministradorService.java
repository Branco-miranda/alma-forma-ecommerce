package br.com.loja.service;

import br.com.loja.model.Administrador;
import br.com.loja.repository.AdministradorRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.LimiteExcedidoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
public class AdministradorService {

    private static final Logger log = LoggerFactory.getLogger(AdministradorService.class);

    static final int TAMANHO_MINIMO_SENHA = 8;
    static final int TAMANHO_MAXIMO_SENHA_BYTES = 72;

    private final AdministradorRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final TentativasDeLogin tentativas;

    public AdministradorService(AdministradorRepository repository, PasswordEncoder passwordEncoder,
                                TentativasDeLogin tentativas) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.tentativas = tentativas;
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

    /**
     * Troca a senha do admin logado, conferindo a atual. Senha atual errada conta como tentativa de login
     * errada (senão este endpoint serviria para adivinhar a senha sem o bloqueio do login).
     */
    @Transactional
    public void trocarSenha(String email, String senhaAtual, String novaSenha, String ip) {
        String emailNormalizado = normalizarEmail(email);
        tentativas.bloqueio(ip, emailNormalizado).ifPresent(resta -> {
            throw new LimiteExcedidoException("Muitas tentativas com a senha errada. Tente de novo mais tarde.");
        });
        Administrador admin = repository.findByEmail(emailNormalizado)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Administrador não encontrado."));
        if (!passwordEncoder.matches(senhaAtual, admin.getSenhaHash())) {
            tentativas.registrarFalha(ip, emailNormalizado);
            throw new CampoInvalidoException("senhaAtual", "Senha atual incorreta.");
        }
        if (novaSenha.length() < TAMANHO_MINIMO_SENHA) {
            throw new CampoInvalidoException("novaSenha", "A nova senha precisa ter pelo menos "
                    + TAMANHO_MINIMO_SENHA + " caracteres.");
        }
        // O BCrypt só usa os primeiros 72 bytes: o resto seria ignorado sem aviso.
        if (novaSenha.getBytes(StandardCharsets.UTF_8).length > TAMANHO_MAXIMO_SENHA_BYTES) {
            throw new CampoInvalidoException("novaSenha", "A nova senha pode ter no máximo 72 caracteres simples "
                    + "(acentos e emojis ocupam mais).");
        }
        if (novaSenha.equals(senhaAtual)) {
            throw new CampoInvalidoException("novaSenha", "A nova senha precisa ser diferente da atual.");
        }
        if (novaSenha.equalsIgnoreCase(emailNormalizado)) {
            throw new CampoInvalidoException("novaSenha", "A senha não pode ser o seu e-mail.");
        }
        admin.alterarSenha(passwordEncoder.encode(novaSenha));
        tentativas.registrarSucesso(emailNormalizado);
        log.info("Senha do administrador {} alterada.", admin.getId());
    }

    /** E-mails são comparados sem diferenciar maiúsculas/minúsculas e sem espaços nas pontas. */
    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
