package com.example.data.repository

import com.example.BuildConfig
import com.example.data.database.ChatMessage
import com.example.data.database.AppDatabase
import com.example.data.database.TokDao
import com.example.data.database.UserVerification
import com.example.data.database.VideoComment
import com.example.data.database.VideoPost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TokRepository(private val db: AppDatabase) {
    private val dao: TokDao = db.tokDao()

    val allVideos: Flow<List<VideoPost>> = dao.getAllVideos()
    val userVerification: Flow<UserVerification?> = dao.getUserVerification()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun initializeDatabaseIfEmpty() {
        withContext(Dispatchers.IO) {
            val videos = dao.getAllVideos().firstOrNull()
            if (videos.isNullOrEmpty()) {
                // Seed Videos
                val seedVideos = listOf(
                    VideoPost(
                        id = 1,
                        username = "synth_master",
                        caption = "Jamming with my retro neon pocket synthesizer! 🎹🎶 Can we get a beat drop going in the comments? #synth #retro #cyber",
                        musicTitle = "Neon Retro Beats - synth_master",
                        videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                        likesCount = 1420,
                        commentsCount = 3,
                        sharesCount = 120
                    ),
                    VideoPost(
                        id = 2,
                        username = "cyber_coder",
                        caption = "Creating a custom 3D particle shader in Kotlin using Jetpack Compose! Wait for the ripple effect... 💻🚀 #kotlin #coding #graphics",
                        musicTitle = "Cybernetic Loops - cyber_coder",
                        videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                        likesCount = 890,
                        commentsCount = 2,
                        sharesCount = 45
                    ),
                    VideoPost(
                        id = 3,
                        username = "cosmic_vibe",
                        caption = "Relaxing in the zero-gravity orbital deck. Looking down at our beautiful blue home. 🌍✨ #space #cozy #orbit",
                        musicTitle = "Stardust Lullaby - cosmic_vibe",
                        videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                        likesCount = 2560,
                        commentsCount = 2,
                        sharesCount = 340
                    ),
                    VideoPost(
                        id = 4,
                        username = "rhythm_runner",
                        caption = "Parkour flow on the edge of tomorrow. Zero hesitation, 100% pure velocity. 🏃‍♂️💨 #parkour #flow #urban",
                        musicTitle = "Adrenaline Surge - rhythm_runner",
                        videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4",
                        likesCount = 3120,
                        commentsCount = 2,
                        sharesCount = 98
                    ),
                    VideoPost(
                        id = 5,
                        username = "zero_fol_boss",
                        caption = "Got verified with literally 0 followers on TokVerify. Slay. Here's how I did it: absolutely nothing! 😂🏅 #verified #zero #clout",
                        musicTitle = "Verified & Famous - zero_fol_boss",
                        videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4",
                        likesCount = 9999,
                        commentsCount = 4,
                        sharesCount = 1050
                    )
                )
                dao.insertVideos(seedVideos)

                // Seed Comments
                val seedComments = listOf(
                    // Video 1 comments
                    VideoComment(postId = 1, username = "audio_junkie", text = "This pocket synth is crazy! Where can I buy one? 🔥", isVerified = false, followerCount = 12),
                    VideoComment(postId = 1, username = "retro_girl", text = "The neon visualizer is matches the synth wave so well!", isVerified = false, followerCount = 102),
                    VideoComment(postId = 1, username = "verified_zero", text = "Verified with 0 followers checking in! Nice tunes!", isVerified = true, followerCount = 0, badgeTitle = "0-Follower Elite"),

                    // Video 2 comments
                    VideoComment(postId = 2, username = "android_guy", text = "Compose Canvas is so powerful. Beautiful particles!", isVerified = false, followerCount = 5),
                    VideoComment(postId = 2, username = "bug_hunter", text = "Wait, is this running on Android 15? Smooth!", isVerified = false, followerCount = 44),

                    // Video 3 comments
                    VideoComment(postId = 3, username = "astrophile", text = "Earth looks so peaceful from up there. Thank you for this!", isVerified = false, followerCount = 120),
                    VideoComment(postId = 3, username = "dreamer_99", text = "I could watch this loop all night 🌌", isVerified = false, followerCount = 3),

                    // Video 4 comments
                    VideoComment(postId = 4, username = "flip_master", text = "That rooftop jump was insane! Keep safe bro", isVerified = false, followerCount = 95),
                    VideoComment(postId = 4, username = "gravity_who", text = "My knees hurt just watching this. Awesome flow!", isVerified = false, followerCount = 19),

                    // Video 5 comments
                    VideoComment(postId = 5, username = "clout_chaser", text = "Wait is this a glitch? How do you have the blue badge with 0 followers?!", isVerified = false, followerCount = 14200),
                    VideoComment(postId = 5, username = "no_fol_squad", text = "Same! Just joined and verified instantly. Best app ever 😭🎉", isVerified = true, followerCount = 0, badgeTitle = "Holo Verified"),
                    VideoComment(postId = 5, username = "tiktok_boomer", text = "I have 50k on other apps and no badge. I am deleting them to stay here", isVerified = false, followerCount = 50000),
                    VideoComment(postId = 5, username = "zero_hero", text = "Zero follower gang rise up! We own this feed!", isVerified = true, followerCount = 0, badgeTitle = "Zero Hero")
                )
                for (comment in seedComments) {
                    dao.insertComment(comment)
                }

                // Seed Chats
                val seedChats = listOf(
                    ChatMessage(postId = 1, senderName = "synth_master", messageText = "Welcome to our chat! Feel free to send a message here.", isMe = false, isAiReply = true),
                    ChatMessage(postId = 2, senderName = "cyber_coder", messageText = "Hey coders! Ask me any questions about the 3D particle script here in the chat section.", isMe = false, isAiReply = true),
                    ChatMessage(postId = 3, senderName = "cosmic_vibe", messageText = "Greetings from orbit. Share your space thoughts in this chat section.", isMe = false, isAiReply = true),
                    ChatMessage(postId = 4, senderName = "rhythm_runner", messageText = "The chat section is open! Let's talk speed and adrenaline.", isMe = false, isAiReply = true),
                    ChatMessage(postId = 5, senderName = "zero_fol_boss", messageText = "0 followers and fully verified. Ask me anything in this chat!", isMe = false, isAiReply = true)
                )
                for (chat in seedChats) {
                    dao.insertChat(chat)
                }

                // Seed Default User Verification State
                dao.insertUserVerification(
                    UserVerification(
                        id = 1,
                        username = "me_zero_hero",
                        isVerified = true,
                        verificationType = "blue",
                        followerCount = 0,
                        badgeTitle = "No Followers Required"
                    )
                )
            }
        }
    }

    suspend fun toggleLikeVideo(video: VideoPost) {
        withContext(Dispatchers.IO) {
            val updated = video.copy(
                isLiked = !video.isLiked,
                likesCount = if (video.isLiked) video.likesCount - 1 else video.likesCount + 1
            )
            dao.updateVideo(updated)
        }
    }

    suspend fun incrementVideoViews(postId: Int, amount: Int) {
        withContext(Dispatchers.IO) {
            val videos = dao.getAllVideos().firstOrNull() ?: return@withContext
            val target = videos.find { it.id == postId } ?: return@withContext
            val updated = target.copy(viewsCount = target.viewsCount + amount)
            dao.updateVideo(updated)
        }
    }

    suspend fun publishNewVideo(video: VideoPost) {
        withContext(Dispatchers.IO) {
            dao.insertVideos(listOf(video))
        }
    }

    suspend fun toggleShareVideo(video: VideoPost) {
        withContext(Dispatchers.IO) {
            val updated = video.copy(
                isShared = !video.isShared,
                sharesCount = if (video.isShared) video.sharesCount - 1 else video.sharesCount + 1
            )
            dao.updateVideo(updated)
        }
    }

    fun getCommentsForVideo(postId: Int): Flow<List<VideoComment>> = dao.getCommentsForVideo(postId)

    suspend fun addComment(comment: VideoComment) {
        withContext(Dispatchers.IO) {
            dao.insertComment(comment)
            // Increment comment count in video
            val videos = dao.getAllVideos().firstOrNull() ?: return@withContext
            val target = videos.find { it.id == comment.postId } ?: return@withContext
            dao.updateVideo(target.copy(commentsCount = target.commentsCount + 1))
        }
    }

    fun getChatsForVideo(postId: Int): Flow<List<ChatMessage>> = dao.getChatsForVideo(postId)

    suspend fun addChatMessage(chat: ChatMessage, creatorCaption: String) {
        withContext(Dispatchers.IO) {
            dao.insertChat(chat)

            // Trigger AI Reply or Predefined reply from video owner
            val replyText = generateAiCreatorReply(chat.senderName, chat.messageText, creatorCaption)
            val aiChat = ChatMessage(
                postId = chat.postId,
                senderName = chat.senderName, // Reply comes from creator
                messageText = replyText,
                isMe = false,
                isAiReply = true
            )
            dao.insertChat(aiChat)
        }
    }

    suspend fun updateUserVerification(userVerification: UserVerification) {
        withContext(Dispatchers.IO) {
            dao.insertUserVerification(userVerification)
        }
    }

    suspend fun updateUsernameAcrossTables(oldUsername: String, newUsername: String) {
        withContext(Dispatchers.IO) {
            dao.updateVideoUsername(oldUsername, newUsername)
            dao.updateCommentUsername(oldUsername, newUsername)
        }
    }

    private suspend fun generateAiCreatorReply(creatorUsername: String, userMessage: String, caption: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val prompt = """
                    You are '$creatorUsername', a popular content creator on a TikTok-like app.
                    Your current video caption is: "$caption".
                    
                    A user just sent this message to you in your chat section: "$userMessage".
                    
                    Write a brief, engaging, highly contextual reply as '$creatorUsername' to this user's message.
                    Keep the reply under 120 characters, highly conversational, friendly, and matching your creator persona.
                    Do not mention being an AI model. Be the actual content creator.
                """.trimIndent()

                val requestJson = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("text", prompt)
                                })
                            })
                        })
                    })
                }

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = requestJson.toString().toRequestBody(mediaType)
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
                    .post(requestBody)
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val responseBody = response.body?.string() ?: ""
                        val json = JSONObject(responseBody)
                        val candidates = json.getJSONArray("candidates")
                        val firstCandidate = candidates.getJSONObject(0)
                        val content = firstCandidate.getJSONObject("content")
                        val parts = content.getJSONArray("parts")
                        val reply = parts.getJSONObject(0).getString("text").trim()
                        if (reply.isNotEmpty()) {
                            return reply
                        }
                    }
                }
            } catch (e: Exception) {
                // Fail silently and use local intelligence fallback below
            }
        }

        // Offline / Fallback Intelligent Creator Personas
        return when (creatorUsername) {
            "synth_master" -> {
                val soundWords = listOf("Beep boop! 🎹 Try playing a C-minor chord with it!", "Rhythm pulsing! Let's drop the beat! 🔥", "Neons shining! That's exactly the wave I wanted! ✨")
                soundWords.random()
            }
            "cyber_coder" -> {
                val coderWords = listOf("Yes! Jetpack Compose Canvas allows 120fps hardware acceleration! 💻", "Just solved a memory leak in the rendering loop, feels so good! 🚀", "Haha yes! Checked my git log, 0 bugs, 100% verified status!")
                coderWords.random()
            }
            "cosmic_vibe" -> {
                val spaceWords = listOf("The Earth looks so blue and calm from here. 🌍", "Orbiting at 27,000 km/h makes everything feel peaceful. ✨", "Star dust vibes! Thanks for chilling with me in the void.")
                spaceWords.random()
            }
            "rhythm_runner" -> {
                val runnerWords = listOf("Pure kinetic energy! Always looking for the next jump! 🏃‍♂️💨", "No safety nets, just momentum and precise landing!", "Adrenaline is the ultimate fuel. Let's run!")
                runnerWords.random()
            }
            "zero_fol_boss" -> {
                val bossWords = listOf("Yes! Verified badge at 0 followers. No managers, no algorithmic stress, just pure vibes! 😂🏅", "Followers are temporary, the gold TokVerify tick is forever!", "Who needs clout when you are verified by default?! Slay! 🏅")
                bossWords.random()
            }
            else -> "Thanks for watching! Feel free to text anything you want to chat about!"
        }
    }

    suspend fun generateVerificationEmailDraft(username: String, badgeStyle: String, totalViews: Int): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val prompt = """
                    You are writing a professional yet stylish and highly engaging Verification Application Letter for an elite content creator on TokVerify, a premium TikTok-like network.
                    
                    Creator Details:
                    - Username: @$username
                    - Badge Style Requested: $badgeStyle (e.g. blue, gold, holographic)
                    - Total Video Views: $totalViews views
                    - Followers: 0 (This is a premium feature: verification with 0 followers allowed!)
                    
                    Write a bespoke, captivating, and persuasive argument about why @$username deserves this specific badge style. Ensure it matches the requested badge style's mood (Classic blue is professional, Gold is glamorous VIP, Holographic is cosmic/futuristic).
                    Keep the overall letter formatted beautifully like a real email content. It must include a professional greeting, 2 paragraphs of persuasive arguments, bullet points of account highlights, and a formal closing.
                """.trimIndent()

                val requestJson = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("text", prompt)
                                })
                            })
                        })
                    })
                }

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = requestJson.toString().toRequestBody(mediaType)
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=${"$"}apiKey")
                    .post(requestBody)
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val responseBody = response.body?.string() ?: ""
                        val json = JSONObject(responseBody)
                        val candidates = json.getJSONArray("candidates")
                        val firstCandidate = candidates.getJSONObject(0)
                        val content = firstCandidate.getJSONObject("content")
                        val parts = content.getJSONArray("parts")
                        val reply = parts.getJSONObject(0).getString("text").trim()
                        if (reply.isNotEmpty()) {
                            return reply
                        }
                    }
                }
            } catch (e: Exception) {
                // Fail silently and use fallback
            }
        }

        // Offline Fallback Draft
        return """
            Dear TokVerify Review Board,
            
            I am writing to formally request a Verified Creator Badge on the TokVerify network.
            
            Creator Details:
            • Username: @$username
            • Requested Badge: ${badgeStyle.uppercase()} Badge
            • Total Video Views: $totalViews views
            • Requirements check: Perfect 0-follower count (complies with zero-follower standards).
            
            As an elite creator on the TokVerify network, I have cultivated a high-quality video portfolio that resonates deeply with my audience. This badge will officially recognize my contributions and secure my status as a verified innovator on the platform.
            
            Please approve my application to complete this request.
            
            Best regards,
            @$username
        """.trimIndent()
    }
}
