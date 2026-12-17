package com.lucas.whatwasplaying;

import java.text.Normalizer;
import java.util.Locale;

/** Escolha de capa do Radar (v2.11), Java puro e testado. */
public class CapasRadar {
    public static String normalizar(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim().replaceAll(" +", " ");
        return n;
    }
    public static String chaveFaixa(String musica, String artista) {
        return normalizar(musica) + "|" + normalizar(artista);
    }
    public static String chaveAlbum(String album, String artista) {
        return normalizar(album) + "|" + normalizar(artista);
    }
    public static boolean utilizavel(String capa) {
        return capa != null && !capa.trim().isEmpty();
    }
    /** Primeira capa boa na ordem: própria, mesma faixa, mesmo
     *  álbum, snapshot (faixa), snapshot (álbum), contexto álbum. */
    public static String escolher(String... candidatas) {
        if (candidatas != null) for (String c : candidatas)
            if (utilizavel(c)) return c.trim();
        return "";
    }
    /** Busca do Spotify só vale se título e artista combinarem. */
    public static boolean combina(String musica, String artista,
                                  String achada, String artistaAchado) {
        String m = normalizar(musica), a = normalizar(artista);
        String fm = normalizar(achada), fa = normalizar(artistaAchado);
        boolean titulo = !m.isEmpty() && (m.equals(fm)
                || fm.startsWith(m + " ") || m.startsWith(fm + " "));
        boolean quem = a.isEmpty() || fa.isEmpty()
                || a.equals(fa) || fa.contains(a) || a.contains(fa);
        return titulo && quem;
    }
}
