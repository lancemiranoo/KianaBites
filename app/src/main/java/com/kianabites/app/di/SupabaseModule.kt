package com.kianabites.app.di

import com.kianabites.app.AuthLinks
import com.kianabites.app.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

object SupabaseConfig {
    /** The project URL with any copied API path (such as /rest/v1/) and trailing slashes removed. */
    val url: String = normalizeUrl(BuildConfig.SUPABASE_URL)

    val isConfigured: Boolean
        get() = url.startsWith("https://") && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    /** supabase-kt crashes on URLs that include an endpoint path, so keep only scheme and host. */
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val scheme = withScheme.substringBefore("://")
        val host = withScheme.substringAfter("://").substringBefore('/')
        return "$scheme://$host"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {

    @Provides
    @Singleton
    fun provideSupabaseClient(): SupabaseClient = createSupabaseClient(
        // A placeholder keeps the app launchable before keys are set; sign-in shows a warning instead.
        supabaseUrl = SupabaseConfig.url.takeIf { SupabaseConfig.isConfigured } ?: "https://not-configured.supabase.co",
        supabaseKey = BuildConfig.SUPABASE_ANON_KEY.ifBlank { "not-configured" },
    ) {
        // A Gemini photo estimate can take 10 to 30 s with nothing sent back meanwhile. supabase-kt's
        // own limit is 10 s, and so is OkHttp's read timeout, so raise both.
        requestTimeout = 60.seconds
        httpEngine = OkHttp.create {
            config {
                connectTimeout(15, TimeUnit.SECONDS)
                readTimeout(60, TimeUnit.SECONDS)
                writeTimeout(60, TimeUnit.SECONDS)
            }
        }
        install(Auth) {
            scheme = AuthLinks.SCHEME
            host = AuthLinks.HOST
        }
        install(Postgrest)
        install(Storage)
        install(Functions)
    }
}
