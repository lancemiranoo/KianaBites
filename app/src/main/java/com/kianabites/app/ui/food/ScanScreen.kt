package com.kianabites.app.ui.food

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.R
import com.kianabites.app.ui.components.SectionCard
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    onBack: () -> Unit,
    onSearchInstead: () -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val meal by viewModel.meal.collectAsStateWithLifecycle()
    val done by viewModel.done.collectAsStateWithLifecycle()
    LaunchedEffect(done) { if (done) onBack() }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            // The app's Scaffold already pads for the status bar.
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = { Text("Scan ${meal.label.lowercase()} · ${dayLabel(viewModel.date)}") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
            },
        )
        when (val s = state) {
            ScanState.Camera -> CameraStep(viewModel)
            ScanState.Analyzing -> Centered(MascotMood.Thinking, "${Mascot.NAME} is looking at your plate…") {
                CircularProgressIndicator()
            }
            is ScanState.Review -> ReviewStep(s, meal, viewModel)
            is ScanState.Failed -> Centered(MascotMood.Sad, s.message) {
                s.code?.let {
                    Text(
                        "Error code: $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.retry) Button(onClick = viewModel::retry) { Text("Try again") }
                    OutlinedButton(onClick = viewModel::retake) { Text("Retake photo") }
                }
                TextButton(onClick = onSearchInstead) { Text("Search or quick add instead") }
            }
        }
    }
}

@Composable
private fun CameraStep(viewModel: ScanViewModel) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onPhotoPicked)
    }
    val pickFromGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }

    if (!granted) {
        Centered(
            MascotMood.Thinking,
            if (asked) "I need the camera to see your meal. Allow it, or pick a photo you already took."
            else "Asking for the camera…",
        ) {
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            TextButton(onClick = pickFromGallery) { Text("Choose from gallery") }
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(LifecycleCameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }
    }
    var capturing by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    this.controller = controller
                    controller.bindToLifecycle(lifecycleOwner)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            "Fit the whole plate in the frame",
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).padding(16.dp)
                .background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(horizontal = 14.dp, vertical = 6.dp),
        )
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = pickFromGallery) { Text("Gallery", color = Color.White) }
            FilledIconButton(
                onClick = {
                    if (capturing) return@FilledIconButton
                    capturing = true
                    val file = viewModel.newPhotoFile()
                    controller.takePicture(
                        ImageCapture.OutputFileOptions.Builder(file).build(),
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                capturing = false
                                viewModel.onPhotoTaken(file)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                capturing = false
                                viewModel.onCameraError(exception)
                            }
                        },
                    )
                },
                modifier = Modifier.size(76.dp).border(4.dp, Color.White, CircleShape),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (capturing) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                } else {
                    Icon(painterResource(R.drawable.ic_camera), contentDescription = "Take photo", Modifier.size(32.dp))
                }
            }
            Spacer(Modifier.size(72.dp))
        }
    }
}

@Composable
private fun ReviewStep(state: ScanState.Review, meal: com.kianabites.app.data.food.MealType, viewModel: ScanViewModel) {
    val total = state.items.sumOf { it.calories }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MascotImage(if (state.items.isEmpty()) MascotMood.Surprised else MascotMood.Happy, Modifier.size(88.dp))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        if (state.items.isEmpty()) "I didn't spot any food" else "Here's what I see · ${total.kcal()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    state.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    state.remaining?.let {
                        Text(
                            "$it AI scans left today",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { MealTypePicker(meal, viewModel::setMeal) }
        items(state.items, key = { it.key }) { item ->
            SectionCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = item.name,
                            onValueChange = { viewModel.updateItem(item.key, name = it) },
                            label = { Text("Food") },
                            singleLine = true,
                            isError = state.showErrors && item.name.isBlank(),
                            supportingText = if (state.showErrors && item.name.isBlank()) ({ Text("Give it a name") }) else null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DecimalField(
                            label = "Amount (${item.original.portion})",
                            value = item.grams,
                            onChange = { viewModel.updateItem(item.key, grams = it) },
                            modifier = Modifier.fillMaxWidth(),
                            suffix = "g",
                            error = if (state.showErrors && (item.grams.toAmount() ?: 0.0) <= 0) "Enter grams above 0" else null,
                        )
                        Text(
                            com.kianabites.app.data.food.Nutrition(item.calories, item.proteinG, item.carbsG, item.fatG).summary +
                                item.micros.summary.takeIf { it.isNotEmpty() }?.let { "\n$it" }.orEmpty(),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(onClick = { viewModel.removeItem(item.key) }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove ${item.name}")
                    }
                }
            }
        }
        item {
            Text(
                "These are estimates. Fix anything that looks off before you log it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = viewModel::log,
                enabled = state.items.isNotEmpty() && !state.saving,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(
                    when (state.items.size) {
                        0 -> "Nothing to log"
                        1 -> "Log 1 item"
                        else -> "Log ${state.items.size} items"
                    },
                )
            }
            TextButton(onClick = viewModel::retake, modifier = Modifier.fillMaxWidth()) { Text("Retake photo") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Centered(mood: MascotMood, text: String, actions: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MascotImage(mood, Modifier.size(160.dp))
        Spacer(Modifier.height(16.dp))
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        actions()
    }
}
