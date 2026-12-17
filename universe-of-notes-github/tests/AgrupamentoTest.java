import com.lucas.whatwasplaying.AgrupamentoRadar;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Testes do agrupamento por origem (v1.6): álbum puro, playlist,
 * perfil (incluindo lista Popular), avulsas conservadoras, silêncio
 * de 45 min, recentes=5 e a semente embutida vazia (v2.23).
 */
public class AgrupamentoTest {
    static int ok = 0;
    static void check(boolean cond, String nome) {
        if (!cond) throw new AssertionError("FALHOU: " + nome);
        ok++; System.out.println("ok - " + nome);
    }
    static final long MIN = 60000L;
    static AgrupamentoRadar.Item item(String musica, String artista,
            String album, long min, String tipo, String nome, String uri) {
        AgrupamentoRadar.Item i = new AgrupamentoRadar.Item(
                musica, artista, album, min * MIN);
        i.contextoTipo = tipo; i.contextoNome = nome; i.contextoUri = uri;
        return i;
    }
    static AgrupamentoRadar.Item semContexto(String musica, String artista,
            String album, long min) {
        return item(musica, artista, album, min, "", "", "");
    }

    public static void main(String[] args) throws Exception {
        // álbum explícito puro: só faixas daquele álbum; trocou, separou
        List<AgrupamentoRadar.Sessao> album = AgrupamentoRadar.agrupar(Arrays.asList(
            item("Bleed", "Angel Dust", "Bleed", 0, "MUSIC", "Bleed", "spotify:album:AAA"),
            item("Black Rain", "Angel Dust", "Bleed", 4, "MUSIC", "Bleed", "spotify:album:AAA"),
            item("Outra", "X", "Outro Disco", 8, "MUSIC", "Outro Disco", "spotify:album:BBB")));
        check(album.size() == 2 && album.get(1).tipo.equals("album")
                && album.get(1).plays.size() == 2
                && album.get(1).titulo.equals("Bleed"),
                "album explicito puro, sem misturar outro album");

        // playlist explícita mesmo com álbuns diferentes nas faixas
        List<AgrupamentoRadar.Sessao> playlist = AgrupamentoRadar.agrupar(Arrays.asList(
            item("Walk", "Pantera", "Vulgar", 0, "PLAYLIST", "90s Metal", "spotify:playlist:P1"),
            item("Freak On a Leash", "Korn", "Follow", 5, "PLAYLIST", "90s Metal", "spotify:playlist:P1")));
        check(playlist.size() == 1 && playlist.get(0).tipo.equals("playlist")
                && playlist.get(0).plays.size() == 2,
                "playlist agrupa faixas de albuns diferentes");

        // perfil: lista Popular (UNSPECIFIED) + página do artista = 1 sessão
        List<AgrupamentoRadar.Sessao> perfil = AgrupamentoRadar.agrupar(Arrays.asList(
            item("Espresso", "Sabrina Carpenter", "", 0, "UNSPECIFIED",
                    "Sabrina Carpenter Popular",
                    "spotify:list:popular-release-segments-main-roles:artist_X"),
            item("Nonsense", "Sabrina Carpenter", "", 4, "ARTIST",
                    "Sabrina Carpenter Popular",
                    "spotify:list:popular-release-segments-main-roles:artist_X"),
            item("Feather", "Sabrina Carpenter", "", 8, "ARTIST",
                    "Sabrina Carpenter", "spotify:artist:X")));
        check(perfil.size() == 1 && perfil.get(0).tipo.equals("perfil")
                && perfil.get(0).plays.size() == 3
                && perfil.get(0).titulo.equals("Sabrina Carpenter"),
                "lista Popular e pagina do artista sao a mesma sessao de perfil");

        // sem contexto: 2+ faixas do mesmo álbum = álbum inferido
        List<AgrupamentoRadar.Sessao> inferido = AgrupamentoRadar.agrupar(Arrays.asList(
            semContexto("the 1", "Taylor Swift", "folklore", 0),
            semContexto("cardigan", "Taylor Swift", "folklore", 4),
            semContexto("exile", "Taylor Swift", "folklore", 8)));
        check(inferido.size() == 1 && inferido.get(0).tipo.equals("album")
                && !inferido.get(0).explicita,
                "album inferido por faixas consecutivas do mesmo disco");

        // sem contexto, álbuns variados: avulsas juntas, sem inventar álbum
        List<AgrupamentoRadar.Sessao> avulsas = AgrupamentoRadar.agrupar(Arrays.asList(
            semContexto("A", "X", "Disco 1", 0),
            semContexto("B", "Y", "Disco 2", 4),
            semContexto("C", "Z", "", 8)));
        check(avulsas.size() == 1 && avulsas.get(0).tipo.equals("avulsa")
                && avulsas.get(0).plays.size() == 3,
                "faixas isoladas de albuns diferentes sao avulsas, nao albuns");

        // play sem contexto NÃO entra numa playlist explícita vizinha
        List<AgrupamentoRadar.Sessao> mista = AgrupamentoRadar.agrupar(Arrays.asList(
            item("Walk", "Pantera", "Vulgar", 0, "PLAYLIST", "90s Metal", "spotify:playlist:P1"),
            semContexto("Solta", "Alguém", "Disco", 4)));
        check(mista.size() == 2, "sem contexto nao contamina playlist explicita");

        // silêncio > 45 min separa mesmo a mesma playlist
        List<AgrupamentoRadar.Sessao> silencio = AgrupamentoRadar.agrupar(Arrays.asList(
            item("Walk", "Pantera", "", 0, "PLAYLIST", "90s Metal", "spotify:playlist:P1"),
            item("Walk", "Pantera", "", 120, "PLAYLIST", "90s Metal", "spotify:playlist:P1")));
        check(silencio.size() == 2, "silencio maior que 45 min separa sessoes");

        // recentes: 5 fechado, mais aberto, nunca além do total
        check(AgrupamentoRadar.quantosRecentes(224, false) == 5,
                "recentes fechado mostra 5");
        check(AgrupamentoRadar.quantosRecentes(224, true) == 30,
                "recentes aberto mostra mais (30)");
        check(AgrupamentoRadar.quantosRecentes(3, true) == 3,
                "recentes nunca passa do total");

        // semente embutida vazia (v2.23, sem dados pessoais)
        if (args.length > 0) {
            List<AgrupamentoRadar.Item> reais = lerReais(args[0]);
            check(reais.isEmpty(), "semente embutida vazia");
        }

        System.out.println("AgrupamentoTest: " + ok + " verificacoes OK");
    }

