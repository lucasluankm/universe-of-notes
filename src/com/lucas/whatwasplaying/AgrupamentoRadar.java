package com.lucas.whatwasplaying;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Agrupamento das sessões do Radar por ORIGEM (v1.6), em Java puro
 * para ser testável na JVM (tests/AgrupamentoTest.java).
 *
 * A origem vem do contexto que o Spotify informa na conta (mescla da
 * versão Muse) ou, quando a sessão de mídia do celular expõe, do
 * próprio aparelho:
 *
 *   álbum    — contexto de álbum (tipo MUSIC/ALBUM ou URI
 *              spotify:album:...). A sessão só contém faixas daquele
 *              álbum: trocou o álbum, trocou a sessão.
 *   playlist — contexto de playlist (tipo PLAYLIST ou URI
 *              spotify:playlist:...).
 *   perfil   — página do artista, incluindo a lista "Popular"
 *              (tipo ARTIST, URI spotify:artist:... ou
 *              spotify:list:popular-..., nome "... Popular").
 *   avulsa   — sem contexto conhecido.
 *
 * Regras conservadoras para play SEM contexto (a maioria das locais,
 * porque a sessão de mídia nem sempre diz de onde a música veio):
 * faixas consecutivas do mesmo álbum (2 ou mais) viram sessão de
 * álbum; uma faixa isolada NÃO vira "álbum" só porque os metadados
 * trazem o nome do disco — ela é avulsa e se junta às avulsas vizinhas.
 * Nunca misturamos play sem contexto dentro de playlist/perfil/álbum
 * explícito: sem certeza, ela fica avulsa.
 *
 * Além da origem, um silêncio maior que 45 minutos sempre separa
 * sessões, mesmo dentro da mesma playlist.
 */
public final class AgrupamentoRadar {

    /** Silêncio que encerra uma sessão. */
    public static final long INTERVALO_MAX_MS = 45L * 60 * 1000;

    /** Recentes mostradas antes do "Ver mais" (paridade com a Muse). */
    public static final int RECENTES_INICIAL = 5;
    /** Recentes mostradas depois do "Ver mais". */
    public static final int RECENTES_EXPANDIDO = 30;

    /** Quantas recentes desenhar, dado o total e o estado do botão. */
    public static int quantosRecentes(int total, boolean expandido) {
        int teto = expandido ? RECENTES_EXPANDIDO : RECENTES_INICIAL;
        return Math.max(0, Math.min(total, teto));
    }

    /** Uma play com o que o agrupamento precisa saber dela. */
    public static class Item {
        public String musica, artista, album, fonte;
        public String contextoTipo, contextoNome, contextoUri, contextoImagem;
        public long inicioMs;
        public Object referencia; // PlayDb.Play na UI; ignorado aqui

        public Item(String musica, String artista, String album, long inicioMs) {
            this.musica = musica; this.artista = artista;
            this.album = album; this.inicioMs = inicioMs;
        }
    }

    /** Uma sessão agrupada, plays em ordem cronológica. */
    public static class Sessao {
        public final List<Item> plays = new ArrayList<>();
        public String tipo;   // album | playlist | perfil | avulsa
        public String titulo; // nome do álbum/playlist/perfil
        public boolean explicita; // origem veio de contexto, não inferida
        public long inicio() { return plays.get(0).inicioMs; }
        public long fim() { return plays.get(plays.size() - 1).inicioMs; }
        /** Rótulo curto do tipo, para a tela. */
        public String rotuloTipo() {
            if ("album".equals(tipo)) return "álbum";
            if ("playlist".equals(tipo)) return "playlist";
            if ("perfil".equals(tipo)) return "perfil do artista";
            return "avulsas";
        }
    }

    /** Origem classificada de uma play (antes de agrupar). */
    static class Origem {
        String tipo, chave, titulo;
        boolean explicita;
    }

    private static String norm(String s) { return MesclaRadar.normalizar(s); }
    private static String ou(String s) { return s == null ? "" : s.trim(); }

