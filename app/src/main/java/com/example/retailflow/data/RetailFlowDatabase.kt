package com.example.retailflow.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RetailerAccountEntity::class,
        BusinessProfileEntity::class,
        ProductEntity::class,
        CustomerEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        OrderEntity::class,
        OrderStatusHistoryEntity::class,
        NotificationLogEntity::class,
        KnowledgeEntity::class,
        ChannelEventEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RetailFlowDatabase : RoomDatabase() {
    abstract fun retailerDao(): RetailerDao
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun orderDao(): OrderDao
    abstract fun orderHistoryDao(): OrderHistoryDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun channelEventDao(): ChannelEventDao

    companion object {
        @Volatile
        private var INSTANCE: RetailFlowDatabase? = null

        fun getInstance(context: Context): RetailFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RetailFlowDatabase::class.java,
                    "retailflow.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
