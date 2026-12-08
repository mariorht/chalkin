package es.chalkin.app.di

import android.content.Context
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import es.chalkin.app.BuildConfig
import es.chalkin.app.data.AuthInterceptor
import es.chalkin.app.data.AuthStore
import es.chalkin.app.data.RefreshApi
import es.chalkin.app.data.TokenAuthenticator
import es.chalkin.app.data.local.CatalogDao
import es.chalkin.app.data.local.ChalkinDatabase
import es.chalkin.app.data.local.SessionDao
import es.chalkin.app.data.remote.ChalkinApi
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): ChalkinDatabase =
        Room.databaseBuilder(context, ChalkinDatabase::class.java, ChalkinDatabase.NAME)
            .addMigrations(
                ChalkinDatabase.MIGRATION_1_2,
                ChalkinDatabase.MIGRATION_2_3,
                ChalkinDatabase.MIGRATION_3_4,
                ChalkinDatabase.MIGRATION_4_5,
            )
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun catalogDao(db: ChalkinDatabase): CatalogDao = db.catalogDao()

    @Provides
    fun workoutDao(db: ChalkinDatabase): es.chalkin.app.data.local.WorkoutDao =
        db.workoutDao()

    @Provides
    fun sessionDao(db: ChalkinDatabase): SessionDao = db.sessionDao()

    @Provides
    @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun refreshApi(json: Json): RefreshApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(RefreshApi::class.java)
    }

    @Provides
    @Singleton
    fun tokenAuthenticator(
        store: AuthStore,
        refreshApi: RefreshApi,
    ): TokenAuthenticator = TokenAuthenticator(store, refreshApi)

    @Provides
    @Singleton
    fun okHttpClient(
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .authenticator(tokenAuthenticator)
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun retrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun api(retrofit: Retrofit): ChalkinApi = retrofit.create(ChalkinApi::class.java)
}