    /**
     * Classifica a origem de UMA play. Contexto explícito manda;
     * sem contexto, o álbum dos metadados vira apenas CANDIDATO
     * (só confirma como sessão de álbum com 2+ faixas seguidas).
     */
    static Origem origemDe(Item p) {
        String tipo = ou(p.contextoTipo).toUpperCase(java.util.Locale.ROOT);
        String nome = ou(p.contextoNome);
        String uri = ou(p.contextoUri);
        String uriMin = uri.toLowerCase(java.util.Locale.ROOT);
        Origem o = new Origem();

        // Lista "Popular" da página do artista: o Spotify às vezes
        // manda tipo UNSPECIFIED, mas a URI/nome denunciam o perfil.
        boolean popular = uriMin.contains("popular")
                || norm(nome).endsWith(" popular");
        if (popular || "ARTIST".equals(tipo) || uriMin.startsWith("spotify:artist:")) {
            o.tipo = "perfil"; o.explicita = true;
            String artista = nome;
            if (norm(artista).endsWith(" popular")) {
                artista = artista.substring(0, artista.length() - " Popular".length());
            }
            if (artista.isEmpty()) artista = ou(p.artista);
            o.titulo = artista.isEmpty() ? "Perfil do artista" : artista;
            // Popular e página do artista são a MESMA origem: a chave
            // é o artista, não a URI (que muda entre as duas listas).
            o.chave = "perfil|" + norm(o.titulo);
            return o;
        }
        if ("PLAYLIST".equals(tipo) || uriMin.startsWith("spotify:playlist:")) {
            o.tipo = "playlist"; o.explicita = true;
            o.titulo = nome.isEmpty() ? "Playlist" : nome;
            o.chave = "playlist|" + (!uri.isEmpty() ? uriMin : norm(nome));
            return o;
        }
        if ("ALBUM".equals(tipo) || "MUSIC".equals(tipo)
                || uriMin.startsWith("spotify:album:")) {
            o.tipo = "album"; o.explicita = true;
            o.titulo = !nome.isEmpty() ? nome : ou(p.album);
            if (o.titulo.isEmpty()) o.titulo = "Álbum";
            o.chave = "album|" + (!uri.isEmpty() ? uriMin : norm(o.titulo));
            return o;
        }
        if (!ou(p.album).isEmpty()) {
            // Candidato a álbum, ainda não confirmado.
            o.tipo = "album"; o.explicita = false;
            o.titulo = ou(p.album);
            o.chave = "album-nome|" + norm(p.album);
            return o;
        }
        o.tipo = "avulsa"; o.explicita = false;
        o.titulo = "Avulsas";
        o.chave = "avulsa";
        return o;
    }

    /**
     * Agrupa plays (em qualquer ordem) em sessões, mais recentes
     * primeiro. Dentro de cada sessão, ordem cronológica.
     */
    public static List<Sessao> agrupar(List<Item> entrada) {
        List<Item> asc = new ArrayList<>(entrada);
        Collections.sort(asc, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                return Long.compare(a.inicioMs, b.inicioMs);
            }
        });

        // 1) Corridas consecutivas de mesma origem (e sem silêncio
        //    maior que 45 min).
        List<Sessao> corridas = new ArrayList<>();
        List<String> chaves = new ArrayList<>();
        Sessao atual = null; String chaveAtual = null;
        for (Item p : asc) {
            Origem o = origemDe(p);
            boolean nova = atual == null
                    || !o.chave.equals(chaveAtual)
                    || p.inicioMs - atual.fim() > INTERVALO_MAX_MS;
            if (nova) {
                atual = new Sessao();
                atual.tipo = o.tipo; atual.titulo = o.titulo;
                atual.explicita = o.explicita;
                corridas.add(atual); chaves.add(o.chave);
                chaveAtual = o.chave;
            }
            atual.plays.add(p);
        }

        // 2) Álbum apenas inferido com 1 faixa só não é sessão de
        //    álbum: vira avulsa. (Álbum explícito de 1 faixa fica.)
        for (Sessao s : corridas) {
            if ("album".equals(s.tipo) && !s.explicita && s.plays.size() < 2) {
                s.tipo = "avulsa"; s.titulo = "Avulsas";
            }
        }

        // 3) Avulsas vizinhas (sem silêncio grande) se juntam numa
        //    sessão só, para não fragmentar a escuta local.
        List<Sessao> sessoes = new ArrayList<>();
        for (Sessao s : corridas) {
            Sessao ultima = sessoes.isEmpty() ? null : sessoes.get(sessoes.size() - 1);
            if (ultima != null && "avulsa".equals(ultima.tipo)
                    && "avulsa".equals(s.tipo)
                    && s.inicio() - ultima.fim() <= INTERVALO_MAX_MS) {
                ultima.plays.addAll(s.plays);
            } else {
                sessoes.add(s);
            }
        }

        Collections.reverse(sessoes);
        return sessoes;
    }
}
