package com.lucas.whatwasplaying;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Biblioteca ao vivo, só leitura (v2.18): API do Spotify com OAuth
 * Authorization Code + PKCE (veja Pkce.java). Sem client secret,
 * sem senha: só o Client ID público do app que o próprio Lucas
 * cria no Spotify for Developers. Tokens ficam só neste aparelho.
 * Nada aqui toca, pula ou controla reprodução — quem toca é o
 * Spotify; este app registra (Radar local) e lembra (Biblioteca,
 * tops). Busca playlists, álbuns salvos, artistas seguidos, tops
 * e faixas de álbum/playlist/artista para ver dentro do app.
 */
public class SpotifyLive {
    private static final String PREFS = "spotify_live";
    private static final String API = "https://api.spotify.com/v1";

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    public static String clientId(Context ctx) {
        return prefs(ctx).getString("client_id", "").trim();
    }
    public static void salvarClientId(Context ctx, String id) {
        prefs(ctx).edit().putString("client_id", id == null ? "" : id.trim()).apply();
    }
    public static boolean conectado(Context ctx) {
        return !prefs(ctx).getString("refresh_token", "").isEmpty();
    }
    public static void desconectar(Context ctx) {
        prefs(ctx).edit().remove("access_token").remove("refresh_token")
                .remove("expira_ms").apply();
    }

    /** Guarda verifier+state antes de abrir o navegador. */
    public static String prepararLogin(Context ctx) {
        String verifier = Pkce.gerarVerifier();
        String estado = Pkce.gerarVerifier().substring(0, 16);
        prefs(ctx).edit().putString("verifier", verifier)
                .putString("state", estado).apply();
        return Pkce.urlAutorizacao(clientId(ctx), verifier, estado);
    }

    /** Troca o código do callback pelos tokens. Roda fora da UI thread. */
    public static String concluirLogin(Context ctx, String codigo, String estado)
            throws Exception {
        SharedPreferences sp = prefs(ctx);
        if (estado == null || !estado.equals(sp.getString("state", ""))) {
            throw new Exception("state não confere; tente conectar de novo");
        }
        String corpo = Pkce.corpoTrocaToken(clientId(ctx), codigo,
                sp.getString("verifier", ""));
        JSONObject r = postForm("https://accounts.spotify.com/api/token", corpo);
        guardarTokens(ctx, r);
        return "conectado";
    }

    private static void guardarTokens(Context ctx, JSONObject r) throws Exception {
        String acesso = r.optString("access_token");
        if (acesso.isEmpty()) {
            throw new Exception("Spotify não devolveu token: "
                    + r.optString("error_description", r.optString("error", "?")));
        }
        SharedPreferences.Editor e = prefs(ctx).edit();
        e.putString("access_token", acesso);
        String refresh = r.optString("refresh_token");
        if (!refresh.isEmpty()) e.putString("refresh_token", refresh);
        e.putLong("expira_ms",
                System.currentTimeMillis() + r.optLong("expires_in", 3600) * 1000L);
        e.apply();
    }

    /** Token válido, renovando se venceu. */
    private static String token(Context ctx) throws Exception {
        SharedPreferences sp = prefs(ctx);
        String acesso = sp.getString("access_token", "");
        if (!acesso.isEmpty()
                && System.currentTimeMillis() < sp.getLong("expira_ms", 0) - 60000) {
            return acesso;
        }
        String refresh = sp.getString("refresh_token", "");
        if (refresh.isEmpty()) throw new Exception("não conectado ao Spotify");
        JSONObject r = postForm("https://accounts.spotify.com/api/token",
                Pkce.corpoRenovacao(clientId(ctx), refresh));
        guardarTokens(ctx, r);
        return prefs(ctx).getString("access_token", "");
    }

