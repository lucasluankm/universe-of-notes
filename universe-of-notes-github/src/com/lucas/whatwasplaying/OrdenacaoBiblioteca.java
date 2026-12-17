package com.lucas.whatwasplaying;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Ordenação da Biblioteca (v2.12): quem Lucas mais ouve/toca
 *  primeiro, sem nenhum rótulo na tela. Lógica pura/testável:
 *  normalização de nomes, casamento de artista dentro de créditos
 *  com vários nomes e ordenação estável por pontuação (empate
 *  mantém a ordem original vinda do Spotify). */
public class OrdenacaoBiblioteca {

    public static String normalizar(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim().replaceAll(" +", " ");
        return n;
    }

    /** Artistas de um crédito: "HOYO-MiX, Robin, Chevy" -> 3 nomes. */
    public static List<String> artistasDoCredito(String credito) {
        List<String> out = new ArrayList<>();
        if (credito == null) return out;
        for (String parte : credito.split(",|&|/| feat\\.? | ft\\.? ")) {
            String n = normalizar(parte);
            if (!n.isEmpty()) out.add(n);
        }
        return out;
    }

    public static boolean creditoTemArtista(String credito,
                                            String artista) {
        String alvo = normalizar(artista);
        if (alvo.isEmpty()) return false;
        if (normalizar(credito).equals(alvo)) return true;
        return artistasDoCredito(credito).contains(alvo);
    }

    /** Índices ordenados por pontuação desc.; empate = ordem original. */
    public static List<Integer> ordenarIndices(final double[] pontos) {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < pontos.length; i++) idx.add(i);
        Collections.sort(idx, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                int c = Double.compare(pontos[b], pontos[a]);
                return c != 0 ? c : Integer.compare(a, b);
            }
        });
        return idx;
    }
}
