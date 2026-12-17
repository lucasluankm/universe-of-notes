import com.lucas.whatwasplaying.OrdenacaoBiblioteca;
import java.util.List;

public class OrdenacaoBibliotecaTest {
    static int ok = 0;
    static void check(boolean cond, String nome) {
        if (!cond) throw new AssertionError("FALHOU: " + nome);
        ok++;
    }
    public static void main(String[] args) {
        check(OrdenacaoBiblioteca.normalizar("  Álbuns  ♥ SOUR! ")
                .equals("albuns sour"), "normalizar acento/simbolo");
        check(OrdenacaoBiblioteca.normalizar(null).equals(""),
                "normalizar null");
        check(OrdenacaoBiblioteca.creditoTemArtista(
                "HOYO-MiX, Robin, Chevy", "Robin"),
                "artista dentro do credito");
        check(OrdenacaoBiblioteca.creditoTemArtista(
                "Olivia Rodrigo", "olivia rodrigo"),
                "artista exato sem caixa");
        check(!OrdenacaoBiblioteca.creditoTemArtista(
                "Olivia Rodrigo", "Olivia"),
                "nome parcial nao casa");
        List<Integer> o = OrdenacaoBiblioteca.ordenarIndices(
                new double[]{0, 50, 50, 300, 10});
        check(o.toString().equals("[3, 1, 2, 4, 0]"),
                "mais ouvido primeiro, empate estavel: " + o);
        check(OrdenacaoBiblioteca.ordenarIndices(new double[0])
                .isEmpty(), "vazio");
        System.out.println("OrdenacaoBibliotecaTest OK (" + ok + ")");
    }
}
