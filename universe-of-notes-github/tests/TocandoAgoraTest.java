import com.lucas.whatwasplaying.TocandoAgora;
public class TocandoAgoraTest {
    static int ok = 0;
    static void eq(long a, long b, String n) {
        if (a != b) throw new AssertionError(n + ": " + a + " != " + b);
        ok++;
    }
    static void eqs(String a, String b, String n) {
        if (!a.equals(b)) throw new AssertionError(n + ": " + a + " != " + b);
        ok++;
    }
    public static void main(String[] args) {
        eq(TocandoAgora.posicaoAtual(10000, 1000, 4000, 1f, true, 200000), 13000, "extrapola");
        eq(TocandoAgora.posicaoAtual(10000, 1000, 4000, 1f, false, 200000), 10000, "pausado congela");
        eq(TocandoAgora.posicaoAtual(199000, 1000, 9000, 1f, true, 200000), 200000, "teto duracao");
        eq(TocandoAgora.posicaoAtual(-5, 0, 9000, 1f, true, 0), 0, "sem update");
        eq(TocandoAgora.progressoMil(50000, 200000), 250, "progresso");
        eq(TocandoAgora.progressoMil(50000, 0), 0, "sem duracao");
        eqs(TocandoAgora.formatarTempo(65000), "1:05", "tempo");
        eqs(TocandoAgora.formatarTempo(3723000), "1:02:03", "tempo longo");
        eqs(TocandoAgora.formatarTempo(-1), "0:00", "tempo negativo");
        System.out.println("TocandoAgoraTest OK " + ok + "/" + ok);
    }
}
