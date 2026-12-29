package ru.wear.dns

import android.app.*
import android.content.*
import kotlinx.coroutines.*

class Monitor : Service() {
    companion object { const val RELABEL = "ru.wear.dns.RELABEL" }
    private val app get() = application as WearDns
    override fun onBind(intent: Intent?) = null
    private fun notification(): Notification {
        val ctx = localized(app.state.value.config.language)
        val channel = "rules"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel,ctx.getString(R.string.channel),NotificationManager.IMPORTANCE_LOW))
        val launch = PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,channel).setSmallIcon(ru.wear.activation.R.drawable.wear_mark)
            .setContentTitle("WearDNS").setContentText(ctx.getString(R.string.notification))
            .setContentIntent(launch).setOngoing(true).build()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startForeground(1,notification())
        } catch (_: RuntimeException) {
            app.blocked()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action != RELABEL || !app.state.value.running) app.monitor(true)
        return START_STICKY
    }
    override fun onDestroy() { app.monitor(false); super.onDestroy() }
}

class Boot : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext as WearDns
        app.scope.launch {
            try {
                app.resumeAtBoot().join()
            } finally { pending.finish() }
        }
    }
}
