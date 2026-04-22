package com.touchtune.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.touchtune.app.navigation.AppNavigation
import com.touchtune.app.ui.screens.PrivacyPolicyDialog
import com.touchtune.app.ui.theme.TouchTuneTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private val Context.mainDataStore by preferencesDataStore(name = "main_prefs")
private val KEY_PRIVACY_ACCEPTED = booleanPreferencesKey("privacy_accepted")
private val KEY_LAST_FOREGROUND_TIME = longPreferencesKey("last_foreground_time")

/** 后台超时阈值：5 分钟 */
private const val BACKGROUND_TIMEOUT_MS = 5 * 60 * 1000L

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 同步读取隐私政策接受状态（仅首次启动时需要）
        val privacyAccepted = runBlocking {
            mainDataStore.data.first()[KEY_PRIVACY_ACCEPTED] ?: false
        }

        setContent {
            TouchTuneTheme {
                var showPrivacyDialog by remember { mutableStateOf(!privacyAccepted) }

                if (showPrivacyDialog) {
                    PrivacyPolicyDialog(
                        onAccept = {
                            // 持久化接受状态
                            runBlocking {
                                mainDataStore.edit { prefs ->
                                    prefs[KEY_PRIVACY_ACCEPTED] = true
                                }
                            }
                            showPrivacyDialog = false
                        },
                        onDecline = {
                            // 用户拒绝，退出应用
                            finish()
                        }
                    )
                } else {
                    AppNavigation()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 检查后台时间：超过 5 分钟则记录时间（导航栈由 Compose 自动恢复）
        val lastTime = runBlocking {
            mainDataStore.data.first()[KEY_LAST_FOREGROUND_TIME] ?: 0L
        }
        val now = System.currentTimeMillis()
        if (lastTime > 0 && now - lastTime > BACKGROUND_TIMEOUT_MS) {
            // 超过 5 分钟：Compose Navigation 会自动恢复到上次界面
            // 此处可以添加额外的会话刷新逻辑（如重新验证登录状态）
        }
    }

    override fun onPause() {
        super.onPause()
        // 记录进入后台的时间
        runBlocking {
            mainDataStore.edit { prefs ->
                prefs[KEY_LAST_FOREGROUND_TIME] = System.currentTimeMillis()
            }
        }
    }
}
