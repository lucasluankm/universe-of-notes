package com.lucas.whatwasplaying;

/** Lógica pura do card "Tocando agora" (v2.21, só visualização). */
public final class TocandoAgora {
    private TocandoAgora() { }

    /** Posição atual extrapolada; pausado congela; nunca passa da duração. */
    public static long posicaoAtual(long posicaoMs, long atualizadoElapsedMs,
            long agoraElapsedMs, float velocidade, boolean tocando,
            long duracaoMs) {
        long pos = Math.max(0, posicaoMs);
        if (tocando && atualizadoElapsedMs > 0 && agoraElapsedMs > atualizadoElapsedMs) {
            float v = velocidade > 0 ? velocidade : 1f;
            pos += (long) ((agoraElapsedMs - atualizadoElapsedMs) * v);
        }
        if (duracaoMs > 0) pos = Math.min(pos, duracaoMs);
        return pos;
    }

    /** 0..1000 para a barrinha; sem duração conhecida, 0. */
    public static int progressoMil(long posicaoMs, long duracaoMs) {
        if (duracaoMs <= 0) return 0;
        long p = Math.max(0, Math.min(posicaoMs, duracaoMs));
        return (int) (p * 1000 / duracaoMs);
    }

    /** m:ss (ou h:mm:ss em faixa longa); negativo vira 0:00. */
    public static String formatarTempo(long ms) {
        long total = Math.max(0, ms) / 1000;
        long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        if (h > 0) return h + ":" + dois(m) + ":" + dois(s);
        return m + ":" + dois(s);
    }
    private static String dois(long v) { return v < 10 ? "0" + v : "" + v; }
}
