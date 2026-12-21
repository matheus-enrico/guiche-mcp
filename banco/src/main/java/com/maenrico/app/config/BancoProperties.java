package com.maenrico.app.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("banco")
record BancoProperties(
        @Pattern(regexp = "https?://.*[^/]", message = "defina URL_BANCO com o endereço desta parte, sem barra no fim, "
                + "por exemplo http://localhost:8080")
        String url,
        @NotNull(message = "defina FUSO com um fuso horário, por exemplo America/Sao_Paulo")
        ZoneId fuso) {

    /** O endereço protegido, para o qual o token tem de ter sido feito. */
    String recurso() {
        return url + "/mcp";
    }

    boolean local() {
        return "localhost".equals(URI.create(url).getHost());
    }
}
