package com.lucas.whatwasplaying;

import java.net.URL;
import java.util.List;
import java.util.Locale;

/**
 * Regras puras do auto-update via GitHub Releases (v2.19),
 * no mesmo padrão do Piano Virtual: endpoint fixo do repositório
 * (o app nunca aceita URL de fora), só asset .apk da release
 * deste repo e, nos redirecionamentos, só hosts oficiais do
 * GitHub. O repositório ainda não existe: quem chama trata o
 * 404 com silêncio (prompt automático) ou mensagem honesta
 * (botão manual) — nunca crash.
 */
public class AtualizacaoGithub {

    public static final String REPO = "lucasluankm/universe-of-notes";
    public static final String API_ULTIMA_RELEASE =
            "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String PREFIXO_DOWNLOAD =
            "/" + REPO + "/releases/download/";

    /** Compara "v2.20" com "2.19": positivo se a primeira é maior. */
    public static int compararVersoes(String a, String b) {
        int[] va = analisar(a), vb = analisar(b);
        int n = Math.max(va.length, vb.length);
        for (int i = 0; i < n; i++) {
            int x = i < va.length ? va[i] : 0;
            int y = i < vb.length ? vb[i] : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    private static int[] analisar(String versao) {
        if (versao == null) return new int[0];
        String limpa = versao.trim();
        if (limpa.startsWith("v") || limpa.startsWith("V"))
            limpa = limpa.substring(1);
        int sufixo = limpa.indexOf('-');
        if (sufixo >= 0) limpa = limpa.substring(0, sufixo);
        if (limpa.isEmpty()) return new int[0];
        String[] partes = limpa.split("\\.");
        int[] numeros = new int[partes.length];
        for (int i = 0; i < partes.length; i++) {
            String digitos = partes[i].replaceAll("[^0-9]", "");
            numeros[i] = digitos.isEmpty() ? 0 : Integer.parseInt(digitos);
        }
        return numeros;
    }

    /**
     * Escolhe o asset .apk da release: prefere o nome do app
     * (UniverseOfNotes-*.apk / Universe-of-Notes.apk); devolve a
     * URL ou null se nenhum asset válido existir.
     */
    public static String escolherApk(List<String> nomes,
                                     List<String> urls) {
        if (nomes == null || urls == null) return null;
        String reserva = null;
        for (int i = 0; i < nomes.size() && i < urls.size(); i++) {
            String nome = nomes.get(i) == null ? ""
                    : nomes.get(i).toLowerCase(Locale.ROOT);
            String url = urls.get(i);
            if (!nome.endsWith(".apk")) continue;
            if (!urlDownloadValida(url)) continue;
            if (nome.startsWith("universeofnotes")
                    || nome.startsWith("universe-of-notes")) return url;
            if (reserva == null) reserva = url;
        }
        return reserva;
    }

    public static boolean urlDownloadValida(String valor) {
        try {
            URL url = new URL(valor);
            String caminho = url.getPath();
            return "https".equals(url.getProtocol())
                    && "github.com".equals(url.getHost())
                    && caminho.startsWith(PREFIXO_DOWNLOAD)
                    && caminho.toLowerCase(Locale.ROOT).endsWith(".apk");
        } catch (Exception e) {
            return false;
        }
    }

    /** Hosts aceitos seguindo os redirecionamentos do download. */
    public static boolean hostDownloadPermitido(URL url) {
        if (url == null || !"https".equals(url.getProtocol())) return false;
        String host = url.getHost();
        return "github.com".equals(host)
                || "objects.githubusercontent.com".equals(host)
                || "release-assets.githubusercontent.com".equals(host);
    }
}
