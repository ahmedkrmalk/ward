package com.wardiyati.plus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import org.json.JSONObject

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val json = intent.getStringExtra("json") ?: return
        val o = JSONObject(json)
        val id = o.getString("id")
        val at = o.getLong("at")
        if (!Scheduler.markFired(ctx, "$id@$at")) return

        val kind = o.optString("kind", "normal")
        val mode = o.optString("mode", "both")
        if (kind == "prePrayer" || mode == "notify") {
            Notify.plain(ctx, o.optString("title", "وردياتي"))
        } else {
            ContextCompat.startForegroundService(ctx, Intent(ctx, AlarmService::class.java).putExtra("json", json))
        }
        if (kind == "salawat") Scheduler.rescheduleSalawat(ctx, o)
    }
}
