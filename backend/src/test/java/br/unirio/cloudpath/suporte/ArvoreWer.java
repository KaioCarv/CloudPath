package br.unirio.cloudpath.suporte;

import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao.LinhaCriterio;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gabarito de WER-2025-v1, transcrito das seções 6 e 7 do PDF v0.3, sem ler a migration. */
public final class ArvoreWer {

    public static final UUID ID = UUID.fromString("00000000-0000-4000-8000-202500000001");

    public static final TabelaDecisao TABELA = new TabelaDecisao("DC5", List.of(
            linha("DC5", "Arquitetura moderna", "Usa ou pode adotar paradigmas arquiteturais modernos?",
                    "DC2", "DC7"),
            linha("DC2", "Acoplamento", "Possui arquitetura on-premises acoplada a aplicações existentes?",
                    "DC4", "DC12"),
            linha("DC4", "Latência", "Atende ao nível aceitável de latência e desempenho?", "DC12", "DC6"),
            linha("DC12", "Disponibilidade SaaS", "Pacotes e tecnologias necessários estão disponíveis como SaaS?",
                    "REPURCHASE", "REPLATFORM"),
            linha("DC6", "Escalabilidade", "Aplicação e dependências têm alta complexidade de escalabilidade?",
                    "REARCHITECT", "REFACTOR"),
            linha("DC7", "Descontinuação", "Há plano formal de descontinuação antes do prazo de migração?",
                    "DC9", "DC8"),
            linha("DC9", "Transformação local", "Está passando por modernização significativa on-premises?",
                    "DC11", "RETIRE"),
            linha("DC11", "Restrição contratual",
                    "Há restrições de licença ou contrato à nuvem pública pay-as-you-go?", "RETAIN", "REHOST"),
            linha("DC8", "Valor estratégico", "Gera receita ou possui valor estratégico para a organização?",
                    "DC1", "DC10"),
            linha("DC1", "Versão obsoleta", "Depende de software ou pacote em versão descontinuada?", "DC3", "DC6"),
            linha("DC3", "Integração", "Depende de integrações ou ativos na infraestrutura on-premises?",
                    "DC6", "REFACTOR"),
            linha("DC10", "Modelo híbrido", "Suporta manter parte local e parte na nuvem?", "REHOST", "RETAIN")));

    /** Os 16 caminhos completos de RASTREABILIDADE.md, com a estratégia esperada. T01 a T07 estão entre eles. */
    public static final List<String> CAMINHOS = List.of(
            "C01: DC5=S DC2=S DC4=S DC12=S -> REPURCHASE",
            "C02: DC5=S DC2=S DC4=S DC12=N -> REPLATFORM",
            "C03: DC5=S DC2=S DC4=N DC6=S -> REARCHITECT",
            "C04: DC5=S DC2=S DC4=N DC6=N -> REFACTOR",
            "C05 T02: DC5=S DC2=N DC12=S -> REPURCHASE",
            "C06 T01: DC5=S DC2=N DC12=N -> REPLATFORM",
            "C07 T04: DC5=N DC7=S DC9=S DC11=S -> RETAIN",
            "C08 T05: DC5=N DC7=S DC9=S DC11=N -> REHOST",
            "C09 T03: DC5=N DC7=S DC9=N -> RETIRE",
            "C10: DC5=N DC7=N DC8=S DC1=S DC3=S DC6=S -> REARCHITECT",
            "C11: DC5=N DC7=N DC8=S DC1=S DC3=S DC6=N -> REFACTOR",
            "C12: DC5=N DC7=N DC8=S DC1=S DC3=N -> REFACTOR",
            "C13 T07: DC5=N DC7=N DC8=S DC1=N DC6=S -> REARCHITECT",
            "C14 T06: DC5=N DC7=N DC8=S DC1=N DC6=N -> REFACTOR",
            "C15: DC5=N DC7=N DC8=N DC10=S -> REHOST",
            "C16: DC5=N DC7=N DC8=N DC10=N -> RETAIN");

    private ArvoreWer() {}

    /** Respostas de uma linha de {@link #CAMINHOS}, na ordem. */
    public static Map<String, Resposta> respostas(String caminho) {
        var respostas = new LinkedHashMap<String, Resposta>();
        String meio = caminho.substring(caminho.indexOf(": ") + 2, caminho.indexOf(" -> "));
        for (String par : meio.split(" ")) {
            String[] partes = par.split("=");
            respostas.put(partes[0], partes[1].equals("S") ? Resposta.SIM : Resposta.NAO);
        }
        return respostas;
    }

    public static String estrategia(String caminho) {
        return caminho.substring(caminho.indexOf(" -> ") + 4);
    }

    private static LinhaCriterio linha(String codigo, String dimensao, String pergunta, String sim, String nao) {
        return new LinhaCriterio(codigo, dimensao, pergunta, sim, nao);
    }
}
