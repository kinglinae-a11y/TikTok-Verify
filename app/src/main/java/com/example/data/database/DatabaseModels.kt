package com.example.data.database

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "video_posts")
data class VideoPost(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val username: String,
    val caption: String,
    val musicTitle: String,
    val videoUrl: String,
    val likesCount: Int,
    val commentsCount: Int,
    val sharesCount: Int,
    val isLiked: Boolean = false,
    val isShared: Boolean = false,
    val viewsCount: Int = 1200,
    val soundtrack: String = "Original Sound - me",
    val videoFilter: String = "Normal",
    val beautyLevel: Int = 0,
    val speedMultiplier: String = "1.0x",
    val allowDuet: Boolean = true,
    val allowStitch: Boolean = true
)

@Entity(tableName = "comments")
data class VideoComment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val postId: Int,
    val username: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isVerified: Boolean = false,
    val followerCount: Int = 0,
    val badgeTitle: String = "0-Follower Legend"
)

@Entity(tableName = "chats")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val postId: Int,
    val senderName: String,
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isMe: Boolean = false,
    val isAiReply: Boolean = false
)

@Entity(tableName = "user_verification")
data class UserVerification(
    @PrimaryKey val id: Int = 1,
    val username: String = "me_zero_hero",
    val isVerified: Boolean = true,
    val verificationType: String = "blue", // none, blue, gold, holographic, roblox
    val followerCount: Int = 0,
    val badgeTitle: String = "No Followers Required",
    val robloxUsername: String? = null,
    val isRobloxConnected: Boolean = false,
    val email: String? = "kinglinae@gmail.com",
    val withdrawnAmount: Double = 0.0,
    val additionalFunds: Double = 0.0,
    val fullName: String = "Zero Follower Boss",
    val bio: String = "Zero-follower legend in training. Get verified to unlock your potential!",
    val lastNameChangeTime: Long = 0L,
    val avatarUrl: String? = "preset_neon_synth"
)

@Dao
interface TokDao {
    @Query("SELECT * FROM video_posts")
    fun getAllVideos(): Flow<List<VideoPost>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoPost>)

    @Update
    suspend fun updateVideo(video: VideoPost)

    @Query("SELECT * FROM comments WHERE postId = :postId ORDER BY timestamp ASC")
    fun getCommentsForVideo(postId: Int): Flow<List<VideoComment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: VideoComment)

    @Query("SELECT * FROM chats WHERE postId = :postId ORDER BY timestamp ASC")
    fun getChatsForVideo(postId: Int): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChat(chat: ChatMessage)

    @Query("SELECT * FROM user_verification WHERE id = 1")
    fun getUserVerification(): Flow<UserVerification?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserVerification(userVerification: UserVerification)

    @Query("UPDATE video_posts SET username = :newUsername WHERE username = :oldUsername")
    suspend fun updateVideoUsername(oldUsername: String, newUsername: String)

    @Query("UPDATE comments SET username = :newUsername WHERE username = :oldUsername")
    suspend fun updateCommentUsername(oldUsername: String, newUsername: String)
}

@Database(
    entities = [VideoPost::class, VideoComment::class, ChatMessage::class, UserVerification::class],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tokDao(): TokDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tokverify_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
