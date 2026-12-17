package com.lucas.whatwasplaying;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.service.notification.NotificationListenerService;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.graphics.Outline;
import android.view.ViewOutlineProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * "Universe of Notes" — diário musical pessoal (v2.24): Radar,
 * Biblioteca (Artistas/Álbuns/Playlists mais ouvidos, sem play),
 * Desafio só de votação, Tops, Wrapped e Histórico. O MP3 e todo
 * o controle de reprodução saíram por decisão do Lucas; quem toca
 * é o Spotify, e este app registra e lembra. Tudo em código, sem
 * XML de layout, para compilar sem Gradle.
 */
public class MainActivity extends Activity {

    private static final int PEDIDO_EXPORTAR = 10;
    private static final int PEDIDO_IMPORTAR = 11;
    private static final int PEDIDO_SNAPSHOT = 12;
    private static final int PEDIDO_MESCLA = 13;
    private static final int PEDIDO_CAPA = 15;
    private static final int ROSA = Color.WHITE;
    private static final int CIANO = Color.WHITE;
    private static final int AMARELO = Color.rgb(220,220,220);
    private static final int TEXTO = Color.WHITE;
    private static final int SUAVE = Color.rgb(190,190,190);
    // Preto fosco em todo o aplicativo (v2.1): carvão macio, sem
    // o preto forte/brilhante da v2.0.
    private static final int FUNDO = Color.rgb(23,23,23);
    private static final int CARTAO = Color.rgb(34,34,34);
    private static final int CARTAO_BORDA = Color.rgb(42,42,42);

