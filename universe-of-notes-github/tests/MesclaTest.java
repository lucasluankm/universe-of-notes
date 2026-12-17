import com.lucas.whatwasplaying.MesclaRadar;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Testes da mescla do Radar: semente embutida vazia (v2.23) +
 * cenario sintetico em escala (224 plays) e 3 plays locais.
 */
public class MesclaTest {
    static int ok = 0;
    static void check(boolean cond, String nome) {
        if (!cond) throw new AssertionError("FALHOU: " + nome);
        ok++; System.out.println("ok - " + nome);
    }
    static MesclaRadar.Item item(String m, String a, long ms, String fonte) {
        MesclaRadar.Item i = new MesclaRadar.Item(m, a, ms);
        i.fonte = fonte; return i;
    }
    static String desescapar(String s) {
        return s.replace("\\\"", "\"").replace("\\/", "/")
                .replace("\\n", "\n").replace("\\\\", "\\");
    }
    static List<MesclaRadar.Item> lerExportado(String caminho) throws Exception {
        String json = new String(Files.readAllBytes(Paths.get(caminho)),
                StandardCharsets.UTF_8);
        List<MesclaRadar.Item> lista = new ArrayList<>();
        Matcher m = Pattern.compile(
            "\"musica\": \"((?:[^\"\\\\]|\\\\.)*)\",\\s*"
            + "\"artista\": \"((?:[^\"\\\\]|\\\\.)*)\""
            + ".*?\"inicio_ms\": (\\d+)", Pattern.DOTALL).matcher(json);
        while (m.find()) {
            MesclaRadar.Item i = item(desescapar(m.group(1)),
                    desescapar(m.group(2)), Long.parseLong(m.group(3)), "conta");
            lista.add(i);
        }
        return lista;
    }

    public static void main(String[] args) throws Exception {
        long t0 = 1797266000000L; // instante qualquer
        // mesma reprodução vista pelas duas testemunhas
        MesclaRadar.Plano p1 = MesclaRadar.planejar(
            Arrays.asList(item("Freak On a Leash", "Korn", t0, "celular")),
            Arrays.asList(item("Freak On a Leash", "Korn", t0 + 90000, "conta")));
        check(p1.inserir.isEmpty() && p1.duplicatas == 1
                && p1.enriquecer.size() == 1,
                "mesma play celular+conta nao duplica e enriquece a local");

        // replay real fora da janela conta de novo
        MesclaRadar.Plano p2 = MesclaRadar.planejar(
            Arrays.asList(item("traitor", "Olivia Rodrigo", t0, "celular")),
            Arrays.asList(item("traitor", "Olivia Rodrigo",
                    t0 + 40L * 60 * 1000, "conta")));
        check(p2.inserir.size() == 1 && p2.duplicatas == 0,
                "replay 40 min depois e play nova");

        // casamento um-para-um: 2 importadas perto de 1 local
        MesclaRadar.Plano p3 = MesclaRadar.planejar(
            Arrays.asList(item("cardigan", "Taylor Swift", t0, "celular")),
            Arrays.asList(item("cardigan", "Taylor Swift", t0 + 60000, "conta"),
                          item("cardigan", "Taylor Swift", t0 + 180000, "conta")));
        check(p3.duplicatas == 1 && p3.inserir.size() == 1,
                "casamento um-para-um nao engole a segunda play");

        // acento/caixa nao impedem o casamento
        MesclaRadar.Plano p4 = MesclaRadar.planejar(
            Arrays.asList(item("Quem É Esse? - Ao Vivo", "Julliany Souza", t0, "celular")),
            Arrays.asList(item("quem e esse? - ao vivo", "julliany souza", t0 + 60000, "conta")));
        check(p4.duplicatas == 1, "normalizacao de acento e caixa");

        // semente embutida vazia (v2.23, sem dados pessoais)
        List<MesclaRadar.Item> exportado = lerExportado(args[0]);
        System.out.println("semente: " + exportado.size() + " plays");
        check(exportado.isEmpty(), "semente embutida vazia");

        // mescla sintetica em escala: 224 importadas, reimportar nao duplica
        List<MesclaRadar.Item> sintetico = new ArrayList<>();
        for (int i = 0; i < 224; i++) {
            sintetico.add(item("Musica " + i, "Artista " + (i % 20),
                    t0 + i * 240000L, "conta"));
        }
        MesclaRadar.Plano vazio = MesclaRadar.planejar(
                new ArrayList<>(), sintetico);
        check(vazio.inserir.size() == 224 && vazio.duplicatas == 0,
                "primeira importacao insere as 224 sinteticas");
        MesclaRadar.Plano deNovo = MesclaRadar.planejar(sintetico, sintetico);
        check(deNovo.inserir.isEmpty() && deNovo.duplicatas == 224,
                "reimportar o mesmo arquivo nao duplica nada");

        // 3 locais contra o sintetico: 2 casam, 1 so do celular
        long freak = sintetico.get(10).inicioMs;
        List<MesclaRadar.Item> locais = Arrays.asList(
            item("Musica 10", "Artista 10", freak - 30000, "celular"),
            item("Musica 11", "Artista 11", freak + 240000 + 30000, "celular"),
            item("So do celular", "Alguem", freak + 40000, "celular"));
        MesclaRadar.Plano mescla = MesclaRadar.planejar(locais, sintetico);
        System.out.println("mescla com 3 locais: inserir=" + mescla.inserir.size()
                + " duplicatas=" + mescla.duplicatas
                + " enriquecer=" + mescla.enriquecer.size());
        check(mescla.duplicatas == 2 && mescla.enriquecer.size() == 2
                && mescla.inserir.size() == 222,
                "3 locais: 2 casam, 222 entram, total 225 sem duplicar");

        System.out.println("MesclaTest: " + ok + " verificacoes OK");
    }
}
