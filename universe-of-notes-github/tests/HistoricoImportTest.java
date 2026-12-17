import com.lucas.whatwasplaying.HistoricoImport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public class HistoricoImportTest {
    static int n = 0;
    static void ok(boolean c, String m) {
        n++; if (!c) throw new AssertionError(m);
    }
    public static void main(String[] a) throws Exception {
        String json = "["
            + "{\"ts\":\"2026-12-15T00:38:27Z\",\"ms_played\":180000,"
            + "\"master_metadata_track_name\":\"Faixa \\u00e9\","
            + "\"master_metadata_album_artist_name\":\"Artista\","
            + "\"master_metadata_album_album_name\":\"Album\","
            + "\"spotify_track_uri\":\"spotify:track:abc\",\"skipped\":false},"
            // duplicata exata dentro do arquivo
            + "{\"ts\":\"2026-12-15T00:38:27Z\",\"ms_played\":180000,"
            + "\"master_metadata_track_name\":\"Faixa \\u00e9\","
            + "\"master_metadata_album_artist_name\":\"Artista\","
            + "\"master_metadata_album_album_name\":\"Album\","
            + "\"spotify_track_uri\":\"spotify:track:abc\"},"
            // podcast/sem faixa: ignorado
            + "{\"ts\":\"2026-12-15T01:00:00Z\",\"ms_played\":60000,"
            + "\"master_metadata_track_name\":null,"
            + "\"episode_name\":\"ep\"},"
            // formato antigo
            + "{\"endTime\":\"2024-01-02 03:04\",\"msPlayed\":45000,"
            + "\"trackName\":\"Antiga\",\"artistName\":\"Velho\"}"
            + "]";
        HistoricoImport.Resultado r = HistoricoImport.analisar(json);
        ok(r.totalObjetos == 4, "total de objetos");
        ok(r.entradas.size() == 2, "entradas validas sem duplicata");
        ok(r.duplicadasNoArquivo == 1, "duplicata contada");
        ok(r.ignoradas == 1, "sem faixa ignorado");
        ok("spotify:track:abc".equals(r.entradas.get(0).uri),
                "uri capturada p/ capa do Wrapped");
        ok(r.entradas.get(0).musica.contains("é"), "escape unicode");
        ok(r.entradas.get(1).msTocado == 45000, "formato antigo");
        boolean quebrou = false;
        try { HistoricoImport.analisar("{\"nao\":\"array\"}"); }
        catch (IllegalArgumentException e) { quebrou = true; }
        ok(quebrou, "arquivo errado falha alto, nao importa zero calado");

        // Arquivo real do Lucas (se o caminho for passado): só
        // contagens, nenhum título impresso.
        if (a.length > 0) {
            String real = new String(Files.readAllBytes(
                    Paths.get(a[0])), StandardCharsets.UTF_8);
            HistoricoImport.Resultado rr = HistoricoImport.analisar(real);
            long qualificadas = 0, ms = 0;
            for (HistoricoImport.Entrada e : rr.entradas) {
                if (e.msTocado >= 30000) { qualificadas++; ms += e.msTocado; }
                ok(e.uri != null && e.uri.startsWith("spotify:track:"),
                        "uri presente no arquivo real");
            }
            ok(rr.totalObjetos == 16019, "real: 16019 objetos");
            ok(rr.entradas.size() == 16016, "real: 16016 apos dedup");
            ok(rr.duplicadasNoArquivo == 3, "real: 3 duplicatas");
            ok(rr.ignoradas == 0, "real: nenhuma ignorada");
            ok(qualificadas == 14357, "real: 14357 plays >=30s");
            ok(ms / 60000 == 54933, "real: 54933 minutos >=30s");
            System.out.println("HistoricoImportTest arquivo real: "
                    + rr.totalObjetos + " objetos, " + rr.entradas.size()
                    + " entradas, " + qualificadas + " plays >=30s, "
                    + (ms / 60000) + " min");
        }
        System.out.println("HistoricoImportTest OK (" + n + " verificacoes)");
    }
}
