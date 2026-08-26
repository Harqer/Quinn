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

    const settingsToUpdate = await req.json().catch(() => ({}))

    // Don't allow updating user_id
    delete settingsToUpdate.userId

    if (Object.keys(settingsToUpdate).length === 0) {
      return new Response(JSON.stringify({ error: 'No settings provided' }), {
        status: 400, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const supabaseAdmin = createClient(supabaseUrl, supabaseServiceKey)
    const { data: updatedData, error: dbError } = await supabaseAdmin
      .from('UserSettings')
      .update(settingsToUpdate)
      .eq('userId', userId)
      .select()

    if (dbError) {
      throw new Error(`Failed to update settings: ${dbError.message}`)
    }

    // If no row exists, upsert it instead.
    if (!updatedData || updatedData.length === 0) {
      const { data: upsertedData, error: upsertError } = await supabaseAdmin
        .from('UserSettings')
        .upsert({ ...settingsToUpdate, userId: userId }, { onConflict: 'userId' })
        .select()
      
      if (upsertError) {
        throw new Error(`Failed to upsert settings: ${upsertError.message}`)
      }
      return new Response(JSON.stringify({ success: true, settings: upsertedData[0] }), {
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    return new Response(JSON.stringify({ success: true, settings: updatedData[0] }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[update-user-settings] Unhandled error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
