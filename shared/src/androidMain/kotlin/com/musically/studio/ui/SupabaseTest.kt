package com.musically.studio.ui

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions

suspend fun testSupabase(supabaseClient: SupabaseClient) {
    val req = com.musically.studio.ui.models.CoverRequest("a", "b")
    val res1 = supabaseClient.functions.invoke("f", req)
    // val res2 = supabaseClient.functions.invoke("f", body = req)
}
