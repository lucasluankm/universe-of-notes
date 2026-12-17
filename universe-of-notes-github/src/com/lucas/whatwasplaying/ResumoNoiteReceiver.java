package com.lucas.whatwasplaying;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.List;

/**
 * Resumo da noite ao acordar: todo dia às 8h, se houve plays marcadas
 * como "dormindo" na madrugada, uma notificação discreta conta o que
 * tocou enquanto Lucas dormia. Sem plays de sono, silêncio total.
 */
public class ResumoNoiteReceiver extends BroadcastReceiver {

    private static final String CANAL = "resumo_noite";

    /** Agenda o alarme diário das 8h (inexato: não precisa de permissão especial). */
    public static void agendar(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 8);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 7,
                new Intent(ctx, ResumoNoiteReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pi);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        // Madrugada de hoje: 0h até 6h.
        Calendar inicio = Calendar.getInstance();
        inicio.set(Calendar.HOUR_OF_DAY, 0);
        inicio.set(Calendar.MINUTE, 0);
        inicio.set(Calendar.SECOND, 0);
        long de = inicio.getTimeInMillis();
        long ate = de + 6L * 60 * 60 * 1000;

        List<PlayDb.Play> noite = new PlayDb(ctx).dormindoEntre(de, ate);
        if (noite.isEmpty()) return;

        PlayDb.Play primeira = noite.get(0);
        String texto = noite.size() + (noite.size() == 1 ? " música" : " músicas")
                + " enquanto você dormia, começando com “" + primeira.musica + "”"
                + (primeira.artista != null ? " — " + primeira.artista : "") + ".";

        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CANAL,
                    "Resumo da noite", NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent abrir = PendingIntent.getActivity(ctx, 8,
                new Intent(ctx, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, CANAL)
                : new Notification.Builder(ctx);
        nm.notify(42, b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Enquanto você dormia 🌙")
                .setContentText(texto)
                .setStyle(new Notification.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .build());
    }
}
