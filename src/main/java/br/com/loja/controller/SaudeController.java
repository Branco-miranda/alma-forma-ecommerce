package br.com.loja.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Verificação simples de que a aplicação está no ar (para monitoramento/balanceador).
 * Optamos por não usar o Spring Boot Actuator agora para não adicionar dependência só para isso.
 */
@RestController
public class SaudeController {

    @GetMapping("/api/saude")
    public Map<String, String> saude() {
        return Map.of("status", "ok");
    }
}