    /**
     * Faixas de um álbum/playlist para abrir dentro do app (v2.4),
     * paginado (álbum 50/página, playlist 100/página, teto de 500
     * para não travar a tela). Ordem original preservada, só para
     * ver as faixas dentro do app (sem play, v2.18).
     */
    public static java.util.List<Snapshot.Item> faixasContexto(
            Context ctx, String uriContexto) throws Exception {
        java.util.List<Snapshot.Item> out = new java.util.ArrayList<>();
        String id = uriContexto == null ? ""
                : uriContexto.substring(uriContexto.lastIndexOf(':') + 1);
        boolean album = uriContexto != null
                && uriContexto.startsWith("spotify:album:");
        boolean artista = uriContexto != null
                && uriContexto.startsWith("spotify:artist:");
        if (artista) {
            // v2.10: top-tracks foi removido para apps em modo de
            // desenvolvimento (fev/2026) e responde 403 — não é
            // escopo. Tenta o caminho antigo e, no 403, cai para a
            // busca de faixas do artista (relevância do Spotify,
            // filtrada pelo id dele), que continua liberada.
            JSONArray tracks = null;
            try {
                JSONObject r = get(token(ctx),
                        "/artists/" + id + "/top-tracks?market=BR");
                tracks = r.optJSONArray("tracks");
            } catch (Exception e) {
                if (e.getMessage() == null
                        || !e.getMessage().contains("403")) throw e;
                String nomeArtista = get(token(ctx), "/artists/" + id)
                        .optString("name");
                JSONObject busca = get(token(ctx),
                        EndpointsSpotify.buscaFaixasArtista(nomeArtista));
                JSONObject bloco = busca.optJSONObject("tracks");
                JSONArray achadas = bloco != null
                        ? bloco.optJSONArray("items") : null;
                tracks = new JSONArray();
                if (achadas != null) for (int i = 0; i < achadas.length(); i++) {
                    JSONObject faixa = achadas.optJSONObject(i);
                    if (faixa == null) continue;
                    JSONArray arts = faixa.optJSONArray("artists");
                    boolean dele = false;
                    if (arts != null) for (int j = 0; j < arts.length(); j++) {
                        JSONObject a = arts.optJSONObject(j);
                        if (a != null && id.equals(a.optString("id")))
                            dele = true;
                    }
                    if (dele) tracks.put(faixa);
                }
            }
            if (tracks != null) for (int i = 0; i < tracks.length(); i++) {
                JSONObject t = tracks.optJSONObject(i);
                if (t == null) continue;
                JSONObject alb = t.optJSONObject("album");
                Snapshot.Item it = new Snapshot.Item();
                it.titulo = t.optString("name");
                it.sub = artistasTexto(t.optJSONArray("artists"));
                it.img = alb != null
                        ? primeiraImagem(alb.optJSONArray("images")) : "";
                it.uri = t.optString("uri");
                it.url = urlExterna(t);
                it.dur = t.optLong("duration_ms");
                it.ano = alb != null ? anoDe(alb.optString("release_date")) : 0;
                out.add(it);
            }
            return out;
        }
        int limite = album ? 50 : 100;
        String tk = token(ctx);
        for (int offset = 0; offset < 500; offset += limite) {
            String caminho = album
                    ? "/albums/" + id + "/tracks?limit=" + limite
                            + "&offset=" + offset
                    : EndpointsSpotify.faixasPlaylist(id, limite, offset);
            JSONObject pagina = get(tk, caminho);
            JSONArray itens = pagina.optJSONArray("items");
            if (itens == null || itens.length() == 0) break;
            for (int i = 0; i < itens.length(); i++) {
                JSONObject embrulho = itens.optJSONObject(i);
                // v2.10: na resposta nova a faixa vem em "item"
                // (antes "track"); aceita os dois.
                JSONObject t = album ? embrulho
                        : (embrulho == null ? null
                                : embrulho.optJSONObject("item") != null
                                        ? embrulho.optJSONObject("item")
                                        : embrulho.optJSONObject("track"));
                if (t == null) {
                    // Faixa removida/local na playlist: mantém o
                    // lugar na lista, como no Spotify.
                    Snapshot.Item vazio = new Snapshot.Item();
                    vazio.titulo = "Faixa indisponível";
                    vazio.sub = ""; vazio.img = ""; vazio.uri = "";
                    vazio.url = ""; vazio.dur = 0; vazio.ano = 0;
                    out.add(vazio);
                    continue;
                }
                JSONObject alb = t.optJSONObject("album");
                Snapshot.Item it = new Snapshot.Item();
                it.titulo = t.optString("name");
                it.sub = artistasTexto(t.optJSONArray("artists"));
                it.img = alb != null
                        ? primeiraImagem(alb.optJSONArray("images")) : "";
                it.uri = t.optString("uri");
                it.url = urlExterna(t);
                it.dur = t.optLong("duration_ms");
                it.ano = alb != null ? anoDe(alb.optString("release_date")) : 0;
                out.add(it);
            }
            int total = pagina.optInt("total", out.size());
            if (out.size() >= total) break;
        }
        return out;
    }
    /**
     * Capa do álbum de uma faixa do Radar (v2.11): busca a faixa
     * exata e só aceita resultado com título+artista combinando.
     * Devolve "" se não achar — aí fica a reserva ♪ fosca.
     */
    public static String buscarCapaFaixa(Context ctx, String musica,
                                         String artista) throws Exception {
        JSONObject busca = get(token(ctx),
                EndpointsSpotify.buscaFaixa(musica, artista));
        JSONObject bloco = busca.optJSONObject("tracks");
        JSONArray itens = bloco != null ? bloco.optJSONArray("items") : null;
        if (itens == null) return "";
        for (int i = 0; i < itens.length(); i++) {
            JSONObject t = itens.optJSONObject(i);
            if (t == null) continue;
            if (!CapasRadar.combina(musica, artista, t.optString("name"),
                    artistasTexto(t.optJSONArray("artists")))) continue;
            JSONObject alb = t.optJSONObject("album");
            String img = alb != null
                    ? primeiraImagem(alb.optJSONArray("images")) : "";
            if (!img.isEmpty()) return img;
        }
        return "";
    }
    /**
     * Foto do artista para o Wrapped (v2.19): busca por nome e só
     * aceita artista com nome igual (normalizado). Devolve "" se
     * não achar — aí fica a reserva ♪ fosca redonda.
     */
    public static String buscarFotoArtista(Context ctx, String nome)
            throws Exception {
        JSONObject busca = get(token(ctx),
                EndpointsSpotify.buscaArtista(nome));
        JSONObject bloco = busca.optJSONObject("artists");
        JSONArray itens = bloco != null ? bloco.optJSONArray("items") : null;
        if (itens == null) return "";
        String alvo = CapasRadar.normalizar(nome);
        for (int i = 0; i < itens.length(); i++) {
            JSONObject a = itens.optJSONObject(i);
            if (a == null) continue;
            if (!alvo.equals(CapasRadar.normalizar(a.optString("name"))))
                continue;
            String img = primeiraImagem(a.optJSONArray("images"));
            if (!img.isEmpty()) return img;
        }
        return "";
    }
    /**
     * Busca tudo e grava o snapshot atualizado. Devolve um resumo em
     * português para mostrar na tela. Roda fora da UI thread.
     */
    public static String atualizar(Context ctx) throws Exception {
        String tk = token(ctx);
        Snapshot anterior = Snapshot.carregar(ctx);
        JSONObject raiz = new JSONObject();
        raiz.put("snapshot_data", new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date()));
        raiz.put("snapshot_origem", "ao vivo");
        raiz.put("snapshot_atualizado_ms", System.currentTimeMillis());

