package com.maenrico.app.config;

import com.maenrico.app.model.PedidoRecusadoException;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.security.access.AccessDeniedException;

/**
 * Erro interno em qualquer ferramenta: quem chamou recebe um texto fixo, e o log, a falha sem os dados. Sem isto a
 * biblioteca MCP responde com a mensagem da exceção e não registra nada.
 */
@Configuration
class ErrosInternos {

    private static final Logger LOG = LoggerFactory.getLogger(ErrosInternos.class);

    /** O Spring só aplica sozinho, junto com o das transações, o que tem este papel. */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor errosInternosDasFerramentas() {
        return new DefaultPointcutAdvisor(AnnotationMatchingPointcut.forMethodAnnotation(McpTool.class),
                (MethodInterceptor) ErrosInternos::chama);
    }

    private static Object chama(MethodInvocation ferramenta) throws Throwable {
        try {
            return ferramenta.proceed();
        } catch (PedidoRecusadoException | AccessDeniedException esperada) {
            throw esperada;
        } catch (RuntimeException interna) {
            LOG.error("Erro interno em {}", ferramenta.getMethod().getAnnotation(McpTool.class).name(),
                    FalhaSemDados.de(interna));
            PedidoRecusadoException resposta = new PedidoRecusadoException("Erro interno.", new IllegalStateException(
                    "Não foi possível atender ao pedido agora. Tente de novo mais tarde."));
            // Suprimida, e não causa: a biblioteca MCP mostraria a mensagem dela.
            resposta.addSuppressed(interna);
            throw resposta;
        }
    }
}
