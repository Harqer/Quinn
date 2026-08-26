package com.musically.studio.di


import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {



    @Provides
    @Singleton
    fun provideMusicRepository(apolloClient: com.apollographql.apollo.ApolloClient): com.musically.studio.domain.repository.MusicRepository {
        return com.musically.studio.data.repository.SupabaseMusicRepository(apolloClient)
    }

}
