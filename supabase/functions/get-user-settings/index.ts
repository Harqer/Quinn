import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
}

serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response('ok', { headers: corsHeaders })

  try {
    const authHeader = req.headers.get('Authorization')
    if (!authHeader?.startsWith('Bearer ')) {
      return new Response(JSON.stringify({ error: 'Unauthorized' }), {
        status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }
    const supabaseUrl = Deno.env.get('SUPABASE_URL') ?? ''
    const supabaseServiceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? ''
    const supabaseAnonKey = Deno.env.get('SUPABASE_ANON_KEY') ?? ''

    const supabase = createClient(supabaseUrl, supabaseAnonKey, { 
      global: { headers: { Authorization: authHeader } } 
    })

    const { data, error } = await supabase.auth.getUser()
    if (error || !data.user) {
      return new Response(JSON.stringify({ error: 'Unauthorized' }), {
        status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }
    const userId = data.user.id

    const supabaseAdmin = createClient(supabaseUrl, supabaseServiceKey)
    const { data: settingsData, error: dbError } = await supabaseAdmin
      .from('UserSettings')
      .select('*')
      .eq('userId', userId)
      .single()

    if (dbError && dbError.code !== 'PGRST116') { // PGRST116 is not found
      throw new Error(`Failed to fetch settings: ${dbError.message}`)
    }

    // Default settings if not found
    const settings = settingsData || {
      userId: userId,
      isPremium: false,
      theme: 'dark',
      parentalControlsEnabled: false,
      notificationsEnabled: true,
      appsDevicesEnabled: true,
      offlineMode: false,
    }

    return new Response(JSON.stringify({ settings }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[get-user-settings] Unhandled error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
