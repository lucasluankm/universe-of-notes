package com.lucas.whatwasplaying;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Biblioteca/tops do APK. Três fontes, nesta ordem:
 *  1. snapshot atualizado gravado no aparelho — vindo do "ao vivo"
 *     (SpotifyLive, OAuth PKCE) ou de um snapshot.json importado por
 *     pelo usuário (exportado de outra versão);
 *  2. assets/snapshot.json embutido: exemplo vazio (sem dados
 *     pessoais) — biblioteca nasce vazia até conectar/importar.
 * A origem e a hora da atualização vão rotuladas na Biblioteca:
 * "ao vivo · atualizado às HH:MM" ou "foto de DD/MM/AAAA".
 * Nenhum arquivo do histórico estendido é necessário para isto aparecer.
 */
public class Snapshot {
    public static class Item {
        public String titulo, sub, img, uri, url, donoId = "", dono = "";
        public long dur; public int ano;
    }
    public String data = "";
    public String origem = "foto embutida";
    public long atualizadoMs = 0;
    public int playlistsTotal = 0;
    public String meuId = "";
    public final List<Item> playlists = new ArrayList<>();
    public final List<Item> artistas = new ArrayList<>();
    public final List<Item> albuns = new ArrayList<>();
    public final java.util.Map<String, List<Item>> tops = new java.util.LinkedHashMap<>();

    public static final String[] ANOS = {"2026","2025","2024","2023","2022","2021","2017","2016","all"};
    public static String rotuloAno(String a) { return "all".equals(a) ? "De sempre" : a; }

    private static File arquivoAtualizado(Context ctx) {
        return new File(ctx.getFilesDir(), "snapshot-atual.json");
    }

    public static Snapshot carregar(Context ctx) {
        // 1) Atualizado no aparelho (ao vivo ou importado).
        try {
            File f = arquivoAtualizado(ctx);
            if (f.exists() && f.length() > 100) {
                Snapshot s = analisar(lerTudo(new FileInputStream(f)));
                if (s.temConteudo()) return s;
            }
        } catch (Exception ignored) { }
        // 2) Foto embutida no APK.
        try {
            return analisar(lerTudo(ctx.getAssets().open("snapshot.json")));
        } catch (Exception ignored) {
            return new Snapshot();
        }
    }

    public boolean temConteudo() {
        if (!playlists.isEmpty() || !artistas.isEmpty() || !albuns.isEmpty()) return true;
        for (List<Item> top : tops.values()) if (!top.isEmpty()) return true;
        return false;
    }

    /** Analisa o JSON (mesmo formato embutido/ao vivo/importado). */
    public static Snapshot analisar(String json) throws Exception {
        Snapshot s = new Snapshot();
        JSONObject raiz = new JSONObject(json);
        s.data = raiz.optString("snapshot_data");
        s.origem = raiz.optString("snapshot_origem", "foto embutida");
        s.atualizadoMs = raiz.optLong("snapshot_atualizado_ms");
        s.playlistsTotal = raiz.optInt("playlists_total");
        s.meuId = raiz.optString("meu_id");
        ler(raiz.optJSONArray("playlists"), s.playlists);
        ler(raiz.optJSONArray("artistas"), s.artistas);
        ler(raiz.optJSONArray("albuns"), s.albuns);
        for (String a : ANOS) {
            List<Item> l = new ArrayList<>();
            ler(raiz.optJSONArray("all".equals(a) ? "topAll" : "top" + a), l);
            s.tops.put(a, l);
        }
        if (s.playlistsTotal == 0) s.playlistsTotal = s.playlists.size();
        return s;
    }

    /**
     * Valida e grava um snapshot atualizado (ao vivo ou importado).
     * Devolve o Snapshot já analisado; lança exceção se o arquivo não
     * for um snapshot reconhecível — nada é gravado nesse caso.
     */
    public static Snapshot salvarAtualizado(Context ctx, String json) throws Exception {
        Snapshot s = analisar(json);
        if (!s.temConteudo()) {
            throw new Exception("arquivo sem playlists/tops reconhecíveis");
        }
        FileOutputStream out = new FileOutputStream(arquivoAtualizado(ctx));
        out.write(json.getBytes(StandardCharsets.UTF_8));
        out.close();
        return s;
    }

    private static String lerTudo(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        byte[] pedaco = new byte[16384];
        int n;
        while ((n = in.read(pedaco)) > 0) buf.write(pedaco, 0, n);
        in.close();
        return new String(buf.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void ler(JSONArray arr, List<Item> destino) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i); if (o == null) continue;
            Item it = new Item();
            it.titulo = o.optString("titulo"); it.sub = o.optString("sub");
            it.img = o.optString("img"); it.uri = o.optString("uri");
            it.url = o.optString("url"); it.dur = o.optLong("dur"); it.ano = o.optInt("ano");
            it.donoId = o.optString("dono_id"); it.dono = o.optString("dono");
            destino.add(it);
        }
    }
}
