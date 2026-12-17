package com.lucas.whatwasplaying;

import java.util.Random;

/**
 * Lógica da Batalha de músicas (aba Desafio) em Java puro,
 * testável na JVM. Desde a v2.18 é só votação: sem prévia, sem
 * play, sem abrir o Spotify. Aqui ficam só as decisões puras:
 * anti-toque-duplo e sorteio do par. O placar mora no SQLite
 * local (PlayDb.votarBatalha, numa transação só).
 */
public final class BatalhaMusicas {

    /** Janela anti-toque-duplo: o segundo toque acidental no card
     *  novo (logo após votar e a batalha avançar) não vota de novo. */
    public static final long JANELA_ANTI_DUPLO_MS = 500L;

    private BatalhaMusicas() { }

    /**
     * Um voto por batalha: ignora um segundo voto dentro da janela
     * anti-duplo (toque duplo acidental já sobre a batalha seguinte).
     * ultimoVotoMs = 0 significa "nenhum voto ainda nesta sessão".
     */
    public static boolean deveRegistrarVoto(long ultimoVotoMs, long agoraMs) {
        if (ultimoVotoMs <= 0) return true;
        return agoraMs - ultimoVotoMs >= JANELA_ANTI_DUPLO_MS;
    }

    /**
     * Sorteia os índices de duas músicas distintas da lista base.
     * Devolve null se a lista não tem pelo menos 2 músicas (sem
     * batalha possível, sem loop infinito).
     */
    public static int[] sortearPar(int tamanho, Random r) {
        if (tamanho < 2 || r == null) return null;
        int a = r.nextInt(tamanho);
        int b;
        do { b = r.nextInt(tamanho); } while (b == a);
        return new int[]{a, b};
    }
}
