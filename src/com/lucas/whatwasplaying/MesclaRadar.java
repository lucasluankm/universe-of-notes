package com.lucas.whatwasplaying;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Mescla do histórico do Radar da versão Muse ("conta": celular, PC e TV
 * detectados pela conferência de 2 minutos) com as plays locais do APK
 * ("celular": início exato + contexto).
 *
 * Regra desenhada com Lucas: mesma música + mesmo artista com início
 * dentro de uma janela de poucos minutos = a mesma reprodução vista por
 * duas testemunhas. Não duplica: a play local vence (início exato e
 * contexto) e só é enriquecida com álbum/capa/URL da versão Muse.
 * Replay real fora da janela é uma play nova e conta.
 *
 * Classe pura (sem Android) para ser testável na JVM: tests/MesclaTest.java.
 */
public final class MesclaRadar {

    /** Janela de casamento: a conferência da conta detecta até ~2 min
     *  depois do início; 5 min cobre isso com folga sem engolir replay. */
    public static final long JANELA_MS = 5L * 60 * 1000;

    /** Uma play, venha ela do banco local ou do arquivo importado. */
    public static class Item {
        public long id;              // id no banco local (0 se importada)
        public String musica, artista, album, capaUrl, url, fonte;
        public String contextoTipo, contextoNome, contextoUri, contextoImagem;
        public long inicioMs;

        public Item(String musica, String artista, long inicioMs) {
            this.musica = musica; this.artista = artista; this.inicioMs = inicioMs;
        }
    }

    /** Resultado do planejamento da mescla. */
    public static class Plano {
        public final List<Item> inserir = new ArrayList<>();   // plays novas
        public final List<Item[]> enriquecer = new ArrayList<>(); // {local, importada}
        public int duplicatas = 0;                              // já existiam
    }

    /** Normaliza para comparar: minúsculas, sem acento, espaços únicos. */
    public static String normalizar(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
        return n;
    }

    public static String chave(Item i) {
        return normalizar(i.musica) + "|" + normalizar(i.artista);
    }

    /** Impressão digital legível, gravada junto da play importada. */
    public static String impressao(Item i) {
        return chave(i) + "|" + (i.inicioMs / 60000L) + "|"
                + (i.fonte == null ? "conta" : i.fonte);
    }

    /**
     * Planeja a mescla: para cada play importada, procura uma play já
     * existente da mesma música+artista dentro da janela, ainda não
     * casada com outra importada (casamento um-para-um, o mais próximo
     * no tempo vence). Achou: é duplicata — se a existente é local,
     * entra na lista de enriquecimento. Não achou: é play nova.
     * Plays inseridas neste lote também contam como existentes para as
     * próximas, então reimportar o mesmo arquivo não duplica nada.
     */
    public static Plano planejar(List<Item> existentes, List<Item> importadas) {
        Plano plano = new Plano();
        List<Item> pool = new ArrayList<>(existentes);
        Set<Item> casadas = new HashSet<>();
        // ordem cronológica: o casamento fica estável e previsível
        List<Item> ordenadas = new ArrayList<>(importadas);
        java.util.Collections.sort(ordenadas, new java.util.Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                return Long.compare(a.inicioMs, b.inicioMs);
            }
        });
        for (Item imp : ordenadas) {
            Item melhor = null;
            long melhorDist = Long.MAX_VALUE;
            for (Item ex : pool) {
                if (casadas.contains(ex)) continue;
                if (!chave(ex).equals(chave(imp))) continue;
                long dist = Math.abs(ex.inicioMs - imp.inicioMs);
                if (dist <= JANELA_MS && dist < melhorDist) {
                    melhor = ex; melhorDist = dist;
                }
            }
            if (melhor == null) {
                plano.inserir.add(imp);
                pool.add(imp);
                casadas.add(imp);
            } else {
                plano.duplicatas++;
                casadas.add(melhor);
                if ("celular".equals(melhor.fonte)) {
                    plano.enriquecer.add(new Item[]{melhor, imp});
                }
            }
        }
        return plano;
    }
}
