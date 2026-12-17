package com.lucas.whatwasplaying;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O coração do Radar local.
 *
 * Por que um NotificationListenerService? Porque é a porta oficial do
 * Android para um app enxergar as sessões de mídia de OUTROS apps
 * (MediaSessionManager.getActiveSessions exige esse acesso). Lucas liga
 * uma vez em Configurações > Acesso a notificações, e a partir daí este
 * serviço recebe cada troca de música do Spotify no celular — mesmo
 * offline, mesmo com o app fechado, sem login e sem Spotify for Developers.
 *
 * Limite honesto: só enxerga o que toca NESTE celular. PC e TV continuam
 * sendo registrados pela versão Muse (conferência de 2 em 2 minutos).
 */
public class RadarListenerService extends NotificationListenerService {

    private static final String[] PACOTES_SPOTIFY = {
            "com.spotify.music", "com.spotify.lite"
    };

    private PlayDb db;
    private DedupEngine dedup;
    private MediaSessionManager sessoes;
    private final Map<String, MediaController.Callback> callbacks = new HashMap<>();
    private long ultimoPassoMs = 0;
    private SensorManager sensores;
    private SensorEventListener ouvintePassos;

    @Override
    public void onCreate() {
        super.onCreate();
        db = new PlayDb(this);
        dedup = new DedupEngine();
        restaurarEstado();
        sessoes = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
        ligarSensorDePassos();
        ResumoNoiteReceiver.agendar(this);
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        diag("conectado_ms", System.currentTimeMillis());
        observarSessoes();
    }

    @Override
    public void onListenerDisconnected() {
        diag("desconectado_ms", System.currentTimeMillis());
        super.onListenerDisconnected();
    }

    /**
     * Diagnóstico amigável: o serviço anota o que viu (conexão, última
     * sessão, última play) para a aba Agora/Radar explicar em português
     * se está tudo ligado ou se só falta tocar uma música. Sem isso, um
     * Radar vazio parece bug quando é só permissão desligada.
     */
    private void diag(String chave, long valor) {
        getSharedPreferences("diag", MODE_PRIVATE).edit()
                .putLong(chave, valor).apply();
    }
    private void diagTexto(String chave, String valor) {
        getSharedPreferences("diag", MODE_PRIVATE).edit()
                .putString(chave, valor).apply();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        // A notificação do Spotify muda a cada música: bom gatilho para
        // (re)observar as sessões ativas.
        if (ehSpotify(sbn.getPackageName())) observarSessoes();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (ehSpotify(sbn.getPackageName())) observarSessoes();
    }

    private boolean ehSpotify(String pacote) {
        for (String p : PACOTES_SPOTIFY) if (p.equals(pacote)) return true;
        return false;
    }

    /** Registra callbacks nas sessões de mídia ativas do Spotify. */
    private synchronized void observarSessoes() {
        if (sessoes == null) return;
        List<MediaController> ativas;
        try {
            ativas = sessoes.getActiveSessions(
                    new ComponentName(this, RadarListenerService.class));
        } catch (SecurityException e) {
            diagTexto("ultimo_erro",
                    "sem acesso a notificações (" + e.getClass().getSimpleName() + ")");
            return; // acesso a notificações ainda não concedido
        }
        int doSpotify = 0;
        for (MediaController mc : ativas) if (ehSpotify(mc.getPackageName())) doSpotify++;
        diag("sessoes_spotify", doSpotify);
        diag("ultima_observacao_ms", System.currentTimeMillis());
        for (final MediaController mc : ativas) {
            if (!ehSpotify(mc.getPackageName())) continue;
            String token = String.valueOf(mc.getSessionToken().hashCode());
            if (!callbacks.containsKey(token)) {
                MediaController.Callback cb = new MediaController.Callback() {
                    @Override
                    public void onMetadataChanged(MediaMetadata metadata) {
                        processar(mc);
                    }

                    @Override
                    public void onPlaybackStateChanged(PlaybackState state) {
                        processar(mc);
                    }
                };
                callbacks.put(token, cb);
                mc.registerCallback(cb);
            }
            processar(mc); // estado atual, caso já esteja tocando
        }
    }