    static String campo(String trecho, String nome) {
        Matcher m = Pattern.compile("\"" + nome + "\": \"((?:[^\"\\\\]|\\\\.)*)\"")
                .matcher(trecho);
        return m.find() ? m.group(1).replace("\\\"", "\"") : "";
    }
    static List<AgrupamentoRadar.Item> lerReais(String caminho) throws Exception {
        String json = new String(Files.readAllBytes(Paths.get(caminho)),
                StandardCharsets.UTF_8);
        List<AgrupamentoRadar.Item> lista = new ArrayList<>();
        for (String trecho : json.split("\"musica\": \"")) {
            if (!trecho.contains("\"inicio_ms\"")) continue;
            Matcher ms = Pattern.compile("\"inicio_ms\": (\\d+)").matcher(trecho);
            if (!ms.find()) continue;
            AgrupamentoRadar.Item i = new AgrupamentoRadar.Item(
                    trecho.substring(0, trecho.indexOf('"')),
                    campo(trecho, "artista"), campo(trecho, "album"),
                    Long.parseLong(ms.group(1)));
            i.contextoTipo = campo(trecho, "contexto_tipo");
            i.contextoNome = campo(trecho, "contexto_nome");
            i.contextoUri = campo(trecho, "contexto_uri");
            lista.add(i);
        }
        return lista;
    }
}
