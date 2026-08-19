package tech.illusion.cookflow.platform

import com.pico.spatial.ui.platform.stub.SpatialStubActivity

/**
 * 计时器窗口的宿主 Activity。
 *
 * 非默认 WindowContainer 需要一个 SpatialStubActivity，并在
 * AndroidManifest 里用与 mainApp DSL 相同的容器 id 声明。
 */
class TimerWindowActivity : SpatialStubActivity()
