package com.touchtune.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.touchtune.app.ui.screens.AudioManagerScreen
import com.touchtune.app.ui.screens.AuthRecordDetailScreen
import com.touchtune.app.ui.screens.DashboardScreen
import com.touchtune.app.ui.screens.LoginScreen
import com.touchtune.app.ui.screens.MainScreen
import com.touchtune.app.ui.screens.PlayerScreen
import com.touchtune.app.ui.screens.PresetLibraryScreen
import com.touchtune.app.ui.screens.RegisterScreen
import com.touchtune.app.ui.screens.SplashScreen
import com.touchtune.app.ui.screens.TouchAuthScreen
import com.touchtune.app.ui.screens.VoiceprintEnrollScreen

/**
 * 应用路由常量
 */
sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
    object VoiceprintEnroll : Screen("voiceprint_enroll")
    object TouchAuth : Screen("touch_auth")
    object Main : Screen("main")
    object AudioManager : Screen("audio_manager")
    object Player : Screen("player")
    object Dashboard : Screen("dashboard")
    object PresetLibrary : Screen("preset_library")
    object AuthRecordDetail : Screen("auth_record_detail/{recordId}") {
        fun createRoute(recordId: Long) = "auth_record_detail/$recordId"
    }
}

/**
 * 应用根导航容器
 */
@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        // 启动/欢迎界面
        composable(Screen.Splash.route) {
            SplashScreen(
                onEnterApp = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        // 登录界面
        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onNavigateToTouchAuth = {
                    navController.navigate(Screen.TouchAuth.route)
                }
            )
        }

        // 注册界面
        composable(Screen.Register.route) {
            RegisterScreen(
                onRegisterSuccess = {
                    navController.navigate(Screen.VoiceprintEnroll.route) {
                        popUpTo(Screen.Login.route) { inclusive = false }
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 声纹注册界面
        composable(Screen.VoiceprintEnroll.route) {
            VoiceprintEnrollScreen(
                onEnrollComplete = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // 触控认证界面
        composable(Screen.TouchAuth.route) {
            TouchAuthScreen(
                onAuthSuccess = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onSwitchToPassword = {
                    navController.popBackStack()
                }
            )
        }

        // 主界面
        composable(Screen.Main.route) {
            MainScreen(
                onNavigateToAudioManager = {
                    navController.navigate(Screen.AudioManager.route)
                },
                onNavigateToPlayer = {
                    navController.navigate(Screen.Player.route)
                },
                onNavigateToDashboard = {
                    navController.navigate(Screen.Dashboard.route)
                },
                onNavigateToEnroll = {
                    navController.navigate(Screen.VoiceprintEnroll.route)
                },
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onLogout = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Main.route) { inclusive = true }
                    }
                }
            )
        }

        // 音频管理界面
        composable(Screen.AudioManager.route) {
            AudioManagerScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToPresets = {
                    navController.navigate(Screen.PresetLibrary.route)
                }
            )
        }

        // 播放界面
        composable(Screen.Player.route) {
            PlayerScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 数据看板界面
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToDetail = { recordId ->
                    navController.navigate(Screen.AuthRecordDetail.createRoute(recordId))
                }
            )
        }

        // 认证记录详情界面
        composable(
            route = Screen.AuthRecordDetail.route,
            arguments = listOf(navArgument("recordId") { type = NavType.LongType })
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getLong("recordId") ?: return@composable
            AuthRecordDetailScreen(
                recordId = recordId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 预设音频库界面
        composable(Screen.PresetLibrary.route) {
            PresetLibraryScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
