package com.chhavi.camera

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chhavi.camera.ui.theme.ChhaviTheme
import com.chhavi.feature.gallery.GalleryScreen
import com.chhavi.feature.viewfinder.ViewfinderScreen

class MainActivity : ComponentActivity() {
    private var cameraPermissionGranted by mutableStateOf(false)
    private var galleryUri by mutableStateOf<android.net.Uri?>(null)
    private var showGallery by mutableStateOf(false)

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            cameraPermissionGranted = granted
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cameraPermissionGranted =
            androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        setContent {
            ChhaviTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (cameraPermissionGranted) {
                        if (showGallery) {
                            GalleryScreen(
                                highlightedUri = galleryUri,
                                onClose = { showGallery = false },
                            )
                        } else {
                            ViewfinderScreen(
                                controller = (application as ChhaviApplication).appContainer.cameraController,
                                onOpenGallery = { uri ->
                                    galleryUri = uri
                                    showGallery = true
                                },
                            )
                        }
                    } else {
                        PermissionScreen(
                            onGrantPermission = {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun FoundationScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "CHHAVI",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Foundation ready",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun PermissionScreen(onGrantPermission: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Camera access",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Chhavi needs camera access to show the viewfinder.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = onGrantPermission,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text("Allow camera")
            }
        }
    }
}
