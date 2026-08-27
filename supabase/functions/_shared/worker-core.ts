/**
 * Runtime-agnostic core of the music generation completion worker.
 *
 * Ports are injected by the Edge Function entry point (`generation-worker`),
 * which wires them to Supabase PostgREST, Storage, and the Lyria provider.
 * This module stays free of Deno/platform imports so it is unit-testable in Node.
 */

export interface ClaimedJob {
  id: string
  userId: string
  prompt: string
  imagePath?: string | null
}

export type WorkerCycleResult =
  | { claimed: false }
  | { claimed: true; outcome: "completed"; jobId: string; trackId: string }
  | { claimed: true; outcome: "failed"; jobId: string; error: string }
  /** Completion itself failed after the track exists; the DB lease lets a later cycle finish idempotently. */
  | { claimed: true; outcome: "lease-held-error"; jobId: string }

export interface WorkerPorts {
  claimJob(workerId: string): Promise<ClaimedJob | null>
  generateAudio(input: { prompt: string; imageBase64?: string }): Promise<Uint8Array>
  uploadAudio(input: {
    ownerId: string
    jobId: string
    storagePath: string
    bytes: Uint8Array
  }): Promise<{ storagePath: string; audioUrl: string }>
  /** Throws an error with `code: "23505"` when this job already has a Track (retry after crash). */
  insertTrack(input: {
    jobId: string
    ownerId: string
    title: string
    audioUrl: string
    prompt: string
  }): Promise<string>
  findExistingTrackByJob(jobId: string): Promise<string | null>
  completeJob(jobId: string, trackId: string): Promise<void>
  failJob(jobId: string, errorMessage: string): Promise<void>
}

export const titleFromPrompt = (prompt: string): string => prompt.trim().slice(0, 30)

const storagePathFor = (jobId: string, userId: string): string =>
  `tracks/${userId}/${jobId}.wav`

const isUniqueViolation = (error: unknown): boolean =>
  (error as { code?: unknown } | null)?.code === "23505"

const errorMessage = (error: unknown): string =>
  error instanceof Error && error.message ? error.message : String(error)

export async function runWorkerCycle(
  ports: WorkerPorts,
  workerId: string,
): Promise<WorkerCycleResult> {
  const job = await ports.claimJob(workerId)
  if (!job) return { claimed: false }

  const prompt = job.prompt.trim()

  try {
    const bytes = await ports.generateAudio({
      prompt,
      imageBase64: job.imagePath?.trim() || undefined,
    })

    let trackId: string
    try {
      const uploaded = await ports.uploadAudio({
        ownerId: job.userId,
        jobId: job.id,
        storagePath: storagePathFor(job.id, job.userId),
        bytes,
      })
      trackId = await ports.insertTrack({
        jobId: job.id,
        ownerId: job.userId,
        title: titleFromPrompt(prompt),
        audioUrl: uploaded.audioUrl,
        prompt,
      })
    } catch (error) {
      // Idempotent retry: a previous crashed cycle already inserted this job's Track.
      if (!isUniqueViolation(error)) throw error
      const existing = await ports.findExistingTrackByJob(job.id)
      if (!existing) {
        throw new Error(`track already inserted but not found for job ${job.id}`)
      }
      trackId = existing
    }

    try {
      await ports.completeJob(job.id, trackId)
      return { claimed: true, outcome: "completed", jobId: job.id, trackId }
    } catch {
      return { claimed: true, outcome: "lease-held-error", jobId: job.id }
    }
  } catch (error) {
    const message = errorMessage(error)
    try {
      await ports.failJob(job.id, message)
    } catch {
      // Best-effort terminal marker; the row stays leased and will be retried.
    }
    return { claimed: true, outcome: "failed", jobId: job.id, error: message }
  }
}
