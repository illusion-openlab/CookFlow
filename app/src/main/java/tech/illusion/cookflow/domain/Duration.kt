package tech.illusion.cookflow.domain

import kotlin.math.ceil

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600

/** 倒计时显示。不足 1 小时用 mm:ss，超过则 hh:mm:ss。 */
fun formatMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / SECONDS_PER_HOUR
    val minutes = (safe % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = safe % SECONDS_PER_MINUTE
    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

/**
 * 菜谱预计时长。构建期的估算值，因此带「约」字。
 *
 * 最小单位是分钟——菜谱总时长不会用「秒」表达，即使估算值不足 60 秒
 * 也显示「约1分钟」。
 */
fun formatApproxMinutes(totalSeconds: Int): String {
    val minutes = ceil(totalSeconds.coerceAtLeast(0).toDouble() / SECONDS_PER_MINUTE)
        .toInt()
        .coerceAtLeast(1)
    return "约" + humanMinutes(minutes)
}

/**
 * 单个步骤的时长角标。是从步骤文本精确解析出的值，不带「约」。
 *
 * 与 formatApproxMinutes 不同，这里保留「秒」——「爆香 30 秒」这类
 * 步骤显示成「约1分钟」会误导。
 */
fun formatStepDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    if (safe < SECONDS_PER_MINUTE) return "${safe}秒"
    return humanMinutes(ceil(safe.toDouble() / SECONDS_PER_MINUTE).toInt())
}

private fun humanMinutes(minutes: Int): String {
    if (minutes < 60) return "${minutes}分钟"
    val hours = minutes / 60
    val remainder = minutes % 60
    return if (remainder == 0) "${hours}小时" else "${hours}小时${remainder}分钟"
}
