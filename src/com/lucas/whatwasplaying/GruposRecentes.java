package com.lucas.whatwasplaying;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Agrupa plays consecutivas da mesma música (looping) numa linha só. */
public final class GruposRecentes {
    private GruposRecentes() {}

    public static final class Grupo<T> {
        public final List<T> plays = new ArrayList<>();
        public T primeira() { return plays.get(0); }
        public int vezes() { return plays.size(); }
    }

    public interface Chave<T> { String de(T item); }

    public static String chave(String musica, String artista) {
        return ((musica == null ? "" : musica) + "|"
                + (artista == null ? "" : artista))
                .toLowerCase(Locale.getDefault());
    }

    public static <T> List<Grupo<T>> agrupar(List<T> itens, Chave<T> chave) {
        List<Grupo<T>> grupos = new ArrayList<>();
        String anterior = null;
        for (T item : itens) {
            String k = chave.de(item);
            if (grupos.isEmpty() || !k.equals(anterior)) {
                grupos.add(new Grupo<T>());
                anterior = k;
            }
            grupos.get(grupos.size() - 1).plays.add(item);
        }
        return grupos;
    }
}
