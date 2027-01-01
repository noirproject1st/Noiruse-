package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.WebErrorState
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver

@Composable
fun WebErrorOverlay(
    error: WebErrorState,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val icon = when (error) {
        is WebErrorState.Offline -> Icons.Rounded.WifiOff
        is WebErrorState.LoadFailed -> Icons.Rounded.CloudOff
        is WebErrorState.SslError -> Icons.Rounded.GppBad
        is WebErrorState.FraudulentSite -> Icons.Rounded.GppBad
    }
    val tint = when (error) {
        is WebErrorState.SslError, is WebErrorState.FraudulentSite -> glass.dangerTint
        is WebErrorState.Offline -> glass.warningTint
        is WebErrorState.LoadFailed -> MaterialTheme.colorScheme.primary
    }
    val isRendererStopped = error is WebErrorState.LoadFailed &&
        (error.errorCode == com.example.browser.WebViewManager.ERROR_RENDERER_CRASHED ||
            error.errorCode == com.example.browser.WebViewManager.ERROR_RENDERER_KILLED)
    val title = when {
        error is WebErrorState.Offline -> stringResource(R.string.error_no_internet_title)
        error is WebErrorState.FraudulentSite -> stringResource(R.string.error_fraud_title)
        isRendererStopped -> stringResource(R.string.renderer_stopped_title)
        error is WebErrorState.LoadFailed -> stringResource(R.string.error_load_failed_title)
        else -> stringResource(R.string.error_ssl_title)
    }
    val body = when {
        error is WebErrorState.Offline -> stringResource(R.string.error_no_internet_body)
        error is WebErrorState.FraudulentSite -> error.reason.ifBlank {
            stringResource(R.string.error_fraud_default_body)
        }
        isRendererStopped -> stringResource(R.string.renderer_stopped_body)
        error is WebErrorState.LoadFailed -> stringResource(R.string.error_load_failed_body)
        else -> stringResource(R.string.error_ssl_body)
    }
    val host = UrlResolver.displayHost(error.failingUrl)
    val isSecurityBlock = error is WebErrorState.SslError || error is WebErrorState.FraudulentSite

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .padding(horizontal = 24.dp)
            .padding(bottom = 132.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .testTag(if (error is WebErrorState.FraudulentSite) "fraud_warning_card" else "web_error_card"),
            shape = NoiruseRadius.Menu,
            tier = GlassTier.SHEET,
            contourGlow = !isSecurityBlock,
            elevation = NoiruseElevation.sheet,
            borderHighlightColor = if (isSecurityBlock) glass.dangerTint.copy(alpha = 0.65f) else null,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NoiruseIconBadge(
                    icon = icon,
                    brush = when {
                        isSecurityBlock -> NoiruseGradients.badgePink
                        error is WebErrorState.Offline -> NoiruseGradients.badgeAmber
                        else -> NoiruseGradients.badgeBlue
                    },
                    size = 64.dp,
                    iconSize = 30.dp,
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                if (host.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = host,
                        style = MaterialTheme.typography.labelLarge,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isSecurityBlock) {
                        Button(
                            onClick = onGoHome,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("error_home_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    if (error is WebErrorState.FraudulentSite) {
                                        R.string.error_fraud_back_safety
                                    } else {
                                        R.string.action_go_home
                                    },
                                ),
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onGoHome,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("error_home_button"),
                        ) {
                            Text(text = stringResource(R.string.action_go_home))
                        }

                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("error_retry_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }
    }
}
