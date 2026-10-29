package br.com.loja.config;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.armazenamento.ArmazenamentoLocalImagens;
import br.com.loja.armazenamento.ArmazenamentoS3Imagens;
import br.com.loja.armazenamento.ImagensProperties;
import br.com.loja.armazenamento.MigracaoDeImagens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Migração das imagens do disco local para o S3, para rodar UMA vez ao trocar de armazenamento (ver
 * scripts/migrar-imagens.sh). Liga com loja.imagens.migrar-do-disco=true e loja.imagens.tipo=s3: lê do banco
 * as chaves de todas as imagens (produtos e encomendas), copia da pasta loja.imagens.diretorio para os
 * buckets e encerra a aplicação (código 0 se tudo deu certo, 1 se alguma falhou).
 */
@Component
@ConditionalOnProperty(name = "loja.imagens.migrar-do-disco", havingValue = "true")
public class MigracaoDeImagensRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigracaoDeImagensRunner.class);

    private final ArmazenamentoImagens destino;
    private final ImagensProperties propriedades;
    private final JdbcTemplate jdbc;
    private final ConfigurableApplicationContext contexto;

    public MigracaoDeImagensRunner(ArmazenamentoImagens destino, ImagensProperties propriedades, JdbcTemplate jdbc,
                                   ConfigurableApplicationContext contexto) {
        this.destino = destino;
        this.propriedades = propriedades;
        this.jdbc = jdbc;
        this.contexto = contexto;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!(destino instanceof ArmazenamentoS3Imagens)) {
            log.error("Migração de imagens: defina loja.imagens.tipo=s3 e as variáveis S3_* antes de migrar.");
            encerrar(1);
            return;
        }
        List<String> chaves = jdbc.queryForList("""
                SELECT chave FROM imagens_produto UNION SELECT chave FROM encomendas_imagens ORDER BY 1""", String.class);
        log.info("Migração de imagens: {} imagem(ns) no banco, lidas de {}.", chaves.size(),
                propriedades.diretorio().toAbsolutePath());
        MigracaoDeImagens.Resultado r = MigracaoDeImagens.migrar(new ArmazenamentoLocalImagens(propriedades), destino, chaves);
        log.info("Migração de imagens concluída: {} copiada(s), {} já estavam no S3, {} sem arquivo na pasta, {} falha(s).",
                r.copiadas(), r.jaExistiam(), r.faltando(), r.falhas());
        encerrar(r.ok() ? 0 : 1);
    }

    private void encerrar(int codigo) {
        System.exit(SpringApplication.exit(contexto, () -> codigo));
    }
}
