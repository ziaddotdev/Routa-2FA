package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.otp.OtpAccount
import com.example.core.otp.OtpAuthUriParser
import com.example.core.otp.OtpType
import com.example.core.otp.OtpUriParseResult
import com.example.core.otp.ParsedOtpUri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerScreen(
    onCheckDuplicate: (issuer: String, accountName: String, secret: String) -> OtpAccount?,
    onConfirmSave: (ParsedOtpUri) -> Unit,
    onSwitchManual: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    var parsedCandidate by remember { mutableStateOf<ParsedOtpUri?>(null) }
    var duplicateWarning by remember { mutableStateOf<OtpAccount?>(null) }
    var scanErrorRes by remember { mutableStateOf<Int?>(null) }
    var showPasteUriDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) permissionDeniedOnce = true
    }

    fun handleRawQr(raw: String) {
        if (parsedCandidate != null) return
        when (val result = OtpAuthUriParser.parse(raw)) {
            is OtpUriParseResult.Success -> {
                scanErrorRes = null
                parsedCandidate = result.account
            }
            is OtpUriParseResult.Failure -> {
                scanErrorRes = if (result.reason == OtpUriParseResult.Reason.UNSUPPORTED_TYPE) {
                    R.string.error_qr_unsupported
                } else {
                    R.string.error_qr_invalid
                }
            }
        }
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            analyzerExecutor.shutdown()
        }
    }

    if (showPasteUriDialog) {
        var uriInput by remember { mutableStateOf("") }
        var uriError by remember { mutableStateOf<Int?>(null) }
        AlertDialog(
            onDismissRequest = { showPasteUriDialog = false },
            title = { Text(stringResource(R.string.qr_paste_uri_title)) },
            text = {
                OutlinedTextField(
                    value = uriInput,
                    onValueChange = {
                        uriInput = it
                        uriError = null
                    },
                    placeholder = { Text(stringResource(R.string.qr_paste_uri_hint)) },
                    isError = uriError != null,
                    supportingText = uriError?.let { { Text(stringResource(it)) } },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (val parsed = OtpAuthUriParser.parse(uriInput)) {
                            is OtpUriParseResult.Success -> {
                                showPasteUriDialog = false
                                parsedCandidate = parsed.account
                            }
                            is OtpUriParseResult.Failure -> {
                                uriError = R.string.error_qr_invalid
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteUriDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Confirmation dialog before saving scanned OTP account
    parsedCandidate?.let { candidate ->
        val dup = remember(candidate) {
            onCheckDuplicate(candidate.issuer, candidate.accountName, candidate.secret)
        }
        AlertDialog(
            onDismissRequest = {
                parsedCandidate = null
                duplicateWarning = null
            },
            title = { Text(stringResource(R.string.qr_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.qr_confirm_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ConfirmRow(stringResource(R.string.field_issuer), candidate.issuer)
                            if (candidate.accountName.isNotBlank()) {
                                ConfirmRow(stringResource(R.string.field_account), candidate.accountName)
                            }
                            ConfirmRow(stringResource(R.string.detail_type), candidate.type.name)
                            ConfirmRow(stringResource(R.string.detail_algorithm), candidate.algorithm.label)
                            ConfirmRow(
                                stringResource(R.string.detail_digits),
                                stringResource(R.string.digits_value, candidate.digits)
                            )
                            if (candidate.type == OtpType.TOTP) {
                                ConfirmRow(
                                    stringResource(R.string.detail_period),
                                    stringResource(R.string.period_value, candidate.period)
                                )
                            } else {
                                ConfirmRow(
                                    stringResource(R.string.detail_counter),
                                    candidate.counter.toString()
                                )
                            }
                        }
                    }
                    if (dup != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = stringResource(R.string.duplicate_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        parsedCandidate = null
                        onConfirmSave(candidate)
                    },
                    modifier = Modifier.testTag("qr_confirm_save_button")
                ) {
                    Text(stringResource(R.string.save_account))
                }
            },
            dismissButton = {
                TextButton(onClick = { parsedCandidate = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Silence unused warning cleanly
    if (duplicateWarning != null) {
        duplicateWarning = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.qr_title)) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("qr_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                if (hasCameraPermission && !cameraUnavailable) {
                    IconButton(
                        onClick = {
                            val next = !torchEnabled
                            torchEnabled = next
                            cameraRef?.cameraControl?.enableTorch(next)
                        }
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Outlined.FlashOff else Icons.Outlined.FlashOn,
                            contentDescription = stringResource(
                                if (torchEnabled) R.string.qr_torch_off else R.string.qr_torch_on
                            )
                        )
                    }
                }
                IconButton(onClick = { showPasteUriDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = stringResource(R.string.qr_paste_uri)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                !hasCameraPermission -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 380.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.qr_camera_permission_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.qr_camera_permission_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.qr_grant_permission))
                        }
                        if (permissionDeniedOnce) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.qr_open_settings))
                            }
                        }
                        FilledTonalButton(
                            onClick = onSwitchManual,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.qr_switch_manual))
                        }
                    }
                }
                cameraUnavailable -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 380.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.qr_camera_unavailable),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onSwitchManual, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.qr_switch_manual))
                        }
                        OutlinedButton(
                            onClick = { showPasteUriDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.qr_paste_uri))
                        }
                    }
                }
                else -> {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                try {
                                    val provider = future.get()
                                    val preview = CameraPreview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    val analyzer = OfflineQrAnalyzer { decoded ->
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            handleRawQr(decoded)
                                        }
                                    }
                                    analysis.setAnalyzer(analyzerExecutor, analyzer)
                                    provider.unbindAll()
                                    cameraRef = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                } catch (_: Exception) {
                                    cameraUnavailable = true
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Pure vector viewfinder overlay
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    ) {
                        val frameSize = size.minDimension * 0.68f
                        val left = (size.width - frameSize) / 2f
                        val top = (size.height - frameSize) / 2f - 28.dp.toPx()

                        drawRect(color = Color.Black.copy(alpha = 0.52f))
                        drawRoundRect(
                            color = Color.Transparent,
                            topLeft = Offset(left, top),
                            size = Size(frameSize, frameSize),
                            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                            blendMode = BlendMode.Clear
                        )
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(left, top),
                            size = Size(frameSize, frameSize),
                            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (scanErrorRes != null) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                            }
                        ) {
                            Text(
                                text = stringResource(scanErrorRes ?: R.string.qr_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (scanErrorRes != null) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        FilledTonalButton(onClick = onSwitchManual) {
                            Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.qr_switch_manual))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 100% offline QR code decoder backed by ZXing Core on CameraX Y-plane luminance data.
 * No images are saved, cached, or transmitted.
 */
private class OfflineQrAnalyzer(
    private val onQrDecoded: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    @Volatile
    private var lastHitMillis = 0L

    override fun analyze(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastHitMillis < 900L) {
            image.close()
            return
        }
        try {
            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            val source = PlanarYUVLuminanceSource(
                data,
                plane.rowStride,
                image.height,
                0,
                0,
                image.width,
                image.height,
                false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(bitmap)
            if (result != null && result.text.isNotBlank()) {
                lastHitMillis = now
                onQrDecoded(result.text)
            }
        } catch (_: Exception) {
            // Normal when no QR code is present in frame
        } finally {
            reader.reset()
            image.close()
        }
    }
}
