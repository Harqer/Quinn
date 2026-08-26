import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'

const GEMINI_API_KEY = Deno.env.get('GEMINI_API_KEY') as string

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

    const { prompt, style } = await req.json()
    if (!prompt || typeof prompt !== 'string') {
      return new Response(JSON.stringify({ error: 'Invalid prompt' }), {
        status: 400, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    // Call Gemini Imagen 3
    const imagenRes = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/imagen-3.0-generate-001:predict?key=${GEMINI_API_KEY}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          instances: [{
            prompt: `A highly detailed, beautiful album cover for: ${prompt}. Style: ${style ?? 'digital art'}`,
          }],
          parameters: { sampleCount: 1, outputMimeType: 'image/jpeg' },
        }),
      }
    )

    if (!imagenRes.ok) {
      const err = await imagenRes.text()
      console.error('[generate-cover] Imagen API error:', err)
      return new Response(JSON.stringify({ error: 'Image generation failed' }), {
        status: 502, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const imagenData = await imagenRes.json()
    const b64 = imagenData?.predictions?.[0]?.bytesBase64Encoded
    if (!b64) {
      return new Response(JSON.stringify({ error: 'No image returned from API' }), {
        status: 502, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    // Decode and upload to Supabase Storage
    const imageBytes = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0))
    const supabase = createClient(
      Deno.env.get('SUPABASE_URL') ?? '',
      Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '',
    )
    const filename = `covers/${userId}/${crypto.randomUUID()}.jpg`
    const { error: uploadError } = await supabase.storage
      .from('media')
      .upload(filename, imageBytes, { contentType: 'image/jpeg', upsert: false })

    if (uploadError) {
      console.error('[generate-cover] Storage upload error:', uploadError)
      return new Response(JSON.stringify({ error: 'Storage upload failed' }), {
        status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const { data: signedData, error: signedError } = await supabase.storage
      .from('media')
      .createSignedUrl(filename, 86400) // 24h

    if (signedError || !signedData?.signedUrl) {
      return new Response(JSON.stringify({ error: 'Failed to create signed URL' }), {
        status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    return new Response(JSON.stringify({ url: signedData.signedUrl }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[generate-cover] Unhandled error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