        String meuId = "";
        try { meuId = get(tk, "/me").optString("id"); } catch (Exception ignored) { }
        raiz.put("meu_id", meuId);
        // Playlists: todas, paginadas de 50 em 50.
        JSONArray playlists = new JSONArray();
        java.util.Map<String, String> topPorAno = new java.util.HashMap<>();
        int totalPlaylists = 0;
        for (int offset = 0; ; offset += 50) {
            JSONObject pagina = get(tk, "/me/playlists?limit=50&offset=" + offset);
            totalPlaylists = pagina.optInt("total", totalPlaylists);
            JSONArray itens = pagina.optJSONArray("items");
            if (itens == null || itens.length() == 0) break;
            for (int i = 0; i < itens.length(); i++) {
                JSONObject p = itens.optJSONObject(i);
                if (p == null) continue;
                String nome = p.optString("name");
                JSONObject dono = p.optJSONObject("owner");
                JSONObject it = item(nome,
                        totalPlaylist(p) > 0
                                ? totalPlaylist(p) + " músicas" : "",
                        primeiraImagem(p.optJSONArray("images")),
                        p.optString("uri"), urlExterna(p), 0, 0);
                it.put("dono_id", dono != null ? dono.optString("id") : "");
                it.put("dono", dono != null ? dono.optString("display_name") : "");
                playlists.put(it);
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("Your Top Songs (\\d{4})").matcher(nome);
                if (m.find()) topPorAno.put(m.group(1), p.optString("id"));
            }
            if (offset + itens.length() >= totalPlaylists) break;
        }
        raiz.put("playlists", playlists);
        raiz.put("playlists_total", totalPlaylists);

