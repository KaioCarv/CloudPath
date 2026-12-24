package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.AutenticacaoService;
import br.unirio.cloudpath.shared.web.CodigoErro;
import br.unirio.cloudpath.shared.web.Problemas;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.header.writers.CrossOriginResourcePolicyHeaderWriter.CrossOriginResourcePolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SegurancaConfig {

    /** Parâmetros mínimos recomendados pela OWASP para Argon2id: 19 MiB, 2 iterações, 1 via. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new Argon2PasswordEncoder(16, 32, 1, 19_456, 2);
    }

    /** Impede que o Spring Boot crie um usuário padrão em memória. */
    @Bean
    UserDetailsService userDetailsService() {
        return nome -> {
            throw new UsernameNotFoundException("Não utilizado");
        };
    }

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http, AutenticacaoService autenticacao, Problemas problemas)
            throws Exception {
        var csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        // Com o prefixo __Host-, um subdomínio não consegue gravar este cookie.
        csrf.setCookieName("__Host-XSRF-TOKEN");
        csrf.setCookieCustomizer(c -> c.secure(true).sameSite("Strict").path("/"));

        return http
                .csrf(c -> c.spa().csrfTokenRepository(csrf))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .addFilterBefore(new SessaoFilter(autenticacao), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
                                "/api/auth/senha/solicitar", "/api/auth/senha/redefinir").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/actuator/health", "/actuator/health/*", "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, resp, falha) ->
                                problemas.escrever(resp, CodigoErro.NAO_AUTENTICADO))
                        .accessDeniedHandler((req, resp, falha) -> problemas.escrever(resp,
                                falha instanceof CsrfException ? CodigoErro.CSRF_INVALIDO : CodigoErro.ACESSO_NEGADO)))
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER))
                        .crossOriginResourcePolicy(c -> c.policy(CrossOriginResourcePolicy.SAME_ORIGIN)))
                .build();
    }
}