    /** Transforma o estado da sessão num evento e, se for play nova, grava. */
    private synchronized void processar(MediaController mc) {
        MediaMetadata meta = mc.getMetadata();
        PlaybackState estado = mc.getPlaybackState();
        if (meta == null || estado == null) return;

        String musica = meta.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artista = meta.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (artista == null) artista = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        String album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM);
        long duracao = meta.getLong(MediaMetadata.METADATA_KEY_DURATION);

        boolean tocando = estado.getState() == PlaybackState.STATE_PLAYING;
        diag("ultima_sessao_ms", System.currentTimeMillis());
        diagTexto("ultima_sessao", (musica == null ? "—" : musica)
                + (artista == null || artista.isEmpty() ? "" : " — " + artista)
                + (tocando ? " (tocando)" : " (pausado)"));
        long posicao = estado.getPosition();
        if (tocando && estado.getLastPositionUpdateTime() > 0) {
            // A posição reportada é de quando o estado mudou; extrapola.
            long decorrido = SystemClock.elapsedRealtime()
                    - estado.getLastPositionUpdateTime();
            if (decorrido > 0) {
                posicao += (long) (decorrido * estado.getPlaybackSpeed());
            }
        }

        DedupEngine.Evento evento = new DedupEngine.Evento(
                musica, artista, tocando, Math.max(0, posicao), duracao,
                System.currentTimeMillis());

