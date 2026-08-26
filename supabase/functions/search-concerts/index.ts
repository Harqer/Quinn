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
    const supabase = createClient(
      Deno.env.get('SUPABASE_URL') ?? '',
      Deno.env.get('SUPABASE_ANON_KEY') ?? '',
      { global: { headers: { Authorization: authHeader } } },
    )
    const { data, error } = await supabase.auth.getUser()
    if (error || !data.user) {
      return new Response(JSON.stringify({ error: 'Unauthorized' }), {
        status: 401, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const args = await req.json().catch(() => ({}))
    const query = args.q || 'concerts'
    const lat = args.lat
    const lon = args.lon

    const apiKey = Deno.env.get('TICKETMASTER_API_KEY')
    if (!apiKey) {
      console.warn('[search-concerts] Missing TICKETMASTER_API_KEY. Returning error.')
      return new Response(JSON.stringify({ error: 'Missing Ticketmaster API Key' }), {
        status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    // Call Ticketmaster Discovery API
    const url = new URL('https://app.ticketmaster.com/discovery/v2/events.json')
    url.searchParams.append('apikey', apiKey)
    url.searchParams.append('keyword', query)
    url.searchParams.append('classificationName', 'music')
    if (lat && lon) {
      url.searchParams.append('latlong', `${lat},${lon}`)
      url.searchParams.append('radius', '50') // 50 miles default
    }
    url.searchParams.append('sort', 'date,asc')

    const tmResponse = await fetch(url.toString())
    if (!tmResponse.ok) {
      const errText = await tmResponse.text()
      throw new Error(`Ticketmaster API returned ${tmResponse.status}: ${errText}`)
    }

    const tmData = await tmResponse.json()
    const events = tmData._embedded?.events || []

    const results = events.map((event: any) => ({
      id: event.id,
      title: event.name,
      date: event.dates?.start?.dateTime || event.dates?.start?.localDate,
      venue: event._embedded?.venues?.[0]?.name || 'Unknown Venue',
      location: event._embedded?.venues?.[0]?.city?.name || 'Unknown Location',
      ticketUrl: event.url
    }))

    return new Response(JSON.stringify({ concerts: results }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[search-concerts] Unhandled error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
