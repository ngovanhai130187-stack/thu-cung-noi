package vn.thucungnoi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Thông báo về bản mới; bấm vào là mở ứng dụng. */
object Notes {
    private const val CHANNEL = "update"
    private const val ID = 2

    fun updateFound(c: Context, version: String) = show(c, "Đã có bản $version", "Chạm để mở ứng dụng rồi bấm Cập nhật ngay.")
    fun updated(c: Context) = show(c, "Đã cập nhật lên bản ${c.packageManager.getPackageInfo(c.packageName, 0).versionName}", "Mọi lựa chọn của bạn vẫn giữ nguyên.")

    private fun show(c: Context, title: String, text: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Bản cập nhật", NotificationManager.IMPORTANCE_DEFAULT))
        nm.notify(
            ID,
            Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(text).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build(),
        )
    }
}
