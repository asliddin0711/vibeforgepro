package uz.devprof.vibeforgepro

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import uz.devprof.vibeforgepro.ui.MainStudioScreen
import uz.devprof.vibeforgepro.ui.VibeForgeTheme
import uz.devprof.vibeforgepro.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            VibeForgeTheme {
                val studioViewModel: StudioViewModel = viewModel()

                val permissionsToRequest = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                        add(Manifest.permission.READ_MEDIA_AUDIO)
                    } else {
                        add(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                }

                val multiPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val audioGranted = results[Manifest.permission.READ_MEDIA_AUDIO] == true ||
                            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
                    if (audioGranted) {
                        studioViewModel.reloadDeviceLibrary()
                    }
                }

                LaunchedEffect(Unit) {
                    val missing = permissionsToRequest.filter { perm ->
                        ContextCompat.checkSelfPermission(this@MainActivity, perm) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isNotEmpty()) {
                        multiPermLauncher.launch(missing.toTypedArray())
                    } else {
                        studioViewModel.reloadDeviceLibrary()
                    }
                }

                MainStudioScreen(viewModel = studioViewModel)
            }
        }
    }
}
