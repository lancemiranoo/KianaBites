package com.kianabites.app

import com.kianabites.app.di.SupabaseConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseConfigTest {
    @Test
    fun stripsApiPathAndSlashes() {
        assertEquals("https://abc.supabase.co", SupabaseConfig.normalizeUrl("https://abc.supabase.co/rest/v1/"))
        assertEquals("https://abc.supabase.co", SupabaseConfig.normalizeUrl(" https://abc.supabase.co/ "))
        assertEquals("https://abc.supabase.co", SupabaseConfig.normalizeUrl("abc.supabase.co"))
        assertEquals("", SupabaseConfig.normalizeUrl(""))
    }
}
