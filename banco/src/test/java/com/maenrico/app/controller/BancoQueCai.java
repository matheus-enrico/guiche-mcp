package com.maenrico.app.controller;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Fica entre a aplicação e o PostgreSQL da esteira, para derrubar a conexão sem mexer no banco dos outros testes. */
final class BancoQueCai {

    private final URI banco = URI.create(System.getenv("SPRING_DATASOURCE_URL").substring("jdbc:".length()));
    private final List<Socket> conexoes = new CopyOnWriteArrayList<>();
    private final int porta;
    private ServerSocket entrada;

    BancoQueCai() throws IOException {
        entrada = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        porta = entrada.getLocalPort();
        atende(entrada);
    }

    String url() {
        return "jdbc:postgresql://localhost:" + porta + banco.getPath();
    }

    /** Corta as conexões abertas e recusa as novas. */
    void cai() throws IOException {
        entrada.close();
        for (Socket conexao : conexoes) {
            conexao.close();
        }
        conexoes.clear();
    }

    void volta() throws IOException {
        if (entrada.isClosed()) {
            entrada = new ServerSocket(porta, 50, InetAddress.getLoopbackAddress());
            atende(entrada);
        }
    }

    private void atende(ServerSocket aberta) {
        Thread.ofVirtual().start(() -> {
            try {
                while (true) {
                    Socket cliente = aberta.accept();
                    Socket servidor = new Socket(banco.getHost(), banco.getPort() < 0 ? 5432 : banco.getPort());
                    conexoes.addAll(List.of(cliente, servidor));
                    copia(cliente, servidor);
                    copia(servidor, cliente);
                }
            } catch (IOException caiu) {
                // É o que cai() provoca.
            }
        });
    }

    private static void copia(Socket de, Socket para) {
        Thread.ofVirtual().start(() -> {
            try (de; para) {
                de.getInputStream().transferTo(para.getOutputStream());
            } catch (IOException caiu) {
                // É o que cai() provoca.
            }
        });
    }
}