        // Álbuns salvos.
        JSONArray albuns = new JSONArray();
        JSONObject pagAlbuns = get(tk, "/me/albums?limit=50");
        JSONArray itensAlbuns = pagAlbuns.optJSONArray("items");
        if (itensAlbuns != null) {
            for (int i = 0; i < itensAlbuns.length(); i++) {
                JSONObject a = itensAlbuns.optJSONObject(i) != null
                        ? itensAlbuns.optJSONObject(i).optJSONObject("album") : null;
                if (a == null) continue;
                albuns.put(item(a.optString("name"), artistasTexto(a.optJSONArray("artists")),
                        primeiraImagem(a.optJSONArray("images")), a.optString("uri"),
                        urlExterna(a), 0, anoDe(a.optString("release_date"))));
            }
        }
        raiz.put("albuns", albuns);

        // Artistas seguidos (v2.5), paginados por cursor; se não
        // houver nenhum (ou a leitura falhar), cai para os artistas
        // do topo, sem inventar lista.
        JSONArray artistas = new JSONArray();
        try {
            String depois = "";
            for (int pagina = 0; pagina < 10; pagina++) {
                JSONObject r = get(tk, "/me/following?type=artist&limit=50"
                        + (depois.isEmpty() ? "" : "&after=" + depois));
                JSONObject bloco = r.optJSONObject("artists");
                JSONArray itens = bloco != null
                        ? bloco.optJSONArray("items") : null;
                if (itens == null || itens.length() == 0) break;
                for (int i = 0; i < itens.length(); i++) {
                    JSONObject a = itens.optJSONObject(i);
                    if (a == null) continue;
                    JSONArray generos = a.optJSONArray("genres");
                    String sub = generos != null && generos.length() > 0
                            ? generos.optString(0) : "";
                    artistas.put(item(a.optString("name"), sub,
                            primeiraImagem(a.optJSONArray("images")),
                            a.optString("uri"), urlExterna(a), 0, 0));
                }
                JSONObject cursores = bloco.optJSONObject("cursors");
                depois = cursores != null
                        ? cursores.optString("after") : "";
                if (depois == null || depois.isEmpty()) break;
            }
        } catch (Exception ignorado) { }
        if (artistas.length() == 0) {
            JSONObject topArtistas = get(tk,
                    "/me/top/artists?limit=20&time_range=long_term");
            JSONArray itensArtistas = topArtistas.optJSONArray("items");
            if (itensArtistas != null) {
                for (int i = 0; i < itensArtistas.length(); i++) {
                    JSONObject a = itensArtistas.optJSONObject(i);
                    if (a == null) continue;
                    JSONArray generos = a.optJSONArray("genres");
                    String sub = generos != null && generos.length() > 0
                            ? generos.optString(0) : "";
                    artistas.put(item(a.optString("name"), sub,
                            primeiraImagem(a.optJSONArray("images")),
                            a.optString("uri"), urlExterna(a), 0, 0));
                }
            }
        }
        raiz.put("artistas", artistas);