        if (dedup.ehPlayNova(evento)) {
            long inicio = dedup.inicioEstimadoMs(evento);
            Contexto ctx = Contexto.capturar(this, tocando, ultimoPassoMs);
            PlayDb.Play play = new PlayDb.Play();
            play.musica = musica;
            play.artista = artista;
            play.album = album;
            play.inicioMs = inicio;
            play.duracaoMs = duracao;
            play.impressao = DedupEngine.impressaoDigital(musica, artista, inicio);
            play.saida = ctx.saida;
            play.dormindo = ctx.dormindo;
            play.movimento = ctx.movimento;
            play.lugar = ctx.lugar;
            play.fonte = "celular";
            play.capaUrl = salvarCapaSessao(meta, musica, artista);
            extrairContexto(mc, meta, play);
            db.inserir(play);
        } else if (tocando && musica != null) {
            // v2.11: a capa da sessão às vezes só chega depois da
            // play registrada — completa a play sem capa em vez
            // de deixar o quadrado cinza para sempre.
            String capa = salvarCapaSessao(meta, musica, artista);
            if (capa != null && !capa.isEmpty())
                db.atualizarCapaFaixa(musica, artista, capa);
            diag("ultima_play_ms", System.currentTimeMillis());
            diagTexto("ultima_play", musica
                    + (artista == null || artista.isEmpty() ? "" : " — " + artista));
        }
        salvarEstado();
    }

    /**
     * Contexto de origem (v1.6), quando a sessão de mídia expõe:
     * alguns apps colocam a URI do álbum/playlist/artista nos extras
     * da sessão ou no MEDIA_URI dos metadados. É leitura conservadora:
     * só aceitamos URI spotify:album/playlist/artist reconhecível;
     * sem isso, a play fica sem contexto (avulsa ou álbum inferido
     * pelas faixas vizinhas) e a mescla com a conta pode enriquecer
     * depois. Nunca inventamos origem.
     */
    private void extrairContexto(MediaController mc, MediaMetadata meta,
                                 PlayDb.Play play) {
        try {
            String uri = meta.getString(MediaMetadata.METADATA_KEY_MEDIA_URI);
            android.os.Bundle extras = mc.getExtras();
            if ((uri == null || !uri.startsWith("spotify:")) && extras != null) {
                for (String chave : extras.keySet()) {
                    Object valor = extras.get(chave);
                    if (valor instanceof String
                            && ((String) valor).startsWith("spotify:")) {
                        uri = (String) valor;
                        break;
                    }
                }
            }
            if (uri == null) return;
            if (uri.startsWith("spotify:album:")) {
                play.contextoTipo = "ALBUM";
                play.contextoNome = play.album;
                play.contextoUri = uri;
            } else if (uri.startsWith("spotify:playlist:")) {
                play.contextoTipo = "PLAYLIST";
                play.contextoUri = uri;
            } else if (uri.startsWith("spotify:artist:")) {
                play.contextoTipo = "ARTIST";
                play.contextoNome = play.artista;
                play.contextoUri = uri;
            }
        } catch (Exception ignored) { }
    }

    /** Guarda a capa que a sessão de mídia entrega, para a miniatura
     *  do Radar. Devolve o caminho do arquivo, ou null sem capa. */
    private String salvarCapaSessao(MediaMetadata meta, String musica, String artista) {
        try {
            Bitmap capa = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (capa == null) capa = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (capa == null)
                capa = meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            if (capa == null) {
                // URI da arte nos metadados (v2.11): CDN ou arquivo.
                String uri = meta.getString(
                        MediaMetadata.METADATA_KEY_ALBUM_ART_URI);
                if (uri == null || uri.isEmpty()) uri = meta.getString(
                        MediaMetadata.METADATA_KEY_ART_URI);
                if (uri == null || uri.isEmpty()) uri = meta.getString(
                        MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
                return (uri == null || uri.isEmpty()) ? null : uri;
            }
            File dir = new File(getFilesDir(), "capas-locais"); dir.mkdirs();
            String nome = Integer.toHexString(
                    ((musica == null ? "" : musica) + "|"
                    + (artista == null ? "" : artista)).hashCode()) + ".jpg";
            File f = new File(dir, nome);
            if (!f.exists() || f.length() == 0) {
                FileOutputStream out = new FileOutputStream(f);
                capa.compress(Bitmap.CompressFormat.JPEG, 85, out);
                out.close();
            }
            return f.getAbsolutePath();
        } catch (Exception e) { return null; }
    }

    // --- estado do dedup sobrevive à morte do processo ---

    private void salvarEstado() {
        getSharedPreferences("radar", MODE_PRIVATE).edit()
                .putString("chave", dedup.getUltimaChave())
                .putLong("inicio", dedup.getInicioUltimaMs())
                .putLong("maiorPosicao", dedup.getMaiorPosicaoMs())
                .putLong("ultimoVisto", dedup.getUltimoVistoMs())
                .putBoolean("tocando", dedup.isEstavaTocando())
                .apply();
    }

    private void restaurarEstado() {
        SharedPreferences sp = getSharedPreferences("radar", MODE_PRIVATE);
        dedup.restaurar(sp.getString("chave", null),
                sp.getLong("inicio", 0), sp.getLong("maiorPosicao", 0),
                sp.getLong("ultimoVisto", 0), sp.getBoolean("tocando", false));
    }

    // --- andando × parado: detector de passos, se houver permissão ---

    private void ligarSensorDePassos() {
        try {
            sensores = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            if (sensores == null) return;
            Sensor passos = sensores.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);
            if (passos == null) return;
            ouvintePassos = new SensorEventListener() {
                @Override
                public void onSensorChanged(SensorEvent event) {
                    ultimoPassoMs = System.currentTimeMillis();
                }

                @Override
                public void onAccuracyChanged(Sensor sensor, int accuracy) { }
            };
            // Sem a permissão de atividade física, o registro simplesmente
            // não entrega eventos: movimento fica "desconhecido", sem quebrar.
            sensores.registerListener(ouvintePassos, passos,
                    SensorManager.SENSOR_DELAY_NORMAL);
        } catch (Exception ignored) { }
    }

    @Override
    public void onDestroy() {
        if (sensores != null && ouvintePassos != null) {
            sensores.unregisterListener(ouvintePassos);
        }
        super.onDestroy();
    }
}
