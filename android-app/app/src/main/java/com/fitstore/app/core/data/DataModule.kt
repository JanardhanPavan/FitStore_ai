package com.fitstore.app.core.data

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Lives as long as the app, so a run or a delivery keeps going while you switch screens. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

/** The person's own devices. Tests replace these two. */
@Module
@InstallIn(SingletonComponent::class)
interface DeviceModule {
    @Binds fun wearables(impl: BluetoothWearableRepository): WearableRepository
    @Binds fun health(impl: HealthConnectRepository): HealthRepository
}

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {
    @Binds fun settings(impl: LocalSettingsRepository): SettingsRepository
    @Binds fun account(impl: SampleAccountRepository): AccountRepository
    @Binds fun body(impl: LocalBodyRepository): BodyRepository
    @Binds fun catalog(impl: SampleCatalogRepository): CatalogRepository
    @Binds fun cart(impl: SampleCartRepository): CartRepository
    @Binds fun orders(impl: SampleOrderRepository): OrderRepository
    @Binds fun workouts(impl: SampleWorkoutRepository): WorkoutRepository
    @Binds fun food(impl: SampleFoodRepository): FoodRepository
    @Binds fun runs(impl: SampleRunRepository): RunRepository

    companion object {
        @Provides
        @Singleton
        @AppScope
        fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}
