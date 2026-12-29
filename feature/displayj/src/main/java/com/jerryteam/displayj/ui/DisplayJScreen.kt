package com.jerryteam.displayj.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jerryteam.displayj.R
import com.jerryteam.displayj.label.GaidProvider
import com.jerryteam.displayj.label.LabelApplier
import com.jerryteam.displayj.label.LabelNotifier
import com.jerryteam.displayj.label.LabelStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplayJScreen(onBack: (() -> Unit)? = null) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.displayj_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        JokerBackButton(onClick = onBack)
                    }
                }
            )
        }
    ) { innerPadding ->
        LabelScreen(modifier = Modifier.padding(innerPadding))
    }
}

@Composable
fun LabelScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(LabelStore.load(context) ?: "") }
    var pendingApplyText by rememberSaveable { mutableStateOf<String?>(null) }
    var isFetchingGaid by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }

    fun launchApply(label: String) {
        if (isApplying) return
        coroutineScope.launch {
            isApplying = true
            try {
                when (val result = LabelApplier.applyAsync(context, label)) {
                    is LabelApplier.ApplyResult.Success -> {
                        val msgRes = if (result.notificationShown) {
                            R.string.apply_success
                        } else {
                            R.string.apply_wallpaper_only
                        }
                        Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                    }
                    is LabelApplier.ApplyResult.Failure -> {
                        Toast.makeText(
                            context,
                            context.getString(R.string.apply_failed, result.message),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } finally {
                isApplying = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        pendingApplyText?.let { launchApply(it) }
        pendingApplyText = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.label_input_hint)) },
            minLines = 3,
            maxLines = 6,
            trailingIcon = if (text.isNotEmpty()) {
                { JokerClearButton(onClick = { text = "" }) }
            } else {
                null
            }
        )
        OutlinedButton(
            onClick = {
                isFetchingGaid = true
                coroutineScope.launch {
                    try {
                        when (val result = GaidProvider.fetch(context)) {
                            is GaidProvider.Result.Success -> {
                                text = if (text.isBlank()) result.gaid else "$text\n${result.gaid}"
                            }

                            is GaidProvider.Result.Failure -> {
                                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    } finally {
                        isFetchingGaid = false
                    }
                }
            },
            enabled = !isFetchingGaid && !isApplying,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(if (isFetchingGaid) R.string.gaid_fetching else R.string.gaid_button))
        }
        Button(
            onClick = {
                val label = text.trim()
                if (label.isEmpty()) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.apply_empty_error),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@Button
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !LabelNotifier.hasNotificationPermission(context)
                ) {
                    pendingApplyText = label
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchApply(label)
                }
            },
            enabled = !isApplying,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(if (isApplying) R.string.apply_applying else R.string.apply_button))
        }
        TextButton(
            onClick = {
                LabelNotifier.cancel(context)
                LabelStore.clear(context)
                text = ""
                Toast.makeText(
                    context,
                    context.getString(R.string.displayj_clear_success),
                    Toast.LENGTH_SHORT
                ).show()
            },
            enabled = !isApplying,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.displayj_clear_button))
        }
    }
}
