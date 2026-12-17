package com.lucas.whatwasplaying;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * OAuth 2.0 Authorization Code + PKCE (RFC 7636), em Java puro.
 *
 * Por que PKCE? Um app instalado no celular não consegue guardar um
 * "client secret" em segredo (qualquer um pode abrir o APK e ler).
 * O PKCE troca o segredo por uma prova descartável: o app inventa um
 * código aleatório (verifier), manda só o resumo dele (challenge) na
 * hora de pedir autorização, e apresenta o código original na hora de
 * trocar pelo token. Quem interceptar o caminho não consegue reusar.
 *
 * Resultado prático para Lucas: ele só precisa do Client ID público do
 * app que ele mesmo criar no Spotify for Developers. NUNCA pedimos a
 * senha dele nem o client secret — eles não entram neste app.
 */
public class Pkce {

    /** Para onde o Spotify devolve o navegador depois do login. */
    public static final String REDIRECT_URI = "whatwasplaying://callback";

    /**
     * Permissões pedidas ao Spotify: só leitura (Biblioteca ao
     * vivo e faixas para ver dentro do app). Sem permissão de
     * controlar reprodução — o app não toca nada (v2.18).
     */
    public static final String ESCOPOS =
            "playlist-read-private playlist-read-collaborative "
            + "user-library-read user-follow-read user-top-read";

    private static final char[] ALFABETO =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
                    .toCharArray();

    /** Código aleatório de 64 caracteres (o "segredo descartável"). */
    public static String gerarVerifier() {
        SecureRandom aleatorio = new SecureRandom();
        StringBuilder sb = new StringBuilder(64);
        for (int i = 0; i < 64; i++) {
            sb.append(ALFABETO[aleatorio.nextInt(ALFABETO.length)]);
        }
        return sb.toString();
    }

    /** Challenge = base64url(SHA-256(verifier)), sem padding. */
    public static String challenge(String verifier) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] resumo = sha.digest(verifier.getBytes("US-ASCII"));
            return base64Url(resumo);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    static String base64Url(byte[] dados) {
        final char[] tabela =
                "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
                        .toCharArray();
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i + 3 <= dados.length) {
            int n = ((dados[i] & 0xff) << 16) | ((dados[i + 1] & 0xff) << 8)
                    | (dados[i + 2] & 0xff);
            sb.append(tabela[(n >> 18) & 63]).append(tabela[(n >> 12) & 63])
              .append(tabela[(n >> 6) & 63]).append(tabela[n & 63]);
            i += 3;
        }
        int resto = dados.length - i;
        if (resto == 1) {
            int n = (dados[i] & 0xff) << 16;
            sb.append(tabela[(n >> 18) & 63]).append(tabela[(n >> 12) & 63]);
        } else if (resto == 2) {
            int n = ((dados[i] & 0xff) << 16) | ((dados[i + 1] & 0xff) << 8);
            sb.append(tabela[(n >> 18) & 63]).append(tabela[(n >> 12) & 63])
              .append(tabela[(n >> 6) & 63]);
        }
        return sb.toString();
    }

    /** URL que abre no navegador para Lucas autorizar no Spotify. */
    public static String urlAutorizacao(String clientId, String verifier,
                                        String estado) {
        return "https://accounts.spotify.com/authorize"
                + "?client_id=" + codificar(clientId)
                + "&response_type=code"
                + "&redirect_uri=" + codificar(REDIRECT_URI)
                + "&code_challenge_method=S256"
                + "&code_challenge=" + codificar(challenge(verifier))
                + "&scope=" + codificar(ESCOPOS)
                + "&state=" + codificar(estado);
    }

    /** Corpo do POST que troca o código pelo token (sem client secret). */
    public static String corpoTrocaToken(String clientId, String codigo,
                                        String verifier) {
        return "grant_type=authorization_code"
                + "&code=" + codificar(codigo)
                + "&redirect_uri=" + codificar(REDIRECT_URI)
                + "&client_id=" + codificar(clientId)
                + "&code_verifier=" + codificar(verifier);
    }

    /** Corpo do POST que renova o token vencido. */
    public static String corpoRenovacao(String clientId, String refreshToken) {
        return "grant_type=refresh_token"
                + "&refresh_token=" + codificar(refreshToken)
                + "&client_id=" + codificar(clientId);
    }

    static String codificar(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }
}
