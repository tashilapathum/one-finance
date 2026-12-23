package com.tantalum.onefinance.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        AccountEntity::class, CategoryEntity::class, TransactionEntity::class, AccountEventEntity::class,
        BillEntity::class, LoanEntity::class, CartItemEntity::class, InvestmentEntity::class,
        InvestmentEventEntity::class, QuickItemEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountEventDao(): AccountEventDao
    abstract fun billDao(): BillDao
    abstract fun loanDao(): LoanDao
    abstract fun cartDao(): CartDao
    abstract fun investmentDao(): InvestmentDao
    abstract fun quickItemDao(): QuickItemDao

    companion object {
        const val NAME = "one_finance.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                // Schema changes after 2.0 ship must add a Migration here; never destructive.
                .build()
    }
}
