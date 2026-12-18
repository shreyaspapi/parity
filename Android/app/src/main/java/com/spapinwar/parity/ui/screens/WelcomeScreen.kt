package com.spapinwar.parity.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spapinwar.parity.R
import com.spapinwar.parity.ui.components.AppLogo
import com.spapinwar.parity.ui.components.CardDivider
import com.spapinwar.parity.ui.components.CardTextField
import com.spapinwar.parity.ui.components.ErrorBanner
import com.spapinwar.parity.ui.components.FootnoteText
import com.spapinwar.parity.ui.components.ParityCard
import com.spapinwar.parity.ui.components.SwitchRow
import com.spapinwar.parity.ui.components.errorText
import com.spapinwar.parity.ui.state.SessionModel
import com.spapinwar.parity.ui.theme.BrandOrange
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(session: SessionModel) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyFocus = remember { FocusRequester() }
    var serverUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var selfSigned by rememberSaveable { mutableStateOf(false) }
    val canConnect = serverUrl.isNotBlank() && apiKey.isNotBlank() && !session.isWorking
    val connect: () -> Unit = {
        focusManager.clearFocus()
        if (canConnect) scope.launch { session.login(serverUrl, apiKey, selfSigned) }
    }

    val glow = BrandOrange.copy(alpha = if (Parity.colors.isDark) 0.24f else 0.16f)
    Box(
        Modifier
            .fillMaxSize()
            .background(Parity.colors.screen)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(size.width / 2, 0f),
                        radius = size.width * 1.1f,
                    ),
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Spacer(Modifier.height(28.dp))
                AppLogo(size = 104.dp)
                Column(
                    Modifier.padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.login_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.login_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Parity.colors.secondaryText,
                        textAlign = TextAlign.Center,
                    )
                }

                ParityCard {
                    CardTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = stringResource(R.string.login_serverIP),
                        placeholder = stringResource(R.string.login_serverIPPlaceholder),
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                        onImeAction = { keyFocus.requestFocus() },
                    )
                    CardDivider()
                    CardTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = stringResource(R.string.login_apiKey),
                        placeholder = stringResource(R.string.login_apiKeyPlaceholder),
                        modifier = Modifier.focusRequester(keyFocus),
                        secret = true,
                        imeAction = ImeAction.Done,
                        onImeAction = connect,
                    )
                    CardDivider()
                    SwitchRow(stringResource(R.string.native_allowSelfSignedCertificate), selfSigned) { selfSigned = it }
                }

                FootnoteText(stringResource(R.string.native_sslLoginHint), Modifier.fillMaxWidth())

                session.error?.let { ErrorBanner(errorText(it)) }

                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = connect,
                        enabled = canConnect,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = Color.White),
                    ) {
                        if (session.isWorking) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
                        } else {
                            Text(stringResource(R.string.login_connect), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    FilledTonalButton(
                        onClick = { scope.launch { session.enableDemoMode() } },
                        enabled = !session.isWorking,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text(stringResource(R.string.login_tryDemo), style = MaterialTheme.typography.titleMedium)
                    }
                }

                Column(
                    Modifier.padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        stringResource(R.string.login_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = Parity.colors.secondaryText,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.android_demoNote),
                        style = MaterialTheme.typography.bodySmall,
                        color = Parity.colors.secondaryText,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
