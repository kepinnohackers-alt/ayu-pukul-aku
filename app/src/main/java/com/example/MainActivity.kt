package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.configureAppCheck
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.CameraViewModel
import com.example.ui.editor.PhotoEditorScreen
import com.example.ui.gallery.GalleryScreen
import com.example.ui.theme.OpticXProTheme

object Routes {
    const val CAMERA = "camera"
    const val GALLERY = "gallery"
    const val EDITOR = "editor/{uri}"

    fun editorRoute(uri: Uri): String = "editor/${Uri.encode(uri.toString())}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            OpticXProTheme {
                OpticXNavigation()
            }
        }
    }
}

@Composable
fun OpticXNavigation() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val cameraViewModel: CameraViewModel = viewModel()

    // Silent Google sign-in attempt on startup if user previously authorized (never blocks offline camera!)
    LaunchedEffect(Unit) {
        val cm = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = this
        )
    }

    NavHost(
        navController = navController,
        startDestination = Routes.CAMERA
    ) {
        composable(Routes.CAMERA) {
            CameraScreen(
                viewModel = cameraViewModel,
                onOpenGallery = {
                    cameraViewModel.refreshLatestMedia()
                    navController.navigate(Routes.GALLERY)
                }
            )
        }

        composable(Routes.GALLERY) {
            GalleryScreen(
                onBack = {
                    cameraViewModel.refreshLatestMedia()
                    navController.popBackStack()
                },
                onEditPhoto = { uri ->
                    navController.navigate(Routes.editorRoute(uri))
                }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("uri") { type = NavType.StringType })
        ) { backStackEntry ->
            val encoded = backStackEntry.arguments?.getString("uri") ?: ""
            val parsedUri = Uri.parse(Uri.decode(encoded))
            PhotoEditorScreen(
                imageUri = parsedUri,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
