import "@supabase/functions-js/edge-runtime.d.ts"
import { withSupabase } from "@supabase/server"

const json = (body: Record<string, unknown>, status = 200) =>
  Response.json(body, { status })

export default {
  fetch: withSupabase({ auth: "user" }, async (req, ctx) => {
    if (req.method !== "GET") return json({ error: "Method not allowed" }, 405)

    const jobId = new URL(req.url).searchParams.get("jobId")?.trim() ?? ""
    if (!jobId) return json({ error: "jobId is required" }, 400)

    // "Track" stores camelCase columns; quote them explicitly for PostgREST.
    const { data: job, error } = await ctx.supabase
      .from("music_generation_jobs")
      .select(
        'id, status, track_id, error_message, Track:track_id(id, title, "audioUrl", "coverUrl", "durationMs")',
      )
      .eq("id", jobId)
      .maybeSingle()

    if (error) {
      console.error("[generation-status] lookup failed", error.message)
      return json({ error: "Unable to read generation status" }, 500)
    }
    if (!job) return json({ error: "Generation job not found" }, 404)

    return json({
      jobId: job.id,
      status: job.status,
      ...(job.track_id ? { trackId: job.track_id } : {}),
      ...(job.Track ? {
        track: {
          id: job.Track.id,
          title: job.Track.title,
          audioUrl: job.Track.audioUrl,
          coverUrl: job.Track.coverUrl,
          durationMs: job.Track.durationMs,
        },
      } : {}),
      ...(job.error_message ? { error: job.error_message } : {}),
    })
  }),
}
