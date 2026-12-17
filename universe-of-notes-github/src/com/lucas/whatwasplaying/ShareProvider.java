package com.lucas.whatwasplaying;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.provider.OpenableColumns;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Serve arquivos do cache para fora do app, só leitura:
 *  - compartilhar/<arquivo>.png — card de sessão (folha de
 *    compartilhamento do Android);
 *  - updates/<arquivo>.apk — atualização baixada do GitHub,
 *    entregue ao instalador do sistema (v2.19, padrão Piano).
 * É o papel que o FileProvider do AndroidX faria; aqui são
 * poucas linhas e nenhuma dependência externa. Nunca sai das
 * duas pastas permitidas.
 */
public class ShareProvider extends ContentProvider {

    static final String AUTORIDADE = "com.lucas.whatwasplaying.share";
    static final String MIME_APK =
            "application/vnd.android.package-archive";

    @Override
    public boolean onCreate() { return true; }

    private File resolver(Uri uri) throws IOException {
        java.util.List<String> partes = uri.getPathSegments();
        // Legado: content://.../sessao.png (card de sessão).
        if (partes.size() == 1) {
            partes = java.util.Arrays.asList("compartilhar", partes.get(0));
        }
        if (partes.size() != 2) throw new FileNotFoundException("caminho");
        String pasta = partes.get(0);
        String nome = partes.get(1);
        boolean compartilhar = "compartilhar".equals(pasta)
                && nome.toLowerCase().endsWith(".png");
        boolean atualizacao = "updates".equals(pasta)
                && nome.toLowerCase().endsWith(".apk");
        if (!compartilhar && !atualizacao)
            throw new FileNotFoundException("fora das pastas permitidas");
        if (nome.contains("/") || nome.contains("\\"))
            throw new FileNotFoundException("arquivo inválido");
        File base = new File(getContext().getCacheDir(), pasta)
                .getCanonicalFile();
        File arquivo = new File(base, nome).getCanonicalFile();
        if (!arquivo.getPath().startsWith(base.getPath() + File.separator))
            throw new FileNotFoundException("fora da pasta permitida");
        return arquivo;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        if (!"r".equals(mode))
            throw new FileNotFoundException("somente leitura");
        try {
            File arquivo = resolver(uri);
            if (!arquivo.isFile())
                throw new FileNotFoundException("arquivo não encontrado");
            return ParcelFileDescriptor.open(arquivo,
                    ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IOException e) {
            FileNotFoundException embrulho =
                    new FileNotFoundException(e.getMessage());
            embrulho.initCause(e);
            throw embrulho;
        }
    }

    @Override
    public String getType(Uri uri) {
        String nome = uri.getLastPathSegment();
        if (nome != null && nome.toLowerCase().endsWith(".apk"))
            return MIME_APK;
        return "image/png";
    }

    @Override
    public Cursor query(Uri uri, String[] p, String s, String[] a, String o) {
        MatrixCursor cursor = new MatrixCursor(new String[]{
                OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        try {
            File arquivo = resolver(uri);
            if (arquivo.isFile())
                cursor.addRow(new Object[]{
                        arquivo.getName(), arquivo.length()});
        } catch (Exception ignored) { }
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override
    public int delete(Uri uri, String s, String[] a) { return 0; }

    @Override
    public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
