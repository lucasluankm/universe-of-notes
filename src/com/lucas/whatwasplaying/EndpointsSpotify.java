package com.lucas.whatwasplaying;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Caminhos da Web API depois das restrições de fevereiro/2026 do
 * modo de desenvolvimento (app pessoal do Lucas): o endpoint antigo
 * de faixas da playlist foi renomeado para /items e o de músicas
 * populares do artista foi removido (403). Não é escopo faltando:
 * playlist-read-private/collaborative já eram pedidos. Para o
 * artista, o substituto possível é a busca por faixa do artista.
 */
public class EndpointsSpotify {
    public static String faixasPlaylist(String id, int limite, int offset) {
        return "/playlists/" + id + "/items?limit=" + limite
                + "&offset=" + offset;
    }
    public static String buscaFaixasArtista(String nome) {
        String q = "artist:\"" + (nome == null ? "" : nome) + "\"";
        try {
            return "/search?q=" + URLEncoder.encode(q, "UTF-8")
                    + "&type=track&market=BR&limit=10";
        } catch (UnsupportedEncodingException e) {
            return "/search?q=" + q + "&type=track&market=BR&limit=10";
        }
    }
    /** Busca da faixa exata para achar a capa do álbum (v2.11). */
    public static String buscaFaixa(String musica, String artista) {
        String q = "track:\"" + (musica == null ? "" : musica) + "\""
                + (artista == null || artista.isEmpty() ? ""
                        : " artist:\"" + artista + "\"");
        try {
            return "/search?q=" + URLEncoder.encode(q, "UTF-8")
                    + "&type=track&market=BR&limit=10";
        } catch (UnsupportedEncodingException e) {
            return "/search?q=" + q + "&type=track&market=BR&limit=10";
        }
    }
    /** Busca do artista para a foto redonda do Wrapped (v2.19). */
    public static String buscaArtista(String nome) {
        String q = nome == null ? "" : nome;
        try {
            return "/search?q=" + URLEncoder.encode(q, "UTF-8")
                    + "&type=artist&market=BR&limit=10";
        } catch (UnsupportedEncodingException e) {
            return "/search?q=" + q + "&type=artist&market=BR&limit=10";
        }
    }
    /** Erro curto e amigável, sem URL técnica gigante na tela. */
    public static String mensagemErro(int codigo) {
        if (codigo == 401 || codigo == 403)
            return "o Spotify recusou o pedido (" + codigo + "). "
                    + "Se continuar, reconecte o Spotify em Mais > "
                    + "Atualizações > Spotify ao vivo.";
        if (codigo == 404) return "o Spotify não achou isso (404).";
        if (codigo == 429)
            return "o Spotify pediu para esperar um pouco (429). "
                    + "Tente de novo daqui a pouco.";
        if (codigo >= 500)
            return "o Spotify tropeçou do lado dele (" + codigo
                    + "). Tente de novo daqui a pouco.";
        return "o Spotify respondeu " + codigo + ".";
    }
}
