package br.unirio.cloudpath.review.domain;

import br.unirio.cloudpath.assessment.domain.RestricaoConhecida;
import br.unirio.cloudpath.assessment.domain.RestricaoDeclarada;
import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/** RN06 e RN07: o que precisa estar registrado antes de aprovar uma estratégia. */
public final class RegrasDeAprovacao {

    /** Critério "Restrição contratual" do modelo de origem. As versões derivadas mantêm o sentido do código. */
    private static final String CRITERIO_DE_RESTRICAO = "DC11";

    private RegrasDeAprovacao() {}

    /**
     * @param estrategia a que o gestor vai aprovar: a recomendada ou a alternativa
     * @param restricao  nula quando a avaliação é anterior à declaração
     */
    public static Set<TipoPreRequisito> exigidos(
            Estrategia estrategia, RestricaoDeclarada restricao, Collection<Passo> caminho) {
        var tipos = EnumSet.noneOf(TipoPreRequisito.class);
        if ((restricao != null && restricao.conhecida() == RestricaoConhecida.SIM)
                || caminho.contains(new Passo(CRITERIO_DE_RESTRICAO, Resposta.SIM))) {
            tipos.add(TipoPreRequisito.ANALISE_RESTRICAO);
        }
        if (estrategia == Estrategia.RETIRE) {
            tipos.add(TipoPreRequisito.PLANO_DESATIVACAO);
            tipos.add(TipoPreRequisito.VERIFICACAO_DEPENDENCIAS);
        }
        return tipos;
    }
}
