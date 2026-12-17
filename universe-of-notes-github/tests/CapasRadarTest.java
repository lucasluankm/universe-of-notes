import com.lucas.whatwasplaying.CapasRadar;
import com.lucas.whatwasplaying.EndpointsSpotify;

public class CapasRadarTest {
    static int n = 0;
    static void ok(boolean c, String m) {
        n++; if (!c) throw new AssertionError(m);
    }
    public static void main(String[] a) {
        ok(CapasRadar.chaveFaixa("drivers license", "Olivia Rodrigo")
            .equals(CapasRadar.chaveFaixa("Drivers License", "olivia rodrigo")),
            "chave faixa normalizada v2.11");
        ok(CapasRadar.chaveAlbum("SOUR", "Olivia Rodrigo")
            .contains("sour|olivia"), "chave album v2.11");
        ok("http://x/c.jpg".equals(CapasRadar.escolher(
            null, "", " http://x/c.jpg ", "http://y/d.jpg")),
            "primeira capa boa v2.11");
        ok(CapasRadar.escolher(null, "", " ").isEmpty(),
            "sem capa reserva v2.11");
        ok(CapasRadar.combina("brutal", "Olivia Rodrigo",
            "brutal", "Olivia Rodrigo"), "busca combina v2.11");
        ok(!CapasRadar.combina("brutal", "Olivia Rodrigo",
            "brutal", "Outro Artista"), "artista errado nao v2.11");
        ok(!CapasRadar.combina("brutal", "Olivia Rodrigo",
            "traitor", "Olivia Rodrigo"), "titulo errado nao v2.11");
        ok(EndpointsSpotify.buscaFaixa("brutal", "Olivia Rodrigo")
            .contains("type=track")
            && EndpointsSpotify.buscaFaixa("brutal", "Olivia Rodrigo")
                .contains("limit=10"), "busca faixa capa v2.11");
        System.out.println("CapasRadarTest OK (" + n + " verificacoes)");
    }
}
