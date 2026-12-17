package com.lucas.whatwasplaying;

/**
 * Motor de deduplicação do Radar local — Java puro, sem Android,
 * para poder ser testado fora do celular (veja tests/DedupTest.java).
 *
 * Problema: a sessão de mídia avisa o app muitas vezes sobre a MESMA
 * reprodução (mudou o volume, pausou, retomou, a notificação atualizou...).
 * Sem deduplicação, uma música viraria dezenas de "plays".
 *
 * Regras:
 *  - Só registra quando está TOCANDO (pausa nunca conta).
 *  - Música diferente da atual = play nova.
 *  - Mesma música com a posição voltando para perto do zero depois de já
 *    ter avançado bastante = replay/reinício real = play nova.
 *  - Mesma música retomada depois de pausa, sem reiniciar = mesma play.
 *  - Mesma música vista de novo muito tempo depois (mais que a duração
 *    dela + folga), começando do início = play nova (ex.: tocou de novo
 *    horas depois, ou em repeat com o app morto no meio).
 */
public class DedupEngine {

    /** Um evento observado na sessão de mídia. */
    public static class Evento {
        public String musica;
        public String artista;
        public boolean tocando;
        public long posicaoMs;   // posição atual dentro da faixa
        public long duracaoMs;   // 0 se desconhecida
        public long agoraMs;     // relógio (System.currentTimeMillis)

        public Evento(String musica, String artista, boolean tocando,
                      long posicaoMs, long duracaoMs, long agoraMs) {
            this.musica = musica;
            this.artista = artista;
            this.tocando = tocando;
            this.posicaoMs = posicaoMs;
            this.duracaoMs = duracaoMs;
            this.agoraMs = agoraMs;
        }

        String chave() {
            return (musica == null ? "" : musica.trim().toLowerCase())
                    + "|" + (artista == null ? "" : artista.trim().toLowerCase());
        }
    }

    // Estado da última reprodução registrada/observada.
    private String ultimaChave = null;
    private long inicioUltimaMs = 0;     // quando a play atual começou (aprox.)
    private long maiorPosicaoMs = 0;     // maior posição vista nesta play
    private long ultimoVistoMs = 0;      // último evento qualquer
    private boolean estavaTocando = false;

    /** Restaura estado salvo (o serviço guarda em SharedPreferences). */
    public void restaurar(String chave, long inicioMs, long maiorPosicaoMs,
                          long ultimoVistoMs, boolean estavaTocando) {
        this.ultimaChave = chave;
        this.inicioUltimaMs = inicioMs;
        this.maiorPosicaoMs = maiorPosicaoMs;
        this.ultimoVistoMs = ultimoVistoMs;
        this.estavaTocando = estavaTocando;
    }

    public String getUltimaChave() { return ultimaChave; }
    public long getInicioUltimaMs() { return inicioUltimaMs; }
    public long getMaiorPosicaoMs() { return maiorPosicaoMs; }
    public long getUltimoVistoMs() { return ultimoVistoMs; }
    public boolean isEstavaTocando() { return estavaTocando; }

    /**
     * Recebe um evento e diz se ele é uma play NOVA que deve ser gravada.
     * Quando retorna true, {@link #inicioEstimadoMs(Evento)} dá o início.
     */
    public boolean ehPlayNova(Evento e) {
        if (e.musica == null || e.musica.trim().isEmpty()) return false;

        boolean nova = false;
        if (e.tocando) {
            if (ultimaChave == null || !ultimaChave.equals(e.chave())) {
                // Primeira observação ou música trocou.
                nova = true;
            } else if (maiorPosicaoMs > 15000 && e.posicaoMs < 4000
                    && (maiorPosicaoMs - e.posicaoMs) > 12000) {
                // Mesma música, mas voltou para o começo depois de avançar:
                // replay/reinício de verdade.
                nova = true;
            } else if (e.duracaoMs > 0 && ultimoVistoMs > 0
                    && (e.agoraMs - ultimoVistoMs) > e.duracaoMs + 120000
                    && e.posicaoMs < 30000) {
                // Sumiu por mais que a duração da faixa e reapareceu no
                // começo: é outra reprodução (ex.: repeat durante a noite
                // com o processo morto entre uma e outra).
                nova = true;
            }
        }

        // Atualiza o estado com o que foi observado.
        if (nova) {
            ultimaChave = e.chave();
            inicioUltimaMs = inicioEstimadoMs(e);
            maiorPosicaoMs = e.posicaoMs;
        } else if (ultimaChave != null && ultimaChave.equals(e.chave())) {
            if (e.posicaoMs > maiorPosicaoMs) maiorPosicaoMs = e.posicaoMs;
        }
        ultimoVistoMs = e.agoraMs;
        estavaTocando = e.tocando;
        return nova;
    }

    /** Início aproximado da reprodução: agora menos a posição na faixa. */
    public long inicioEstimadoMs(Evento e) {
        long inicio = e.agoraMs - Math.max(0, e.posicaoMs);
        return inicio > 0 ? inicio : e.agoraMs;
    }

    /**
     * Impressão digital exportável da play, para futura fusão com a versão
     * Muse sem duplicar: música|artista|início arredondado ao minuto|celular.
     */
    public static String impressaoDigital(String musica, String artista, long inicioMs) {
        long minuto = inicioMs / 60000L;
        return (musica == null ? "" : musica.trim().toLowerCase()) + "|"
                + (artista == null ? "" : artista.trim().toLowerCase()) + "|"
                + minuto + "|celular";
    }
}
