package com.lucas.whatwasplaying;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Agregação do Wrapped (v2.19), Java puro e testado.
 *
 * Fonte: histórico estendido importado, só plays de 30s ou mais —
 * como já era no Wrapped antigo. O Radar NÃO entra aqui: ele
 * sobrepõe o mesmo período do histórico e somar os dois contaria
 * a mesma audição duas vezes.
 *
 * Períodos: "mes" (mês corrente), "ano" (ano corrente) e "sempre".
 * Se o mês/ano corrente ainda não tem nenhuma play qualificada
 * (ex.: histórico importado termina no mês passado), o período
 * ancora no mês/ano da play mais recente — e a tela rotula esse
 * mês/ano de verdade, nunca finge que é o corrente.
 */
public class WrappedDados {

    public static final long MINIMO_MS = 30000L;

    /** Uma play do histórico importado. */
    public static class Entrada {
        public long tsMs, msTocado;
        public String musica, artista, album, uri;
        public Entrada(long tsMs, long msTocado, String musica,
                       String artista, String album, String uri) {
            this.tsMs = tsMs; this.msTocado = msTocado;
            this.musica = musica; this.artista = artista;
            this.album = album; this.uri = uri;
        }
    }

    /** Linha do ranking (música, artista ou álbum). */
    public static class Item {
        public String titulo, artista, album, uri;
        /** Faixa de exemplo (capa do álbum/artista via faixa). */
        public String faixaExemplo, artistaExemplo, uriExemplo;
        public int plays;
        public long ms;
        public long minutos() { return ms / 60000L; }
    }

    public static class Resultado {
        public String periodo;
        /** Ano/mês de referência do período (mês 1–12; 0 em "sempre"). */
        public int anoRef, mesRef;
        public int totalPlays;
        public long totalMs;
        public final List<Item> musicas = new ArrayList<>();
        public final List<Item> artistas = new ArrayList<>();
        public final List<Item> albuns = new ArrayList<>();
        public long totalMinutos() { return totalMs / 60000L; }
        public boolean vazio() { return totalPlays == 0; }
    }

    public static Resultado calcular(List<Entrada> entradas,
                                     String periodo, long agoraMs) {
        Resultado r = new Resultado();
        r.periodo = periodo == null ? "mes" : periodo;
        List<Entrada> qualificadas = new ArrayList<>();
        long maisRecente = 0;
        if (entradas != null) {
            for (Entrada e : entradas) {
                if (e == null || e.msTocado < MINIMO_MS) continue;
                if (e.musica == null || e.musica.trim().isEmpty()) continue;
                qualificadas.add(e);
                if (e.tsMs > maisRecente) maisRecente = e.tsMs;
            }
        }
        long referencia = agoraMs;
        if (!"sempre".equals(r.periodo)
                && !temNoPeriodo(qualificadas, r.periodo, agoraMs)
                && maisRecente > 0) {
            referencia = maisRecente;
        }
        Calendar ref = Calendar.getInstance();
        ref.setTimeInMillis(referencia);
        r.anoRef = ref.get(Calendar.YEAR);
        r.mesRef = "mes".equals(r.periodo)
                ? ref.get(Calendar.MONTH) + 1 : 0;

        Map<String, Item> porMusica = new LinkedHashMap<>();
        Map<String, Item> porArtista = new LinkedHashMap<>();
        Map<String, Item> porAlbum = new LinkedHashMap<>();
        Calendar c = Calendar.getInstance();
        for (Entrada e : qualificadas) {
            if (!"sempre".equals(r.periodo)) {
                c.setTimeInMillis(e.tsMs);
                if (c.get(Calendar.YEAR) != r.anoRef) continue;
                if ("mes".equals(r.periodo)
                        && c.get(Calendar.MONTH) + 1 != r.mesRef) continue;
            }
            r.totalPlays++;
            r.totalMs += e.msTocado;
            String artista = limpo(e.artista);
            String album = limpo(e.album);

            String chaveMusica = normalizar(e.musica) + "|"
                    + normalizar(artista);
            Item musica = porMusica.get(chaveMusica);
            if (musica == null) {
                musica = new Item();
                musica.titulo = e.musica.trim();
                musica.artista = artista;
                musica.album = album;
                musica.uri = limpo(e.uri);
                porMusica.put(chaveMusica, musica);
            }
            if (musica.uri.isEmpty()) musica.uri = limpo(e.uri);
            if (musica.album.isEmpty()) musica.album = album;
            somar(musica, e);

            if (!artista.isEmpty()) {
                String chave = normalizar(artista);
                Item item = porArtista.get(chave);
                if (item == null) {
                    item = new Item();
                    item.titulo = artista;
                    item.artista = "";
                    porArtista.put(chave, item);
                }
                exemplo(item, e);
                somar(item, e);
            }
            if (!album.isEmpty()) {
                String chave = normalizar(album) + "|"
                        + normalizar(artista);
                Item item = porAlbum.get(chave);
                if (item == null) {
                    item = new Item();
                    item.titulo = album;
                    item.artista = artista;
                    item.album = album;
                    porAlbum.put(chave, item);
                }
                exemplo(item, e);
                somar(item, e);
            }
        }
        r.musicas.addAll(ordenar(porMusica));
        r.artistas.addAll(ordenar(porArtista));
        r.albuns.addAll(ordenar(porAlbum));
        return r;
    }

    private static boolean temNoPeriodo(List<Entrada> lista,
                                        String periodo, long refMs) {
        Calendar ref = Calendar.getInstance();
        ref.setTimeInMillis(refMs);
        Calendar c = Calendar.getInstance();
        for (Entrada e : lista) {
            c.setTimeInMillis(e.tsMs);
            if (c.get(Calendar.YEAR) != ref.get(Calendar.YEAR)) continue;
            if ("mes".equals(periodo)
                    && c.get(Calendar.MONTH) != ref.get(Calendar.MONTH))
                continue;
            return true;
        }
        return false;
    }

    private static void somar(Item item, Entrada e) {
        item.plays++;
        item.ms += e.msTocado;
    }

    private static void exemplo(Item item, Entrada e) {
        if (item.faixaExemplo == null) {
            item.faixaExemplo = e.musica.trim();
            item.artistaExemplo = limpo(e.artista);
            item.uriExemplo = limpo(e.uri);
        }
    }

    private static List<Item> ordenar(Map<String, Item> mapa) {
        List<Item> lista = new ArrayList<>(mapa.values());
        Collections.sort(lista, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                if (a.plays != b.plays) return b.plays - a.plays;
                if (a.ms != b.ms) return a.ms < b.ms ? 1 : -1;
                return a.titulo.compareToIgnoreCase(b.titulo);
            }
        });
        return lista;
    }

    private static String limpo(String s) {
        return s == null ? "" : s.trim();
    }

    private static String normalizar(String s) {
        return limpo(s).toLowerCase(Locale.ROOT);
    }
}
