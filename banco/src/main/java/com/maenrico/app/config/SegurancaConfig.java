package com.maenrico.app.config;

import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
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
    SecurityFilterChain seguranca(HttpSecurity http, BancoProperties banco) throws Exception {
        BearerTokenAuthenticationEntryPoint recusa = new BearerTokenAuthenticationEntryPoint();
        recusa.setResourceMetadataParameterResolver(pedido -> banco.url() + "/.well-known/oauth-protected-resource");
        return http
                .authorizeHttpRequests(rotas -> rotas.requestMatchers("/saude").permitAll().anyRequest().authenticated())
                .oauth2ResourceServer(servidor -> servidor.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(recusa)
                        .protectedResourceMetadata(metadados -> metadados.protectedResourceMetadataCustomizer(
                                recurso -> recurso.resource(banco.recurso()))))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Sem cookie não há CSRF: a credencial é o token, que o navegador não manda sozinho.
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }

    @Bean
    OAuth2TokenValidator<Jwt> feitoParaEsteServidor(BancoProperties banco) {
        return new JwtAudienceValidator(banco.recurso());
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
