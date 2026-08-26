import { onRequest, onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import Stripe from "stripe";
import { google } from "googleapis";
import { processAutomatedPaymentKitesurf } from "./agents/kitesurfPaymentAgent";
import { createClient } from "@supabase/supabase-js";

// ---------------------------------------------------------------------------
// Secrets
// ---------------------------------------------------------------------------
const STRIPE_SECRET_KEY     = defineSecret("STRIPE_SECRET_KEY");
const STRIPE_WEBHOOK_SECRET = defineSecret("STRIPE_WEBHOOK_SECRET");
const SUPABASE_URL          = defineSecret("SUPABASE_URL");
const SUPABASE_SERVICE_KEY  = defineSecret("SUPABASE_SERVICE_ROLE_KEY");

// ---------------------------------------------------------------------------
// Stripe price IDs — created 2026-08-24 on musically-studio Stripe account
// Basic: $20/mo | Pro: $50/mo | Ultra: $100/mo
// ---------------------------------------------------------------------------
const PRICE_IDS: Record<string, string> = {
  basic: "price_1U7w0HEJP7exC6SohbXIPSIn",
  pro:   "price_1U7w0IEJP7exC6So8zmLZWr6",
  ultra: "price_1U7w0JEJP7exC6SolOgQQDhs",
};

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------
function getStripe() {
  return new Stripe(STRIPE_SECRET_KEY.value(), { apiVersion: "2024-06-20" as any });
}

function getSupabaseAdmin() {
  return createClient(SUPABASE_URL.value(), SUPABASE_SERVICE_KEY.value());
}

async function verifyFirebaseToken(authHeader: string | undefined): Promise<string | null> {
  if (!authHeader?.startsWith("Bearer ")) return null;
  try {
    const decoded = await getAuth().verifyIdToken(authHeader.slice(7));
    return decoded.uid;
  } catch {
    return null;
  }
}

/** Sync subscription tier to Firestore + Supabase UserSettings atomically. */
async function syncSubscriptionTier(uid: string, tier: string) {
  const db = getFirestore();
  await Promise.all([
    getAuth().setCustomUserClaims(uid, { subscriptionTier: tier }),
    db.collection("users").doc(uid).set({ subscriptionTier: tier }, { merge: true }),
    getSupabaseAdmin()
      .from("UserSettings")
      .update({
        subscriptionTier: tier,
        isPremium: tier !== "FREE" && tier !== "free",
      })
      .eq("user_id", uid),
  ]);
}

// ---------------------------------------------------------------------------
// createCheckoutSession — called by PremiumPlansScreen.tsx
// POST /api/stripe/checkout-session  { tier, returnUrl }
// ---------------------------------------------------------------------------
export const createCheckoutSession = onRequest(
  {
    secrets: [STRIPE_SECRET_KEY, SUPABASE_URL, SUPABASE_SERVICE_KEY],
    cors: true,
  },
  async (req, res) => {
    if (req.method === "OPTIONS") { res.status(200).send(""); return; }
    if (req.method !== "POST") { res.status(405).json({ error: "Method not allowed" }); return; }

    const uid = await verifyFirebaseToken(req.headers.authorization);
    if (!uid) { res.status(401).json({ error: "Unauthorized" }); return; }

    const { tier, returnUrl } = req.body as { tier?: string; returnUrl?: string };
    const priceId = tier ? PRICE_IDS[tier.toLowerCase()] : undefined;

    if (!priceId) {
      res.status(400).json({ error: `Invalid tier: "${tier}". Valid values: basic, pro, ultra.` });
      return;
    }

    try {
      const stripe = getStripe();
      const db = getFirestore();

      // Look up or create Stripe customer keyed to this Firebase UID
      const userDoc = await db.collection("users").doc(uid).get();
      let customerId: string | undefined = userDoc.data()?.stripeCustomerId;

      if (!customerId) {
        const userRecord = await getAuth().getUser(uid);
        const customer = await stripe.customers.create({
          email: userRecord.email,
          metadata: { firebaseUid: uid },
        });
        customerId = customer.id;
        await db.collection("users").doc(uid).set({ stripeCustomerId: customerId }, { merge: true });
      }

      const origin = returnUrl?.replace(/\/(settings|premium).*$/, "") ?? "https://musically.studio";
      const session = await stripe.checkout.sessions.create({
        customer: customerId,
        payment_method_types: ["card"],
        line_items: [{ price: priceId, quantity: 1 }],
        mode: "subscription",
        success_url: `${origin}/settings?checkout=success&tier=${tier}`,
        cancel_url: `${origin}/premium?checkout=cancelled`,
        client_reference_id: uid,
        metadata: { firebaseUid: uid, tier: tier! },
      });

      logger.info(`[createCheckoutSession] session=${session.id} uid=${uid} tier=${tier}`);
      res.status(200).json({ url: session.url, sessionId: session.id });
    } catch (error) {
      logger.error("[createCheckoutSession]", error);
      res.status(500).json({ error: error instanceof Error ? error.message : String(error) });
    }
  }
);

// ---------------------------------------------------------------------------
// createPortalSession — called by SubscriptionSection.tsx (Manage Billing)
// POST /api/stripe/portal-session  { returnUrl }
// ---------------------------------------------------------------------------
export const createPortalSession = onRequest(
  { secrets: [STRIPE_SECRET_KEY], cors: true },
  async (req, res) => {
    if (req.method === "OPTIONS") { res.status(200).send(""); return; }
    if (req.method !== "POST") { res.status(405).json({ error: "Method not allowed" }); return; }

    const uid = await verifyFirebaseToken(req.headers.authorization);
    if (!uid) { res.status(401).json({ error: "Unauthorized" }); return; }

    const { returnUrl } = req.body as { returnUrl?: string };

    try {
      const db = getFirestore();
      const userDoc = await db.collection("users").doc(uid).get();
      const customerId: string | undefined = userDoc.data()?.stripeCustomerId;

      if (!customerId) {
        res.status(400).json({ error: "No billing account found. Please subscribe first." });
        return;
      }

      const session = await getStripe().billingPortal.sessions.create({
        customer: customerId,
        return_url: returnUrl ?? "https://musically.studio/settings",
      });

      logger.info(`[createPortalSession] portal uid=${uid}`);
      res.status(200).json({ url: session.url });
    } catch (error) {
      logger.error("[createPortalSession]", error);
      res.status(500).json({ error: error instanceof Error ? error.message : String(error) });
    }
  }
);

// ---------------------------------------------------------------------------
// stripeWebhook — handles all Stripe lifecycle events
// ---------------------------------------------------------------------------
export const stripeWebhook = onRequest(
  {
    secrets: [STRIPE_SECRET_KEY, STRIPE_WEBHOOK_SECRET, SUPABASE_URL, SUPABASE_SERVICE_KEY],
    cors: true,
    timeoutSeconds: 300,
  },
  async (req, res) => {
    const sig = req.headers["stripe-signature"];
    if (!sig) { res.status(400).json({ error: "Missing stripe-signature" }); return; }

    let event: Stripe.Event;
    try {
      event = getStripe().webhooks.constructEvent(req.rawBody, sig, STRIPE_WEBHOOK_SECRET.value());
    } catch (err: any) {
      logger.error("Webhook signature error:", err.message);
      res.status(400).send(`Webhook Error: ${err.message}`);
      return;
    }

    logger.info("Stripe event:", event.type);

    try {
      const db = getFirestore();

      if (
        event.type === "checkout.session.completed" ||
        event.type === "invoice.payment_succeeded"
      ) {
        const obj = event.data.object as any;
        const uid = obj.metadata?.firebaseUid ?? obj.client_reference_id;
        const tier = obj.metadata?.tier ?? "basic";
        if (uid) {
          await syncSubscriptionTier(uid, tier);
          const amount = (obj.amount_total ?? obj.amount_paid ?? 0) / 100;
          if (amount > 0) {
            await db.collection("users").doc(uid).collection("payments").add({
              amount, currency: obj.currency ?? "usd",
              status: "succeeded", createdAt: new Date(), stripeObjectId: obj.id,
            });
          }
        }
      } else if (event.type === "customer.subscription.updated") {
        const sub = event.data.object as any;
        const snap = await db.collection("users").where("stripeCustomerId", "==", sub.customer).get();
        if (!snap.empty) {
          await syncSubscriptionTier(snap.docs[0].id, sub.status === "active" ? "PREMIUM" : "FREE");
        }
      } else if (event.type === "customer.subscription.deleted") {
        const sub = event.data.object as any;
        const snap = await db.collection("users").where("stripeCustomerId", "==", sub.customer).get();
        if (!snap.empty) {
          await syncSubscriptionTier(snap.docs[0].id, "FREE");
        }
      }

      res.status(200).json({ received: true });
    } catch (error) {
      logger.error("[stripeWebhook] processing error:", error);
      res.status(500).json({ error: "Internal error processing event" });
    }
  }
);

// ---------------------------------------------------------------------------
// executeAutomatedPaymentKitesurf
// ---------------------------------------------------------------------------
export const executeAutomatedPaymentKitesurf = onCall({ cors: true }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required");
  const { planId = "premium_monthly", amountCents = 999, currency = "USD" } = request.data ?? {};
  const result = await processAutomatedPaymentKitesurf({
    userId: request.auth.uid, planId, amountCents, currency,
  });
  if (!result.success) throw new HttpsError("internal", result.error ?? "Payment failed");
  return result;
});

