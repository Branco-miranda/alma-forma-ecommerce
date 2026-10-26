package br.com.loja.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Formato estável de paginação para o front-end. Não devolvemos o Page do Spring diretamente
 * porque o JSON dele expõe detalhes internos que podem mudar entre versões.
 *
 * @param pagina número da página, começando em 0
 */
public record PaginaResposta<T>(List<T> conteudo, int pagina, int tamanho, long totalElementos, int totalPaginas) {

    public static <T> PaginaResposta<T> de(Page<T> page) {
        return new PaginaResposta<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
