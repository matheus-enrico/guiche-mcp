package com.maenrico.app.config;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Quem valida os argumentos é a ferramenta, depois de conferir a permissão. Sem isto a biblioteca MCP os recusa antes,
 * em inglês e com nomes de classe.
 */
@Configuration
class ArgumentosMcp {

    @Bean
    McpServerCustomizer<McpServer.StatelessSyncSpecification> semValidacaoDaBiblioteca() {
        return servidor -> servidor.validateToolInputs(false);
    }

    @Bean
    static BeanPostProcessor argumentosQueABibliotecaConsegueConverter() {
        return new BeanPostProcessor() {

            @Override
            public Object postProcessAfterInitialization(Object bean, String nome) {
                if (bean instanceof List<?> lista && !lista.isEmpty()
                        && lista.getFirst() instanceof SyncToolSpecification) {
                    return lista.stream().map(SyncToolSpecification.class::cast).map(ArgumentosMcp::ajusta).toList();
                }
                return bean;
            }
        };
    }

    private static SyncToolSpecification ajusta(SyncToolSpecification ferramenta) {
        return new SyncToolSpecification(ferramenta.tool(), (contexto, pedido) -> ferramenta.callHandler().apply(
                contexto, new CallToolRequest(pedido.name(), convertiveis(ferramenta.tool(), pedido.arguments()),
                        pedido.meta())));
    }

    private static Map<String, Object> convertiveis(Tool ferramenta, Map<String, Object> enviados) {
        Map<String, Object> argumentos = enviados == null ? new HashMap<>() : new HashMap<>(enviados);
        if (ferramenta.inputSchema().get("properties") instanceof Map<?, ?> campos) {
            argumentos.replaceAll((campo, valor) -> valor != null && campos.get(campo) instanceof Map<?, ?> esquema
                    ? convertivel(esquema.get("type"), valor) : valor);
        }
        return argumentos;
    }

    /**
     * Valor de outro tipo vira texto vazio ou zero, e não nulo, para a ferramenta não o confundir com campo não enviado.
     * Por isso, campo inteiro em que zero vale precisa de outro tratamento.
     */
    private static Object convertivel(Object tipo, Object valor) {
        if ("string".equals(tipo)) {
            return valor instanceof String ? valor : "";
        }
        return "integer".equals(tipo) ? inteiro(valor) : valor;
    }

    /** Inteiro que não cabe em int vira o maior ou o menor que cabe. */
    private static int inteiro(Object valor) {
        return switch (valor) {
            case Integer cabe -> cabe;
            case Long grande -> Math.clamp(grande, Integer.MIN_VALUE, Integer.MAX_VALUE);
            case BigInteger enorme -> enorme.signum() < 0 ? Integer.MIN_VALUE : Integer.MAX_VALUE;
            default -> 0;
        };
    }
}
