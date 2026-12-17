import com.lucas.whatwasplaying.BatalhaMusicas;
import java.util.Random;

/** Batalha só de votação (v2.18): anti-duplo + sorteio do par. */
public class BatalhaTest {
    static int ok = 0, total = 0;
    static void check(boolean cond, String nome) {
        total++;
        if (cond) ok++;
        else System.out.println("FALHOU: " + nome);
    }
    public static void main(String[] args) {
        check(BatalhaMusicas.deveRegistrarVoto(0, 100000),
                "primeiro voto passa");
        check(!BatalhaMusicas.deveRegistrarVoto(100000, 100100),
                "toque duplo bloqueado");
        check(!BatalhaMusicas.deveRegistrarVoto(100000,
                100000 + BatalhaMusicas.JANELA_ANTI_DUPLO_MS - 1),
                "dentro da janela bloqueado");
        check(BatalhaMusicas.deveRegistrarVoto(100000,
                100000 + BatalhaMusicas.JANELA_ANTI_DUPLO_MS),
                "fim da janela passa");
        Random r = new Random(42);
        for (int i = 0; i < 200; i++) {
            int[] par = BatalhaMusicas.sortearPar(50, r);
            check(par != null && par[0] != par[1]
                    && par[0] >= 0 && par[0] < 50
                    && par[1] >= 0 && par[1] < 50, "par distinto " + i);
        }
        int[] par2 = BatalhaMusicas.sortearPar(2, new Random(7));
        check(par2 != null && par2[0] != par2[1], "par de 2");
        check(BatalhaMusicas.sortearPar(1, r) == null,
                "lista de 1 sem batalha");
        check(BatalhaMusicas.sortearPar(0, r) == null,
                "lista vazia sem batalha");
        System.out.println("BatalhaTest: " + ok + "/" + total);
        if (ok != total) System.exit(1);
    }
}
