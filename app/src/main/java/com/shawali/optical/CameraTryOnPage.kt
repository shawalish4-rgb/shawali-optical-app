package com.shawali.optical

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Rect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors

@Composable
internal fun CameraTryOnPage() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var front by remember { mutableStateOf(true) }
    var face by remember { mutableStateOf<Rect?>(null) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val detector = remember { FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).build()) }
    DisposableEffect(Unit) { onDispose { executor.shutdown(); detector.close() } }

    Column(Modifier.fillMaxSize().background(Color(0xFFFAF9F6)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("تجربة النظارة بالكاميرا", color = Color(0xFF24231F), style = MaterialTheme.typography.headlineSmall)
        Text("خاصية متاحة للموظفين فقط.", color = Color(0xFF827F77))
        if (!allowed) {
            Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("اسمح باستخدام الكاميرا لبدء التجربة.", color = Color(0xFF24231F))
                    Button(onClick = { request.launch(Manifest.permission.CAMERA) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF98763A))) { Text("السماح بالكاميرا") }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        val provider = future.get()
                        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        analysis.setAnalyzer(executor) { proxy ->
                            val media = proxy.image
                            if (media == null) proxy.close() else {
                                detector.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                                    .addOnSuccessListener { face = it.firstOrNull()?.boundingBox }
                                    .addOnCompleteListener { proxy.close() }
                            }
                        }
                        try { provider.unbindAll(); provider.bindToLifecycle(owner, if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis) } catch (_: Exception) { }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }, modifier = Modifier.fillMaxSize(), update = {})
                Canvas(Modifier.fillMaxSize()) {
                    face?.let {
                        val w = (it.width() / 480f * size.width).coerceIn(size.width * .30f, size.width * .78f)
                        val h = w * .30f
                        val x = size.width / 2f - w / 2f
                        val y = size.height * .40f
                        drawRoundRect(Color(0xFFD2AE63), Offset(x, y), Size(w, h), CornerRadius(h * .35f), style = Stroke(7f))
                        drawLine(Color(0xFFD2AE63), Offset(size.width / 2f - 12f, y + h / 2), Offset(size.width / 2f + 12f, y + h / 2), 7f)
                    }
                }
            }
            Button(onClick = { front = !front; face = null }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF98763A))) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("تبديل الكاميرا")
            }
            Text("تظهر معاينة إطار ذهبي إرشادي عند اكتشاف الوجه. مكتبة موديلات النظارات المتعددة وربطها بالمخزون تحتاج استكمالاً منفصلاً.", color = Color(0xFF827F77), style = MaterialTheme.typography.bodySmall)
        }
    }
}
