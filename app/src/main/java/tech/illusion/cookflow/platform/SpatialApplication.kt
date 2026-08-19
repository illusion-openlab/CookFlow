package tech.illusion.cookflow.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import tech.illusion.cookflow.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
