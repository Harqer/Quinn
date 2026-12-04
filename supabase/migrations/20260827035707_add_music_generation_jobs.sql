-- Enum values are UPPERCASE: this is the wire contract consumed verbatim by the
-- Android client (MusicGenerationStatus = PROCESSING | COMPLETED | FAILED).
CREATE TYPE public.music_generation_status AS ENUM ('PROCESSING', 'COMPLETED', 'FAILED');

CREATE TABLE public.music_generation_jobs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  status public.music_generation_status NOT NULL DEFAULT 'PROCESSING',
  worker_id TEXT,
  lease_expires_at TIMESTAMPTZ,
  prompt TEXT NOT NULL,
  image_path TEXT,
  track_id UUID REFERENCES public."Track"("id") ON DELETE SET NULL,
  error_message TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  completed_at TIMESTAMPTZ,
  CONSTRAINT music_generation_jobs_prompt_not_blank CHECK (length(btrim(prompt)) > 0),
  CONSTRAINT music_generation_jobs_completed_payload CHECK (
    status <> 'COMPLETED' OR track_id IS NOT NULL
  ),
  CONSTRAINT music_generation_jobs_failed_payload CHECK (
    status <> 'FAILED' OR length(btrim(coalesce(error_message, ''))) > 0
  )
);

ALTER TABLE public.music_generation_jobs ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Generation jobs are readable by owner"
  ON public.music_generation_jobs
  FOR SELECT
  TO authenticated
  USING ((select auth.uid()) = user_id);

CREATE POLICY "Generation jobs are insertable by owner"
  ON public.music_generation_jobs
  FOR INSERT
  TO authenticated
  WITH CHECK ((select auth.uid()) = user_id);

CREATE INDEX music_generation_jobs_pending_idx
  ON public.music_generation_jobs (created_at, id)
  WHERE status = 'PROCESSING';

CREATE INDEX music_generation_jobs_user_created_idx
  ON public.music_generation_jobs (user_id, created_at DESC);

CREATE OR REPLACE FUNCTION public.claim_music_generation_job(p_worker_id TEXT)
RETURNS public.music_generation_jobs
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  claimed public.music_generation_jobs;
BEGIN
  IF p_worker_id IS NULL OR length(btrim(p_worker_id)) = 0 THEN
    RAISE EXCEPTION 'worker_id is required';
  END IF;

  UPDATE public.music_generation_jobs
  SET worker_id = p_worker_id,
      lease_expires_at = now() + interval '10 minutes',
      updated_at = now()
  WHERE id = (
    SELECT id
    FROM public.music_generation_jobs
    WHERE status = 'PROCESSING'
      AND (lease_expires_at IS NULL OR lease_expires_at < now())
    ORDER BY created_at, id
    FOR UPDATE SKIP LOCKED
    LIMIT 1
  )
  RETURNING * INTO claimed;

  RETURN claimed;
END;
$$;

REVOKE ALL ON FUNCTION public.claim_music_generation_job(TEXT) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_music_generation_job(TEXT) TO service_role;

CREATE OR REPLACE FUNCTION public.set_music_generation_job_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public
AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$;

CREATE TRIGGER music_generation_jobs_updated_at
  BEFORE UPDATE ON public.music_generation_jobs
  FOR EACH ROW
  EXECUTE FUNCTION public.set_music_generation_job_updated_at();

-- Idempotency anchor: a Track row is bound to at most one generation job, so a
-- retried worker cycle can detect an already-completed upload instead of duplicating it.
-- ON DELETE SET NULL keeps auth.users -> music_generation_jobs cascade deletions
-- unblocked when an account that owns completed jobs is removed.
ALTER TABLE public."Track"
  ADD COLUMN "generationJobId" UUID REFERENCES public.music_generation_jobs(id) ON DELETE SET NULL;

CREATE UNIQUE INDEX track_generation_job_id_unique
  ON public."Track" ("generationJobId")
  WHERE "generationJobId" IS NOT NULL;
