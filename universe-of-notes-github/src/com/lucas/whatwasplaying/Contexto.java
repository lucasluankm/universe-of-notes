package com.lucas.whatwasplaying;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;

import java.util.Calendar;

/**
 * Fotografia do contexto no instante em que a play começa.
 * Nenhum GPS: lugar é inferido pela rede. O nome (ou trecho) do
 * Wi-Fi de casa é configurável em Atualizações (preferência
 * "wifi_casa"); sem configurar, Wi-Fi = desconhecido e dados
 * móveis = fora de casa.
 */
public class Contexto {

    public String saida = "desconhecido";      // fone de ouvido | alto-falante
    public boolean dormindo = false;
    public String movimento = "desconhecido";  // andando | parado
    public String lugar = "desconhecido";      // em casa | fora de casa

    /**
     * @param ultimoPassoMs instante do último passo detectado (0 = nenhum).
     *                      Quem detecta passos é o serviço; aqui só julgamos.
     */
    public static Contexto capturar(Context ctx, boolean tocando, long ultimoPassoMs) {
        Contexto c = new Contexto();
        c.saida = saidaDeAudio(ctx);
        c.dormindo = ehDormindo(ctx, tocando);
        // Precedência (v1.9): dormindo SUBSTITUI andando/parado, então
        // play dormindo nem grava movimento — nada de "dormindo +
        // parado" no banco. A exibição também normaliza plays antigas
        // já gravadas assim (ver EtiquetasContexto).
        c.movimento = EtiquetasContexto.movimentoParaGravar(
                c.dormindo, movimento(ultimoPassoMs));
        c.lugar = lugar(ctx);
        return c;
    }

    /** Fone (Bluetooth ou fio, sem separar) × alto-falante do aparelho. */
    static String saidaDeAudio(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "desconhecido";
            if (Build.VERSION.SDK_INT >= 23) {
                for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                    int tipo = d.getType();
                    if (tipo == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                            || tipo == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                            || tipo == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                            || tipo == AudioDeviceInfo.TYPE_WIRED_HEADSET
                            || tipo == AudioDeviceInfo.TYPE_USB_HEADSET
                            || tipo == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                        // Só conta como fone se o áudio está de fato roteado
                        // para ele; na prática, fone conectado + música
                        // tocando no celular = saída pelo fone.
                        return "fone de ouvido";
                    }
                }
                return "alto-falante";
            }
        } catch (Exception ignored) { }
        return "desconhecido";
    }

    /**
     * Dormindo só com TUDO junto: tela apagada + madrugada (0h–5h59)
     * + carregando + música tocando. Um sinal sozinho não prova nada.
     */
    static boolean ehDormindo(Context ctx, boolean tocando) {
        int hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        boolean telaApagada = pm == null || !pm.isInteractive();
        // A regra (tudo junto, madrugada 0h-5h59) mora em
        // EtiquetasContexto, Java puro e testado na JVM.
        return EtiquetasContexto.ehDormindo(
                tocando, hora, telaApagada, estaCarregando(ctx));
    }

    static boolean estaCarregando(Context ctx) {
        Intent bateria = ctx.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bateria == null) return false;
        int status = bateria.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
    }

    /** Passo nos últimos 90 segundos = andando; sem sensor/permissão = desconhecido. */
    static String movimento(long ultimoPassoMs) {
        if (ultimoPassoMs <= 0) return "desconhecido";
        long atras = System.currentTimeMillis() - ultimoPassoMs;
        return atras <= 90000 ? "andando" : "parado";
    }

    /**
     * Em casa × fora, sem GPS.
     * O Android só entrega o NOME (SSID) do Wi-Fi para apps com permissão
     * de localização (ou de dispositivos Wi-Fi próximos, no Android 13+).
     * Sem ela, degradamos honestamente: Wi-Fi sem nome = "desconhecido",
     * dados móveis = "fora de casa".
     */
    static String lugar(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "desconhecido";
            Network rede = cm.getActiveNetwork();
            if (rede == null) return "desconhecido";
            NetworkCapabilities cap = cm.getNetworkCapabilities(rede);
            if (cap == null) return "desconhecido";
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                return "fora de casa";
            }
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                String ssid = nomeDoWifi(ctx);
                if (ssid == null) return "desconhecido"; // sem permissão p/ SSID
                String casa = ctx.getSharedPreferences("radar", Context.MODE_PRIVATE)
                        .getString("wifi_casa", "").trim().toLowerCase();
                if (casa.isEmpty()) return "desconhecido"; // não configurado
                return ssid.toLowerCase().contains(casa)
                        ? "em casa" : "fora de casa";
            }
        } catch (Exception ignored) { }
        return "desconhecido";
    }

    private static String nomeDoWifi(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return null;
            WifiInfo info = wm.getConnectionInfo();
            if (info == null) return null;
            String ssid = info.getSSID();
            if (ssid == null) return null;
            ssid = ssid.replace("\"", "").trim();
            // Sem permissão, o Android devolve "<unknown ssid>".
            if (ssid.isEmpty() || ssid.contains("unknown")) return null;
            return ssid;
        } catch (Exception e) {
            return null;
        }
    }
}
