package com.maenrico.app.service;

import com.maenrico.app.model.CodigoContinuacaoRecusadoException;
import com.maenrico.app.model.PosicaoExtrato;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/**
 * Transforma em texto a posição em que uma página do extrato parou, com uma assinatura que a prende à pessoa e à conta.
 * As duas entram só na assinatura: o código não as mostra.
 *
 * <p>A chave é sorteada a cada início e vive só na memória. Um código de antes de reiniciar, ou de outra instância do
 * servidor, é recusado, e a pessoa recomeça a consulta.
 */
@Component
class CodigoContinuacao {

    private static final String ALGORITMO = "HmacSHA256";
    private static final int BYTES_POSICAO = 4 * Long.BYTES;
    /** Os 32 bytes da posição e os 32 da assinatura, em Base64 para URL. */
    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9_-]{86}");

    private final SecretKey chave;

    CodigoContinuacao() throws NoSuchAlgorithmException {
        chave = KeyGenerator.getInstance(ALGORITMO).generateKey();
    }

    String gera(UUID pessoaId, String numero, PosicaoExtrato posicao) {
        return assinado(pessoaId, numero, ByteBuffer.allocate(BYTES_POSICAO)
                .putLong(posicao.dataInicial().toEpochDay()).putLong(posicao.dataFinal().toEpochDay())
                .putLong(posicao.data().toEpochDay()).putLong(posicao.id()).array());
    }

    PosicaoExtrato le(UUID pessoaId, String numero, String codigo) {
        if (!FORMATO.matcher(codigo).matches()) {
            throw new CodigoContinuacaoRecusadoException();
        }
        byte[] posicao = Arrays.copyOf(Base64.getUrlDecoder().decode(codigo), BYTES_POSICAO);
        // Compara o texto, e não os bytes: o Base64 ignora parte do último caractere, e uma troca ali passaria.
        if (!MessageDigest.isEqual(assinado(pessoaId, numero, posicao).getBytes(StandardCharsets.US_ASCII),
                codigo.getBytes(StandardCharsets.US_ASCII))) {
            throw new CodigoContinuacaoRecusadoException();
        }
        ByteBuffer campos = ByteBuffer.wrap(posicao);
        return new PosicaoExtrato(LocalDate.ofEpochDay(campos.getLong()), LocalDate.ofEpochDay(campos.getLong()),
                LocalDate.ofEpochDay(campos.getLong()), campos.getLong());
    }

    private String assinado(UUID pessoaId, String numero, byte[] posicao) {
        try {
            Mac assinatura = Mac.getInstance(ALGORITMO);
            assinatura.init(chave);
            assinatura.update(posicao);
            assinatura.update((pessoaId + " " + numero).getBytes(StandardCharsets.UTF_8));
            byte[] codigo = ByteBuffer.allocate(BYTES_POSICAO + assinatura.getMacLength())
                    .put(posicao).put(assinatura.doFinal()).array();
            return Base64.getUrlEncoder().withoutPadding().encodeToString(codigo);
        } catch (GeneralSecurityException semOAlgoritmo) {
            throw new IllegalStateException("Não foi possível assinar o código de continuação.", semOAlgoritmo);
        }
    }
}
