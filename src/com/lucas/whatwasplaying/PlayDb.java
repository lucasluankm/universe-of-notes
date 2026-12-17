package com.lucas.whatwasplaying;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Banco local (SQLite) das plays detectadas no celular.
 * Tudo fica no aparelho: sem conta, sem servidor, funciona offline.
 */
public class PlayDb extends SQLiteOpenHelper {

    private static final String NOME = "radar_local.db";
    private static final int VERSAO = 5;

    public PlayDb(Context ctx) {
        super(ctx.getApplicationContext(), NOME, null, VERSAO);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE plays ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "musica TEXT NOT NULL,"
                + "artista TEXT,"
                + "album TEXT,"
                + "inicio_ms INTEGER NOT NULL,"
                + "duracao_ms INTEGER,"
                + "impressao TEXT,"
                + "saida TEXT,"        // fone | alto-falante | desconhecido
                + "dormindo INTEGER,"  // 1 só com tela apagada+madrugada+carregando+tocando
                + "movimento TEXT,"    // andando | parado | desconhecido
                + "lugar TEXT,"        // em casa | fora de casa | desconhecido
                + "fonte TEXT,"        // celular | conta (mescla v1.3)
                + "capa_url TEXT,"     // CDN do Spotify ou arquivo local da sessão
                + "url TEXT,"          // link da faixa no Spotify
                + "contexto_tipo TEXT,"   // PLAYLIST/ARTIST/MUSIC... (origem)
                + "contexto_nome TEXT,"   // nome da playlist/álbum/perfil
                + "contexto_uri TEXT,"    // URI do contexto no Spotify
                + "contexto_img TEXT"     // capa do contexto
                + ")");
        db.execSQL("CREATE INDEX idx_plays_inicio ON plays(inicio_ms DESC)");
        criarTabelasExtras(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int antiga, int nova) {
        // v1.1: tabelas novas. v1.3: origem/capa/URL para a mescla com o
        // histórico da versão Muse. v1.6: contexto (álbum/playlist/
        // perfil) para agrupar as sessões por origem. Só adiciona
        // colunas: plays existentes sempre intactas.
        criarTabelasExtras(db);
        // v2.19: URI da faixa no histórico importado (capa do
        // Wrapped); bancos antigos ganham a coluna, plays intactas.
        adicionarColunaSeFaltar(db, "historico", "uri", "TEXT");
        adicionarColunaSeFaltar(db, "plays", "capa_url", "TEXT");
        adicionarColunaSeFaltar(db, "plays", "url", "TEXT");
        adicionarColunaSeFaltar(db, "plays", "contexto_tipo", "TEXT");
        adicionarColunaSeFaltar(db, "plays", "contexto_nome", "TEXT");
        adicionarColunaSeFaltar(db, "plays", "contexto_uri", "TEXT");
        adicionarColunaSeFaltar(db, "plays", "contexto_img", "TEXT");
        db.execSQL("UPDATE plays SET fonte='celular' WHERE fonte IS NULL OR fonte=''");
    }

    private void adicionarColunaSeFaltar(SQLiteDatabase db, String tabela,
                                         String coluna, String tipo) {
        Cursor c = db.rawQuery("PRAGMA table_info(" + tabela + ")", null);
        boolean existe = false;
        while (c.moveToNext()) {
            if (coluna.equals(c.getString(1))) { existe = true; break; }
        }
        c.close();
        if (!existe) db.execSQL("ALTER TABLE " + tabela + " ADD COLUMN "
                + coluna + " " + tipo);
    }

