-- Crash-recovery sweep: every minute, hand abandoned jobs back to the worker.
-- Fresh jobs do not need this (generate-music kicks the worker directly over
-- EdgeRuntime.waitUntil); the sweep covers PROCESSING rows whose worker cycle
-- died mid-flight, once their lease has expired.
--
-- The endpoint and bearer token are read from Vault at tick time so neither a
-- project URL nor a secret value is committed here. Provision per environment:
--
--   select vault.create_secret('https://<project-ref>.supabase.co', 'functions_base_url');
--   select vault.create_secret('<WORKER_SECRET>',             'worker_bearer');
--
-- When either secret is absent the guarded body is a no-op (local/dev stacks).

-- pg_net's relocatable objects land in a dedicated `net` schema regardless of
-- the extension's install namespace (security lint 0014 keeps it out of public);
-- the cron body therefore calls net.http_post explicitly.
create extension if not exists pg_net with schema extensions;
create extension if not exists pg_cron;

select cron.unschedule('music-generation-worker-sweep')
where exists (select 1 from cron.job where jobname = 'music-generation-worker-sweep');

select cron.schedule(
  'music-generation-worker-sweep',
  '* * * * *',
  $$
    with secrets as (
      select
        (select decrypted_secret from vault.decrypted_secrets where name = 'functions_base_url') as base_url,
        (select decrypted_secret from vault.decrypted_secrets where name = 'worker_bearer')      as bearer
    )
    select net.http_post(
      url     := base_url || '/functions/v1/generation-worker',
      headers := jsonb_build_object(
        'Authorization', 'Bearer ' || bearer,
        'Content-Type',  'application/json'
      ),
      body    := jsonb_build_object()
    )
    from secrets
    where base_url is not null and bearer is not null
  $$
);
