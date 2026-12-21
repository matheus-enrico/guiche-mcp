package com.maenrico.app.controller;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.CookieHandler;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Faz no Keycloak o que o navegador e o Claude Code fazem: abre a tela de login, preenche o formulário e troca o
 * código pelo token. Não segue redirecionamento sozinho, para o teste ver para onde o Keycloak mandaria a pessoa.
 */
final class NavegadorDeTeste {

    static final String CLIENTE = "claude-code";
    static final String RETORNO = "http://localhost:8765/callback";
    private static final Pattern FORMULARIO = Pattern.compile("<form[^>]*id=\"kc-form-login\"[^>]*action=\"([^\"]+)\"");
    private static final Pattern CODIGO = Pattern.compile("[?&]code=([^&]+)");

    private final HttpClient http = HttpClient.newBuilder().cookieHandler(new Cookies())
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final String verificador = aleatorio();

    /** O desafio PKCE S256 que vai na abertura da tela, calculado do verificador guardado para a troca. */
    String desafio() {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(verificador.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(resumo);
        } catch (NoSuchAlgorithmException semSha256) {
            throw new IllegalStateException(semSha256);
        }
    }

    HttpResponse<String> abre(String endereco, Map<String, String> parametros) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create(endereco + "?" + formulario(parametros))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** Preenche a tela de login aberta antes e devolve a resposta do envio do formulário. */
    HttpResponse<String> enviaLogin(HttpResponse<String> tela, String usuario, String senha)
            throws IOException, InterruptedException {
        Matcher acao = FORMULARIO.matcher(tela.body());
        if (!acao.find()) {
            throw new IllegalStateException("O Keycloak não mostrou a tela de login: " + tela.statusCode());
        }
        return envia(acao.group(1).replace("&amp;", "&"), Map.of("username", usuario, "password", senha));
    }

    /** Preenche a tela de login aberta antes e devolve o destino do redirecionamento. */
    String entraERecebeDestino(HttpResponse<String> tela, String pessoa) throws IOException, InterruptedException {
        HttpResponse<String> resposta = enviaLogin(tela, pessoa, pessoa);
        String destino = resposta.headers().firstValue("Location").orElse("");
        if (!destino.startsWith(RETORNO + "?")) {
            throw new IllegalStateException("O login não voltou para o endereço de retorno: " + resposta.statusCode());
        }
        return destino;
    }

    /** Preenche a tela de login aberta antes e devolve o código que chegou ao endereço de retorno. */
    String entra(HttpResponse<String> tela, String pessoa) throws IOException, InterruptedException {
        return extraiCodigo(entraERecebeDestino(tela, pessoa));
    }

    static String extraiCodigo(String destino) {
        Matcher codigo = CODIGO.matcher(destino);
        if (!codigo.find()) {
            throw new IllegalStateException("O redirecionamento não trouxe código: " + destino);
        }
        return codigo.group(1);
    }

    Map<String, Object> trocaPorToken(String enderecoDoToken, String codigo, String recurso)
            throws IOException, InterruptedException {
        return JsonPath.read(trocaPorTokenBruto(enderecoDoToken, codigo, recurso).body(), "$");
    }

    HttpResponse<String> trocaPorTokenBruto(String enderecoDoToken, String codigo, String recurso)
            throws IOException, InterruptedException {
        return troca(enderecoDoToken, codigo, recurso, RETORNO, verificador);
    }

    HttpResponse<String> troca(String enderecoDoToken, String codigo, String recurso, String retorno,
            String verificadorDoPedido) throws IOException, InterruptedException {
        Map<String, String> pedido = new LinkedHashMap<>();
        pedido.put("grant_type", "authorization_code");
        pedido.put("client_id", CLIENTE);
        pedido.put("code", codigo);
        pedido.put("redirect_uri", retorno);
        if (verificadorDoPedido != null) {
            pedido.put("code_verifier", verificadorDoPedido);
        }
        if (recurso != null) {
            pedido.put("resource", recurso);
        }
        return envia(enderecoDoToken, pedido);
    }

    HttpResponse<String> envia(String endereco, Map<String, String> campos) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create(endereco))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulario(campos))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static String formulario(Map<String, String> campos) {
        return campos.entrySet().stream()
                .map(campo -> campo.getKey() + "=" + URLEncoder.encode(campo.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static String aleatorio() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * O Keycloak marca os cookies da tela de login como Secure. O navegador os manda a localhost mesmo por http, mas o
     * CookieManager do Java não: sem eles, o formulário volta 400. Aqui só se fala com o Keycloak de teste.
     */
    private static final class Cookies extends CookieHandler {

        private final Map<String, String> guardados = new LinkedHashMap<>();

        @Override
        public synchronized Map<String, List<String>> get(URI endereco, Map<String, List<String>> cabecalhos) {
            if (guardados.isEmpty()) {
                return Map.of();
            }
            return Map.of("Cookie", List.of(guardados.entrySet().stream()
                    .map(cookie -> cookie.getKey() + "=" + cookie.getValue()).collect(Collectors.joining("; "))));
        }

        @Override
        public synchronized void put(URI endereco, Map<String, List<String>> cabecalhos) {
            cabecalhos.forEach((nome, valores) -> {
                if ("Set-Cookie".equalsIgnoreCase(nome)) {
                    valores.stream().flatMap(valor -> HttpCookie.parse(valor).stream()).forEach(this::guarda);
                }
            });
        }

        private void guarda(HttpCookie cookie) {
            if (cookie.getMaxAge() == 0 || cookie.getValue().isEmpty()) {
                guardados.remove(cookie.getName());
            } else {
                guardados.put(cookie.getName(), cookie.getValue());
            }
        }
    }
}
