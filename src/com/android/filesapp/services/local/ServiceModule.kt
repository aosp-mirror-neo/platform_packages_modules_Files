/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.services.local

import android.content.Context
import androidx.room3.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * A qualifier to ensure that a [CoroutineScope] tied to the lifecycle of the service is correctly
 * injected.
 */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ServiceCoroutineScope

/** A qualifier for injecting the in-memory Room database instance. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class InMemoryDb

@Module
@InstallIn(ServiceComponent::class)
abstract class ServiceModuleBindings {
    @Binds
    @ServiceScoped
    abstract fun bindObserverFactory(impl: DefaultObserverFactory): ObserverFactory

    @Binds
    @ServiceScoped
    abstract fun bindDataSourceProvider(impl: DefaultDataSourceProvider): DataSourceProvider
}

@Module
@InstallIn(ServiceComponent::class)
object ServiceModule {

    @Provides
    @ServiceScoped
    @ServiceCoroutineScope
    fun provideServiceCoroutineScope(): CoroutineScope {
        return CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    // TODO(b/540207282): Add on-disk Room database provider for session-bound queries.

    // In-Memory Database Provider
    @Provides
    @ServiceScoped
    @InMemoryDb
    fun provideInMemoryDatabase(@ApplicationContext context: Context): CacheDatabase {
        return Room.inMemoryDatabaseBuilder(context, CacheDatabase::class.java).build()
    }

    @Provides
    @ServiceScoped
    @InMemoryDb
    fun provideInMemoryDatabaseDao(@InMemoryDb db: CacheDatabase): CacheDatabaseDao {
        return db.cacheDatabaseDao()
    }
}
