package io.github.lector81.suplus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.io.File

/** Instaluje files/nowa.apk tak samo jak przycisk Aktualizuj. */
class ProbaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching { (context.applicationContext as SuplusApp).panel.updater.commit(File(context.filesDir, "nowa.apk")) }
            .onFailure { Log.e("Suplus", "proba", it) }
    }
}