// ---------------------------------------------------------------------------
// verifyPlaySubscription — validates Google Play purchase tokens
// ---------------------------------------------------------------------------
export const verifyPlaySubscription = onCall({ cors: true }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required");
  const { purchaseToken, productId } = request.data ?? {};
  if (!purchaseToken || !productId) throw new HttpsError("invalid-argument", "Missing purchaseToken or productId");

  try {
    const auth = new google.auth.GoogleAuth({
      scopes: ["https://www.googleapis.com/auth/androidpublisher"],
    });
    const authClient = await auth.getClient();
    const androidpublisher = google.androidpublisher({ version: "v3", auth: authClient as any });

    logger.info(`Verifying Play subscription uid=${request.auth.uid} product=${productId}`);

    const response = await androidpublisher.purchases.subscriptionsv2.get({
      packageName: "com.musically.studio",
      token: purchaseToken,
    });

    const state = response.data.subscriptionState;
    const isExpired = state === "SUBSCRIPTION_STATE_EXPIRED" || state === "SUBSCRIPTION_STATE_CANCELED";

    if (isExpired) {
      logger.warn(`Subscription expired uid=${request.auth.uid} state=${state}`);
      throw new HttpsError("permission-denied", "Subscription has expired.");
    }

    const expiryTime = response.data.lineItems?.[0]?.expiryTime;
    const expiryDate = expiryTime
      ? new Date(expiryTime)
      : new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);

    await syncSubscriptionTier(request.auth.uid, "PREMIUM");
    await getFirestore().collection("users").doc(request.auth.uid).set({
      playStoreSubscriptionId: productId, subscriptionExpiryTime: expiryDate,
    }, { merge: true });

    return { success: true, tier: "PREMIUM" };
  } catch (error) {
    logger.error("Play verification failed:", error);
    throw new HttpsError("internal", "Failed to verify Play subscription.");
  }
});
