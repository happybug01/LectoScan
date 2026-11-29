package com.lectoscan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lectoscan.ui.camera.CameraScanScreen
import com.lectoscan.ui.export.ExportScreen
import com.lectoscan.ui.home.HomeScreen
import com.lectoscan.ui.theme.LectoScanTheme
import com.lectoscan.ui.trash.TrashScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as LectoScanApp).container
        setContent {
            LectoScanTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    NavHost(navController = nav, startDestination = "home") {
                        composable("home") {
                            HomeScreen(container, nav)
                        }
                        composable(
                            "camera/{sessionId}",
                            arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            CameraScanScreen(
                                container = container,
                                sessionId = backStackEntry.arguments!!.getString("sessionId")!!,
                                navController = nav
                            )
                        }
                        composable("trash") {
                            TrashScreen(container, nav)
                        }
                        composable(
                            "export/{sessionId}",
                            arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            ExportScreen(
                                container = container,
                                sessionId = backStackEntry.arguments!!.getString("sessionId")!!,
                                navController = nav
                            )
                        }
                    }
                }
            }
        }
    }
}
