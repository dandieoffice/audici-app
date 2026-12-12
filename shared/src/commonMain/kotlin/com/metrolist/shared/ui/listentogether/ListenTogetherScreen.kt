@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.metrolist.shared.ui.listentogether

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.account
import com.metrolist.shared.generated.resources.add
import com.metrolist.shared.generated.resources.advanced
import com.metrolist.shared.generated.resources.approve
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.block
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.connect
import com.metrolist.shared.generated.resources.copy_logs
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.invalid_room_code
import com.metrolist.shared.generated.resources.join_room
import com.metrolist.shared.generated.resources.kick_user
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.listen_together_add_custom_server
import com.metrolist.shared.generated.resources.listen_together_add_queue_title
import com.metrolist.shared.generated.resources.listen_together_add_tracks_to_queue
import com.metrolist.shared.generated.resources.listen_together_auduo_settings
import com.metrolist.shared.generated.resources.listen_together_auto_approval_joins
import com.metrolist.shared.generated.resources.listen_together_auto_approval_suggestions
import com.metrolist.shared.generated.resources.listen_together_auto_approval_suggestions_desc
import com.metrolist.shared.generated.resources.listen_together_became_host
import com.metrolist.shared.generated.resources.listen_together_blocked_by_host
import com.metrolist.shared.generated.resources.listen_together_blocked_users
import com.metrolist.shared.generated.resources.listen_together_blocked_users_count
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.listen_together_chat_edited
import com.metrolist.shared.generated.resources.listen_together_chat_editing
import com.metrolist.shared.generated.resources.listen_together_chat_reply
import com.metrolist.shared.generated.resources.listen_together_chat_replying_to
import com.metrolist.shared.generated.resources.listen_together_chat_empty
import com.metrolist.shared.generated.resources.listen_together_chat_failed
import com.metrolist.shared.generated.resources.listen_together_chat_new_messages
import com.metrolist.shared.generated.resources.listen_together_chat_offline
import com.metrolist.shared.generated.resources.listen_together_chat_placeholder
import com.metrolist.shared.generated.resources.listen_together_chat_retry_send
import com.metrolist.shared.generated.resources.listen_together_chat_send
import com.metrolist.shared.generated.resources.listen_together_chat_sending
import com.metrolist.shared.generated.resources.listen_together_chat_sent
import com.metrolist.shared.generated.resources.duo_session_recap_view_last
import com.metrolist.shared.generated.resources.listen_together_chat_expand
import com.metrolist.shared.generated.resources.listen_together_chat_joined
import com.metrolist.shared.generated.resources.listen_together_chat_left
import com.metrolist.shared.generated.resources.listen_together_chat_mentions_you
import com.metrolist.shared.generated.resources.listen_together_chat_scroll_to_bottom
import com.metrolist.shared.generated.resources.listen_together_chat_title
import com.metrolist.shared.generated.resources.listen_together_code_join_failed
import com.metrolist.shared.generated.resources.listen_together_code_join_success
import com.metrolist.shared.generated.resources.listen_together_connected
import com.metrolist.shared.generated.resources.listen_together_connection_lost_guest
import com.metrolist.shared.generated.resources.listen_together_copy_code
import com.metrolist.shared.generated.resources.listen_together_copy_link
import com.metrolist.shared.generated.resources.listen_together_create_room_title
import com.metrolist.shared.generated.resources.listen_together_custom_server_maintainer
import com.metrolist.shared.generated.resources.listen_together_custom_server_name
import com.metrolist.shared.generated.resources.listen_together_description
import com.metrolist.shared.generated.resources.listen_together_disconnected
import com.metrolist.shared.generated.resources.listen_together_edit_server
import com.metrolist.shared.generated.resources.listen_together_end_session
import com.metrolist.shared.generated.resources.listen_together_enter_code_button
import com.metrolist.shared.generated.resources.listen_together_enter_code_hint
import com.metrolist.shared.generated.resources.listen_together_enter_code_title
import com.metrolist.shared.generated.resources.listen_together_entry_subtitle
import com.metrolist.shared.generated.resources.listen_together_error
import com.metrolist.shared.generated.resources.listen_together_host
import com.metrolist.shared.generated.resources.listen_together_host_action
import com.metrolist.shared.generated.resources.listen_together_host_card_desc
import com.metrolist.shared.generated.resources.listen_together_host_card_title
import com.metrolist.shared.generated.resources.listen_together_host_disconnected
import com.metrolist.shared.generated.resources.listen_together_how_it_works
import com.metrolist.shared.generated.resources.listen_together_how_it_works_body
import com.metrolist.shared.generated.resources.listen_together_how_it_works_bullets
import com.metrolist.shared.generated.resources.listen_together_insecure_server_message
import com.metrolist.shared.generated.resources.listen_together_insecure_server_title
import com.metrolist.shared.generated.resources.listen_together_invalid_server_url
import com.metrolist.shared.generated.resources.listen_together_invitation_leave_message
import com.metrolist.shared.generated.resources.listen_together_invite_code
import com.metrolist.shared.generated.resources.listen_together_join_short
import com.metrolist.shared.generated.resources.listen_together_join_tab
import com.metrolist.shared.generated.resources.listen_together_member_count
import com.metrolist.shared.generated.resources.listen_together_member_offline
import com.metrolist.shared.generated.resources.listen_together_member_online
import com.metrolist.shared.generated.resources.listen_together_members
import com.metrolist.shared.generated.resources.listen_together_member_capacity
import com.metrolist.shared.generated.resources.listen_together_no_approval
import com.metrolist.shared.generated.resources.listen_together_queue_count
import com.metrolist.shared.generated.resources.listen_together_room_host_title
import com.metrolist.shared.generated.resources.listen_together_co_host
import com.metrolist.shared.generated.resources.listen_together_make_co_host
import com.metrolist.shared.generated.resources.listen_together_remove_co_host
import com.metrolist.shared.generated.resources.listen_together_joined_just_now
import com.metrolist.shared.generated.resources.listen_together_joined_minutes_ago
import com.metrolist.shared.generated.resources.listen_together_joined_hours_minutes_ago
import com.metrolist.shared.generated.resources.listen_together_joined_days_ago
import com.metrolist.shared.generated.resources.listen_together_room_settings
import com.metrolist.shared.generated.resources.listen_together_leave
import com.metrolist.shared.generated.resources.listen_together_lobby_code
import com.metrolist.shared.generated.resources.listen_together_log_host_changed
import com.metrolist.shared.generated.resources.listen_together_log_join_rejected
import com.metrolist.shared.generated.resources.listen_together_log_joined_room
import com.metrolist.shared.generated.resources.listen_together_log_kicked_from_room
import com.metrolist.shared.generated.resources.listen_together_log_reconnected_to_room
import com.metrolist.shared.generated.resources.listen_together_log_room_created
import com.metrolist.shared.generated.resources.listen_together_log_server_error
import com.metrolist.shared.generated.resources.listen_together_log_suggestion_received
import com.metrolist.shared.generated.resources.listen_together_log_user_joined
import com.metrolist.shared.generated.resources.listen_together_log_user_left
import com.metrolist.shared.generated.resources.listen_together_log_waiting_for_buffers
import com.metrolist.shared.generated.resources.listen_together_logs
import com.metrolist.shared.generated.resources.listen_together_no_blocked_users
import com.metrolist.shared.generated.resources.listen_together_no_logs
import com.metrolist.shared.generated.resources.listen_together_not_configured
import com.metrolist.shared.generated.resources.listen_together_now_playing
import com.metrolist.shared.generated.resources.listen_together_approve_all_suggestions
import com.metrolist.shared.generated.resources.listen_together_pending_suggestions
import com.metrolist.shared.generated.resources.listen_together_pending_users
import com.metrolist.shared.generated.resources.listen_together_public_room_approval
import com.metrolist.shared.generated.resources.listen_together_public_room_host
import com.metrolist.shared.generated.resources.listen_together_public_rooms
import com.metrolist.shared.generated.resources.listen_together_public_rooms_empty
import com.metrolist.shared.generated.resources.listen_together_require_approval
import com.metrolist.shared.generated.resources.listen_together_require_approval_desc
import com.metrolist.shared.generated.resources.listen_together_queue_added_by
import com.metrolist.shared.generated.resources.listen_together_queue_too_large
import com.metrolist.shared.generated.resources.listen_together_reconnect_hint
import com.metrolist.shared.generated.resources.listen_together_reconnect
import com.metrolist.shared.generated.resources.listen_together_disconnect_session
import com.metrolist.shared.generated.resources.listen_together_delete_session
import com.metrolist.shared.generated.resources.listen_together_old_session_room
import com.metrolist.shared.generated.resources.listen_together_reconnect_timed_out
import com.metrolist.shared.generated.resources.listen_together_room_not_found
import com.metrolist.shared.generated.resources.listen_together_room_full
import com.metrolist.shared.generated.resources.listen_together_session_gone
import com.metrolist.shared.generated.resources.listen_together_reconnecting
import com.metrolist.shared.generated.resources.listen_together_voice_mic_unavailable
import com.metrolist.shared.generated.resources.listen_together_voice_mic_not_found
import com.metrolist.shared.generated.resources.listen_together_server_rejected
import com.metrolist.shared.generated.resources.listen_together_chat_send_failed
import com.metrolist.shared.generated.resources.listen_together_fallback_relay_new_room
import com.metrolist.shared.generated.resources.listen_together_fallback_relay
import com.metrolist.shared.generated.resources.listen_together_room
import com.metrolist.shared.generated.resources.listen_together_room_code
import com.metrolist.shared.generated.resources.listen_together_room_created
import com.metrolist.shared.generated.resources.listen_together_room_name
import com.metrolist.shared.generated.resources.listen_together_room_name_hint
import com.metrolist.shared.generated.resources.listen_together_room_visibility
import com.metrolist.shared.generated.resources.listen_together_server
import com.metrolist.shared.generated.resources.listen_together_server_label
import com.metrolist.shared.generated.resources.listen_together_server_maintainer
import com.metrolist.shared.generated.resources.listen_together_server_name
import com.metrolist.shared.generated.resources.listen_together_server_url
import com.metrolist.shared.generated.resources.listen_together_servers
import com.metrolist.shared.generated.resources.listen_together_settings_description
import com.metrolist.shared.generated.resources.listen_together_share_logs
import com.metrolist.shared.generated.resources.listen_together_submitting_join
import com.metrolist.shared.generated.resources.listen_together_suggest_tracks_to_host
import com.metrolist.shared.generated.resources.listen_together_suggestion_approved
import com.metrolist.shared.generated.resources.listen_together_suggestion_auto_approved
import com.metrolist.shared.generated.resources.listen_together_guest_added_song
import com.metrolist.shared.generated.resources.listen_together_suggestion_rejected
import com.metrolist.shared.generated.resources.listen_together_suggestion_submitted
import com.metrolist.shared.generated.resources.listen_together_suggestion_waiting
import com.metrolist.shared.generated.resources.listen_together_sync_volume
import com.metrolist.shared.generated.resources.listen_together_sync_volume_desc
import com.metrolist.shared.generated.resources.listen_together_track_load_failed
import com.metrolist.shared.generated.resources.listen_together_username_required
import com.metrolist.shared.generated.resources.listen_together_users
import com.metrolist.shared.generated.resources.listen_together_visibility_private
import com.metrolist.shared.generated.resources.listen_together_visibility_public
import com.metrolist.shared.generated.resources.listen_together_voice_headset_hint
import com.metrolist.shared.generated.resources.listen_together_voice_mic_off
import com.metrolist.shared.generated.resources.listen_together_voice_call_title
import com.metrolist.shared.generated.resources.listen_together_voice_connecting
import com.metrolist.shared.generated.resources.listen_together_voice_connected
import com.metrolist.shared.generated.resources.listen_together_voice_failed
import com.metrolist.shared.generated.resources.listen_together_voice_idle
import com.metrolist.shared.generated.resources.listen_together_voice_partner_speaking
import com.metrolist.shared.generated.resources.listen_together_voice_speaker
import com.metrolist.shared.generated.resources.listen_together_voice_earpiece
import com.metrolist.shared.generated.resources.listen_together_voice_end
import com.metrolist.shared.generated.resources.listen_together_voice_mute
import com.metrolist.shared.generated.resources.listen_together_voice_unmute
import com.metrolist.shared.generated.resources.listen_together_voice_mic_on
import com.metrolist.shared.generated.resources.listen_together_voice_mic_permission_denied
import com.metrolist.shared.generated.resources.listen_together_voice_peer_mic_on
import com.metrolist.shared.generated.resources.listen_together_voice_unavailable
import com.metrolist.shared.generated.resources.listen_together_waiting_for_approval
import com.metrolist.shared.generated.resources.listen_together_you_are_blocked
import com.metrolist.shared.generated.resources.not_set
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.reject
import com.metrolist.shared.generated.resources.remove_server
import com.metrolist.shared.generated.resources.replace
import com.metrolist.shared.generated.resources.refresh
import com.metrolist.shared.generated.resources.required
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.scrobble_connecting
import com.metrolist.shared.generated.resources.listen_together_connection_failed
import com.metrolist.shared.generated.resources.server_logs
import com.metrolist.shared.generated.resources.server_logs_desc
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.settings_listen_together_overview
import com.metrolist.shared.generated.resources.settings_room_address_summary
import com.metrolist.shared.generated.resources.settings_room_blocks_summary
import com.metrolist.shared.generated.resources.settings_room_help_summary
import com.metrolist.shared.generated.resources.settings_room_server_summary
import com.metrolist.shared.generated.resources.suggest
import com.metrolist.shared.generated.resources.unblock
import com.metrolist.shared.generated.resources.username
import com.metrolist.shared.generated.resources.username_to_block
import com.metrolist.shared.listentogether.ListenTogetherChatMessage
import com.metrolist.shared.listentogether.AuDuoPartner
import com.metrolist.shared.listentogether.AuDuoVoiceCallState
import com.metrolist.shared.listentogether.ListenTogetherChatStatus
import com.metrolist.shared.listentogether.ListenTogetherConnectionState
import com.metrolist.shared.listentogether.ListenTogetherEvent
import com.metrolist.shared.listentogether.ListenTogetherJoinRequest
import com.metrolist.shared.listentogether.ListenTogetherLogEntry
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.listentogether.ListenTogetherServer
import com.metrolist.shared.listentogether.ListenTogetherSuggestion
import com.metrolist.shared.listentogether.ListenTogetherText
import com.metrolist.shared.listentogether.canManageRoom
import com.metrolist.shared.listentogether.listenTogetherControls
import com.metrolist.shared.listentogether.network.MAX_ROOM_MEMBERS
import com.metrolist.shared.listentogether.network.RejectionReasons
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.Dialog
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.AdaptivePanes
import com.metrolist.shared.ui.navigation.hasRoomForTwoPanes
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.navigation.rememberHingeSplitState
import com.metrolist.shared.ui.settings.SettingsChoice
import com.metrolist.shared.ui.settings.SettingsPageId
import com.metrolist.shared.ui.settings.SettingsPageRegistration
import com.metrolist.shared.ui.settings.SettingsPageScreen
import com.metrolist.shared.ui.settings.SettingsTone
import com.metrolist.shared.ui.settings.SettingsUiRegistryBuilder
import com.metrolist.shared.ui.settings.integrationStatus
import com.metrolist.shared.ui.settings.settingsPageSubtitle
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.toPolygonShape
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.ShareUrls
import com.metrolist.shared.utils.isDesktop
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

private val ButtonRadius = RoundedCornerShape(100.dp)
private val GroupShape = RoundedCornerShape(20.dp)
private val ListenTogetherScreenPadding = 16.dp
private const val ROOM_CODE_LENGTH = 8

private enum class RoomCodeJoinStatus { IDLE, CHECKING, SUCCESS, FAILURE }
private val CompactWidth = 360.dp

