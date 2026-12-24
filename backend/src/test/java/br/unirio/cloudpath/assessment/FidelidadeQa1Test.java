package br.unirio.cloudpath.assessment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.ArvoreWer;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * QA1: os dez ativos do artigo de origem, avaliados pela API com WER-2025-v1. Origem, licença, procedimento e
 * limitações em docs/research/QA1_FIDELIDADE.md. As respostas vêm do arquivo publicado, sem reconstrução.
 */
class FidelidadeQa1Test extends TesteDeApi {

    private static final Path DADOS = Path.of("../docs/research/qa1_dez_ativos.csv");
    private static final Map<String, String> VALORES = Map.of("YES", "SIM", "NO", "NAO");

    /** NA: critério não percorrido no estudo de origem. Não é NÃO nem DESCONHECIDO, e por isso fica de fora. */
    private record Ativo(String codigo, Map<String, String> respostas, String estrategia) {}

    @Test
    void QA1_mesmaEstrategiaEMesmosCriteriosNosDezAtivos() throws Exception {
        var ativos = ler();
        assertThat(ativos).hasSize(10);
        var org = Banco.organizacao();
        var acesso = entrar(Banco.pessoa(org, Perfil.ANALISTA)).acesso();
        var estrategias = new LinkedHashMap<String, String>();
        var esperadas = new LinkedHashMap<String, String>();
        var caminhosCobertos = new TreeSet<String>();
        for (Ativo ativo : ativos) {
            var concluida = avaliar(org, ativo, acesso);
            esperadas.put(ativo.codigo(), ativo.estrategia());
            estrategias.put(ativo.codigo(), concluida.get("recomendacao").get("estrategia").asString());

            // O conjunto percorrido é exatamente o dos critérios respondidos no estudo de origem.
            var percorrido = new LinkedHashMap<String, String>();
            concluida.get("resultado").get("caminho")
                    .forEach(p -> percorrido.put(p.get("criterio").asString(), p.get("resposta").asString()));
            assertThat(percorrido).as(ativo.codigo()).isEqualTo(ativo.respostas());
            ArvoreWer.CAMINHOS.stream()
                    .filter(c -> percorrido.equals(new TreeMap<>(emTexto(c))))
                    .forEach(c -> caminhosCobertos.add(c.substring(0, 3)));
        }
        assertThat(estrategias).isEqualTo(esperadas);
        // Limitação registrada: os dez ativos não passam por todos os 16 caminhos.
        assertThat(caminhosCobertos)
                .containsExactly("C03", "C05", "C06", "C07", "C08", "C09", "C10", "C11", "C12");
    }

    /** Responde sempre o critério que a aplicação pede, com o valor registrado no estudo. */
    private JsonNode avaliar(java.util.UUID org, Ativo ativo, Cookie acesso) throws Exception {
        var sistema = Banco.sistema(org, "Ativo " + ativo.codigo());
        var a = json(201, enviar(POST, "/api/sistemas/" + sistema + "/avaliacoes",
                "{\"modeloId\":\"" + ArvoreWer.ID + "\"}", acesso));
        String rota = "/api/avaliacoes/" + a.get("id").asString();
        while (!a.get("resultado").get("proximo").isNull()) {
            String dc = a.get("resultado").get("proximo").get("criterio").asString();
            assertThat(ativo.respostas()).as(ativo.codigo() + " não respondeu " + dc).containsKey(dc);
            a = json(200, enviar(PUT, rota + "/respostas/" + dc, "{\"versao\":" + a.get("versao").asLong()
                    + ",\"valor\":\"" + ativo.respostas().get(dc) + "\"}", acesso));
        }
        // Os dados do estudo não tratam de restrição além do DC11.
        return json(200, enviar(POST, rota + "/concluir", "{\"versao\":" + a.get("versao").asLong()
                + ",\"restricaoConhecida\":\"NAO_VERIFICADA\"}", acesso));
    }

    private static Map<String, String> emTexto(String caminho) {
        var respostas = new TreeMap<String, String>();
        ArvoreWer.respostas(caminho).forEach((dc, r) -> respostas.put(dc, r.name()));
        return respostas;
    }

    private static List<Ativo> ler() throws Exception {
        var linhas = Files.readAllLines(DADOS);
        String[] colunas = linhas.getFirst().split(",");
        var ativos = new ArrayList<Ativo>();
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] celulas = linha.split(",");
            var respostas = new TreeMap<String, String>();
            for (int i = 1; i < celulas.length - 1; i++) {
                if (!celulas[i].equals("NA")) {
                    respostas.put(colunas[i], VALORES.get(celulas[i]));
                }
            }
            ativos.add(new Ativo(celulas[0], respostas, celulas[celulas.length - 1].toUpperCase(java.util.Locale.ROOT)));
        }
        return ativos;
    }
}
