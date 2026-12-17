package com.lucas.whatwasplaying;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Leitura do histórico estendido do Spotify (v2.19), Java puro e
 * testado com o arquivo real (16.019 plays) — sem depender do
 * org.json do Android, para o mesmo parser rodar no teste JVM.
 *
 * Formatos aceitos:
 *  - endsong / Streaming_History_Audio_*.json:
 *    ts, ms_played, master_metadata_track_name,
 *    master_metadata_album_artist_name,
 *    master_metadata_album_album_name, spotify_track_uri;
 *  - formato antigo: endTime, msPlayed, trackName, artistName.
 *
 * Duplicatas dentro do próprio arquivo (mesmo ts + música +
 * ms_played, a mesma chave UNIQUE do banco) são contadas e
 * descartadas aqui; contra o banco, quem deduplica é o
 * CONFLICT_IGNORE da inserção em lote.
 */
public class HistoricoImport {

    public static class Entrada {
        public long tsMs, msTocado;
        public String musica, artista, album, uri;
    }

    public static class Resultado {
        public final List<Entrada> entradas = new ArrayList<>();
        public int totalObjetos, ignoradas, duplicadasNoArquivo;
    }

    public static Resultado analisar(String json) {
        if (json == null) throw new IllegalArgumentException("arquivo vazio");
        if (json.startsWith("\uFEFF")) json = json.substring(1);
        Leitor leitor = new Leitor(json);
        leitor.espacos();
        leitor.esperar('[');
        Resultado r = new Resultado();
        Set<String> vistas = new HashSet<>();
        leitor.espacos();
        if (leitor.consumir(']')) return r;
        while (true) {
            leitor.espacos();
            Map<String, Object> objeto = leitor.objeto();
            r.totalObjetos++;
            Entrada e = converter(objeto);
            if (e == null) {
                r.ignoradas++;
            } else {
                String chave = e.tsMs + "|" + e.musica + "|" + e.msTocado;
                if (!vistas.add(chave)) r.duplicadasNoArquivo++;
                else r.entradas.add(e);
            }
            leitor.espacos();
            if (leitor.consumir(']')) break;
            leitor.esperar(',');
        }
        return r;
    }

    private static Entrada converter(Map<String, Object> o) {
        String musica = texto(o, "master_metadata_track_name");
        if (musica.isEmpty()) musica = texto(o, "trackName");
        if (musica.isEmpty() || "null".equals(musica)) return null;
        String ts = texto(o, "ts");
        if (ts.isEmpty()) ts = texto(o, "endTime");
        long tsMs = analisarData(ts);
        if (tsMs <= 0) return null;
        Entrada e = new Entrada();
        e.musica = musica;
        e.artista = texto(o, "master_metadata_album_artist_name");
        if (e.artista.isEmpty()) e.artista = texto(o, "artistName");
        e.album = texto(o, "master_metadata_album_album_name");
        e.uri = texto(o, "spotify_track_uri");
        e.tsMs = tsMs;
        e.msTocado = numero(o, "ms_played");
        if (!o.containsKey("ms_played")) e.msTocado = numero(o, "msPlayed");
        return e;
    }

    private static String texto(Map<String, Object> o, String chave) {
        Object v = o.get(chave);
        return v instanceof String ? ((String) v).trim() : "";
    }

    private static long numero(Map<String, Object> o, String chave) {
        Object v = o.get(chave);
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    /** Datas do endsong (ISO UTC) e do formato antigo. */
    static long analisarData(String ts) {
        if (ts == null || ts.trim().isEmpty()) return -1;
        String[] padroes = {
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
        };
        for (String padrao : padroes) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(padrao, Locale.US);
                f.setLenient(false);
                if (!padrao.contains("XXX"))
                    f.setTimeZone(TimeZone.getTimeZone("UTC"));
                return f.parse(ts.trim()).getTime();
            } catch (Exception ignored) { }
        }
        return -1;
    }

    /** Leitor JSON mínimo: array de objetos planos (valores
     *  aninhados são lidos e descartados, sem quebrar). */
    private static class Leitor {
        private final String s;
        private int i;
        Leitor(String s) { this.s = s; }

        void espacos() {
            while (i < s.length() && s.charAt(i) <= ' ') i++;
        }
        boolean consumir(char c) {
            if (i < s.length() && s.charAt(i) == c) { i++; return true; }
            return false;
        }
        void esperar(char c) {
            if (!consumir(c))
                throw new IllegalArgumentException(
                        "JSON inesperado na posição " + i);
        }
        Map<String, Object> objeto() {
            esperar('{');
            Map<String, Object> mapa = new LinkedHashMap<>();
            espacos();
            if (consumir('}')) return mapa;
            while (true) {
                espacos();
                String chave = cadeia();
                espacos();
                esperar(':');
                mapa.put(chave, valor());
                espacos();
                if (consumir('}')) return mapa;
                esperar(',');
            }
        }
        private Object valor() {
            espacos();
            if (i >= s.length())
                throw new IllegalArgumentException("JSON cortado");
            char c = s.charAt(i);
            if (c == '"') return cadeia();
            if (c == '{') return objeto();
            if (c == '[') {
                i++;
                List<Object> lista = new ArrayList<>();
                espacos();
                if (consumir(']')) return lista;
                while (true) {
                    lista.add(valor());
                    espacos();
                    if (consumir(']')) return lista;
                    esperar(',');
                }
            }
            int inicio = i;
            while (i < s.length() && ",}] \t\r\n".indexOf(s.charAt(i)) < 0) i++;
            String bruto = s.substring(inicio, i);
            if ("null".equals(bruto) || bruto.isEmpty()) return null;
            if ("true".equals(bruto)) return Boolean.TRUE;
            if ("false".equals(bruto)) return Boolean.FALSE;
            try {
                return Long.valueOf(bruto);
            } catch (NumberFormatException e) {
                try { return Double.valueOf(bruto); }
                catch (NumberFormatException e2) { return bruto; }
            }
        }
        private String cadeia() {
            esperar('"');
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                if (i >= s.length()) break;
                char esc = s.charAt(i++);
                switch (esc) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        if (i + 4 <= s.length()) {
                            try {
                                sb.append((char) Integer.parseInt(
                                        s.substring(i, i + 4), 16));
                            } catch (NumberFormatException ignored) { }
                            i += 4;
                        }
                        break;
                    default: sb.append(esc); break;
                }
            }
            throw new IllegalArgumentException("texto JSON sem fechar");
        }
    }
}
