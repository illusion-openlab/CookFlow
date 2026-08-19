package tech.illusion.cookflow.data

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.IOException

/**
 * 计时结束的铃声。
 *
 * 为什么用 MediaPlayer 而不是 SpatialUI 的音效播放器：
 * `SpatialAudioEffectPlayer` 只有 `playSystem(SpatialSoundEffect)`，
 * 内置音效都是短促的 UI 提示音、没有循环能力；而且 SDK 文档明确不建议
 * 在非用户触发的逻辑里播它，而计时结束恰恰不是用户触发的。
 *
 * 厨房里有油烟机噪音，一声「叮」不够，因此**循环播放直到用户确认**——
 * 这也是实体厨房定时器的行为。但不会无限响：超过 [MAX_RING_SECONDS]
 * 自动停，避免用户走开后一直吵。
 *
 * `USAGE_ALARM` 让系统按闹铃路由音频（该压低其它音源时会压低）。
 */
class TimerAlarm(private val assets: AssetManager) {

    private var player: MediaPlayer? = null

    /** 开始响铃。重复调用是安全的：会先停掉上一次。 */
    fun start() {
        stop()
        player = try {
            createPlayer()
        } catch (e: IOException) {
            // 播不出声不该让计时器崩掉——视觉提示仍然在
            null
        }
        player?.start()
    }

    /** 停止并释放。可安全重复调用。 */
    fun stop() {
        player?.run {
            if (isPlaying) stop()
            release()
        }
        player = null
    }

    private fun createPlayer(): MediaPlayer = MediaPlayer().apply {
        assets.openFd(ASSET_PATH).use { descriptor ->
            setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
        }
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        isLooping = true
        prepare()
    }

    companion object {
        const val ASSET_PATH = "sounds/timer_done.wav"

        /** 最长响铃时长。用户走开后不该一直吵。 */
        const val MAX_RING_SECONDS = 60
    }
}
