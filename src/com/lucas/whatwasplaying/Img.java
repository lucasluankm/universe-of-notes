package com.lucas.whatwasplaying;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Carregador de capas: baixa do CDN do Spotify uma vez e guarda em cache
 * local (filesDir/capas). É o ÚNICO uso da permissão INTERNET na v1.1 —
 * nenhum dado de Lucas sai do aparelho.
 */
public class Img {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler UI = new Handler(Looper.getMainLooper());

    /** Sobe a arte do Spotify para 640px quando o tamanho é conhecido. */
    public static String maiorQualidade(String url) {
        if (url == null) return null;
        return url.replace("ab67616d00001e02", "ab67616d0000b273")
                  .replace("ab67616d00004851", "ab67616d0000b273");
    }
    public static void carregar(final Context ctx, String urlBruta,
                                final ImageView alvo) {
        final String url = maiorQualidade(urlBruta);
        // v2.11: sem URL/falha mantém a reserva ♪ já posta na
        // miniatura — nunca volta para o quadrado cinza vazio.
        if (url == null || url.isEmpty()) return;
        if (!url.startsWith("http")) {
            // capa salva da sessão de mídia (arquivo local)
            try {
                Bitmap local = BitmapFactory.decodeFile(url);
                if (local != null) alvo.setImageBitmap(local);
            } catch (Exception ignored) { }
            return;
        }
        alvo.setTag(url);
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = obter(ctx, url);
                if (bmp == null) return;
                UI.post(new Runnable() {
                    @Override public void run() {
                        if (url.equals(alvo.getTag())) alvo.setImageBitmap(bmp);
                    }
                });
            }
        });
    }
    private static Bitmap obter(Context ctx, String url) {
        try {
            File dir = new File(ctx.getFilesDir(), "capas"); dir.mkdirs();
            File f = new File(dir, Integer.toHexString(url.hashCode()) + ".jpg");
            if (f.exists() && f.length() > 0) return BitmapFactory.decodeFile(f.getPath());
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            InputStream in = c.getInputStream();
            FileOutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close(); in.close();
            return BitmapFactory.decodeFile(f.getPath());
        } catch (Exception e) { return null; }
    }
}
