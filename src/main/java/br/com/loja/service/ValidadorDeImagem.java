package br.com.loja.service;

import br.com.loja.armazenamento.ImagensProperties;
import br.com.loja.service.excecao.ImagemMuitoGrandeException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import br.com.loja.service.excecao.TipoImagemNaoSuportadoException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Validação comum a todo upload de imagem (fotos de produto e referências de encomenda):
 * arquivo não vazio, dentro do tamanho máximo e JPEG, PNG ou WEBP conferido pelo conteúdo.
 */
@Component
public class ValidadorDeImagem {

    private final ImagensProperties propriedades;

    public ValidadorDeImagem(ImagensProperties propriedades) {
        this.propriedades = propriedades;
    }

    public ImagemValidada validar(MultipartFile arquivo, String nomeDoCampo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Envie um arquivo de imagem no campo \"" + nomeDoCampo + "\".");
        }
        if (arquivo.getSize() > propriedades.tamanhoMaximo().toBytes()) {
            throw new ImagemMuitoGrandeException("A imagem deve ter no máximo " + propriedades.tamanhoMaximo() + ".");
        }
        byte[] conteudo;
        try {
            conteudo = arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler o arquivo enviado", e);
        }
        TipoImagem tipo = TipoImagem.detectar(conteudo).orElseThrow(() ->
                new TipoImagemNaoSuportadoException("Formato de imagem não suportado. Envie JPEG, PNG ou WEBP."));
        return new ImagemValidada(conteudo, tipo);
    }

    public record ImagemValidada(byte[] conteudo, TipoImagem tipo) {
    }
}