    private PlayDb db;
    private Snapshot snap;
    private LinearLayout conteudo;
    private ScrollView rolagem;
    private LinearLayout barra;
    private String aba = "radar";
    private String bibCat = "artistas"; // v2.12: Artistas primeiro
    private String maisCat = "menu";
    private String anoSel = "2026";
    private String radarBusca = "";
    private int radarPassos = 0; // Ver mais passo a passo (v2.1)
    private final java.util.Set<String> radarExpandidos = new java.util.HashSet<>();
    private String bibModo = "grade"; // grade | detalhes
    private String bibBuscaTexto = "";
    private LinearLayout listaBib;
    private LinearLayout listaRadar;
    // v2.21: card Tocando agora (só visualização, sem controles).
    private LinearLayout tocandoAgoraBox;
    private TextView tocandoAgoraStatus, tocandoAgoraTempos;
    private ProgressBar tocandoAgoraBarra;
    private String tocandoAgoraAssinatura = "";
    private final Runnable tocandoAgoraTick = new Runnable() {
        @Override public void run() {
            if (!"radar".equals(aba) || tocandoAgoraBox == null) return;
            preencherTocandoAgora();
            relogio.postDelayed(this, 1000);
        }
    };
    // v2.11: índices de capa do Radar + buscas em andamento +
    // atualização da Biblioteca em segundo plano.
    private final Map<String, String> capaPorFaixa = new HashMap<>();
    private final Map<String, String> capaPorAlbum = new HashMap<>();
    // v2.19 Wrapped: capas por URI/artista + buscadas em segundo plano.
    private final Map<String, String> capaPorUri = new HashMap<>();
    private final Map<String, String> capaArtista = new HashMap<>();
    private final Map<String, String> capasWrapped = new HashMap<>();
    private final Set<String> capasWrappedTentadas = new HashSet<>();
    private int wrappedBuscasNestaTela = 0;
    private String wrappedPeriodo = "mes"; // mes | ano | sempre
    private String wrappedModo = "grade"; // grade | detalhes
    private int wrappedCard = -1; // >=0: cards em tela cheia
    private WrappedDados.Resultado wrappedCache;
    private String wrappedCacheChave = "";
    private boolean promptAtualizacaoMostrado = false;
    private String statusAtualizacaoApp = "";
    private AlertDialog dialogoDownload;
    private TextView textoDownload;
    private final Set<String> capasBuscando = new HashSet<>();
    private volatile boolean atualizandoBiblioteca = false;
    private Snapshot.Item capaEditandoItem;
    private String topCat = "musicas"; // musicas|artistas|playlists|albuns
    private final Set<Long> sessoesAbertas = new HashSet<>();
    private String compA = "2025", compB = "2026";
    private Snapshot.Item batalhaA, batalhaB;
    private long ultimoVotoBatalhaMs = 0;
    private int musicaDiaExtra = 0;
    private final Handler relogio = new Handler(Looper.getMainLooper());
    // Detalhe de playlist/álbum aberto dentro do app (v2.4).
    private Snapshot.Item detalheItem;
    private String detalheTipo = ""; // playlist | album
    private final Map<String, List<Snapshot.Item>> faixasCache =
            new HashMap<>();
    private String detalheErro = "";
    private boolean detalheCarregando = false;
    // Posição de rolagem por aba: interagir numa lista (expandir
    // sessão, filtro, categoria) não pode jogar a tela para o topo.
    private final PosicaoTela posicaoTela = new PosicaoTela();

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        db = new PlayDb(this);
        // v2.1: desafio limpo uma vez (votos de teste fora); depois
        // só limpa pelo botão "Limpar o desafio", com confirmação.
        SharedPreferences sp21 = getSharedPreferences("v21", MODE_PRIVATE);
        if (!sp21.getBoolean("desafio_limpo", false)) {
            db.limparBatalha();
            sp21.edit().putBoolean("desafio_limpo", true).apply();
        }
        bibModo = getSharedPreferences("aparencia", MODE_PRIVATE)
                .getString("bib_modo", "grade");
        wrappedModo = getSharedPreferences("aparencia", MODE_PRIVATE)
                .getString("wrapped_modo", "grade");
        importarSementeRadar();
        snap = Snapshot.carregar(this);
        ResumoNoiteReceiver.agendar(this);
        pedirPermissoesOpcionais();
        montarTela();
        tratarCallback(getIntent());
        atualizarBibliotecaSeAppAtualizou();
        // v2.19: prompt de atualização do app ao abrir (silêncio
        // enquanto o repo do GitHub não existir — ver Atualizações).
        verificarAtualizacaoApp(false);
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        tratarCallback(intent);
    }
    /** Volta do login do Spotify: whatwasplaying://callback?code=... */
    private void tratarCallback(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri uri = intent.getData();
        if (!"whatwasplaying".equals(uri.getScheme())) return;
        final String codigo = uri.getQueryParameter("code");
        final String estado = uri.getQueryParameter("state");
        String erro = uri.getQueryParameter("error");
        if (erro != null) {
            Toast.makeText(this, "Spotify recusou: " + erro, Toast.LENGTH_LONG).show();
            return;
        }
        if (codigo == null) return;
        Toast.makeText(this, "Conectando ao Spotify…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    SpotifyLive.concluirLogin(MainActivity.this, codigo, estado);
                    final String resumo = SpotifyLive.atualizar(MainActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            snap = Snapshot.carregar(MainActivity.this);
                            Toast.makeText(MainActivity.this,
                                    "Conectado! Biblioteca " + resumo,
                                    Toast.LENGTH_LONG).show();
                            mostrarAba("biblioteca");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            Toast.makeText(MainActivity.this,
                                    "Não conectou: " + e.getMessage(),
                                    Toast.LENGTH_LONG).show();
                            mostrarAba("notas");
                        }
                    });
                }
            }
        }).start();
    }
    @Override protected void onResume() {
        super.onResume();
        // Se o acesso está ligado mas o serviço caiu (bateria da Samsung
        // adora matar serviço), pede para o Android reconectar o ouvinte.
        if (acessoNotificacoesLigado()) {
            try {
                NotificationListenerService.requestRebind(
                        new ComponentName(this, RadarListenerService.class));
            } catch (Exception ignored) { }
        }
        mostrarAba(aba);
    }
    @Override protected void onPause() {
        relogio.removeCallbacks(tocandoAgoraTick);
        super.onPause();
    }
    @Override public void onBackPressed() {
        if (wrappedCard >= 0) {
            wrappedCard = -1; mostrarAba("mais");
        } else if (detalheItem != null) {
            detalheItem = null; detalheTipo = "";
            mostrarAba("biblioteca");
        } else if ("mais".equals(aba) && !"menu".equals(maisCat)) {
            maisCat = "menu"; mostrarAba("mais");
        } else super.onBackPressed();
    }

    /**
     * Semente do histórico do Radar da versão Muse
     * (assets/radar-muse.json; v1.7 = 219 plays com contexto de
     * origem). Entra uma única vez por versão da semente, mesclada
     * sem duplicar: quem atualiza por cima ganha só as plays novas,
     * as locais vencem e são enriquecidas com álbum/capa/contexto.
     * Mesclas futuras são manuais, no Radar (importar JSON).
     */
    private void importarSementeRadar() {
        android.content.SharedPreferences sp =
                getSharedPreferences("radar", MODE_PRIVATE);
        if (sp.getBoolean("semente_muse_v17", false)) return;
        try {
            InputStream in = getAssets().open("radar-muse.json");
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(); String linha;
            while ((linha = br.readLine()) != null) sb.append(linha);
            br.close();
            db.importarMescla(lerPlaysRadar(sb.toString()));
            sp.edit().putBoolean("semente_muse_v17", true)
                    .putBoolean("semente_muse_v16", true)
                    .putBoolean("semente_muse_v13", true).apply();
        } catch (Exception ignored) {
            // sem marcador: tenta de novo na próxima abertura
        }
    }

    /** Lê o formato de exportação do Radar (versão Muse ou backup do APK). */
    private List<PlayDb.Play> lerPlaysRadar(String json) throws Exception {
        JSONObject raiz = new JSONObject(json);
        JSONArray arr = raiz.getJSONArray("plays");
        String fonteRaiz = raiz.optString("fonte", "conta");
        List<PlayDb.Play> lista = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i); if (o == null) continue;
            PlayDb.Play play = new PlayDb.Play();
            play.musica = o.optString("musica", o.optString("track", ""));
            if (play.musica.isEmpty()) continue;
            play.artista = o.optString("artista", o.optString("artist", ""));
            play.album = o.optString("album", "");
            play.inicioMs = o.optLong("inicio_ms", 0);
            if (play.inicioMs <= 0) continue;
            play.duracaoMs = o.optLong("duracao_ms", 0);
            play.impressao = o.optString("impressao_digital", "");
            play.saida = o.optString("saida", "desconhecido");
            play.dormindo = o.optBoolean("dormindo", false);
            play.movimento = o.optString("movimento", "desconhecido");
            play.lugar = o.optString("lugar", "desconhecido");
            String fonte = o.optString("fonte", fonteRaiz);
            play.fonte = "celular".equals(fonte) ? "celular" : "conta";
            play.capaUrl = o.optString("imagem_url", o.optString("capa_url", ""));
            play.url = o.optString("url", "");
            // Contexto de origem (v1.6): álbum/playlist/perfil.
            play.contextoTipo = o.optString("contexto_tipo",
                    o.optString("contextType", ""));
            play.contextoNome = o.optString("contexto_nome",
                    o.optString("contextName", ""));
            play.contextoUri = o.optString("contexto_uri",
                    o.optString("contextUri", ""));
            play.contextoImagem = o.optString("contexto_imagem_url",
                    o.optString("contextImageUrl", ""));
            lista.add(play);
        }
        return lista;
    }

    // ------------------------------------------------------------ estrutura
    private void montarTela() {
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(FUNDO);
        LinearLayout coluna = new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);
        coluna.setBackgroundColor(FUNDO);
        rolagem = new ScrollView(this);
        rolagem.setBackgroundColor(FUNDO);
        // v2.24 responsivo: conteúdo nunca mais largo que a tela
        // (palavra longa sem espaço não estica nem corta a direita).
        rolagem.setFillViewport(true);
        rolagem.setHorizontalScrollBarEnabled(false);
        conteudo = new LinearLayout(this);
        conteudo.setOrientation(LinearLayout.VERTICAL);
        conteudo.setPadding(dp(margemTelaDp()), dp(8),
                dp(margemTelaDp()), dp(64));
        conteudo.setBackgroundColor(FUNDO);
        rolagem.addView(conteudo,
                new ScrollView.LayoutParams(-1, -2));
        coluna.addView(rolagem, new LinearLayout.LayoutParams(-1, 0, 1f));
        barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setBackgroundColor(FUNDO);
        barra.setPadding(dp(12), dp(6), dp(12), dp(12));
        coluna.addView(barra);
        raiz.addView(coluna, new FrameLayout.LayoutParams(-1, -1));
        setContentView(raiz);
        montarBarra();
        mostrarAba("radar");
    }

    private void montarBarra() {
        barra.removeAllViews();
        if (wrappedCard >= 0) {
            barra.setVisibility(View.GONE);
            return;
        }
        barra.setVisibility(View.VISIBLE);
        String[][] itens = {{"Radar","radar"},
                {"Biblioteca","biblioteca"},{"Mais","mais"}};
        for (String[] it : itens) barra.addView(botaoBarra(it[0], it[1]));
    }
    private Button botaoBarra(String rotulo, final String destino) {
        Button b = new Button(this);
        b.setText(rotulo);
        // "Biblioteca" é a palavra longa da barra: fonte um tico
        // menor para caber inteira, sem vazar (print da Muse).
        b.setTextSize("Biblioteca".equals(rotulo) ? (telaEstreita() ? 13 : 14) : 16);
        try { b.setAutoSizeTextTypeUniformWithConfiguration(10, "Biblioteca".equals(rotulo) ? 14 : 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP); } catch (Exception ignored) { }
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false); b.setSingleLine(true);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setMinHeight(0); b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        boolean ativo = destino.equals(aba);
        // v2.24: só a aba selecionada tem borda; as outras, sem.
        b.setTextColor(ativo ? Color.WHITE : Color.rgb(190,190,190));
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(Color.rgb(5,5,5)); fundo.setCornerRadius(dp(16));
        if (ativo) fundo.setStroke(bordaFinaPx(), Color.WHITE);
        b.setBackground(fundo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(telaEstreita() ? 52 : 56), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                wrappedCard = -1;
                if ("mais".equals(destino)) maisCat = "menu";
                if ("biblioteca".equals(destino)) {
                    detalheItem = null; detalheTipo = "";
                }
                mostrarAba(destino);
            }
        });
        return b;
    }
    /** Borda branca fina pura (1,5dp), igual à versão Muse. */
    private int bordaFinaPx() {
        return Math.max(2, Math.round(1.5f
                * getResources().getDisplayMetrics().density));
    }
    private void mostrarAba(String nova) {
        if (conteudo == null) { aba = nova; return; }
        // Preserva o lugar: interação na mesma aba (expandir/fechar
        // sessão, filtro, busca, categoria, ano) fica onde Lucas
        // estava; trocar de aba e voltar restaura a posição dela.
        final int destino = posicaoTela.aoMostrar(
                aba, nova, rolagem == null ? 0 : rolagem.getScrollY());
        if (nova.equals("desafio")) { maisCat = "desafio"; nova = "mais"; }
        if (nova.equals("historico")) { maisCat = "historico"; nova = "mais"; }
        if (nova.equals("wrapped")) { maisCat = "wrapped"; nova = "mais"; }
        if (nova.equals("notas")) { maisCat = "atualizacoes"; nova = "mais"; }
        aba = nova;
        relogio.removeCallbacks(tocandoAgoraTick);
        tocandoAgoraBox = null;
        conteudo.removeAllViews();
        conteudo.setPadding(dp(margemTelaDp()), dp(8), dp(margemTelaDp()), dp(64));
        if (aba.equals("biblioteca")) mostrarBiblioteca();
        else if (aba.equals("mais")) mostrarMais();
        else mostrarRadar();
        montarBarra();
        if (rolagem != null) {
            rolagem.post(new Runnable() {
                @Override public void run() {
                    rolagem.scrollTo(0, destino);
                }
            });
        }
    }

    private String horaCurta(long ms) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(new Date(ms));
    }

    /**
     * Atualizar biblioteca em SEGUNDO PLANO (v2.11): Lucas clica,
     * sai para outras abas e a atualização continua sem jogá-lo
     * de volta para Biblioteca/Atualizações. Ao terminar, só um
     * aviso curto; se ele estiver na Biblioteca, ela redesenha
     * no lugar (mesma aba, mesma rolagem).
     */
    private void atualizarAoVivo() {
        atualizarBibliotecaSegundoPlano(true);
    }
    private void atualizarBibliotecaSegundoPlano(final boolean avisar) {
        if (!SpotifyLive.conectado(this)) return;
        if (atualizandoBiblioteca) {
            if (avisar) Toast.makeText(this,
                    "A Biblioteca já está atualizando em segundo plano…",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        atualizandoBiblioteca = true;
        if (avisar) Toast.makeText(this,
                "Atualizando a Biblioteca em segundo plano… "
                        + "pode trocar de aba.",
                Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String resumo =
                            SpotifyLive.atualizar(MainActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            atualizandoBiblioteca = false;
                            snap = Snapshot.carregar(MainActivity.this);
                            marcarVersaoBibliotecaAtualizada();
                            Toast.makeText(MainActivity.this,
                                    "Biblioteca atualizada: " + resumo,
                                    Toast.LENGTH_LONG).show();
                            // Só redesenha se ele já estiver aqui;
                            // nunca muda a aba dele.
                            if ("biblioteca".equals(aba)
                                    && detalheItem == null)
                                mostrarAba("biblioteca");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            atualizandoBiblioteca = false;
                            Toast.makeText(MainActivity.this,
                                    "Não atualizou a Biblioteca: "
                                            + e.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }
    private int versaoAtualApp() {
        try {
            return getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Exception e) { return 0; }
    }
    private void marcarVersaoBibliotecaAtualizada() {
        getSharedPreferences("biblioteca_auto", MODE_PRIVATE).edit()
                .putInt("versao_atualizada", versaoAtualApp()).apply();
    }
    /**
     * Nova versão do app instalada (v2.11): atualiza a Biblioteca
     * sozinha em segundo plano, sem Lucas ir em Atualizações.
     * Só marca a versão depois de atualizar de verdade — se
     * falhar (offline etc.), tenta de novo na próxima abertura.
     */
    private void atualizarBibliotecaSeAppAtualizou() {
        int versao = versaoAtualApp();
        int jaAtualizada = getSharedPreferences(
                "biblioteca_auto", MODE_PRIVATE)
                .getInt("versao_atualizada", 0);
        if (versao > 0 && versao != jaAtualizada
                && SpotifyLive.conectado(this)) {
            atualizarBibliotecaSegundoPlano(false);
        }
    }

    // ------------------------------------------------------------ Radar
    /**
     * Sessões por origem (álbum/playlist/perfil/avulsas) via
     * AgrupamentoRadar (Java puro, testado): contexto do Spotify
     * quando existe, regras conservadoras quando não existe.
     */
    private List<AgrupamentoRadar.Sessao> agruparSessoes(List<PlayDb.Play> plays) {
        List<AgrupamentoRadar.Item> itens = new ArrayList<>();
        for (PlayDb.Play play : plays) {
            AgrupamentoRadar.Item i = new AgrupamentoRadar.Item(
                    play.musica, play.artista, play.album, play.inicioMs);
            i.fonte = play.fonte;
            i.contextoTipo = play.contextoTipo;
            i.contextoNome = play.contextoNome;
            i.contextoUri = play.contextoUri;
            i.contextoImagem = play.contextoImagem;
            i.referencia = play;
            itens.add(i);
        }
        return AgrupamentoRadar.agrupar(itens);
    }
    private List<PlayDb.Play> playsDaSessao(AgrupamentoRadar.Sessao s) {
        List<PlayDb.Play> lista = new ArrayList<>();
        for (AgrupamentoRadar.Item i : s.plays) lista.add((PlayDb.Play) i.referencia);
        return lista;
    }

    /**
     * Radar v2.1, do jeito aprovado no print: só Recentes (card
     * fosco compacto, 3 de cada vez, Ver mais/Ver menos passo a
     * passo e Resetar) e Mais tocado embaixo. Sem Hoje/Ontem/Tudo,
     * sem sessões comendo a tela.
     */
    private void mostrarRadar() {
        construirIndiceCapas();
        // v2.8, espelho do print da Muse: título grande com o
        // total, Recentes em card, Mais tocado em card e o
        // Automático embaixo.
        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.HORIZONTAL);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.addView(tituloTela("Radar"));
        TextView total = texto("  ·  " + db.total() + " plays",
                17, SUAVE, false);
        topo.addView(total);
        conteudo.addView(topo);
        // v2.21: Tocando agora no topo, só para ver.
        tocandoAgoraBox = new LinearLayout(this);
        tocandoAgoraBox.setOrientation(LinearLayout.VERTICAL);
        conteudo.addView(tocandoAgoraBox);
        tocandoAgoraAssinatura = "";
        preencherTocandoAgora();
        relogio.postDelayed(tocandoAgoraTick, 1000);
        final EditText busca = campoBusca("Buscar no radar…", radarBusca);
        busca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                String novo = s.toString();
                if (!novo.equals(radarBusca)) {
                    radarBusca = novo; radarPassos = 0;
                    // Só a lista redesenha: o campo mantém foco/teclado.
                    preencherRecentes();
                }
            }
        });
        conteudo.addView(busca);
        // Mais tocado (todas as plays deste celular + mescla).
        List<PlayDb.Play> todas = db.todas();
        if (!todas.isEmpty()) {
            Map<String, Integer> cont = db.contagens();
            PlayDb.Play campea = null; int max = 0;
            for (PlayDb.Play play : todas) {
                Integer n = cont.get(chaveCont(play.musica, play.artista));
                if (n != null && n > max) { max = n; campea = play; }
            }
            if (campea != null) {
                conteudo.addView(rotuloSecao("MAIS TOCADO"));
                LinearLayout card = cartaoMuse();
                LinearLayout linha = new LinearLayout(this);
                linha.setOrientation(LinearLayout.HORIZONTAL);
                linha.setGravity(Gravity.CENTER_VERTICAL);
                linha.addView(miniatura(campeaCapa(campea), 64));
                LinearLayout textos = new LinearLayout(this);
                textos.setOrientation(LinearLayout.VERTICAL);
                textos.setPadding(dp(14), 0, dp(6), 0);
                textos.addView(texto(campea.musica, 18, TEXTO, true));
                textos.addView(texto(ou(campea.artista, "")
                        + " · " + max + " plays", 13, SUAVE, false));
                linha.addView(textos,
                        new LinearLayout.LayoutParams(0, -2, 1f));
                linha.addView(texto(max + "x", 22, TEXTO, true));
                card.addView(linha);
                conteudo.addView(card);
            }
        }
        conteudo.addView(divisor());
        conteudo.addView(rotuloSecao("RECENTES"));
        listaRadar = new LinearLayout(this);
        listaRadar.setOrientation(LinearLayout.VERTICAL);
        conteudo.addView(listaRadar);
        preencherRecentes();

        conteudo.addView(rotuloSecao("AUTOMÁTICO"));
        conteudo.addView(cartaoAutomatico());
        conteudo.addView(espaco());
        LinearLayout linhaBackup = new LinearLayout(this);
        linhaBackup.setOrientation(LinearLayout.HORIZONTAL);
        Button importarMescla = chip("Importar histórico (JSON)", false);
        importarMescla.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                startActivityForResult(i, PEDIDO_MESCLA);
            }
        });
        linhaBackup.addView(importarMescla,
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button exportar = chip("Exportar backup", false);
        exportar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportar(); }
        });
        linhaBackup.addView(exportar,
                new LinearLayout.LayoutParams(0, -2, 1f));
        conteudo.addView(linhaBackup);
    }


    /** Sessão do Spotify neste celular, se houver (leitura pura). */
    private MediaController sessaoSpotify() {
        try {
            MediaSessionManager m = (MediaSessionManager)
                    getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (m == null) return null;
            MediaController pausada = null;
            for (MediaController mc : m.getActiveSessions(
                    new ComponentName(this, RadarListenerService.class))) {
                String pkg = mc.getPackageName();
                if (!"com.spotify.music".equals(pkg)
                        && !"com.spotify.lite".equals(pkg)) continue;
                if (mc.getMetadata() == null
                        || mc.getMetadata().getString(
                                MediaMetadata.METADATA_KEY_TITLE) == null)
                    continue;
                PlaybackState e = mc.getPlaybackState();
                if (e != null && e.getState() == PlaybackState.STATE_PLAYING)
                    return mc;
                if (pausada == null) pausada = mc;
            }
            return pausada;
        } catch (Exception e) { return null; }
    }

    /**
     * Card Tocando agora (v2.21): capa grande, música, artista,
     * álbum, progresso e tempos — só visualização. Nenhum botão
     * de play/pular/volume: quem toca continua sendo o Spotify.
     * Atualiza a cada segundo sem redesenhar a tela (só barra,
     * tempos e estado; troca de música reconstrói o card).
     */
    private void preencherTocandoAgora() {
        if (tocandoAgoraBox == null) return;
        MediaController mc = sessaoSpotify();
        if (mc == null) {
            if ("vazio".equals(tocandoAgoraAssinatura)) return;
            tocandoAgoraAssinatura = "vazio";
            tocandoAgoraBox.removeAllViews();
            tocandoAgoraBox.addView(rotuloSecao("TOCANDO AGORA"));
            LinearLayout card = cartaoMuse();
            card.addView(texto("Nada tocando neste celular", 16, TEXTO, true));
            card.addView(texto(acessoNotificacoesLigado()
                    ? "Dê play no Spotify e a música aparece aqui."
                    : "Ligue o acesso a notificações aqui embaixo, "
                            + "no Automático, para enxergar o Spotify.",
                    13, SUAVE, false));
            tocandoAgoraBox.addView(card);
            return;
        }
        MediaMetadata meta = mc.getMetadata();
        PlaybackState estado = mc.getPlaybackState();
        String musica = meta.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artista = meta.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (artista == null)
            artista = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        String album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM);
        long duracao = meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
        boolean tocando = estado != null
                && estado.getState() == PlaybackState.STATE_PLAYING;
        long posicao = estado == null ? 0 : TocandoAgora.posicaoAtual(
                estado.getPosition(), estado.getLastPositionUpdateTime(),
                SystemClock.elapsedRealtime(), estado.getPlaybackSpeed(),
                tocando, duracao);
        String assinatura = musica + "|" + artista + "|" + album;
        if (!assinatura.equals(tocandoAgoraAssinatura)) {
            tocandoAgoraAssinatura = assinatura;
            tocandoAgoraBox.removeAllViews();
            tocandoAgoraStatus = texto("", 13, SUAVE, true);
            tocandoAgoraStatus.setLetterSpacing(0.08f);
            tocandoAgoraStatus.setPadding(0, dp(18), 0, dp(8));
            tocandoAgoraBox.addView(tocandoAgoraStatus);
            LinearLayout card = cartaoMuse();
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            Bitmap capa = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (capa == null)
                capa = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (capa != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(capa);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                linha.addView(iv, new LinearLayout.LayoutParams(dp(112), dp(112)));
            } else {
                linha.addView(miniatura("", 112));
            }
            LinearLayout textos = new LinearLayout(this);
            textos.setOrientation(LinearLayout.VERTICAL);
            textos.setPadding(dp(14), 0, 0, 0);
            textos.addView(texto(ou(musica, ""), 20, TEXTO, true));
            if (artista != null && !artista.isEmpty())
                textos.addView(texto(artista, 15, SUAVE, false));
            if (album != null && !album.isEmpty())
                textos.addView(texto(album, 13, SUAVE, false));
            linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(linha);
            tocandoAgoraBarra = new ProgressBar(this, null,
                    android.R.attr.progressBarStyleHorizontal);
            tocandoAgoraBarra.setMax(1000);
            tocandoAgoraBarra.setProgressTintList(
                    android.content.res.ColorStateList.valueOf(Color.WHITE));
            tocandoAgoraBarra.setProgressBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.rgb(60, 60, 60)));
            LinearLayout.LayoutParams lpBarra =
                    new LinearLayout.LayoutParams(-1, dp(6));
            lpBarra.setMargins(0, dp(14), 0, dp(2));
            card.addView(tocandoAgoraBarra, lpBarra);
            tocandoAgoraTempos = texto("", 13, SUAVE, false);
            card.addView(tocandoAgoraTempos);
            tocandoAgoraBox.addView(card);
        }
        if (tocandoAgoraStatus != null)
            tocandoAgoraStatus.setText(tocando ? "TOCANDO AGORA" : "PAUSADO");
        if (tocandoAgoraBarra != null)
            tocandoAgoraBarra.setProgress(
                    TocandoAgora.progressoMil(posicao, duracao));
        if (tocandoAgoraTempos != null)
            tocandoAgoraTempos.setText(TocandoAgora.formatarTempo(posicao)
                    + (duracao > 0
                            ? "  ·  -" + TocandoAgora.formatarTempo(
                                    Math.max(0, duracao - posicao))
                            : ""));
    }

    /** Recentes do Radar (card + Ver mais/menos/Resetar). */
    private void preencherRecentes() {
        if (listaRadar == null) return;
        construirIndiceCapas();
        listaRadar.removeAllViews();
        List<PlayDb.Play> plays = filtrarRadar(db.todas());
        if (plays.isEmpty()) {
            listaRadar.addView(texto(db.total() == 0
                    ? "Nenhuma play ainda. Ligue o automático aqui "
                            + "embaixo e dê play no Spotify."
                    : "Nada nesta busca.", 14, TEXTO, false));
            return;
        }
        List<GruposRecentes.Grupo<PlayDb.Play>> grupos =
                GruposRecentes.agrupar(plays,
                new GruposRecentes.Chave<PlayDb.Play>() {
                    public String de(PlayDb.Play play) {
                        return GruposRecentes.chave(play.musica, play.artista);
                    }
                });
        int mostrar = Math.min(grupos.size(), 3 + radarPassos * 7);
        LinearLayout card = cartaoMuse();
        for (int i = 0; i < mostrar; i++) {
            if (i > 0) card.addView(divisor());
            card.addView(linhaGrupo(grupos.get(i)));
        }
        listaRadar.addView(card);
        LinearLayout botoes = new LinearLayout(this);
        botoes.setOrientation(LinearLayout.HORIZONTAL);
        botoes.setPadding(0, dp(6), 0, 0);
        if (mostrar < grupos.size()) {
            Button verMais = pilula("Ver mais", false, 15);
            verMais.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    radarPassos++; preencherRecentes();
                }
            });
            botoes.addView(verMais,
                    new LinearLayout.LayoutParams(0, dp(48), 1f));
        }
        if (radarPassos > 0) {
            Button verMenos = pilula("Ver menos", false, 15);
            verMenos.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    radarPassos--; preencherRecentes();
                }
            });
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(0, dp(48), 1f);
            lp.setMargins(dp(8), 0, 0, 0);
            botoes.addView(verMenos, lp);
        }
        if (radarPassos >= 2) {
            Button resetar = pilula("Resetar", false, 15);
            resetar.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    radarPassos = 0; preencherRecentes();
                }
            });
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(0, dp(48), 1f);
            lp.setMargins(dp(8), 0, 0, 0);
            botoes.addView(resetar, lp);
        }
        if (botoes.getChildCount() > 0) listaRadar.addView(botoes);
    }

    /**
     * Automático do Radar (v2.8): no APK quem registra sozinho é
     * o acesso a notificações (sessão de mídia do Spotify neste
     * celular). O card diz a verdade: ligado/desligado, última
     * play e o caminho para ligar.
     */
    private View cartaoAutomatico() {
        SharedPreferences diag = getSharedPreferences("diag", MODE_PRIVATE);
        boolean ligado = acessoNotificacoesLigado();
        LinearLayout card = cartaoMuse();
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        TextView ponto = texto("●", 14,
                ligado ? Color.rgb(74, 222, 128) : SUAVE, true);
        linha.addView(ponto);
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(10), 0, 0, 0);
        textos.addView(texto(ligado ? "Automático ligado"
                : "Automático desligado", 16, TEXTO, true));
        long playMs = diag.getLong("ultima_play_ms", 0);
        textos.addView(texto(ligado
                ? (playMs == 0
                        ? "Registrando sozinho o que toca neste celular. "
                                + "Dê play no Spotify e volte aqui."
                        : "Última play: "
                                + diag.getString("ultima_play", "—")
                                + " · " + hora(playMs))
                : "Sem o acesso a notificações o radar não enxerga "
                        + "o Spotify neste celular.",
                13, SUAVE, false));
        linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(linha);
        Button acao = pilula(ligado ? "Atualizar diagnóstico"
                : "Ligar o radar local", false, 14);
        acao.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (acessoNotificacoesLigado()) mostrarAba("radar");
                else startActivity(new Intent(
                        Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });
        LinearLayout.LayoutParams lpAcao =
                new LinearLayout.LayoutParams(-1, dp(44));
        lpAcao.setMargins(0, dp(10), 0, 0);
        card.addView(acao, lpAcao);
        return card;
    }
    private String campeaCapa(PlayDb.Play p) {
        String capa = capaResolvida(p);
        if (capa.isEmpty()) buscarCapaEmSegundoPlano(p);
        return capa;
    }
    /**
     * Índice de capas (v2.11): mesma faixa/mesmo álbum em outras
     * plays + tops e álbuns do snapshot (foto ou ao vivo).
     */
    private void construirIndiceCapas() {
        capaPorFaixa.clear(); capaPorAlbum.clear();
        capaPorUri.clear(); capaArtista.clear();
        for (PlayDb.Play p : db.todas()) {
            String capa = capaUtilizavel(p.capaUrl);
            if (capa.isEmpty()) continue;
            String kf = CapasRadar.chaveFaixa(p.musica, p.artista);
            if (!capaPorFaixa.containsKey(kf)) capaPorFaixa.put(kf, capa);
            if (p.album != null && !p.album.isEmpty()) {
                String ka = CapasRadar.chaveAlbum(p.album, p.artista);
                if (!capaPorAlbum.containsKey(ka))
                    capaPorAlbum.put(ka, capa);
            }
            String uriFaixa = uriFaixaDeUrl(p.url);
            if (!uriFaixa.isEmpty() && !capaPorUri.containsKey(uriFaixa))
                capaPorUri.put(uriFaixa, capa);
        }
        if (snap != null) {
            for (List<Snapshot.Item> top : snap.tops.values()) {
                for (Snapshot.Item i : top) {
                    String capa = capaUtilizavel(i.img);
                    if (capa.isEmpty()) continue;
                    String kf = CapasRadar.chaveFaixa(i.titulo, i.sub);
                    if (!capaPorFaixa.containsKey(kf))
                        capaPorFaixa.put(kf, capa);
                }
            }
            for (Snapshot.Item i : snap.albuns) {
                String capa = capaUtilizavel(i.img);
                if (capa.isEmpty()) continue;
                String ka = CapasRadar.chaveAlbum(i.titulo, i.sub);
                if (!capaPorAlbum.containsKey(ka))
                    capaPorAlbum.put(ka, capa);
                if (i.uri != null && !i.uri.isEmpty()
                        && !capaPorUri.containsKey(i.uri))
                    capaPorUri.put(i.uri, capa);
            }
            for (List<Snapshot.Item> top : snap.tops.values()) {
                for (Snapshot.Item i : top) {
                    String capa = capaUtilizavel(i.img);
                    if (capa.isEmpty()) continue;
                    if (i.uri != null && !i.uri.isEmpty()
                            && !capaPorUri.containsKey(i.uri))
                        capaPorUri.put(i.uri, capa);
                }
            }
            for (Snapshot.Item i : snap.artistas) {
                String capa = capaUtilizavel(i.img);
                if (capa.isEmpty()) continue;
                String chave = CapasRadar.normalizar(i.titulo);
                if (!capaArtista.containsKey(chave))
                    capaArtista.put(chave, capa);
            }
        }
    }

    /** spotify:track:<id> a partir da URL da faixa, se houver. */
    private String uriFaixaDeUrl(String url) {
        if (url == null) return "";
        if (url.startsWith("spotify:track:")) return url;
        String marcador = "/track/";
        int i = url.indexOf(marcador);
        if (i < 0) return "";
        String resto = url.substring(i + marcador.length());
        int fim = 0;
        while (fim < resto.length()) {
            char c = resto.charAt(fim);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9');
            if (!ok) break;
            fim++;
        }
        return fim >= 10 ? "spotify:track:" + resto.substring(0, fim) : "";
    }
    /** Capa utilizável: http, ou arquivo local que existe. */
    private String capaUtilizavel(String capa) {
        if (!CapasRadar.utilizavel(capa)) return "";
        String c = capa.trim();
        if (c.startsWith("http")) return c;
        try {
            java.io.File f = new java.io.File(c);
            return f.exists() && f.length() > 0 ? c : "";
        } catch (Exception e) { return ""; }
    }
    /**
     * Capa de uma play do Radar (v2.11): a dela, a da mesma
     * faixa, a do mesmo álbum, a do snapshot; contexto só se for
     * álbum (capa de playlist não é capa da música). Vazio =
     * reserva ♪ fosca, nunca quadrado cinza.
     */
    private String capaResolvida(PlayDb.Play p) {
        if (p == null) return "";
        String contextoAlbum = p.contextoUri != null
                && p.contextoUri.startsWith("spotify:album:")
                ? capaUtilizavel(p.contextoImagem) : "";
        return CapasRadar.escolher(
                capaUtilizavel(p.capaUrl),
                capaPorFaixa.get(CapasRadar.chaveFaixa(p.musica, p.artista)),
                p.album == null ? ""
                        : capaPorAlbum.get(
                                CapasRadar.chaveAlbum(p.album, p.artista)),
                contextoAlbum);
    }
    /**
     * Sem capa em nenhuma fonte local: busca no Spotify em
     * segundo plano (uma vez por faixa), grava nas plays sem
     * capa e redesenha o Radar no lugar, sem trocar de aba.
     */
    private void buscarCapaEmSegundoPlano(final PlayDb.Play p) {
        if (p == null || !SpotifyLive.conectado(this)) return;
        final String chave = CapasRadar.chaveFaixa(p.musica, p.artista);
        synchronized (capasBuscando) {
            if (capasBuscando.contains(chave)) return;
            capasBuscando.add(chave);
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String capa = SpotifyLive.buscarCapaFaixa(
                            MainActivity.this, p.musica, p.artista);
                    if (capa == null || capa.isEmpty()) return;
                    db.atualizarCapaFaixa(p.musica, p.artista, capa);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if ("radar".equals(aba)) mostrarAba("radar");
                        }
                    });
                } catch (Exception ignored) {
                    // Sem capa achada: fica a reserva ♪ fosca.
                }
            }
        }).start();
    }
    private View divisor() {
        View v = new View(this);
        v.setBackgroundColor(CARTAO_BORDA);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, 1));
        return v;
    }

    private void redesenharRadar() {
        // Mantém o foco na busca: redesenha só a partir do campo.
        mostrarAba("radar");
    }
    private List<PlayDb.Play> filtrarRadar(List<PlayDb.Play> todas) {
        String q = radarBusca.trim().toLowerCase(Locale.getDefault());
        if (q.isEmpty()) return todas;
        List<PlayDb.Play> out = new ArrayList<>();
        for (PlayDb.Play play : todas) {
            String alvo = (play.musica + " " + ou(play.artista, "") + " "
                    + ou(play.album, "")).toLowerCase(Locale.getDefault());
            if (alvo.contains(q)) out.add(play);
        }
        return out;
    }
    private long inicioDoDia(int desloc) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, desloc);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
    private View cartaoSessao(final AgrupamentoRadar.Sessao s,
                              Map<String, Integer> cont) {
        LinearLayout cartao = cartao();
        List<PlayDb.Play> plays = playsDaSessao(s);
        PlayDb.Play primeira = plays.get(0);
        String icone = "album".equals(s.tipo) ? "💿 "
                : "playlist".equals(s.tipo) ? "🎧 "
                : "perfil".equals(s.tipo) ? "🎤 " : "🎵 ";
        String titulo = "avulsa".equals(s.tipo) && plays.size() == 1
                ? primeira.musica : s.titulo;
        // cabeçalho com a capa do álbum principal da sessão
        LinearLayout cab = new LinearLayout(this);
        cab.setOrientation(LinearLayout.HORIZONTAL);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        ImageView capa = miniatura(capaDaSessao(s), 56);
        cab.addView(capa);
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(10), 0, 0, 0);
        textos.addView(texto(icone + titulo, 16, TEXTO, true));
        String ctxSessao = contextoSessao(plays);
        String origemSessao = fonteSessao(plays);
        textos.addView(texto(s.rotuloTipo() + " · "
                + plays.size() + " plays · " + hora(s.inicio())
                + " → " + hora(s.fim())
                + (ctxSessao.isEmpty() ? "" : " · " + ctxSessao)
                + (origemSessao.isEmpty() ? "" : " · " + origemSessao),
                12, SUAVE, false));
        cab.addView(textos);
        cartao.addView(cab);
        boolean aberta = sessoesAbertas.contains(s.inicio());
        if (aberta) {
            for (PlayDb.Play p : plays) cartao.addView(linhaPlay(p, cont));
        }
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        Button abrir = chip(aberta ? "Fechar" : "Ver plays", false);
        abrir.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (sessoesAbertas.contains(s.inicio())) sessoesAbertas.remove(s.inicio());
                else sessoesAbertas.add(s.inicio());
                mostrarAba("radar");
            }
        });
        linha.addView(abrir);
        Button compartilhar = chip("Compartilhar card", false);
        compartilhar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { compartilharCard(s); }
        });
        linha.addView(compartilhar);
        cartao.addView(linha);
        return cartao;
    }

    /**
     * Miniatura de capa (v2.11): nasce com a reserva ♪ fosca e
     * só troca quando a capa de verdade carrega — sem capa ou
     * com falha de rede, fica a nota, nunca o quadrado cinza.
     */
    private Bitmap capaReservaCache = null;
    /** Reserva ♪ fosca para miniatura sem capa (v2.11). */
    private Bitmap capaReserva() {
        if (capaReservaCache != null) return capaReservaCache;
        Bitmap bmp = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.drawColor(CARTAO);
        Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);
        tinta.setColor(SUAVE);
        tinta.setTextSize(96f);
        tinta.setTextAlign(Paint.Align.CENTER);
        cv.drawText("♪", 96f, 132f, tinta);
        capaReservaCache = bmp;
        return bmp;
    }

    private ImageView miniatura(String capaUrl, int tamanhoDp) {
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(CARTAO);
        fundo.setCornerRadius(dp(8));
        fundo.setStroke(1, CARTAO_BORDA);
        img.setBackground(fundo);
        img.setImageBitmap(capaReserva());
        img.setLayoutParams(new LinearLayout.LayoutParams(
                dp(tamanhoDp), dp(tamanhoDp)));
        Img.carregar(this, capaUrl, img);
        return img;
    }

    private String capaDaSessao(AgrupamentoRadar.Sessao s) {
        // Capa do contexto (playlist/perfil/álbum) primeiro.
        for (PlayDb.Play p : playsDaSessao(s)) {
            if (p.contextoImagem != null && !p.contextoImagem.isEmpty())
                return p.contextoImagem;
        }
        for (PlayDb.Play p : playsDaSessao(s)) {
            if (p.capaUrl != null && !p.capaUrl.isEmpty()) return p.capaUrl;
        }
        return null;
    }

    /**
     * Origem do registro da sessão, rotulada como registro
     * ("registrado pelo celular/pela conta") e separada da
     * atividade — nunca mais um "conta" solto parecendo o que
     * Lucas estava fazendo. Fonte desconhecida não é chutada.
     */
    private String fonteSessao(List<PlayDb.Play> plays) {
        boolean celular = false, conta = false;
        for (PlayDb.Play p : plays) {
            if ("conta".equals(p.fonte)) conta = true;
            else if ("celular".equals(p.fonte)) celular = true;
        }
        return EtiquetasContexto.origemSessao(celular, conta);
    }

    /**
     * Contexto do cabeçalho da sessão: cada dimensão (atividade,
     * saída, lugar) só aparece se TODAS as plays da sessão tiverem
     * o mesmo valor conhecido. Antes o cabeçalho mostrava o contexto
     * da primeira play como se fosse da sessão inteira.
     */
    private String contextoSessao(List<PlayDb.Play> plays) {
        String[] atividades = new String[plays.size()];
        String[] saidas = new String[plays.size()];
        String[] lugares = new String[plays.size()];
        for (int i = 0; i < plays.size(); i++) {
            PlayDb.Play p = plays.get(i);
            atividades[i] = EtiquetasContexto.atividade(p.dormindo, p.movimento);
            saidas[i] = EtiquetasContexto.saida(p.saida);
            lugares[i] = EtiquetasContexto.lugar(p.lugar);
        }
        return EtiquetasContexto.juntar(
                EtiquetasContexto.dimensaoComum(atividades),
                EtiquetasContexto.dimensaoComum(saidas),
                EtiquetasContexto.dimensaoComum(lugares));
    }

    /**
     * Linha visual de uma play, como na versão Muse: capa em miniatura,
     * nome da música, artista · álbum, horário, ↻ Nx e etiquetas
     * discretas de contexto/origem.
     */
    /** Grupo de looping nos Recentes: uma linha, selo ↻ Nx do grupo;
     *  tocar expande cada vez (horário + etiquetas), tocar fecha. */
    private View linhaGrupo(final GruposRecentes.Grupo<PlayDb.Play> g) {
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        PlayDb.Play p = g.primeira();
        Map<String, Integer> cont = new HashMap<>();
        cont.put(chaveCont(p.musica, p.artista), g.vezes());
        View linha = linhaPlay(p, cont);
        caixa.addView(linha);
        if (g.vezes() > 1) {
            final String chave = chaveCont(p.musica, p.artista)
                    + "@" + p.inicioMs + "#" + p.id;
            boolean aberto = radarExpandidos.contains(chave);
            TextView dica = texto(aberto
                    ? "▾ fechar as " + g.vezes() + " vezes"
                    : "▸ ver as " + g.vezes() + " vezes e horários",
                    12, SUAVE, false);
            dica.setPadding(dp(60), 0, 0, dp(8));
            caixa.addView(dica);
            if (aberto) {
                for (PlayDb.Play vez : g.plays) {
                    LinearLayout detalhe = new LinearLayout(this);
                    detalhe.setOrientation(LinearLayout.HORIZONTAL);
                    detalhe.setPadding(dp(60), dp(3), 0, dp(3));
                    detalhe.addView(texto(hora(vez.inicioMs), 13, TEXTO, true));
                    String et = vez.etiquetasTexto();
                    if (!et.isEmpty()) {
                        TextView t = texto("  ·  " + et, 12, SUAVE, false);
                        detalhe.addView(t,
                                new LinearLayout.LayoutParams(0, -2, 1f));
                    }
                    caixa.addView(detalhe);
                }
                View fim = new View(this);
                fim.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(8)));
                caixa.addView(fim);
            }
            View.OnClickListener alternar = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!radarExpandidos.remove(chave))
                        radarExpandidos.add(chave);
                    preencherRecentes();
                }
            };
            linha.setOnClickListener(alternar);
            dica.setOnClickListener(alternar);
        }
        return caixa;
    }

    /** Linha compacta dos Recentes (estilo do print aprovado). */
    private View linhaPlay(PlayDb.Play p, Map<String, Integer> cont) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        linha.setPadding(0, dp(8), 0, dp(8));
        String capaLinha = capaResolvida(p);
        if (capaLinha.isEmpty()) buscarCapaEmSegundoPlano(p);
        linha.addView(miniatura(capaLinha, 48));
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(12), 0, dp(6), 0);
        int n = cont.containsKey(chaveCont(p.musica, p.artista))
                ? cont.get(chaveCont(p.musica, p.artista)) : 1;
        LinearLayout linhaTitulo = new LinearLayout(this);
        linhaTitulo.setOrientation(LinearLayout.HORIZONTAL);
        linhaTitulo.setGravity(Gravity.CENTER_VERTICAL);
        linhaTitulo.addView(texto(p.musica, 16, TEXTO, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        if (n > 1) {
            TextView selo = texto("↻ " + n + "x", 12, TEXTO, true);
            selo.setGravity(Gravity.CENTER);
            selo.setPadding(dp(9), dp(2), dp(9), dp(2));
            GradientDrawable fundoSelo = new GradientDrawable();
            fundoSelo.setColor(Color.TRANSPARENT);
            fundoSelo.setCornerRadius(dp(999));
            fundoSelo.setStroke(Math.max(1, dp(1)),
                    Color.rgb(120, 120, 120));
            selo.setBackground(fundoSelo);
            linhaTitulo.addView(selo);
        }
        textos.addView(linhaTitulo);
        if (p.artista != null && !p.artista.isEmpty())
            textos.addView(texto(p.artista, 13, SUAVE, false));
        String etiquetas = p.etiquetasTexto();
        if (!etiquetas.isEmpty())
            textos.addView(texto(etiquetas, 11, SUAVE, false));
        linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        linha.addView(texto(horaCurta(p.inicioMs), 13, SUAVE, false));
        return linha;
    }

    private String chaveCont(String musica, String artista) {
        return (musica + "|" + ou(artista, "")).toLowerCase(Locale.getDefault());
    }

    private String rotuloSnapshot() {
        if ("ao vivo".equals(snap.origem) && snap.atualizadoMs > 0) {
            return "🟢 ao vivo · atualizado às " + horaCurta(snap.atualizadoMs)
                    + " (" + dataBr(snap.data) + ")";
        }
        if ("importado".equals(snap.origem)) {
            return "📥 snapshot importado · foto de " + dataBr(snap.data);
        }
        return "📷 foto de " + dataBr(snap.data)
                + " (embutida no app; conecte o Spotify em Atualizações para ao vivo)";
    }

    // ------------------------------------------------------------ Mais
    /** Aba Mais (v2.6): Desafio/Tops/Busca/Wrapped/Atualizações,
     *  fora da Biblioteca, que fica só Playlists/Álbuns/Artistas. */
    private void mostrarMais() {
        // v2.8, espelho do print da Muse: menu em cards grandes;
        // tocar num card abre a tela dele, com volta para o menu.
        if (!"menu".equals(maisCat)) {
            // v2.12: voltar do Mais maior/mais grosso (estava fininho).
            Button voltar = pilula("← Mais", false, 17);
            voltar.setPadding(dp(22), 0, dp(22), 0);
            LinearLayout.LayoutParams lpVoltar =
                    new LinearLayout.LayoutParams(-2, dp(56));
            lpVoltar.setMargins(0, 0, 0, dp(4));
            voltar.setLayoutParams(lpVoltar);
            voltar.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    wrappedCard = -1;
                    maisCat = "menu"; mostrarAba("mais");
                }
            });
            conteudo.addView(voltar);
            conteudo.addView(espaco());
            if (maisCat.equals("tops")) bibTops();
            else if (maisCat.equals("busca")) bibBusca();
            else if (maisCat.equals("wrapped")) mostrarWrapped();
            else if (maisCat.equals("historico")) mostrarHistorico();
            else if (maisCat.equals("atualizacoes")) mostrarAtualizacoes();
            else mostrarDesafio();
            return;
        }
        conteudo.addView(tituloTela("Mais"));
        TextView sub = texto("desafio, tops e o resto do diário",
                16, SUAVE, false);
        sub.setPadding(0, 0, 0, dp(14));
        conteudo.addView(sub);
        conteudo.addView(cardMais("♛", "Desafio",
                "Música do dia e batalha de músicas", "desafio"));
        conteudo.addView(cardMais("▥", "Tops",
                "Suas músicas, artistas, álbuns e playlists por ano",
                "tops"));
        conteudo.addView(cardMais("▣", "Wrapped",
                "Seu mês e ano em cards", "wrapped"));
        conteudo.addView(cardMais("↺", "Histórico",
                "Importar e ver plays exatos", "historico"));
        conteudo.addView(cardMais("⟳", "Atualizações",
                "Correções e novidades do app", "atualizacoes"));
        conteudo.addView(credito());
    }

    /** Crédito discreto (v2.24). */
    private TextView credito() {
        TextView t = texto("Desenvolvido por Luke e Mirajane",
                12, SUAVE, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(18), 0, dp(6));
        return t;
    }

    /** Card grande da aba Mais, igual ao print da Muse. */
    private View cardMais(String icone, String titulo, String desc,
                          final String destino) {
        LinearLayout card = cartaoMuse();
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        TextView ico = texto(icone, 24, TEXTO, false);
        ico.setGravity(Gravity.CENTER);
        ico.setWidth(dp(telaEstreita() ? 32 : 40));
        linha.addView(ico);
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(10), 0, dp(8), 0);
        textos.addView(texto(titulo, 21, TEXTO, true));
        textos.addView(texto(desc, 15, SUAVE, false));
        linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        linha.addView(texto("›", 22, SUAVE, false));
        card.addView(linha);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                maisCat = destino; mostrarAba("mais");
            }
        });
        return card;
    }

    // ------------------------------------------------------------ Biblioteca
    private void mostrarBiblioteca() {
        // Título grande, Atualizar em pílula, seletor
        // Artistas/Álbuns/Playlists, busca, Grade/Detalhes +
        // Editar capas e a grade com nome embaixo. Sem play:
        // tocar abre a lista de faixas (v2.18).
        if (detalheItem != null) { mostrarDetalheContexto(); return; }
        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.HORIZONTAL);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.addView(tituloTela("Biblioteca"),
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button vivo = pilula(SpotifyLive.conectado(this)
                ? "↻  Atualizar" : "Conectar Spotify", false, 15);
        vivo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (SpotifyLive.conectado(MainActivity.this))
                    atualizarAoVivo();
                else mostrarAba("notas");
            }
        });
        topo.addView(vivo, new LinearLayout.LayoutParams(-2, dp(48)));
        conteudo.addView(topo);
        conteudo.addView(texto("seus artistas, álbuns e playlists",
                16, SUAVE, false));
        conteudo.addView(texto(linhaAtualizacaoBib(), 14, SUAVE, false));
        if (snap.meuId.isEmpty()) {
            conteudo.addView(texto("Foto sem dono: playlists do "
                    + "Spotify/DJ ficam fora; atualize ao vivo para "
                    + "filtrar só as suas (" + playlistsMinhas().size()
                    + " aqui).", 12, SUAVE, false));
        }
        conteudo.addView(espaco());
        conteudo.addView(seletorPilula(
                new String[][]{{"Artistas", "artistas"},
                        {"Álbuns", "albuns"}, {"Playlists", "playlists"}},
                bibCat, new AoEscolher() {
                    @Override public void escolher(String valor) {
                        bibCat = valor; mostrarAba("biblioteca");
                    }
                }));
        final EditText busca = campoBusca(
                "Buscar playlist, álbum ou artista…", bibBuscaTexto);
        busca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                bibBuscaTexto = s.toString();
                preencherListaBib();
            }
        });
        conteudo.addView(busca);
        conteudo.addView(divisor());
        LinearLayout controles = new LinearLayout(this);
        controles.setOrientation(LinearLayout.HORIZONTAL);
        controles.setGravity(Gravity.CENTER_VERTICAL);
        controles.setPadding(0, dp(12), 0, dp(4));
        // v2.9: Grade/Detalhes inteiros, sem corte (print v2.8
        // mostrava "Grad" cortado e "Detal"): fonte menor no
        // seletor, mais largura para ele e texto auto-ajustável.
        View modos = seletorPilula(
                new String[][]{{"▦ Grade", "grade"},
                        {"☰ Detalhes", "detalhes"}},
                bibModo, new AoEscolher() {
                    @Override public void escolher(String valor) {
                        definirBibModo(valor);
                    }
                }, 14);
        controles.addView(modos,
                new LinearLayout.LayoutParams(0, -2, 1.75f));
        Button editar = pilula("Editar capas", false, 13);
        editar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editarCapas(); }
        });
        LinearLayout.LayoutParams lpEditar =
                new LinearLayout.LayoutParams(0, dp(48), 1f);
        lpEditar.setMargins(dp(10), 0, 0, 0);
        controles.addView(editar, lpEditar);
        conteudo.addView(controles);
        conteudo.addView(texto(dicaBib(), 14, SUAVE, false));
        listaBib = new LinearLayout(this);
        listaBib.setOrientation(LinearLayout.VERTICAL);
        conteudo.addView(listaBib);
        preencherListaBib();
        conteudo.addView(espaco());
        Button importarSnap = chip("Importar snapshot.json", false);
        importarSnap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                startActivityForResult(i, PEDIDO_SNAPSHOT);
            }
        });
        conteudo.addView(importarSnap);
    }

    private String linhaAtualizacaoBib() {
        if (snap.atualizadoMs > 0) {
            String quando = new SimpleDateFormat(
                    "d 'de' MMM. 'de' yyyy, HH:mm",
                    new Locale("pt", "BR"))
                    .format(new Date(snap.atualizadoMs));
            return "Biblioteca e tops atualizados " + quando + ".";
        }
        return "Biblioteca e tops · " + rotuloSnapshot();
    }

    private String dicaBib() {
        if ("albuns".equals(bibCat))
            return "Toca num álbum pra ver as músicas dele aqui.";
        if ("artistas".equals(bibCat))
            return "Toca num artista pra ver as músicas dele aqui.";
        return "Toca numa playlist pra ver as músicas dela aqui.";
    }

    private String tipoBib() {
        if ("albuns".equals(bibCat)) return "album";
        if ("artistas".equals(bibCat)) return "artist";
        return "playlist";
    }

    /** Itens da categoria aberta, já filtrados pela busca. */
    private List<Snapshot.Item> itensBib() {
        List<Snapshot.Item> base = "albuns".equals(bibCat) ? snap.albuns
                : "artistas".equals(bibCat) ? snap.artistas
                : playlistsMinhas();
        // v2.12: mais ouvidos/tocados primeiro, sem rótulo.
        List<Snapshot.Item> ordenados = ordenarBib(base);
        String q = bibBuscaTexto.trim()
                .toLowerCase(Locale.getDefault());
        if (q.isEmpty()) return ordenados;
        List<Snapshot.Item> out = new ArrayList<>();
        for (Snapshot.Item i : ordenados) {
            if ((ou(i.titulo, "") + " " + ou(i.sub, ""))
                    .toLowerCase(Locale.getDefault()).contains(q))
                out.add(i);
        }
        return out;
    }

    private void somarBib(Map<String, Double> mapa, String chave,
                          double valor) {
        if (chave == null || chave.isEmpty()) return;
        Double atual = mapa.get(chave);
        mapa.put(chave, (atual == null ? 0 : atual) + valor);
    }

    private double valorBib(Map<String, Double> mapa, String chave) {
        Double v = mapa.get(chave);
        return v == null ? 0 : v;
    }

    /** Pontua e ordena artistas/álbuns/playlists (v2.12): quem
     *  Lucas mais ouve/toca primeiro, sem rótulo na tela. Radar
     *  (tocado de verdade) pesa mais; tops do Spotify entram por
     *  posição em cada ano/"De sempre" — artista pelo crédito da
     *  faixa, álbum pela capa da faixa (capa do top = do álbum),
     *  playlist pelo contexto das plays. Empate mantém a ordem
     *  original vinda do Spotify. */
    private List<Snapshot.Item> ordenarBib(List<Snapshot.Item> base) {
        Map<String, Double> artistaRadar = new HashMap<>();
        Map<String, Double> albumRadar = new HashMap<>();
        Map<String, Double> contextoRadar = new HashMap<>();
        for (PlayDb.Play play : db.todas()) {
            for (String a : OrdenacaoBiblioteca
                    .artistasDoCredito(play.artista))
                somarBib(artistaRadar, a, 100);
            String album = OrdenacaoBiblioteca.normalizar(play.album);
            if (!album.isEmpty()) {
                somarBib(albumRadar, album, 100);
                for (String a : OrdenacaoBiblioteca
                        .artistasDoCredito(play.artista))
                    somarBib(albumRadar, album + "|" + a, 100);
            }
            if (play.contextoUri != null)
                somarBib(contextoRadar, play.contextoUri, 100);
            String ctxNome = OrdenacaoBiblioteca
                    .normalizar(play.contextoNome);
            if (!ctxNome.isEmpty())
                somarBib(contextoRadar, "nome:" + ctxNome, 100);
        }
        Map<String, Double> artistaTop = new HashMap<>();
        Map<String, Double> capaTop = new HashMap<>();
        for (List<Snapshot.Item> top : snap.tops.values()) {
            for (int i = 0; i < top.size(); i++) {
                double peso = (top.size() - i) * 2.0;
                Snapshot.Item faixa = top.get(i);
                for (String a : OrdenacaoBiblioteca
                        .artistasDoCredito(faixa.sub))
                    somarBib(artistaTop, a, peso);
                if (faixa.img != null && !faixa.img.isEmpty())
                    somarBib(capaTop, faixa.img, peso);
            }
        }
        double[] pontos = new double[base.size()];
        for (int i = 0; i < base.size(); i++) {
            Snapshot.Item item = base.get(i);
            String titulo = OrdenacaoBiblioteca
                    .normalizar(item.titulo);
            double p = valorBib(contextoRadar, ou(item.uri, ""))
                    + valorBib(contextoRadar, "nome:" + titulo);
            if ("artistas".equals(bibCat)) {
                p += valorBib(artistaRadar, titulo)
                        + valorBib(artistaTop, titulo);
            } else if ("albuns".equals(bibCat)) {
                p += valorBib(albumRadar, titulo);
                for (String a : OrdenacaoBiblioteca
                        .artistasDoCredito(item.sub))
                    p += valorBib(albumRadar, titulo + "|" + a);
                p += valorBib(capaTop, ou(item.img, ""));
            }
            pontos[i] = p;
        }
        List<Snapshot.Item> out = new ArrayList<>();
        for (int i : OrdenacaoBiblioteca.ordenarIndices(pontos))
            out.add(base.get(i));
        return out;
    }

    /** Só a lista redesenha (busca/modo), sem perder o foco. */
    private void preencherListaBib() {
        if (listaBib == null) return;
        listaBib.removeAllViews();
        List<Snapshot.Item> itens = itensBib();
        if (itens.isEmpty()) {
            listaBib.addView(texto(bibBuscaTexto.trim().isEmpty()
                    ? "Nada aqui ainda. Atualize ao vivo para buscar."
                    : "Nada nesta busca.", 14, TEXTO, false));
            return;
        }
        if ("detalhes".equals(bibModo)) {
            for (Snapshot.Item item : itens)
                listaBib.addView(linhaContexto(item, tipoBib()));
            return;
        }
        listaBib.addView(gradeItens(itens, tipoBib()));
    }

    // ----- Editar capas (v2.8): capa própria de playlist, salva
    // neste aparelho e vencendo a capa do Spotify, igual à Muse.
    private String chaveCapa(Snapshot.Item item) {
        String base = ou(item.uri, "");
        if (base.isEmpty()) base = ou(item.url, "");
        if (base.isEmpty()) base = ou(item.titulo, "");
        return base;
    }

    private void carregarCapaItem(Snapshot.Item item, ImageView alvo) {
        String propria = getSharedPreferences("capas_proprias",
                MODE_PRIVATE).getString(chaveCapa(item), "");
        if (!propria.isEmpty() && new File(propria).exists()) {
            Img.carregar(this, propria, alvo);
            return;
        }
        Img.carregar(this, primeiraCapa(item.img), alvo);
    }

    private void editarCapas() {
        final List<Snapshot.Item> minhas = playlistsMinhas();
        if (minhas.isEmpty()) {
            Toast.makeText(this, "Nenhuma playlist sua aqui ainda.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String[] nomes = new String[minhas.size()];
        for (int i = 0; i < minhas.size(); i++)
            nomes[i] = minhas.get(i).titulo;
        new AlertDialog.Builder(this)
            .setTitle("Editar capas — escolher a playlist")
            .setItems(nomes, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    opcoesCapa(minhas.get(i));
                }
            }).show();
    }

    private void opcoesCapa(final Snapshot.Item item) {
        final boolean temPropria = !getSharedPreferences(
                "capas_proprias", MODE_PRIVATE)
                .getString(chaveCapa(item), "").isEmpty();
        String[] opcoes = temPropria
                ? new String[]{"Enviar uma imagem",
                        "Remover capa própria"}
                : new String[]{"Enviar uma imagem"};
        new AlertDialog.Builder(this)
            .setTitle(item.titulo)
            .setItems(opcoes, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    if (i == 0) {
                        capaEditandoItem = item;
                        Intent intent = new Intent(
                                Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("image/*");
                        startActivityForResult(intent, PEDIDO_CAPA);
                    } else {
                        getSharedPreferences("capas_proprias",
                                MODE_PRIVATE).edit()
                                .remove(chaveCapa(item)).apply();
                        Toast.makeText(MainActivity.this,
                                "Capa própria removida.",
                                Toast.LENGTH_SHORT).show();
                        mostrarAba("biblioteca");
                    }
                }
            }).show();
    }

    /** Linha de playlist/álbum/artista: tocar abre as faixas. */
    private View linhaContexto(final Snapshot.Item item,
                               final String tipo) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        linha.setPadding(dp(4), dp(7), dp(4), dp(7));
        ImageView capa = new ImageView(this);
        capa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        capa.setBackgroundColor(CARTAO_BORDA);
        linha.addView(capa, new LinearLayout.LayoutParams(dp(48), dp(48)));
        carregarCapaItem(item, capa);
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(10), 0, dp(6), 0);
        textos.addView(texto(item.titulo, 14, TEXTO, true));
        textos.addView(texto(ou(item.sub, "")
                + (item.ano > 0 ? " · " + item.ano : ""), 12, SUAVE, false));
        linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        linha.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                abrirDetalhe(item, tipo);
            }
        });
        return linha;
    }

    private void abrirDetalhe(Snapshot.Item item, String tipo) {
        detalheItem = item; detalheTipo = tipo; detalheErro = "";
        mostrarAba("biblioteca");
    }

    /** URI spotify:tipo:id a partir de uri/url do item (só leitura). */
    private String uriContextoLocal(String uri, String url, String tipo) {
        String prefixo = "spotify:" + tipo + ":";
        if (uri != null && uri.startsWith(prefixo)
                && uri.length() > prefixo.length()) return uri;
        if (url != null) {
            String marcador = "/" + tipo + "/";
            int i = url.indexOf(marcador);
            if (i >= 0) {
                String resto = url.substring(i + marcador.length());
                int fim = 0;
                while (fim < resto.length()) {
                    char c = resto.charAt(fim);
                    boolean ok = (c >= 'a' && c <= 'z')
                            || (c >= 'A' && c <= 'Z')
                            || (c >= '0' && c <= '9');
                    if (!ok) break;
                    fim++;
                }
                if (fim >= 10) return prefixo + resto.substring(0, fim);
            }
        }
        return null;
    }

    /** Playlist/álbum/artista aberto dentro do app, só para ver as faixas. */
    private void mostrarDetalheContexto() {
        final Snapshot.Item item = detalheItem;
        final String tipo = detalheTipo;
        final String uri = uriContextoLocal(
                item.uri, item.url, tipo);
        Button voltar = chip("← Voltar", false);
        voltar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                detalheItem = null; detalheTipo = "";
                mostrarAba("biblioteca");
            }
        });
        conteudo.addView(voltar);
        LinearLayout cab = new LinearLayout(this);
        cab.setOrientation(LinearLayout.HORIZONTAL);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        cab.setPadding(0, dp(6), 0, dp(6));
        ImageView capa = new ImageView(this);
        capa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        capa.setBackgroundColor(CARTAO_BORDA);
        cab.addView(capa, new LinearLayout.LayoutParams(dp(84), dp(84)));
        carregarCapaItem(item, capa);
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(12), 0, 0, 0);
        textos.addView(texto(item.titulo, 18, TEXTO, true));
        textos.addView(texto(("album".equals(tipo) ? "Álbum"
                : "artist".equals(tipo) ? "Artista" : "Playlist")
                + (ou(item.sub, "").isEmpty() ? "" : " · " + item.sub)
                + (item.ano > 0 ? " · " + item.ano : ""), 12, SUAVE, false));
        cab.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        conteudo.addView(cab);
        if (uri == null) {
            conteudo.addView(texto("Não achei o link deste "
                    + ("album".equals(tipo) ? "álbum"
                        : "artist".equals(tipo) ? "artista" : "playlist")
                    + " para listar as músicas aqui.", 14, TEXTO, false));
            return;
        }
        List<Snapshot.Item> faixas = faixasCache.get(uri);
        if (faixas == null) {
            if (!SpotifyLive.conectado(this)) {
                conteudo.addView(texto("Conecte o Spotify em Mais > "
                        + "Atualizações > Spotify ao vivo para ver as "
                        + "músicas aqui dentro.", 14, TEXTO, false));
                return;
            }
            conteudo.addView(texto(detalheErro.isEmpty()
                    ? "Buscando as músicas…"
                    : "Não consegui buscar as músicas: " + detalheErro
                            + " Toque em Voltar e abra de novo para "
                            + "tentar outra vez.", 14, TEXTO, false));
            if (!detalheErro.isEmpty()
                    && (detalheErro.contains("401")
                            || detalheErro.contains("403"))) {
                Button reconectar = chip("Reconectar Spotify", false);
                reconectar.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (SpotifyLive.clientId(MainActivity.this)
                                .isEmpty()) {
                            Toast.makeText(MainActivity.this,
                                    "Cole o Client ID em Mais > "
                                    + "Atualizações > Spotify ao vivo.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        String url = SpotifyLive.prepararLogin(
                                MainActivity.this);
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse(url)));
                    }
                });
                conteudo.addView(reconectar);
            }
            if (!detalheCarregando && detalheErro.isEmpty()) {
                detalheCarregando = true;
                new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            List<Snapshot.Item> f =
                                    SpotifyLive.faixasContexto(
                                            MainActivity.this, uri);
                            faixasCache.put(uri, f);
                        } catch (final Exception e) {
                            detalheErro = e.getMessage() == null
                                    ? "erro de rede" : e.getMessage();
                        }
                        detalheCarregando = false;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (detalheItem == item
                                        && "biblioteca".equals(aba))
                                    mostrarAba("biblioteca");
                            }
                        });
                    }
                }).start();
            }
            return;
        }
        conteudo.addView(texto(faixas.size() + ("artist".equals(tipo)
                ? " músicas populares"
                : " músicas"),
                12, SUAVE, false));
        for (int i = 0; i < faixas.size(); i++) {
            final int posicao = i;
            final Snapshot.Item faixa = faixas.get(i);
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            linha.setPadding(dp(4), dp(6), dp(4), dp(6));
            TextView num = texto(String.valueOf(i + 1), 13, SUAVE, true);
            num.setWidth(dp(34)); num.setGravity(Gravity.CENTER);
            linha.addView(num);
            ImageView capaFaixa = new ImageView(this);
            capaFaixa.setScaleType(ImageView.ScaleType.CENTER_CROP);
            capaFaixa.setBackgroundColor(CARTAO_BORDA);
            linha.addView(capaFaixa,
                    new LinearLayout.LayoutParams(dp(44), dp(44)));
            Img.carregar(this, primeiraCapa(
                    ou(faixa.img, "").isEmpty() ? item.img : faixa.img),
                    capaFaixa);
            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.setPadding(dp(10), 0, dp(6), 0);
            tx.addView(texto(faixa.titulo, 14, TEXTO, true));
            if (!ou(faixa.sub, "").isEmpty())
                tx.addView(texto(faixa.sub, 12, SUAVE, false));
            linha.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
            if (faixa.dur > 0)
                linha.addView(texto(mmss(faixa.dur), 12, SUAVE, false));
            conteudo.addView(linha);
        }
    }

    private GridLayout gradeItens(List<Snapshot.Item> itens,
                                  final String tipo) {
        // Grade: capa quadrada e nome embaixo, palavra inteira.
        // Tocar abre as faixas; sem botão de play (v2.18).
        GridLayout gradeLayout = new GridLayout(this);
        gradeLayout.setColumnCount(3);
        int larguraCol = (getResources().getDisplayMetrics().widthPixels
                - dp(32)) / 3;
        int lado = larguraCol - dp(10);
        for (final Snapshot.Item item : itens) {
            LinearLayout celula = new LinearLayout(this);
            celula.setOrientation(LinearLayout.VERTICAL);
            celula.setGravity(Gravity.CENTER_HORIZONTAL);
            celula.setPadding(dp(5), dp(7), dp(5), dp(7));
            FrameLayout moldura = new FrameLayout(this);
            ImageView capa = new ImageView(this);
            capa.setScaleType(ImageView.ScaleType.CENTER_CROP);
            capa.setBackgroundColor(CARTAO_BORDA);
            capa.setClipToOutline(true);
            capa.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(),
                            dp(10));
                }
            });
            moldura.addView(capa,
                    new FrameLayout.LayoutParams(lado, lado));
            carregarCapaItem(item, capa);
            celula.addView(moldura);
            TextView nome = texto(item.titulo, 14, TEXTO, true);
            nome.setGravity(Gravity.CENTER);
            nome.setPadding(0, dp(6), 0, 0);
            celula.addView(nome,
                    new LinearLayout.LayoutParams(lado, -2));
            celula.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    abrirDetalhe(item, tipo);
                }
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = larguraCol;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            celula.setLayoutParams(lp);
            gradeLayout.addView(celula);
        }
        return gradeLayout;
    }
    private void definirBibModo(String modo) {
        bibModo = modo;
        getSharedPreferences("aparencia", MODE_PRIVATE)
                .edit().putString("bib_modo", modo).apply();
        // Redesenha a tela para o seletor Grade/Detalhes acompanhar.
        mostrarAba("biblioteca");
    }
    private String primeiraCapa(String img) {
        if (img == null) return "";
        int barra = img.indexOf('|');
        return barra >= 0 ? img.substring(0, barra) : img;
    }

    /** Só playlists criadas por Lucas; sem dono na foto, fora DJ/editoriais Spotify. */
    private List<Snapshot.Item> playlistsMinhas() {
        List<Snapshot.Item> out = new ArrayList<>();
        for (Snapshot.Item i : snap.playlists) {
            if (!snap.meuId.isEmpty() && i.donoId != null && !i.donoId.isEmpty()) {
                if (snap.meuId.equals(i.donoId)) out.add(i);
                continue;
            }
            String uri = i.uri == null ? "" : i.uri;
            if ("DJ".equals(i.titulo) || uri.contains(":37i9dQ")) continue;
            out.add(i);
        }
        return out;
    }
    /** Ano vira botão que abre a listinha vertical de anos. */
    private void abrirSeletorAnos() {
        String[] rotulos = new String[Snapshot.ANOS.length];
        for (int i = 0; i < Snapshot.ANOS.length; i++)
            rotulos[i] = Snapshot.rotuloAno(Snapshot.ANOS[i])
                    + (Snapshot.ANOS[i].equals(anoSel) ? "  ✓" : "");
        new AlertDialog.Builder(this)
            .setTitle("Escolher o ano")
            .setItems(rotulos, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    anoSel = Snapshot.ANOS[i];
                    mostrarAba("mais");
                }
            }).show();
    }

    private void bibTops() {
        LinearLayout linhaAno = new LinearLayout(this);
        linhaAno.setOrientation(LinearLayout.HORIZONTAL);
        linhaAno.setGravity(Gravity.CENTER_VERTICAL);
        Button ano = chip(Snapshot.rotuloAno(anoSel) + "  ▾", true);
        ano.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { abrirSeletorAnos(); }
        });
        linhaAno.addView(ano);
        conteudo.addView(linhaAno);
        String[][] subs = {{"Músicas","musicas"},{"Artistas","artistas"},
                {"Playlists","playlists"},{"Álbuns","albuns"}};
        LinearLayout linhaSubs = new LinearLayout(this);
        linhaSubs.setOrientation(LinearLayout.HORIZONTAL);
        for (String[] c : subs) {
            Button b = chip(c[0], c[1].equals(topCat));
            final String destino = c[1];
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    topCat = destino; mostrarAba("mais");
                }
            });
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            linhaSubs.addView(b);
        }
        conteudo.addView(linhaSubs);
        List<Snapshot.Item> top = snap.tops.get(anoSel);
        if (top == null || top.isEmpty()) {
            conteudo.addView(texto("Sem top guardado para "
                    + Snapshot.rotuloAno(anoSel) + ".", 14, TEXTO, false));
            return;
        }
        Map<String, Integer> cont = db.contagens();
        if ("musicas".equals(topCat)) {
            for (int i = 0; i < top.size(); i++)
                conteudo.addView(linhaItem(top.get(i), i + 1, cont));
        } else if ("artistas".equals(topCat)) {
            agregarTop(top, true);
        } else if ("albuns".equals(topCat)) {
            agregarTop(top, false);
        } else {
            topPlaylistsRadar();
        }
    }

    /** Artistas/álbuns mais presentes no top do ano, em cardzinho. */
    private void agregarTop(List<Snapshot.Item> top, boolean artista) {
        Map<String, Integer> qtd = new LinkedHashMap<>();
        Map<String, Snapshot.Item> exemplo = new HashMap<>();
        for (Snapshot.Item i : top) {
            String k = artista ? ou(i.sub, "?")
                    : primeiraCapa(i.img);
            if (k == null || k.isEmpty()) continue;
            qtd.put(k, qtd.containsKey(k) ? qtd.get(k) + 1 : 1);
            if (!exemplo.containsKey(k)) exemplo.put(k, i);
        }
        List<Map.Entry<String, Integer>> ordem =
                new ArrayList<>(qtd.entrySet());
        Collections.sort(ordem, new Comparator<Map.Entry<String, Integer>>() {
            @Override public int compare(Map.Entry<String, Integer> a,
                                         Map.Entry<String, Integer> b) {
                return b.getValue() - a.getValue();
            }
        });
        for (Map.Entry<String, Integer> e : ordem) {
            Snapshot.Item ex = exemplo.get(e.getKey());
            Snapshot.Item linha = new Snapshot.Item();
            linha.img = ex.img; linha.uri = ex.uri; linha.url = ex.url;
            if (artista) {
                linha.titulo = e.getKey();
                linha.sub = e.getValue() + " faixas no top de "
                        + Snapshot.rotuloAno(anoSel);
            } else {
                linha.titulo = nomeAlbumPorCapa(e.getKey(), ex);
                linha.sub = ou(ex.sub, "") + " · " + e.getValue()
                        + " faixas no top de " + Snapshot.rotuloAno(anoSel);
            }
            conteudo.addView(linhaItem(linha, 0, null));
        }
    }
    private String nomeAlbumPorCapa(String capa, Snapshot.Item ex) {
        for (Snapshot.Item a : snap.albuns)
            if (primeiraCapa(a.img).equals(capa)) return a.titulo;
        return "Álbum de " + ou(ex.sub, "—");
    }

    /** Playlists mais tocadas segundo o Radar (desde dez/2026). */
    private void topPlaylistsRadar() {
        if (!"2026".equals(anoSel) && !"all".equals(anoSel)) {
            conteudo.addView(texto("O Radar só registra desde dezembro "
                    + "de 2026, então playlists de "
                    + Snapshot.rotuloAno(anoSel)
                    + " não dá para saber — sem inventar.",
                    14, TEXTO, false));
            return;
        }
        Map<String, Integer> qtd = new LinkedHashMap<>();
        Map<String, String> capas = new HashMap<>();
        for (PlayDb.Play play : db.todas()) {
            if (!"playlist".equals(play.contextoTipo)) continue;
            String nome = ou(play.contextoNome, "");
            if (nome.isEmpty()) continue;
            qtd.put(nome, qtd.containsKey(nome) ? qtd.get(nome) + 1 : 1);
            if (!capas.containsKey(nome)
                    && play.contextoImagem != null
                    && !play.contextoImagem.isEmpty())
                capas.put(nome, play.contextoImagem);
        }
        if (qtd.isEmpty()) {
            conteudo.addView(texto("Nenhuma playlist registrada pelo "
                    + "Radar ainda. Dê play numa playlist sua e ela "
                    + "aparece aqui.", 14, TEXTO, false));
            return;
        }
        List<Map.Entry<String, Integer>> ordem =
                new ArrayList<>(qtd.entrySet());
        Collections.sort(ordem, new Comparator<Map.Entry<String, Integer>>() {
            @Override public int compare(Map.Entry<String, Integer> a,
                                         Map.Entry<String, Integer> b) {
                return b.getValue() - a.getValue();
            }
        });
        for (Map.Entry<String, Integer> e : ordem) {
            Snapshot.Item linha = new Snapshot.Item();
            linha.titulo = e.getKey();
            linha.sub = e.getValue() + " plays detectadas";
            linha.img = ou(capas.get(e.getKey()), "");
            conteudo.addView(linhaItem(linha, 0, null));
        }
    }
    private Set<String> chaves(List<Snapshot.Item> lista) {
        Set<String> s = new HashSet<>();
        if (lista != null) for (Snapshot.Item i : lista) s.add(chaveCont(i.titulo, i.sub));
        return s;
    }
    private String maisPresente(List<Snapshot.Item> top, boolean artista) {
        Map<String, Integer> m = new HashMap<>();
        for (Snapshot.Item i : top) {
            String k = artista ? i.sub : capaAlbum(i);
            if (k == null || k.isEmpty()) continue;
            m.put(k, m.containsKey(k) ? m.get(k) + 1 : 1);
        }
        String melhor = "—"; int max = 0;
        for (Map.Entry<String, Integer> e : m.entrySet())
            if (e.getValue() > max) { max = e.getValue(); melhor = e.getKey(); }
        return melhor + " (" + max + ")";
    }
    private String capaAlbum(Snapshot.Item i) { return i.img; }

    private void listaItens(List<Snapshot.Item> itens, boolean comBadge) {
        Map<String, Integer> cont = db.contagens();
        for (Snapshot.Item i : itens) conteudo.addView(linhaItem(i, 0, comBadge ? cont : null));
    }

    private View linhaItem(final Snapshot.Item item, int posicao,
                           Map<String, Integer> cont) {
        return linhaItem(item, posicao, cont, true);
    }

    /** Linha capa+nome, só para ver (sem play, sem abrir Spotify). */
    private View linhaItem(final Snapshot.Item item, int posicao,
                           Map<String, Integer> cont, boolean abrirAoTocar) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        linha.setPadding(dp(6), dp(5), dp(6), dp(5));
        if (posicao > 0) {
            TextView pos = texto(String.valueOf(posicao), 14,
                    posicao == 1 ? AMARELO : SUAVE, true);
            pos.setWidth(dp(34)); pos.setGravity(Gravity.CENTER);
            linha.addView(pos);
        }
        ImageView capa = new ImageView(this);
        capa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        capa.setBackgroundColor(CARTAO_BORDA);
        linha.addView(capa, new LinearLayout.LayoutParams(dp(52), dp(52)));
        Img.carregar(this, item.img, capa);
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(10), 0, dp(6), 0);
        textos.addView(texto(item.titulo, 14, TEXTO, true));
        String sub = item.sub;
        if (item.ano > 0) sub += (sub.isEmpty() ? "" : " · ") + item.ano;
        if (!sub.isEmpty()) textos.addView(texto(sub, 12, SUAVE, false));
        linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        if (cont != null) {
            Integer n = cont.get(chaveCont(item.titulo, item.sub));
            if (n != null && n > 0)
                linha.addView(texto("▶ " + n, 13, CIANO, true));
        }
        return linha;
    }

    private void bibBusca() {
        final EditText campo = new EditText(this);
        campo.setHint("Buscar música, playlist, artista, álbum…");
        campo.setTextColor(TEXTO); campo.setHintTextColor(SUAVE);
        conteudo.addView(campo);
        final LinearLayout resultados = new LinearLayout(this);
        resultados.setOrientation(LinearLayout.VERTICAL);
        conteudo.addView(resultados);
        campo.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                resultados.removeAllViews();
                String q = s.toString().trim().toLowerCase(Locale.getDefault());
                if (q.length() < 2) return;
                Map<String, Integer> cont = db.contagens();
                grupoBusca(resultados, "Músicas (tops)", todasFaixas(), q, cont);
                grupoBusca(resultados, "Playlists", playlistsMinhas(), q, null);
                grupoBusca(resultados, "Artistas", snap.artistas, q, null);
                grupoBusca(resultados, "Álbuns", snap.albuns, q, null);
            }
        });
    }
    private List<Snapshot.Item> todasFaixas() {
        Map<String, Snapshot.Item> m = new LinkedHashMap<>();
        for (List<Snapshot.Item> top : snap.tops.values())
            for (Snapshot.Item i : top) m.put(chaveCont(i.titulo, i.sub), i);
        return new ArrayList<>(m.values());
    }
    private void grupoBusca(LinearLayout pai, String titulo,
                            List<Snapshot.Item> itens, String q,
                            Map<String, Integer> cont) {
        List<Snapshot.Item> achados = new ArrayList<>();
        for (Snapshot.Item i : itens)
            if ((i.titulo + " " + i.sub).toLowerCase(Locale.getDefault()).contains(q))
                achados.add(i);
        if (achados.isEmpty()) return;
        pai.addView(texto(titulo + " · " + achados.size(), 13, CIANO, true));
        for (int i = 0; i < Math.min(12, achados.size()); i++)
            pai.addView(linhaItem(achados.get(i), 0, cont));
    }

    // ------------------------------------------------------------ Desafio
    private void mostrarDesafio() {
        List<Snapshot.Item> base = snap.tops.get("all");
        conteudo.addView(texto("Desafio", 15, TEXTO, true));
        if (base == null || base.isEmpty()) return;
        // Música do dia: sorteio estável durante o dia, só para
        // ver (sem play, v2.18).
        long dia = inicioDoDia(0) / 86400000L;
        final Snapshot.Item doDia = base.get((int) Math.floorMod(
                dia * 31 + musicaDiaExtra * 7919, base.size()));
        LinearLayout cartaoDia = cartao();
        cartaoDia.addView(texto("🎲 Música do dia", 14, TEXTO, true));
        cartaoDia.addView(linhaItem(doDia, 0, db.contagens(), false));
        LinearLayout linhaDia = new LinearLayout(this);
        linhaDia.setOrientation(LinearLayout.HORIZONTAL);
        Button outra = chip("Sortear outra", false);
        outra.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                musicaDiaExtra++; mostrarAba("desafio");
            }
        });
        linhaDia.addView(outra);
        cartaoDia.addView(linhaDia);
        conteudo.addView(cartaoDia);
        conteudo.addView(espaco());
        // Batalha: só votação, sem play (v2.18).
        conteudo.addView(texto("⚔ Batalha de músicas", 15, TEXTO, true));
        conteudo.addView(texto("Qual você gosta mais? "
                + "Aperte Votar nessa ♥ embaixo dela.",
                12, SUAVE, false));
        if (batalhaA == null || batalhaB == null) sortearBatalha(base);
        if (batalhaA == null || batalhaB == null) return;
        conteudo.addView(cartaoBatalha(batalhaA, batalhaB));
        TextView vs = texto("×", 18, TEXTO, true);
        vs.setGravity(Gravity.CENTER);
        conteudo.addView(vs);
        conteudo.addView(cartaoBatalha(batalhaB, batalhaA));
        Button pular = botao("Pular esta batalha");
        pular.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sortearBatalha(snap.tops.get("all")); mostrarAba("desafio");
            }
        });
        conteudo.addView(pular);
        Button limpar = chip("Limpar o desafio", false);
        limpar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("Limpar o desafio?")
                    .setMessage("Apaga todos os votos e o ranking "
                            + "do coração volta a zero.")
                    .setPositiveButton("Sim, limpar tudo",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int i) {
                                db.limparBatalha();
                                Toast.makeText(MainActivity.this,
                                        "Desafio limpo — ranking zerado",
                                        Toast.LENGTH_SHORT).show();
                                mostrarAba("desafio");
                            }
                        })
                    .setNegativeButton("Cancelar", null)
                    .show();
            }
        });
        conteudo.addView(limpar);
    }
    private void sortearBatalha(List<Snapshot.Item> base) {
        int[] par = base == null ? null
                : BatalhaMusicas.sortearPar(base.size(), new Random());
        batalhaA = par == null ? null : base.get(par[0]);
        batalhaB = par == null ? null : base.get(par[1]);
    }
    private View cartaoBatalha(final Snapshot.Item item,
                               final Snapshot.Item rival) {
        LinearLayout c = cartao();
        c.addView(linhaItem(item, 0, null, false));
        int[] placar = db.placar(item.titulo, item.sub);
        LinearLayout rodape = new LinearLayout(this);
        rodape.setOrientation(LinearLayout.HORIZONTAL);
        rodape.setGravity(Gravity.CENTER_VERTICAL);
        rodape.addView(texto(placar[0] + " vitórias · "
                + placar[1] + " derrotas", 12, SUAVE, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button votar = chip("Votar nessa ♥", true);
        votar.setContentDescription("Votar em " + item.titulo);
        votar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                long agora = System.currentTimeMillis();
                if (!BatalhaMusicas.deveRegistrarVoto(
                        ultimoVotoBatalhaMs, agora)) return;
                ultimoVotoBatalhaMs = agora;
                db.votarBatalha(item.titulo, item.sub,
                        rival.titulo, rival.sub);
                int[] novo = db.placar(item.titulo, item.sub);
                Toast.makeText(MainActivity.this,
                        "Ficou: " + item.titulo + " (" + novo[0]
                        + (novo[0] == 1 ? " vitória" : " vitórias") + ")",
                        Toast.LENGTH_SHORT).show();
                sortearBatalha(snap.tops.get("all"));
                mostrarAba("desafio");
            }
        });
        rodape.addView(votar);
        c.addView(rodape);
        return c;
    }

    // ------------------------------------------------------------ Wrapped / Histórico
    /**
     * Wrapped estilo Biblioteca (v2.19), como aprovado na Muse:
     * cabeçalho, seletor Mês|Ano|Sempre em pílula igual
     * Artistas|Álbuns|Playlists, músicas/artistas/álbuns mais
     * tocados em grade de capas (nome centralizado embaixo,
     * palavra inteira; artista com foto redonda se houver),
     * selinho de posição, ▶ plays + minutos, Grade|Detalhes
     * igual à Biblioteca, preto fosco sem neon e sem play.
     * Dados: histórico importado, plays de 30s ou mais (o Radar
     * não soma aqui para não contar a mesma audição duas vezes).
     */
    private void mostrarWrapped() {
        if (wrappedCard >= 0) { mostrarWrappedCard(); return; }
        construirIndiceCapas();
        wrappedBuscasNestaTela = 0;
        conteudo.addView(tituloTela("Wrapped"));
        conteudo.addView(texto("seu mês e ano em música",
                16, SUAVE, false));
        conteudo.addView(seletorPilula(
                new String[][]{{"Mês", "mes"}, {"Ano", "ano"},
                        {"Sempre", "sempre"}},
                wrappedPeriodo, new AoEscolher() {
                    @Override public void escolher(String valor) {
                        wrappedPeriodo = valor; mostrarAba("mais");
                    }
                }));
        if (db.historicoTotal() == 0) {
            LinearLayout card = cartaoMuse();
            card.addView(texto("O Wrapped nasce do histórico "
                    + "importado: importe o arquivo do Spotify "
                    + "(Streaming_History_Audio_*.json) e suas "
                    + "músicas, artistas e álbuns mais tocados "
                    + "aparecem aqui, com plays e minutos exatos.",
                    14, TEXTO, false));
            Button importar = pilula("Importar histórico", false, 15);
            importar.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    maisCat = "historico"; mostrarAba("mais");
                }
            });
            LinearLayout.LayoutParams lpImportar =
                    new LinearLayout.LayoutParams(-1, dp(50));
            lpImportar.setMargins(0, dp(10), 0, 0);
            card.addView(importar, lpImportar);
            conteudo.addView(card);
            return;
        }
        WrappedDados.Resultado r = wrappedResultado();
        conteudo.addView(texto(rotuloPeriodoWrapped(r) + " · "
                + numeroBr(r.totalPlays) + " plays · "
                + numeroBr(r.totalMinutos()) + " minutos",
                16, TEXTO, true));
        conteudo.addView(texto("do histórico importado · "
                + "plays de 30s ou mais", 13, SUAVE, false));
        if (r.vazio()) {
            conteudo.addView(texto("Nenhuma play de 30s ou mais "
                    + "neste período.", 14, TEXTO, false));
            return;
        }
        Button cards = pilula("Ver em cards", true, 16);
        cards.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                wrappedCard = 0; mostrarAba("mais");
            }
        });
        LinearLayout.LayoutParams lpCards =
                new LinearLayout.LayoutParams(-1, dp(52));
        lpCards.setMargins(0, dp(10), 0, dp(2));
        conteudo.addView(cards, lpCards);
        conteudo.addView(seletorPilula(
                new String[][]{{"▦ Grade", "grade"},
                        {"☰ Detalhes", "detalhes"}},
                wrappedModo, new AoEscolher() {
                    @Override public void escolher(String valor) {
                        wrappedModo = valor;
                        getSharedPreferences("aparencia", MODE_PRIVATE)
                                .edit().putString("wrapped_modo", valor)
                                .apply();
                        mostrarAba("mais");
                    }
                }, 14));
        secaoWrapped("Músicas mais tocadas", r.musicas, "musica", 12);
        secaoWrapped("Artistas mais tocados", r.artistas, "artista", 9);
        secaoWrapped("Álbuns mais tocados", r.albuns, "album", 9);
        if (r.albuns.isEmpty())
            conteudo.addView(texto("Sem álbum registrado neste "
                    + "período no arquivo importado.",
                    13, SUAVE, false));
    }

    private WrappedDados.Resultado wrappedResultado() {
        String chave = wrappedPeriodo + "|" + db.historicoTotal();
        if (wrappedCache != null && chave.equals(wrappedCacheChave))
            return wrappedCache;
        List<WrappedDados.Entrada> entradas = new ArrayList<>();
        for (PlayDb.Hist h : db.historicoTodo()) {
            entradas.add(new WrappedDados.Entrada(h.tsMs, h.msTocado,
                    h.musica, h.artista, h.album, h.uri));
        }
        wrappedCache = WrappedDados.calcular(entradas, wrappedPeriodo,
                System.currentTimeMillis());
        wrappedCacheChave = chave;
        return wrappedCache;
    }

    private String rotuloPeriodoWrapped(WrappedDados.Resultado r) {
        if ("sempre".equals(r.periodo)) return "De sempre";
        if ("ano".equals(r.periodo)) return "Ano de " + r.anoRef;
        String[] meses = {"janeiro", "fevereiro", "março", "abril",
                "maio", "junho", "julho", "agosto", "setembro",
                "outubro", "novembro", "dezembro"};
        String mes = r.mesRef >= 1 && r.mesRef <= 12
                ? meses[r.mesRef - 1] : "";
        return mes + " de " + r.anoRef;
    }

    private String numeroBr(long n) {
        return String.format(new Locale("pt", "BR"), "%,d", n);
    }

    private void secaoWrapped(String titulo,
                              List<WrappedDados.Item> itens,
                              String tipo, int limite) {
        if (itens.isEmpty()) return;
        TextView cab = texto(titulo, 19, TEXTO, true);
        cab.setPadding(0, dp(16), 0, dp(4));
        conteudo.addView(cab);
        List<WrappedDados.Item> mostrar = itens.subList(
                0, Math.min(limite, itens.size()));
        if ("detalhes".equals(wrappedModo)) {
            for (int i = 0; i < mostrar.size(); i++)
                conteudo.addView(linhaWrapped(mostrar.get(i), tipo, i + 1));
            return;
        }
        GridLayout grade = new GridLayout(this);
        grade.setColumnCount(3);
        int larguraCol = (getResources().getDisplayMetrics().widthPixels
                - dp(32)) / 3;
        int lado = larguraCol - dp(10);
        for (int i = 0; i < mostrar.size(); i++) {
            grade.addView(celulaWrapped(mostrar.get(i), tipo, i + 1,
                    lado, larguraCol));
        }
        conteudo.addView(grade);
    }

    /** Célula da grade: capa/foto com selinho, nome centralizado
     *  embaixo palavra inteira, artista e ▶ plays + minutos. */
    private View celulaWrapped(WrappedDados.Item item, String tipo,
                               int posicao, int lado, int larguraCol) {
        LinearLayout celula = new LinearLayout(this);
        celula.setOrientation(LinearLayout.VERTICAL);
        celula.setGravity(Gravity.CENTER_HORIZONTAL);
        celula.setPadding(dp(5), dp(7), dp(5), dp(7));
        celula.addView(molduraWrapped(item, tipo, lado, posicao));
        TextView nome = texto(item.titulo, 14, TEXTO, true);
        nome.setGravity(Gravity.CENTER);
        nome.setPadding(0, dp(6), 0, 0);
        celula.addView(nome, new LinearLayout.LayoutParams(lado, -2));
        if (!"artista".equals(tipo)
                && item.artista != null && !item.artista.isEmpty()) {
            TextView artista = texto(item.artista, 12, SUAVE, false);
            artista.setGravity(Gravity.CENTER);
            celula.addView(artista,
                    new LinearLayout.LayoutParams(lado, -2));
        }
        TextView stats = texto(statsWrapped(item), 12, SUAVE, false);
        stats.setGravity(Gravity.CENTER);
        celula.addView(stats, new LinearLayout.LayoutParams(lado, -2));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = larguraCol;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        celula.setLayoutParams(lp);
        return celula;
    }

    /** Linha de Detalhes, igual à Biblioteca, com posição e stats. */
    private View linhaWrapped(WrappedDados.Item item, String tipo,
                              int posicao) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        linha.setPadding(dp(4), dp(7), dp(4), dp(7));
        linha.addView(molduraWrapped(item, tipo, dp(52), posicao));
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setPadding(dp(10), 0, dp(6), 0);
        textos.addView(texto(item.titulo, 14, TEXTO, true));
        String sub = "artista".equals(tipo)
                ? statsWrapped(item)
                : (ou(item.artista, "").isEmpty() ? ""
                        : item.artista + " · ") + statsWrapped(item);
        textos.addView(texto(sub, 12, SUAVE, false));
        linha.addView(textos, new LinearLayout.LayoutParams(0, -2, 1f));
        return linha;
    }

    private String statsWrapped(WrappedDados.Item item) {
        return "▶ " + numeroBr(item.plays) + " · "
                + numeroBr(item.minutos()) + " min";
    }

    /** Capa quadrada (música/álbum) ou foto redonda (artista),
     *  selinho de posição no canto e reserva ♪ fosca sem capa. */
    private View molduraWrapped(WrappedDados.Item item, String tipo,
                                int lado, int posicao) {
        final boolean redonda = "artista".equals(tipo);
        FrameLayout moldura = new FrameLayout(this);
        ImageView capa = new ImageView(this);
        capa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        capa.setImageBitmap(capaReserva());
        capa.setClipToOutline(true);
        capa.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                if (redonda) o.setOval(0, 0, v.getWidth(), v.getHeight());
                else o.setRoundRect(0, 0, v.getWidth(), v.getHeight(),
                        dp(10));
            }
        });
        moldura.addView(capa, new FrameLayout.LayoutParams(lado, lado));
        String url = capaWrapped(item, tipo);
        if (!url.isEmpty()) Img.carregar(this, primeiraCapa(url), capa);
        if (posicao > 0) {
            TextView selo = texto(String.valueOf(posicao), 12,
                    Color.BLACK, true);
            selo.setGravity(Gravity.CENTER);
            selo.setPadding(dp(7), dp(1), dp(7), dp(1));
            GradientDrawable fundoSelo = new GradientDrawable();
            fundoSelo.setColor(Color.WHITE);
            fundoSelo.setCornerRadius(dp(999));
            selo.setBackground(fundoSelo);
            FrameLayout.LayoutParams lpSelo = new FrameLayout.LayoutParams(
                    -2, -2, Gravity.TOP | Gravity.START);
            lpSelo.setMargins(dp(5), dp(5), 0, 0);
            moldura.addView(selo, lpSelo);
        }
        moldura.setLayoutParams(new LinearLayout.LayoutParams(lado, lado));
        return moldura;
    }

    /**
     * Capa do Wrapped: por URI (snapshot/tops/álbuns locais e
     * plays do Radar), mesma faixa, mesmo álbum, foto do artista
     * da Biblioteca; sem fonte local e com Spotify conectado,
     * busca em segundo plano como no Radar. Vazio = ♪ fosca.
     */
    private String capaWrapped(WrappedDados.Item item, String tipo) {
        String capa;
        if ("artista".equals(tipo)) {
            capa = CapasRadar.escolher(
                    capaArtista.get(CapasRadar.normalizar(item.titulo)),
                    capasWrapped.get("artista|"
                            + CapasRadar.normalizar(item.titulo)));
        } else if ("album".equals(tipo)) {
            capa = CapasRadar.escolher(
                    capaPorAlbum.get(CapasRadar.chaveAlbum(
                            item.titulo, item.artista)),
                    capaPorUri.get(ou(item.uriExemplo, "")),
                    capaPorFaixa.get(CapasRadar.chaveFaixa(
                            ou(item.faixaExemplo, ""),
                            ou(item.artistaExemplo, ""))),
                    capasWrapped.get("faixa|" + CapasRadar.chaveFaixa(
                            ou(item.faixaExemplo, ""),
                            ou(item.artistaExemplo, ""))));
        } else {
            capa = CapasRadar.escolher(
                    capaPorUri.get(ou(item.uri, "")),
                    capaPorFaixa.get(CapasRadar.chaveFaixa(
                            item.titulo, item.artista)),
                    item.album == null || item.album.isEmpty() ? ""
                            : capaPorAlbum.get(CapasRadar.chaveAlbum(
                                    item.album, item.artista)),
                    capasWrapped.get("faixa|" + CapasRadar.chaveFaixa(
                            item.titulo, item.artista)));
        }
        capa = capaUtilizavel(capa);
        if (capa.isEmpty()) buscarCapaWrapped(item, tipo);
        return capa;
    }

    private void buscarCapaWrapped(final WrappedDados.Item item,
                                   final String tipo) {
        if (!SpotifyLive.conectado(this)) return;
        if (wrappedBuscasNestaTela >= 12) return;
        final String chave = "artista".equals(tipo)
                ? "artista|" + CapasRadar.normalizar(item.titulo)
                : "faixa|" + CapasRadar.chaveFaixa(
                        "album".equals(tipo)
                                ? ou(item.faixaExemplo, "") : item.titulo,
                        "album".equals(tipo)
                                ? ou(item.artistaExemplo, "")
                                : item.artista);
        synchronized (capasWrappedTentadas) {
            if (capasWrappedTentadas.contains(chave)) return;
            capasWrappedTentadas.add(chave);
        }
        wrappedBuscasNestaTela++;
        final String musica = "album".equals(tipo)
                ? ou(item.faixaExemplo, "") : item.titulo;
        final String artista = "album".equals(tipo)
                ? ou(item.artistaExemplo, "") : item.artista;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String capa = "artista".equals(tipo)
                            ? SpotifyLive.buscarFotoArtista(
                                    MainActivity.this, item.titulo)
                            : SpotifyLive.buscarCapaFaixa(
                                    MainActivity.this, musica, artista);
                    if (capa == null || capa.isEmpty()) return;
                    capasWrapped.put(chave, capa);
                    if (!"artista".equals(tipo))
                        db.atualizarCapaFaixa(musica, artista, capa);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if ("mais".equals(aba)
                                    && "wrapped".equals(maisCat))
                                mostrarAba("mais");
                        }
                    });
                } catch (Exception ignored) {
                    // Sem capa achada: fica a reserva ♪ fosca.
                }
            }
        }).start();
    }

    // ----- Cards em tela cheia do Wrapped (v2.19) -----
    private static final int WRAPPED_CARDS = 5;

    private void mostrarWrappedCard() {
        construirIndiceCapas();
        wrappedBuscasNestaTela = 0;
        WrappedDados.Resultado r = wrappedResultado();
        if (r.vazio()) {
            wrappedCard = -1;
            mostrarWrapped();
            return;
        }
        if (wrappedCard >= WRAPPED_CARDS) wrappedCard = WRAPPED_CARDS - 1;
        conteudo.setPadding(dp(16), dp(8), dp(16), dp(16));
        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.HORIZONTAL);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.addView(texto("Wrapped · " + rotuloPeriodoWrapped(r),
                15, SUAVE, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button fechar = pilula("✕", false, 15);
        fechar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                wrappedCard = -1; mostrarAba("mais");
            }
        });
        topo.addView(fechar, new LinearLayout.LayoutParams(dp(52), dp(44)));
        conteudo.addView(topo);

        LinearLayout card = cartaoMuse();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        int alturaCard = Math.max(dp(420),
                getResources().getDisplayMetrics().heightPixels - dp(210));
        if (wrappedCard == 0) preencherCardIntro(card, r);
        else if (wrappedCard == 1)
            preencherCardTop5(card, "Músicas mais tocadas",
                    r.musicas, "musica");
        else if (wrappedCard == 2)
            preencherCardTop5(card, "Artistas mais tocados",
                    r.artistas, "artista");
        else if (wrappedCard == 3)
            preencherCardTop5(card, "Álbuns mais tocados",
                    r.albuns, "album");
        else preencherCardFim(card, r);
        LinearLayout.LayoutParams lpCard =
                new LinearLayout.LayoutParams(-1, alturaCard);
        lpCard.setMargins(0, dp(6), 0, dp(6));
        conteudo.addView(card, lpCard);

        // Anterior/Próximo sempre visíveis; no último, Fim ♥.
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        Button anterior = pilula("← Anterior", false, 15);
        anterior.setEnabled(wrappedCard > 0);
        anterior.setAlpha(wrappedCard > 0 ? 1f : 0.35f);
        anterior.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (wrappedCard > 0) {
                    wrappedCard--; mostrarAba("mais");
                }
            }
        });
        nav.addView(anterior, new LinearLayout.LayoutParams(0, dp(52), 1f));
        TextView indicador = texto((wrappedCard + 1) + " de "
                + WRAPPED_CARDS, 13, SUAVE, false);
        indicador.setGravity(Gravity.CENTER);
        nav.addView(indicador,
                new LinearLayout.LayoutParams(dp(64), -2));
        boolean ultimo = wrappedCard == WRAPPED_CARDS - 1;
        Button proximo = pilula(ultimo ? "Fim ♥" : "Próximo →",
                ultimo, 15);
        proximo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (wrappedCard >= WRAPPED_CARDS - 1) {
                    wrappedCard = -1;
                } else {
                    wrappedCard++;
                }
                mostrarAba("mais");
            }
        });
        nav.addView(proximo, new LinearLayout.LayoutParams(0, dp(52), 1f));
        conteudo.addView(nav);
        if (rolagem != null) {
            rolagem.post(new Runnable() {
                @Override public void run() { rolagem.scrollTo(0, 0); }
            });
        }
    }

    private void preencherCardIntro(LinearLayout card,
                                    WrappedDados.Resultado r) {
        TextView titulo = texto(rotuloPeriodoWrapped(r), 30, TEXTO, true);
        titulo.setGravity(Gravity.CENTER);
        card.addView(titulo);
        if (!r.musicas.isEmpty()) {
            int lado = Math.min(dp(260),
                    getResources().getDisplayMetrics().widthPixels
                            - dp(96));
            View capa = molduraWrapped(r.musicas.get(0), "musica",
                    lado, 1);
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(lado, lado);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.setMargins(0, dp(14), 0, dp(14));
            capa.setLayoutParams(lp);
            card.addView(capa);
        }
        TextView totais = texto(numeroBr(r.totalPlays) + " plays · "
                + numeroBr(r.totalMinutos()) + " minutos de música",
                17, TEXTO, true);
        totais.setGravity(Gravity.CENTER);
        card.addView(totais);
        TextView fonte = texto("plays de 30s ou mais, do histórico "
                + "importado", 13, SUAVE, false);
        fonte.setGravity(Gravity.CENTER);
        card.addView(fonte);
    }

    /** Top 5 em lista compacta: capinha, nome inteiro, artista e
     *  plays — cabe numa tela sem rolar. */
    private void preencherCardTop5(LinearLayout card, String titulo,
                                   List<WrappedDados.Item> itens,
                                   String tipo) {
        TextView cab = texto(titulo, 24, TEXTO, true);
        cab.setPadding(0, dp(6), 0, dp(10));
        card.addView(cab);
        if (itens.isEmpty()) {
            card.addView(texto("Sem registro neste período.",
                    14, SUAVE, false));
            return;
        }
        int limite = Math.min(5, itens.size());
        for (int i = 0; i < limite; i++) {
            if (i > 0) card.addView(divisor());
            WrappedDados.Item item = itens.get(i);
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            linha.setPadding(0, dp(7), 0, dp(7));
            linha.addView(molduraWrapped(item, tipo, dp(54), i + 1));
            LinearLayout textos = new LinearLayout(this);
            textos.setOrientation(LinearLayout.VERTICAL);
            textos.setPadding(dp(12), 0, dp(6), 0);
            textos.addView(texto(item.titulo, 15, TEXTO, true));
            if (!"artista".equals(tipo)
                    && item.artista != null && !item.artista.isEmpty())
                textos.addView(texto(item.artista, 12, SUAVE, false));
            linha.addView(textos,
                    new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout stats = new LinearLayout(this);
            stats.setOrientation(LinearLayout.VERTICAL);
            stats.setGravity(Gravity.END);
            TextView plays = texto("▶ " + numeroBr(item.plays),
                    15, TEXTO, true);
            plays.setGravity(Gravity.END);
            stats.addView(plays);
            TextView minutos = texto(numeroBr(item.minutos()) + " min",
                    12, SUAVE, false);
            minutos.setGravity(Gravity.END);
            stats.addView(minutos);
            linha.addView(stats);
            card.addView(linha);
        }
    }

    private void preencherCardFim(LinearLayout card,
                                  WrappedDados.Resultado r) {
        TextView titulo = texto("Isso foi " + rotuloPeriodoWrapped(r)
                .toLowerCase(new Locale("pt", "BR")), 26, TEXTO, true);
        titulo.setGravity(Gravity.CENTER);
        titulo.setPadding(0, dp(10), 0, dp(10));
        card.addView(titulo);
        TextView totais = texto(numeroBr(r.totalPlays) + " plays · "
                + numeroBr(r.totalMinutos()) + " minutos",
                17, TEXTO, true);
        totais.setGravity(Gravity.CENTER);
        card.addView(totais);
        if (!r.musicas.isEmpty())
            card.addView(linhaResumoFim("Música nº 1",
                    r.musicas.get(0)));
        if (!r.artistas.isEmpty())
            card.addView(linhaResumoFim("Artista nº 1",
                    r.artistas.get(0)));
        if (!r.albuns.isEmpty())
            card.addView(linhaResumoFim("Álbum nº 1", r.albuns.get(0)));
        View respiro = new View(this);
        respiro.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(18)));
        card.addView(respiro);
        Button fim = pilula("Fim ♥", true, 18);
        fim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                wrappedCard = -1; mostrarAba("mais");
            }
        });
        LinearLayout.LayoutParams lpFim =
                new LinearLayout.LayoutParams(-1, dp(56));
        card.addView(fim, lpFim);
    }

    private View linhaResumoFim(String rotulo, WrappedDados.Item item) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.VERTICAL);
        linha.setGravity(Gravity.CENTER_HORIZONTAL);
        linha.setPadding(0, dp(10), 0, 0);
        TextView r = texto(rotulo, 12, SUAVE, true);
        r.setGravity(Gravity.CENTER);
        linha.addView(r);
        TextView nome = texto(item.titulo, 18, TEXTO, true);
        nome.setGravity(Gravity.CENTER);
        linha.addView(nome);
        TextView stats = texto(statsWrapped(item), 13, SUAVE, false);
        stats.setGravity(Gravity.CENTER);
        linha.addView(stats);
        return linha;
    }

    private void mostrarHistorico() {
        conteudo.addView(tituloTela("Histórico"));
        int total = db.historicoTotal();
        conteudo.addView(texto(total == 0
                ? "Nenhum arquivo importado ainda."
                : numeroBr(total) + " reproduções importadas "
                        + "neste celular.", 15, TEXTO, false));
        conteudo.addView(texto("Escolha os arquivos "
                + "Streaming_History_Audio_*.json do histórico "
                + "estendido do Spotify. Importar de novo não "
                + "duplica: o que já existe é reconhecido e "
                + "contado à parte. O Wrapped usa as plays de "
                + "30s ou mais daqui.", 13, SUAVE, false));
        Button importar = botao("Importar arquivos JSON do histórico");
        importar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(i, PEDIDO_IMPORTAR);
            }
        });
        conteudo.addView(importar);
        if (total > 0) {
            Map<String, long[]> porMes = new LinkedHashMap<>();
            for (PlayDb.Hist h : db.historicoTodo()) {
                if (h.msTocado < 30000) continue;
                String mes = new SimpleDateFormat("yyyy-MM",
                        Locale.getDefault()).format(new Date(h.tsMs));
                long[] v = porMes.containsKey(mes)
                        ? porMes.get(mes) : new long[2];
                v[0]++; v[1] += h.msTocado; porMes.put(mes, v);
            }
            List<String> meses = new ArrayList<>(porMes.keySet());
            Collections.sort(meses, Collections.reverseOrder());
            conteudo.addView(rotuloSecao("POR MÊS · PLAYS DE 30S+"));
            for (String mes : meses) {
                long[] v = porMes.get(mes);
                conteudo.addView(texto(mes + " · " + numeroBr(v[0])
                        + " plays · " + numeroBr(v[1] / 60000) + " min",
                        13, TEXTO, false));
            }
        }
    }

    /** Resultado de importar um arquivo do histórico. */
    private static class ResultadoImportacao {
        int novas, jaExistiam, duplicadasNoArquivo, ignoradas;
        String erro = "";
    }

    /**
     * Importa um arquivo do histórico estendido (v2.19): parser
     * puro testado com o arquivo real de 16.019 plays
     * (HistoricoImport), inserção em lote numa transação só com
     * dedup por conflito no banco, rodando fora da UI thread.
     * Erro de arquivo volta como erro de verdade — nunca como
     * "0 importadas" calado.
     */
    private ResultadoImportacao importarArquivo(Uri uri) {
        ResultadoImportacao r = new ResultadoImportacao();
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("não consegui abrir o arquivo");
            java.io.ByteArrayOutputStream buf =
                    new java.io.ByteArrayOutputStream();
            byte[] pedaco = new byte[16384];
            int lidos;
            while ((lidos = in.read(pedaco)) > 0)
                buf.write(pedaco, 0, lidos);
            in.close();
            HistoricoImport.Resultado analise = HistoricoImport.analisar(
                    new String(buf.toByteArray(), StandardCharsets.UTF_8));
            List<PlayDb.Hist> lista = new ArrayList<>();
            for (HistoricoImport.Entrada e : analise.entradas) {
                PlayDb.Hist h = new PlayDb.Hist();
                h.tsMs = e.tsMs;
                h.msTocado = e.msTocado;
                h.musica = e.musica;
                h.artista = e.artista;
                h.album = e.album;
                h.uri = e.uri;
                lista.add(h);
            }
            r.novas = db.inserirHistorico(lista);
            r.jaExistiam = lista.size() - r.novas;
            r.duplicadasNoArquivo = analise.duplicadasNoArquivo;
            r.ignoradas = analise.ignoradas;
        } catch (Exception e) {
            r.erro = e.getMessage() == null
                    ? "arquivo não reconhecido" : e.getMessage();
        }
        return r;
    }

    // ------------------------------------------------------ Atualizações
    private void mostrarAtualizacoes() {
        conteudo.addView(texto("Atualizações", 18, CIANO, true));
        conteudo.addView(credito());
        conteudo.addView(secaoAtualizacaoApp());
        conteudo.addView(secaoWifiCasa());
        conteudo.addView(secaoAoVivo());
        String[][] atualizacoes = {
            {"17/12/2026 · v2.24 — ícone planeta, barra e telas menores",
             "Ícone novo: o planeta azul com anel verde de ondas "
             + "sonoras no universo (a Kaori fica para outro app). "
             + "Na barra de baixo, agora só a aba selecionada tem "
             + "borda; as outras ficam sem. E o app ficou "
             + "responsivo para celulares de tela menor: nada "
             + "corta na direita na aba Mais/Atualizações, os "
             + "textos descem de linha e as margens se ajustam. "
             + "Crédito discreto em Mais: Desenvolvido por Luke "
             + "e Mirajane. Atualização por cima, sem perder "
             + "plays nem conexão."},
            {"17/12/2026 · v2.23 — versão final para o GitHub",
             "Versão limpa para publicar: nenhum dado pessoal "
             + "embutido no app (biblioteca e plays de exemplo "
             + "saíram; seus dados neste celular continuam "
             + "intactos). O Wi-Fi de casa agora é configurável "
             + "aqui em Atualizações. Atualização automática "
             + "pelo GitHub pronta: quando houver versão nova, "
             + "o app avisa ao abrir e você confirma a "
             + "instalação. Semi-finalizado, com carinho."},
            {"17/12/2026 · v2.22 — A Kaori de verdade no ícone",
             "O ícone do app agora é a Kaori, a gatinha do Lucas, "
             + "desenhada a partir da foto dela: espiando com as "
             + "patinhas e a estrelinha azul. Nada mais mudou."},
            {"17/12/2026 · v2.21 — Tocando agora, só para ver",
             "No topo do Radar entrou o card Tocando agora: capa "
             + "grande, música, artista, álbum, barrinha de "
             + "progresso e tempos, atualizando a cada segundo "
             + "pela sessão do Spotify neste celular. Só "
             + "visualização — nenhum botão de play, pular ou "
             + "volume; quem toca continua sendo o Spotify."},
            {"17/12/2026 · v2.20 — Radar agrupado",
             "Mais tocado subiu para o topo do Radar e os Recentes "
             + "agora agrupam o looping: a mesma música várias vezes "
             + "seguidas vira uma linha só com ↻ Nx; tocar abre "
             + "cada vez com horário e etiquetas, tocar de novo fecha. "
             + "Abaixo do grupo vem a música anterior ao looping."},
            {"17/12/2026 · v2.19 — Wrapped estilo Biblioteca",
             "O Wrapped ficou do jeito que você aprovou na Muse: "
             + "cabeçalho, seletor Mês/Ano/Sempre em pílula igual "
             + "ao da Biblioteca, músicas, artistas e álbuns mais "
             + "tocados em grade de capas com selinho de posição, "
             + "nome centralizado embaixo palavra inteira, artista "
             + "com foto redonda, ▶ plays e minutos, Grade/Detalhes "
             + "igual à Biblioteca, preto fosco sem neon e sem "
             + "play. O botão Ver em cards abre os cards em tela "
             + "cheia, com Anterior/Próximo sempre visíveis, Top 5 "
             + "em lista cabendo numa tela e o último card com "
             + "Fim ♥. Os dados vêm do histórico importado (plays "
             + "de 30s ou mais); importar o arquivo de novo não "
             + "duplica e agora mostra quantas entraram, quantas "
             + "já existiam e o total neste celular. E o app "
             + "ganhou o botão Buscar atualizações aqui em cima, "
             + "com aviso ao abrir quando houver versão nova no "
             + "GitHub — o repositório ainda não existe, então por "
             + "enquanto ele diz isso com honestidade e não "
             + "incomoda. Atualização por cima, sem perder plays "
             + "nem conexão."},
            {"16/12/2026 · v2.18 — só o diário, sem MP3",
             "Decisão sua: o MP3 saiu inteiro, com play, pular, "
             + "volume e abrir o Spotify para tocar. Ficou o que "
             + "sempre funcionou: Radar registrando, Biblioteca "
             + "com artistas, álbuns e playlists mais ouvidos "
             + "(tocar abre a lista de faixas, sem tocar), "
             + "Desafio só de votação, Tops, Wrapped e "
             + "Histórico. Quem toca é o Spotify; aqui a gente "
             + "lembra. Ícone da gatinha continua. Atualização "
             + "por cima, sem perder plays nem conexão."},
            {"16/12/2026 · v2.17 — roda idêntica à arte",
             "A roda ficou idêntica à arte do ícone: + em cima "
             + "aumenta o volume ao tocar, − embaixo abaixa, "
             + "voltar/avançar cinza nas laterais, centro branco "
             + "vazio com a linhazinha — sem MENU/VOL escritos. "
             + "A gatinha agora espia por cima do MP3, "
             + "pertinho da bateria, só rostinho e bracinhos. "
             + "O símbolo amarelo de pausa no topo saiu. E o "
             + "ícone novo foi refeito em todos os tamanhos, "
             + "incluindo o redondo. Atualização por cima, sem "
             + "perder plays nem conexão."},
            {"16/12/2026 · v2.16 — ícone nosso, roda igual",
             "Ícone novo e só nosso: a gatinha preta de olhos "
             + "azuis sentada no aparelhinho branco, com a "
             + "estrelinha azul em cima — nada de símbolo "
             + "genérico. E a roda do MP3 ficou igual à do "
             + "ícone: branca, voltar/avançar nas laterais e o "
             + "meio branco vazio, só com o anel cinza fininho. "
             + "Apertar no meio continua play/pausa do mesmo "
             + "jeito; se está tocando ou pausado aparece "
             + "discreto no Now Playing, ao lado da bateria. "
             + "A gatinha também sentou ao lado da roda no "
             + "MP3. Nada mais mexeu no comportamento. "
             + "Atualização por cima, sem perder plays nem "
             + "conexão."},
            {"16/12/2026 · v2.15 — nome novo no backup",
             "Só o nome do arquivo exportado mudou: agora o "
             + "backup sai como UniverseOfNotes-radar.json. "
             + "Arquivos antigos continuam importando do "
             + "mesmo jeito. Nada mais mexeu. Atualização "
             + "por cima, sem perder plays nem conexão."},
            {"16/12/2026 · v2.14 — varredura de bugs do play",
             "Varredura cabulosa no play, do jeito que você pediu. "
             + "O bug de tocar tudo em sequência (Sabrina, depois "
             + "folklore, depois Ado) era comando antigo guardado: "
             + "cada toque ficava tentando por minutos e, quando o "
             + "Spotify acordava, todos disparavam. Agora só o "
             + "último toque vale — tocar em outra música cancela o "
             + "pedido anterior na hora, comando que demora demais "
             + "expira e nunca toca atrasado, e nada fica "
             + "enfileirado. Despertar o Spotify acontece uma vez "
             + "por pedido e o aparelhinho volta para frente "
             + "sozinho, sem te deixar preso lá. E o iconzinho "
             + "flutuante saiu de vez, como você pediu. "
             + "Atualização por cima, sem perder plays nem "
             + "conexão."},
            {"16/12/2026 · v2.13 — play que sai de verdade",
             "Achei o culpado do play que não saía: faltava "
             + "declarar o Spotify para o Android, então ele "
             + "escondia o aplicativo — o \u201cAbrir Spotify\u201d dizia "
             + "que ele não estava instalado (estava!) e o "
             + "despertar falhava em silêncio com ele fechado. "
             + "Agora o aparelhinho enxerga, acorda e abre o "
             + "Spotify de verdade. E quando o Spotify tropeça "
             + "do lado dele (aquele erro 502), o play tenta de "
             + "novo sozinho algumas vezes antes de avisar, com "
             + "mensagem clara em vez de código cru. "
             + "Atualização por cima, sem perder plays nem "
             + "conexão."},
            {"16/12/2026 · v2.12 — Biblioteca do seu jeito",
             "A Biblioteca agora abre em Artistas, depois Álbuns "
             + "e depois Playlists. E dentro de cada um, quem "
             + "você mais ouve e mais toca vem primeiro — pelo "
             + "que o Radar registrou e pelos seus tops do "
             + "Spotify — sem precisar procurar no meio da "
             + "lista. O botão de voltar no topo do Desafio, "
             + "dos Tops e das outras telinhas do Mais ficou "
             + "maior e mais grosso, mais fácil de acertar com "
             + "o dedo. E o MP3 virou tela cheia fixa, sem "
             + "rolar: capa e roda se ajustam para caber tudo "
             + "numa tela só (as outras abas continuam rolando). "
             + "Atualização por cima, sem perder plays "
             + "nem conexão."},
            {"16/12/2026 · v2.11 — capas do Radar + Biblioteca sozinha",
             "O Radar não mostra mais quadrado cinza sem foto: a "
             + "capa agora vem da sessão, de outra play da mesma "
             + "música ou do mesmo álbum, da Biblioteca/tops ou "
             + "de uma busca no Spotify em segundo plano — e, se "
             + "não houver capa de verdade, fica a notinha ♪ "
             + "fosca. O Mais tocado ganhou respiro embaixo para "
             + "não ficar cortado nem atrás do meu iconzinho. E "
             + "atualizar a Biblioteca virou segundo plano de "
             + "verdade: você clica, troca de aba, ela continua "
             + "atualizando e não te joga de volta para cá; "
             + "quando o aplicativo ganha versão nova, ela se "
             + "atualiza sozinha ao abrir, sem você precisar vir "
             + "aqui. Atualização por cima, sem perder plays nem "
             + "conexão."},
            {"16/12/2026 · v2.10 — playlist/artista abrindo + despertar",
             "Abrir playlist e artista voltou a listar as músicas: "
             + "o Spotify mudou as regras para aplicativos pessoais "
             + "e os caminhos antigos respondiam erro 403 — não era "
             + "permissão faltando. A playlist agora usa o caminho "
             + "novo dele e as músicas do artista vêm da busca do "
             + "próprio Spotify. Erro, quando acontece, vem curto e "
             + "sem aquele endereço técnico gigante, com botão "
             + "Reconectar Spotify se precisar. E o despertar ficou "
             + "mais teimoso: com o Spotify fechado, o app acorda "
             + "ele, espera mais tempo ele aparecer como aparelho, "
             + "transfere para este celular e toca — só desiste "
             + "depois de tentar de verdade. Atualização por cima, "
             + "sem perder plays nem conexão."},
            {"16/12/2026 · v2.9 — play neste celular, MP3 sem vazio",
             "Você percebeu que às vezes o play parecia não tocar "
             + "aqui — podia estar tocando na TV/Fire Stick ou no "
             + "PC. Agora todo play (álbum, playlist, artista, "
             + "faixa, prévia e a roda) mira este celular: o app "
             + "acha o smartphone na lista do Spotify, transfere "
             + "para cá antes de tocar se ele estiver inativo e "
             + "manda o comando com o aparelho explícito. Nunca "
             + "toca na TV/PC sem você pedir, e a mensagem diz "
             + "onde está tocando. E os bugs dos prints: o MP3 "
             + "não abre mais vazio sem capa/título — mostra a "
             + "última faixa conhecida com o estado honesto; o "
             + "card da sessão nunca nasce vazio; Grade e "
             + "Detalhes cabem inteiros, sem corte. Atualização "
             + "por cima, sem perder plays nem conexão."},
            {"16/12/2026 · v2.8 — igualzinho aos prints da Muse",
             "Você mandou os prints e o aparelhinho ficou desse "
             + "jeito: a aba Mais virou menu em cards grandes "
             + "(Desafio, Tops, Wrapped, Histórico e "
             + "Atualizações, cada um com sua telinha); a "
             + "Biblioteca ganhou título grande, botão Atualizar "
             + "em pílula, seletor Playlists/Álbuns/Artistas em "
             + "pílula, busca, Grade/Detalhes, Editar capas de "
             + "verdade (capa própria de playlist salva neste "
             + "celular) e grade com ▶ branco na capa e nome "
             + "embaixo; o Radar ficou título com o total de "
             + "plays, Recentes em card com Ver mais, Mais "
             + "tocado em card e o Automático embaixo dizendo se "
             + "está ligado. O MP3 também ficou como no print: "
             + "capa grande em tela cheia sem corte, Now Playing "
             + "no topo, título, artista e ano, progresso, roda "
             + "branca MENU/VOL, links Conferir e Abrir Spotify "
             + "e a sessão embaixo. A barra de baixo ficou maior, com "
             + "Biblioteca cabendo inteira sem vazar, e meu "
             + "iconzinho ganhou respiro para não cobrir nada. "
             + "Atualização por cima, sem perder plays nem "
             + "conexão."},
            {"16/12/2026 · v2.7 — minha fotinha e botões iguais",
             "Meu iconzinho não joga mais para o navegador de "
             + "jeito nenhum: ele abre o aplicativo da Muse "
             + "direto pelo pacote dele, e se não achar, mostra "
             + "uma telinha aqui dentro explicando. E os botões "
             + "da barra (MP3, Radar, Biblioteca e Mais) e das "
             + "categorias ficaram iguaizinhos aos do app da "
             + "Muse: pretos, texto branco centralizado, quem "
             + "não está selecionado com bordinha branca fina e "
             + "o selecionado sem borda. Atualização por cima, "
             + "sem perder plays nem conexão."},
            {"16/12/2026 · v2.6 — abas organizadas e play de álbum",
             "Playlists, Álbuns e Artistas ganharam a Biblioteca só "
             + "para eles; Desafio, Tops, Busca, Wrapped + Histórico "
             + "e Atualizações foram para a aba nova Mais, sem "
             + "apertar nada. O play de álbum foi refeito: álbum "
             + "inteiro vai sem offset (era isso que bugava), faixa "
             + "escolhida vai pela URI dela, a segunda tentativa "
             + "mira o celular explicitamente e o app só diz "
             + "Tocando depois de confirmar — contexto, faixa ou "
             + "álbum da faixa. E meu iconzinho não joga mais para "
             + "o navegador: abre o aplicativo da Muse se ele "
             + "estiver instalado, senão mostra uma telinha aqui "
             + "dentro explicando. Atualização por cima, sem "
             + "perder plays nem conexão."},
            {"16/12/2026 · v2.5 — artistas na Biblioteca",
             "A Biblioteca ganhou Artistas junto de Playlists e "
             + "Álbuns, sem apertar a aba (duas linhas de três). "
             + "São os artistas que você segue, em grade de fotos "
             + "ou detalhes, igual ao resto: toque num artista "
             + "para abrir aqui dentro e ver as músicas populares "
             + "dele, escolher qual tocar, ou use o ▶ para tocar "
             + "o artista direto; segurar a foto (ou o botão "
             + "Spotify) abre lá. O play continua honesto: só diz "
             + "que está tocando depois de confirmar no Spotify. "
             + "Atualize ao vivo uma vez para a lista virar os "
             + "artistas seguidos de verdade. Atualização por "
             + "cima, sem perder plays nem conexão."},
            {"16/12/2026 · v2.4 — abrir playlist e álbum aqui dentro",
             "Playlist e álbum agora abrem dentro do aplicativo: "
             + "toque na capa para ver as músicas e escolher qual "
             + "tocar; o botão ▶ toca a playlist ou o álbum "
             + "inteiro, e segurar a capa abre no Spotify. O "
             + "volume deslizando na roda ficou menos nervoso "
             + "(direita aumenta, esquerda abaixa, um passo a cada "
             + "arrasto maior) e o VOL aparece flutuando sobre a "
             + "tela, sem empurrar o player para baixo. E o play "
             + "ficou honesto: o app só diz que está tocando depois "
             + "de confirmar no Spotify que começou de verdade; se "
             + "não confirmar, ele tenta de novo e avisa, sem "
             + "fingir. Atualização por cima, sem perder plays nem "
             + "conexão."},
            {"16/12/2026 · v2.3 — álbuns e despertar reforçado",
             "A Biblioteca ganhou a categoria Álbuns, organizada em "
             + "duas linhas para não ficar apertada: grade de capas "
             + "ou detalhes, igual às playlists. Tocar num álbum dá "
             + "play direto nele inteiro, do começo, em modo normal "
             + "(sem aleatório) e repetindo o álbum — nunca uma "
             + "música só; nos detalhes tem botão Spotify para abrir "
             + "lá, e na grade é só segurar a capa. E o despertar do "
             + "Spotify ficou mais teimoso: se nenhum aparelho estiver "
             + "ativo, o app acorda ele, procura este celular na lista "
             + "de aparelhos, transfere a reprodução para cá e tenta "
             + "de novo, até duas rodadas, antes de pedir para você "
             + "abrir o Spotify uma vez. Atualização por cima, sem "
             + "perder plays nem conexão."},
            {"16/12/2026 · v2.1 — aparelhinho fosco, do seu jeito",
             "Espelho da versão Muse que você aprovou testando: "
             + "preto fosco no aplicativo inteiro; MP3 com Now "
             + "Playing só no topo (sem barrinha abaixo da capa), "
             + "capa em tela cheia sem corte e em maior qualidade, "
             + "pausa branca desenhada, roda maior e centralizada. "
             + "Volume deslizando o dedo na roda — esquerda para a "
             + "direita aumenta, direita para a esquerda abaixa — "
             + "mexendo no volume do aparelho, sem abinha subindo. "
             + "Radar só com Recentes em cardzinho (3 de cada vez, "
             + "Ver mais/Ver menos passo a passo e Resetar) e Mais "
             + "tocado embaixo. Biblioteca só com playlists criadas "
             + "por você, em grade de capas ou detalhes; Tops com "
             + "ano em listinha vertical e abinhas Músicas, "
             + "Artistas, Playlists e Álbuns. Desafio limpo: "
             + "música do dia toca direto ao clicar, na batalha "
             + "tocar na música ouve antes e votar é o botão "
             + "embaixo; tem botão Limpar o desafio. Ícone da Ahri "
             + "fixo no cantinho abrindo a conversa, telinha "
             + "Ligando MP3 ao abrir e nome grande de música "
             + "sempre completo, palavra inteira descendo de "
             + "linha, sem pontinhos. Atualização por cima, sem "
             + "perder plays nem conexão."},
            {"16/12/2026 · v2.0 — Universe of Notes vira MP3",
             "Remodelagem que você aprovou no mockup: corpo preto, "
             + "barra Now Playing fininha colada no topo com a bateria "
             + "real do celular, capa do álbum em tela cheia, HUD "
             + "pequeno e roda branca de clique — MENU em cima, "
             + "voltar/avançar dos lados, VOL embaixo e play/pausa no "
             + "centro, controlando o Spotify de verdade pelo caminho "
             + "oficial. Se o Spotify estiver dormindo sem aparelho "
             + "ativo, o app tenta acordar ele e mandar de novo uma "
             + "vez; se não acordar, avisa para abrir ele uma vez. "
             + "Enxugamento: só MP3 · Radar · Biblioteca (selecionado "
             + "sem borda, os outros com borda branca fina); Desafio "
             + "mora dentro da Biblioteca em stand by, sem mudar a "
             + "lógica; Comparar anos saiu; Wrapped e Histórico "
             + "viraram uma tela só no MENU da roda; Atualizações "
             + "fica escondidinha lá também. Biblioteca mostra só "
             + "playlists suas (DJ e editoriais do Spotify fora; na "
             + "foto antiga sem dono, atualize ao vivo para o filtro "
             + "exato pelo dono). Radar, etiquetas, batalha/Prévia, "
             + "ícone da gatinha e seus dados continuam. "
             + "Atualização por cima, sem perder plays nem placar."},
            {"16/12/2026 · v1.12 — nome novo: Universe of Notes",
             "O app agora se chama Universe of Notes: é o nome que "
             + "aparece na tela inicial, nas configurações e no topo "
             + "do app. Só o nome mudou — ícone da gatinha, Prévia ▶ "
             + "pelo caminho oficial e todo o resto continuam iguais. "
             + "Atualização por cima, sem perder plays nem placar."},
            {"16/12/2026 · v1.11 — ícone novo da gatinha",
             "O ícone do app agora é a gatinha preta espiando no "
             + "círculo verde que você achou no Pinterest (uso "
             + "pessoal), com fundo preto. Só o ícone mudou: todo o "
             + "resto continua igual à v1.10, incluindo a Prévia ▶ "
             + "pelo caminho oficial. Atualização por cima, sem "
             + "perder plays nem placar."},
            {"16/12/2026 · v1.10 — Prévia ▶ pelo caminho oficial",
             "A Prévia ▶ da batalha não tocava: o comando ia pela "
             + "sessão de mídia do Android e o Spotify simplesmente "
             + "ignorava o pedido de tocar aquela música específica "
             + "(você testou com o Spotify aberto e tocando outra, e "
             + "nada acontecia). Agora a Prévia manda pelo caminho "
             + "oficial, a Web API do Spotify, com uma permissão nova: "
             + "controlar a reprodução. Por isso, depois de instalar "
             + "esta versão, reconecte uma vez aqui em Atualizações > "
             + "Spotify ao vivo (botão Reconectar) e autorize de novo "
             + "— a autorização antiga era só de leitura. Aí a Prévia "
             + "toca a faixa escolhida sem abrir o Spotify e sem "
             + "votar. Se nenhum aparelho estiver ativo no Spotify, "
             + "ela avisa e pede para dar play em qualquer música "
             + "antes. Todo o resto continua igual à v1.9. "
             + "Atualização por cima, sem perder plays nem placar."},
            {"15/12/2026 · v1.9 — etiquetas de contexto organizadas",
             "As etiquetas embaixo de cada play estavam confusas: "
             + "aparecia \"parado\" junto de \"conta\" (parecendo que "
             + "você estava fazendo duas coisas) e \"dormindo\" junto "
             + "de \"parado\". Agora é uma linha só, sempre na mesma "
             + "ordem, dizendo exatamente o que estava acontecendo: "
             + "atividade · saída · lugar · origem do registro. "
             + "Exemplos: \"parado · fone de ouvido · em casa · "
             + "registrado pela conta\" e \"dormindo · alto-falante · "
             + "em casa · registrado pelo celular\". As regras: "
             + "dormindo SUBSTITUI andando/parado (nunca os dois "
             + "juntos — e dormindo continua só com tela apagada + "
             + "madrugada + carregando + tocando, tudo junto); "
             + "andando e parado nunca aparecem juntos; fone de "
             + "ouvido não separa Bluetooth de fio; em casa/fora de "
             + "casa continua pelo nome do Wi-Fi, sem GPS. A origem "
             + "agora diz \"registrado pelo celular\" ou \"registrado "
             + "pela conta\", no fim da linha, porque ela é quem "
             + "anotou a play — não é o que você estava fazendo. "
             + "Plays antigas já gravadas com a combinação confusa "
             + "são corrigidas na exibição (sem apagar nada), e o "
             + "cabeçalho de uma sessão só afirma atividade/saída/"
             + "lugar se todas as plays dela concordarem. Sem dado, "
             + "a etiqueta some em vez de chutar. E a aba Notas "
             + "agora se chama Atualizações (no menu ☰ Mais): é o "
             + "mesmo lugar, com as notas de cada versão, o fundo "
             + "do app e o Spotify ao vivo. Todo o resto "
             + "continua igual à v1.8 (batalha que vota no card, "
             + "Prévia ▶ sem abrir o Spotify, quarto, vinil clássico, "
             + "contador de segundo em segundo, agrupamento, "
             + "recentes 5, wallpaper, radar e mescla). Atualização "
             + "por cima, sem perder plays nem placar."},
            {"15/12/2026 · v1.8 — batalha que vota de verdade",
             "Correção de um bug da Batalha de músicas (aba Desafio): "
             + "tocar numa música abria o Spotify e tocava, mas não "
             + "registrava a vencedora — o toque era consumido pela "
             + "linha da música antes de chegar ao card que votava. "
             + "Agora tocar no card (capa, nome ou qualquer parte) "
             + "vota, guarda o placar aqui no aparelho e já sorteia a "
             + "próxima batalha. Para ouvir antes de decidir, cada "
             + "card ganhou um botão discreto Prévia ▶: ele toca a "
             + "faixa em segundo plano pela sessão de mídia do Spotify "
             + "neste celular, sem abrir o Spotify, sem votar e sem "
             + "avançar a batalha. Se o Spotify não estiver com sessão "
             + "ativa no celular (ou não responder ao comando), a "
             + "prévia avisa e não abre o app — dê play em qualquer "
             + "música nele e tente de novo. Todo o "
             + "resto continua igual à v1.7 (quarto, vinil clássico "
             + "quente de 204dp com capa de 56%, sem subtítulo, "
             + "contador de segundo em segundo, agrupamento por "
             + "origem, recentes 5, wallpaper, radar e mescla). "
             + "Atualização por cima, sem perder plays nem placar."},
            {"14/12/2026 · v1.7 — vinil maior, contador certinho",
             "Os ajustes finais aprovados na versão Muse: o vinil "
             + "clássico quente cresceu um pouquinho (204dp, capa central "
             + "maior, com 56% do diâmetro e sem filtro), o subtítulo "
             + "embaixo do título saiu, e o véu sobre o quarto ficou leve "
             + "na aba Agora e mais fechado nas outras, para ler as "
             + "listas sem esforço. O contador de progresso agora anda "
             + "de segundo em segundo, sem pular número: ele é ancorado "
             + "na posição real da música, congela no ponto exato quando "
             + "você pausa e não acumula deriva. O giro do vinil (12 "
             + "segundos por volta, só tocando) também é ancorado no "
             + "relógio. A semente do histórico da conta (219 plays) "
             + "entra mesclada por cima de novo, sem duplicar nada do "
             + "que este celular já registrou. Atualização por cima, "
             + "sem perder nenhuma play."},
            {"14/12/2026 · v1.6 — quarto + vinil clássico quente",
             "A cara nova aprovada na versão Muse chegou ao celular: fundo "
             + "do quarto com janela de chuva (cama, Switch, teclado, PC e "
             + "a gata dormindo), vinil clássico quente único e menor, "
             + "girando devagar (12 segundos por volta) só quando toca, "
             + "com a capa no centro. Sem botões de modelo e sem controles "
             + "de play/pular. Dá para trocar o fundo por uma foto sua "
             + "aqui em Atualizações e voltar ao quarto quando quiser.\n\n"
             + "O Radar agora agrupa as sessões pela ORIGEM: 💿 álbum (só "
             + "faixas daquele álbum), 🎧 playlist, 🎤 perfil do artista "
             + "(incluindo a lista Popular) e 🎵 avulsas quando não dá "
             + "para saber — sem inventar. Recentes mostra 5, com Ver "
             + "mais/menos. A semente do histórico da conta foi atualizada "
             + "para 219 plays e entra mesclada por cima, sem duplicar "
             + "nada do que este celular já registrou. A Biblioteca é a "
             + "foto de 14/12/2026 atualizada (33 de 83 playlists, agora "
             + "com capas; tops 2016, 2017 e 2021–2026 — 2018–2020 "
             + "continuam fora, sem inventar)."},
            {"14/12/2026 · v1.5 — vinil de chuva",
             "O disco da aba Agora trocou de roupa: dos três modelos, você "
             + "escolheu o translúcido azul-ciano com gotas de chuva e borda "
             + "rosa neon, combinando com a Tóquio chuvosa do fundo. Ele gira "
             + "só quando a música está tocando, congela pausado e a capa do "
             + "álbum continua no rótulo central. Sem controles de play/pular: "
             + "quem toca é o Spotify, aqui é o diário. Atualização por cima, "
             + "sem perder nenhuma play."},
            {"14/12/2026 · v1.4 — lugar e capa preservados",
             "Dois bugs que você encontrou testando: (1) expandir ou fechar "
             + "uma sessão no Radar (e qualquer interação em lista) jogava a "
             + "tela para o topo e você tinha que descer tudo de novo — agora "
             + "cada aba guarda onde você estava, inclusive trocando de aba "
             + "e voltando. (2) A capa do vinil sumia ao sair da aba Agora e "
             + "voltar, só reaparecendo ao pular de música — agora a capa "
             + "fica guardada e volta com você. Atualização por cima, sem "
             + "perder nenhuma play."},
            {"14/12/2026 · v1.3 — histórico mesclado + capas no Radar",
             "O histórico do Radar da versão Muse (celular, PC e TV desde "
             + "13/12) entrou neste APK na primeira abertura, mesclado sem "
             + "duplicar: mesma música e artista em poucos minutos de diferença "
             + "é a mesma reprodução — a play deste celular vence, com o início "
             + "exato e o contexto, e só ganha álbum/capa da outra. Replay fora "
             + "dessa janela conta de novo. Etiquetas: “celular” é o que este "
             + "aparelho registrou; “conta” veio da versão Muse. Para mesclar "
             + "de novo no futuro, use “Importar histórico do Radar (JSON)” na "
             + "aba Radar — reimportar o mesmo arquivo não duplica nada. O Radar "
             + "ganhou capa em miniatura, álbum e horário em cada play, como na "
             + "versão Muse."},
            {"14/12/2026 · v1.2 — diagnóstico + ao vivo",
             "O Radar ganhou um diagnóstico claro (abas Agora e Radar): acesso a "
             + "notificações ligado ou não, última sessão vista e última play "
             + "registrada — para saber se é permissão desligada ou só falta tocar "
             + "uma música depois de ligar. E a Biblioteca pode ficar AO VIVO: "
             + "conectando seu Spotify aqui em Atualizações (login oficial com PKCE, sem "
             + "senha e sem client secret, só o Client ID do seu app no Spotify "
             + "for Developers), playlists/álbuns/artistas/tops atualizam direto "
             + "da conta e o rótulo vira “ao vivo · atualizado às HH:MM”. Também dá "
             + "para importar um snapshot.json atualizado exportado da versão Muse "
             + "pelo botão na Biblioteca, sem reinstalar nada."},
            {"O que o Radar mostra",
             "O Radar mostra o histórico mesclado numa linha de etiquetas "
             + "por play: atividade (dormindo, andando ou parado — uma só; "
             + "dormindo substitui as outras) · saída (fone de ouvido ou "
             + "alto-falante) · lugar (em casa ou fora de casa) · origem do "
             + "registro (\"registrado pelo celular\" para o que este aparelho "
             + "anotou, \"registrado pela conta\" para o que veio da versão "
             + "Muse, incluindo PC e TV da época). Sem dado, a etiqueta é "
             + "omitida. O que tocar no "
             + "PC/TV daqui para frente continua sendo detectado na versão Muse "
             + "e entra aqui numa próxima mescla. O badge ▶ N nos tops conta o "
             + "histórico mesclado, agrupado por origem (álbum, playlist, "
             + "perfil do artista ou avulsas). Na batalha do Desafio, "
             + "aperte Votar nessa ♥ na música vencedora — é só "
             + "votação, sem play. As telas principais ficam limpas "
             + "de propósito: "
             + "explicação mora aqui em Atualizações."},
            {"Ao vivo × foto × arquivo do histórico",
             "São três coisas diferentes: (1) AO VIVO é a Biblioteca/tops buscando "
             + "na sua conta Spotify quando você conecta e atualiza. (2) FOTO é o "
             + "snapshot embutido/importado — seus dados de um dia específico, "
             + "funciona offline e já vem no app. (3) O ARQUIVO do histórico "
             + "estendido (Streaming_History_Audio_*.json) alimenta só o Wrapped/"
             + "Histórico com plays e minutos exatos de todos os anos. Ele NÃO é "
             + "necessário para os tops aparecerem nem para o Radar funcionar."},
            {"14/12/2026 · v1.1 — paridade",
             "O APK ganhou a cara e as abas da versão Muse: fundo Tóquio com chuva "
             + "em tela cheia, Agora com vinil grande e capa no centro, Radar com "
             + "sessões/Ver tudo/filtros/busca/↻, Biblioteca com grade de categorias, "
             + "tops 2016–2026 e De sempre (nunca 2018–2020), Ano a ano, badge ▶ N "
             + "das plays deste celular, busca agrupada, comparar anos, Desafio com "
             + "batalha e música do dia, Wrapped/Histórico com importação do "
             + "histórico estendido. A Biblioteca é uma foto real de 14/12/2026 "
             + "embutida no app (33 de 83 playlists) — não sincroniza sozinha; a "
             + "biblioteca ao vivo continua na versão Muse. NOVO: a v1.1 pede "
             + "permissão de INTERNET só para baixar as capas do CDN do Spotify "
             + "com cache local; nenhum dado seu sai do aparelho. A v1.0 não tinha "
             + "internet. Atualização por cima da v1.0, sem perder o radar local."},
            {"14/12/2026 · v1.0 — radar local",
             "Primeira versão instalada: escuta a sessão de mídia do Spotify neste "
             + "celular e registra cada play no início, offline e com o app fechado. "
             + "Contexto: fone × alto-falante; dormindo só com tela apagada + "
             + "madrugada + carregando + tocando; andando × parado; em casa × fora "
             + "pelo nome do Wi-Fi, sem GPS. Pausa não conta, replay conta."},
            {"Instalação e Play Protect",
             "O Play Protect pode bloquear a instalação porque o app pede acesso a "
             + "notificações (dado sensível para o Android). É essa permissão que "
             + "permite enxergar a música tocando. Para instalar: Play Store > foto "
             + "de perfil > Play Protect > engrenagem > desligar a verificação, "
             + "instalar, e religar a verificação depois."},
            {"Limites honestos",
             "Este APK registra sozinho só o que toca neste celular; PC e TV "
             + "continuam detectados na versão Muse. Não há sincronização "
             + "automática entre os dois: a fusão é pela mescla do histórico "
             + "(semente embutida ou importação JSON no Radar), usando a impressão "
             + "digital de cada play para não duplicar. Contagens exatas de plays/minutos só com o "
             + "histórico estendido importado."},
        };
        for (String[] n : atualizacoes) conteudo.addView(cartaoTexto(n[0], n[1]));
    }

    /**
     * Atualização do aplicativo via GitHub (v2.19, padrão Piano):
     * botão manual aqui + prompt automático ao abrir. O repo
     * lucasluankm/universe-of-notes ainda não existe — enquanto
     * isso, o automático fica em silêncio e o manual diz a
     * verdade, sem crash. Nada é publicado pelo app.
     */
    private View secaoAtualizacaoApp() {
        LinearLayout c = cartao();
        c.addView(texto("⬇ Atualização do aplicativo", 15, CIANO, true));
        c.addView(texto("Você está na v"
                + AtualizadorGithub.versaoInstalada(this)
                + ". Quando houver uma versão nova publicada no "
                + "GitHub (lucasluankm/universe-of-notes), o app "
                + "avisa ao abrir e baixa o APK da release para o "
                + "instalador do sistema — por cima, sem perder "
                + "plays nem conexão.", 13, TEXTO, false));
        final TextView status = texto(statusAtualizacaoApp,
                13, SUAVE, false);
        if (!statusAtualizacaoApp.isEmpty()) c.addView(status);
        Button buscar = botao("Buscar atualizações");
        buscar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                statusAtualizacaoApp = "Buscando…";
                status.setText(statusAtualizacaoApp);
                verificarAtualizacaoApp(true);
            }
        });
        c.addView(buscar);
        return c;
    }

    private void verificarAtualizacaoApp(final boolean manual) {
        AtualizadorGithub.verificar(this,
                new AtualizadorGithub.Ouvinte() {
            @Override public void resultado(String status, String tag,
                                            String url, int percent) {
                if (isFinishing()) return;
                if ("disponivel".equals(status)) {
                    if (!manual && promptAtualizacaoMostrado) return;
                    promptAtualizacaoMostrado = true;
                    statusAtualizacaoApp = "Nova versão " + tag
                            + " disponível.";
                    oferecerAtualizacao(tag, url);
                } else if (!manual) {
                    // Automático: sem release/repo/rede, silêncio.
                    return;
                } else if ("nao_publicado".equals(status)) {
                    statusAtualizacaoApp = "Ainda não publicado no "
                            + "GitHub: o repositório "
                            + "lucasluankm/universe-of-notes ainda não "
                            + "existe ou não tem releases. Você segue "
                            + "na v" + AtualizadorGithub
                                    .versaoInstalada(MainActivity.this)
                            + ", instalada do jeito de sempre.";
                    Toast.makeText(MainActivity.this,
                            "Ainda não publicado no GitHub.",
                            Toast.LENGTH_LONG).show();
                    if ("mais".equals(aba)
                            && "atualizacoes".equals(maisCat))
                        mostrarAba("mais");
                } else if ("atual".equals(status)) {
                    statusAtualizacaoApp = "Você já está na versão "
                            + "mais nova (v" + AtualizadorGithub
                                    .versaoInstalada(MainActivity.this)
                            + ").";
                    if ("mais".equals(aba)
                            && "atualizacoes".equals(maisCat))
                        mostrarAba("mais");
                } else if ("sem_apk".equals(status)) {
                    statusAtualizacaoApp = "Há uma release " + tag
                            + ", mas sem APK anexado nela.";
                    if ("mais".equals(aba)
                            && "atualizacoes".equals(maisCat))
                        mostrarAba("mais");
                } else {
                    statusAtualizacaoApp = "Não consegui verificar "
                            + "agora (rede?). Tente de novo daqui a "
                            + "pouco.";
                    if ("mais".equals(aba)
                            && "atualizacoes".equals(maisCat))
                        mostrarAba("mais");
                }
            }
        });
    }

    private void oferecerAtualizacao(final String tag,
                                     final String url) {
        new AlertDialog.Builder(this)
            .setTitle("Nova versão " + tag)
            .setMessage("Saiu uma versão nova do Universe of Notes "
                    + "no GitHub. Baixar e atualizar por cima, sem "
                    + "perder plays nem conexão?")
            .setPositiveButton("Baixar e atualizar",
                new DialogInterface.OnClickListener() {
                    @Override public void onClick(
                            DialogInterface d, int i) {
                        baixarAtualizacao(tag, url);
                    }
                })
            .setNegativeButton("Depois", null)
            .show();
    }

    private void baixarAtualizacao(final String tag, final String url) {
        if (!AtualizadorGithub.podeInstalar(this)) {
            // REQUEST_INSTALL_PACKAGES: só para o instalador do
            // sistema abrir o APK baixado da release; quem decide
            // é Lucas, na tela do Android.
            new AlertDialog.Builder(this)
                .setTitle("Permitir instalar a atualização")
                .setMessage("Para atualizar pelo próprio app, o "
                        + "Android pede uma permissão: permitir que "
                        + "o Universe of Notes instale aplicativos. "
                        + "É só para abrir o instalador com o APK "
                        + "baixado do GitHub — você confirma a "
                        + "instalação na tela do sistema. Depois de "
                        + "permitir, toque em Buscar atualizações "
                        + "de novo.")
                .setPositiveButton("Abrir configurações",
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(
                                DialogInterface d, int i) {
                            try {
                                startActivity(new Intent(
                                    Settings
                                        .ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:"
                                            + getPackageName())));
                            } catch (Exception ignored) {
                                Toast.makeText(MainActivity.this,
                                        "Não achei essa tela neste "
                                                + "aparelho.",
                                        Toast.LENGTH_LONG).show();
                            }
                        }
                    })
                .setNegativeButton("Depois", null)
                .show();
            return;
        }
        textoDownload = texto("Baixando a atualização " + tag + "… 0%",
                14, TEXTO, false);
        dialogoDownload = new AlertDialog.Builder(this)
            .setTitle("Atualizando")
            .setView(textoDownload)
            .setCancelable(false)
            .show();
        AtualizadorGithub.baixarEInstalar(this, url,
                new AtualizadorGithub.Ouvinte() {
            @Override public void resultado(String status, String t,
                                            String u, int percent) {
                if ("progresso".equals(status)) {
                    if (textoDownload != null)
                        textoDownload.setText("Baixando a atualização "
                                + tag + "… " + percent + "%");
                    return;
                }
                if (dialogoDownload != null) {
                    dialogoDownload.dismiss();
                    dialogoDownload = null;
                }
                if ("instalando".equals(status)) {
                    Toast.makeText(MainActivity.this,
                            "Download pronto: confirme no instalador.",
                            Toast.LENGTH_LONG).show();
                } else if ("permissao".equals(status)) {
                    baixarAtualizacao(tag, url);
                } else {
                    Toast.makeText(MainActivity.this,
                            "Não consegui baixar a atualização. "
                                    + "Tente de novo daqui a pouco.",
                            Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    /** Nome/trecho do Wi-Fi de casa (etiqueta em casa × fora, sem GPS). */
    private View secaoWifiCasa() {
        LinearLayout c = cartao();
        c.addView(texto("🏠 Wi-Fi de casa (opcional)", 15, CIANO, true));
        c.addView(texto("Escreva um trecho do nome do Wi-Fi da sua casa "
                + "para o Radar marcar \"em casa\"; outro Wi-Fi vira "
                + "\"fora de casa\" e dados móveis também. Vazio = "
                + "não marcar lugar no Wi-Fi. Fica só neste aparelho.",
                13, TEXTO, false));
        final EditText campo = new EditText(this);
        campo.setHint("Ex.: nome da sua rede");
        campo.setText(getSharedPreferences("radar", MODE_PRIVATE)
                .getString("wifi_casa", ""));
        campo.setTextColor(TEXTO); campo.setHintTextColor(SUAVE);
        campo.setSingleLine(true);
        c.addView(campo);
        Button salvar = chip("Salvar Wi-Fi de casa", false);
        salvar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                getSharedPreferences("radar", MODE_PRIVATE).edit()
                        .putString("wifi_casa",
                                campo.getText().toString().trim())
                        .apply();
                Toast.makeText(MainActivity.this,
                        "Wi-Fi de casa salvo neste aparelho.",
                        Toast.LENGTH_SHORT).show();
            }
        });
        c.addView(salvar);
        return c;
    }

    /**
     * Configuração do "ao vivo": Client ID do app que Lucas cria no
     * Spotify for Developers + botão de conectar (OAuth PKCE, sem senha
     * e sem client secret — nunca pedimos nenhum dos dois).
     */
    private View secaoAoVivo() {
        LinearLayout c = cartao();
        c.addView(texto("🟢 Spotify ao vivo (opcional)", 15, CIANO, true));
        c.addView(texto("Sem isto, o Radar já registra o celular e o Wrapped "
                + "usa o histórico importado. Com isto, a Biblioteca "
                + "atualiza direto da sua conta (playlists, álbuns, artistas e tops). "
                + "É só leitura: este app não toca, não pula e não "
                + "controla o Spotify (v2.18).",
                13, TEXTO, false));
        c.addView(texto("Passo a passo (uma vez só):\n"
                + "1. No navegador, entre em developer.spotify.com/dashboard "
                + "com sua conta Spotify.\n"
                + "2. Create app: nome qualquer (ex.: Universe of Notes), "
                + "descrição qualquer.\n"
                + "3. Em Redirect URI, cole exatamente:\n"
                + Pkce.REDIRECT_URI + "\n"
                + "4. Marque Web API, salve e copie o Client ID do app.\n"
                + "5. Cole o Client ID aqui embaixo e toque em Conectar. "
                + "O login é na página do Spotify; sua senha nunca passa por este app, "
                + "e o Client Secret NÃO é necessário — não cole ele aqui.",
                13, SUAVE, false));
        final EditText campoId = new EditText(this);
        campoId.setHint("Cole aqui o Client ID");
        campoId.setText(SpotifyLive.clientId(this));
        campoId.setTextColor(TEXTO); campoId.setHintTextColor(SUAVE);
        campoId.setSingleLine(true);
        c.addView(campoId);
        boolean conectado = SpotifyLive.conectado(this);
        c.addView(texto(conectado
                ? "✅ Conectado ao Spotify neste aparelho."
                : "Ainda não conectado.", 13, conectado ? CIANO : SUAVE, false));
        Button conectar = botao(conectado
                ? "↻ Atualizar biblioteca ao vivo" : "Conectar ao Spotify");
        conectar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SpotifyLive.salvarClientId(MainActivity.this,
                        campoId.getText().toString());
                if (SpotifyLive.conectado(MainActivity.this)) {
                    atualizarAoVivo();
                    return;
                }
                if (SpotifyLive.clientId(MainActivity.this).isEmpty()) {
                    Toast.makeText(MainActivity.this,
                            "Cole o Client ID primeiro (passo 5).",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                String url = SpotifyLive.prepararLogin(MainActivity.this);
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            }
        });
        c.addView(conectar);
        if (conectado) {
            Button reconectar = chip("Reconectar Spotify", false);
            reconectar.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SpotifyLive.salvarClientId(MainActivity.this,
                            campoId.getText().toString());
                    if (SpotifyLive.clientId(MainActivity.this).isEmpty()) {
                        Toast.makeText(MainActivity.this,
                                "Cole o Client ID primeiro (passo 5).",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    String url = SpotifyLive.prepararLogin(MainActivity.this);
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                }
            });
            c.addView(reconectar);
            Button sair = chip("Desconectar (apaga os tokens deste aparelho)", false);
            sair.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SpotifyLive.desconectar(MainActivity.this);
                    Toast.makeText(MainActivity.this, "Desconectado.",
                            Toast.LENGTH_SHORT).show();
                    mostrarAba("notas");
                }
            });
            c.addView(sair);
        }
        return c;
    }

    // ------------------------------------------------------------ compartilhar/exportar
    private void compartilharCard(AgrupamentoRadar.Sessao s) {
        try {
            Bitmap bmp = Bitmap.createBitmap(900, 1100, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            cv.drawColor(Color.rgb(13, 10, 38));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(ROSA); p.setTextSize(44); p.setTypeface(Typeface.DEFAULT_BOLD);
            cv.drawText("Universe of Notes", 60, 100, p);
            p.setColor(CIANO); p.setTextSize(34);
            List<PlayDb.Play> plays = playsDaSessao(s);
            String titulo = s.titulo;
            cv.drawText(titulo, 60, 240, p);
            p.setColor(TEXTO); p.setTextSize(30); p.setTypeface(Typeface.DEFAULT);
            cv.drawText(s.rotuloTipo() + " · " + plays.size()
                    + " plays · " + hora(s.inicio())
                    + " → " + hora(s.fim()), 60, 295, p);
            int y = 370;
            for (PlayDb.Play play : plays) {
                if (y > 1020) break;
                String linha = hora(play.inicioMs) + "  " + play.musica;
                if (linha.length() > 42) linha = linha.substring(0, 42) + "…";
                cv.drawText(linha, 60, y, p); y += 46;
            }
            File dir = new File(getCacheDir(), "compartilhar"); dir.mkdirs();
            File f = new File(dir, "sessao.png");
            FileOutputStream out = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out); out.close();
            Uri uri = Uri.parse("content://com.lucas.whatwasplaying.share/sessao.png");
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/png");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Compartilhar card da sessão"));
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui gerar o card.", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportar() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "UniverseOfNotes-radar.json");
        startActivityForResult(i, PEDIDO_EXPORTAR);
    }

    @Override protected void onActivityResult(int pedido, int resultado, Intent dados) {
        super.onActivityResult(pedido, resultado, dados);
        if (resultado != RESULT_OK || dados == null) return;
        if (pedido == PEDIDO_EXPORTAR && dados.getData() != null) {
            try {
                OutputStream out = getContentResolver().openOutputStream(dados.getData());
                out.write(db.exportarJson().getBytes(StandardCharsets.UTF_8));
                out.close();
                Toast.makeText(this, "Backup exportado.", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Falha ao exportar.", Toast.LENGTH_SHORT).show();
            }
        } else if (pedido == PEDIDO_SNAPSHOT && dados.getData() != null) {
            final Uri uri = dados.getData();
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        InputStream in = getContentResolver().openInputStream(uri);
                        BufferedReader br = new BufferedReader(
                                new InputStreamReader(in, StandardCharsets.UTF_8));
                        StringBuilder sb = new StringBuilder(); String linha;
                        while ((linha = br.readLine()) != null) sb.append(linha);
                        br.close();
                        JSONObject raiz = new JSONObject(sb.toString());
                        if (!raiz.has("snapshot_origem")) {
                            raiz.put("snapshot_origem", "importado");
                        }
                        if (!raiz.has("snapshot_atualizado_ms")) {
                            raiz.put("snapshot_atualizado_ms",
                                    System.currentTimeMillis());
                        }
                        final Snapshot novo = Snapshot.salvarAtualizado(
                                MainActivity.this, raiz.toString());
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                snap = novo;
                                Toast.makeText(MainActivity.this,
                                        "Snapshot importado: " + novo.playlists.size()
                                                + " playlists, tops atualizados.",
                                        Toast.LENGTH_LONG).show();
                                mostrarAba("biblioteca");
                            }
                        });
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                Toast.makeText(MainActivity.this,
                                        "Não importou: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            }).start();
        } else if (pedido == PEDIDO_MESCLA && dados.getData() != null) {
            final Uri uri = dados.getData();
            Toast.makeText(this, "Mesclando histórico…", Toast.LENGTH_SHORT).show();
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        InputStream in = getContentResolver().openInputStream(uri);
                        BufferedReader br = new BufferedReader(
                                new InputStreamReader(in, StandardCharsets.UTF_8));
                        StringBuilder sb = new StringBuilder(); String linha;
                        while ((linha = br.readLine()) != null) sb.append(linha);
                        br.close();
                        final PlayDb.MesclaResultado r =
                                db.importarMescla(lerPlaysRadar(sb.toString()));
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                Toast.makeText(MainActivity.this,
                                        r.inseridas + " plays novas, "
                                        + r.duplicatas + " já existiam (sem duplicar).",
                                        Toast.LENGTH_LONG).show();
                                mostrarAba("radar");
                            }
                        });
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                Toast.makeText(MainActivity.this,
                                        "Não mesclou: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            }).start();
        } else if (pedido == PEDIDO_CAPA && dados.getData() != null
                && capaEditandoItem != null) {
            final Uri uri = dados.getData();
            final Snapshot.Item item = capaEditandoItem;
            capaEditandoItem = null;
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        InputStream in = getContentResolver()
                                .openInputStream(uri);
                        Bitmap original = BitmapFactory.decodeStream(in);
                        in.close();
                        if (original == null)
                            throw new Exception("imagem ilegível");
                        int maior = Math.max(original.getWidth(),
                                original.getHeight());
                        Bitmap reduzida = original;
                        if (maior > 1000) {
                            float f = 1000f / maior;
                            reduzida = Bitmap.createScaledBitmap(original,
                                    Math.round(original.getWidth() * f),
                                    Math.round(original.getHeight() * f),
                                    true);
                        }
                        File dir = new File(getFilesDir(),
                                "capas-proprias");
                        dir.mkdirs();
                        File destino = new File(dir, Integer.toHexString(
                                chaveCapa(item).hashCode()) + ".jpg");
                        FileOutputStream out =
                                new FileOutputStream(destino);
                        reduzida.compress(Bitmap.CompressFormat.JPEG,
                                90, out);
                        out.close();
                        getSharedPreferences("capas_proprias",
                                MODE_PRIVATE).edit()
                                .putString(chaveCapa(item),
                                        destino.getAbsolutePath())
                                .apply();
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                Toast.makeText(MainActivity.this,
                                        "Capa de " + item.titulo
                                                + " atualizada.",
                                        Toast.LENGTH_SHORT).show();
                                mostrarAba("biblioteca");
                            }
                        });
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                Toast.makeText(MainActivity.this,
                                        "Não consegui usar essa imagem: "
                                                + e.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            }).start();
        } else if (pedido == PEDIDO_IMPORTAR) {
            final List<Uri> uris = new ArrayList<>();
            if (dados.getClipData() != null) {
                for (int i = 0; i < dados.getClipData().getItemCount(); i++)
                    uris.add(dados.getClipData().getItemAt(i).getUri());
            } else if (dados.getData() != null) uris.add(dados.getData());
            Toast.makeText(this, "Importando em segundo plano…",
                    Toast.LENGTH_SHORT).show();
            new Thread(new Runnable() {
                @Override public void run() {
                    final ResultadoImportacao soma =
                            new ResultadoImportacao();
                    int falhas = 0;
                    String primeiroErro = "";
                    for (Uri u : uris) {
                        ResultadoImportacao r = importarArquivo(u);
                        if (!r.erro.isEmpty()) {
                            falhas++;
                            if (primeiroErro.isEmpty())
                                primeiroErro = r.erro;
                            continue;
                        }
                        soma.novas += r.novas;
                        soma.jaExistiam += r.jaExistiam;
                        soma.duplicadasNoArquivo += r.duplicadasNoArquivo;
                        soma.ignoradas += r.ignoradas;
                    }
                    final int totalAparelho = db.historicoTotal();
                    final int falhasFinal = falhas;
                    final String erroFinal = primeiroErro;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            wrappedCache = null;
                            wrappedCacheChave = "";
                            String mensagem;
                            if (falhasFinal > 0 && soma.novas == 0
                                    && soma.jaExistiam == 0) {
                                mensagem = "Não importou: " + erroFinal
                                        + ". Confira se é o arquivo "
                                        + "Streaming_History_Audio_*.json "
                                        + "do histórico estendido.";
                            } else {
                                mensagem = numeroBr(soma.novas)
                                        + " reproduções novas importadas";
                                if (soma.jaExistiam > 0)
                                    mensagem += " · "
                                            + numeroBr(soma.jaExistiam)
                                            + " já existiam (sem duplicar)";
                                if (soma.duplicadasNoArquivo > 0)
                                    mensagem += " · "
                                            + soma.duplicadasNoArquivo
                                            + " duplicadas no arquivo";
                                if (soma.ignoradas > 0)
                                    mensagem += " · " + soma.ignoradas
                                            + " sem faixa ignoradas";
                                if (falhasFinal > 0)
                                    mensagem += " · " + falhasFinal
                                            + " arquivo(s) falharam: "
                                            + erroFinal;
                                mensagem += ".\nTotal neste celular: "
                                        + numeroBr(totalAparelho)
                                        + " reproduções.";
                            }
                            new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Histórico importado")
                                .setMessage(mensagem)
                                .setPositiveButton("Ver o Wrapped",
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(
                                                DialogInterface d, int i) {
                                            maisCat = "wrapped";
                                            mostrarAba("mais");
                                        }
                                    })
                                .setNegativeButton("Fechar", null)
                                .show();
                            mostrarAba("historico");
                        }
                    });
                }
            }).start();
        }
    }


    // ----- visual espelhado da Muse (v2.8) -----
    private interface AoEscolher { void escolher(String valor); }

    private TextView tituloTela(String titulo) {
        TextView t = texto(titulo, telaEstreita() ? 28 : 32, TEXTO, true);
        t.setPadding(0, dp(8), 0, dp(2));
        return t;
    }

    private TextView rotuloSecao(String rotulo) {
        TextView t = texto(rotulo, 13, SUAVE, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(18), 0, dp(8));
        return t;
    }

    /** Card preto grande de borda fina, igual aos prints. */
    private LinearLayout cartaoMuse() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(Color.rgb(8, 8, 8));
        fundo.setCornerRadius(dp(18));
        fundo.setStroke(Math.max(1, dp(1)), Color.rgb(52, 52, 52));
        c.setBackground(fundo);
        c.setPadding(dp(telaEstreita() ? 12 : 16), dp(14), dp(telaEstreita() ? 12 : 16), dp(14));
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        return c;
    }

    /** Botão em pílula: ativo branco/preto, senão contorno. */
    private Button pilula(String rotulo, boolean ativo, int tamanho) {
        Button b = new Button(this);
        b.setText(rotulo);
        b.setTextSize(tamanho);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setEllipsize(null);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setPadding(dp(8), 0, dp(8), 0);
        // Texto sempre inteiro (v2.9): encolhe a fonte se faltar
        // largura, nunca corta nem vira reticências.
        try {
            b.setAutoSizeTextTypeUniformWithConfiguration(
                    10, tamanho, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
        } catch (Exception ignored) { }
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setMinHeight(0); b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setTextColor(ativo ? Color.BLACK : Color.WHITE);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(ativo ? Color.WHITE : Color.rgb(8, 8, 8));
        fundo.setCornerRadius(dp(999));
        if (!ativo) fundo.setStroke(Math.max(1, dp(1)),
                Color.rgb(110, 110, 110));
        b.setBackground(fundo);
        return b;
    }

    /** Seletor em pílula com o ativo branco, igual ao print. */
    private View seletorPilula(String[][] opcoes, String atual,
                               final AoEscolher aoEscolher) {
        return seletorPilula(opcoes, atual, aoEscolher, 15);
    }
    private View seletorPilula(String[][] opcoes, String atual,
                               final AoEscolher aoEscolher,
                               int tamanho) {
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.HORIZONTAL);
        caixa.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(Color.rgb(8, 8, 8));
        fundo.setCornerRadius(dp(999));
        fundo.setStroke(Math.max(1, dp(1)), Color.rgb(70, 70, 70));
        caixa.setBackground(fundo);
        caixa.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (String[] op : opcoes) {
            final String valor = op[1];
            Button b = pilula(op[0], valor.equals(atual), tamanho);
            if (!valor.equals(atual)) {
                GradientDrawable semBorda = new GradientDrawable();
                semBorda.setColor(Color.TRANSPARENT);
                semBorda.setCornerRadius(dp(999));
                b.setBackground(semBorda);
            }
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    aoEscolher.escolher(valor);
                }
            });
            caixa.addView(b, new LinearLayout.LayoutParams(0, dp(46), 1f));
        }
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6));
        caixa.setLayoutParams(lp);
        return caixa;
    }

    /** Busca discreta com linha embaixo, igual ao print. */
    private EditText campoBusca(String dica, String valor) {
        EditText campo = new EditText(this);
        campo.setHint(dica);
        campo.setText(valor);
        campo.setSelection(campo.getText().length());
        campo.setTextColor(TEXTO);
        campo.setHintTextColor(SUAVE);
        campo.setTextSize(16);
        campo.setSingleLine(true);
        campo.setBackgroundColor(Color.TRANSPARENT);
        campo.setPadding(0, dp(14), 0, dp(12));
        return campo;
    }

    // ------------------------------------------------------------ utilidades
    private boolean acessoNotificacoesLigado() {
        String habilitados = Settings.Secure.getString(getContentResolver(),
                "enabled_notification_listeners");
        return habilitados != null && habilitados.contains(getPackageName());
    }
    private void pedirPermissoesOpcionais() {
        List<String> pedir = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED)
                pedir.add(Manifest.permission.POST_NOTIFICATIONS);
            if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)
                    != PackageManager.PERMISSION_GRANTED)
                pedir.add(Manifest.permission.ACTIVITY_RECOGNITION);
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED)
            pedir.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (!pedir.isEmpty())
            requestPermissions(pedir.toArray(new String[0]), 1);
    }
    /** Largura útil em dp (v2.24 responsivo). */
    private int larguraDp() {
        return getResources().getConfiguration().screenWidthDp;
    }
    private boolean telaEstreita() { return larguraDp() < 370; }
    private int margemTelaDp() { return telaEstreita() ? 12 : 16; }
    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
    private TextView texto(String t, int tamanho, int cor, boolean negrito) {
        TextView tv = new TextView(this);
        tv.setText(t);
        // Tela estreita: fonte um tico menor nos textos grandes.
        int tam = tamanho;
        if (telaEstreita() && tam >= 20) tam -= 2;
        else if (telaEstreita() && tam >= 15) tam -= 1;
        tv.setTextSize(tam); tv.setTextColor(cor);
        if (negrito) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(3), 0, dp(3));
        // Palavra inteira descendo de linha, sem pontinhos (v2.1).
        tv.setEllipsize(null);
        tv.setSingleLine(false);
        tv.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        tv.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return tv;
    }
    private Button botao(String rotulo) {
        Button b = new Button(this);
        b.setText(rotulo); b.setTextColor(Color.BLACK); b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(Color.WHITE); fundo.setCornerRadius(dp(12));
        b.setBackground(fundo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(lp);
        return b;
    }
    private Button chip(String rotulo, boolean ativo) {
        Button b = new Button(this);
        b.setText(rotulo); b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setSingleLine(false); b.setEllipsize(null);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setPadding(dp(10), dp(7), dp(10), dp(7));
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setMinHeight(0); b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setTextColor(Color.WHITE);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(FUNDO);
        fundo.setCornerRadius(dp(10));
        if (!ativo) fundo.setStroke(bordaFinaPx(), Color.WHITE);
        b.setBackground(fundo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(lp);
        return b;
    }
    private LinearLayout cartao() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(CARTAO); fundo.setCornerRadius(dp(12));
        fundo.setStroke(1, CARTAO_BORDA);
        c.setBackground(fundo);
        c.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        c.setLayoutParams(lp);
        return c;
    }
    private View cartaoTexto(String titulo, String corpo) {
        LinearLayout c = cartao();
        c.addView(texto(titulo, 15, CIANO, true));
        c.addView(texto(corpo, 13, TEXTO, false));
        return c;
    }
    private View espaco() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(14)));
        return v;
    }
    private String ou(String s, String padrao) { return s == null ? padrao : s; }
    private String hora(long ms) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(new Date(ms));
    }
    private String mmss(long ms) {
        long seg = Math.max(0, ms / 1000);
        return (seg / 60) + ":" + String.format(Locale.US, "%02d", seg % 60);
    }
    private String duracaoTexto(long ms) {
        long min = ms / 60000;
        return min >= 60 ? (min / 60) + "h" + String.format(Locale.US, "%02d", min % 60)
                : min + " min";
    }
    private String dataBr(String iso) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso);
            return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(d);
        } catch (Exception e) { return iso; }
    }
}
