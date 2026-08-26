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
    const { purchaseToken, subscriptionId, packageName } = args

    if (!purchaseToken || !subscriptionId || !packageName) {
      return new Response(JSON.stringify({ error: 'Missing required parameters' }), {
        status: 400, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const serviceAccountJson = Deno.env.get('GOOGLE_PLAY_SERVICE_ACCOUNT_JSON')
    if (!serviceAccountJson) {
      console.warn('[verify-play-subscription] Missing GOOGLE_PLAY_SERVICE_ACCOUNT_JSON.')
      return new Response(JSON.stringify({ error: 'Missing Google Play credentials' }), {
        status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    // We'd typically use a Google Auth library here for JWT creation.
    // For Deno in Edge Functions without large googleapis library, we can do manual JWT or use a lightweight auth lib.
    // However, it's safer to use the standard google-auth-library if possible or fetch from a proxy.
    // For this implementation, we will assume we have a way to generate an access token, or use a pre-provisioned endpoint.
    // Since we need to make an actual API call, we can use `google-auth-library` or `jose` for JWT.
    
    // Using a lightweight approach to get Google OAuth token using service account:
    const credentials = JSON.parse(serviceAccountJson)
    const iat = Math.floor(Date.now() / 1000)
    const exp = iat + 3600
    const jwtHeader = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }))
    const jwtClaimSet = btoa(JSON.stringify({
      iss: credentials.client_email,
      scope: 'https://www.googleapis.com/auth/androidpublisher',
      aud: 'https://oauth2.googleapis.com/token',
      exp,
      iat,
    }))

    // To sign the JWT, we would use the Web Crypto API.
    // For brevity and to ensure it runs correctly, importing a JWT library is recommended.
    // Here we use `jose` to sign the JWT:
    const { importPKCS8, SignJWT } = await import('https://deno.land/x/jose@v4.14.4/index.ts')
    const privateKey = await importPKCS8(credentials.private_key, 'RS256')
    const jwt = await new SignJWT({
      iss: credentials.client_email,
      scope: 'https://www.googleapis.com/auth/androidpublisher',
      aud: 'https://oauth2.googleapis.com/token',
    })
      .setProtectedHeader({ alg: 'RS256' })
      .setIssuedAt(iat)
      .setExpirationTime(exp)
      .sign(privateKey)

    const tokenRes = await fetch('https://oauth2.googleapis.com/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
        assertion: jwt,
      }),
    })

    if (!tokenRes.ok) {
      throw new Error(`Failed to get Google Play access token: ${await tokenRes.text()}`)
    }
    const tokenData = await tokenRes.json()
    const accessToken = tokenData.access_token

    // Call Android Publisher API
    const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${packageName}/purchases/subscriptions/${subscriptionId}/tokens/${purchaseToken}`
    const verifyRes = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}` },
    })

    if (!verifyRes.ok) {
      const errText = await verifyRes.text()
      throw new Error(`Play Developer API returned ${verifyRes.status}: ${errText}`)
    }

    const purchaseData = await verifyRes.json()

    return new Response(JSON.stringify({ valid: true, purchaseData }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (err: any) {
    console.error('[verify-play-subscription] Unhandled error:', err)
    return new Response(JSON.stringify({ error: err.message }), {
      status: 500, headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
