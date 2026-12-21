package com.maenrico.app.config;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema.ErrorCodes;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCResponse.JSONRPCError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/**
 * Como os erros do protocolo saem em JSON. A biblioteca MCP escreve no corpo a própria exceção, com a pilha, ou uma
 * mensagem com nomes de classe e trechos do pedido. Daqui só saem o código e um texto fixo.
 */
@Configuration
class ErrosMcp {

    private static final Logger LOG = LoggerFactory.getLogger(ErrosMcp.class);

    /** O Spring Boot soma este módulo ao JSON das rotas, por onde saem as exceções do transporte. */
    @Bean
    JacksonModule errosDoProtocolo() {
        return new SimpleModule("erros-mcp").addSerializer(McpError.class, new Excecao())
                .addSerializer(JSONRPCError.class, new Detalhe());
    }

    /** As respostas JSON-RPC saem por outro JsonMapper, só da biblioteca MCP. */
    @Bean
    McpServerCustomizer<WebMvcStatelessServerTransport.Builder> errosNasRespostas(
            @Qualifier("mcpServerJsonMapper") JsonMapper json, JacksonModule errosDoProtocolo) {
        return transporte -> transporte.jsonMapper(
                new JacksonMcpJsonMapper(json.rebuild().addModule(errosDoProtocolo).build()));
    }

    /**
     * A exceção não diz de qual pedido veio: nesse caso o JSON-RPC manda o id nulo. O registro é aqui porque o da
     * biblioteca repete o pedido, e por isso está desligado em application.properties.
     */
    private static class Excecao extends ValueSerializer<McpError> {

        @Override
        public void serialize(McpError erro, JsonGenerator json, SerializationContext contexto) {
            int codigo = erro.getJsonRpcError().code();
            if (codigo == ErrorCodes.INTERNAL_ERROR) {
                LOG.error("Erro interno no protocolo MCP", FalhaSemDados.de(erro));
            } else {
                LOG.warn("Pedido recusado no protocolo MCP, código {}", codigo);
            }
            json.writeStartObject();
            json.writeStringProperty("jsonrpc", "2.0");
            json.writeNullProperty("id");
            json.writePOJOProperty("error", erro.getJsonRpcError());
            json.writeEndObject();
        }
    }

    private static class Detalhe extends ValueSerializer<JSONRPCError> {

        @Override
        public void serialize(JSONRPCError erro, JsonGenerator json, SerializationContext contexto) {
            json.writeStartObject();
            json.writeNumberProperty("code", erro.code());
            json.writeStringProperty("message", mensagem(erro.code()));
            json.writeEndObject();
        }

        private static String mensagem(int codigo) {
            return switch (codigo) {
                case ErrorCodes.INVALID_REQUEST -> "Pedido inválido: envie uma mensagem JSON-RPC 2.0.";
                case ErrorCodes.METHOD_NOT_FOUND -> "Método desconhecido.";
                case ErrorCodes.INVALID_PARAMS -> "Parâmetros inválidos: confira o nome e os campos em tools/list.";
                default -> "Não foi possível atender ao pedido. Confira o formato de params.";
            };
        }
    }
}
