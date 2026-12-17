package com.lucas.whatwasplaying;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Auto-update via GitHub Releases (v2.19), padrão Piano Virtual:
 * consulta a última release do repo fixo
 * (lucasluankm/universe-of-notes), compara a tag com a versão
 * instalada, baixa o asset .apk seguindo só redirecionamentos
 * de hosts oficiais do GitHub e abre o instalador do sistema.
 *
 * O repositório ainda NÃO existe: a API responde 404 e aqui isso
 * vira o status "nao_publicado" — o prompt automático fica em
 * silêncio e o botão manual explica, sem crash e sem fingir que
 * está atualizado. Nada é publicado por este código.
 */
public class AtualizadorGithub {

    public interface Ouvinte {
        /** status: disponivel | atual | nao_publicado | sem_apk |
         *  permissao | instalando | progresso | erro */
        void resultado(String status, String tag, String url,
                       int percent);
    }

    private static final Handler UI = new Handler(Looper.getMainLooper());

    public static String versaoInstalada(Context ctx) {
        try {
            String v = ctx.getPackageManager()
                    .getPackageInfo(ctx.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Exception e) {
            return "";
        }
    }

    /** Verifica em segundo plano; ouvinte chamado na UI thread. */
    public static void verificar(final Context ctx,
                                 final Ouvinte ouvinte) {
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                try {
                    conn = abrir(new URL(
                            AtualizacaoGithub.API_ULTIMA_RELEASE));
                    conn.setRequestProperty("Accept",
                            "application/vnd.github+json");
                    conn.setRequestProperty("X-GitHub-Api-Version",
                            "2022-11-28");
                    int codigo = conn.getResponseCode();
                    if (codigo == HttpURLConnection.HTTP_NOT_FOUND) {
                        entregar(ouvinte, "nao_publicado", "", "", 0);
                        return;
                    }
                    if (codigo < 200 || codigo >= 300) {
                        entregar(ouvinte, "erro", "", "", 0);
                        return;
                    }
                    JSONObject release = new JSONObject(
                            lerTudo(conn.getInputStream()));
                    String tag = release.optString("tag_name", "");
                    if (tag.isEmpty() || AtualizacaoGithub
                            .compararVersoes(tag, versaoInstalada(ctx)) <= 0) {
                        entregar(ouvinte, "atual", tag, "", 0);
                        return;
                    }
                    JSONArray assets = release.optJSONArray("assets");
                    List<String> nomes = new ArrayList<>();
                    List<String> urls = new ArrayList<>();
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject asset = assets.optJSONObject(i);
                            if (asset == null) continue;
                            nomes.add(asset.optString("name", ""));
                            urls.add(asset.optString(
                                    "browser_download_url", ""));
                        }
                    }
                    String apk = AtualizacaoGithub.escolherApk(nomes, urls);
                    if (apk == null) {
                        entregar(ouvinte, "sem_apk", tag, "", 0);
                        return;
                    }
                    entregar(ouvinte, "disponivel", tag, apk, 0);
                } catch (Exception e) {
                    entregar(ouvinte, "erro", "", "", 0);
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    /** Baixa o APK da release e abre o instalador do sistema. */
    public static void baixarEInstalar(final Activity activity,
                                       final String url,
                                       final Ouvinte ouvinte) {
        if (!AtualizacaoGithub.urlDownloadValida(url)) {
            entregar(ouvinte, "erro", "", "", 0);
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File dir = new File(activity.getCacheDir(), "updates");
                    if (!dir.exists() && !dir.mkdirs())
                        throw new IllegalStateException("cache");
                    File temporario = new File(dir,
                            "UniverseOfNotes-update.apk.part");
                    File apk = new File(dir, "UniverseOfNotes-update.apk");
                    baixarSeguindoRedirecionamentos(
                            new URL(url), temporario, ouvinte);
                    if (apk.exists() && !apk.delete())
                        throw new IllegalStateException("cache");
                    if (!temporario.renameTo(apk))
                        throw new IllegalStateException("cache");
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                            && !activity.getPackageManager()
                                    .canRequestPackageInstalls()) {
                        entregar(ouvinte, "permissao", "", url, 100);
                        return;
                    }
                    entregar(ouvinte, "instalando", "", url, 100);
                    abrirInstalador(activity, apk, ouvinte);
                } catch (Exception e) {
                    entregar(ouvinte, "erro", "", url, 0);
                }
            }
        }).start();
    }

    public static boolean podeInstalar(Context ctx) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                || ctx.getPackageManager().canRequestPackageInstalls();
    }

    private static void baixarSeguindoRedirecionamentos(
            URL inicio, File destino, Ouvinte ouvinte) throws Exception {
        URL atual = inicio;
        for (int redirecionamentos = 0;
             redirecionamentos <= 5; redirecionamentos++) {
            if (!AtualizacaoGithub.hostDownloadPermitido(atual))
                throw new SecurityException("host");
            HttpURLConnection conn = abrir(atual);
            conn.setInstanceFollowRedirects(false);
            int codigo = conn.getResponseCode();
            if (codigo == HttpURLConnection.HTTP_MOVED_PERM
                    || codigo == HttpURLConnection.HTTP_MOVED_TEMP
                    || codigo == HttpURLConnection.HTTP_SEE_OTHER
                    || codigo == 307 || codigo == 308) {
                String destinoUrl = conn.getHeaderField("Location");
                conn.disconnect();
                if (destinoUrl == null)
                    throw new IllegalStateException("redirect");
                atual = new URL(atual, destinoUrl);
                continue;
            }
            if (codigo < 200 || codigo >= 300) {
                conn.disconnect();
                throw new IllegalStateException("http");
            }
            long total = conn.getContentLengthLong();
            long baixado = 0;
            int ultimoPercent = -1;
            try (InputStream in = conn.getInputStream();
                 OutputStream out = new FileOutputStream(destino)) {
                byte[] buffer = new byte[8192];
                int lidos;
                while ((lidos = in.read(buffer)) != -1) {
                    out.write(buffer, 0, lidos);
                    baixado += lidos;
                    if (total > 0) {
                        int percent = (int) Math.min(
                                100, baixado * 100 / total);
                        if (percent != ultimoPercent) {
                            ultimoPercent = percent;
                            entregar(ouvinte, "progresso", "", "", percent);
                        }
                    }
                }
            } finally {
                conn.disconnect();
            }
            return;
        }
        throw new IllegalStateException("redirects");
    }

    private static void abrirInstalador(final Activity activity,
                                        final File apk,
                                        final Ouvinte ouvinte) {
        UI.post(new Runnable() {
            @Override public void run() {
                Uri uri = new Uri.Builder()
                        .scheme("content")
                        .authority(ShareProvider.AUTORIDADE)
                        .appendPath("updates")
                        .appendPath(apk.getName())
                        .build();
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, ShareProvider.MIME_APK);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    activity.startActivity(intent);
                } catch (Exception e) {
                    entregar(ouvinte, "erro", "", "", 0);
                }
            }
        });
    }

    private static HttpURLConnection abrir(URL url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("User-Agent",
                "UniverseOfNotes Android");
        return conn;
    }

    private static String lerTudo(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buffer = new char[8192];
            int lidos;
            while ((lidos = reader.read(buffer)) != -1)
                sb.append(buffer, 0, lidos);
        }
        return sb.toString();
    }

    private static void entregar(final Ouvinte ouvinte,
                                 final String status, final String tag,
                                 final String url, final int percent) {
        if (ouvinte == null) return;
        UI.post(new Runnable() {
            @Override public void run() {
                ouvinte.resultado(status, tag, url, percent);
            }
        });
    }
}
