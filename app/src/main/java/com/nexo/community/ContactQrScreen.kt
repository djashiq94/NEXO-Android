package com.nexo.community

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val NEXO_CONTACT_QR_PREFIX = "NEXO_CONTACT_V1:"

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

private object ContactQrCodec {
    private val uuidPattern =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    fun payload(code: String): String = "$NEXO_CONTACT_QR_PREFIX$code"

    fun extractCode(rawValue: String?): String? {
        val value = rawValue?.trim().orEmpty()
        val candidate = if (value.startsWith(NEXO_CONTACT_QR_PREFIX, ignoreCase = true)) {
            value.substring(NEXO_CONTACT_QR_PREFIX.length).trim()
        } else {
            value
        }
        return candidate.takeIf(uuidPattern::matches)
    }

    fun createBitmap(value: String, size: Int = 720): Bitmap? = runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 2)
        val matrix = QRCodeWriter().encode(
            value,
            BarcodeFormat.QR_CODE,
            size,
            size,
            hints
        )
        val pixels = IntArray(size * size) { index ->
            if (matrix.get(index % size, index / size)) {
                android.graphics.Color.BLACK
            } else {
                android.graphics.Color.WHITE
            }
        }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }.getOrNull()
}

@Composable
fun ContactQrActions(
    onOpenMemberProfile: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showMyCodeDialog by remember { mutableStateOf(false) }
    var showRotateDialog by remember { mutableStateOf(false) }
    var showRevokeDialog by remember { mutableStateOf(false) }
    var myCode by remember { mutableStateOf<String?>(null) }
    var manualCode by remember { mutableStateOf("") }
    var loadingCode by remember { mutableStateOf(false) }
    var resolvingCode by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var actionMessage by remember { mutableStateOf<String?>(null) }

    val qrBitmap = remember(myCode) {
        myCode?.let { ContactQrCodec.createBitmap(ContactQrCodec.payload(it)) }
    }

    fun loadMyCode() {
        if (loadingCode) return
        showMyCodeDialog = true
        actionError = null
        if (myCode != null) return

        loadingCode = true
        scope.launch {
            try {
                myCode = ContactQrRepository.getOrCreateCode()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                actionError = "Unable to load your QR code. Please try again."
                Log.e("NEXO_QR", "Unable to load the signed-in member's QR code.", error)
            } finally {
                loadingCode = false
            }
        }
    }

    fun resolveAndOpen(rawValue: String) {
        val code = ContactQrCodec.extractCode(rawValue)
        if (code == null) {
            actionError = "That is not a valid NEXO contact QR code."
            return
        }
        if (resolvingCode) return

        resolvingCode = true
        actionError = null
        scope.launch {
            try {
                val targetUserId = ContactQrRepository.resolveCode(code)
                manualCode = ""
                onOpenMemberProfile(targetUserId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                actionError =
                    "This code is invalid, has been replaced, or the member is not discoverable."
                Log.w("NEXO_QR", "A contact code could not be resolved.")
            } finally {
                resolvingCode = false
            }
        }
    }

    fun startScanner() {
        val activity = context.findActivity()
        if (activity == null) {
            actionError = "The QR scanner is unavailable in this screen."
            return
        }

        actionError = null
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        try {
            GmsBarcodeScanning.getClient(activity, options)
                .startScan()
                .addOnSuccessListener { barcode ->
                    val rawValue = barcode.rawValue
                    if (rawValue.isNullOrBlank()) {
                        actionError = "The scanned code was empty."
                    } else {
                        resolveAndOpen(rawValue)
                    }
                }
                .addOnCanceledListener {
                    // The member closed the scanner without choosing a code.
                }
                .addOnFailureListener { error ->
                    actionError =
                        "The QR scanner is unavailable. Check Google Play services and try again."
                    Log.e("NEXO_QR", "Google Play services code scanner failed.", error)
                }
        } catch (error: Exception) {
            actionError =
                "The QR scanner could not be started. Check Google Play services and try again."
            Log.e("NEXO_QR", "Unable to launch Google Play services code scanner.", error)
        }
    }

    fun shareMyCode() {
        val code = myCode ?: return
        val payload = ContactQrCodec.payload(code)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Add me on NEXO. Open Discover and paste this contact code or scan my QR code:\n$payload"
            )
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Share NEXO contact"))
        }.onFailure {
            actionError = "Unable to open the sharing menu."
        }
    }

    fun copyMyCode() {
        val code = myCode ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText("NEXO contact code", ContactQrCodec.payload(code))
        )
        actionError = null
        actionMessage = "NEXO contact code copied"
    }

    NexoSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
        ) {
            Text(
                text = "Connect with QR",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Show your personal contact QR or scan another member's code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
            ) {
                NexoOutlinedActionButton(
                    text = "My QR code",
                    onClick = { loadMyCode() },
                    modifier = Modifier.weight(1f)
                )
                NexoPrimaryButton(
                    text = if (resolvingCode) "Opening…" else "Scan QR",
                    onClick = { startScanner() },
                    modifier = Modifier.weight(1f),
                    enabled = !resolvingCode,
                    loading = resolvingCode
                )
            }

            OutlinedTextField(
                value = manualCode,
                onValueChange = { manualCode = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Paste a NEXO contact code") },
                placeholder = { Text("NEXO_CONTACT_V1:…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            NexoOutlinedActionButton(
                text = if (resolvingCode) "Finding member…" else "Find by contact code",
                onClick = { resolveAndOpen(manualCode) },
                modifier = Modifier.fillMaxWidth(),
                enabled = manualCode.isNotBlank() && !resolvingCode,
                loading = resolvingCode
            )

            actionError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            actionMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    if (showMyCodeDialog) {
        AlertDialog(
            onDismissRequest = { showMyCodeDialog = false },
            title = { Text("My NEXO QR code") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    when {
                        loadingCode -> NexoLoadingState(
                            message = "Generating your contact QR code",
                            modifier = Modifier.height(140.dp)
                        )
                        qrBitmap != null -> Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Your NEXO contact QR code",
                            modifier = Modifier.size(240.dp)
                        )
                        else -> NexoErrorState(
                            message = actionError ?: "Your QR code is not available.",
                            onRetry = { loadMyCode() },
                            modifier = Modifier.height(140.dp)
                        )
                    }
                    Text(
                        text = "Your code only opens your privacy-filtered profile. You can replace or disable it at any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    myCode?.let {
                        Text(
                            text = ContactQrCodec.payload(it),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    onClick = { shareMyCode() },
                    enabled = myCode != null
                ) {
                    Text("Share code")
                }
            },
            dismissButton = {
                Row {
                    NexoTextButton(
                        onClick = { copyMyCode() },
                        enabled = myCode != null
                    ) {
                        Text("Copy")
                    }
                    NexoTextButton(
                        onClick = { showRotateDialog = true },
                        enabled = myCode != null && !loadingCode
                    ) {
                        Text("Regenerate")
                    }
                    NexoTextButton(
                        onClick = { showRevokeDialog = true },
                        enabled = myCode != null && !loadingCode
                    ) {
                        Text("Disable")
                    }
                    NexoTextButton(onClick = { showMyCodeDialog = false }) {
                        Text("Close")
                    }
                }
            }
        )
    }

    if (showRotateDialog) {
        AlertDialog(
            onDismissRequest = { showRotateDialog = false },
            title = { Text("Replace this QR code?") },
            text = {
                Text("The existing code will stop working. People will need to scan or paste your new code.")
            },
            confirmButton = {
                NexoTextButton(
                    onClick = {
                        showRotateDialog = false
                        loadingCode = true
                        scope.launch {
                            try {
                                myCode = ContactQrRepository.rotateCode()
                                actionError = null
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                actionError = "Unable to replace your contact code."
                                Log.e("NEXO_QR", "Unable to rotate contact QR code.", error)
                            } finally {
                                loadingCode = false
                            }
                        }
                    }
                ) {
                    Text("Replace code")
                }
            },
            dismissButton = {
                NexoTextButton(onClick = { showRotateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRevokeDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeDialog = false },
            title = { Text("Disable your QR code?") },
            text = {
                Text("The current QR code will stop working until you create a new one.")
            },
            confirmButton = {
                NexoTextButton(
                    onClick = {
                        showRevokeDialog = false
                        loadingCode = true
                        scope.launch {
                            try {
                                ContactQrRepository.revokeCode()
                                myCode = null
                                showMyCodeDialog = false
                                actionError = null
                                actionMessage = "NEXO contact QR disabled"
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                actionError = "Unable to disable your contact code."
                                Log.e("NEXO_QR", "Unable to revoke contact QR code.", error)
                            } finally {
                                loadingCode = false
                            }
                        }
                    }
                ) {
                    Text("Disable")
                }
            },
            dismissButton = {
                NexoTextButton(onClick = { showRevokeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
