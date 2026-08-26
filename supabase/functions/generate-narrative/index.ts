import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'
import { GoogleGenerativeAI } from 'https://esm.sh/@google/generative-ai@0.21.0'

const genAI = new GoogleGenerativeAI(Deno.env.get('GEMINI_API_KEY') as string)

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
}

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
  if (req.method === 'OPTIONS') return new Response('ok', { headers: corsHeaders })

  try {
    const userId = await getAuthenticatedUserId(req)
    if (!userId) {
      return new Response(JSON.stringify({ error: 'Unauthorized' }), {
        status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const { topic, type, target_episodes } = await req.json()
    if (!topic || typeof topic !== 'string') {
      return new Response(JSON.stringify({ error: 'Invalid topic' }), {
        status: 400, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    // Use responseMimeType: 'application/json' to get clean JSON output
    // without markdown code fences — eliminates the need for fragile string splitting.
    const model = genAI.getGenerativeModel({
      model: 'gemini-1.5-pro',
      generationConfig: {
        responseMimeType: 'application/json',
      },
    })

    const result = await model.generateContent(
      `Generate a ${type || 'podcast'} series about "${topic}". Target episodes: ${target_episodes || 3}.
Return a JSON object matching this exact schema:
{
  "title": "string",
  "episodes": [
    { "title": "string", "summary": "string" }
  ]
}`,
    )

    const jsonStr = result.response.text().trim()
    const parsed = JSON.parse(jsonStr)

    return new Response(JSON.stringify(parsed), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[generate-narrative] Error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
