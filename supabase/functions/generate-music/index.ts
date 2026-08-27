import "@supabase/functions-js/edge-runtime.d.ts"
import { withSupabase } from "@supabase/server"

const json = (body: Record<string, unknown>, status = 200) =>
  Response.json(body, { status })

export default {
  fetch: withSupabase({ auth: "user" }, async (req, ctx) => {
    if (req.method !== "POST") return json({ error: "Method not allowed" }, 405)

    const body = await req.json().catch(() => null) as {
      prompt?: unknown
      image_base64?: unknown
      favorite_artists?: unknown
      recent_track_names?: unknown
    } | null
    const prompt = typeof body?.prompt === "string" ? body.prompt.trim() : ""
    const image = typeof body?.image_base64 === "string" ? body.image_base64.trim() : ""

    if (!prompt || !image) {
      return json({ error: "A prompt and image are required" }, 400)
    }

    const userId = ctx.userClaims?.sub
    if (!userId) return json({ error: "Unauthorized" }, 401)

    const { data: job, error } = await ctx.supabase
      .from("music_generation_jobs")
      .insert({
        user_id: userId,
        prompt,
        image_path: image,
      })
      .select("id, status")
      .single()

    if (error || !job) {
      console.error("[generate-music] job creation failed", error?.message)
      return json({ error: "Unable to start song generation" }, 500)
    }

    // Best-effort immediate handoff so jobs complete without waiting on a cron sweep.
    try {
      const kickoff = fetch(
        `${Deno.env.get("SUPABASE_URL")}/functions/v1/generation-worker`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${Deno.env.get("WORKER_SECRET") ?? ""}`,
          },
        },
      )
        .then((res) => {
          if (!res.ok) {
            console.error("[generate-music] worker kickoff failed", res.status)
          }
        })
        .catch((e) => console.error("[generate-music] worker kickoff error", e?.message))
      EdgeRuntime.waitUntil(kickoff)
    } catch {
      // Outside the edge runtime (e.g. typecheck); job stays PROCESSING for later sweep.
    }

    return json({ jobId: job.id, status: job.status }, 202)
  }),
}