@Composable
fun ListenTogetherScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onEventMessage: (message: String, isFailure: Boolean) -> Unit = { _, _ -> },
    bottomInset: Dp = 0.dp,
    onDebugUpload: (() -> Unit)? = null,
    initialRoomCode: String? = null,
    // Platform microphone permission gate. Desktop has no runtime permission
    // prompt, so the default reports granted; Android supplies the system
    // RECORD_AUDIO request. Only called when a voice engine is available.
    onRequestMicrophonePermission: ((Boolean) -> Unit) -> Unit = { onResult -> onResult(true) },
    database: MusicDatabase? = null,
    onShareText: ((String) -> Unit)? = null,
    onShareRecapImage: (suspend (androidx.compose.ui.graphics.ImageBitmap) -> Boolean)? = null,
) {
    if (!Settings.shared.listenTogetherEnabled) {
        LaunchedEffect(Unit) { onNavigateBack?.invoke() }
        return
    }

    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val isInRoom by manager.isInRoom.collectAsState()
    val roomState by manager.roomState.collectAsState()
    val role by manager.role.collectAsState()
    val username by manager.username.collectAsState()
    val serverUrl by manager.serverUrl.collectAsState()
    val connectionState by manager.connectionState.collectAsState()
    val joinRequestPending by manager.joinRequestPending.collectAsState()
    val persistedRoomSession by manager.persistedRoomSession.collectAsState()
    val persistedRoomCode by manager.persistedRoomCode.collectAsState()
    val joinRequestSubmitted by manager.joinRequestSubmitted.collectAsState()
    val pendingJoinRequests by manager.pendingJoinRequests.collectAsState()
    val pendingSuggestions by manager.pendingSuggestions.collectAsState()
    val pendingQueueImport by manager.pendingQueueImport.collectAsState()
    val lastDuoRecap by manager.lastDuoRecap.collectAsState()
    val pendingDuoRecap by manager.pendingDuoRecap.collectAsState()
    var showLastDuoRecap by remember(manager) { mutableStateOf(false) }
    var roomCode by remember(manager, initialRoomCode) { mutableStateOf(initialRoomCode.orEmpty()) }
    var invitationHandled by remember(manager, initialRoomCode) { mutableStateOf(false) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var roomCodeError by remember { mutableStateOf<String?>(null) }
    // Kode yang sedang dicoba dari kotak kode: layar gabung ditahan
    // sebentar sesudah berhasil masuk supaya animasi hijau semua kotak
    // sempat terlihat sebelum pindah ke ruangan.
    var codeJoinAttemptCode by remember(manager) { mutableStateOf<String?>(null) }
    var codeJoinSuccessHoldDone by remember(manager) { mutableStateOf(false) }
    val codeJoinSuccess =
        isInRoom && codeJoinAttemptCode != null &&
            roomState?.roomCode.equals(codeJoinAttemptCode, ignoreCase = true)
    LaunchedEffect(codeJoinSuccess) {
        if (codeJoinSuccess && !codeJoinSuccessHoldDone) {
            delay(1_000)
            codeJoinSuccessHoldDone = true
        }
    }
    var inviteCopyPending by remember(manager) { mutableStateOf(false) }
    val usernameRequired = stringResource(Res.string.listen_together_username_required)
    val invalidRoomCode = stringResource(Res.string.invalid_room_code)
    val copyLinkLabel = stringResource(Res.string.listen_together_copy_link)

    // Buat room dan undang partner favorit: begitu room jadi, tautan undang
    // langsung disalin supaya tinggal ditempel ke chat partner.
    LaunchedEffect(isInRoom, roomState?.roomCode, inviteCopyPending) {
        val code = roomState?.roomCode
        if (inviteCopyPending && isInRoom && code != null) {
            inviteCopyPending = false
            onCopyText(copyLinkLabel, manager.roomLink() ?: ShareUrls.party(code, false))
        }
    }

    ListenTogetherEvents(manager, onEventMessage)

    // Buka halaman AuDuo langsung sambung ulang sesi terakhir.
    LaunchedEffect(manager) { manager.reconnectPersistedSession() }

    if (isInRoom && roomState != null && (!codeJoinSuccess || codeJoinSuccessHoldDone)) {
        ListenTogetherRoomScreen(
            manager = manager,
            roomState = roomState!!,
            role = role,
            connectionState = connectionState,
            pendingJoinRequests = pendingJoinRequests,
            pendingSuggestions = pendingSuggestions,
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            onCopyText = onCopyText,
            bottomInset = bottomInset,
            onRequestMicrophonePermission = onRequestMicrophonePermission,
            database = database,
        )
    } else {
        ListenTogetherCreateJoinScreen(
            manager = manager,
            username = username,
            roomCode = roomCode,
            initialJoinMode = !initialRoomCode.isNullOrBlank(),
            connectionState = connectionState,
            joinRequestPending = joinRequestPending,
            joinRequestSubmitted = joinRequestSubmitted,
            onCancelJoin = manager::cancelJoinRequest,
            oldSessionRoomCode = persistedRoomCode.takeIf { persistedRoomSession },
            onDisconnectSession = manager::disconnectSession,
            onDeleteSession = manager::deleteSession,
            usernameError = usernameError,
            roomCodeError = roomCodeError,
            codeJoinSuccess = codeJoinSuccess,
            onCodeJoinAttempt = { code ->
                codeJoinAttemptCode = code
                codeJoinSuccessHoldDone = false
            },
            onUsernameChange = {
                usernameError = null
                manager.setUsername(it)
            },
            onRoomCodeChange = {
                roomCodeError = null
                roomCode = it.filter { char -> char.isLetterOrDigit() }.take(ROOM_CODE_LENGTH).uppercase()
            },
            onCreateRoom = { visibility, requireApproval, roomName ->
                codeJoinAttemptCode = null
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else {
                    manager.createRoom(visibility, requireApproval, roomName)
                }
            },
            onJoinPublicRoom = { code ->
                codeJoinAttemptCode = null
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else {
                    manager.joinRoom(code)
                }
            },
            onJoinRoom = {
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else if (roomCode.length == ROOM_CODE_LENGTH) {
                    manager.joinRoom(roomCode)
                } else {
                    roomCodeError = invalidRoomCode
                }
            },
            onQuickJoinPartner = { partner ->
                codeJoinAttemptCode = null
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else {
                    manager.quickJoinPartner(partner)
                }
            },
            onCreateAndInvitePartner = {
                codeJoinAttemptCode = null
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else if (manager.createRoom()) {
                    inviteCopyPending = true
                }
            },
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            bottomInset = bottomInset,
            onDebugUpload = onDebugUpload,
            hasLastDuoRecap = lastDuoRecap != null,
            onViewLastDuoRecap = { showLastDuoRecap = true },
        )
    }

    val recapToShow = pendingDuoRecap ?: lastDuoRecap.takeIf { showLastDuoRecap }
    if (recapToShow != null) {
        DuoSessionRecapDialog(
            recap = recapToShow,
            onDismiss = {
                showLastDuoRecap = false
                manager.dismissPendingDuoRecap()
            },
            onShareText = onShareText,
            onShareImage = onShareRecapImage,
        )
    }

    val currentRoomCode = roomState?.roomCode
    if (
        isInRoom && currentRoomCode != null && !initialRoomCode.isNullOrBlank() &&
        !initialRoomCode.equals(currentRoomCode, ignoreCase = true) && !invitationHandled
    ) {
        AlertDialog(
            onDismissRequest = { invitationHandled = true },
            title = { Text(stringResource(Res.string.join_room), maxLines = 1, softWrap = false) },
            text = {
                Text(stringResource(Res.string.listen_together_invitation_leave_message, currentRoomCode, initialRoomCode))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        invitationHandled = true
                        manager.leaveRoom()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.listen_together_leave)) }
            },
            dismissButton = {
                TextButton(onClick = { invitationHandled = true }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    } else if (isInRoom && pendingQueueImport != null) {
        val pending = pendingQueueImport!!
        val isHost = role.canManageRoom
        AlertDialog(
            onDismissRequest = manager::cancelQueueImport,
            title = { Text(stringResource(Res.string.listen_together_add_queue_title, pending.title)) },
            text = {
                Text(
                    if (isHost) {
                        pluralStringResource(
                            Res.plurals.listen_together_add_tracks_to_queue,
                            pending.songs.size,
                            pending.songs.size,
                        )
                    } else {
                        pluralStringResource(
                            Res.plurals.listen_together_suggest_tracks_to_host,
                            pending.songs.size,
                            pending.songs.size,
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = manager::addPendingQueueImport, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(if (isHost) Res.string.add else Res.string.suggest))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = manager::cancelQueueImport,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.cancel)) }
                    TextButton(
                        enabled = isHost,
                        onClick = manager::replaceWithPendingQueueImport,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.replace)) }
                }
            },
        )
    }
}

@Composable
fun ListenTogetherSettingsScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    onNavigateToServer: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onNavigateToLogs: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    var showHelp by remember { mutableStateOf(false) }
    val page = listenTogetherSettingsPage(manager, onNavigateToServer, onNavigateToBlockedUsers, onNavigateToLogs) { showHelp = true }
    SettingsPageScreen(
        page = page,
        onNavigateBack = onNavigateBack,
        bottomContentPadding = bottomInset,
    )
    PopupVisibility(visible = showHelp && Settings.shared.listenTogetherEnabled) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(Res.string.listen_together_how_it_works)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(Res.string.listen_together_how_it_works_body))
                    Text(stringResource(Res.string.listen_together_how_it_works_bullets))
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.ok))
                }
            },
        )
    }
}

@Composable
internal fun listenTogetherSettingsPage(
    manager: ListenTogetherManager,
    onNavigateToServer: () -> Unit = {},
    onNavigateToBlockedUsers: () -> Unit = {},
    onNavigateToLogs: () -> Unit = {},
    onShowHelp: () -> Unit = {},
): SettingsPageRegistration {
    val username = manager.username.collectAsState().value
    val serverUrl = manager.serverUrl.collectAsState().value
    val servers = manager.servers.collectAsState().value
    val blockedUsers = manager.blockedUsernames.collectAsState().value
    val autoApproveJoinRequests = manager.autoApproveJoinRequests.collectAsState().value
    val autoApproveSongSuggestions = manager.autoApproveSongSuggestions.collectAsState().value
    val syncHostVolume = manager.syncHostVolume.collectAsState().value
    val role = manager.role.collectAsState().value
    val inRoom = manager.isInRoom.collectAsState().value
    val enabled = Settings.shared.listenTogetherEnabled
    val settingsEnabled = listenTogetherControls(enabled, role, inRoom).settingsEnabled
    val builder = SettingsUiRegistryBuilder()
    builder.page(
        id = SettingsPageId.LISTEN_TOGETHER,
        title = stringResource(Res.string.listen_together),
        subtitle = settingsPageSubtitle(stringResource(Res.string.settings_listen_together_overview), integrationStatus(enabled, username)),
        icon = MetrolistIcons.Outlined.Headphones,
        tone = SettingsTone.BLUE,
    ) {
        group("listenTogetherMaster", "") {
            mainSwitch(
                id = "listenTogetherEnabled",
                title = stringResource(Res.string.listen_together),
                checked = enabled,
                description = stringResource(Res.string.listen_together_description),
                onCheckedChange = manager::setEnabled,
            )
        }
        group("listenTogetherAccount", stringResource(Res.string.account), enabled = enabled) {
            text(
                id = "listenTogetherUsername",
                title = stringResource(Res.string.username),
                description = username.ifBlank { stringResource(Res.string.not_set) },
                value = username,
                onValueChange = manager::setUsername,
            )
            choice(
                id = "listenTogetherServer",
                title = stringResource(Res.string.listen_together_server),
                valueLabel = servers.firstOrNull { it.url == serverUrl }?.let { serverName(it) } ?: serverUrl,
                choices =
                    servers.map {
                        SettingsChoice(
                            it.url,
                            stringResource(Res.string.listen_together_server_label, serverName(it), stringResource(it.location)),
                        )
                    },
                selectedChoiceId = serverUrl,
                onChoiceSelected = manager::setServerUrl,
                description = stringResource(Res.string.settings_room_server_summary),
            )
        }
        group("listenTogetherSettings", stringResource(Res.string.settings), enabled = settingsEnabled) {
            switch(
                id = "listenTogetherAutoApproveJoins",
                title = stringResource(Res.string.listen_together_auto_approval_joins),
                checked = autoApproveJoinRequests,
                onCheckedChange = manager::setAutoApproveJoinRequests,
            )
            switch(
                id = "listenTogetherAutoApproveSuggestions",
                title = stringResource(Res.string.listen_together_auto_approval_suggestions),
                description = stringResource(Res.string.listen_together_auto_approval_suggestions_desc),
                checked = autoApproveSongSuggestions,
                onCheckedChange = manager::setAutoApproveSongSuggestions,
            )
            switch(
                id = "listenTogetherSyncVolume",
                title = stringResource(Res.string.listen_together_sync_volume),
                description = stringResource(Res.string.listen_together_sync_volume_desc),
                checked = syncHostVolume,
                onCheckedChange = manager::setSyncHostVolume,
            )
            action(
                id = "listenTogetherBlockedUsers",
                title = stringResource(Res.string.listen_together_blocked_users),
                description =
                    settingsPageSubtitle(
                        stringResource(Res.string.settings_room_blocks_summary),
                        blockedUsers.size.takeIf { it > 0 }?.let {
                            pluralStringResource(Res.plurals.listen_together_blocked_users_count, it, it)
                        },
                    ),
                onClick = onNavigateToBlockedUsers,
            )
            action(
                id = "listenTogetherHelp",
                title = stringResource(Res.string.listen_together_how_it_works),
                description = stringResource(Res.string.settings_room_help_summary),
            ) { onShowHelp() }
        }
        group("listenTogetherAdvanced", stringResource(Res.string.advanced), enabled = settingsEnabled) {
            action(
                id = "listenTogetherServerUrl",
                title = stringResource(Res.string.listen_together_server_url),
                description = settingsPageSubtitle(stringResource(Res.string.settings_room_address_summary), serverUrl),
                onClick = onNavigateToServer,
            )
            action(
                id = "listenTogetherLogs",
                title = stringResource(Res.string.server_logs),
                description = stringResource(Res.string.server_logs_desc),
                onClick = onNavigateToLogs,
            )
        }
    }
    return builder.build().pages.single()
}