    private void criarTabelasExtras(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS historico ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "ts_ms INTEGER NOT NULL, musica TEXT, artista TEXT, album TEXT,"
                + "ms_tocado INTEGER, uri TEXT,"
                + "UNIQUE(ts_ms, musica, ms_tocado))");
        db.execSQL("CREATE TABLE IF NOT EXISTS votos ("
                + "musica TEXT, artista TEXT, vitorias INTEGER DEFAULT 0,"
                + "derrotas INTEGER DEFAULT 0, PRIMARY KEY(musica, artista))");
    }

    /** Uma play gravada. */
    public static class Play {
        public long id;
        public String musica, artista, album, impressao, saida, movimento, lugar;
        public String fonte = "celular", capaUrl, url;
        // Contexto de origem (v1.6): de onde a música estava tocando.
        public String contextoTipo, contextoNome, contextoUri, contextoImagem;
        public long inicioMs, duracaoMs;
        public boolean dormindo;

        public String horaTexto() {
            return new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                    .format(new Date(inicioMs));
        }

        /**
         * Linha de contexto normalizada (v1.9, ver EtiquetasContexto):
         * atividade (dormindo OU andando OU parado — dormindo vence,
         * inclusive em play antiga gravada "dormindo + parado") ·
         * saída (fone de ouvido/alto-falante) · lugar (em casa/fora
         * de casa). Dimensão sem dado é omitida, nunca inventada.
         */
        public String contextoTexto() {
            return EtiquetasContexto.linhaSemOrigem(
                    dormindo, movimento, saida, lugar);
        }

        /** Origem do registro, separada da atividade. */
        public String origemTexto() {
            return EtiquetasContexto.origem(fonte);
        }

        /** Linha completa: contexto + origem ("registrado pelo..."). */
        public String etiquetasTexto() {
            return EtiquetasContexto.linha(
                    dormindo, movimento, saida, lugar, fonte);
        }
    }

    public long inserir(Play p) {
        ContentValues v = new ContentValues();
        v.put("musica", p.musica);
        v.put("artista", p.artista);
        v.put("album", p.album);
        v.put("inicio_ms", p.inicioMs);
        v.put("duracao_ms", p.duracaoMs);
        v.put("impressao", p.impressao);
        v.put("saida", EtiquetasContexto.saidaParaGravar(p.saida));
        v.put("dormindo", p.dormindo ? 1 : 0);
        // Dormindo substitui andando/parado também na gravação.
        v.put("movimento", EtiquetasContexto.movimentoParaGravar(
                p.dormindo, p.movimento));
        v.put("lugar", EtiquetasContexto.lugarParaGravar(p.lugar));
        v.put("fonte", p.fonte == null ? "celular" : p.fonte);
        v.put("capa_url", p.capaUrl);
        v.put("url", p.url);
        v.put("contexto_tipo", p.contextoTipo);
        v.put("contexto_nome", p.contextoNome);
        v.put("contexto_uri", p.contextoUri);
        v.put("contexto_img", p.contextoImagem);
        return getWritableDatabase().insert("plays", null, v);
    }

    public List<Play> recentes(int limite) {
        List<Play> lista = new ArrayList<>();
        Cursor c = getReadableDatabase().query("plays", null, null, null,
                null, null, "inicio_ms DESC", String.valueOf(limite));
        while (c.moveToNext()) lista.add(ler(c));
        c.close();
        return lista;
    }

    public int total() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM plays", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    /** Plays marcadas como dormindo entre dois instantes (resumo da noite). */
    public List<Play> dormindoEntre(long deMs, long ateMs) {
        List<Play> lista = new ArrayList<>();
        Cursor c = getReadableDatabase().query("plays", null,
                "dormindo=1 AND inicio_ms>=? AND inicio_ms<=?",
                new String[]{String.valueOf(deMs), String.valueOf(ateMs)},
                null, null, "inicio_ms ASC");
        while (c.moveToNext()) lista.add(ler(c));
        c.close();
        return lista;
    }

    private Play ler(Cursor c) {
        Play p = new Play();
        p.id = c.getLong(c.getColumnIndexOrThrow("id"));
        p.musica = c.getString(c.getColumnIndexOrThrow("musica"));
        p.artista = c.getString(c.getColumnIndexOrThrow("artista"));
        p.album = c.getString(c.getColumnIndexOrThrow("album"));
        p.inicioMs = c.getLong(c.getColumnIndexOrThrow("inicio_ms"));
        p.duracaoMs = c.getLong(c.getColumnIndexOrThrow("duracao_ms"));
        p.impressao = c.getString(c.getColumnIndexOrThrow("impressao"));
        p.saida = c.getString(c.getColumnIndexOrThrow("saida"));
        p.dormindo = c.getInt(c.getColumnIndexOrThrow("dormindo")) == 1;
        p.movimento = c.getString(c.getColumnIndexOrThrow("movimento"));
        p.lugar = c.getString(c.getColumnIndexOrThrow("lugar"));
        int iFonte = c.getColumnIndex("fonte");
        p.fonte = iFonte >= 0 && c.getString(iFonte) != null
                ? c.getString(iFonte) : "celular";
        int iCapa = c.getColumnIndex("capa_url");
        p.capaUrl = iCapa >= 0 ? c.getString(iCapa) : null;
        int iUrl = c.getColumnIndex("url");
        p.url = iUrl >= 0 ? c.getString(iUrl) : null;
        p.contextoTipo = textoOuNull(c, "contexto_tipo");
        p.contextoNome = textoOuNull(c, "contexto_nome");
        p.contextoUri = textoOuNull(c, "contexto_uri");
        p.contextoImagem = textoOuNull(c, "contexto_img");
        return p;
    }

    private String textoOuNull(Cursor c, String coluna) {
        int i = c.getColumnIndex(coluna);
        return i >= 0 ? c.getString(i) : null;
    }

    /** Exportação JSON completa, com impressão digital para fusão futura. */
    public String exportarJson() throws Exception {
        JSONObject raiz = new JSONObject();
        raiz.put("app", "Universe of Notes (APK)");
        raiz.put("versao_exportacao", 3);
        raiz.put("exportado_em", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ",
                Locale.getDefault()).format(new Date()));
        raiz.put("fonte", "mesclado");
        JSONArray arr = new JSONArray();
        Cursor c = getReadableDatabase().query("plays", null, null, null,
                null, null, "inicio_ms ASC");
        while (c.moveToNext()) {
            Play p = ler(c);
            JSONObject o = new JSONObject();
            o.put("musica", p.musica);
            o.put("artista", p.artista == null ? "" : p.artista);
            o.put("album", p.album == null ? "" : p.album);
            o.put("inicio_ms", p.inicioMs);
            o.put("duracao_ms", p.duracaoMs);
            o.put("impressao_digital", p.impressao == null ? "" : p.impressao);
            // Exporta já normalizado: play antiga "dormindo + parado"
            // sai daqui só dormindo (movimento desconhecido).
            o.put("saida", EtiquetasContexto.saidaParaGravar(p.saida));
            o.put("dormindo", p.dormindo);
            o.put("movimento", EtiquetasContexto.movimentoParaGravar(
                    p.dormindo, p.movimento));
            o.put("lugar", EtiquetasContexto.lugarParaGravar(p.lugar));
            o.put("fonte", p.fonte == null ? "celular" : p.fonte);
            o.put("imagem_url", p.capaUrl == null ? "" : p.capaUrl);
            o.put("url", p.url == null ? "" : p.url);
            o.put("contexto_tipo", p.contextoTipo == null ? "" : p.contextoTipo);
            o.put("contexto_nome", p.contextoNome == null ? "" : p.contextoNome);
            o.put("contexto_uri", p.contextoUri == null ? "" : p.contextoUri);
            o.put("contexto_imagem_url",
                    p.contextoImagem == null ? "" : p.contextoImagem);
            arr.put(o);
        }
        c.close();
        raiz.put("plays", arr);
        return raiz.toString(2);
    }

    /**
     * Completa a capa das plays desta faixa que ainda estão sem
     * (v2.11: capa achada depois, via sessão/snapshot/Spotify).
     * Nunca apaga capa que já existe.
     */
    public int atualizarCapaFaixa(String musica, String artista,
                                  String capa) {
        if (capa == null || capa.isEmpty()) return 0;
        ContentValues v = new ContentValues();
        v.put("capa_url", capa);
        return getWritableDatabase().update("plays", v,
                "lower(musica)=lower(?) AND lower(ifnull(artista,''))"
                        + "=lower(?) AND (capa_url IS NULL OR capa_url='')",
                new String[]{musica == null ? "" : musica,
                        artista == null ? "" : artista});
    }

    /** Todas as plays locais, mais recentes primeiro. */
    public List<Play> todas() { return recentes(100000); }

    /** Contagem local por "musica|artista" (minúsculas) — badge ▶ N. */
    public java.util.Map<String,Integer> contagens() {
        java.util.Map<String,Integer> m = new java.util.HashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
            "SELECT lower(musica), lower(ifnull(artista,'')), COUNT(*) FROM plays GROUP BY 1,2", null);
        while (c.moveToNext()) m.put(c.getString(0)+"|"+c.getString(1), c.getInt(2));
        c.close(); return m;
    }

    /** Resultado de uma mescla de histórico importado. */
    public static class MesclaResultado {
        public int inseridas, duplicatas, enriquecidas;
    }

    /**
     * Mescla plays importadas (versão Muse / arquivo JSON) sem duplicar:
     * mesma música+artista dentro da janela = mesma reprodução; a play
     * local vence e é enriquecida com álbum/capa/URL. Ver MesclaRadar.
     */
    public MesclaResultado importarMescla(List<Play> importadas) {
        List<MesclaRadar.Item> existentes = new ArrayList<>();
        for (Play p : todas()) existentes.add(paraItem(p));
        List<MesclaRadar.Item> novas = new ArrayList<>();
        java.util.Map<MesclaRadar.Item, Play> origem =
                new java.util.IdentityHashMap<>();
        for (Play p : importadas) {
            MesclaRadar.Item i = paraItem(p);
            novas.add(i); origem.put(i, p);
        }
        MesclaRadar.Plano plano = MesclaRadar.planejar(existentes, novas);
        MesclaResultado r = new MesclaResultado();
        r.duplicatas = plano.duplicatas;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (MesclaRadar.Item i : plano.inserir) {
                Play p = origem.get(i);
                if (p.impressao == null || p.impressao.isEmpty()) {
                    p.impressao = MesclaRadar.impressao(i);
                }
                ContentValues v = new ContentValues();
                v.put("musica", p.musica); v.put("artista", p.artista);
                v.put("album", p.album); v.put("inicio_ms", p.inicioMs);
                v.put("duracao_ms", p.duracaoMs); v.put("impressao", p.impressao);
                v.put("saida", EtiquetasContexto.saidaParaGravar(p.saida));
                v.put("dormindo", p.dormindo ? 1 : 0);
                v.put("movimento", EtiquetasContexto.movimentoParaGravar(
                        p.dormindo, p.movimento));
                v.put("lugar", EtiquetasContexto.lugarParaGravar(p.lugar));
                v.put("fonte", p.fonte == null ? "conta" : p.fonte);
                v.put("capa_url", p.capaUrl); v.put("url", p.url);
                v.put("contexto_tipo", p.contextoTipo);
                v.put("contexto_nome", p.contextoNome);
                v.put("contexto_uri", p.contextoUri);
                v.put("contexto_img", p.contextoImagem);
                if (db.insert("plays", null, v) > 0) r.inseridas++;
            }
            for (MesclaRadar.Item[] par : plano.enriquecer) {
                Play imp = origem.get(par[1]);
                if (imp == null) continue;
                ContentValues v = new ContentValues();
                if (imp.album != null && !imp.album.isEmpty()) v.put("album", imp.album);
                if (imp.capaUrl != null && !imp.capaUrl.isEmpty()) v.put("capa_url", imp.capaUrl);
                if (imp.url != null && !imp.url.isEmpty()) v.put("url", imp.url);
                // A play local ganha também a origem que a conta viu:
                // é isso que agrupa a sessão como playlist/perfil/álbum.
                if (imp.contextoTipo != null && !imp.contextoTipo.isEmpty())
                    v.put("contexto_tipo", imp.contextoTipo);
                if (imp.contextoNome != null && !imp.contextoNome.isEmpty())
                    v.put("contexto_nome", imp.contextoNome);
                if (imp.contextoUri != null && !imp.contextoUri.isEmpty())
                    v.put("contexto_uri", imp.contextoUri);
                if (imp.contextoImagem != null && !imp.contextoImagem.isEmpty())
                    v.put("contexto_img", imp.contextoImagem);
                if (v.size() > 0 && db.update("plays", v, "id=?",
                        new String[]{String.valueOf(par[0].id)}) > 0) {
                    r.enriquecidas++;
                }
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return r;
    }

    private MesclaRadar.Item paraItem(Play p) {
        MesclaRadar.Item i = new MesclaRadar.Item(p.musica, p.artista, p.inicioMs);
        i.id = p.id; i.album = p.album; i.capaUrl = p.capaUrl;
        i.url = p.url; i.fonte = p.fonte == null ? "celular" : p.fonte;
        return i;
    }

    // ---- histórico estendido importado ----
    public static class Hist {
        public long tsMs, msTocado;
        public String musica, artista, album, uri;
    }
    /** Insere em lote com deduplicação; devolve quantas entraram. */
    public int inserirHistorico(List<Hist> lista) {
        SQLiteDatabase db = getWritableDatabase(); int n=0;
        db.beginTransaction();
        try {
            for (Hist h : lista) {
                ContentValues v = new ContentValues();
                v.put("ts_ms", h.tsMs); v.put("musica", h.musica);
                v.put("artista", h.artista); v.put("album", h.album);
                v.put("ms_tocado", h.msTocado);
                v.put("uri", h.uri);
                if (db.insertWithOnConflict("historico", null, v,
                        SQLiteDatabase.CONFLICT_IGNORE) > 0) n++;
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return n;
    }
    public List<Hist> historicoTodo() {
        List<Hist> l = new ArrayList<>();
        Cursor c = getReadableDatabase().query("historico", null, null, null,
                null, null, "ts_ms ASC");
        while (c.moveToNext()) { Hist h=new Hist();
            h.tsMs=c.getLong(c.getColumnIndexOrThrow("ts_ms"));
            h.msTocado=c.getLong(c.getColumnIndexOrThrow("ms_tocado"));
            h.musica=c.getString(c.getColumnIndexOrThrow("musica"));
            h.artista=c.getString(c.getColumnIndexOrThrow("artista"));
            h.album=c.getString(c.getColumnIndexOrThrow("album"));
            int iUri=c.getColumnIndex("uri");
            h.uri=iUri>=0?c.getString(iUri):null; l.add(h); }
        c.close(); return l;
    }
    public int historicoTotal() {
        Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM historico",null);
        int n=c.moveToFirst()?c.getInt(0):0; c.close(); return n;
    }

    // ---- batalha de músicas ----
    /**
     * Registra uma batalha inteira numa transação só: +1 vitória
     * para a vencedora e +1 derrota para a rival, ou nada (se algo
     * falhar no meio, o placar não fica pela metade). O placar mora
     * neste banco local, então atualizar o app por cima preserva
     * vitórias/derrotas junto com as plays.
     */
    public void votarBatalha(String vencedora, String artistaVencedora,
                             String rival, String artistaRival) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            votar(db, vencedora, artistaVencedora, true);
            votar(db, rival, artistaRival, false);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
    private void votar(SQLiteDatabase db, String musica, String artista,
                       boolean venceu) {
        db.execSQL("INSERT OR IGNORE INTO votos(musica,artista) VALUES(?,?)",
                new Object[]{musica, artista});
        db.execSQL("UPDATE votos SET "+(venceu?"vitorias=vitorias+1":"derrotas=derrotas+1")
                +" WHERE musica=? AND artista=?", new Object[]{musica, artista});
    }
    public void votar(String musica, String artista, boolean venceu) {
        SQLiteDatabase db=getWritableDatabase();
        db.execSQL("INSERT OR IGNORE INTO votos(musica,artista) VALUES(?,?)",
                new Object[]{musica, artista});
        db.execSQL("UPDATE votos SET "+(venceu?"vitorias=vitorias+1":"derrotas=derrotas+1")
                +" WHERE musica=? AND artista=?", new Object[]{musica, artista});
    }
    /** Zera votos/ranking do Desafio (v2.1). Plays ficam. */
    public void limparBatalha() {
        getWritableDatabase().execSQL("DELETE FROM votos");
    }
    public int[] placar(String musica, String artista) {
        Cursor c=getReadableDatabase().rawQuery(
            "SELECT vitorias,derrotas FROM votos WHERE musica=? AND artista=?",
            new String[]{musica, artista});
        int[] r = c.moveToFirst()? new int[]{c.getInt(0),c.getInt(1)} : new int[]{0,0};
        c.close(); return r;
    }
}
