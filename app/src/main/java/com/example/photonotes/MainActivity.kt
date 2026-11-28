package com.example.photonotes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        setContent {
            MaterialTheme {
                Surface { PhotoNotesApp(cameraGranted = granted) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            setContent { MaterialTheme { Surface { PhotoNotesApp(cameraGranted = true) } } }
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
            setContent { MaterialTheme { Surface { PhotoNotesApp(cameraGranted = false) } } }
        }
    }
}
