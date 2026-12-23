package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AaiyraRuntimeState
import com.example.model.PermissionSnapshot
import com.example.model.VoicePersona
import com.example.ui.theme.AaiyraAmber
import com.example.ui.theme.AaiyraRose
import com.example.ui.theme.AaiyraViolet
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VelvetMuted
import com.example.ui.theme.VelvetWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardrailsSheet(
    runtimeState: AaiyraRuntimeState,
    permissions: PermissionSnapshot,
    onDismiss: () -> Unit,
    onSelectVoice: (VoicePersona) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onRequestAllPermissions: () -> Unit,
    onRequestSinglePermission: (String) -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianDeep,
        contentColor = VelvetWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = AaiyraRose,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.sheet_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = VelvetWhite,
                        )
                        Text(
                            text = stringResource(R.string.sheet_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VelvetMuted,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_guardrails_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = VelvetMuted,
                    )
                }
            }

            // Voice Tone Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(stringResource(R.string.section_persona_voice))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VoiceOptionCard(
                        title = stringResource(R.string.voice_aoede),
                        subtitle = stringResource(R.string.voice_aoede_desc),
                        selected = runtimeState.selectedVoice == VoicePersona.AOEDE,
                        onClick = { onSelectVoice(VoicePersona.AOEDE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_option_aoede"),
                    )
                    VoiceOptionCard(
                        title = stringResource(R.string.voice_leda),
                        subtitle = stringResource(R.string.voice_leda_desc),
                        selected = runtimeState.selectedVoice == VoicePersona.LEDA,
                        onClick = { onSelectVoice(VoicePersona.LEDA) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_option_leda"),
                    )
                    VoiceOptionCard(
                        title = stringResource(R.string.voice_kore),
                        subtitle = stringResource(R.string.voice_kore_desc),
                        selected = runtimeState.selectedVoice == VoicePersona.KORE,
                        onClick = { onSelectVoice(VoicePersona.KORE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_option_kore"),
                    )
                }
            }

            // Wake-Word Engine & Background Service
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(stringResource(R.string.section_wake_word))
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.wake_word_toggle_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VelvetWhite,
                                )
                                Text(
                                    text = stringResource(R.string.wake_word_toggle_sub),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VelvetMuted,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = runtimeState.backgroundWakeEnabled,
                                onCheckedChange = onToggleWakeWord,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = AaiyraRose,
                                    uncheckedThumbColor = VelvetMuted,
                                    uncheckedTrackColor = ObsidianSurfaceHigh,
                                ),
                                modifier = Modifier.testTag("wake_word_switch"),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.wake_sensitivity_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VelvetMuted,
                                )
                                Text(
                                    text = "${(runtimeState.wakeSensitivity * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AaiyraAmber,
                                )
                            }
                            Slider(
                                value = runtimeState.wakeSensitivity,
                                onValueChange = onSensitivityChange,
                                valueRange = 0.15f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AaiyraAmber,
                                    activeTrackColor = AaiyraRose,
                                    inactiveTrackColor = ObsidianSurfaceHigh,
                                ),
                                modifier = Modifier.testTag("wake_sensitivity_slider"),
                            )
                        }

                        PermissionRow(
                            icon = Icons.Rounded.BatterySaver,
                            title = stringResource(R.string.battery_opt_title),
                            subtitle = stringResource(R.string.battery_opt_sub),
                            granted = permissions.isIgnoringBatteryOptimizations,
                            grantedLabel = stringResource(R.string.battery_opt_granted),
                            actionLabel = stringResource(R.string.battery_opt_action),
                            onAction = onRequestBatteryUnrestricted,
                            testTag = "battery_opt_button",
                        )
                    }
                }
            }

            // Runtime Permissions
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(stringResource(R.string.section_permissions))
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PermissionRow(
                            icon = Icons.Rounded.Mic,
                            title = stringResource(R.string.perm_mic_title),
                            subtitle = stringResource(R.string.perm_mic_sub),
                            granted = permissions.hasMicrophone,
                            grantedLabel = stringResource(R.string.perm_granted),
                            actionLabel = stringResource(R.string.perm_grant_action),
                            onAction = { onRequestSinglePermission(android.Manifest.permission.RECORD_AUDIO) },
                            testTag = "perm_mic_button",
                        )
                        PermissionRow(
                            icon = Icons.Rounded.Contacts,
                            title = stringResource(R.string.perm_contacts_title),
                            subtitle = stringResource(R.string.perm_contacts_sub),
                            granted = permissions.hasContacts,
                            grantedLabel = stringResource(R.string.perm_granted),
                            actionLabel = stringResource(R.string.perm_grant_action),
                            onAction = { onRequestSinglePermission(android.Manifest.permission.READ_CONTACTS) },
                            testTag = "perm_contacts_button",
                        )
                        PermissionRow(
                            icon = Icons.Rounded.Call,
                            title = stringResource(R.string.perm_phone_title),
                            subtitle = stringResource(R.string.perm_phone_sub),
                            granted = permissions.hasCallPhone,
                            grantedLabel = stringResource(R.string.perm_granted),
                            actionLabel = stringResource(R.string.perm_grant_action),
                            onAction = { onRequestSinglePermission(android.Manifest.permission.CALL_PHONE) },
                            testTag = "perm_phone_button",
                        )
                        PermissionRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = stringResource(R.string.perm_notif_title),
                            subtitle = stringResource(R.string.perm_notif_sub),
                            granted = permissions.hasNotifications,
                            grantedLabel = stringResource(R.string.perm_granted),
                            actionLabel = stringResource(R.string.perm_grant_action),
                            onAction = {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                    onRequestSinglePermission(android.Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            testTag = "perm_notif_button",
                        )

                        if (!permissions.allCoreGranted) {
                            Button(
                                onClick = onRequestAllPermissions,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AaiyraRose,
                                    contentColor = ObsidianVoid,
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("grant_all_permissions_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.grant_all_permissions),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Native Device Tools Readiness
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(stringResource(R.string.section_device_tools))
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ToolStatusRow(
                            icon = Icons.Rounded.Launch,
                            title = stringResource(R.string.tool_open_app),
                            subtitle = stringResource(R.string.tool_open_app_sub),
                            ready = true,
                        )
                        ToolStatusRow(
                            icon = Icons.Rounded.Call,
                            title = stringResource(R.string.tool_call_contact),
                            subtitle = stringResource(R.string.tool_call_contact_sub),
                            ready = permissions.hasContacts && permissions.hasCallPhone,
                        )
                        ToolStatusRow(
                            icon = Icons.Rounded.Forum,
                            title = stringResource(R.string.tool_whatsapp),
                            subtitle = stringResource(R.string.tool_whatsapp_sub),
                            ready = permissions.hasContacts,
                        )
                        ToolStatusRow(
                            icon = Icons.Rounded.Email,
                            title = stringResource(R.string.tool_gmail),
                            subtitle = stringResource(R.string.tool_gmail_sub),
                            ready = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = VelvetMuted,
    )
}

@Composable
private fun VoiceOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) AaiyraRose.copy(alpha = 0.16f) else ObsidianSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AaiyraRose else ObsidianOutline.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) VelvetWhite else VelvetMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) AaiyraAmber else VelvetMuted.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    grantedLabel: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = if (granted) StatusReady.copy(alpha = 0.14f) else ObsidianSurfaceHigh,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) StatusReady else AaiyraViolet,
                modifier = Modifier
                    .padding(10.dp)
                    .size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = VelvetWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VelvetMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (granted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = StatusReady,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = grantedLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusReady,
                )
            }
        } else {
            Surface(
                color = AaiyraRose.copy(alpha = 0.18f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AaiyraRose.copy(alpha = 0.6f)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onAction)
                    .testTag(testTag),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = VelvetWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ready: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (ready) AaiyraAmber else StatusWarning,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = VelvetWhite,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VelvetMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            color = (if (ready) StatusReady else StatusWarning).copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                text = stringResource(if (ready) R.string.badge_ready else R.string.badge_needs_perm),
                style = MaterialTheme.typography.labelSmall,
                color = if (ready) StatusReady else StatusWarning,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
