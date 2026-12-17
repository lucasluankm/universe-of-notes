import com.lucas.whatwasplaying.DedupEngine;

/**
 * Testes do motor de deduplicação, rodando na JVM comum (sem Android):
 *   javac -d /tmp/classes src/com/lucas/whatwasplaying/DedupEngine.java tests/DedupTest.java
 *   java -cp /tmp/classes DedupTest
 */
public class DedupTest {
    static int falhas = 0;

    static void espera(String nome, boolean obtido, boolean esperado) {
        System.out.println((obtido == esperado ? "OK   " : "FALHA") + " " + nome
                + " (obtido=" + obtido + ", esperado=" + esperado + ")");
        if (obtido != esperado) falhas++;
    }

    static DedupEngine.Evento ev(String musica, boolean tocando, long pos,
                                 long dur, long agora) {
        return new DedupEngine.Evento(musica, "Artista", tocando, pos, dur, agora);
    }

    public static void main(String[] args) {
        long t0 = 1_700_000_000_000L;
        DedupEngine d = new DedupEngine();

        // 1. Primeira play conta.
        espera("primeira play", d.ehPlayNova(ev("A", true, 2000, 200000, t0)), true);
        // 2. Mesma reprodução vista de novo (notificação atualizou): não conta.
        espera("mesma reprodução", d.ehPlayNova(ev("A", true, 30000, 200000, t0 + 28000)), false);
        // 3. Pausa não conta.
        espera("pausa", d.ehPlayNova(ev("A", false, 45000, 200000, t0 + 43000)), false);
        // 4. Retomar da pausa, sem reiniciar: não conta.
        espera("retomada", d.ehPlayNova(ev("A", true, 46000, 200000, t0 + 60000)), false);
        // 5. Replay real: voltou ao começo depois de avançar: conta.
        espera("replay", d.ehPlayNova(ev("A", true, 1000, 200000, t0 + 90000)), true);
        // 6. Troca de música conta.
        espera("troca de música", d.ehPlayNova(ev("B", true, 500, 180000, t0 + 100000)), true);
        // 7. Pausar a nova e retomar: não conta.
        espera("pausa B", d.ehPlayNova(ev("B", false, 60000, 180000, t0 + 160000)), false);
        espera("retomada B", d.ehPlayNova(ev("B", true, 61000, 180000, t0 + 200000)), false);
        // 8. Mesma música horas depois, do começo: conta (outra reprodução).
        espera("horas depois", d.ehPlayNova(ev("B", true, 3000, 180000, t0 + 3 * 3600000L)), true);
        // 9. Evento pausado de música nunca vista: não conta.
        DedupEngine d2 = new DedupEngine();
        espera("pausado de cara", d2.ehPlayNova(ev("C", false, 10000, 100000, t0)), false);
        // 10. Depois do pausado, dar play na mesma: conta (é a primeira play).
        espera("play após pausado", d2.ehPlayNova(ev("C", true, 11000, 100000, t0 + 5000)), true);
        // 11. Seek para trás pequeno (voltar 10s) não é replay.
        DedupEngine d3 = new DedupEngine();
        d3.ehPlayNova(ev("D", true, 1000, 200000, t0));
        d3.ehPlayNova(ev("D", true, 60000, 200000, t0 + 59000));
        espera("seek curto", d3.ehPlayNova(ev("D", true, 50000, 200000, t0 + 60000)), false);
        // 12. Impressão digital estável no mesmo minuto.
        String i1 = DedupEngine.impressaoDigital("Song", "Artist", t0);
        String i2 = DedupEngine.impressaoDigital("song", "artist", t0 + 30000);
        espera("impressão digital", i1.equals(i2), true);

        System.out.println(falhas == 0 ? "\nTODOS OS TESTES PASSARAM"
                : "\n" + falhas + " FALHA(S)");
        System.exit(falhas == 0 ? 0 : 1);
    }
}
