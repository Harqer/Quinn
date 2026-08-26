import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { GoogleGenerativeAI } from 'https://esm.sh/@google/generative-ai@0.2.1'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'

const genAI = new GoogleGenerativeAI(Deno.env.get('GEMINI_API_KEY') as string)

const GENERATION_LIMIT = 100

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
  try {
    const userId = await getAuthenticatedUserId(req)
    if (!userId) {
      return new Response(JSON.stringify({ error: 'Unauthorized' }), {
        status: 401,
        headers: { 'Content-Type': 'application/json' },
      })
    }

    const { prompt } = await req.json()
    if (!prompt || typeof prompt !== 'string' || prompt.length > 10000) {
      return new Response(JSON.stringify({ error: 'Invalid prompt' }), {
        status: 400,
        headers: { 'Content-Type': 'application/json' },
      })
    }

    const supabase = createClient(
      Deno.env.get('SUPABASE_URL') ?? '',
      Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '',
    )

    const { data: userStats, error } = await supabase
      .from('UsageCounters')
      .select('generation_count')
      .eq('userId', userId)
      .single()

    if (!error && userStats && userStats.generation_count >= GENERATION_LIMIT) {
      return new Response(JSON.stringify({ error: 'Usage limit exceeded' }), { status: 429 })
    }

    const model = genAI.getGenerativeModel({ model: 'gemini-1.5-pro' }) // Or Lyria if available via API

    const result = await model.generateContent(prompt)
    const response = await result.response
    const text = response.text()

    await supabase.rpc('increment_generation_count', { user_id: userId })

    return new Response(
      JSON.stringify({ response: text }),
      { headers: { 'Content-Type': 'application/json' } },
    )
  } catch (err: any) {
    return new Response(JSON.stringify({ error: err.message }), {
      status: 400,
      headers: { 'Content-Type': 'application/json' },
    })
  }
})
