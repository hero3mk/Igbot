package com.mybot.igreply

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/**
 * Keeps the bridge alive with the app closed and the screen off.
 *
 * A plain Activity or a lazy thread gets frozen by Android as soon as the app leaves the screen,
 * which is exactly when the Termux script needs an answer. This is a real foreground service with
 * a low-priority notification and a partial wake lock, and it owns the HTTP server.
 */
class BridgeService : Service() {

    private var wake: PowerManager.WakeLock? = null

    companion object {
        const val CHANNEL = "replix_bridge"
        const val NOTIF_ID = 4211

        @Volatile
        var alive: Boolean = false
            private set

        fun start(c: Context) {
            val app = c.applicationContext
            val i = Intent(app, BridgeService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) app.startForegroundService(i)
                else app.startService(i)
            } catch (t: Throwable) {
                Crash.note(app, "bridge", t)
                // last resort: at least keep the server up while the app is open
                Bridge.start(app)
            }
        }

        fun stop(c: Context) {
            val app = c.applicationContext
            try {
                app.stopService(Intent(app, BridgeService::class.java))
            } catch (t: Throwable) {
                Crash.note(app, "bridge", t)
            }
            Bridge.stop()
        }

        fun running(): Boolean = alive && Bridge.running()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        alive = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Store.getB(this, "bridgeOn", false)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, notification())
        Bridge.start(this)
        holdWake()
        Store.setS(this, "bridgeServiceAt", System.currentTimeMillis().toString())
        // the system restarts us after a kill, which is what we want while the switch is on
        return START_STICKY
    }

    override fun onDestroy() {
        alive = false
        Bridge.stop()
        releaseWake()
        super.onDestroy()
    }

    private fun holdWake() {
        if (wake?.isHeld == true) return
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Replix::bridge")
            wake?.setReferenceCounted(false)
            wake?.acquire()
        } catch (t: Throwable) {
            Crash.note(this, "bridge", t)
        }
    }

    private fun releaseWake() {
        try {
            if (wake?.isHeld == true) wake?.release()
        } catch (t: Throwable) {
        }
        wake = null
    }

    private fun notification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, getString(R.string.bridge_channel), NotificationManager.IMPORTANCE_LOW)
            ch.description = getString(R.string.bridge_channel_desc)
            ch.setShowBadge(false)
            ch.enableVibration(false)
            ch.setSound(null, null)
            nm.createNotificationChannel(ch)
        }
        val open = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(this, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL)
        else
            @Suppress("DEPRECATION") Notification.Builder(this)
        return b
            .setContentTitle(getString(R.string.bridge_title))
            .setContentText(getString(R.string.bridge_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
    }
}
