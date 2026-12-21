package com.maenrico.app.config;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.Tool;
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

    /** Texto de outro tipo vira texto vazio, e não nulo, para a ferramenta não o confundir com campo não enviado. */
    private static Map<String, Object> convertiveis(Tool ferramenta, Map<String, Object> enviados) {
        Map<String, Object> argumentos = enviados == null ? new HashMap<>() : new HashMap<>(enviados);
        if (ferramenta.inputSchema().get("properties") instanceof Map<?, ?> campos) {
            argumentos.replaceAll((campo, valor) -> valor != null && !(valor instanceof String)
                    && campos.get(campo) instanceof Map<?, ?> esquema && "string".equals(esquema.get("type"))
                            ? "" : valor);
        }
        return argumentos;
    }
}
