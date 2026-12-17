import com.lucas.whatwasplaying.WrappedDados;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

public class WrappedTest {
    static int n = 0;
    static void ok(boolean c, String m) {
        n++; if (!c) throw new AssertionError(m);
    }
    static long ts(int ano, int mes, int dia) {
        Calendar c = Calendar.getInstance();
        c.set(ano, mes - 1, dia, 12, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
    public static void main(String[] a) {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
        List<WrappedDados.Entrada> lista = new ArrayList<>();
        // dezembro/2026: A x3 (uma curta demais), B x2
        lista.add(new WrappedDados.Entrada(ts(2026,12,2), 180000, "A", "Artista Um", "Album X", "spotify:track:a"));
        lista.add(new WrappedDados.Entrada(ts(2026,12,3), 180000, "A", "Artista Um", "Album X", "spotify:track:a"));
        lista.add(new WrappedDados.Entrada(ts(2026,12,4), 10000, "A", "Artista Um", "Album X", "spotify:track:a"));
        lista.add(new WrappedDados.Entrada(ts(2026,12,5), 240000, "B", "Artista Dois", "", "spotify:track:b"));
        lista.add(new WrappedDados.Entrada(ts(2026,12,6), 240000, "B", "Artista Dois", "", "spotify:track:b"));
        // novembro/2026 e 2025
        lista.add(new WrappedDados.Entrada(ts(2026,11,10), 60000, "C", "Artista Um", "Album Y", ""));
        lista.add(new WrappedDados.Entrada(ts(2025,6,10), 60000, "A", "Artista Um", "Album X", "spotify:track:a"));

        WrappedDados.Resultado mes = WrappedDados.calcular(
                lista, "mes", ts(2026,12,17));
        ok(mes.totalPlays == 4, "mes so plays >=30s");
        ok(mes.totalMinutos() == 14, "mes minutos reais");
        ok(mes.anoRef == 2026 && mes.mesRef == 12, "mes referencia");
        ok(mes.musicas.size() == 2
                && mes.musicas.get(0).plays == 2
                && mes.musicas.get(1).plays == 2, "mes musicas empatadas");
        // empate em plays: mais minutos primeiro (B 8min > A 6min)
        ok("B".equals(mes.musicas.get(0).titulo), "desempate por minutos");
        ok(mes.artistas.size() == 2, "mes artistas");
        ok(mes.albuns.size() == 1
                && "Album X".equals(mes.albuns.get(0).titulo)
                && mes.albuns.get(0).plays == 2,
                "album vazio fora do ranking");
        ok("spotify:track:a".equals(mes.albuns.get(0).uriExemplo),
                "album guarda faixa de exemplo p/ capa");

        WrappedDados.Resultado ano = WrappedDados.calcular(
                lista, "ano", ts(2026,12,17));
        ok(ano.totalPlays == 5 && ano.mesRef == 0, "ano corrente");

        WrappedDados.Resultado sempre = WrappedDados.calcular(
                lista, "sempre", ts(2026,12,17));
        ok(sempre.totalPlays == 6, "sempre tudo >=30s");
        ok("A".equals(sempre.musicas.get(0).titulo)
                && sempre.musicas.get(0).plays == 3, "sempre topo");

        // mes corrente vazio ancora no mes da play mais recente
        WrappedDados.Resultado ancorado = WrappedDados.calcular(
                lista, "mes", ts(2027,3,1));
        ok(ancorado.anoRef == 2026 && ancorado.mesRef == 12
                && ancorado.totalPlays == 4, "ancora no ultimo mes com dados");

        WrappedDados.Resultado vazio = WrappedDados.calcular(
                new ArrayList<WrappedDados.Entrada>(), "mes", ts(2026,12,17));
        ok(vazio.vazio() && vazio.musicas.isEmpty(), "vazio honesto");
        System.out.println("WrappedTest OK (" + n + " verificacoes)");
    }
}
