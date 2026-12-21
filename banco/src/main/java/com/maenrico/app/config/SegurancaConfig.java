package com.maenrico.app.config;

import java.util.List;
import java.util.UUID;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

/** O Spring Boot confere assinatura, emissor e validade, e soma a isso os validadores daqui. */
@Configuration
class SegurancaConfig {

    /**
     * O Spring Security publica sozinho os metadados do recurso e aponta para eles no 401, com o endereço que veio no
     * pedido. Não dá para desligar: aqui os dois passam a usar o endereço configurado.
     */
    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, BancoProperties banco, OAuth2ResourceServerProperties servidor)
            throws Exception {
        String emissor = servidor.getJwt().getIssuerUri();
        BearerTokenAuthenticationEntryPoint recusa = new BearerTokenAuthenticationEntryPoint();
        recusa.setResourceMetadataParameterResolver(pedido -> banco.url() + "/.well-known/oauth-protected-resource");
        return http
                .authorizeHttpRequests(rotas -> rotas.requestMatchers("/saude").permitAll().anyRequest().authenticated())
                .oauth2ResourceServer(recurso -> recurso.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(recusa)
                        .protectedResourceMetadata(metadados -> metadados.protectedResourceMetadataCustomizer(
                                metadado -> metadado.resource(banco.recurso())
                                        .authorizationServer(emissor)
                                        .scope("contas:ler")
                                        .scope("extrato:ler"))))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Sem cookie não há CSRF: a credencial é o token, que o navegador não manda sozinho.
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }

    /** O JwtAudienceValidator aceitaria um token que vale também em outro serviço: aqui o aud é só este endereço. */
    @Bean
    OAuth2TokenValidator<Jwt> feitoSoParaEsteServidor(BancoProperties banco) {
        return new JwtClaimValidator<List<String>>("aud", List.of(banco.recurso())::equals);
    }

    @Bean
    OAuth2TokenValidator<Jwt> dizQuemEAPessoa() {
        return new JwtClaimValidator<>("sub", SegurancaConfig::identidade);
    }

    private static boolean identidade(String sub) {
        try {
            return sub != null && UUID.fromString(sub) != null;
        } catch (IllegalArgumentException naoEUuid) {
            return false;
        }
    }
}
