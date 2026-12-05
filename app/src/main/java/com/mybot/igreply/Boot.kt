package com.mybot.igreply

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Puts the bridge back after a reboot, but only if he left the switch on. */
class Boot : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.QUICKBOOT_POWERON") return
        try {
            if (Store.getB(c, "bridgeOn", false)) BridgeService.start(c)
        } catch (t: Throwable) {
            Crash.note(c, "boot", t)
        }
    }
}
