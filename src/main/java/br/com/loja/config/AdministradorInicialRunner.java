package br.com.loja.config;

import br.com.loja.service.AdministradorService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Executado uma vez na subida da aplicação, depois que o Flyway já criou as tabelas.
 */
@Component
public class AdministradorInicialRunner implements ApplicationRunner {

    private final AdministradorService administradorService;
    private final AdminInicialProperties adminInicial;

    public AdministradorInicialRunner(AdministradorService administradorService, AdminInicialProperties adminInicial) {
        this.administradorService = administradorService;
        this.adminInicial = adminInicial;
    }

    @Override
    public void run(ApplicationArguments args) {
        administradorService.criarAdministradorInicialSeNecessario(
                adminInicial.nome(), adminInicial.email(), adminInicial.senha());
    }
}
