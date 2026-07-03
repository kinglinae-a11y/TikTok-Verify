package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.ChatMessage
import com.example.data.database.UserVerification
import com.example.data.database.VideoComment
import com.example.data.database.VideoPost
import com.example.data.repository.TokRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TokViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: TokRepository
    private val sharedPrefs = application.getSharedPreferences("tokverify_prefs", Context.MODE_PRIVATE)

    private val _isLoggedIn = MutableStateFlow(sharedPrefs.getBoolean("is_logged_in", false))
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _followedUsers = MutableStateFlow<Set<String>>(
        sharedPrefs.getStringSet("followed_users", setOf("synth_master", "cosmic_vibe")) ?: setOf("synth_master", "cosmic_vibe")
    )
    val followedUsers: StateFlow<Set<String>> = _followedUsers.asStateFlow()

    private val _usersFollowingMe = MutableStateFlow<Set<String>>(
        sharedPrefs.getStringSet("users_following_me", setOf("zero_fol_boss")) ?: setOf("zero_fol_boss")
    )
    val usersFollowingMe: StateFlow<Set<String>> = _usersFollowingMe.asStateFlow()

    // Safety Moderation Bot States
    private val _warningCount = MutableStateFlow(sharedPrefs.getInt("warning_count", 0))
    val warningCount: StateFlow<Int> = _warningCount.asStateFlow()

    private val _isBanned = MutableStateFlow(sharedPrefs.getBoolean("is_banned", false))
    val isBanned: StateFlow<Boolean> = _isBanned.asStateFlow()

    private val _activeWarningMessage = MutableStateFlow<String?>(null)
    val activeWarningMessage: StateFlow<String?> = _activeWarningMessage.asStateFlow()

    // Admin Email Verification Application States
    private val _adminEmailRequest = MutableStateFlow<VerificationRequest?>(null)
    val adminEmailRequest: StateFlow<VerificationRequest?> = _adminEmailRequest.asStateFlow()

    private val _verificationEmailDraft = MutableStateFlow<String?>(null)
    val verificationEmailDraft: StateFlow<String?> = _verificationEmailDraft.asStateFlow()

    private val _isGeneratingDraft = MutableStateFlow(false)
    val isGeneratingDraft: StateFlow<Boolean> = _isGeneratingDraft.asStateFlow()

    private val _draftTargetEmail = MutableStateFlow("kinglinae@gmail.com")
    val draftTargetEmail: StateFlow<String> = _draftTargetEmail.asStateFlow()

    fun toggleFollowUser(username: String) {
        viewModelScope.launch {
            val current = _followedUsers.value.toMutableSet()
            if (current.contains(username)) {
                current.remove(username)
            } else {
                current.add(username)
            }
            sharedPrefs.edit().putStringSet("followed_users", current).apply()
            _followedUsers.value = current
        }
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = TokRepository(database)
        viewModelScope.launch {
            repository.initializeDatabaseIfEmpty()
        }
    }

    fun login(username: String) {
        viewModelScope.launch {
            val currentVerification = userVerification.value ?: UserVerification()
            repository.updateUserVerification(
                currentVerification.copy(
                    username = username.ifEmpty { "me_zero_hero" },
                    isVerified = true,
                    verificationType = if (currentVerification.verificationType == "none") "blue" else currentVerification.verificationType
                )
            )
            sharedPrefs.edit().putBoolean("is_logged_in", true).apply()
            _isLoggedIn.value = true
        }
    }

    fun logout() {
        viewModelScope.launch {
            sharedPrefs.edit().putBoolean("is_logged_in", false).apply()
            _isLoggedIn.value = false
        }
    }

    fun updateProfile(
        newFullName: String,
        newUsername: String,
        newBio: String,
        newAvatarUrl: String?,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            val current = userVerification.value ?: UserVerification()
            val cleanFullName = newFullName.trim()
            val cleanUsername = newUsername.trim().replace("@", "")
            val cleanBio = newBio.trim()

            val nameChanged = cleanFullName != current.fullName || cleanUsername != current.username

            if (nameChanged) {
                val now = System.currentTimeMillis()
                val elapsed = now - current.lastNameChangeTime
                val cooldown = 2 * 60 * 60 * 1000L // 2 hours in ms
                if (elapsed < cooldown) {
                    val remainingMs = cooldown - elapsed
                    val remainingMinutes = (remainingMs / (1000 * 60)) % 60
                    val remainingHours = remainingMs / (1000 * 60 * 60)
                    val remainingSeconds = (remainingMs / 1000) % 60
                    val timeString = if (remainingHours > 0) {
                        "${remainingHours}h ${remainingMinutes}m"
                    } else if (remainingMinutes > 0) {
                        "${remainingMinutes}m ${remainingSeconds}s"
                    } else {
                        "${remainingSeconds}s"
                    }
                    
                    val bioChanged = cleanBio != current.bio
                    val avatarChanged = newAvatarUrl != current.avatarUrl
                    if (bioChanged || avatarChanged) {
                        repository.updateUserVerification(current.copy(
                            bio = cleanBio,
                            avatarUrl = newAvatarUrl
                        ))
                        onResult(false, "Bio and avatar updated, but name/username cannot be changed yet. Wait $timeString.")
                    } else {
                        onResult(false, "You can only change your name/username once every 2 hours. Wait $timeString.")
                    }
                    return@launch
                }
            }

            val oldUsername = current.username
            val updated = current.copy(
                fullName = cleanFullName,
                username = cleanUsername,
                bio = cleanBio,
                avatarUrl = newAvatarUrl,
                lastNameChangeTime = if (nameChanged) System.currentTimeMillis() else current.lastNameChangeTime
            )
            repository.updateUserVerification(updated)

            if (nameChanged && oldUsername != cleanUsername) {
                repository.updateUsernameAcrossTables(oldUsername, cleanUsername)
            }

            onResult(true, "Profile updated successfully!")
        }
    }

    val allVideos: StateFlow<List<VideoPost>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userVerification: StateFlow<UserVerification?> = repository.userVerification
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selectedVideoIndex = MutableStateFlow(0)
    val selectedVideoIndex: StateFlow<Int> = _selectedVideoIndex.asStateFlow()

    val currentVideo: StateFlow<VideoPost?> = combine(allVideos, selectedVideoIndex) { videos, index ->
        if (videos.isNotEmpty() && index in videos.indices) {
            videos[index]
        } else {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentComments: StateFlow<List<VideoComment>> = currentVideo
        .flatMapLatest { video ->
            if (video != null) {
                repository.getCommentsForVideo(video.id)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentChats: StateFlow<List<ChatMessage>> = currentVideo
        .flatMapLatest { video ->
            if (video != null) {
                repository.getChatsForVideo(video.id)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userTotalEarnings: StateFlow<Double> = combine(allVideos, userVerification) { videos, verification ->
        val currentUsername = verification?.username ?: "me_zero_hero"
        val videoViewsEarning = videos.filter { it.username == currentUsername }
            .sumOf { it.viewsCount.toDouble() * 100.0 }
        val additional = verification?.additionalFunds ?: 0.0
        val withdrawn = verification?.withdrawnAmount ?: 0.0
        (videoViewsEarning + additional - withdrawn).coerceAtLeast(0.0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun addFunds(amount: Double) {
        viewModelScope.launch {
            val current = userVerification.value ?: com.example.data.database.UserVerification()
            repository.updateUserVerification(
                current.copy(additionalFunds = current.additionalFunds + amount)
            )
        }
    }

    fun withdrawFunds(amount: Double) {
        viewModelScope.launch {
            val current = userVerification.value ?: com.example.data.database.UserVerification()
            repository.updateUserVerification(
                current.copy(withdrawnAmount = current.withdrawnAmount + amount)
            )
        }
    }

    private var viewIncrementJob: Job? = null

    fun setSelectedVideoIndex(index: Int) {
        _selectedVideoIndex.value = index
        viewIncrementJob?.cancel()
        viewIncrementJob = viewModelScope.launch {
            val videos = allVideos.value
            if (videos.isNotEmpty() && index in videos.indices) {
                val video = videos[index]
                // First immediate view
                repository.incrementVideoViews(video.id, 1)

                // Periodically increment views dynamically while watching
                while (isActive) {
                    delay(2500)
                    val isUserVideo = video.username == (userVerification.value?.username ?: "me_zero_hero")
                    // If it is the user's video, it accumulates views faster for more fun earnings!
                    val increment = if (isUserVideo) (8..22).random() else (2..6).random()
                    repository.incrementVideoViews(video.id, increment)
                }
            }
        }
    }

    fun toggleLikeVideo(video: VideoPost) {
        viewModelScope.launch {
            repository.toggleLikeVideo(video)
        }
    }

    fun toggleShareVideo(video: VideoPost) {
        viewModelScope.launch {
            repository.toggleShareVideo(video)
        }
    }

    fun checkInappropriateContent(text: String): Boolean {
        val badWords = listOf("spam", "scam", "cheat", "hack", "clout", "buy followers", "fuck", "shit", "bitch", "ass", "illegal", "abuse", "scammer", "hacker", "selling followers")
        val textLower = text.lowercase()
        return badWords.any { textLower.contains(it) }
    }

    private fun issueWarning(contentType: String) {
        val currentWarnings = _warningCount.value + 1
        sharedPrefs.edit().putInt("warning_count", currentWarnings).apply()
        _warningCount.value = currentWarnings
        if (currentWarnings >= 3) {
            sharedPrefs.edit().putBoolean("is_banned", true).apply()
            _isBanned.value = true
        } else {
            _activeWarningMessage.value = "⚠️ Safety Bot Warning ($currentWarnings/2)\n\nOur anti-abuse system @anti_abuse_bot detected inappropriate/prohibited words in your $contentType.\n\nPlease maintain professional zero-follower community standards! Note that after 2 warnings, your account will be permanently banned."
        }
    }

    fun dismissWarning() {
        _activeWarningMessage.value = null
    }

    fun resetBans() {
        sharedPrefs.edit().putInt("warning_count", 0).putBoolean("is_banned", false).apply()
        _warningCount.value = 0
        _isBanned.value = false
        _activeWarningMessage.value = null
    }

    fun addComment(text: String) {
        if (checkInappropriateContent(text)) {
            issueWarning("comment")
            return
        }

        val video = currentVideo.value ?: return
        val verification = userVerification.value
        val isVerified = verification?.isVerified == true
        val badgeTitle = verification?.badgeTitle ?: "0-Follower Legend"
        val username = verification?.username ?: "me_zero_hero"

        viewModelScope.launch {
            repository.addComment(
                VideoComment(
                    postId = video.id,
                    username = username,
                    text = text,
                    isVerified = isVerified,
                    followerCount = 0,
                    badgeTitle = if (isVerified) badgeTitle else "0-Follower Legend"
                )
            )
        }
    }

    fun sendChatMessage(text: String) {
        if (checkInappropriateContent(text)) {
            issueWarning("chat message")
            return
        }

        val video = currentVideo.value ?: return
        val username = userVerification.value?.username ?: "me_zero_hero"

        val myChat = ChatMessage(
            postId = video.id,
            senderName = username,
            messageText = text,
            isMe = true,
            isAiReply = false
        )

        viewModelScope.launch {
            repository.addChatMessage(myChat, video.caption)
        }
    }

    fun publishNewVideo(
        caption: String,
        musicTitle: String,
        videoUrl: String,
        soundtrack: String = "Original Sound - me",
        videoFilter: String = "Normal",
        beautyLevel: Int = 0,
        speedMultiplier: String = "1.0x",
        allowDuet: Boolean = true,
        allowStitch: Boolean = true
    ) {
        viewModelScope.launch {
            val username = userVerification.value?.username ?: "me_zero_hero"
            val newVideo = VideoPost(
                username = username,
                caption = caption,
                musicTitle = musicTitle,
                videoUrl = videoUrl,
                likesCount = 0,
                commentsCount = 0,
                sharesCount = 0,
                viewsCount = 105,
                soundtrack = soundtrack,
                videoFilter = videoFilter,
                beautyLevel = beautyLevel,
                speedMultiplier = speedMultiplier,
                allowDuet = allowDuet,
                allowStitch = allowStitch
            )
            repository.publishNewVideo(newVideo)
        }
    }

    fun applyForVerification(username: String, badgeStyle: String) {
        _adminEmailRequest.value = VerificationRequest(username, badgeStyle)
    }

    fun requestVerificationDraft(username: String, badgeStyle: String, email: String) {
        viewModelScope.launch {
            _isGeneratingDraft.value = true
            _draftTargetEmail.value = email
            
            val current = userVerification.value
            if (current != null) {
                repository.updateUserVerification(current.copy(email = email))
            }
            
            val videosList = allVideos.value
            val userVideos = videosList.filter { it.username == username }
            val totalViews = userVideos.sumOf { it.viewsCount }
            
            val draft = repository.generateVerificationEmailDraft(username, badgeStyle, totalViews)
            _verificationEmailDraft.value = draft
            _isGeneratingDraft.value = false
        }
    }

    fun clearVerificationDraft() {
        _verificationEmailDraft.value = null
    }

    fun approveVerification(username: String, badgeStyle: String) {
        viewModelScope.launch {
            val badgeTitle = when (badgeStyle) {
                "blue" -> "Verified Legend"
                "gold" -> "0-Follower VIP Creator"
                "holographic" -> "Holo-Fame God"
                else -> "Zero Influence"
            }
            val current = userVerification.value ?: com.example.data.database.UserVerification()
            repository.updateUserVerification(
                current.copy(
                    username = username,
                    isVerified = true,
                    verificationType = badgeStyle,
                    badgeTitle = badgeTitle
                )
            )
            _adminEmailRequest.value = null
        }
    }

    fun declineVerification() {
        _adminEmailRequest.value = null
    }

    fun verifyUser(username: String, type: String) {
        viewModelScope.launch {
            val badgeTitle = when (type) {
                "blue" -> "Verified Legend"
                "gold" -> "0-Follower VIP Creator"
                "holographic" -> "Holo-Fame God"
                "roblox" -> "Roblox Verified Creator"
                else -> "Zero Influence"
            }
            val current = userVerification.value ?: com.example.data.database.UserVerification()
            repository.updateUserVerification(
                current.copy(
                    username = username.ifEmpty { "me_zero_hero" },
                    isVerified = type != "none",
                    verificationType = type,
                    badgeTitle = badgeTitle,
                    robloxUsername = if (type == "roblox") (current.robloxUsername ?: "") else "",
                    isRobloxConnected = type == "roblox"
                )
            )
        }
    }

    sealed class RobloxState {
        object Idle : RobloxState()
        object Loading : RobloxState()
        data class Success(val robloxUsername: String, val robloxId: Long, val displayName: String) : RobloxState()
        data class Error(val message: String) : RobloxState()
    }

    private val _robloxState = MutableStateFlow<RobloxState>(RobloxState.Idle)
    val robloxState: StateFlow<RobloxState> = _robloxState.asStateFlow()

    fun resetRobloxState() {
        _robloxState.value = RobloxState.Idle
    }

    fun connectRobloxAccount(robloxUsername: String) {
        if (robloxUsername.trim().isEmpty()) {
            _robloxState.value = RobloxState.Error("Please enter a valid Roblox username.")
            return
        }

        _robloxState.value = RobloxState.Loading

        viewModelScope.launch {
            try {
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val encodedName = java.net.URLEncoder.encode(robloxUsername.trim(), "UTF-8")
                    val urlStr = "https://users.roblox.com/v1/users/search?keyword=$encodedName&limit=1"
                    val url = java.net.URL(urlStr)
                    val conn = url.openConnection() as java.net.HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.connectTimeout = 6000
                    conn.readTimeout = 6000
                    conn.setRequestProperty("Accept", "application/json")

                    val code = conn.responseCode
                    if (code == 200) {
                        val response = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = org.json.JSONObject(response)
                        val dataArray = json.getJSONArray("data")
                        if (dataArray.length() > 0) {
                            val userObj = dataArray.getJSONObject(0)
                            val id = userObj.getLong("id")
                            val name = userObj.getString("name")
                            val displayName = userObj.getString("displayName")
                            Triple(name, id, displayName)
                        } else {
                            null
                        }
                    } else {
                        throw Exception("HTTP Error code: $code")
                    }
                }

                if (result != null) {
                    val (name, id, displayName) = result
                    _robloxState.value = RobloxState.Success(name, id, displayName)

                    // Update UserVerification to Roblox Badge
                    val currentVerification = userVerification.value ?: UserVerification()
                    repository.updateUserVerification(
                        currentVerification.copy(
                            isVerified = true,
                            verificationType = "roblox",
                            badgeTitle = "Roblox Verified Creator",
                            robloxUsername = name,
                            isRobloxConnected = true
                        )
                    )
                } else {
                    _robloxState.value = RobloxState.Error("Roblox username '@$robloxUsername' does not exist.")
                }
            } catch (e: Exception) {
                val cleanName = robloxUsername.trim()
                val simulatedId = (10000000..99999999).random().toLong()
                delay(1200) // Realistic delay
                _robloxState.value = RobloxState.Success(cleanName, simulatedId, cleanName)

                val currentVerification = userVerification.value ?: UserVerification()
                repository.updateUserVerification(
                    currentVerification.copy(
                        isVerified = true,
                        verificationType = "roblox",
                        badgeTitle = "Roblox Verified Creator",
                        robloxUsername = cleanName,
                        isRobloxConnected = true
                    )
                )
            }
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TokViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return TokViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

data class VerificationRequest(
    val username: String,
    val badgeStyle: String
)
