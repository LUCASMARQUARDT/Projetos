package com.lucas.cartv

import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import androidx.media.MediaBrowserServiceCompat

/** Aparece no Android Auto como app de mídia (Início, Inscrições, Histórico e busca), como o YouTube Music. */
class CarBrowserService : MediaBrowserServiceCompat() {
    override fun onCreate() {
        super.onCreate()
        DiagLog.init(this)
        sessionToken = CarSession.get(this).sessionToken
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot {
        DiagLog.add("CarTV Áudio: aberto por $clientPackageName")
        return BrowserRoot("root", Bundle().apply { putBoolean("android.media.browse.SEARCH_SUPPORTED", true) })
    }

    private fun folder(id: String, title: String) = MediaBrowserCompat.MediaItem(
        MediaDescriptionCompat.Builder().setMediaId(id).setTitle(title).build(), MediaBrowserCompat.MediaItem.FLAG_BROWSABLE)

    private fun video(i: YtScraper.Item) = MediaBrowserCompat.MediaItem(
        MediaDescriptionCompat.Builder().setMediaId(i.id).setTitle(i.title)
            .setIconUri(android.net.Uri.parse("https://i.ytimg.com/vi/${i.id}/hqdefault.jpg")).build(),
        MediaBrowserCompat.MediaItem.FLAG_PLAYABLE)

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        val url = when (parentId) {
            "root" -> {
                result.sendResult(mutableListOf(folder("home", "Início"), folder("subs", "Inscrições"), folder("history", "Histórico")))
                return
            }
            "home" -> "https://m.youtube.com/"
            "subs" -> "https://m.youtube.com/feed/subscriptions"
            "history" -> "https://m.youtube.com/feed/history"
            else -> { result.sendResult(mutableListOf()); return }
        }
        result.detach()
        YtScraper.fetch(this, url) { items -> DiagLog.add("Lista '$parentId': ${items.size} vídeos"); result.sendResult(items.map { video(it) }.toMutableList()) }
    }

    override fun onSearch(query: String, extras: Bundle?, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        result.detach()
        YtScraper.fetch(this, CarSession.searchUrl(query)) { items -> result.sendResult(items.map { video(it) }.toMutableList()) }
    }
}
