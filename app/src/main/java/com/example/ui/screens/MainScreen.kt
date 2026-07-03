package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.rotate as drawScopeRotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.ChatMessage
import com.example.data.database.VideoComment
import com.example.data.database.VideoPost
import com.example.ui.components.VideoPlayerView
import com.example.ui.viewmodel.TokViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: TokViewModel) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val videos by viewModel.allVideos.collectAsStateWithLifecycle()
    val currentVideoIndex by viewModel.selectedVideoIndex.collectAsStateWithLifecycle()
    val activeVideo by viewModel.currentVideo.collectAsStateWithLifecycle()
    val userVerification by viewModel.userVerification.collectAsStateWithLifecycle()

    val comments by viewModel.currentComments.collectAsStateWithLifecycle()
    val chats by viewModel.currentChats.collectAsStateWithLifecycle()

    val followedUsers by viewModel.followedUsers.collectAsStateWithLifecycle()
    val usersFollowingMe by viewModel.usersFollowingMe.collectAsStateWithLifecycle()

    // Safety and Earnings States
    val warningCount by viewModel.warningCount.collectAsStateWithLifecycle()
    val isBanned by viewModel.isBanned.collectAsStateWithLifecycle()
    val activeWarningMessage by viewModel.activeWarningMessage.collectAsStateWithLifecycle()
    val adminEmailRequest by viewModel.adminEmailRequest.collectAsStateWithLifecycle()
    val verificationEmailDraft by viewModel.verificationEmailDraft.collectAsStateWithLifecycle()
    val isGeneratingDraft by viewModel.isGeneratingDraft.collectAsStateWithLifecycle()
    val draftTargetEmail by viewModel.draftTargetEmail.collectAsStateWithLifecycle()
    val userTotalEarnings by viewModel.userTotalEarnings.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var customVideoUri by remember { mutableStateOf<Uri?>(null) }
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        customVideoUri = uri
    }

    // Live and Search and Algorithm states
    var searchQuery by remember { mutableStateOf("") }
    var feedMode by remember { mutableStateOf("fyp") } // fyp, following
    var showSearchOverlay by remember { mutableStateOf(false) }
    var showCreateSelector by remember { mutableStateOf(false) }
    var showLiveStreamSimulator by remember { mutableStateOf(false) }
    var showAlgorithmDialogForVideo by remember { mutableStateOf<VideoPost?>(null) }

    val filteredVideos = remember(videos, searchQuery, feedMode, followedUsers) {
        val base = if (feedMode == "following") {
            videos.filter { followedUsers.contains(it.username) }
        } else {
            videos
        }
        if (searchQuery.isBlank()) {
            base
        } else {
            base.filter {
                it.caption.contains(searchQuery, ignoreCase = true) ||
                it.username.contains(searchQuery, ignoreCase = true) ||
                it.musicTitle.contains(searchQuery, ignoreCase = true) ||
                it.soundtrack.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { filteredVideos.size })

    // Tabs navigation state
    var selectedTab by remember { mutableStateOf(0) }

    // Bottom drawers / Overlays state
    var showCommentsDrawer by remember { mutableStateOf(false) }
    var showChatDrawer by remember { mutableStateOf(false) }
    var showVerifyHub by remember { mutableStateOf(false) }
    var restrictedChatUsername by remember { mutableStateOf<String?>(null) }
    var showPostVideoDialog by remember { mutableStateOf(false) }
    var showWithdrawSuccessToast by remember { mutableStateOf(false) }
    var draftedBadgeStyle by remember { mutableStateOf("blue") }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var editProfileError by remember { mutableStateOf<String?>(null) }

    // Celebratory Confetti state
    var showConfettiTrigger by remember { mutableStateOf(false) }

    // Synchronize pager state with ViewModel
    LaunchedEffect(pagerState.currentPage, filteredVideos) {
        if (filteredVideos.isNotEmpty() && pagerState.currentPage < filteredVideos.size) {
            val actualVideo = filteredVideos[pagerState.currentPage]
            val indexInAll = videos.indexOfFirst { it.id == actualVideo.id }
            if (indexInAll != -1) {
                viewModel.setSelectedVideoIndex(indexInAll)
            }
        }
    }

    if (!isLoggedIn) {
        LoginScreen(viewModel = viewModel)
    } else if (isBanned) {
        BannedScreen(onResetClick = { viewModel.resetBans() })
    } else {
        // Edge-to-edge root
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1C1B1F))
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 500.dp)
                    .align(Alignment.Center)
            ) {
                // Multi-tab content viewport
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(Color.Black)
                ) {
                    when (selectedTab) {
                        0 -> {
                            // Home Video Pager (PC and responsive friendly centering layout)
                            if (filteredVideos.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF0F0B18)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .widthIn(max = 480.dp)
                                            .background(Color.Black)
                                    ) {
                                        VerticalPager(
                                            state = pagerState,
                                            modifier = Modifier.fillMaxSize()
                                        ) { page ->
                                    val video = filteredVideos[page]
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        // Video Player Layer
                                        VideoPlayerView(
                                            videoUrl = video.videoUrl,
                                            creatorUsername = video.username,
                                            isCurrent = (video.id == activeVideo?.id),
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        // Overlay Content (Caption, interactive buttons, badges)
                                        VideoUIOverlay(
                                            video = video,
                                            isMyVideo = video.username == (userVerification?.username ?: "me_zero_hero"),
                                            isLiked = video.isLiked,
                                            likesCount = video.likesCount,
                                            commentsCount = video.commentsCount,
                                            sharesCount = video.sharesCount,
                                            userVerified = userVerification?.isVerified == true && userVerification?.username == video.username,
                                            userVerificationType = userVerification?.verificationType ?: "none",
                                            userAvatarUrl = if (video.username == (userVerification?.username ?: "me_zero_hero")) userVerification?.avatarUrl else null,
                                            isFollowing = followedUsers.contains(video.username),
                                            onFollowClick = { viewModel.toggleFollowUser(video.username) },
                                            onLikeClick = { viewModel.toggleLikeVideo(video) },
                                            onCommentClick = { showCommentsDrawer = true },
                                            onChatClick = {
                                                val isAllowed = followedUsers.contains(video.username) || usersFollowingMe.contains(video.username)
                                                if (isAllowed) {
                                                    showChatDrawer = true
                                                } else {
                                                    restrictedChatUsername = video.username
                                                }
                                            },
                                            onShareClick = { viewModel.toggleShareVideo(video) },
                                            onAlgorithmClick = { showAlgorithmDialogForVideo = video },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                    }
                                }
                            } else {
                                // Empty state for filter or following mode
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                        Icon(
                                            imageVector = Icons.Default.FilterList,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.4f),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            if (feedMode == "following") "Follow creators to see their videos here!" else "No videos found matching \"$searchQuery\"",
                                            color = Color.White.copy(alpha = 0.7f),
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center
                                        )
                                        if (feedMode == "following") {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Button(
                                                onClick = { feedMode = "fyp" },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
                                            ) {
                                                Text("Switch to For You Feed", color = Color.Black)
                                            }
                                        }
                                    }
                                }
                            }

                            // --- App Top Bar Overlays with Search & Switcher ---
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.8f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .padding(top = 16.dp, bottom = 24.dp, start = 16.dp, end = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Live Indicator on top left (aesthetic or clickable to show live studio)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Red.copy(alpha = 0.15f))
                                            .border(1.dp, Color.Red.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                            .clickable { showLiveStreamSimulator = true }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Color.Red)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("LIVE", color = Color.Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }

                                    // Switcher Following / For You
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "Following",
                                                color = if (feedMode == "following") Color.White else Color.White.copy(alpha = 0.6f),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.clickable { feedMode = "following" }
                                            )
                                            if (feedMode == "following") {
                                                Box(modifier = Modifier.padding(top = 4.dp).width(16.dp).height(2.dp).background(Color.White))
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "For You",
                                                color = if (feedMode == "fyp") Color.White else Color.White.copy(alpha = 0.6f),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.clickable { feedMode = "fyp" }
                                            )
                                            if (feedMode == "fyp") {
                                                Box(modifier = Modifier.padding(top = 4.dp).width(16.dp).height(2.dp).background(Color.White))
                                            }
                                        }
                                    }

                                    // Search Icon button on top right
                                    IconButton(
                                        onClick = { showSearchOverlay = !showSearchOverlay }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "Search & Discovery",
                                            tint = if (searchQuery.isNotEmpty() || showSearchOverlay) Color(0xFF00E5FF) else Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                // Expandable Search Row with Trending suggestions (Discovery)
                                AnimatedVisibility(
                                    visible = showSearchOverlay,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.85f))
                                            .padding(12.dp)
                                    ) {
                                        // Real-time Search input field
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            placeholder = { Text("Search creators, tags, or sounds...", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp) },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.6f)) },
                                            trailingIcon = {
                                                if (searchQuery.isNotEmpty()) {
                                                    IconButton(onClick = { searchQuery = "" }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Color.White)
                                                    }
                                                }
                                            },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color(0xFF00E5FF),
                                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(24.dp),
                                            modifier = Modifier.fillMaxWidth().height(52.dp),
                                            singleLine = true
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        // Trending Challenges (Discovery Page)
                                        Text("Trending Hashtags:", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            val trends = listOf("#synth", "#kotlin", "#space", "#parkour", "#verified")
                                            trends.forEach { tag ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(Color.White.copy(alpha = 0.15f))
                                                        .clickable {
                                                            searchQuery = tag
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(tag, color = Color.White, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            FriendsTabContent(
                                followedUsers = followedUsers,
                                usersFollowingMe = usersFollowingMe,
                                onToggleFollow = { username -> viewModel.toggleFollowUser(username) },
                                onCreatorClick = { creatorUsername ->
                                    val match = videos.indexOfFirst { it.username == creatorUsername }
                                    if (match != -1) {
                                        scope.launch {
                                            pagerState.scrollToPage(match)
                                        }
                                        selectedTab = 0
                                    }
                                }
                            )
                        }
                        2 -> {
                            InboxTabContent(
                                followedUsers = followedUsers,
                                usersFollowingMe = usersFollowingMe,
                                onChatClick = { creatorUsername ->
                                    val match = videos.indexOfFirst { it.username == creatorUsername }
                                    if (match != -1) {
                                        scope.launch {
                                            pagerState.scrollToPage(match)
                                        }
                                        selectedTab = 0
                                        val isAllowed = followedUsers.contains(creatorUsername) || usersFollowingMe.contains(creatorUsername)
                                        if (isAllowed) {
                                            showChatDrawer = true
                                        } else {
                                            restrictedChatUsername = creatorUsername
                                        }
                                    }
                                }
                            )
                        }
                        3 -> {
                             ProfileTabContent(
                                userVerification = userVerification,
                                followedCount = followedUsers.size,
                                userTotalEarnings = userTotalEarnings,
                                allVideos = videos,
                                onLogoutClick = { viewModel.logout() },
                                onVerifyHubClick = { showVerifyHub = true },
                                onWithdrawClick = { showWithdrawSuccessToast = true },
                                onPostVideoClick = { showCreateSelector = true },
                                onApplyVerification = { username, style, email ->
                                    draftedBadgeStyle = style
                                    viewModel.requestVerificationDraft(username, style, email)
                                },
                                onAddFunds = { amount -> viewModel.addFunds(amount) },
                                onWithdrawFunds = { amount -> viewModel.withdrawFunds(amount) },
                                onEditProfileClick = { showEditProfileDialog = true }
                            )
                        }
                    }
                }

                // Beautiful bottom bar from Geometric Balance theme
                GeometricBottomBar(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                    onAddClick = { showCreateSelector = true }
                )
            }

        // --- Comments Drawer / Bottom Sheet ---
        if (showCommentsDrawer && activeVideo != null) {
            CommentsDrawer(
                postId = activeVideo!!.id,
                comments = comments,
                onDismiss = { showCommentsDrawer = false },
                onSendComment = { text -> viewModel.addComment(text) },
                userVerification = userVerification,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.6f)
                    .align(Alignment.BottomCenter)
            )
        }

        // --- Chat / Text-Watch Drawer / Overlay ---
        if (showChatDrawer && activeVideo != null) {
            ChatDrawer(
                postId = activeVideo!!.id,
                creatorName = activeVideo!!.username,
                chats = chats,
                onDismiss = { showChatDrawer = false },
                onSendChat = { text -> viewModel.sendChatMessage(text) },
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .align(Alignment.BottomCenter)
            )
        }

        // --- Verification Hub Dialog ---
        if (showVerifyHub) {
            val robloxState by viewModel.robloxState.collectAsStateWithLifecycle()
            VerificationHubDialog(
                currentUsername = userVerification?.username ?: "me_zero_hero",
                currentVerificationType = userVerification?.verificationType ?: "none",
                onDismiss = { 
                    showVerifyHub = false
                    viewModel.resetRobloxState()
                },
                onVerifyActivate = { username, style ->
                    viewModel.applyForVerification(username, style)
                    showVerifyHub = false
                },
                robloxState = robloxState,
                onConnectRoblox = { robloxName -> viewModel.connectRobloxAccount(robloxName) },
                onResetRoblox = { viewModel.resetRobloxState() }
            )
        }

        // --- Edit Profile Dialog ---
        if (showEditProfileDialog) {
            EditProfileDialog(
                userVerification = userVerification,
                onDismissRequest = {
                    showEditProfileDialog = false
                    editProfileError = null
                },
                onSave = { fullName, username, bio, avatarUrl ->
                    viewModel.updateProfile(fullName, username, bio, avatarUrl) { success, msg ->
                        if (success) {
                            showEditProfileDialog = false
                            editProfileError = null
                        } else {
                            editProfileError = msg
                        }
                    }
                },
                errorMessage = editProfileError
            )
        }

        // --- Chat Restricted Dialog ---
        if (restrictedChatUsername != null) {
            ChatRestrictedDialog(
                username = restrictedChatUsername!!,
                onDismiss = { restrictedChatUsername = null },
                onFollowClick = {
                    viewModel.toggleFollowUser(restrictedChatUsername!!)
                    showChatDrawer = true
                }
            )
        }

        // --- Warning Dialog overlay ---
        if (activeWarningMessage != null) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissWarning() },
                confirmButton = {
                    Button(
                        onClick = { viewModel.dismissWarning() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD200)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("I Promise to Be Good", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning",
                            tint = Color(0xFFFFD200)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Safety Infraction Notice", color = Color.White)
                    }
                },
                text = {
                    Text(
                        text = activeWarningMessage ?: "",
                        color = Color.White.copy(alpha = 0.8f)
                    )
                },
                containerColor = Color(0xFF211F26),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Admin Email client Dialog ---
        if (adminEmailRequest != null) {
            AlertDialog(
                onDismissRequest = { viewModel.declineVerification() },
                confirmButton = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.declineVerification() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Decline")
                        }
                        Button(
                            onClick = {
                                showConfettiTrigger = true
                                viewModel.approveVerification(adminEmailRequest!!.username, adminEmailRequest!!.badgeStyle)
                                scope.launch {
                                    delay(4000)
                                    showConfettiTrigger = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Approve Request", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Email",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Admin Mail Review", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("From: TokVerify Automated Mailer <systems@tokverify.net>", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                Text("To: admin-review@tokverify.net", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                Text("Subject: Urgent Verification Request: @${adminEmailRequest!!.username}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                        Text(
                            text = "Dear Administrator,\n\nA new application has been submitted for a verified badge on the TokVerify network.\n\n• Username: @${adminEmailRequest!!.username}\n• Requested Badge: ${adminEmailRequest!!.badgeStyle.uppercase()}\n• Requirements check: Perfect 0-follower count (complies with zero-follower standards).\n\nPlease approve or decline the application to complete this request.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                },
                containerColor = Color(0xFF131118),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Gemini Application Drafting Loader ---
        if (isGeneratingDraft) {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                dismissButton = {},
                title = null,
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF00E5FF),
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = "TokVerify Gemini AI",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Drafting a highly persuasive, customized verification application based on your account's real metrics...",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                },
                containerColor = Color(0xFF131118),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Custom Verification Application Preview Dialog ---
        if (verificationEmailDraft != null) {
            AlertDialog(
                onDismissRequest = { viewModel.clearVerificationDraft() },
                confirmButton = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:")
                                    putExtra(Intent.EXTRA_EMAIL, arrayOf(draftTargetEmail))
                                    putExtra(Intent.EXTRA_SUBJECT, "Urgent: TokVerify Creator Verification - @${userVerification?.username ?: "me_zero_hero"}")
                                    putExtra(Intent.EXTRA_TEXT, verificationEmailDraft)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(emailIntent, "Send Verification via..."))
                                } catch (ex: Exception) {
                                    // Fallback if no email app
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.Email, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send to My Mail", color = Color.Black, fontWeight = FontWeight.Black)
                        }
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.clearVerificationDraft() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    // Submit the request so they can approve it
                                    viewModel.applyForVerification(userVerification?.username ?: "me_zero_hero", draftedBadgeStyle)
                                    viewModel.clearVerificationDraft()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD0BCFF).copy(alpha = 0.15f), contentColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFD0BCFF)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Simulate Inbox", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Verified",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Application Ready!", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Gemini has customized your TokVerify application letter! Below is a preview of the application drafting. Send it to your personal inbox ($draftTargetEmail) to save a real copy.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        
                        Surface(
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier.padding(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = verificationEmailDraft ?: "",
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 11.sp,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                },
                containerColor = Color(0xFF131118),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Creator Hub Selector Dialog ---
        if (showCreateSelector) {
            AlertDialog(
                onDismissRequest = { showCreateSelector = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SettingsSuggest, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("TokVerify Creator Hub", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Select your creative broadcast mode to engage your zero-follower verified fan base.", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF00E5FF).copy(alpha = 0.12f)),
                            border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showCreateSelector = false
                                    showPostVideoDialog = true
                                }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Video Creation Studio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Upload files, soundtracks, select filters, beauty levels & publish.", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                }
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.12f)),
                            border = BorderStroke(1.dp, Color.Red),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showCreateSelector = false
                                    showLiveStreamSimulator = true
                                }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color.Red, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Go LIVE Simulator", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Start a mock stream, interact with chats, receive virtual cash gifts!", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showCreateSelector = false }) {
                        Text("Close", color = Color.White.copy(alpha = 0.6f))
                    }
                },
                containerColor = Color(0xFF1C1B1F),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Publish Video Dialog (Video Creation & Editing Studio) ---
        if (showPostVideoDialog) {
            var caption by remember { mutableStateOf("") }
            var selectedTheme by remember { mutableStateOf(0) }
            var selectedSoundtrack by remember { mutableStateOf(0) }
            var selectedFilter by remember { mutableStateOf(0) }
            var beautyLevel by remember { mutableStateOf(5) }
            var selectedSpeed by remember { mutableStateOf(1) } // index for 1.0x
            var allowDuet by remember { mutableStateOf(true) }
            var allowStitch by remember { mutableStateOf(true) }

            val themes = listOf(
                Triple("Retro Synth Wave", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4", "Retro Waves - @me_zero_hero"),
                Triple("Neon Coding Lab", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4", "Kotlin Loops - @me_zero_hero"),
                Triple("Galaxy Orbit Space", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4", "Zero Gravity - @me_zero_hero"),
                Triple("Speed Parkour Run", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4", "Kinetic Velocity - @me_zero_hero")
            )

            val soundtracks = listOf(
                "Default Soundtrack",
                "Lofi Coding Symphony 🎧",
                "Cyberpunk Neon Bassline 🎸",
                "Hyperpop Speedrun Beats ⚡",
                "Zero-Gravity Ambient Loop 🌌"
            )

            val videoFilters = listOf("Normal", "VHS Retro 🎥", "Cyberpunk Neon 👾", "Cinematic HDR 🌟", "Golden Hour 🌅")
            val speedMultipliers = listOf("0.5x", "1.0x", "1.5x", "2.0x")

            AlertDialog(
                onDismissRequest = { 
                    showPostVideoDialog = false 
                    customVideoUri = null
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (caption.isNotEmpty()) {
                                val theme = themes[selectedTheme]
                                val finalVideoUrl = customVideoUri?.toString() ?: theme.second
                                val finalSoundtrack = if (customVideoUri != null) "Original Audio - me" else soundtracks[selectedSoundtrack]
                                val finalFilter = videoFilters[selectedFilter]
                                val finalSpeed = speedMultipliers[selectedSpeed]

                                viewModel.publishNewVideo(
                                    caption = caption,
                                    musicTitle = finalSoundtrack,
                                    videoUrl = finalVideoUrl,
                                    soundtrack = finalSoundtrack,
                                    videoFilter = finalFilter,
                                    beautyLevel = beautyLevel,
                                    speedMultiplier = finalSpeed,
                                    allowDuet = allowDuet,
                                    allowStitch = allowStitch
                                )
                                showPostVideoDialog = false
                                customVideoUri = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Publish to FYP", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { 
                        showPostVideoDialog = false 
                        customVideoUri = null
                    }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.6f))
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MovieFilter, contentDescription = null, tint = Color(0xFF00E5FF))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Video Creation & Editing Studio", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Caption Field
                        OutlinedTextField(
                            value = caption,
                            onValueChange = { caption = it },
                            label = { Text("Describe your viral vibe...") },
                            placeholder = { Text("e.g. Coding under zero gravity #kotlin #fyp") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00E5FF),
                                focusedLabelColor = Color(0xFF00E5FF),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // File Picker Option
                        Text("Video Source Input:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { filePickerLauncher.launch("video/*") },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.15f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("📁 Choose MP4 File from PC / Files", color = Color.White)
                                }

                                if (customVideoUri != null) {
                                    Text(
                                        "Selected File: ${customVideoUri.toString().takeLast(40)}",
                                        color = Color(0xFF00FF88),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Text(
                                        "No local file chosen. Using default high-fidelity theme rendering.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        // Theme selector if no file is chosen
                        if (customVideoUri == null) {
                            Text("Select High-Fidelity Render Theme:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                themes.forEachIndexed { idx, theme ->
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (selectedTheme == idx) Color(0xFF00E5FF).copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f)
                                        ),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (selectedTheme == idx) Color(0xFF00E5FF) else Color.Transparent
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedTheme = idx }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (selectedTheme == idx) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (selectedTheme == idx) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.6f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(theme.first, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Soundtrack Selection
                        if (customVideoUri == null) {
                            Text("Select Virality Soundtrack:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                soundtracks.forEachIndexed { index, track ->
                                    FilterChip(
                                        selected = selectedSoundtrack == index,
                                        onClick = { selectedSoundtrack = index },
                                        label = { Text(track, color = Color.White, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF00E5FF).copy(alpha = 0.2f),
                                            selectedLabelColor = Color(0xFF00E5FF)
                                        )
                                    )
                                }
                            }
                        }

                        // Video Filters
                        Text("Video Studio Filters:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            videoFilters.forEachIndexed { index, filterName ->
                                FilterChip(
                                    selected = selectedFilter == index,
                                    onClick = { selectedFilter = index },
                                    label = { Text(filterName, color = Color.White, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF00E5FF).copy(alpha = 0.2f),
                                        selectedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                        }

                        // Speed Multiplier
                        Text("Soundtrack Playback Speed:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            speedMultipliers.forEachIndexed { index, speedStr ->
                                FilterChip(
                                    selected = selectedSpeed == index,
                                    onClick = { selectedSpeed = index },
                                    label = { Text(speedStr, color = Color.White, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF00E5FF).copy(alpha = 0.2f)
                                    )
                                )
                            }
                        }

                        // Beauty Level Slider
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Beauty Mode Level:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("${beautyLevel * 10}% Soft Glow", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Slider(
                                value = beautyLevel.toFloat(),
                                onValueChange = { beautyLevel = it.toInt() },
                                valueRange = 0f..10f,
                                steps = 9,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF00E5FF),
                                    activeTrackColor = Color(0xFF00E5FF)
                                )
                            )
                        }

                        // Duet / Stitch Permissions
                        Text("Privacy & Duet Permissions:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = allowDuet,
                                    onCheckedChange = { allowDuet = it },
                                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF00E5FF))
                                )
                                Text("Allow Duets", color = Color.White, fontSize = 12.sp)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = allowStitch,
                                    onCheckedChange = { allowStitch = it },
                                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF00E5FF))
                                )
                                Text("Allow Stitches", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                },
                containerColor = Color(0xFF1C1B1F),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Go LIVE Simulator Dialog ---
        if (showLiveStreamSimulator) {
            var isLiveActive by remember { mutableStateOf(true) }
            var viewerCount by remember { mutableStateOf(1240) }
            var liveEarningSum by remember { mutableStateOf(0.0) }
            
            // Floating heart/celebration counts
            var heartAnimationCount by remember { mutableStateOf(0) }
            var activeCelebrationText by remember { mutableStateOf<String?>(null) }

            val liveComments = remember {
                mutableStateListOf(
                    "tok_hero: Is this user really verified at 0 followers?! 😮",
                    "kotlin_goddess: TokVerify is the real deal!",
                    "cyber_sam: Drop some codes in the chat!",
                    "mika_99: Looking absolutely stellar today!",
                    "lofi_coder: Perfect music setup!"
                )
            }

            // Chat generator loop
            LaunchedEffect(isLiveActive) {
                if (isLiveActive) {
                    val commentsPool = listOf(
                        "geek_girl: OMG user sent a Rose! 🌹",
                        "clover_dev: Kotlin is so beautiful on this simulator screen!",
                        "alex_92: Can you show the creator dashboard?",
                        "dev_dan: Verified without followers is a game changer",
                        "sunny_breeze: Hello from Japan!",
                        "synth_wave: Absolutely loving the lofi vibe here",
                        "galaxy_kid: Floating in zero gravity!!",
                        "code_ninja: Write a linter in 2 lines, go!"
                    )
                    while (isLiveActive) {
                        delay(1500)
                        val randomComment = commentsPool.random()
                        liveComments.add(randomComment)
                        if (liveComments.size > 8) {
                            liveComments.removeAt(0)
                        }
                        // Random viewer fluctuation
                        viewerCount += Random.nextInt(-30, 45)
                        
                        // Small chance of automatic viewer gift!
                        if (Random.nextFloat() < 0.15f) {
                            val luckyGiftType = listOf("Rose", "Ice Cream", "Galaxy").random()
                            val value = when(luckyGiftType) {
                                "Rose" -> 1.00
                                "Ice Cream" -> 5.00
                                else -> 15.00
                            }
                            liveEarningSum += value
                            viewModel.addFunds(value)
                            activeCelebrationText = "🔥 BotViewer sent a $luckyGiftType! (+$${String.format("%.2f", value)})"
                            heartAnimationCount++
                        }
                    }
                }
            }

            AlertDialog(
                onDismissRequest = { isLiveActive = false; showLiveStreamSimulator = false },
                title = null,
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(480.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF2D1B4E),
                                        Color(0xFF0F0B18)
                                    )
                                )
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // LIVE Top Header Panel
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E5FF))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.align(Alignment.Center).size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        userVerification?.username ?: "me_zero_hero",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        "Broadcasting LIVE",
                                        color = Color(0xFF00FF88),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Red)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "LIVE | ${viewerCount} viewers",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        // Floating Gift Celebration Alert
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = activeCelebrationText,
                                label = "gift_notification"
                            ) { text ->
                                if (text != null) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF00E5FF).copy(alpha = 0.9f)),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text(
                                            text,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Real-time Scrolling chat simulation
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.4f))
                                .padding(8.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                items(liveComments) { comment ->
                                    Text(
                                        comment,
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Creator Stats and Gift controls
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Broadcast Revenue:", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                    Text(
                                        "$${String.format("%.2f", liveEarningSum)}",
                                        color = Color(0xFF00FF88),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    // Simulated Bubble up hearts button
                                    Button(
                                        onClick = { 
                                            heartAnimationCount++ 
                                            // Simulate a $1.00 rose gift
                                            liveEarningSum += 1.00
                                            viewModel.addFunds(1.0)
                                            activeCelebrationText = "💖 Tapped Screen to Send Heart! (+$1.00)"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Magenta.copy(alpha = 0.4f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("❤️ Tap Screen", color = Color.White, fontSize = 9.sp)
                                    }
                                }
                            }

                            // Gift Triggering Dashboard (Creators can force simulation gifts to test earnings)
                            Text("Simulate Receiving Viewer Gifts:", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val giftsList = listOf(
                                    Triple("🌹 Rose", 1.00, Color.Red),
                                    Triple("🍦 Ice Cream", 5.00, Color.Yellow),
                                    Triple("🌌 Galaxy", 15.00, Color(0xFF00E5FF)),
                                    Triple("🦁 Lion", 50.00, Color(0xFFFF9100))
                                )

                                giftsList.forEach { gift ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = gift.third.copy(alpha = 0.15f)),
                                        border = BorderStroke(1.dp, gift.third),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 2.dp)
                                            .clickable {
                                                liveEarningSum += gift.second
                                                viewModel.addFunds(gift.second)
                                                activeCelebrationText = "🎉 Simulated gift received: ${gift.first} (+$${gift.second}0)!"
                                                heartAnimationCount++
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(gift.first, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            Text("+$${gift.second.toInt()}", fontSize = 8.sp, color = gift.third, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            isLiveActive = false
                            showLiveStreamSimulator = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("End Broadcast", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = Color(0xFF131118),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Algorithmic FYP Scoreboard Dialog ---
        if (showAlgorithmDialogForVideo != null) {
            val videoSelected = showAlgorithmDialogForVideo!!
            
            // Slider-based AI adjustment sliders
            var completionSlider by remember { mutableStateOf(78f) }
            var viralitySlider by remember { mutableStateOf(2.5f) }
            var rewatchSlider by remember { mutableStateOf(1.8f) }

            // Dynamic algorithmic score calculation formula
            val dynamicScore = remember(completionSlider, viralitySlider, rewatchSlider, videoSelected) {
                val completionPoints = (completionSlider * 25).toInt()
                val viralityPoints = (viralitySlider * 450).toInt()
                val rewatchPoints = (rewatchSlider * 600).toInt()
                val baseLikesBonus = (videoSelected.likesCount * 12)
                val totalScore = completionPoints + viralityPoints + rewatchPoints + baseLikesBonus - 240
                totalScore.coerceAtLeast(100)
            }

            // Flag to trigger Confetti on high score
            var hasTriggeredHighPush by remember { mutableStateOf(false) }

            LaunchedEffect(dynamicScore) {
                if (dynamicScore > 5000 && !hasTriggeredHighPush) {
                    hasTriggeredHighPush = true
                    showConfettiTrigger = true
                }
            }

            AlertDialog(
                onDismissRequest = { showAlgorithmDialogForVideo = null },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Analytics, contentDescription = null, tint = Color(0xFF00E5FF))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("FYP Algorithmic Score Analyst", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            "TokVerify uses real-time watch telemetry & positive/negative content embeddings signals to calculate virality score.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )

                        // Glowing Score Panel
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1E24)),
                            border = BorderStroke(1.5.dp, if (dynamicScore > 5000) Color(0xFF00FF88) else Color(0xFF00E5FF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Popularity Virality Index Score", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                Text(
                                    "$dynamicScore PTS",
                                    color = if (dynamicScore > 5000) Color(0xFF00FF88) else Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 26.sp
                                )

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    if (dynamicScore > 5000) "🔥 STATUS: SYSTEM-WIDE VIRAL FYP PUSH TRIGGERED!" else "📈 STATUS: INITIAL COLD START TESTING FEED",
                                    color = if (dynamicScore > 5000) Color(0xFF00FF88) else Color.White.copy(alpha = 0.7f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Breakdown lists
                        Text("Active Signal Breakdown Weights:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("• Watch Completion Rate (${completionSlider.toInt()}%)", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                Text("+${(completionSlider * 25).toInt()} pts", color = Color(0xFF00FF88), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("• Soundtrack Virality Boost (${String.format("%.1fx", viralitySlider)})", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                Text("+${(viralitySlider * 450).toInt()} pts", color = Color(0xFF00FF88), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("• Average Rewatch Multiplier (${String.format("%.1fx", rewatchSlider)})", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                Text("+${(rewatchSlider * 600).toInt()} pts", color = Color(0xFF00FF88), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("• Rapid Swiping / Low Watch Penalty", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                Text("-240 pts", color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Boost Interactive sliders
                        Divider(color = Color.White.copy(alpha = 0.1f))
                        Text("Simulate AI Vector Signal Adjusters:", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 12.sp)

                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Watch Completion Rate:", color = Color.White, fontSize = 11.sp)
                                Text("${completionSlider.toInt()}%", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = completionSlider,
                                onValueChange = { completionSlider = it },
                                valueRange = 10f..100f,
                                colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF))
                            )
                        }

                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Soundtrack Virality Boost:", color = Color.White, fontSize = 11.sp)
                                Text("${String.format("%.1fx", viralitySlider)}", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = viralitySlider,
                                onValueChange = { viralitySlider = it },
                                valueRange = 1.0f..5.0f,
                                colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF))
                            )
                        }

                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Rewatch Loop Rate:", color = Color.White, fontSize = 11.sp)
                                Text("${String.format("%.1fx", rewatchSlider)}", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = rewatchSlider,
                                onValueChange = { rewatchSlider = it },
                                valueRange = 1.0f..10.0f,
                                colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF))
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { showAlgorithmDialogForVideo = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Apply Signals", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = Color(0xFF131118),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // --- Withdrawal Simulation Dialog ---
        if (showWithdrawSuccessToast) {
            AlertDialog(
                onDismissRequest = { showWithdrawSuccessToast = false },
                confirmButton = {
                    Button(
                        onClick = { showWithdrawSuccessToast = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Awesome!", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Payout Success",
                            tint = Color(0xFF00E676),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Payout Transferred!", color = Color.White)
                    }
                },
                text = {
                    Text(
                        text = "Congratulations! Your payout of $${String.format("%,.2f", userTotalEarnings)} has been requested and successfully processed to your bank account via TokVerify Instant-Clearing Payment Network.\n\nAll real-money revenues are funded by the TokVerify global zero-follower advertisement campaign.",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                },
                containerColor = Color(0xFF131118),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Confetti Particle Layer
        if (showConfettiTrigger) {
            ConfettiCanvas(modifier = Modifier.fillMaxSize())
        }
    }
  }
}

/**
 * UI elements overlay on top of video playback (Captions, action buttons).
 */
@Composable
fun VideoUIOverlay(
    video: VideoPost,
    isMyVideo: Boolean,
    isLiked: Boolean,
    likesCount: Int,
    commentsCount: Int,
    sharesCount: Int,
    userVerified: Boolean,
    userVerificationType: String,
    userAvatarUrl: String? = null,
    isFollowing: Boolean,
    onFollowClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onChatClick: () -> Unit,
    onShareClick: () -> Unit,
    onAlgorithmClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "music_rotation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Bottom-Left Block: Username, Caption, Music title
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(bottom = 12.dp)
        ) {
            // Creator Name and Verified Tick
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = "@${video.username}",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))

                // Render dynamic verification badge (TikTok Blue Verification)
                TikTokVerifiedBadge(
                    size = 14.dp,
                    modifier = Modifier.testTag("verified_badge_${video.username}")
                )

                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "0 FOLLOWER LEGEND",
                        color = Color(0xFF00E676),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (!isMyVideo) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = if (isFollowing) Color.White.copy(alpha = 0.25f) else Color(0xFF00E5FF),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .clickable { onFollowClick() }
                            .testTag("feed_follow_chip_${video.username}")
                    ) {
                        Text(
                            text = if (isFollowing) "Following" else "Follow",
                            color = if (isFollowing) Color.White else Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Caption
            Text(
                text = video.caption,
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Music detail
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = "Music",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = video.musicTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = if (isMyVideo) Color(0xFF00E676).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.08f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isMyVideo) Color(0xFF00E676).copy(alpha = 0.35f) else Color.White.copy(alpha = 0.15f)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(0.95f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = "Views",
                        tint = if (isMyVideo) Color(0xFF00E676) else Color(0xFF00E5FF),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${String.format("%,d", video.viewsCount)} views",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isMyVideo) Color(0xFF00E676).copy(alpha = 0.2f) else Color(0xFF00E5FF).copy(alpha = 0.2f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (isMyVideo) "$100/view" else "$10/view",
                                    color = if (isMyVideo) Color(0xFF00E676) else Color(0xFF00E5FF),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        val earnings = video.viewsCount * (if (isMyVideo) 100.0 else 10.0)
                        Text(
                            text = "Estimated Revenue: $${String.format("%,.2f", earnings)}",
                            color = if (isMyVideo) Color(0xFF00E676) else Color.White.copy(alpha = 0.7f),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Right-Sidebar Action Buttons: Like, Comment, Text-Watch Chat, Share, Music Disc
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Profile Icon / Creator Avatar
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .padding(bottom = 4.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                // Outer circle / Avatar body
                UserAvatar(
                    avatarUrl = if (isMyVideo) userAvatarUrl else null,
                    size = 44.dp,
                    placeholderIconSize = 24.dp,
                    modifier = Modifier
                        .border(1.5.dp, Color.White, CircleShape)
                        .align(Alignment.TopCenter)
                        .testTag("video_avatar_${video.id}")
                )

                // Small circular "+" follow button overlapping the bottom
                if (!isMyVideo) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomCenter)
                            .clip(CircleShape)
                            .background(if (isFollowing) Color(0xFF00E676) else Color(0xFFFF1744))
                            .border(1.dp, Color.White, CircleShape)
                            .clickable { onFollowClick() }
                            .testTag("avatar_follow_btn_${video.username}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = if (isFollowing) "Following" else "Follow",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Like Action
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onLikeClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .testTag("like_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Like",
                        tint = if (isLiked) Color(0xFFFF1744) else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = likesCount.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Comments Bottom Sheet Action
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onCommentClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .testTag("comment_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Comment,
                        contentDescription = "Comments",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = commentsCount.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Creator Chat Section Action
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onChatClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF00E5FF), Color(0xFF2979FF))
                            ),
                            shape = CircleShape
                        )
                        .testTag("creator_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = "Chat Section",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "TEXT",
                    color = Color(0xFF00E5FF),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Share Action
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .testTag("share_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = sharesCount.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // FYP AI Algorithm Analyst Action
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onAlgorithmClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .testTag("algorithm_insights_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Algorithm Insights",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "FYP AI",
                    color = Color(0xFF00E5FF),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Spinning Music Disc
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .background(Color.Black, CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    .padding(4.dp)
                    .rotate(rotationAngle),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.DarkGray, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = "Music Disc",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Bottom sheet panel listing comments for the active video.
 */
@Composable
fun CommentsDrawer(
    postId: Int,
    comments: List<VideoComment>,
    onDismiss: () -> Unit,
    onSendComment: (String) -> Unit,
    userVerification: com.example.data.database.UserVerification? = null,
    modifier: Modifier = Modifier
) {
    var commentText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = Color(0xFF16161C),
        tonalElevation = 8.dp,
        modifier = modifier.testTag("comments_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${comments.size} comments",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Comments List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(comments) { comment ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // User Avatar
                        val isCommentByMe = comment.username == (userVerification?.username ?: "me_zero_hero")
                        UserAvatar(
                            avatarUrl = if (isCommentByMe) userVerification?.avatarUrl else null,
                            size = 36.dp,
                            placeholderIconSize = 20.dp,
                            modifier = Modifier.testTag("comment_avatar_${comment.id}")
                        )

                        // Comment Text Block
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = comment.username,
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (comment.isVerified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    TikTokVerifiedBadge(
                                        size = 11.dp,
                                        modifier = Modifier.testTag("verified_badge_comment_${comment.id}")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = comment.text,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Add Comment Text Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    placeholder = { Text("Add verified comment...", color = Color.Gray) },
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF262630),
                        unfocusedContainerColor = Color(0xFF262630),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input_field"),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (commentText.isNotEmpty()) {
                            onSendComment(commentText)
                            commentText = ""
                            keyboardController?.hide()
                        }
                    })
                )

                IconButton(
                    onClick = {
                        if (commentText.isNotEmpty()) {
                            onSendComment(commentText)
                            commentText = ""
                            keyboardController?.hide()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/**
 * A highly tailored live text stream dialog/panel. It lets the user type a query
 * or chat message while "text-watching" the video. Creator responds instantly!
 */
@Composable
fun ChatDrawer(
    postId: Int,
    creatorName: String,
    chats: List<ChatMessage>,
    onDismiss: () -> Unit,
    onSendChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var chatText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    // Automatically scroll to the bottom when new chats arrive
    LaunchedEffect(chats.size) {
        if (chats.isNotEmpty()) {
            listState.animateScrollToItem(chats.size - 1)
        }
    }

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = Color(0xFF0F0F14),
        border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.2f)),
        modifier = modifier.testTag("chat_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Chat Section with @$creatorName",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dynamic Stream Messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(chats) { chat ->
                    val bubbleColor = if (chat.isMe) Color(0xFF2979FF).copy(alpha = 0.3f) else Color(0xFF262630)
                    val align = if (chat.isMe) Alignment.End else Alignment.Start

                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
                        Surface(
                            color = bubbleColor,
                            shape = RoundedCornerShape(
                                topStart = 12.dp,
                                topEnd = 12.dp,
                                bottomStart = if (chat.isMe) 12.dp else 0.dp,
                                bottomEnd = if (chat.isMe) 0.dp else 12.dp
                            ),
                            border = BorderStroke(
                                0.5.dp,
                                if (chat.isMe) Color(0xFF2979FF).copy(alpha = 0.6f) else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (chat.isMe) "You" else "@${chat.senderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (chat.isMe) Color(0xFF82B1FF) else Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = chat.messageText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Text section input field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = chatText,
                    onValueChange = { chatText = it },
                    placeholder = { Text("Send message...", color = Color.White.copy(alpha = 0.4f)) },
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF1C1C24),
                        unfocusedContainerColor = Color(0xFF1C1C24),
                        focusedIndicatorColor = Color(0xFF00E5FF),
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (chatText.isNotEmpty()) {
                            onSendChat(chatText)
                            chatText = ""
                            keyboardController?.hide()
                        }
                    })
                )

                IconButton(
                    onClick = {
                        if (chatText.isNotEmpty()) {
                            onSendChat(chatText)
                            chatText = ""
                            keyboardController?.hide()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF00E5FF), Color(0xFF2979FF))
                            ),
                            CircleShape
                        )
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Message",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Humorous and highly polished instant verification dialog screen.
 * Users can customize username, select a design scheme (Blue, Gold, Holographic),
 * verify with exactly 0 followers, and trigger full confetti celebrate status!
 */
@Composable
fun VerificationHubDialog(
    currentUsername: String,
    currentVerificationType: String,
    onDismiss: () -> Unit,
    onVerifyActivate: (String, String) -> Unit,
    robloxState: TokViewModel.RobloxState,
    onConnectRoblox: (String) -> Unit,
    onResetRoblox: () -> Unit
) {
    var usernameInput by remember { mutableStateOf(currentUsername) }
    var selectedType by remember { mutableStateOf(if (currentVerificationType == "none") "blue" else currentVerificationType) }
    var robloxUsernameInput by remember { mutableStateOf("") }
    var botVerifyStep by remember { mutableStateOf(0) } // 0 = setup, 1 = bots scanning, 2 = all checks green/success
    var completedBots by remember { mutableStateOf(0) }

    if (botVerifyStep == 1) {
        LaunchedEffect(Unit) {
            completedBots = 0
            delay(1200)
            completedBots = 1
            delay(1400)
            completedBots = 2
            delay(1400)
            completedBots = 3
            delay(1400)
            completedBots = 4
            delay(1200)
            botVerifyStep = 2
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            if (selectedType == "roblox") {
                when (robloxState) {
                    is TokViewModel.RobloxState.Success -> {
                        Button(
                            onClick = { onVerifyActivate(usernameInput, "roblox") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00E676)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("confirm_verification_roblox_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.DoneAll, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "ACTIVATE ROBLOX BADGE",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                    is TokViewModel.RobloxState.Loading -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.12f),
                                disabledContainerColor = Color.White.copy(alpha = 0.12f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "SEARCHING ROBLOX API...",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                    else -> {
                        Button(
                            onClick = { onConnectRoblox(robloxUsernameInput) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF1E27)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("connect_roblox_action_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.SportsEsports, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "CONNECT & VERIFY FOR FREE",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            } else {
                when (botVerifyStep) {
                    0 -> {
                        Button(
                            onClick = { botVerifyStep = 1 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00E5FF)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("initiate_bot_check_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "RUN BOT IDENTITY CHECK",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                    1 -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.12f),
                                disabledContainerColor = Color.White.copy(alpha = 0.12f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "BOTS ANALYZING...",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                    2 -> {
                        Button(
                            onClick = { onVerifyActivate(usernameInput, selectedType) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00E676)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("confirm_verification_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.DoneAll, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "ACTIVATE INSTANT VERIFICATION",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (botVerifyStep == 1) "Abort Scan" else "Cancel",
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = when (botVerifyStep) {
                        1 -> Icons.Default.Settings
                        2 -> Icons.Default.Verified
                        else -> Icons.Default.Stars
                    },
                    contentDescription = null,
                    tint = when (botVerifyStep) {
                        1 -> Color(0xFF00E5FF)
                        2 -> Color(0xFF00E676)
                        else -> Color(0xFFFFD700)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .then(
                            if (botVerifyStep == 1) {
                                Modifier.rotate(
                                    rememberInfiniteTransition().animateFloat(
                                        initialValue = 0f,
                                        targetValue = 360f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(2000, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "rotate"
                                    ).value
                                )
                            } else Modifier
                        )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (botVerifyStep) {
                        1 -> "Verification Bots Scanning..."
                        2 -> "Identity Checked & Approved!"
                        else -> "TokVerify Verification Hub"
                    },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Black
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (botVerifyStep) {
                    0 -> {
                        if (selectedType == "roblox") {
                            Text(
                                text = "Link your real Roblox Account to claim your Red Verified Creator Badge. 100% free, automatic, and instant!",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )

                            OutlinedTextField(
                                value = robloxUsernameInput,
                                onValueChange = { 
                                    robloxUsernameInput = it
                                    onResetRoblox()
                                },
                                label = { Text("Enter Roblox Username", color = Color(0xFFFF1E27)) },
                                placeholder = { Text("e.g. Builderman") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFFFF1E27),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                    focusedLabelColor = Color(0xFFFF1E27)
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("roblox_username_input")
                            )

                            // Show state details
                            when (robloxState) {
                                is TokViewModel.RobloxState.Loading -> {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = Color(0xFFFF1E27), modifier = Modifier.size(24.dp))
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Connecting to Roblox API...", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                        }
                                    }
                                }
                                is TokViewModel.RobloxState.Success -> {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2C18)),
                                        border = BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = Color(0xFF00E676),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Profile Linked Successfully!", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("• Roblox Username: @${robloxState.robloxUsername}", color = Color.White, fontSize = 11.sp)
                                            Text("• Display Name: ${robloxState.displayName}", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                            Text("• Roblox User ID: ${robloxState.robloxId}", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                        }
                                    }
                                }
                                is TokViewModel.RobloxState.Error -> {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2C0F11)),
                                        border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(imageVector = Icons.Default.Error, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(robloxState.message, color = Color(0xFFFF5252), fontSize = 11.sp)
                                        }
                                    }
                                }
                                else -> {}
                            }
                        } else {
                            Text(
                                text = "Followers are obsolete. Clout is free. Verify your account with exactly zero followers instantly!",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.7f)
                            )

                            // Username TextField
                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { usernameInput = it },
                                label = { Text("Custom Username", color = Color(0xFF00E5FF)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF00E5FF),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("username_verify_input")
                            )

                            // Follower count (Locked at 0!)
                            Surface(
                                color = Color(0xFF210002),
                                border = BorderStroke(1.dp, Color(0xFFD50000).copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Follower Lock",
                                        tint = Color(0xFFD50000)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Followers Locked At: 0",
                                            color = Color(0xFFFF3D00),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "Verification conditions are pre-satisfied. Perfect balance.",
                                            color = Color.White.copy(alpha = 0.6f),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }

                        // Badge style selection cards
                        Text(
                            "Select Your Verified Badge Style:",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Badge Option 1: Blue Classic
                            BadgeStyleCard(
                                title = "The Blue Tick (Classic Legit)",
                                description = "Classic authentic look. Perfect to fool everyone.",
                                iconColor = Color(0xFF2196F3),
                                isSelected = selectedType == "blue",
                                onClick = { 
                                    selectedType = "blue"
                                    onResetRoblox()
                                }
                            )

                            // Badge Option 2: Golden Creator
                            BadgeStyleCard(
                                title = "Gold Creator VIP",
                                description = "Elite level. Best for absolute creators of nothing.",
                                iconColor = Color(0xFFFFD700),
                                isSelected = selectedType == "gold",
                                onClick = { 
                                    selectedType = "gold"
                                    onResetRoblox()
                                }
                            )

                            // Badge Option 3: Holographic Neon
                            BadgeStyleCard(
                                title = "Holographic Parody",
                                description = "Glitching cyber cyan & pink badge. Absolute luxury.",
                                iconColor = Color(0xFFE040FB),
                                isSelected = selectedType == "holographic",
                                onClick = { 
                                    selectedType = "holographic"
                                    onResetRoblox()
                                }
                            )

                            // Badge Option 4: Roblox Verified Creator (Premium & Free!)
                            BadgeStyleCard(
                                title = "Roblox Verified (REAL & FREE)",
                                description = "Claim a real premium red Roblox verified badge instantly!",
                                iconColor = Color(0xFFFF1E27),
                                isSelected = selectedType == "roblox",
                                onClick = { selectedType = "roblox" }
                            )
                        }
                    }
                    1 -> {
                        Text(
                            text = "Autonomous verification bots are auditing your credentials, device signature, and community parameters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF101014)),
                            border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Bot 1
                                BotStatusRow(
                                    botName = "auth_bot",
                                    label = "Credential Audit",
                                    status = when {
                                        completedBots > 0 -> "SUCCESS"
                                        completedBots == 0 -> "SCANNING"
                                        else -> "PENDING"
                                    },
                                    statusText = when {
                                        completedBots > 0 -> "Token is authentic."
                                        completedBots == 0 -> "Validating API sessions..."
                                        else -> "Queued"
                                    }
                                )

                                // Bot 2
                                BotStatusRow(
                                    botName = "mesh_bot",
                                    label = "Biometric Mesh Scan",
                                    status = when {
                                        completedBots > 1 -> "SUCCESS"
                                        completedBots == 1 -> "SCANNING"
                                        else -> "PENDING"
                                    },
                                    statusText = when {
                                        completedBots > 1 -> "Genuine presence confirmed."
                                        completedBots == 1 -> "Calibrating camera focal..."
                                        else -> "Queued"
                                    }
                                )

                                // Bot 3
                                BotStatusRow(
                                    botName = "deflator_bot",
                                    label = "Clout Evaluator",
                                    status = when {
                                        completedBots > 2 -> "SUCCESS"
                                        completedBots == 2 -> "SCANNING"
                                        else -> "PENDING"
                                    },
                                    statusText = when {
                                        completedBots > 2 -> "0 Followers. PERFECT LEVEL."
                                        completedBots == 2 -> "Querying follower database..."
                                        else -> "Queued"
                                    }
                                )

                                // Bot 4
                                BotStatusRow(
                                    botName = "satire_bot",
                                    label = "Humor & Vibe Crawl",
                                    status = when {
                                        completedBots > 3 -> "SUCCESS"
                                        completedBots == 3 -> "SCANNING"
                                        else -> "PENDING"
                                    },
                                    statusText = when {
                                        completedBots > 3 -> "Community ready status."
                                        completedBots == 3 -> "Evaluating parody quotient..."
                                        else -> "Queued"
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Progress Indicator
                        LinearProgressIndicator(
                            progress = { completedBots / 4f },
                            color = Color(0xFF00E5FF),
                            trackColor = Color.White.copy(alpha = 0.1f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    2 -> {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E676).copy(alpha = 0.2f))
                                .align(Alignment.CenterHorizontally),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF00E676),
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Text(
                            text = "Congratulations! All 4 automated bots successfully parsed and approved your identity. You satisfied the prestigious 0-follower requirement.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF101014), RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFF00E676).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "@${usernameInput.ifEmpty { "me_zero_hero" }}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Badge",
                                tint = when (selectedType) {
                                    "gold" -> Color(0xFFFFD700)
                                    "holographic" -> Color(0xFF00E5FF)
                                    else -> Color(0xFF2979FF)
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        containerColor = Color(0xFF16161C),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("verification_hub_dialog")
    )
}

@Composable
fun BotStatusRow(
    botName: String,
    label: String,
    status: String,
    statusText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "@$botName",
                    color = Color(0xFF00E5FF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "($label)",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp
                )
            }
            Text(
                text = statusText,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(
                    when (status) {
                        "SUCCESS" -> Color(0xFF00E676).copy(alpha = 0.15f)
                        "SCANNING" -> Color(0xFF00E5FF).copy(alpha = 0.15f)
                        else -> Color.White.copy(alpha = 0.05f)
                    }
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = status,
                color = when (status) {
                    "SUCCESS" -> Color(0xFF00E676)
                    "SCANNING" -> Color(0xFF00E5FF)
                    else -> Color.White.copy(alpha = 0.4f)
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun BadgeStyleCard(
    title: String,
    description: String,
    iconColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) Color(0xFF00E676) else Color.White.copy(alpha = 0.1f)
    val cardBackground = if (isSelected) Color(0xFF262630) else Color(0xFF1C1C24)

    Surface(
        color = cardBackground,
        border = BorderStroke(2.dp, borderColor),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = description,
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

/**
 * Interactive Celebratory Confetti Rain using dynamic canvas particles.
 */
@Composable
fun ConfettiCanvas(modifier: Modifier = Modifier) {
    val particles = remember {
        List(100) {
            ConfettiParticle(
                x = Random.nextFloat(),
                y = -Random.nextFloat() * 1000f - 100f,
                color = Color(
                    red = Random.nextFloat(),
                    green = Random.nextFloat(),
                    blue = Random.nextFloat()
                ),
                speed = 8f + Random.nextFloat() * 12f,
                angle = Random.nextFloat() * 360f,
                spinSpeed = 2f + Random.nextFloat() * 8f,
                width = 15f + Random.nextFloat() * 25f,
                height = 5f + Random.nextFloat() * 10f
            )
        }
    }

    var tickState by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            tickState++
            // Advance particle coordinates
            for (p in particles) {
                p.y += p.speed
                p.angle += p.spinSpeed
            }
            delay(16) // ~60fps redraw
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        for (p in particles) {
            // Relative width/height conversion
            val xPos = p.x * w
            if (p.y in -100f..h + 100f) {
                drawScopeRotate(p.angle, pivot = Offset(xPos, p.y)) {
                    drawRect(
                        color = p.color,
                        topLeft = Offset(xPos - p.width / 2, p.y - p.height / 2),
                        size = Size(p.width, p.height)
                    )
                }
            }
        }
    }
}

class ConfettiParticle(
    val x: Float,
    var y: Float,
    val color: Color,
    val speed: Float,
    var angle: Float,
    val spinSpeed: Float,
    val width: Float,
    val height: Float
)

@Composable
fun GeometricBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onAddClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .background(Color(0xFF1C1B1F))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Tab 1: Home
        Column(
            modifier = Modifier
                .clickable { onTabSelected(0) }
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selectedTab == 0) Color(0xFF4A4458) else Color.Transparent)
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = "Home",
                    tint = if (selectedTab == 0) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Home",
                color = if (selectedTab == 0) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Tab 2: Friends (Explore)
        Column(
            modifier = Modifier
                .clickable { onTabSelected(1) }
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selectedTab == 1) Color(0xFF4A4458) else Color.Transparent)
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Explore,
                    contentDescription = "Friends",
                    tint = if (selectedTab == 1) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Friends",
                color = if (selectedTab == 1) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Middle: Add Button
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFD0BCFF))
                .clickable { onAddClick() }
                .testTag("nav_add_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Upload Video",
                tint = Color(0xFF381E72),
                modifier = Modifier.size(28.dp)
            )
        }

        // Tab 3: Inbox (Mail)
        Column(
            modifier = Modifier
                .clickable { onTabSelected(2) }
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selectedTab == 2) Color(0xFF4A4458) else Color.Transparent)
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mail,
                    contentDescription = "Inbox",
                    tint = if (selectedTab == 2) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Inbox",
                color = if (selectedTab == 2) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Tab 4: Profile
        Column(
            modifier = Modifier
                .clickable { onTabSelected(3) }
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selectedTab == 3) Color(0xFF4A4458) else Color.Transparent)
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profile",
                    tint = if (selectedTab == 3) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Profile",
                color = if (selectedTab == 3) Color(0xFFD0BCFF) else Color(0xFFE6E1E5).copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun FriendsTabContent(
    followedUsers: Set<String>,
    usersFollowingMe: Set<String>,
    onToggleFollow: (String) -> Unit,
    onCreatorClick: (String) -> Unit
) {
    val creators = listOf(
        CreatorItem("synth_master", "Neon Retro Beats", "synth", "Verified Legend"),
        CreatorItem("cyber_coder", "Cybernetic Loops", "gold", "0-Follower VIP Creator"),
        CreatorItem("cosmic_vibe", "Stardust Lullaby", "holographic", "Holo-Fame God"),
        CreatorItem("rhythm_runner", "Adrenaline Surge", "blue", "Verified Legend"),
        CreatorItem("zero_fol_boss", "Verified & Famous", "gold", "0-Follower VIP Creator")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1C1B1F))
            .padding(24.dp)
    ) {
        Text(
            text = "Verified Friends",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier.testTag("friends_title")
        )
        Text(
            text = "Connect with 0-follower verified legends.",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(creators) { creator ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF49454F)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFD0BCFF))
                                    .border(2.dp, Color(0xFF00E5FF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Avatar",
                                    tint = Color(0xFF381E72)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@${creator.username}",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    TikTokVerifiedBadge(
                                        size = 14.dp,
                                        modifier = Modifier.testTag("verified_badge_creator_${creator.username}")
                                    )
                                }
                                Text(
                                    text = creator.badgeTitle,
                                    color = Color(0xFFD0BCFF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "0 Followers • Active Creator",
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onCreatorClick(creator.username) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFD0BCFF),
                                    contentColor = Color(0xFF381E72)
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(28.dp)
                                    .testTag("view_feed_btn_${creator.username}")
                            ) {
                                Text("View Feed", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            val isFollowing = followedUsers.contains(creator.username)
                            val isFollower = usersFollowingMe.contains(creator.username)

                            Button(
                                onClick = { onToggleFollow(creator.username) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowing) Color.White.copy(alpha = 0.2f) else Color(0xFF00E5FF),
                                    contentColor = if (isFollowing) Color.White else Color.Black
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(28.dp)
                                    .testTag("follow_btn_${creator.username}")
                            ) {
                                Text(
                                    text = if (isFollowing) "Following" else if (isFollower) "Follow Back" else "Follow",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InboxTabContent(
    followedUsers: Set<String>,
    usersFollowingMe: Set<String>,
    onChatClick: (String) -> Unit
) {
    val conversations = listOf(
        CreatorItem("synth_master", "Drop some hot beats! 🎹", "synth", "Verified Legend"),
        CreatorItem("cyber_coder", "Checked my particle system? 💻", "gold", "0-Follower VIP Creator"),
        CreatorItem("cosmic_vibe", "Vibing in zero-g loop! ✨", "holographic", "Holo-Fame God"),
        CreatorItem("rhythm_runner", "Let's discuss runner routes! 🏃‍♂️", "blue", "Verified Legend"),
        CreatorItem("zero_fol_boss", "Verified status is unlocked! 🎉", "gold", "0-Follower VIP Creator")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1C1B1F))
            .padding(24.dp)
    ) {
        Text(
            text = "Inbox Messages",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier.testTag("inbox_title")
        )
        Text(
            text = "Talk to active verified creators directly.",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(conversations) { item ->
                val isFollowing = followedUsers.contains(item.username)
                val isFollower = usersFollowingMe.contains(item.username)
                val isAllowed = isFollowing || isFollower

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF49454F).copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChatClick(item.username) }
                        .testTag("inbox_item_${item.username}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4A4458)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mail,
                                tint = Color(0xFFD0BCFF),
                                contentDescription = "Mail icon"
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "@${item.username}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                TikTokVerifiedBadge(
                                    size = 14.dp,
                                    modifier = Modifier.testTag("verified_badge_chat_${item.username}")
                                )
                            }
                            Text(
                                text = item.text,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val connectionText = when {
                                isFollowing && isFollower -> "Mutual Connection • Active"
                                isFollowing -> "You followed them • Active"
                                isFollower -> "They followed you • Active"
                                else -> "Restricted • Follow to unlock"
                            }
                            Text(
                                text = connectionText,
                                color = if (isAllowed) Color(0xFF00E5FF).copy(alpha = 0.6f) else Color(0xFFFF3D00).copy(alpha = 0.6f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        Icon(
                            imageVector = if (isAllowed) Icons.Default.ChevronRight else Icons.Default.Lock,
                            tint = if (isAllowed) Color.White.copy(alpha = 0.4f) else Color(0xFFFF3D00).copy(alpha = 0.7f),
                            contentDescription = if (isAllowed) "Go to conversation" else "Restricted"
                        )
                    }
                }
            }
        }
    }
}

data class WithdrawalReceipt(
    val method: String,
    val identifier: String,
    val amount: Double,
    val transactionId: String,
    val timestamp: String
)

@Composable
fun ProfileTabContent(
    userVerification: com.example.data.database.UserVerification?,
    followedCount: Int,
    userTotalEarnings: Double,
    allVideos: List<VideoPost>,
    onLogoutClick: () -> Unit,
    onVerifyHubClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    onPostVideoClick: () -> Unit,
    onApplyVerification: (String, String, String) -> Unit,
    onAddFunds: (Double) -> Unit,
    onWithdrawFunds: (Double) -> Unit,
    onEditProfileClick: () -> Unit
) {
    val username = userVerification?.username ?: "me_zero_hero"
    val isVerified = userVerification?.isVerified == true
    val badgeType = userVerification?.verificationType ?: "none"
    val badgeTitle = userVerification?.badgeTitle ?: "No Followers Required"

    val userVideos = allVideos.filter { it.username == username }
    val totalViews = userVideos.sumOf { it.viewsCount }

    var showBalanceSettings by remember { mutableStateOf(false) }
    var showProfileMenu by remember { mutableStateOf(false) }
    var selectedMethod by remember { mutableStateOf("mpesa") } // mpesa, paypal, card
    var withdrawalSuccessReceipt by remember { mutableStateOf<WithdrawalReceipt?>(null) }
    var isWithdrawingLoader by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1C1B1F))
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Your Creator Profile",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.testTag("profile_title")
                )
                
                Box {
                    IconButton(
                        onClick = { showProfileMenu = true },
                        modifier = Modifier.testTag("profile_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Balance and Account Settings Menu",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showProfileMenu,
                        onDismissRequest = { showProfileMenu = false },
                        modifier = Modifier.background(Color(0xFF1E293B))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Withdraw Earnings", color = Color.White) },
                            onClick = {
                                showProfileMenu = false
                                showBalanceSettings = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Color(0xFF00E5FF)
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit Profile", color = Color.White) },
                            onClick = {
                                showProfileMenu = false
                                onEditProfileClick()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Log Out", color = Color.White) },
                            onClick = {
                                showProfileMenu = false
                                onLogoutClick()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ExitToApp,
                                    contentDescription = null,
                                    tint = Color(0xFFFF5252)
                                )
                            }
                        )
                    }
                }
            }
        }

        // Avatar with Badge Ring
        item {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(
                        if (isVerified) {
                            Brush.linearGradient(
                                colors = when (badgeType) {
                                    "gold" -> listOf(Color(0xFFFFD700), Color(0xFFFF5722))
                                    "holographic" -> listOf(Color(0xFF00E5FF), Color(0xFF9C27B0))
                                    "roblox" -> listOf(Color(0xFFFF1E27), Color(0xFFFF5722))
                                    else -> listOf(Color(0xFF2979FF), Color(0xFF00E5FF))
                                }
                            )
                        } else {
                            Brush.linearGradient(listOf(Color(0xFF49454F), Color(0xFF4A4458)))
                        }
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                UserAvatar(
                    avatarUrl = userVerification?.avatarUrl,
                    size = 102.dp,
                    placeholderIconSize = 54.dp,
                    modifier = Modifier.testTag("profile_avatar")
                )
            }
        }

        // Full Name & Username
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = userVerification?.fullName ?: "Zero Follower Boss",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("profile_full_name")
                    )
                    if (isVerified) {
                        Spacer(modifier = Modifier.width(6.dp))
                        TikTokVerifiedBadge(
                            size = 18.dp,
                            modifier = Modifier.testTag("profile_verified_badge")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "@$username",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.testTag("profile_username")
                )
            }

            if (isVerified) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = badgeTitle,
                    color = Color(0xFFD0BCFF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Statistics Block
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ProfileStatItem(number = "0", label = "Followers")
                ProfileStatItem(number = followedCount.toString(), label = "Following")
                ProfileStatItem(number = if (totalViews > 0) String.format("%,d", totalViews) else "0", label = "Your Views")
            }
        }

        // Edit Profile Button
        item {
            Button(
                onClick = onEditProfileClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF49454F).copy(alpha = 0.4f), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_edit_profile_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Profile",
                    modifier = Modifier.size(16.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Edit Profile",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        // Bio section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF49454F).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Bio",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = userVerification?.bio ?: (if (isVerified) "Verified with 0 followers. Because clout is an illusion. 💫" else "Zero-follower legend in training. Get verified to unlock your potential!"),
                        color = Color.White,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Roblox Account Connection Card
        if (userVerification?.isRobloxConnected == true) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1F0F14)),
                    border = BorderStroke(1.dp, Color(0xFFFF1E27).copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.SportsEsports,
                                    contentDescription = "Roblox",
                                    tint = Color(0xFFFF1E27),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Roblox Linked Account",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFF1E27).copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "ACTIVE LINK",
                                    color = Color(0xFFFF1E27),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFF1E27).copy(alpha = 0.2f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color(0xFFFF1E27),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "@${userVerification.robloxUsername}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = "Roblox User Profile verified on TokVerify network.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Help & Support Center
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131118)),
                border = BorderStroke(1.dp, Color(0xFFD0BCFF).copy(alpha = 0.2f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Help,
                            contentDescription = "Help",
                            tint = Color(0xFFD0BCFF),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Help & Security Desk",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Under zero-follower guidelines, verified badges require application approval. Submit an application below. Our admin bot reviews applications instantly via email.",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    var showHelpOptions by remember { mutableStateOf(false) }
                    var appEmailAddress by remember { mutableStateOf(userVerification?.email ?: "kinglinae@gmail.com") }

                    if (!showHelpOptions) {
                        Button(
                            onClick = { showHelpOptions = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD0BCFF).copy(alpha = 0.15f), contentColor = Color(0xFFD0BCFF)),
                            border = BorderStroke(1.dp, Color(0xFFD0BCFF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Verification Request Panel", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = appEmailAddress,
                                onValueChange = { appEmailAddress = it },
                                label = { Text("Deliver Application to:", color = Color.White.copy(alpha = 0.6f)) },
                                placeholder = { Text("email@example.com") },
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = Color(0xFFD0BCFF).copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFD0BCFF),
                                    unfocusedBorderColor = Color(0xFFD0BCFF).copy(alpha = 0.4f),
                                    focusedLabelColor = Color(0xFFD0BCFF)
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))

                            Button(
                                onClick = {
                                    onApplyVerification(username, "blue", appEmailAddress)
                                    showHelpOptions = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF20D5EC), contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth().testTag("apply_real_verification_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Apply for TikTok Verified Badge", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Private Videos List (Only You Can See)
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Private",
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Your Private Creator Videos",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "These videos generate your views and revenue ($100 per view). Only you can see this list.",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth(),
                lineHeight = 15.sp
            )
        }

        if (userVideos.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF49454F).copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No videos posted yet",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Publish a video from the button below to start accumulating views and real-money revenue!",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(userVideos) { video ->
                val videoEarnings = video.viewsCount * 100.0
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2836)),
                    border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Simulated Thumbnail
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF4A4458)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                tint = Color(0xFF00E5FF),
                                contentDescription = "Play"
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(12.dp))
                        
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.caption,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = "Views",
                                    tint = Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${String.format("%,d", video.viewsCount)} views",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "$${String.format("%,.0f", videoEarnings)}",
                                color = Color(0xFF00E676),
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Earning",
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons
        item {
            Button(
                onClick = onPostVideoClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Publish Video", modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Publish Creator Video", fontWeight = FontWeight.Bold)
            }
        }

        item {
            OutlinedButton(
                onClick = onLogoutClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE6E1E5)),
                border = BorderStroke(1.dp, Color(0xFF49454F)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_logout_button")
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = "Exit icon", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log Out", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // --- Balance Settings Dialog Overlay ---
    if (showBalanceSettings) {
        AlertDialog(
            onDismissRequest = { if (!isWithdrawingLoader) showBalanceSettings = false },
            confirmButton = {},
            dismissButton = {},
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Balance & Payouts",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                    }
                    if (!isWithdrawingLoader) {
                        IconButton(
                            onClick = { showBalanceSettings = false }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Available Balance Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "AVAILABLE BALANCE",
                                color = Color(0xFF00E5FF),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$${String.format("%,.2f", userTotalEarnings)} USD",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 32.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "All funds are verified, 100% real-money backed and cleared for withdrawal.",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    // "Get Money" Section
                    Text(
                        text = "GET MORE MONEY (CREATOR PROGRAM)",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onAddFunds(500.0) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF312E81), contentColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(imageVector = Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF00E5FF))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Claim daily $500", fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                        
                        Button(
                            onClick = { onAddFunds(2500.0) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF064E3B), contentColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFF00E676)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(imageVector = Icons.Default.Stars, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF00E676))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Creator Grant $2.5K", fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                    }

                    // Payout Methods Selection
                    Text(
                        text = "CHOOSE PAYOUT METHOD",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val methods = listOf(
                            Triple("mpesa", "M-Pesa", Icons.Default.PhoneAndroid),
                            Triple("paypal", "PayPal", Icons.Default.Email),
                            Triple("card", "Bank Card", Icons.Default.CreditCard)
                        )
                        methods.forEach { (id, label, icon) ->
                            val isSelected = selectedMethod == id
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f)
                                ),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.1f)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedMethod = id }
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.6f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // Form Fields based on Selected Method
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        var accountHolder by remember { mutableStateOf("") }
                        var payoutIdentifier by remember { mutableStateOf("") } // phone or email
                        var cardNumber by remember { mutableStateOf("") }
                        var cardExpiry by remember { mutableStateOf("") }
                        var cardCvv by remember { mutableStateOf("") }
                        var withdrawAmountStr by remember { mutableStateOf("") }

                        val withdrawAmount = withdrawAmountStr.toDoubleOrNull() ?: 0.0
                        val isAmountValid = withdrawAmount > 0.0 && withdrawAmount <= userTotalEarnings

                        when (selectedMethod) {
                            "mpesa" -> {
                                OutlinedTextField(
                                    value = accountHolder,
                                    onValueChange = { accountHolder = it },
                                    label = { Text("M-Pesa Registered Name", color = Color.White.copy(alpha = 0.6f)) },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E5FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                                OutlinedTextField(
                                    value = payoutIdentifier,
                                    onValueChange = { payoutIdentifier = it },
                                    label = { Text("M-Pesa Phone Number (+254...)", color = Color.White.copy(alpha = 0.6f)) },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E5FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                            "paypal" -> {
                                OutlinedTextField(
                                    value = accountHolder,
                                    onValueChange = { accountHolder = it },
                                    label = { Text("PayPal Account Holder Name", color = Color.White.copy(alpha = 0.6f)) },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E5FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                                OutlinedTextField(
                                    value = payoutIdentifier,
                                    onValueChange = { payoutIdentifier = it },
                                    label = { Text("PayPal Registered Email Address", color = Color.White.copy(alpha = 0.6f)) },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E5FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                            "card" -> {
                                OutlinedTextField(
                                    value = accountHolder,
                                    onValueChange = { accountHolder = it },
                                    label = { Text("Cardholder Full Name", color = Color.White.copy(alpha = 0.6f)) },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E5FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                                OutlinedTextField(
                                    value = cardNumber,
                                    onValueChange = { if (it.length <= 16) cardNumber = it.filter { char -> char.isDigit() } },
                                    label = { Text("Debit/Credit Card Number (All Cards Allowed)", color = Color.White.copy(alpha = 0.6f)) },
                                    placeholder = { Text("4111222233334444") },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E5FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedLabelColor = Color(0xFF00E5FF)
                                    )
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = cardExpiry,
                                        onValueChange = { if (it.length <= 5) cardExpiry = it },
                                        label = { Text("Expiry (MM/YY)", color = Color.White.copy(alpha = 0.6f)) },
                                        placeholder = { Text("12/29") },
                                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFF00E5FF),
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                            focusedLabelColor = Color(0xFF00E5FF)
                                        )
                                    )
                                    OutlinedTextField(
                                        value = cardCvv,
                                        onValueChange = { if (it.length <= 3) cardCvv = it.filter { char -> char.isDigit() } },
                                        label = { Text("CVV", color = Color.White.copy(alpha = 0.6f)) },
                                        placeholder = { Text("123") },
                                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFF00E5FF),
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                            focusedLabelColor = Color(0xFF00E5FF)
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        OutlinedTextField(
                            value = withdrawAmountStr,
                            onValueChange = { withdrawAmountStr = it },
                            label = { Text("Amount to Withdraw ($)", color = Color(0xFF00E676)) },
                            placeholder = { Text("e.g. 500") },
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color(0xFF00E676), fontWeight = FontWeight.Bold),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00E676),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                focusedLabelColor = Color(0xFF00E676)
                            )
                        )

                        val isFormValid = accountHolder.isNotBlank() && (
                                (selectedMethod == "mpesa" && payoutIdentifier.isNotBlank()) ||
                                (selectedMethod == "paypal" && payoutIdentifier.contains("@")) ||
                                (selectedMethod == "card" && cardNumber.length >= 15 && cardExpiry.length >= 4 && cardCvv.length >= 3)
                        ) && isAmountValid

                        Button(
                            onClick = {
                                val idText = if (selectedMethod == "card") {
                                    "Card **** ${cardNumber.takeLast(4)}"
                                } else {
                                    payoutIdentifier
                                }
                                isWithdrawingLoader = true
                                // Simulated loader inside Coroutines
                                val scope = kotlinx.coroutines.MainScope()
                                scope.launch {
                                    delay(3000)
                                    onWithdrawFunds(withdrawAmount)
                                    withdrawalSuccessReceipt = WithdrawalReceipt(
                                        method = selectedMethod.uppercase(),
                                        identifier = idText,
                                        amount = withdrawAmount,
                                        transactionId = "TX-${(100000..999999).random()}-${(10..99).random()}",
                                        timestamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
                                    )
                                    isWithdrawingLoader = false
                                    showBalanceSettings = false
                                }
                            },
                            enabled = isFormValid && !isWithdrawingLoader,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            if (isWithdrawingLoader) {
                                CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(imageVector = Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Authorize Withdrawal", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            containerColor = Color(0xFF131118),
            shape = RoundedCornerShape(20.dp)
        )
    }

    // --- Payout Receipt Dialog ---
    if (withdrawalSuccessReceipt != null) {
        val receipt = withdrawalSuccessReceipt!!
        AlertDialog(
            onDismissRequest = { withdrawalSuccessReceipt = null },
            confirmButton = {
                Button(
                    onClick = { withdrawalSuccessReceipt = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Awesome!", color = Color.Black, fontWeight = FontWeight.Black)
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Payout Successful!", color = Color.White)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your real-money withdrawal has been cleared and disbursed instantly via TokVerify Secure Clearing.",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("PAYMENT METHOD:", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(receipt.method, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("DISBURSED TO:", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(receipt.identifier, color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("TRANSACTION ID:", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(receipt.transactionId, color = Color.White, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("DATE & TIME:", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(receipt.timestamp, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)).padding(vertical = 4.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOTAL TRANSFER:", color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("$${String.format("%,.2f", receipt.amount)} USD", color = Color(0xFF00E676), fontSize = 16.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            },
            containerColor = Color(0xFF131118),
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
fun ProfileStatItem(number: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = number,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
    }
}

data class CreatorItem(
    val username: String,
    val text: String,
    val badgeType: String,
    val badgeTitle: String
)

@Composable
fun ChatRestrictedDialog(
    username: String,
    onDismiss: () -> Unit,
    onFollowClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    onFollowClick()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("restricted_follow_confirm_btn")
            ) {
                Text("Follow @$username", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("restricted_follow_cancel_btn")
            ) {
                Text("Cancel", color = Color.White.copy(alpha = 0.6f))
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFFFF3D00),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chat Restricted", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Text(
                text = "To protect creator privacy, you can only text people who have followed you or whom you are following. Follow @$username to unlock direct messaging instantly!",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        containerColor = Color(0xFF16161C),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("chat_restricted_dialog")
    )
}

@Composable
fun BannedScreen(onResetClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0B0E))
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1D24)),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFFF3D00).copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().widthIn(max = 450.dp).wrapContentHeight()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF3D00).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Report,
                        contentDescription = "Banned",
                        tint = Color(0xFFFF3D00),
                        modifier = Modifier.size(40.dp)
                    )
                }

                Text(
                    text = "ACCOUNT SUSPENDED",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Your account has been permanently suspended by TokVerify automated safety bot (@anti_abuse_bot).",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = Color.Black.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Strike History & Violations:",
                            color = Color(0xFFFF3D00),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• Strike 1/2: Prohibited content keywords used.\n• Strike 2/2: Repeated community violation.\n• Strike 3: Final automated ban enforcement.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onResetClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        text = "Reset Account & Play Fair",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

// --- Avatar Presets and Custom Avatar Rendering System ---
data class AvatarPreset(
    val id: String,
    val name: String,
    val colors: List<Color>,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

val avatarPresets = listOf(
    AvatarPreset("preset_neon_synth", "Neon Synth", listOf(Color(0xFF8E24AA), Color(0xFFFF007F)), Icons.Default.Bolt),
    AvatarPreset("preset_vapor_sunset", "Vapor Sunset", listOf(Color(0xFFFFB300), Color(0xFFE91E63)), Icons.Default.WbSunny),
    AvatarPreset("preset_cyber_matrix", "Cyber Matrix", listOf(Color(0xFF212121), Color(0xFF00E676)), Icons.Default.Code),
    AvatarPreset("preset_space_orbit", "Space Orbit", listOf(Color(0xFF3F51B5), Color(0xFF00E5FF)), Icons.Default.Explore),
    AvatarPreset("preset_holographic_gold", "Holographic Gold", listOf(Color(0xFFE65100), Color(0xFFFFD54F)), Icons.Default.Star),
    AvatarPreset("preset_cute_bot", "Cute Bot", listOf(Color(0xFF00695C), Color(0xFF80DEEA)), Icons.Default.Face),
    AvatarPreset("preset_royal_crown", "Royal Crown", listOf(Color(0xFF4A148C), Color(0xFF0D47A1)), Icons.Default.WorkspacePremium)
)

@Composable
fun UserAvatar(
    avatarUrl: String?,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    placeholderIconSize: androidx.compose.ui.unit.Dp = size * 0.5f
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (avatarUrl != null && (
            avatarUrl.startsWith("http://") || 
            avatarUrl.startsWith("https://") || 
            avatarUrl.startsWith("content://") || 
            avatarUrl.startsWith("file://")
        )) {
            coil.compose.AsyncImage(
                model = avatarUrl,
                contentDescription = "User Avatar",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = androidx.compose.ui.graphics.painter.ColorPainter(Color.DarkGray)
            )
        } else {
            val preset = avatarPresets.find { it.id == avatarUrl }
            if (preset != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(preset.colors)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = preset.icon,
                        contentDescription = preset.name,
                        tint = Color.White,
                        modifier = Modifier.size(placeholderIconSize)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF49454F), Color(0xFF4A4458)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "User Avatar",
                        tint = Color(0xFFD0BCFF),
                        modifier = Modifier.size(placeholderIconSize)
                    )
                }
            }
        }
    }
}

@Composable
fun TikTokVerifiedBadge(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 16.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF20D5EC)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Verified Badge",
            tint = Color.Black,
            modifier = Modifier.size(size * 0.75f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    userVerification: com.example.data.database.UserVerification?,
    onDismissRequest: () -> Unit,
    onSave: (fullName: String, username: String, bio: String, avatarUrl: String?) -> Unit,
    errorMessage: String?,
    isSaving: Boolean = false
) {
    var fullNameInput by remember { mutableStateOf(userVerification?.fullName ?: "Zero Follower Boss") }
    var usernameInput by remember { mutableStateOf(userVerification?.username ?: "me_zero_hero") }
    var bioInput by remember { mutableStateOf(userVerification?.bio ?: "Zero-follower legend in training. Get verified to unlock your potential!") }
    
    var avatarUrlInput by remember { mutableStateOf(userVerification?.avatarUrl ?: "preset_neon_synth") }
    var customUrlInput by remember { 
        mutableStateOf(
            if (userVerification?.avatarUrl?.startsWith("http") == true) userVerification.avatarUrl!! else ""
        ) 
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = Color(0xFF1C1B1F),
        title = {
            Text(
                text = "Edit Profile",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!errorMessage.isNullOrEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFFB4AB).copy(alpha = 0.2f))
                            .border(1.dp, Color(0xFFFFB4AB), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFFFDAD6),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Profile Picture Live Preview Circle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .border(2.dp, Color(0xFF20D5EC), CircleShape)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatar(
                                avatarUrl = avatarUrlInput,
                                size = 78.dp,
                                placeholderIconSize = 42.dp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Live Avatar Preview",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    }
                }

                // Select Avatar Preset
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Select Preset Theme",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        avatarPresets.forEach { preset ->
                            val isSelected = avatarUrlInput == preset.id
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) Color(0xFF20D5EC) else Color.White.copy(alpha = 0.2f),
                                        shape = CircleShape
                                    )
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(preset.colors))
                                    .clickable { 
                                        avatarUrlInput = preset.id 
                                        customUrlInput = ""
                                    }
                                    .testTag("preset_select_${preset.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = preset.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Choose from Photos/Files on PC/Device
                val launcher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri: android.net.Uri? ->
                    uri?.let {
                        avatarUrlInput = it.toString()
                        customUrlInput = ""
                    }
                }

                Button(
                    onClick = {
                        launcher.launch("image/*")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF20D5EC).copy(alpha = 0.15f),
                        contentColor = Color(0xFF20D5EC)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF20D5EC).copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_pick_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Photo,
                        contentDescription = "Upload from device",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose from PC Photos/Files", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                // Custom URL Image Field
                OutlinedTextField(
                    value = customUrlInput,
                    onValueChange = { 
                        customUrlInput = it
                        if (it.trim().startsWith("http")) {
                            avatarUrlInput = it.trim()
                        } else if (it.isEmpty() && !avatarUrlInput.startsWith("preset_")) {
                            avatarUrlInput = "preset_neon_synth"
                        }
                    },
                    label = { Text("Or Custom Image URL", color = Color.White.copy(alpha = 0.6f)) },
                    placeholder = { Text("https://example.com/pfp.jpg", color = Color.White.copy(alpha = 0.3f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFD0BCFF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedLabelColor = Color(0xFFD0BCFF),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_custom_avatar_input")
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF00E5FF).copy(alpha = 0.1f))
                        .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Info",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Name and handle can only be updated once every 2 hours.",
                            color = Color(0xFFE0F7FA),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp
                        )
                    }
                }

                OutlinedTextField(
                    value = fullNameInput,
                    onValueChange = { fullNameInput = it },
                    label = { Text("Display Name", color = Color.White.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFD0BCFF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedLabelColor = Color(0xFFD0BCFF),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_fullname_input")
                )

                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { usernameInput = it },
                    label = { Text("Username Handle", color = Color.White.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFD0BCFF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedLabelColor = Color(0xFFD0BCFF),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_username_input")
                )

                OutlinedTextField(
                    value = bioInput,
                    onValueChange = { bioInput = it },
                    label = { Text("Bio description", color = Color.White.copy(alpha = 0.6f)) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFD0BCFF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedLabelColor = Color(0xFFD0BCFF),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_bio_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullNameInput, usernameInput, bioInput, avatarUrlInput) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF20D5EC), contentColor = Color.Black),
                modifier = Modifier.testTag("edit_profile_save_button"),
                enabled = !isSaving
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                } else {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.testTag("edit_profile_cancel_button")
            ) {
                Text("Cancel", color = Color.White.copy(alpha = 0.6f))
            }
        }
    )
}

