package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetDao
import com.example.data.local.CategoryDao
import com.example.data.local.ExpenseDao
import com.example.data.local.RecurringExpenseDao
import com.example.data.local.SavingGoalDao
import com.example.data.local.UserSettingDao
import com.example.data.repository.ExpenseRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.data.local.AppSettingsManager
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext appContext: Context): AppDatabase {
        return Room.databaseBuilder(
            appContext,
            AppDatabase::class.java,
            "spendwise_database"
        )
            .addMigrations(AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7)
            .fallbackToDestructiveMigrationFrom(1, 2, 3)
            .build()
    }

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("spendwise_prefs") }
        )
    }

    @Provides
    @Singleton
    fun provideAppSettingsManager(dataStore: DataStore<Preferences>): AppSettingsManager {
        return AppSettingsManager(dataStore)
    }

    @Provides
    fun provideExpenseDao(database: AppDatabase): ExpenseDao = database.expenseDao()

    @Provides
    fun provideUserSettingDao(database: AppDatabase): UserSettingDao = database.userSettingDao()

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideCategoryBudgetDao(database: AppDatabase): CategoryBudgetDao = database.categoryBudgetDao()

    @Provides
    fun provideRecurringExpenseDao(database: AppDatabase): RecurringExpenseDao = database.recurringExpenseDao()

    @Provides
    fun provideSavingGoalDao(database: AppDatabase): SavingGoalDao = database.savingGoalDao()

    @Provides
    @Singleton
    fun provideExpenseRepository(
        expenseDao: ExpenseDao,
        userSettingDao: UserSettingDao,
        categoryDao: CategoryDao,
        categoryBudgetDao: CategoryBudgetDao,
        recurringExpenseDao: RecurringExpenseDao
    ): ExpenseRepository {
        return ExpenseRepository(
            expenseDao,
            userSettingDao,
            categoryDao,
            categoryBudgetDao,
            recurringExpenseDao
        )
    }
}
