import com.lucas.whatwasplaying.GruposRecentes;
import java.util.*;

public class GruposRecentesTest {
    static int ok = 0;
    static void check(boolean c, String m) {
        if (!c) throw new AssertionError(m); ok++;
    }
    public static void main(String[] a) {
        List<String[]> plays = Arrays.asList(
            new String[]{"STRANGER","Ado"}, new String[]{"STRANGER","Ado"},
            new String[]{"stranger","ado"}, new String[]{"Outra","X"},
            new String[]{"STRANGER","Ado"});
        List<GruposRecentes.Grupo<String[]>> g = GruposRecentes.agrupar(plays,
            new GruposRecentes.Chave<String[]>() {
                public String de(String[] p) {
                    return GruposRecentes.chave(p[0], p[1]); }});
        check(g.size() == 3, "3 grupos");
        check(g.get(0).vezes() == 3, "looping 3x");
        check(g.get(1).primeira()[0].equals("Outra"), "anterior ao looping");
        check(g.get(2).vezes() == 1, "volta separada");
        check(GruposRecentes.agrupar(new ArrayList<String[]>(),
            new GruposRecentes.Chave<String[]>() {
                public String de(String[] p) { return ""; }}).isEmpty(),
            "vazio");
        System.out.println("GruposRecentesTest " + ok + "/" + ok + " OK");
    }
}
