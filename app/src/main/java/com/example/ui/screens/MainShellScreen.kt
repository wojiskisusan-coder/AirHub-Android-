package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BadgeTier
import com.example.data.CallSessionDoc
import com.example.data.FirebaseProvider
import com.example.data.GroupDoc
import com.example.data.UserPublicProfile
import com.example.realtime.RelayWebSocketClient
import com.example.ui.components.AirHubLogoMark
import com.example.ui.components.AnimatedCommunitiesLucideIcon
import com.example.ui.components.AnimatedMessageLucideIcon
import com.example.ui.components.AnimatedPhoneRingLucideIcon
import com.example.ui.components.AnimatedQrMatrixLucideIcon
import com.example.ui.components.AnimatedStatusOrbitLucideIcon
import com.example.ui.components.AnimatedThemeOrbLucideIcon
import com.example.ui.components.AvatarMediaEditorDialog
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.ContactInfoDrawerSheet
import com.example.ui.components.GroupInfoDrawerSheet
import com.example.ui.components.LucideIcons
import com.example.ui.components.OfflineIndicator
import com.example.ui.components.ProfileQrModal
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.TelegramDoodleBackdrop
import com.example.ui.viewmodel.AirHubViewModel
import com.example.ui.viewmodel.MainNavTab
import kotlinx.coroutines.launch

