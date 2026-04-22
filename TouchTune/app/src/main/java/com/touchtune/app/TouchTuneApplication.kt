package com.touchtune.app

import android.app.Application
import com.touchtune.app.data.ml.InferenceEngine
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TouchTuneApplication : Application() {

    // 应用级协程作用域（随应用生命周期）
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Inject
    lateinit var inferenceEngine: InferenceEngine

    override fun onCreate() {
        super.onCreate()
        // 应用启动时预热 TFLite 模型，减少首次推理延迟
        applicationScope.launch {
            inferenceEngine.warmUp()
        }
    }
}
