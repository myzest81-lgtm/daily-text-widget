package org.dailytext.widget

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

/** GitHub Releases의 최신 버전(vN)을 확인한다. N은 빌드 번호이자 versionCode. */
object Updater {
    const val APK_URL =
        "https://github.com/myzest81-lgtm/daily-text-widget/releases/latest/download/daily-text-widget.apk"
    private const val API =
        "https://api.github.com/repos/myzest81-lgtm/daily-text-widget/releases/latest"
    private const val PREFS = "updater"
    private const val INTERVAL = 6 * 60 * 60 * 1000L // 자동 확인은 6시간에 한 번

    fun current(ctx: Context): Long =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode

    /** 설치된 것보다 새 버전이 있으면 그 번호, 없으면 null. 마지막 확인 결과 기준. */
    fun pending(ctx: Context): Long? {
        val latest = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("latest", 0)
        return latest.takeIf { it > current(ctx) }
    }

    /** 네트워크로 확인하고 결과를 저장한다. 백그라운드 스레드에서만 부른다. */
    fun check(ctx: Context): Long? {
        val conn = URL(API).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        val body = try {
            if (conn.responseCode !in 200..299) error("업데이트 서버 응답 ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val latest = Regex("\"tag_name\"\\s*:\\s*\"v(\\d+)\"").find(body)?.groupValues?.get(1)?.toLong()
            ?: error("버전 정보를 읽지 못했습니다.")
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("latest", latest).putLong("checkedAt", System.currentTimeMillis()).apply()
        return pending(ctx)
    }

    /** 위젯 갱신 때 부른다: 마지막 확인 뒤 6시간이 지났을 때만 확인하고, 실패는 조용히 넘긴다. */
    fun checkIfDue(ctx: Context) {
        val last = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("checkedAt", 0)
        if (System.currentTimeMillis() - last < INTERVAL) return
        try { check(ctx) } catch (_: Exception) {}
    }
}
