import com.lucas.whatwasplaying.AtualizacaoGithub;
import java.net.URL;
import java.util.Arrays;

public class AtualizacaoGithubTest {
    static int n = 0;
    static void ok(boolean c, String m) {
        n++; if (!c) throw new AssertionError(m);
    }
    public static void main(String[] a) throws Exception {
        ok(AtualizacaoGithub.compararVersoes("v2.20", "2.19") > 0, "v2.20 maior");
        ok(AtualizacaoGithub.compararVersoes("v2.19", "2.19") == 0, "igual");
        ok(AtualizacaoGithub.compararVersoes("2.9", "2.19") < 0, "2.9 menor que 2.19");
        ok(AtualizacaoGithub.compararVersoes("v3", "2.19") > 0, "v3 maior");
        ok(AtualizacaoGithub.compararVersoes("", "2.19") < 0, "tag vazia nao atualiza");
        String base = "https://github.com/lucasluankm/universe-of-notes"
                + "/releases/download/v2.20/";
        ok((base + "UniverseOfNotes-v2.20.apk").equals(
                AtualizacaoGithub.escolherApk(
                    Arrays.asList("notas.txt", "outro.apk",
                            "UniverseOfNotes-v2.20.apk"),
                    Arrays.asList(base + "notas.txt", base + "outro.apk",
                            base + "UniverseOfNotes-v2.20.apk"))),
                "prefere asset do app");
        ok(AtualizacaoGithub.escolherApk(
                Arrays.asList("UniverseOfNotes-v2.20.apk"),
                Arrays.asList("https://exemplo.com/UniverseOfNotes-v2.20.apk"))
                == null, "host estranho recusado");
        ok(AtualizacaoGithub.escolherApk(
                Arrays.asList("UniverseOfNotes-v2.20.apk"),
                Arrays.asList("https://github.com/outro/repo/releases"
                        + "/download/v1/UniverseOfNotes-v2.20.apk")) == null,
                "outro repo recusado");
        ok(AtualizacaoGithub.hostDownloadPermitido(
                new URL("https://release-assets.githubusercontent.com/x")),
                "redirect oficial ok");
        ok(!AtualizacaoGithub.hostDownloadPermitido(
                new URL("https://exemplo.com/x.apk")), "redirect estranho nao");
        ok(!AtualizacaoGithub.hostDownloadPermitido(
                new URL("http://github.com/x")), "http nao");
        System.out.println("AtualizacaoGithubTest OK (" + n + " verificacoes)");
    }
}