        // Top de sempre (long_term) e, se não houver playlist do ano atual,
        // o top recente (medium_term) ocupa o ano corrente.
        raiz.put("topAll", faixas(get(tk,
                "/me/top/tracks?limit=50&time_range=long_term").optJSONArray("items")));
        String anoAtual = new SimpleDateFormat("yyyy", Locale.US).format(new Date());
        if (!topPorAno.containsKey(anoAtual)) {
            raiz.put("top" + anoAtual, faixas(get(tk,
                    "/me/top/tracks?limit=50&time_range=medium_term")
                    .optJSONArray("items")));
        }
        // Tops por ano das playlists "Your Top Songs YYYY".
        for (java.util.Map.Entry<String, String> e : topPorAno.entrySet()) {
            try {
                JSONObject faixasPlaylist = get(tk,
                        EndpointsSpotify.faixasPlaylist(e.getValue(), 50, 0));
                JSONArray itens = faixasPlaylist.optJSONArray("items");
                JSONArray soFaixas = new JSONArray();
                if (itens != null) {
                    for (int i = 0; i < itens.length(); i++) {
                        JSONObject embrulho = itens.optJSONObject(i);
                        if (embrulho == null) continue;
                        JSONObject faixa = embrulho.optJSONObject("item");
                        if (faixa == null)
                            faixa = embrulho.optJSONObject("track");
                        if (faixa != null) soFaixas.put(faixa);
                    }
                }
                if (soFaixas.length() > 0)
                    raiz.put("top" + e.getKey(), faixas(soFaixas));
            } catch (Exception ignorado) {
                // Ano sem leitura: mantém a foto anterior abaixo.
            }
        }
        // Anos que a API não devolveu: mantém a foto anterior.
        for (String ano : Snapshot.ANOS) {
            String chave = "all".equals(ano) ? "topAll" : "top" + ano;
            if (!raiz.has(chave) && anterior.tops.containsKey(ano)) {
                raiz.put(chave, itensParaJson(anterior.tops.get(ano)));
            }
        }

        prefs(ctx).edit()
                .putLong("live_atualizado_ms", System.currentTimeMillis())
                .apply();

