import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'

// GEMINI_CLIENT_KEY is a SEPARATE, quota-restricted API key used only for
// client-side Gemini Live API connections. It is NOT the same as the
// server-side GEMINI_API_KEY used for music generation.
// Created 2026-08-24 in GCP project musically-studio.
// UID: 3994e4ec-1897-4001-846f-552a0d863dc8
// Restricted to: generativelanguage.googleapis.com only.
const CLIENT_KEY = Deno.env.get('GEMINI_CLIENT_KEY') as string

// Per-user rate limit: max calls before 429 kicks in (enforced against UsageCounters)
const MAX_DAILY_LIVE_CALLS = 200

const corsHeaders = {
  'Access-Control-Allow-Origin': Deno.env.get('ALLOWED_ORIGIN') ?? '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
}

serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response('ok', { headers: corsHeaders })

  const authHeader = req.headers.get('Authorization')
  if (!authHeader?.startsWith('Bearer ')) {
    return new Response(JSON.stringify({ error: 'Unauthorized' }), {
      status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }

  const supabase = createClient(
    Deno.env.get('SUPABASE_URL') ?? '',
    Deno.env.get('SUPABASE_ANON_KEY') ?? '',
    { global: { headers: { Authorization: authHeader } } },
  )

  const { data: { user }, error: authError } = await supabase.auth.getUser()
  if (authError || !user) {
    return new Response(JSON.stringify({ error: 'Unauthorized' }), {
      status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }

  // Rate-limit check via UsageCounters
  const supabaseAdmin = createClient(
    Deno.env.get('SUPABASE_URL') ?? '',
    Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '',
  )

  const { data: usage } = await supabaseAdmin
    .from('UsageCounters')
    .select('liveApiCallsToday')
    .eq('user_id', user.id)
    .maybeSingle()

  const callsToday = (usage?.liveApiCallsToday ?? 0) as number
  if (callsToday >= MAX_DAILY_LIVE_CALLS) {
    return new Response(
      JSON.stringify({
        error: 'Daily Live API limit reached. Please try again tomorrow.',
        retryAfter: 'tomorrow',
      }),
      { status: 429, headers: { ...corsHeaders, 'Content-Type': 'application/json' } },
    )
  }

  // Increment counter (fire-and-forget; don't block token return on this)
  supabaseAdmin
    .from('UsageCounters')
    .upsert(
      { user_id: user.id, liveApiCallsToday: callsToday + 1 },
      { onConflict: 'user_id' },
    )
    .then(() => {})
    .catch((e: Error) => console.error('[get-live-token] counter update failed:', e.message))

  if (!CLIENT_KEY) {
    console.error('[get-live-token] GEMINI_CLIENT_KEY is not set')
    return new Response(JSON.stringify({ error: 'Service misconfigured' }), {
      status: 503, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }

  return new Response(JSON.stringify({ token: CLIENT_KEY }), {
    headers: { ...corsHeaders, 'Content-Type': 'application/json' },
  })
})
