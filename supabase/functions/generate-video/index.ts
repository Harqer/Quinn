import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'
import { requireVideoProviders } from './provider-contract.ts'

const LUMA_API_KEY = Deno.env.get('LUMA_API_KEY') as string
const HIGGSFIELD_API_KEY_ID = Deno.env.get('HIGGSFIELD_API_KEY_ID') as string
const HIGGSFIELD_KEY_SECRET = Deno.env.get('HIGGSFIELD_KEY_SECRET') as string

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

    const { prompt } = await req.json()
    if (!prompt || typeof prompt !== 'string') {
      return new Response(JSON.stringify({ error: 'Invalid prompt' }), {
        status: 400, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const providers = requireVideoProviders({
      luma: Boolean(LUMA_API_KEY),
      higgsfield: Boolean(HIGGSFIELD_API_KEY_ID && HIGGSFIELD_KEY_SECRET),
    })
    const enhancedPrompt = prompt;
    const aspectRatio = '16:9';
    let videoUrl = '';
    let provider = '';

    try {
      // Primary provider: Luma Dream Machine
      try {
        if (!LUMA_API_KEY) throw new Error('LUMA_API_KEY missing');
        console.log('[generate-video] Attempting Luma Dream Machine');
        
        const lumaRes = await fetch('https://api.lumalabs.ai/dream-machine/v1/generations', {
          method: 'POST',
          headers: { 
            'Authorization': `Bearer ${LUMA_API_KEY}`,
            'Content-Type': 'application/json' 
          },
          body: JSON.stringify({ prompt: enhancedPrompt, aspect_ratio: aspectRatio })
        });

        if (!lumaRes.ok) throw new Error(`Luma API error: ${await lumaRes.text()}`);
        
        const generationData = await lumaRes.json();
        const generationId = generationData.id;

        let isCompleted = false;
        for (let i = 0; i < 20; i++) {
          await new Promise(r => setTimeout(r, 5000));
          const pollRes = await fetch(`https://api.lumalabs.ai/dream-machine/v1/generations/${generationId}`, {
            headers: { 'Authorization': `Bearer ${LUMA_API_KEY}` }
          });
          const pollData = await pollRes.json();
          if (pollData.state === 'completed') {
            videoUrl = pollData.assets?.video;
            isCompleted = true;
            break;
          } else if (pollData.state === 'failed') {
            throw new Error('Luma API generation failed');
          }
        }
        
        if (!isCompleted || !videoUrl) throw new Error('Luma generation timed out');
        provider = 'luma';
      } catch (e2: any) {
        console.warn('[generate-video] Luma provider failed:', e2.message);

        // Secondary provider: Higgsfield
        try {
          if (!HIGGSFIELD_API_KEY_ID || !HIGGSFIELD_KEY_SECRET) throw new Error('Higgsfield keys missing');
          console.log('[generate-video] Attempting Higgsfield');
          
          const higgsfieldRes = await fetch('https://api.higgsfield.ai/v1/generations', {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              'X-API-KEY-ID': HIGGSFIELD_API_KEY_ID,
              'X-API-KEY-SECRET': HIGGSFIELD_KEY_SECRET
            },
            body: JSON.stringify({ prompt: enhancedPrompt })
          });
          
          if (!higgsfieldRes.ok) throw new Error(`Higgsfield API error: ${await higgsfieldRes.text()}`);
          
          const hData = await higgsfieldRes.json();
          // Higgsfield returns a completed asset URL for this endpoint.
          if (!hData.url) throw new Error('Higgsfield API did not return a URL');
          videoUrl = hData.url;
          provider = 'higgsfield';
        } catch (e3: any) {
          console.error('[generate-video] Higgsfield provider failed:', e3.message);
          return new Response(JSON.stringify({ error: 'All video generation providers failed' }), {
            status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
          });
        }
      }
    }

    return new Response(JSON.stringify({ url: videoUrl, provider }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[generate-video] Unhandled error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