@Composable
fun MainShellScreen(
    vm: AirHubViewModel,
    me: UserPublicProfile,
    email: String,
    onOpenPermissionsModal: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val airColors = LocalAirHubColors.current

    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val isGuest by vm.isGuestMode.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val publicCommunities by vm.publicCommunities.collectAsStateWithLifecycle()
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    val calls by vm.calls.collectAsStateWithLifecycle()
    val sharedPhones by vm.sharedPhones.collectAsStateWithLifecycle()
    val myPrivate by vm.myPrivate.collectAsStateWithLifecycle()

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val activePeerUid by vm.activePeerUid.collectAsStateWithLifecycle()
    val activeGroupId by vm.activeGroupId.collectAsStateWithLifecycle()
    val directMessages by vm.currentDirectMessages.collectAsStateWithLifecycle()
    val groupMessages by vm.currentGroupMessages.collectAsStateWithLifecycle()
    val decryptedCache by vm.decryptedCache.collectAsStateWithLifecycle()
    val isOffline by vm.isOffline.collectAsStateWithLifecycle()

    val onlineUids by RelayWebSocketClient.onlineAccounts.collectAsStateWithLifecycle()
    val typingPeers by RelayWebSocketClient.typingByAccount.collectAsStateWithLifecycle()
    val activityByPeer by RelayWebSocketClient.activityByAccount.collectAsStateWithLifecycle()
    val activeKeys by vm.activeKeys.collectAsStateWithLifecycle()

    val activeCall by vm.activeCallSession.collectAsStateWithLifecycle()
    val incomingRinging by vm.incomingRingingCall.collectAsStateWithLifecycle()
    val callStats by vm.callTransport.stats.collectAsStateWithLifecycle()
    val remotePeers by vm.callTransport.remotePeers.collectAsStateWithLifecycle()
    val localVideoTrack by vm.callTransport.localVideoTrack.collectAsStateWithLifecycle()
    val isMicMuted by vm.callTransport.isMicMuted.collectAsStateWithLifecycle()
    val isCamMuted by vm.callTransport.isCamMuted.collectAsStateWithLifecycle()
    val isScreenSharing by vm.callTransport.isScreenSharing.collectAsStateWithLifecycle()
    val isSpeakerOn by vm.callTransport.isSpeakerOn.collectAsStateWithLifecycle()

    var directoryOpen by remember { mutableStateOf(false) }
    var groupCreateOpen by remember { mutableStateOf<String?>(null) }
    var qrModalOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var adminOpen by remember { mutableStateOf(false) }
    var avatarEditorOpen by remember { mutableStateOf(false) }
    var contactInfoOpen by remember { mutableStateOf(false) }
    var groupInfoOpen by remember { mutableStateOf(false) }
    var forwardText by remember { mutableStateOf<String?>(null) }

    var pendingCallRequest by remember { mutableStateOf<PendingCallParams?>(null) }
    var pendingAcceptCall by remember { mutableStateOf<CallSessionDoc?>(null) }
    val callPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        val mic = granted[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val cam = granted[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

        pendingCallRequest?.let { req ->
            pendingCallRequest = null
            vm.startCall(
                calleeIds = req.calleeIds,
                mode = req.mode,
                isGroupCall = req.isGroup,
                groupId = req.groupId,
                groupName = req.groupName,
                hasMicPermission = mic,
                hasCameraPermission = cam
            )
        }
        pendingAcceptCall?.let { call ->
            pendingAcceptCall = null
            vm.acceptIncomingCall(call, mic, cam)
        }
    }

    fun launchCallWithPerms(calleeIds: List<String>, mode: String, isGroup: Boolean = false, groupId: String? = null, groupName: String? = null) {
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (mic && (mode != "video" || cam)) {
            vm.startCall(calleeIds, mode, isGroup, groupId, groupName, mic, cam)
        } else {
            pendingCallRequest = PendingCallParams(calleeIds, mode, isGroup, groupId, groupName)
            callPermLauncher.launch(
                if (mode == "video") arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                else arrayOf(Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    fun acceptCallWithPerms(call: CallSessionDoc) {
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (mic && (call.mode != "video" || cam)) {
            vm.acceptIncomingCall(call, mic, cam)
        } else {
            pendingAcceptCall = call
            callPermLauncher.launch(
                if (call.mode == "video") arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                else arrayOf(Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    val activePeer = remember(activePeerUid, users) {
        activePeerUid?.let { id ->
            users.firstOrNull { it.uid == id } ?: UserPublicProfile(uid = id, displayName = "AirHub Contact", handle = "@${id.take(8)}")
        }
    }
    val activeConv = remember(activePeerUid, conversations, me.uid) {
        activePeerUid?.let { pid ->
            val cid = FirebaseProvider.makeConversationId(me.uid, pid)
            conversations.firstOrNull { it.id == cid }
        }
    }
    val activeGroup = remember(activeGroupId, groups, publicCommunities) {
        activeGroupId?.let { gid -> (groups + publicCommunities).firstOrNull { it.id == gid } }
    }
    val pendingRequestCount = remember(conversations, me.uid) {
        conversations.count { it.requestStatus == "pending" && it.requesterId != me.uid }
    }
    val activeStatusAuthorIds = remember(statuses) {
        val now = System.currentTimeMillis()
        statuses.filter { it.expiresAtMs == 0L || it.expiresAtMs > now }.map { it.authorId }.toSet()
    }
    val isSuperAdmin = FirebaseProvider.isSuperAdminEmail(email)

    val toggleQuickColorMode = {
        val next = if (airColors.isDark) "light" else "dark"
        vm.updateColorMode(next)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(airColors.background)
    ) {
        val isTabletExpanded = maxWidth >= 768.dp
        val inConversationDetail = activePeer != null || activeGroup != null

        BackHandler(enabled = !isTabletExpanded && (inConversationDetail || selectedTab == MainNavTab.PROFILE)) {
            if (inConversationDetail) {
                vm.openDirectChat(null)
                vm.openGroupChat(null)
            } else if (selectedTab == MainNavTab.PROFILE) {
                vm.selectTab(MainNavTab.CHATS)
            }
        }

        if (isTabletExpanded) {
            // ==================== DESKTOP / TABLET EXACT 3-PANE LAYOUT (App.tsx) ====================
            Row(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                // Far-Left 68dp Navigation Rail (`bg-rail border-r border-border`)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .width(68.dp)
                        .fillMaxHeight()
                        .background(airColors.railBg)
                        .padding(vertical = 12.dp, horizontal = 6.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { vm.selectTab(MainNavTab.CHATS) }
                                .padding(bottom = 8.dp)
                        ) {
                            AirHubLogoMark(size = 40.dp)
                        }

                        primaryTabs().forEach { tab ->
                            val selected = selectedTab == tab
                            val badge = if (tab == MainNavTab.CHATS) pendingRequestCount else 0
                            Box(contentAlignment = Alignment.TopEnd) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) airColors.accent else Color.Transparent,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { vm.selectTab(tab) }
                                        .testTag("rail_tab_${tab.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        TabAnimatedIcon(
                                            tab = tab,
                                            active = selected,
                                            tint = if (selected) airColors.accentForeground else airColors.mutedForeground
                                        )
                                    }
                                }
                                if (badge > 0) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(airColors.primary)
                                    ) {
                                        Text(
                                            text = badge.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = airColors.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom utility stack matching App.tsx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isSuperAdmin) {
                            IconButton(
                                onClick = { adminOpen = true },
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(16.dp))
                            ) {
                                VerifiedBadge(BadgeTier.GOLD, size = 20.dp, interactive = false)
                            }
                        }
                        IconButton(
                            onClick = toggleQuickColorMode,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(16.dp))
                        ) {
                            AnimatedThemeOrbLucideIcon(
                                isDark = airColors.isDark,
                                tint = airColors.mutedForeground,
                                size = 20.dp
                            )
                        }
                        IconButton(
                            onClick = { qrModalOpen = true },
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).testTag("topbar_qr")
                        ) {
                            AnimatedQrMatrixLucideIcon(tint = airColors.mutedForeground, size = 20.dp)
                        }
                        IconButton(
                            onClick = { settingsOpen = true },
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).testTag("topbar_settings")
                        ) {
                            Icon(LucideIcons.Settings, contentDescription = "Settings", tint = airColors.mutedForeground, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .let {
                                    if (selectedTab == MainNavTab.PROFILE) it.border(2.dp, airColors.primary, CircleShape)
                                    else it
                                }
                                .clickable {
                                    vm.openDirectChat(null)
                                    vm.openGroupChat(null)
                                    vm.selectTab(MainNavTab.PROFILE)
                                }
                                .testTag("nav_tab_profile")
                        ) {
                            AvatarMediaView(me.displayName, me.avatarUrl, me.accentColor, size = 32.dp)
                        }
                    }
                }

                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(airColors.border))

                // Master Column (`w-[372px]` / `bg-card border-r border-border`)
                Column(
                    modifier = Modifier
                        .width(372.dp)
                        .fillMaxHeight()
                        .background(airColors.card)
                ) {
                    ShellTopHeader(
                        title = if (selectedTab == MainNavTab.CHATS) "AirHub" else selectedTab.label,
                        me = me,
                        isOffline = isOffline,
                        isGuest = isGuest,
                        isSuperAdmin = isSuperAdmin,
                        showMobileLogoAndTheme = false,
                        onQr = { qrModalOpen = true },
                        onSearch = { directoryOpen = true },
                        onToggleColorMode = toggleQuickColorMode,
                        onNewGroup = { groupCreateOpen = "group" },
                        onOpenAccount = { vm.selectTab(MainNavTab.PROFILE) },
                        onOpenSettings = { settingsOpen = true },
                        onOpenAdmin = { adminOpen = true }
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        TabBodyContent(
                            tab = selectedTab,
                            vm = vm,
                            me = me,
                            email = email,
                            isGuest = isGuest,
                            prefs = prefs,
                            users = users,
                            conversations = conversations,
                            groups = groups,
                            publicCommunities = publicCommunities,
                            statuses = statuses,
                            calls = calls,
                            onlineUids = onlineUids,
                            typingPeers = typingPeers,
                            activityByPeer = activityByPeer,
                            activeStatusAuthorIds = activeStatusAuthorIds,
                            activePeerUid = activePeerUid,
                            activeGroupId = activeGroupId,
                            onOpenDirectory = { directoryOpen = true },
                            onOpenCreateGroup = { kind -> groupCreateOpen = kind },
                            onOpenQr = { qrModalOpen = true },
                            onOpenSettings = { settingsOpen = true },
                            onOpenPermissions = onOpenPermissionsModal,
                            onOpenAdmin = { adminOpen = true },
                            onOpenAvatarEditor = { avatarEditorOpen = true },
                            onPlaceCall = { ids, mode -> launchCallWithPerms(ids, mode) }
                        )
                    }
                    // E2EE footer matching `App.tsx`
                    HorizontalDivider(color = airColors.border)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Lock,
                            contentDescription = null,
                            tint = airColors.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "End-to-end encrypted",
                            fontSize = 11.sp,
                            color = airColors.mutedForeground
                        )
                    }
                }

                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(airColors.border))

                // Right Workspace Pane
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (!inConversationDetail && selectedTab == MainNavTab.PROFILE) {
                        AccountHubScreen(
                            profile = me,
                            email = email,
                            isGuestMode = isGuest,
                            liveRelayEnabled = prefs.liveRelayEnabled,
                            fcmSynced = prefs.lastFcmToken.isNotBlank(),
                            isDark = airColors.isDark,
                            activeThemeId = prefs.appThemeId,
                            onToggleColorMode = toggleQuickColorMode,
                            onChangeAvailability = { avail ->
                                scope.launch { vm.userRepo.updateMyPublicProfile(me.uid, mapOf("availability" to avail.wireValue)) }
                            },
                            onOpenAvatarEditor = { avatarEditorOpen = true },
                            onOpenQrModal = { qrModalOpen = true },
                            onOpenSettings = { settingsOpen = true },
                            onOpenPermissions = onOpenPermissionsModal,
                            onOpenAdminPanel = { adminOpen = true },
                            onSignOut = { vm.signOut(context) }
                        )
                    } else {
                        ConversationDetailPane(
                            vm = vm,
                            me = me,
                            activePeer = activePeer,
                            activeConv = activeConv,
                            activeGroup = activeGroup,
                            directMessages = directMessages,
                            groupMessages = groupMessages,
                            onlineUids = onlineUids,
                            typingPeers = typingPeers,
                            activityByPeer = activityByPeer,
                            prefs = prefs,
                            decryptedCache = decryptedCache,
                            showBackButton = false,
                            onBack = {},
                            onOpenDirectory = { directoryOpen = true },
                            onOpenNewGroup = { groupCreateOpen = "group" },
                            onStartDirectCall = { mode -> activePeer?.let { launchCallWithPerms(listOf(it.uid), mode) } },
                            onStartGroupCall = { mode ->
                                activeGroup?.let { grp ->
                                    launchCallWithPerms(grp.memberIds.filter { it != me.uid }, mode, true, grp.id, grp.name)
                                }
                            },
                            onOpenContactInfo = { contactInfoOpen = true },
                            onOpenGroupInfo = { groupInfoOpen = true },
                            onForwardRequest = { forwardText = it }
                        )
                    }
                }
            }
        } else {
            // ==================== COMPACT MOBILE LAYOUT (EXACT 1-TO-1 App.tsx) ====================
            when {
                inConversationDetail -> {
                    ConversationDetailPane(
                        vm = vm,
                        me = me,
                        activePeer = activePeer,
                        activeConv = activeConv,
                        activeGroup = activeGroup,
                        directMessages = directMessages,
                        groupMessages = groupMessages,
                        onlineUids = onlineUids,
                        typingPeers = typingPeers,
                        activityByPeer = activityByPeer,
                        prefs = prefs,
                        decryptedCache = decryptedCache,
                        showBackButton = true,
                        onBack = {
                            vm.openDirectChat(null)
                            vm.openGroupChat(null)
                        },
                        onOpenDirectory = { directoryOpen = true },
                        onOpenNewGroup = { groupCreateOpen = "group" },
                        onStartDirectCall = { mode -> activePeer?.let { launchCallWithPerms(listOf(it.uid), mode) } },
                        onStartGroupCall = { mode ->
                            activeGroup?.let { grp ->
                                launchCallWithPerms(grp.memberIds.filter { it != me.uid }, mode, true, grp.id, grp.name)
                            }
                        },
                        onOpenContactInfo = { contactInfoOpen = true },
                        onOpenGroupInfo = { groupInfoOpen = true },
                        onForwardRequest = { forwardText = it },
                        modifier = Modifier.fillMaxSize().statusBarsPadding()
                    )
                }
                selectedTab == MainNavTab.PROFILE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(airColors.background)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        Surface(
                            color = airColors.card.copy(alpha = 0.88f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    IconButton(onClick = { vm.selectTab(MainNavTab.CHATS) }) {
                                        Icon(LucideIcons.ArrowLeft, contentDescription = "Back", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                                    }
                                    Text(
                                        text = "Account & Profile",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = airColors.foreground
                                    )
                                }
                                HorizontalDivider(color = airColors.border)
                            }
                        }
                        AccountHubScreen(
                            profile = me,
                            email = email,
                            isGuestMode = isGuest,
                            liveRelayEnabled = prefs.liveRelayEnabled,
                            fcmSynced = prefs.lastFcmToken.isNotBlank(),
                            isDark = airColors.isDark,
                            activeThemeId = prefs.appThemeId,
                            onToggleColorMode = toggleQuickColorMode,
                            onChangeAvailability = { avail ->
                                scope.launch { vm.userRepo.updateMyPublicProfile(me.uid, mapOf("availability" to avail.wireValue)) }
                            },
                            onOpenAvatarEditor = { avatarEditorOpen = true },
                            onOpenQrModal = { qrModalOpen = true },
                            onOpenSettings = { settingsOpen = true },
                            onOpenPermissions = onOpenPermissionsModal,
                            onOpenAdminPanel = { adminOpen = true },
                            onSignOut = { vm.signOut(context) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Scaffold(
                        containerColor = airColors.card,
                        topBar = {
                            Column(Modifier.statusBarsPadding()) {
                                ShellTopHeader(
                                    title = if (selectedTab == MainNavTab.CHATS) "AirHub" else selectedTab.label,
                                    me = me,
                                    isOffline = isOffline,
                                    isGuest = isGuest,
                                    isSuperAdmin = isSuperAdmin,
                                    showMobileLogoAndTheme = true,
                                    onQr = { qrModalOpen = true },
                                    onSearch = { directoryOpen = true },
                                    onToggleColorMode = toggleQuickColorMode,
                                    onNewGroup = { groupCreateOpen = "group" },
                                    onOpenAccount = { vm.selectTab(MainNavTab.PROFILE) },
                                    onOpenSettings = { settingsOpen = true },
                                    onOpenAdmin = { adminOpen = true }
                                )
                            }
                        },
                        floatingActionButton = {
                            FloatingActionButton(
                                onClick = {
                                    if (selectedTab == MainNavTab.COMMUNITIES) {
                                        groupCreateOpen = "community"
                                    } else {
                                        directoryOpen = true
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = airColors.primary,
                                contentColor = airColors.onPrimary,
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("fab_new_chat")
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Plus,
                                    contentDescription = if (selectedTab == MainNavTab.COMMUNITIES) "New community" else "New chat or call",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        },
                        bottomBar = {
                            // Exact `App.tsx` 4-tab glass bottom navigation bar with sliding accent pill (`w-14 h-8 rounded-full bg-accent`)
                            Surface(
                                color = airColors.card.copy(alpha = 0.88f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.navigationBarsPadding()) {
                                    HorizontalDivider(color = airColors.border)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceAround,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        primaryTabs().forEach { tab ->
                                            val active = selectedTab == tab
                                            val badge = if (tab == MainNavTab.CHATS) pendingRequestCount else 0
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { vm.selectTab(tab) }
                                                    .padding(vertical = 4.dp)
                                                    .testTag("nav_tab_${tab.name.lowercase()}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .width(56.dp)
                                                            .height(32.dp)
                                                            .clip(CircleShape)
                                                            .background(if (active) airColors.accent else Color.Transparent)
                                                    ) {
                                                        TabAnimatedIcon(
                                                            tab = tab,
                                                            active = active,
                                                            tint = if (active) airColors.accentForeground else airColors.mutedForeground
                                                        )
                                                    }
                                                    if (badge > 0) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(end = 6.dp)
                                                                .size(16.dp)
                                                                .clip(CircleShape)
                                                                .background(airColors.primary)
                                                        ) {
                                                            Text(
                                                                text = badge.toString(),
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = airColors.onPrimary
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = tab.label,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (active) airColors.foreground else airColors.mutedForeground,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                            TabBodyContent(
                                tab = selectedTab,
                                vm = vm,
                                me = me,
                                email = email,
                                isGuest = isGuest,
                                prefs = prefs,
                                users = users,
                                conversations = conversations,
                                groups = groups,
                                publicCommunities = publicCommunities,
                                statuses = statuses,
                                calls = calls,
                                onlineUids = onlineUids,
                                typingPeers = typingPeers,
                                activityByPeer = activityByPeer,
                                activeStatusAuthorIds = activeStatusAuthorIds,
                                activePeerUid = activePeerUid,
                                activeGroupId = activeGroupId,
                                onOpenDirectory = { directoryOpen = true },
                                onOpenCreateGroup = { kind -> groupCreateOpen = kind },
                                onOpenQr = { qrModalOpen = true },
                                onOpenSettings = { settingsOpen = true },
                                onOpenPermissions = onOpenPermissionsModal,
                                onOpenAdmin = { adminOpen = true },
                                onOpenAvatarEditor = { avatarEditorOpen = true },
                                onPlaceCall = { ids, mode -> launchCallWithPerms(ids, mode) }
                            )
                        }
                    }
                }
            }
        }

        // Incoming / Active Call Overlay
        val overlayCall = activeCall ?: incomingRinging
        if (overlayCall != null) {
            CallOverlayScreen(
                call = overlayCall,
                myUid = me.uid,
                users = users,
                callBackgroundId = prefs.callBackgroundId,
                callTransport = vm.callTransport,
                stats = callStats,
                remotePeers = remotePeers,
                localVideoTrack = localVideoTrack,
                isMicMuted = isMicMuted,
                isCamMuted = isCamMuted,
                isScreenSharing = isScreenSharing,
                isSpeakerOn = isSpeakerOn,
                onAcceptCall = { acceptCallWithPerms(overlayCall) },
                onDeclineCall = { vm.declineIncomingCall(overlayCall) },
                onHangUp = { vm.hangUpActiveCall() },
                onInvitePeer = { targetUid ->
                    scope.launch {
                        vm.msgRepo.invitePeersToCall(overlayCall, me.displayName, listOf(targetUid))
                    }
                },
                onRequestPermissionsAndEnableCam = {
                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (hasCam) {
                        vm.callTransport.toggleCamera(true)
                    } else {
                        callPermLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                    }
                }
            )
        }
    }

    // ==================== MODALS & DRAWERS ====================

    if (directoryOpen) {
        FriendsAndDirectoryDialog(
            myUid = me.uid,
            users = users,
            conversations = conversations,
            onlineUids = onlineUids,
            onRemoteSearch = { q -> vm.userRepo.searchUsersByQuery(q) },
            onOpenDirectChat = { peer -> vm.selectTab(MainNavTab.CHATS); vm.openDirectChat(peer.uid) },
            onAcceptRequest = { peerUid -> scope.launch { vm.msgRepo.respondToConversationRequest(me.uid, peerUid, "accepted") } },
            onDeclineRequest = { peerUid -> scope.launch { vm.msgRepo.respondToConversationRequest(me.uid, peerUid, "declined") } },
            onDismiss = { directoryOpen = false }
        )
    }

    groupCreateOpen?.let { initialKind ->
        GroupCreateDialog(
            myUid = me.uid,
            users = users,
            initialKind = initialKind,
            onDismiss = { groupCreateOpen = null },
            onCreate = { name, kind, desc, cat, isPublic, memberIds ->
                scope.launch {
                    val created = vm.msgRepo.createGroup(
                        owner = me,
                        name = name,
                        kind = kind,
                        description = desc,
                        category = cat,
                        photoUrl = null,
                        accentColor = me.accentColor,
                        memberIds = memberIds,
                        isPublic = isPublic
                    )
                    groupCreateOpen = null
                    vm.selectTab(MainNavTab.CHATS)
                    vm.openGroupChat(created.id)
                }
            }
        )
    }

    if (qrModalOpen) {
        ProfileQrModal(
            profile = me,
            onDismiss = { qrModalOpen = false },
            onResolveScannedTarget = { raw ->
                qrModalOpen = false
                vm.handleDeepLinkOrQr(raw)
            }
        )
    }

    if (avatarEditorOpen) {
        AvatarMediaEditorDialog(
            uid = me.uid,
            onDismiss = { avatarEditorOpen = false },
            onAvatarUploaded = { newUrl ->
                scope.launch {
                    if (!isGuest) vm.userRepo.updateMyPublicProfile(me.uid, mapOf("avatarUrl" to newUrl))
                    vm.showToast("Profile avatar updated")
                }
            }
        )
    }

    if (settingsOpen) {
        val backupJson = remember(me.uid, activeKeys) {
            vm.crypto.exportRecoveryKeyString(me.uid)
        }
        SettingsDialog(
            profile = me,
            prefs = prefs,
            isGuestMode = isGuest,
            recoveryBackupJson = backupJson,
            onSaveProfile = { dName, handle, role, company, loc, bio ->
                scope.launch {
                    vm.userRepo.updateMyPublicProfile(
                        me.uid,
                        mapOf(
                            "displayName" to dName.trim(),
                            "handle" to FirebaseProvider.normalizeHandle(handle, dName),
                            "role" to role.trim(),
                            "company" to company.trim(),
                            "location" to loc.trim(),
                            "bio" to bio.trim()
                        )
                    )
                    vm.showToast("Profile saved")
                }
            },
            onUpdateVrt = { vm.updateVrtPrefs(it) },
            onUpdateColorMode = { vm.updateColorMode(it) },
            onUpdateAppTheme = { vm.updateAppTheme(it) },
            onUpdateCallBackground = { vm.updateCallBackground(it) },
            onUpdateFont = { vm.updateFontId(it) },
            onToggleLiveRelay = { enabled ->
                scope.launch { vm.userPrefs.setLiveRelayEnabled(enabled) }
            },
            onImportRecoveryKey = { json ->
                scope.launch {
                    runCatching {
                        val imported = vm.crypto.importRecoveryKeyString(me.uid, json)
                        vm.userRepo.updatePrivateSettings(
                            me.uid,
                            mapOf(
                                "e2eeSyncedKey" to mapOf(
                                    "kty" to imported.syncedKeyJwk.kty,
                                    "crv" to imported.syncedKeyJwk.crv,
                                    "x" to imported.syncedKeyJwk.x,
                                    "y" to imported.syncedKeyJwk.y,
                                    "d" to imported.syncedKeyJwk.d
                                )
                            )
                        )
                        vm.showToast("Recovery key imported!")
                    }.onFailure {
                        vm.showToast("Invalid recovery key JSON")
                    }
                }
            },
            onRotateKeys = {
                scope.launch {
                    vm.userRepo.rotateIdentityKeyPair(me.uid, me, myPrivate)
                    vm.showToast("Rotated identity E2EE keypair (old keys preserved in ring)")
                }
            },
            onRequestPhoneVerification = { phone ->
                scope.launch {
                    vm.userRepo.requestPhoneVerification(me.uid, phone)
                    vm.showToast("Phone verification submitted for admin review")
                }
            },
            onOpenPermissions = onOpenPermissionsModal,
            onShowToast = { vm.showToast(it) },
            onDismiss = { settingsOpen = false }
        )
    }

    if (adminOpen) {
        AdminPanelDialog(
            users = users,
            onGrantBadge = { targetUid, tier ->
                scope.launch {
                    vm.userRepo.grantUserBadge(targetUid, tier, tier.defaultPerks, me.uid)
                    vm.showToast("Updated badge to ${tier.shortLabel}")
                }
            },
            onApprovePhone = { targetUid ->
                scope.launch {
                    val target = users.firstOrNull { it.uid == targetUid }
                    vm.userRepo.adminApprovePhoneVerification(targetUid, target?.location.orEmpty().ifBlank { "Verified" })
                    vm.showToast("Approved phone verification")
                }
            },
            onDismiss = { adminOpen = false }
        )
    }

    if (contactInfoOpen && activePeer != null) {
        val trust = vm.msgRepo.computeConversationTrust(me.uid, isGuest, activePeer, activeConv)
        val phoneFromPeer = sharedPhones.firstOrNull { it.ownerId == activePeer.uid }?.phoneNumber
        val iSharePhone = sharedPhones.any { it.ownerId == me.uid && it.viewerUid == activePeer.uid }
        val mutual = groups.filter { activePeer.uid in it.memberIds }
        ContactInfoDrawerSheet(
            peer = activePeer,
            trustState = trust,
            isOnline = activePeer.uid in onlineUids,
            sharedPhoneFromPeer = phoneFromPeer,
            isSharingMyPhoneWithPeer = iSharePhone,
            myPhoneVerified = me.phoneVerified,
            mutualGroups = mutual,
            onDismiss = { contactInfoOpen = false },
            onStartAudioCall = { contactInfoOpen = false; launchCallWithPerms(listOf(activePeer.uid), "audio") },
            onStartVideoCall = { contactInfoOpen = false; launchCallWithPerms(listOf(activePeer.uid), "video") },
            onToggleShareMyPhone = { enable ->
                scope.launch {
                    if (enable) vm.userRepo.grantPhoneShare(me.uid, activePeer.uid, myPrivate?.phoneNumber.orEmpty())
                    else vm.userRepo.revokePhoneShare(me.uid, activePeer.uid)
                }
            },
            onSelectGroup = { grp -> vm.openGroupChat(grp.id) }
        )
    }

    if (groupInfoOpen && activeGroup != null) {
        GroupInfoDrawerSheet(
            group = activeGroup,
            myUid = me.uid,
            allUsers = users,
            onDismiss = { groupInfoOpen = false },
            onUpdateDetails = { n, d, slow, perms, pub, pUrl ->
                scope.launch {
                    val fields = mutableMapOf<String, Any>(
                        "name" to n,
                        "description" to d,
                        "slowModeSec" to slow,
                        "isPublic" to pub,
                        "permissions" to mapOf(
                            "sendMessages" to perms.sendMessages,
                            "sendMedia" to perms.sendMedia,
                            "addMembers" to perms.addMembers,
                            "pinMessages" to perms.pinMessages
                        )
                    )
                    if (!pUrl.isNullOrBlank()) fields["photoUrl"] = pUrl
                    vm.msgRepo.updateGroupDetails(activeGroup.id, fields)
                    vm.showToast("Group updated")
                }
            },
            onToggleAdmin = { targetUid, makeAdmin ->
                val next = if (makeAdmin) (activeGroup.adminIds + targetUid).distinct() else activeGroup.adminIds.filter { it != targetUid }
                scope.launch { vm.msgRepo.updateGroupDetails(activeGroup.id, mapOf("adminIds" to next)) }
            },
            onToggleRestrict = { targetUid, restrict ->
                val next = if (restrict) (activeGroup.restrictedMemberIds + targetUid).distinct() else activeGroup.restrictedMemberIds.filter { it != targetUid }
                scope.launch { vm.msgRepo.updateGroupDetails(activeGroup.id, mapOf("restrictedMemberIds" to next)) }
            },
            onRemoveMember = { targetUid ->
                val next = activeGroup.memberIds.filter { it != targetUid }
                scope.launch { vm.msgRepo.updateGroupDetails(activeGroup.id, mapOf("memberIds" to next)) }
            },
            onAddMembers = { addIds ->
                val next = (activeGroup.memberIds + addIds).distinct()
                scope.launch { vm.msgRepo.updateGroupDetails(activeGroup.id, mapOf("memberIds" to next)) }
            },
            onLeaveGroup = {
                val next = activeGroup.memberIds.filter { it != me.uid }
                scope.launch {
                    vm.msgRepo.updateGroupDetails(activeGroup.id, mapOf("memberIds" to next))
                    vm.openGroupChat(null)
                }
            }
        )
    }

    forwardText?.let { payload ->
        ForwardMessageDialog(
            myUid = me.uid,
            users = users,
            groups = groups,
            onForwardToUser = { peer ->
                vm.sendDirectText(peer, payload, null, "Forwarded")
                vm.showToast("Forwarded to ${peer.displayName}")
            },
            onForwardToGroup = { grp ->
                vm.sendGroupText(grp, payload, null, "Forwarded")
                vm.showToast("Forwarded to ${grp.name}")
            },
            onDismiss = { forwardText = null }
        )
    }
}

@Composable
private fun ShellTopHeader(
    title: String,
    me: UserPublicProfile,
    isOffline: Boolean,
    isGuest: Boolean,
    isSuperAdmin: Boolean,
    showMobileLogoAndTheme: Boolean,
    onQr: () -> Unit,
    onSearch: () -> Unit,
    onToggleColorMode: () -> Unit,
    onNewGroup: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = airColors.card.copy(alpha = 0.88f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (title == "AirHub") {
                        if (showMobileLogoAndTheme) {
                            AirHubLogoMark(size = 28.dp)
                        }
                        Text(
                            text = "AirHub",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = airColors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isGuest) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF59E0B).copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "GUEST",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD97706),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        VerifiedBadge(me.verifiedBadge, size = 16.dp, customPerks = me.badgePerks)
                    } else {
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = airColors.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OfflineIndicator(isOffline)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onQr, modifier = Modifier.size(40.dp).testTag("topbar_qr")) {
                        AnimatedQrMatrixLucideIcon(tint = airColors.foreground, size = 20.dp)
                    }
                    IconButton(onClick = onSearch, modifier = Modifier.size(40.dp).testTag("topbar_search")) {
                        Icon(LucideIcons.Search, contentDescription = "Global search", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                    }
                    if (showMobileLogoAndTheme) {
                        IconButton(onClick = onToggleColorMode, modifier = Modifier.size(40.dp)) {
                            AnimatedThemeOrbLucideIcon(
                                isDark = airColors.isDark,
                                tint = airColors.foreground,
                                size = 20.dp
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp).testTag("topbar_menu")) {
                            Icon(LucideIcons.MoreVertical, contentDescription = "Menu", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = airColors.popover
                        ) {
                            DropdownMenuItem(
                                text = { Text("New group / community", fontSize = 13.sp, color = airColors.foreground) },
                                leadingIcon = { Icon(LucideIcons.Users, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onNewGroup() }
                            )
                            DropdownMenuItem(
                                text = { Text("Global directory", fontSize = 13.sp, color = airColors.foreground) },
                                leadingIcon = { Icon(LucideIcons.Globe, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onSearch() }
                            )
                            DropdownMenuItem(
                                text = { Text("Account & Profile", fontSize = 13.sp, color = airColors.foreground) },
                                leadingIcon = { Icon(LucideIcons.User, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onOpenAccount() }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings", fontSize = 13.sp, color = airColors.foreground) },
                                leadingIcon = { Icon(LucideIcons.Settings, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onOpenSettings() }
                            )
                            if (isSuperAdmin) {
                                DropdownMenuItem(
                                    text = { Text("Super Admin Console", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground) },
                                    leadingIcon = { VerifiedBadge(BadgeTier.GOLD, size = 18.dp, interactive = false) },
                                    onClick = { menuOpen = false; onOpenAdmin() }
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = airColors.border.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun TabBodyContent(
    tab: MainNavTab,
    vm: AirHubViewModel,
    me: UserPublicProfile,
    email: String,
    isGuest: Boolean,
    prefs: com.example.data.CompanionPreferences,
    users: List<UserPublicProfile>,
    conversations: List<com.example.data.ConversationDoc>,
    groups: List<GroupDoc>,
    publicCommunities: List<GroupDoc>,
    statuses: List<com.example.data.StatusUpdateDoc>,
    calls: List<CallSessionDoc>,
    onlineUids: Set<String>,
    typingPeers: Map<String, String>,
    activityByPeer: Map<String, String>,
    activeStatusAuthorIds: Set<String>,
    activePeerUid: String?,
    activeGroupId: String?,
    onOpenDirectory: () -> Unit,
    onOpenCreateGroup: (String) -> Unit,
    onOpenQr: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenAvatarEditor: () -> Unit,
    onPlaceCall: (List<String>, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val airColors = LocalAirHubColors.current
    when (tab) {
        MainNavTab.CHATS, MainNavTab.PROFILE -> ChatListScreen(
            myUid = me.uid,
            users = users,
            conversations = conversations,
            groups = groups,
            onlineUids = onlineUids,
            typingPeers = typingPeers,
            activityByPeer = activityByPeer,
            pinnedChatIds = prefs.pinnedChatIds,
            selectedPeerUid = activePeerUid,
            selectedGroupId = activeGroupId,
            activeStatusAuthorIds = activeStatusAuthorIds,
            onSelectPeer = { vm.openDirectChat(it) },
            onSelectGroup = { vm.openGroupChat(it) },
            onTogglePin = { vm.togglePinChat(it) },
            onOpenDirectory = onOpenDirectory,
            onOpenNewGroup = { onOpenCreateGroup("group") }
        )
        MainNavTab.UPDATES -> UpdatesScreen(
            myProfile = me,
            statuses = statuses,
            communities = publicCommunities,
            onCreateStatus = { text, bg ->
                scope.launch {
                    if (isGuest) vm.guestStore.createStatus(text, bg) else vm.userRepo.createStatusUpdate(me, text, bg)
                }
            },
            onDeleteStatus = { id -> scope.launch { if (!isGuest) vm.userRepo.deleteStatusUpdate(id) } },
            onOpenGroup = { gid -> vm.selectTab(MainNavTab.CHATS); vm.openGroupChat(gid) },
            onJoinCommunity = { gid -> scope.launch { vm.msgRepo.joinPublicCommunity(gid, me.uid); vm.selectTab(MainNavTab.CHATS); vm.openGroupChat(gid) } }
        )
        MainNavTab.COMMUNITIES -> CommunitiesScreen(
            myUid = me.uid,
            myGroups = groups,
            publicCommunities = publicCommunities,
            onOpenGroup = { gid -> vm.selectTab(MainNavTab.CHATS); vm.openGroupChat(gid) },
            onJoinCommunity = { gid -> scope.launch { vm.msgRepo.joinPublicCommunity(gid, me.uid); vm.selectTab(MainNavTab.CHATS); vm.openGroupChat(gid) } },
            onCreateCommunity = { onOpenCreateGroup("community") }
        )
        MainNavTab.CALLS -> CallsScreen(
            myUid = me.uid,
            users = users,
            calls = calls,
            onlineUids = onlineUids,
            onPlaceCall = onPlaceCall,
            onShowToast = { vm.showToast(it) }
        )
    }
}

@Composable
private fun ConversationDetailPane(
    vm: AirHubViewModel,
    me: UserPublicProfile,
    activePeer: UserPublicProfile?,
    activeConv: com.example.data.ConversationDoc?,
    activeGroup: GroupDoc?,
    directMessages: List<com.example.data.DecryptedMessage>,
    groupMessages: List<com.example.data.DecryptedGroupMessage>,
    onlineUids: Set<String>,
    typingPeers: Map<String, String>,
    activityByPeer: Map<String, String>,
    prefs: com.example.data.CompanionPreferences,
    decryptedCache: Map<String, java.io.File>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onStartDirectCall: (String) -> Unit,
    onStartGroupCall: (String) -> Unit,
    onOpenContactInfo: () -> Unit,
    onOpenGroupInfo: () -> Unit,
    onForwardRequest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val airColors = LocalAirHubColors.current
    val now = System.currentTimeMillis()
    when {
        activePeer != null -> {
            val isGuest by vm.isGuestMode.collectAsStateWithLifecycle()
            val trust = vm.msgRepo.computeConversationTrust(me.uid, isGuest, activePeer, activeConv)
            val convId = FirebaseProvider.makeConversationId(me.uid, activePeer.uid)
            val wsTarget = typingPeers[activePeer.uid]
            val wsAct = activityByPeer[activePeer.uid]
            val isTyping = (if (activeConv?.participantA == activePeer.uid) activeConv.typingAUntil else activeConv?.typingBUntil ?: 0L) > now ||
                (wsTarget == me.uid && wsAct == "typing")
            val isRecording = (if (activeConv?.participantA == activePeer.uid) activeConv.recordingAUntil else activeConv?.recordingBUntil ?: 0L) > now ||
                (wsTarget == me.uid && wsAct == "recording")

            DirectChatScreen(
                myProfile = me,
                peer = activePeer,
                conversation = activeConv,
                trustState = trust,
                messages = directMessages,
                isPeerOnline = activePeer.uid in onlineUids,
                isPeerTyping = isTyping,
                isPeerRecording = isRecording,
                vrtPrefs = prefs.vrtPrefs,
                appThemeId = prefs.appThemeId,
                perChatThemeId = prefs.perChatThemes["dm:${activePeer.uid}"],
                recentEmojis = prefs.recentEmojis,
                selectedSkinTone = prefs.emojiSkinTone,
                decryptedCache = decryptedCache,
                showBackButton = showBackButton,
                onBack = onBack,
                onSendText = { txt, reply, fw -> vm.sendDirectText(activePeer, txt, reply, fw) },
                onSendAttachment = { uri, cap, reply -> vm.sendDirectAttachment(activePeer, uri, cap, reply) },
                onSendVoiceNote = { f -> vm.sendVoiceNote(activePeer, null, f) },
                onDecryptAttachment = { msg -> vm.decryptDirectAttachment(msg, activePeer) },
                onEditMessage = { msgId, newText, reply ->
                    val keys = vm.activeKeys.value ?: return@DirectChatScreen
                    scope.launch {
                        vm.msgRepo.editConversationMessage(
                            myUid = me.uid,
                            myPublicKeyX = keys.publicKeyJwk.x,
                            peer = activePeer,
                            myPrivateKey = keys.privateKey,
                            messageId = msgId,
                            newText = newText,
                            replyTo = reply
                        )
                    }
                },
                onDeleteMessages = { ids ->
                    scope.launch { vm.msgRepo.deleteConversationMessages(convId, ids, null) }
                },
                onToggleReaction = { msgId, emoji, curr ->
                    scope.launch { vm.msgRepo.toggleConversationMessageReaction(convId, msgId, me.uid, emoji, curr) }
                },
                onTogglePinMessage = { msgId, preview ->
                    scope.launch { vm.msgRepo.toggleConversationPin(me.uid, activePeer.uid, msgId, preview) }
                },
                onForwardMessage = onForwardRequest,
                onTypingSignal = { active, act ->
                    scope.launch { vm.msgRepo.sendTypingState(me.uid, activePeer.uid, active, act) }
                },
                onAcceptRequest = { scope.launch { vm.msgRepo.respondToConversationRequest(me.uid, activePeer.uid, "accepted") } },
                onDeclineRequest = { scope.launch { vm.msgRepo.respondToConversationRequest(me.uid, activePeer.uid, "declined") } },
                onSendRequest = { scope.launch { vm.msgRepo.sendConversationRequest(me, activePeer) } },
                onStartAudioCall = { onStartDirectCall("audio") },
                onStartVideoCall = { onStartDirectCall("video") },
                onOpenContactInfo = onOpenContactInfo,
                onChangeChatTheme = { theme -> vm.setChatThemeOverride("dm:${activePeer.uid}", theme) },
                onRecordRecentEmoji = { vm.recordRecentEmoji(it) },
                onSkinToneChanged = { vm.setSkinTone(it) },
                onShowToast = { vm.showToast(it) },
                modifier = modifier
            )
        }
        activeGroup != null -> {
            GroupChatScreen(
                myProfile = me,
                group = activeGroup,
                onlineCount = activeGroup.memberIds.count { it in onlineUids || it == me.uid },
                messages = groupMessages,
                vrtPrefs = prefs.vrtPrefs,
                appThemeId = prefs.appThemeId,
                perChatThemeId = prefs.perChatThemes["grp:${activeGroup.id}"],
                recentEmojis = prefs.recentEmojis,
                selectedSkinTone = prefs.emojiSkinTone,
                decryptedCache = decryptedCache,
                showBackButton = showBackButton,
                onBack = onBack,
                onSendText = { txt, reply, fw -> vm.sendGroupText(activeGroup, txt, reply, fw) },
                onSendAttachment = { uri, cap, reply -> vm.sendGroupAttachment(activeGroup, uri, cap, reply) },
                onSendVoiceNote = { f -> vm.sendVoiceNote(null, activeGroup, f) },
                onDecryptAttachment = { msg -> vm.decryptGroupAttachment(activeGroup, msg) },
                onEditMessage = { msgId, newText, reply ->
                    scope.launch { vm.msgRepo.editGroupMessage(activeGroup, msgId, newText, reply) }
                },
                onDeleteMessages = { ids ->
                    scope.launch { vm.msgRepo.deleteGroupMessages(activeGroup.id, ids, null) }
                },
                onToggleReaction = { msgId, emoji, curr ->
                    scope.launch { vm.msgRepo.toggleGroupMessageReaction(activeGroup.id, msgId, me.uid, emoji, curr) }
                },
                onTogglePinMessage = { msgId, preview ->
                    scope.launch { vm.msgRepo.toggleGroupPin(activeGroup.id, me.uid, msgId, preview) }
                },
                onForwardMessage = onForwardRequest,
                onStartGroupCall = onStartGroupCall,
                onOpenGroupInfo = onOpenGroupInfo,
                onRecordRecentEmoji = { vm.recordRecentEmoji(it) },
                onSkinToneChanged = { vm.setSkinTone(it) },
                onShowToast = { vm.showToast(it) },
                modifier = modifier
            )
        }
        else -> {
            // Exact Desktop/Tablet Empty Workspace Card over TelegramDoodleBackdrop from `App.tsx`
            TelegramDoodleBackdrop(modifier = modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(28.dp)) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = airColors.card.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, airColors.border),
                        shadowElevation = 12.dp,
                        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(28.dp)
                        ) {
                            AirHubLogoMark(size = 76.dp)
                            Text(
                                text = "AirHub Workspace",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = airColors.foreground
                            )
                            Text(
                                text = "Select any conversation on the left, explore public communities, or share up to 100 MB encrypted files and animated reactions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = airColors.mutedForeground,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenDirectory,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, airColors.border),
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Text("Directory", fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                                }
                                Button(
                                    onClick = onOpenNewGroup,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Text("New Group", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Icon(LucideIcons.Lock, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "Your personal messages & calls are end-to-end encrypted",
                                    fontSize = 11.sp,
                                    color = airColors.mutedForeground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PendingCallParams(
    val calleeIds: List<String>,
    val mode: String,
    val isGroup: Boolean,
    val groupId: String?,
    val groupName: String?
)

private fun primaryTabs() = listOf(
    MainNavTab.CHATS,
    MainNavTab.UPDATES,
    MainNavTab.COMMUNITIES,
    MainNavTab.CALLS
)

@Composable
private fun TabAnimatedIcon(
    tab: MainNavTab,
    active: Boolean,
    tint: Color
) {
    when (tab) {
        MainNavTab.CHATS -> AnimatedMessageLucideIcon(active = active, tint = tint, size = 20.dp)
        MainNavTab.UPDATES -> AnimatedStatusOrbitLucideIcon(active = active, tint = tint, size = 20.dp)
        MainNavTab.COMMUNITIES -> AnimatedCommunitiesLucideIcon(active = active, tint = tint, size = 20.dp)
        MainNavTab.CALLS -> AnimatedPhoneRingLucideIcon(active = active, tint = tint, ringing = false, size = 20.dp)
        MainNavTab.PROFILE -> Icon(LucideIcons.User, contentDescription = tab.label, tint = tint, modifier = Modifier.size(20.dp))
    }
}
