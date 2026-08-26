import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'
import { GoogleGenerativeAI } from 'https://esm.sh/@google/generative-ai@0.2.1'

const genAI = new GoogleGenerativeAI(Deno.env.get('GEMINI_API_KEY') as string)

async function getAuthenticatedUserId(req: Request): Promise<string | null> {
  const authHeader = req.headers.get('Authorization')
  if (!authHeader?.startsWith('Bearer ')) return null
  const supabase = createClient(
    Deno.env.get('SUPABASE_URL') ?? '',
    Deno.env.get('SUPABASE_ANON_KEY') ?? '',
    { global: { headers: { Authorization: authHeader } } },
  )
  const { data, error } = await supabase.auth.getUser()
  if (error || !data.user) return null
  return data.user.id
}

serve(async (req) => {
  const corsHeaders = {
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
  }
  if (req.method === 'OPTIONS') return new Response('ok', { headers: corsHeaders })

  try {
    const userId = await getAuthenticatedUserId(req)
    if (!userId) {
      return new Response(JSON.stringify({ error: 'Unauthorized' }), {
        status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const { track_id, audio_url } = await req.json()
    if (!track_id || typeof track_id !== 'string') {
      return new Response(JSON.stringify({ error: 'track_id is required' }), {
        status: 400, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    // Look up track metadata from Supabase for richer context
    const supabase = createClient(
      Deno.env.get('SUPABASE_URL') ?? '',
      Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '',
    )
    const { data: track } = await supabase
      .from('tracks')
      .select('title, genre, mood, description')
      .eq('id', track_id)
      .single()

    const trackContext = track
      ? `Title: "${track.title}", Genre: ${track.genre ?? 'unknown'}, Mood: ${track.mood ?? 'unknown'}. ${track.description ?? ''}`
      : `Track ID: ${track_id}`

    const model = genAI.getGenerativeModel({ model: 'gemini-1.5-pro' })
    const result = await model.generateContent(
      `You are a professional songwriter. Write complete, emotionally resonant song lyrics for the following track.\n\n${trackContext}\n\nFormat the lyrics with clear Verse, Chorus, and Bridge sections. Return only the lyrics, no commentary.`
    )
    const lyrics = result.response.text()

    return new Response(JSON.stringify({ lyrics }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[generate-lyrics] Error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
