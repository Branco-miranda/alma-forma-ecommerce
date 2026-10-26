package br.com.loja.service;

import br.com.loja.model.Administrador;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Ponte entre a tabela de administradores e o Spring Security: é por aqui que o login
 * encontra o hash BCrypt para comparar com a senha digitada.
 */
@Service
public class AdministradorUserDetailsService implements UserDetailsService {

    public static final String PAPEL_ADMIN = "ADMIN";

    private final AdministradorService administradorService;

    public AdministradorUserDetailsService(AdministradorService administradorService) {
        this.administradorService = administradorService;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Administrador admin = administradorService.buscarPorEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Administrador não encontrado"));

        return User.withUsername(admin.getEmail())
                .password(admin.getSenhaHash())
                .roles(PAPEL_ADMIN)
                .disabled(!admin.isAtivo())
                .build();
    }
}
