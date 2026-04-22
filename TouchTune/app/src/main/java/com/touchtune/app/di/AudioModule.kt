package com.touchtune.app.di

import com.touchtune.app.data.audio.FeatureExtractor
import com.touchtune.app.data.audio.MfccFeatureExtractor
import com.touchtune.app.data.audio.TouchCollector
import com.touchtune.app.data.audio.TouchCollectorImpl
import com.touchtune.app.data.ml.InferenceEngine
import com.touchtune.app.data.ml.TFLiteInferenceEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AudioModule {

    @Binds
    @Singleton
    abstract fun bindTouchCollector(impl: TouchCollectorImpl): TouchCollector

    @Binds
    @Singleton
    abstract fun bindFeatureExtractor(impl: MfccFeatureExtractor): FeatureExtractor

    @Binds
    @Singleton
    abstract fun bindInferenceEngine(impl: TFLiteInferenceEngine): InferenceEngine
}

