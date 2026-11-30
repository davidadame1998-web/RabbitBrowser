package app.ligero.browser

import android.content.Context

/** Bloqueo por dominio: bloquea el host y todos sus subdominios. */
class AdBlocker(context: Context) {
    private val hosts: Set<String> =
        context.assets.open("blocklist.txt").bufferedReader().useLines { lines ->
            lines.map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toHashSet()
        }

    fun isBlocked(host: String?): Boolean {
        var h = host?.lowercase() ?: return false
        while (h.contains('.')) {
            if (h in hosts) return true
            h = h.substringAfter('.')
        }
        return false
    }
}
