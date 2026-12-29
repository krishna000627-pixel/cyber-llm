package com.cyberllm.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.DangerRed
import com.cyberllm.chat.ui.theme.SurfaceElevated
import com.cyberllm.chat.ui.theme.SurfaceSlate
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: RepoSettings,
    isTesting: Boolean,
    connectionMessage: String?,
    connectionOk: Boolean?,
    onSaveAndTest: (RepoSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var owner by remember(settings.owner) { mutableStateOf(settings.owner) }
    var repo by remember(settings.repo) { mutableStateOf(settings.repo) }
    var token by remember(settings.token) { mutableStateOf(settings.token) }
    var modelLabel by remember(settings.modelLabel) { mutableStateOf(settings.modelLabel) }
    var showToken by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceSlate
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "GitHub Bridge Settings",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Connect this app to your cyber-llm repository. Token is stored only on this device (cloud backup disabled).",
                style = MaterialTheme.typography.bodySmall
            )

            OutlinedTextField(
                value = owner,
                onValueChange = { owner = it },
                label = { Text("GitHub owner / username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = repo,
                onValueChange = { repo = it },
                label = { Text("Repository name") },
                placeholder = { Text("cyber-llm") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Fine-grained Personal Access Token") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(
                            imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle token visibility"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = modelLabel,
                onValueChange = { modelLabel = it },
                label = { Text("Model badge label") },
                placeholder = { Text("foundation-sec-8b-reasoning") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Required PAT scopes (single repo):\n• Issues: Read and write\n• Actions: Read",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (connectionMessage != null) {
                val color = if (connectionOk == true) AccentEmerald else DangerRed
                Text(
                    text = connectionMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = color
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = TextSecondary)
                }
                Button(
                    onClick = {
                        onSaveAndTest(
                            RepoSettings(
                                owner = owner,
                                repo = repo,
                                token = token,
                                modelLabel = modelLabel
                            )
                        )
                    },
                    enabled = !isTesting && owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = TextPrimary
                        )
                    } else {
                        Text("Save & Test")
                    }
                }
            }
        }
    }
}
