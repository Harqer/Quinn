import { HttpsError } from "firebase-functions/v2/https";
import { db } from "./firebase";
import { getAuth } from "firebase-admin/auth";
import { FieldValue } from "firebase-admin/firestore";

export async function checkFreeQuota(uid: string) {
  const userRecord = await getAuth().getUser(uid);
  const tier = (userRecord.customClaims?.subscriptionTier as String | undefined)?.toUpperCase() || 'FREE';

  if (tier === 'PREMIUM' || tier === 'FAMILY') {
    return;
  }

  const quotaRef = db.collection('user_quotas').doc(uid);

  // Security Fix: Transaction to prevent bypass via race conditions
  await db.runTransaction(async (transaction) => {
    const doc = await transaction.get(quotaRef);
    const generations = doc.exists ? doc.data()?.generations || 0 : 0;

    if (generations >= 1) {
      throw new HttpsError(
        "permission-denied",
        "Free tier limit reached. You have generated your 1 free episode. Please upgrade to the PREMIUM or FAMILY plan to continue creating unlimited high-quality content."
      );
    }

    transaction.set(quotaRef, { generations: FieldValue.increment(1) }, { merge: true });
  });
}

export async function checkGenerationRateLimit(uid: string, operation: string) {
  const ref = db.collection("generation_rate_limits").doc(`${uid}_${operation}`);
  const now = Date.now();
  const windowMs = 60_000;
  const maxRequests = 3;

  await db.runTransaction(async (transaction) => {
    const doc = await transaction.get(ref);
    const data = doc.exists ? doc.data() : undefined;
    const windowStart = typeof data?.windowStart === "number" ? data.windowStart : now;
    const count = typeof data?.count === "number" ? data.count : 0;
    const inWindow = now - windowStart < windowMs;

    if (inWindow && count >= maxRequests) {
      throw new HttpsError("resource-exhausted", "Generation rate limit exceeded. Try again shortly.");
    }

    transaction.set(ref, {
      windowStart: inWindow ? windowStart : now,
      count: inWindow ? count + 1 : 1,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });
}
