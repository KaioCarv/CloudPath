package br.unirio.cloudpath.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** RF23, parte de consulta. */
class UsuariosTest extends TesteDeApi {

    @Test
    void listaSomenteAOrganizacaoComPaginacaoEstavel() throws Exception {
        UUID org = Banco.organizacao();
        var admin = Banco.pessoa(org, "Zulmira", Perfil.ADMINISTRADOR);
        Banco.pessoa(org, "Bruna", Perfil.ANALISTA, Perfil.GESTOR);
        Banco.pessoa(org, "Alex", Perfil.PESQUISADOR);
        Banco.pessoa(Banco.organizacao(), "Alguém de fora", Perfil.ANALISTA);
        var acesso = entrar(admin).acesso();

        mvc.perform(get("/api/usuarios?page=0&size=2").cookie(acesso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.itens[0].nome").value("Alex"))
                .andExpect(jsonPath("$.itens[1].nome").value("Bruna"))
                .andExpect(jsonPath("$.itens[1].perfis.length()").value(2))
                .andExpect(jsonPath("$.itens[1].senhaHash").doesNotExist());
        mvc.perform(get("/api/usuarios?page=1&size=2").cookie(acesso))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].nome").value("Zulmira"));
        mvc.perform(get("/api/usuarios/" + admin.id()).cookie(acesso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(admin.email()));
    }

    @Test
    void rejeitaPaginacaoInvalida() throws Exception {
        var acesso = entrar(Banco.pessoa(Banco.organizacao(), Perfil.ADMINISTRADOR)).acesso();
        for (String consulta : new String[] {"size=101", "size=0", "page=-1"}) {
            mvc.perform(get("/api/usuarios?" + consulta).cookie(acesso))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                    .andExpect(jsonPath("$.camposInvalidos[0].campo").value(consulta.split("=")[0]));
        }
        mvc.perform(get("/api/usuarios?page=abc").cookie(acesso)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/usuarios/nao-e-uuid").cookie(acesso)).andExpect(status().isBadRequest());
    }
}