@Composable
fun ListenTogetherServerScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    if (!Settings.shared.listenTogetherEnabled) {
        LaunchedEffect(Unit) { onNavigateBack() }
        return
    }

    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val servers by manager.servers.collectAsState()
    val selectedServerUrl by manager.serverUrl.collectAsState()
    var showCustomServerDialog by remember { mutableStateOf(false) }
    var pendingUnencryptedServer by remember { mutableStateOf<String?>(null) }
    var editingServer by remember { mutableStateOf<ListenTogetherServer?>(null) }

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together_server),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                modifier = Modifier.navigationPopupSource(),
                onClick = { showCustomServerDialog = true },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(Res.string.listen_together_add_custom_server)) },
            )
        },
    ) {
        SettingsSubScreenGroup(title = stringResource(Res.string.listen_together_servers)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                servers.forEach { server ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = GroupShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        ServerRow(
                            server = server,
                            selected = server.url == selectedServerUrl,
                            onClick = {
                                if (server.url.startsWith("ws://", ignoreCase = true)) {
                                    pendingUnencryptedServer = server.url
                                } else {
                                    manager.setServerUrl(server.url)
                                }
                            },
                            onEdit = if (server.isCustom) ({ editingServer = server }) else null,
                            onRemove =
                                if (server.isCustom) {
                                    { manager.removeCustomServer(server.url) }
                                } else {
                                    null
                                },
                        )
                    }
                }
            }
        }
    }

    PopupVisibility(visible = showCustomServerDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.listen_together_add_custom_server),
            label = stringResource(Res.string.listen_together_server_url),
            value = "",
            confirmText = stringResource(Res.string.save),
            isValid = ::isAllowedListenTogetherServerUrl,
            errorMessage = stringResource(Res.string.listen_together_invalid_server_url),
            onDismiss = { showCustomServerDialog = false },
            onConfirm = {
                if (it.startsWith("ws://", ignoreCase = true)) {
                    pendingUnencryptedServer = it
                } else {
                    manager.addCustomServer(it)
                    showCustomServerDialog = false
                }
            },
        )
    }
    pendingUnencryptedServer?.let { url ->
        AlertDialog(
            onDismissRequest = { pendingUnencryptedServer = null },
            title = { Text(stringResource(Res.string.listen_together_insecure_server_title)) },
            text = { Text(stringResource(Res.string.listen_together_insecure_server_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (showCustomServerDialog) {
                            manager.addCustomServer(url)
                        } else {
                            manager.setServerUrl(url)
                        }
                        pendingUnencryptedServer = null
                        showCustomServerDialog = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(if (showCustomServerDialog) Res.string.save else Res.string.connect)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnencryptedServer = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
    editingServer?.let { server ->
        val name = remember(server.url) { TextFieldState(server.name.orEmpty()) }
        val operator = remember(server.url) { TextFieldState(server.operator.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingServer = null },
            title = { Text(stringResource(Res.string.listen_together_edit_server)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        state = name,
                        label = { Text(stringResource(Res.string.listen_together_server_name)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                    OutlinedTextField(
                        state = operator,
                        label = { Text(stringResource(Res.string.listen_together_server_maintainer)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.text.isNotBlank() && operator.text.isNotBlank(),
                    onClick = {
                        if (manager.updateCustomServerMetadata(server.url, name.text.toString(), operator.text.toString())) {
                            editingServer =
                                null
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingServer = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

@Composable
fun ListenTogetherBlockedUsersScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    if (!Settings.shared.listenTogetherEnabled) {
        LaunchedEffect(Unit) { onNavigateBack() }
        return
    }

    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val blockedUsers by manager.blockedUsernames.collectAsState()
    var showBlockDialog by remember { mutableStateOf(false) }

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together_blocked_users),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                modifier = Modifier.navigationPopupSource(),
                onClick = { showBlockDialog = true },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(Res.string.block)) },
            )
        },
    ) {
        if (blockedUsers.isEmpty()) {
            Text(
                text = stringResource(Res.string.listen_together_no_blocked_users),
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SettingsSubScreenGroup(
                title = stringResource(Res.string.listen_together_users),
                items =
                    blockedUsers.sorted().map { username ->
                        SettingsSubScreenItem(
                            title = username,
                            trailingContent = {
                                IconButton(onClick = { manager.unblockUser(username) }, shapes = IconButtonDefaults.shapes()) {
                                    Icon(MetrolistIcons.Rounded.LockOpen, contentDescription = stringResource(Res.string.unblock))
                                }
                            },
                        )
                    },
            )
        }
    }

    PopupVisibility(visible = showBlockDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.block),
            label = stringResource(Res.string.username_to_block),
            value = "",
            confirmText = stringResource(Res.string.block),
            onDismiss = { showBlockDialog = false },
            onConfirm = {
                manager.blockUser(it)
                showBlockDialog = false
            },
        )
    }
}

@Composable
fun ListenTogetherLogsScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onShareText: ((String) -> Unit)? = null,
    bottomInset: Dp = 0.dp,
) {
    if (!Settings.shared.listenTogetherEnabled) {
        LaunchedEffect(Unit) { onNavigateBack() }
        return
    }

    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val logs by manager.logs.collectAsState()
    val logText = remember(logs) { logs.toShareText() }
    val logScrollState = rememberScrollState()

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together_logs),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { manager.clearLogs() },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Filled.Close, contentDescription = null) },
                text = { Text(stringResource(Res.string.clear)) },
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            onShareText?.let { shareText ->
                Button(
                    onClick = { shareText(logText) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(MetrolistIcons.Outlined.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.listen_together_share_logs))
                }
            }
            val logsLabel = stringResource(Res.string.listen_together_logs)
            IconButton(
                onClick = { onCopyText(logsLabel, logText) },
                modifier = Modifier.size(48.dp),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(MetrolistIcons.Default.ContentCopy, contentDescription = stringResource(Res.string.copy_logs))
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            shape = GroupShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Text(
                text = logText.ifBlank { stringResource(Res.string.listen_together_no_logs) },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                        .verticalScrollWithDrag(logScrollState),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ListenTogetherCreateJoinScreen(
    manager: ListenTogetherManager,
    username: String,
    roomCode: String,
    initialJoinMode: Boolean,
    connectionState: ListenTogetherConnectionState,
    joinRequestPending: Boolean,
    joinRequestSubmitted: Boolean,
    onCancelJoin: () -> Unit,
    oldSessionRoomCode: String?,
    onDisconnectSession: () -> Unit,
    onDeleteSession: () -> Unit,
    usernameError: String?,
    roomCodeError: String?,
    codeJoinSuccess: Boolean,
    onCodeJoinAttempt: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onRoomCodeChange: (String) -> Unit,
    onCreateRoom: (visibility: String, requireApproval: Boolean, roomName: String?) -> Unit,
    onJoinRoom: () -> Unit,
    onJoinPublicRoom: (String) -> Unit,
    onQuickJoinPartner: (AuDuoPartner) -> Unit,
    onCreateAndInvitePartner: () -> Unit,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    bottomInset: Dp,
    onDebugUpload: (() -> Unit)?,
    hasLastDuoRecap: Boolean = false,
    onViewLastDuoRecap: () -> Unit = {},
) {
    // Buat/gabung ruang tidak dikunci status menghubungkan ulang sesi lama:
    // manajer membuang sesi lama begitu permintaan room baru masuk.
    val enabled = !joinRequestPending
    var joinMode by remember(initialJoinMode) { mutableStateOf(initialJoinMode) }
    var showUsernameDialog by remember { mutableStateOf(false) }
    val publicRooms by manager.publicRooms.collectAsState()
    // Room baru bawaan privat (persetujuan nyala); publik bawaan tanpa acc.
    // Host bebas mengubah sakelarnya sesudah memilih visibilitas.
    var createVisibility by remember { mutableStateOf("private") }
    var createRequireApproval by remember { mutableStateOf(true) }
    var createRoomName by remember { mutableStateOf("") }
    // Kotak kode disembunyikan dulu di balik tombol Masukkan kode.
    // Kode dari tautan undangan langsung membuka kotaknya.
    var showRoomCodeInput by remember { mutableStateOf(roomCode.isNotBlank()) }
    var attemptedRoomCode by remember { mutableStateOf<String?>(null) }
    var roomCodeJoinStatus by remember { mutableStateOf(RoomCodeJoinStatus.IDLE) }
    var wasJoinRequestPending by remember { mutableStateOf(false) }
    val isInRoom by manager.isInRoom.collectAsState()
    val effectiveRoomCodeJoinStatus =
        if (codeJoinSuccess) RoomCodeJoinStatus.SUCCESS else roomCodeJoinStatus

    // Selesai ketik 8 karakter langsung dicoba gabung otomatis:
    // berhasil semua kotak hijau, gagal semua kotak merah.
    LaunchedEffect(
        roomCode,
        joinMode,
        showRoomCodeInput,
        username,
        joinRequestPending,
        attemptedRoomCode,
    ) {
        if (!joinMode || !showRoomCodeInput) return@LaunchedEffect
        if (roomCode.length < ROOM_CODE_LENGTH) {
            attemptedRoomCode = null
            if (roomCodeJoinStatus != RoomCodeJoinStatus.IDLE) {
                roomCodeJoinStatus = RoomCodeJoinStatus.IDLE
            }
            return@LaunchedEffect
        }
        if (attemptedRoomCode == roomCode || joinRequestPending || isInRoom) {
            return@LaunchedEffect
        }
        if (username.isBlank()) {
            showUsernameDialog = true
            return@LaunchedEffect
        }
        // Digit terakhir sempat terlihat dulu sebelum percobaan jalan.
        delay(350)
        attemptedRoomCode = roomCode
        roomCodeJoinStatus = RoomCodeJoinStatus.CHECKING
        onCodeJoinAttempt(roomCode)
        onJoinRoom()
    }

    // Percobaan selesai tanpa masuk ruangan berarti gagal (kode salah,
    // ditolak host, ruangan penuh, atau waktu habis).
    LaunchedEffect(joinRequestPending, isInRoom) {
        if (wasJoinRequestPending && !joinRequestPending && !isInRoom &&
            attemptedRoomCode != null
        ) {
            roomCodeJoinStatus = RoomCodeJoinStatus.FAILURE
        }
        wasJoinRequestPending = joinRequestPending
    }
    LaunchedEffect(codeJoinSuccess) {
        if (codeJoinSuccess) roomCodeJoinStatus = RoomCodeJoinStatus.SUCCESS
    }

    // Daftar room publik autorefresh tiap 5 detik selama layar gabung
    // tampil, jadi room publik baru langsung muncul tanpa refresh manual.
    LaunchedEffect(joinMode) {
        while (joinMode) {
            manager.requestPublicRooms()
            delay(5_000)
        }
    }

    PopupVisibility(visible = showUsernameDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.username),
            label = stringResource(Res.string.username),
            value = username,
            confirmText = stringResource(Res.string.save),
            onDismiss = { showUsernameDialog = false },
            onConfirm = {
                onUsernameChange(it)
                showUsernameDialog = false
            },
        )
    }

    ListenTogetherScaffold(
        onNavigateBack = onNavigateBack,
        title = "",
    ) { paddingValues ->
        val hingeSplit = rememberHingeSplitState()
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .then(hingeSplit.modifier),
        ) {
            val twoPane = hasRoomForTwoPanes(maxWidth, maxHeight) || hingeSplit.splitsPanes
            val paneWidth = if (twoPane) maxWidth / 2 else maxWidth
            val compact = paneWidth < CompactWidth
            val listPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 8.dp,
                    bottom = 24.dp + bottomInset,
                )

            val headerItems: LazyListScope.() -> Unit = {
                item {
                    HeroHeader(compact = compact, onIconDoubleTap = onDebugUpload)
                }
                item {
                    HostJoinTabs(
                        joinSelected = joinMode,
                        onSelectHost = { joinMode = false },
                        onSelectJoin = { joinMode = true },
                    )
                }
                if (hasLastDuoRecap) {
                    item {
                        OutlinedButton(
                            onClick = onViewLastDuoRecap,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(Res.string.duo_session_recap_view_last),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                if (oldSessionRoomCode != null) {
                    item {
                        OldSessionCard(
                            roomCode = oldSessionRoomCode,
                            connectionState = connectionState,
                            onDisconnectSession = onDisconnectSession,
                            onDeleteSession = onDeleteSession,
                        )
                    }
                }
            }
            val formItems: LazyListScope.() -> Unit = {
                item {
                    AuDuoFavoritePartnerCard(
                        manager = manager,
                        enabled = enabled,
                        onQuickJoin = onQuickJoinPartner,
                        onCreateAndInvite = onCreateAndInvitePartner,
                    )
                }
                if (joinMode) {
                    item {
                        TabHeading(
                            title = stringResource(Res.string.listen_together_enter_code_title),
                            hint = stringResource(Res.string.listen_together_enter_code_hint),
                        )
                    }
                    item {
                        UsernameRow(
                            username = username,
                            error = usernameError,
                            onEdit = { showUsernameDialog = true },
                        )
                    }
                    item {
                        AnimatedVisibility(
                            visible = !showRoomCodeInput,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            ExpressiveButton(
                                onClick = { showRoomCodeInput = true },
                                enabled = enabled,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    stringResource(Res.string.listen_together_enter_code_button),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    item {
                        AnimatedVisibility(
                            visible = showRoomCodeInput,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            RoomCodeInput(
                                value = roomCode,
                                onValueChange = onRoomCodeChange,
                                error = roomCodeError,
                                large = true,
                                status = effectiveRoomCodeJoinStatus,
                                autoFocus = true,
                                enabled =
                                    enabled &&
                                        effectiveRoomCodeJoinStatus != RoomCodeJoinStatus.CHECKING &&
                                        effectiveRoomCodeJoinStatus != RoomCodeJoinStatus.SUCCESS,
                            )
                        }
                    }
                    item {
                        AnimatedVisibility(
                            visible =
                                showRoomCodeInput &&
                                    effectiveRoomCodeJoinStatus == RoomCodeJoinStatus.FAILURE,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            ExpressiveButton(
                                onClick = {
                                    // Percobaan ulang kode yang sama.
                                    attemptedRoomCode = null
                                    roomCodeJoinStatus = RoomCodeJoinStatus.IDLE
                                },
                                enabled = enabled,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(Res.string.join_room), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionTitle(stringResource(Res.string.listen_together_public_rooms))
                            TextButton(
                                onClick = manager::requestPublicRooms,
                                enabled = enabled,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                                Text(
                                    stringResource(Res.string.refresh),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    if (publicRooms.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(Res.string.listen_together_public_rooms_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    } else {
                        publicRooms.forEach { room ->
                            item {
                                PublicRoomCard(
                                    hostName = room.hostName,
                                    roomName = room.roomName.orEmpty(),
                                    memberCount = room.memberCount,
                                    currentTrackTitle = room.currentTrackTitle.orEmpty(),
                                    requireApproval = room.requireApproval,
                                    enabled = enabled,
                                    onJoin = { onJoinPublicRoom(room.roomCode) },
                                )
                            }
                        }
                    }
                } else {
                    item {
                        TabHeading(
                            title = stringResource(Res.string.listen_together_host_card_title),
                            hint = stringResource(Res.string.listen_together_host_card_desc),
                        )
                    }
                    item {
                        UsernameRow(
                            username = username,
                            error = usernameError,
                            onEdit = { showUsernameDialog = true },
                        )
                    }
                    item {
                        RoomPrivacyControls(
                            visibility = createVisibility,
                            requireApproval = createRequireApproval,
                            roomName = createRoomName,
                            enabled = enabled,
                            onVisibilityChange = { visibility ->
                                createVisibility = visibility
                                // Ikuti bawaan visibilitasnya; host tetap
                                // bisa membalik sakelarnya sesudah ini.
                                createRequireApproval = visibility == "private"
                            },
                            onRequireApprovalChange = { createRequireApproval = it },
                            onRoomNameChange = { createRoomName = it },
                        )
                    }
                    item {
                        ExpressiveButton(
                            onClick = {
                                onCreateRoom(
                                    createVisibility,
                                    createRequireApproval,
                                    createRoomName.trim().ifBlank { null },
                                )
                            },
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(Res.string.listen_together_create_room_title), maxLines = 1, softWrap = false)
                        }
                    }
                }
                item {
                    JoinStatusText(connectionState, joinRequestPending, joinRequestSubmitted)
                }
                if (joinRequestPending) {
                    item {
                        TextButton(
                            onClick = {
                                attemptedRoomCode = null
                                roomCodeJoinStatus = RoomCodeJoinStatus.IDLE
                                onCancelJoin()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(Res.string.cancel))
                        }
                    }
                }
                item {
                    SettingsNavigationCard(onClick = onNavigateToSettings)
                }
            }

            if (twoPane) {
                AdaptivePanes(
                    firstPane = {
                        DragScrollableColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) { headerItems() }
                    },
                    secondPane = {
                        DragScrollableColumn(
                            modifier = Modifier.fillMaxSize().imePadding(),
                            contentPadding = listPadding,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) { formItems() }
                    },
                    modifier = Modifier.fillMaxSize(),
                    firstPaneWidth = null,
                    spacing = 0.dp,
                )
            } else {
                DragScrollableColumn(
                    modifier = Modifier.fillMaxSize().imePadding(),
                    contentPadding = listPadding,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    headerItems()
                    formItems()
                }
            }
        }
    }
}


/**
 * Kartu sesi lama: status menghubungkan ulang tidak boleh ngegantung.
 * User bisa putuskan sesi (berhenti menyambung ulang) atau hapus sesi
 * (buang yang tersimpan), dan tombol buat/gabung ruang tetap hidup.
 */
@Composable
private fun OldSessionCard(
    roomCode: String,
    connectionState: ListenTogetherConnectionState,
    onDisconnectSession: () -> Unit,
    onDeleteSession: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(colorScheme.surfaceContainer)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE0B040)),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text =
                        when (connectionState) {
                            ListenTogetherConnectionState.RECONNECTING,
                            ListenTogetherConnectionState.CONNECTING,
                            -> stringResource(Res.string.listen_together_reconnecting)

                            ListenTogetherConnectionState.ERROR ->
                                stringResource(Res.string.listen_together_reconnect_timed_out)

                            else -> stringResource(Res.string.listen_together_old_session_room, roomCode)
                        },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (connectionState == ListenTogetherConnectionState.RECONNECTING ||
                    connectionState == ListenTogetherConnectionState.CONNECTING
                ) {
                    Text(
                        text = stringResource(Res.string.listen_together_old_session_room, roomCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onDisconnectSession,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = ButtonRadius,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                    ),
            ) {
                Text(stringResource(Res.string.listen_together_disconnect_session), maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onDeleteSession,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = ButtonRadius,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.error),
                border = BorderStroke(1.5.dp, colorScheme.error.copy(alpha = 0.7f)),
            ) {
                Text(stringResource(Res.string.listen_together_delete_session), maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun TabHeading(
    title: String,
    hint: String,
) {
    Column(
        modifier = Modifier.padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExpressiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = ButtonDefaults.MediumContainerHeight,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight).tvFocusHighlight(CircleShape),
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors = colors,
        // Padding medium memaksa tinggi 56 walau minHeight lebih kecil,
        // jadi tombol ringkas (kartu suara) pakai padding bawaan.
        contentPadding =
            if (minHeight < ButtonDefaults.MediumContainerHeight) {
                ButtonDefaults.ContentPadding
            } else {
                ButtonDefaults.MediumContentPadding
            },
    ) {
        ProvideTextStyle(MaterialTheme.typography.titleMedium) { content() }
    }
}

@Composable
private fun ExpressiveOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).tvFocusHighlight(CircleShape),
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
    }
}

@Composable
private fun HeroHeader(
    compact: Boolean,
    onIconDoubleTap: (() -> Unit)?,
) {
    val cookie = MaterialShapes.Cookie9Sided.toPolygonShape()
    val currentDoubleTap by rememberUpdatedState(onIconDoubleTap)
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together).replaceFirst(' ', '\n'),
                style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = if (compact) 30.sp else 36.sp,
            )
            Text(
                text = stringResource(Res.string.listen_together_entry_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier =
                Modifier
                    .size(if (compact) 64.dp else 80.dp)
                    .clip(cookie)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { currentDoubleTap?.invoke() })
                    },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MetrolistIcons.Outlined.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(if (compact) 32.dp else 40.dp),
            )
        }
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun UsernameRow(
    username: String,
    error: String?,
    onEdit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            username
                                .firstOrNull()
                                ?.uppercaseChar()
                                ?.toString()
                                .orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = username.ifBlank { stringResource(Res.string.not_set) },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(Res.string.username),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = ButtonDefaults.MinHeight).tvFocusHighlight(CircleShape),
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                    Text(
                        text = stringResource(Res.string.edit),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        error?.let { ErrorText(it) }
    }
}

@Composable
private fun JoinStatusText(
    connectionState: ListenTogetherConnectionState,
    joinRequestPending: Boolean,
    joinRequestSubmitted: Boolean,
) {
    val statusText =
        when {
            connectionState == ListenTogetherConnectionState.CONNECTING -> stringResource(Res.string.scrobble_connecting)
            connectionState == ListenTogetherConnectionState.RECONNECTING -> stringResource(Res.string.listen_together_reconnecting)
            connectionState == ListenTogetherConnectionState.ERROR -> stringResource(Res.string.listen_together_error)
            joinRequestSubmitted -> stringResource(Res.string.listen_together_waiting_for_approval)
            joinRequestPending -> stringResource(Res.string.listen_together_submitting_join)
            else -> null
        }
    statusText?.let {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (joinRequestPending) {
                LoadingIndicator(modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun HostJoinTabs(
    joinSelected: Boolean,
    onSelectHost: () -> Unit,
    onSelectJoin: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ExpressiveTab(
            text = stringResource(Res.string.listen_together_host_action),
            selected = !joinSelected,
            onClick = onSelectHost,
            modifier = Modifier.weight(1f),
        )
        ExpressiveTab(
            text = stringResource(Res.string.listen_together_join_tab),
            selected = joinSelected,
            onClick = onSelectJoin,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ExpressiveTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        shapes =
            ToggleButtonShapes(
                shape = ToggleButtonDefaults.shape,
                pressedShape = ToggleButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight).pressedShape,
                checkedShape = ToggleButtonDefaults.shape,
            ),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        modifier =
            modifier
                .heightIn(
                    min = ButtonDefaults.MediumContainerHeight,
                ).tvFocusHighlight(CircleShape)
                .clip(ToggleButtonDefaults.shape),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun RoomCodeInput(
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    large: Boolean = false,
    length: Int = ROOM_CODE_LENGTH,
    status: RoomCodeJoinStatus = RoomCodeJoinStatus.IDLE,
    autoFocus: Boolean = false,
    enabled: Boolean = true,
) {
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (text != latestValue) latestOnValueChange(text)
        }
    }

    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus, enabled) {
        if (autoFocus && enabled) {
            // Kotak baru muncul dari tombol: langsung fokus biar keyboard
            // naik tanpa ketuk lagi.
            runCatching { focusRequester.requestFocus() }
        }
    }
    // Gagal: semua kotak goyang sekali.
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(status) {
        if (status == RoomCodeJoinStatus.FAILURE) {
            for (offset in listOf(-10f, 10f, -7f, 7f, -3f, 0f)) {
                shakeOffset.animateTo(offset, tween(durationMillis = 45))
            }
        } else {
            shakeOffset.snapTo(0f)
        }
    }
    val label = stringResource(Res.string.listen_together_lobby_code)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    // The platform scrolls the hidden input rectangle; reveal the visible code cells instead.
    LaunchedEffect(focused, imeBottom) {
        if (focused) bringIntoViewRequester.bringIntoView()
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compact = maxWidth < 320.dp
        val cellSpacing =
            if (compact) {
                4.dp
            } else if (large) {
                8.dp
            } else {
                6.dp
            }
        val cellHeight =
            if (compact) {
                48.dp
            } else if (large) {
                60.dp
            } else {
                52.dp
            }
        val cellStyle =
            if (large && !compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium
        Column(
            modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicTextField(
                state = textFieldState,
                enabled = enabled,
                inputTransformation =
                    InputTransformation.byValue { _, proposed ->
                        proposed
                            .filter { it.isLetterOrDigit() }
                            .take(ROOM_CODE_LENGTH)
                            .toString()
                            .uppercase()
                    },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done,
                    ),
                cursorBrush = SolidColor(Color.Transparent),
                textStyle = TextStyle(color = Color.Transparent, fontFamily = FontFamily.Monospace),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = label },
                decorator = { innerTextField ->
                    Box {
                        Box(modifier = Modifier.size(1.dp).alpha(0f)) { innerTextField() }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                            horizontalArrangement = Arrangement.spacedBy(cellSpacing),
                        ) {
                            repeat(length) { index ->
                                val isActive = focused && index == value.length.coerceAtMost(length - 1)
                                val successGreen = Color(0xFF22C55E)
                                val failureRed = MaterialTheme.colorScheme.error
                                // Berhasil hijau semua, gagal merah semua,
                                // berurutan per kotak biar kelihatan animasinya.
                                val borderColor by animateColorAsState(
                                    targetValue =
                                        when (status) {
                                            RoomCodeJoinStatus.SUCCESS -> successGreen
                                            RoomCodeJoinStatus.FAILURE -> failureRed
                                            RoomCodeJoinStatus.CHECKING -> MaterialTheme.colorScheme.primary
                                            RoomCodeJoinStatus.IDLE ->
                                                when {
                                                    error != null -> failureRed
                                                    isActive || index < value.length ->
                                                        MaterialTheme.colorScheme.primary

                                                    else -> MaterialTheme.colorScheme.outlineVariant
                                                }
                                        },
                                    animationSpec = tween(durationMillis = 280, delayMillis = index * 45),
                                    label = "roomCodeBorder",
                                )
                                val backgroundColor by animateColorAsState(
                                    targetValue =
                                        when (status) {
                                            RoomCodeJoinStatus.SUCCESS -> successGreen
                                            RoomCodeJoinStatus.FAILURE -> failureRed
                                            RoomCodeJoinStatus.CHECKING ->
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

                                            RoomCodeJoinStatus.IDLE ->
                                                if (isActive) {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                } else {
                                                    Color.Transparent
                                                }
                                        },
                                    animationSpec = tween(durationMillis = 280, delayMillis = index * 45),
                                    label = "roomCodeBackground",
                                )
                                val textColor by animateColorAsState(
                                    targetValue =
                                        when (status) {
                                            RoomCodeJoinStatus.SUCCESS -> Color.White
                                            RoomCodeJoinStatus.FAILURE -> MaterialTheme.colorScheme.onError
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    animationSpec = tween(durationMillis = 280, delayMillis = index * 45),
                                    label = "roomCodeText",
                                )
                                val cellScale by animateFloatAsState(
                                    targetValue =
                                        if (status == RoomCodeJoinStatus.SUCCESS) 1.06f else 1f,
                                    animationSpec = tween(durationMillis = 280, delayMillis = index * 45),
                                    label = "roomCodeScale",
                                )
                                Box(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .height(cellHeight)
                                            .graphicsLayer {
                                                scaleX = cellScale
                                                scaleY = cellScale
                                            }.clip(RoundedCornerShape(14.dp))
                                            .background(backgroundColor)
                                            .border(
                                                if (isActive || status != RoomCodeJoinStatus.IDLE) 2.dp else 1.dp,
                                                borderColor,
                                                RoundedCornerShape(14.dp),
                                            ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = value.getOrNull(index)?.toString().orEmpty(),
                                        style = cellStyle,
                                        color = textColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                },
            )
            when (status) {
                RoomCodeJoinStatus.SUCCESS ->
                    Text(
                        text = stringResource(Res.string.listen_together_code_join_success),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF16A34A),
                    )

                RoomCodeJoinStatus.FAILURE ->
                    ErrorText(stringResource(Res.string.listen_together_code_join_failed))

                else -> error?.let { ErrorText(it) }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp),
    )
}

/**
 * Pilihan Publik/Privat + sakelar persetujuan host. Dipakai di layar buat
 * room (dengan kolom nama room) dan di dalam room oleh host (tanpa nama).
 */
@Composable
private fun RoomPrivacyControls(
    visibility: String,
    requireApproval: Boolean,
    enabled: Boolean,
    onVisibilityChange: (String) -> Unit,
    onRequireApprovalChange: (Boolean) -> Unit,
    roomName: String? = null,
    onRoomNameChange: ((String) -> Unit)? = null,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_room_visibility),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(32.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RoomVisibilityOption(
                    text = stringResource(Res.string.listen_together_visibility_public),
                    icon = MetrolistIcons.Rounded.LockOpen,
                    selected = visibility == "public",
                    enabled = enabled,
                    onClick = { onVisibilityChange("public") },
                    modifier = Modifier.weight(1f),
                )
                RoomVisibilityOption(
                    text = stringResource(Res.string.listen_together_visibility_private),
                    icon = MetrolistIcons.Rounded.Lock,
                    selected = visibility != "public",
                    enabled = enabled,
                    onClick = { onVisibilityChange("private") },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.listen_together_require_approval),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(Res.string.listen_together_require_approval_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = requireApproval,
                    onCheckedChange = onRequireApprovalChange,
                    enabled = enabled,
                )
            }
            if (roomName != null && onRoomNameChange != null) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { onRoomNameChange(it.take(48)) },
                    enabled = enabled,
                    singleLine = true,
                    label = {
                        Text(
                            stringResource(Res.string.listen_together_room_name),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    placeholder = {
                        Text(
                            stringResource(Res.string.listen_together_room_name_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun RoomVisibilityOption(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToggleButton(
        checked = selected,
        onCheckedChange = { if (enabled) onClick() },
        enabled = enabled,
        shapes =
            ToggleButtonShapes(
                shape = ToggleButtonDefaults.shape,
                pressedShape = ToggleButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight).pressedShape,
                checkedShape = ToggleButtonDefaults.shape,
            ),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .tvFocusHighlight(CircleShape)
                .clip(ToggleButtonDefaults.shape),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Kartu satu room publik di layar gabung; Gabung langsung tanpa kode manual. */
@Composable
private fun PublicRoomCard(
    hostName: String,
    roomName: String,
    memberCount: Int,
    currentTrackTitle: String,
    requireApproval: Boolean,
    enabled: Boolean,
    onJoin: () -> Unit,
) {
    val title = roomName.ifBlank { hostName }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (roomName.isNotBlank()) {
                    Text(
                        text = stringResource(Res.string.listen_together_public_room_host, hostName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text =
                                pluralStringResource(
                                    Res.plurals.listen_together_member_count,
                                    memberCount,
                                    memberCount,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (requireApproval) {
                        Text(
                            text = stringResource(Res.string.listen_together_public_room_approval),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (currentTrackTitle.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = currentTrackTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Button(
                onClick = onJoin,
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Text(
                    stringResource(Res.string.listen_together_join_short),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Label Publik/Privat room yang sedang berjalan. Host sekalian dapat
 * kontrolnya; perubahan langsung diteruskan ke manajer.
 */
@Composable
private fun RoomPrivacyCard(
    visibility: String,
    requireApproval: Boolean,
    roomName: String,
    isHost: Boolean,
    onPrivacyChange: (visibility: String, requireApproval: Boolean) -> Unit,
    onRoomNameChange: ((String) -> Unit)? = null,
) {
    // Keadaan lokal supaya sakelar langsung bergerak walau balasan server
    // belum datang; nilai dari manajer tetap yang menang saat berubah.
    var localVisibility by remember(visibility) { mutableStateOf(visibility) }
    var localRequireApproval by remember(requireApproval) { mutableStateOf(requireApproval) }
    val isPublic = localVisibility == "public"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isHost) Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector =
                        if (isPublic) {
                            MetrolistIcons.Rounded.LockOpen
                        } else {
                            MetrolistIcons.Rounded.Lock
                        },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            roomName.ifBlank {
                                stringResource(Res.string.listen_together_room_visibility)
                            },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (localRequireApproval) {
                        Text(
                            text = stringResource(Res.string.listen_together_require_approval),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color =
                        if (isPublic) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    contentColor =
                        if (isPublic) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                ) {
                    Text(
                        text =
                            stringResource(
                                if (isPublic) {
                                    Res.string.listen_together_visibility_public
                                } else {
                                    Res.string.listen_together_visibility_private
                                },
                            ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (isHost) {
            RoomPrivacyControls(
                visibility = localVisibility,
                requireApproval = localRequireApproval,
                enabled = true,
                onVisibilityChange = { newVisibility ->
                    localVisibility = newVisibility
                    onPrivacyChange(newVisibility, localRequireApproval)
                },
                onRequireApprovalChange = { newRequireApproval ->
                    localRequireApproval = newRequireApproval
                    onPrivacyChange(localVisibility, newRequireApproval)
                },
                roomName = roomName.takeIf { onRoomNameChange != null },
                onRoomNameChange = onRoomNameChange,
            )
        }
    }
}

@Composable
private fun RoomConnectionBanner(
    connectionState: ListenTogetherConnectionState,
    status: String,
    hostDisconnected: Boolean,
) {
    val text =
        when {
            connectionState != ListenTogetherConnectionState.CONNECTED ->
                status + ". " + stringResource(Res.string.listen_together_reconnect_hint)
            hostDisconnected -> stringResource(Res.string.listen_together_host_disconnected)
            else -> return
        }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun ListenTogetherRoomScreen(
    manager: ListenTogetherManager,
    roomState: RoomState,
    role: ListenTogetherRoomRole,
    connectionState: ListenTogetherConnectionState,
    pendingJoinRequests: List<ListenTogetherJoinRequest>,
    pendingSuggestions: List<ListenTogetherSuggestion>,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    bottomInset: Dp,
    onRequestMicrophonePermission: ((Boolean) -> Unit) -> Unit,
    database: MusicDatabase? = null,
) {
    val isHost = role == ListenTogetherRoomRole.HOST
    // Host dan co-host sama-sama mengelola antrean dan acc member/saran.
    val canModerate =
        listenTogetherControls(Settings.shared.listenTogetherEnabled, role, inRoom = true).canModerate
    // Sidebar member: desktop lebar tampil tetap di kanan dan bisa
    // disembunyikan, mobile (dan desktop sempit) jadi drawer dari kanan.
    var memberSidebarVisible by remember { mutableStateOf(isDesktop) }
    var memberDrawerOpen by remember { mutableStateOf(false) }
    var roomWide by remember { mutableStateOf(false) }
    var showRoomSettings by remember { mutableStateOf(false) }
    val inlineMemberSidebar = isDesktop && roomWide
    val authenticated by manager.roomAuthenticated.collectAsState()
    val failedTrack by manager.failedRoomTrack.collectAsState()
    val submittedSuggestions by manager.submittedSuggestions.collectAsState()
    val chatMessages by manager.chatMessages.collectAsState()
    val roomPrivacy by manager.roomPrivacy.collectAsState()
    val myUsername by manager.username.collectAsState()
    val currentUserId by manager.userId.collectAsState()
    val micEnabled by manager.voiceMicEnabled.collectAsState()
    val peerVoiceMic by manager.peerVoiceMic.collectAsState()
    val voiceMicByUser =
        if (micEnabled && currentUserId != null) peerVoiceMic + (currentUserId!! to true) else peerVoiceMic
    val copyLinkLabel = stringResource(Res.string.listen_together_copy_link)
    val copyCodeLabel = stringResource(Res.string.listen_together_copy_code)
    val hostLabel = stringResource(Res.string.listen_together_host)
    val users = roomState.users.ifEmpty { listOf(UserInfo(roomState.hostId, hostLabel, true)) }
    val status =
        when (connectionState) {
            ListenTogetherConnectionState.CONNECTING -> stringResource(Res.string.scrobble_connecting)
            ListenTogetherConnectionState.RECONNECTING -> stringResource(Res.string.listen_together_reconnecting)
            ListenTogetherConnectionState.ERROR -> stringResource(Res.string.listen_together_error)
            ListenTogetherConnectionState.DISCONNECTED -> stringResource(Res.string.listen_together_disconnected)
            else -> stringResource(Res.string.listen_together_connected)
        }

    ListenTogetherScaffold(
        onNavigateBack = onNavigateBack,
        title = stringResource(Res.string.listen_together_room),
        actions = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.padding(end = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (connectionState == ListenTogetherConnectionState.CONNECTED) {
                                        Color(0xFF22C55E)
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                ),
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            // Tombol list member tepat di sebelah tulisan Terhubung.
            IconButton(
                onClick = {
                    if (inlineMemberSidebar) {
                        memberSidebarVisible = !memberSidebarVisible
                    } else {
                        memberDrawerOpen = !memberDrawerOpen
                    }
                },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.tvFocusHighlight(CircleShape),
            ) {
                Icon(
                    MetrolistIcons.Outlined.PeopleOutline,
                    contentDescription = stringResource(Res.string.listen_together_members),
                )
            }
            IconButton(
                onClick = { showRoomSettings = true },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.tvFocusHighlight(CircleShape),
            ) {
                Icon(
                    MetrolistIcons.Outlined.Settings,
                    contentDescription = stringResource(Res.string.listen_together_room_settings),
                )
            }
        },
    ) { paddingValues ->
        var roomRootTop by remember { mutableFloatStateOf(0f) }
        var roomRootBottom by remember { mutableFloatStateOf(0f) }
        var chatInputTop by remember { mutableFloatStateOf(-1f) }
        var chatInputBottom by remember { mutableFloatStateOf(-1f) }
        var unreadChatCount by remember { mutableIntStateOf(0) }
        var replyingTo by remember { mutableStateOf<ListenTogetherChatMessage?>(null) }
        var editingMessage by remember { mutableStateOf<ListenTogetherChatMessage?>(null) }
        var showChatFullscreen by remember { mutableStateOf(false) }
        // Draf dibagi antara chat ringkas dan layar penuh supaya teks yang
        // sedang diketik tidak hilang saat diperbesar.
        var chatDraft by remember { mutableStateOf("") }
        val chatInputVisible =
            chatInputTop >= 0f && roomRootBottom > roomRootTop &&
                chatInputBottom > roomRootTop && chatInputTop < roomRootBottom
        val chatListState = rememberLazyListState()
        val fullscreenChatListState = rememberLazyListState()
        LaunchedEffect(chatInputVisible) {
            if (chatInputVisible) {
                unreadChatCount = 0
                if (chatMessages.isNotEmpty()) {
                    chatListState.scrollToItem(chatMessages.lastIndex)
                }
            }
        }
        LaunchedEffect(chatListState) {
            snapshotFlow { chatListState.layoutInfo }.collect { info ->
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                if (info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 1) {
                    unreadChatCount = 0
                }
            }
        }
        val hingeSplit = rememberHingeSplitState()
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .then(hingeSplit.modifier)
                    .onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInWindow()
                        roomRootTop = bounds.top
                        roomRootBottom = bounds.bottom
                    },
        ) {
            LaunchedEffect(maxWidth) { roomWide = maxWidth >= 1100.dp }
            val sidebarShown = inlineMemberSidebar && memberSidebarVisible
            val mainWidth = if (sidebarShown) maxWidth - 320.dp else maxWidth
            val twoPane = hasRoomForTwoPanes(mainWidth, maxHeight) || hingeSplit.splitsPanes
            val listPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 8.dp,
                    bottom = 24.dp + bottomInset,
                )

            // Kode, privasi, nama room, dan bagikan ada di Pengaturan room
            // (tombol gear di header). Daftar member + acc ada di sidebar
            // member. Isi utama: info ruangan di atas, lagu, lalu chat teks + suara.
            val bannerItems: LazyListScope.() -> Unit = {
                item {
                    RoomInfoCard(
                        roomName = roomPrivacy.roomName.orEmpty(),
                        hostName =
                            users.firstOrNull { it.userId == roomState.hostId }?.username.orEmpty(),
                        roomCode = roomState.roomCode,
                        memberCount = users.size,
                        queueCount = roomState.queue.size,
                        visibility = roomPrivacy.visibility,
                        requireApproval = roomPrivacy.requireApproval,
                        onCopyCode = { onCopyText(copyCodeLabel, roomState.roomCode) },
                        onCopyLink = {
                            onCopyText(
                                copyLinkLabel,
                                manager.roomLink() ?: ShareUrls.party(roomState.roomCode, false),
                            )
                        },
                        onClick = { showRoomSettings = true },
                    )
                }
                item {
                    RoomConnectionBanner(
                        connectionState = connectionState,
                        status = status,
                        hostDisconnected = users.any {
                            it.userId == roomState.hostId && !it.isConnected && it.userId != currentUserId
                        },
                    )
                }
            }
            val chatBringIntoView = remember { BringIntoViewRequester() }
            val chatScope = rememberCoroutineScope()
            var seenChatLastId by remember {
                mutableStateOf(chatMessages.lastOrNull()?.messageId)
            }
            // Kunci efeknya ID pesan terakhir, bukan jumlah pesan: sesudah
            // 100 pesan daftar dipotong takeLast jadi jumlahnya tetap,
            // tapi submit sendiri tetap harus fokus ke pesan terbaru.
            LaunchedEffect(chatMessages.lastOrNull()?.messageId, chatMessages.size) {
                val lastId = chatMessages.lastOrNull()?.messageId
                if (lastId != null && lastId != seenChatLastId) {
                    val newest = chatMessages.lastOrNull()
                    val ownMessage =
                        newest != null && newest.fromUserId.isNotBlank() &&
                            newest.fromUserId == currentUserId
                    val chatInfo = chatListState.layoutInfo
                    val chatNearBottom =
                        chatInfo.totalItemsCount == 0 ||
                            (chatInfo.visibleItemsInfo.lastOrNull()?.index ?: -1) >=
                            chatInfo.totalItemsCount - 2
                    if (ownMessage || showChatFullscreen || (chatInputVisible && chatNearBottom)) {
                        // Habis submit chat sendiri langsung ke bawah ke
                        // pesan terbaru sendiri, walau lagi fokus di atas.
                        // Pesan partner pas fokus di atas tetap indikator.
                        unreadChatCount = 0
                        chatScope.launch {
                            chatBringIntoView.bringIntoView()
                            if (chatMessages.isNotEmpty()) {
                                chatListState.animateScrollToItem(chatMessages.lastIndex)
                            }
                        }
                    } else {
                        // Lagi fokus di atas: posisi gulir jangan diganggu,
                        // cukup indikator pesan baru.
                        unreadChatCount += 1
                    }
                }
                seenChatLastId = lastId
            }
            val chatOffline =
                connectionState == ListenTogetherConnectionState.ERROR ||
                    connectionState == ListenTogetherConnectionState.DISCONNECTED
            val sendChatMessage: (String) -> Boolean = { text ->
                val editing = editingMessage
                val sent =
                    if (editing != null) {
                        manager.editChatMessage(editing.messageId, text)
                    } else {
                        manager.sendChatMessage(text, replyTo = replyingTo)
                    }
                if (sent) {
                    editingMessage = null
                    replyingTo = null
                    if (editing == null) {
                        // Habis submit langsung fokus pesan terbaru, di chat
                        // ringkas dan layar penuh. Efek pesan terakhir di
                        // atas mengulang gulirnya sesudah daftar ter-update.
                        // Dua gulir dipisah: daftar yang sedang tidak tampil
                        // (ringkas saat layar penuh, atau sebaliknya) tidak
                        // boleh menahan gulir daftar yang sedang tampil.
                        chatScope.launch {
                            chatBringIntoView.bringIntoView()
                            if (chatMessages.isNotEmpty()) {
                                chatListState.animateScrollToItem(chatMessages.lastIndex)
                            }
                        }
                        chatScope.launch {
                            if (chatMessages.isNotEmpty()) {
                                fullscreenChatListState.animateScrollToItem(
                                    chatMessages.lastIndex,
                                )
                            }
                        }
                    }
                }
                sent
            }
            val chatBannerText =
                when {
                    editingMessage != null ->
                        stringResource(Res.string.listen_together_chat_editing)
                    replyingTo != null ->
                        stringResource(
                            Res.string.listen_together_chat_replying_to,
                            replyingTo!!.fromUsername,
                        ) + ": " + replyingTo!!.text
                    else -> null
                }
            val mentionCandidates =
                users
                    .filter { it.userId != currentUserId }
                    .map { it.username }
                    .filter { it.isNotBlank() }
                    .distinct()
            val toggleVoiceMic: () -> Unit = {
                if (micEnabled) {
                    manager.setVoiceMicEnabled(false)
                } else {
                    onRequestMicrophonePermission { granted ->
                        if (granted) manager.setVoiceMicEnabled(true) else manager.onVoiceMicPermissionDenied()
                    }
                }
            }
            val chatItems: LazyListScope.() -> Unit = {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionTitle(stringResource(Res.string.listen_together_chat_title))
                            Spacer(modifier = Modifier.weight(1f))
                            // Mode suara cukup ikon di header chat.
                            VoiceIconControls(
                                manager = manager,
                                micEnabled = micEnabled,
                                onToggleMic = toggleVoiceMic,
                            )
                            IconButton(
                                onClick = { showChatFullscreen = true },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.tvFocusHighlight(CircleShape),
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Fullscreen,
                                    contentDescription =
                                        stringResource(Res.string.listen_together_chat_expand),
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            RoomChatPanel(
                                messages = chatMessages,
                                currentUserId = currentUserId,
                                myUsername = myUsername,
                                mentionCandidates = mentionCandidates,
                                chatOffline = chatOffline,
                                listState = chatListState,
                                listModifier = Modifier.heightIn(max = 340.dp),
                                onRetry = { manager.resendChatMessage(it.messageId) },
                                onReply = {
                                    editingMessage = null
                                    replyingTo = it
                                },
                                onEdit = {
                                    replyingTo = null
                                    editingMessage = it
                                    chatDraft = it.text
                                },
                                onDelete = { manager.deleteChatMessage(it.messageId) },
                                onReconnect = manager::reconnectRoom,
                                onSend = sendChatMessage,
                                bannerText = chatBannerText,
                                onCancelBanner = {
                                    if (editingMessage != null) chatDraft = ""
                                    editingMessage = null
                                    replyingTo = null
                                },
                                draft = chatDraft,
                                onDraftChange = { chatDraft = it },
                                inputModifier =
                                    Modifier
                                        .bringIntoViewRequester(chatBringIntoView)
                                        .onGloballyPositioned { coordinates ->
                                            val bounds = coordinates.boundsInWindow()
                                            chatInputTop = bounds.top
                                            chatInputBottom = bounds.bottom
                                        },
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
            if (showChatFullscreen) {
                Dialog(
                    onDismissRequest = { showChatFullscreen = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .imePadding()
                                    .padding(horizontal = ListenTogetherScreenPadding, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(Res.string.listen_together_chat_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                VoiceIconControls(
                                    manager = manager,
                                    micEnabled = micEnabled,
                                    onToggleMic = toggleVoiceMic,
                                )
                                IconButton(
                                    onClick = { showChatFullscreen = false },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.tvFocusHighlight(CircleShape),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.FullscreenExit,
                                        contentDescription = stringResource(Res.string.close),
                                    )
                                }
                            }
                            RoomChatPanel(
                                messages = chatMessages,
                                currentUserId = currentUserId,
                                myUsername = myUsername,
                                mentionCandidates = mentionCandidates,
                                chatOffline = chatOffline,
                                listState = fullscreenChatListState,
                                listModifier = Modifier.weight(1f),
                                fillHeight = true,
                                autoScrollToNewest = true,
                                onRetry = { manager.resendChatMessage(it.messageId) },
                                onReply = {
                                    editingMessage = null
                                    replyingTo = it
                                },
                                onEdit = {
                                    replyingTo = null
                                    editingMessage = it
                                    chatDraft = it.text
                                },
                                onDelete = { manager.deleteChatMessage(it.messageId) },
                                onReconnect = manager::reconnectRoom,
                                onSend = sendChatMessage,
                                bannerText = chatBannerText,
                                onCancelBanner = {
                                    if (editingMessage != null) chatDraft = ""
                                    editingMessage = null
                                    replyingTo = null
                                },
                                draft = chatDraft,
                                onDraftChange = { chatDraft = it },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            val songItems: LazyListScope.() -> Unit = {
                if (connectionState == ListenTogetherConnectionState.ERROR) {
                    item {
                        Column {
                            if (!isHost) Text(stringResource(Res.string.listen_together_connection_lost_guest))
                            TextButton(
                                onClick = manager::retryConnection,
                                shapes = ButtonDefaults.shapes(),
                            ) { Text(stringResource(Res.string.retry)) }
                        }
                    }
                }
                failedTrack?.let { track ->
                    item {
                        Column {
                            Text(track.title, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(Res.string.listen_together_track_load_failed))
                            TextButton(onClick = manager::retryRoomTrack, enabled = authenticated, shapes = ButtonDefaults.shapes()) {
                                Text(stringResource(Res.string.retry))
                            }
                        }
                    }
                }
                roomState.currentTrack?.takeIf { it.id != failedTrack?.id }?.let { track ->
                    item {
                        NowPlayingCard(track = track, positionMs = roomState.position)
                    }
                }
                item {
                    AuDuoQueueSection(
                        manager = manager,
                        roomState = roomState,
                        submittedSuggestions = submittedSuggestions,
                        database = database,
                    )
                }
                // Tinjau saran tamu tampil di layar room utama dekat
                // antrean, bukan cuma di sidebar member: host yang
                // antreannya kosong tetap lihat list persetujuannya.
                if (canModerate && pendingSuggestions.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SectionTitle(
                                stringResource(Res.string.listen_together_pending_suggestions),
                            )
                            Button(
                                onClick = { manager.approveAllSuggestions() },
                                enabled = authenticated,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text =
                                        stringResource(
                                            Res.string.listen_together_approve_all_suggestions,
                                            pendingSuggestions.size,
                                        ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            pendingSuggestions.forEach { suggestion ->
                                key(suggestion.id) {
                                    PendingSuggestionRow(
                                        suggestion = suggestion,
                                        enabled = authenticated,
                                        onApprove = { manager.approveSuggestion(suggestion.id) },
                                        onReject = { manager.rejectSuggestion(suggestion.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val leaveItems: LazyListScope.() -> Unit = {
                item {
                    LeaveRoomButton(
                        isHost = isHost,
                        onClick = manager::leaveRoom,
                    )
                }
            }
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (twoPane) {
                AdaptivePanes(
                    firstPane = {
                        DragScrollableColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            bannerItems()
                            songItems()
                            // Windows: akhiri/keluar sesi di bawah Simpan
                            // playlist kolaborasi (akhir pane lagu), bukan
                            // di bawah chat.
                            leaveItems()
                        }
                    },
                    secondPane = {
                        DragScrollableColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            chatItems()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    firstPaneWidth = null,
                    spacing = 0.dp,
                )
            } else {
                DragScrollableColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = listPadding,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Urutan Ruangan: kode + undang, peserta, lagu, suara,
                    // obrolan (teks + suara), akhiri sesi. Kartu ramping.
                    bannerItems()
                    songItems()
                    chatItems()
                    leaveItems()
                }
            }
            if (unreadChatCount > 0 && !chatInputVisible) {
                Button(
                    onClick = {
                        unreadChatCount = 0
                        chatScope.launch {
                            chatBringIntoView.bringIntoView()
                            if (chatMessages.isNotEmpty()) {
                                chatListState.animateScrollToItem(chatMessages.lastIndex)
                            }
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp + bottomInset),
                ) {
                    Text(
                        text =
                            stringResource(
                                Res.string.listen_together_chat_new_messages,
                                unreadChatCount,
                            ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
                }
                // Sidebar member desktop: geser masuk/keluar dari kanan
                // dengan animasi lebar yang smooth.
                AnimatedVisibility(
                    visible = sidebarShown,
                    enter =
                        expandHorizontally(
                            expandFrom = Alignment.End,
                            animationSpec = tween(300),
                        ) + fadeIn(animationSpec = tween(300)),
                    exit =
                        shrinkHorizontally(
                            shrinkTowards = Alignment.End,
                            animationSpec = tween(250),
                        ) + fadeOut(animationSpec = tween(250)),
                ) {
                    MemberSidebar(
                        manager = manager,
                        users = users,
                        hostId = roomState.hostId,
                        roomCode = roomState.roomCode,
                        isHost = isHost,
                        canModerate = canModerate,
                        currentUserId = currentUserId,
                        voiceMicByUser = voiceMicByUser,
                        pendingJoinRequests = pendingJoinRequests,
                        pendingSuggestions = pendingSuggestions,
                        authenticated = authenticated,
                        modifier = Modifier.width(320.dp).fillMaxHeight(),
                        onClose = null,
                    )
                }
            }
            if (!inlineMemberSidebar) {
                // Geser dari tepi kanan membuka drawer member di mobile.
                if (!memberDrawerOpen) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.CenterEnd)
                                .width(20.dp)
                                .fillMaxHeight()
                                .pointerInput(Unit) {
                                    var dragX = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragX = 0f },
                                        onHorizontalDrag = { _, amount -> dragX += amount },
                                        onDragEnd = { if (dragX < -48f) memberDrawerOpen = true },
                                    )
                                },
                    )
                }
                AnimatedVisibility(
                    visible = memberDrawerOpen,
                    enter = fadeIn(animationSpec = tween(250)),
                    exit = fadeOut(animationSpec = tween(200)),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                                .clickable { memberDrawerOpen = false },
                    )
                }
                AnimatedVisibility(
                    visible = memberDrawerOpen,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    enter =
                        slideInHorizontally(animationSpec = tween(300)) { it } +
                            fadeIn(animationSpec = tween(300)),
                    exit =
                        slideOutHorizontally(animationSpec = tween(250)) { it } +
                            fadeOut(animationSpec = tween(250)),
                ) {
                    MemberSidebar(
                        manager = manager,
                        users = users,
                        hostId = roomState.hostId,
                        roomCode = roomState.roomCode,
                        isHost = isHost,
                        canModerate = canModerate,
                        currentUserId = currentUserId,
                        voiceMicByUser = voiceMicByUser,
                        pendingJoinRequests = pendingJoinRequests,
                        pendingSuggestions = pendingSuggestions,
                        authenticated = authenticated,
                        modifier =
                            Modifier
                                .width((maxWidth * 0.86f).coerceAtMost(340.dp))
                                .fillMaxHeight()
                                .pointerInput(Unit) {
                                    var dragX = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragX = 0f },
                                        onHorizontalDrag = { _, amount -> dragX += amount },
                                        onDragEnd = { if (dragX > 72f) memberDrawerOpen = false },
                                    )
                                },
                        onClose = { memberDrawerOpen = false },
                    )
                }
            }
            if (showRoomSettings) {
                RoomSettingsDialog(
                    manager = manager,
                    roomCode = roomState.roomCode,
                    visibility = roomPrivacy.visibility,
                    requireApproval = roomPrivacy.requireApproval,
                    roomName = roomPrivacy.roomName.orEmpty(),
                    isHost = isHost,
                    canManage = canModerate,
                    onCopyCode = { onCopyText(copyCodeLabel, roomState.roomCode) },
                    onCopyLink = {
                        onCopyText(
                            copyLinkLabel,
                            manager.roomLink() ?: ShareUrls.party(roomState.roomCode, false),
                        )
                    },
                    onPrivacyChange = { visibility, requireApproval, roomName ->
                        manager.setRoomPrivacy(visibility, requireApproval, roomName)
                    },
                    onOpenFullSettings = {
                        showRoomSettings = false
                        onNavigateToSettings()
                    },
                    onDismiss = { showRoomSettings = false },
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    track: TrackInfo,
    positionMs: Long,
) {
    val progress = if (track.duration > 0) (positionMs.toFloat() / track.duration).coerceIn(0f, 1f) else 0f
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_now_playing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            track.suggestedBy?.takeIf { it.isNotBlank() }?.let { addedBy ->
                Text(
                    text = stringResource(Res.string.listen_together_queue_added_by, addedBy),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

/**
 * Isi obrolan room: daftar pesan + input. Dipakai chat ringkas di layar
 * room dan chat layar penuh, jadi keduanya selalu sama persis.
 */
@Composable
private fun RoomChatPanel(
    messages: List<ListenTogetherChatMessage>,
    currentUserId: String?,
    myUsername: String,
    mentionCandidates: List<String>,
    chatOffline: Boolean,
    listState: LazyListState,
    listModifier: Modifier,
    onRetry: (ListenTogetherChatMessage) -> Unit,
    onReply: (ListenTogetherChatMessage) -> Unit,
    onEdit: (ListenTogetherChatMessage) -> Unit,
    onDelete: (ListenTogetherChatMessage) -> Unit,
    onReconnect: () -> Unit,
    onSend: (String) -> Boolean,
    bannerText: String?,
    onCancelBanner: () -> Unit,
    draft: String,
    onDraftChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    fillHeight: Boolean = false,
    autoScrollToNewest: Boolean = false,
) {
    val panelScope = rememberCoroutineScope()
    var seenPanelLastId by remember {
        mutableStateOf(messages.lastOrNull()?.messageId)
    }
    // Layar penuh: buka langsung di pesan terbaru, chat baru dan kiriman
    // sendiri langsung fokus ke bawah. Efeknya di dalam panel supaya
    // daftar fullscreen sudah ter-layout saat digulir.
    LaunchedEffect(autoScrollToNewest) {
        if (autoScrollToNewest && messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
        seenPanelLastId = messages.lastOrNull()?.messageId
    }
    LaunchedEffect(autoScrollToNewest, messages.lastOrNull()?.messageId, messages.size) {
        val lastId = messages.lastOrNull()?.messageId
        if (autoScrollToNewest && messages.isNotEmpty() && lastId != seenPanelLastId) {
            listState.animateScrollToItem(messages.lastIndex)
        }
        seenPanelLastId = lastId
    }
    val showScrollToBottom by remember(listState, autoScrollToNewest, messages.size) {
        derivedStateOf {
            if (!autoScrollToNewest || messages.isEmpty()) {
                false
            } else {
                val info = listState.layoutInfo
                val lastVisible = info.visibleItemsInfo.lastOrNull()
                info.totalItemsCount > 0 &&
                    (lastVisible == null ||
                        lastVisible.index < info.totalItemsCount - 1 ||
                        lastVisible.offset + lastVisible.size < info.viewportEndOffset - 24)
            }
        }
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (messages.isEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.weight(1f) else Modifier)
                        .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color(0xFF22C55E),
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    stringResource(Res.string.listen_together_chat_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            // Area chat bisa discroll sendiri: riwayat digulir ke atas,
            // pesan lama tidak hilang.
            Box(modifier = listModifier.fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier =
                        if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(
                        messages,
                        key = { _, message ->
                            message.messageId.ifBlank {
                                message.text + message.sentAtMs.toString()
                            }
                        },
                    ) { index, message ->
                        RoomChatMessage(
                            message = message,
                            isOwn = message.fromUserId.isNotBlank() && message.fromUserId == currentUserId,
                            myUsername = myUsername,
                            animateIn = index == messages.lastIndex,
                            onRetry = { onRetry(message) },
                            onReply = { onReply(message) },
                            onEdit = { onEdit(message) },
                            onDelete = { onDelete(message) },
                        )
                    }
                }
                if (showScrollToBottom) {
                    FilledIconButton(
                        onClick = {
                            panelScope.launch {
                                if (messages.isNotEmpty()) {
                                    listState.animateScrollToItem(messages.lastIndex)
                                }
                            }
                        },
                        shapes = IconButtonDefaults.shapes(),
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .tvFocusHighlight(CircleShape),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.KeyboardArrowDown,
                            contentDescription =
                                stringResource(
                                    Res.string.listen_together_chat_scroll_to_bottom,
                                ),
                        )
                    }
                }
            }
        }
        if (chatOffline) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    stringResource(Res.string.listen_together_chat_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onReconnect, shapes = ButtonDefaults.shapes()) {
                    Text(
                        stringResource(Res.string.listen_together_reconnect),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        RoomChatInput(
            draft = draft,
            onDraftChange = onDraftChange,
            onSend = onSend,
            enabled = !chatOffline,
            bannerText = bannerText,
            onCancelBanner = onCancelBanner,
            mentionCandidates = mentionCandidates,
            modifier = inputModifier,
        )
    }
}

@Composable
private fun RoomChatMessage(
    message: ListenTogetherChatMessage,
    isOwn: Boolean,
    myUsername: String = "",
    animateIn: Boolean = false,
    onRetry: () -> Unit = {},
    onReply: () -> Unit = {},
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    // Pesan system (gabung/keluar) tampil sebagai baris tengah kecil,
    // bukan bubble, dan tidak bisa dibalas/diedit.
    if (message.system) {
        val systemText =
            when (message.systemKind) {
                "joined" -> stringResource(Res.string.listen_together_chat_joined, message.fromUsername)
                "left" -> stringResource(Res.string.listen_together_chat_left, message.fromUsername)
                else -> message.text.ifBlank { message.fromUsername }
            }
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = systemText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        return
    }
    val mentionsMe =
        !isOwn && myUsername.isNotBlank() &&
            message.mentions.any { it.equals(myUsername, ignoreCase = true) }
    var menuExpanded by remember(message.messageId) { mutableStateOf(false) }
    var shown by remember(message.messageId) { mutableStateOf(!animateIn) }
    val swipeOffset = remember(message.messageId) { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    LaunchedEffect(message.messageId) { shown = true }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 3 }),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isOwn) Arrangement.End else Arrangement.Start,
        ) {
            val failed = isOwn && message.status == ListenTogetherChatStatus.FAILED
            // Menu konteks harus berjangkar ke gelembung pesan ini, bukan ke
            // Row selebar layar, supaya Balas/Ubah/Hapus muncul di sebelah
            // pesan yang ditekan (bukan jauh di kiri).
            Box {
            Surface(
                shape =
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (isOwn) 20.dp else 6.dp,
                        bottomEnd = if (isOwn) 6.dp else 20.dp,
                    ),
                color =
                    when {
                        failed -> MaterialTheme.colorScheme.errorContainer
                        isOwn -> Color(0xFF22C55E)
                        mentionsMe -> MaterialTheme.colorScheme.primaryContainer
                        else -> Color(0xFF1A1F1A)
                    },
                contentColor =
                    when {
                        failed -> MaterialTheme.colorScheme.onErrorContainer
                        isOwn -> Color.Black
                        mentionsMe -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> Color(0xFFF2F5F2)
                    },
                border =
                    when {
                        mentionsMe ->
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        isOwn -> null
                        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                modifier =
                    Modifier
                        .widthIn(max = 300.dp)
                        .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
                        .pointerInput(message.messageId) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (swipeOffset.value >= swipeThreshold) onReply()
                                    swipeScope.launch { swipeOffset.animateTo(0f) }
                                },
                                onDragCancel = {
                                    swipeScope.launch { swipeOffset.animateTo(0f) }
                                },
                            ) { change, dragAmount ->
                                change.consume()
                                swipeScope.launch {
                                    swipeOffset.snapTo(
                                        (swipeOffset.value + dragAmount).coerceIn(0f, swipeThreshold * 1.4f),
                                    )
                                }
                            }
                        }
                        .combinedClickable(
                            onClick = { if (failed) onRetry() },
                            onLongClick = { menuExpanded = true },
                        ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!isOwn && message.fromUsername.isNotBlank()) {
                        Text(
                            message.fromUsername,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF22C55E),
                        )
                    }
                    if (!message.replyToText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                if (!message.replyToUsername.isNullOrBlank()) {
                                    Text(
                                        message.replyToUsername,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    message.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (mentionsMe) {
                        Text(
                            text = "@ " + stringResource(Res.string.listen_together_chat_mentions_you),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = mentionAnnotatedText(message.text, message.mentions),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        if (isOwn) {
                            Text(
                                text =
                                    stringResource(
                                        when (message.status) {
                                            ListenTogetherChatStatus.SENDING -> Res.string.listen_together_chat_sending
                                            ListenTogetherChatStatus.SENT -> Res.string.listen_together_chat_sent
                                            ListenTogetherChatStatus.FAILED -> Res.string.listen_together_chat_failed
                                        },
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (failed) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                        if (message.edited) {
                            Text(
                                text = stringResource(Res.string.listen_together_chat_edited),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            text = chatTimeLabel(message.sentAtMs),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (failed) {
                        Text(
                            text = stringResource(Res.string.listen_together_chat_retry_send),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.listen_together_chat_reply)) },
                    onClick = {
                        menuExpanded = false
                        onReply()
                    },
                )
                if (isOwn) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.edit)) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.delete)) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
            }
        }
    }
}

/**
 * Teks pesan dengan @nama yang ditag ditegaskan (bobot medium + warna
 * utama) supaya tag gampang terlihat di bubble.
 */
@Composable
private fun mentionAnnotatedText(
    text: String,
    mentions: List<String>,
): AnnotatedString {
    if (mentions.isEmpty() || text.isBlank()) return AnnotatedString(text)
    val mentionColor = MaterialTheme.colorScheme.primary
    return remember(text, mentions, mentionColor) {
        buildAnnotatedString {
            var index = 0
            while (index < text.length) {
                val match =
                    mentions
                        .mapNotNull { name ->
                            val tag = "@" + name
                            val at = text.indexOf(tag, index, ignoreCase = true)
                            if (at >= 0) at to tag.length else null
                        }.minByOrNull { it.first }
                if (match == null) {
                    append(text.substring(index))
                    break
                }
                if (match.first > index) append(text.substring(index, match.first))
                withStyle(
                    SpanStyle(color = mentionColor, fontWeight = FontWeight.Medium),
                ) {
                    append(text.substring(match.first, match.first + match.second))
                }
                index = match.first + match.second
            }
        }
    }
}

private fun chatTimeLabel(sentAtMs: Long): String {
    if (sentAtMs <= 0L) return ""
    val time = Instant.fromEpochMilliseconds(sentAtMs).toLocalDateTime(TimeZone.currentSystemDefault()).time
    return time.hour.toString().padStart(2, '0') + ":" + time.minute.toString().padStart(2, '0')
}

@Composable
private fun RoomChatInput(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: (String) -> Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    bannerText: String? = null,
    onCancelBanner: () -> Unit = {},
    mentionCandidates: List<String> = emptyList(),
) {
    val sendLabel = stringResource(Res.string.listen_together_chat_send)
    val send: () -> Unit = {
        if (enabled && draft.isNotBlank() && onSend(draft)) onDraftChange("")
    }
    // Tag member: "@" terakhir yang belum diikuti spasi membuka saran
    // member; ketuk saran menyisipkan "@nama " menggantikan ketikan itu.
    val mentionAt = draft.lastIndexOf('@')
    val mentionQuery =
        if (mentionAt >= 0 && (mentionAt == 0 || draft[mentionAt - 1].isWhitespace())) {
            draft.substring(mentionAt + 1).takeIf { query ->
                query.none { it.isWhitespace() }
            }
        } else {
            null
        }
    val mentionSuggestions =
        if (mentionQuery == null) {
            emptyList()
        } else {
            mentionCandidates
                .filter { it.contains(mentionQuery, ignoreCase = true) }
                .take(6)
        }
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        if (bannerText != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onCancelBanner, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel), maxLines = 1, softWrap = false)
                }
            }
        }
        if (mentionSuggestions.isNotEmpty()) {
            val suggestionsScroll = rememberScrollState()
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(suggestionsScroll)
                        .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                mentionSuggestions.forEach { name ->
                    Surface(
                        onClick = {
                            onDraftChange(
                                draft.substring(0, mentionAt) + "@" + name + " ",
                            )
                        },
                        enabled = enabled,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = name.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                text = "@" + name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                enabled = enabled,
                // Windows: Enter kirim, Shift+Enter baris baru.
                modifier =
                    Modifier.weight(1f).onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                            !event.isShiftPressed
                        ) {
                            send()
                            true
                        } else {
                            false
                        }
                    },
                placeholder = { Text(stringResource(Res.string.listen_together_chat_placeholder)) },
                maxLines = 4,
                keyboardOptions =
                    KeyboardOptions(imeAction = ImeAction.Send, capitalization = KeyboardCapitalization.Sentences),
                keyboardActions = KeyboardActions(onSend = { send() }),
                shape = RoundedCornerShape(24.dp),
            )
            FilledIconButton(
                onClick = send,
                enabled = enabled && draft.isNotBlank(),
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF22C55E),
                        contentColor = Color.Black,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            ) {
                Icon(
                    imageVector = MetrolistIcons.AutoMirrored.Filled.Send,
                    contentDescription = sendLabel,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Mode suara di chat cukup ikon: mic lingkaran, speaker, dan akhiri
 * suara (muncul saat suara aktif). Status terbaca dari warna mic dan
 * titik status kecil, tanpa kartu besar.
 */
@Composable
private fun VoiceIconControls(
    manager: ListenTogetherManager,
    micEnabled: Boolean,
    onToggleMic: () -> Unit,
) {
    val callState by manager.voiceCallState.collectAsState()
    val partnerSpeaking by manager.voicePartnerSpeaking.collectAsState()
    val speakerEnabled by manager.voiceSpeakerEnabled.collectAsState()
    val statusText =
        stringResource(
            when {
                partnerSpeaking && callState == AuDuoVoiceCallState.CONNECTED ->
                    Res.string.listen_together_voice_partner_speaking
                callState == AuDuoVoiceCallState.CONNECTING -> Res.string.listen_together_voice_connecting
                callState == AuDuoVoiceCallState.CONNECTED -> Res.string.listen_together_voice_connected
                callState == AuDuoVoiceCallState.FAILED -> Res.string.listen_together_voice_failed
                else -> Res.string.listen_together_voice_idle
            },
        )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box {
            FilledIconButton(
                onClick = onToggleMic,
                modifier = Modifier.size(44.dp).tvFocusHighlight(CircleShape),
                shape = CircleShape,
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor =
                            if (micEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        contentColor =
                            if (micEnabled) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    ),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Mic,
                    contentDescription =
                        stringResource(
                            if (micEnabled) {
                                Res.string.listen_together_voice_mute
                            } else {
                                Res.string.listen_together_voice_unmute
                            },
                        ) + " - " + statusText,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (callState != AuDuoVoiceCallState.IDLE) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when (callState) {
                                    AuDuoVoiceCallState.CONNECTED -> Color(0xFF2ECC71)
                                    AuDuoVoiceCallState.CONNECTING -> Color(0xFFF5C542)
                                    AuDuoVoiceCallState.FAILED -> MaterialTheme.colorScheme.error
                                    AuDuoVoiceCallState.IDLE -> MaterialTheme.colorScheme.outline
                                },
                            ),
                )
            }
        }
        IconButton(
            onClick = { manager.setVoiceSpeakerEnabled(!speakerEnabled) },
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.tvFocusHighlight(CircleShape),
        ) {
            Icon(
                imageVector =
                    if (speakerEnabled) {
                        MetrolistIcons.AutoMirrored.Filled.VolumeUp
                    } else {
                        MetrolistIcons.AutoMirrored.Filled.VolumeOff
                    },
                contentDescription =
                    stringResource(
                        if (speakerEnabled) {
                            Res.string.listen_together_voice_speaker
                        } else {
                            Res.string.listen_together_voice_earpiece
                        },
                    ),
                tint =
                    if (partnerSpeaking) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
        if (micEnabled || callState != AuDuoVoiceCallState.IDLE) {
            IconButton(
                onClick = manager::endVoiceCall,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.tvFocusHighlight(CircleShape),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Filled.Close,
                    contentDescription = stringResource(Res.string.listen_together_voice_end),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun LeaveRoomButton(
    isHost: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        TextButton(
            onClick = onClick,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = MetrolistIcons.AutoMirrored.Outlined.Logout,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                text = stringResource(if (isHost) Res.string.listen_together_end_session else Res.string.listen_together_leave),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenTogetherScaffold(
    onNavigateBack: (() -> Unit)?,
    title: String,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val navigationIcon: @Composable () -> Unit = {
        if (onNavigateBack != null) {
            IconButton(onClick = onNavigateBack, modifier = Modifier.tvFocusHighlight(CircleShape), shapes = IconButtonDefaults.shapes()) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
            }
        }
    }
    val colors =
        TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (onNavigateBack != null || title.isNotBlank() || actions != null) {
                TopAppBar(
                    title = { Text(title, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = navigationIcon,
                    actions = actions ?: {},
                    colors = colors,
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        content = content,
    )
}

@Composable
private fun SettingsNavigationCard(onClick: () -> Unit) {
    SettingsSubScreenGroup(
        items =
            listOf(
                SettingsSubScreenItem(
                    title = stringResource(Res.string.settings),
                    description = stringResource(Res.string.listen_together_settings_description),
                    leadingContent = {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = onClick,
                ),
            ),
        horizontalPadding = 0.dp,
    )
}

@Composable
private fun RoomCodeCard(
    roomCode: String,
    onCopyCode: () -> Unit,
    onCopyLink: () -> Unit,
) {
    // Kode undangan selalu di atas: label kecil, kode besar di tengah,
    // Salin kode dan Bagikan sama lebar tanpa teks kepotong.
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(Res.string.listen_together_invite_code),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = roomCode.chunked(4).joinToString(" "),
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onCopyCode,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(Res.string.listen_together_copy_code),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onCopyLink,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(Res.string.share),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Card profil room di atas layar room: avatar, nama room, host, chip
 * publik/privat, kode undangan besar yang jelas dengan ikon salin dan
 * bagikan, lalu chip member, persetujuan, dan antrean.
 */
@Composable
private fun RoomInfoCard(
    roomName: String,
    hostName: String,
    roomCode: String,
    memberCount: Int,
    queueCount: Int,
    visibility: String,
    requireApproval: Boolean,
    onCopyCode: () -> Unit,
    onCopyLink: () -> Unit,
    onClick: () -> Unit,
) {
    val isPublic = visibility == "public"
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.PeopleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text =
                            roomName.ifBlank {
                                if (hostName.isNotBlank()) {
                                    stringResource(Res.string.listen_together_room_host_title, hostName)
                                } else {
                                    stringResource(Res.string.listen_together_room)
                                }
                            },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hostName.isNotBlank()) {
                        Text(
                            text = stringResource(Res.string.listen_together_public_room_host, hostName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color =
                        if (isPublic) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    contentColor =
                        if (isPublic) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector =
                                if (isPublic) {
                                    MetrolistIcons.Outlined.Language
                                } else {
                                    MetrolistIcons.Rounded.Lock
                                },
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text =
                                stringResource(
                                    if (isPublic) {
                                        Res.string.listen_together_visibility_public
                                    } else {
                                        Res.string.listen_together_visibility_private
                                    },
                                ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.listen_together_invite_code).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = roomCode.chunked(4).joinToString(" "),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 3.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    OutlinedIconButton(
                        onClick = onCopyCode,
                        modifier = Modifier.size(44.dp).tvFocusHighlight(RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.ContentCopy,
                            contentDescription = stringResource(Res.string.listen_together_copy_code),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    OutlinedIconButton(
                        onClick = onCopyLink,
                        modifier = Modifier.size(44.dp).tvFocusHighlight(RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Share,
                            contentDescription = stringResource(Res.string.share),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoomInfoChip(
                    text =
                        stringResource(Res.string.listen_together_members) + " " +
                            stringResource(
                                Res.string.listen_together_member_capacity,
                                memberCount,
                                MAX_ROOM_MEMBERS,
                            ),
                )
                RoomInfoChip(
                    text =
                        stringResource(
                            if (requireApproval) {
                                Res.string.listen_together_public_room_approval
                            } else {
                                Res.string.listen_together_no_approval
                            },
                        ),
                )
                RoomInfoChip(
                    text = stringResource(Res.string.listen_together_queue_count, queueCount),
                )
            }
        }
    }
}

@Composable
private fun RoomInfoChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** Pengaturan AuDuo sekalian di Pengaturan room, bukan kartu terpisah. */
@Composable
private fun AuDuoRoomSettingsCard(
    enabled: Boolean,
    username: String,
    serverUrl: String,
    autoApproveJoins: Boolean,
    autoApproveSuggestions: Boolean,
    syncHostVolume: Boolean,
    onAutoApproveJoinsChange: (Boolean) -> Unit,
    onAutoApproveSuggestionsChange: (Boolean) -> Unit,
    onSyncHostVolumeChange: (Boolean) -> Unit,
    onOpenFullSettings: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_auduo_settings),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
            AuDuoSettingSwitchRow(
                title = stringResource(Res.string.listen_together_auto_approval_joins),
                description = null,
                checked = autoApproveJoins,
                enabled = enabled,
                onCheckedChange = onAutoApproveJoinsChange,
            )
            AuDuoSettingSwitchRow(
                title = stringResource(Res.string.listen_together_auto_approval_suggestions),
                description = stringResource(Res.string.listen_together_auto_approval_suggestions_desc),
                checked = autoApproveSuggestions,
                enabled = enabled,
                onCheckedChange = onAutoApproveSuggestionsChange,
            )
            AuDuoSettingSwitchRow(
                title = stringResource(Res.string.listen_together_sync_volume),
                description = stringResource(Res.string.listen_together_sync_volume_desc),
                checked = syncHostVolume,
                enabled = enabled,
                onCheckedChange = onSyncHostVolumeChange,
            )
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            )
            AuDuoSettingInfoRow(
                title = stringResource(Res.string.username),
                value = username,
            )
            AuDuoSettingInfoRow(
                title = stringResource(Res.string.listen_together_server),
                value = serverUrl,
            )
            OutlinedButton(
                onClick = onOpenFullSettings,
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    stringResource(Res.string.settings),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun AuDuoSettingSwitchRow(
    title: String,
    description: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ExpressiveSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun AuDuoSettingInfoRow(
    title: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Sidebar member room. Di desktop lebar tampil tetap di kanan, di mobile
 * jadi drawer yang geser masuk dari kanan. Isinya daftar member dengan
 * badge Host/Co-host, durasi bergabung, menu kelola, batas x/15, serta
 * acc member dan saran lagu buat host/co-host.
 */
@Composable
private fun MemberSidebar(
    manager: ListenTogetherManager,
    users: List<UserInfo>,
    hostId: String,
    roomCode: String,
    isHost: Boolean,
    canModerate: Boolean,
    currentUserId: String?,
    voiceMicByUser: Map<String, Boolean>,
    pendingJoinRequests: List<ListenTogetherJoinRequest>,
    pendingSuggestions: List<ListenTogetherSuggestion>,
    authenticated: Boolean,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)?,
) {
    // Durasi bergabung diperbarui berkala tanpa menunggu state room baru.
    var nowMs by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = Clock.System.now().toEpochMilliseconds()
        }
    }
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        DragScrollableColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 12.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionTitle(stringResource(Res.string.listen_together_members))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        Res.string.listen_together_member_capacity,
                                        users.size,
                                        MAX_ROOM_MEMBERS,
                                    ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (onClose != null) {
                        IconButton(
                            onClick = onClose,
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.tvFocusHighlight(CircleShape),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.Close,
                                contentDescription = stringResource(Res.string.close),
                            )
                        }
                    }
                }
            }
            item {
                ConnectedUsersCard(
                    users = users,
                    hostId = hostId,
                    isHost = isHost,
                    currentUserId = currentUserId,
                    voiceMicByUser = voiceMicByUser,
                    nowMs = nowMs,
                    onKick = manager::kickUser,
                    onBlock = manager::blockUser,
                    onSetCoHost = { userId, coHost -> manager.setCoHost(userId, coHost) },
                )
            }
            users.firstOrNull { it.userId != currentUserId }?.let { partner ->
                item {
                    AuDuoFavoritePartnerToggle(
                        manager = manager,
                        partnerUsername = partner.username,
                        roomCode = roomCode,
                    )
                }
            }
            if (canModerate && pendingJoinRequests.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionTitle(stringResource(Res.string.listen_together_pending_users))
                        Spacer(modifier = Modifier.height(2.dp))
                        pendingJoinRequests.forEach { request ->
                            key(request.userId) {
                                PendingJoinRequestRow(
                                    request = request,
                                    enabled = authenticated,
                                    onApprove = { manager.approveJoin(request.userId) },
                                    onReject = { manager.rejectJoin(request.userId) },
                                )
                            }
                        }
                    }
                }
            }
            if (canModerate && pendingSuggestions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionTitle(stringResource(Res.string.listen_together_pending_suggestions))
                        Button(
                            onClick = { manager.approveAllSuggestions() },
                            enabled = authenticated,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        Res.string.listen_together_approve_all_suggestions,
                                        pendingSuggestions.size,
                                    ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        pendingSuggestions.forEach { suggestion ->
                            key(suggestion.id) {
                                PendingSuggestionRow(
                                    suggestion = suggestion,
                                    enabled = authenticated,
                                    onApprove = { manager.approveSuggestion(suggestion.id) },
                                    onReject = { manager.rejectSuggestion(suggestion.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pengaturan room dari tombol gear di header: kode room, salin kode,
 * bagikan, privasi publik/privat, acc (persetujuan masuk), dan nama
 * room. Yang mengubah privasi/acc/nama hanya host; member lain tetap
 * bisa melihat dan menyalin/membagikan kode.
 */
@Composable
private fun RoomSettingsDialog(
    manager: ListenTogetherManager,
    roomCode: String,
    visibility: String,
    requireApproval: Boolean,
    roomName: String,
    isHost: Boolean,
    canManage: Boolean,
    onCopyCode: () -> Unit,
    onCopyLink: () -> Unit,
    onPrivacyChange: (visibility: String, requireApproval: Boolean, roomName: String?) -> Unit,
    onOpenFullSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var nameDraft by remember(roomName) { mutableStateOf(roomName) }
    val autoApproveJoins by manager.autoApproveJoinRequests.collectAsState()
    val autoApproveSuggestions by manager.autoApproveSongSuggestions.collectAsState()
    val syncHostVolume by manager.syncHostVolume.collectAsState()
    val username by manager.username.collectAsState()
    val serverUrl by manager.serverUrl.collectAsState()
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .verticalScrollWithDrag(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.listen_together_room_settings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = onDismiss,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.tvFocusHighlight(CircleShape),
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.Close,
                            contentDescription = stringResource(Res.string.close),
                        )
                    }
                }
                RoomCodeCard(
                    roomCode = roomCode,
                    onCopyCode = onCopyCode,
                    onCopyLink = onCopyLink,
                )
                RoomPrivacyCard(
                    visibility = visibility,
                    requireApproval = requireApproval,
                    roomName = nameDraft,
                    isHost = isHost,
                    onPrivacyChange = { newVisibility, newRequireApproval ->
                        onPrivacyChange(newVisibility, newRequireApproval, nameDraft)
                    },
                    onRoomNameChange = if (isHost) ({ nameDraft = it }) else null,
                )
                AuDuoRoomSettingsCard(
                    enabled = canManage,
                    username = username,
                    serverUrl = serverUrl,
                    autoApproveJoins = autoApproveJoins,
                    autoApproveSuggestions = autoApproveSuggestions,
                    syncHostVolume = syncHostVolume,
                    onAutoApproveJoinsChange = manager::setAutoApproveJoinRequests,
                    onAutoApproveSuggestionsChange = manager::setAutoApproveSongSuggestions,
                    onSyncHostVolumeChange = manager::setSyncHostVolume,
                    onOpenFullSettings = onOpenFullSettings,
                )
                if (isHost && nameDraft.trim() != roomName.trim()) {
                    Button(
                        onClick = { onPrivacyChange(visibility, requireApproval, nameDraft) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.save), maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** Durasi bergabung member, mis. bergabung 12 mnt lalu atau 1 j 5 mnt lalu. */
@Composable
private fun joinedAgoLabel(
    joinedAtMs: Long,
    nowMs: Long,
): String? {
    if (joinedAtMs <= 0L) return null
    val elapsedMinutes = ((nowMs - joinedAtMs).coerceAtLeast(0L)) / 60_000L
    return when {
        elapsedMinutes < 1L -> stringResource(Res.string.listen_together_joined_just_now)
        elapsedMinutes < 60L ->
            stringResource(Res.string.listen_together_joined_minutes_ago, elapsedMinutes.toInt())
        elapsedMinutes < 24L * 60L ->
            stringResource(
                Res.string.listen_together_joined_hours_minutes_ago,
                (elapsedMinutes / 60L).toInt(),
                (elapsedMinutes % 60L).toInt(),
            )
        else ->
            stringResource(
                Res.string.listen_together_joined_days_ago,
                (elapsedMinutes / (24L * 60L)).toInt(),
            )
    }
}

/**
 * Daftar member room: avatar inisial, nama, badge Host/Co-host, titik
 * online/offline, dan ikon mic bila mic member menyala. Menu titik tiga
 * tetap memuat keluarkan/blokir seperti sebelumnya.
 */
@Composable
private fun ConnectedUsersCard(
    users: List<UserInfo>,
    hostId: String,
    isHost: Boolean,
    currentUserId: String?,
    voiceMicByUser: Map<String, Boolean> = emptyMap(),
    nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    onKick: (String) -> Unit,
    onBlock: (UserInfo) -> Unit,
    onSetCoHost: (String, Boolean) -> Unit = { _, _ -> },
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            users.forEachIndexed { index, user ->
                key(user.userId) {
                    if (index > 0) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 72.dp, end = 16.dp)
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        )
                    }
                    val isSelf = user.userId == currentUserId
                    MemberRow(
                        user = user,
                        isHost = user.userId == hostId,
                        micEnabled = voiceMicByUser[user.userId] == true,
                        nowMs = nowMs,
                        showKick = isHost && !isSelf,
                        showBlock = !isSelf,
                        // Menu angkat/turunkan co-host hanya buat host,
                        // bukan buat diri sendiri dan bukan buat host.
                        showSetCoHost = isHost && !isSelf && user.userId != hostId,
                        onKick = { onKick(user.userId) },
                        onBlock = { onBlock(user) },
                        onSetCoHost = { onSetCoHost(user.userId, !user.isCoHost) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberRow(
    user: UserInfo,
    isHost: Boolean,
    micEnabled: Boolean = false,
    nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    showKick: Boolean,
    showBlock: Boolean,
    showSetCoHost: Boolean = false,
    onKick: () -> Unit,
    onBlock: () -> Unit,
    onSetCoHost: () -> Unit = {},
) {
    var menuExpanded by remember(user.userId) { mutableStateOf(false) }
    val hasMenu = showKick || showBlock || showSetCoHost
    val isCoHost = user.isCoHost && !isHost
    val joinedLabel = joinedAgoLabel(user.joinedAtMs, nowMs)
    val containerColor =
        if (user.isConnected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val contentColor =
        if (user.isConnected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Box {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasMenu) { menuExpanded = true }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.size(44.dp)) {
                Box(
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(containerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            user.username
                                .firstOrNull()
                                ?.uppercaseChar()
                                ?.toString()
                                .orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                    )
                }
                // Titik online/offline di pojok avatar.
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(
                                if (user.isConnected) {
                                    Color(0xFF22C55E)
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            ),
                )
                if (isHost) {
                    HostCrownBadge(modifier = Modifier.align(Alignment.TopEnd))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = user.username,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isHost) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(
                                text = stringResource(Res.string.listen_together_host),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isCoHost) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(Res.string.listen_together_co_host),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text =
                        stringResource(
                            if (user.isConnected) {
                                Res.string.listen_together_member_online
                            } else {
                                Res.string.listen_together_member_offline
                            },
                        ) + (joinedLabel?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (micEnabled) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Mic,
                        contentDescription =
                            stringResource(Res.string.listen_together_voice_peer_mic_on, user.username),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (hasMenu) {
                IconButton(
                    onClick = { menuExpanded = true },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.tvFocusHighlight(CircleShape),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.MoreVert,
                        contentDescription = user.username,
                    )
                }
            }
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                text = user.username,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            if (showSetCoHost) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (user.isCoHost) {
                                    Res.string.listen_together_remove_co_host
                                } else {
                                    Res.string.listen_together_make_co_host
                                },
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (user.isCoHost) {
                                MetrolistIcons.Filled.PersonRemove
                            } else {
                                MetrolistIcons.Filled.PersonAdd
                            },
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onSetCoHost()
                    },
                )
            }
            if (showKick) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.kick_user)) },
                    leadingIcon = { Icon(MetrolistIcons.AutoMirrored.Filled.Logout, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onKick()
                    },
                )
            }
            if (showBlock) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.block)) },
                    leadingIcon = { Icon(MetrolistIcons.Outlined.Block, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onBlock()
                    },
                )
            }
        }
    }
}

@Composable
private fun HostCrownBadge(modifier: Modifier = Modifier) {
    val ringColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val chipColor = MaterialTheme.colorScheme.primaryContainer
    val crownColor = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier =
            modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(ringColor)
                .padding(2.dp)
                .clip(CircleShape)
                .background(chipColor),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(11.dp)) {
            val w = size.width
            val h = size.height
            val crown =
                Path().apply {
                    moveTo(0f, h * 0.9f)
                    lineTo(0f, h * 0.2f)
                    lineTo(w * 0.28f, h * 0.5f)
                    lineTo(w * 0.5f, 0f)
                    lineTo(w * 0.72f, h * 0.5f)
                    lineTo(w, h * 0.2f)
                    lineTo(w, h * 0.9f)
                    close()
                }
            drawPath(crown, crownColor)
        }
    }
}

@Composable
private fun PendingJoinRequestRow(
    request: ListenTogetherJoinRequest,
    enabled: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    PendingActionRow(
        enabled = enabled,
        leading = { AvatarLetter(request.username) },
        title = request.username,
        subtitle = null,
        onApprove = onApprove,
        onReject = onReject,
    )
}

@Composable
private fun PendingSuggestionRow(
    suggestion: ListenTogetherSuggestion,
    enabled: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    PendingActionRow(
        enabled = enabled,
        leading = { TrackThumb(suggestion.trackInfo) },
        title = suggestion.trackInfo.title,
        subtitle = suggestion.trackInfo.artist,
        onApprove = onApprove,
        onReject = onReject,
    )
}

private val PendingOuterRadius = 24.dp
private val PendingInnerRadius = 4.dp

@Composable
private fun PendingActionRow(
    enabled: Boolean,
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape =
                RoundedCornerShape(
                    topStart = PendingOuterRadius,
                    bottomStart = PendingOuterRadius,
                    topEnd = PendingInnerRadius,
                    bottomEnd = PendingInnerRadius,
                ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                leading()
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    subtitle?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        PendingActionButton(
            enabled = enabled,
            onClick = onApprove,
            icon = MetrolistIcons.Filled.Check,
            contentDescription = stringResource(Res.string.approve),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(PendingInnerRadius),
        )
        PendingActionButton(
            enabled = enabled,
            onClick = onReject,
            icon = MetrolistIcons.Filled.Close,
            contentDescription = stringResource(Res.string.reject),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape =
                RoundedCornerShape(
                    topStart = PendingInnerRadius,
                    bottomStart = PendingInnerRadius,
                    topEnd = PendingOuterRadius,
                    bottomEnd = PendingOuterRadius,
                ),
        )
    }
}

@Composable
private fun PendingActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    shape: Shape,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(56.dp).fillMaxHeight(),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun AvatarLetter(text: String) {
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                .orEmpty(),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun TrackThumb(trackInfo: TrackInfo) {
    Box(
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            trackInfo.title
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                .orEmpty(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ServerRow(
    server: ListenTogetherServer,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(serverName(server), style = MaterialTheme.typography.titleMedium)
            Text(
                "${stringResource(
                    server.location,
                )} -\u00a0${server.operator ?: stringResource(Res.string.listen_together_custom_server_maintainer)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                server.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        onEdit?.let {
            IconButton(onClick = it, shapes = IconButtonDefaults.shapes()) {
                Icon(MetrolistIcons.Default.Edit, contentDescription = stringResource(Res.string.listen_together_edit_server))
            }
        }
        onRemove?.let {
            IconButton(onClick = it, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    MetrolistIcons.Default.Delete,
                    contentDescription = stringResource(Res.string.remove_server),
                )
            }
        }
    }
}

@Composable
private fun ListenTogetherTextDialog(
    title: String,
    label: String,
    value: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    isValid: (String) -> Boolean = String::isNotBlank,
    errorMessage: String = stringResource(Res.string.required),
) {
    val text = remember(value) { TextFieldState(value) }
    var rejectedText by remember(value) { mutableStateOf<String?>(null) }
    val error = if (rejectedText != null) errorMessage else null
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect {
            if (text.text.toString() != rejectedText) rejectedText = null
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.verticalScrollWithDrag(rememberScrollState()).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    state = text,
                    label = { Text(label) },
                    isError = error != null,
                    supportingText =
                        error?.let {
                            {
                                Text(
                                    text = it,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
                    Button(
                        onClick = {
                            val submitted = text.text.toString()
                            if (!isValid(submitted.trim())) {
                                rejectedText = submitted
                            } else {
                                onConfirm(submitted.trim())
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(confirmText) }
                }
            }
        }
    }
}

@Composable
private fun ListenTogetherUnavailable(
    onNavigateBack: (() -> Unit)?,
    bottomInset: Dp,
) {
    SettingsSubScreen(
        title = stringResource(Res.string.listen_together),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
    ) {
        SettingsSubScreenGroup {
            Text(stringResource(Res.string.listen_together_not_configured), modifier = Modifier.padding(24.dp))
        }
    }
}

@Composable
internal fun listenTogetherPresentationMessages(): Map<ListenTogetherText, String> =
    mapOf(
        ListenTogetherText.CONNECTION_FAILED to stringResource(Res.string.listen_together_connection_failed),
        ListenTogetherText.ROOM_CREATED to stringResource(Res.string.listen_together_log_room_created),
        ListenTogetherText.JOINED_ROOM to stringResource(Res.string.listen_together_log_joined_room),
        ListenTogetherText.JOIN_REJECTED to stringResource(Res.string.listen_together_log_join_rejected),
        ListenTogetherText.KICKED to stringResource(Res.string.listen_together_log_kicked_from_room),
        ListenTogetherText.SERVER_ERROR to stringResource(Res.string.listen_together_log_server_error),
        ListenTogetherText.BLOCKED_BY_HOST to stringResource(Res.string.listen_together_blocked_by_host),
        ListenTogetherText.BUFFER_WAIT to stringResource(Res.string.listen_together_log_waiting_for_buffers),
        ListenTogetherText.HOST_CHANGED to stringResource(Res.string.listen_together_log_host_changed),
        ListenTogetherText.USER_JOINED to stringResource(Res.string.listen_together_log_user_joined),
        ListenTogetherText.USER_LEFT to stringResource(Res.string.listen_together_log_user_left),
        ListenTogetherText.RECONNECTED to stringResource(Res.string.listen_together_log_reconnected_to_room),
        ListenTogetherText.SUGGESTION_SUBMITTED to stringResource(Res.string.listen_together_suggestion_submitted),
        ListenTogetherText.SUGGESTION_APPROVED to stringResource(Res.string.listen_together_suggestion_approved),
        ListenTogetherText.SUGGESTION_REJECTED to stringResource(Res.string.listen_together_suggestion_rejected),
        ListenTogetherText.QUEUE_TOO_LARGE to stringResource(Res.string.listen_together_queue_too_large),
        ListenTogetherText.TRACK_LOAD_FAILED to stringResource(Res.string.listen_together_track_load_failed),
        ListenTogetherText.BECAME_HOST to stringResource(Res.string.listen_together_became_host),
        ListenTogetherText.SUGGESTION_RECEIVED to stringResource(Res.string.listen_together_log_suggestion_received),
        ListenTogetherText.VOICE_MIC_PERMISSION_DENIED to stringResource(Res.string.listen_together_voice_mic_permission_denied),
        ListenTogetherText.FALLBACK_RELAY to stringResource(Res.string.listen_together_fallback_relay),
        ListenTogetherText.FALLBACK_RELAY_NEW_ROOM to stringResource(Res.string.listen_together_fallback_relay_new_room),
        ListenTogetherText.VOICE_MIC_NOT_FOUND to stringResource(Res.string.listen_together_voice_mic_not_found),
        ListenTogetherText.VOICE_MIC_UNAVAILABLE to stringResource(Res.string.listen_together_voice_mic_unavailable),
        ListenTogetherText.CHAT_SEND_FAILED to stringResource(Res.string.listen_together_chat_send_failed),
        ListenTogetherText.SERVER_REJECTED to stringResource(Res.string.listen_together_server_rejected),
        ListenTogetherText.ROOM_NOT_FOUND to stringResource(Res.string.listen_together_room_not_found),
        ListenTogetherText.ROOM_FULL to stringResource(Res.string.listen_together_room_full),
        ListenTogetherText.SESSION_GONE to stringResource(Res.string.listen_together_session_gone),
    )

@Composable
fun ListenTogetherGlobalEvents(
    manager: ListenTogetherManager,
    onMessage: suspend (String) -> Unit,
) {
    val guestAddedSongFormat by
        rememberUpdatedState(stringResource(Res.string.listen_together_guest_added_song, "%1\$s", "%2\$s"))
    val hostChanged by rememberUpdatedState(stringResource(Res.string.listen_together_log_host_changed))
    val becameHost by rememberUpdatedState(stringResource(Res.string.listen_together_became_host))
    val currentOnMessage by rememberUpdatedState(onMessage)
    LaunchedEffect(manager) {
        manager.events.collect { event ->
            if (event is ListenTogetherEvent.SuggestionAutoApproved) {
                // Pemberitahuan singkat di host: nama tamu + judul lagu.
                // Snackbar melayang, posisi gulir tidak diganggu.
                currentOnMessage(
                    guestAddedSongFormat
                        .replace("%1\$s", event.suggestion.fromUsername)
                        .replace("%2\$s", event.suggestion.trackInfo.title),
                )
            } else if (event is ListenTogetherEvent.Notice) {
                when (event.key) {
                    ListenTogetherText.HOST_CHANGED -> currentOnMessage(hostChanged)
                    ListenTogetherText.BECAME_HOST -> currentOnMessage(becameHost)
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun ListenTogetherEvents(
    manager: ListenTogetherManager,
    onMessage: (message: String, isFailure: Boolean) -> Unit,
) {
    val messages = listenTogetherPresentationMessages()
    val roomCode =
        manager.roomState
            .collectAsState()
            .value
            ?.roomCode
    val roomCreatedMessage = roomCode?.let { stringResource(Res.string.listen_together_room_created, it) }
    val blockedByHostMessage = stringResource(Res.string.listen_together_blocked_by_host)
    val userIsBlockedMessage = stringResource(Res.string.listen_together_you_are_blocked)
    val currentMessages by rememberUpdatedState(messages)
    val currentRoomCreatedMessage by rememberUpdatedState(roomCreatedMessage)
    val currentBlockedByHostMessage by rememberUpdatedState(blockedByHostMessage)
    val currentUserIsBlockedMessage by rememberUpdatedState(userIsBlockedMessage)
    val currentVoiceUnavailableMessage by rememberUpdatedState(stringResource(Res.string.listen_together_voice_unavailable))
    val currentOnMessage by rememberUpdatedState(onMessage)

    LaunchedEffect(manager) {
        manager.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.VoiceUnavailable -> {
                    currentOnMessage(currentVoiceUnavailableMessage, false)
                }

                is ListenTogetherEvent.VoiceSignalReceived -> {
                    // Consumed by the voice engine, not shown to the user.
                    return@collect
                }

                is ListenTogetherEvent.Notice -> {
                    if (event.key == ListenTogetherText.HOST_CHANGED || event.key == ListenTogetherText.BECAME_HOST) return@collect
                    currentOnMessage(
                        if (event.key == ListenTogetherText.ROOM_CREATED) {
                            currentRoomCreatedMessage ?: currentMessages.getValue(event.key)
                        } else {
                            currentMessages.getValue(event.key)
                        },
                        false,
                    )
                }

                is ListenTogetherEvent.Failure -> {
                    val message =
                        when (event.reason) {
                            RejectionReasons.BLOCKED_BY_HOST -> currentBlockedByHostMessage
                            RejectionReasons.USER_IS_BLOCKED -> currentUserIsBlockedMessage
                            else -> currentMessages.getValue(event.key)
                        }
                    currentOnMessage(message, true)
                }

                is ListenTogetherEvent.SuggestionAutoApproved,
                is ListenTogetherEvent.Reconnecting,
                -> {
                    return@collect
                }
            }
        }
    }
}

private fun List<ListenTogetherLogEntry>.toShareText(): String =
    joinToString(separator = "\n") { entry ->
        buildString {
            append(entry.timestamp)
            append(" - ")
            append(entry.level.name)
            append(": ")
            append(entry.message)
        }
    }

@Composable
private fun serverName(server: ListenTogetherServer): String = server.name ?: stringResource(Res.string.listen_together_custom_server_name)
