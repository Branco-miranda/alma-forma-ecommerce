package br.com.loja.controller;

import br.com.loja.service.ExportacaoBlingService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;

/** Planilhas CSV para importar no Bling (exige login). O navegador baixa como arquivo. */
@RestController
@RequestMapping("/api/admin/exportacao/bling")
public class ExportacaoController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private static final ZoneId FUSO_DA_LOJA = ZoneId.of("America/Sao_Paulo");

    private final ExportacaoBlingService service;

    public ExportacaoController(ExportacaoBlingService service) {
        this.service = service;
    }

    /** Produtos publicados com variações, no layout de "Importar e atualizar produtos". */
    @GetMapping("/produtos.csv")
    public ResponseEntity<byte[]> produtos() {
        return arquivo("bling-produtos", service.produtosCsv());
    }

    /** Preço de cada SKU no site, no Mercado Livre e na Shopee, para a planilha de vínculo multiloja. */
    @GetMapping("/precos-por-canal.csv")
    public ResponseEntity<byte[]> precosPorCanal() {
        return arquivo("bling-precos-por-canal", service.precosPorCanalCsv());
    }

    private static ResponseEntity<byte[]> arquivo(String nome, String conteudo) {
        String arquivo = nome + "-" + LocalDate.now(FUSO_DA_LOJA) + ".csv";
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(arquivo).build().toString())
                .body(conteudo.getBytes(StandardCharsets.UTF_8));
    }
}
