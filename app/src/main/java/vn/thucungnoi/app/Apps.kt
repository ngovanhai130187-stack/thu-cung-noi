package vn.thucungnoi.app

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.provider.Settings

/** Các ứng dụng mở được trên máy. */
object Apps {
    private var known: List<AppEntry> = emptyList()
    private var at = 0L

    /** Đọc tên mọi ứng dụng khá chậm nên giữ lại một lúc. */
    fun installed(context: Context): List<AppEntry> {
        val now = SystemClock.elapsedRealtime()
        if (known.isEmpty() || now - at > 60_000) { known = read(context); at = now }
        return known
    }

    private fun read(context: Context): List<AppEntry> {
        val pm = context.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name) }
    }

    fun icon(context: Context, app: AppEntry): Drawable = try {
        val pm = context.packageManager
        if (app.isSetting) Intent(Settings.ACTION_SETTINGS).resolveActivity(pm)?.let(pm::getActivityIcon) ?: pm.defaultActivityIcon
        else pm.getActivityIcon(ComponentName(app.packageName, app.activity))
    } catch (e: PackageManager.NameNotFoundException) {
        context.packageManager.defaultActivityIcon
    }

    /** Trả về null nếu mở được, hoặc lý do không mở được. */
    fun open(context: Context, app: AppEntry): String? = try {
        context.startActivity(
            (if (app.isSetting) Intent(app.activity) else Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName(app.packageName, app.activity)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
        null
    } catch (e: ActivityNotFoundException) {
        if (app.isSetting) "Máy này không có trang ${app.label}." else "Ứng dụng này không mở được."
    } catch (e: SecurityException) {
        "Ứng dụng này không cho mở từ bên ngoài."
    }
}
