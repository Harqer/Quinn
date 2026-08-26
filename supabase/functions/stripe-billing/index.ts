import { serve } from 'https://deno.land/std@0.168.0/http/server.ts'
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.7.1'
import Stripe from 'https://esm.sh/stripe@11.1.0?target=deno'

const stripe = new Stripe(Deno.env.get('STRIPE_SECRET_KEY') as string, {
  apiVersion: '2022-11-15',
  httpClient: Stripe.createFetchHttpClient(),
})

serve(async (req) => {
  try {
    const url = new URL(req.url)
    
    // Handle Stripe Webhook
    if (url.pathname.endsWith('/webhook')) {
      const signature = req.headers.get('stripe-signature')
      if (!signature) {
        return new Response('No signature', { status: 400 })
      }
      
      const body = await req.text()
      const webhookSecret = Deno.env.get('STRIPE_WEBHOOK_SECRET')
      
      let event
      try {
        event = stripe.webhooks.constructEvent(body, signature, webhookSecret!)
      } catch (err: any) {
        return new Response(`Webhook Error: ${err.message}`, { status: 400 })
      }
      
      if (event.type === 'checkout.session.completed') {
        const session = event.data.object
        const userId = session.client_reference_id

        if (userId) {
          const supabase = createClient(
            Deno.env.get('SUPABASE_URL') ?? '',
            Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '',
          )

          await supabase
            .from('UserSettings')
            .update({ isPremium: true })
            .eq('userId', userId)

          await supabase
            .from('PaymentHistory')
            .insert({
              userId: userId,
              amount: session.amount_total != null ? session.amount_total / 100 : 0,
              currency: session.currency ?? 'usd',
              status: 'completed',
              stripeInvoiceId: session.invoice ?? null,
            })
        }
      }

      return new Response(JSON.stringify({ received: true }), { headers: { 'Content-Type': 'application/json' } })
    }

    // Handle create checkout session (requires an authenticated user)
    if (req.method === 'POST') {
      const authHeader = req.headers.get('Authorization')
      if (!authHeader?.startsWith('Bearer ')) {
        return new Response(JSON.stringify({ error: 'Unauthorized' }), {
          status: 401,
          headers: { 'Content-Type': 'application/json' },
        })
      }

      const authClient = createClient(
        Deno.env.get('SUPABASE_URL') ?? '',
        Deno.env.get('SUPABASE_ANON_KEY') ?? '',
        { global: { headers: { Authorization: authHeader } } },
      )
      const { data: userData, error: authError } = await authClient.auth.getUser()
      if (authError || !userData.user) {
        return new Response(JSON.stringify({ error: 'Unauthorized' }), {
          status: 401,
          headers: { 'Content-Type': 'application/json' },
        })
      }
      const userId = userData.user.id

      const { priceId, successUrl, cancelUrl } = await req.json()
      
      const session = await stripe.checkout.sessions.create({
        payment_method_types: ['card'],
        line_items: [
          {
            price: priceId,
            quantity: 1,
          },
        ],
        mode: 'subscription',
        success_url: successUrl,
        cancel_url: cancelUrl,
        client_reference_id: userId,
      })
      
      return new Response(
        JSON.stringify({ sessionId: session.id, url: session.url }),
        { headers: { 'Content-Type': 'application/json' } }
      )
    }

    return new Response('Not found', { status: 404 })
  } catch (err: any) {
    return new Response(JSON.stringify({ error: err.message }), {
      status: 400,
      headers: { 'Content-Type': 'application/json' },
    })
  }
})