        Snapshot.salvarAtualizado(ctx, raiz.toString());
        return "ao vivo: " + playlists.length() + " playlists, "
                + albuns.length() + " álbuns, " + artistas.length() + " artistas";
    }

    /** Total de faixas da playlist: campo renomeado tracks->items
     *  nas restrições de fev/2026; aceita os dois (v2.10). */
    private static int totalPlaylist(JSONObject p) {
        JSONObject bloco = p.optJSONObject("items");
        if (bloco == null) bloco = p.optJSONObject("tracks");
        return bloco != null ? bloco.optInt("total") : 0;
    }

    // ---------------------------------------------------------- conversão
    private static JSONObject item(String titulo, String sub, String img,
                                   String uri, String url, long dur, int ano)
            throws Exception {
        JSONObject o = new JSONObject();
        o.put("titulo", titulo == null ? "" : titulo);
        o.put("sub", sub == null ? "" : sub);
        o.put("img", img == null ? "" : img);
        o.put("uri", uri == null ? "" : uri);
        o.put("url", url == null ? "" : url);
        o.put("dur", dur);
        o.put("ano", ano);
        return o;
    }

    private static JSONArray faixas(JSONArray tracks) throws Exception {
        JSONArray out = new JSONArray();
        if (tracks == null) return out;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t == null) continue;
            JSONObject album = t.optJSONObject("album");
            out.put(item(t.optString("name"),
                    artistasTexto(t.optJSONArray("artists")),
                    album != null ? primeiraImagem(album.optJSONArray("images")) : "",
                    t.optString("uri"), urlExterna(t),
                    t.optLong("duration_ms"),
                    album != null ? anoDe(album.optString("release_date")) : 0));
        }
        return out;
    }

    private static JSONArray itensParaJson(java.util.List<Snapshot.Item> itens)
            throws Exception {
        JSONArray out = new JSONArray();
        if (itens != null) {
            for (Snapshot.Item i : itens) {
                out.put(item(i.titulo, i.sub, i.img, i.uri, i.url, i.dur, i.ano));
            }
        }
        return out;
    }

    private static String artistasTexto(JSONArray artistas) {
        if (artistas == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < artistas.length(); i++) {
            JSONObject a = artistas.optJSONObject(i);
            if (a == null) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(a.optString("name"));
        }
        return sb.toString();
    }

    private static String primeiraImagem(JSONArray imagens) {
        if (imagens == null || imagens.length() == 0) return "";
        JSONObject img = imagens.optJSONObject(0);
        return img != null ? img.optString("url") : "";
    }

    private static String urlExterna(JSONObject o) {
        JSONObject ext = o != null ? o.optJSONObject("external_urls") : null;
        return ext != null ? ext.optString("spotify") : "";
    }

    private static int anoDe(String data) {
        if (data == null || data.length() < 4) return 0;
        try { return Integer.parseInt(data.substring(0, 4)); }
        catch (Exception e) { return 0; }
    }

    // ---------------------------------------------------------- HTTP
    private static final long[] ESPERAS_RETRY_MS = {900L, 1800L, 3200L};
    private static boolean ehTransitorio(int codigo) {
        return codigo == 429 || codigo == 500
                || codigo == 502 || codigo == 503;
    }
    private static JSONObject get(String token, String caminho) throws Exception {
        // GET é idempotente — 500/502/503/429 tenta de novo com
        // espera crescente antes de virar erro na tela.
        int codigo = -1;
        String corpo = "";
        for (int tentativa = 0; ; tentativa++) {
            HttpURLConnection c = (HttpURLConnection) new URL(API + caminho).openConnection();
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            codigo = c.getResponseCode();
            corpo = ler(codigo >= 400 ? c.getErrorStream() : c.getInputStream());
            if (!ehTransitorio(codigo)
                    || tentativa >= ESPERAS_RETRY_MS.length)
                break;
            Thread.sleep(ESPERAS_RETRY_MS[tentativa]);
        }
        if (codigo == 204 || corpo.trim().isEmpty()) return new JSONObject();
        if (codigo >= 400) {
            throw new Exception(EndpointsSpotify.mensagemErro(codigo));
        }
        return new JSONObject(corpo);
    }

    private static JSONObject postForm(String url, String corpo) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        OutputStream out = c.getOutputStream();
        out.write(corpo.getBytes(StandardCharsets.UTF_8));
        out.close();
        int codigo = c.getResponseCode();
        String resposta = ler(codigo >= 400 ? c.getErrorStream() : c.getInputStream());
        if (resposta.trim().isEmpty()) {
            throw new Exception("Spotify respondeu " + codigo + " sem corpo");
        }
        JSONObject json = new JSONObject(resposta);
        if (codigo >= 400) {
            throw new Exception("Spotify: "
                    + json.optString("error_description",
                            json.optString("error", "erro " + codigo)));
        }
        return json;
    }

    private static String ler(InputStream in) throws Exception {
        if (in == null) return "";
        BufferedReader br = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String linha;
        while ((linha = br.readLine()) != null) sb.append(linha);
        br.close();
        return sb.toString();
    }
}
