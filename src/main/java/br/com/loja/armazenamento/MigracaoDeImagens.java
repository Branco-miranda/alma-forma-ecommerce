package br.com.loja.armazenamento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.util.Collection;

/**
 * Copia as imagens de um armazenamento para outro, com as mesmas chaves (o banco não muda). Pode ser rodada
 * mais de uma vez: o que já existe no destino é pulado. Uma imagem que falha não interrompe as outras.
 */
public final class MigracaoDeImagens {

    private static final Logger log = LoggerFactory.getLogger(MigracaoDeImagens.class);

    /**
     * @param copiadas   gravadas no destino agora
     * @param jaExistiam já estavam no destino (puladas)
     * @param faltando   citadas no banco, mas sem arquivo na origem
     * @param falhas     erro ao ler ou gravar
     */
    public record Resultado(int copiadas, int jaExistiam, int faltando, int falhas) {

        public boolean ok() {
            return falhas == 0;
        }
    }

    private MigracaoDeImagens() {
    }

    public static Resultado migrar(ArmazenamentoImagens origem, ArmazenamentoImagens destino, Collection<String> chaves) {
        int copiadas = 0;
        int jaExistiam = 0;
        int faltando = 0;
        int falhas = 0;
        for (String chave : chaves) {
            try {
                if (destino.existe(chave)) {
                    jaExistiam++;
                } else if (!origem.existe(chave)) {
                    faltando++;
                    log.warn("Migração: {} está no banco, mas não na pasta de origem.", chave);
                } else {
                    destino.salvar(chave, new ByteArrayInputStream(origem.ler(chave)));
                    copiadas++;
                }
            } catch (RuntimeException e) {
                falhas++;
                log.error("Migração: falha ao copiar {} ({}).", chave, e.getClass().getSimpleName());
            }
        }
        return new Resultado(copiadas, jaExistiam, faltando, falhas);
    }
}
