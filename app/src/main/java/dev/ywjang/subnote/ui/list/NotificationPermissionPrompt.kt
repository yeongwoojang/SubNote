package dev.ywjang.subnote.ui.list

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import dev.ywjang.subnote.R

/**
 * 첫 구독을 저장한 뒤 한 번만 알림 허락을 요청한다(명세 003). 먼저 목적을 안내하고,
 * 허락이 필요 없거나 이미 허락된 기기에서는 아무것도 보이지 않는다.
 * 어떻게 끝나든 [onDone]을 불러 다시 요청하지 않게 한다.
 */
@Composable
fun NotificationPermissionPrompt(onDone: () -> Unit) {
    // Android 12 이하는 알림에 사용자 허락이 필요 없다.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        LaunchedEffect(Unit) { onDone() }
        return
    }
    val context = LocalContext.current
    val alreadyGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    if (alreadyGranted) {
        LaunchedEffect(Unit) { onDone() }
        return
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone() }
    var requesting by rememberSaveable { mutableStateOf(false) }
    if (requesting) return

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.permission_prompt_title)) },
        text = { Text(stringResource(R.string.permission_prompt_message)) },
        confirmButton = {
            TextButton(
                onClick = {
                    requesting = true
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            ) { Text(stringResource(R.string.permission_prompt_continue)) }
        },
        dismissButton = {
            TextButton(onClick = onDone) { Text(stringResource(R.string.permission_prompt_later)) }
        },
    )
}
